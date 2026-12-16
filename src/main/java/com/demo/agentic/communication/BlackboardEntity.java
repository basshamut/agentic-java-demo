package com.demo.agentic.communication;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;

/**
 * Patrón Blackboard (Memoria Compartida entre agentes) con bloqueo optimista (@Version)
 * para coordinar hallazgos concurrentes y garantizar condición de parada por rondas (Día 1 · Sesión 5).
 */
@Entity
@Table(name = "agent_blackboard")
public class BlackboardEntity {

    @Id
    private String caseId;

    @Version
    private Long version;

    @Column(nullable = false)
    private int roundCount;

    @Column(nullable = false)
    private int maxRounds;

    @Column(nullable = false)
    private boolean resolved;

    @Lob
    @Column(nullable = false, columnDefinition = "CLOB")
    private String findingsJson;

    @Column(nullable = false)
    private Instant updatedAt;

    protected BlackboardEntity() {
    }

    public BlackboardEntity(String caseId, int maxRounds, String findingsJson) {
        this.caseId = caseId;
        this.roundCount = 0;
        this.maxRounds = maxRounds;
        this.resolved = false;
        this.findingsJson = findingsJson;
        this.updatedAt = Instant.now();
    }

    public String getCaseId() { return caseId; }
    public Long getVersion() { return version; }
    public int getRoundCount() { return roundCount; }
    public int getMaxRounds() { return maxRounds; }
    public boolean isResolved() { return resolved; }
    public String getFindingsJson() { return findingsJson; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void appendRound(String updatedFindingsJson, boolean markResolved) {
        this.findingsJson = updatedFindingsJson;
        this.roundCount++;
        this.resolved = markResolved || this.roundCount >= this.maxRounds;
        this.updatedAt = Instant.now();
    }
}
