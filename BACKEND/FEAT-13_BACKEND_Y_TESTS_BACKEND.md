# FEAT-13 — Tareas Backend y Pruebas Backend Asociadas

**Documento derivado de:** FEAT-13_ATOMIC_TASKS_BREAKDOWN.md
**Fecha de generación:** 17 Abril 2026

> Alcance: incluye BK-01 a BK-15 y TST-01 a TST-04. Se excluye TST-05 por ser E2E con foco frontend.

## Alineacion de Diseno: Postman + JMeter (Hibrido)

Este modulo se implementa como una sola experiencia funcional, no como dos productos separados:

- **Capa de diseno y uso (Postman-like):** Colecciones, requests/scripts, steps, entornos, variables, auth, headers, payload y CRUD de casos.
- **Capa de ejecucion (JMeter-like):** ejecucion de scripts y colecciones, extraccion de variables entre pasos, assertions encadenadas, soporte de metodos HTTP y ejecucion paralela.
- **Regla de producto:** todo se configura desde el modelo tipo Postman; el motor de ejecucion usa capacidades tipo JMeter por debajo.

### Estado actual backend (implementado)

- Endpoints de colecciones + steps/assertions/extractors + execute-collection disponibles en `PerformanceController`.
- Orquestacion de ejecucion de colecciones con modo paralelo disponible en `PerformanceExecutionService`.
- Payload hacia motor remoto incluyendo assertions y extractors por step disponible en `JMeterRemoteEngine`.

> Decision de arquitectura: mantener UX unificada tipo Postman y resolver performance/testing avanzado via motor abstracto (`PerformanceEngine`) sin exponer complejidad al usuario final.

---

## Tareas Backend

## BK-01: Crear schema DDL para Performance Module (Postman-like)

**ID:** BK-01  
**Categoría:** Database  
**Estimación:** 2.5 horas  
**Estado:** No iniciado  

### Descripción

Crear archivo Liquibase changelog (SQL) que defina todas las tablas necesarias para el módulo de Performance, con estructura análoga a Postman y **soporte completo para parámetros HTTP y JMeter**:

**Colecciones y Ambientes (Postman-like):**
- `performance_collection` (colecciones)
- `performance_environment` (entornos con variables)
- `performance_environment_variable` (variables por entorno)

**Scripts y Requests (con parámetros HTTP completos):**
- `performance_script` (metadatos: nombre, tipo, método, descripción)
- `performance_script_auth` **(NEW)** (autenticación: type=[Bearer, JWT, Basic, ApiKey], value_encrypted)
- `performance_script_proxy` **(NEW)** (proxy: host, port, protocol=[HTTP, HTTPS, SOCKS5], username, password_encrypted)
- `performance_script_http_config` **(NEW)** (timeout_ms, follow_redirect, ssl_verify)
- `performance_script_step` (pasos HTTP: method, path, headers_json, query_params_json, body)
- `performance_script_step_auth` **(NEW)** (auth override por step)
- `performance_script_extractor` (extractores de variables)
- `performance_script_assertion` (validaciones por paso)
- `performance_script_pre_script` (scripts pre-request)
- `performance_script_post_script` (scripts post-request)

**Secretos, Ejecuciones y JMeter:**
- `performance_secret` (almacenamiento cifrado de secretos)
- `performance_execution` (historial de ejecuciones)
- `performance_execution_result` (resultados detallados por paso)
- `performance_execution_jmeter_export` **(NEW)** (tracking de exportaciones JMX)

Incluir índices, constraints y relaciones de FK.

### Criterios de aceptación

- [ ] Schema DDL ejecutable sin errores en MySQL 8.
- [ ] Todas las tablas creadas con nombres en snake_case.
- [ ] Primary keys, foreign keys e índices adecuados.
- [ ] Campos audit: created_at, updated_at, created_by, updated_by.
- [ ] Campos multi-tenant: organization_id para aislar datos.
- [ ] Soporte para serialización JSON en columnas (headers_json, query_params_json, body, pre-scripts, post-scripts, variables).
- [ ] **Tablas de Autenticación:** `performance_script_auth`, `performance_script_step_auth` con tipos (Bearer, JWT, Basic, ApiKey).
- [ ] **Tablas de Proxy:** `performance_script_proxy` con soporte HTTP, HTTPS, SOCKS5, encriptacion de credenciales.
- [ ] **Tabla HTTP Config:** `performance_script_http_config` (timeout, SSL, redirects, keep-alive).
- [ ] Tablas de Colecciones y Entornos (similares a Postman).
- [ ] Tabla de Variables de Entorno con resolucion dinamica.
- [ ] Tabla de Pre/Post Scripts con lenguaje soportado (JavaScript).
- [ ] **Tabla JMeter Export:** `performance_execution_jmeter_export` para tracking de exportaciones JMX.
- [ ] Script de rollback (DOWN) coherente.

### Escenarios BDD / Reglas de negocio

- **RN-03:** "No se puede apuntar a producción" → Campo ENV en la tabla con validación.
- **RN-08:** "El valor de un secreto nunca es visible" → Columna `secret_value_encrypted` con cifrado AES.
- **RN-10:** "Las ejecuciones no se guardan automáticamente" → Tabla `performance_execution` con flag `is_saved`.

### Referencias

- Especificación Funcional § 7.5, § 8, § 9.4
- Especificación Técnica § 3.1

### Dependencias

- Ninguna (es la base).

---

## BK-02: Crear entidades JPA para Script, Collection, Environment (Postman-like)

**ID:** BK-02  
**Categoría:** Modelo de Datos  
**Estimación:** 4 horas  
**Estado:** No iniciado  

### Descripción

Crear las clases JPA (con anotaciones @Entity, @Table, @Column) que mapeen las tablas y sigan el patrón Postman:

