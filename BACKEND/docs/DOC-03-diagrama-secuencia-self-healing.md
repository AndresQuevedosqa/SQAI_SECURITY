# DOC-03 - Diagrama de secuencia tecnico

## 1. Objetivo
Representar el flujo tecnico end-to-end:
`Execution Engine -> SelfHealing Engine -> Audit Log -> n8n`.

## 2. Diagrama principal

```mermaid
sequenceDiagram
    autonumber
    participant UI as Frontend/UI
    participant EX as Execution Engine
    participant SH as SelfHealing Engine
    participant ST as Staging Service
    participant AL as Audit Log Service
    participant DB as MySQL (self_healing_event)
    participant SP as Script Apply Service
    participant N8 as n8n Webhook

    UI->>EX: POST /api/v1/test-automations/execute
    EX->>EX: Ejecutar paso
    EX->>SH: heal(locatorOriginal, domCandidates)
    SH-->>EX: SelfHealingResultDTO (alternativas, score, source)

    alt Healing aplicado en el paso
        EX->>ST: stage(locatorHealed, executionId)
        EX->>EX: continuar ejecucion
    else Sin alternativa / requiere seleccion
        EX->>EX: PAUSED_WAITING_SELECTION
        EX-->>UI: ejecucion en pausa
    end

    alt Resultado final PASS o PASS_WITH_HEALING
        EX->>ST: getStaged(executionId)
        EX->>AL: insertEvents(status=HEALED)
        AL->>DB: INSERT self_healing_event
        AL->>N8: publish(healing_applied)

        EX->>SP: applyStagedLocators(executionId)
        SP->>SP: update /app/features/*.feature
        SP->>ST: clear(executionId)

        EX->>AL: publishScriptPersistedEvent(...)
        AL->>N8: publish(script_persisted)
    else Resultado final FAIL
        EX->>ST: getStaged(executionId)
        EX->>AL: insertEvents(status=FAILED)
        AL->>DB: INSERT self_healing_event
        AL->>N8: publish(healing_failed)
        EX->>ST: clear(executionId) (rollback)
    end

    EX-->>UI: estado final y reporte
```

## 3. Diagrama de publicacion de eventos de dominio

```mermaid
sequenceDiagram
    autonumber
    participant ALS as SelfHealingAuditLogService
    participant DPE as SelfHealingDomainEventPublisher
    participant N8 as n8n

    ALS->>DPE: publish("healing_applied", payload)
    DPE->>N8: HTTP POST envelope + headers API key

    ALS->>DPE: publish("healing_failed", payload)
    DPE->>N8: HTTP POST envelope + headers API key

    ALS->>DPE: publish("script_persisted", payload)
    DPE->>N8: HTTP POST envelope + headers API key
```

## 4. Invariantes tecnicos
- Los locators healed no se aplican al script durante la corrida, solo al cierre exitoso.
- En fallo posterior, el rollback debe limpiar staging y dejar el script intacto.
- Todo evento de self-healing persistido en DB debe conservar trazabilidad por `organization_id`.
- La publicacion a n8n no debe romper el flujo principal si el webhook falla (manejo defensivo y logs).
