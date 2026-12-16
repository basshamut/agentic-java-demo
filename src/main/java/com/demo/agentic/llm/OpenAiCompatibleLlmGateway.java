package com.demo.agentic.llm;

import com.demo.agentic.core.model.AgentState;
import com.demo.agentic.core.model.Message;
import com.demo.agentic.core.model.MessageRole;
import com.demo.agentic.core.model.StepDecision;
import com.demo.agentic.core.model.ToolCall;
import com.demo.agentic.tools.AgentTool;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Cliente LLM compatible con el estándar OpenAI Chat Completions (/chat/completions).
 * Funciona con OpenAI, OpenRouter, Ollama local (http://localhost:11434/v1), Novita AI y Nebius.
 */
@Component("openAiCompatibleLlmGateway")
public class OpenAiCompatibleLlmGateway implements LlmGateway {

    private final LlmProperties properties;
    private final PromptPrefixManager prefixManager;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    public OpenAiCompatibleLlmGateway(
            LlmProperties properties,
            PromptPrefixManager prefixManager,
            ObjectMapper objectMapper
    ) {
        this.properties = properties;
        this.prefixManager = prefixManager;
        this.objectMapper = objectMapper;
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        int timeoutSec = properties.timeoutSeconds() > 0 ? properties.timeoutSeconds() : 120;
        requestFactory.setConnectTimeout(Duration.ofSeconds(15));
        requestFactory.setReadTimeout(Duration.ofSeconds(timeoutSec));
        this.restClient = RestClient.builder()
                .baseUrl(properties.baseUrl())
                .requestFactory(requestFactory)
                .build();
    }

    @Override
    public LlmResult decideNextStep(AgentState state, List<AgentTool> tools, ModelProfile profile, String dynamicContext) {
        long start = System.nanoTime();
        var prefix = prefixManager.buildStablePrefix(tools);
        String model = properties.resolveModel(profile);

        List<Map<String, Object>> apiMessages = new ArrayList<>();
        // 1. Prefijo estable primero (maximiza KV Cache)
        apiMessages.add(Map.of("role", "system", "content", prefix.systemPrompt()));
        // 2. Contexto dinámico después (memoria episódica/procedimental)
        if (dynamicContext != null && !dynamicContext.isBlank()) {
            apiMessages.add(Map.of("role", "system", "content", "Contexto dinámico:\n" + dynamicContext));
        }
        // 3. Historial conversacional
        for (Message msg : state.messages()) {
            apiMessages.add(toApiMessage(msg));
        }

        List<Map<String, Object>> apiTools = tools.stream()
                .map(this::toApiTool)
                .toList();

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("messages", apiMessages);
        if (!apiTools.isEmpty()) {
            body.put("tools", apiTools);
            body.put("tool_choice", "auto");
        }

        JsonNode response = postChatCompletions(body);
        JsonNode messageNode = response.path("choices").path(0).path("message");
        JsonNode toolCallsNode = messageNode.path("tool_calls");
        String content = messageNode.path("content").asText("");

        StepDecision decision;
        if (toolCallsNode.isArray() && !toolCallsNode.isEmpty()) {
            List<ToolCall> calls = new ArrayList<>();
            int idx = 0;
            for (JsonNode tc : toolCallsNode) {
                JsonNode argsNode = tc.path("function").path("arguments");
                String argsJson = (argsNode.isMissingNode() || argsNode.isNull())
                        ? "{}"
                        : (argsNode.isTextual() ? argsNode.asText("{}") : argsNode.toString());
                String callId = tc.path("id").asText("");
                if (callId.isBlank()) {
                    callId = "call_" + idx;
                }
                calls.add(new ToolCall(
                        callId,
                        tc.path("function").path("name").asText(),
                        argsJson
                ));
                idx++;
            }
            decision = new StepDecision.ExecuteTools(content, calls);
        } else {
            decision = new StepDecision.Finish(content, "Respuesta directa del modelo");
        }

        long latencyMs = Math.max(1, (System.nanoTime() - start) / 1_000_000);
        int tokens = response.path("usage").path("total_tokens").asInt(0);
        return new LlmResult(decision, model, profile, prefix.prefixHash(), latencyMs, tokens);
    }

    @Override
    public String completeStructured(String systemPrompt, String userPrompt, String jsonSchema, ModelProfile profile) {
        String model = properties.resolveModel(profile);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("messages", List.of(
                Map.of("role", "system", "content", systemPrompt + "\nDevuelve exclusivamente JSON válido que cumpla este esquema:\n" + jsonSchema),
                Map.of("role", "user", "content", userPrompt)
        ));
        body.put("response_format", Map.of("type", "json_object"));

        JsonNode response = postChatCompletions(body);
        String raw = response.path("choices").path(0).path("message").path("content").asText("{}");
        return sanitizeJsonOutput(raw);
    }

    private String sanitizeJsonOutput(String raw) {
        if (raw == null) {
            return "{}";
        }
        String cleaned = raw.replaceAll("(?s)<think>.*?</think>", "").trim();
        if (cleaned.startsWith("```")) {
            cleaned = cleaned.replaceFirst("^```[a-zA-Z]*\\s*", "").replaceFirst("\\s*```$", "").trim();
        }
        return cleaned;
    }

    @Override
    public String completeText(String systemPrompt, String userPrompt, ModelProfile profile) {
        String model = properties.resolveModel(profile);
        Map<String, Object> body = Map.of(
                "model", model,
                "messages", List.of(
                        Map.of("role", "system", "content", systemPrompt),
                        Map.of("role", "user", "content", userPrompt)
                )
        );
        JsonNode response = postChatCompletions(body);
        return response.path("choices").path(0).path("message").path("content").asText("");
    }

    private JsonNode postChatCompletions(Map<String, Object> body) {
        var req = restClient.post()
                .uri("/chat/completions")
                .contentType(MediaType.APPLICATION_JSON);

        if (properties.apiKey() != null && !properties.apiKey().isBlank()) {
            req = req.header("Authorization", "Bearer " + properties.apiKey());
        }

        String raw = req.body(body).retrieve().body(String.class);
        try {
            return objectMapper.readTree(raw);
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo parsear la respuesta del LLM: " + raw, e);
        }
    }

    private Map<String, Object> toApiMessage(Message msg) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("role", msg.role().name().toLowerCase());
        m.put("content", msg.content() == null ? "" : msg.content());
        if (msg.role() == MessageRole.TOOL && msg.toolCallId() != null) {
            m.put("tool_call_id", msg.toolCallId());
        }
        if (msg.role() == MessageRole.ASSISTANT && !msg.toolCalls().isEmpty()) {
            List<Map<String, Object>> calls = msg.toolCalls().stream()
                    .map(tc -> Map.<String, Object>of(
                            "id", tc.id(),
                            "type", "function",
                            "function", Map.of("name", tc.name(), "arguments", tc.argumentsJson())
                    ))
                    .toList();
            m.put("tool_calls", calls);
        }
        return m;
    }

    private Map<String, Object> toApiTool(AgentTool tool) {
        try {
            JsonNode schemaNode = objectMapper.readTree(tool.inputSchemaJson());
            return Map.of(
                    "type", "function",
                    "function", Map.of(
                            "name", tool.name(),
                            "description", tool.description(),
                            "parameters", schemaNode
                    )
            );
        } catch (Exception e) {
            throw new IllegalStateException("Schema JSON inválido en herramienta " + tool.name(), e);
        }
    }
}
