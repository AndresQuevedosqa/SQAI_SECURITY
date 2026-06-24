# DOC-04 - Guia funcional para QA

## 1. Objetivo
Guia de uso y validacion funcional del comportamiento self-healing en ejecuciones, con foco en:
- seleccion manual o por IA,
- interpretacion de estados,
- lectura de indicadores y auditoria.

## 2. Flujo funcional esperado

### Paso 1: Inicio de ejecucion
- Lanzar automatizacion desde UI.
- Verificar estado inicial `RUNNING`.

### Paso 2: Falla de locator
- El engine detecta falla de locator.
- Si self-healing esta disponible, se calculan alternativas.

### Paso 3: Seleccion de alternativa
- Opcion A: seleccion manual (usuario elige locator candidato).
- Opcion B: seleccion por IA (top score).

### Paso 4: Resultado en tiempo de ejecucion
- Si healing aplica, el paso continua.
- El script no debe modificarse todavia (persistencia diferida).

### Paso 5: Cierre de ejecucion
- Exito final: aplicar cambios staged al script + auditoria `HEALED`.
- Falla final: rollback de staged + auditoria `FAILED`.

## 3. Estados e indicadores visuales

### 3.1 Estado por paso
- `HEALED`: healing aplicado con exito.
- `HEALED_WARNING`: healing aplicado pero requiere seguimiento.
- `HEALING_FAILED`: no fue posible recuperar locator.

### 3.2 Estado global de ejecucion
- `PASS`
- `PASS_WITH_HEALING`
- `FAIL`

### 3.3 Estado de pausa
- `PAUSED_WAITING_SELECTION` cuando no hay seleccion de alternativa.
- Mientras este en pausa, no se deben aplicar cambios al script.

## 4. Checklist QA por escenario

### 4.1 Seleccion manual
- Confirmar que la seleccion queda como `source=MANUAL`.
- Confirmar continuidad de ejecucion despues de seleccionar.

### 4.2 Seleccion por IA
- Confirmar seleccion del locator con mayor score valido.
- Confirmar `source=AI`.

### 4.3 Sin seleccion
- Confirmar pausa y bloqueo de continuidad automatica.
- Confirmar no persistencia de cambios.

### 4.4 Exito final
- Confirmar aplicacion al archivo feature.
- Confirmar auditoria con `event_status=HEALED`.

### 4.5 Falla posterior
- Confirmar rollback de staging.
- Confirmar archivo feature intacto.
- Confirmar auditoria con `event_status=FAILED`.

## 5. Validaciones de auditoria y reportes

### 5.1 Auditoria
Usar `GET /api/v1/self-healing/audit` y validar:
- `execution_id`, `script_id`, `script_name`
- `locator_old`, `locator_new`
- `score`, `strategy`, `source`, `event_status`
- `organization_id`, `application_id`, `user_id`

### 5.2 Metricas
Usar `GET /api/v1/self-healing/metrics` y validar:
- volumen de eventos,
- tasa de exito,
- scripts corregidos,
- ahorro estimado.

## 6. Casos negativos recomendados
- Motor no disponible: no ofrecer accion de self-healing.
- No hay alternativa valida (score bajo): mostrar error funcional.
- Falso positivo (locator incorrecto): marcar warning/fail segun resultado.
- Usuario sin permisos: bloquear auditoria y metricas.

## 7. Evidencia minima por caso
- Captura de estado en UI.
- Request/response API relevante.
- Registro en auditoria (si aplica).
- Confirmacion de persistencia o rollback en feature file.
