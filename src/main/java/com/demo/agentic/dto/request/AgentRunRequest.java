package com.demo.agentic.dto.request;

import com.demo.agentic.model.ModelProfile;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * CAPA DTO (Request) · Entrada para ejecutar el agente FSM o el flujo Planner + Judge.
 */
public record AgentRunRequest(
        @Schema(description = "ID del usuario que origina la solicitud", example = "CUST-01")
        String userId,
        @Schema(description = "Rol RBAC del usuario (CUSTOMER, SUPPORT_AGENT, SUPERVISOR)", example = "SUPPORT_AGENT")
        String userRole,
        @Schema(description = "Instrucción o solicitud en lenguaje natural", example = "El pedido ORD-1001 lleva retraso, consulta su estado y solicita reembolso de 420 EUR")
        String prompt,
        @Schema(description = "Perfil de modelo a usar (FAST, REASONING, EXTRACTION)", example = "REASONING")
        ModelProfile modelProfile
) {
}
