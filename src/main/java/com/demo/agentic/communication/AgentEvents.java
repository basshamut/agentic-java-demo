package com.demo.agentic.communication;

import java.time.Instant;

/**
 * Eventos de dominio para comunicación Event-Driven y trazabilidad de gobernanza (Día 1 · Sesión 5).
 * Publicados mediante Spring ApplicationEventPublisher (en microservicios se mapean 1:1 a topics de Kafka/RabbitMQ).
 */
public final class AgentEvents {

    private AgentEvents() {
    }

    public record ToolCallRequestedEvent(String threadId, String userId, String userRole, String toolName, String argsJson, Instant timestamp) {}

    public record ToolCallApprovedEvent(String threadId, String userId, String toolName, String mode, Instant timestamp) {}

    public record ToolCallDeniedEvent(String threadId, String userId, String userRole, String toolName, String reason, Instant timestamp) {}

    public record SecurityThreatDetectedEvent(String threadId, String userId, String threatType, String detail, Instant timestamp) {}

    public record AgentStepTransitionEvent(String threadId, int step, String fromStatus, String toStatus, String decisionType, long latencyMs, Instant timestamp) {}
}
