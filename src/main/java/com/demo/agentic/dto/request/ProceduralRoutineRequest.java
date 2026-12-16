package com.demo.agentic.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * CAPA DTO (Request) · Alta o actualización de una rutina reutilizable en Memoria Procedimental (Día 2 Sesión 2).
 */
public record ProceduralRoutineRequest(
        @Schema(description = "Clave única de la rutina procedimental", example = "express_reship_routine")
        String routineKey,
        @Schema(description = "Palabras clave disparadoras separadas por coma", example = "perdido,extraviado,reenvio")
        String triggerKeywords,
        @Schema(description = "Pasos reutilizables del playbook", example = "1) Verificar pedido; 2) Consultar MCP transportista; 3) Crear ticket URGENT.")
        String routineSteps
) {
}
