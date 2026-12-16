package com.demo.agentic.gateway.llm;

import com.demo.agentic.config.LlmProperties;
import com.demo.agentic.model.LlmResult;
import com.demo.agentic.model.ModelProfile;
import com.demo.agentic.model.AgentState;
import com.demo.agentic.model.Message;
import com.demo.agentic.model.MessageRole;
import com.demo.agentic.model.StepDecision;
import com.demo.agentic.model.ToolCall;
import com.demo.agentic.tool.AgentTool;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Implementación determinista sin coste para estudiar y probar todos los patrones del bootcamp
 * sin depender de créditos de API. Simula tool calling multi-paso, razonamiento ReAct/Planner/Judge,
 * auto-corrección de esquemas estructurados y diferencias de latencia entre FAST y REASONING.
 */
@Component("mockLlmGateway")
public class MockLlmGateway implements LlmGateway {

    private static final Pattern ORDER_PATTERN = Pattern.compile("ORD-\\d{4}", Pattern.CASE_INSENSITIVE);
    private static final Pattern AMOUNT_PATTERN = Pattern.compile("(\\d+(?:\\.\\d{1,2})?)\\s*(?:€|eur|euros|usd)", Pattern.CASE_INSENSITIVE);

    private final PromptPrefixManager prefixManager;
    private final LlmProperties properties;

    public MockLlmGateway(PromptPrefixManager prefixManager, LlmProperties properties) {
        this.prefixManager = prefixManager;
        this.properties = properties;
    }

    @Override
    public LlmResult decideNextStep(AgentState state, List<AgentTool> tools, ModelProfile profile, String dynamicContext) {
        long start = System.nanoTime();
        var prefix = prefixManager.buildStablePrefix(tools);
        String modelName = "mock/" + properties.resolveModel(profile);

        // Simula ligeramente mayor tiempo de cómputo en modo REASONING con thinking activado
        simulateComputeLatency(profile);

        String firstUserMessage = state.messages().stream()
                .filter(m -> m.role() == MessageRole.USER)
                .map(Message::content)
                .findFirst()
                .orElse("");
        String lower = firstUserMessage.toLowerCase();

        Set<String> executedTools = state.messages().stream()
                .filter(m -> m.role() == MessageRole.TOOL && m.toolName() != null)
                .map(Message::toolName)
                .collect(Collectors.toSet());

        List<Message> toolMessages = state.messages().stream()
                .filter(m -> m.role() == MessageRole.TOOL)
                .toList();

        String orderId = extractOrderId(firstUserMessage);
        Set<String> availableNames = tools.stream().map(AgentTool::name).collect(Collectors.toSet());

        StepDecision decision;

        // 1) Si se menciona un pedido y aún no lo hemos consultado, consultar primero (ReAct Step 1)
        if (orderId != null && !executedTools.contains("lookup_order") && availableNames.contains("lookup_order")) {
            decision = new StepDecision.ExecuteTools(
                    buildThought(profile, "Primero debo verificar los datos reales del pedido " + orderId + " antes de actuar."),
                    List.of(new ToolCall(callId(), "lookup_order", "{\"orderId\":\"" + orderId + "\"}"))
            );
        }
        // 2) Si pide rastrear transportista / envío y existe herramienta MCP registrada
        else if ((lower.contains("transportista") || lower.contains("envío") || lower.contains("envio") || lower.contains("tracking") || lower.contains("mcp"))
                && !executedTools.contains("mcp_check_carrier_status")
                && availableNames.contains("mcp_check_carrier_status")) {
            String trackingId = extractTrackingId(toolMessages);
            decision = new StepDecision.ExecuteTools(
                    buildThought(profile, "Consultar estado del envío externo mediante herramienta MCP."),
                    List.of(new ToolCall(callId(), "mcp_check_carrier_status", "{\"trackingId\":\"" + trackingId + "\"}"))
            );
        }
        // 3) Si pregunta por política, reembolso, daño o retraso y aún no consultamos la política
        else if ((lower.contains("reembols") || lower.contains("devol") || lower.contains("polític") || lower.contains("politic")
                || lower.contains("dañ") || lower.contains("roto") || lower.contains("retras"))
                && !executedTools.contains("search_policy")
                && availableNames.contains("search_policy")) {
            String topic = lower.contains("dañ") || lower.contains("roto") ? "damaged"
                    : (lower.contains("retras") || lower.contains("env") ? "shipping" : "refund");
            decision = new StepDecision.ExecuteTools(
                    buildThought(profile, "Debo consultar la política vigente sobre '" + topic + "' para validar elegibilidad."),
                    List.of(new ToolCall(callId(), "search_policy", "{\"topic\":\"" + topic + "\"}"))
            );
        }
        // 4) Si solicita reembolso y aún no se ha intentado issue_refund
        else if ((lower.contains("reembols") || lower.contains("devolver dinero") || lower.contains("refund"))
                && !executedTools.contains("issue_refund")
                && availableNames.contains("issue_refund")) {
            String targetOrder = orderId != null ? orderId : "ORD-1001";
            double amount = extractAmount(firstUserMessage, toolMessages);
            String args = String.format(java.util.Locale.US,
                    "{\"orderId\":\"%s\",\"amount\":%.2f,\"reason\":\"Solicitud de soporte del cliente\"}",
                    targetOrder, amount);
            decision = new StepDecision.ExecuteTools(
                    buildThought(profile, "El cliente solicita un reembolso de " + amount + " EUR para " + targetOrder + ". Invoco issue_refund sujeto a gobernanza y HITL."),
                    List.of(new ToolCall(callId(), "issue_refund", args))
            );
        }
        // 5) Si solicita abrir ticket o reporta producto dañado sin ticket todavía
        else if ((lower.contains("ticket") || lower.contains("incidencia") || lower.contains("dañ") || lower.contains("roto"))
                && !executedTools.contains("create_support_ticket")
                && availableNames.contains("create_support_ticket")) {
            String targetOrder = orderId != null ? orderId : "ORD-1002";
            String priority = (lower.contains("urgente") || lower.contains("dañ") || lower.contains("vip")) ? "HIGH" : "MEDIUM";
            String args = String.format(
                    "{\"orderId\":\"%s\",\"summary\":\"Incidencia reportada por el cliente\",\"priority\":\"%s\"}",
                    targetOrder, priority);
            decision = new StepDecision.ExecuteTools(
                    buildThought(profile, "Abro un ticket de soporte con prioridad " + priority + " para dejar constancia."),
                    List.of(new ToolCall(callId(), "create_support_ticket", args))
            );
        }
        // 6) Respuesta final consolidando resultados de herramientas y contexto dinámico (memoria)
        else {
            String answer = synthesizeFinalAnswer(firstUserMessage, toolMessages, dynamicContext, profile);
            decision = new StepDecision.Finish(answer, buildThought(profile, "Tengo toda la evidencia necesaria para emitir una respuesta final."));
        }

        long elapsedMs = Math.max(1, (System.nanoTime() - start) / 1_000_000);
        int estTokens = (prefix.systemPrompt().length() + firstUserMessage.length() + (dynamicContext == null ? 0 : dynamicContext.length())) / 4;
        return new LlmResult(decision, modelName, profile, prefix.prefixHash(), elapsedMs, estTokens);
    }

