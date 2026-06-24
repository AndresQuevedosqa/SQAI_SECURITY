# DOC-02 - Contrato API Self-Healing

## 1. Alcance
Contrato funcional para ejecucion, seleccion de locator, logs e interfaz de auditoria de self-healing.

Nota importante: la seleccion manual de locator existe como DTO (`SelfHealingManualSelectionRequestDTO`) y logica interna, pero no esta expuesta como endpoint publico dedicado en el controlador actual.

## 2. Endpoints de ejecucion

### 2.1 Ejecutar automatizacion
- Metodo: `POST`
- Ruta: `/api/v1/test-automations/execute`
- Request:

```json
{
  "testName": "LoginTest",
  "executionMode": "REMOTE",
  "environmentTest": "QA"
}
```

- Response: `ResponseEntity<String>` (mensaje de aceptacion/resultado inicial)
- Errores esperados:
  - `400` request invalido
  - `401` no autenticado
  - `403` sin permiso `AUTOMATIONS_EXECUTE`
  - `409` conflicto de estado de ejecucion
  - `500` error interno de ejecucion

### 2.2 Historial de ejecuciones
- Metodo: `GET`
- Ruta: `/api/v1/test-automation-executions/history`
- Query params:
  - `page` (default `0`)
  - `size` (default `30`)
  - `fromDate` (opcional, `yyyy-MM-dd`)
  - `toDate` (opcional, `yyyy-MM-dd`)
  - `user` (opcional)
  - `script` (opcional)

- Response: `Page<TestAutomationExecutionResponseDTO>`
- Campos de interes self-healing:
  - `status`
  - `selfHealingAvailable`
  - `selfHealingApplied`
  - `selfHealingEvents` (detalle por paso/evento)

## 3. Endpoints de logs y reporte

### 3.1 Logs por test
- Metodo: `GET`
- Ruta: `/api/v1/test-automations/logs`
- Query params:
  - `testName` (requerido)

### 3.2 Stream de logs (SSE)
- Metodo: `GET`
- Ruta: `/api/v1/test-automations/logs/stream`
- Query params:
  - `testName` (requerido)
- Content-Type: `text/event-stream`

### 3.3 Reporte HTML
- Metodo: `GET`
- Ruta: `/api/v1/test-automations/report/{testName}`

## 4. Endpoints de auditoria y metricas self-healing

### 4.1 Auditoria self-healing
- Metodo: `GET`
- Ruta: `/api/v1/self-healing/audit`
- Permiso: `LOGS_INDEX`
- Query params:
  - `page` (default `0`)
  - `size` (default `30`)
  - `fromDate` (opcional)
  - `toDate` (opcional)
  - `userId` (opcional)
  - `script` (opcional)
  - `status` (opcional)

- Response: `Page<SelfHealingAuditItemResponseDTO>`
- Campos:
  - `execution_id`, `script_id`, `script_name`
  - `locator_old`, `locator_new`
  - `score`, `strategy`, `source`, `event_status`
  - `organization_id`, `application_id`, `user_id`, `created_at`

### 4.2 Metricas self-healing
- Metodo: `GET`
- Ruta: `/api/v1/self-healing/metrics`
- Permiso: `REPORTS_INDEX`
- Query params:
  - `fromDate` (opcional)
  - `toDate` (opcional)

- Response: `SelfHealingMetricsResponseDTO`
- Campos:
  - `total_healing_events`
  - `successful_healing_events`
  - `healing_success_rate`
  - `corrected_scripts`
  - `estimated_saved_minutes`
  - `estimated_saved_hours`

## 5. Endpoints de interaccion self-healing (pausa y seleccion)

Base: ` /api/v1/self-healing/executions `

### 5.1 Consultar estado de pausa
- Metodo: `GET`
- Ruta: `/api/v1/self-healing/executions/{executionId}/pause-status`
- Permiso: `AUTOMATIONS_EXECUTE`

Response ejemplo:

```json
{
  "execution_id": "f9d4...",
  "paused": true,
  "reason": "Se requiere selección manual",
  "paused_at": "2026-03-30T12:34:56",
  "pending_selection": {
    "locator_original": "By.id: login-btn",
    "alternativas": [
      { "tipo": "id", "valor": "login-btn-v2", "score_confianza": 88 }
    ],
    "locator_seleccionado": null,
    "source": null,
    "nivel_confianza": "alto",
    "requiere_validacion": false,
    "estrategia": "HEALENIUM"
  }
}
```

### 5.2 Seleccion manual y reanudacion
- Metodo: `POST`
- Ruta: `/api/v1/self-healing/executions/{executionId}/select-manual`
- Permiso: `AUTOMATIONS_EXECUTE`

Request:

```json
{
  "tipo": "css",
  "valor": ".btn-login"
}
```

Response: `SelfHealingResultDTO` con `source=MANUAL` y `locator_seleccionado` aplicado.

### 5.3 Seleccion por IA y reanudacion
- Metodo: `POST`
- Ruta: `/api/v1/self-healing/executions/{executionId}/select-ai`
- Permiso: `AUTOMATIONS_EXECUTE`

Request body: sin body.

Response: `SelfHealingResultDTO` con top alternativa y `source=AI`.

## 6. Eventos de dominio hacia n8n (BE-22)
Publicados por backend cuando `selfhealing.events.enabled=true`:
- `healing_applied`
- `healing_failed`
- `script_persisted`

Encapsulado enviado:

```json
{
  "event_name": "healing_applied",
  "occurred_at": "2026-03-30T11:00:00",
  "payload": {
    "execution_id": "...",
    "script_id": "...",
    "organization_id": "..."
  }
}
```

Headers de autenticacion:
- `X-API-KEY` (configurable)
- `Authorization: Bearer <api-key>`

## 7. Codigos de error recomendados para cliente FE/QA
- `400` validacion de request
- `401` no autenticado
- `403` sin permiso
- `404` recurso inexistente
- `409` conflicto de estado
- `422` regla de negocio no cumplida
- `500` error inesperado
- `503` servicio externo/motor no disponible
