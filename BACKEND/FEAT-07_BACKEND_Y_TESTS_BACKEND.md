# FEAT-07 - Cierre Backend para consumo Frontend

**Documento derivado de:** FEAT-07_ATOMIC_TASKS_BREAKDOWN.md  
**Fecha de actualizacion:** 2026-05-04  
**Objetivo:** dejar documentado lo que ya quedo implementado en backend del Reporting Dashboard para que frontend pueda tomar este documento como base de tareas, integracion y validacion.

---

## 1. Resumen ejecutivo

Se implemento un submodulo nuevo llamado **Reporting Dashboard** dentro del modulo existente **Dashboard**.  
No se creo un modulo raiz nuevo. La ruta base backend quedo bajo:

`/api/v1/dashboard/reporting`

El backend ya entrega:

- filtros comunes para todo el dashboard
- resolucion server-side de organizacion y proyecto
- metricas funcionales, automatizacion, performance, seguridad y consolidado
- endpoints por pestana y por listas auxiliares
- exportacion CSV y PDF
- degradacion parcial por seccion cuando una parte falla o no tiene datos
- pruebas unitarias focalizadas del nuevo slice

La implicacion para frontend es directa: la UI debe modelarse como un **submodulo de Dashboard** con tabs o subrutas internas de reporting, no como un producto separado.

---

## 2. Piezas backend creadas

### 2.1 Controlador

- `src/main/java/com/kraken/controllers/v1/ReportingDashboardController.java`

Responsabilidad:

- exponer todos los endpoints REST del submodulo reporting
- mantener la ruta base bajo dashboard
- delegar exportaciones CSV/PDF

### 2.2 DTO de filtros

- `src/main/java/com/kraken/dto/requests/v1/reporting/ReportingDashboardFilterRequestDTO.java`

Campos disponibles:

- `organizationId`
- `projectId`
- `dateFrom`
- `dateTo`
- `testType`
- `scriptType`

### 2.3 DTO de respuesta

- `src/main/java/com/kraken/dto/responses/v1/reporting/ReportingDashboardResponseDTO.java`

Este contrato contiene:

- `filters`
- `consolidated`
- `functional`
- `automation`
- `performance`
- `security`
- `issues`

### 2.4 Servicio de acceso y scoping

- `src/main/java/com/kraken/services/v1/reporting/ReportingDashboardAccessService.java`

Responsabilidad:

- resolver usuario autenticado
- tomar organizacion por defecto del usuario
- permitir cambio de organizacion solo a admin/super admin
- validar que la organizacion exista y este activa para usuarios no admin
- resolver proyecto especifico o todos los proyectos de la organizacion
- aplicar rango por defecto al mes actual

### 2.5 Servicio agregador principal

- `src/main/java/com/kraken/services/v1/reporting/ReportingDashboardService.java`

Responsabilidad:

- construir las secciones funcional, automatizacion, performance, seguridad y consolidado
- exponer listas auxiliares de actividad reciente e historicos
- degradar parcialmente por seccion sin romper el dashboard completo

### 2.6 Servicio de exportacion

- `src/main/java/com/kraken/services/v1/reporting/ReportingDashboardExportService.java`

Responsabilidad:

- generar CSV por seccion
- generar PDF resumido por seccion
- construir nombres de archivo consistentes

### 2.7 Tests creados

- `src/test/java/com/kraken/services/v1/reporting/ReportingDashboardServiceTest.java`
- `src/test/java/com/kraken/services/v1/reporting/ReportingDashboardControllerTest.java`

---

## 3. Endpoints disponibles

### 3.1 Dashboard completo

- `GET /api/v1/dashboard/reporting`

Devuelve todas las secciones en una sola respuesta:

- `filters`
- `consolidated`
- `functional`
- `automation`
- `performance`
- `security`
- `issues`

Uso recomendado frontend:

- carga inicial del modulo
- refresco general del reporting dashboard

### 3.2 Consolidado

- `GET /api/v1/dashboard/reporting/consolidated`

### 3.3 Funcional

