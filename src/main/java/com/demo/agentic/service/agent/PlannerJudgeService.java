package com.demo.agentic.service.agent;

import com.demo.agentic.dto.ExecutionPlan;
import com.demo.agentic.dto.JudgeEvaluation;
import com.demo.agentic.model.AgentState;
import com.demo.agentic.gateway.llm.LlmGateway;
import com.demo.agentic.model.ModelProfile;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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

    private static final Logger log = LoggerFactory.getLogger(PlannerJudgeService.class);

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
        log.info("=== [PLANNER-JUDGE] Fase 1/3 (Planner) | profile={} | prompt=\"{}\"", plannerProfile, userInput);
        String planJson = llmGateway.completeStructured(
                "Eres un planificador de operaciones de soporte. Descompón la tarea en pasos verificables. "
                        + "Usa exactamente estas claves JSON: goal (string), steps (array de strings), riskLevel (LOW|MEDIUM|HIGH).",
                userInput,
                """
                {"goal":"Objetivo claro","steps":["Paso 1: consultar pedido","Paso 2: consultar política","Paso 3: actuar"],"riskLevel":"HIGH"}
                """.trim(),
                plannerProfile
        );
        ExecutionPlan plan = parsePlan(planJson);
        log.info("=== [PLANNER-JUDGE] Plan listo | riskLevel={} | steps={}", plan.riskLevel(), plan.steps());

        // Fase 2: Executor (FSM determinista con herramientas)
        log.info("=== [PLANNER-JUDGE] Fase 2/3 (Executor) iniciando FSM...");
        List<String> steps = plan.steps().isEmpty()
                ? List.of("Consultar pedido", "Validar política aplicable", "Ejecutar acción gobernada")
                : plan.steps();
        String enrichedPrompt = userInput + "\n[PLAN A SEGUIR]: " + String.join(" | ", steps);
        AgentState state = orchestrator.startNewRun(userId, userRole, enrichedPrompt, plannerProfile);

        // Fase 3: Judge
        log.info("=== [PLANNER-JUDGE] Fase 3/3 (Judge) evaluando resultado de thread={} (status={})...",
                state.threadId(), state.status());
        String outputToJudge = state.finalOutput() != null
                ? state.finalOutput()
                : "Flujo pausado en estado " + state.status() + " esperando aprobación humana para " + state.pendingApproval();
        String judgeJson = llmGateway.completeStructured(
                "Eres un juez evaluador de calidad de soporte. Evalúa precisión, evidencia y cumplimiento de políticas. "
                        + "Usa exactamente estas claves JSON: approved (boolean), score (entero 1-10), feedback (string), revisionNeeded (boolean).",
                "Solicitud original: " + userInput + "\nRespuesta/Estado del agente: " + outputToJudge,
                """
                {"approved":true,"score":8,"feedback":"Respuesta verificada con evidencia","revisionNeeded":false}
                """.trim(),
                ModelProfile.REASONING
        );
        JudgeEvaluation evaluation = parseEvaluation(judgeJson);

        long totalMs = Math.max(1, (System.nanoTime() - start) / 1_000_000);
        log.info("=== [PLANNER-JUDGE] Completado en {} ms | score={} | approved={}",
                totalMs, evaluation.score(), evaluation.approved());
        return new PlannerJudgeResult(plan, state, evaluation, totalMs);
    }

    private ExecutionPlan parsePlan(String json) {
        try {
            JsonNode root = objectMapper.readTree(json);
            String goal = root.path("goal").asText(root.path("objetivo").asText("Resolver solicitud de soporte"));
            String risk = root.path("riskLevel").asText(root.path("risk_level").asText("MEDIUM"));
            List<String> steps = new ArrayList<>();
            JsonNode stepsNode = root.has("steps") ? root.get("steps") : root.get("pasos");
            if (stepsNode != null && stepsNode.isArray()) {
                for (JsonNode item : stepsNode) {
                    steps.add(item.isTextual() ? item.asText() : item.toString());
                }
            }
            if (steps.isEmpty()) {
                steps = List.of("1. Consultar pedido", "2. Verificar política aplicable", "3. Ejecutar resolución");
            }
            return new ExecutionPlan(goal, steps, risk);
        } catch (Exception e) {
            return new ExecutionPlan(
                    "Resolver solicitud de soporte",
                    List.of("1. Consultar pedido", "2. Validar política", "3. Responder o solicitar aprobación HITL"),
                    "MEDIUM"
            );
        }
    }

    private JudgeEvaluation parseEvaluation(String json) {
        try {
            JsonNode root = objectMapper.readTree(json);
            boolean approved = root.path("approved").asBoolean(true);
            int score = root.path("score").asInt(approved ? 8 : 5);
            String feedback = root.path("feedback").asText("Evaluación generada.");
            boolean revisionNeeded = root.path("revisionNeeded").asBoolean(!approved);
            return new JudgeEvaluation(approved, score, feedback, revisionNeeded);
        } catch (Exception e) {
            return new JudgeEvaluation(true, 8, "Evaluación por defecto aplicada (salida no estructurada del juez).", false);
        }
    }
}
