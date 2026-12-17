# Agentic Java Demo (Java 21 + Spring Boot 3.4)

Implementación completa, didáctica y ejecutable en **Java 21 + Spring Boot** de todos los conceptos del **O'Reilly AI Agents Bootcamp** (Día 1 y Día 2), aterrizados sobre un caso de uso real de **Operaciones y Soporte** (pedidos, políticas, tickets, reembolsos con aprobación humana HITL, logística vía MCP y agentes especialistas).

Funciona **sin coste y sin API Key** mediante un `MockLlmGateway` determinista por defecto, y se conecta con **OpenAI, OpenRouter, Ollama local, Novita o Nebius** cambiando únicamente variables de entorno.

> **Documentación de estudio en español incluida:**
> - **Web interactiva paso a paso:** `http://localhost:8080/bootcamp` (al arrancar la app; código en `src/main/resources/static/bootcamp/`).
> - [`docs/CHEATSHEET_AGENTES.md`](docs/CHEATSHEET_AGENTES.md) — Traducción completa del Cheat Sheet oficial (las 10 sesiones, diagramas, tabla *Síntoma → Dónde mirar* y checklist de producción).
> - [`docs/EJERCICIOS_APP_BOOTCAMP.md`](docs/EJERCICIOS_APP_BOOTCAMP.md) — Mapa del sistema y guía de los 11 laboratorios interactivos de la app del bootcamp mapeados a Java/Spring.
> - [`docs/GUIA_BOOTCAMP.md`](docs/GUIA_BOOTCAMP.md) — Guía paso a paso con comandos `curl` y retos prácticos sobre esta API.

---

## Arquitectura en Capas (Layered Architecture)

El proyecto sigue la **arquitectura en capas estándar de Spring Boot** (`controller → service → gateway / tool / repository → entity`):

```text
com.demo.agentic/
├── config/          # Configuración tipada (@ConfigurationProperties, OpenAPI)
├── controller/      # Endpoints REST, UI Scalar/Bootcamp y GlobalExceptionHandler
├── service/
│   ├── agent/       # Motores agénticos (AgentOrchestrator, PlannerJudgeService, MultiAgentCoordinatorService)
│   ├── state/       # Estado persistente (CheckpointService, BlackboardService, MemoryService)
│   ├── governance/  # Guardrails RBAC, auditoría Event-Driven y extracción estructurada
│   └── observability/ # Trazas Micrometer y Benchmarking
├── gateway/
│   ├── llm/         # LlmGateway (Mock y OpenAI/Ollama/OpenRouter) + PromptPrefixManager (KV Cache)
│   └── mcp/         # Servidor MCP JSON-RPC 2.0 (McpServerHandler)
├── tool/
│   ├── ...          # AgentTool, ToolContext, ToolRegistry, ToolExecutor
│   └── impl/        # LookupOrderTool, SearchPolicyTool, CreateSupportTicketTool, IssueRefundTool, McpCarrierStatusTool
├── model/           # Dominio puro e inmutable (AgentState, StepDecision, HumanDecision, Message, OrderRecord...)
├── dto/
│   ├── request/     # Payloads HTTP de entrada anotados para Scalar/OpenAPI
│   └── ...          # Contratos tipados (SupportIntakeDto, ExecutionPlan, JudgeEvaluation, SpecialistResult, AgentEvents)
├── entity/          # Entidades JPA (CheckpointEntity, BlackboardEntity, Episodic/ProceduralMemory, AuditEventEntity)
└── repository/      # Spring Data JPA Repositories + SupportDomainStore
```

## Flujo de ejecución agéntico