- `GET /api/v1/dashboard/reporting/functional`
- `GET /api/v1/dashboard/reporting/functional/recent-activity`

### 3.4 Automatizacion

- `GET /api/v1/dashboard/reporting/automation`
- `GET /api/v1/dashboard/reporting/automation/history`

### 3.5 Performance

- `GET /api/v1/dashboard/reporting/performance`
- `GET /api/v1/dashboard/reporting/performance/recent`

### 3.6 Seguridad

- `GET /api/v1/dashboard/reporting/security`
- `GET /api/v1/dashboard/reporting/security/priorities`

### 3.7 Exportacion

- `GET /api/v1/dashboard/reporting/export/csv?section=consolidated`
- `GET /api/v1/dashboard/reporting/export/pdf?section=consolidated`

`section` acepta estos valores:

- `consolidated`
- `functional`
- `automation`
- `performance`
- `security`

---

## 4. Reglas de acceso y filtros que frontend debe respetar

### 4.1 Permisos

El controlador usa estos permisos:

- `DASHBOARD_LEADER_INDEX`
- `DASHBOARD_ANALYST_INDEX`

Frontend no deberia asumir acceso universal. Si el usuario no tiene permiso, el modulo debe quedar oculto o manejar el rechazo del backend.

### 4.2 Organizacion

Reglas implementadas:

- si no se envia `organizationId`, backend usa la organizacion por defecto del usuario
- un usuario no admin no puede cambiar a otra organizacion
- admin o super admin si puede consultar otra organizacion
- si la organizacion no existe o no esta activa para usuario no admin, backend responde `Acceso denegado`

Implicacion frontend:

- para usuarios normales no hace falta exponer selector de organizacion libre
- si existe selector de organizacion, debe estar condicionado por rol

### 4.3 Proyecto

Reglas implementadas:

- si no se envia `projectId`, backend agrega todos los proyectos de la organizacion
- si se envia `projectId`, backend valida que pertenezca a la organizacion y no este eliminado

Implicacion frontend:

- el selector de proyecto puede tener opcion `Todos`
- si un proyecto deja de pertenecer a la org, backend bloqueara la consulta

### 4.4 Fechas

Reglas implementadas:

- si no se envia `dateFrom/dateTo`, backend usa el mes actual completo
- `dateFrom` se normaliza al inicio del dia
- `dateTo` se normaliza al final del dia

Implicacion frontend:

- el filtro inicial del date range puede mostrar mes actual
- si frontend no envia fechas, backend sigue respondiendo con un default valido

### 4.5 Filtros de dominio

Filtros soportados:

- `testType`
- `scriptType`

Implicacion frontend:

- se pueden modelar como filtros opcionales
- no son obligatorios para la primera version de UI, pero el backend ya los soporta

---

## 5. Contrato de respuesta que frontend debe modelar

### 5.1 Estados de seccion

Cada seccion puede venir con estos estados:

- `READY`
- `NO_DATA`
- `TIMEOUT`
- `ACCESS_DENIED`

Esto aplica a:

- `functional.state`
- `automation.state`
- `performance.state`
- `security.state`
- `consolidated.state`

Implicacion frontend:

- cada tab debe soportar estado propio
- no se debe asumir que si una seccion falla, todas fallan
- el dashboard completo puede llegar con partes utiles y otras degradadas

### 5.2 Lista `issues`

Cuando el endpoint general captura un fallo parcial, backend llena:

- `issues[].section`
- `issues[].state`
- `issues[].message`

Implicacion frontend:

- se puede mostrar banner no bloqueante por seccion
- tambien sirve para trazabilidad en QA

### 5.3 Filtros aplicados

`filters` devuelve lo que backend realmente uso:

- `organizationId`
- `projectId`
- `dateFrom`
- `dateTo`
- `testType`
- `scriptType`

Implicacion frontend:

- usar esto para refrescar chips, subtitulos o labels de contexto
- no depender solo del estado local del formulario

---

## 6. Logica entregada por cada bloque

### 6.1 Consolidado

Campos disponibles:

