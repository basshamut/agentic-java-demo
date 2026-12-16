package com.demo.agentic.reasoning;

import java.util.List;

public record ExecutionPlan(
        String goal,
        List<String> steps,
        String riskLevel
) {
}
