package com.demo.agentic.reasoning;

public record JudgeEvaluation(
        boolean approved,
        int score,
        String feedback,
        boolean revisionNeeded
) {
    public JudgeEvaluation {
        feedback = (feedback == null || feedback.isBlank()) ? "Evaluación completada." : feedback;
    }
}
