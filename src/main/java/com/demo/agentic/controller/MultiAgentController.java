package com.demo.agentic.controller;

import com.demo.agentic.dto.request.MultiAgentRequest;
import com.demo.agentic.service.agent.MultiAgentCoordinatorService;
import com.demo.agentic.service.state.BlackboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * CAPA CONTROLLER · Endpoints para comparar topologías Multi-Agente y patrones de comunicación
 * (Día 1 · Sesiones 4 y 5): Supervisor (Message Passing), Blackboard (@Version) y Swarm (Virtual Threads).
 */
@Tag(name = "Día 1 · Multi-Agente y Comunicación")
@RestController
@RequestMapping("/api/multiagent")
public class MultiAgentController {

    private final MultiAgentCoordinatorService coordinator;

    public MultiAgentController(MultiAgentCoordinatorService coordinator) {
        this.coordinator = coordinator;
    }

    @Operation(
            summary = "Patrón Supervisor + Especialistas (Message Passing)",
            description = "Delega a 3 especialistas con estados y herramientas aislados, devolviendo solo resúmenes tipados al supervisor."
    )
    @PostMapping("/supervisor")
    public MultiAgentCoordinatorService.SupervisorReport supervisor(@RequestBody MultiAgentRequest req) {
        return coordinator.runSupervisorWorkflow(
                req.userId() != null ? req.userId() : "CUST-01",
                req.userRole() != null ? req.userRole() : "SUPPORT_AGENT",
                req.prompt()
        );
    }

    @Operation(
            summary = "Patrón Blackboard (Memoria Compartida con bloqueo optimista @Version)",
            description = "Los especialistas colaboran leyendo y aportando secciones en una tabla compartida con límite de rondas."
    )
    @PostMapping("/blackboard")
    public BlackboardService.BlackboardView blackboard(@RequestBody MultiAgentRequest req) {
        return coordinator.runBlackboardWorkflow(
                req.userId() != null ? req.userId() : "CUST-01",
                req.userRole() != null ? req.userRole() : "SUPPORT_AGENT",
                req.prompt()
        );
    }

    @Operation(
            summary = "Patrón Swarm (Exploración paralela sobre Virtual Threads de Java 21)",
            description = "Lanza 3 workers especialistas en paralelo con timeout estricto y agrega los hallazgos."
    )
    @PostMapping("/swarm")
    public MultiAgentCoordinatorService.SwarmReport swarm(@RequestBody MultiAgentRequest req) {
        return coordinator.runSwarmParallelExploration(
                req.userId() != null ? req.userId() : "CUST-01",
                req.userRole() != null ? req.userRole() : "SUPPORT_AGENT",
                req.prompt()
        );
    }
}
