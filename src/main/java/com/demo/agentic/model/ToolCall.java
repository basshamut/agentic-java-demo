package com.demo.agentic.model;

/**
 * Representa una invocación a herramienta solicitada por el LLM.
 */
public record ToolCall(
        String id,
        String name,
        String argumentsJson
) {
}
