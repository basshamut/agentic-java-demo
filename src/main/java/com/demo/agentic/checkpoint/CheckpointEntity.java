package com.demo.agentic.checkpoint;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Snapshot inmutable del estado del agente persistido por (threadId, step).
 * Equivalente al Checkpointer de LangGraph (en producción suele mapearse a JSONB en PostgreSQL).
 */
@Entity
@Table(name = "agent_checkpoints", indexes = {
        @Index(name = "idx_checkpoint_thread_step", columnList = "threadId,step")
})
public class CheckpointEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String threadId;

    @Column(nullable = false)
    private int step;

    @Column(nullable = false)
    private String status;

    @Lob
    @Column(nullable = false, columnDefinition = "CLOB")
    private String stateJson;

    @Column(nullable = false)
    private Instant createdAt;

    protected CheckpointEntity() {
    }

    public CheckpointEntity(String threadId, int step, String status, String stateJson, Instant createdAt) {
        this.threadId = threadId;
        this.step = step;
        this.status = status;
        this.stateJson = stateJson;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public String getThreadId() {
        return threadId;
    }

    public int getStep() {
        return step;
    }

    public String getStatus() {
        return status;
    }

    public String getStateJson() {
        return stateJson;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
