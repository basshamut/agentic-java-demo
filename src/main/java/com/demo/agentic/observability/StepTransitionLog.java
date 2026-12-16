package com.demo.agentic.observability;

import java.time.Instant;

/**
 * Registro estructurado de cada transición de estado del agente (Día 2 · Sesión 4).
 */
public record StepTransitionLog(
        String threadId,
        int step,
        String fromStatus,
        String toStatus,
        String decisionType,
        String modelUsed,
        String prefixHash,
        long latencyMs,
        int estimatedTokens,
        Instant timestamp
) {
}
