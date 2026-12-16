package com.demo.agentic.controller;

import com.demo.agentic.dto.request.ProceduralRoutineRequest;
import com.demo.agentic.dto.request.StructuredExtractRequest;
import com.demo.agentic.entity.AuditEventEntity;
import com.demo.agentic.entity.EpisodicMemoryEntity;
import com.demo.agentic.entity.ProceduralMemoryEntity;
import com.demo.agentic.gateway.mcp.McpServerHandler;
import com.demo.agentic.repository.AuditEventRepository;
import com.demo.agentic.service.governance.StructuredExtractionService;
import com.demo.agentic.service.observability.BenchmarkService;
import com.demo.agentic.service.state.MemoryService;
import com.fasterxml.jackson.databind.JsonNode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * CAPA CONTROLLER · Endpoints de los pilares de producción (Día 2 · Sesiones 1 a 5):
 * extracción estructurada, servidor MCP JSON-RPC 2.0, memoria, benchmarking y auditoría.
 */
@Tag(name = "Día 2 · Pilares de Producción")
@RestController
public class ProductionPillarsController {

    private final StructuredExtractionService extractionService;
    private final McpServerHandler mcpServerHandler;
    private final MemoryService memoryService;
    private final BenchmarkService benchmarkService;
    private final AuditEventRepository auditRepository;

    public ProductionPillarsController(
            StructuredExtractionService extractionService,
            McpServerHandler mcpServerHandler,
            MemoryService memoryService,
            BenchmarkService benchmarkService,
            AuditEventRepository auditRepository
    ) {
        this.extractionService = extractionService;
        this.mcpServerHandler = mcpServerHandler;
        this.memoryService = memoryService;
        this.benchmarkService = benchmarkService;
        this.auditRepository = auditRepository;
    }

    @Operation(
            summary = "Extracción estructurada con Jakarta Bean Validation + auto-corrección (Día 2 · S1)",
            description = "Convierte texto libre en SupportIntakeDto validado; si hay errores de validación, los reinyecta al LLM para autocorregirse."
    )
    @PostMapping("/api/structured/extract")
    public StructuredExtractionService.ExtractionResult extract(@RequestBody StructuredExtractRequest req) {
        return extractionService.extractSupportIntake(req.text());
    }

    @Operation(
            summary = "Servidor MCP JSON-RPC 2.0 (Día 2 · S1)",
            description = "Soporta los métodos estándar del Model Context Protocol: initialize, tools/list y tools/call.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    content = @Content(
                            mediaType = "application/json",
                            examples = {
                                    @ExampleObject(
                                            name = "tools/call (check_carrier_status)",
                                            value = "{\"jsonrpc\":\"2.0\",\"id\":\"1\",\"method\":\"tools/call\",\"params\":{\"name\":\"check_carrier_status\",\"arguments\":{\"trackingId\":\"TRK-9001\"}}}"
                                    ),
                                    @ExampleObject(
                                            name = "tools/list",
                                            value = "{\"jsonrpc\":\"2.0\",\"id\":\"2\",\"method\":\"tools/list\"}"
                                    )
                            }
                    )
            )
    )
    @PostMapping("/mcp")
    public Map<String, Object> mcpEndpoint(@RequestBody JsonNode rpcRequest) {
        return mcpServerHandler.handleJsonRpc(rpcRequest);
    }

    @Operation(summary = "Consultar Memoria Episódica reciente de un usuario (Día 2 · S2)")
    @GetMapping("/api/memory/episodic/{userId}")
    public List<EpisodicMemoryEntity> episodic(@PathVariable String userId) {
        return memoryService.recentEpisodesForUser(userId);
    }

    @Operation(summary = "Listar rutinas en Memoria Procedimental (Día 2 · S2)")
    @GetMapping("/api/memory/procedural")
    public List<ProceduralMemoryEntity> procedural() {
        return memoryService.allProceduralRoutines();
    }

    @Operation(summary = "Guardar o actualizar una rutina en Memoria Procedimental (Día 2 · S2)")
    @PostMapping("/api/memory/procedural")
    public ProceduralMemoryEntity saveRoutine(@RequestBody ProceduralRoutineRequest req) {
        return memoryService.saveProceduralRoutine(req.routineKey(), req.triggerKeywords(), req.routineSteps());
    }

    @Operation(
            summary = "Ejecutar suite de Benchmarking y estabilidad ante perturbaciones (Día 2 · S4)",
            description = "Evalúa escenarios clave, compara FAST vs REASONING, valida estabilidad de prefijo KV Cache y Planner+Judge."
    )
    @PostMapping("/api/benchmark/run")
    public BenchmarkService.BenchmarkReport runBenchmark() {
        return benchmarkService.runSuite();
    }

    @Operation(summary = "Consultar log inmutable de auditoría de gobernanza y seguridad (Día 2 · S5)")
    @GetMapping("/api/audit")
    public List<AuditEventEntity> auditLog() {
        return auditRepository.findTop50ByOrderByIdDesc();
    }
}
