package com.demo.agentic.core.model;

/**
 * Estados deterministas del ciclo de vida del agente (Día 1 · Sesión 1 y 3).
 */
public enum AgentStatus {
    RUNNING,
    WAITING_APPROVAL,
    COMPLETED,
    FAILED
}
