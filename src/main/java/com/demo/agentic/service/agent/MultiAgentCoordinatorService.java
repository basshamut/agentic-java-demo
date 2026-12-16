package com.demo.agentic.service.agent;

import com.demo.agentic.dto.SpecialistResult;
import com.demo.agentic.model.Message;
import com.demo.agentic.service.state.BlackboardService;
import com.demo.agentic.model.AgentState;
import com.demo.agentic.model.ModelProfile;
import com.demo.agentic.tool.AgentTool;
import com.demo.agentic.tool.ToolRegistry;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Service;

/**
 * Implementación de topologías Multi-Agente y patrones de comunicación (Día 1 · Sesiones 4 y 5):
 * 1) Supervisor / Delegación Jerárquica (Message Passing con contextos aislados).
 * 2) Blackboard / Memoria Compartida (PostgreSQL/H2 con bloqueo optimista @Version).
 * 3) Swarm / Exploración Paralela (Java 21 Virtual Threads con timeout estricto).
 */
@Service
public class MultiAgentCoordinatorService {

    public record SupervisorReport(
            String pattern,
            String caseSummary,
            List<SpecialistResult> specialistResults,
            long totalLatencyMs
    ) {
    }

    public record SwarmReport(
            String pattern,
            List<SpecialistResult> parallelFindings,
            String consolidatedRecommendation,
            long totalLatencyMs
    ) {
    }

    private final AgentOrchestrator orchestrator;
    private final ToolRegistry toolRegistry;
    private final BlackboardService blackboardService;

    public MultiAgentCoordinatorService(
            AgentOrchestrator orchestrator,
            ToolRegistry toolRegistry,
            BlackboardService blackboardService
    ) {
        this.orchestrator = orchestrator;
        this.toolRegistry = toolRegistry;
        this.blackboardService = blackboardService;
    }

    /**
     * Patrón 1: Supervisor + Especialistas con paso de mensajes (Message Passing).
     * Cada especialista corre con su propio AgentState aislado y únicamente las herramientas de su dominio.
     */
    public SupervisorReport runSupervisorWorkflow(String userId, String userRole, String userRequest) {
        long start = System.nanoTime();
        List<SpecialistResult> results = new ArrayList<>();

        // Especialista 1: Pedidos y Logística (solo lookup_order + mcp_check_carrier_status)
        List<AgentTool> orderTools = toolsByNames("lookup_order", "mcp_check_carrier_status");
        AgentState orderState = orchestrator.runScoped(
                userId, userRole,
                "Verifica el estado del pedido y del envío para: " + userRequest,
                ModelProfile.FAST,
                orderTools
        );
        results.add(toSpecialistResult("OrderSpecialist", orderState));

        // Especialista 2: Políticas de Soporte (solo search_policy)
        List<AgentTool> policyTools = toolsByNames("search_policy");
        AgentState policyState = orchestrator.runScoped(
                userId, userRole,
                "Determina la política aplicable a esta incidencia: " + userRequest,
                ModelProfile.FAST,
                policyTools
        );
        results.add(toSpecialistResult("PolicySpecialist", policyState));

        // Especialista 3: Operaciones / Resolución (solo create_support_ticket e issue_refund)
        List<AgentTool> opsTools = toolsByNames("create_support_ticket", "issue_refund");
        String handoffPrompt = "Solicitud original: " + userRequest
                + "\nResumen OrderSpecialist: " + truncate(orderState.finalOutput(), 280)
                + "\nResumen PolicySpecialist: " + truncate(policyState.finalOutput(), 280);
        AgentState opsState = orchestrator.runScoped(
                userId, userRole,
                handoffPrompt,
                ModelProfile.REASONING,
                opsTools
        );
        results.add(toSpecialistResult("OperationsSpecialist", opsState));

        String consolidated = "Supervisor completado con 3 especialistas aislados. "
                + "Estado final de operaciones: " + opsState.status()
                + (opsState.pendingApproval() != null ? " (HITL pendiente: " + opsState.pendingApproval().toolName() + ", threadId=" + opsState.threadId() + ")" : "");

        long latencyMs = Math.max(1, (System.nanoTime() - start) / 1_000_000);
        return new SupervisorReport("SUPERVISOR_MESSAGE_PASSING", consolidated, results, latencyMs);
    }

