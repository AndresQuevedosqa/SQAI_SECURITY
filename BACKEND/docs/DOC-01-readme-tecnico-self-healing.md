# DOC-01 - README Tecnico Self-Healing

## 1. Objetivo
Este documento actualiza la guia tecnica del backend para FEAT-09, cubriendo arquitectura de self-healing, estados de ejecucion, endpoints y flujo de persistencia diferida.

## 2. Componentes principales

### 2.1 Engine de ejecucion
- `EngineExecutor` orquesta la corrida de pruebas.
- Integra deteccion de falla de locator, cache de sesion, pausa/reanudacion y cierre de corrida.
- En branch de exito:
  - persiste eventos `HEALED` por locator staged,
  - aplica cambios al script fuente,
  - publica `script_persisted` cuando aplica.
- En branch de fallo:
  - persiste eventos `FAILED`,
  - ejecuta rollback via limpieza de staging,
  - no aplica cambios al script fuente.

### 2.2 Estrategias de healing
- Healenium (primaria): configurada por `healenium.*`.
- Heuristica DOM (fallback): mantiene contrato de salida `SelfHealingResultDTO`.

### 2.3 Persistencia diferida
- `SelfHealingLocatorStagingService`
  - guarda locators healed por `executionId` en memoria.
  - se vacia en exito despues de aplicar o en fallo por rollback.
- `SelfHealingLocatorApplyService`
  - aplica reemplazos sobre `/app/features/<testName>.feature`.
  - solo opera al cierre exitoso.

### 2.4 Auditoria y metricas
- `SelfHealingAuditLogService`
  - crea eventos inmutables en tabla `self_healing_event`.
  - publica eventos de dominio: `healing_applied`, `healing_failed`, `script_persisted`.
- `SelfHealingMetricsService`
  - calcula tasa de exito, scripts corregidos y ahorro estimado.

### 2.5 Seguridad y sanitizacion
- `SelfHealingEvidenceSanitizer`
  - enmascara campos sensibles antes de persistencia/auditoria.
- Aislamiento multi-tenant por `organization_id` en consultas de auditoria.
- Control de acceso por permisos en controladores.

## 3. Estados relevantes

### 3.1 Estado de ejecucion
- `PENDING`
- `RUNNING`
- `PAUSED_WAITING_SELECTION`
- `PASSED`
- `FAILED`
- `ERROR`
- `SKIPPED`
- `CANCELED`

### 3.2 Estado de evento de self-healing
- `HEALED`
- `WARNING`
- `FAILED`

## 4. Configuracion principal
En `application.properties`:

```properties
# Healenium
healenium.enabled=${HEALENIUM_ENABLED:false}
healenium.backend.url=${HEALENIUM_BACKEND_URL:http://localhost:7878}
healenium.recovery-tries=${HEALENIUM_RECOVERY_TRIES:1}
healenium.score-cap=${HEALENIUM_SCORE_CAP:0.6}
healenium.heal-enabled=${HEALENIUM_HEAL_ENABLED:true}

# Domain events a n8n
selfhealing.events.enabled=${SELFHEALING_EVENTS_ENABLED:false}
selfhealing.events.endpoint=${SELFHEALING_EVENTS_ENDPOINT:}
selfhealing.events.api-key=${SELFHEALING_EVENTS_API_KEY:}
selfhealing.events.api-key-header-name=${SELFHEALING_EVENTS_API_KEY_HEADER_NAME:X-API-KEY}
```

## 5. Flujo de persistencia diferida
1. Durante la ejecucion, locators healed se agregan a staging por `executionId`.
2. Si el resultado final es exitoso:
   - se insertan eventos de auditoria (`HEALED`),
   - se aplican cambios al `.feature`,
   - se limpia staging,
   - se publica `script_persisted`.
3. Si el resultado final falla:
   - se insertan eventos (`FAILED`),
   - se limpia staging (rollback),
   - el `.feature` queda intacto.

## 6. Endpoints relevantes (resumen)
- `GET /api/v1/self-healing/audit`
- `GET /api/v1/self-healing/metrics`
- `GET /api/v1/test-automation-executions/history`
- `POST /api/v1/test-automations/execute`
- `GET /api/v1/test-automations/logs`
- `GET /api/v1/test-automations/report/{testName}`

## 7. Evidencia de implementacion (tests)
- Unitarios:
  - TST-U-01..TST-U-06
- Integracion:
  - TST-I-01 (DB + auditoria)
  - TST-I-02 (flujo exito)
  - TST-I-03 (flujo rollback)
  - TST-I-04 (webhook n8n)
