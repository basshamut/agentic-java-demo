package com.demo.agentic;

import static org.assertj.core.api.Assertions.assertThat;

import com.demo.agentic.checkpoint.CheckpointService;
import com.demo.agentic.core.model.AgentState;
import com.demo.agentic.core.model.AgentStatus;
import com.demo.agentic.core.orchestrator.AgentOrchestrator;
import com.demo.agentic.hitl.HumanDecision;
import com.demo.agentic.llm.ModelProfile;
import com.demo.agentic.multiagent.MultiAgentCoordinatorService;
import com.demo.agentic.reasoning.PlannerJudgeService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

/**
 * Tests integrales del Día 1 del bootcamp:
 * - Sesión 1: Máquina de estados determinista + herramientas
 * - Sesión 2: Planner + Judge
 * - Sesión 3: Human-in-the-Loop (Approve, Edit, Reject) + Checkpoints
 * - Sesiones 4 y 5: Multi-Agente (Supervisor, Blackboard y Swarm con Virtual Threads)
 */
@SpringBootTest
@TestPropertySource(properties = "agentic.llm.provider=mock")
class Day1AgentFoundationsTest {

    @Autowired
    AgentOrchestrator orchestrator;

    @Autowired
    CheckpointService checkpointService;

    @Autowired
    PlannerJudgeService plannerJudgeService;

    @Autowired
    MultiAgentCoordinatorService multiAgentCoordinator;

    @Test
    void sesion1_fsmStatefulAgentWithToolsAndCheckpoints() {
        AgentState state = orchestrator.startNewRun(
                "CUST-03", "SUPPORT_AGENT",
                "Quiero consultar el estado del pedido ORD-1003",
                ModelProfile.FAST
        );

        assertThat(state.status()).isEqualTo(AgentStatus.COMPLETED);
        assertThat(state.finalOutput()).contains("ORD-1003");
        assertThat(checkpointService.findHistory(state.threadId())).hasSizeGreaterThanOrEqualTo(3);
    }

    @Test
    void sesion2_plannerAndJudgeEvaluatesQuality() {
        var result = plannerJudgeService.runWithPlannerAndJudge(
                "CUST-02", "SUPPORT_AGENT",
                "Mi pedido ORD-1002 llegó dañado, abre ticket de soporte",
                ModelProfile.REASONING
        );

        assertThat(result.plan().steps()).isNotEmpty();
        assertThat(result.executionState().status()).isEqualTo(AgentStatus.COMPLETED);
        assertThat(result.evaluation().approved()).isTrue();
        assertThat(result.evaluation().score()).isGreaterThanOrEqualTo(7);
    }

    @Test
    void sesion3_hitlPausesForHighRefundAndResumesWithApproveEditAndReject() {
        // 1) APPROVE
        AgentState pausedApprove = orchestrator.startNewRun(
                "CUST-01", "SUPPORT_AGENT",
                "El pedido ORD-1001 está retrasado, solicita reembolso de 420 EUR",
                ModelProfile.REASONING
        );
        assertThat(pausedApprove.status()).isEqualTo(AgentStatus.WAITING_APPROVAL);
        assertThat(pausedApprove.pendingApproval().toolName()).isEqualTo("issue_refund");

        AgentState approved = orchestrator.resume(pausedApprove.threadId(), new HumanDecision.Approve());
        assertThat(approved.status()).isEqualTo(AgentStatus.COMPLETED);
        assertThat(approved.finalOutput()).contains("REF-");

        // 2) EDIT (el operador reduce el importe a 200 EUR)
        AgentState pausedEdit = orchestrator.startNewRun(
                "CUST-01", "SUPPORT_AGENT",
                "Solicito reembolso de 420 EUR por el pedido ORD-1001",
                ModelProfile.FAST
        );
        assertThat(pausedEdit.status()).isEqualTo(AgentStatus.WAITING_APPROVAL);

        AgentState edited = orchestrator.resume(
                pausedEdit.threadId(),
                new HumanDecision.Edit("{\"orderId\":\"ORD-1001\",\"amount\":200.00,\"reason\":\"Reembolso parcial aprobado por supervisor\"}")
        );
        assertThat(edited.status()).isEqualTo(AgentStatus.COMPLETED);
        assertThat(edited.finalOutput()).contains("200");

        // 3) REJECT (el operador rechaza y el feedback se reinyecta al agente)
        AgentState pausedReject = orchestrator.startNewRun(
                "CUST-01", "SUPPORT_AGENT",
                "Solicito reembolso de 420 EUR por el pedido ORD-1001",
                ModelProfile.FAST
        );
        AgentState rejected = orchestrator.resume(
                pausedReject.threadId(),
                new HumanDecision.Reject("El cliente aún no ha devuelto el monitor")
        );
        assertThat(rejected.status()).isEqualTo(AgentStatus.COMPLETED);
        assertThat(rejected.finalOutput()).contains("Acción rechazada por el operador humano");
    }

    @Test
    void sesiones4y5_multiAgentSupervisorBlackboardAndSwarm() {
        var supervisor = multiAgentCoordinator.runSupervisorWorkflow(
                "CUST-02", "SUPPORT_AGENT",
                "El pedido ORD-1002 llegó dañado, necesito ticket y revisión"
        );
        assertThat(supervisor.specialistResults()).hasSize(3);
        assertThat(supervisor.pattern()).isEqualTo("SUPERVISOR_MESSAGE_PASSING");

        var blackboard = multiAgentCoordinator.runBlackboardWorkflow(
                "CUST-01", "SUPPORT_AGENT",
                "Revisa el retraso del pedido ORD-1001"
        );
        assertThat(blackboard.resolved()).isTrue();
        assertThat(blackboard.roundCount()).isEqualTo(3);
        assertThat(blackboard.findings()).containsKeys("problem", "order_findings", "policy_findings", "final_decision");

        var swarm = multiAgentCoordinator.runSwarmParallelExploration(
                "CUST-01", "SUPPORT_AGENT",
                "Investiga el retraso y envío del pedido ORD-1001"
        );
        assertThat(swarm.parallelFindings()).hasSize(3);
        assertThat(swarm.pattern()).isEqualTo("SWARM_VIRTUAL_THREADS");
    }
}
