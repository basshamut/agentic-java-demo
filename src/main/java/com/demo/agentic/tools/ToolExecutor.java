package com.demo.agentic.tools;

import com.demo.agentic.communication.AgentEvents;
import com.demo.agentic.core.model.Message;
import com.demo.agentic.core.model.ToolCall;
import com.demo.agentic.memory.MemoryService;
import com.demo.agentic.security.GuardrailService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

/**
 * Ejecutor gobernado de herramientas: aplica RBAC, validación de argumentos,
 * auditoría Event-Driven y registro automático en Memoria Episódica.
 */
@Service
public class ToolExecutor {

    private static final Logger log = LoggerFactory.getLogger(ToolExecutor.class);

    private final ToolRegistry registry;
    private final GuardrailService guardrails;
    private final MemoryService memoryService;
    private final ApplicationEventPublisher eventPublisher;
    private final ObjectMapper objectMapper;

    public ToolExecutor(
            ToolRegistry registry,
            GuardrailService guardrails,
            MemoryService memoryService,
            ApplicationEventPublisher eventPublisher,
            ObjectMapper objectMapper
    ) {
        this.registry = registry;
        this.guardrails = guardrails;
        this.memoryService = memoryService;
        this.eventPublisher = eventPublisher;
        this.objectMapper = objectMapper;
    }

    public List<Message> executeAll(List<ToolCall> calls, ToolContext context) {
        List<Message> results = new ArrayList<>();
        for (ToolCall call : calls) {
            results.add(execute(call, context, "AUTO"));
        }
        return results;
    }

    public Message execute(ToolCall call, ToolContext context, String approvalMode) {
        log.info(">>> [TOOL-CALL] thread={} tool={} role={} mode={} args={}",
                context.threadId(), call.name(), context.userRole(), approvalMode, call.argumentsJson());

        eventPublisher.publishEvent(new AgentEvents.ToolCallRequestedEvent(
                context.threadId(), context.userId(), context.userRole(),
                call.name(), call.argumentsJson(), Instant.now()));

        AgentTool tool = registry.findByName(call.name()).orElse(null);
        if (tool == null) {
            String err = "Herramienta no registrada: " + call.name();
            log.warn("!!! [TOOL-DENIED] thread={} tool={} reason={}", context.threadId(), call.name(), err);
            eventPublisher.publishEvent(new AgentEvents.ToolCallDeniedEvent(
                    context.threadId(), context.userId(), context.userRole(), call.name(), err, Instant.now()));
            return Message.toolFeedback(call.id(), call.name(), "{\"error\":\"" + err + "\"}");
        }

        var check = guardrails.checkToolPermissionAndArguments(context.userRole(), tool, call);
        if (!check.allowed()) {
            log.warn("!!! [TOOL-DENIED] thread={} tool={} role={} reason={}",
                    context.threadId(), call.name(), context.userRole(), check.reason());
            eventPublisher.publishEvent(new AgentEvents.ToolCallDeniedEvent(
                    context.threadId(), context.userId(), context.userRole(), call.name(), check.reason(), Instant.now()));
            return Message.toolFeedback(call.id(), call.name(), "{\"denied\":true,\"reason\":\"" + check.reason() + "\"}");
        }

        eventPublisher.publishEvent(new AgentEvents.ToolCallApprovedEvent(
                context.threadId(), context.userId(), call.name(), approvalMode, Instant.now()));

        try {
            JsonNode argsNode = (call.argumentsJson() == null || call.argumentsJson().isBlank())
                    ? objectMapper.createObjectNode()
                    : objectMapper.readTree(call.argumentsJson());
            String output = tool.execute(context, argsNode);
            log.info("<<< [TOOL-RES] thread={} tool={} output={}", context.threadId(), call.name(), output);
            memoryService.recordEpisode(context.threadId(), context.userId(), call.name(), call.argumentsJson(), output);
            return Message.toolResult(call.id(), call.name(), output);
        } catch (Exception e) {
            String err = "{\"error\":\"Fallo ejecutando " + call.name() + ": " + e.getMessage() + "\"}";
            log.error("!!! [TOOL-ERR] thread={} tool={} error={}", context.threadId(), call.name(), e.getMessage(), e);
            memoryService.recordEpisode(context.threadId(), context.userId(), call.name(), call.argumentsJson(), err);
            return Message.toolFeedback(call.id(), call.name(), err);
        }
    }
}
