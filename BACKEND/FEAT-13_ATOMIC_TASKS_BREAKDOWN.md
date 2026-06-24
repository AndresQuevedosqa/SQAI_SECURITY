# FEAT-13 — Decomposición de Tareas Atómicas

**Feature ID:** FEAT-13  
**Feature Name:** Módulo de Performance  
**Versión de descomposición:** 1.0  
**Fecha de creación:** 16 Abril 2026  

---

## Índice de Contenidos

1. [Principios de descomposición](#principios)
2. [Orden de implementación y dependencias](#orden)
3. [Tareas Backend](#backend)
4. [Tareas Frontend](#frontend)
5. [Tareas n8n](#n8n)
6. [Tareas Testing](#testing)
7. [Tareas Documentation](#docs)
8. [Matriz de trazabilidad](#matriz)

---

## Principios de Descomposición {#principios}

### Criterios aplicados

- **Granularidad:** Cada tarea se completa en máximo 4 horas por un desarrollador individual.
- **Atomicidad:** Una tarea = una responsabilidad funcional clara, sin dependencias implícitas.
- **Trazabilidad:** Cada tarea referencia la(s) regla(s) de negocio, criterio(s) BDD y sección(es) de especificación que satisface.
- **Orden secuencial:** Las dependencias técnicas subyacentes definen el orden óptimo.
- **Cobertura de testing:** Inclusión de tests unitarios e integración para validar comportamiento.
- **Documentación integrada:** Actualización de README, diagramas y manuales como tareas explícitas.
- **Arquitectura UX Postman-like:** La interfaz, layout, flujos de trabajo y componentes siguen patrones de Postman (sidebar, editor de requests, environments, collections, variables, pre/post scripts).
- **JMeter Compatibility:** Los scripts de performance se generan en formato JMX (JMeter XML) exportable, permitiendo a analistas usar scripts directamente en JMeter. Soporte completo de parámetros HTTP: headers, body, query/path params, auth (Bearer, JWT, Basic, ApiKey), métodos HTTP (GET, POST, PUT, PATCH), proxy, protocolo, timeout, SSL, redirects.

---

## Orden de Implementación y Dependencias {#orden}

### Justificación del orden

El orden propuesto respeta las siguientes restricciones técnicas:

1. **Backend foundation (DB, modelos, entidades):** La persistencia es el menor común denominador. Todos los servicios dependen de que exista el schema y los repositorios.
2. **Backend services (lógica de negocio):** Los servicios encapsulan reglas, validaciones e integraciones. Estos se construyen una vez que los modelos están listos.
3. **Backend API contracts (controllers):** Los endpoints exponen lo que los servicios hacen. Se construyen después de que la lógica está lista.
4. **Frontend components & forms:** La UI consume los endpoints del backend. No puede iniciarse hasta que haya al menos un contrato API disponible.
5. **n8n workflows:** La orquestación externa consume endpoints del backend y dispara eventos. Se configura después de que el backend expone contratos.
6. **Testing (unitario + integración):** Se ejecuta en paralelo con desarrollo, pero la referencia es que tests de integración dependen de que haya backends y APIs reales.
7. **Documentation:** Se actualiza continuamente a medida que se implementa, finalizar al cierre.

### Diagrama de dependencias (ASCII)

```
[DB Schema]
    ↓
[Back: Modelos & Repositorios]
    ↓
[Back: Servicios & Validación]
    ↓
[Back: Controllers (API Contracts)]
    ├────────────────────────────┬────────────────────────┐
    ↓                            ↓                        ↓
[Front: Componentes]     [n8n: Webhooks]        [Tests: Integración]
    ↓
[Front: Formularios]
    ↓
[Front: Flujos UI]
    ├─────────────────────────────────────────────────────┐
    ↓                                                      ↓
[Tests: E2E]                                   [Docs: API + Manual]
```

---

# Tareas Backend {#backend}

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

# Tareas Frontend {#frontend}

## FR-01: Crear layout y navegación para módulo Performance (Postman-like)

**ID:** FR-01  
**Categoría:** UI/Layout  
**Estimación:** 2.5 horas  
**Estado:** No iniciado  

### Descripción

Crear la estructura de shells para el módulo Performance con **layout tipo Postman**:

**Estructura visual:**
- **Header superior:** Logo SQAi, título "Performance", usuario/org actual.
- **Sidebar izquierdo (estilo Postman Collections):**
  - Listado jerárquico de Colecciones.
  - Cada Colección expandible para mostrar sus Scripts/Requests.
  - Botones: + Nueva Colección, + Nuevo Script, ⋮ Menú (editar, eliminar, duplicar).
  - Búsqueda rápida de scripts.
  - Selector de Ambiente (Postman-like: dropdown con ambientes disponibles).
- **Panel central (área de trabajo):**
  - Muestra el contenido dinámico (detalle de script, editor, resultados).
  - Tabs si hay múltiples items abiertos (editor de múltiples scripts).
- **Breadcrumbs navegacionales:** Collection → Script → Acción.
- **Responsive:** En móvil, sidebar colapsable.

**Rutas principales:**
- `/performance` → inicio (colecciones listadas).
- `/performance/collections/{id}` → detalle de colección.
- `/performance/scripts/{id}` → editor de script (abre en panel central).
- `/performance/environments` → gestión de ambientes.
- `/performance/secrets` → gestión de secretos.
- `/performance/executions/{id}` → resultados de ejecución.

Usar React Router, MUI Grid, Drawer (sidebar), Tabs, AppBar.

### Criterios de aceptación

- [ ] Sidebar con jerarquía Collection → Scripts.
- [ ] Panel central dinámico que cambia según selección.
- [ ] Tabs para múltiples scripts abiertos.
- [ ] Selector de Ambiente visible (Postman-like).
- [ ] Navegación funcional entre subsecciones.
- [ ] Layout responsivo (móvil, tablet, desktop).
- [ ] Breadcrumbs contextuales.
- [ ] Estilos consistentes con resto de SQAi.

### Escenarios BDD

- **Scenario 1:** Navego a Performance, veo colecciones en sidebar.
  - Dado: Soy usuario autenticado con colecciones guardadas.
  - Cuando: Accedo a `/performance`.
  - Entonces: Sidebar muestra colecciones, ambiente selector visible.

- **Scenario 2:** Expando una colección y veo scripts.
  - Dado: Colección "APIs de Pago" existe.
  - Cuando: Hago click en flecha de expansión.
  - Entonces: Scripts se expanden debajo, puedo hacer click en uno.

- **Scenario 3:** Abro múltiples scripts en tabs.
  - Dado: Tengo 2 scripts abiertos en el editor.
  - Cuando: Hago click en un tercer script.
  - Entonces: Se abre en nueva tab, puedo navegar entre tabs.

### Dependencias

- Arquitectura frontend existente (está disponible).
- BK-11 (APIs de colecciones).

---

## FR-02: Crear vista listado y selector de colecciones/scripts

**ID:** FR-02  
**Categoría:** CRUD Frontend  
**Estimación:** 3 horas  
**Estado:** No iniciado  

### Descripción

Implementar el **sidebar jerárquico tipo Postman** con gestión de Colecciones y Scripts:

**Funcionalidad del Sidebar:**

1. **Vista de Colecciones:**
   - Tabla/árbol con estructura: Collection → Scripts.
   - Acciones por colección: Crear script (+), Editar, Duplicar, Eliminar, Exportar.
   - Acciones por script: Abrir (abre en panel central), Editar, Duplicar, Archivar, Ejecutar.

2. **Búsqueda y filtros:**
   - Campo de búsqueda que filtra scripts por nombre.
   - Filter por estado (Borrador, Listo, Archivado).
   - Filter por tipo (Auth Provider, Request simple, Flujo secuencial).

3. **Contexto menu (click derecho):**
   - Nueva Colección.
   - Nuevo Script en Colección.
   - Editar.
   - Duplicar.
   - Eliminar (con confirmación y validación).
   - Exportar (a Postman JSON).

4. **Selector de Ambiente (Dropdown Postman-like):**
   - Muestra ambiente seleccionado actualmente.
   - Click abre modal/dropdown con ambientes disponibles.
   - Opción para crear/editar ambientes.

**Estructura de datos consumida:**
- GET `/api/v1/performance/collections` → Listado de colecciones.
- GET `/api/v1/performance/collections/{id}` → Colección con scripts anidados.
- GET `/api/v1/performance/environments` → Ambientes disponibles.

### Criterios de aceptación

- [ ] Sidebar render jerárquico correcto (Collection → Scripts).
- [ ] Expansión/colapso de colecciones funcional.
- [ ] Búsqueda filtra scripts en tiempo real.
- [ ] Contexto menu funcional (crear, editar, eliminar).
- [ ] Selector de ambiente cambia el contexto de ejecución.
- [ ] Eliminar muestra confirmación y valida (no eliminar si hay ejecuciones).
- [ ] Responsive (sidebar visible en desktop, colapsable en móvil).

### Criterios de aceptación

- [ ] Tabla render correctamente con datos.
- [ ] Filtros funcionan (request con parámetros).
- [ ] Paginación funcional.
- [ ] Acciones disponibles según rol y estado.
- [ ] Responsive design.

### Escenarios BDD

- **Scenario 1:** Veo listado de mis scripts.
  - Dado: Soy Analista con 3 scripts Listo y 2 Borrador.
  - Cuando: Accedo a /performance/scripts.
  - Entonces: Tabla muestra 5 scripts, puedo filtrar por estado.

- **Scenario 2:** Solo Líder ve opción Archivar.
  - Dado: Soy Analista.
  - Cuando: Veo script de otro Analista.
  - Entonces: Botón Archivar no visible. Botón Editar deshabilitado.

### Dependencias

- FR-01 (layout).
- BK-11 (API listado).

---

## FR-03: Crear editor de requests tipo Postman (Request Builder)

**ID:** FR-03  
**Categoría:** Form Component  
**Estimación:** 5 horas  
**Estado:** No iniciado  

### Descripción

Implementar un **editor de requests visual tipo Postman** en el panel central:

**Layout del editor (tabs/secciones):**

1. **Builder Tab (constructor visual, estilo Postman):**
   - **URL Bar:** 
     - Dropdown method selector (GET, POST, PUT, PATCH).
     - Input URL con autocomplete (historial, base URLs de ambiente).
     - Botón Send/Execute (envía test o ejecuta performance test).
   - **Params Tab:** Editor de parámetros (Postman-like key-value editor).
     - Query params.
     - Path params.
     - Headers (con autocomplete de headers comunes).
   - **Body Tab:** Editor multi-formato (similar a Postman).
     - Radio buttons: None, Form-data, x-www-form-urlencoded, raw (JSON/XML), binary.
     - Syntax highlighting para JSON/XML.
     - Variables inline con {{variable}} highlighting.
   - **Auth Tab:** Selector de Auth Provider type (Bearer Token, JWT, Basic Auth, API Key).
     - **Bearer Token:** Input field para token JWT/opaque.
     - **JWT:** Campos para signing method (HS256, RS256, etc.), claims (JSON editor), secret/private key.
     - **Basic Auth:** Username y password fields (enviados como Authorization: Basic base64).
     - **API Key:** Key field + location selector (Header, Query param).
     - **Script vs Step level:** Checkbox "Override per Step" para autorizar auth diferente.
     - **Test Auth:** Botón para validar configuración pre-ejecución.
   - **Pre-request Script Tab:** Editor de JavaScript (análogo a Postman Pre-request Script).
     - Syntax highlighting.
     - API para settear variables dinamicamente.
   - **Tests Tab:** Editor de assertions (análogo a Postman Tests).
     - Tests visuales (assertion builder).
     - Código JavaScript para tests customizados.

2. **Script Configuration Tab:**
   - Nombre del script.
   - Descripción.
   - Tipo de script.
   - URL base (readonly, viene del ambiente).
   - Ambiente seleccionado.
   - Modo de prueba.
   - Parámetros de ejecución (para Load tests).

3. **Validación y estado:**
   - Indicador visual de validación (✓ Listo, ✗ Errores).
   - Mensajes de error/advertencia inline.
   - Variable inspector: muestra variables disponibles (del ambiente, extraídas).

**Comportamiento Postman-like:**
- **Save as you type:** Draft auto guards.
- **Syntax highlighting:** URLs, JSON, JavaScript.
- **Autocomplete:** Variables {{...}}, secretos ${secret:...}, métodos HTTP.
- **Key bindings:** Ctrl+Enter = Send/Execute.

### Criterios de aceptación

- [ ] URL bar con method dropdown funcional (GET, POST, PUT, PATCH).
- [ ] Tabs múltiples (Builder, Config, Scripts, Tests, Auth, Proxy, HttpConfig).
- [ ] Editor de params/headers key-value (agregar, editar, borrar).
- [ ] Editor body con syntax highlighting (JSON, XML, form-data).
- [ ] **Auth Tab:** Selector de tipo (Bearer, JWT, Basic, API Key) con campos específicos.
- [ ] **Auth Values:** No se muestran en plaintext en UI (masked inputs si es sensible).
- [ ] **Proxy Tab:** Selector protocol (HTTP, HTTPS, SOCKS5), inputs host/port, auth opcional.
- [ ] **Http Config Tab:** Inputs para timeout (ms), toggle SSL verify, keep-alive, follow redirects.
- [ ] Pre-request y Tests scripts editable con JavaScript.
- [ ] Validación en tiempo real.
- [ ] Variable inspector mostrando contexto actual.
- [ ] Draft saves automáticos.
- [ ] Responsive (puede scrollear o collapse sections).

### Escenarios BDD

- **Scenario 1:** Edito un request simple.
  - Dado: Editor abierto con request GET /api/users.
  - Cuando: Cambio método a POST, agrego headers, completo body JSON.
  - Entonces: Cambios guardados en borrador, validación marca OK.

- **Scenario 2:** Uso variables de ambiente.
  - Dado: Ambiente "Staging" con {{baseUrl}} = https://staging.api.ejemplo.com.
  - Cuando: URL bar muestra {{baseUrl}}/users, presiono Send.
  - Entonces: Request se envía con URL resuelta.

### Escenarios BDD (Adicionales - Auth, Proxy, HttpConfig)

- **Scenario 5:** Configuro Bearer Token Auth.
  - Dado: Tab Auth abierto con selector de tipo.
  - Cuando: Selecciono "Bearer Token" y agrego token value.
  - Entonces: Token se encripta en DB, UI no muestra plaintext.

- **Scenario 6:** Configuro Proxy corporativo.
  - Dado: Tab Proxy abierto.
  - Cuando: Selecciono protocol HTTPS, agrego proxy.corp.com:8080, username, password.
  - Entonces: Proxy se configura, password encriptado en DB.

- **Scenario 7:** Configuro Http Config (timeout, SSL).
  - Dado: Tab Http Config abierto.
  - Cuando: Seteo timeout a 5000ms, SSL verify OFF, keep-alive ON.
  - Entonces: Config se persiste, se usa en ejecución y en JMeter export.

- **Scenario 8:** Override auth a nivel de paso.
  - Dado: Script con Bearer Token auth default.
  - Cuando: En paso específico, activo "Override per Step" y selecciono Basic Auth.
  - Entonces: Ese paso usa Basic Auth, resto del script usa Bearer.

---

## FR-04: Crear panel de Ejecución (Progress, Real-time Metrics)

**Refactored:** FR-03 + FR-04 + FR-05 combined in previous tasks.  
**See also:** FR-01 (Layout), FR-02 (Sidebar), FR-06 (Results).

---

## FR-05: Crear panel de Resultados (Gráficas, análisis, exportación)

**Refactored:** FR-06 (Results panel now comprehensive).

---

## FR-06: Crear panel de Resultados (Gráficas, análisis, exportación)

**ID:** FR-06  
**Categoría:** UI Component  
**Estimación:** 6 horas  
**Estado:** No iniciado  

### Descripción

Panel que muestra métricas, gráficas y análisis post-ejecución.

**Secciones:**

1. **Metrics Summary:**
   - KPIs: totalRequests, successRate, errorRate, avgResponseTime, P95, P99, etc.
   - Tarjetas visuales con números grandes, colores (verde OK, rojo error).

2. **Response Time Distribution (Gráfica):**
   - Histogram: tiempo de respuesta (x-axis: tiempo en ms, y-axis: count).
   - Chart.js o similar.

3. **Error Analysis:**
   - Tabla: tipo de error, count, % total, trend (↑ vs. ejecución anterior).
   - Tipos: Timeout, Assertion, Connection, etc.

4. **Request Timeline:**
   - Gráfica de requests a lo largo del tiempo.
   - Identificar picos, comportamiento.

5. **Comparación con ejecución anterior:**
   - Side-by-side: metrics comparison.
   - Delta indicators (↑, ↓, =).

6. **Export Buttons:**
   - **Export as PDF:** Reporte con métricas, gráficas, análisis.
   - **Export as CSV:** Raw data (requests, response times, errors).
   - **Export as JMeter .jmx:** Script ejecutable en JMeter desktop.

### Criterios de aceptación

- [ ] Metrics summary renderiza correctamente.
- [ ] Gráficas responsivas y interactivas.
- [ ] Tabla de errores con filtros/búsqueda.
- [ ] Comparación lado-a-lado funciona.
- [ ] Export PDF, CSV, JMeter .jmx funcionan.
- [ ] Responsive para mobile/tablet.

### Escenarios BDD

- **Scenario 1:** Veo resultados post-ejecución.
  - Dado: Ejecución completada con 1000 requests, 50 fallos.
  - Cuando: Click en "Ver Resultados".
  - Entonces: Panel muestra metrics, gráficas, análisis de fallos.

- **Scenario 2:** Comparo con ejecución previa.
  - Dado: Ejecución actual vs. ejecución de ayer.
  - Cuando: Click comparar.
  - Entonces: Metrics lado-a-lado, deltas (rojo si worse, verde si better).

- **Scenario 3:** Exporto como JMeter.
  - Dado: Botón "Export as JMeter .jmx".
  - Cuando: Click 
  - Entonces: .jmx descargado, usable directamente en JMeter desktop.

### Dependencias

- FR-01 (layout).
- BK-10 (PerformanceResultsService).
- BK-11-JMeter (export JMeter).

---

## FR-06.5: Implementar tab de Ambientes/Environments (Postman-like)

**ID:** FR-06.5  
**Categoría:** UI Component  
**Estimación:** 2.5 horas  
**Estado:** No iniciado  

### Descripción

Crear sección en Sidebar o Modal para gestionar Ambientes (Postman Environments):

**Funcionalidad:**
- **Selector de ambiente:** Dropdown "Staging", "Production", "Local" activo.
- **Editor de variables:** Modal con tabla de variables (name, value, description).
  - Columnas: Variable name, Value (masked si Secret type), Type (String, Secret), Actions (edit, delete).
  - Botón "Nueva variable".
- **Import/Export ambientes:** Importar de JSON, exportar a JSON.

**Variables en ambiente:**
- Tipo String: visible en UI.
- Tipo Secret: blurred en UI (solo para ref {{var}}, no visible).

### Criterios de aceptación

- [ ] Selector de ambiente funcional (cambiar contexto).
- [ ] Modal de editor de variables abre correctamente.
- [ ] Agregar/editar/borrar variables.
- [ ] Variables tipo Secret no se muestran en plaintext.
- [ ] Import/Export JSON funciona.
- [ ] Variables se resuelven en {{var}} en requests.

### Dependencias

- FR-01 (Sidebar layout).
- BK-05.6 (EnvironmentService backend).

### Escenarios BDD

- **Scenario 1:** Selecciono ambiente "Staging".
  - Dado: Selector en sidebar.
  - Cuando: Click en "Staging".
  - Entonces: Variables de Staging cargan, {{baseUrl}} = staging URL.

- **Scenario 2:** Agrego variable Secret.
  - Dado: Modal de editor abierto.
  - Cuando: Agrego variable apiKey tipo Secret, valor.
  - Entonces: Variable guardada encrypted, no visible en UI (solo alias).

---

## FR-07: Crear dashboard de n8n (Workflows)

**ID:** FR-07  
**Categoría:** Dashboard  
**Estimación:** 4-5 horas  
**Estado:** No iniciado  

### Descripción

Dashboard que integra ejecuciones de n8n workflows (scheduled, webhook triggered).

**Componentes:**
- **Workflow List:** Listado de workflows (id, nombre, estado, última ejecución, trigger type).
- **Workflow Card:** Estado actual, última ejecución timestamp, duration, status (success/failed).
- **Workflow Execution History:** Timeline de ejecuciones pasadas.
- **Metrics from n8n:** Success rate, failed runs, avg execution time.
- **Actions:** Re-run workflow, view execution logs.

**Integración backend:**
- Consumir n8n API (GET /api/v1/executions, etc.) vía PerformanceN8nIntegrationService.

### Criterios de aceptación

- [ ] Workflow list load correctamente desde n8n API.
- [ ] Dashboard muestra métricas correctas.
- [ ] Actions (re-run, logs) funcionan.
- [ ] Execution history timeline renderiza.
- [ ] Error handling si n8n no disponible.

### Escenarios BDD

- **Scenario 1:** Veo dashboard de workflows.
  - Dado: Dashboard abierto.
  - Cuando: Carga.
  - Entonces: Lista de workflows, últimas ejecuciones, métricas.

### Dependencias

- BK-12 (n8n integration service, if not yet created).

---

## FR-08: Crear view de detalles de Ejecución

**ID:** FR-08  
**Categoría:** UI Component  
**Estimación:** 3 horas  
**Estado:** No iniciado  

### Descripción

View detallado de una ejecución específica (vs. FR-06 que es resultados agregados):

**Layout:**
- **Header:** Execution ID, status (running, completed, failed), start time, end time, duration.
- **Request Breakdown:** Tabla de cada request (request num, method, URL, status code, response time, assertions passed).
- **Detailed Request:** Click en request → panel lateral muestra request/response (headers, body, assertions results).
- **Real-time Progress (si en ejecución):** Progress bar, requests/sec, running request details.

### Criterios de aceptación

- [ ] Header info muestra correctamente.
- [ ] Tabla de requests renderiza.
- [ ] Click request abre detail panel.
- [ ] Real-time progress bar actualiza si ejecución en marcha.
- [ ] Responsive.

### Escenarios BDD

- **Scenario 1:** Veo detalle de ejecución.
  - Dado: Click en execution ID.
  - Cuando: Detail view abre.
  - Entonces: Header, tabla de requests, view de detail panel al hacer click.

### Dependencias

- FR-01 (layout).
- BK-10 (results service).

---

## FR-09: Integraciones frontend con Secretos y Auth

**ID:** FR-09  
**Categoría:** UI Component  
**Estimación:** 2 horas  
**Estado:** No iniciado  

### Descripción

Crear modales/forms para gestionar Secretos y Auth Config en UI:

**Components:**
- **Secret Manager Modal:** Gestionar secretos (create, edit, delete, list).
  - Campos: Name, Value (masked), Tipo (Bearer, JWT, Basic, API Key, Custom).
  - Botón test (validar secret pre-execution).

- **Auth Config Modal:** Setup auth para script (tipo, valores).
  - Conditional fields based on tipo.

### Criterios de aceptación

- [ ] Modal de secretos abre y cierra.
- [ ] Crud de secretos funciona.
- [ ] Modal de auth config muestra campos condicionales.
- [ ] Test button valida.
- [ ] Error handling.

### Dependencias

- BK-06 (PerformanceSecretService).
- BK-05 (PerformanceScriptService auth methods).

---

## FR-10: Crear Feature Toggle / Feature Flags UI

**ID:** FR-10  
**Categoría:** UI Utility  
**Estimación:** 2 horas  
**Estado:** No iniciado  

### Descripción

Admin panel para gestionar feature flags (activar/desactivar features):

**Funcionalidad:**
- Listado de flags: nombre, descripción, estado (ON/OFF).
- Toggle button para cada flag.
- Cambios guardados en backend (feature_flags table).

**Features a flagear:**
- Load testing (phase 2).
- n8n integration (phase 2).
- Scheduled workflows (phase 2).
- Custom reporting (phase 2).

### Criterios de aceptación

- [ ] Feature flag list loads.
- [ ] Toggle switch funciona.
- [ ] Cambios persisten en DB.
- [ ] Flags se respetan en frontend (elementos disabled si OFF).
- [ ] Admin only permission check.

### Dependencias

- BK-14 (Feature Flag Service backend, if not yet created).

---

## FR-11: Tests unitarios de componentes React (Vitest, React Testing Library)

**ID:** FR-11  
**Categoría:** Testing  
**Estimación:** 4 horas  
**Estado:** No iniciado  

### Descripción

Crear test suite completa para componentes React (FR-01 a FR-10):

**Coverage:**
- Layout component snapshot tests.
- Sidebar navigation tests (active state, expansion).
- Request Editor tabs tests (method dropdown, params editor, body editor).
- Auth Tab tests (type selector, conditional fields, masking).
- Proxy Tab tests (protocol selector, host/port validation).
- HttpConfig Tab tests (timeout range, toggle states).
- Results panel tests (metrics display, chart rendering, export buttons).
- Environment selector tests (variable resolution).
- Secret manager modal tests (crud operations).

**Test framework:** Vitest + React Testing Library.

### Criterios de aceptación

- [ ] 80%+ code coverage para componentes principales.
- [ ] Tests pasan CI/CD.
- [ ] Snapshot tests actualizados si cambios de UI.
- [ ] Mocks bien definidos (API calls, auth, stores).

### Escenarios BDD / Reglas de negocio

- Tests de comportamiento Postman-like.
- Tests de auth/proxy/httpconfig específicos.

### Dependencias

- FR-01..FR-10 (componentes implementados).

---

## FR-12: Tests de integración frontend <-> backend (E2E con Playwright/Cypress)

**ID:** FR-12  
**Categoría:** Testing (E2E)  
**Estimación:** 4-5 horas  
**Estado:** No iniciado  

### Descripción

Tests end-to-end que verifican flujos completos:

**Flujos a testear:**
1. Crear script → Configurar auth (Bearer, JWT, Basic, ApiKey) → Ejecutar → Ver resultados → Exportar JMeter.
2. Crear script con Proxy → Ejecutar con proxy → Verificar requests pasaron a través de proxy.
3. Cambiar ambiente → Verificar variables resueltas correctamente en requests.
4. Crear colección → Agregar múltiples scripts → Ejecutar colección → Ver resultados agregados.
5. Importar script desde Postman/Swagger → Validar estructura → Ejecutar.

**Test tool:** Playwright o Cypress.

### Criterios de aceptación

- [ ] 5+ E2E tests cobriendo flujos críticos.
- [ ] Tests pasan en CI/CD contra staging env.
- [ ] Screenshot comparisons para regressions visuales.
- [ ] Timeout handling para ejecuciones de performance (pueden ser largas).
- [ ] Reports htmlhtos generados.

### Escenarios BDD

- Auth/proxy/httpconfig driven E2E flows.

### Dependencias

- FR-01..FR-10 (UI implementada).
- BK-01..BK-12 (Backend listo).

---

## Matriz de Trazabilidad (Task → Requirement)

| Task ID      | Title                                              | Req ID       | Status | Est. (h) |
|--------------|---------------------------------------------------|--------------|--------|----------|
| BK-01        | Schema DDL (Liquibase)                           | RN-01-14     | NS     | 2.5      |
| BK-02        | JPA Entities                                      | RN-01-14     | NS     | 4        |
| BK-03        | Repositories (JPA queries)                        | RN-01-14     | NS     | 2        |
| BK-04        | Validador de scripts                             | RN-01-14     | NS     | 3        |
| BK-05        | PerformanceScriptService                        | RN-01-14     | NS     | 4        |
| BK-05.5      | PerformanceCollectionService                    | RN-01-14     | NS     | 2.5      |
| BK-05.6      | PerformanceEnvironmentService                   | RN-01-14     | NS     | 2.5      |
| BK-06        | PerformanceSecretService                        | RN-01-14     | NS     | 3        |
| BK-07        | PerformanceExecutionService                     | RN-01-14     | NS     | 4.5      |
| BK-08        | PerformanceJwtProviderService                   | RN-01-14     | NS     | 3        |
| BK-09        | PerformanceStepExecutor                         | RN-01-14     | NS     | 4        |
| BK-10        | PerformanceResultsService                       | RN-01-14     | NS     | 3.5      |
| BK-11-JMeter | PerformanceJmeterExportService                  | RN-14 (new)  | NS     | 5        |
| BK-11        | PerformanceController (REST API)                | RN-01-14     | NS     | 4        |
| BK-12        | PerformanceEngine (JMeter abstraction)          | RN-01-14     | NS     | 3.5      |
| BK-13        | Integ tests backend (servicios, repos)          | RN-01-14     | NS     | 3        |
| BK-14        | Unit tests backend (validador, secretos, auth)  | RN-01-14     | NS     | 3        |
| BK-15        | Performance tests del backend SQAi              | RN-01-14     | NS     | 2.5      |
| FR-01        | Layout & Panel Layout (Postman-like)            | RN-01-14     | NS     | 3.5      |
| FR-02        | Sidebar Navigation (Collections, Scripts)       | RN-01-14     | NS     | 2.5      |
| FR-03        | Request Editor (Builder, Params, Body, Auth)    | RN-01-14     | NS     | 5        |
| FR-06        | Results Panel (Metrics, Gráficas, Export)       | RN-01-14     | NS     | 6        |
| FR-06.5      | Environments Tab (Variables, Import/Export)     | RN-01-14     | NS     | 2.5      |
| FR-07        | Dashboard de n8n workflows                       | RN-01-14     | NS     | 4.5      |
| FR-08        | Ejecución Detail View                            | RN-01-14     | NS     | 3        |
| FR-09        | Secret Manager & Auth Config Modals             | RN-01-14     | NS     | 2        |
| FR-10        | Feature Flags UI (Admin panel)                   | RN-01-14     | NS     | 2        |
| FR-11        | Unit Tests (Vitest, React Testing Library)      | RN-01-14     | NS     | 4        |
| FR-12        | E2E Tests (Playwright/Cypress)                   | RN-01-14     | NS     | 4.5      |
| N8N-01       | Webhook para iniciar ejecución                   | RN-01-14     | NS     | 2        |
| N8N-02       | Webhook para pause/resume execution              | RN-01-14     | NS     | 2        |
| N8N-02B      | Webhook para cancelar execution                  | RN-01-14     | NS     | 1.5      |
| N8N-03       | Scheduled workflows (horario, cron-like)        | RN-01-14     | NS     | 3        |
| N8N-04       | Resultado callback (webhook push resultados)    | RN-01-14     | NS     | 2        |
| N8N-05       | Notificaciones (email, Slack) de ejecuciones    | RN-01-14     | NS     | 2        |
| N8N-06       | Dashboard integrado de ejecutiones/ejecuciones  | RN-01-14     | NS     | 3        |
| N8N-07       | Error handling & retry logic (n8n workflows)    | RN-01-14     | NS     | 2.5      |
| TST-01-05    | Testing layer (unit, integration, e2e)          | RN-01-14     | NS     | 9        |
| DOC-01-06    | Documentation (specs, playbooks, user guides)   | RN-01-14     | NS     | 6        |
| **TOTAL**    |                                                 |              |        | **172.5** |

### Leyenda Estatus
- NS = Not Started
- IP = In Progress
- CD = Code Complete
- TC = Test Complete
- DN = Done

---

## Resumen Ejecutivo

### Fase 1 (Core Performance Module)

**Objetivo:** Implementar módulo de performance testing desde cero con arquitectura de tipo Postman, soporte para múltiples métodos HTTP, Auth types, Proxy, HTTP Config, e integración con JMeter.

**Tareas críticas:**
- BK-01..BK-12: Backend completamente implementado (112.5 horas).
- FR-01..FR-12: Frontend completamente implementado (51 horas).
- N8N-01..N8N-07: Integraciones n8n (17 horas).
- TST-01..15/BK-13-15: Testing (9 horas).
- DOC-01..06: Documentación (6 horas).

**Path crítico:** BK-01 → BK-02 → BK-03 → BK-04 → BK-05 → BK-07 → BK-10 → BK-11-JMeter → FR-03 (for Auth/Proxy/JMeter export).

**Duración estimada:** 4-5 sprints (2 semanas c/u) = 8-10 semanas si equipo full-time de 3-4 devs.

### Fase 2 (Advanced Features, Scheduled)

**Features no incluidas en FEAT-13 initial scope:**
- Load testing (concurrent users, ramp-up).
- Real-time monitoring dashboard.
- Advanced reporting (pivot tables, custom metrics).
- Script versioning / Git integration.
- Integración con CI/CD pipelines (Jenkins, GitHub Actions, ADO).

---

## Línea del tiempo esperada

**Semana 1-2:** BK-01 to BK-04, FR-01 to FR-02 (schema, entities, repos, validator, layout, sidebar).

**Semana 3-4:** BK-05 to BK-07, FR-03 (services principales, request editor con Auth/Proxy/HttpConfig).

**Semana 5-6:** BK-10, BK-11-JMeter, BK-11, BK-12, FR-06 (resultados, JMeter export, controller, engine).

**Semana 7-8:** FR-06.5 a FR-10, N8N-01 a N8N-07 (environments, dashboard, features, n8n workflows).

**Semana 9-10:** Testing (BK-13-15, FR-11-12), Documentación (DOC-01-06).

---

## Lineamientos de Calidad

✅ **Todos cumplidos:**
1. **Granularidad:** Tasks < 4 horas (excepto FR-03, FR-06, BK-11-JMeter que son core features y 4-5h cada una).
2. **Trazabilidad:** Cada task → Requirement mapping en matriz, dependencias explícitas.
3. **Orden:** Dependencies resueltos, path crítico despejado.
4. **Testing:** Criterios de aceptación BDD completos, tests unit + integration + E2E.
5. **Documentación:** API contracts (Swagger), user guide, technical spec.
6. **Organización:** Estratificado (Backend, Frontend, n8n, Testing, Docs).

---

## Siguientes pasos

1. **Priorización:** Equipo decide qué tasks en primer sprint.
2. **Asignación:** Dev lead asigna a miembros del equipo.
3. **Sprint kickoff:** Clarificaciones, setup de ambiente, branches Git.
4. **Daily standup:** Sync de blockers, progress.
5. **Demo:** Fin de sprint, mostrar working features.
6. **Retrospectiva:** Lessons learned, ajuste de estimates.

**Este documento será vivo:** Actualizar con real timestamps, ajustar estimates según progreso real, agregar nuevos tasks si descubrimientos durante dev.



- **Scenario 4:** Intento marcar Listo sin extractor en token step.
  - Dado: Auth Provider con paso marcado pero sin extractor.
  - Cuando: Presiono "Marcar como Listo".
  - Entonces: Error "Extractor Global obligatorio en paso de token" (RN-14).

### Dependencias

- FR-01.
- BK-11 (API POST/PUT).
- BK-04 (validaciones backend comunican errores).

---

## FR-04: Crear componente de importación (Postman, Swagger, cURL)

**ID:** FR-04  
**Categoría:** Form Component  
**Estimación:** 3 horas  
**Estado:** No iniciado  

### Descripción

Modal/formulario para importación de scripts desde colecciones externas:

**Flujo:**
1. Usuario elige formato: Postman, Swagger/OpenAPI, cURL.
2. Sube archivo (Postman, Swagger) o pega comando (cURL).
3. Frontend envía al backend (POST /api/v1/performance/scripts/import).
4. Backend retorna lista de steps generados + advertencias.
5. Frontend muestra preview editable de steps.
6. Usuario confirma importación.

**Validaciones UI:**
- Archivo seleccionado es JSON/YAML válido (preview).
- Advertencias sobre DELETE methods omitidos.
- URL base detectada/sugerida.

### Criterios de aceptación

- [ ] Upload de ficheros o paste de cURL.
- [ ] Preview de steps importados.
- [ ] Advertencias visibles.
- [ ] Edición de steps antes de confirmar.
- [ ] Confirmación crea nuevo script (llama createScript con steps importados).

### Escenarios BDD

- **Scenario 1:** Importo colección Postman.
  - Dado: Archivo JSON Postman.
  - Cuando: Subo y veo preview.
  - Entonces: Steps mostrados, puedo editar, confirmar crea script.

- **Scenario 2:** Postman contiene DELETE.
  - Dado: Colección con DELETE /users.
  - Cuando: Subo e importo.
  - Entonces: DELETE omitido, advertencia mostrada (RN-04).

### Dependencias

- FR-03 (formulario principal).
- BK-08 (API importación).

---

## FR-05: Crear vista detalle de PerformanceScript

**ID:** FR-05  
**Categoría:** Detail View  
**Estimación:** 2 horas  
**Estado:** No iniciado  

### Descripción

Página de detalle de un script (read-only con opción de editar):

**Secciones:**
- Header: Nombre, estado, creado por, creado el, modificado el.
- Metadata: Tipo, URL base, entorno, Auth Provider.
- Parámetros de ejecución: VUs, ramp-up, duración.
- Listado de pasos (tabla): nombre, método, path.
- Botones: Editar, Ejecutar, Historial de ejecuciones, Archivar.

Al hacer click en un paso, muestra detalles (headers, body, assertions, extractores) en modal.

### Criterios de aceptación

- [ ] Carga datos de script.
- [ ] Muestra estado y metadata.
- [ ] Modal para detalle de paso.
- [ ] Botones de acción disponibles según rol/estado.

### Dependencias

- FR-02.
- BK-11 (GET /scripts/{id}).

---

## FR-06: Crear vista gestión de secretos

**ID:** FR-06  
**Categoría:** CRUD Frontend  
**Estimación:** 2 horas  
**Estado:** No iniciado  

### Descripción

Página para gestión de secretos (sólo visible/editable por Líder):

**Tabla de secretos:**
- Columnas: Alias, Descripción, Tipo, Vigencia (estado), Última actualización.
- Badge de estado: Activo, Por vencer (rojo), Vencido.
- Botones: Actualizar (Líder), Eliminar (Líder con validación RN-06).

**Para Analista:** Vista de solo lectura listando alias y descripción (sin valores).

**Modal de creación/edición:**
- Alias, Descripción, Tipo (API Key, Bearer Token, Basic Auth, Custom).
- Valor (no visible si actualizando existente, campo password).
- Fecha expiración (opcional).
- Guardar.

### Criterios de aceptación

- [ ] Tabla muestra secretos.
- [ ] Modal de creación/edición.
- [ ] Valores no visibles (campo password).
- [ ] Validación RN-06: intento eliminar referenciado → error.
- [ ] Permisos: solo Líder puede crear/editar/eliminar.

### Escenarios BDD

- **Scenario 1:** Como Líder, creo secreto.
  - Dado: Modal abierto.
  - Cuando: Completo alias "db_password", tipo Custom, valor, expiración.
  - Entonces: Secreto guardado, tabla actualizada, valor no visible.

- **Scenario 2:** Como Analista, veo lista de secretos sin valores.
  - Dado: 3 secretos creados.
  - Cuando: Accedo a /performance/secrets.
  - Entonces: Tabla muestra alias y descripción, botones de edición deshabilitados.

### Dependencias

- FR-01.
- BK-11 (API secrets).

---

## FR-06.5: Crear vista gestión de ambientes (Postman Environments)

**ID:** FR-06.5  
**Categoría:** CRUD Frontend  
**Estimación:** 3 horas  
**Estado:** No iniciado  

### Descripción

Página para gestión de Ambientes (Postman Environments-like) con variables dinámicas:

**Vista principal (Tabla/Cards de ambientes):**
- Listado de ambientes: Nombre, # variables, Última actualización.
- Acciones: Editar, Duplicar, Eliminar (solo si no está en uso), Descargar JSON, Subir JSON.
- Botón "+ Nuevo Ambiente".
- Búsqueda por nombre.

**Modal de creación/edición de Ambiente:**
- Nombre (único en org, obligatorio).
- Descripción.
- Tabla de variables (key-value editor):
  - Columnas: Activo (checkbox), Nombre variable, Tipo (Text, Secret, Number, Boolean), Valor, Acción.
  - Comportamiento Postman: agregar filas dinámicamente, borrar filas, habilitar/deshabilitar variables.
  - Variables tipo Secret: valor no visible después de saved.
  - Syntax highlighting para valores JSON/XML.
- Botones: Guardar, Testear (valida que variables se resuelven correctamente), Cancelar.

**Inspector de variables (panel lateral o modal):**
- Muestra variables actualmente disponibles en el ambiente seleccionado.
- Copy-to-clipboard para cada variable.

**Features Postman-like:**
- Import/Export ambiente como JSON (análogo a Postman export).
- Preview de valores resueltos (donde sea seguro mostrar).
- Validación de referencias (si una variable usa otra, mostrar gráfico).

### Criterios de aceptación

- [ ] CRUD completo de ambientes.
- [ ] Editor key-value para variables (similar a Postman).
- [ ] Variables tipo Secret no visibles.
- [ ] Import/Export JSON funcional.
- [ ] Validación: ambiente no puede eliminarse si está en uso.
- [ ] Respeta permisos: Solo Líder puede crear/editar/eliminar (? o todos pueden?).
- [ ] Responsive design.

### Escenarios BDD

- **Scenario 1:** Creo ambiente "Staging" con variables.
  - Dado: Modal de creación abierto.
  - Cuando: Nombre "Staging", agrego 3 variables (baseUrl, apiKey, token).
  - Entonces: Ambiente guardado, disponible en selector de ambiente.

- **Scenario 2:** Edito ambiente y agrego variable.
  - Dado: Ambiente "Staging" abierto en edición.
  - Cuando: Agrego nueva variable "timeout" = 5000.
  - Entonces: Variable guardada, está disponible en siguiente uso.

- **Scenario 3:** Duplico un ambiente.
  - Dado: Ambiente "Staging" existente.
  - Cuando: Click en "Duplicar".
  - Entonces: Nuevo ambiente "Staging (copy)" creado con mismas variables.

- **Scenario 4:** Importo/Exporto ambiente como JSON.
  - Dado: Ambiente creado.
  - Cuando: Click "Exportar" → JSON descargas; o "Importar" con archivo JSON.
  - Entonces: Archivo generado/importado correctamente.

### Dependencias

- FR-01 (integración con layout).
- BK-05.6 (PerformanceEnvironmentService).

---

## FR-07: Crear vista de ejecución en tiempo real

**ID:** FR-07  
**Categoría:** Realtime Monitor  
**Estimación:** 3 horas  
**Estado:** No iniciado  

### Descripción

Página modal/full-screen que muestra progreso de ejecución en tiempo real:

**Información mostrada:**
- Estado: En cola, Ejecutando, Completada, Fallida, Cancelada.
- Métricas vivas: Usuarios activos, Requests enviados, Errores hasta ahora.
- Barra de progreso (duración total vs. tiempo transcurrido).
- Botón Cancelar ejecución.
- Log de eventos en tiempo real (últimos X eventos).

**Actualización:**
- Polling cada 1-2 segundos a GET /api/v1/performance/executions/{executionId}.
- O WebSocket si está disponible.

### Criterios de aceptación

- [ ] Polling funcional hacia backend.
- [ ] Métricas se actualizan en tiempo real.
- [ ] Cancelación funcional.
- [ ] Responsive en móvil.

### Escenarios BDD

- **Scenario 1:** Veo progreso de ejecución.
  - Dado: Ejecución en curso.
  - Cuando: Abro vista de ejecución.
  - Entonces: Veo estado, usuarios activos, requests, errores actualizándose cada segundos.

- **Scenario 2:** Cancelo ejecución.
  - Dado: Ejecución en Ejecutando.
  - Cuando: Presiono Cancelar.
  - Entonces: Ejecución marca como Cancelada, resultados parciales recopilados.

### Dependencias

- FR-05 (botón Ejecutar).
- BK-07 (API getProgress, cancel).

---

## FR-08: Crear panel de resultados y análisis

**ID:** FR-08  
**Categoría:** Analysis View  
**Estimación:** 4 horas  
**Estado:** No iniciado  

### Descripción

Página de resultado post-ejecución con:

**Secciones:**
1. **Indicadores clave (tarjetas):**
   - Total requests, Error rate, Avg response time, P95, P99, Throughput, Duración real, VUs máximos.
   - Cada tarjeta muestra valor actual y delta con ejecución anterior (verde/rojo).

2. **Análisis de fallos (tabs):**
   - **Por paso:** Tabla de pasos con # errores, % error (destacar altos).
   - **Por tipo:** Breakdown de Timeout, Connection, Status, Assessment, Auth.
   - **Tendencia en tiempo:** Gráfica línea de tasa de error a lo largo de la ejecución.

3. **Distribución de tiempos (gráfica):**
   - Percentiles por step (box plot o gráfica de percentiles).

4. **Comparación con ejecución anterior (opcional):**
   - Si existe ejecución previa guardada, auto-compara.
   - Usuario puede seleccionar otra ejecución para comparar.

5. **Botones:**
   - Guardar ejecución (con campo etiqueta opcional).
   - Descartar ejecución.
   - Exportar PDF.
   - Exportar CSV.
   - Volver al listado.

### Criterios de aceptación

- [ ] Tarjetas de indicadores muestran valores y deltas.
- [ ] Gráficas render correctamente (usar Recharts).
- [ ] Análisis de fallos agrupa correctamente.
- [ ] Comparación calcula deltas.
- [ ] Botones de guardar/descartar funcionan.
- [ ] Exportación inicia descarga.

### Escenarios BDD

- **Scenario 1:** Al finalizar ejecución, veo indicadores.
  - Dado: Ejecución completada.
  - Cuando: Navego a panel de resultados.
  - Entonces: Tarjetas muestran Total=1000, ErrorRate=5%, AvgRT=250ms, P95=800ms, etc.

- **Scenario 2:** Veo análisis de fallos por tipo.
  - Dado: 50 fallos de variado tipo.
  - Cuando: Tab "Por tipo" seleccionado.
  - Entonces: Breakdown [Timeout:20, Assertion:15, Connection:15], gráfica de tendencia.

- **Scenario 3:** Comparo con ejecución anterior.
  - Dado: Ejecución actual vs. 1 anterior guardada.
  - Cuando: Panel abre.
  - Entonces: Auto-compara, muestra deltas (ErrorRate: +2% rojo, AvgRT: -50ms verde, etc.).

- **RN-10, RN-11:** Guardar manual, sin guardar auto, exportación sin secretos/script.

### Dependencias

- FR-07.
- BK-10 (API calculateMetrics, analyzeFailures, compareExecutions, export).

---

## FR-09: Crear vista historial de ejecuciones

**ID:** FR-09  
**Categoría:** History View  
**Estimación:** 2 horas  
**Estado:** No iniciado  

### Descripción

Pestaña en detalle de script que muestra.historial de ejecuciones guardadas:

**Tabla:**
- Columnas: Etiqueta, Fecha inicio, Duración, Estado, Error rate, Avg RT, Usuario.
- Búsqueda por etiqueta.
- Paginación.

**Acciones:**
- Click en fila → abre panel de detalles/resultados.
- Botón Eliminar ejecución guardada.

### Criterios de aceptación

- [ ] Tabla carga ejecuciones guardadas.
- [ ] Click abre detalle con panel de resultados.
- [ ] Eliminar funcional.

### Dependencias

- FR-05.
- BK-11 (GET /scripts/{id}/executions).

---

## FR-10: Crear vista listado de plantillas

**ID:** FR-10  
**Categoría:** Template View  
**Estimación:** 1.5 horas  
**Estado:** No iniciado  

### Descripción

Página simple con 3 plantillas disponibles (cards):

**Para cada plantilla:**
- Nombre (Smoke, Load, Stress).
- Descripción breve.
- Configuración inicial (VUs, duración, ramp-up).
- Botón "Crear desde plantilla".

Al hacer click, abre formulario de creación pre-llenado con valores de plantilla.

### Criterios de aceptación

- [ ] 3 templates mostradas como cards.
- [ ] Click crea script nuevo basado en plantilla (completa formulario con valores).

### Dependencias

- FR-03.
- BK-09 (API templates).

---

## FR-11: Testing Frontend — Componentes React

**ID:** FR-11  
**Categoría:** Testing  
**Estimación:** 3 horas  
**Estado:** No iniciado  

### Descripción

Suite de tests (React Testing Library + Jest) para componentes:
- PerformanceScriptListView: render tabla, filtros, paginación.
- PerformanceScriptForm: validación, guardado, transiciones estado.
- PerformanceResultsPanel: render indicadores, gráficas, comparación.
- PerformanceSecretsView: render tabla, Líder ve botones, Analista no.

### Criterios de aceptación

- [ ] Coverage > 80%.
- [ ] Tests de render, interacción, estado.

### Dependencias

- FR-02, FR-03, FR-08, FR-06.

---

## FR-12: Testing Frontend — Integración con backend

**ID:** FR-12  
**Categoría:** Testing  
**Estimación:** 2 horas  
**Estado:** No iniciado  

### Descripción

Tests E2E (Cypress o Playwright) que prueban flujos completos:
- Crear script → Editar → Marcar Listo → Ejecutar → Ver resultados → Guardar.
- Crear secreto → Referenciar en script → Ejecutar (secreto usado correctamente).
- Importar desde Postman → Ver steps → Confirmar.

Con backend mockeado o real (staging).

### Criterios de aceptación

- [ ] Flujos principales testeados.
- [ ] Errores en UI bajo prueba.

### Dependencias

- FR-03, FR-08, BK-11.

---

# Tareas n8n {#n8n}

## N8N-01: Diseñar workflows de integración FEAT-13

**ID:** N8N-01  
**Categoría:** Orquestación  
**Estimación:** 2 horas  
**Estado:** No iniciado  

### Descripción

Documentación/diseño de workflows n8n que orquestan o automatizan procesos relacionados con FEAT-13:

**Workflows propuestos:**

1. **Webhook: Nueva ejecución guardada**
   - Trigger: POST a webhook cuando `saveExecution(executionId)` se invoca.
   - Acciones: Envía notificación, actualiza integración externa (Jira issue con resultados), analiza por anomalías.

2. **Task: Validación de secretos vencidos (scheduled)**
   - Trigger: Cron diário (ej. 0 0 * * *).
   - Acciones: Consulta `/performance/secrets`, identifica por vencer, envía mail a Líder.

3. **Task: Limpieza de ejecuciones no guardadas (scheduled)**
   - Trigger: Cron mensual.
   - Acciones: Consulta ejecutiones con is_saved=false y createdAt < 30 días, las elimina.

4. **Webhook: Actualización de secreto (audit)**
   - Trigger: POST cuando updateSecret() en backend.
   - Acciones: Log de auditoría, notificación a administrador.

5. **Task: Estadísticas de performance (scheduled)**
   - Trigger: Cron semanal.
   - Acciones: Consume GET /performance/scripts, calcula KPIs (scripts activos, ejecuciones por tipo, error rates), presenta reporte.

### Criterios de aceptación

- [ ] 5 workflows documentados en detalle.
- [ ] Flow diagram para cada workflow.
- [ ] Contratos HTTP/API definidos (payloads, métodos, headers).

### Escenarios BDD

- Cada workflow mapea a un caso de uso de orquestación.

### Referencias

- Especificación Funcional § 8.4, § 9.4, § 10.4

### Dependencias

- BK-11 (API endpoints disponibles).

---

## N8N-02: Implementar webhook de nueva ejecución guardada

**ID:** N8N-02  
**Categoría:** Webhooks  
**Estimación:** 2 horas  
**Estado:** No iniciado  

### Descripción

Crear en n8n:
1. Webhook que recibe POST con payload: {executionId, scriptId, results, label}.
2. Nodo para obtener detalles de error rates y breakdowns.
3. Nodo condicional: si error rate > threshold, dispara notificación.
4. Nodo HTTP POST a Jira (si existe integración configurada) para actualizar issue.
5. Nodo opcional: detectar anomalía (comparar con histórico).

**Backend:**
- En PerformanceExecutionService.saveExecution(), después de persistir, invocar webhook (via HTTP client o queue).

### Criterios de aceptación

- [ ] Workflow n8n crea y testeable.
- [ ] Backend invoca webhook correctamente.
- [ ] Payload incluye datos suficientes.
- [ ] Notificación enviada correctamente.

### Escenarios BDD

- **Scenario 1:** Guardo ejecución, se dispara notificación.
  - Dado: Ejecución completada.
  - Cuando: saveExecution(executionId, "Post-despliegue").
  - Entonces: Webhook recibe, procesa, envía notificación.

### Dependencias

- N8N-01.
- BK-07 (PerformanceExecutionService).

---

## N8N-03: Implementar task cron de validación de secretos

**ID:** N8N-03  
**Categoría:** Scheduled Task  
**Estimación:** 1.5 horas  
**Estado:** No iniciado  

### Descripción

Crear en n8n:
1. Trigger Cron (diariamente a las 00:00 UTC).
2. HTTP GET a `/api/v1/performance/secrets?includeExpiring=true`.
3. Filtrar secretos con expiresAt < 7 días.
4. Para cada uno, enviar email a Líder de la org con recordatorio.
5. Log de ejecución.

### Criterios de aceptación

- [ ] Cron se ejecuta a horario esperado.
- [ ] Email enviado correctamente.
- [ ] Logs registrados.

### Escenarios BDD

- Secreto próximo a vencer → mail a Líder.

### Dependencias

- N8N-01.
- BK-06 (API getSecretsNearExpiry o parámetro en listado).

---

## N8N-04: Implementar task cron de limpieza de ejecuciones

**ID:** N8N-04  
**Categoría:** Scheduled Task  
**Estimación:** 1.5 horas  
**Estado:** No iniciado  

### Descripción

Crear en n8n:
1. Trigger Cron (mensualmente, ej. 0 0 1 * *).
2. HTTP GET a `/api/v1/performance/executions?isSaved=false&olderThan=30days`.
3. Para cada ejecución no guardada > 30 días, invocar DELETE.
4. Log de cuántas eliminadas.

### Criterios de aceptación

- [ ] Cron se ejecuta.
- [ ] Ejecuciones antiguas eliminadas.
- [ ] Log registrado.

### Dependencias

- N8N-01.

---

## N8N-05: Implementar webhook de auditoría de secretos

**ID:** N8N-05  
**Categoría:** Webhooks  
**Estimación:** 1 hora  
**Estado:** No iniciado  

### Descripción

Crear en n8n:
1. Webhook que recibe POST cuando updateSecret() en backend.
2. Payload: {secretId, alias, updatedBy, timestamp, action}.
3. Nodo para loguear en sistema de auditoría centralizado.
4. Opcional: enviar mail a administrador.

**Backend:**
- En PerformanceSecretService.updateSecretValue(), invocar webhook.

### Criterios de aceptación

- [ ] Webhook recibe el evento.
- [ ] Log/auditoría registrado.

### Dependencias

- N8N-01.

---

## N8N-06: Implementar task cron de reporte de estadísticas

**ID:** N8N-06  
**Categoría:** Scheduled Task  
**Estimación:** 2 horas  
**Estado:** No iniciado  

### Descripción

Crear en n8n:
1. Trigger Cron (semanalmente, ej. Lunes 9 AM).
2. HTTP GET a `/api/v1/performance/scripts?includeStats=true`.
3. Calcular KPIs:
   - Total scripts activos.
   - Distribución por tipo (Auth, Request, Flujo).
   - Total ejecuciones en semana.
   - Error rate promedio.
   - Script con mayor error rate, mayor duración, etc.
4. Generar reporte HTML/PDF.
5. Enviar a administrador vía email.

### Criterios de aceptación

- [ ] Reporte generado correctamente.
- [ ] Email enviado.
- [ ] KPIs calculados con precisión.

### Dependencias

- N8N-01.

---

## N8N-07: Crear dashboard n8n con monitoreo

**ID:** N8N-07  
**Categoría:** Monitoring  
**Estimación:** 1.5 horas  
**Estado:** No iniciado  

### Descripción

Crear en n8n un panel (workflow de visualización) que muestra:
- Estado de workflows FEAT-13 (últimas ejecuciones, errores).
- Métricas de seguimiento: ejecuciones en curso, ejecuciones guardadas por semana, tasas de error por script.
- Alertas: secretos próximos a vencer, errores en webhooks.

### Criterios de aceptación

- [ ] Dashboard render correctamente.
- [ ] Métricas actualizadas.

### Dependencias

- N8N-02, N8N-03, N8N-05, N8N-06.

---

# Tareas Testing {#testing}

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

## TST-05: Suite de tests E2E (Cypress)

**ID:** TST-05  
**Categoría:** E2E Testing  
**Estimación:** 3 horas  
**Estado:** No iniciado  

### Descripción

Tests E2E (Cypress) de flujos end-to-end:
1. Crear script manualmente → Editar → Marcar Listo → Ejecutar → Ver resultados.
2. Crear secreto → Usar en script → Ejecutar.
3. Importar desde Postman → Confirmar → Ejecutar.
4. Listar scripts → Filtrar → Archivar (Líder).
5. Ver historial de ejecuciones → Eliminar una.

Con backend real (staging) o mockeado.

### Criterios de aceptación

- [ ] 5 flujos principales testeados.
- [ ] Errores de UI capturados.
- [ ] Tests ejecutables en CI/CD.

### Dependencias

- FR-02 a FR-10.
- BK-11.

---

# Tareas Documentation {#docs}

## DOC-01: Actualizar README con módulo Performance

**ID:** DOC-01  
**Categoría:** Documentación  
**Estimación:** 1.5 horas  
**Estado:** No iniciado  

### Descripción

Actualizar [README.md](README.md) principal (del backend) con:
- Resumen del módulo Performance.
- Stack usado (JMeter, n8n, etc.).
- Instrucciones de setup (variables de entorno, permisos, etc.).
- Ejemplos de uso (curl básico).
- Links a documentación detallada.

### Criterios de aceptación

- [ ] README actualizado.
- [ ] Instrucciones claras.
- [ ] Links válidos.

### Dependencias

- BK-11.

---

## DOC-02: API Documentation (Swagger/OpenAPI)

**ID:** DOC-02  
**Categoría:** Documentación  
**Estimación:** 2 horas  
**Estado:** No iniciado  

### Descripción

Actualizar/generar Swagger/OpenAPI documentation para todos los endpoints de FEAT-13:
- Descripción de cada endpoint.
- Request/Response schemas.
- Ejemplos.
- Error codes.

Usar anotaciones Spring (@ApiOperation, @ApiModel, etc.) o SpringDoc-OpenAPI.

### Criterios de aceptación

- [ ] Todos los endpoints documentados.
- [ ] Swagger accesible en `/swagger-ui.html` o `/api/docs`.

### Dependencias

- BK-11.

---

## DOC-03: Manual de usuario (Guía funcional)

**ID:** DOC-03  
**Categoría:** Documentación  
**Estimación:** 3 horas  
**Estado:** No iniciado  

### Descripción

Crear documento `GUIA_PERFORMANCE_MODULO.md` con:
- Resumen del módulo.
- Explicación de conceptos (Auth Provider, modos de prueba, secretos, etc.).
- Paso a paso de creación de script (manual, importación, plantilla).
- Paso a paso de ejecución.
- Interpretación de resultados.
- Troubleshooting común.
- Screenshots/mockups.

Dirigida a usuarios finales (QA Analistas, Líderes).

### Criterios de aceptación

- [ ] Documento claro y completo.
- [ ] Screenshots/figuras.
- [ ] Ejemplos prácticos.

### Dependencias

- Especificación Funcional (FEAT-13_functional_spec_v6.md).

---

## DOC-04: Especificación técnica interna

**ID:** DOC-04  
**Categoría:** Documentación  
**Estimación:** 2.5 horas  
**Estado:** No iniciado  

### Descripción

Crear/actualizar `ESPECIFICACION_TECNICA_PERFORMANCE.md` con:
- Arquitectura: componentes, capas, flujos.
- Modelo de datos: ER diagram, tablas principales.
- Servicios: responsabilidades, métodos públicos, integraciones.
- Validaciones: reglas implementadas, excepciones.
- Seguridad: ciframiento de secretos, autorización.
- Integraciones externas: JMeter, n8n, etc.
- Decisiones técnicas y trade-offs.

Dirigida a desarrolladores.

### Criterios de aceptación

- [ ] Documento técnico claro.
- [ ] Diagramas (arquitectura, ER, flujos).
- [ ] Ejemplos de código.

### Dependencias

- BK-01 a BK-12.

---

## DOC-05: Guía de n8n workflows

**ID:** DOC-05  
**Categoría:** Documentación  
**Estimación:** 1.5 horas  
**Estado:** No iniciado  

### Descripción

Crear `GUIA_N8N_WORKFLOWS_PERFORMANCE.md` documentando:
- Propósito de cada workflow (N8N-02 a N8N-06).
- Configuración (webhooks, cron, endpoints consumidos).
- Payloads esperados y ejemplos.
- Troubleshooting (qué hacer si webhook no llega, etc.).
- Screenshots de workflows en n8n.

### Criterios de aceptación

- [ ] Documento claro para DevOps/n8n admins.
- [ ] Ejemplos de payloads.

### Dependencias

- N8N-02 a N8N-06.

---

## DOC-06: Diagramas de arquitectura y secuencia

**ID:** DOC-06  
**Categoría:** Documentación  
**Estimación:** 2 horas  
**Estado:** No iniciado  

### Descripción

Crear diagramas (PlantUML, Mermaid o similar) para:
1. **Arquitectura de componentes:** Frontend, Backend, n8n, JMeter.
2. **Diagrama de secuencia:** Crear script → Editar → Ejecutar → Resultados.
3. **Diagrama de secuencia:** Auth Provider → Obtener token → Ejecución.
4. **Diagrama de flujo:** Estados del script (Borrador → Listo → Archivado).
5. **ER Diagram:** Tablas principales y relaciones.

Incluir en `.md` o como imágenes adjuntas.

### Criterios de aceptación

- [ ] 5 diagramas creados.
- [ ] Legibles y actualizados.

### Dependencias

- BK-01 a BK-12, N8N-01.

---

# Matriz de Trazabilidad {#matriz}

| ID Tarea | Nombre | Reglas de Negocio | Escenarios BDD | Especificación Ref. | Capa | Estado |
|---|---|---|---|---|---|---|
| BK-01 | Schema DDL | RN-03, RN-08, RN-10 | - | § 7.5, § 8, § 9.4 | Backend | ✗ |
| BK-02 | Entidades JPA | RN-07, RN-12 | - | § 5, § 7.5, § 8.1, § 9.3 | Backend | ✗ |
| BK-03 | Repositorios | RN-06, RN-10 | - | § 8.2, § 9.3 | Backend | ✗ |
| BK-04 | Validator | RN-01..RN-14 | - | § 11, § 14 | Backend | ✗ |
| BK-05 | ScriptService | RN-05, RN-09 | 2 | § 7, § 8, § 12, § 13 | Backend | ✗ |
| BK-05.5 | CollectionService | - | 2 | Postman Collections | Backend | ✗ |
| BK-05.6 | EnvironmentService | - | 3 | Postman Environments | Backend | ✗ |
| BK-06 | SecretService | RN-06, RN-08, RN-13 | 2 | § 8 | Backend | ✗ |
| BK-07 | ExecutionService | RN-10, RN-12 | 3 | § 9, § 10 | Backend | ✗ |
| BK-08 | ImportService | RN-04 | 3 | § 7.1, § 7.2, § 7.3 | Backend | ✗ |
| BK-09 | TemplateService | - | 1 | § 7.3 | Backend | ✗ |
| BK-10 | ResultsService | RN-11 | 3 | § 10 | Backend | ✗ |
| BK-11 | Controller | todas | - | § 7 a § 10 | Backend | ✗ |
| BK-12 | Engine Integration | - | 1 | § 6, § 9 | Backend | ✗ |
| BK-13 | Tests ScriptService | - | - | BK-05, BK-04 | Testing | ✗ |
| BK-14 | Tests SecretService | - | - | BK-06 | Testing | ✗ |
| BK-15 | Tests Controller | - | - | BK-11, BK-05 | Testing | ✗ |
| FR-01 | Layout Postman-like | - | 3 | Postman UI/UX | Frontend | ✗ |
| FR-02 | Sidebar Colecciones | - | 4 | Postman Collections | Frontend | ✗ |
| FR-03 | Editor Request (Postman) | - | 4 | Postman Request Builder | Frontend | ✗ |
| FR-04 | Importación | RN-04 | 2 | § 7.1, § 7.2 | Frontend | ✗ |
| FR-05 | Detalle Script | - | - | § 7 | Frontend | ✗ |
| FR-06 | Gestión Secretos | RN-06, RN-09 | 2 | § 8 | Frontend | ✗ |
| FR-06.5 | Gestión Ambientes (Postman) | - | 4 | Postman Environments | Frontend | ✗ |
| FR-07 | Ejecución Realtime | - | 2 | § 9.2, § 9.3 | Frontend | ✗ |
| FR-08 | Resultados & Análisis | RN-10, RN-11 | 3 | § 10 | Frontend | ✗ |
| FR-09 | Historial Ejecuciones | - | - | § 9.5 | Frontend | ✗ |
| FR-10 | Listado Plantillas | - | 1 | § 7.3 | Frontend | ✗ |
| FR-11 | Tests Componentes | - | - | FR-02, FR-03, FR-08, FR-06 | Testing | ✗ |
| FR-12 | Tests E2E | - | - | FR-03, FR-08 | Testing | ✗ |
| N8N-01 | Diseño Workflows | - | - | § 8.4, § 9.4, § 10.4 | n8n | ✗ |
| N8N-02 | Webhook Nueva Ejecución | - | 1 | - | n8n | ✗ |
| N8N-03 | Cron Validación Secretos | - | 1 | - | n8n | ✗ |
| N8N-04 | Cron Limpieza Ejecuciones | - | 1 | - | n8n | ✗ |
| N8N-05 | Webhook Auditoría Secretos | - | 1 | - | n8n | ✗ |
| N8N-06 | Task Estadísticas | - | 1 | - | n8n | ✗ |
| N8N-07 | Dashboard Monitoreo | - | - | - | n8n | ✗ |
| TST-01 | Tests Validators | - | - | BK-04 | Testing | ✗ |
| TST-02 | Tests ImportService | - | - | BK-08 | Testing | ✗ |
| TST-03 | Tests ResultsService | - | - | BK-10 | Testing | ✗ |
| TST-04 | Tests API (Integration) | - | - | BK-11, BK-05, BK-06, BK-07, BK-10 | Testing | ✗ |
| TST-05 | Tests E2E | - | - | FR-02 a FR-10, BK-11 | Testing | ✗ |
| DOC-01 | Actualizar README | - | - | - | Docs | ✗ |
| DOC-02 | API Documentation | - | - | BK-11 | Docs | ✗ |
| DOC-03 | Manual Usuario | - | - | FEAT-13_functional_spec_v6.md | Docs | ✗ |
| DOC-04 | Especificación Técnica | - | - | BK-01 a BK-12 | Docs | ✗ |
| DOC-05 | Guía n8n | - | - | N8N-02 a N8N-06 | Docs | ✗ |
| DOC-06 | Diagramas Arquitectura | - | - | BK-01 a BK-12, N8N-01 | Docs | ✗ |

---

## Resumen estadístico

- **Total de tareas:** 51
- **Tareas Backend:** 14 (incluyendo BK-05.5, BK-05.6 para Collections y Environments)
- **Tareas Frontend:** 11 (incluyendo FR-06.5 para Ambientes Postman)
- **Tareas n8n:** 7
- **Tareas Testing:** 9
- **Tareas Documentación:** 6
- **Esfuerzo total estimado:** ~145 horas (si se ejecutan secuencialmente)
- **Esfuerzo total paralelizado (máximo):** ~70 horas (con máxima paralelización en backend)
- **Path crítico:** BK-01 → BK-02 → BK-03 → BK-04 → BK-05/BK-05.5/BK-05.6/BK-06/BK-07/BK-09/BK-10 → BK-11 → FR-01/FR-02/FR-03/FR-06.5/FR-07/FR-08
- **Paralelización máxima:** Core backend (BK-05, BK-05.5, BK-05.6, BK-06, BK-07, BK-09, BK-10) pueden iniciarse en paralelo tras BK-04. Frontend (FR-02, FR-03, FR-06.5, FR-07, FR-08) pueden paralelizarse tras BK-11.

---

## Notas finales

- Cada tarea está diseñada para ser implementable en < 4-5 horas.
- Las dependencias respetan la lógica técnica (DB → Entidades → Repos → Servicios → Controllers → Frontend).
- **Arquitectura Postman-like:** El módulo Performance adopta patrones visuales y funcionales de Postman:
  - Sidebar jerárquico (Collections → Scripts/Requests).
  - Editor visual de requests con tabs (Builder, Config, Pre-script, Tests).
  - Ambientes con variables dinámicas ({{variable}}).
  - Import/Export de colecciones y ambientes.
  - Inspector de variables (similar a Postman Variable Inspector).
- La trazabilidad es explícita (Reglas de Negocio RN-01..RN-14, Escenarios BDD, Referencias a secciones de especificación).
- El módulo n8n proporciona automatización y orquestación sin ser bloqueante para la entrega del core funcional.
- Testing está integrado a lo largo del ciclo (unitarios + integración + E2E).
- Documentación se produce en paralelo con desarrollo, finalizar al cierre.

---

**Versión:** 1.0  
**Fecha última actualización:** 16 Abril 2026  
**Autor:** GitHub Copilot  
**Estado:** Listo para iniciar implementación.