- `functionalQuality`
- `functionalEffectiveness`
- `functionalCoverage`
- `automationExecutions`
- `automationSuccessRate`
- `performanceReports`
- `securityVulnerabilities`
- `securityCriticalOpen`

Uso frontend:

- cards ejecutivas o hero metrics
- resumen de alto nivel al entrar al submodulo

### 6.2 Funcional

Campos principales:

- `detectedFormat`
- `totalCases`
- `quality`
- `effectiveness`
- `coverage`
- `recentActivity`

Reglas implementadas:

- detecta `TRADITIONAL`, `GHERKIN` o `MIXED`
- calidad valida estructura del caso
- para Gherkin exige `Feature`, `Scenario`, `Given`, `When`, `Then`
- para tradicional acepta `title + description + expected_result` o steps estructurados con `action` y `expected_result`
- el backend soporta flags en atributos para denominadores flexibles:
  - `qualityEligible`
  - `effectivenessEligible`
  - `coverageEligible`

Uso frontend:

- mostrar el formato detectado como badge o descriptor
- mostrar los 3 indicadores como porcentaje y fraccion
- exponer actividad reciente funcional

### 6.3 Automatizacion

Campos principales:

- `totalScripts`
- `totalExecutions`
- `successfulExecutions`
- `failedExecutions`
- `successRate`
- `history`
- `recentActivity`

Reglas implementadas:

- el historico se agrupa por `YearMonth`
- los buckets se devuelven en texto localizado en espanol
- `successRate` se calcula sobre ejecuciones exitosas vs total

Uso frontend:

- grafico de historico
- cards KPI de scripts y ejecuciones
- lista de actividad reciente automatizada

### 6.4 Performance

Campos principales:

- `totalReports`
- `averageResponseTimeMs`
- `recentReports`

Reglas implementadas:

- toma maximo 5 reportes recientes para la lista resumida
- orden descendente por fecha efectiva de ejecucion
- expone `executionId`, `label`, `executedAt`, `status`, `avgResponseTimeMs`, `totalErrors`

Uso frontend:

- tabla corta de ultimos reportes
- KPI de tiempo promedio
- acceso a detalle usando `executionId`

### 6.5 Seguridad

Campos principales:

- `globalScore`
- `classification`
- `totalVulnerabilities`
- `criticalOpen`
- `openCount`
- `closedCount`
- `prioritizedItems`
- `recentActivity`

Reglas implementadas:

- prioriza maximo 5 items por score descendente
- clasificacion por severidad:
  - critical = 75
  - high = 48
  - medium = 27
  - low = 12
  - info/default = 2
- clasificacion global:
  - `>= 75` => `Critical`
  - `>= 48` => `High`
  - `>= 27` => `Medium`
  - `>= 12` => `Low`
  - menor => `Info`

Uso frontend:

- cards de vulnerabilidades y criticas abiertas
- tabla priorizada de riesgos
- indicador visual de clasificacion global

Particularidad importante:

- el dominio de seguridad usa `orgId` numerico (`Long`) mientras el resto del sistema usa `organizationId` tipo String/UUID
- backend hace un puente defensivo: si puede mapear el id, consulta seguridad; si no puede mapearlo, la seccion vuelve `NO_DATA` en lugar de romper todo el dashboard

Implicacion frontend:

- no tratar `NO_DATA` de seguridad como error fatal del modulo completo

---

## 7. Exportaciones entregadas

### 7.1 CSV

El CSV no es unico para todas las vistas; cambia segun la seccion.

Formatos implementados:

- `functional`: metricas con numerador, denominador y porcentaje
- `automation`: buckets historicos
- `performance`: reportes recientes
- `security`: items priorizados
- `consolidated`: resumen clave/valor

### 7.2 PDF

El PDF es un resumen simple por seccion, no un reporte visual complejo.

Implicacion frontend:

- el boton export debe entenderse como export funcional del dato actual, no como export pixel perfect de la UI

### 7.3 Nombres de archivo

Patron implementado:

`reporting-dashboard-{section}-{from}-{to}.{ext}`

Si no se enviaron fechas:

- se usa `current-month`

---

## 8. Resiliencia y comportamiento de errores

El endpoint general del dashboard usa captura por seccion.

Comportamiento implementado:

- si una seccion falla con `FORBIDDEN`, esa seccion cae en `ACCESS_DENIED`
- si una seccion lanza otra excepcion, cae en `TIMEOUT`
- si una seccion no tiene registros, cae en `NO_DATA`
- el resto del dashboard puede seguir en `READY`

Implicacion frontend:

- no bloquear toda la pantalla por fallo parcial
- renderizar placeholders, empty states o mensajes locales por tab/card

---

## 9. Validaciones backend ya ejecutadas

Tests focalizados creados y pasados:

- formulas funcionales tradicionales
- composicion del dashboard completo con automatizacion, performance y seguridad
- respuesta basica del controlador
- export CSV con attachment

Estado de validacion al cierre de este documento:

- `6` tests pasados
- `0` tests fallidos en el slice nuevo de reporting

Valores ya verificados en tests:

- Funcional: `90 / 80 / 80`
- Automatizacion: `15` ejecuciones, `80%` success rate
- Performance: `3` reportes
- Seguridad: `5` vulnerabilidades, `2` criticas abiertas

---

## 10. Lo que frontend deberia construir a partir de esto

### 10.1 Estructura funcional recomendada

Frontend deberia modelar Reporting Dashboard como submodulo de Dashboard con:

- vista contenedora de reporting
- tabs o subrutas para:
  - Consolidated
  - Functional
  - Automation
  - Performance
  - Security
- barra de filtros compartida
- acciones de export por seccion activa

### 10.2 Tareas frontend que este backend ya habilita

- crear ruta hija dentro de Dashboard para Reporting Dashboard
- construir loader inicial usando `GET /api/v1/dashboard/reporting`
- mapear contrato `ReportingDashboardResponseDTO`
- pintar cards del consolidado
- construir widgets de funcional
- construir widgets de automatizacion con historico
- construir tabla/lista de performance reciente
- construir tabla/lista de prioridades de seguridad
- renderizar estados `READY`, `NO_DATA`, `TIMEOUT`, `ACCESS_DENIED`
- mostrar mensajes provenientes de `issues`
- implementar panel de filtros con `organizationId`, `projectId`, `dateFrom`, `dateTo`, `testType`, `scriptType`
- implementar export CSV/PDF de la vista activa

### 10.3 Decisiones de UI que no deben contradecir backend

- no asumir que seguridad siempre tiene datos
- no asumir que `projectId` siempre viene en respuesta; si se consultan todos los proyectos puede venir `null`
- no asumir error global cuando una sola seccion este degradada
- no sacar Reporting Dashboard fuera del modulo Dashboard

---

## 11. Recomendacion de consumo para frontend

Para reducir roundtrips en la primera version:

1. cargar `GET /api/v1/dashboard/reporting` al entrar
2. reutilizar la respuesta para pintar resumen y tabs
3. llamar endpoints especificos solo si una tab necesita refresco aislado o lazy loading
4. usar export segun tab activa

---

## 12. Cierre

Backend FEAT-07 quedo entregado como una capacidad nueva de reporting dentro de dashboard, con contrato estable para filtros, estados, metricas y exportacion.  
Este documento ya puede usarse como base para desglosar tareas frontend, definir componentes, modelar estados de UI y planear integracion con QA.# FEAT-07 - Cierre Backend para Consumo Frontend

**Feature:** Reporting Dashboard  
**Fecha de actualizacion:** 2026-05-04  
**Objetivo del documento:** dejar trazado lo que ya quedo implementado en backend para que frontend pueda tomar este documento como base de sus tareas, flujos, estados y contratos.

---

## 1. Resumen ejecutivo

Se implemento un submodulo nuevo de dashboard llamado **Reporting Dashboard**.

No se creo un modulo raiz aparte. El alcance se monto como subruta de `dashboard`, reutilizando patrones ya existentes de permisos, scoping por organizacion y estilo de respuesta del backend.