    /**
     * Patrón 2: Blackboard (Memoria Compartida con @Version optimista).
     * Los especialistas leen y escriben secciones estructuradas sobre un mismo caso persistido.
     */
    public BlackboardService.BlackboardView runBlackboardWorkflow(String userId, String userRole, String userRequest) {
        String caseId = "BB-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        blackboardService.openCase(caseId, 3, userRequest);

        // Ronda 1: OrderSpecialist publica hallazgos en el tablero
        AgentState orderState = orchestrator.runScoped(
                userId, userRole, userRequest, ModelProfile.FAST, toolsByNames("lookup_order"));
        blackboardService.contribute(caseId, "order_findings", orderState.finalOutput(), false);

        // Ronda 2: PolicySpecialist lee el problema y añade las reglas aplicables
        AgentState policyState = orchestrator.runScoped(
                userId, userRole, userRequest, ModelProfile.FAST, toolsByNames("search_policy"));
        blackboardService.contribute(caseId, "policy_findings", policyState.finalOutput(), false);

        // Ronda 3: Synthesizer cierra el caso en el tablero compartido
        String conclusion = "Caso consolidado sobre Blackboard con verificación de pedido y política.";
        return blackboardService.contribute(caseId, "final_decision", conclusion, true);
    }

    /**
     * Patrón 3: Swarm (Exploración Paralela) usando Java 21 Virtual Threads.
     * Lanza N especialistas en paralelo sin bloquear hilos del SO y consolida con timeout estricto.
     */
    public SwarmReport runSwarmParallelExploration(String userId, String userRole, String userRequest) {
        long start = System.nanoTime();

        List<Callable<SpecialistResult>> tasks = List.of(
                () -> toSpecialistResult("Swarm-OrderWorker",
                        orchestrator.runScoped(userId, userRole, userRequest, ModelProfile.FAST, toolsByNames("lookup_order"))),
                () -> toSpecialistResult("Swarm-PolicyWorker",
                        orchestrator.runScoped(userId, userRole, userRequest, ModelProfile.FAST, toolsByNames("search_policy"))),
                () -> toSpecialistResult("Swarm-McpLogisticsWorker",
                        orchestrator.runScoped(userId, userRole, "Consulta estado de envío MCP para: " + userRequest,
                                ModelProfile.FAST, toolsByNames("mcp_check_carrier_status")))
        );

        List<SpecialistResult> findings = new ArrayList<>();
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<SpecialistResult>> futures = executor.invokeAll(tasks, 15, TimeUnit.SECONDS);
            for (Future<SpecialistResult> f : futures) {
                if (f.isDone() && !f.isCancelled()) {
                    findings.add(f.get());
                }
            }
        } catch (Exception e) {
            throw new IllegalStateException("Error ejecutando exploración paralela Swarm con Virtual Threads", e);
        }

        long latencyMs = Math.max(1, (System.nanoTime() - start) / 1_000_000);
        String recommendation = "Exploración Swarm completada en paralelo (" + findings.size()
                + " workers sobre Virtual Threads en " + latencyMs + " ms). Listo para decisión final.";
        return new SwarmReport("SWARM_VIRTUAL_THREADS", findings, recommendation, latencyMs);
    }

    private List<AgentTool> toolsByNames(String... names) {
        List<AgentTool> result = new ArrayList<>();
        for (String n : names) {
            toolRegistry.findByName(n).ifPresent(result::add);
        }
        return result;
    }

    private SpecialistResult toSpecialistResult(String name, AgentState state) {
        String summary = state.finalOutput() != null
                ? state.finalOutput()
                : "Pausado en " + state.status() + " pendiente de aprobación: " + state.pendingApproval();
        return new SpecialistResult(name, state.threadId(), state.status(), summary, state.step());
    }

    private String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max) + "...";
    }
}
