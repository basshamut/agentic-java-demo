package com.demo.agentic.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * CAPA DTO (Request) · Decisión humana para reanudar un hilo pausado en WAITING_APPROVAL (HITL · Día 1 Sesión 3).
 */
public record HitlResumeRequest(
        @Schema(description = "Decisión humana: APPROVE, EDIT o REJECT", example = "APPROVE")
        String action,
        @Schema(description = "Argumentos JSON modificados (solo necesario si action=EDIT)", example = "{\"orderId\":\"ORD-1001\",\"amount\":200.00,\"reason\":\"Compensación parcial aprobada\"}")
        String modifiedArgsJson,
        @Schema(description = "Motivo del rechazo (solo necesario si action=REJECT)", example = "Esperando confirmación del cliente")
        String reason
) {
}