**Entidades principales:**
- `PerformanceCollection` (contenedor de scripts/requests)
- `PerformanceEnvironment` (configuracion de variables por entorno)
- `PerformanceEnvironmentVariable` (variables dentro de un Environment)
- `PerformanceScript` (request individual: id, collectionId, name, method, scriptType, testMode, environmentId, organizationId, status, ...)
- `PerformanceScriptAuth` **(NEW)** (autenticacion del script: type enum [BEARER, JWT, BASIC, APIKEY], valueEncrypted, headerName, ...)
- `PerformanceScriptProxy` **(NEW)** (proxy config: host, port, username, passwordEncrypted, protocol enum [HTTP, HTTPS, SOCKS5], ...)
- `PerformanceScriptHttpConfig` **(NEW)** (config HTTP: timeoutMs, followRedirects, sslVerify, keepAlive, ...)
- `PerformanceScriptStep` (pasos HTTP: method, path, headersJson, queryParamsJson, bodyType, body, ...)
- `PerformanceScriptStepAuth` **(NEW)** (auth override por step, permite overridear auth del script)
- `PerformanceScriptExtractor` (extractores de variables para usar en pasos siguientes)
- `PerformanceScriptAssertion` (validaciones por paso)
- `PerformanceScriptPreScript` (script pre-request)
- `PerformanceScriptPostScript` (script post-request)
- `PerformanceSecretJpa` (almacenamiento cifrado de secretos)
- `PerformanceExecution` (historial de ejecuciones)
- `PerformanceExecutionJmeterExport` **(NEW)** (tracking de exportaciones a JMeter: execution_id, jmx_content, jmx_file_path, ...)

Incluir relaciones One-to-Many, Many-to-One, inherited properties para audit.

### Criterios de aceptación

- [ ] Todas las entidades compilan sin errores.
- [ ] Anotaciones JPA correctas (@Entity, @Table, @Column).
- [ ] Relaciones Many-to-One / One-to-Many bien definidas con @JoinColumn.
- [ ] Estructura jerarquica: Collection -> Script -> Steps (analogas a Postman).
- [ ] Environment y EnvironmentVariable correctamente relacionados.
- [ ] **Entidades de Auth:** `PerformanceScriptAuth`, `PerformanceScriptStepAuth` con enum de tipos (BEARER, JWT, BASIC, APIKEY).
- [ ] **Entidades de Proxy:** `PerformanceScriptProxy` con enum de protocolos (HTTP, HTTPS, SOCKS5), campos encriptados (password).
- [ ] **Entidad HTTP Config:** `PerformanceScriptHttpConfig` con campos: timeout_ms, follow_redirects, ssl_verify, keep_alive.
- [ ] **Entidad JMeter Export:** `PerformanceExecutionJmeterExport` para tracking de exportaciones JMX.
- [ ] Soporte para herencia de propiedades audit (extends AuditableEntity).
- [ ] Getters, setters y constructores generados.
- [ ] Serializacion a JSON sin ciclos infinitos.

### Escenarios BDD / Reglas de negocio

- **RN-07:** "Un Auth Provider no puede referenciar a otro" → Campo authProviderId anulable, validación en servicio.
- **RN-12:** "Los tokens se generan al momento de la ejecución" → Tabla de ejecución sin columna de token almacenado.

### Referencias

- Especificación Funcional § 5, § 7.5, § 8.1, § 9.3
- Especificación Técnica § 3

### Dependencias

- BK-01 (schema debe existir).

---

## BK-03: Crear repositorios JPA para Script, Step, Secret, Execution

**ID:** BK-03  
**Categoría:** Persistencia  
**Estimación:** 2 horas  
**Estado:** No iniciado  

### Descripción

Crear interfaces que extiendan JpaRepository con queries customizadas:
- `PerformanceScriptRepository` → findByOrganizationIdAndName, findByOrganizationIdAndStatus, etc.
- `PerformanceScriptStepRepository` → findByScriptIdOrderByOrder.
- `PerformanceSecretRepository` → findByOrganizationIdAndAlias, findByOrganizationIdAndExpiresAtBefore.
- `PerformanceExecutionRepository` → findByScriptIdOrderByStartedAtDesc, findByScriptIdAndIsSaved.
- `PerformanceScriptAuthRepository` → findByScriptId (script-level default auth).
- `PerformanceScriptStepAuthRepository` → findByStepId (step-level auth override).
- `PerformanceScriptProxyRepository` → findByScriptId (proxy config per script).
- `PerformanceScriptHttpConfigRepository` → findByScriptId (HTTP config: timeout, SSL, redirects).
- `PerformanceExecutionJmeterExportRepository` → findByExecutionId (tracking de exportaciones JMX).

### Criterios de aceptación

- [ ] Todos los repos compilan y se carga el contexto Spring.
- [ ] Métodos de búsqueda definidos con @Query o derivados del nombre.
- [ ] Soporte para paginación (Pageable) donde aplique.
- [ ] Queries optimizadas (evitar N+1).
- [ ] Repositorios de Auth (script y step level) funcionan.
- [ ] Repositorio de Proxy retorna configuración completa (host, port, credentials encriptados, protocol).
- [ ] Repositorio de HttpConfig retorna timeouts, SSL, redirection settings.
- [ ] Repositorio de JmeterExport permite tracking de exportaciones (execution_id → jmx_content, jmx_file_path).
- [ ] Tests unitarios de repos funcionan.

### Escenarios BDD / Reglas de negocio

- **RN-06:** "Un secreto referenciado no puede eliminarse" → Método countByOrganizationIdAndSecretId.
- **RN-10:** "Las ejecuciones no se guardan automáticamente" → findByScriptIdAndIsSaved(true).

### Referencias

- Especificación Funcional § 8.2, § 9.3

### Dependencias

- BK-02 (entidades deben existir).

---

## BK-04: Implementar validador de scripts (RN-01 a RN-14)

**ID:** BK-04  
**Categoría:** Validación  
**Estimación:** 3 horas  
**Estado:** No iniciado  

### Descripción

Crear clase `PerformanceScriptValidator` con métodos de validación:
- `validateScriptCreation(script)` → Valida campos obligatorios, no-producción-url, auth provider existe, etc.
- `validateAuthProvider(authProvider)` → Exactamente un paso token, extractor global definido.
- `validateAuth(auth)` → Auth type válido (BEARER, JWT, BASIC, APIKEY); campos requeridos presentes.
- `validateAuthEncryption(auth)` → Valor debe ser encriptado antes de persistir.
- `validateProxy(proxy)` → Host/port válidos; protocol enum correcto (HTTP, HTTPS, SOCKS5).
- `validateProxyEncryption(proxy)` → Password debe ser encriptado si está presente.
- `validateHttpConfig(config)` → Timeout en rango válido (100ms-300000ms); SSL/keepAlive booleanos.
- `validateSecretReferences(script)` → Todos los `${secret:alias}` existen en la org.
- `validateVariableReferences(script)` → Todas las `${variable}` son extraídas por pasos previos.
- `validateNoDeleteMethods(importedSteps)` → Omite/advierte DELETE.
- `validateSecretsNotExpired(script, allowWarning=false)` → Advertencia si próximo a vencer.
- `detectProductionUrl(urlBase)` → Detecta y rechaza patrones prod.

