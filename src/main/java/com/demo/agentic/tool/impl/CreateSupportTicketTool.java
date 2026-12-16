package com.demo.agentic.tool.impl;

import com.demo.agentic.tool.AgentTool;
import com.demo.agentic.tool.ToolContext;
import com.demo.agentic.repository.SupportDomainStore;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

@Component
public class CreateSupportTicketTool implements AgentTool {

    private final SupportDomainStore store;
    private final ObjectMapper objectMapper;

    public CreateSupportTicketTool(SupportDomainStore store, ObjectMapper objectMapper) {
        this.store = store;
        this.objectMapper = objectMapper;
    }

    @Override
    public String name() {
        return "create_support_ticket";
    }

    @Override
    public String description() {
        return "Crea un ticket de soporte vinculado a un pedido.";
    }

    @Override
    public String inputSchemaJson() {
        return """
                {"type":"object","properties":{"orderId":{"type":"string"},"summary":{"type":"string"},"priority":{"type":"string","enum":["LOW","MEDIUM","HIGH","URGENT"]}},"required":["orderId","summary"]}
                """.trim();
    }

    @Override
    public String execute(ToolContext context, JsonNode arguments) {
        String orderId = arguments.path("orderId").asText("UNKNOWN");
        String summary = arguments.path("summary").asText("Incidencia reportada");
        String priority = arguments.path("priority").asText("MEDIUM");
        var ticket = store.createTicket(orderId, context.userId(), summary, priority);
        try {
            return objectMapper.writeValueAsString(ticket);
        } catch (Exception e) {
            return "{\"ticketId\":\"" + ticket.ticketId() + "\"}";
        }
    }
}
