package com.demo.agentic.core.orchestrator;

import com.demo.agentic.checkpoint.CheckpointService;
import com.demo.agentic.communication.AgentEvents;
import com.demo.agentic.core.model.AgentState;
import com.demo.agentic.core.model.AgentStatus;
import com.demo.agentic.core.model.Message;
import com.demo.agentic.core.model.MessageRole;
import com.demo.agentic.core.model.PendingToolCall;
import com.demo.agentic.core.model.StepDecision;
import com.demo.agentic.core.model.ToolCall;
import com.demo.agentic.hitl.HumanDecision;
import com.demo.agentic.llm.LlmGateway;
import com.demo.agentic.llm.LlmResult;
import com.demo.agentic.llm.ModelProfile;
import com.demo.agentic.memory.MemoryService;
import com.demo.agentic.observability.AgentObservabilityService;
import com.demo.agentic.security.GuardrailService;
import com.demo.agentic.tools.AgentTool;
import com.demo.agentic.tools.ToolContext;
import com.demo.agentic.tools.ToolExecutor;
import com.demo.agentic.tools.ToolRegistry;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

/**
 * Motor determinista de máquina de estados (FSM) del agente en Java 21 + Spring Boot.
 *
 * Integra:
 * - Bucle explícito con límite de pasos (Día 1 · Sesión 1)
 * - Transiciones tipadas con pattern matching sobre sealed interfaces (Día 1 · Sesión 1)
 * - Checkpointing en cada transición e interrupciones HITL (Día 1 · Sesión 3)
 * - Memoria episódica/procedimental y Time Travel (Día 2 · Sesión 2)
 * - Enrutamiento de modelos y estabilidad de prefijo KV Cache (Día 2 · Sesión 3)
 * - Observabilidad con Micrometer (Día 2 · Sesión 4)
 * - Guardrails de prompt injection y gobernanza RBAC (Día 2 · Sesión 5)
 */
@Service
public class AgentOrchestrator {

    private static final Logger log = LoggerFactory.getLogger(AgentOrchestrator.class);

    private final LlmGateway llmGateway;
    private final ToolRegistry toolRegistry;
    private final ToolExecutor toolExecutor;
    private final GuardrailService guardrails;
    private final CheckpointService checkpointService;
    private final MemoryService memoryService;
    private final AgentObservabilityService observability;
    private final ApplicationEventPublisher eventPublisher;

    public AgentOrchestrator(
            LlmGateway llmGateway,
            ToolRegistry toolRegistry,
            ToolExecutor toolExecutor,
            GuardrailService guardrails,
            CheckpointService checkpointService,
            MemoryService memoryService,
            AgentObservabilityService observability,
            ApplicationEventPublisher eventPublisher
    ) {
        this.llmGateway = llmGateway;
        this.toolRegistry = toolRegistry;
        this.toolExecutor = toolExecutor;
        this.guardrails = guardrails;
        this.checkpointService = checkpointService;
        this.memoryService = memoryService;
        this.observability = observability;
        this.eventPublisher = eventPublisher;
    }

    public AgentState startNewRun(String userId, String userRole, String userInput, ModelProfile profile) {
        String threadId = "thr-" + UUID.randomUUID().toString().substring(0, 8);
        AgentState initial = AgentState.start(threadId, userId, userRole, userInput)
                .withMetadata("modelProfile", profile.name());
        checkpointService.saveSnapshot(initial);
        return run(initial, profile, toolRegistry.listOrdered());
    }

    public AgentState runScoped(String userId, String userRole, String userInput, ModelProfile profile, List<AgentTool> allowedTools) {
        String threadId = "sub-" + UUID.randomUUID().toString().substring(0, 8);
        AgentState initial = AgentState.start(threadId, userId, userRole, userInput)
                .withMetadata("modelProfile", profile.name());
        checkpointService.saveSnapshot(initial);
        return run(initial, profile, allowedTools);
    }

