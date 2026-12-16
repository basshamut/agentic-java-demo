package com.demo.agentic.service.state;

import com.demo.agentic.entity.EpisodicMemoryEntity;
import com.demo.agentic.entity.ProceduralMemoryEntity;
import com.demo.agentic.repository.EpisodicMemoryRepository;
import com.demo.agentic.repository.ProceduralMemoryRepository;
import jakarta.annotation.PostConstruct;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Servicio unificado de memoria episódica y procedimental (Día 2 · Sesión 2).
 */
@Service
public class MemoryService {

    private final EpisodicMemoryRepository episodicRepo;
    private final ProceduralMemoryRepository proceduralRepo;

    public MemoryService(EpisodicMemoryRepository episodicRepo, ProceduralMemoryRepository proceduralRepo) {
        this.episodicRepo = episodicRepo;
        this.proceduralRepo = proceduralRepo;
    }

    @PostConstruct
    @Transactional
    public void seedDefaultRoutines() {
        saveProceduralRoutine(
                "vip_delayed_refund_routine",
                "reembolso,retraso,vip,delayed",
                "1) Consultar pedido con lookup_order; 2) Verificar política de envíos/reembolsos; "
                        + "3) Si supera 50 EUR, solicitar aprobación humana (HITL) antes de ejecutar issue_refund."
        );
        saveProceduralRoutine(
                "damaged_item_playbook",
                "dañado,roto,damaged,ticket",
                "1) Consultar pedido con lookup_order; 2) Consultar política de daños; "
                        + "3) Crear ticket prioritario con create_support_ticket y ofrecer reemplazo o reembolso."
        );
    }

    @Transactional
    public EpisodicMemoryEntity recordEpisode(String threadId, String userId, String toolName, String input, String outcome) {
        String safeInput = truncate(input, 950);
        String safeOutcome = truncate(outcome, 1950);
        return episodicRepo.save(new EpisodicMemoryEntity(threadId, userId, toolName, safeInput, safeOutcome, Instant.now()));
    }

    @Transactional
    public ProceduralMemoryEntity saveProceduralRoutine(String routineKey, String triggerKeywords, String routineSteps) {
        return proceduralRepo.findByRoutineKey(routineKey)
                .map(existing -> {
                    existing.updateSteps(triggerKeywords, routineSteps);
                    return proceduralRepo.save(existing);
                })
                .orElseGet(() -> proceduralRepo.save(new ProceduralMemoryEntity(
                        routineKey, triggerKeywords, routineSteps, 0, Instant.now()
                )));
    }

    public List<EpisodicMemoryEntity> recentEpisodesForUser(String userId) {
        return episodicRepo.findTop10ByUserIdOrderByRecordedAtDesc(userId);
    }

    public List<EpisodicMemoryEntity> episodesForThread(String threadId) {
        return episodicRepo.findByThreadIdOrderByRecordedAtAsc(threadId);
    }

    public List<ProceduralMemoryEntity> allProceduralRoutines() {
        return proceduralRepo.findAll();
    }

    /**
     * Construye el contexto dinámico (se inyecta DESPUÉS del prefijo estable para no romper el KV Cache).
     */
    @Transactional
    public String buildDynamicContext(String userId, String currentQuery) {
        StringBuilder sb = new StringBuilder();
        String lowerQuery = currentQuery == null ? "" : currentQuery.toLowerCase();

        List<ProceduralMemoryEntity> matchingRoutines = proceduralRepo.findAll().stream()
                .filter(r -> Arrays.stream(r.getTriggerKeywords().split(","))
                        .map(String::trim)
                        .anyMatch(kw -> !kw.isEmpty() && lowerQuery.contains(kw.toLowerCase())))
                .toList();

        if (!matchingRoutines.isEmpty()) {
            sb.append("### Memoria Procedimental (Rutinas aplicables):\n");
            for (ProceduralMemoryEntity routine : matchingRoutines) {
                routine.incrementUsage();
                proceduralRepo.save(routine);
                sb.append("- [").append(routine.getRoutineKey()).append("]: ")
                        .append(routine.getRoutineSteps()).append("\n");
            }
        }

        List<EpisodicMemoryEntity> episodes = episodicRepo.findTop10ByUserIdOrderByRecordedAtDesc(userId);
        if (!episodes.isEmpty()) {
            sb.append("### Memoria Episódica (Interacciones recientes del usuario):\n");
            episodes.stream().limit(3).forEach(ep ->
                    sb.append("- Tool=").append(ep.getToolName())
                            .append(" | Input=").append(ep.getInputSummary())
                            .append(" | Outcome=").append(truncate(ep.getOutcomeSummary(), 180))
                            .append("\n")
            );
        }

        return sb.toString().trim();
    }

    private String truncate(String text, int max) {
        if (text == null) {
            return "";
        }
        return text.length() <= max ? text : text.substring(0, max) + "...";
    }
}
