package com.demo.agentic.model;

/**
 * Decisión de supervisión humana para reanudar un flujo pausado (equivalente a Command(resume=...) en LangGraph).
 * Día 1 · Sesión 3: Human-in-the-Loop (HITL).
 */
public sealed interface HumanDecision {

    record Approve() implements HumanDecision {
    }

    record Edit(String modifiedArgsJson) implements HumanDecision {
    }

    record Reject(String reason) implements HumanDecision {
    }
}
