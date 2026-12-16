package com.demo.agentic.structured;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.math.BigDecimal;

/**
 * DTO estructurado validado con Jakarta Bean Validation (equivalente a Pydantic BaseModel en Python).
 * Día 2 · Sesión 1: From unstructured inputs to structured agent-ready data.
 */
public record SupportIntakeDto(
        @NotBlank(message = "orderId es obligatorio")
        @Pattern(regexp = "ORD-\\d{4}", message = "orderId debe seguir el formato ORD-XXXX")
        String orderId,

        @NotBlank(message = "customerEmail es obligatorio")
        @Email(message = "customerEmail debe ser un correo válido")
        String customerEmail,

        @NotNull(message = "category es obligatoria")
        Category category,

        @NotNull(message = "priority es obligatoria")
        Priority priority,

        @NotNull(message = "requestedAmount es obligatorio")
        @DecimalMin(value = "0.00", message = "requestedAmount no puede ser negativo")
        @DecimalMax(value = "10000.00", message = "requestedAmount supera el máximo permitido")
        BigDecimal requestedAmount,

        @NotBlank(message = "summary es obligatorio")
        String summary
) {
    public enum Category { REFUND, DAMAGED_ITEM, SHIPPING_DELAY, GENERAL_INQUIRY }
    public enum Priority { LOW, MEDIUM, HIGH, URGENT }
}
