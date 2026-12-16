package com.demo.agentic.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * CAPA DTO (Request) · Entrada común para las topologías Multi-Agente (Supervisor, Blackboard y Swarm).
 */
public record MultiAgentRequest(
        @Schema(description = "ID del usuario", example = "CUST-01")
        String userId,
        @Schema(description = "Rol RBAC del usuario", example = "SUPPORT_AGENT")
        String userRole,
        @Schema(description = "Caso de soporte a coordinar entre especialistas", example = "El pedido ORD-1002 llegó dañado, verifica pedido, política y abre ticket")
        String prompt
) {
}
