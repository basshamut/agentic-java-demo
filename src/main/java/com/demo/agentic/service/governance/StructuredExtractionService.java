package com.demo.agentic.service.governance;

import com.demo.agentic.dto.SupportIntakeDto;
import com.demo.agentic.gateway.llm.LlmGateway;
import com.demo.agentic.model.ModelProfile;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/**
 * Transforma texto libre/no estructurado en un DTO validado con bucle de autocorrección
 * (sin Pydantic: Java record + Jackson + Jakarta Bean Validation).
 * Día 2 · Sesión 1.
 */
@Service
public class StructuredExtractionService {

    private static final int MAX_ATTEMPTS = 3;

    private static final String SUPPORT_INTAKE_SCHEMA = """
            {
              "type": "object",
              "properties": {
                "orderId": {"type": "string", "pattern": "^ORD-\\\\d{4}$"},
                "customerEmail": {"type": "string", "format": "email"},
                "category": {"type": "string", "enum": ["REFUND", "DAMAGED_ITEM", "SHIPPING_DELAY", "GENERAL_INQUIRY"]},
                "priority": {"type": "string", "enum": ["LOW", "MEDIUM", "HIGH", "URGENT"]},
                "requestedAmount": {"type": "number", "minimum": 0, "maximum": 10000},
                "summary": {"type": "string"}
              },
              "required": ["orderId", "customerEmail", "category", "priority", "requestedAmount", "summary"]
            }
            """;

    public record ExtractionResult(
            boolean valid,
            int attempts,
            SupportIntakeDto data,
            List<String> correctedViolations
    ) {
    }

    private final LlmGateway llmGateway;
    private final ObjectMapper objectMapper;
    private final Validator validator;

    public StructuredExtractionService(LlmGateway llmGateway, ObjectMapper objectMapper, Validator validator) {
        this.llmGateway = llmGateway;
        this.objectMapper = objectMapper;
        this.validator = validator;
    }

    public ExtractionResult extractSupportIntake(String freeFormText) {
        String systemPrompt = "Eres un extractor de datos de soporte. Extrae los campos exactos al JSON Schema indicado.";
        String currentPrompt = freeFormText;
        List<String> historyOfViolations = new ArrayList<>();

        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            String rawJson = llmGateway.completeStructured(systemPrompt, currentPrompt, SUPPORT_INTAKE_SCHEMA, ModelProfile.EXTRACTION);
            try {
                SupportIntakeDto dto = objectMapper.readValue(rawJson, SupportIntakeDto.class);
                Set<ConstraintViolation<SupportIntakeDto>> violations = validator.validate(dto);
                if (violations.isEmpty()) {
                    return new ExtractionResult(true, attempt, dto, List.copyOf(historyOfViolations));
                }
                String errorSummary = violations.stream()
                        .map(v -> v.getPropertyPath() + ": " + v.getMessage())
                        .sorted()
                        .collect(Collectors.joining("; "));
                historyOfViolations.add("Intento " + attempt + " -> " + errorSummary);
                currentPrompt = freeFormText + "\n\nERRORES DE VALIDACIÓN en tu JSON previo (" + rawJson + "): "
                        + errorSummary + ". Corrige todos los campos y devuelve solo JSON válido.";
            } catch (Exception parseError) {
                String msg = "JSON inválido: " + parseError.getMessage();
                historyOfViolations.add("Intento " + attempt + " -> " + msg);
                currentPrompt = freeFormText + "\n\nERRORES DE VALIDACIÓN: " + msg + ". Devuelve únicamente JSON válido.";
            }
        }

        return new ExtractionResult(false, MAX_ATTEMPTS, null, List.copyOf(historyOfViolations));
    }
}
