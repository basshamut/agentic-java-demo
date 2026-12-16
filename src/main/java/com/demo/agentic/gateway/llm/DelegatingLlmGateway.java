package com.demo.agentic.gateway.llm;

import com.demo.agentic.config.LlmProperties;
import com.demo.agentic.model.LlmResult;
import com.demo.agentic.model.ModelProfile;
import com.demo.agentic.model.AgentState;
import com.demo.agentic.tool.AgentTool;
import java.util.List;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

/**
 * Puerta de enlace principal que selecciona automáticamente entre Mock determinista
 * y OpenAI-compatible (OpenAI / OpenRouter / Ollama) según application.yml.
 */
@Primary
@Service
public class DelegatingLlmGateway implements LlmGateway {

    private final LlmProperties properties;
    private final LlmGateway mockGateway;
    private final LlmGateway openAiGateway;

    public DelegatingLlmGateway(
            LlmProperties properties,
            @Qualifier("mockLlmGateway") LlmGateway mockGateway,
            @Qualifier("openAiCompatibleLlmGateway") LlmGateway openAiGateway
    ) {
        this.properties = properties;
        this.mockGateway = mockGateway;
        this.openAiGateway = openAiGateway;
    }

    private LlmGateway active() {
        return properties.isOpenAiCompatible() ? openAiGateway : mockGateway;
    }

    @Override
    public LlmResult decideNextStep(AgentState state, List<AgentTool> tools, ModelProfile profile, String dynamicContext) {
        return active().decideNextStep(state, tools, profile, dynamicContext);
    }

    @Override
    public String completeStructured(String systemPrompt, String userPrompt, String jsonSchema, ModelProfile profile) {
        return active().completeStructured(systemPrompt, userPrompt, jsonSchema, profile);
    }

    @Override
    public String completeText(String systemPrompt, String userPrompt, ModelProfile profile) {
        return active().completeText(systemPrompt, userPrompt, profile);
    }
}
