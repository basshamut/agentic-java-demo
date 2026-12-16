package com.demo.agentic.dto;

import com.demo.agentic.model.AgentStatus;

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