Retornar `ValidationResult` con errores y advertencias.

### Criterios de aceptación

- [ ] Todas las reglas RN-01 a RN-14 están mapeadas a validaciones.
- [ ] ValidationResult diferencia errores (bloquean) de advertencias.
- [ ] Cada validación es independiente y testeable.
- [ ] **Auth Validation:** Type enum correcto, encryption enforzado.
- [ ] **Proxy Validation:** Host/port/protocol válidos, password encriptado si presente.
- [ ] **Http Config Validation:** Timeout en rango, SSL/keepAlive booleanos.
- [ ] Mensajes de error claros y accionables.

### Escenarios BDD / Reglas de negocio

- **RN-01, RN-02, RN-03, RN-04, RN-07, RN-14:** Casos de validación principal.
- **RN-05, RN-06, RN-13:** Advertencias.

### Referencias

- Especificación Funcional § 11, § 14
- Especificación Técnica § 2.2

### Dependencias

- BK-03 (repos disponibles para validar referencias).

---

## BK-05: Implementar PerformanceScriptService

**ID:** BK-05  
**Categoría:** Servicio de Negocio  
**Estimación:** 4 horas  
**Estado:** No iniciado  

### Descripción

Crear servicio que encapsule la lógica de ciclo de vida del script:

**Métodos:**
- `createScript(createScriptDto)` → Valida, persiste, retorna PerformanceScriptDTO.
- `editScript(scriptId, updateScriptDto)` → Valida, actualiza, gestiona transiciones de estado.
- `markScriptAsReady(scriptId)` → Transición Borrador → Listo (vía validación).
- `archiveScript(scriptId)` → Transición Listo/Borrador → Archivado (solo Líder).
- `getScriptDetail(scriptId)` → Carga script + steps + extractores + assertions + auth + proxy + httpConfig.
- `listScriptsByOrganization(orgId, filter, page)` → Listado con filtros y paginación.
- `deleteScript(scriptId)` → Soft delete o validar que no tiene ejecuciones guardadas.
- `setScriptAuth(scriptId, authDto)` → Configura auth default (BEARER, JWT, BASIC, APIKEY) para todo el script.
- `setScriptProxy(scriptId, proxyDto)` → Configura proxy (host, port, protocol, credentials) para el script.
- `setScriptHttpConfig(scriptId, httpConfigDto)` → Configura HTTP options (timeout, SSL, redirects, keepAlive).
- `getScriptAuth(scriptId)` → Obtiene auth default (sin valor encriptado en DTO).
- `getScriptProxy(scriptId)` → Obtiene proxy config (sin password en DTO).
- `getScriptHttpConfig(scriptId)` → Obtiene HTTP config.

Incluir autorización (usuario debe pertenecer a la org).

### Criterios de aceptación

- [ ] Flujo de transiciones de estado implementado y testeado.
- [ ] Autorización: solo owner o Líder pueden editar script de otro.
- [ ] DTO de entrada y salida bien formados.
- [ ] Manejo de excepciones con custom exceptions.
- [ ] Transaccionalidad mediante @Transactional.
- [ ] Métodos de Auth/Proxy/HttpConfig encriptan valores sensibles (encryption-first).
- [ ] Getters de Auth/Proxy retornan DTOs sin exponer valores encriptados.
- [ ] Tests unitarios cubren los paths felices y de error.
- [ ] Tests para set/get Auth, set/get Proxy, set/get HttpConfig.

### Escenarios BDD / Reglas de negocio

- **Escenario 1:** Como Analista, creo un script de Request simple, lo completo, y lo marco como Listo.
  - Dado: Script en Borrador.
  - Cuando: Completo valores y ejecuto markScriptAsReady().
  - Entonces: Script pasa a Listo, es ejecutable.

- **Escenario 2:** Como Líder, puedo editar script de otro Analista.
  - Dado: Script propiedad del Analista A.
  - Cuando: Líder intenta editar (createdBy != Líder).
  - Entonces: Permite edición.

- **RN-05:** Script archivado no puede editarse.
- **RN-09:** Solo Líder puede archivar.

### Referencias

- Especificación Funcional § 7, § 8, § 12, § 13
- Especificación Técnica § 2.2

### Dependencias

- BK-04 (validador disponible).

---

## BK-05.5: Implementar PerformanceCollectionService (Postman Collections)

**ID:** BK-05.5  
**Categoría:** Servicio de Negocio  
**Estimación:** 2.5 horas  
**Estado:** No iniciado  

### Descripción

Crear servicio que gestiona Colecciones de scripts (análogo a Postman Collections):

**Métodos:**
- `createCollection(createCollectionDto)` → Crea colección con nombre, descripción, organización.
- `editCollection(collectionId, updateCollectionDto)` → Actualiza metadatos.
- `getCollectionDetail(collectionId)` → Retorna colección con todos sus scripts/requests.
- `listCollectionsByOrganization(orgId, page)` → Listado paginado de colecciones.
- `deleteCollection(collectionId)` → Soft delete o validar que no tiene scripts en ejecución.
- `addScriptToCollection(collectionId, scriptId)` → Agrupa script dentro de colección.
- `removeScriptFromCollection(scriptId)` → Saca script de colección (puede quedar sin colección).
- `reorderScriptsInCollection(collectionId, scriptIdOrder)` → Define orden de scripts.

Estructura jerárquica: Organization → Collection → Scripts.

### Criterios de aceptación

- [ ] CRUD completo de colecciones.
- [ ] Relación Many-to-One (Collection → Organization).
- [ ] Relación One-to-Many (Collection → Scripts).
- [ ] Autorización: solo owner o Líder pueden editar colección de otro.
- [ ] Ordenamiento de scripts dentro de colección.

### Escenarios BDD

- **Escenario 1:** Creo una colección para agrupar scripts de "APIs de Pago".
  - Dado: Acceso a createCollection().
  - Cuando: Completo nombre y descripción.
  - Entonces: Colección creada, está disponible para agrupar scripts.

- **Escenario 2:** Arrastro scripts dentro de una colección (reordenamiento).
  - Dado: Colección existente con 3 scripts.
  - Cuando: Reordeno scripts (drag-drop frontend).
  - Entonces: Orden persistido mediante reorderScriptsInCollection().

### Referencias

- Analogía con Postman Collections
- Especificación Funcional § 7, § 12

