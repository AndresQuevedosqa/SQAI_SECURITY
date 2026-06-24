# FEAT-SEC-01: Plan de Trabajo Backend

**Feature:** Generación y Gestión de Casos de Prueba de Seguridad Básicas  
**Capa:** Backend (APIs, Lógica de Negocio, Integración N8N y Jira)  
**Versión:** 1.0  
**Fecha:** 2026-05-28  
**Basado en:** spec_refinado_FEAT-SEC-01 v2  
**Responsable:** Equipo Backend

---

## 📋 Tabla de Contenidos

1. [Orden de Implementación](#orden-de-implementación)
2. [Tareas Backend](#tareas-backend)
3. [Tareas de Testing Backend](#tareas-de-testing-backend)
4. [Tareas de Documentación Técnica](#tareas-de-documentación-técnica)
5. [Matriz de Dependencias](#matriz-de-dependencias)
6. [Stack Tecnológico Recomendado](#stack-tecnológico-recomendado)

---

## Orden de Implementación

### Fases Recomendadas

```
FASE 1: Infraestructura y Persistencia (8 horas)
├─ BACKEND-TASK-001: Modelo de datos — Entidad SecurityTestCase
└─ BACKEND-TASK-002: Entidades de Control de Acceso — Roles y Permisos

FASE 2: Capa de Acceso a Datos (5.5 horas)
├─ BACKEND-TASK-003: Repository y DAL — Persistencia
└─ BACKEND-TASK-009: Auditoría Completa — Historial de Cambios

FASE 3: Lógica de Negocio (3.5 horas)
└─ BACKEND-TASK-004: Servicio de Lógica de Negocio — SecurityTestCaseService

FASE 4: APIs REST (3 horas)
└─ BACKEND-TASK-005: API REST — Endpoints CRUD

FASE 5: Integraciones Externas (5.5 horas)
├─ BACKEND-TASK-006: Integración con N8N — Orquestación de Flujo
└─ BACKEND-TASK-007: Integración con Jira — Exportación y Sincronización

FASE 6: Notificaciones (2 horas)
└─ BACKEND-TASK-008: Servicio de Notificaciones

FASE 7: Testing Completo (10.5 horas)
├─ TEST-TASK-001: Tests Unitarios — Repository (DAL)
├─ TEST-TASK-002: Tests Unitarios — Service (Lógica de Negocio)
├─ TEST-TASK-003: Tests de Integración — APIs REST
├─ TEST-TASK-004: Tests de Integración — N8N Flow
├─ TEST-TASK-005: Tests de Integración — Jira Integration
└─ TEST-TASK-009: Tests de Carga y Performance

FASE 8: Documentación Técnica (4 horas)
├─ DOC-TASK-001: README Técnico — Arquitectura y Configuración
└─ DOC-TASK-003: Especificación de N8N — Detalles de Implementación
```

**Total Backend:** ~42 horas (~5 días con 1 dev full-time o 2-3 devs en paralelo)

---

## Tareas Backend

### BACKEND-TASK-001: Modelo de datos — Entidad SecurityTestCase

**Descripción:**  
Crear el modelo de datos base para casos de prueba de seguridad con todos los campos obligatorios, opcionales y automáticos del sistema (§4.3 spec refinada).

**Especificación técnica:**
- Crear tabla `security_test_cases` en MySQL
- Campos principales:
  - ID (PK, UUID o autoincrement)
  - título (VARCHAR 150, NOT NULL)
  - descripción (TEXT, NOT NULL)
  - categoría_owasp (ENUM: Injection, XSS, Broken Access Control, Token Validation, API Security, NOT NULL)
  - severidad (ENUM: Crítico, Alto, Medio, Bajo, Informativo, DEFAULT 'Medio', NOT NULL)
  - módulo (VARCHAR 100, NOT NULL)
  - tipo_activo (ENUM: Web, API, Mobile, Other, NOT NULL)
  - precondiciones (TEXT, NOT NULL)
  - pasos_prueba (TEXT, NOT NULL)
  - resultado_esperado (TEXT, NOT NULL)
  - prioridad (INT, calculated field: función de severidad)
  - estado (ENUM: Borrador, Generado, En revisión, Aprobado, Rechazado, Cerrado, Eliminado, DEFAULT 'Borrador')
  - proyecto_id (FK, NOT NULL)
  - usuario_creador_id (FK, NOT NULL)
  - usuario_última_modificación_id (FK, nullable)
  - fecha_creación (TIMESTAMP, NOT NULL)
  - fecha_última_modificación (TIMESTAMP, NOT NULL)
  - origen (ENUM: IA, Manual, Importado, DEFAULT 'Manual')
  - versión (INT, DEFAULT 1)
  - estado_integración_jira (ENUM: No iniciado, Exportado, Pendiente de exportación, Error, nullable)
  - ticket_jira_id (VARCHAR 50, nullable)
  - Campos opcionales: endpoint, método_http, parámetros_entrada, payload_ejemplo, rol_requerido, etiquetas (JSON array), evidencia_adjunta (JSON)

- Índices:
  - `idx_proyecto_id` (para filtrado por proyecto)
  - `idx_estado` (para búsqueda de casos en estado específico)
  - `idx_severidad` (para casos críticos)
  - `idx_usuario_creador_id` (para casos por usuario)
  - `idx_categoria_owasp` (para filtrado por categoría)
  - `idx_proyecto_estado` (compuesto: búsquedas comunes)
  - `idx_proyecto_severidad_estado` (compuesto: casos críticos activos)
  - `FULLTEXT idx_busqueda` (sobre título, descripción, endpoint)

- Tabla de auditoría: `security_test_cases_audit`
  - id (PK)
  - case_id (FK)
  - acción (ENUM: CREATE, UPDATE, STATE_CHANGE, SEVERITY_CHANGE, DELETE, EXPORT_TO_JIRA, JIRA_UPDATE, REOPEN)
  - usuario_id (FK)
  - valores_anteriores (JSON)
  - valores_nuevos (JSON)
  - timestamp (TIMESTAMP)
  - ip_address (VARCHAR)
  - detalles (JSON)

- Constraint: CHECK (categoría_owasp IN ('Injection', 'XSS', 'Broken Access Control', 'Token Validation', 'API Security'))
- Constraint: CHECK (severidad IN ('Crítico', 'Alto', 'Medio', 'Bajo', 'Informativo'))

**Trazabilidad:**
- Satisface: §4.3 (Modelo de datos)
- Reglas de negocio: RN-01 (Clasificación OWASP obligatoria), RN-02 (Severidad obligatoria)

**Dependencias:**
- Ninguna (tarea inicial)

**Estimación:** 2 horas

**Criterios de Aceptación (Técnicos):**
- ✅ Tabla creada en BD con todas las columnas
- ✅ Constraints NOT NULL en campos obligatorios
- ✅ CHECK constraints para enums válidos
- ✅ Índices creados y testados para performance
- ✅ Tabla de auditoría lista para registrar cambios
- ✅ Script de migración (Liquibase o Flyway) documentado
- ✅ Modelo JPA/Hibernate mapeado correctamente

---

### BACKEND-TASK-002: Entidades de Control de Acceso — Roles y Permisos

**Descripción:**  
Crear tablas y relaciones para gestionar roles (Administrador, QA Security, Líder QA) y permisos sobre el módulo de seguridad (§3 spec refinada).

**Especificación técnica:**
- Tabla: `roles`
  - id (PK, UUID)
  - nombre (VARCHAR 50, UNIQUE: Administrador, QA_SECURITY, LIDER_QA)
  - descripción (TEXT)
  - nivel_acceso (INT: 1=Administrador, 2=Líder QA, 3=QA Security)

- Tabla: `permissions`
  - id (PK, UUID)
  - nombre (VARCHAR 50, UNIQUE)
  - descripción (TEXT)
  - módulo (VARCHAR 50: 'SECURITY_CASES')
  - Permisos: CREATE_SECURITY_CASE, EDIT_SECURITY_CASE, DELETE_SECURITY_CASE, APPROVE_SECURITY_CASE, EXPORT_TO_JIRA, REOPEN_SECURITY_CASE

- Tabla: `role_permissions` (relación many-to-many)
  - role_id (FK)
  - permission_id (FK)
  - PK: (role_id, permission_id)

- Tabla: `user_role_project` (relación many-to-many)
  - user_id (FK)
  - role_id (FK)
  - project_id (FK)
  - PK: (user_id, role_id, project_id)

- Vista SQL: `v_user_security_permissions`
  - Retorna: user_id, project_id, role_id, permission_name, permission_id
  - Se usa en queries de autorización

- Permisos por rol (matriz):
  - **Administrador**: CREATE, EDIT, DELETE, APPROVE, EXPORT_TO_JIRA, REOPEN (todos en todos los proyectos de la org)
  - **Líder QA**: CREATE, EDIT, APPROVE, EXPORT_TO_JIRA, REOPEN (en proyectos asignados)
  - **QA Security**: CREATE, EDIT, APPROVE, EXPORT_TO_JIRA (no puede reabrir, no puede eliminar)

**Trazabilidad:**
- Satisface: §3 (Usuarios y Roles), §3.2 (Control de acceso), §4.4 (Actores por transición)
- Reglas de negocio: RN-05 (Creación restringida por permisos), RN-06 (Visibilidad aislada por proyecto)

**Dependencias:**
- BACKEND-TASK-001 (tabla de casos debe existir)

**Estimación:** 2 horas

**Criterios de Aceptación (Técnicos):**
- ✅ Tablas creadas con relaciones correctas
- ✅ Vista SQL retorna permisos correctamente
- ✅ Query de ejemplo: `SELECT * FROM v_user_security_permissions WHERE user_id = ? AND project_id = ?`
- ✅ Modelo JPA mapeado (Roles, Permissions, UserRoleProject)
- ✅ No hay referencias circulares
- ✅ Índices en FKs para performance

---

### BACKEND-TASK-003: Repository y DAL — Persistencia

**Descripción:**  
Implementar capa de acceso a datos (Repository pattern) para SecurityTestCase con operaciones CRUD y queries complejas (filtrado, búsqueda, ordenamiento).

**Especificación técnica:**
- Clase: `SecurityTestCaseRepository` (extends JpaRepository<SecurityTestCase, UUID>)
- Métodos:
  - `create(securityTestCase)` → retorna ID del caso creado
  - `findById(id)` → objeto SecurityTestCase completo
  - `findByProject(projectId, filters?, sort?, page?)` → lista paginada con filtros
  - `findByState(projectId, state)` → lista de casos en estado específico
  - `findCritical(projectId)` → casos con severidad Crítico ordenados por fecha DESC
  - `updateState(id, newState, actorId)` → UPDATE estado + auditoría
  - `updateSeverity(id, newSeverity, actorId)` → UPDATE severidad + auditoría
  - `softDelete(id, actorId)` → marcar como deleted
  - `search(projectId, keyword)` → búsqueda full-text en título, descripción, ID, endpoint, etiquetas, creador
  - `getWithAuditTrail(id)` → caso + historial de auditoría ordenado DESC

- Métodos de Query customizados (con @Query):
  - `findByProjectAndFilters(projectId, filters)` → con WHERE dinámico
  - `countByProjectAndSeverity(projectId, severity)` → para dashboards
  - `findPendingJiraExports()` → casos con estado_integración_jira = 'Pendiente de exportación'

- Características:
  - Prepared statements (evitar SQL injection)
  - Transacciones en operaciones multi-tabla
  - Paginación con Spring Data (Page, Pageable)
  - Sorting por múltiples campos
  - Lazy loading cuando aplique
  - Cache para queries frecuentes (opcional)

**Trazabilidad:**
- Satisface: §4.5 (Gestión del listado), §4.4 (Ciclo de vida)
- Reglas de negocio: RN-06 (Visibilidad aislada por proyecto)

**Dependencias:**
- BACKEND-TASK-001, BACKEND-TASK-002

**Estimación:** 3 horas

**Criterios de Aceptación (Técnicos):**
- ✅ Todos los métodos del Repository implementados
- ✅ Búsqueda full-text funcional (MATCH AGAINST si MySQL)
- ✅ Filtros combinables: proyecto, módulo, OWASP, severidad, estado, creador, origen
- ✅ Ordenamiento por: fecha_creación, severidad, prioridad, estado, nombre, última_modificación
- ✅ Paginación: limit y offset funcionales
- ✅ Queries optimizadas con índices correctos
- ✅ Transacciones manejan INSERTs + auditoría atomically

---

### BACKEND-TASK-004: Servicio de Lógica de Negocio — SecurityTestCaseService

**Descripción:**  
Implementar servicio que orquesta la lógica de negocio: gestión de estados, validaciones, reglas, notificaciones y auditoría.

**Especificación técnica:**
- Clase: `SecurityTestCaseService`
- Métodos principales:
  - `createDraft(projectId, userId, minimalData)` → estado Borrador con datos mínimos (título, proyecto, creador)
  - `generateFromAI(projectId, userId, promptType, input)` → llama N8NClient, obtiene casos, guarda estado Generado
  - `createManual(projectId, userId, fullCaseData)` → validación completa, estado Generado
  - `approveDraft(draftId, userId)` → Borrador → Generado si campos obligatorios completos
  - `transitionState(caseId, targetState, userId, justification?)` → valida transición permitida (matriz §4.4), registra auditoría
  - `updateSeverity(caseId, newSeverity, userId)` → solo Admin/Líder QA/QA Security; notifica si pasa a Crítica
  - `reopenCase(caseId, userId, justification)` → solo Líder QA/Admin; valida condiciones
  - `softDeleteCase(caseId, userId)` → solo Admin; eliminación lógica con auditoría
  - `validateMandatoryFields(caseData)` → verifica: título, descripción, OWASP, severidad, módulo, tipo activo, precondiciones, pasos, resultado esperado
  - `notifyOnCriticalCase(caseId)` → envía notificación interna + email
  - `validateCanExportToJira(caseId)` → caso debe estar en estado Aprobado
  - `recordAuditEntry(caseId, action, userId, details)` → registra cambio en auditoría

- Reglas de negocio implementadas:
  - **RN-01**: Categoría OWASP obligatoria (bloquea guardado fuera de Borrador sin OWASP)
  - **RN-02**: Severidad obligatoria con valor por defecto Medio (auto-asigna Medio si no se especifica)
  - **RN-03**: Tratamiento prioritario de Críticos (notificaciones, cierre requiere evidencia)
  - **RN-04**: No exponer datos sensibles (sanitización en respuestas)
  - **RN-05**: Creación restringida por permisos (validación con PermissionService)
  - **RN-06**: Visibilidad aislada por proyecto (filtrado en queries)

- Matriz de transiciones (validada):
  ```
  Borrador → Generado (cuando obligatorios completos)
  Generado → En revisión
  En revisión → Aprobado / Rechazado
  Aprobado → Cerrado
  Rechazado → Cerrado
  Cerrado → En revisión (solo Líder QA/Admin, con justificación)
  Cerrado → Eliminado (solo Admin)
  ```

- Dependencias inyectadas:
  - SecurityTestCaseRepository
  - PermissionService (para validar permisos)
  - SecurityNotificationService
  - AuditService

**Trazabilidad:**
- Satisface: §4.1 (Generación), §4.4 (Ciclo de vida), §6 (Reglas de negocio), §7.2 (Validación de campos)

**Dependencias:**
- BACKEND-TASK-003 (Repository), BACKEND-TASK-002 (Permisos)

**Estimación:** 3.5 horas

**Criterios de Aceptación (Técnicos):**
- ✅ Todas las transiciones de estado validadas según matriz
- ✅ Validaciones de permisos hechas antes de cada acción
- ✅ Auditoría registrada para todo cambio de estado, severidad, eliminación
- ✅ Notificaciones enviadas para Críticos
- ✅ Casos críticos no pueden cerrarse sin evidencia o comentario
- ✅ Excepciones custom lanzadas para violaciones de reglas (BusinessException, PermissionDeniedException)

---

### BACKEND-TASK-005: API REST — Endpoints CRUD

**Descripción:**  
Implementar endpoints REST para crear, leer, actualizar, listar y cambiar estados de casos de prueba de seguridad.

**Especificación técnica:**
- Clase Controller: `SecurityTestCaseController`
- Base path: `/api/v1/projects/{projectId}/security-test-cases`
- Endpoints:
  ```
  POST   /                                    → create (draft o manual)
  GET    /                                    → list con filtros y paginación
  GET    /{id}                                → detalle con auditoría
  PUT    /{id}                                → actualizar campos
  PATCH  /{id}/state                          → cambiar estado
  PATCH  /{id}/severity                       → cambiar severidad
  DELETE /{id}                                → soft-delete (solo Admin)
  POST   /{id}/generate-from-ai               → llamar N8N
  POST   /{id}/export-to-jira                 → exportar a Jira
  POST   /{id}/retry-jira-export              → reintentar exportación
  GET    /{id}/audit-trail                    → historial de cambios
  ```

- Request/Response DTOs:
  - `CreateSecurityTestCaseDTO` (con campos mínimos o completos)
  - `SecurityTestCaseDTO` (con todos los campos)
  - `UpdateStateDTO` (newState, justification)
  - `UpdateSeverityDTO` (newSeverity)
  - `GenerateFromAIDTO` (promptType, input)
  - `ListResponseDTO` (casos, totalCount, page, pageSize)
  - `ErrorResponseDTO` (status, error, timestamp, details)

- Autorización (con @PreAuthorize):
  - POST / → CREATE_SECURITY_CASE
  - GET / → ver solo casos del proyecto (RN-06)
  - PUT /{id} → EDIT_SECURITY_CASE
  - PATCH /{id}/state → según estado destino (matriz §4.4)
  - DELETE /{id} → DELETE_SECURITY_CASE (solo Admin)
  - POST /{id}/export-to-jira → EXPORT_TO_JIRA

- Query params para filtrado:
  - `?estado=Aprobado&severidad=Crítico&owasp=Injection&modulo=Auth&...`
  - `?search=keyword` (full-text)
  - `?limit=20&offset=0` (paginación)
  - `?sort=fecha_creacion:DESC,severidad:ASC` (ordenamiento)

- Validación de entrada:
  - @Valid en DTOs
  - Custom validators si es necesario
  - Sanitización de inputs (prevenir XSS)

- Respuestas:
  - HTTP 200 OK (GET, PUT, PATCH exitosos)
  - HTTP 201 Created (POST exitosos)
  - HTTP 400 Bad Request (validación falla)
  - HTTP 403 Forbidden (permisos insuficientes)
  - HTTP 404 Not Found (recurso no existe)
  - HTTP 409 Conflict (transición de estado no permitida)
  - HTTP 500 Internal Server Error
  - Headers: Content-Type application/json, X-Trace-ID para debugging

- Logging:
  - Log de cada endpoint (entrada, salida, duración)
  - Log de errores con stack trace
  - Logs auditados (ver BACKEND-TASK-009)

**Trazabilidad:**
- Satisface: §4.1 (Generación), §4.4 (Ciclo de vida), §4.5 (Listado)

**Dependencias:**
- BACKEND-TASK-004 (Service)

**Estimación:** 3 horas

**Criterios de Aceptación (Técnicos):**
- ✅ Todos los endpoints retornan HTTP 200/201 en casos exitosos
- ✅ Validación de permisos en cada endpoint
- ✅ Respuestas con estructura consistente
- ✅ Paginación funcional: ?limit=20&offset=0
- ✅ Filtros combinables y aplicados
- ✅ Manejo de errores con mensajes claros
- ✅ Documentación Swagger/OpenAPI generada

---

### BACKEND-TASK-006: Integración con N8N — Orquestación de Flujo

**Descripción:**  
Implementar cliente HTTP y orquestación para llamar el flujo N8N de generación asistida por IA. Gestionar timeout, reintentos y fallos.

**Especificación técnica:**
- Clase: `N8NSecurityCaseGeneratorClient`
- Métodos:
  - `callGenerateFromAI(promptType, input, projectId, userId, language)` → llama webhook N8N con retry logic
  - `parseN8NResponse(response)` → valida schema, extrae casos (ver FEAT-SEC-01_N8N_FLOW_SPECIFICATIONS.md)
  - `saveGeneratedCases(cases, projectId, userId)` → guarda en DB estados Generado

- Configuración (desde application.yml):
  ```yaml
  n8n:
    url: https://n8n.example.com
    webhook-security-generation: /webhook/security-cases-generate
    api-key: ${N8N_API_KEY}
    timeout: PT10M  # 10 minutos
    retry:
      max-attempts: 3
      backoff-multiplier: 2
      initial-delay: 1s
  ```

- Cliente HTTP: RestTemplate o WebClient (Spring)
- Headers: 
  - Authorization: Bearer {TOKEN_N8N}
  - Content-Type: application/json
  - X-Project-ID: {projectId}
  - X-User-ID: {userId}
  - X-Trace-ID: {traceId}

- Request body (envío a N8N):
  ```json
  {
    "promptType": "Seguridad Web Básica",
    "inputType": "HISTORIA_DE_USUARIO",
    "inputContent": "...",
    "projectId": "uuid",
    "projectName": "...",
    "organizationName": "...",
    "userId": "uuid",
    "language": "es",
    "additionalContext": "..."
  }
  ```

- Error handling:
  - Timeout (> 10 min) → HttpTimeoutException → HTTP 408 "Request Timeout"
  - N8N unavailable → HttpServerErrorException → HTTP 503 "Service Unavailable"
  - Response schema inválido → JsonProcessingException → HTTP 422 "Unprocessable Entity"
  - Network error → retenta con backoff exponencial

- Reintentos:
  - Estrategia: exponential backoff (1s, 2s, 4s)
  - Max 3 intentos
  - Fallback: exception si todos fallan

- Logging:
  - Timestamp inicio/fin
  - Request body (sin datos sensibles)
  - Response status, tiempo procesamiento
  - Errores con detalles completos

- Validación del schema N8N:
  - Implementar schema validator con JSON schema library
  - Validar: success, status, promptType, inputType, caseCount (3-7), cases array
  - Validar cada case: campos obligatorios, enums válidos, límites de caracteres

**Trazabilidad:**
- Satisface: §4.1 (Generación), §5 (Flujo principal)
- Reglas de negocio: RN-04 (No exponer datos sensibles — sanitización en requests)

**Dependencias:**
- BACKEND-TASK-004 (Service), BACKEND-TASK-005 (Endpoints)
- Ver: FEAT-SEC-01_N8N_FLOW_SPECIFICATIONS.md

**Estimación:** 2.5 horas

**Criterios de Aceptación (Técnicos):**
- ✅ Cliente HTTP configurado y funcional
- ✅ Parsing de respuesta N8N exitoso
- ✅ Validación contra JSON schema
- ✅ Casos guardados con estado Generado
- ✅ Manejo de errores con reintentos
- ✅ Logs completos (timestamp, job ID, resultado, casos)
- ✅ Timeout configurado a 10+ minutos

---

### BACKEND-TASK-007: Integración con Jira — Exportación y Sincronización

**Descripción:**  
Implementar exportación de casos de prueba de seguridad hacia Jira y manejo de sincronización cuando cambia estado o se elimina en SQAi (§4.6 spec refinada).

**Especificación técnica:**
- Clase: `JiraSecurityCaseIntegration`
- Métodos:
  - `exportToJira(caseId, userId)` → POST a Jira API, crea ticket, guarda ticket_jira_id
  - `retryFailedExports(projectId)` → busca casos "Pendiente de exportación", reintenta (max 10 intentos)
  - `onCaseClosed(caseId, userId)` → POST comentario en Jira, opcionalmente cambia estado
  - `onCaseDeleted(caseId, userId)` → POST comentario "El caso fue retirado de SQAi"
  - `handleExportFailure(caseId, error)` → marca "Pendiente de exportación", registra error, programa reintento
  - `buildJiraIssuePayload(case)` → transforma SecurityTestCase a Issue Jira con custom fields

- Configuración (desde application.yml):
  ```yaml
  jira:
    url: https://jira.example.com
    username: ${JIRA_USER}
    api-token: ${JIRA_API_TOKEN}
    security-project-key: "SEC"  # Proyecto de Jira donde se crean casos
    issue-type-id: "10001"        # ID del tipo de issue
    custom-fields:
      owasp-category: "customfield_10001"
      security-severity: "customfield_10002"
      test-steps: "customfield_10003"
    retry:
      interval: 15m
      max-attempts: 10
  ```

- Cliente Jira: usar Jira REST API client (ej: jira-client library)
- Autenticación: Basic Auth o API Token

- Payload a Jira:
  ```json
  {
    "fields": {
      "project": {"key": "SEC"},
      "issuetype": {"id": "10001"},
      "summary": "Caso de seguridad: {title}",
      "description": "{description}",
      "customfield_10001": "Injection",  // OWASP Category
      "customfield_10002": "Crítico",     // Severity
      "customfield_10003": "{testSteps}",
      "labels": ["security", "sqai", "{origin}"]
    }
  }
  ```

- Trazabilidad de integración:
  - Tabla: `jira_export_audit`
    - case_id, ticket_jira_id, action (EXPORT, CLOSE, DELETE, RETRY)
    - status (SUCCESS, FAILURE), error_message
    - timestamp, user_id

- Sincronización de cierre/eliminación:
  - Caso cerrado en SQAi → comenta en Jira: "Caso cerrado en SQAi el {fecha}"
  - Caso eliminado en SQAi → comenta en Jira: "Caso retirado/desactivado en SQAi"
  - Nunca elimina el ticket en Jira (solo lo marca como referencia)

- Scheduler (background job):
  - `@Scheduled(fixedDelay = 15 * 60 * 1000)` → ejecuta reintentos cada 15 min
  - Busca casos con estado_integración_jira = 'Pendiente de exportación'
  - Intenta hasta max_attempts, luego marca como error

**Trazabilidad:**
- Satisface: §4.6 (Integración con Jira), §4.4 (Ciclo de vida — sincronización)

**Dependencias:**
- BACKEND-TASK-004 (Service), BACKEND-TASK-005 (Endpoints)

**Estimación:** 3 horas

**Criterios de Aceptación (Técnicos):**
- ✅ Exportación exitosa crea ticket en Jira
- ✅ Ticket ID almacenado en BD
- ✅ Fallo marca caso "Pendiente de exportación"
- ✅ Reintentos automáticos cada 15 minutos
- ✅ Cierre en SQAi actualiza Jira + comentario
- ✅ Eliminación en SQAi comenta en Jira (no elimina ticket)
- ✅ Auditoría completa en jira_export_audit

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
  - QA Security del proyecto: siempre
  - Líder QA del proyecto: siempre
  - Administrador: configurable (via application.yml)

- Configuración SMTP (desde application.yml):
  ```yaml
  spring:
    mail:
      host: smtp.example.com
      port: 587
      username: ${MAIL_USERNAME}
      password: ${MAIL_PASSWORD}
      properties:
        mail.smtp.auth: true
        mail.smtp.starttls.enable: true
        mail.smtp.starttls.required: true
  
  app:
    notifications:
      from-address: security-notifications@sqai.com
      from-name: SQAi Security
      notify-admin-on-critical: true
  ```

- Plantillas de email (HTML):
  - `critical_case_created.html` → resumen, link directo, acción recomendada
  - `severity_changed_to_critical.html` → comparación, detalles del cambio
  - `export_failed.html` → detalles del error, botón reintentar

- Notificación interna (en BD):
  - Tabla: `notifications`
    - id, user_id, type (CRITICAL_CREATED, EXPORT_FAILED, etc.)
    - related_case_id, message, read, created_at
  - Consultable desde UI (bell icon con contador)

- Envío asincrónico (async):
  - `@Async` en métodos de envío
  - ThreadPool configurado: corePoolSize=2, maxPoolSize=5

- Retry logic para emails fallidos:
  - Max 3 reintentos con backoff exponencial
  - Fallback: log del error, notificación en plataforma de que email no se envió

**Trazabilidad:**
- Satisface: RN-03 (Tratamiento prioritario — notificaciones automáticas)

**Dependencias:**
- BACKEND-TASK-004 (Service)

**Estimación:** 2 horas

**Criterios de Aceptación (Técnicos):**
- ✅ Notificaciones internas registradas en BD
- ✅ Emails enviados correctamente a destinatarios
- ✅ Plantillas renderizadas con datos correctos
- ✅ Envío asincrónico (no bloquea API)
- ✅ Logs de envío registrados para auditoría
- ✅ Retry de emails fallidos funcional

---

### BACKEND-TASK-009: Auditoría Completa — Historial de Cambios

**Descripción:**  
Implementar sistema de auditoría que registre toda acción sobre casos (creación, modificación, cambio de estado, eliminación, exportación) con trazabilidad de usuario, timestamp, valores anteriores/posteriores.

**Especificación técnica:**
- Tabla: `security_test_cases_audit` (ver BACKEND-TASK-001)
- Eventos auditados:
  - CREATE: caso creado (Borrador, Generado o Manual)
  - UPDATE: campo modificado (título, descripción, etc.)
  - STATE_CHANGE: transición de estado (con justificación si aplica)
  - SEVERITY_CHANGE: severidad modificada
  - DELETE: soft-delete
  - EXPORT_TO_JIRA: exportación exitosa o fallida
  - JIRA_UPDATE: actualización en Jira (cierre, comentario)
  - REOPEN: reapertura con justificación

- Clase: `AuditService`
- Métodos:
  - `recordAudit(caseId, action, userId, oldValues, newValues, details)` → inserta en tabla audit
  - `getAuditTrail(caseId)` → retorna historial completo ordenado por timestamp DESC
  - `getActivityByUser(userId, projectId, dateRange)` → resumen de acciones del usuario
  - `getExportFailures(projectId, limit=100)` → listado de exportaciones fallidas
  - `getUnauthorizedAccessAttempts(projectId, dateRange)` → intentos fallidos de acceso

- Interceptor/AOP (aspect-oriented programming):
  - Usar `@Aspect` + `@Around` para capturar cambios automáticamente
  - Registra valores antes/después de cualquier update
  - Se aplica en métodos del Service que modifican datos

- Consultas comunes:
  ```sql
  SELECT * FROM security_test_cases_audit 
  WHERE case_id = ? 
  ORDER BY timestamp DESC
  LIMIT 100
  
  SELECT action, COUNT(*) FROM security_test_cases_audit
  WHERE user_id = ? AND DATE(timestamp) = CURDATE()
  GROUP BY action
  ```

**Trazabilidad:**
- Satisface: §4.6 (Trazabilidad de integración), §3.2 (Control de acceso — "intento no autorizado queda registrado")

**Dependencias:**
- BACKEND-TASK-001 (tabla de casos)

**Estimación:** 2 horas

**Criterios de Aceptación (Técnicos):**
- ✅ Todos los eventos auditados
- ✅ Historial completo recuperable y ordenado
- ✅ Cambios de valores anteriores/posteriores registrados
- ✅ Usuario e IP capturados para toda acción
- ✅ AOP/Aspect captura cambios automáticamente
- ✅ Queries de auditoría optimizadas

---

## Tareas de Testing Backend

### TEST-TASK-001: Tests Unitarios — Repository (DAL)

**Descripción:**  
Tests unitarios para la capa Repository: CRUD, queries de filtrado, búsqueda, paginación.

**Especificación técnica:**
- Framework: JUnit 5 + Mockito + Spring Boot Test
- Base de datos: H2 (in-memory) para tests
- Cobertura objetivo: 90% de métodos
- Tests:
  - `testCreateSecurityTestCase()` → validar INSERT
  - `testFindById()` → validar SELECT por ID, retorna objeto completo
  - `testFindByProjectWithFilters()` → filtros + paginación aplicados correctamente
  - `testFindCriticalCases()` → solo críticos, ordenados DESC por fecha
  - `testSearchFullText()` → búsqueda por título, descripción, ID, endpoint, etiquetas, creador
  - `testUpdateState()` → UPDATE estado, valores cambian
  - `testSoftDelete()` → eliminación lógica (marcar como deleted)
  - `testUpdateSeverity()` → UPDATE severidad
  - `testGetWithAuditTrail()` → retorna caso + historial en orden DESC
  - `testPaginationLimitOffset()` → limit y offset aplicados
  - `testOrderingMultipleFields()` → sort por severidad, fecha, estado

- Setup (antes de cada test):
  - `@DataJpaTest` para cargar solo JPA context
  - Datos de prueba precargados (fixtures)
  - Transacciones rolled back después de cada test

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
- ✅ Paginación y sorting correctos
- ✅ Fixtures y datos de prueba bien estructurados

---

### TEST-TASK-002: Tests Unitarios — Service (Lógica de Negocio)

**Descripción:**  
Tests unitarios para SecurityTestCaseService: transiciones de estado, validaciones, reglas de negocio, notificaciones.

**Especificación técnica:**
- Framework: JUnit 5 + Mockito
- Mocking: Repository, PermissionService, NotificationService
- Cobertura objetivo: 85% de métodos
- Tests clave:
  - `testCreateDraft()` → estado Borrador, campos mínimos
  - `testCreateDraftToGeneratedTransition()` → Borrador → Generado cuando obligatorios completos
  - `testValidateMandatoryFields()` → bloquea sin OWASP (RN-01), sin severidad (RN-02)
  - `testDefaultSeverityMedium()` → severidad por defecto = Medio
  - `testTransitionValidationMatrix()` → solo transiciones permitidas (12 tests: una por transición)
  - `testCriticalCaseNotificationSent()` → notificación enviada cuando severidad = Crítico
  - `testCriticalCaseCannotCloseWithoutEvidence()` → cierre requiere evidencia
  - `testPermissionCheckingForDelete()` → solo Admin puede eliminar
  - `testPermissionCheckingForReopen()` → solo Líder QA/Admin pueden reabrir
  - `testProjectVisibilityIsolation()` → usuario Proyecto A no ve casos Proyecto B
  - `testAuditEntryRecorded()` → todo cambio registrado en auditoría
  - `testReopenCaseRequiresJustification()` → reapertura requiere campo justificación
  - `testThrowExceptionOnInvalidTransition()` → lanza BusinessException si transición no permitida

- Setup:
  - `@ExtendWith(MockitoExtension.class)`
  - Mock Repository, PermissionService, NotificationService
  - ArgumentCaptor para verificar llamadas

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
- ✅ Excepciones lanzadas correctamente
- ✅ Mocks verificados con Mockito

---

### TEST-TASK-003: Tests de Integración — APIs REST

**Descripción:**  
Tests de integración para endpoints REST: validar flujos completos de usuario, permisos, respuestas HTTP, payloads.

**Especificación técnica:**
- Framework: Spring Boot Test + MockMvc (o RestAssured)
- Base de datos: TestContainers (MySQL 8 en container)
- Setup:
  - `@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)`
  - `@TestContainers` con MySQL container
  - Datos de prueba con fixtures o SQL scripts

- Tests clave:
  - `testCreateDraftEndpoint()` → POST / con datos mínimos → 201 Created
  - `testCreateDraftValidation()` → POST sin título → 400 Bad Request
  - `testGetCaseDetails()` → GET /{id} → 200 OK con auditoría incluida
  - `testListCasesWithFilters()` → GET / con query params → 200 OK, filtros aplicados
  - `testPaginationLimitOffset()` → GET /?limit=20&offset=0 → 200 OK con paginación
  - `testChangeStateTransition()` → PATCH /{id}/state → 200 OK, estado actualizado
  - `testInvalidStateTransition()` → PATCH /{id}/state inválida → 409 Conflict
  - `testChangeSeverityCritical()` → PATCH /{id}/severity a Crítico → 200 OK + notificación enviada
  - `testExportToJiraEndpoint()` → POST /{id}/export-to-jira → 200 OK, ticket creado
  - `testJiraExportFailureHandling()` → Jira indisponible → 503 con "Pendiente de exportación"
  - `testUnauthorizedAccess()` → usuario sin permisos → 403 Forbidden
  - `testProjectIsolation()` → usuario Proyecto A accede casos Proyecto B → 403 o empty list
  - `testSoftDeleteOnlyAdmin()` → DELETE /{id} por QA → 403, por Admin → 200 OK
  - `testAuditTrailEndpoint()` → GET /{id}/audit-trail → 200 OK, historial completo

- Assertions:
  - Status HTTP correcto
  - Content-Type application/json
  - Response body conforme schema
  - Headers presentes
  - Timing aceptable (< 500ms típicamente)

**Trazabilidad:**
- Satisface: BACKEND-TASK-005 (Endpoints)
- Criterios de Aceptación: CA-001 a CA-006

**Dependencias:**
- BACKEND-TASK-005, TEST-TASK-001, TEST-TASK-002

**Estimación:** 3 horas

**Criterios de Aceptación (Técnicos):**
- ✅ Todos los endpoints respondiendo correctamente
- ✅ HTTP status codes correctos
- ✅ Payloads validados
- ✅ Permisos aplicados
- ✅ Filtros funcionales
- ✅ Integraciones con N8N y Jira mocked
- ✅ Documentación Swagger verificada

---

### TEST-TASK-004: Tests de Integración — N8N Flow

**Descripción:**  
Tests de integración con flujo N8N: validar llamadas, parsing de respuestas, manejo de errores, reintentos.

**Especificación técnica:**
- Framework: JUnit 5 + WireMock (para mockear N8N)
- Setup:
  - WireMock server iniciado en puerto configurable
  - Stubs configurados para respuestas JSON según FEAT-SEC-01_N8N_FLOW_SPECIFICATIONS.md

- Tests clave:
  - `testSuccessfulGenerationCall()` → N8N retorna casos válidos → guardados con estado Generado
  - `testN8NResponseParsing()` → respuesta parseada correctamente, schema válido
  - `testN8NTimeoutHandling()` → timeout > 10 min → retorna HTTP 408
  - `testN8NUnavailableHandling()` → N8N offline → HTTP 503, reintento configurado
  - `testInvalidN8NResponse()` → respuesta no cumple schema → HTTP 422
  - `testRetryMechanismExponentialBackoff()` → 1er fallo → reintenta con 1s, 2s, 4s
  - `testGeneratedCasesSavedCorrectly()` → casos guardados con estado Generado, origen IA
  - `testCaseCountValidation()` → casos entre 3-7, error si menos/más
  - `testOWASPCategoryValidation()` → categoría dentro de enum válido

- WireMock stubs:
  - Success: retorna JSON completo con 5 casos
  - Timeout: delay > 10 min
  - Unavailable: retorna 503
  - Invalid: retorna JSON con schema inválido (ej: falta campo obligatorio)

**Trazabilidad:**
- Satisface: BACKEND-TASK-006 (N8N Integration)
- Criterios de Aceptación: CA-001, CA-007

**Dependencias:**
- BACKEND-TASK-006, TEST-TASK-003

**Estimación:** 2.5 horas

**Criterios de Aceptación (Técnicos):**
- ✅ Llamadas N8N exitosas y mocked
- ✅ Parsing de respuesta correcto
- ✅ Validación de schema funciona
- ✅ Casos guardados con estado Generado
- ✅ Manejo de errores y reintentos correcto
- ✅ Timeout y unavailability manejados

---

### TEST-TASK-005: Tests de Integración — Jira Integration

**Descripción:**  
Tests de integración con Jira: exportación, sincronización, fallo, sincronización de cierre/eliminación.

**Especificación técnica:**
- Framework: JUnit 5 + WireMock (para mockear Jira API)
- Setup: WireMock stubs para Jira endpoints

- Tests clave:
  - `testSuccessfulExportToJira()` → caso exportado → ticket creado → ID almacenado
  - `testExportFailureMarksPending()` → Jira indisponible → estado "Pendiente de exportación"
  - `testRetryFailedExports()` → reintento automático cada 15 min, max 10 intentos
  - `testManualRetryExport()` → usuario presiona "Reintentar" → reintentar inmediato
  - `testCaseClosedSyncsToJira()` → caso cerrado en SQAi → comentario en Jira
  - `testCaseDeletedSyncsToJira()` → caso eliminado en SQAi → comentario en Jira (ticket NO se elimina)
  - `testJiraExportAuditTrail()` → exportación registrada en jira_export_audit
  - `testCustomFieldsMappingCorrect()` → custom fields mapeados correctamente en Jira
  - `testJiraAuthenticationHeaders()` → headers de auth incluidos en requests

- WireMock stubs:
  - POST /issue: retorna ticket ID
  - PATCH /issue/{key}: retorna success
  - Fallo simulado: 503 Service Unavailable

**Trazabilidad:**
- Satisface: BACKEND-TASK-007 (Jira Integration)
- Criterios de Aceptación: CA-005, CA-006

**Dependencias:**
- BACKEND-TASK-007, TEST-TASK-003

**Estimación:** 2.5 horas

**Criterios de Aceptación (Técnicos):**
- ✅ Exportación exitosa
- ✅ Fallo maneja reintentos
- ✅ Sincronización de cierre/eliminación funciona
- ✅ Auditoría completa
- ✅ Custom fields mapeados correctamente

---

### TEST-TASK-009: Tests de Carga y Performance

**Descripción:**  
Tests de carga para validar performance con alto volumen de casos y filtros.

**Especificación técnica:**
- Framework: JMeter o Gatling
- Escenarios:
  1. **Listar 10,000 casos**: GET / con filtros → respuesta < 2 segundos
  2. **Búsqueda full-text**: GET /?search=keyword en 10,000 casos → < 1 segundo
  3. **Usuarios concurrentes**: 100 usuarios simultáneos listando casos → sin timeout
  4. **Exportación masiva**: 100 casos a Jira en paralelo → sin sobrecargar N8N

- Métricas a medir:
  - Tiempo promedio de respuesta
  - Percentil 95 y 99
  - Throughput (casos/segundo)
  - Tasa de error
  - Uso de CPU y memoria

- Configuración:
  - 100 usuarios ramp-up en 10 segundos
  - Duración: 5 minutos
  - Think time: 0 (load test)

- Thresholds de éxito:
  - Listado: avg < 2s, P95 < 3s, error rate < 1%
  - Búsqueda: avg < 1s, P95 < 2s, error rate < 1%
  - Usuarios concurrentes: P95 < 5s, error rate < 2%

**Trazabilidad:**
- Satisface: Validación general de performance

**Dependencias:**
- TEST-TASK-003, TEST-TASK-004, TEST-TASK-005

**Estimación:** 2 horas

**Criterios de Aceptación (Técnicos):**
- ✅ Listado < 2 segundos para 10K casos
- ✅ Búsqueda < 1 segundo
- ✅ 100 usuarios concurrentes sin timeout
- ✅ Tasa de error < 1%
- ✅ Resultados documentados con gráficos

---

## Tareas de Documentación Técnica

### DOC-TASK-001: README Técnico — Arquitectura y Configuración

**Descripción:**  
Documentar la arquitectura técnica del feature, configuración de entorno, build, deploy y troubleshooting.

**Contenido:**
1. **Descripción General del Feature**
   - Objetivo, alcance, beneficios
   - Usuarios y roles

2. **Diagrama de Arquitectura**
   - Componentes: Backend (APIs, Service, Repository), N8N, Jira, BD
   - Flujos: Generación con IA, Exportación a Jira
   - Integraciones

3. **Stack Tecnológico**
   - Backend: Java 17+, Spring Boot 3.x, Spring Data JPA
   - BD: MySQL 8+
   - Testing: JUnit 5, Mockito, TestContainers
   - Integración: RestTemplate, WireMock
   - Auditoría: AspectJ/AOP

4. **Estructura de Directorios**
   ```
   src/main/java/com/sqai/security/
   ├── controller/
   │   └── SecurityTestCaseController.java
   ├── service/
   │   ├── SecurityTestCaseService.java
   │   ├── SecurityNotificationService.java
   │   ├── JiraSecurityCaseIntegration.java
   │   └── AuditService.java
   ├── repository/
   │   └── SecurityTestCaseRepository.java
   ├── entity/
   │   ├── SecurityTestCase.java
   │   └── SecurityTestCaseAudit.java
   ├── dto/
   │   ├── CreateSecurityTestCaseDTO.java
   │   ├── SecurityTestCaseDTO.java
   │   └── ...
   ├── client/
   │   ├── N8NSecurityCaseGeneratorClient.java
   │   └── JiraApiClient.java
   └── exception/
       └── SecurityCaseException.java
   ```

5. **Variables de Entorno**
   - N8N_URL, N8N_API_KEY, N8N_TIMEOUT
   - JIRA_URL, JIRA_USER, JIRA_API_TOKEN
   - SMTP_HOST, SMTP_PORT, SMTP_USER, SMTP_PASSWORD
   - DB_URL, DB_USER, DB_PASSWORD
   - JWT_SECRET, SECURITY_ENCRYPTION_KEY

6. **Configuración application.yml**
   ```yaml
   n8n:
     url: ${N8N_URL}
     webhook-path: /webhook/security-generation
     api-key: ${N8N_API_KEY}
     timeout: 10m
   
   jira:
     url: ${JIRA_URL}
     username: ${JIRA_USER}
     api-token: ${JIRA_API_TOKEN}
   
   app:
     security:
       audit-enabled: true
       notification-async: true
   ```

7. **Build y Deploy**
   - Requisitos: Maven 3.8+, JDK 17+
   - Build: `mvn clean package`
   - Test: `mvn test`
   - Docker: `docker build -t sqai-backend:latest .`
   - Kubernetes: YAML manifests para deployment

8. **Troubleshooting Común**
   - "N8N connection timeout" → verificar N8N_URL y firewall
   - "Jira API 403 Forbidden" → verificar credenciales JIRA_API_TOKEN
   - "Casos no se guardan" → verificar DB connection
   - "Emails no se envían" → verificar SMTP config

**Formato:** Markdown en `README_FEAT-SEC-01_TECHNICAL.md`

**Dependencias:**
- Todas las tareas backend completadas

**Estimación:** 2 horas

**Criterios de Aceptación (Técnicos):**
- ✅ README claro y completo
- ✅ Instrucciones reproducibles
- ✅ Diagrama de arquitectura actualizado
- ✅ Variables de entorno documentadas
- ✅ Ejemplos de configuración funcionales

---

### DOC-TASK-003: Especificación de N8N — Detalles de Implementación

**Ver documento separado: FEAT-SEC-01_N8N_FLOW_SPECIFICATIONS.md**

(Este documento ya fue generado anteriormente y contiene toda la especificación detallada)

**Formato:** Markdown en `FEAT-SEC-01_N8N_FLOW_SPECIFICATIONS.md`

**Estimación:** 0 horas (ya completado)

---

## Matriz de Dependencias

| Tarea | Fase | Dependencias | Duración | Notas |
|-------|------|---|---|---|
| BACKEND-TASK-001 | 1 | Ninguna | 2h | Inicial, sin dependencias |
| BACKEND-TASK-002 | 1 | TASK-001 | 2h | Roles y permisos |
| BACKEND-TASK-003 | 2 | TASK-001, TASK-002 | 3h | Repository pattern |
| BACKEND-TASK-009 | 2 | TASK-001 | 2h | Auditoría, puede paralizar con TASK-003 |
| BACKEND-TASK-004 | 3 | TASK-003, TASK-002 | 3.5h | Orquestación de lógica |
| BACKEND-TASK-005 | 4 | TASK-004 | 3h | Endpoints REST |
| BACKEND-TASK-006 | 5 | TASK-004, TASK-005 | 2.5h | N8N integration |
| BACKEND-TASK-007 | 5 | TASK-004, TASK-005 | 3h | Jira integration, paralizable con TASK-006 |
| BACKEND-TASK-008 | 6 | TASK-004 | 2h | Notificaciones |
| TEST-TASK-001 | 7 | TASK-003 | 2h | Tests Repository |
| TEST-TASK-002 | 7 | TASK-004 | 3h | Tests Service |
| TEST-TASK-003 | 7 | TASK-005, TEST-TASK-001, TEST-TASK-002 | 3h | Tests APIs |
| TEST-TASK-004 | 7 | TASK-006, TEST-TASK-003 | 2.5h | Tests N8N |
| TEST-TASK-005 | 7 | TASK-007, TEST-TASK-003 | 2.5h | Tests Jira |
| TEST-TASK-009 | 7 | TEST-TASK-003+ | 2h | Performance tests |
| DOC-TASK-001 | 8 | Todas backend | 2h | README técnico |

---

## Stack Tecnológico Recomendado

### Backend Framework
- **Spring Boot 3.x** (última versión estable)
- **Spring Data JPA** para persistencia
- **Spring Security** para autenticación/autorización
- **Spring AOP** para auditoría
- **Spring Async** para notificaciones

### Base de Datos
- **MySQL 8.0+** (producción)
- **H2** (tests unitarios)
- **Liquibase** o **Flyway** (migraciones)

### Testing
- **JUnit 5** (framework de testing)
- **Mockito** (mocking)
- **TestContainers** (BD en container para tests)
- **WireMock** (mockear APIs externas)
- **Spring Boot Test** (integration testing)
- **JMeter** o **Gatling** (load testing)

### HTTP Clients
- **RestTemplate** (Spring)
- **WebClient** (async alternative)

### Logging & Monitoring
- **Logback** (logging)
- **SLF4J** (facade)
- **Micrometer** (métricas)

### Herramientas
- **Maven** 3.8+ (build)
- **Docker** (containerización)
- **Kubernetes** (orquestación)

---

**Documento generado por:** GitHub Copilot  
**Fecha:** 2026-05-28  
**Versión:** 1.0  
**Duración Total Backend:** ~42 horas (~5 días full-time)
