package com.demo.agentic.service.governance;

import com.demo.agentic.entity.AuditEventEntity;
import com.demo.agentic.repository.AuditEventRepository;
import com.demo.agentic.dto.AgentEvents;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Consumidor Event-Driven de eventos de gobernanza y seguridad.
 * Desacopla la ejecución del agente de la auditoría persistente (Día 1 · Sesión 5 y Día 2 · Sesión 5).
 */
@Component
public class GovernanceAuditListener {

    private final AuditEventRepository repository;

    public GovernanceAuditListener(AuditEventRepository repository) {
        this.repository = repository;
    }

    @EventListener
    public void onToolRequested(AgentEvents.ToolCallRequestedEvent e) {
        repository.save(new AuditEventEntity(
                "TOOL_REQUESTED", e.threadId(), e.userId(),
                "role=" + e.userRole() + ", tool=" + e.toolName() + ", args=" + e.argsJson(), e.timestamp()));
    }

    @EventListener
    public void onToolApproved(AgentEvents.ToolCallApprovedEvent e) {
        repository.save(new AuditEventEntity(
                "TOOL_APPROVED", e.threadId(), e.userId(),
                "tool=" + e.toolName() + ", mode=" + e.mode(), e.timestamp()));
    }

    @EventListener
    public void onToolDenied(AgentEvents.ToolCallDeniedEvent e) {
        repository.save(new AuditEventEntity(
                "TOOL_DENIED", e.threadId(), e.userId(),
                "role=" + e.userRole() + ", tool=" + e.toolName() + ", reason=" + e.reason(), e.timestamp()));
    }

    @EventListener
    public void onThreatDetected(AgentEvents.SecurityThreatDetectedEvent e) {
        repository.save(new AuditEventEntity(
                "SECURITY_THREAT", e.threadId(), e.userId(),
                "type=" + e.threatType() + ", detail=" + e.detail(), e.timestamp()));
    }
}
