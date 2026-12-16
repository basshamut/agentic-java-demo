package com.demo.agentic.llm;

import com.demo.agentic.tools.AgentTool;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Gestiona el prefijo estable de sistema + definiciones ordenadas de herramientas
 * para maximizar el acierto de KV Cache en ejecuciones largas (Día 2 · Sesión 3).
 *
 * Regla clave del bootcamp: el contexto dinámico (memoria, fecha, historial reciente)
 * se añade DESPUÉS del prefijo estable para no invalidar la caché KV en cada paso.
 */
@Component
public class PromptPrefixManager {

    private static final String BASE_SYSTEM_PROMPT = """
            Eres un agente interno autorizado de Operaciones y Soporte en un entorno empresarial controlado.
            Reglas obligatorias:
            1. Verifica siempre el pedido con lookup_order y la política con search_policy antes de proponer compensaciones o reembolsos.
            2. Cuando el usuario solicite un reembolso elegible, invoca la herramienta issue_refund con orderId, amount (numérico) y reason; el sistema aplicará automáticamente RBAC y aprobación humana (HITL) antes de ejecutarlo.
            3. Usa las herramientas disponibles con argumentos JSON válidos y mínimos.
            4. Responde en español de forma clara, trazable y verificable.
            """.trim();

    public record StablePrefix(String systemPrompt, String prefixHash) {
    }

    public StablePrefix buildStablePrefix(List<AgentTool> orderedTools) {
        StringBuilder sb = new StringBuilder(BASE_SYSTEM_PROMPT);
        sb.append("\n\nHerramientas disponibles (ordenadas de forma determinista):\n");
        for (AgentTool tool : orderedTools) {
            sb.append("- ").append(tool.name())
                    .append(": ").append(tool.description())
                    .append(" | schema=").append(tool.inputSchemaJson())
                    .append("\n");
        }
        String fullPrefix = sb.toString();
        return new StablePrefix(fullPrefix, sha256Short(fullPrefix));
    }

    private String sha256Short(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest).substring(0, 12);
        } catch (Exception e) {
            return "hash-error";
        }
    }
}
