package com.demo.agentic.api;

import com.demo.agentic.communication.BlackboardService;
import com.demo.agentic.multiagent.MultiAgentCoordinatorService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints para comparar topologías Multi-Agente y comunicación (Día 1 · Sesiones 4 y 5):
 * - Supervisor (Message Passing)
 * - Blackboard (Shared Memory con @Version)
 * - Swarm (Exploración Paralela con Virtual Threads de Java 21)
 */
@Tag(name = "Día 1 · Multi-Agente y Comunicación")
@RestController
@RequestMapping("/api/multiagent")
public class MultiAgentController {

    public record MultiAgentRequest(
            @Schema(description = "ID del usuario", example = "CUST-01")
            String userId,
            @Schema(description = "Rol RBAC del usuario", example = "SUPPORT_AGENT")
            String userRole,
            @Schema(description = "Caso de soporte a coordinar entre especialistas", example = "El pedido ORD-1002 llegó dañado, verifica pedido, política y abre ticket")
            String prompt
    ) {}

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