Ruta base del modulo:

```text
/api/v1/dashboard/reporting
```

El backend ya entrega:

- filtros comunes para todas las pestanas
- consolidado general
- seccion funcional
- seccion de automatizacion
- seccion de performance
- seccion de seguridad
- actividad reciente y datos de drill-down por seccion
- exportacion CSV y PDF
- degradacion parcial por seccion en el endpoint agregado

---

## 2. Decision de arquitectura

El Reporting Dashboard queda como **submodulo del Dashboard existente**.

Esto implica para frontend:

- no levantar una experiencia completamente separada del dashboard actual
- reutilizar, cuando aplique, layout, permisos, breadcrumbs, tabs, filtros y patrones visuales del modulo `dashboard`
- tratar `reporting` como una capacidad hija dentro de dashboard

---

## 3. Componentes backend creados

### 3.1 Controller

- `src/main/java/com/kraken/controllers/v1/ReportingDashboardController.java`

Responsabilidad:

- expone endpoints REST del submodulo
- delega al servicio agregador y al servicio de exportacion

### 3.2 DTO de filtros

- `src/main/java/com/kraken/dto/requests/v1/reporting/ReportingDashboardFilterRequestDTO.java`

Responsabilidad:

- contrato de entrada comun para todas las consultas del reporting dashboard

Campos:

- `organizationId`
- `projectId`
- `dateFrom`
- `dateTo`
- `testType`
- `scriptType`

### 3.3 DTO de respuesta

- `src/main/java/com/kraken/dto/responses/v1/reporting/ReportingDashboardResponseDTO.java`

Responsabilidad:

- contrato agregado del dashboard completo
- contratos por seccion
- estados por seccion

### 3.4 Servicio de acceso

- `src/main/java/com/kraken/services/v1/reporting/ReportingDashboardAccessService.java`

Responsabilidad:

- resolver usuario actual
- resolver organizacion activa
- validar acceso por organizacion
- resolver proyectos aplicables
- completar rango de fechas por defecto

### 3.5 Servicio principal de agregacion

- `src/main/java/com/kraken/services/v1/reporting/ReportingDashboardService.java`

Responsabilidad:

- calcular metricas y datasets de cada pestana
- construir consolidado
- aplicar degradacion parcial cuando una seccion falla

### 3.6 Servicio de exportacion

- `src/main/java/com/kraken/services/v1/reporting/ReportingDashboardExportService.java`

Responsabilidad:

- generar exportacion CSV por seccion
- generar exportacion PDF por seccion
- construir nombres consistentes de archivo

### 3.7 Tests agregados

- `src/test/java/com/kraken/services/v1/reporting/ReportingDashboardServiceTest.java`
- `src/test/java/com/kraken/services/v1/reporting/ReportingDashboardControllerTest.java`

---

## 4. Seguridad, permisos y scoping

El controller usa:

```java
@RequirePermission({Permission.DASHBOARD_LEADER_INDEX, Permission.DASHBOARD_ANALYST_INDEX})
```

Reglas implementadas:

- el usuario comun consume sobre su `defaultOrganization`
- si no envia `organizationId`, backend usa la organizacion por defecto del usuario
- solo perfiles admin o super pueden consultar otra organizacion distinta a la default
- si el usuario no admin intenta consultar otra organizacion, backend responde `403` con mensaje `Acceso denegado`
- si se envia `projectId`, backend valida que el proyecto pertenezca a la organizacion resuelta
- si no se envia `projectId`, backend toma todos los proyectos de la organizacion

Implicacion para frontend:

- no confiar en que el combo de organizacion este siempre habilitado
- el selector de organizacion debe depender del rol del usuario
- si backend devuelve `ACCESS_DENIED`, el front debe renderizar estado de acceso, no una pantalla rota

---

## 5. Reglas de filtros

Filtros disponibles actualmente:

- `organizationId`
- `projectId`
- `dateFrom`
- `dateTo`
- `testType`
- `scriptType`

Comportamiento implementado:

