package com.demo.agentic.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Memoria episódica: almacena resultados de herramientas y eventos pasados por usuario/hilo.
 * Día 2 · Sesión 2: Memory design and shared context strategies.
 */
@Entity
@Table(name = "episodic_memory")
public class EpisodicMemoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String threadId;

    @Column(nullable = false)
    private String userId;

    @Column(nullable = false)
    private String toolName;

    @Column(nullable = false, length = 1000)
    private String inputSummary;

    @Column(nullable = false, length = 2000)
    private String outcomeSummary;

    @Column(nullable = false)
    private Instant recordedAt;

    protected EpisodicMemoryEntity() {
    }

    public EpisodicMemoryEntity(String threadId, String userId, String toolName, String inputSummary, String outcomeSummary, Instant recordedAt) {
        this.threadId = threadId;
        this.userId = userId;
        this.toolName = toolName;
        this.inputSummary = inputSummary;
        this.outcomeSummary = outcomeSummary;
        this.recordedAt = recordedAt;
    }

    public Long getId() { return id; }
    public String getThreadId() { return threadId; }
    public String getUserId() { return userId; }
    public String getToolName() { return toolName; }
    public String getInputSummary() { return inputSummary; }
    public String getOutcomeSummary() { return outcomeSummary; }
    public Instant getRecordedAt() { return recordedAt; }
}
