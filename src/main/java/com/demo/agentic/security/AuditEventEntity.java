package com.demo.agentic.security;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Registro inmutable de auditoría de gobernanza (Event-Driven Audit Trail).
 */
@Entity
@Table(name = "governance_audit_log")
public class AuditEventEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String eventType;

    @Column(nullable = false)
    private String threadId;

    @Column(nullable = false)
    private String userId;

    @Column(nullable = false, length = 2000)
    private String details;

    @Column(nullable = false)
    private Instant timestamp;

    protected AuditEventEntity() {
    }

    public AuditEventEntity(String eventType, String threadId, String userId, String details, Instant timestamp) {
        this.eventType = eventType;
        this.threadId = threadId;
        this.userId = userId;
        this.details = details;
        this.timestamp = timestamp;
    }

    public Long getId() { return id; }
    public String getEventType() { return eventType; }
    public String getThreadId() { return threadId; }
    public String getUserId() { return userId; }
    public String getDetails() { return details; }
    public Instant getTimestamp() { return timestamp; }
}