- si `dateFrom` no llega, se usa el primer dia del mes actual a las `00:00:00`
- si `dateTo` no llega, se usa el ultimo dia del mes actual a `23:59:59.999...`
- `projectId` es opcional
- `testType` filtra en funcional por nombre, slug o id del tipo de prueba
- `scriptType` filtra automatizacion por tipo de script

Implicacion para frontend:

- el front puede inicializar el filtro de fecha con mes actual para alinear experiencia con backend
- si el front no manda fechas, backend igual responde de forma valida
- si el front muestra proyecto como `Todos`, debe omitir `projectId` y no enviar un valor artificial

---

## 6. Endpoints disponibles

### 6.1 Agregado principal

```text
GET /api/v1/dashboard/reporting
```

Entrega en una sola respuesta:

- filtros aplicados
- consolidado
- funcional
- automatizacion
- performance
- seguridad
- issues por degradacion parcial

### 6.2 Consolidado

```text
GET /api/v1/dashboard/reporting/consolidated
```

### 6.3 Funcional

```text
GET /api/v1/dashboard/reporting/functional
GET /api/v1/dashboard/reporting/functional/recent-activity
```

### 6.4 Automatizacion

```text
GET /api/v1/dashboard/reporting/automation
GET /api/v1/dashboard/reporting/automation/history
```

### 6.5 Performance

```text
GET /api/v1/dashboard/reporting/performance
GET /api/v1/dashboard/reporting/performance/recent
```

### 6.6 Seguridad

```text
GET /api/v1/dashboard/reporting/security
GET /api/v1/dashboard/reporting/security/priorities
```

### 6.7 Exportacion

```text
GET /api/v1/dashboard/reporting/export/csv?section={section}
GET /api/v1/dashboard/reporting/export/pdf?section={section}
```

Valores funcionales de `section`:

- `consolidated`
- `functional`
- `automation`
- `performance`
- `security`

---

## 7. Contrato de respuesta que frontend debe modelar

### 7.1 Estados por seccion

Cada seccion puede venir en uno de estos estados:

- `READY`
- `NO_DATA`
- `TIMEOUT`
- `ACCESS_DENIED`

Esto aplica a:

- `functional.state`
- `automation.state`
- `performance.state`
- `security.state`
- `consolidated.state`

### 7.2 Objeto raiz

El endpoint principal entrega:

```json
{
  "filters": {},
  "consolidated": {},
  "functional": {},
  "automation": {},
  "performance": {},
  "security": {},
  "issues": []
}
```

### 7.3 `filters`

Backend devuelve los filtros realmente aplicados, no solo los solicitados.

Campos:

- `organizationId`
- `projectId`
- `dateFrom`
- `dateTo`
- `testType`
- `scriptType`

Implicacion para frontend:

- el front puede usar este nodo para refrescar UI o confirmar filtros efectivos
- si no hubo `projectId` unico, puede venir `null`

### 7.4 `issues`

Cuando una seccion falla en el endpoint agregado, no se rompe toda la pantalla. En cambio backend agrega elementos como:

```json
{
  "section": "security",
  "state": "TIMEOUT",
  "message": "..."
}
```

Implicacion para frontend:

- la vista principal no debe asumir que si una tarjeta falla, toda la pagina falla
- se deben renderizar estados por bloque

---

## 8. Logica funcional implementada por seccion

### 8.1 Consolidado

Backend compone el consolidado a partir de las otras cuatro secciones.

Campos expuestos:

- `functionalQuality`
- `functionalEffectiveness`
- `functionalCoverage`
- `automationExecutions`
- `automationSuccessRate`
- `performanceReports`
- `securityVulnerabilities`
- `securityCriticalOpen`

Uso esperado en frontend:

- tarjetas resumen o KPIs superiores
- vista ejecutiva de una sola lectura

### 8.2 Funcional

Campos principales:

- `detectedFormat`
- `totalCases`
- `quality`
- `effectiveness`
- `coverage`
- `recentActivity`

Reglas implementadas:

