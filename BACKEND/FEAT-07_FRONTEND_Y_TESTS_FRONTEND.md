# FEAT-07 - Tareas Frontend y Testing Frontend

**Feature ID:** FEAT-07  
**Feature Name:** Reporting Dashboard  
**Documento:** Tareas de capa Frontend (UI) y testing Frontend  
**Version:** 1.0  
**Fecha de creacion:** 30 Abril 2026  
**Extraido de:** FEAT-07_ATOMIC_TASKS_BREAKDOWN.md

---

## Indice de Contenidos

1. [Orden de implementacion](#orden)
2. [Tareas Frontend](#frontend)
3. [Pruebas Unitarias Frontend](#testing-frontend)
4. [Pruebas de Integracion y E2E](#testing-integracion)

---

## Orden de Implementacion {#orden}

```text
[BK-09 Endpoints dashboard] (pre-requisito externo)
        ↓
[FR-01 Shell + tabs]
        ↓
[FR-02 Filtros por pestana]
        ├────────────┬────────────┬────────────┬────────────┐
        ↓            ↓            ↓            ↓            ↓
     [FR-03]      [FR-04]      [FR-05]      [FR-06]      [FR-07]
        └────────────┴────────────┴────────────┴────────────┘
                                ↓
                           [FR-08 Estados y org]
                                ↓
                           [FR-09 Auto refresh]
                                ↓
                           [FR-10 Export y reemplazo]
                                ↓
                 [UT-FE-01..04] -> [IT-02] -> [E2E-01, E2E-02]
```

### Justificacion

- El shell y los filtros deben existir antes que cualquier vista especifica.
- Las tabs por dominio pueden construirse en paralelo una vez fijado el estado compartido.
- Los estados compartidos, auto-refresh y export son integraciones transversales y por eso se dejan despues de las vistas base.

---

# Tareas Frontend {#frontend}

## FR-01: Crear shell del Reporting Dashboard con orden de pestanas y vista inicial

**Categoria:** UI/Layout  
**Estimacion:** 3 horas

### Entregables

- Header del modulo.
- Tabs en orden `Consolidado -> Funcional -> Automatizacion -> Performance -> Seguridad`.
- Consolidado como vista inicial.
- Reemplazo visual del acceso al modulo Reportes previo.

### Trazabilidad

- **Spec:** §1, §4.1, GAP-006, MR-004
- **BDD:** Escenario 5

### Dependencias

- BK-09.

---

## FR-02: Implementar barra de filtros con estado por pestana activa

**Categoria:** Estado UI  
**Estimacion:** 4 horas

### Entregables

- Filtros `project_id`, fechas, `test_type`, `script_type`.
- Defaults al mes actual.
- Recarga solo de la pestana activa.
- Conservacion de estado de las pestanas no visitadas o no activas.

### Trazabilidad

- **Spec:** §4.2, §4.3, §15 Flujo 2
- **RN:** RN-06, RN-07
- **VT:** VT-02, VT-03

### Dependencias

- FR-01, BK-01, BK-09.

---

## FR-03: Implementar pestana Consolidado

**Categoria:** UI/Dashboard  
**Estimacion:** 3 horas

### Entregables

- KPIs ejecutivos de las 4 secciones.
- Estado vacio/error por bloque cuando corresponda.

### Trazabilidad

- **Spec:** §9.1, §10
- **BDD:** Escenario 5

### Dependencias

- FR-02, BK-08, BK-11.

---

## FR-04: Implementar pestana Funcional

**Categoria:** UI/Dashboard  
**Estimacion:** 4 horas

### Entregables

- Tarjetas KPI de Calidad, Efectividad y Cobertura.
- Lista de actividad reciente clicable.
- Render correcto de escenarios Tradicional y Gherkin agregados por backend.

### Trazabilidad

- **Spec:** §5.1, §5.2
- **BDD:** Escenario 1, Escenario 6

### Dependencias

- FR-02, BK-03, BK-04, BK-09.

---

## FR-05: Implementar pestana Automatizacion con historico y drill-down

**Categoria:** UI/Dashboard  
**Estimacion:** 4 horas

### Entregables

- KPIs de scripts y ejecuciones.
- Tabla/lista historica agrupada por anio/mes/semana.
- Navegacion al detalle de ejecuciones individuales.

### Trazabilidad

- **Spec:** §6.1, §6.2, §6.3
- **BDD:** Escenario 2

### Dependencias

- FR-02, BK-05, BK-09.

---

## FR-06: Implementar pestana Performance

**Categoria:** UI/Dashboard  
**Estimacion:** 2 horas

### Entregables

- Lista de ultimos 5 reportes.
- Orden descendente por fecha.
- Link al detalle del reporte.

### Trazabilidad

- **Spec:** §7.1
- **BDD:** Escenario 3

### Dependencias

- FR-02, BK-06, BK-09.

---

## FR-07: Implementar pestana Seguridad con resumen, tabla priorizada y actividad reciente

**Categoria:** UI/Dashboard  
**Estimacion:** 4 horas

### Entregables

- Resumen de vulnerabilidades por severidad/estado.
- Tabla priorizada por score.
- Actividad reciente clicable.

### Trazabilidad

- **Spec:** §8.1 a §8.4
- **BDD:** Escenario 4
- **VT:** VT-08

### Dependencias

- FR-02, BK-07, BK-09.

---

## FR-08: Integrar estados compartidos y cambio de organizacion activa

**Categoria:** UX/Estados  
**Estimacion:** 3 horas

### Entregables

- Componentes para `Sin datos para este periodo`, `La operacion tardo demasiado`, `Acceso denegado` y error parcial.
- Selector de organizacion activa solo para Administrador.

### Trazabilidad

- **Spec:** §3, §11, §12
- **RN:** RN-01, RN-02, RN-05
- **VT:** VT-01, VT-05, VT-06

### Dependencias

- FR-03 a FR-07, BK-02, BK-11.

---

## FR-09: Implementar auto-refresh horario de la pestana activa

**Categoria:** Estado UI  
**Estimacion:** 2 horas

### Entregables

- Scheduler de 1 hora.
- Refresh solo de la tab activa.
- Limpieza al salir del dashboard.

### Trazabilidad

- **Spec:** §4.4, §15 Flujo 3
- **VT:** VT-04

### Dependencias

- FR-02 a FR-08.

---

## FR-10: Implementar acciones de exportacion y retiro del acceso al modulo Reportes anterior

**Categoria:** UX/Integracion  
**Estimacion:** 3 horas

### Entregables

- Botones PDF/CSV condicionados por la vista activa.
- Wiring hacia endpoints de export.
- Ajuste de menu/rutas para retirar Reportes anterior.

### Trazabilidad

- **Spec:** §1, §13, MR-004, §15 Flujo 7
- **VT:** VT-07

### Dependencias

- FR-03 a FR-09, BK-10.

---

## Pruebas Unitarias Frontend {#testing-frontend}

## UT-FE-01: Probar shell inicial, orden de tabs y carga por defecto en Consolidado

**Estimacion:** 2 horas

### Casos minimos

- Abre en Consolidado al entrar al modulo.
- Mantiene el orden de tabs definido por spec.
- El acceso anterior a Reportes ya no aparece.

### Trazabilidad

- **BDD:** Escenario 5

### Dependencias

- FR-01, FR-03.

---

## UT-FE-02: Probar renderizado de KPIs Funcionales para Escenario 1 y Escenario 6

**Estimacion:** 2.5 horas

### Casos minimos

- Render `90% / 80% / 80%` para Tradicional.
- Render `85% / 80% / 80%` para Gherkin.
- Lista de actividad reciente funcional clicable.

### Trazabilidad

- **BDD:** Escenario 1, Escenario 6

### Dependencias

- FR-04.

---

## UT-FE-03: Probar historico clicable de Automatizacion del Escenario 2

**Estimacion:** 2 horas

### Casos minimos

- Render del bucket `Abril 2026: 15 / 12 / 3`.
- Click navega al detalle del periodo.

### Trazabilidad

- **BDD:** Escenario 2

### Dependencias

- FR-05.

---

## UT-FE-04: Probar render de Performance y Seguridad para Escenarios 3 y 4

**Estimacion:** 2.5 horas

### Casos minimos

- Performance ordena `22 abr`, `14 abr`, `5 abr`.
- Seguridad renderiza tabla `75, 48, 27, 12, 2` y conteos esperados.

### Trazabilidad

- **BDD:** Escenario 3, Escenario 4

### Dependencias

- FR-06, FR-07.

---

## Pruebas de Integracion y E2E {#testing-integracion}

## IT-02: Probar integracion frontend de filtros, auto-refresh y exportacion

**Estimacion:** 4 horas

### Cobertura

- Cambio de filtro recarga solo la tab activa.
- Auto-refresh de 1 hora sobre la pestana activa.
- Dispatch correcto de export PDF/CSV.
- Estados compartidos coherentes ante vacio, timeout y acceso denegado.

### Trazabilidad

- **RN:** RN-02, RN-06, RN-07
- **VT:** VT-03, VT-04, VT-06, VT-07

### Dependencias

- FR-02, FR-08, FR-09, FR-10.

---

## E2E-01: Validar flujo feliz del dashboard desde Consolidado hasta drill-downs

**Estimacion:** 4 horas

### Cobertura

- Navegacion entre las 5 pestanas.
- Drill-down desde historico de Automatizacion.
- Drill-down desde recientes de Performance y Seguridad.
- Retorno al dashboard con preservacion razonable del contexto visual.

### Trazabilidad

- **BDD:** Escenario 2, Escenario 3, Escenario 4, Escenario 5

### Dependencias

- FR-10, IT-02.

---

## E2E-02: Validar estados vacio/error/acceso denegado y cambio de organizacion activa

**Estimacion:** 4 horas

### Cobertura

- Mensaje `Sin datos para este periodo`.
- Mensaje `La operacion tardo demasiado`.
- Mensaje `Acceso denegado`.
- Cambio de organizacion visible solo para Administrador.

### Trazabilidad

- **RN:** RN-01, RN-02, RN-05
- **VT:** VT-01, VT-05, VT-06

### Dependencias

- FR-08, IT-02.
