# FEAT-07 - Decomposicion de Tareas Atomicas

**Feature ID:** FEAT-07  
**Feature Name:** Reporting Dashboard  
**Version de descomposicion:** 1.0  
**Fecha de creacion:** 30 Abril 2026  
**Fuente funcional:** `spec_refinado_FEAT-07_v2.md`

---

## Indice de Contenidos

1. [Principios de descomposicion](#principios)
2. [Criterios de validacion tecnica](#validacion)
3. [Orden de implementacion y dependencias](#orden)
4. [Tareas Backend](#backend)
5. [Tareas Frontend](#frontend)
6. [Tareas Testing](#testing)
7. [Tareas Docs](#docs)
8. [Matriz de trazabilidad](#matriz)

---

## Principios de Descomposicion {#principios}

### Criterios aplicados

- **Granularidad:** ninguna tarea excede 4 horas para una persona desarrolladora.
- **Atomicidad:** cada tarea modifica un unico comportamiento dominante o un contrato tecnico aislable.
- **Trazabilidad:** toda tarea referencia escenarios BDD, RN y/o criterios tecnicos verificables.
- **Orden secuencial:** primero contratos y agregacion backend, luego experiencia frontend, despues pruebas, finalmente documentacion.
- **Testing por escenario:** existe al menos una tarea de prueba unitaria por cada escenario BDD del spec.
- **Cobertura de estados:** se contemplan estado vacio, error parcial, timeout y acceso denegado.
- **Fuera de alcance:** no se incluyen semaforos KPI ni CVSS; ambos quedaron marcados como FASE 2 en el spec.

---

## Criterios de Validacion Tecnica {#validacion}

- **VT-01:** el dashboard siempre usa `organization_id` de la organizacion activa; no hay mezcla cross-organizacion.
- **VT-02:** al entrar al modulo se inicializan `date_from` y `date_to` con el mes actual y no se persisten entre sesiones.
- **VT-03:** al cambiar filtros solo se recarga la pestana activa.
- **VT-04:** la pestana activa se refresca automaticamente cada hora sin recargar toda la pagina.
- **VT-05:** cada seccion maneja degradacion parcial de forma aislada.
- **VT-06:** los estados `Sin datos para este periodo`, `La operacion tardo demasiado` y `Acceso denegado` son consistentes en UI y API.
- **VT-07:** la exportacion PDF opera sobre la vista activa; la exportacion CSV solo sobre tablas de datos.
- **VT-08:** el score de vulnerabilidad sigue la formula `impacto x probabilidad x exposicion`, rango `1-75`, con clasificacion `Critico/Alto/Medio/Bajo`.
- **VT-09:** toda actividad reciente e historico clicable navega al detalle correcto y permite retorno al dashboard.

---

## Orden de Implementacion y Dependencias {#orden}

### Justificacion del orden

1. **Backend base:** primero se resuelven contratos de filtros, scoping por organizacion y servicios de agregacion; sin esto no existe una fuente estable para el dashboard.
2. **Backend de exposicion:** despues se publican endpoints, exports y manejo de errores parciales para fijar el contrato de consumo.
3. **Frontend shell y tabs:** con contratos definidos se puede montar la navegacion y el estado compartido del dashboard.
4. **Frontend por seccion:** cada pestana se implementa sobre endpoints ya estabilizados y con sus estados de carga/empty/error.
5. **Testing:** las unitarias validan formulas y rendering; las integraciones validan contratos; las E2E validan navegacion, drill-down y exportacion.
6. **Docs:** se actualizan al final para reflejar el modulo real y retirar el modulo de Reportes anterior.

### Diagrama de dependencias (ASCII)

```text
[BK-01 Filtros/DTOs]
        ↓
[BK-02 Contexto org/autorizacion]
        ↓
[BK-03..BK-07 Agregadores por seccion]
        ↓
[BK-08 Consolidado]
        ↓
[BK-09 Endpoints] ────────┬───────────────┬───────────────┐
        ↓                  ↓               ↓               ↓
[BK-10 Exports]   [BK-11 Resiliencia] [FR-01 Shell] [FR-02 Filtros]
                                                   ↓
                                  [FR-03..FR-07 Tabs por seccion]
                                                   ↓
                               [FR-08 Estados compartidos y org activa]
                                                   ↓
                             [FR-09 Auto refresh] -> [FR-10 Export UI]
                                                   ↓
                        [UT/IT Backend] [UT/IT Frontend] [E2E] -> [Docs]
```

---

# Tareas Backend {#backend}

## BK-01: Definir DTOs y contrato comun de filtros del dashboard

**ID:** BK-01  
**Categoria:** API Contract  
**Estimacion:** 2 horas  
**Estado:** No iniciado

### Descripcion

Crear los DTOs y objetos de consulta comunes para todas las pestanas del dashboard:
- `DashboardFilterRequest`
- `DashboardTabResponse<T>`
- `DateRangePresetResolver`
- enums para `test_type` y `script_type`

Excluir explicitamente el filtro `module` y dejar documentados los defaults del mes actual.

### Criterios de aceptacion

- [ ] Soporta `project_id`, `date_from`, `date_to`, `test_type`, `script_type`.
- [ ] No expone `module`.
- [ ] Permite inicializacion al mes actual.
- [ ] Reusable por Consolidado, Funcional, Automatizacion, Performance y Seguridad.

### Trazabilidad

- **Spec:** §4.2, §4.3, §15 Flujo 1 y Flujo 2
- **RN:** RN-06, RN-07
- **VT:** VT-02, VT-03

### Dependencias

- Ninguna.

---

## BK-02: Resolver organizacion activa y autorizacion de acceso al dashboard

**ID:** BK-02  
**Categoria:** Seguridad de Acceso  
**Estimacion:** 3 horas  
**Estado:** No iniciado

### Descripcion

Implementar el resolvedor backend que toma la organizacion activa del usuario autenticado, valida permisos y rechaza accesos fuera de alcance. Permitir cambio de organizacion solo cuando el rol sea Administrador y la org destino este asignada al usuario.

### Criterios de aceptacion

- [ ] Todo query usa la organizacion activa resuelta server-side.
- [ ] Analista y Lider QA no pueden pedir otra organizacion por parametro.
- [ ] Administrador puede cambiar de organizacion activa bajo validacion.
- [ ] Los accesos no autorizados devuelven respuesta de `Acceso denegado`.

### Trazabilidad

- **Spec:** §3, §11 RN-01, §12 Sin permisos
- **BDD:** Escenario 5
- **VT:** VT-01, VT-06

### Dependencias

- BK-01.

---

## BK-03: Implementar agregacion funcional base para Calidad, Efectividad y Cobertura

**ID:** BK-03  
**Categoria:** Servicio de Negocio  
**Estimacion:** 4 horas  
**Estado:** No iniciado

### Descripcion

Construir el servicio backend para la pestana Funcional con formulas de:
- Calidad sobre total generados
- Efectividad sobre total revisados
- Cobertura sobre total criterios de HU procesadas

Incluir actividad reciente de ultimas 5 generaciones con metricas individuales.

### Criterios de aceptacion

- [ ] Calidad usa como denominador solo casos generados.
- [ ] Efectividad usa como denominador solo casos revisados.
- [ ] Cobertura usa criterios de aceptacion, no numero de casos.
- [ ] Actividad reciente devuelve maximo 5 registros ordenados por fecha descendente.

### Trazabilidad

- **Spec:** §5.1, §5.2, §10
- **BDD:** Escenario 1
- **RN:** RN-02, RN-06

### Dependencias

- BK-01, BK-02.

---

## BK-04: Implementar deteccion de formato y validador estructural Gherkin

**ID:** BK-04  
**Categoria:** Regla de Negocio  
**Estimacion:** 3 horas  
**Estado:** No iniciado

### Descripcion

Agregar al servicio funcional la deteccion automatica de formato Tradicional/Gherkin y la validacion estructural Gherkin con checklist de `Feature`, `Scenario`, `Given`, `When`, `Then` y coherencia basica.

### Criterios de aceptacion

- [ ] Detecta si el caso usa sintaxis Gherkin.
- [ ] Cuenta como estructura incompleta cuando falta `Feature`, `Scenario`, `Given`, `When` o `Then`.
- [ ] Excluye del numerador de Calidad los casos Gherkin incompletos.
- [ ] Mantiene Efectividad y Cobertura sin alterar sus formulas.

### Trazabilidad

- **Spec:** §5.1 Calidad, FIX-001, FIX-003
- **BDD:** Escenario 6
- **RN:** RN-06

### Dependencias

- BK-03.

---

## BK-05: Implementar servicio de Automatizacion con metricas e historico agrupado

**ID:** BK-05  
**Categoria:** Servicio de Negocio  
**Estimacion:** 4 horas  
**Estado:** No iniciado

### Descripcion

Implementar la agregacion backend de Automatizacion:
- total scripts creados
- porcentaje exitoso/fallido
- nivel de automatizacion
- agrupacion historica por anio/mes/semana
- actividad reciente de ultimas 5 ejecuciones

Aplicar inclusion solo a scripts con tipo `web` o `api` valido.

### Criterios de aceptacion

- [ ] Excluye scripts sin `script_type` valido.
- [ ] Historico devuelve total, exito y fallo por bucket temporal.
- [ ] Drill-down por bucket retorna ejecuciones individuales con nombre, fecha y estado.
- [ ] Actividad reciente devuelve maximo 5 ejecuciones ordenadas descendente.

### Trazabilidad

- **Spec:** §6.1, §6.2, §6.3, §10
- **BDD:** Escenario 2
- **RN:** RN-03, RN-06
- **VT:** VT-09

### Dependencias

- BK-01, BK-02.

---

## BK-06: Implementar servicio de Performance con actividad reciente y detalle

**ID:** BK-06  
**Categoria:** Servicio de Negocio  
**Estimacion:** 2 horas  
**Estado:** No iniciado

### Descripcion

Construir el servicio de Performance que lista los ultimos 5 reportes del periodo, los ordena del mas reciente al mas antiguo y resuelve el enlace al detalle del reporte.

### Criterios de aceptacion

- [ ] Orden descendente por fecha.
- [ ] Limite de 5 registros.
- [ ] Cada item entrega identificador navegable al detalle.
- [ ] Devuelve estado vacio cuando no hay datos.

### Trazabilidad

- **Spec:** §7.1, §12, §15 Flujo 4 y Flujo 5
- **BDD:** Escenario 3
- **RN:** RN-02

### Dependencias

- BK-01, BK-02.

---

## BK-07: Implementar servicio de Seguridad con score, clasificacion y priorizacion

**ID:** BK-07  
**Categoria:** Servicio de Negocio  
**Estimacion:** 4 horas  
**Estado:** No iniciado

### Descripcion

Implementar la capa backend de Seguridad:
- calculo de score `impacto x probabilidad x exposicion`
- clasificacion por rangos
- resumen por severidad y estado
- tabla priorizada por score descendente
- actividad reciente de ultimos 5 reportes

Ignorar registros con severidad no valida.

### Criterios de aceptacion

- [ ] Score recalculado automaticamente al consultar o rehidratar datos.
- [ ] Clasificacion: Critico `>=45`, Alto `25-44`, Medio `10-24`, Bajo `<10`.
- [ ] Tabla ordenada por score descendente.
- [ ] Excluye vulnerabilidades con severidad fuera de catalogo.

### Trazabilidad

- **Spec:** §8.1, §8.2, §8.3, §8.4, §10
- **BDD:** Escenario 4
- **RN:** RN-04, RN-06
- **VT:** VT-08

### Dependencias

- BK-01, BK-02.

---

## BK-08: Implementar agregador de Consolidado

**ID:** BK-08  
**Categoria:** Servicio de Negocio  
**Estimacion:** 3 horas  
**Estado:** No iniciado

### Descripcion

Crear el servicio que compone en una sola respuesta las metricas ejecutivas de Funcional, Automatizacion, Performance y Seguridad usando los mismos filtros de la pestaña activa.

### Criterios de aceptacion

- [ ] Devuelve Calidad, Efectividad y Cobertura.
- [ ] Devuelve total ejecuciones y porcentaje exitoso de Automatizacion.
- [ ] Devuelve cantidad de reportes de Performance.
- [ ] Devuelve total vulnerabilidades y criticas pendientes.

### Trazabilidad

- **Spec:** §9.1, §10, §15 Flujo 1
- **BDD:** Escenario 5
- **RN:** RN-05, RN-06

### Dependencias

- BK-03, BK-05, BK-06, BK-07.

---

## BK-09: Exponer endpoints REST por pestana, actividad reciente y drill-down

**ID:** BK-09  
**Categoria:** API Contract  
**Estimacion:** 4 horas  
**Estado:** No iniciado

### Descripcion

Publicar endpoints para:
- Consolidado
- Funcional
- Automatizacion
- Performance
- Seguridad
- drill-down de historico/actividad reciente

El contrato debe devolver estados homogeneos para datos, vacio y error por seccion.

### Criterios de aceptacion

- [ ] Cada pestana tiene endpoint dedicado.
- [ ] Automatizacion expone endpoint de bucket y endpoint de detalle.
- [ ] Actividad reciente entrega links o ids de detalle.
- [ ] El error de una seccion no rompe las demas respuestas cuando aplique fallback parcial.

### Trazabilidad

- **Spec:** §5.2, §6.2, §6.3, §7.1, §8.4, §9, §12, §15
- **RN:** RN-05, RN-07
- **VT:** VT-05, VT-09

### Dependencias

- BK-03 a BK-08.

---

## BK-10: Implementar exportacion PDF y CSV del dashboard

**ID:** BK-10  
**Categoria:** Exportacion  
**Estimacion:** 4 horas  
**Estado:** No iniciado

### Descripcion

Crear el servicio y endpoints de exportacion:
- PDF para la vista activa o Consolidado
- CSV para tablas de Automatizacion y Seguridad, y cualquier tabla equivalente habilitada en la UI

### Criterios de aceptacion

- [ ] PDF respeta filtros activos y la seccion seleccionada.
- [ ] CSV se limita a datasets tabulares.
- [ ] Los nombres de archivo incluyen seccion y rango de fechas.
- [ ] El export falla de forma controlada sin bloquear la navegacion del dashboard.

### Trazabilidad

- **Spec:** §13, §15 Flujo 7
- **RN:** RN-05
- **VT:** VT-07

### Dependencias

- BK-09.

---

## BK-11: Implementar manejo de estados, timeout y degradacion parcial por seccion

**ID:** BK-11  
**Categoria:** Resiliencia  
**Estimacion:** 3 horas  
**Estado:** No iniciado

### Descripcion

Incorporar timeouts, manejo de errores parciales y respuestas consistentes para secciones sin datos, fuente no disponible o falta de permisos.

### Criterios de aceptacion

- [ ] Devuelve `Sin datos para este periodo` cuando la consulta no arroja registros.
- [ ] Devuelve `La operacion tardo demasiado` ante timeout.
- [ ] Devuelve `Acceso denegado` ante falta de permisos.
- [ ] Permite que una seccion falle sin afectar las otras del Consolidado o de cargas separadas.

### Trazabilidad

- **Spec:** §11 RN-02 y RN-05, §12, §15 Flujo 5 y Flujo 6
- **VT:** VT-05, VT-06

### Dependencias

- BK-03 a BK-10.

---

# Tareas Frontend {#frontend}

## FR-01: Crear shell del Reporting Dashboard con orden de pestanas y vista inicial

**ID:** FR-01  
**Categoria:** UI/Layout  
**Estimacion:** 3 horas  
**Estado:** No iniciado

### Descripcion

Construir el shell del modulo con header, contenedor de filtros y tabs en este orden fijo:
1. Consolidado
2. Funcional
3. Automatizacion
4. Performance
5. Seguridad

La vista inicial debe ser Consolidado y debe reemplazar el acceso previo al modulo Reportes.

### Trazabilidad

- **Spec:** §1, §4.1, GAP-006, MR-004
- **BDD:** Escenario 5

### Dependencias

- BK-09.

---

## FR-02: Implementar barra de filtros con estado por pestana activa

**ID:** FR-02  
**Categoria:** Estado UI  
**Estimacion:** 4 horas  
**Estado:** No iniciado

### Descripcion

Implementar filtros de proyecto, fechas, `test_type` y `script_type` con default al mes actual. El cambio de filtros debe disparar recarga solo de la pestana activa y preservar el estado previo de las demas pestañas hasta visitarlas.

### Trazabilidad

- **Spec:** §4.2, §4.3, §15 Flujo 2
- **RN:** RN-06, RN-07
- **VT:** VT-02, VT-03

### Dependencias

- FR-01, BK-01, BK-09.

---

## FR-03: Implementar pestana Consolidado

**ID:** FR-03  
**Categoria:** UI/Dashboard  
**Estimacion:** 3 horas  
**Estado:** No iniciado

### Descripcion

Construir la vista ejecutiva con los cuatro bloques KPI del spec y soporte de estados vacio/error independientes.

### Trazabilidad

- **Spec:** §9.1, §10
- **BDD:** Escenario 5
- **RN:** RN-02, RN-05

### Dependencias

- FR-02, BK-08, BK-11.

---

## FR-04: Implementar pestana Funcional

**ID:** FR-04  
**Categoria:** UI/Dashboard  
**Estimacion:** 4 horas  
**Estado:** No iniciado

### Descripcion

Renderizar KPIs de Calidad, Efectividad y Cobertura, mas la actividad reciente clicable. Debe mostrar correctamente los casos Tradicional y Gherkin ya agregados por backend.

### Trazabilidad

- **Spec:** §5.1, §5.2
- **BDD:** Escenario 1, Escenario 6
- **VT:** VT-09

### Dependencias

- FR-02, BK-03, BK-04, BK-09, BK-11.

---

## FR-05: Implementar pestana Automatizacion con historico y drill-down

**ID:** FR-05  
**Categoria:** UI/Dashboard  
**Estimacion:** 4 horas  
**Estado:** No iniciado

### Descripcion

Construir la pestana de Automatizacion con resumen KPI, historico agrupado por anio/mes/semana y navegacion al listado de ejecuciones individuales.

### Trazabilidad

- **Spec:** §6.1, §6.2, §6.3
- **BDD:** Escenario 2
- **RN:** RN-03
- **VT:** VT-09

### Dependencias

- FR-02, BK-05, BK-09, BK-11.

---

## FR-06: Implementar pestana Performance

**ID:** FR-06  
**Categoria:** UI/Dashboard  
**Estimacion:** 2 horas  
**Estado:** No iniciado

### Descripcion

Construir la lista de actividad reciente de reportes de performance con orden descendente y navegacion al detalle.

### Trazabilidad

- **Spec:** §7.1
- **BDD:** Escenario 3
- **VT:** VT-09

### Dependencias

- FR-02, BK-06, BK-09, BK-11.

---

## FR-07: Implementar pestana Seguridad con resumen, tabla priorizada y actividad reciente

**ID:** FR-07  
**Categoria:** UI/Dashboard  
**Estimacion:** 4 horas  
**Estado:** No iniciado

### Descripcion

Renderizar resumen por severidad y estado, tendencia temporal, tabla priorizada por score y actividad reciente de reportes de seguridad.

### Trazabilidad

- **Spec:** §8.1, §8.2, §8.3, §8.4
- **BDD:** Escenario 4
- **RN:** RN-04
- **VT:** VT-08, VT-09

### Dependencias

- FR-02, BK-07, BK-09, BK-11.

---

## FR-08: Integrar estados compartidos y cambio de organizacion activa

**ID:** FR-08  
**Categoria:** UX/Estados  
**Estimacion:** 3 horas  
**Estado:** No iniciado

### Descripcion

Unificar componentes de estados `Sin datos para este periodo`, `La operacion tardo demasiado`, `Acceso denegado` y mensaje de error parcial. Integrar selector de organizacion activa visible solo para Administrador.

### Trazabilidad

- **Spec:** §3, §11, §12
- **RN:** RN-01, RN-02, RN-05
- **VT:** VT-01, VT-05, VT-06

### Dependencias

- FR-03 a FR-07, BK-02, BK-11.

---

## FR-09: Implementar auto-refresh horario de la pestana activa

**ID:** FR-09  
**Categoria:** Estado UI  
**Estimacion:** 2 horas  
**Estado:** No iniciado

### Descripcion

Agregar refresco automatico cada hora mientras el usuario permanezca en el dashboard, limitado a la pestana activa y sin invalidar el estado local de las demas.

### Trazabilidad

- **Spec:** §4.4, §15 Flujo 3
- **RN:** RN-07
- **VT:** VT-04

### Dependencias

- FR-02 a FR-08.

---

## FR-10: Implementar acciones de exportacion y retiro del acceso al modulo Reportes anterior

**ID:** FR-10  
**Categoria:** UX/Integracion  
**Estimacion:** 3 horas  
**Estado:** No iniciado

### Descripcion

Agregar botones de exportacion PDF/CSV segun la seccion activa y actualizar menu/rutas para que el dashboard FEAT-07 reemplace el modulo de Reportes anterior.

### Trazabilidad

- **Spec:** §1, §13, MR-004, §15 Flujo 7
- **VT:** VT-07

### Dependencias

- FR-03 a FR-09, BK-10.

---

# Tareas Testing {#testing}

## UT-BE-01: Probar formulas funcionales del Escenario 1 (Tradicional)

**ID:** UT-BE-01  
**Tipo:** Unit Test Backend  
**Estimacion:** 2 horas

### Cobertura

- **BDD:** Escenario 1
- **RN:** RN-06
- **Objetivo:** validar Calidad `27/30`, Efectividad `20/25`, Cobertura `24/30`.

### Dependencias

- BK-03.

---

## UT-BE-02: Probar deteccion Gherkin y formulas del Escenario 6

**ID:** UT-BE-02  
**Tipo:** Unit Test Backend  
**Estimacion:** 2 horas

### Cobertura

- **BDD:** Escenario 6
- **Objetivo:** validar deteccion Gherkin, exclusion de casos sin `Then` y resultado de Calidad `17/20`.

### Dependencias

- BK-04.

---

## UT-BE-03: Probar historico y drill-down de Automatizacion del Escenario 2

**ID:** UT-BE-03  
**Tipo:** Unit Test Backend  
**Estimacion:** 2 horas

### Cobertura

- **BDD:** Escenario 2
- **RN:** RN-03
- **Objetivo:** validar bucket `Abril 2026 -> 15/12/3` y detalle de 15 ejecuciones.

### Dependencias

- BK-05.

---

## UT-BE-04: Probar orden y limite de actividad reciente de Performance del Escenario 3

**ID:** UT-BE-04  
**Tipo:** Unit Test Backend  
**Estimacion:** 1.5 horas

### Cobertura

- **BDD:** Escenario 3
- **Objetivo:** validar orden `22 abr, 14 abr, 5 abr` y limite maximo de 5.

### Dependencias

- BK-06.

---

## UT-BE-05: Probar score y priorizacion de Seguridad del Escenario 4

**ID:** UT-BE-05  
**Tipo:** Unit Test Backend  
**Estimacion:** 2 horas

### Cobertura

- **BDD:** Escenario 4
- **RN:** RN-04
- **Objetivo:** validar orden `75,48,27,12,2`, conteos por severidad y estado.

### Dependencias

- BK-07.

---

## UT-BE-06: Probar composicion del Consolidado del Escenario 5

**ID:** UT-BE-06  
**Tipo:** Unit Test Backend  
**Estimacion:** 2 horas

### Cobertura

- **BDD:** Escenario 5
- **Objetivo:** validar que el agregador usa los valores ya calculados por cada seccion y no recalcula con formulas inconsistentes.

### Dependencias

- BK-08.

---

## UT-FE-01: Probar shell inicial, orden de tabs y carga por defecto en Consolidado

**ID:** UT-FE-01  
**Tipo:** Unit Test Frontend  
**Estimacion:** 2 horas

### Cobertura

- **BDD:** Escenario 5
- **Objetivo:** validar orden de pestanas y apertura inicial en Consolidado.

### Dependencias

- FR-01, FR-03.

---

## UT-FE-02: Probar renderizado de KPIs Funcionales para Escenario 1 y Escenario 6

**ID:** UT-FE-02  
**Tipo:** Unit Test Frontend  
**Estimacion:** 2.5 horas

### Cobertura

- **BDD:** Escenario 1, Escenario 6
- **Objetivo:** validar render de porcentajes, labels y actividad reciente funcional.

### Dependencias

- FR-04.

---

## UT-FE-03: Probar historico clicable de Automatizacion del Escenario 2

**ID:** UT-FE-03  
**Tipo:** Unit Test Frontend  
**Estimacion:** 2 horas

### Cobertura

- **BDD:** Escenario 2
- **Objetivo:** validar apertura de detalle desde fila historica y render de los contadores `15/12/3`.

### Dependencias

- FR-05.

---

## UT-FE-04: Probar render de Performance y Seguridad para Escenarios 3 y 4

**ID:** UT-FE-04  
**Tipo:** Unit Test Frontend  
**Estimacion:** 2.5 horas

### Cobertura

- **BDD:** Escenario 3, Escenario 4
- **Objetivo:** validar orden de recientes en Performance y tabla priorizada/contadores en Seguridad.

### Dependencias

- FR-06, FR-07.

---

## IT-01: Probar integracion backend de filtros, scoping y degradacion parcial

**ID:** IT-01  
**Tipo:** Integration Test Backend  
**Estimacion:** 4 horas

### Cobertura

- **RN:** RN-01 a RN-07
- **VT:** VT-01 a VT-06
- **Objetivo:** validar que cada endpoint respeta organizacion activa, filtros por pestana, estados vacio/error/timeout y recuperacion parcial.

### Dependencias

- BK-09, BK-10, BK-11.

---

## IT-02: Probar integracion frontend de filtros, auto-refresh y exportacion

**ID:** IT-02  
**Tipo:** Integration Test Frontend  
**Estimacion:** 4 horas

### Cobertura

- **Spec:** §4.3, §4.4, §13
- **VT:** VT-03, VT-04, VT-07
- **Objetivo:** validar recarga exclusiva de pestana activa, refresco por hora y dispatch correcto de export PDF/CSV.

### Dependencias

- FR-02, FR-09, FR-10.

---

## E2E-01: Validar flujo feliz del dashboard desde Consolidado hasta drill-downs

**ID:** E2E-01  
**Tipo:** End-to-End  
**Estimacion:** 4 horas

### Cobertura

- **BDD:** Escenario 2, Escenario 3, Escenario 4, Escenario 5
- **Objetivo:** navegar entre tabs, abrir detalle desde historico/actividad reciente y regresar al dashboard.

### Dependencias

- FR-10, IT-01, IT-02.

---

## E2E-02: Validar estados vacio/error/acceso denegado y cambio de organizacion activa

**ID:** E2E-02  
**Tipo:** End-to-End  
**Estimacion:** 4 horas

### Cobertura

- **RN:** RN-01, RN-02, RN-05
- **VT:** VT-01, VT-05, VT-06
- **Objetivo:** verificar empty state, timeout, acceso denegado y cambio de organizacion para Administrador.

### Dependencias

- FR-08, IT-01, IT-02.

---

# Tareas Docs {#docs}

## DOC-01: Actualizar README y mapa funcional del modulo Dashboard

**ID:** DOC-01  
**Categoria:** Documentacion Tecnica  
**Estimacion:** 2 horas

### Cobertura

- Actualizar rutas, dependencias de datos y reemplazo del modulo Reportes anterior.
- Referenciar filtros soportados y comportamiento por pestana.

### Dependencias

- BK-09, FR-10.

---

## DOC-02: Documentar contratos API y reglas de exportacion

**ID:** DOC-02  
**Categoria:** Documentacion Tecnica  
**Estimacion:** 2 horas

### Cobertura

- Describir payloads de filtros, respuestas por pestana, errores controlados y endpoints de export.

### Dependencias

- BK-10, BK-11.

---

## DOC-03: Actualizar guia funcional/QA con escenarios y evidencia esperada

**ID:** DOC-03  
**Categoria:** Documentacion Funcional  
**Estimacion:** 3 horas

### Cobertura

- Incluir recorrido por tabs, estados esperados, exports y checklist de evidencia para los 6 escenarios BDD.

### Dependencias

- UT-BE-01 a E2E-02.

---

## Matriz de Trazabilidad {#matriz}

| Elemento del spec | Tareas relacionadas |
|---|---|
| Escenario 1 - Funcional Tradicional | BK-03, FR-04, UT-BE-01, UT-FE-02 |
| Escenario 2 - Automatizacion | BK-05, BK-09, FR-05, UT-BE-03, UT-FE-03, E2E-01 |
| Escenario 3 - Performance | BK-06, FR-06, UT-BE-04, UT-FE-04, E2E-01 |
| Escenario 4 - Seguridad | BK-07, FR-07, UT-BE-05, UT-FE-04, E2E-01 |
| Escenario 5 - Consolidado | BK-08, FR-01, FR-03, UT-BE-06, UT-FE-01, E2E-01 |
| Escenario 6 - Funcional Gherkin | BK-04, FR-04, UT-BE-02, UT-FE-02 |
| RN-01 Organizacion activa | BK-02, FR-08, IT-01, E2E-02 |
| RN-02 Sin datos | BK-11, FR-08, IT-01, E2E-02 |
| RN-03 Script type valido | BK-05, FR-05, UT-BE-03 |
| RN-04 Severidad valida | BK-07, FR-07, UT-BE-05 |
| RN-05 Degradacion parcial | BK-08, BK-09, BK-11, FR-08, IT-01, E2E-02 |
| RN-06 Recalculo al cambiar filtro | BK-01, BK-03, BK-05, BK-07, FR-02, IT-02 |
| RN-07 Filtros solo afectan pestana activa | BK-01, BK-09, FR-02, FR-09, IT-02 |
| Exportacion PDF/CSV | BK-10, FR-10, IT-02, DOC-02 |