- deteccion de formato `TRADITIONAL`, `GHERKIN` o `MIXED`
- calidad evalua estructura valida
- efectividad usa aprobacion sobre denominador elegible
- cobertura usa ejecucion sobre denominador elegible
- backend soporta flags en atributos para flexibilizar denominadores:
  - `qualityEligible`
  - `effectivenessEligible`
  - `coverageEligible`

Validacion estructural implementada:

- caso tradicional valido si tiene `title`, `description` y `expected_result`, o si `steps[]` tiene `action` y `expected_result`
- caso Gherkin valido si detecta `Feature`, `Scenario`, `Given`, `When` y `Then`

Uso esperado en frontend:

- tarjetas de metricas con porcentaje y fraccion
- badge de tipo detectado
- lista de actividad reciente

### 8.3 Automatizacion

Campos principales:

- `totalScripts`
- `totalExecutions`
- `successfulExecutions`
- `failedExecutions`
- `successRate`
- `history`
- `recentActivity`

Reglas implementadas:

- exito cuenta ejecuciones `PASSED`
- fallidas cuentan `FAILED`, `ERROR` y `CANCELED`
- historico agrupado por `YearMonth`
- el label del bucket sale en formato de mes en espanol

Uso esperado en frontend:

- grafica de historico
- KPI general de automatizacion
- tabla o lista de ultimas ejecuciones

### 8.4 Performance

Campos principales:

- `totalReports`
- `averageResponseTimeMs`
- `recentReports`

Reglas implementadas:

- toma ejecuciones del repositorio de performance de la organizacion
- ordena por fecha descendente
- devuelve maximo 5 reportes recientes en el dataset resumido
- usa `executionStartedAt` como fecha principal cuando existe

Uso esperado en frontend:

- tabla de reportes recientes
- KPI de cantidad de reportes
- KPI de tiempo promedio de respuesta

### 8.5 Seguridad

Campos principales:

- `globalScore`
- `classification`
- `totalVulnerabilities`
- `criticalOpen`
- `openCount`
- `closedCount`
- `prioritizedItems`
- `recentActivity`

Reglas implementadas:

- puntajes por severidad:
  - critical = 75
  - high = 48
  - medium = 27
  - low = 12
  - default/info = 2
- clasificacion global:
  - `Critical` si score >= 75
  - `High` si score >= 48
  - `Medium` si score >= 27
  - `Low` si score >= 12
  - `Info` en el resto
- priorizacion descendente por score
- considera cerrados los estados `CLOSED`, `DONE` y `RESOLVED`

Particularidad importante:

- el dominio de seguridad usa `orgId` numerico (`Long`)
- la organizacion normal del sistema llega como `String`
- backend implemento una conversion defensiva: si no logra mapear el id a formato numerico, la seccion de seguridad cae a `NO_DATA` en lugar de romper todo el dashboard

Uso esperado en frontend:

- scorecard de seguridad
- tabla priorizada de hallazgos
- visual de abiertos vs cerrados

---

## 9. Degradacion parcial y manejo de estados

El endpoint principal `/api/v1/dashboard/reporting` esta preparado para degradacion parcial.

Eso significa:

- si una seccion falla por acceso, se devuelve esa seccion con `ACCESS_DENIED`
- si una seccion lanza error inesperado, se devuelve esa seccion con `TIMEOUT`
- el resto de secciones puede seguir llegando en `READY`
- el array `issues` describe que bloque fallo y por que

Comportamiento del consolidado:

- si todas las secciones estan en `NO_DATA`, el consolidado queda en `NO_DATA`
- en cualquier otro caso, consolidado queda en `READY` con los valores disponibles

Implicacion para frontend:

- no usar un unico estado global de pagina para todo el reporting dashboard
- modelar skeleton, vacio, acceso denegado y timeout por pestana o por bloque

---

## 10. Exportaciones

El backend ya expone exportacion CSV y PDF por seccion.

### 10.1 CSV

Cada seccion exporta una estructura distinta:

- `functional`: metrica, numerador, denominador, porcentaje
- `automation`: buckets e indicadores por bucket
- `performance`: reportes recientes
- `security`: items priorizados
- `consolidated`: pares `section,value`

