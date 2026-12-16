package com.demo.agentic.model;


public record LlmResult(
        StepDecision decision,
        String modelUsed,
        ModelProfile profile,
        String prefixHash,
        long latencyMs,
        int estimatedTokens
) {
}
