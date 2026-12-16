package com.demo.agentic.config;

import com.demo.agentic.model.Message;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.tags.Tag;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI agenticOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Agentic Java Demo API")
                        .version("0.1.0")
                        .description("""
                                API interactiva del **AI Agents Bootcamp** implementado en **Java 21 + Spring Boot**.

                                > **Guía web interactiva paso a paso:** abre [`/bootcamp`](/bootcamp) para recorrer las 10 sesiones, el mapa del sistema, el diagnóstico *Síntoma → Dónde mirar* y la checklist de producción con laboratorios en vivo.

                                ### Datos precargados para pruebas rápidas
                                - `ORD-1001`: Cliente `CUST-01` (VIP) · Monitor Ultrawide 34" · **420.00 EUR** · `DELAYED` (dispara HITL > 50 EUR) · tracking `TRK-9001`
                                - `ORD-1002`: Cliente `CUST-02` (STANDARD) · Teclado Mecánico · **35.00 EUR** · `DAMAGED` · tracking `TRK-9002`
                                - `ORD-1003`: Cliente `CUST-03` (STANDARD) · Auriculares · **180.00 EUR** · `DELIVERED` · tracking `TRK-9003`
                                - `ORD-1004`: Cliente `CUST-01` (VIP) · Docking Station · **210.00 EUR** · `IN_TRANSIT` · tracking `TRK-9004`

                                ### Roles RBAC disponibles
                                - `CUSTOMER`: solo `lookup_order`, `search_policy`, `create_support_ticket`
                                - `SUPPORT_AGENT` / `SUPERVISOR`: acceso completo incluyendo `issue_refund` y `mcp_check_carrier_status`
                                """))
                .tags(List.of(
                        new Tag().name("Día 1 · Agente FSM, Planner+Judge y HITL")
                                .description("Sesiones 1, 2 y 3: ejecución stateful, razonamiento estructurado, aprobación humana, checkpoints y Time Travel."),
                        new Tag().name("Día 1 · Multi-Agente y Comunicación")
                                .description("Sesiones 4 y 5: Supervisor (Message Passing), Blackboard (@Version) y Swarm paralelo (Virtual Threads)."),
                        new Tag().name("Día 2 · Pilares de Producción")
                                .description("Sesiones 1 a 5: Extracción estructurada con Jakarta Validation, MCP JSON-RPC 2.0, Memoria, Benchmarks y Auditoría.")
                ));
    }
}
