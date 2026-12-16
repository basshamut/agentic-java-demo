package com.demo.agentic.config;

import com.demo.agentic.model.ModelProfile;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "agentic.llm")
public record LlmProperties(
        String provider,
        String baseUrl,
        String apiKey,
        String fastModel,
        String reasoningModel,
        String extractionModel,
        boolean thinkingEnabled,
        int timeoutSeconds
) {
    public String resolveModel(ModelProfile profile) {
        return switch (profile) {
            case FAST -> fastModel;
            case REASONING -> reasoningModel;
            case EXTRACTION -> extractionModel;
        };
    }

    public boolean isOpenAiCompatible() {
        return "openai-compatible".equalsIgnoreCase(provider);
    }
}
