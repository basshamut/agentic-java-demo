package com.demo.agentic.gateway.llm;

import com.demo.agentic.model.LlmResult;
import com.demo.agentic.model.ModelProfile;
import com.demo.agentic.model.AgentState;
import com.demo.agentic.tool.AgentTool;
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