### 10.2 PDF

El PDF actual es un resumen simple por seccion.

Incluye:

- nombre de la vista
- organizacion
- proyecto o `Todos`
- resumen principal de KPIs de la seccion

### 10.3 Nombre de archivo

Patron implementado:

```text
reporting-dashboard-{section}-{from}-{to}.{extension}
```

Si no llegan fechas:

```text
reporting-dashboard-{section}-current-month-current-month.{extension}
```

Implicacion para frontend:

- el front ya puede cablear botones de exportacion por pestana
- no hace falta construir el nombre del archivo en cliente

---

## 11. Casos de validacion ya cubiertos en backend

Se validaron tests focalizados para el slice nuevo.

Cobertura funcional ya probada:

- funcional tradicional con resultados esperados:
  - calidad `27/30 = 90%`
  - efectividad `20/25 = 80%`
  - cobertura `24/30 = 80%`
- automatizacion:
  - `15` ejecuciones
  - `80%` success rate
- performance:
  - `3` reportes
- seguridad:
  - `5` vulnerabilidades
  - `2` criticas abiertas
- consolidado:
  - reutiliza los valores anteriores correctamente

Estado de la validacion ejecutada:

- `6` tests pasados
- `0` tests fallidos

---

## 12. Recomendaciones directas para que frontend derive sus tareas

Frontend puede partir este feature en tareas reales usando este backend ya disponible.

### 12.1 Tareas de estructura y navegacion

- montar `Reporting Dashboard` como submodulo dentro de `Dashboard`
- definir ruta hija del dashboard
- agregar breadcrumb o contexto visual que deje claro que no es un dashboard separado

### 12.2 Tareas de filtros

- construir barra de filtros comun para todas las pestanas
- soportar `organization`, `project`, `date range`, `test type`, `script type`
- bloquear o esconder selector de organizacion para usuarios no admin
- persistir o reflejar filtros aplicados usando el nodo `filters` de respuesta

### 12.3 Tareas de estados UI

- renderizar `READY`, `NO_DATA`, `TIMEOUT` y `ACCESS_DENIED`
- manejar estado por seccion y no solo por pagina completa
- renderizar mensajes a partir de `message` e `issues`

### 12.4 Tareas de vistas

- vista de consolidado con KPIs ejecutivos
- vista funcional con metricas, badge de formato y actividad reciente
- vista automatizacion con historico y actividad reciente
- vista performance con reportes recientes y promedio de respuesta
- vista seguridad con score, clasificacion, conteos y tabla priorizada

### 12.5 Tareas de exportacion

- boton CSV por vista activa
- boton PDF por vista activa
- manejo de descarga de binarios con attachment

### 12.6 Tareas de consumo tecnico

- definir tipos/interfaces del contrato raiz y de cada seccion
- centralizar un cliente API de reporting dashboard
- mapear fechas y nulos correctamente
- soportar que `projectId` aplicado venga en `null` cuando el alcance sea multiple

---

## 13. Riesgos o consideraciones que frontend debe conocer

- seguridad puede venir en `NO_DATA` aunque existan otras secciones con datos, por la conversion entre id de organizacion string y orgId numerico del dominio de riesgos
- el endpoint agregado puede traer mezcla de secciones listas y secciones degradadas
- el historico de automatizacion esta agrupado por mes, no por semana ni por dia
- el PDF actual es resumen, no reporte visual enriquecido
- el backend ya soporta exportacion, pero frontend debe decidir si la accion vive globalmente o por pestana

---

## 14. Conclusion

El backend de FEAT-07 ya dejo operativo el submodulo `Reporting Dashboard` dentro de `Dashboard`, con contratos estables para filtros, KPIs, actividad reciente, drill-down resumido, exportaciones y manejo de estados parciales.

Con este documento, frontend ya puede derivar sus tareas sobre una base concreta, evitando trabajar desde supuestos y tomando directamente:

- endpoints reales
- forma de los datos
- estados de UI que hay que renderizar
- reglas de acceso
- limitaciones y consideraciones del comportamiento backend
