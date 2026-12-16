package com.demo.agentic.core.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Estado inmutable del agente (equivalente al State Schema / TypedDict de LangGraph).
 * Cada transición produce un nuevo snapshot serializable para Checkpointing y Time Travel.
 */
public record AgentState(
        String threadId,
        int step,
        AgentStatus status,
        String userId,
        String userRole,
        List<Message> messages,
        PendingToolCall pendingApproval,
        String finalOutput,
        Map<String, Object> metadata
) {
    public AgentState {
        messages = messages == null ? List.of() : List.copyOf(messages);
        metadata = metadata == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(metadata));
    }

    public static AgentState start(String threadId, String userId, String userRole, String userInput) {
        return new AgentState(
                threadId,
                0,
                AgentStatus.RUNNING,
                userId,
                userRole,
                List.of(Message.user(userInput)),
                null,
                null,
                Map.of()
        );
    }

    public AgentState appendMessagesAndAdvance(List<Message> newMessages, AgentStatus nextStatus) {
        var updated = new ArrayList<>(this.messages);
        updated.addAll(newMessages);
        return new AgentState(threadId, step + 1, nextStatus, userId, userRole, List.copyOf(updated), null, finalOutput, metadata);
    }

    public AgentState nextStep(Message newMessage, AgentStatus nextStatus) {
        return appendMessagesAndAdvance(List.of(newMessage), nextStatus);
    }

    public AgentState pauseForApproval(PendingToolCall toolCall, Message assistantThought) {
        var updated = new ArrayList<>(this.messages);
        if (assistantThought != null) {
            updated.add(assistantThought);
        }
        return new AgentState(threadId, step + 1, AgentStatus.WAITING_APPROVAL, userId, userRole, List.copyOf(updated), toolCall, null, metadata);
    }

    public AgentState complete(String answer) {
        var updated = new ArrayList<>(this.messages);
        updated.add(Message.assistant(answer));
        return new AgentState(threadId, step + 1, AgentStatus.COMPLETED, userId, userRole, List.copyOf(updated), null, answer, metadata);
    }

    public AgentState fail(String reason) {
        return new AgentState(threadId, step + 1, AgentStatus.FAILED, userId, userRole, this.messages, null, reason, metadata);
    }

    public AgentState withMetadata(String key, Object value) {
        var next = new LinkedHashMap<>(this.metadata);
        next.put(key, value);
        return new AgentState(threadId, step, status, userId, userRole, messages, pendingApproval, finalOutput, next);
    }
}
