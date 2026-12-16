package com.demo.agentic.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * CAPA DTO (Request) · Texto libre de entrada para extracción estructurada y validación Jakarta (Día 2 Sesión 1).
 */
public record StructuredExtractRequest(
        @Schema(
                description = "Texto libre/desestructurado (email, chat o ticket)",
                example = "Hola, envío este correo urgente sobre mi pedido ORD-1001. Solicito reembolso de 420 EUR. Mi email es ana@empresa.com"
        )
        String text
) {
}
