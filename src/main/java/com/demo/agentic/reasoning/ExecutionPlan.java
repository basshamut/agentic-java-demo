package com.demo.agentic.reasoning;

import java.util.List;
import java.util.Objects;

public record ExecutionPlan(
        String goal,
        List<String> steps,
        String riskLevel
) {
    public ExecutionPlan {
        goal = (goal == null || goal.isBlank()) ? "Resolver la solicitud de soporte" : goal;
        steps = steps == null ? List.of() : steps.stream().filter(Objects::nonNull).toList();
        riskLevel = (riskLevel == null || riskLevel.isBlank()) ? "MEDIUM" : riskLevel;
    }
}
