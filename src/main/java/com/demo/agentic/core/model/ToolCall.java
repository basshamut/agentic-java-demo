package com.demo.agentic.core.model;

/**
 * Representa una invocación a herramienta solicitada por el LLM.
 */
public record ToolCall(
        String id,
        String name,
        String argumentsJson
) {
}
