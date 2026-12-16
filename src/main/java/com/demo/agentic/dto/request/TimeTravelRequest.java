package com.demo.agentic.dto.request;

import com.demo.agentic.model.ModelProfile;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * CAPA DTO (Request) · Entrada para bifurcar y re-ejecutar desde un checkpoint histórico (Time Travel · Día 2 Sesión 2).
 */
public record TimeTravelRequest(
        @Schema(description = "Instrucción alternativa opcional a inyectar en la rama bifurcada", example = "Además verifica el tracking del transportista por MCP")
        String overrideInstruction,
        @Schema(description = "Perfil de modelo para re-ejecutar la rama", example = "REASONING")
        ModelProfile modelProfile
) {
}
