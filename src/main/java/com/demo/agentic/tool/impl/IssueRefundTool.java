package com.demo.agentic.tool.impl;

import com.demo.agentic.tool.AgentTool;
import com.demo.agentic.tool.ToolContext;
import com.demo.agentic.repository.SupportDomainStore;
import com.demo.agentic.service.governance.GuardrailService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Herramienta sensible con impacto financiero: protegida por RBAC y Human-in-the-Loop (HITL).
 */
@Component
public class IssueRefundTool implements AgentTool {

    private final SupportDomainStore store;
    private final ObjectMapper objectMapper;

    public IssueRefundTool(SupportDomainStore store, ObjectMapper objectMapper) {
        this.store = store;
        this.objectMapper = objectMapper;
    }

    @Override
    public String name() {
        return "issue_refund";
    }

    @Override
    public String description() {
        return "Emite un reembolso económico para un pedido. Requiere rol autorizado y aprobación humana si supera el umbral.";
    }

    @Override
    public String inputSchemaJson() {
        return """
                {"type":"object","properties":{"orderId":{"type":"string"},"amount":{"type":"number"},"reason":{"type":"string"}},"required":["orderId","amount","reason"]}
                """.trim();
    }

    @Override
    public boolean isSensitive() {
        return true;
    }

    @Override
    public Set<String> allowedRoles() {
        return Set.of("SUPPORT_AGENT", "SUPERVISOR");
    }

    @Override
    public String execute(ToolContext context, JsonNode arguments) {
        String orderId = arguments.path("orderId").asText("");
        BigDecimal amount = GuardrailService.parseAmount(arguments.path("amount"));
        if (amount == null) {
            return "{\"error\":\"Importe de reembolso inválido\"}";
        }
        String reason = arguments.path("reason").asText("Solicitud de reembolso");
        var refund = store.recordRefund(orderId, amount, reason, context.userId());
        try {
            return objectMapper.writeValueAsString(refund);
        } catch (Exception e) {
            return "{\"refundId\":\"" + refund.refundId() + "\"}";
        }
    }
}
