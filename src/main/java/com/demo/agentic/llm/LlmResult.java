package com.demo.agentic.llm;

import com.demo.agentic.core.model.StepDecision;

public record LlmResult(
        StepDecision decision,
        String modelUsed,
        ModelProfile profile,
        String prefixHash,
        long latencyMs,
        int estimatedTokens
) {
}
