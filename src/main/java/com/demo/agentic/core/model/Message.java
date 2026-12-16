package com.demo.agentic.core.model;

import java.time.Instant;
import java.util.List;

/**
 * Mensaje inmutable dentro del historial conversacional del agente.
 */
public record Message(
        MessageRole role,
        String content,
        String toolCallId,
        String toolName,
        List<ToolCall> toolCalls,
        Instant timestamp
) {
    public Message {
        toolCalls = toolCalls == null ? List.of() : List.copyOf(toolCalls);
        timestamp = timestamp == null ? Instant.now() : timestamp;
    }

    public static Message system(String content) {
        return new Message(MessageRole.SYSTEM, content, null, null, List.of(), Instant.now());
    }

    public static Message user(String content) {
        return new Message(MessageRole.USER, content, null, null, List.of(), Instant.now());
    }

    public static Message assistant(String content) {
        return new Message(MessageRole.ASSISTANT, content, null, null, List.of(), Instant.now());
    }

    public static Message assistantToolCalls(String thought, List<ToolCall> calls) {
        return new Message(MessageRole.ASSISTANT, thought, null, null, calls, Instant.now());
    }

    public static Message toolResult(String callId, String toolName, String content) {
        return new Message(MessageRole.TOOL, content, callId, toolName, List.of(), Instant.now());
    }

    public static Message toolFeedback(String callId, String toolName, String feedback) {
        return new Message(MessageRole.TOOL, feedback, callId, toolName, List.of(), Instant.now());
    }
}
