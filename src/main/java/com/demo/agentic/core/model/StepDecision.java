package com.demo.agentic.core.model;

import java.util.List;

/**
 * Transiciones tipadas de la máquina de estados (equivalente a Conditional Edges en LangGraph).
 */
public sealed interface StepDecision {

    record ExecuteTools(String reasoning, List<ToolCall> calls) implements StepDecision {
        public ExecuteTools {
            calls = calls == null ? List.of() : List.copyOf(calls);
        }
    }

    record RequestHumanApproval(String reasoning, PendingToolCall pendingCall) implements StepDecision {
    }

    record Finish(String answer, String reasoning) implements StepDecision {
    }
}
