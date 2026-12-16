package com.demo.agentic.service.state;

import com.demo.agentic.entity.CheckpointEntity;
import com.demo.agentic.repository.CheckpointRepository;
import com.demo.agentic.model.AgentState;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;

/**
 * Servicio de persistencia y recuperación de checkpoints (HITL y Time Travel).
 */
@Service
public class CheckpointService {

    private final CheckpointRepository repository;
    private final ObjectMapper objectMapper;

    public CheckpointService(CheckpointRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    public AgentState saveSnapshot(AgentState state) {
        try {
            String json = objectMapper.writeValueAsString(state);
            repository.save(new CheckpointEntity(
                    state.threadId(),
                    state.step(),
                    state.status().name(),
                    json,
                    Instant.now()
            ));
            return state;
        } catch (Exception e) {
            throw new IllegalStateException("Error serializando checkpoint para thread " + state.threadId(), e);
        }
    }

    public Optional<AgentState> findLatest(String threadId) {
        return repository.findTopByThreadIdOrderByIdDesc(threadId).map(this::deserialize);
    }

    public Optional<AgentState> findAtStep(String threadId, int step) {
        return repository.findTopByThreadIdAndStepOrderByIdDesc(threadId, step).map(this::deserialize);
    }

    public List<AgentState> findHistory(String threadId) {
        return repository.findByThreadIdOrderByIdAsc(threadId).stream()
                .map(this::deserialize)
                .toList();
    }

    private AgentState deserialize(CheckpointEntity entity) {
        try {
            return objectMapper.readValue(entity.getStateJson(), AgentState.class);
        } catch (Exception e) {
            throw new IllegalStateException("Error deserializando checkpoint id=" + entity.getId(), e);
        }
    }
}
