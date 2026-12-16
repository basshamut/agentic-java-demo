package com.demo.agentic.multiagent;

import com.demo.agentic.core.model.AgentStatus;

/**
 * Resumen tipado devuelto por un sub-agente especialista al Supervisor.
 * Evita la explosión de contexto al no propagar el historial crudo del especialista.
 */
public record SpecialistResult(
        String specialistName,
        String threadId,
        AgentStatus status,
        String summary,
        int stepsUsed
) {
}