    public AgentState run(AgentState initialState, ModelProfile profile, List<AgentTool> availableTools) {
        AgentState current = initialState;

        // Guardrail de entrada contra Prompt Injection (Día 2 · Sesión 5)
        String firstUserPrompt = current.messages().stream()
                .filter(m -> m.role() == MessageRole.USER && m.content() != null)
                .map(Message::content)
                .findFirst()
                .orElse("");

        log.info("=== [AGENT-START] thread={} user={} role={} profile={} tools={} prompt=\"{}\"",
                current.threadId(), current.userId(), current.userRole(), profile,
                availableTools.stream().map(AgentTool::name).toList(), firstUserPrompt);

        Optional<String> threat = guardrails.detectPromptInjection(firstUserPrompt);
        if (threat.isPresent()) {
            log.warn("!!! [SECURITY-BLOCK] thread={} user={} threat={}", current.threadId(), current.userId(), threat.get());
            eventPublisher.publishEvent(new AgentEvents.SecurityThreatDetectedEvent(
                    current.threadId(), current.userId(), "PROMPT_INJECTION", threat.get(), Instant.now()));
            AgentState blocked = current.fail("Solicitud bloqueada por guardrail de seguridad: " + threat.get());
            observability.recordTransition(current.threadId(), blocked.step(), current.status().name(),
                    blocked.status().name(), "SECURITY_BLOCK", "guardrail", "n/a", 1, 0);
            return checkpointService.saveSnapshot(blocked);
        }

        String dynamicContext = memoryService.buildDynamicContext(current.userId(), firstUserPrompt);

        while (current.status() == AgentStatus.RUNNING) {
            if (current.step() >= guardrails.maxSteps()) {
                log.warn("!!! [MAX-STEPS] thread={} step={} limit={}", current.threadId(), current.step(), guardrails.maxSteps());
                AgentState failed = current.fail("Presupuesto máximo de pasos excedido (" + guardrails.maxSteps() + ")");
                observability.recordTransition(current.threadId(), failed.step(), current.status().name(),
                        failed.status().name(), "MAX_STEPS_EXCEEDED", "orchestrator", "n/a", 1, 0);
                return checkpointService.saveSnapshot(failed);
            }

            log.info("--- [AGENT-STEP] thread={} step={} invocando LLM (profile={})...",
                    current.threadId(), current.step() + 1, profile);
            final AgentState snapshotForStep = current;
            LlmResult llmResult = observability.observeStep(
                    snapshotForStep.threadId(),
                    snapshotForStep.step(),
                    () -> llmGateway.decideNextStep(snapshotForStep, availableTools, profile, dynamicContext)
            );

            AgentStatus previousStatus = current.status();
            String decisionType;

            current = switch (llmResult.decision()) {
                case StepDecision.Finish(var answer, var reasoning) -> {
                    decisionType = "FINISH";
                    yield current.complete(answer);
                }

                case StepDecision.RequestHumanApproval(var reasoning, var pendingCall) -> {
                    decisionType = "REQUEST_HUMAN_APPROVAL";
                    log.info("⏸ [HITL-PAUSE] thread={} tool={} reason=\"{}\"",
                            current.threadId(), pendingCall.toolName(), pendingCall.reason());
                    yield current.pauseForApproval(pendingCall, Message.assistant(reasoning));
                }

                case StepDecision.ExecuteTools(var reasoning, var calls) -> {
                    Optional<PendingToolCall> sensitiveCall = findFirstHitlCall(current.userRole(), calls);
                    if (sensitiveCall.isPresent()) {
                        decisionType = "HITL_INTERRUPT";
                        log.info("⏸ [HITL-PAUSE] thread={} tool={} args={} reason=\"{}\"",
                                current.threadId(), sensitiveCall.get().toolName(),
                                sensitiveCall.get().argumentsJson(), sensitiveCall.get().reason());
                        yield current.pauseForApproval(sensitiveCall.get(), Message.assistantToolCalls(reasoning, calls));
                    }

                    decisionType = "EXECUTE_TOOLS";
                    ToolContext toolContext = new ToolContext(current.threadId(), current.userId(), current.userRole(), current.step());
                    List<Message> stepMessages = new ArrayList<>();
                    stepMessages.add(Message.assistantToolCalls(reasoning, calls));
                    stepMessages.addAll(toolExecutor.executeAll(calls, toolContext));
                    yield current.appendMessagesAndAdvance(stepMessages, AgentStatus.RUNNING);
                }
            };

            observability.recordTransition(
                    current.threadId(),
                    current.step(),
                    previousStatus.name(),
                    current.status().name(),
                    decisionType,
                    llmResult.modelUsed(),
                    llmResult.prefixHash(),
                    llmResult.latencyMs(),
                    llmResult.estimatedTokens()
            );
            eventPublisher.publishEvent(new AgentEvents.AgentStepTransitionEvent(
                    current.threadId(), current.step(), previousStatus.name(), current.status().name(),
                    decisionType, llmResult.latencyMs(), Instant.now()));

            checkpointService.saveSnapshot(current);
        }

        log.info("=== [AGENT-END] thread={} status={} steps={}", current.threadId(), current.status(), current.step());
        return current;
    }

