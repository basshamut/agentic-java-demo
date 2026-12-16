package com.demo.agentic.core.model;

/**
 * Llamada a herramienta pausada a la espera de aprobación humana (HITL - Día 1 · Sesión 3).
 */
public record PendingToolCall(
        String callId,
        String toolName,
        String argumentsJson,
        String reason
) {
    public static PendingToolCall from(ToolCall call, String reason) {
        return new PendingToolCall(call.id(), call.name(), call.argumentsJson(), reason);
    }

    public ToolCall toToolCall() {
        return new ToolCall(callId, toolName, argumentsJson);
    }

    public ToolCall withArgs(String modifiedArgsJson) {
        return new ToolCall(callId, toolName, modifiedArgsJson);
    }
}