```mermaid
flowchart TD
    User["Usuario / API REST"] --> Guardrail["GuardrailService (Prompt Injection & RBAC)"]
    Guardrail --> Orchestrator["AgentOrchestrator (FSM Determinista)"]
    Orchestrator --> Memory["MemoryService (Episódica + Procedimental)"]
    Orchestrator --> Prefix["PromptPrefixManager (KV Cache Prefix Hash)"]
    Prefix --> LLM["LlmGateway (Mock | OpenAI / OpenRouter / Ollama)"]
    Orchestrator --> HITL{"¿Requiere HITL?"}
    HITL -- Sí --> Checkpoint["CheckpointService (H2 / PostgreSQL)"]
    Checkpoint -. "POST /resume (APPROVE / EDIT / REJECT)" .-> Orchestrator
    HITL -- No --> ToolExec["ToolExecutor (RBAC + Auditoría Event-Driven)"]
    ToolExec --> LocalTools["Herramientas Locales (lookup_order, search_policy, ticket, refund)"]
    ToolExec --> McpTool["McpCarrierStatusTool -> /mcp (JSON-RPC 2.0)"]
    Orchestrator --> Obs["AgentObservabilityService (Micrometer + Trazas)"]
```

---

## Mapa del Bootcamp (Día 1 y Día 2 -> Código Java)

| Día / Sesión | Concepto del Bootcamp | Implementación en este proyecto |
|---|---|---|
| **Día 1 · S1** | FSM, estado tipado y herramientas | `AgentState`, `StepDecision`, `AgentOrchestrator`, `ToolRegistry`, `LookupOrderTool`, `SearchPolicyTool` |
| **Día 1 · S2** | ReAct, Planner + Judge (test-time compute) | `PlannerJudgeService`, `ExecutionPlan`, `JudgeEvaluation` |
| **Día 1 · S3** | Human-in-the-Loop (HITL) y Checkpoints | `HumanDecision` (`Approve`/`Edit`/`Reject`), `CheckpointService`, `POST /api/agents/{threadId}/resume` |
| **Día 1 · S4** | Multi-Agente (Supervisor + Especialistas) | `MultiAgentCoordinatorService.runSupervisorWorkflow`, `SpecialistResult` |
| **Día 1 · S5** | Patrones de comunicación (Message Passing, Blackboard, Swarm, Eventos) | `BlackboardService` (`@Version`), `Swarm` con Virtual Threads Java 21, `AgentEvents` + `GovernanceAuditListener` |
| **Día 2 · S1** | Datos estructurados (sin Pydantic) + MCP | `SupportIntakeDto` (Jakarta Validation) + `StructuredExtractionService` (auto-corrección), `McpServerHandler` (`/mcp`), `McpCarrierStatusTool` |
| **Día 2 · S2** | Memoria episódica, procedimental y Time Travel | `MemoryService`, `EpisodicMemoryEntity`, `ProceduralMemoryEntity`, `POST /api/agents/{threadId}/time-travel/{step}` |
| **Día 2 · S3** | Elección de modelos, thinking mode y KV Cache | `ModelProfile` (`FAST`/`REASONING`/`EXTRACTION`), `PromptPrefixManager` (`prefixHash`), `DelegatingLlmGateway` |
| **Día 2 · S4** | Observabilidad, métricas y benchmarking | `AgentObservabilityService` (Micrometer), `BenchmarkService` (`POST /api/benchmark/run`) |
| **Día 2 · S5** | Seguridad, guardrails, RBAC y auditoría | `SecurityPolicyProperties`, `GuardrailService`, `AuditEventEntity`, `GET /api/audit` |

---

## Inicio rápido

### Requisitos
- **Java 21**
- **Maven 3.9+**

### 1. Ejecutar todos los tests (Día 1 + Día 2)

```bash
mvn test
```

### 2. Arrancar la aplicación (modo Mock sin coste por defecto)

```bash
mvn spring-boot:run
```

La API quedará disponible en `http://localhost:8080`:
- **Web interactiva del Bootcamp (guía + laboratorios + progreso):** `http://localhost:8080/bootcamp`
- **Interfaz interactiva Scalar:** `http://localhost:8080/scalar` (o directamente `http://localhost:8080/`)
- **Esquema OpenAPI JSON:** `http://localhost:8080/v3/api-docs`
- **Consola H2:** `http://localhost:8080/h2-console`

### 3. Cambiar a un LLM real (Ollama, OpenRouter u OpenAI)

