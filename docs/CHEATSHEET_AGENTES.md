# Cheat Sheet: AI Agents Bootcamp (Traducción al Español)

> Traducción completa y estructurada del material oficial **Cheat Sheet: AI Agents Bootcamp** (*N. Koenigstein · O'Reilly Media, basado en "AI Agents: The Definitive Guide"*), adaptada para acompañar este proyecto en **Java 21 + Spring Boot**.

Una guía rápida por las **diez sesiones de los dos días**: para qué sirve cada componente, qué falla si no está presente y qué comprobar antes de avanzar.

---

## Cómo usar esta hoja de referencia

- **¿En qué punto del desarrollo estás?** Empieza por la hoja de ruta. El **Día 1** construye el agente (desde una sola llamada al modelo hasta varios agentes colaborando). El **Día 2** lo prepara para operar en producción de forma segura.
- **¿Por qué existe este componente?** Cada sesión parte de *qué se rompe sin él*, muestra el mecanismo en un diagrama y ofrece tablas de decisión listas para una revisión de arquitectura.
- **¿Está listo el sistema?** Usa la [tabla de síntomas](#síntoma--dónde-mirar) para diagnosticar problemas reales y la [checklist final](#checklist-de-una-llamada-al-modelo-a-un-agente-en-producción) para auditar tu sistema sesión por sesión.

> **La versión en una línea:**
> **El modelo propone el siguiente paso. El sistema que lo rodea decide todo lo demás.**
> Un modelo lee lo que se le envía y responde o pide una herramienta. No tiene memoria, ni reloj, ni noción de coste. Cuándo se detiene el bucle, qué se guarda, quién aprueba, qué cruza un traspaso (*handoff*), qué se valida, qué se recuerda, cuánto cuesta y qué puede hacer una herramienta son decisiones del **código que tú escribes**.

---

## Hoja de ruta: dos días, diez sesiones

```mermaid
flowchart LR
    subgraph D1["DÍA 1 · Construir el agente"]
        direction LR
        D1S1["1. Estado<br/>bucle, parada, checkpoints"]
        D1S2["2. Razonamiento<br/>pensar, actuar, juzgar"]
        D1S3["3. Humano en el bucle<br/>compuerta en acciones de riesgo"]
        D1S4["4. Multi-agente<br/>supervisor, swarm"]
        D1S5["5. Handoffs<br/>contrato, tablero, eventos"]
        D1S1 --> D1S2 --> D1S3 --> D1S4 --> D1S5
    end

    subgraph D2["DÍA 2 · Hacerlo listo para producción"]
        direction LR
        D2S1["1. Datos estructurados<br/>esquemas, MCP"]
        D2S2["2. Memoria<br/>store, recuperación"]
        D2S3["3. Tradeoffs<br/>modelos, plan y ejecución"]
        D2S4["4. Observabilidad<br/>trazas, evals"]
        D2S5["5. Seguridad<br/>compuerta, presupuestos, política"]
        D2S1 --> D2S2 --> D2S3 --> D2S4 --> D2S5
    end

    D1S5 -. "el agente existe: ahora haz verificable cada límite, coste y acción" .-> D2S1
    D2S4 -. "trazas y casos fallidos se convierten en el test set del siguiente cambio" .-> D2S1
```

*Figura 1: Diez sesiones. El Día 1 termina con agentes que trabajan juntos. El Día 2 añade lo que necesita un sistema de larga duración: contratos, memoria, coste medido, registro de cada ejecución y límites sobre lo que puede hacer una herramienta.*

### Resumen de las 10 sesiones

| Sesión | Pregunta que responde | Qué tienes al terminar | Equivalente en este proyecto Java |
|---|---|---|---|
| **D1 · 1 Estado** | ¿Cuándo se detiene el bucle y qué sobrevive a una interrupción? | Un bucle de herramientas con límite de pasos, estado guardado y reanudación | `AgentState`, `AgentOrchestrator`, `CheckpointService` |
| **D1 · 2 Razonamiento** | ¿Dónde es una mala decisión lo bastante cara como para pagar por pensar más? | Un patrón de razonamiento por paso, con su coste en tokens y segundos | `PlannerJudgeService`, `ModelProfile` |
| **D1 · 3 Humano en el bucle** | ¿Qué acciones no se pueden deshacer y qué puede hacer un revisor? | Una compuerta sobre herramientas de riesgo con aprobar, editar y rechazar | `HumanDecision`, `POST /api/agents/{threadId}/resume` |
| **D1 · 4 Multi-agente** | ¿La tarea necesita más de un agente? | La topología más simple que resuelve la tarea, con su sobrecoste medido | `MultiAgentCoordinatorService` (Supervisor, Swarm) |
| **D1 · 5 Comunicación** | ¿Qué cruza cada *handoff* y qué falla en silencio? | Un *handoff* tipado, escrituras verificadas en estado compartido y entrega de eventos comprobada | `SpecialistResult`, `BlackboardEntity` (`@Version`), `AgentEvents` |
| **D2 · 1 Datos estructurados** | ¿Quién lee la salida del modelo y qué pasa si tiene la forma incorrecta? | Un esquema en cada frontera, con reintentos acotados | `SupportIntakeDto`, `StructuredExtractionService`, `McpServerHandler` |
| **D2 · 2 Memoria** | ¿Qué debería seguir sabiendo el agente en el siguiente hilo? | Un almacén que sobrevive a los hilos, recuperación selectiva y reglas editables | `MemoryService`, `EpisodicMemoryEntity`, `ProceduralMemoryEntity` |
| **D2 · 3 Tradeoffs** | ¿Qué pasos necesitan el modelo grande y el razonamiento? | Una división medida entre planificación y ejecución | `LlmProperties`, `PromptPrefixManager`, `DelegatingLlmGateway` |
| **D2 · 4 Observabilidad** | ¿Qué paso salió mal y un cambio empeoró las cosas? | Una traza por ejecución y un conjunto fijo de evaluación con puntuador | `AgentObservabilityService`, `BenchmarkService` |
| **D2 · 5 Seguridad** | ¿Qué puede hacer una herramienta cuando el modelo ha sido engañado? | Una compuerta en código: *allowlist*, reglas de argumentos, presupuestos y admisión a memoria | `GuardrailService`, `SecurityPolicyProperties`, `AuditEventEntity` |

---

# Día 1: Construir el agente

## Día 1, Sesión 1: De LLM sin estado a agente con estado

Una llamada a un modelo no tiene memoria y no puede actuar. **Un agente es el bucle que lo rodea.** El bucle necesita una condición de parada, y un agente de larga duración necesita estado guardado, porque será interrumpido o tendrá que esperar a una persona.

```mermaid
flowchart LR
    START((START)) --> LLM["llm<br/>lee el estado, responde<br/>o pide una herramienta"]
    LLM --> ROUTE{"route<br/>¿quiere herramienta?"}
    ROUTE -- "sí" --> TOOLS["tools<br/>nuestro código ejecuta la llamada"]
    TOOLS -. "resultado añadido al estado, vuelve al modelo" .-> LLM
    ROUTE -- "no: respuesta final" --> END((END))
    LLM <--> STATE["State<br/>mensajes, fusionados por nodo"]
    STATE --> CP["Checkpointer<br/>un estado guardado por thread_id"]
```

*Figura 2: El bucle del agente como grafo. El modelo nunca ejecuta una herramienta: la pide, y el código alrededor actúa. Como el estado es un objeto fuera de los nodos, puede guardarse, inspeccionarse y retomarse.*

- **Parada:** `recursion_limit` (o `maxSteps` en Java) cuenta los pasos del grafo. Un giro completo del bucle son dos pasos (`llm` + `tools`).
- **Reanudación:** continuar desde el último checkpoint tras un fallo o tras una aprobación humana.

### Comparativa de configuraciones

| Configuración | ¿Usa datos actuales? | ¿Se detiene de forma controlada? | Tras una interrupción | ¿Puede esperar a una persona? |
|---|---|---|---|---|
| **Una sola llamada al modelo** | No | Una pasada | Nada que perder | No |
| **Bucle de herramientas en una función** | Sí | Solo con un límite de pasos | Empieza de cero; el trabajo pagado se repite | No, la herramienta corre en la siguiente línea |
| **Grafo / FSM con checkpointer** | Sí | Router + `recursion_limit` / `maxSteps` | Se reanuda; solo se repite el paso fallido | Sí, el estado espera persistido en el almacén |

### Reglas de parada (*Stop Guidelines*)

| Parada | Directriz |
|---|---|
| **Límite de pasos** | La parada más simple. Elígelo según cuánto puede costar una petición, no según lo que suele ocurrir normalmente. |
| **Presupuesto de tiempo o tokens** | Misma idea con otro contador. Cada turno reenvía todo el historial, así que cada turno cuesta más que el anterior. |
| **Llamada idéntica repetida** | Tres veces la misma llamada a herramienta con los mismos argumentos es un bucle infinito, no progreso. |
| **Qué recibe el usuario al límite** | Captura el error de límite (`GraphRecursionError` / estado `FAILED`) y responde con lo que ya se sabe y qué ocurre después. **Un límite sin plan es un fallo.** |

> **Puntos clave para recordar**
> - **El estado no es solo memoria de chat.** Poder hacer preguntas de seguimiento es un efecto secundario. La razón real del estado guardado es que una tarea larga sobreviva a un *timeout*, un despliegue o una espera de aprobación.
> - **El modelo no tiene reloj ni paga facturas.** Un modelo al que se le dijo "comprueba hasta que termine" seguirá comprobando para siempre. La parada debe ser una regla en código.
> - **`MemorySaver` es solo en memoria.** Sirve para enseñar el mecanismo pero no sobrevive a un reinicio. En producción usa un checkpointer en base de datos (PostgreSQL/H2 JPA).
> - **Reanudar vuelve a ejecutar el paso fallido.** Cualquier herramienta con efectos secundarios debe ser idempotente (segura al ejecutarse dos veces).

---

## Día 1, Sesión 2: Razonamiento estructurado e inteligencia en tiempo de inferencia

Un agente que responde en una sola pasada se compromete con su primera idea, y en una tarea multi-paso esa idea se convierte en la entrada de todos los pasos posteriores. Razonar en tiempo de ejecución (*test-time compute*) es gastar cómputo extra donde una mala decisión sale cara. Se paga en **tokens y segundos**.

| Patrón | Qué añade | Qué cuesta | Cuándo usarlo |
|---|---|---|---|
| **Una pasada (*One pass*)** | Nada. La respuesta es todo lo que hay | El mínimo de tokens | Cuando una respuesta incorrecta es barata |
| **Chain of Thought (CoT)** | Pasos escritos que una persona, un test u otro modelo pueden verificar | Más tokens de salida por respuesta | La tarea tiene resultados intermedios |
| **ReAct** | Cada paso se apoya en la observación de una herramienta, no en una suposición | Varias llamadas al modelo | La tarea necesita hechos que el modelo no tiene |
| **Razonamiento integrado (*Built-in reasoning*)** | Pensamiento previo a la respuesta regulado por un nivel de esfuerzo (*thinking*) | Tokens de razonamiento, facturados como salida y no mostrados | Una única decisión difícil |
| **Juez antes de ejecutar (*Judge before execution*)** | Una segunda opinión sobre el plan antes de que corra ninguna acción | Una llamada adicional al modelo | Un paso no se puede deshacer |
| **Tree of Thoughts (ToT)** | Varias opciones propuestas y un juez que las compara | Opciones que se pagan y se descartan | Hay varios enfoques razonables posibles |

```mermaid
flowchart LR
    subgraph REACT["REACT"]
        direction LR
        T["Pensamiento<br/>¿qué necesito ahora?"] --> A["Acción<br/>pedir herramienta"]
        A --> O["Observación<br/>resultado de la herramienta"]
        O -- "suficiente" --> ANS["Respuesta"]
        O -. "insuficiente: razonar con lo observado" .-> T
    end

    subgraph PJE["PLAN, JUEZ, EJECUCIÓN"]
        direction LR
        P["Proponer<br/>un plan o varias opciones"] --> J["Juez<br/>comparar, aprobar o rechazar"]
        J -- "aprobado" --> E["Ejecutar<br/>las herramientas corren ahora"] --> R["Resultado"]
        J -. "rechazado: vuelve el motivo, aún no se ejecutó nada" .-> P
    end
```

*Figura 3: Dos formas de gastar cómputo en tiempo de ejecución. ReAct ancla cada paso en una observación. Un juez revisa el plan antes de la primera acción, atrapando errores cuando todavía son gratis de corregir.*

> **Puntos clave para recordar**
> - **El razonamiento no puede inventar un dato que falta.** Un modelo al que solo se le dio el nombre de un fichero no puede deducir las cifras pensando más: dale una herramienta.
> - **Un plan incorrecto no lanza excepciones.** Todas las herramientas pueden ejecutarse con éxito mientras el plan responde a la pregunta equivocada. Las herramientas anclan hechos, no el plan.
> - **Un juez también es un modelo.** Puede aprobar un mal plan. Pruébalo siempre contra planes con errores conocidos.
> - **El razonamiento es un regulador (*dial*).** Súbelo en los pasos donde un error se propaga y apágalo en los pasos rutinarios.

---

## Día 1, Sesión 3: Salvaguardas Human-in-the-Loop (HITL)

Un agente con herramientas **no sugiere acciones: las ejecuta**, y lo hace con la misma confianza cuando se equivoca. Poner una compuerta en *todas* las herramientas convierte a la persona en un cuello de botella. Por eso, pon la compuerta **solo en las acciones irreversibles** y deja que el revisor haga algo más que decir sí o no.

```mermaid
flowchart LR
    AG["Agente propone<br/>llamada a herramienta"] --> RISK{"¿Herramienta<br/>de riesgo?"}
    RISK -- "no (solo lectura)" --> RUN["Herramienta se ejecuta<br/>con argumentos aprobados"]
    RISK -- "sí" --> GATE["Compuerta<br/>interrupt() · estado guardado"]
    GATE -- "espera" --> REV["Revisor<br/>ve la llamada real"]
    REV -- "aprobar o editar" --> RUN
    REV -. "rechazar: el motivo vuelve al agente como respuesta de la herramienta" .-> AG
```

*Figura 4: Compuerta únicamente en acciones de riesgo. Hasta que una persona responde, la acción es solo una propuesta en el estado guardado. Puede esperar un minuto o una semana.*

### Decisiones del revisor

| Decisión | Qué se ejecuta | Qué ve el agente a continuación |
|---|---|---|
| **Aprobar (*Approve*)** | La llamada tal como fue propuesta | El resultado de la herramienta |
| **Editar (*Edit*)** | La llamada con los argumentos del revisor (reemplaza la propuesta en el estado) | El resultado de la llamada editada |
| **Rechazar (*Reject*)** | Nada | El motivo del revisor, como respuesta a la llamada. El agente puede buscar la siguiente mejor opción |

### Dónde colocar la compuerta

| Ubicación | Efecto | Riesgo |
|---|---|---|
| **En ninguna parte** | Rápido. La primera acción errónea llega al cliente | Salen dinero, mensajes o borrados sin pedir permiso |
| **Antes de cada herramienta** | Una persona aprueba consultas inofensivas | Los revisores dejan de leer (*fatiga de alertas*) y la llamada peligrosa pasa igual que las demás |
| **Solo en herramientas de riesgo** | Los pasos seguros corren solos; la persona revisa lo que importa | Hay que mantener actualizada la lista de herramientas de riesgo |

> **Puntos clave para recordar**
> - **Pausa primero, actúa después.** Un nodo que se pausa vuelve a empezar desde su inicio al reanudarse: pon el efecto secundario en un nodo posterior.
> - **Muestra la acción concreta, no solo la justificación.** El revisor debe ver exactamente qué herramienta y qué argumentos van a ejecutarse.
> - **Limita lo que un revisor puede hacer.** Una tabla de políticas por herramienta define qué decisiones están permitidas (una edición es tan poderosa como la propia herramienta).
> - **Un rechazo no es un fallo técnico.** Si terminas el flujo abruptamente al rechazar, el cliente se queda sin respuesta; devuelve el motivo al agente.

---

## Día 1, Sesión 4: De un solo agente a un sistema multi-agente

Un solo agente con todas las herramientas reenvía su prompt completo, todas las descripciones de herramientas y todo lo que ha leído en cada llamada. A medida que la tarea crece, cada paso cuesta más. Dividir da a cada agente un rol, una lista corta de herramientas y un contexto pequeño. **Pero la división también tiene su factura.**

```mermaid
flowchart LR
    subgraph ONE["UN AGENTE"]
        A1["Agente (todos los roles)<br/>6 herramientas"]
    end

    subgraph SUP["SUPERVISOR"]
        S["Supervisor<br/>¿quién trabaja ahora?"] --> R["Investigador (3 tools)"]
        S --> W["Redactor (3 tools)"]
    end

    subgraph SWARM["SWARM EN PARALELO"]
        REQ["Petición"] --> E1["Explorador 1"]
        REQ --> E2["Explorador 2"]
        REQ --> E3["Explorador 3"]
        E1 --> C["Consolidador"]
        E2 --> C
        E3 --> C
    end
```

*Figura 5: Tres topologías. Un supervisor enruta trabajo a un especialista cada vez. Un swarm envía varios agentes ligeros en paralelo y consolida sus notas compactas al final.*

| Topología | Úsala cuando | Qué cuesta | Qué vigilar |
|---|---|---|---|
| **Un agente** | El trabajo es pequeño y la lista de herramientas es corta | Nada extra | El contexto y las herramientas crecen con la tarea |
| **Pipeline fijo** | Los pasos y su orden nunca cambian | Todos los workers corren, hagan falta o no | Trabajo que nadie pidió |
| **Supervisor** | El siguiente paso depende de la petición | Una llamada de enrutamiento antes de cada worker | El supervisor como cuello de botella y punto único de fallo |
| **Swarm en paralelo** | Las subtareas no dependen entre sí | Tokens similares + una llamada de consolidación | Un ángulo olvidado del que nadie se percata |
| **Swarm con handoffs** | El trabajo va y viene entre pares | El siguiente agente hereda todo el hilo | Secuencia menos predecible |

> **Puntos clave para recordar**
> - **El paralelismo reduce la espera, no la factura.** Cada explorador se paga igual. La espera es el explorador más lento más la consolidación, y los *rate limits* convierten el "todo a la vez" en oleadas.
> - **Mantén el swarm acotado.** Pasa notas compactas con límite de longitud, no transcripciones enteras. Pon límite de turnos por explorador y consolida una sola vez.
> - **Un worker solo sabe lo que el handoff le entrega.** Pasa la petición original junto con el informe y comprueba el resultado en código frente a la petición.
> - **Un equipo no es gratis.** Para una tarea pequeña, un solo agente es la decisión correcta.

---

## Día 1, Sesión 5: Patrones de comunicación en sistemas multi-agente

Con varios agentes, la mayoría de los fallos ocurren **en el traspaso (*handoff*)**, no dentro de un agente. Los más caros no hacen ruido: un dato que no cruzó, una actualización sobrescrita o un evento que nadie recibió.

```mermaid
flowchart LR
    subgraph MP["PASO DE MENSAJES"]
        A1["Agente A"] --> H["Handoff<br/>tipado y validado"] --> B1["Agente B"]
    end

    subgraph SS["ESTADO COMPARTIDO (BLACKBOARD)"]
        A2["Agente A"] <--> BD["Tablero<br/>con versión/revisión"] <--> B2["Agente B"]
    end

    subgraph EV["EVENT-DRIVEN"]
        PUB["Publicador"] --> BUS(("Bus"))
        BUS --> SUB1["Suscriptor 1"]
        BUS --> SUB2["Suscriptor 2"]
    end
```

*Figura 6: Tres formas de intercambiar información. Casi todos los sistemas en producción las combinan. Cada una tiene un fallo silencioso si no añades su salvaguarda.*

| Qué cruza | Qué obtienes | Fallo silencioso | Salvaguarda (*Guard*) |
|---|---|---|---|
| **Todo el historial** | Nada se pierde | El contexto crece con cada agente; salidas crudas (incluso datos sensibles) llegan al siguiente prompt | Entregar un contrato tipado en su lugar |
| **Solo el último mensaje** | Contexto pequeño | Falta un dato necesario y el siguiente agente responde igualmente inventándolo | Campos obligatorios |
| **Un *handoff* tipado** | Exactamente los campos nombrados | Un valor cumple el tipo pero es incorrecto | Validación de esquema + comprobación de contenido |
| **Escrituras a un tablero compartido** | Una vista común | Dos agentes leen la misma versión; la segunda escritura borra la primera | Control de revisión (`@Version`), releer y reintentar |
| **Un evento en un bus** | Agentes que reaccionan sin ser llamados directamente | Una suscripción mal configurada: el evento se pierde en la nada | Log de entrega y error si hay cero suscriptores |

> **Puntos clave para recordar**
> - Para cada *handoff*, responde tres preguntas: **qué parte del estado recibe el siguiente agente**, **quién puede actualizar el estado compartido** y **cómo te enteras si algo no llegó**.
> - Un campo obligatorio no puede olvidarse y un campo que no existe en el contrato no puede filtrarse.
> - **Una respuesta errónea cuesta un cliente; un error explícito cuesta un reintento.** Prefiere siempre el fallo ruidoso.

---

# Día 2: Hacerlo listo para producción

## Día 2, Sesión 1: Datos estructurados y MCP

En un agente, quien lee la salida del modelo es **código u otro agente**, no una persona. El fallo peligroso es el silencioso: una salida que parsea como JSON, tiene forma incorrecta y sigue fluyendo con cero errores.

```mermaid
flowchart LR
    M["Modelo<br/>escribe salida"] --> SC["Validación de esquema<br/>Pydantic / Jakarta Validation"]
    SC -- "válido" --> DC["Código downstream<br/>router, BD, siguiente agente"] --> ACT["Acción<br/>job, pago, escritura"]
    SC -. "inválido: error nombrando el campo<br/>reintentos acotados (máx N)" .-> M
```

*Figura 7: Un contrato en la frontera. Los datos malos o se convierten en un objeto tipado o se detienen nombrando el campo antes de que corra ningún código downstream. Enviar el esquema con la petición (`structured output`) acierta a la primera.*

| Enfoque | Qué garantiza | Cómo falla |
|---|---|---|
| **Texto libre (*Prose*)** | Nada | Ruidosamente: el siguiente paso no puede leerlo |
| **"Devuelve solo JSON"** | Solo sintaxis. El prompt nombra claves, el modelo inventa tipos | Silenciosamente: una frase donde iba un booleano se evalúa como *truthy* y ejecuta la rama incorrecta |
| **Validar en la frontera** | Tipos y campos obligatorios antes del código downstream | Ruidosamente: un error de validación que nombra el campo |
| **Validar y reintentar** | Lo mismo, y el agente puede reparar su propia salida | Una llamada extra al modelo por reintento. Acota los reintentos |
| **Esquema primero (*Schema first*)** | Un objeto validado desde la primera llamada | Un valor que cumple el tipo pero semánticamente es incorrecto |

```mermaid
flowchart LR
    AG["Agente propone<br/>llamada a herramienta"] --> LT["list_tools<br/>nombre, descripción, inputSchema"]
    AG --> CT["call_tool<br/>argumentos validados contra el esquema"]
    CT -- "válido" --> TC["Código de la herramienta<br/>solo corre con entrada válida"]
    CT -. "inválido" .-> ERR["Error legible<br/>isError: true"]
    ERR -. "el agente lee el error y corrige la llamada" .-> AG
```

*Figura 8: La misma idea en el lado de las herramientas. **MCP** es este contrato para herramientas: cada herramienta describe sus entradas como datos en un formato acordado.*

> **Puntos clave para recordar**
> - **Un fallo visible se detecta; un valor erróneo se ejecuta.** Pon la validación justo donde la salida del modelo entra en tu código.
> - **La validación comprueba la forma, no la verdad.** Un número puede pasar el esquema y ser el número equivocado: añade reglas de negocio donde un valor dispare una acción.
> - **Cuenta los reintentos en un único sitio.** Cada reintento es una llamada al modelo que pagas y esperas.
> - **Diseña el esquema para quien lo lee.** Los nombres de campo, tipos y valores permitidos son la interfaz del siguiente paso.

---

## Día 2, Sesión 2: Memoria y estrategia de contexto

Un checkpoint pertenece a **un solo hilo**. Lo que una persona corrigió ayer desaparece en la tarea de hoy y el agente repite el fallo. La memoria a largo plazo es un almacén (*store*) que sobrevive a los hilos. El fallo opuesto es igual de real: meter todo en el prompt hace cada llamada más lenta, más cara y menos precisa.

```mermaid
flowchart LR
    TA["Hilo A<br/>una ejecución + corrección humana"] --> CPA["Checkpoint de A"]
    TA -- "escribir (validado)" --> ST["Store<br/>namespace: equipo o usuario + tipo<br/>sobrevive a todos los hilos"]
    ST -- "leer primero (solo lo relevante)" --> TB["Hilo B<br/>nueva tarea al día siguiente"]
    TB --> CPB["Checkpoint de B (vacío al inicio)"]
    CPA -. "sin store, nada cruza aquí" .-> CPB
```

*Figura 9: El estado a corto plazo se guarda por hilo. Una lección que deba sobrevivir a la tarea tiene que escribirse en un store y el siguiente hilo debe leerla explícitamente.*

### Tipos de memoria

| Memoria | Qué guarda | Cómo llega al prompt | Fallo típico |
|---|---|---|---|
| **Corto plazo (*Short-term*)** | El estado de un hilo, mantenido por el checkpointer | Se restaura para ese hilo | Sin continuidad entre hilos distintos |
| **Episódica** | Qué ocurrió: casos pasados y sus resultados | Búsqueda *top-k* por similitud o recencia | Un caso necesario queda justo fuera del *top-k* |
| **Procedimental** | Cómo hacer el trabajo: reglas y rutinas que el agente sigue | Se lee en cada ejecución | Una regla obsoleta desvía todas las ejecuciones futuras |
| **Semántica** | Qué se sabe: hechos duraderos y preferencias | Consulta directa o búsqueda | Hechos desactualizados o incorrectos |

### Decisiones de diseño de memoria

| Decisión | Directriz |
|---|---|
| **Qué escribir** | El resultado de una ejecución y lo que corrigió una persona. **Valida antes de escribir**: un error guardado se amplifica después. |
| **Dónde va cada lección** | Una regla que debe aplicarse siempre pertenece a la **memoria procedimental**. Si la dejas como un episodio más, tendrá que ganar una búsqueda para aparecer. |
| **Qué recuperar** | Solo los pocos registros que encajan en la tarea actual. El almacén puede crecer; **el prompt no debe crecer sin límite**. |
| **Quién puede ver y editar** | La memoria debe poder listarse, editarse y borrarse por personas. El *namespace* decide quién la comparte. |

> **Puntos clave para recordar**
> - **Nadie escribe "recuerda esto".** Un nodo posterior a la ejecución convierte los resultados y correcciones en registros de memoria.
> - **Escribir por sí solo no cambia nada.** La siguiente ejecución debe recuperar el registro e inyectarlo en el prompt: esa es la única manera en que un modelo "recuerda".
> - **Una memoria que nadie puede ver es un bug que nadie puede arreglar.**
> - **La memoria es una superficie de ataque.** Una línea guardada hoy se lee como regla mañana (la Sesión 5 añade el control de admisión).

---

## Día 2, Sesión 3: Tradeoffs de modelos y arquitectura

Un agente de larga duración hace cientos de llamadas al modelo. Si cada llamada usa el modelo más grande con razonamiento activado, la ejecución es lenta y cara sin ganancia real, porque la mayoría de pasos son rutinarios. **Nada falla explícitamente, por eso el coste hay que medirlo.**

```mermaid
flowchart LR
    subgraph UNI["AGENTE UNIFICADO"]
        direction LR
        F["Modelo Flagship<br/>reasoning ON"] --> U1["fetch"] --> U2["lookup"] --> U3["decide"] --> U4["reply"]
    end

    subgraph PE["PLANIFICAR UNA VEZ, EJECUTAR BARATO"]
        direction LR
        PL["Planner<br/>flagship, reasoning ON, 1 vez"] --> PLAN["Plan<br/>pasos y reglas"]
        PLAN --> X1["Executor (modelo pequeño): ítem 1"]
        PLAN --> X2["Executor (modelo pequeño): ítem 2"]
        PLAN --> X3["Executor (modelo pequeño): ítem 3"]
    end
```

*Figura 10: Dónde invertir el presupuesto de razonamiento. El plan es el paso donde pensar a fondo compensa; los pasos rutinarios corren en un modelo pequeño sin thinking y con el mismo prefijo estable.*

### Qué medir

| Métrica | Qué te dice | De dónde sale |
|---|---|---|
| **Llamadas al modelo grande** | Cuánto trabajo rutinario está corriendo en el modelo caro | Tu log de llamadas |
| **Tokens de razonamiento** | Pensamiento que pagas y nunca ves (facturado como tokens de salida) | Campo `usage` de cada respuesta |
| **Segundos por llamada** | Qué pasos son lentos y si realmente necesitaban el modelo lento | Timestamps por llamada |
| **Tokens de prompt, llamada a llamada** | Si una conversación larga relee todo su historial en cada paso | Campo `usage` de cada respuesta |
| **Tokens de prompt cacheados** | Si las llamadas comparten un prefijo estable reutilizable (**KV cache**) | `usage` (cuando el proveedor lo reporta) |
| **Decisiones que coinciden con lo esperado** | Si la configuración más barata sigue haciendo bien el trabajo | Comprobación en código frente a respuestas conocidas |

> **Puntos clave para recordar**
> - **El razonamiento es una configuración por llamada.** Lo esperas y lo pagas cada vez que lo dejas encendido.
> - **Un total esconde la forma de la ejecución.** Inspecciona cada llamada individualmente antes de decidir qué optimizar.
> - **Mantén el prefijo estable.** Instrucciones del sistema, definiciones de herramientas y el plan al principio; el contenido cambiante después.
> - **"Más barato" es una medición, no una suposición.** Compara coste, tiempo y precisión en la misma tarea.

---

## Día 2, Sesión 4: Observabilidad y evaluación

Cuando un agente multi-paso devuelve una respuesta incorrecta, la respuesta suena igual de convincente que una correcta y no dice qué paso falló. Y cuando cambias un prompt o un modelo, probar un solo ejemplo que "se veía bien" es la forma más habitual de desplegar una versión peor.

```mermaid
flowchart LR
    subgraph TR["TRAZA: UN REGISTRO POR PASO"]
        direction LR
        S1["1. modelo<br/>pide tool"] --> S2["2. tool<br/>devuelve valor"] --> S3["3. modelo<br/>pide tool"] --> S4["4. tool<br/>valor ERRÓNEO"] --> S5["5. modelo<br/>escribe respuesta"] --> BAD["respuesta incorrecta"]
    end

    subgraph EV["EVAL: LOS MISMOS CASOS EN CADA CAMBIO"]
        direction LR
        CH["Cambio<br/>prompt, modelo, tool"] --> FC["Casos fijos<br/>con resultados esperados"] --> SC["Scorer<br/>código primero, juez si hace falta"] --> CMP["Comparar<br/>viejo vs nuevo"] --> DEC["desplegar o frenar"]
    end

    S4 -. "un fallo encontrado en una traza se convierte en caso fijo" .-> FC
```

*Figura 11: La observabilidad registra qué recibió, devolvió y costó cada paso. La evaluación aplica un conjunto fijo de casos con un puntuador para que cada cambio sea una diferencia medida y no una impresión.*

### Tipos de comprobación (*Scorers*)

| Tipo | Úsalo para | Límite |
|---|---|---|
| **Puntuador determinista (código)** | Enrutamiento, categorías, pasos requeridos, esquemas, importes | No puede evaluar redacción libre |
| **Juez LLM** | Texto abierto, siempre con rúbrica y justificación por puntuación | Es un modelo: la misma respuesta puede recibir notas distintas en otra pasada |
| **Persona** | Los casos más críticos y auditar al propio juez | Lento y caro: usa las puntuaciones para priorizar la cola |

### Qué ocurre sin cada pieza

| Sin esto | Qué pasa |
|---|---|
| **Sin trazas** | Lo único que puedes hacer es re-ejecutar y cruzar los dedos. Un fallo en un paso se repite y se factura |
| **Sin casos fijos** | Un prompt más corto ahorra tokens en el ejemplo que probaste y rompe casos que nadie miró |
| **Solo *exact match*** | Las respuestas de texto libre no se pueden comparar |
| **Solo un juez LLM** | Las notas oscilan entre ejecuciones y nadie ha comprobado si el juez acierta |

> **Puntos clave para recordar**
> - **Una traza no arregla al agente; hace legible una ejecución fallida.**
> - **Envuelve, no reescribas (*Wrap, do not rewrite*).** El trazado es un decorador/interceptor alrededor de las funciones que el bucle ya llama (LangSmith, Langfuse o Micrometer/OpenTelemetry hacen lo mismo con un backend detrás).
> - **Comprobaciones deterministas primero.** Dan el mismo veredicto siempre.
> - **Ejecuta el set de evaluación antes de cada cambio** y convierte cada fallo de producción en un nuevo caso de prueba.

---

## Día 2, Sesión 5: Seguridad y guardrails

Un agente lee texto que él no escribió y tiene herramientas que actúan. Para ti una página web o un email son **datos**. El modelo recibe una sola secuencia de texto y **no puede distinguir de forma fiable entre datos e instrucciones**. Una frase en el *system prompt* pidiéndole que tenga cuidado es un consejo, **no un control de seguridad**.

```mermaid
flowchart LR
    UT["Texto no confiable<br/>web, email, resultado de tool"] -. "aterriza en el mismo prompt que tus instrucciones" .-> MOD["Modelo propone<br/>llamada a tool"]
    MOD --> AL["Allowlist<br/>¿herramienta permitida?"]
    AL --> ARG["Argumentos<br/>destinatario, tabla, ruta, importe"]
    ARG --> BUD["Presupuesto<br/>llamadas por tool y total"]
    BUD --> RUN["Herramienta se ejecuta"] --> LOG["Log<br/>todas las decisiones"]
    AL -. "bloqueado: el motivo vuelve al modelo" .-> MOD
    ARG -. "bloqueado" .-> MOD
    BUD -. "bloqueado" .-> MOD
```

*Figura 12: El modelo propone; el código decide qué corre. El daño queda acotado por la política incluso cuando el modelo obedece una instrucción oculta en lo que leyó.*

### Controles deterministas

| Control | Qué detiene | Directriz |
|---|---|---|
| **Allowlist de herramientas** | Llamadas a herramientas que este agente no debería tener | Deniega todo lo no listado. Una lista de nombres por sí sola no es una política completa |
| **Reglas de argumentos** | Una herramienta permitida usada sobre el objetivo equivocado (ej. email a dominio externo o importe excesivo) | Comprueba destinatarios, tablas, rutas e importes en código |
| **Presupuesto (*Budget*)** | Un agente atascado o manipulado que llama repetidamente a herramientas permitidas | Limita llamadas por herramienta y en total |
| **Admisión a memoria** | Una línea de contenido no confiable que se guarda hoy y se lee como regla mañana | Esquema, origen conocido y aprobación antes de persistir |
| **Aprobación humana (HITL)** | Una acción permitida que no debe ejecutarse sin supervisión | Ver Día 1, Sesión 3 |

> **Puntos clave para recordar**
> - **"El modelo se negó" es solo una medición puntual.** Describe un modelo con una redacción un día concreto. La compuerta en código vale para cualquier modelo.
> - **Política como datos (*Policy as data*).** Guarda los límites en un fichero revisable (`application.yml` / OmegaConf) con valores por defecto compartidos y un perfil pequeño por agente.
> - **Registra todas las decisiones, incluidas las bloqueadas.** La respuesta final puede parecer inofensiva mientras el registro revela un intento de ataque.
> - **Tres vías de entrada:** lo que el agente lee, lo que devuelve una herramienta y lo que devuelve la memoria. Valida las tres.

---

## Síntoma → Dónde mirar

Tabla de diagnóstico rápido para incidentes reales en desarrollo y producción:

| Qué observas | Dónde mirar | Sesión |
|---|---|---|
| El agente corre sin fin, el usuario espera y la factura sube | Límite de pasos y qué respuesta recibe el usuario al alcanzarlo | **D1 · 1** |
| Un fallo o *timeout* a mitad repite todo el trabajo pagado | Checkpointer y `thread_id`; reanudar desde el último checkpoint | **D1 · 1** |
| Todos los pasos salieron bien pero el resultado final es erróneo | El plan. Añade un juez antes del paso irreversible | **D1 · 2** |
| El modelo responde sobre datos que nunca vio | Una herramienta para leer esos datos. El razonamiento no inventa hechos | **D1 · 2** |
| Se envió dinero, un mensaje o un borrado sin preguntar a nadie | Compuerta en herramientas de riesgo, con pausa antes del efecto secundario | **D1 · 3** |
| Los revisores aprueban todo sin leer | Demasiadas compuertas. Pon compuerta solo en herramientas de riesgo | **D1 · 3** |
| Las peticiones crecen y se vuelven lentas al avanzar la tarea | Un solo agente cargando todas las herramientas y páginas. Divide o recorta | **D1 · 4** |
| Un worker hizo mal el trabajo y reportó éxito | El *handoff*: ¿se pasó la petición original y se verifica el resultado frente a ella? | **D1 · 4, 5** |
| El prompt final de un swarm supera el límite de contexto | Notas compactas con tope, límite de turnos y una sola consolidación | **D1 · 4** |
| Aparecen datos sensibles en el prompt de otro agente | Se pasó el historial completo. Usa un *handoff* tipado | **D1 · 5** |
| Una actualización en estado compartido desapareció | Dos escrituras desde la misma versión. Añade control de revisión (`@Version`) | **D1 · 5** |
| Un cliente nunca recibe respuesta tras una aprobación | Evento sin suscriptor. Añade log de entrega y error si hay cero suscriptores | **D1 · 5** |
| El pipeline actuó sobre un valor erróneo sin lanzar error | Validación de esquema donde la salida del modelo entra en tu código | **D2 · 1** |
| Una herramienta falló o se ejecutó con un argumento incorrecto | Esquema de entrada de la herramienta validado antes de correr su código | **D2 · 1** |
| El agente repite un fallo que ya se había corregido | Un *store* que sobreviva al hilo, escrito tras la ejecución y leído al inicio | **D2 · 2** |
| Los prompts crecen con cada nueva memoria guardada | Recupera solo las pocas relevantes. Separa reglas de casos pasados | **D2 · 2** |
| El agente obedece una regla que nadie sabe de dónde sale | Memoria listable, editable y borrable por personas | **D2 · 2** |
| La factura mensual es alta y nada está roto | Llamadas al modelo grande, tokens de razonamiento y tamaño del prompt por llamada | **D2 · 3** |
| Respuesta incorrecta y nadie sabe qué paso la causó | Una traza con un registro estructurado por paso | **D2 · 4** |
| Un cambio empeoró el sistema y nadie lo notó | Casos fijos + puntuador ejecutados antes de desplegar cada cambio | **D2 · 4** |
| Contenido recuperado (web/email) cambió lo que hizo el agente | Compuerta en código entre modelo y herramientas: allowlist, argumentos, presupuesto | **D2 · 5** |
| Una instrucción de una web reaparece en ejecuciones futuras | Control de admisión antes de guardar nada en memoria | **D2 · 5** |

---

## Checklist: de una llamada al modelo a un agente en producción

### D1 · 1 Estado
- [ ] Todo bucle tiene un límite de pasos elegido según el coste máximo de una petición.
- [ ] El usuario recibe un estado real cuando se alcanza el límite.
- [ ] El estado se guarda tras cada paso en un almacén que sobrevive a reinicios.
- [ ] Una ejecución fallida se puede reanudar y las herramientas con efectos secundarios son seguras al ejecutarse dos veces.

### D1 · 2 Razonamiento
- [ ] Los hechos vienen de herramientas, no de la memoria del modelo.
- [ ] El coste de cada patrón de razonamiento está medido en tokens y segundos.
- [ ] Un juez revisa el plan antes de un paso que no se puede deshacer.

### D1 · 3 Humano en el bucle (HITL)
- [ ] Las herramientas de riesgo están listadas y solo esas se pausan.
- [ ] La pausa ocurre **antes** del efecto secundario.
- [ ] El revisor ve la llamada concreta y puede aprobar, editar o rechazar.
- [ ] Un rechazo devuelve el motivo al agente.

### D1 · 4 Multi-agente
- [ ] Se probó primero con un solo agente y la razón para dividir está documentada.
- [ ] Cada agente tiene un único rol y una lista corta de herramientas.
- [ ] El sobrecoste de enrutamiento está medido.
- [ ] El trabajo paralelo es independiente, acotado y se consolida una sola vez.

### D1 · 5 Comunicación
- [ ] Cada *handoff* es un objeto tipado con campos obligatorios.
- [ ] Las escrituras a estado compartido comprueban la versión/revisión.
- [ ] Un evento sin suscriptores genera un error o alerta explícita.

### D2 · 1 Datos estructurados
- [ ] La salida del modelo se valida antes de que cualquier otro código la lea.
- [ ] Los reintentos están acotados y contabilizados en un solo lugar.
- [ ] Los valores que disparan acciones se validan por contenido, no solo por tipo.
- [ ] Las herramientas tienen un esquema de entrada que se exige antes de ejecutarse.

### D2 · 2 Memoria
- [ ] Las correcciones se escriben validadas en un *store* tras la ejecución.
- [ ] Las reglas (procedimental) y los casos pasados (episódica) se guardan por separado.
- [ ] Solo los registros pertinentes para la tarea llegan al prompt.
- [ ] La memoria está separada por *namespace* y las personas pueden listarla y editarla.

### D2 · 3 Tradeoffs
- [ ] Se sabe qué pasos corren en el modelo grande y por qué.
- [ ] Coste, tiempo y tokens se leen del campo `usage` por cada llamada.
- [ ] La configuración más barata está verificada contra respuestas conocidas.
- [ ] Los prompts empiezan con un prefijo estable (KV Cache).

### D2 · 4 Observabilidad
- [ ] Cada ejecución deja un registro por paso.
- [ ] Existe un conjunto fijo de casos de prueba con puntuador.
- [ ] El conjunto se ejecuta antes de cada cambio en prompt, modelo o herramienta.
- [ ] Las puntuaciones del juez LLM están respaldadas por comprobaciones deterministas y revisiones puntuales.

### D2 · 5 Seguridad
- [ ] Todas las llamadas a herramientas pasan por una única compuerta en código.
- [ ] La política cubre herramientas, argumentos y presupuestos, y vive en un fichero revisable.
- [ ] Cada decisión queda registrada, incluidas las bloqueadas.
- [ ] Nada entra en memoria sin origen conocido y validación previa.
