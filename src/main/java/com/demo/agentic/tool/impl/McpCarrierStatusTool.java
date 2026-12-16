package com.demo.agentic.tool.impl;

import com.demo.agentic.gateway.mcp.McpServerHandler;
import com.demo.agentic.tool.ToolRegistry;
import com.demo.agentic.tool.AgentTool;
import com.demo.agentic.tool.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Adaptador que expone una herramienta remota MCP como un AgentTool gobernado por nuestro ToolRegistry
 * (con RBAC, observabilidad y trazabilidad idénticos a las herramientas locales).
 */
@Component
public class McpCarrierStatusTool implements AgentTool {

    private final McpServerHandler mcpServerHandler;
    private final ObjectMapper objectMapper;

    public McpCarrierStatusTool(McpServerHandler mcpServerHandler, ObjectMapper objectMapper) {
        this.mcpServerHandler = mcpServerHandler;
        this.objectMapper = objectMapper;
    }

    @Override
    public String name() {
        return "mcp_check_carrier_status";
    }

    @Override
    public String description() {
        return "Consulta vía MCP el estado en tiempo real del paquete en el transportista externo.";
    }

    @Override
    public String inputSchemaJson() {
        return """
                {"type":"object","properties":{"trackingId":{"type":"string","description":"Código de seguimiento (ej. TRK-9001)"}},"required":["trackingId"]}
                """.trim();
    }

    @Override
    public Set<String> allowedRoles() {
        return Set.of("SUPPORT_AGENT", "SUPERVISOR");
    }

    @Override
    public String execute(ToolContext context, JsonNode arguments) {
        try {
            Map<String, Object> rpcRequest = Map.of(
                    "jsonrpc", "2.0",
                    "id", "mcp-" + context.threadId() + "-" + context.step(),
                    "method", "tools/call",
                    "params", Map.of(
                            "name", "check_carrier_status",
                            "arguments", Map.of("trackingId", arguments.path("trackingId").asText("TRK-9001"))
                    )
            );
            JsonNode reqNode = objectMapper.valueToTree(rpcRequest);
            Map<String, Object> response = mcpServerHandler.handleJsonRpc(reqNode);
            JsonNode respNode = objectMapper.valueToTree(response);
            return respNode.path("result").path("content").path(0).path("text").asText("{\"error\":\"Sin respuesta MCP\"}");
        } catch (Exception e) {
            return "{\"error\":\"Error invocando servidor MCP: " + e.getMessage() + "\"}";
        }
    }
}