**Con Ollama en local:**
```bash
AGENTIC_LLM_PROVIDER=openai-compatible \
AGENTIC_LLM_BASE_URL=http://localhost:11434/v1 \
AGENTIC_LLM_FAST_MODEL=llama3.1:8b \
AGENTIC_LLM_REASONING_MODEL=deepseek-r1:8b \
AGENTIC_LLM_EXTRACTION_MODEL=llama3.1:8b \
mvn spring-boot:run
```

**Con OpenRouter:**
```bash
AGENTIC_LLM_PROVIDER=openai-compatible \
AGENTIC_LLM_BASE_URL=https://openrouter.ai/api/v1 \
AGENTIC_LLM_API_KEY=sk-or-... \
AGENTIC_LLM_FAST_MODEL=openai/gpt-4o-mini \
AGENTIC_LLM_REASONING_MODEL=openai/o3-mini \
mvn spring-boot:run
```

**Con OpenAI:**
```bash
AGENTIC_LLM_PROVIDER=openai-compatible \
AGENTIC_LLM_BASE_URL=https://api.openai.com/v1 \
AGENTIC_LLM_API_KEY=sk-... \
mvn spring-boot:run
```

---

## Despliegue en Render

El proyecto incluye `Dockerfile` (multi-stage JDK 21 → JRE 21 Alpine optimizado para 512 MB RAM), `.dockerignore` y Blueprint `render.yaml`:

1. Sube el repositorio a GitHub/GitLab (`.env` está ignorado automáticamente por `.gitignore` y `.dockerignore`).
2. En **Render** → **New +** → **Web Service** (o **Blueprint** para importar `render.yaml` automáticamente):
   - **Runtime:** `Docker`
   - **Health Check Path:** `/actuator/health`
   - **Puerto:** gestionado automáticamente mediante la variable `PORT` de Render (`server.port: ${PORT:8080}`).
3. Por defecto arrancará con `AGENTIC_LLM_PROVIDER=mock` (listo para usar `/bootcamp` y `/scalar` sin gastar créditos). Si quieres conectar **OpenRouter** u **OpenAI**, añade `AGENTIC_LLM_PROVIDER=openai-compatible`, `AGENTIC_LLM_BASE_URL` y `AGENTIC_LLM_API_KEY` en *Environment Variables* de Render.

---

## Endpoints principales

| Método | Ruta | Propósito |
|---|---|---|
| `POST` | `/api/agents/run` | Ejecuta el agente FSM (con herramientas, memoria, HITL y guardrails) |
| `POST` | `/api/agents/planner-judge` | Ejecuta el flujo Planner + Executor + Judge |
| `POST` | `/api/agents/{threadId}/resume` | Reanuda un flujo pausado por HITL (`APPROVE`, `EDIT`, `REJECT`) |
| `POST` | `/api/agents/{threadId}/time-travel/{step}` | Bifurca y re-ejecuta desde un checkpoint histórico |
| `GET` | `/api/agents/{threadId}/checkpoints` | Historial completo de snapshots de estado |
| `GET` | `/api/agents/{threadId}/trace` | Trazas de transición, latencia, tokens y `prefixHash` (KV Cache) |
| `POST` | `/api/multiagent/supervisor` | Topología Supervisor + 3 especialistas aislados |
| `POST` | `/api/multiagent/blackboard` | Patrón Blackboard (memoria compartida con `@Version`) |
| `POST` | `/api/multiagent/swarm` | Patrón Swarm paralelo con Java 21 Virtual Threads |
| `POST` | `/api/structured/extract` | Extracción a DTO con Jakarta Bean Validation + auto-corrección |
| `POST` | `/mcp` | Servidor MCP JSON-RPC 2.0 (`initialize`, `tools/list`, `tools/call`) |
| `GET` | `/api/memory/episodic/{userId}` | Consulta memoria episódica del usuario |
| `GET/POST` | `/api/memory/procedural` | Lista o crea rutinas en memoria procedimental |
| `POST` | `/api/benchmark/run` | Ejecuta suite de evaluación y test de estabilidad ante perturbaciones |
| `GET` | `/api/audit` | Registro inmutable de auditoría de gobernanza y amenazas |
