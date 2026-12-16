package com.demo.agentic.llm;

import com.demo.agentic.core.model.AgentState;
import com.demo.agentic.tools.AgentTool;
import java.util.List;

/**
 * Abstracción del proveedor de LLM. Permite alternar entre Mock determinista (sin coste)
 * y cualquier API compatible con OpenAI (OpenAI, OpenRouter, Ollama, Novita, Nebius).
 */
public interface LlmGateway {

    LlmResult decideNextStep(AgentState state, List<AgentTool> tools, ModelProfile profile, String dynamicContext);

    String completeStructured(String systemPrompt, String userPrompt, String jsonSchema, ModelProfile profile);

    String completeText(String systemPrompt, String userPrompt, ModelProfile profile);
}
