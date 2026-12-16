package com.demo.agentic.tool.impl;

import com.demo.agentic.tool.AgentTool;
import com.demo.agentic.tool.ToolContext;
import com.demo.agentic.repository.SupportDomainStore;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;

@Component
public class SearchPolicyTool implements AgentTool {

    private final SupportDomainStore store;

    public SearchPolicyTool(SupportDomainStore store) {
        this.store = store;
    }

    @Override
    public String name() {
        return "search_policy";
    }

    @Override
    public String description() {
        return "Busca la política interna de soporte aplicable (reembolsos, envíos, productos dañados).";
    }

    @Override
    public String inputSchemaJson() {
        return """
                {"type":"object","properties":{"topic":{"type":"string","description":"Tema a consultar"}},"required":["topic"]}
                """.trim();
    }

    @Override
    public String execute(ToolContext context, JsonNode arguments) {
        String topic = arguments.path("topic").asText("refund");
        return store.searchPolicy(topic);
    }
}