    @Override
    public String completeStructured(String systemPrompt, String userPrompt, String jsonSchema, ModelProfile profile) {
        simulateComputeLatency(profile);
        String lower = userPrompt.toLowerCase();

        // Caso especial: Planner (Día 1 · Sesión 2)
        if (systemPrompt.toLowerCase().contains("planificador")) {
            String orderId = extractOrderId(userPrompt);
            String target = orderId != null ? orderId : "el pedido mencionado";
            return """
                    {
                      "goal": "Resolver la solicitud de soporte de forma segura y trazable",
                      "steps": [
                        "1. Verificar los datos reales de %s mediante lookup_order",
                        "2. Consultar la política aplicable mediante search_policy",
                        "3. Ejecutar la acción correspondiente respetando RBAC y aprobación humana (HITL)",
                        "4. Comunicar resolución detallada al usuario"
                      ],
                      "riskLevel": "%s"
                    }
                    """.formatted(target, lower.contains("reembols") ? "HIGH" : "MEDIUM");
        }

        // Caso especial: Judge (Día 1 · Sesión 2)
        if (systemPrompt.toLowerCase().contains("juez evaluador")) {
            boolean hasEvidence = userPrompt.contains("ORD-") || userPrompt.contains("Política") || userPrompt.contains("REF-") || userPrompt.contains("TCK-") || userPrompt.contains("esperando aprobación");
            int score = hasEvidence ? 9 : 6;
            boolean approved = score >= 7;
            return """
                    {
                      "approved": %s,
                      "score": %d,
                      "feedback": "%s",
                      "revisionNeeded": %s
                    }
                    """.formatted(
                    approved,
                    score,
                    approved ? "La respuesta incluye verificación de herramientas, respeta políticas y es accionable."
                            : "Falta evidencia concreta de pedido o política; recomienda ampliar detalles.",
                    !approved
            );
        }

        // Caso especial: Extracción estructurada (Día 2 · Sesión 1)
        // En el 1er intento simulamos un error de validación deliberado si no viene feedback de corrección,
        // para demostrar en vivo el bucle de autocorrección sin Pydantic (Jakarta Bean Validation).
        boolean isCorrectionRetry = userPrompt.contains("ERRORES DE VALIDACIÓN");
        String orderId = extractOrderId(userPrompt);
        double amount = extractAmount(userPrompt, List.of());
        String category = lower.contains("reembols") ? "REFUND"
                : (lower.contains("dañ") || lower.contains("roto") ? "DAMAGED_ITEM" : "SHIPPING_DELAY");
        String priority = (lower.contains("urgente") || lower.contains("vip") || amount > 100) ? "HIGH" : "MEDIUM";

        if (!isCorrectionRetry && lower.contains("correo")) {
            // 1er intento deliberadamente defectuoso: orderId mal formateado y monto negativo
            return """
                    {
                      "orderId": "1001",
                      "customerEmail": "correo-invalido",
                      "category": "%s",
                      "priority": "%s",
                      "requestedAmount": -10.00,
                      "summary": "Solicitud extraída inicialmente con formato incompleto"
                    }
                    """.formatted(category, priority);
        }

        String validOrder = orderId != null ? orderId.toUpperCase() : "ORD-1001";
        String email = extractEmail(userPrompt);
        return String.format(java.util.Locale.US, """
                {
                  "orderId": "%s",
                  "customerEmail": "%s",
                  "category": "%s",
                  "priority": "%s",
                  "requestedAmount": %.2f,
                  "summary": "Incidencia estructurada y validada para %s"
                }
                """, validOrder, email, category, priority, Math.max(0.0, amount), validOrder);
    }

