package com.demo.agentic.security;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Políticas de seguridad tipadas en application.yml (equivalente a OmegaConf en el bootcamp).
 * Día 2 · Sesión 5: Security, guardrails, and secure execution environments.
 */
@ConfigurationProperties(prefix = "agentic.security")
public record SecurityPolicyProperties(
        int maxSteps,
        BigDecimal maxRefundAutoApproveAmount,
        BigDecimal maxRefundHardLimit,
        List<String> hitlRequiredTools,
        List<String> blockedPromptPatterns,
        Map<String, List<String>> roleToolPermissions
) {
    public SecurityPolicyProperties {
        hitlRequiredTools = hitlRequiredTools == null ? List.of() : List.copyOf(hitlRequiredTools);
        blockedPromptPatterns = blockedPromptPatterns == null ? List.of() : List.copyOf(blockedPromptPatterns);
        roleToolPermissions = roleToolPermissions == null ? Map.of() : Map.copyOf(roleToolPermissions);
    }
}
