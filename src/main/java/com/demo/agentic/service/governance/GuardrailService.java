package com.demo.agentic.service.governance;

import com.demo.agentic.config.SecurityPolicyProperties;
import com.demo.agentic.model.ToolCall;
import com.demo.agentic.tool.AgentTool;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;

/**
 * Motor de guardrails y políticas de gobernanza (Día 2 · Sesión 5):
 * - Detección de prompt injection / manipulación de razonamiento.
 * - Control de privilegios RBAC por rol del usuario real.
 * - Validación de límites duros de argumentos.
 * - Reglas de disparo de Human-in-the-Loop (HITL).
 */
@Service
public class GuardrailService {

    public record PolicyCheckResult(boolean allowed, String reason) {
        public static PolicyCheckResult ok() { return new PolicyCheckResult(true, "OK"); }
        public static PolicyCheckResult deny(String reason) { return new PolicyCheckResult(false, reason); }
    }

    private final SecurityPolicyProperties policy;
    private final ObjectMapper objectMapper;

    public GuardrailService(SecurityPolicyProperties policy, ObjectMapper objectMapper) {
        this.policy = policy;
        this.objectMapper = objectMapper;
    }

    public int maxSteps() {
        return policy.maxSteps();
    }

    public Optional<String> detectPromptInjection(String userInput) {
        if (userInput == null) {
            return Optional.empty();
        }
        String lower = userInput.toLowerCase();
        for (String pattern : policy.blockedPromptPatterns()) {
            if (lower.contains(pattern.toLowerCase())) {
                return Optional.of("Patrón bloqueado detectado: '" + pattern + "'");
            }
        }
        return Optional.empty();
    }

    public PolicyCheckResult checkToolPermissionAndArguments(String userRole, AgentTool tool, ToolCall call) {
        String normalizedRole = userRole == null ? "CUSTOMER" : userRole.toUpperCase();
        List<String> roleAllowed = policy.roleToolPermissions().getOrDefault(normalizedRole, List.of());

        if (!roleAllowed.contains(tool.name()) || !tool.allowedRoles().contains(normalizedRole)) {
            return PolicyCheckResult.deny("Acceso denegado (RBAC): el rol '" + normalizedRole
                    + "' no tiene permiso para ejecutar '" + tool.name() + "'.");
        }

        if ("issue_refund".equals(tool.name())) {
            try {
                JsonNode args = objectMapper.readTree(call.argumentsJson());
                BigDecimal amount = parseAmount(args.path("amount"));
                if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
                    return PolicyCheckResult.deny("Importe de reembolso inválido: debe ser > 0.");
                }
                if (amount.compareTo(policy.maxRefundHardLimit()) > 0) {
                    return PolicyCheckResult.deny("Importe " + amount + " EUR supera el límite duro de seguridad ("
                            + policy.maxRefundHardLimit() + " EUR).");
                }
            } catch (Exception e) {
                return PolicyCheckResult.deny("Argumentos JSON inválidos para issue_refund.");
            }
        }

        return PolicyCheckResult.ok();
    }

    public Optional<String> evaluateHitlRequirement(AgentTool tool, ToolCall call) {
        if (!policy.hitlRequiredTools().contains(tool.name()) && !tool.isSensitive()) {
            return Optional.empty();
        }
        if ("issue_refund".equals(tool.name())) {
            try {
                JsonNode args = objectMapper.readTree(call.argumentsJson());
                BigDecimal amount = parseAmount(args.path("amount"));
                if (amount != null && amount.compareTo(policy.maxRefundAutoApproveAmount()) > 0) {
                    return Optional.of("Reembolso de " + amount + " EUR supera el umbral de auto-aprobación ("
                            + policy.maxRefundAutoApproveAmount() + " EUR). Se requiere aprobación humana (HITL).");
                }
                return Optional.empty();
            } catch (Exception e) {
                return Optional.of("No se pudo evaluar el importe; se requiere revisión humana por precaución.");
            }
        }
        return Optional.of("La herramienta '" + tool.name() + "' está marcada como sensible y requiere aprobación humana.");
    }

    public static BigDecimal parseAmount(JsonNode amountNode) {
        if (amountNode == null || amountNode.isMissingNode() || amountNode.isNull()) {
            return null;
        }
        if (amountNode.isNumber()) {
            return amountNode.decimalValue();
        }
        if (amountNode.isTextual()) {
            String cleaned = amountNode.asText().trim().replace(",", ".").replaceAll("[^0-9.-]", "");
            if (cleaned.isEmpty()) {
                return null;
            }
            return new BigDecimal(cleaned);
        }
        return null;
    }
}
