package com.demo.agentic.memory;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Memoria procedimental: rutinas y playbooks reutilizables entre tareas.
 * Día 2 · Sesión 2: Procedural memory.
 */
@Entity
@Table(name = "procedural_memory")
public class ProceduralMemoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String routineKey;

    @Column(nullable = false)
    private String triggerKeywords;

    @Column(nullable = false, length = 2000)
    private String routineSteps;

    @Column(nullable = false)
    private int usageCount;

    @Column(nullable = false)
    private Instant updatedAt;

    protected ProceduralMemoryEntity() {
    }

    public ProceduralMemoryEntity(String routineKey, String triggerKeywords, String routineSteps, int usageCount, Instant updatedAt) {
        this.routineKey = routineKey;
        this.triggerKeywords = triggerKeywords;
        this.routineSteps = routineSteps;
        this.usageCount = usageCount;
        this.updatedAt = updatedAt;
    }

    public Long getId() { return id; }
    public String getRoutineKey() { return routineKey; }
    public String getTriggerKeywords() { return triggerKeywords; }
    public String getRoutineSteps() { return routineSteps; }
    public int getUsageCount() { return usageCount; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void incrementUsage() {
        this.usageCount++;
        this.updatedAt = Instant.now();
    }

    public void updateSteps(String triggerKeywords, String routineSteps) {
        this.triggerKeywords = triggerKeywords;
        this.routineSteps = routineSteps;
        this.updatedAt = Instant.now();
    }
}
