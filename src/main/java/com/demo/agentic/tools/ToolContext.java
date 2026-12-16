package com.demo.agentic.tools;

/**
 * Contexto de ejecución propagado a cada herramienta para aplicar principio de mínimo privilegio
 * y trazabilidad por usuario/hilo (Día 2 · Sesión 5).
 */
public record ToolContext(
        String threadId,
        String userId,
        String userRole,
        int step
) {
}