### Dependencias

- BK-02, BK-03, BK-04, BK-05 (colecciones contienen scripts).

---

## BK-05.6: Implementar PerformanceEnvironmentService (Postman Environments)

**ID:** BK-05.6  
**Categoría:** Servicio de Negocio  
**Estimación:** 3 horas  
**Estado:** No iniciado  

### Descripción

Crear servicio que gestiona Ambientes (Environments) análogo a Postman Environments:

**Métodos:**
- `createEnvironment(createEnvironmentDto)` → Crea environment con nombre, descripción, variables.
- `editEnvironment(environmentId, updateEnvironmentDto)` → Actualiza metadatos y variables.
- `getEnvironmenDetail(environmentId)` → Retorna ambiente con todas sus variables.
- `listEnvironmentsByOrganization(orgId)` → Listado de ambientes de la org.
- `deleteEnvironment(environmentId)` → Validar que no está siendo usado.
- `addVariableToEnvironment(environmentId, variableKey, variableValue, isSecret)` → Agrega variable.
- `updateVariable(variableId, newValue)` → Actualiza valor de variable existente.
- `removeVariable(variableId)` → Elimina variable.
- `resolveEnvironmentVariables(environmentId, templateString)` → Resuelve variables dinámicas (${varName}).
- `validateEnvironmentVariables(environmentId)` → Valida que todas las variables necesarias están definidas.

**Variables por entorno:**
- Son análogas a Postman Environment Variables.
- Pueden ser: Text, Secret, Number, Boolean.
- Se resuelven dinámicamente al momento de la ejecución del script.

### Criterios de aceptación

- [ ] CRUD completo de environments.
- [ ] CRUD completo de variables dentro de environment.
- [ ] Resolución dinámica de {{variableName}} en requests.
- [ ] Variables secretas no visibles en logs/exports.
- [ ] Validación de referencias de variables en scripts.
- [ ] Autorización: solo owner o Líder pueden editar ambientes de otro.

### Escenarios BDD

- **Escenario 1:** Creo un ambiente "Staging" con variables baseUrl, apiKey, token.
  - Dado: Acceso a createEnvironment().
  - Cuando: Completo nombre "Staging" y agrego 3 variables.
  - Entonces: Ambiente guardado, variables listas para ser referenciadas en scripts.