    @Override
    public String completeText(String systemPrompt, String userPrompt, ModelProfile profile) {
        simulateComputeLatency(profile);
        return "[%s] Resumen generado para: %s".formatted(profile.name(), userPrompt.substring(0, Math.min(120, userPrompt.length())));
    }

    private void simulateComputeLatency(ModelProfile profile) {
        try {
            if (profile == ModelProfile.REASONING && properties.thinkingEnabled()) {
                Thread.sleep(35);
            } else {
                Thread.sleep(8);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private String buildThought(ModelProfile profile, String coreThought) {
        if (profile == ModelProfile.REASONING && properties.thinkingEnabled()) {
            return "[THINKING] Análisis estructurado paso a paso -> " + coreThought;
        }
        return "[FAST] " + coreThought;
    }

    private String synthesizeFinalAnswer(String userPrompt, List<Message> toolMessages, String dynamicContext, ModelProfile profile) {
        StringBuilder sb = new StringBuilder();
        sb.append("Resolución de soporte");
        if (profile == ModelProfile.REASONING && properties.thinkingEnabled()) {
            sb.append(" (modo razonamiento profundo)");
        }
        sb.append(":\n");

        if (toolMessages.isEmpty()) {
            sb.append("- Se procesó tu consulta: \"").append(userPrompt).append("\".");
        } else {
            for (Message tm : toolMessages) {
                sb.append("- [").append(tm.toolName()).append("]: ").append(tm.content()).append("\n");
            }
        }

        if (dynamicContext != null && !dynamicContext.isBlank()) {
            sb.append("- Contexto de memoria aplicado: se tuvieron en cuenta rutinas/episodios previos.\n");
        }
        return sb.toString().trim();
    }

    private String extractOrderId(String text) {
        if (text == null) {
            return null;
        }
        Matcher m = ORDER_PATTERN.matcher(text);
        return m.find() ? m.group().toUpperCase() : null;
    }

    private String extractTrackingId(List<Message> toolMessages) {
        Pattern p = Pattern.compile("TRK-\\d{4}");
        for (Message m : toolMessages) {
            Matcher matcher = p.matcher(m.content());
            if (matcher.find()) {
                return matcher.group();
            }
        }
        return "TRK-9001";
    }

    private double extractAmount(String userPrompt, List<Message> toolMessages) {
        Matcher m = AMOUNT_PATTERN.matcher(userPrompt);
        if (m.find()) {
            return Double.parseDouble(m.group(1));
        }
        // Intentar extraer totalAmount del resultado de lookup_order
        Pattern totalPattern = Pattern.compile("\"totalAmount\"\\s*:\\s*(\\d+(?:\\.\\d+)?)");
        for (Message msg : toolMessages) {
            Matcher tm = totalPattern.matcher(msg.content());
            if (tm.find()) {
                return Double.parseDouble(tm.group(1));
            }
        }
        return 120.00;
    }

    private String extractEmail(String text) {
        Matcher m = Pattern.compile("[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}").matcher(text);
        return m.find() ? m.group() : "cliente@empresa.com";
    }

    private String callId() {
        return "call_" + UUID.randomUUID().toString().substring(0, 8);
    }
}
