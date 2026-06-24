# DOC-05 - Playbook operativo n8n

## 1. Objetivo
Definir operacion, despliegue, monitoreo y troubleshooting de la integracion n8n para eventos de self-healing.

## 2. Flujo operativo
Backend publica eventos de dominio (BE-22) a webhook n8n:
- `healing_applied`
- `healing_failed`
- `script_persisted`

Envelope enviado:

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

Headers:
- `X-API-KEY: <api-key>`
- `Authorization: Bearer <api-key>`

## 3. Configuracion de entorno
Variables backend:

```properties
selfhealing.events.enabled=true
selfhealing.events.endpoint=https://<host-n8n>/webhook/<path>
selfhealing.events.api-key=<secret>
selfhealing.events.api-key-header-name=X-API-KEY
```

Recomendaciones:
- usar secretos por ambiente (dev/qa/prod),
- rotar API keys periodicamente,
- no hardcodear endpoint ni llaves.

## 4. Despliegue

### 4.1 Pre-deploy checklist
- Endpoint webhook accesible desde backend.
- Credenciales cargadas en secret manager.
- `selfhealing.events.enabled=true` solo en ambientes objetivo.
- Workflow n8n publicado y versionado.

### 4.2 Smoke test post-deploy
1. Ejecutar evento controlado `healing_applied`.
2. Verificar `2xx` en webhook.
3. Confirmar recepcion y parseo en n8n.
4. Confirmar campos minimos en payload.

## 5. Monitoreo

### 5.1 Indicadores clave
- Tasa de entrega de webhook (`2xx / total`).
- Latencia p95 de publicacion backend -> n8n.
- Volumen por tipo de evento.
- Errores por validacion de esquema.

### 5.2 Alertas recomendadas
- Error rate > 5% durante 5 minutos.
- Sin eventos por ventana esperada (silencio anomalo).
- Pico inusual de `healing_failed` por app/org.

## 6. Reintentos y resiliencia
- El publicador backend maneja excepciones sin romper la corrida principal.
- Si n8n no responde:
  - registrar warning en backend,
  - revisar conectividad y autenticacion,
  - ejecutar replay manual si aplica.

## 7. Troubleshooting rapido

### 7.1 Error 401/403 en webhook
- Validar `api-key` y header name.
- Confirmar policy de auth en n8n.

### 7.2 Error 404/405
- Verificar path/metodo del webhook.
- Confirmar workflow activo y publicado.

### 7.3 Error de esquema
- Validar envelope: `event_name`, `occurred_at`, `payload`.
- Validar campos obligatorios del payload (`execution_id`, `organization_id`, etc).

### 7.4 Timeouts
- Revisar latencia de red entre backend y n8n.
- Revisar carga/colas del workflow.
- Escalar recursos de n8n si hay saturacion.

## 8. Operacion diaria
- Revisar dashboard de ejecuciones n8n.
- Revisar logs de backend relacionados a `SelfHealingDomainEventPublisher`.
- Verificar consistencia entre auditoria DB y eventos consumidos.

## 9. Procedimiento de rollback
1. Desactivar publicacion (`selfhealing.events.enabled=false`).
2. Mantener auditoria DB local activa.
3. Corregir workflow/configuracion n8n.
4. Rehabilitar publicacion y ejecutar smoke test.

## 10. Buenas practicas
- Versionar workflows y contratos JSON.
- Mantener casos de prueba de contrato (como TST-I-04) en CI.
- Aplicar enmascarado de datos sensibles en backend y n8n.
- No exponer secretos en logs.
