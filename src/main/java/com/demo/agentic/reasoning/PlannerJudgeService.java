package com.demo.agentic.reasoning;

import com.demo.agentic.core.model.AgentState;
import com.demo.agentic.core.orchestrator.AgentOrchestrator;
import com.demo.agentic.llm.LlmGateway;
import com.demo.agentic.llm.ModelProfile;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * Patrón Planner + Executor + Judge (Día 1 · Sesión 2: Making the agent smarter).
 * Aplica cómputo en tiempo de test (test-time compute):
 * 1) Un Planner (perfil REASONING) descompone la tarea en pasos explícitos y evalúa riesgo.
 * 2) El Executor (AgentOrchestrator) ejecuta el plan con herramientas y guardrails.
 * 3) Un Judge evalúa la calidad y evidencia de la salida final.
 */
@Service
public class PlannerJudgeService {

    public record PlannerJudgeResult(
            ExecutionPlan plan,
            AgentState executionState,
            JudgeEvaluation evaluation,
            long totalLatencyMs
    ) {
    }

    private final LlmGateway llmGateway;
    private final AgentOrchestrator orchestrator;
    private final ObjectMapper objectMapper;

    public PlannerJudgeService(LlmGateway llmGateway, AgentOrchestrator orchestrator, ObjectMapper objectMapper) {
        this.llmGateway = llmGateway;
        this.orchestrator = orchestrator;
        this.objectMapper = objectMapper;
    }

    public PlannerJudgeResult runWithPlannerAndJudge(String userId, String userRole, String userInput, ModelProfile plannerProfile) {
        long start = System.nanoTime();

        // Fase 1: Planner
        String planJson = llmGateway.completeStructured(
                "Eres un planificador de operaciones de soporte. Descompón la tarea en pasos verificables.",
                userInput,
                "{\"type\":\"object\",\"properties\":{\"goal\":{\"type\":\"string\"},\"steps\":{\"type\":\"array\",\"items\":{\"type\":\"string\"}},\"riskLevel\":{\"type\":\"string\"}}}",
                plannerProfile
        );
        ExecutionPlan plan = parsePlan(planJson);

        // Fase 2: Executor (FSM determinista con herramientas)
        String enrichedPrompt = userInput + "\n[PLAN A SEGUIR]: " + String.join(" | ", plan.steps());
        AgentState state = orchestrator.startNewRun(userId, userRole, enrichedPrompt, plannerProfile);

        // Fase 3: Judge
        String outputToJudge = state.finalOutput() != null
                ? state.finalOutput()
                : "Flujo pausado en estado " + state.status() + " esperando aprobación humana para " + state.pendingApproval();
        String judgeJson = llmGateway.completeStructured(
                "Eres un juez evaluador de calidad de soporte. Evalúa precisión, evidencia y cumplimiento de políticas.",
                "Solicitud original: " + userInput + "\nRespuesta/Estado del agente: " + outputToJudge,
                "{\"type\":\"object\",\"properties\":{\"approved\":{\"type\":\"boolean\"},\"score\":{\"type\":\"integer\"},\"feedback\":{\"type\":\"string\"},\"revisionNeeded\":{\"type\":\"boolean\"}}}",
                ModelProfile.REASONING
        );
        JudgeEvaluation evaluation = parseEvaluation(judgeJson);

        long totalMs = Math.max(1, (System.nanoTime() - start) / 1_000_000);
        return new PlannerJudgeResult(plan, state, evaluation, totalMs);
    }

    private ExecutionPlan parsePlan(String json) {
        try {
            return objectMapper.readValue(json, ExecutionPlan.class);
        } catch (Exception e) {
            return new ExecutionPlan("Resolver solicitud", List.of("Consultar pedido", "Validar política", "Responder"), "MEDIUM");
        }
    }

    private JudgeEvaluation parseEvaluation(String json) {
        try {
            return objectMapper.readValue(json, JudgeEvaluation.class);
        } catch (Exception e) {
            return new JudgeEvaluation(true, 8, "Evaluación por defecto aplicada.", false);
        }
    }
}