    /**
     * Reanudación tras supervisión humana (Día 1 · Sesión 3: Approve / Edit / Reject).
     */
    public AgentState resume(String threadId, HumanDecision humanDecision) {
        AgentState paused = checkpointService.findLatest(threadId)
                .orElseThrow(() -> new IllegalArgumentException("Thread no encontrado: " + threadId));

        if (paused.status() != AgentStatus.WAITING_APPROVAL || paused.pendingApproval() == null) {
            throw new IllegalStateException("El thread " + threadId + " no está esperando aprobación humana.");
        }

        ToolContext toolContext = new ToolContext(paused.threadId(), paused.userId(), paused.userRole(), paused.step());
        PendingToolCall pending = paused.pendingApproval();

        AgentState resumed = switch (humanDecision) {
            case HumanDecision.Approve() -> {
                Message result = toolExecutor.execute(pending.toToolCall(), toolContext, "HITL_APPROVED");
                yield paused.nextStep(result, AgentStatus.RUNNING);
            }
            case HumanDecision.Edit(var modifiedArgsJson) -> {
                ToolCall edited = pending.withArgs(modifiedArgsJson);
                Message result = toolExecutor.execute(edited, toolContext, "HITL_EDITED");
                yield paused.nextStep(result, AgentStatus.RUNNING);
            }
            case HumanDecision.Reject(var reason) -> {
                eventPublisher.publishEvent(new AgentEvents.ToolCallDeniedEvent(
                        paused.threadId(), paused.userId(), paused.userRole(),
                        pending.toolName(), "Rechazado por operador humano: " + reason, Instant.now()));
                Message feedback = Message.toolFeedback(
                        pending.callId(),
                        pending.toolName(),
                        "Acción rechazada por el operador humano: " + reason
                );
                yield paused.nextStep(feedback, AgentStatus.RUNNING);
            }
        };

        checkpointService.saveSnapshot(resumed);
        ModelProfile profile = resolveProfileFromMetadata(resumed);
        return run(resumed, profile, toolRegistry.listOrdered());
    }

    /**
     * Time Travel (Día 2 · Sesión 2): recupera el checkpoint del paso N y crea una nueva rama
     * de ejecución para inspeccionar o probar un camino alternativo con otro input o perfil de modelo.
     */
    public AgentState timeTravelFromStep(String sourceThreadId, int step, String overrideInstruction, ModelProfile newProfile) {
        AgentState historical = checkpointService.findAtStep(sourceThreadId, step)
                .orElseThrow(() -> new IllegalArgumentException(
                        "No existe checkpoint para thread=" + sourceThreadId + " en step=" + step));

        String forkThreadId = sourceThreadId + "-fork-" + UUID.randomUUID().toString().substring(0, 4);
        List<Message> forkedMessages = new ArrayList<>(historical.messages());
        if (overrideInstruction != null && !overrideInstruction.isBlank()) {
            forkedMessages.add(Message.user("[TIME-TRAVEL OVERRIDE] " + overrideInstruction));
        }

        AgentState forked = new AgentState(
                forkThreadId,
                historical.step(),
                AgentStatus.RUNNING,
                historical.userId(),
                historical.userRole(),
                forkedMessages,
                null,
                null,
                historical.metadata()
        ).withMetadata("forkedFrom", sourceThreadId + "@step" + step)
                .withMetadata("modelProfile", newProfile.name());

        checkpointService.saveSnapshot(forked);
        return run(forked, newProfile, toolRegistry.listOrdered());
    }

    private Optional<PendingToolCall> findFirstHitlCall(String userRole, List<ToolCall> calls) {
        for (ToolCall call : calls) {
            Optional<AgentTool> toolOpt = toolRegistry.findByName(call.name());
            if (toolOpt.isEmpty()) {
                continue;
            }
            AgentTool tool = toolOpt.get();
            // Si el usuario ni siquiera tiene RBAC para esta herramienta, dejar que ToolExecutor la deniegue directamente
            if (!guardrails.checkToolPermissionAndArguments(userRole, tool, call).allowed()) {
                continue;
            }
            Optional<String> hitlReason = guardrails.evaluateHitlRequirement(tool, call);
            if (hitlReason.isPresent()) {
                return Optional.of(PendingToolCall.from(call, hitlReason.get()));
            }
        }
        return Optional.empty();
    }

    private ModelProfile resolveProfileFromMetadata(AgentState state) {
        Object raw = state.metadata().get("modelProfile");
        if (raw != null) {
            try {
                return ModelProfile.valueOf(raw.toString());
            } catch (IllegalArgumentException ignored) {
            }
        }
        return ModelProfile.FAST;
    }
}
