package com.demo.agentic.service.observability;

import com.demo.agentic.dto.StepTransitionLog;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Observabilidad, trazas y métricas con Micrometer (Día 2 · Sesión 4).
 * Cada paso queda registrado como una Observation + métrica + transición inspeccionable.
 */
@Service
public class AgentObservabilityService {

    private static final Logger log = LoggerFactory.getLogger(AgentObservabilityService.class);

    private final ObservationRegistry observationRegistry;
    private final MeterRegistry meterRegistry;
    private final Map<String, List<StepTransitionLog>> tracesByThread = new ConcurrentHashMap<>();

    public AgentObservabilityService(ObservationRegistry observationRegistry, MeterRegistry meterRegistry) {
        this.observationRegistry = observationRegistry;
        this.meterRegistry = meterRegistry;
    }

    public <T> T observeStep(String threadId, int step, Supplier<T> action) {
        return Observation.createNotStarted("agent.step", observationRegistry)
                .lowCardinalityKeyValue("step", String.valueOf(step))
                .highCardinalityKeyValue("thread_id", threadId)
                .observe(action);
    }

    public void recordTransition(
            String threadId,
            int step,
            String fromStatus,
            String toStatus,
            String decisionType,
            String modelUsed,
            String prefixHash,
            long latencyMs,
            int estimatedTokens
    ) {
        StepTransitionLog entry = new StepTransitionLog(
                threadId, step, fromStatus, toStatus, decisionType,
                modelUsed, prefixHash, latencyMs, estimatedTokens, Instant.now()
        );
        tracesByThread.computeIfAbsent(threadId, k -> new CopyOnWriteArrayList<>()).add(entry);

        Counter.builder("agent.transitions.total")
                .tag("decision", decisionType)
                .tag("status", toStatus)
                .register(meterRegistry)
                .increment();

        Timer.builder("agent.step.latency")
                .tag("decision", decisionType)
                .register(meterRegistry)
                .record(Duration.ofMillis(Math.max(1, latencyMs)));

        log.info("[AGENT-TRACE] thread={} step={} {} -> {} decision={} model={} prefixHash={} latencyMs={} tokens={}",
                threadId, step, fromStatus, toStatus, decisionType, modelUsed, prefixHash, latencyMs, estimatedTokens);
    }

    public List<StepTransitionLog> getTrace(String threadId) {
        return List.copyOf(tracesByThread.getOrDefault(threadId, List.of()));
    }
}
