package com.demo.agentic.dto;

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
