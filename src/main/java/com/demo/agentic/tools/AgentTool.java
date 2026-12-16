package com.demo.agentic.tools;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Set;

/**
 * Contrato estándar para herramientas registradas en el agente (equivalente a ToolNode en LangGraph).
 */
public interface AgentTool {

    String name();

    String description();

    String inputSchemaJson();

    default boolean isSensitive() {
        return false;
    }

    default Set<String> allowedRoles() {
        return Set.of("CUSTOMER", "SUPPORT_AGENT", "SUPERVISOR");
    }

    String execute(ToolContext context, JsonNode arguments);
}
