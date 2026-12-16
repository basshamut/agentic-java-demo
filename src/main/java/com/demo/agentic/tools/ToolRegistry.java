package com.demo.agentic.tools;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Registro central de herramientas descubiertas automáticamente por Spring (y extensibles vía MCP).
 * Mantiene orden determinista por nombre para preservar la estabilidad de prefijo (KV Cache).
 */
@Component
public class ToolRegistry {

    private final Map<String, AgentTool> tools = new ConcurrentHashMap<>();

    public ToolRegistry(List<AgentTool> initialTools) {
        initialTools.forEach(this::register);
    }

    public void register(AgentTool tool) {
        tools.put(tool.name(), tool);
    }

    public Optional<AgentTool> findByName(String name) {
        return Optional.ofNullable(tools.get(name));
    }

    public List<AgentTool> listOrdered() {
        return tools.values().stream()
                .sorted(Comparator.comparing(AgentTool::name))
                .toList();
    }
}
