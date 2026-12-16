package com.demo.agentic.tools;

import com.demo.agentic.domain.SupportDomainStore;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

@Component
public class LookupOrderTool implements AgentTool {

    private final SupportDomainStore store;
    private final ObjectMapper objectMapper;

    public LookupOrderTool(SupportDomainStore store, ObjectMapper objectMapper) {
        this.store = store;
        this.objectMapper = objectMapper;
    }

    @Override
    public String name() {
        return "lookup_order";
    }

    @Override
    public String description() {
        return "Consulta los detalles de un pedido por su identificador (ej. ORD-1001).";
    }

    @Override
    public String inputSchemaJson() {
        return """
                {"type":"object","properties":{"orderId":{"type":"string","description":"ID del pedido, p.ej. ORD-1001"}},"required":["orderId"]}
                """.trim();
    }

    @Override
    public String execute(ToolContext context, JsonNode arguments) {
        String orderId = arguments.path("orderId").asText("");
        return store.findOrder(orderId)
                .map(order -> {
                    try {
                        return objectMapper.writeValueAsString(order);
                    } catch (Exception e) {
                        return "{\"error\":\"No se pudo serializar el pedido\"}";
                    }
                })
                .orElse("{\"error\":\"Pedido no encontrado: " + orderId + "\"}");
    }
}
