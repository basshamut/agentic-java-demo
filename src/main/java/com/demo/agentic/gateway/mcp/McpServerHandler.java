package com.demo.agentic.gateway.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

/**
 * Implementación didáctica del protocolo Model Context Protocol (MCP) sobre JSON-RPC 2.0
 * (Día 2 · Sesión 1: MCP-driven communication).
 * Soporta los métodos estándar: initialize, tools/list y tools/call.
 */
@Service
public class McpServerHandler {

    private final ObjectMapper objectMapper;

    public McpServerHandler(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public Map<String, Object> handleJsonRpc(JsonNode request) {
        Object id = request.has("id") ? request.get("id").asText() : "1";
        String method = request.path("method").asText("");
        JsonNode params = request.path("params");

        return switch (method) {
            case "initialize" -> success(id, Map.of(
                    "protocolVersion", "2024-11-05",
                    "serverInfo", Map.of("name", "support-logistics-mcp", "version", "1.0.0"),
                    "capabilities", Map.of("tools", Map.of("listChanged", false))
            ));
            case "tools/list" -> success(id, Map.of(
                    "tools", List.of(
                            Map.of(
                                    "name", "check_carrier_status",
                                    "description", "Consulta el estado en tiempo real del paquete en el transportista externo.",
                                    "inputSchema", Map.of(
                                            "type", "object",
                                            "properties", Map.of("trackingId", Map.of("type", "string")),
                                            "required", List.of("trackingId")
                                    )
                            )
                    )
            ));
            case "tools/call" -> handleToolCall(id, params);
            default -> error(id, -32601, "Método MCP no soportado: " + method);
        };
    }

    private Map<String, Object> handleToolCall(Object id, JsonNode params) {
        String toolName = params.path("name").asText("");
        JsonNode args = params.path("arguments");

        if ("check_carrier_status".equals(toolName)) {
            String trackingId = args.path("trackingId").asText("TRK-UNKNOWN");
            Map<String, Object> carrierData = switch (trackingId.toUpperCase()) {
                case "TRK-9001" -> Map.of(
                        "trackingId", "TRK-9001",
                        "carrier", "ExpressLogistics EU",
                        "status", "STUCK_IN_HUB",
                        "delayDays", 6,
                        "lastLocation", "Hub Madrid Sur",
                        "recommendation", "Elegible para compensación o reembolso por retraso"
                );
                case "TRK-9002" -> Map.of(
                        "trackingId", "TRK-9002",
                        "carrier", "ExpressLogistics EU",
                        "status", "DELIVERED_WITH_DAMAGE_REPORT",
                        "delayDays", 0,
                        "lastLocation", "Domicilio cliente",
                        "recommendation", "Incidencia de paquete golpeado confirmada por transportista"
                );
                default -> Map.of(
                        "trackingId", trackingId,
                        "carrier", "ExpressLogistics EU",
                        "status", "IN_TRANSIT",
                        "delayDays", 0,
                        "lastLocation", "Centro de distribución"
                );
            };
            try {
                String jsonPayload = objectMapper.writeValueAsString(carrierData);
                return success(id, Map.of(
                        "content", List.of(Map.of("type", "text", "text", jsonPayload)),
                        "isError", false
                ));
            } catch (Exception e) {
                return error(id, -32603, "Error serializando respuesta MCP");
            }
        }

        return error(id, -32602, "Herramienta MCP desconocida: " + toolName);
    }

    private Map<String, Object> success(Object id, Object result) {
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("jsonrpc", "2.0");
        resp.put("id", id);
        resp.put("result", result);
        return resp;
    }

    private Map<String, Object> error(Object id, int code, String message) {
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("jsonrpc", "2.0");
        resp.put("id", id);
        resp.put("error", Map.of("code", code, "message", message));
        return resp;
    }
}
