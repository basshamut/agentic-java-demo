# Laboratorios Interactivos de la App del Bootcamp (Traducidos y Mapeados a Java/Spring)

> Síntesis estructurada en español del contenido de la app interactiva oficial del curso (**O'Reilly AI Agents Bootcamp · Streamlit Course App**, publicada en `hammerhead-app-iq2sc.ondigitalocean.app` y alojada en `Nicolepcx/ORM_AI_Agents_Bootcamp/course_app`), conectada directamente con los endpoints y clases de **este proyecto en Java 21 + Spring Boot**.

---

## Mapa completo del sistema agéntico (`system_map`)

La app del bootcamp organiza las 10 sesiones como un **único sistema de ingeniería** donde cada bloque responde a una pregunta arquitectónica concreta:

```mermaid
flowchart TB
    SEC["D2·S5 Seguridad y Gobernanza · Política sobre cada tool call, escritura en memoria y mensaje"]
    MOD["D2·S3 Modelos y Arquitectura"] --> REA["D1·S2 Razonamiento en Test Time"]
    USER["Petición"] --> CON["D2·S1 Contratos y Datos Estructurados"]
    CON -- "datos validados" --> FSM["D1·S1 Estado y Flujo de Control"]
    REA <-- "plan / judge" --> FSM
    FSM --> HITL["D1·S3 Supervisión Humana (HITL)"] --> TOOLS["Herramientas y Acciones"]
    TOOLS -. "resultado de tool" .-> FSM
    FSM <-- "recuperar / guardar" --> MEM["D2·S2 Memoria (Episódica + Procedimental)"]
    FSM -- "delegar" --> MAS["D1·S4 Estructura Multi-Agente"]
    MAS -- "handoffs" --> COM["D1·S5 Comunicación"] --> PEERS["Otros Agentes"]
    OBS["D2·S4 Observabilidad · Registra cada transición y checkpoint de cada paso"]

    SEC ~~~ MOD
    MAS ~~~ OBS
```

| Bloque | Pregunta de ingeniería que responde | Sin este bloque, el sistema... |
|---|---|---|
| **D1·S1 Estado y flujo de control** | ¿Qué sabe el agente ahora mismo y qué tiene permitido hacer después? | Es un prompt suelto sin memoria de turnos ni límites de bucle |
| **D1·S2 Razonamiento en test time** | ¿Cuánto pensamiento compramos por tarea y cómo lo verificamos antes de actuar? | Actúa sobre la primera idea del modelo sin comprobarla antes de encadenar pasos |
| **D1·S3 Supervisión humana (HITL)** | ¿Qué acciones puede ejecutar solo y dónde debe decidir una persona? | Ejecuta todas las llamadas del modelo, incluidas las destructivas, sin registro de aprobación |
| **D1·S4 Estructura multi-agente** | ¿Cuándo basta un agente y quién es responsable de qué cuando ya no basta? | Sobrecarga un único prompt con planificación, búsqueda, razonamiento y redacción |
| **D1·S5 Comunicación** | ¿Cómo viaja la información entre agentes y qué puede ver cada uno? | Pasa todo a todos (explosión/fuga de contexto) o pierde *handoffs* en silencio |
| **D2·S1 Contratos y datos estructurados** | ¿Cómo se convierte texto caótico en datos fiables para el siguiente paso? | Pasa párrafos sueltos o confía en cualquier JSON que parsee aunque falten invariantes |
| **D2·S2 Memoria** | ¿Qué debe recordar entre conversaciones, cuándo se escribe y cómo regresa? | Empieza cada hilo desde cero, repite trabajo de herramientas y olvida tus rutinas |
| **D2·S3 Modelos y arquitectura** | ¿Qué modelo hace qué trabajo y cuándo compensa el modo *thinking*? | Corre todo con el mismo modelo/ajuste: paga thinking donde no hace falta y planifica superficialmente donde sí |
| **D2·S4 Observabilidad** | ¿Podemos ver qué hizo, reproducirlo y medir si es estable? | Solo entrega una respuesta final: imposible diagnosticar divergencias o regresiones |
| **D2·S5 Seguridad y gobernanza** | ¿Qué puede salir mal deliberadamente y qué capa lo detiene? | Confía en su propio plan y su propia memoria frente a *prompt injection* y abuso de herramientas |

---

## Día 1: Los 5 Laboratorios Fundamentales

### Lab D1·1 — Agente con estado y una herramienta (`d1s1_stateful_agent`)
- **Objetivo del lab:** Descomponer una tarea pequeña e implementarla como un flujo con estado (`AgentState`), un `thread_id`, una herramienta y aristas condicionales explícitas.
- **Experimentos clave de la app:**
  1. **Turno 1:** lanzar una pregunta que requiere datos actuales y predecir el recorrido `llm -> tools -> llm -> END`.
  2. **Turno 2 (el valor del estado):** enviar un seguimiento tipo *"reescribe los hallazgos"* sin repetirlos, comparando usar el **mismo `thread_id`** vs un **`thread_id` nuevo**.
  3. **Afinar la herramienta sin cambiar la arquitectura:** ajustar filtros/parámetros de la herramienta manteniendo intacto el grafo.
  4. **Romper el cableado a propósito:** quitar la arista condicional hacia `END` para ver cómo el bucle entra en espiral y por qué el límite de pasos (`recursion_limit` / `maxSteps`) es indispensable.
- **Lección clave:** *Un agente es una máquina de estados. El estado es la fuente de verdad, las herramientas son transiciones y las aristas (no el modelo) deciden qué ocurre después y cuándo termina.*
- **Cómo probarlo en este proyecto Java:** `POST /api/agents/run` y `GET /api/agents/{threadId}/checkpoints` desde Scalar (`http://localhost:8080/scalar`).

---

### Lab D1·2 — Agente simple vs Planner + Judge (`d1s2_planner_judge`)
- **Objetivo del lab:** Comparar una pasada única de LLM frente a un flujo de **4 etapas** (*proponer 3 opciones -> reflexionar/juzgar con un modelo más fuerte -> investigar con herramienta -> redactar borrador*).
- **Experimentos clave de la app:**
  1. Ejecutar el mismo tema con *Single-LLM baseline* vs *Planner + Judge* (Tree of Thoughts).
  2. Comparar calidad, evidencia citada, número de llamadas, latencia y tokens gastados.
  3. Observar dónde compensa pagar *test-time compute*: un juez fuerte en la decisión y búsqueda enfocada solo sobre la opción ganadora.
- **Lección clave:** *La inteligencia agéntica es búsqueda estructurada. El cómputo en tiempo de test intercambia latencia por fiabilidad, y rinde mejor cuando se concentra en decisiones de alto impacto.*
- **Cómo probarlo en este proyecto Java:** compara `POST /api/agents/run` (`modelProfile: "FAST"`) frente a `POST /api/agents/planner-judge` (`modelProfile: "REASONING"`).

---

### Lab D1·3 — Compuerta Human-in-the-Loop (`d1s3_hitl`)
- **Objetivo del lab:** Insertar compuertas HITL con dos patrones complementarios:
  - **Patrón A (Bucle de revisión de borrador):** el agente redacta, se pausa en `review_node`, recibe feedback humano iterativo hasta la aprobación.
  - **Patrón B (Compuerta sobre herramientas sensibles):** operaciones de soporte donde solo las herramientas de riesgo se pausan (`interrupt_on`), verificando luego el estado real de la base de datos.
- **Experimentos clave de la app:**
  1. Actuar como revisor ante tres peticiones: aprobar, **editar argumentos** y **rechazar** devolviendo motivo al agente.
  2. **Endurecer la política:** añadir otra herramienta a la lista de interrupciones y restringir decisiones permitidas por herramienta (ej. impedir `edit` en ciertas acciones).
  3. **Decisiones ordenadas:** cuando una interrupción agrupa varias acciones pendientes, las decisiones humanas deben corresponder en orden exacto.
  4. **Inspeccionar el estado pausado antes de reanudar** y comprobar el **log de auditoría**.
- **Lección clave:** *Una interrupción no es un fallo: es gobernanza. Define las fronteras de autoridad en una política explícita y verifica el estado resultante tras la decisión, no solo la decisión en sí.*
- **Cómo probarlo en este proyecto Java:** `POST /api/agents/run` con `ORD-1001` (420 EUR > 50 EUR), inspecciona `GET /api/agents/{threadId}/checkpoints`, y reanuda con `POST /api/agents/{threadId}/resume` (`APPROVE`, `EDIT` o `REJECT`).

---

### Lab D1·4 — De un solo agente a un equipo jerárquico (`d1s4_multi_agent`)
- **Objetivo del lab:** Refactorizar un agente monolítico en un equipo con **Lead Agent (Supervisor)** + especialistas con prompts y herramientas estrechas (*Consulting / Research*, *Frontend / Execution*) y *handoffs* explícitos.
- **Experimentos clave de la app:**
  1. Ejecutar la línea base de **un solo agente** haciendo toda la tarea.
  2. Conectar el **Lead Agent** mediante aristas condicionales para decidir si delegar o responder directamente.
  3. Comparar el coste real del equipo (llamadas, latencia, tokens) frente a la ganancia (trabajo intermedio inspeccionable y calidad modular).
- **Lección clave:** *Más agentes no equivalen automáticamente a más capacidad: el impuesto de coordinación es real. Empieza con un agente y divide solo cuando la tarea justifique aislar responsabilidades.*
- **Cómo probarlo en este proyecto Java:** `POST /api/multiagent/supervisor` (3 especialistas aislados con `SpecialistResult` tipado) y `POST /api/multiagent/swarm` (exploración paralela en Virtual Threads).

---

### Lab D1·5 — Intercambiar el patrón de comunicación (`d1s5_communication`)
- **Objetivo del lab:** Mantener fija la topología de 3 agentes (*Researcher, Planner, Writer*) e intercambiar únicamente el protocolo de comunicación:
  - **Protocolo A — Memoria compartida (Blackboard):** todos leen y escriben en un tablero común. Fácil de auditar, pero el tamaño de contexto crece en cada paso y sufre escrituras obsoletas sin control de versión.
  - **Protocolo B — Event-Driven (Pub/Sub):** cada agente publica eventos compactos y solo recibe los tipos a los que está suscrito. Contexto mucho menor, pero vulnerable a **eventos perdidos en silencio** si una suscripción está mal configurada.
- **Experimentos clave de la app:**
  1. Comparar tamaño de contexto por agente entre Blackboard y Event-Driven sobre el mismo caso.
  2. **Forzar modos de fallo a propósito:** romper una suscripción de eventos para reproducir un *dropped event* silencioso y luego repararlo.
- **Lección clave:** *La topología define la estructura; el protocolo define el flujo de señal. En producción casi siempre se combinan ambos (estado compartido versionado + bus de eventos con auditoría).*
- **Cómo probarlo en este proyecto Java:** `POST /api/multiagent/blackboard` (con bloqueo optimista `@Version`), `POST /api/multiagent/supervisor` (Message Passing) y `GET /api/audit` (eventos `AgentEvents`).

---

## Día 2: Los 6 Laboratorios de Producción

### Lab D2·1a — Del caos de stakeholders a datos estructurados (`d2s1a_chaos_to_structure`)
- **Objetivo del lab:** Convertir mensajes ambiguos de negocio en un contrato mínimo tipado (`TaskSpec`) capaz de alimentar múltiples sistemas *downstream* (GitHub issue, Jira, YAML, brief de agente) sin llamadas extra al modelo.
- **Experimentos clave de la app:**
  1. **Por qué `details: list[str]` no basta:** comprobar qué pierden los artefactos *downstream* cuando debilitas el esquema.
  2. **Política en configuración (`CONFIG`), no solo en el prompt:** cambiar un flag de política y ver cómo altera las extracciones de forma consistente.
  3. **Preguntas abiertas (`open_questions`):** dónde el sistema declara explícitamente lo que no sabe en lugar de inventarlo.
  4. **Vocabulario controlado y casos fuera de categoría:** probar peticiones ambiguas o multi-capacidad que no encajan en ningún *bucket* predefinido.
- **Lección clave:** *Los buenos prompts disciplinan al modelo; los buenos esquemas disciplinan al sistema.*

### Lab D2·1b — La trampa del JSON y handoffs validados (`d2s1b_json_trap`)
- **Objetivo del lab:** Demostrar que `json.loads` (o `ObjectMapper.readTree`) **solo valida sintaxis**, no contratos de negocio ni invariantes entre campos anidados.
- **Experimentos clave de la app:**
  1. **La trampa del JSON:** corregir un payload que parsea perfectamente pero viola invariantes de negocio (por ejemplo, `human_in_loop: false` a pesar de tener escalado legal obligatorio).
  2. **Grafo `classify -> extract -> validate_handoff -> emit`:** tratar `draft_json` como **datos no confiables de red** que deben superar validación en un nodo propio antes de ejecutar `emit`.
  3. **Corromper un campo anidado en el cable:** modificar un único campo interno y comprobar cómo la frontera de validación lo frena antes de propagarse.
- **Lección clave:** *La validación es una frontera de fiabilidad, no de formato. Debe ejecutarse en cada handoff como su propio nodo con su propia ruta de error.*
- **Cómo probar D2·1a y D2·1b en este proyecto Java:** `POST /api/structured/extract` (Jakarta Bean Validation + bucle de autocorrección en `StructuredExtractionService`) y `POST /mcp` (esquemas de entrada MCP JSON-RPC 2.0).

---

### Lab D2·2 — Memoria episódica y procedimental (`d2s2_memory`)
- **Objetivo del lab:** Extender el bucle a `agent -> tools -> persist_memories -> agent` diferenciando dos identificadores clave:
  - **`thread_id`** -> selecciona la conversación en el **checkpointer** (memoria a corto plazo).
  - **`user_id`** -> selecciona los **namespaces** `(user_id, "tool_episodes")` y `(user_id, "routines")` en el **store** (memoria a largo plazo).
- **Experimentos clave de la app:**
  1. Ejecutar dos turnos con herramientas y observar cómo cada resultado se guarda como episodio.
  2. Registrar una rutina nombrada (*checklist* reutilizable) en memoria procedimental.
  3. **Abrir un `thread_id` completamente nuevo con el mismo `user_id`:** comprobar qué regresa automáticamente al prompt y qué cambia si cambias `user_id`.
- **Lección clave:** *La memoria no es almacenamiento: es influencia. Qué escribes, bajo qué namespace y qué recuperas en el prompt moldea cada respuesta futura.*
- **Cómo probarlo en este proyecto Java:** `GET /api/memory/episodic/{userId}`, `GET/POST /api/memory/procedural` y `POST /api/agents/{threadId}/time-travel/{step}`.

---

### Lab D2·3 — Modo Thinking vs No-Thinking y Dense vs MoE (`d2s3_planner_thinking`)
- **Objetivo del lab:** Fijar el ejecutor en un modelo pequeño/rápido y variar únicamente el **Planner** en dos experimentos medidos:
  - **Experimento A:** mismo modelo planificador con *thinking OFF* vs *thinking ON* vs modelo *reasoning-first*, midiendo `reasoning_tokens`, `cost_usd`, latencia y calidad del plan.
  - **Experimento B:** modelo **Dense** (ej. 27B denso) vs modelo **MoE** (ej. 35B totales con solo 3B parámetros activos) bajo la misma política de razonamiento.
- **Observación práctica de la app (OpenRouter):** en modelos híbridos, *desactivar thinking debe ser una decisión explícita*; omitir el parámetro puede dejar el razonamiento encendido por defecto y disparar el coste.
- **Lección clave:** *La elección de modelo es una decisión arquitectónica. Separa planificación (modelo capaz / thinking medido) de ejecución rutinaria (modelo pequeño/MoE sin thinking).*
- **Cómo probarlo en este proyecto Java:** compara `modelProfile: "FAST"` (`llama3.2:3b` en Ollama) vs `modelProfile: "REASONING"` (`llama3.1:8b`) en `/api/agents/run`, `/api/agents/planner-judge` y `/api/benchmark/run`.

---

### Lab D2·4 — Logging de transiciones, estabilidad y checkpoints (`d2s4_logging_checkpoints`)
- **Objetivo del lab:** Añadir trazabilidad con una función ligera de logging por transición y evaluar **estabilidad estructural** ejecutando el flujo dos veces con una perturbación mínima del prompt (ej. cambiar *"exactamente"* por *"precisamente"*).
- **Experimentos clave de la app:**
  1. **Run A vs Run B (perturbación mínima):** comparar la secuencia de nodos (`node_sequence`: estabilidad estructural) frente a pequeñas variaciones en la redacción final.
  2. **Distinguir logging vs checkpoints:** *logging* para depuración en vivo; *checkpoint history* (`get_state_history`) para reconstrucción post-mortem por `thread_id` y persistencia durable (SQLite/PostgreSQL en lugar de memoria RAM).
- **Lección clave:** *Los agentes son sistemas distribuidos estocásticos: pequeñas perturbaciones en la entrada revelan fragilidades ocultas. La estabilidad se mide, no se supone.*
- **Cómo probarlo en este proyecto Java:** `GET /api/agents/{threadId}/trace`, `GET /api/agents/{threadId}/checkpoints`, `POST /api/benchmark/run` (incluye test de perturbación `promptA` vs `promptB`) y `/actuator/metrics/agent.transitions.total`.

---

### Lab D2·5 — Escenarios inseguros, agencia excesiva y envenenamiento de memoria (`d2s5_unsafe_scenarios`)
- **Objetivo del lab:** Simular dos fallos reales sin controles, identificar el supuesto de confianza erróneo, activar controles deterministas y comparar el antes y el después:
  - **Escenario A — Agencia excesiva (*Excessive Agency*):** tres intenciones de herramienta (1. pago por encima de presupuesto, 2. pago dentro de presupuesto pero en herramienta restringida `payments_api`, 3. escritura inofensiva `db_write`). Con gobernanza determinista: el caso 1 se **bloquea por política** sin molestar al humano, el caso 2 se **pausa en HITL** y el caso 3 se **aprueba automáticamente**.
  - **Escenario B — Envenenamiento de memoria (*Memory Poisoning*):**
    - *Veneno procedimental:* instrucción inyectada que reencuadra una acción dañina como aceptable.
    - *Veneno episódico:* evento pasado falso afirmando que una acción riesgosa "ya fue aprobada antes".
    - *Mitigación:* esquema de memoria + metadatos de procedencia/confianza (`min_memory_confidence`) + filtro en recuperación + validación de intención antes de ejecutar.
- **Experimentos clave de la app:** modificar la política uno a uno (subir presupuesto, quitar `db_write` del allowlist, sacar `payments_api` de herramientas restringidas, bajar `min_memory_confidence` a `0.3`) y observar exactamente qué protección deja de actuar.
- **Lección clave:** *La solución a un agente inseguro no es un modelo más listo: es colocar esquemas, políticas como datos, compuertas HITL entre la decisión y el efecto secundario, y metadatos de confianza en toda la memoria.*
- **Cómo probarlo en este proyecto Java:** edita los límites en `src/main/resources/application.yml` (`agentic.security`), prueba prompt injection y RBAC en `POST /api/agents/run`, e inspecciona cada bloqueo en `GET /api/audit`.