- **Escenario 2:** Uso una variable de ambiente en un script.
  - Dado: Script con URL `{{baseUrl}}/api/users` y Ambiente "Staging".
  - Cuando: Ejecuto el script con ese ambiente.
  - Entonces: {{baseUrl}} se reemplaza con valor del ambiente (ej. https://staging.ejemplo.com).

- **Escenario 3:** Variable tipo Secret no es visible.
  - Dado: Variable apiKey tipo Secret.
  - Cuando: Consulto el detalle del ambiente.
  - Entonces: Valor no es visible (solo alias/descripción).

### Referencias

- Analogía con Postman Environments & Global Variables
- Especificación Funcional § 7.5 (variables dinámicas)

### Dependencias

- BK-02, BK-03, BK-04 (entidades Environment y EnvironmentVariable).

---

## BK-06: Implementar PerformanceSecretService

**ID:** BK-06  
**Categoría:** Servicio de Negocio  
**Estimación:** 3 horas  
**Estado:** No iniciado  

### Descripción

Crear servicio para gestión segura de secretos:

**Métodos:**
- `createSecret(createSecretDto)` → Cifra el valor, persiste, retorna SecretDTO (sin valor).
- `updateSecretValue(secretId, newValue, newExpiresAt)` → Solo Líder, re-cifra.
- `getSecretsList(orgId)` → Retorna listado de alias/descripción (sin valores), con estado de vigencia.
- `deleteSecret(secretId)` → Valida que no está siendo referenciado (RN-06).
- `resolveSecretValue(alias, orgId)` → Interno, descifra y retorna valor plain para usar en ejecución.
- `getSecretsNearExpiry(orgId)` → Retorna secretos por vencer (<7 días).

Usado por PerformanceExecutionService al momento de la ejecución.

### Criterios de aceptación

- [ ] Cifrado AES-256-GCM (javax.crypto o Spring Crypto).
- [ ] El valor nunca es visible en DTOs de salida.
- [ ] Método resolveSecretValue es @Transactional y accesible solo internamente.
- [ ] Validación de autorización: solo Líder puede crear/editar/eliminar.
- [ ] Tests cubren cifrado/descifrado y validación de referencias.
- [ ] Detección de secretos vencidos con margen de 7 días.

### Escenarios BDD / Reglas de negocio

- **Escenario 1:** Como Líder, creo un secreto con expiración.
  - Dado: Formulario de creación.
  - Cuando: Completo alias, valor, tipo, fecha expiración.
  - Entonces: Secreto guardado cifrado, retorna DTO sin valor.

- **Escenario 2:** Como Analista, veo la lista de secretos disponibles pero no sus valores.
  - Dado: Admin creó 3 secretos.
  - Cuando: Analista llama getSecretsList().
  - Entonces: Retorna [alias, descripción, estado] sin valores.

- **RN-06:** Intentar borrar secreto referenciado → Error.
- **RN-08, RN-13:** Rendición de cuentas cifrado/vigencia.

### Referencias

- Especificación Funcional § 8

### Dependencias

- BK-03 (repo disponible).
- Librería de cifrado (javax.crypto o Spring Security Crypto).

---

## BK-07: Implementar PerformanceExecutionService (Orquestación sin ejecución real)

**ID:** BK-07  
**Categoría:** Servicio de Negocio  
**Estimación:** 4 horas  
**Estado:** No iniciado  

### Descripción

Crear servicio que orqueste la ejecución de scripts, integrando con JMeter (o motor de pruebas equivalente) remoto:

**Responsabilidades:**
- Valida script puede ejecutarse (estado Listo, secretos vigentes).
- Pre-procesa script: sustituye variables de secretos, resuelve referencias.
- Si Auth Provider está configurado, ejecuta primero el Auth Provider para obtener token.
- Delegaa a JMeter backend (puede ser servicio remoto o embedded) el envío de requests.
- Recopila resultados en tiempo real (usuarios activos, requests, errores).
- Almacena ejecución en BD con estado inicial (En cola → Ejecutando → Completada/Fallida).
- Expone endpoint para cancelación de ejecución en curso.

**Métodos principales:**
- `initiateExecution(scriptId, executionMode)` → Crea registro de ejecución, dispara async.
- `getExecutionProgress(executionId)` → Retorna estado + métricas en tiempo real.
- `cancelExecution(executionId)` → Detiene ejecución, marca como Cancelada.
- `saveExecution(executionId, label)` → Marca is_saved=true.
- `getExecutionResults(executionId)` → Retorna panel completo de resultados.
- `compareExecutions(executionId, referenceExecutionId)` → Calcula deltas.

Nota: La integración real con JMeter se abstrae mediante una interface `PerformanceEngine`.

### Criterios de aceptación

- [ ] PerformanceExecution se crea y persiste con estado En cola.
- [ ] Transición a Ejecutando cuando engine arranca.
- [ ] Captura de métricas en tiempo real (stdout del engine o API polling).
- [ ] Manejo de cancelación (SIGTERM, websocket, etc.).
- [ ] Comparación con ejecución anterior calcula deltas correctamente.
- [ ] Autorización: solo owner del script o Líder pueden ejecutar.
- [ ] Tests de integración con engine mockeado.

### Escenarios BDD / Reglas de negocio

- **Escenario 1:** Como Analista, ejecuto mis script en modo Smoke.
  - Dado: Script en Listo.
  - Cuando: Llamo initiateExecution(scriptId, "SMOKE").
  - Entonces: Ejecución inicia, veo progreso en tiempo real.

- **Escenario 2:** Al finalizar, no se guarda automáticamente.
  - Dado: Ejecución completada.
  - Cuando: Consulto getExecutionResults().
  - Entonces: Retorna resultados; is_saved=false.

- **Escenario 3:** Guardo manualmente con etiqueta.
  - Dado: Resultados mostrados.
  - Cuando: saveExecution(executionId, "Post-despliegue v2.3").
  - Entonces: is_saved=true, label guardada.

- **RN-10, RN-12:** No-guardar-auto, tokens frescos.

### Referencias

- Especificación Funcional § 9, § 10
- Especificación Técnica § 2.2

### Dependencias

- BK-05, BK-06 (servicios complementarios).
- Interfaz PerformanceEngine (abstracción de JMeter).

---

## BK-08: Implementar PerformanceImportService (Postman, Swagger, cURL)

**ID:** BK-08  
**Categoría:** Servicio de Importación  
**Estimación:** 4 horas  
**Estado:** No iniciado  

### Descripción

Crear servicio que parsea y convierte colecciones externas en PerformanceScript:

**Métodos:**
- `importFromPostman(postmanJson)` → Parsea v2.1, extrae requests, genera steps.
- `importFromSwagger(swaggerJson)` → Parsea endpoints, genera steps con métodos permitidos.
- `importFromCurl(curlCommand)` → Extrae método, URL, headers, body, genera un step.
- `importStepsFromFile(file, format)` → Router hacia método correspondiente.

**Lógica compartida:**
- Omitir o advertir sobre DELETE methods (RN-04).
- Normalizar paths (relativo vs. absoluto).
- Validar que URL no es de producción.
- Retornar lista de steps generados + lista de omitidos/advertencias.

### Criterios de aceptación

- [ ] Parseo de JSON Postman v2.1 funcional.
- [ ] Parseo de Swagger/OpenAPI JSON y YAML.
- [ ] Extracción de cURL: método, URL, headers, body.
- [ ] Normalización de URLs relativas.
- [ ] Advertencia y omisión de DELETE.
- [ ] Tests con ejemplos reales (Postman collection, Swagger spec, cURL commands).
- [ ] Excepciones claras en caso de formato inválido.

### Escenarios BDD / Reglas de negocio

- **Escenario 1:** Como Analista, importo colección Postman.
  - Dado: Archivo JSON colección Postman v2.1.
  - Cuando: Llamo importFromPostman().
  - Entonces: Retorna lista de steps con nombre, método, path, headers.

- **Escenario 2:** Colección contiene DELETE; se omite con advertencia.
  - Dado: Colección con DELETE /users/{id}.
  - Cuando: Llamo importFromPostman().
  - Entonces: Step omitido, advertencia en lista retornada (RN-04).

- **Escenario 3:** Importo desde cURL con dominio.
  - Dado: `curl -X POST https://api.staging.ejemplo.com/login -H "Content-Type: application/json" -d '...'`.
  - Cuando: Llamo importFromCurl().
  - Entonces: Extrae https://api.staging.ejemplo.com como URL base, /login como path.

### Referencias

- Especificación Funcional § 7.1, § 7.2, § 7.3

### Dependencias

- BK-02 (entidades PerformanceScriptStep).
- Librerías: jackson (JSON), snakeyaml (YAML), commons-cli o equivalente (cURL).

---

## BK-09: Implementar PerformanceTemplateService

**ID:** BK-09  
**Categoría:** Servicio de Templating  
**Estimación:** 2 horas  
**Estado:** No iniciado  

### Descripción

Crear servicio que provisiona plantillas predefinidas de scripts. Tres plantillas de fábrica:

1. **Smoke rápido:** 1 VU, 1 minuto.
2. **Carga estándar:** 20 VUs, 10 minutos, ramp-up 2 min.
3. **Stress escalonado:** Hasta 50 VUs en etapas, 20 minutos.

**Métodos:**
- `getTemplatesList()` → Retorna lista de plantillas disponibles.
- `getTemplateDetail(templateId)` → Retorna estructura pre-completa.
- `createScriptFromTemplate(templateId, scriptName, urlBase, environment)` → Crea instancia de script basada en plantilla.

### Criterios de aceptación

- [ ] Tres plantillas definidas correctamente.
- [ ] Script generado desde plantilla es totalmente editable.
- [ ] Campos de templating: name, urlBase, environment; resto pre-llenado.

### Escenarios BDD / Reglas de negocio

- **Escenario 1:** Como Analista, creo un script desde plantilla Smoke.
  - Dado: Acceso a getTemplatesList().
  - Cuando: Elijo Smoke y completo nombre y URL.
  - Entonces: Script creado con 1 VU, 1 minuto.

### Referencias

- Especificación Funcional § 7.3

### Dependencias

- BK-05 (PerformanceScriptService).

---

## BK-10: Implementar PerformanceResultsService (Análisis, gráficas, exportación)

**ID:** BK-10  
**Categoría:** Análisis y Reportes  
**Estimación:** 4 horas  
**Estado:** No iniciado  

### Descripción

Crear servicio que procesa resultados de ejecución y genera análisis:

**Responsabilidades:**
- Procesa resultados crudos de JMeter → métricas agregadas.
- Calcula indicadores clave: total requests, error rate, avg response time, P95, P99, throughput.
- Genera análisis de fallos: por paso, por tipo (timeout, connection, assessment fallida, etc.), evolución en el tiempo.
- Genera gráficas: distribución de tiempos por step (percentiles), tasa de error en el tiempo.
- Compara con ejecución anterior: deltas en indicadores.
- Genera exports: PDF con gráficas y análisis; CSV con detalle por request.

**Métodos:**
- `calculateMetrics(executionResults)` → Retorna MetricsDto con todos los indicadores.
- `analyzeFailures(executionResults)` → Retorna FailureAnalysisDto (por paso, por tipo, gráfica).
- `generatePercentileChart(executionResults)` → Retorna Chart data.
- `generateErrorRateChart(executionResults)` → Retorna Chart data.
- `compareExecutions(execution1, execution2)` → Retorna ComparisonDto con deltas.
- `exportResultsAsPdf(executionId)` → Genera PDF con análisis completo.
- `exportResultsAsCsv(executionId)` → Genera CSV con detalle por request.

### Criterios de aceptación

- [ ] Cálculo de métricas correcto (P95, P99).
- [ ] Análisis de fallos agrupa por causa correctamente.
- [ ] Gráficas generadas en formato que frontend puede renderizar (JSON con datos, no imágenes).
- [ ] Comparación calcula deltas con signo (mejora/degradación).
- [ ] Exportación PDF legible, CSV con estructura adecuada.
- [ ] Tests con datos de ejecución realistas.

### Escenarios BDD / Reglas de negocio

- **Escenario 1:** Al finalizar una ejecución, veo indicadores clave.
  - Dado: Ejecución completada con 1000 requests, 50 fallos.
  - Cuando: Llamo calculateMetrics().
  - Entonces: Retorna totalRequests=1000, errorRate=5%, avgResponseTime=..., P95=..., etc.

- **Escenario 2:** Veo análisis de fallos por tipo.
  - Dado: 50 fallos: 20 timeouts, 15 assertion, 15 connection.
  - Cuando: Llamo analyzeFailures().
  - Entonces: Retorna tabla con [Timeout: 20, Assessment: 15, Connection: 15], gráfica de tasa en el tiempo.

- **Escenario 3:** Comparo con ejecución anterior.
  - Dado: Ejecución2 vs Ejecución1.
  - Cuando: Llamo compareExecutions(exec2, exec1).
  - Entonces: Retorna [errorRate: +2% (rojo), avgResponseTime: -100ms (verde), P95: ..., ...].

- **RN-11:** Exportación no incluye script ni secretos.

### Referencias

- Especificación Funcional § 10

### Dependencias

- BK-07 (PerformanceExecution y resultados).

---

## BK-11-JMeter: Implementar PerformanceJmeterExportService (Exportación a JMeter .jmx)

**ID:** BK-11-JMeter  
**Categoría:** Servicio de Integración  
**Estimación:** 5 horas  
**Estado:** No iniciado  

### Descripción

Crear servicio para exportar scripts de performance a formato JMeter (.jmx) usable directamente por analistas.

**Responsabilidades:**
- Convertir PerformanceScript + Steps + Auth + Proxy + HttpConfig → TestPlan JMX JSON/XML válido.
- Resolver variables de ambiente ({{var}}) y secretos en tiempo de exportación.
- Mapear pre/post scripts a JMeter Assertion/Extractor components.
- Configurar HTTP Sampler con headers, query params, body, método.
- Aplicar auth (Bearer token en header, JWT en custom header, Basic auth, API Key).
- Aplicar proxy settings (HTTP/HTTPS/SOCKS5).
- Aplicar HTTP timeouts, SSL verify, keep-alive.
- Generar TestPlan JMX válido.
- Guardar track en `performance_execution_jmeter_export` (execution_id, jmx_content, jmx_file_path, exported_at).
- Permitir descarga del .jmx como adjunto HTTP.

**Métodos:**
- `generateJmeterTestPlan(executionId)` → PerformanceExecution → TestPlan object (with all HTTP config).
- `convertToJmxXml(testPlan)` → TestPlan → JMX XML string (valid jmeter format).
- `exportExecutionAsJmx(executionId)` → Genera .jmx, persiste en DB, retorna jmx_file_path.
- `downloadJmxFile(executionId)` → Retorna .jmx como adjunto (HTTP response).

**Validaciones:**
- Script debe estar en estado Listo.
- Execution debe haber completado satisfactoriamente (no puede ser exportado si falló).
- Variables/secretos usados deben estar disponibles en tiempo de exportación.

### Criterios de aceptación

- [ ] Todos los HTTP Methods (GET, POST, PUT, PATCH) exportan correctamente en JMX.
- [ ] Headers, query params, path params, body se incluyen en HTTP Sampler.
- [ ] Auth type (BEARER, JWT, BASIC, APIKEY) se mapea a JMeter Authorization Manager o Header.
- [ ] Proxy (host, port, protocol, credentials) se configura en JMeter ProxyServer element.
- [ ] Http config (timeout, SSL, redirects, keepAlive) se aplica en HTTP Sampler properties.
- [ ] Pre/post scripts se convierten a JMeter Assertion/Extractor (o JSON path assertions).
- [ ] JMX generado es válido y se puede abrir en JMeter desktop.
- [ ] JMeter export se persiste en DB con timestamp y se puede descargar.
- [ ] Tests unitarios validan conversión JMX para todos los auth types y HTTP methods.
- [ ] Tests de integración exportan script real y lo ejecutan en JMeter (mock o embedded).

### Escenarios BDD / Reglas de negocio

- **Escenario 1:** Analista ejecuta script BEARER en SQAi, exporta a JMX, lo corre en JMeter.
  - Dado: Script con Auth Bearer token, 100 requests.
  - Cuando: Ejecuta script en SQAi (1000 RPS).
  - Entonces: Execution completa; Analista ejecuta "Export as JMeter.jmx".
  - Y Cuando: Corre .jmx en JMeter desktop con mismo bearer token.
  - Entonces: JMeter reproduce mismo perfil de carga (1000 RPS, mismos endpoints).

- **Escenario 2:** Script con Proxy corporativo.
  - Dado: Script con proxy (proxy.corp.com:8080, BASIC auth).
  - Cuando: Exporta a JMeter.
  - Entonces: JMX incluye ProxyServer configured, JMeter usa proxy al ejecutar.

- **Escenario 3:** JWT auth exportado correctamente.
  - Dado: Script con JWT (signing method: HS256, claims: {"sub": "user123"}).
  - Cuando: Exporta a JMeter.
  - Entonces: JMX incluye custom Authorization Manager o Pre-processor que genera JWT on-the-fly.

- **RN-04:** DELETE methods omitidas en JMX.
- **RN-11:** JMX export no incluye credential plaintext (solo si ya encriptado).

### Referencias

- Especificación Funcional § 14.2 (Exportación, "usable en JMeter")
- Especificación Técnica § 5 (JMeter Integration)
- JMeter TestPlan format (JSON o XML, https://jmeter.apache.org/)

### Dependencias

- BK-02 (entidades Auth, Proxy, HttpConfig).
- BK-07 (PerformanceExecution, resultados).
- BK-10 (PerformanceResultsService).

---

## BK-11: Crear PerformanceController (API contracts v1)

**ID:** BK-11  
**Categoría:** API REST  
**Estimación:** 4 horas  
**Estado:** No iniciado  

### Descripción

Crear controlador REST (@RestController) que expone todos los endpoints de FEAT-13:

**Endpoints (canonicos /api/v1/performance/*):**

- `POST /api/v1/performance/scripts` → createScript (PerformanceScriptService).
- `GET /api/v1/performance/scripts` → listScripts (paginado, filtros).
- `GET /api/v1/performance/scripts/{id}` → getScriptDetail.
- `PUT /api/v1/performance/scripts/{id}` → editScript.
- `PATCH /api/v1/performance/scripts/{id}/status` → markScriptAsReady, archive.
- `DELETE /api/v1/performance/scripts/{id}` → deleteScript.
- `POST /api/v1/performance/scripts/import` → importScript (Postman/Swagger/cURL).
- `GET /api/v1/performance/templates` → getTemplatesList.
- `GET /api/v1/performance/templates/{id}` → getTemplateDetail.
- `POST /api/v1/performance/templates/{id}/create-script` → createScriptFromTemplate.
- `POST /api/v1/performance/secrets` → createSecret (PerformanceSecretService).
- `GET /api/v1/performance/secrets` → listSecrets (Líder y Analista pueden ver).
- `PUT /api/v1/performance/secrets/{id}` → updateSecret (solo Líder).
- `DELETE /api/v1/performance/secrets/{id}` → deleteSecret (solo Líder, validar RN-06).
- `POST /api/v1/performance/scripts/{id}/execute` → initiateExecution (PerformanceExecutionService).
- `GET /api/v1/performance/executions/{executionId}` → getExecutionProgress.
- `DELETE /api/v1/performance/executions/{executionId}` → cancelExecution.
- `POST /api/v1/performance/executions/{executionId}/save` → saveExecution.
- `GET /api/v1/performance/executions/{executionId}/results` → getExecutionResults.
- `GET /api/v1/performance/executions/{executionId}/compare/{referenceExecutionId}` → compareExecutions.
- `GET /api/v1/performance/executions/{executionId}/export/pdf` → exportAsPdf.
- `GET /api/v1/performance/executions/{executionId}/export/csv` → exportAsCsv.
- `POST /api/v1/performance/scripts/{id}/auth` → setScriptAuth (Bearer, JWT, Basic, ApiKey).
- `GET /api/v1/performance/scripts/{id}/auth` → getScriptAuth (sin valor expuesto).
- `POST /api/v1/performance/scripts/{id}/proxy` → setScriptProxy (host, port, protocol, credentials).
- `GET /api/v1/performance/scripts/{id}/proxy` → getScriptProxy (sin password expuesto).
- `POST /api/v1/performance/scripts/{id}/http-config` → setScriptHttpConfig (timeout, SSL, redirects, keepAlive).
- `GET /api/v1/performance/scripts/{id}/http-config` → getScriptHttpConfig.
- `POST /api/v1/performance/steps/{stepId}/auth` → setStepAuth (override de auth a nivel de paso).
- `GET /api/v1/performance/steps/{stepId}/auth` → getStepAuth.
- `GET /api/v1/performance/executions/{executionId}/export/jmx` → exportAsJmx (descarga .jmx válido para JMeter).

Incluir:
- @RequirePermission decorador para autorización.
- Manejo de excepciones con HttpStatus adecuado (400, 401, 403, 404, 409, etc.).
- Logging de requests/responses.

### Criterios de aceptación

- [ ] Todos los endpoints definidos y compilables (incluye Auth, Proxy, HttpConfig, JMeter export).
- [ ] DTOs de entrada y salida congruentes con servicios.
- [ ] Validación de input (validadores, field constraints).
- [ ] Respuestas HTTP con status code correcto.
- [ ] Endpoints de Auth/Proxy nunca exponen valores encriptados en DTOs.
- [ ] Endpoint de JMeter export retorna .jmx con Content-Type application/xml y attachment headers.
- [ ] Swagger/OpenAPI documentation generada correctamente.
- [ ] Tests básicos (mockito) de cada endpoint.

### Escenarios BDD / Reglas de negocio

- Todos los endpoint corresponden 1:1 con casos de uso de la especificación funcional.

### Referencias

- Especificación Funcional § 7 a § 10
- Especificación Técnica § 3 (API contracts, JMeter export)
- Architectura documentada (tech.md): canonical routes /api/v1/*.

### Dependencias

- BK-05, BK-06, BK-07, BK-09, BK-10, BK-11-JMeter (todos los servicios).

---

## BK-12: Integración con motor de performance (JMeter abstraction)

**ID:** BK-12  
**Categoría:** Integración Externa  
**Estimación:** 3-4 horas (depende de motor existente)  
**Estado:** No iniciado  

### Descripción

Crear interfaz `PerformanceEngine` y adaptadores concretos que abstrae la ejecución real de pruebas de performance. Opciones:

**Opción A (Recomendada):** JMeter remoto (servidor JMeter standalone escuchando en puerto configurable)
- Implementar `JMeterRemoteEngine` que comunica vía HTTP o JMeter's RMI protocol.
- Pre-procesar script en formato JMX (XML) que JMeter entiende.
- Lanzar ejecución y polling de métricas.

**Opción B:** Embebido en backend
- Usar dependencia `jmeter-java-dsl` de Apache JMeter.
- Ejecutar JMeter en-process, capturar resultados.

La elección depende de la arquitectura vigente de SQAi (si ya hay infraestructura JMeter).

**Interfaz base:**
```java
interface PerformanceEngine {
    ExecutionResults execute(PerformanceScript script, ExecutionParams params);
    ExecutionProgress getProgress(String executionId);
    boolean cancel(String executionId);
}
```

### Criterios de aceptación

- [ ] Interfaz PerformanceEngine definida.
- [ ] Al menos una implementación funcional (JMeterRemoteEngine o JMeterEmbeddedEngine).
- [ ] Convert PerformanceScript → formato nativo del engine.
- [ ] Captura y retorno de metrics (requests, errors, response times).
- [ ] Manejo de cancelación.

### Escenarios BDD / Reglas de negocio

- **Escenario 1:** Ejecución de script simple Smoke.
  - Dado: Request simple GET /health.
  - Cuando: Engine.execute(script).
  - Entonces: Retorna ExecutionResults con requests completados, sin errores.

### Referencias

- Especificación Funcional § 6, § 9
- Especificación técnica § 2.1

### Dependencias

- BK-05, BK-07 (servicios consumidores).
- JMeter disponible (remoto o dependencia).

---

## BK-13: Testing Backend — Unitario PerformanceScriptService

**ID:** BK-13  
**Categoría:** Testing  
**Estimación:** 2 horas  
**Estado:** No iniciado  

### Descripción

Crear suite de tests unitarios (JUnit 5 + Mockito) para PerformanceScriptService cubrir:
- Creación de script: válido, inválido, sin auth provider.
- Transiciones de estado: Borrador → Listo, Listo → Borrador (edit), Listo → Archivado.
- Autorización: owner puede editar, Líder puede editar otro, Analista no puede editar otro.
- Listado con filtros y paginación.
- Soft delete.

### Criterios de aceptación

- [ ] Coverage > 80% de PerformanceScriptService.
- [ ] Todos los paths críticos testeados.
- [ ] Mocks de repo y validator.
- [ ] Tests bien nombrados (should_...when_...given_...).

### Referencias

- BK-05, BK-04 (clases bajo test).

### Dependencias

- BK-05, BK-04.

---

## BK-14: Testing Backend — Unitario PerformanceSecretService

**ID:** BK-14  
**Categoría:** Testing  
**Estimación:** 2 horas  
**Estado:** No iniciado  

### Descripción

Suite de tests para servicio de secretos:
- Creación con cifrado.
- Actualización solo por Líder.
- Listado sin valores.
- Detección de secretos por vencer.
- Bloqueo de eliminación si está en uso.
- Descifrado correcto en resolveSecretValue.

### Criterios de aceptación

- [ ] Coverage > 80%.
- [ ] Cifrado/desciframiento verificado.
- [ ] Autorización probada.

### Dependencias

- BK-06.

---

## BK-15: Testing Backend — Integración PerformanceScriptController

**ID:** BK-15  
**Categoría:** Testing  
**Estimación:** 3 horas  
**Estado:** No iniciado  

### Descripción

Suite de tests de integración (MockMvc) para PerformanceController:
- POST /scripts → crear script.
- GET /scripts → listar con filtros.
- PUT /scripts/{id} → editar.
- POST /scripts/{id}/execute → iniciar ejecución.
- GET /secrets → listar secretos.
- Validación de status codes (200, 400, 403, 404, 409).

Con BD en memoria (H2) y datos de prueba.

### Criterios de aceptación

- [ ] Coverage > 80% de endpoints críticos.
- [ ] Tests de negocio funcionales.

### Dependencias

- BK-11, BK-05.

---


---

## Pruebas de Backend Asociadas

## TST-01: Suite de tests unitarios — Validators

**ID:** TST-01  
**Categoría:** Testing  
**Estimación:** 2 horas  
**Estado:** No iniciado  

### Descripción

Tests para `PerformanceScriptValidator` (BK-04):
- Validación de URL de producción.
- Validación de secretos existentes.
- Validación de variables referenciadas.
- Validación de Auth Provider.
- Tests de advertencias (secretos próximos a vencer, sin assertions).

### Criterios de aceptación

- [ ] Coverage > 85% de PerformanceScriptValidator.
- [ ] Todos los casos de validación testeados.

### Dependencias

- BK-04.

---

## TST-02: Suite de tests unitarios — ImportService

**ID:** TST-02  
**Categoría:** Testing  
**Estimación:** 2.5 horas  
**Estado:** No iniciado  

### Descripción

Tests para `PerformanceImportService` (BK-08):
- Parseo de Postman JSON v2.1.
- Parseo de Swagger/OpenAPI JSON y YAML.
- Extracción de cURL.
- Omisión de DELETE.
- Normalización de URLs.

Con archivos de ejemplo real.

### Criterios de aceptación

- [ ] Coverage > 85%.
- [ ] Tests con ejemplos realistas.

### Dependencias

- BK-08.

---

## TST-03: Suite de tests unitarios — ResultsService

**ID:** TST-03  
**Categoría:** Testing  
**Estimación:** 2.5 horas  
**Estado:** No iniciado  

### Descripción

Tests para `PerformanceResultsService` (BK-10):
- Cálculo de métricas (P95, P99, error rate).
- Análisis de fallos (por paso, por tipo).
- Generación de gráficas (datos correctos, sin errores de render).
- Comparación entre ejecuciones.

Con datasets simulados realistas.

### Criterios de aceptación

- [ ] Coverage > 80%.
- [ ] Cálculos matemáticos verificados.

### Dependencias

- BK-10.

---

## TST-04: Suite de tests integración — API endpoints (MockMvc)

**ID:** TST-04  
**Categoría:** Integration Testing  
**Estimación:** 4 horas  
**Estado:** No iniciado  

### Descripción

Tests de integración (MockMvc + H2 en memoria) para endpoint principales:

**Cobertura:**
- POST /scripts → crear script.
- GET /scripts → listar.
- PUT /scripts/{id} → editar.
- GET /secrets → listar.
- POST /secrets → crear (solo Líder).
- DELETE /secrets/{id} → eliminar con validación RN-06.
- POST /scripts/{id}/execute → iniciar ejecución.
- GET /executions/{id}/results → resultados.

**Incluir:** Validación de status codes, autenticación, autorización, transaccionalidad.

### Criterios de aceptación

- [ ] Coverage > 80% de endpoints.
- [ ] Estado codes correctos (200, 400, 403, 404, 409).
- [ ] Tests de negocio (flujos completos).

### Dependencias

- BK-11, BK-05, BK-06, BK-07, BK-10.

---

