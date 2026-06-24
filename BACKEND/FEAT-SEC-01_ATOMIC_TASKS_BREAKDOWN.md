# FEAT-SEC-01: Descomposición de Tareas Atómicas

**Feature:** Generación y Gestión de Casos de Prueba de Seguridad Básicas  
**Versión:** v2  
**Fecha:** 2026-05-28  
**Basado en:** spec_refinado_FEAT-SEC-01 v2

---

## 📋 Tabla de Contenidos

1. [Orden de Implementación Recomendado](#orden-de-implementación-recomendado)
2. [Tareas Backend](#tareas-backend)
3. [Tareas Frontend](#tareas-frontend)
4. [Tareas de Testing](#tareas-de-testing)
5. [Tareas de Documentación](#tareas-de-documentación)
6. [Matriz de Trazabilidad](#matriz-de-trazabilidad)

---

## Orden de Implementación Recomendado

### Fases y Justificación

```
FASE 1: Infraestructura (Backend + N8N)
├─ Modelo de datos y persistencia
├─ APIs REST básicas (CRUD)
├─ Integración N8N (recepción de prompts)
└─ Integración Jira (exportación)

FASE 2: Lógica de Negocio (Backend)
├─ Gestión de estados y transiciones
├─ Control de acceso y permisos
├─ Reglas de negocio (RN-01 a RN-06)
└─ Validaciones de campos obligatorios

FASE 3: Integración Frontend + Backend
├─ UI del generador (prompts, inputs)
├─ UI de biblioteca de casos
├─ Filtros y búsqueda
└─ Exportación a Jira

FASE 4: Testing Automatizado
├─ Tests unitarios (servicios)
├─ Tests de integración (APIs)
├─ Tests E2E (flujos completos)
└─ Tests de permisos

FASE 5: Documentación y Ajustes
├─ README técnico
├─ Diagramas de arquitectura
├─ Guía de usuario
└─ Playbook de operaciones
```

**Justificación:**
- El backend sienta la base sin la que el frontend no puede funcionar
- N8N debe estar listo antes de que el frontend llame a generación con IA
- Los tests validan cada capa conforme se implementa
- Documentación se realiza al final cuando todo está estable

---

## Tareas Backend

### BACKEND-TASK-001: Modelo de datos — Entidad SecurityTestCase

**Descripción:**  
Crear el modelo de datos base para casos de prueba de seguridad con todos los campos obligatorios, opcionales y automáticos del sistema (§4.3).

**Especificación técnica:**
- Crear tabla `security_test_cases` en MySQL con schema de [FEAT-SEC-01_N8N_FLOW_SPECIFICATIONS.md](#)
- Campos: ID, título, descripción, categoría OWASP, severidad, módulo, tipo de activo, precondiciones, pasos, resultado esperado, prioridad, estado, proyecto_id, usuario_creador_id, fecha_creación, fecha_última_modificación, usuario_última_modificación_id, origen, versión, estado_integración_jira, ticket_jira_id
- Índices: proyecto_id, estado, severidad, usuario_creador_id, categoría_owasp
- Auditoría: registrar toda modificación en tabla `security_test_cases_audit`

**Trazabilidad:**
- Satisface: §4.3 (Modelo de datos)
- Reglas de negocio: RN-01 (Clasificación OWASP obligatoria), RN-02 (Severidad obligatoria)

**Dependencias:**
- Ninguna (inicial)

**Estimación:** 2 horas

**Criterios de Aceptación (Técnicos):**
- ✅ Tabla creada con todas las columnas
- ✅ Constraints: NOT NULL en campos obligatorios, CHECK para valores válidos de OWASP y severidad
- ✅ Índices creados para optimizar queries de filtrado
- ✅ Tabla de auditoría registra INSERT, UPDATE con usuario y timestamp

---

### BACKEND-TASK-002: Entidades de Control de Acceso — Roles y Permisos

**Descripción:**  
Crear tablas y relaciones para gestionar roles (Administrador, QA Security, Líder QA) y permisos sobre el módulo de seguridad (§3).

**Especificación técnica:**
- Tablas relacionadas: `roles`, `permissions`, `role_permissions`, `user_role_project`
- Roles: Administrador, QA_SECURITY, LIDER_QA
- Permisos: CREATE_SECURITY_CASE, EDIT_SECURITY_CASE, DELETE_SECURITY_CASE, APPROVE_SECURITY_CASE, EXPORT_TO_JIRA, REOPEN_SECURITY_CASE
- Relación many-to-many: usuarios ↔ roles ↔ proyectos
- Vista SQL: `v_user_security_permissions` que retorna permisos efectivos de un usuario en un proyecto

**Trazabilidad:**
- Satisface: §3 (Usuarios y Roles), §3.2 (Control de acceso), §4.4 (Actores por transición)
- Reglas de negocio: RN-05 (Creación restringida por permisos), RN-06 (Visibilidad aislada por proyecto)

**Dependencias:**
- BACKEND-TASK-001 (modelo base)

**Estimación:** 2 horas

**Criterios de Aceptación (Técnicos):**
- ✅ Tablas creadas con relaciones correctas
- ✅ Vista `v_user_security_permissions` retorna permisos correctos
- ✅ Query de ejemplo: obtener permisos de usuario X en proyecto Y
- ✅ No existen referencias cruzadas circulares

---

### BACKEND-TASK-003: Repository y DAL — Persistencia

**Descripción:**  
Implementar capa de acceso a datos (DAO/Repository pattern) para SecurityTestCase con operaciones CRUD y queries complejas (filtrado, búsqueda, ordenamiento).

**Especificación técnica:**
- Clase: `SecurityTestCaseRepository` (o `SecurityTestCaseDAO`)
- Métodos:
  - `create(securityTestCase)` → retorna ID
  - `findById(id)` → objeto completo
  - `findByProject(projectId, filters?, sort?, page?)` → lista paginada
  - `findByState(projectId, state)` → lista
  - `findCritical(projectId)` → casos críticos ordenados por fecha DESC
  - `updateState(id, newState, actor_id)` → valida transición
  - `updateSeverity(id, newSeverity, actor_id)` → registra auditoría
  - `softDelete(id, actor_id)` → eliminación lógica
  - `search(projectId, keyword)` → búsqueda full-text (§4.5)
  - `getWithAuditTrail(id)` → caso + historial de cambios

- Queries optimizadas con índices y prepared statements
- Manejo de transacciones para operaciones multi-tabla (ej: cambio de estado + auditoría)

**Trazabilidad:**
- Satisface: §4.5 (Gestión del listado), §4.4 (Ciclo de vida)
- Reglas de negocio: RN-06 (Visibilidad aislada por proyecto)

**Dependencias:**
- BACKEND-TASK-001, BACKEND-TASK-002

**Estimación:** 3 horas

**Criterios de Aceptación (Técnicos):**
- ✅ Todos los métodos del Repository implementados y testeados
- ✅ Búsqueda full-text sobre título, descripción, ID, endpoint, etiquetas, creador
- ✅ Filtros combinables (proyecto, módulo, OWASP, severidad, estado, creador, origen)
- ✅ Ordenamiento por: fecha_creación, severidad, prioridad, estado, nombre, última_modificación
- ✅ Paginación: limit y offset funcionales

---

### BACKEND-TASK-004: Servicio de Lógica de Negocio — SecurityTestCaseService

**Descripción:**  
Implementar servicio que orquesta la lógica de negocio: gestión de estados, validaciones, reglas, notificaciones y auditoría.

**Especificación técnica:**
- Clase: `SecurityTestCaseService`
- Métodos principales:
  - `createDraft(projectId, userId, minimalData)` → estado Borrador (§7.2)
  - `generateFromAI(projectId, userId, promptType, input)` → llama N8N, obtiene casos, guarda estado Generado (§4.1, §5)
  - `createManual(projectId, userId, fullCaseData)` → validación completa, estado Generado (§4.1 opción secundaria)
  - `approveDraft(draftId, userId)` → Borrador → Generado si campos obligatorios completos
  - `transitionState(caseId, targetState, userId, justification?)` → valida transición permitida (§4.4), registra auditoría
  - `updateSeverity(caseId, newSeverity, userId)` → solo Administrador, Líder QA, QA Security; notifica si pasa a Crítica (RN-03)
  - `reopenCase(caseId, userId, justification)` → solo Líder QA, Administrador; validación de condiciones (§4.4)
  - `softDeleteCase(caseId, userId)` → solo Administrador; eliminación lógica con auditoría
  - `validateMandatoryFields(caseData)` → verifica: título, descripción, categoría OWASP, severidad, módulo, tipo de activo, precondiciones, pasos, resultado esperado (§7.2)
  - `notifyOnCriticalCase(caseId)` → envía notificación interna + email (RN-03)
  - `validateCanExportToJira(caseId)` → caso debe estar en estado Aprobado
  - `recordAuditEntry(caseId, action, userId, details)` → registra cambio en auditoría

**Reglas implementadas:**
- RN-01: Categoría OWASP obligatoria (bloquea guardado fuera de Borrador sin OWASP)
- RN-02: Severidad obligatoria con valor por defecto Medio (auto-asigna Medio si no se especifica)
- RN-03: Tratamiento prioritario de Críticos (visualización, notificaciones, cierre obligatorio con evidencia)
- RN-04: No exponer datos sensibles (sanitización en respuestas API)
- RN-05: Creación restringida por permisos (validación en cada método CREATE/UPDATE)
- RN-06: Visibilidad aislada por proyecto (filtrado en queries)

**Trazabilidad:**
- Satisface: §4.1 (Generación), §4.4 (Ciclo de vida), §6 (Reglas de negocio), §7.2 (Validación de campos)

**Dependencias:**
- BACKEND-TASK-003 (Repository), BACKEND-TASK-002 (Permisos)

**Estimación:** 3.5 horas

**Criterios de Aceptación (Técnicos):**
- ✅ Todas las transiciones de estado validadas según matriz de §4.4
- ✅ Validaciones de permisos hechas antes de cada acción
- ✅ Auditoría registrada para todo cambio de estado, severidad, eliminación
- ✅ Notificaciones enviadas para Críticos (interna + email)
- ✅ Casos críticos no pueden cerrarse sin evidencia o comentario

---

### BACKEND-TASK-005: API REST — Endpoints CRUD

**Descripción:**  
Implementar endpoints REST para crear, leer, actualizar, listar y cambiar estados de casos de prueba de seguridad.

**Especificación técnica:**
- Base path: `/api/v1/projects/{projectId}/security-test-cases`
- Endpoints:
  - `POST /` → `createDraft()` o `createManual()` con body completo
  - `GET /{id}` → `findById()` con auditoría incluida
  - `GET /` → `findByProject()` con filtros y paginación (query params)
  - `PUT /{id}` → actualizar campos de caso (solo si permisos)
  - `PATCH /{id}/state` → cambiar estado (body: `{newState, justification?}`)
  - `PATCH /{id}/severity` → cambiar severidad (body: `{newSeverity}`)
  - `DELETE /{id}` → soft-delete (solo Administrador)
  - `POST /{id}/generate-from-ai` → llamar N8N (body: `{promptType, input}`)
  - `POST /{id}/export-to-jira` → exportar a Jira
  - `POST /{id}/retry-jira-export` → reintentar exportación fallida
  - `GET /{id}/audit-trail` → historial de cambios

- Validación de entrada: schema JSON, sanitización
- Autorización: middleware de permisos por endpoint
- Respuestas: HTTP 200, 201, 400, 403, 404, 500 con mensajes consistentes
- Headers: Content-Type application/json, tracingId para debugging

**Trazabilidad:**
- Satisface: §4.1 (Generación), §4.4 (Ciclo de vida), §4.5 (Listado)

**Dependencias:**
- BACKEND-TASK-004 (Service)

**Estimación:** 3 horas

**Criterios de Aceptación (Técnicos):**
- ✅ Todos los endpoints retornan HTTP 200/201 en casos exitosos
- ✅ Validación de permisos en cada endpoint
- ✅ Respuestas con estructura consistente: `{status, data, error, timestamp}`
- ✅ Paginación funcional: query params `?limit=20&offset=0`
- ✅ Filtros aplicables: `?state=Aprobado&severidad=Crítico&categoria_owasp=Injection`

---

### BACKEND-TASK-006: Integración con N8N — Orquestación de Flujo

**Descripción:**  
Implementar cliente HTTP y orquestación para llamar el flujo N8N de generación asistida por IA. Gestionar timeout, reintentos y fallos.

**Especificación técnica:**
- Clase: `N8NSecurityCaseGeneratorClient`
- Métodos:
  - `callGenerateFromAI(promptType, input, projectId, userId)` → llama webhook N8N
  - `pollGenerationStatus(jobId)` → verifica estado de generación (3-6 minutos de espera)
  - `parseN8NResponse(response)` → extrae casos, valida schema (ver [FEAT-SEC-01_N8N_FLOW_SPECIFICATIONS.md](#))
  - `saveGeneratedCases(cases, projectId, userId)` → guarda en DB estados Generado

- Configuración:
  - URL base de N8N: desde `application.yml`
  - Timeout: 10 minutos (incluye tiempo de generación 3-6 min + margen)
  - Reintentos: 3 intentos con backoff exponencial
  - Headers: `Authorization: Bearer {TOKEN_N8N}`, `Content-Type: application/json`

- Error handling:
  - N8N no disponible → retorna HTTP 503 con mensaje
  - Timeout → retorna HTTP 408 con sugerencia de reintentar
  - Response inválido → retorna HTTP 422 con detalles del schema
  - Registra errores en log para auditoría

**Trazabilidad:**
- Satisface: §4.1 (Generación), §5 (Flujo principal)
- Reglas de negocio: RN-04 (No exponer datos sensibles — sanitización en requests)

**Dependencias:**
- BACKEND-TASK-004 (Service), BACKEND-TASK-005 (Endpoints)
- Especificación N8N completada en: [FEAT-SEC-01_N8N_FLOW_SPECIFICATIONS.md](#)

**Estimación:** 2.5 horas

**Criterios de Aceptación (Técnicos):**
- ✅ Cliente HTTP configurado y funcional
- ✅ Parsing de respuesta N8N exitoso
- ✅ Casos guardados con estado Generado
- ✅ Manejo de errores con reintentos
- ✅ Logs incluyen: timestamp, N8N job ID, resultado, casos generados

---

### BACKEND-TASK-007: Integración con Jira — Exportación y Sincronización

**Descripción:**  
Implementar exportación de casos de prueba de seguridad hacia Jira y manejo de sincronización cuando cambia estado o se elimina en SQAi (§4.6).

**Especificación técnica:**
- Clase: `JiraSecurityCaseIntegration`
- Métodos:
  - `exportToJira(caseId, userId)` → POST a Jira API, crea ticket, guarda ticket_jira_id y estado_integración_jira = "Exportado"
  - `retryFailedExports(projectId)` → busca casos "Pendiente de exportación", reintenta (max 5 intentos)
  - `onCaseClosed(caseId, userId)` → PATCH ticket Jira con comentario, opcionalmente cambia estado en Jira
  - `onCaseDeleted(caseId, userId)` → POST comentario en ticket Jira: "El caso fue retirado o desactivado en SQAi"
  - `handleExportFailure(caseId, error)` → marca caso "Pendiente de exportación", registra error, programa reintento automático cada 15 minutos
  - `buildJiraIssuePayload(case)` → transforma SecurityTestCase a Issue de Jira con custom fields

- Configuración:
  - URL Jira: desde `application.yml`
  - Autenticación: Basic Auth o OAuth2 token
  - Custom fields Jira: `OWASP Category`, `Security Severity`, `Test Steps`, etc.
  - Scheduler: reintenta automáticos cada 15 minutos (max 10 intentos)

- Trazabilidad de integración:
  - Tabla: `jira_export_audit` con: case_id, ticket_jira_id, action (EXPORT, CLOSE, DELETE, RETRY), status, error_message, timestamp, user_id

**Trazabilidad:**
- Satisface: §4.6 (Integración con Jira), §4.4 (Ciclo de vida — sincronización al cerrar/eliminar)

**Dependencias:**
- BACKEND-TASK-004 (Service), BACKEND-TASK-005 (Endpoints)

**Estimación:** 3 horas

**Criterios de Aceptación (Técnicos):**
- ✅ Exportación exitosa crea ticket en Jira y almacena ID
- ✅ Fallo en exportación marca caso "Pendiente de exportación" con badge visual
- ✅ Reintentos automáticos cada 15 minutos
- ✅ Cierre en SQAi actualiza estado en Jira + comentario
- ✅ Eliminación en SQAi añade comentario en Jira sin eliminar ticket
- ✅ Trazabilidad completa en `jira_export_audit`

---

### BACKEND-TASK-008: Servicio de Notificaciones

**Descripción:**  
Implementar notificaciones internas (en plataforma) y por email para eventos clave, especialmente para casos críticos (RN-03).

**Especificación técnica:**
- Clase: `SecurityNotificationService`
- Métodos:
  - `notifyOnCriticalCreated(case, userIds)` → envía notificación interna + email
  - `notifyOnCriticalSeverityChanged(case, oldSeverity, newSeverity, userIds)` → notificación de cambio
  - `notifyExportFailure(case, error, userIds)` → alerta sobre fallo de Jira

- Destinatarios automáticos (según permisos en proyecto):
  - QA Security: siempre
  - Líder QA: siempre
  - Administrador: configurable

- Plantillas de email:
  - `critical_case_created.html` → resumen, link directo, acción recomendada
  - `severity_changed_to_critical.html` → comparación, detalles del cambio
  - `export_failed.html` → detalles del error, botón reintentar

- Configuración:
  - SMTP desde `application.yml`
  - Remitente: `security-notifications@sqai.com`
  - Asunto personalizado con caso ID y proyecto

**Trazabilidad:**
- Satisface: RN-03 (Tratamiento prioritario — notificaciones automáticas)

**Dependencias:**
- BACKEND-TASK-004 (Service)

**Estimación:** 2 horas

**Criterios de Aceptación (Técnicos):**
- ✅ Notificaciones internas registradas en base de datos
- ✅ Emails enviados correctamente a destinatarios
- ✅ Plantillas renderizadas con datos correctos
- ✅ Logs de envío registrados para auditoría

---

### BACKEND-TASK-009: Auditoría Completa — Historial de Cambios

**Descripción:**  
Implementar sistema de auditoría que registre toda acción sobre casos (creación, modificación, cambio de estado, eliminación, exportación) con trazabilidad de usuario, timestamp, valores anteriores/posteriores.

**Especificación técnica:**
- Tabla: `security_test_cases_audit`
- Campos: id, case_id, action (CREATE, UPDATE, STATE_CHANGE, SEVERITY_CHANGE, DELETE, EXPORT_TO_JIRA, JIRA_UPDATE, REOPEN), user_id, old_values (JSON), new_values (JSON), timestamp, ip_address, details (JSON)
- Eventos auditados:
  - CREATE: caso creado (Borrador, Generado o Manual)
  - UPDATE: campo modificado (título, descripción, etc.)
  - STATE_CHANGE: transición de estado (con justificación si aplica)
  - SEVERITY_CHANGE: severidad modificada
  - DELETE: soft-delete
  - EXPORT_TO_JIRA: exportación exitosa o fallida
  - JIRA_UPDATE: actualización en Jira (cierre, comentario)
  - REOPEN: reapertura con justificación

- Consultas de auditoría:
  - `getAuditTrail(caseId)` → retorna historial completo ordenado por timestamp DESC
  - `getActivityByUser(userId, projectId, dateRange)` → resumen de acciones del usuario
  - `getExportFailures(projectId, limit=100)` → listado de exportaciones fallidas

**Trazabilidad:**
- Satisface: §4.6 (Trazabilidad de integración), §3.2 (Control de acceso — "intento de acceso no autorizado queda registrado")

**Dependencias:**
- BACKEND-TASK-001 (Modelo base)

**Estimación:** 2 horas

**Criterios de Aceptación (Técnicos):**
- ✅ Todos los eventos auditados
- ✅ Historial completo recuperable
- ✅ Cambios de valores anteriores/posteriores registrados
- ✅ Usuario e IP capturados para toda acción

---

## Tareas Frontend

### FRONTEND-TASK-001: Componente Generador de Casos — Interfaz Principal

**Descripción:**  
Crear la UI principal del Generador con dos modos en pestañas: "Generar / Crear nuevo" (Modo 1) y "Biblioteca de casos" (Modo 2) (§2.1).

**Especificación técnica:**
- Componente: `SecurityTestCaseGenerator.vue` (o `.tsx`)
- Estructura:
  ```
  <div class="security-test-generator">
    <TabsComponent>
      <Tab label="Generar / Crear nuevo">
        <GeneratorModeComponent />
      </Tab>
      <Tab label="Biblioteca de casos">
        <CasesLibraryComponent />
      </Tab>
    </TabsComponent>
  </div>
  ```
- Contexto visible: proyecto activo siempre mostrado en header
- Navegación: enlace desde menú "Diseño de casos de prueba" → "Generador de casos de prueba de seguridad básica"

**Trazabilidad:**
- Satisface: §2 (Ubicación en la plataforma), §2.1 (Estructura de navegación)

**Dependencias:**
- BACKEND-TASK-005 (APIs disponibles)

**Estimación:** 1.5 horas

**Criterios de Aceptación (Técnicos):**
- ✅ Componente renderiza correctamente
- ✅ Cambio de tab mantiene estado
- ✅ Proyecto activo visible en contexto

---

### FRONTEND-TASK-002: Componente Generador — Modo 1: Generación con IA

**Descripción:**  
Implementar interfaz de generación asistida por IA: selector de prompt, input del usuario, botón generar, spinner de carga (3-6 minutos) y presentación de casos sugeridos.

**Especificación técnica:**
- Componente: `GeneratorModeComponent.vue`
- Elementos:
  - Selector de prompt (dropdown): valores de §4.1.1 (6 opciones)
    - Seguridad Web Básica
    - Seguridad API REST
    - Autenticación y Sesiones
    - Control de Acceso
    - Validación de Inputs
    - OWASP Top 10
  - Textarea para input: acepta §4.1.2 (HU, descripción endpoint, flujo funcional, reglas de negocio, tipo autenticación, datos sensibles)
  - Botón "Generar": llamada POST a `/api/v1/projects/{projectId}/security-test-cases/generate-from-ai`
  - Spinner de carga con estimado "3-6 minutos"
  - Presentación de casos generados en tabla temporal (no guardados aún)
  - Acciones por caso: Editar, Eliminar, Guardar, Rechazar

- Flujo visual:
  1. Usuario selecciona prompt y escribe input
  2. Usuario presiona Generar
  3. Spinner visible con timeago
  4. Backend procesa con N8N (3-6 min)
  5. UI actualiza con casos generados
  6. Usuario revisa y presiona Guardar/Rechazar por cada caso

**Trazabilidad:**
- Satisface: §4.1 (Generación de casos), §5 (Flujo principal pasos 2-7)

**Dependencias:**
- FRONTEND-TASK-001 (componente padre), BACKEND-TASK-006 (N8N integration)

**Estimación:** 2.5 horas

**Criterios de Aceptación (Técnicos):**
- ✅ Dropdown de prompts cargado
- ✅ Textarea acepta input multiline
- ✅ POST a generación exitoso
- ✅ Spinner visible durante los 3-6 minutos
- ✅ Casos presentados en tabla editable
- ✅ Botones Editar/Eliminar/Guardar/Rechazar funcionales

---

### FRONTEND-TASK-003: Componente Editor de Casos — Modal de Edición

**Descripción:**  
Crear modal/drawer para editar campos de un caso individual. Validación de campos obligatorios, categoría OWASP, severidad, y mostrar restricciones según rol del usuario.

**Especificación técnica:**
- Componente: `SecurityTestCaseEditorModal.vue`
- Contenido:
  - Formulario con campos de §4.3 (obligatorios y opcionales)
  - Validación en tiempo real:
    - Campos obligatorios resaltados
    - Mensajes de error específicos (§7.2)
    - Scroll automático al primer error
  - Dropdown para categoría OWASP (5 opciones §4.2)
  - Dropdown para severidad (5 opciones §6 RN-02)
  - Botones: Guardar, Guardar como Borrador (§7.2), Cancelar
  - Mostrar/ocultar campos según permisos del usuario

- Estados:
  - Nuevo caso: campos vacíos, severidad preseleccionada en "Medio" (RN-02)
  - Edición de existente: prellenado con valores
  - Borrador: puede guardar incompleto con mínima información (título, proyecto, creador)

**Trazabilidad:**
- Satisface: §7.2 (Validación de campos obligatorios), §4.3 (Modelo de datos), RN-02 (Severidad por defecto Medio)

**Dependencias:**
- FRONTEND-TASK-002 (se abre desde generador)

**Estimación:** 2 horas

**Criterios de Aceptación (Técnicos):**
- ✅ Formulario con todos los campos
- ✅ Validación en tiempo real
- ✅ Botón Guardar deshabilitado sin campos obligatorios
- ✅ Botón "Guardar como Borrador" permite incompleto
- ✅ Severidad por defecto "Medio"
- ✅ Categoría OWASP obligatoria (bloquea guardado sin ella)

---

### FRONTEND-TASK-004: Componente Biblioteca de Casos — Modo 2: Listado

**Descripción:**  
Implementar tabla de casos con búsqueda, filtros, ordenamiento y estado vacío (§4.5, §7.1).

**Especificación técnica:**
- Componente: `CasesLibraryComponent.vue`
- Sub-pestañas (internas):
  - Aprobados
  - En revisión
  - Cerrados
  - Rechazados
  - Mis borradores

- Tabla con columnas:
  - ID (enlace a detalle)
  - Título
  - Estado (badge de color según estado)
  - Severidad (icono con color: rojo crítico, naranja alto, amarillo medio, etc.)
  - Categoría OWASP
  - Creador
  - Fecha creación
  - Última modificación
  - Acción (botones: Ver detalle, Editar, Exportar a Jira, Más opciones)

- Búsqueda libre (§4.5):
  - Barra de búsqueda que filtra por: título, descripción, ID, endpoint, etiquetas, creador

- Filtros (§4.5):
  - Proyecto
  - Módulo/Componente
  - Tipo de activo (Web, API, Móvil, Otro)
  - Categoría OWASP
  - Severidad
  - Prioridad
  - Estado
  - Creador
  - Origen (IA, Manual, Importado)
  - Rango de fechas (creación, última actualización)

- Filtros rápidos predefinidos (§4.5):
  - Mis casos
  - Casos críticos
  - Pendientes de revisión
  - Cerrados esta semana
  - Exportados a Jira

- Ordenamiento (§4.5):
  - Por defecto: fecha creación DESC (más reciente primero)
  - Opciones: fecha creación, severidad, prioridad, estado, nombre, última modificación
  - Casos críticos siempre al inicio (RN-03)

- Paginación:
  - Filas por página: 20 por defecto (configurable)
  - Selector de página

- Estado vacío (§7.1):
  - Cuando no hay casos: imagen + "Aún no existen casos de prueba de seguridad para este proyecto."
  - Botones: "Crear caso de seguridad", "Generar con IA"

**Trazabilidad:**
- Satisface: §4.5 (Gestión del listado), §7.1 (Estado vacío), §2.1 (Biblioteca de casos)
- Reglas de negocio: RN-03 (Casos críticos priorizados visualmente), RN-06 (Visibilidad aislada por proyecto)

**Dependencias:**
- FRONTEND-TASK-001 (componente padre), BACKEND-TASK-005 (APIs de listado), BACKEND-TASK-003 (Repository con filtros)

**Estimación:** 3 horas

**Criterios de Aceptación (Técnicos):**
- ✅ Tabla renderiza con datos
- ✅ Búsqueda filtra en tiempo real
- ✅ Filtros combinables
- ✅ Filtros rápidos funcionan
- ✅ Ordenamiento por múltiples campos
- ✅ Paginación funcional
- ✅ Casos críticos al inicio
- ✅ Estado vacío guiado con acciones

---

### FRONTEND-TASK-005: Componente Detalle de Caso

**Descripción:**  
Crear vista de detalle de un caso individual con información completa, historial de cambios, y acciones según rol (editar, cambiar estado, exportar a Jira).

**Especificación técnica:**
- Componente: `SecurityTestCaseDetailView.vue`
- Secciones:
  1. **Información principal** (solo lectura o editable según permisos):
     - ID, Título, Descripción
     - Estado actual (badge de color)
     - Severidad (editable solo para Administrador, Líder QA, QA Security)
     - Categoría OWASP
     - Módulo, Tipo de activo
  2. **Detalles técnicos**:
     - Precondiciones, Pasos de prueba, Resultado esperado
     - Endpoint afectado, Método HTTP
     - Parámetros entrada, Payload de prueba
     - Rol requerido
  3. **Metadata**:
     - Proyecto, Creador, Fecha creación
     - Última modificación (usuario + fecha)
     - Origen (IA/Manual/Importado)
     - Versión del caso
  4. **Integración Jira**:
     - Estado de exportación (Exportado, Pendiente, Error)
     - Link a ticket Jira (si existe)
     - Botón "Exportar a Jira" (si estado Aprobado)
     - Botón "Reintentar exportación" (si Pendiente de exportación)
  5. **Historial de auditoría** (expandible):
     - Tabla de cambios: acción, usuario, fecha, valores anteriores/posteriores

- Acciones disponibles según estado y permisos (§4.4):
  - En revisión → Aprobado (QA Security, Líder QA, Admin)
  - En revisión → Rechazado (QA Security, Líder QA, Admin)
  - Aprobado → Cerrado (QA Security, Líder QA, Admin)
  - Cerrado → En revisión (Líder QA, Admin con justificación)
  - Cambiar severidad (Admin, Líder QA, QA Security)
  - Editar (roles con permiso)
  - Eliminar (solo Admin)
  - Exportar a Jira (estados permitidos)

- URL accesible: `/projects/{projectId}/security-cases/{caseId}` — compartible

**Trazabilidad:**
- Satisface: §2.1 (Acceso a detalle mediante URL), §4.4 (Ciclo de vida — transiciones), §4.6 (Integración Jira)

**Dependencias:**
- FRONTEND-TASK-001, BACKEND-TASK-005 (GET /{id} con auditoría)

**Estimación:** 2.5 horas

**Criterios de Aceptación (Técnicos):**
- ✅ Detalle cargado correctamente desde API
- ✅ Auditoría mostrada con historial completo
- ✅ Botones de acción visibles según estado y rol
- ✅ Link a Jira funcional si existe ticket
- ✅ URL compartible y accesible

---

### FRONTEND-TASK-006: Gestión de Estados — UI de Transiciones

**Descripción:**  
Implementar UI para cambios de estado (modal con justificación, validación de transiciones permitidas, confirmación visual).

**Especificación técnica:**
- Componente: `StateTransitionModal.vue`
- Flujo:
  1. Usuario presiona botón "Cambiar estado" o selecciona nuevo estado
  2. Modal muestra transiciones permitidas desde estado actual (según matriz §4.4)
  3. Usuario selecciona estado destino
  4. Si es reapertura (Cerrado → En revisión) o rechazo: campo de justificación obligatorio
  5. Usuario confirma
  6. UI envía PATCH a `/api/v1/projects/{projectId}/security-test-cases/{id}/state`
  7. Modal cierra, caso actualizado en tabla y detalle

- Validaciones:
  - Solo mostrar transiciones permitidas
  - Justificación obligatoria para reapertura
  - Confirmación explícita antes de rechazar o cerrar

**Trazabilidad:**
- Satisface: §4.4 (Ciclo de vida — transiciones permitidas)

**Dependencias:**
- FRONTEND-TASK-005 (detalle donde se abre), BACKEND-TASK-004 (validación en service)

**Estimación:** 1.5 horas

**Criterios de Aceptación (Técnicos):**
- ✅ Modal muestra solo transiciones permitidas
- ✅ Justificación obligatoria para reapertura
- ✅ PATCH exitoso actualiza UI

---

### FRONTEND-TASK-007: Exportación a Jira — UI e Integración

**Descripción:**  
Crear interfaz para exportar casos a Jira, mostrar estado de integración, manejar fallos y permitir reintentos.

**Especificación técnica:**
- Componente: `JiraExportDialog.vue`
- Flujo:
  1. Usuario en detalle de caso presiona "Exportar a Jira"
  2. Dialog pregunta confirmación + selecciona proyecto/tipo de issue en Jira (si no está configurado)
  3. Usuario confirma
  4. UI envía POST a `/api/v1/projects/{projectId}/security-test-cases/{id}/export-to-jira`
  5. Spinner visible durante enviío
  6. Éxito: "Caso exportado. Ticket Jira: JIRA-1234" con link al ticket
  7. Fallo: "No fue posible enviar el caso a Jira. La solicitud quedó pendiente para reintento." (§4.6)

- Badge de estado en listado y detalle:
  - ✅ Exportado (verde) → link a Jira
  - ⏳ Pendiente de exportación (amarillo) → botón "Reintentar envío"
  - ❌ Error (rojo) → tooltip con detalles del error

- Botón "Reintentar envío":
  - Visible si estado = Pendiente de exportación
  - POST a `/api/v1/projects/{projectId}/security-test-cases/{id}/retry-jira-export`

**Trazabilidad:**
- Satisface: §4.6 (Integración con Jira — exportación exitosa, fallo, sincronización)

**Dependencias:**
- FRONTEND-TASK-005 (detalle), BACKEND-TASK-007 (APIs Jira)

**Estimación:** 2 horas

**Criterios de Aceptación (Técnicos):**
- ✅ Exportación exitosa crea link a Jira
- ✅ Fallo muestra badge "Pendiente de exportación"
- ✅ Reintentar envío visible y funcional
- ✅ Mensajes consistentes con especificación

---

### FRONTEND-TASK-008: Notificaciones Visuales — Casos Críticos

**Descripción:**  
Implementar notificaciones visuales de UI para casos críticos: badge en listado, ícono de alerta, priorización, y notificación toast al crear/cambiar a crítico.

**Especificación técnica:**
- UI elementos:
  - Badge rojo "Crítico" en columna de severidad
  - Icono de alerta (⚠️) junto a título en listado
  - Highlight/resaltado visual en casos críticos
  - Toast notification al crear o cambiar a Crítico (RN-03)
  - Casos críticos siempre al inicio de listado (ordenados por fecha DESC)

- Toast:
  - Título: "Caso crítico creado"
  - Mensaje: "El caso {TÍTULO} fue marcado como crítico. Se ha notificado al equipo de seguridad."
  - Acciones: "Ver caso"
  - Duración: 5 segundos

**Trazabilidad:**
- Satisface: RN-03 (Tratamiento prioritario de casos críticos — interfaz)

**Dependencias:**
- FRONTEND-TASK-004 (listado), FRONTEND-TASK-005 (detalle)

**Estimación:** 1 hora

**Criterios de Aceptación (Técnicos):**
- ✅ Badge rojo visible en casos Crítico
- ✅ Icono de alerta renderizado
- ✅ Toast aparece al crear/cambiar a Crítico
- ✅ Casos críticos ordenados al inicio

---

### FRONTEND-TASK-009: Control de Acceso — Ocultación de UI sin Permisos

**Descripción:**  
Implementar ocultación de menú, botones y funcionalidades según rol del usuario (§3.2).

**Especificación técnica:**
- Comportamiento:
  - Menú "Generador de casos de prueba de seguridad" **no visible** si usuario no tiene permiso
  - Si accede por URL directa sin permisos: mostrar página con mensaje: "No tienes permisos para acceder a este módulo."
  - Botones de acción visibles/ocultos según permisos (ej: Delete solo Admin)

- Directiva/componente de gating: `v-can="'CREATE_SECURITY_CASE'"`
  - Valida permiso antes de renderizar
  - Se comunica con backend (`v_user_security_permissions`) para verificar

- Comportamiento de error:
  - Intent de acceso no autorizado registrado en auditoría (via API)

**Trazabilidad:**
- Satisface: §3.2 (Control de acceso al módulo), RN-05 (Creación restringida por permisos)

**Dependencias:**
- FRONTEND-TASK-001 (componente principal), BACKEND-TASK-002 (permisos en DB)

**Estimación:** 1 hora

**Criterios de Aceptación (Técnicos):**
- ✅ Menú oculto sin permisos
- ✅ URL directa muestra error 403 con mensaje
- ✅ Botones condicionales según permisos
- ✅ Intento no autorizado registrado

---

## Tareas de Testing

### TEST-TASK-001: Tests Unitarios — Repository (DAL)

**Descripción:**  
Tests unitarios para la capa Repository: CRUD, queries de filtrado, búsqueda, paginación.

**Especificación técnica:**
- Framework: JUnit 5 + Mockito (si usas Spring)
- Cobertura: 90% de métodos
- Tests:
  - `testCreateSecurityTestCase()` → validar INSERT
  - `testFindById()` → validar SELECT por ID
  - `testFindByProjectWithFilters()` → validar filters + paginación
  - `testFindCriticalCases()` → casos críticos ordenados DESC
  - `testSearchFullText()` → búsqueda por título, descripción, ID, endpoint, etiquetas, creador
  - `testUpdateState()` → UPDATE de estado
  - `testSoftDelete()` → eliminación lógica (marcar como deleted)
  - `testUpdateSeverity()` → UPDATE de severidad
  - `testGetWithAuditTrail()` → retorna caso + historial

- Mocking:
  - Base de datos mockeada (H2 o TestContainers)
  - Transacciones gestionadas por framework

**Trazabilidad:**
- Satisface: BACKEND-TASK-003 (Repository)
- Criterios de Aceptación: CA-002, CA-004, CA-005, CA-006

**Dependencias:**
- BACKEND-TASK-003

**Estimación:** 2 horas

**Criterios de Aceptación (Técnicos):**
- ✅ 90% cobertura de métodos
- ✅ Todos los tests PASS
- ✅ Queries retornan datos esperados

---

### TEST-TASK-002: Tests Unitarios — Service (Lógica de Negocio)

**Descripción:**  
Tests unitarios para SecurityTestCaseService: transiciones de estado, validaciones, reglas de negocio, notificaciones.

**Especificación técnica:**
- Framework: JUnit 5 + Mockito
- Cobertura: 85% de métodos
- Tests:
  - `testCreateDraft()` → estado Borrador, campos mínimos requeridos
  - `testCreateDraftToGeneratedTransition()` → Borrador → Generado cuando obligatorios completos
  - `testValidateMandatoryFields()` → bloquea sin OWASP (RN-01), sin severidad (RN-02)
  - `testDefaultSeverityMedium()` → nueva severidad por defecto = Medio
  - `testTransitionValidation()` → solo transiciones permitidas (matriz §4.4)
  - `testCriticalCaseNotificationSent()` → notificación enviada cuando severidad = Crítico (RN-03)
  - `testCriticalCaseCannotCloseWithoutEvidence()` → cierre requiere evidencia/comentario (RN-03)
  - `testPermissionChecking()` → solo usuarios autorizados pueden ejecutar acciones (RN-05)
  - `testProjectVisibilityIsolation()` → usuario del Proyecto A no ve casos del Proyecto B (RN-06)
  - `testAuditEntryRecorded()` → todo cambio registrado en auditoría
  - `testReopenCaseRequiresJustification()` → reapertura requiere justificación
  - `testDeleteOnlyByAdmin()` → solo Admin puede eliminar

- Mocking:
  - Repository mockeado
  - NotificationService mockeado
  - PermissionService mockeado

**Trazabilidad:**
- Satisface: BACKEND-TASK-004 (Service)
- Criterios de Aceptación: CA-001, CA-002, CA-003, CA-004
- Reglas de Negocio: RN-01, RN-02, RN-03, RN-05, RN-06

**Dependencias:**
- BACKEND-TASK-004

**Estimación:** 3 horas

**Criterios de Aceptación (Técnicos):**
- ✅ 85% cobertura
- ✅ Todos los tests PASS
- ✅ Transiciones validadas según matriz
- ✅ Reglas de negocio forzadas

---

### TEST-TASK-003: Tests de Integración — APIs REST

**Descripción:**  
Tests de integración para endpoints REST: validar flujos completos de usuario, permisos, respuestas HTTP, payloads.

**Especificación técnica:**
- Framework: Spring Boot Test + MockMvc (o RestAssured)
- Cobertura: todos los endpoints
- Tests:
  - `testCreateDraftEndpoint()` → POST / → 201 Created
  - `testCreateDraftValidation()` → POST sin título → 400 Bad Request
  - `testGetCaseDetails()` → GET /{id} → 200 OK con auditoría
  - `testListCasesWithFilters()` → GET / con query params → 200 OK, casos filtrados
  - `testPaginationLimitOffset()` → GET /?limit=20&offset=0 → 200 OK con paginación
  - `testChangeStateTransition()` → PATCH /{id}/state → 200 OK, estado actualizado
  - `testInvalidStateTransition()` → PATCH /{id}/state con transición no permitida → 400 Bad Request
  - `testChangeSeverityCritical()` → PATCH /{id}/severity a Crítico → 200 OK, notificación enviada
  - `testExportToJira()` → POST /{id}/export-to-jira → 200 OK, ticket creado
  - `testJiraExportFailureHandling()` → N8N no disponible → 503 con "Pendiente de exportación"
  - `testUnauthorizedAccess()` → usuario sin permisos → 403 Forbidden
  - `testProjectIsolation()` → usuario Proyecto A accede casos Proyecto B → 403 o empty list
  - `testSoftDeleteOnlyAdmin()` → DELETE /{id} por QA Security → 403, solo Admin → 200 OK
  - `testAuditTrailEndpoint()` → GET /{id}/audit-trail → 200 OK, historial completo

- Base de datos: TestContainers o base H2 con datos de prueba

**Trazabilidad:**
- Satisface: BACKEND-TASK-005 (Endpoints)
- Criterios de Aceptación: CA-001, CA-002, CA-003, CA-004, CA-005, CA-006

**Dependencias:**
- BACKEND-TASK-005, TEST-TASK-001, TEST-TASK-002

**Estimación:** 3 horas

**Criterios de Aceptación (Técnicos):**
- ✅ Todos los endpoints respondiendo correctamente
- ✅ HTTP status codes correctos
- ✅ Payloads validados
- ✅ Permisos aplicados
- ✅ Integración con N8N y Jira mocked

---

### TEST-TASK-004: Tests de Integración — N8N Flow

**Descripción:**  
Tests de integración con flujo N8N: validar llamadas, parsing de respuestas, manejo de errores, reintentos.

**Especificación técnica:**
- Framework: JUnit 5 + MockServer (para mockear N8N)
- Tests:
  - `testSuccessfulGenerationCall()` → N8N retorna casos válidos → guardados en DB con estado Generado
  - `testN8NResponseParsing()` → respuesta JSON parseada según schema (ver FEAT-SEC-01_N8N_FLOW_SPECIFICATIONS.md)
  - `testN8NTimeoutHandling()` → timeout > 6 min → retorna HTTP 408
  - `testN8NUnavailableHandling()` → N8N offline → retorna HTTP 503, reintento configurado
  - `testInvalidN8NResponse()` → respuesta no cumple schema → retorna HTTP 422
  - `testRetryMechanismExponentialBackoff()` → fallos en reintento 1, 2, 3 con backoff exponencial
  - `testGeneratedCasesSavedWithCorrectState()` → casos guardados en estado Generado (no Borrador)

- Mock N8N:
  - Stub respuestas JSON según schema
  - Simular latencia (3-6 minutos)
  - Simular errores ocasionales

**Trazabilidad:**
- Satisface: BACKEND-TASK-006 (N8N Integration)
- Criterios de Aceptación: CA-001, CA-007 (casos generados)

**Dependencias:**
- BACKEND-TASK-006, TEST-TASK-003

**Estimación:** 2.5 horas

**Criterios de Aceptación (Técnicos):**
- ✅ Llamadas N8N exitosas y mocked
- ✅ Parsing de respuesta correcto
- ✅ Casos guardados con estado Generado
- ✅ Manejo de errores y reintentos

---

### TEST-TASK-005: Tests de Integración — Jira Integration

**Descripción:**  
Tests de integración con Jira: exportación, sincronización, fallo, sincronización de cierre/eliminación.

**Especificación técnica:**
- Framework: JUnit 5 + MockServer (para mockear Jira API)
- Tests:
  - `testSuccessfulExportToJira()` → caso exportado → ticket creado → ticket_jira_id almacenado
  - `testExportFailureMarksPending()` → Jira indisponible → estado_integración_jira = "Pendiente de exportación"
  - `testRetryFailedExports()` → reintento automático cada 15 min, max 10 intentos
  - `testManualRetryExport()` → usuario presiona "Reintentar" → reintentar inmediato
  - `testCaseClosedSyncsToJira()` → caso cerrado en SQAi → comentario en Jira + estado actualizado
  - `testCaseDeletedSyncsToJira()` → caso eliminado en SQAi → comentario en Jira (ticket NO se elimina)
  - `testJiraExportAuditTrail()` → toda exportación registrada en `jira_export_audit` con timestamp, usuario, resultado

- Mock Jira:
  - Stub API endpoints
  - Simular errores ocasionales
  - Retornar ticket IDs

**Trazabilidad:**
- Satisface: BACKEND-TASK-007 (Jira Integration), CA-005, CA-006

**Dependencias:**
- BACKEND-TASK-007, TEST-TASK-003

**Estimación:** 2.5 horas

**Criterios de Aceptación (Técnicos):**
- ✅ Exportación exitosa
- ✅ Fallo maneja reintentos
- ✅ Sincronización de cierre/eliminación funciona
- ✅ Auditoría completa

---

### TEST-TASK-006: Tests E2E — Generador con IA (UI + Backend)

**Descripción:**  
Tests end-to-end del flujo completo de generación: usuario selecciona prompt, ingresa input, espera respuesta, edita, guarda, ve en biblioteca.

**Especificación técnica:**
- Framework: Cypress o Selenium
- Escenarios:
  1. Usuario accede al módulo → ve modo "Generar / Crear nuevo" vacío
  2. Selecciona prompt "Seguridad Web Básica"
  3. Ingresa input (Historia de Usuario)
  4. Presiona "Generar"
  5. Spinner visible 3-6 minutos
  6. Casos sugeridos aparecen en tabla
  7. Usuario edita un caso: cambia severidad a "Alto"
  8. Usuario presiona "Guardar"
  9. Modal se cierra, caso desaparece de tabla
  10. Usuario cambia a pestaña "Biblioteca de casos" → ve casos en estado "Generado"
  11. Usuario abre detalle de caso → ve todos los campos, historial vacío
  12. Usuario presiona "Aprobar" → estado cambia a "Aprobado"
  13. Usuario presiona "Exportar a Jira" → ticket creado, link visible

**Trazabilidad:**
- Satisface: §5 (Flujo principal), CA-001, CA-007

**Dependencias:**
- FRONTEND-TASK-002, FRONTEND-TASK-003, FRONTEND-TASK-004, BACKEND-TASK-006

**Estimación:** 3 horas

**Criterios de Aceptación (Técnicos):**
- ✅ Flujo completo ejecutado sin errores
- ✅ Casos guardados correctamente
- ✅ Estados transicionados correctamente
- ✅ Exportación exitosa a Jira

---

### TEST-TASK-007: Tests E2E — Control de Acceso y Permisos

**Descripción:**  
Tests E2E que validan permisos: usuario sin permisos no accede, usuario QA Security crea casos, Líder QA aprueba, Admin elimina.

**Especificación técnica:**
- Framework: Cypress o Selenium
- Escenarios:
  1. Usuario sin permisos intenta acceder a módulo → menú oculto
  2. Intenta URL directa → 403 con mensaje
  3. Usuario QA Security inicia sesión → menú visible
  4. Crea caso, ve biblioteca con sus casos
  5. Usuario Líder QA inicia sesión → ve casos de múltiples QA Security del proyecto
  6. Aprueba un caso
  7. Usuario Admin inicia sesión → ve todos los casos de la organización
  8. Elimina un caso → estado "Eliminado", visible en auditoría

**Trazabilidad:**
- Satisface: §3.2 (Control de acceso), CA-003
- Reglas de Negocio: RN-05, RN-06

**Dependencias:**
- FRONTEND-TASK-009 (control de acceso), BACKEND-TASK-002

**Estimación:** 2 horas

**Criterios de Aceptación (Técnicos):**
- ✅ Usuarios sin permisos bloqueados
- ✅ Menú visible/oculto según permisos
- ✅ Acciones permitidas/denegadas según rol
- ✅ Visualización aislada por proyecto

---

### TEST-TASK-008: Tests E2E — Casos Críticos y Notificaciones

**Descripción:**  
Tests E2E que validan tratamiento de casos críticos: priorización visual, notificaciones, restricción de cierre sin evidencia.

**Especificación técnica:**
- Framework: Cypress o Selenium
- Escenarios:
  1. Usuario crea caso con severidad "Crítico"
  2. Toast de notificación aparece: "Caso crítico creado"
  3. En biblioteca, caso aparece al inicio con badge rojo
  4. Usuario intenta cerrar caso sin comentario → bloqueado
  5. Usuario añade comentario de resolución
  6. Usuario presiona "Cerrar" → exitoso
  7. Dashboard muestra indicador rojo si casos críticos > umbral

**Trazabilidad:**
- Satisface: RN-03 (Tratamiento prioritario)

**Dependencias:**
- FRONTEND-TASK-008 (notificaciones), BACKEND-TASK-004 (validación de cierre con evidencia)

**Estimación:** 1.5 horas

**Criterios de Aceptación (Técnicos):**
- ✅ Casos críticos priorizados visualmente
- ✅ Toast de notificación visible
- ✅ Cierre sin evidencia bloqueado
- ✅ Cierre con evidencia exitoso

---

### TEST-TASK-009: Tests de Carga y Performance

**Descripción:**  
Tests de carga para validar performance con alto volumen de casos y filtros.

**Especificación técnica:**
- Framework: JMeter o Gatling
- Escenarios:
  1. Listar 10,000 casos con filtro → tiempo respuesta < 2 segundos
  2. Búsqueda full-text sobre 10,000 casos → tiempo respuesta < 1 segundo
  3. 100 usuarios simultáneos listando casos → sin timeout
  4. Exportación masiva a Jira (100 casos) → reintentos no sobrecargan N8N

- Métricas:
  - Tiempo promedio respuesta
  - Percentil 95
  - Throughput (casos/segundo)
  - Tasa de error

**Trazabilidad:**
- Satisface: Validación general de performance

**Dependencias:**
- TEST-TASK-003 (APIs lista), TEST-TASK-004, TEST-TASK-005

**Estimación:** 2 horas

**Criterios de Aceptación (Técnicos):**
- ✅ Listado < 2 segundos para 10K casos
- ✅ Búsqueda < 1 segundo
- ✅ 100 usuarios concurrentes sin timeout
- ✅ Tasa de error < 1%

---

## Tareas de Documentación

### DOC-TASK-001: README Técnico — Arquitectura y Configuración

**Descripción:**  
Documentar la arquitectura técnica del feature, configuración de entorno, build, deploy y troubleshooting.

**Contenido:**
- Descripción general del feature
- Diagrama de arquitectura (componentes: Backend, Frontend, N8N, Jira)
- Stack tecnológico (frameworks, BD, bibliotecas)
- Variables de entorno (N8N URL, Jira URL, SMTP, JWT secret)
- Instrucciones de instalación y configuración
- Build y deploy (Docker, CI/CD)
- Troubleshooting común (errores, logs)
- Contribuyendo al código

**Formato:** Markdown en `README_FEAT-SEC-01_TECHNICAL.md`

**Trazabilidad:**
- Satisface: §0 (Documentación técnica)

**Dependencias:**
- Todas las tareas backend completadas

**Estimación:** 2 horas

**Criterios de Aceptación (Técnicos):**
- ✅ README claro y con instrucciones reproducibles
- ✅ Diagrama de arquitectura actualizado
- ✅ Variables de entorno documentadas

---

### DOC-TASK-002: Guía de Usuario — Manual Funcional

**Descripción:**  
Documentar cómo usar el módulo: acceso, generación con IA, búsqueda, filtros, exportación a Jira, gestión de casos críticos.

**Contenido:**
- Introducción y objetivos del módulo
- Acceso y permisos
- Generación de casos con IA (paso a paso)
- Biblioteca de casos: búsqueda, filtros, ordenamiento
- Detalle de caso: edición, cambio de estado
- Exportación a Jira
- Casos críticos: notificaciones, restricciones
- FAQ
- Capturas de pantalla o GIFs

**Formato:** Markdown con ejemplos en `README_FEAT-SEC-01_USER_GUIDE.md`

**Trazabilidad:**
- Satisface: §0 (Documentación funcional)

**Dependencias:**
- Frontend completado

**Estimación:** 2 horas

**Criterios de Aceptación (Técnicos):**
- ✅ Guía claro y fácil de seguir
- ✅ Screenshots actualizadas
- ✅ Ejemplos prácticos

---

### DOC-TASK-003: Especificación de N8N — Detalles de Implementación

**Descripción:**  
Documentar la especificación detallada para n8n: prompts maestros, inputs/outputs, JSON schemas, handling de errores.

**Contenido:**
- Prompts maestros para cada opción (Seguridad Web Básica, API REST, etc.)
- Estructura de inputs esperados
- Salida JSON esperada + schema
- Campos obligatorios y validaciones
- Error handling (timeout, respuesta inválida)
- Ejemplos completos

**Formato:** Markdown en `FEAT-SEC-01_N8N_FLOW_SPECIFICATIONS.md` (creado como documento separado)

**Trazabilidad:**
- Satisface: §4.1 (Generación), §4.1.1 (Prompts), §4.1.2 (Inputs)

**Dependencias:**
- BACKEND-TASK-006 (flujo definido)

**Estimación:** 2 horas

**Criterios de Aceptación (Técnicos):**
- ✅ Todos los prompts documentados
- ✅ Schemas JSON validos
- ✅ Ejemplos de request/response incluidos

---

### DOC-TASK-004: Diagrama de Flujo — Ciclo de Vida de Casos

**Descripción:**  
Crear diagrama visual del ciclo de vida del caso, transiciones de estado, actores y condiciones.

**Contenido:**
- Diagrama de estados (§4.4): Borrador → Generado → En revisión → Aprobado/Rechazado → Cerrado/Eliminado
- Transiciones permitidas y actores
- Condiciones especiales (ej: Crítico no cierra sin evidencia)
- Integraciones (Jira)

**Formato:** Mermaid o imagen (PNG/SVG) en documento `FEAT-SEC-01_STATE_DIAGRAM.md`

**Trazabilidad:**
- Satisface: §4.4 (Ciclo de vida)

**Dependencias:**
- Especificación finalizada

**Estimación:** 1 hora

**Criterios de Aceptación (Técnicos):**
- ✅ Diagrama claro y legible
- ✅ Todas las transiciones representadas
- ✅ Actores indicados

---

### DOC-TASK-005: Playbook de Operaciones — Monitoreo y Mantenimiento

**Descripción:**  
Documentar operaciones: monitoreo de fallos Jira, gestión de reintentos, alertas críticas, limpieza de datos.

**Contenido:**
- Métricas a monitorear (tasa de exportación exitosa, casos críticos, tiempo de generación N8N)
- Alertas: casos críticos sin asignar, fallos de Jira persistentes
- Runbooks: qué hacer si N8N falla, qué hacer si Jira está offline
- Limpieza de datos: archivado de casos cerrados antiguos
- Escalación

**Formato:** Markdown en `FEAT-SEC-01_OPERATIONS_PLAYBOOK.md`

**Trazabilidad:**
- Satisface: §0 (Documentación operacional)

**Dependencias:**
- Feature completado

**Estimación:** 1.5 horas

**Criterios de Aceptación (Técnicos):**
- ✅ Playbook completo con runbooks
- ✅ Procedimientos claros

---

## Matriz de Trazabilidad

| Tarea | Especificación | Regla de Negocio | Criterio de Aceptación | Dependencias |
|-------|---|---|---|---|
| BACKEND-TASK-001 | §4.3 | RN-01, RN-02 | — | — |
| BACKEND-TASK-002 | §3, §3.2 | RN-05, RN-06 | — | TASK-001 |
| BACKEND-TASK-003 | §4.5, §4.4 | RN-06 | — | TASK-001, TASK-002 |
| BACKEND-TASK-004 | §4.1, §4.4, §6, §7.2 | RN-01 a RN-06 | CA-001, CA-002, CA-004 | TASK-003, TASK-002 |
| BACKEND-TASK-005 | §4.1, §4.4, §4.5 | — | — | TASK-004 |
| BACKEND-TASK-006 | §4.1, §5 | RN-04 | CA-001 | TASK-004, TASK-005 |
| BACKEND-TASK-007 | §4.6, §4.4 | — | CA-005, CA-006 | TASK-004, TASK-005 |
| BACKEND-TASK-008 | RN-03 | RN-03 | — | TASK-004 |
| BACKEND-TASK-009 | §4.6, §3.2 | — | — | TASK-001 |
| FRONTEND-TASK-001 | §2, §2.1 | — | — | BACKEND-TASK-005 |
| FRONTEND-TASK-002 | §4.1, §5 | — | — | TASK-001, BACKEND-TASK-006 |
| FRONTEND-TASK-003 | §7.2, §4.3, RN-02 | RN-02 | — | TASK-002 |
| FRONTEND-TASK-004 | §4.5, §7.1, §2.1 | RN-03, RN-06 | — | TASK-001, BACKEND-TASK-005, BACKEND-TASK-003 |
| FRONTEND-TASK-005 | §2.1, §4.4, §4.6 | — | — | TASK-001, BACKEND-TASK-005 |
| FRONTEND-TASK-006 | §4.4 | — | — | TASK-005, BACKEND-TASK-004 |
| FRONTEND-TASK-007 | §4.6 | — | CA-005, CA-006 | TASK-005, BACKEND-TASK-007 |
| FRONTEND-TASK-008 | RN-03 | RN-03 | — | TASK-004, TASK-005 |
| FRONTEND-TASK-009 | §3.2 | RN-05 | CA-003 | TASK-001, BACKEND-TASK-002 |
| TEST-TASK-001 | BACKEND-TASK-003 | — | CA-002, CA-004, CA-005, CA-006 | TASK anterior completado |
| TEST-TASK-002 | BACKEND-TASK-004 | RN-01, RN-02, RN-03, RN-05, RN-06 | CA-001, CA-002, CA-003, CA-004 | TASK anterior |
| TEST-TASK-003 | BACKEND-TASK-005 | — | CA-001 a CA-006 | TASK-001, TASK-002 |
| TEST-TASK-004 | BACKEND-TASK-006 | — | CA-001 | TASK-003 |
| TEST-TASK-005 | BACKEND-TASK-007 | — | CA-005, CA-006 | TASK-003 |
| TEST-TASK-006 | §5 | — | CA-001, CA-007 | FRONTEND-TASK-002 a TASK-004 |
| TEST-TASK-007 | §3.2 | RN-05, RN-06 | CA-003 | FRONTEND-TASK-009 |
| TEST-TASK-008 | RN-03 | RN-03 | — | FRONTEND-TASK-008 |
| TEST-TASK-009 | — | — | — | TEST-TASK-003 a TASK-005 |
| DOC-TASK-001 | — | — | — | Todas backend |
| DOC-TASK-002 | — | — | — | Todas frontend |
| DOC-TASK-003 | §4.1, §4.1.1, §4.1.2 | — | — | BACKEND-TASK-006 |
| DOC-TASK-004 | §4.4 | — | — | Especificación finalizada |
| DOC-TASK-005 | — | — | — | Feature completado |

---

## Estimaciones por Capa

| Capa | Tareas | Total Estimado | Horas |
|------|--------|---|---|
| **Backend** | BACKEND-TASK-001 a 009 | 9 tareas | 25 horas |
| **Frontend** | FRONTEND-TASK-001 a 009 | 9 tareas | 17 horas |
| **Testing** | TEST-TASK-001 a 009 | 9 tareas | 22 horas |
| **Documentación** | DOC-TASK-001 a 005 | 5 tareas | 8.5 horas |
| **TOTAL** | **32 tareas** | **~72.5 horas** | **~2 semanas (8-10 días con 1 dev full-time o 2-3 devs paralelos)** |

---

## Próximos Pasos

1. **Priorizar tareas** según recursos disponibles (ej: backend → frontend → testing → docs)
2. **Asignar desarrolladores** a tareas respetando dependencias
3. **Crear tickets en Jira/Azure DevOps** con esta descomposición
4. **Estimar story points** si usa metodología ágil
5. **Ejecutar según ordem de dependencias** respetando §"Orden de Implementación Recomendado"

---

**Generado por:** GitHub Copilot  
**Fecha:** 2026-05-28  
**Versión:** 1.0
