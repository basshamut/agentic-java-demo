package com.demo.agentic.controller;

import com.demo.agentic.dto.StepTransitionLog;
import com.demo.agentic.dto.request.AgentRunRequest;
import com.demo.agentic.dto.request.HitlResumeRequest;
import com.demo.agentic.dto.request.TimeTravelRequest;
import com.demo.agentic.model.AgentState;
import com.demo.agentic.model.HumanDecision;
import com.demo.agentic.model.ModelProfile;
import com.demo.agentic.service.agent.AgentOrchestrator;
import com.demo.agentic.service.agent.PlannerJudgeService;
import com.demo.agentic.service.observability.AgentObservabilityService;
import com.demo.agentic.service.state.CheckpointService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * CAPA CONTROLLER · Endpoints REST del motor agéntico principal.
 * Solo recibe peticiones HTTP, valida lo básico y delega toda la lógica a la capa {@code service}.
 *
 * Cubre:
 * - Día 1 · Sesión 1: ejecución de agente con estado (FSM)
 * - Día 1 · Sesión 2: patrón Planner + Executor + Judge
 * - Día 1 · Sesión 3: pausas y reanudación Human-in-the-Loop (HITL)
 * - Día 2 · Sesión 2 y 4: Time Travel, checkpoints y trazas de transición
 */
@Tag(name = "Día 1 · Agente FSM, Planner+Judge y HITL")
@RestController
@RequestMapping("/api/agents")
public class AgentController {

    private final AgentOrchestrator orchestrator;
    private final PlannerJudgeService plannerJudgeService;
    private final CheckpointService checkpointService;
    private final AgentObservabilityService observability;

    public AgentController(
            AgentOrchestrator orchestrator,
            PlannerJudgeService plannerJudgeService,
            CheckpointService checkpointService,
            AgentObservabilityService observability
    ) {
        this.orchestrator = orchestrator;
        this.plannerJudgeService = plannerJudgeService;
        this.checkpointService = checkpointService;
        this.observability = observability;
    }

    @Operation(
            summary = "Ejecutar agente FSM con herramientas, memoria y guardrails (Día 1 · S1/S3)",
            description = "Inicia un hilo nuevo en la máquina de estados. Si intenta reembolsar > 50 EUR (ej. ORD-1001), se pausa en WAITING_APPROVAL."
    )
    @PostMapping("/run")
    public AgentState run(@RequestBody AgentRunRequest req) {
        if (req == null || req.prompt() == null || req.prompt().isBlank()) {
            throw new IllegalArgumentException("El campo 'prompt' es obligatorio y no puede estar vacío.");
        }
        String userId = req.userId() != null ? req.userId() : "CUST-01";
        String role = req.userRole() != null ? req.userRole() : "SUPPORT_AGENT";
        ModelProfile profile = req.modelProfile() != null ? req.modelProfile() : ModelProfile.FAST;
        return orchestrator.startNewRun(userId, role, req.prompt(), profile);
    }

    @Operation(
            summary = "Ejecutar flujo Planner + Executor + Judge (Día 1 · S2)",
            description = "Genera primero un plan estructurado, ejecuta el agente y evalúa el resultado con un Judge (test-time compute)."
    )
    @PostMapping("/planner-judge")
    public PlannerJudgeService.PlannerJudgeResult runPlannerJudge(@RequestBody AgentRunRequest req) {
        if (req == null || req.prompt() == null || req.prompt().isBlank()) {
            throw new IllegalArgumentException("El campo 'prompt' es obligatorio y no puede estar vacío.");
        }
        String userId = req.userId() != null ? req.userId() : "CUST-01";
        String role = req.userRole() != null ? req.userRole() : "SUPPORT_AGENT";
        ModelProfile profile = req.modelProfile() != null ? req.modelProfile() : ModelProfile.REASONING;
        return plannerJudgeService.runWithPlannerAndJudge(userId, role, req.prompt(), profile);
    }

    @Operation(
            summary = "Reanudar flujo pausado por Human-in-the-Loop (Día 1 · S3)",
            description = "Permite APPROVE, EDIT (modificando argumentos JSON) o REJECT (reinyectando feedback humano al agente)."
    )
    @PostMapping("/{threadId}/resume")
    public ResponseEntity<?> resume(
            @Parameter(description = "ID del hilo pausado en WAITING_APPROVAL", example = "thr-1234abcd")
            @PathVariable String threadId,
            @RequestBody HitlResumeRequest req
    ) {
        String action = req.action() == null ? "" : req.action().trim().toUpperCase();
        HumanDecision decision = switch (action) {
            case "APPROVE" -> new HumanDecision.Approve();
            case "EDIT" -> new HumanDecision.Edit(req.modifiedArgsJson());
            case "REJECT" -> new HumanDecision.Reject(req.reason() != null ? req.reason() : "Sin motivo especificado");
            default -> null;
        };
        if (decision == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "action debe ser APPROVE, EDIT o REJECT"));
        }
        return ResponseEntity.ok(orchestrator.resume(threadId, decision));
    }

    @Operation(
            summary = "Time Travel: bifurcar ejecución desde un paso histórico (Día 2 · S2)",
            description = "Recupera el checkpoint del paso N y crea una nueva rama de ejecución sin sobrescribir el historial original."
    )
    @PostMapping("/{threadId}/time-travel/{step}")
    public AgentState timeTravel(
            @Parameter(description = "ID del hilo original", example = "thr-1234abcd")
            @PathVariable String threadId,
            @Parameter(description = "Número de paso histórico", example = "1")
            @PathVariable int step,
            @RequestBody(required = false) TimeTravelRequest req
    ) {
        String override = req != null ? req.overrideInstruction() : null;
        ModelProfile profile = (req != null && req.modelProfile() != null) ? req.modelProfile() : ModelProfile.REASONING;
        return orchestrator.timeTravelFromStep(threadId, step, override, profile);
    }

    @Operation(
            summary = "Consultar historial completo de checkpoints de un hilo",
            description = "Devuelve todos los snapshots inmutables de AgentState persistidos en base de datos para ese threadId."
    )
    @GetMapping("/{threadId}/checkpoints")
    public List<AgentState> checkpoints(@PathVariable String threadId) {
        return checkpointService.findHistory(threadId);
    }

    @Operation(
            summary = "Consultar trazas de transición y estabilidad de KV Cache (Día 2 · S3/S4)",
            description = "Muestra cada transición, latencia, modelo usado, tokens estimados y prefixHash."
    )
    @GetMapping("/{threadId}/trace")
    public List<StepTransitionLog> trace(@PathVariable String threadId) {
        return observability.getTrace(threadId);
    }
}
