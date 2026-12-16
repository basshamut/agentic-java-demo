package com.demo.agentic.service.state;

import com.demo.agentic.entity.BlackboardEntity;
import com.demo.agentic.repository.BlackboardRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Coordina el patrón Blackboard (Shared Memory) entre agentes especialistas.
 * Cada especialista lee el tablero, añade su sección y avanza el contador de rondas.
 */
@Service
public class BlackboardService {

    public record BlackboardView(String caseId, Long version, int roundCount, int maxRounds, boolean resolved, Map<String, Object> findings) {}

    private final BlackboardRepository repository;
    private final ObjectMapper objectMapper;

    public BlackboardService(BlackboardRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public BlackboardView openCase(String caseId, int maxRounds, String initialProblem) {
        Map<String, Object> initial = new LinkedHashMap<>();
        initial.put("problem", initialProblem);
        BlackboardEntity entity = new BlackboardEntity(caseId, maxRounds, writeJson(initial));
        return toView(repository.save(entity));
    }

    @Transactional
    public BlackboardView contribute(String caseId, String agentSection, Object finding, boolean markResolved) {
        BlackboardEntity entity = repository.findById(caseId)
                .orElseThrow(() -> new IllegalArgumentException("Caso Blackboard no encontrado: " + caseId));
        if (entity.isResolved()) {
            return toView(entity);
        }
        Map<String, Object> current = readJson(entity.getFindingsJson());
        current.put(agentSection, finding);
        entity.appendRound(writeJson(current), markResolved);
        return toView(repository.save(entity));
    }

    public BlackboardView getCase(String caseId) {
        return repository.findById(caseId)
                .map(this::toView)
                .orElseThrow(() -> new IllegalArgumentException("Caso Blackboard no encontrado: " + caseId));
    }

    private BlackboardView toView(BlackboardEntity entity) {
        return new BlackboardView(
                entity.getCaseId(),
                entity.getVersion(),
                entity.getRoundCount(),
                entity.getMaxRounds(),
                entity.isResolved(),
                readJson(entity.getFindingsJson())
        );
    }

    private Map<String, Object> readJson(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return new LinkedHashMap<>();
        }
    }

    private String writeJson(Map<String, Object> map) {
        try {
            return objectMapper.writeValueAsString(map);
        } catch (Exception e) {
            throw new IllegalStateException("Error serializando Blackboard", e);
        }
    }
}
