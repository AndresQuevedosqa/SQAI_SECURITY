# FEAT-13 — Tareas Frontend y Testing Frontend

**Feature ID:** FEAT-13  
**Feature Name:** Módulo de Performance  
**Documento:** Tareas de Capa Frontend (UI) y Testing Frontend  
**Versión:** 1.0  
**Fecha de creación:** 20 Abril 2026  
**Extraído de:** FEAT-13_ATOMIC_TASKS_BREAKDOWN.md  

---

## Índice de Contenidos

1. [Orden de implementación](#orden)
2. [Tareas Frontend](#frontend)
3. [Tareas Testing Frontend](#testing-frontend)
4. [Matriz de trazabilidad](#matriz)

---

## Orden de Implementación {#orden}

El frontend depende de que existan contratos API del backend disponibles. El orden sugerido es:

```
[BK-11: API Contracts] (pre-requisito externo)
    ↓
[FR-01: Layout & Navegación Híbrida Postman+JMeter]
    ↓
[FR-02: Sidebar / Colecciones + Configuración de Proyecto]
    ↓
[FR-03: Request Editor Avanzado (Postman con JMeter features)]
    ├────────────────────────────────────────────────────────┐
    ↓                                                        ↓
[FR-04: Importación (Postman/Swagger/cURL)]          [FR-05: Detalle Script]
    ↓                                                        ↓
[FR-06: Secretos View] / [FR-06.5: Ambientes View]  [FR-13: Configuración avanzada]
    ↓
[FR-07: Ejecución en Tiempo Real (con monitoreo paralelo)]
    ↓
[FR-08: Panel de Resultados y Análisis (con deltas)]
    ↓
[FR-09: Historial de Ejecuciones]
[FR-10: Plantillas View]
    ↓
[FR-11: Tests unitarios React]
[FR-12: Tests E2E]
```

**Concepto clave:** Un único editor tipo Postman que incorpora funcionalidades de JMeter de forma nativa:
- Parametrización de datos (CSV, tabla).
- Assertions visuales y por JavaScript.
- Extractores de variables y encadenamiento entre requests.
- Ejecución paralela y en modo secuencial.

No hay "wizard separado" ni "editor JMeter separado" — todo es el mismo entorno Postman-like con tabs/secciones avanzadas.

---

# Tareas Frontend {#frontend}

---

## FR-01: Crear layout y navegación para módulo Performance (Postman + JMeter Híbrido)

**ID:** FR-01  
**Categoría:** UI/Layout  
**Estimación:** 3 horas  
**Estado:** No iniciado  

### Descripción

Crear la estructura de shells para el módulo Performance con **layout tipo Postman que incorpora nativamente funcionalidades de JMeter**:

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

## FR-02: Crear sidebar + Colecciones + Configuración de Proyecto (JMeter-like)

**ID:** FR-02  
**Categoría:** CRUD Frontend  
**Estimación:** 4 horas  
**Estado:** No iniciado  

### Descripción

Implementar el **sidebar jerárquico tipo Postman** con gestión de Colecciones, Scripts **y configuración de proyecto integrada**:

**Funcionalidad del Sidebar:**

1. **Vista de Colecciones (organizar scripts):**
   - Tabla/árbol con estructura: Collection → Scripts.
   - Acciones por colección: Crear script (+), Editar, Duplicar, Eliminar, Exportar.
   - Acciones por script: Abrir (abre en panel central), Editar, Duplicar, Archivar, Ejecutar.

2. **Panel de Configuración de Proyecto** (collapsable en sidebar o panel flotante):
   - **Nombre y descripción del proyecto.**
   - **Parámetros de ejecución (JMeter-like):**
     - Número de usuarios virtuales (VUs): 1–500.
     - Rampa de subida (ramp-up time en segundos): 0–3600.
     - Duración total de la prueba: 0–86400 (o "indefinido").
     - Número de iteraciones: 1-1000 (o "indefinido").
   - **Modo de ejecución:**
     - Secuencial: casos se ejecutan uno tras otro en orden.
     - Paralelo: todos los casos en paralelo con N workers.
     - Mixto: grupos de casos paralelos con barreras de sincronización.
   - **Opciones de ejecución:**
     - Toggle "Detener al primer fallo."
     - Toggle "Compartir variables capturadas entre workers."
     - Timeout por request (ms): 100–300000.
   - **Selector de Ambiente:** dropdown con ambientes disponibles (Postman-like).
   - **Indicador de estado** (✓ Listo para ejecutar / ⚠️ Faltan configuraciones).

3. **Búsqueda y filtros:**
   - Campo de búsqueda filtra scripts por nombre.
   - Filter por estado (Borrador, Listo, Archivado).
   - Filter por tipo (Auth Provider, Request simple, Flujo secuencial).

4. **Contexto menu (click derecho):**
   - Nueva Colección.
   - Nuevo Script en Colección.
   - Editar.
   - Duplicar.
   - Eliminar (con confirmación y validación).
   - Exportar (a Postman JSON o JMeter .jmx).

**Estructura de datos consumida:**
- GET `/api/v1/performance/collections` → Listado de colecciones.
- GET `/api/v1/performance/collections/{id}` → Colección con scripts anidados.
- GET `/api/v1/performance/environments` → Ambientes disponibles.
- Configuración del proyecto: persiste junto con el script.

### Criterios de aceptación

- [ ] Sidebar render jerárquico correcto (Collection → Scripts).
- [ ] Expansión/colapso de colecciones funcional.
- [ ] Búsqueda filtra scripts en tiempo real.
- [ ] Contexto menu funcional (crear, editar, eliminar).
- [ ] Panel de configuración visible y editable (colapsable o panel flotante).
- [ ] VUs, ramp-up, duración con validación de rangos.
- [ ] Modo de ejecución (Secuencial/Paralelo/Mixto) seleccionable.
- [ ] Selector de ambiente funciona (cambia variables en requests).
- [ ] Indicador de estado muestra "Listo" cuando proyecto está configurado.
- [ ] Eliminar muestra confirmación y valida (no eliminar si hay ejecuciones).
- [ ] Responsive (sidebar visible en desktop, colapsable en móvil).
- [ ] Permisos: acciones según rol (Líder vs. Analista).
- [ ] Paginación funcional.

### Escenarios BDD

- **Scenario 1:** Abro una colección y configuro proyecto.
  - Dado: Colección "APIs de Pago" en sidebar.
  - Cuando: Panel de configuración visible → seteo 10 VUs, Paralelo, ramp-up 30s.
  - Entonces: Configuración guardada, indicador muestra "Listo".

- **Scenario 2:** Cambio modo de ejecución a Mixto.
  - Dado: Proyecto en modo Paralelo.
  - Cuando: Cambio a Mixto, arrastra casos en 2 grupos.
  - Entonces: Grupos visuales creados, orden de ejecución visible.

- **Scenario 3:** Filtraré scripts por estado.
  - Dado: Soy Analista con scripts en Borrador y Listo.
  - Cuando: Selecciono filtro "Listo".
  - Entonces: Solo scripts en estado Listo se muestran.

- **Scenario 4:** Solo Líder ve botón Archivar.
  - Dado: Soy Analista.
  - Cuando: Hago click derecho en script de otro Analista.
  - Entonces: Opción Archivar no aparece. Editar deshabilitado..

### Dependencias

- FR-01 (layout).
- BK-11 (API listado y configuración).


---

## FR-03: Crear Request Editor Avanzado (Postman + JMeter Features en un editor unificado)

**ID:** FR-03  
**Categoría:** Form Component  
**Estimación:** 8 horas  
**Estado:** No iniciado  

### Descripción

Implementar un **editor de requests visual único que integra Postman y JMeter** en el panel central. Un editor con múltiples tabs que cubre todo el flujo de testing parametrizado, assertions, captura de variables y ejecución paralela.

**Tab 1: "Builder" (Request Construction — Postman-like)**
- URL bar: método (GET/POST/PUT/PATCH/DELETE), URL con autocomplete, botón Test.
- Params, Headers, Body (key-value editors con syntax highlighting).
- Variables `{{var}}` y secretos `${secret:alias}` resaltados y con auto-complete.

**Tab 2: "Auth" (Autenticación)**
- Tipos: Bearer Token, JWT, Basic Auth, API Key, None.
- Proxy Config (HTTP/HTTPS/SOCKS5) y HTTP Config (timeout, SSL, redirects).
- Toggle "Override per Step" para auth diferente por paso.

**Tab 3: "Test Data" (Data-Driven Testing)**
- Tabla editable de conjuntos de datos (filas = ejecuciones).
- Import CSV → parsea headers y carga datos.
- Modo: una sola ejecución o múltiples (cada fila es una ejecución).

**Tab 4: "Variables & Extraction" (Captura entre requests)**
- **Extractores:** JSONPath/Regex/Header/Cookie de respuesta.
- **Pre-conditions:** ejecutar paso solo si variable existe/cumple condición.
- **Preview en seco:** entrada JSON de ejemplo → muestra valor extraído.
- **Alcance:** Local / Global / Proyecto entero.

**Tab 5: "Assertions" (Validaciones)**
- Builder visual: Field (Status Code, Header, Body JSONPath, Response Time).
- Operador: equals, contains, matches, greaterThan, lessThan, exists, notNull, etc.
- Editor JavaScript para assertions complejas.
- Button "Validate Assertions" para testeo en seco.

**Tab 6: "Pre/Post Scripts"**
- Pre-request: settear variables, generar headers dinámicos.
- Post-request: extraer data, logs, etc.

**Tab 7: "Step Config"**
- Nombre, descripción, timeout override, retry, delay.
- Modo: Bloqueante / No-bloqueante.

**Componentes auxiliares:**
- Inspector de Variables (lateral): todas las variables disponibles, copiar `{{var}}` al portapapeles.
- Diagrama de Flujo/Dependencias: visualiza encadenamiento entre pasos.
- Lista lateral de pasos: ordenables, duplicables, borrables.

### Criterios de aceptación

- [ ] Tab "Builder": request completo (GET/POST/PUT/PATCH/DELETE, URL, params, headers, body).
- [ ] Tab "Auth": tipos (Bearer, JWT, Basic, API Key), Proxy config (HTTP/HTTPS/SOCKS5), HTTP Config (timeout, SSL, redirects).
- [ ] Auth values no visibles en plaintext (masked). Override per Step funcional.
- [ ] Tab "Test Data": tabla editable, import CSV con preview, múltiples ejecuciones por fila.
- [ ] Tab "Variables & Extraction": JSONPath/Regex/Header extractors, alcance configurable, pre-conditions.
- [ ] Tab "Assertions": builder visual (todos los operadores), editor JS, validación seca.
- [ ] Tab "Pre/Post Scripts": editor JS con API de contexto funcional.
- [ ] Tab "Step Config": timeout override, retry, delay, modo bloqueante/no-bloqueante.
- [ ] Variables inline `{{var}}` y `${secret:alias}` resaltadas y con auto-complete.
- [ ] Inspector de variables: muestra todas disponibles, click copia `{{nombre}}`.
- [ ] Diagrama de dependencias renderiza correctamente.
- [ ] Lista de pasos ordenable (drag-drop), duplicable, borrable.
- [ ] Validación: al menos un assertion para pasos.
- [ ] Draft saves automáticos.
- [ ] Responsive (tabs scrolleables, collapse en móvil).

### Escenarios BDD

- **Scenario 1:** Creo request POST con parámetros (data-driven).
  - Dado: Tab "Builder" con método POST, URL `{{baseUrl}}/api/login`, body `{"user":"{{username}}", "pass":"{{password}}"}`.
  - Cuando: Tab "Test Data", agrego 3 filas con diferentes credenciales.
  - Entonces: Variables `{{username}}` y `{{password}}` resaltadas; al ejecutar corre 3 veces.

- **Scenario 2:** Configuro Bearer Token Auth integrado.
  - Dado: Tab "Auth" abierto.
  - Cuando: Tipo "Bearer Token", pego token (se encripta en DB).
  - Entonces: Token no visible en UI, se injecto en header Authorization.

- **Scenario 3:** Capturo token de respuesta en la misma sesión.
  - Dado: Paso 1 retorna `{"token":"abc123"}`. Paso 2 usa ese token.
  - Cuando: Tab "Variables & Extraction" en paso 1, extractor JSONPath `$.token` → variable `authToken`.
  - Entonces: `authToken` disponible como `{{authToken}}` en headers de paso 2 mismo test.

- **Scenario 4:** Pre-condition bloquea ejecución.
  - Dado: Paso con pre-condition `{{authToken}} != null`.
  - Cuando: Token anterior no capturado.
  - Entonces: Paso marcado Skipped, no falla proyecto.

- **Scenario 5:** Defino assertions visuales y complejas.
  - Dado: Tab "Assertions".
  - Cuando: Builder [Status Code] [equals] [200]; Editor JS: `assert(context.responseTime < 2000)`.
  - Entonces: Ambas assertions validadas al ejecutar.

- **Scenario 6:** Import CSV con 50 filas de datos.
  - Dado: Tab "Test Data".
  - Cuando: Upload CSV con 50 filas.
  - Entonces: Tabla carga 50 filas; al ejecutar, paso corre 50 veces.

- **Scenario 7:** Override de Auth por paso.
  - Dado: Script con Bearer Token default (Tab Auth).
  - Cuando: Paso específico, toggle "Override per Step" → selecciono Basic Auth.
  - Entonces: Ese paso usa Basic Auth, resto usa Bearer.

- **Scenario 8:** Validación en seco de assertions.
  - Dado: Tab "Assertions", button "Validate Assertions".
  - Cuando: Click (ejecuta request de prueba sin persistir).
  - Entonces: Resultado muestra qué assertions pasan/fallan en respuesta de ejemplo.

### Dependencias

- FR-01 (layout).
- FR-02 (configuración de proyecto accesible desde FR-03).
- BK-11 (API POST/PUT scripts con tabs).
- BK-04 (validaciones backend).
- BK-05 (PerformanceScriptService con extractores, assertions, pre-conditions).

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
- Import/Export ambiente como JSON.
- Preview de valores resueltos (donde sea seguro mostrar).
- Validación de referencias.

### Criterios de aceptación

- [ ] CRUD completo de ambientes.
- [ ] Editor key-value para variables (similar a Postman).
- [ ] Variables tipo Secret no visibles.
- [ ] Import/Export JSON funcional.
- [ ] Validación: ambiente no puede eliminarse si está en uso.
- [ ] Respeta permisos: Solo Líder puede crear/editar/eliminar.
- [ ] Responsive design.

### Escenarios BDD

- **Scenario 1:** Creo ambiente "Staging" con variables.
  - Dado: Modal de creación abierto.
  - Cuando: Nombre "Staging", agrego 3 variables (baseUrl, apiKey, token).
  - Entonces: Ambiente guardado, disponible en selector de ambiente.

- **Scenario 2:** Edito ambiente y agrego variable.
  - Dado: Ambiente "Staging" abierto en edición.
  - Cuando: Agrego nueva variable "timeout" = 5000.
  - Entonces: Variable guardada, disponible en siguiente uso.

- **Scenario 3:** Duplico un ambiente.
  - Dado: Ambiente "Staging" existente.
  - Cuando: Click en "Duplicar".
  - Entonces: Nuevo ambiente "Staging (copy)" creado con mismas variables.

- **Scenario 4:** Importo/Exporto ambiente como JSON.
  - Dado: Ambiente creado.
  - Cuando: Click "Exportar" → JSON descargado; o "Importar" con archivo JSON.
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
   - Percentiles por step (box plot o gráfica de percentiles). Usar Recharts.

4. **Comparación con ejecución anterior (opcional):**
   - Si existe ejecución previa guardada, auto-compara.
   - Usuario puede seleccionar otra ejecución para comparar.

5. **Botones:**
   - Guardar ejecución (con campo etiqueta opcional).
   - Descartar ejecución.
   - Exportar PDF.
   - Exportar CSV.
   - **Exportar como JMeter .jmx** (script ejecutable en JMeter desktop).
   - Volver al listado.

### Criterios de aceptación

- [ ] Tarjetas de indicadores muestran valores y deltas.
- [ ] Gráficas render correctamente (Recharts).
- [ ] Análisis de fallos agrupa correctamente.
- [ ] Comparación calcula deltas.
- [ ] Botones de guardar/descartar funcionan.
- [ ] Exportación inicia descarga (PDF, CSV, .jmx).
- [ ] Responsive para mobile/tablet.

### Escenarios BDD

- **Scenario 1:** Al finalizar ejecución, veo indicadores.
  - Dado: Ejecución completada con 1000 requests, 50 fallos.
  - Cuando: Navego a panel de resultados.
  - Entonces: Tarjetas muestran Total=1000, ErrorRate=5%, AvgRT=250ms, P95=800ms, etc.

- **Scenario 2:** Veo análisis de fallos por tipo.
  - Dado: 50 fallos de variado tipo.
  - Cuando: Tab "Por tipo" seleccionado.
  - Entonces: Breakdown [Timeout:20, Assertion:15, Connection:15], gráfica de tendencia.

- **Scenario 3:** Comparo con ejecución anterior.
  - Dado: Ejecución actual vs. 1 anterior guardada.
  - Cuando: Panel abre.
  - Entonces: Auto-compara, muestra deltas (ErrorRate: +2% rojo, AvgRT: -50ms verde).

- **Scenario 4:** Exporto como JMeter.
  - Dado: Botón "Export as JMeter .jmx".
  - Cuando: Click.
  - Entonces: .jmx descargado, usable directamente en JMeter desktop.

- **RN-10, RN-11:** Guardar manual, sin guardar auto, exportación sin secretos/script.

### Dependencias

- FR-07.
- BK-10 (API calculateMetrics, analyzeFailures, compareExecutions, export).
- BK-11-JMeter (export JMeter).

---

## FR-09: Crear vista historial de ejecuciones

**ID:** FR-09  
**Categoría:** History View  
**Estimación:** 2 horas  
**Estado:** No iniciado  

### Descripción

Pestaña en detalle de script que muestra historial de ejecuciones guardadas:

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

---

## FR-13: Crear wizard "Nuevo Proyecto de Pruebas" (JMeter-like project creation)

**ID:** FR-13  
**Categoría:** Form Component  
**Estimación:** 3 horas  
**Estado:** No iniciado  

### Descripción

Implementar un wizard multi-paso para la creación de un **Proyecto de Pruebas** (análogo a crear un Test Plan en JMeter):

**Paso 1 — Datos del proyecto:**
- Nombre del proyecto (obligatorio).
- Descripción.
- Organización / equipo propietario.
- Tipo de proyecto: API Test, Load Test, Smoke Test, Stress Test.
- Ambiente objetivo (dropdown de ambientes disponibles).

**Paso 2 — Configuración de ejecución:**
- Número de usuarios virtuales (VUs) — análogo a "Thread Count" en JMeter.
- Rampa de subida (ramp-up time en segundos).
- Duración total de la prueba.
- Número de iteraciones (o indefinido).
- Modo de ejecución: Secuencial / Paralelo.
- Timeout por request (ms).

**Paso 3 — Revisión y confirmación:**
- Resumen de configuración seleccionada.
- Botón "Crear Proyecto".
- Al confirmar: POST /api/v1/performance/scripts con configuración del wizard.

**Comportamiento:**
- Validación inline en cada paso antes de avanzar.
- Botón "Atrás" disponible en pasos 2 y 3.
- Proyecto creado queda en estado Borrador, listo para agregar casos de prueba.

### Criterios de aceptación

- [ ] Wizard de 3 pasos renderiza correctamente.
- [ ] Validación de paso 1 impide avanzar si nombre vacío.
- [ ] Configuración de VUs, ramp-up y duración con rangos válidos (VUs: 1-500, timeout: 100-300000ms).
- [ ] Modo de ejecución Secuencial/Paralelo seleccionable.
- [ ] Resumen en paso 3 refleja selecciones de pasos anteriores.
- [ ] Proyecto creado correctamente vía API.
- [ ] Navegación atrás/adelante sin pérdida de datos.
- [ ] Responsive.

### Escenarios BDD

- **Scenario 1:** Creo un proyecto de prueba de tipo Smoke.
  - Dado: Wizard abierto en paso 1.
  - Cuando: Nombre "Smoke Login", tipo Smoke, ambiente Staging → Siguiente.
  - Entonces: Paso 2 carga con valores default para Smoke (1 VU, 1min, secuencial).

- **Scenario 2:** Configuro ejecución en paralelo.
  - Dado: Paso 2 abierto.
  - Cuando: Selecciono modo Paralelo, VUs=10, ramp-up=30s, duración=5min.
  - Entonces: Paso 3 muestra resumen [Paralelo, 10 VUs, 30s ramp, 5min].

- **Scenario 3:** Confirmo creación.
  - Dado: Paso 3 con resumen correcto.
  - Cuando: Click en "Crear Proyecto".
  - Entonces: Proyecto en estado Borrador, navega al editor de casos de prueba (FR-14).

### Dependencias

- FR-01 (layout).
- FR-03 (Request Editor, donde se agregan los casos después).
- BK-05 (PerformanceScriptService).

---

## FR-14: Crear editor de casos de prueba parametrizados (Data-Driven Testing)

**ID:** FR-14  
**Categoría:** Form Component  
**Estimación:** 5 horas  
**Estado:** No iniciado  

### Descripción

Implementar editor visual para definir **casos de prueba parametrizados** (análogo a JMeter CSV Data Set Config + HTTP Sampler):

**Estructura de un caso de prueba:**
Cada caso de prueba es un paso HTTP con su propia parametrización completa:

1. **Tab "Request":**
   - Método HTTP: GET, POST, PUT, PATCH, DELETE.
   - URL (con soporte de variables `{{variable}}`).
   - Headers (key-value editor, soporte de variables en valores).
   - Query params (key-value editor).
   - Body (raw JSON/XML/form-data/x-www-form-urlencoded, con variables inline).

2. **Tab "Parámetros de Entrada" (Input Variables):**
   - Tabla de conjuntos de datos: cada fila es un set de valores para una ejecución.
   - Columnas dinámicas según variables declaradas (ej. `{{username}}`, `{{password}}`).
   - Botón "Agregar fila" para múltiples conjuntos de datos.
   - Import desde CSV: cargar conjuntos de datos masivos desde archivo.
   - Cada fila ejecuta el request con ese set de valores (Data-Driven).

3. **Tab "Variables de Salida Esperadas" (Expected Output):**
   - Definir valores esperados por campo de respuesta (status code, body fields, headers).
   - Soporte para: valor exacto, regex, contiene, no contiene, mayor que, menor que.
   - Ejemplo: `response.status == 200`, `response.body.token != null`.

4. **Tab "Assertions":**
   - Builder visual de assertions (sin código):
     - Campo: Status Code / Header / Body JSONPath / Response Time.
     - Operador: equals, contains, matches, greaterThan, lessThan, notNull, notEmpty.
     - Valor esperado.
   - Editor JavaScript para assertions complejos (análogo a Postman Tests).
   - Indicador visual: assertion habilitado/deshabilitado (checkbox).
   - Botón "Validar assertions" (test en dry-run sin ejecución completa).

5. **Tab "Headers y Payload avanzado":**
   - Templates de headers predefinidos (Accept, Content-Type, Authorization, X-Custom).
   - Payload builder con auto-complete de variables del ambiente.
   - Toggle "Usar body del ambiente" (para payloads compartidos entre casos).

**Gestión de múltiples casos de prueba:**
- Lista lateral de casos (ordenables drag-drop).
- Botón "+Caso de prueba" agrega nuevo caso al proyecto.
- Botón "Duplicar caso" copia un caso existente.
- Botón "Eliminar caso" (con confirmación).
- Indicador de estado por caso: sin assertiones, con errores, listo.

### Criterios de aceptación

- [ ] Editor de Request completo (método, URL, headers, query params, body).
- [ ] Soporte de todos los métodos HTTP: GET, POST, PUT, PATCH, DELETE.
- [ ] Tab de Parámetros de Entrada: tabla de conjuntos de datos editable.
- [ ] Import de conjuntos de datos desde CSV.
- [ ] Tab de Variables de Salida Esperadas con operadores de comparación.
- [ ] Tab de Assertions: builder visual + editor JavaScript.
- [ ] Assertions habilitables/deshabilitables individualmente.
- [ ] Lista de casos ordenable por drag-drop.
- [ ] Variables inline `{{var}}` resaltadas con syntax highlighting.
- [ ] Validación: al menos un assertion por caso para marcarlo "Listo".
- [ ] Responsive.

### Escenarios BDD

- **Scenario 1:** Creo caso de prueba POST con parámetros.
  - Dado: Editor de casos abierto.
  - Cuando: Método POST, URL `{{baseUrl}}/api/login`, body `{"user":"{{username}}","pass":"{{password}}"}`.
  - Entonces: Variables destacadas, body válido.

- **Scenario 2:** Agrego 3 conjuntos de datos.
  - Dado: Tab "Parámetros de Entrada" abierto.
  - Cuando: Agrego filas: [admin/admin123], [user1/pass1], [user2/pass2].
  - Entonces: 3 filas en tabla; al ejecutar, el caso corre 3 veces con cada set.

- **Scenario 3:** Defino assertion de status code.
  - Dado: Tab "Assertions" abierto.
  - Cuando: Agrego assertion [Status Code] [equals] [200].
  - Entonces: Assertion guardado, habilidad tipo indicador visual.

- **Scenario 4:** Import de datos desde CSV.
  - Dado: Tab "Parámetros de Entrada".
  - Cuando: Upload CSV con 50 filas de datos.
  - Entonces: 50 conjuntos cargados en tabla, editables.

- **Scenario 5:** Ejecuto DELETE con assertion de respuesta.
  - Dado: Caso con método DELETE, URL `{{baseUrl}}/api/users/{{userId}}`.
  - Cuando: Assertion [Status Code] [equals] [204].
  - Entonces: Al ejecutar, valida que el DELETE retorna 204.

### Dependencias

- FR-13 (proyecto creado previamente).
- FR-03 (Request Editor base reutilizado).
- BK-05 (PerformanceScriptService para persistir pasos).

---

## FR-15: Crear panel de encadenamiento y captura de variables entre requests

**ID:** FR-15  
**Categoría:** Form Component  
**Estimación:** 4 horas  
**Estado:** No iniciado  

### Descripción

Implementar la funcionalidad de **captura y propagación de variables entre casos de prueba** (análogo a JMeter Regular Expression Extractor / JSON Extractor):

**Casos de uso principales:**
- Ejecutar un request de autenticación → capturar el token de respuesta → inyectarlo automáticamente en los headers de los siguientes requests.
- Capturar un ID de recurso creado en un POST → usarlo en el GET/PUT/DELETE siguiente.
- Validar que una variable capturada no es nula antes de continuar.

**Componentes de la UI:**

1. **Panel "Extractores de Variables" (por caso de prueba):**
   - Lista de extractores configurados para ese caso.
   - Por cada extractor:
     - **Nombre de variable destino** (ej. `authToken`).
     - **Fuente:** Response Body (JSONPath), Response Header, Response Status Code, Response Cookie.
     - **Expresión:** JSONPath (ej. `$.token`), Regex, Header name, Cookie name.
     - **Valor por defecto** (si no se encuentra).
     - **Alcance:** Solo este caso / Todos los casos siguientes / Global al proyecto.
   - Botón "+ Agregar extractor".
   - Preview en seco: campo de JSON de ejemplo → muestra valor que se capturaría.

2. **Panel "Variables disponibles" (inspector global):**
   - Panel lateral desplegable que muestra todas las variables capturadas hasta el momento en la ejecución.
   - Tabla: Nombre variable, Valor actual (o `[pendiente]` si aún no ejecutado), Paso donde se captura, Alcance.
   - Click en variable → copia `{{nombreVariable}}` al portapapeles.
   - Variables usadas en requests siguientes se resaltan con un badge de origen (ej. 🔗 "del paso 1").

3. **Validación de dependencias ("Pre-conditions"):**
   - Por cada caso de prueba, se puede definir una validación pre-ejecución:
     - "Ejecutar este caso solo si `{{authToken}}` no está vacío."
     - "Ejecutar este caso solo si el paso anterior tuvo status 200."
   - Si pre-condition falla: marcar caso como Skipped (no falla el proyecto, solo omite).
   - Indicador visual en la lista de casos: ⚠️ Pre-condition pendiente.

4. **Flujo visual de dependencias:**
   - Mini diagrama (read-only) que muestra el grafo de dependencias entre casos.
   - Nodo = caso de prueba; Arista = "caso A produce variable que usa caso B".
   - Resaltado de ruta crítica.

### Criterios de aceptación

- [ ] Extractor de variables por JSONPath funciona (preview en seco).
- [ ] Extractor por Header y Status Code funciona.
- [ ] Variable capturada disponible como `{{nombreVariable}}` en casos posteriores.
- [ ] Pre-conditions configurables por caso.
- [ ] Caso skipped si pre-condition no cumplida (no cuenta como fallo).
- [ ] Inspector de variables muestra estado en tiempo real durante ejecución.
- [ ] Badge de origen en variables dependientes.
- [ ] Diagrama de dependencias renderiza correctamente.
- [ ] Alcance de variable: local al caso / propagado a siguientes / global.

### Escenarios BDD

- **Scenario 1:** Capturo token de autenticación.
  - Dado: Caso 1 = POST /api/login con body `{"user":"admin","pass":"admin123"}`.
  - Cuando: Agrego extractor: nombre=`authToken`, fuente=Response Body, expresión=`$.token`, alcance=Global.
  - Entonces: Al ejecutar caso 1, `authToken` se extrae de la respuesta JSON y está disponible en todos los casos siguientes.

- **Scenario 2:** Uso el token capturado en el siguiente request.
  - Dado: Caso 2 = GET /api/users, header Authorization = `Bearer {{authToken}}`.
  - Cuando: Ejecuto proyecto (caso 1 → caso 2).
  - Entonces: El token capturado en caso 1 se inyecta automáticamente en el header del caso 2.

- **Scenario 3:** Pre-condition bloquea ejecución si token no capturado.
  - Dado: Caso 2 tiene pre-condition `{{authToken}} != null`.
  - Cuando: Caso 1 falla (no captura token) y se intenta ejecutar caso 2.
  - Entonces: Caso 2 marcado como Skipped con mensaje "Pre-condition no cumplida: authToken vacío".

- **Scenario 4:** Capturo ID de recurso creado.
  - Dado: Caso 1 = POST /api/users → respuesta `{"id": 42}`.
  - Cuando: Extractor JSONPath `$.id` → variable `userId`.
  - Entonces: Caso 2 = PUT /api/users/{{userId}} usa el ID capturado correctamente.

### Dependencias

- FR-14 (editor de casos, los extractores son parte de cada caso).
- BK-05 (PerformanceScriptExtractor en backend).

---

## FR-16: Crear panel de configuración y monitoreo de ejecución paralela

**ID:** FR-16  
**Categoría:** UI Component  
**Estimación:** 4 horas  
**Estado:** No iniciado  

### Descripción

Implementar la UI para configurar y monitorear **ejecuciones paralelas** de casos de prueba (análogo a JMeter Thread Groups):

**Configuración de paralelismo (en el Wizard FR-13 o como tab en el proyecto):**
- **Modo Secuencial:** Casos ejecutan uno tras otro en el orden definido.
- **Modo Paralelo:** Casos ejecutan simultáneamente en N hilos/workers.
  - Número de hilos (workers): 1–50.
  - Casos que requieren dependencias de variables entre sí deben ejecutarse en secuencia (el sistema detecta y advierte).
- **Modo Mixto:** Grupos de casos en paralelo, con barreras de sincronización.
  - Definir grupos de paralelismo: arrastar-y-soltar casos en grupos.
  - Cada grupo ejecuta en paralelo; los grupos se ejecutan secuencialmente entre sí.

**UI de configuración:**
1. **Selector de modo** (radio: Secuencial / Paralelo / Mixto).
2. **Si Paralelo:**
   - Slider para número de workers (con tooltip de impacto estimado).
   - Toggle "Detener todos al primer fallo" vs. "Continuar aunque haya fallos".
   - Toggle "Compartir variables capturadas entre hilos" (con advertencia de race condition).
3. **Si Mixto:**
   - Drag-and-drop de casos en grupos visuales.
   - Cada grupo tiene su propio control de workers.
   - Conectores visuales entre grupos (orden de ejecución).

**Monitor de ejecución paralela (durante ejecución):**
- Grid de cards, una por worker/hilo activo.
- Cada card muestra: Worker ID, caso en ejecución actual, estado (running/waiting/done/error), tiempo transcurrido.
- Barra de progreso global (casos completados / total).
- Log unificado con color por worker.
- Indicador de casos bloqueados por pre-conditions (variable aún no capturada).

### Criterios de aceptación

- [ ] Selector de modo Secuencial/Paralelo/Mixto funciona.
- [ ] Slider de workers con rango 1-50 y validación.
- [ ] Toggle "detener al primer fallo" funciona y persiste.
- [ ] Drag-and-drop para modo Mixto agrupa casos correctamente.
- [ ] Advertencia visual cuando un caso con dependencia de variable se pone en paralelo sin barrera.
- [ ] Monitor muestra una card por worker activo.
- [ ] Log unificado diferencia output por worker con color.
- [ ] Progreso global actualiza en tiempo real.
- [ ] Casos bloqueados por pre-condition visibles en monitor.
- [ ] Responsive.

### Escenarios BDD

- **Scenario 1:** Configuro 5 workers en paralelo.
  - Dado: Proyecto con 10 casos de prueba independientes.
  - Cuando: Selecciono modo Paralelo, workers=5.
  - Entonces: Al ejecutar, 5 cards aparecen en monitor, cada una consume un caso.

- **Scenario 2:** Sistema advierte sobre dependencia en paralelo.
  - Dado: Caso 2 usa `{{authToken}}` capturado por caso 1.
  - Cuando: Pongo caso 1 y caso 2 en el mismo grupo paralelo.
  - Entonces: Warning "Caso 2 depende de variable de Caso 1 — considera ejecutarlos en secuencia."

- **Scenario 3:** Modo Mixto con barrera de sincronización.
  - Dado: Grupo A [caso 1, caso 2] en paralelo, Grupo B [caso 3] secuencial después de A.
  - Cuando: Ejecuto.
  - Entonces: A ejecuta en paralelo; B espera a que A complete antes de iniciar.

- **Scenario 4:** "Detener al primer fallo" activado.
  - Dado: Toggle ON, ejecución en paralelo.
  - Cuando: Worker 2 falla en caso 4.
  - Entonces: Todos los workers restantes se cancelan, resultado marcado como Fallido global.

### Dependencias

- FR-13 (configuración inicial de proyecto).
- FR-14 (editor de casos de prueba).
- FR-15 (pre-conditions y variables capturadas).
- FR-07 (monitor de ejecución base).
- BK-07 (PerformanceExecutionService con soporte de paralelismo).

---

# Tareas Testing Frontend {#testing-frontend}

---

## FR-11: Testing Frontend — Componentes React (Diseño Híbrido Postman+JMeter)

**ID:** FR-11  
**Categoría:** Testing  
**Estimación:** 4 horas  
**Estado:** No iniciado  

### Descripción

Suite de tests (React Testing Library + Jest / Vitest) para componentes de la arquitectura híbrida Postman+JMeter:
- `PerformanceProjectSidebar`: render jerarquía colecciones, configuración del proyecto (VUs, modo, paralelismo, ramp-up).
- `PerformanceRequestEditor`: todos los 7 tabs (Builder, Auth+Proxy+HttpConfig, Test Data, Variables & Extraction, Assertions, Pre/Post Scripts, Step Config).
- `PerformanceResultsPanel`: render indicadores, gráficas, comparación, inspector de variables, diagrama de dependencias.
- `PerformanceSecretsView`: render tabla, Analista vs Líder.
- Layout component snapshot tests.
- Sidebar navigation y project configuration tests.
- Request Editor comprehensive tab tests (all 7 tabs).
- Data-Driven tab tests: tabla CRUD, CSV import, multi-fila preview.
- Variables & Extraction tests: JSONPath/Regex/Header extraction, pre-conditions, alcance.
- Assertions builder tests: visual builder (all operators), JavaScript editor, validation seca.
- Auth tab tests: Bearer, JWT, Basic, API Key, Proxy config (host/port/protocol), HTTP Config (timeout/SSL/redirects).

### Criterios de aceptación

- [ ] Coverage > 85% para componentes principales (FR-02, FR-03, FR-08).
- [ ] Tests de render, interacción, estado, validación inline.
- [ ] Tests cubren todos los 7 tabs de FR-03 y config de FR-02.
- [ ] Tests pasan en CI/CD.
- [ ] Data-driven tests: CSV import, tabla editable, multi-fila.
- [ ] Variables & Extraction: JSONPath, pre-conditions, Skipped state.
- [ ] Assertions: builder visual + editor JS, todos los operadores.
- [ ] Auth: todos los tipos + Proxy + HTTP Config validación.
- [ ] Snapshot tests actualizados en cambios de UI.

### Dependencias

- FR-02, FR-03, FR-08 (componentes implementados).

---

## FR-12: Testing Frontend — Integración E2E (Diseño Híbrido Postman+JMeter)

**ID:** FR-12  
**Categoría:** Testing (E2E)  
**Estimación:** 5 horas  
**Estado:** No iniciado  

### Descripción

Tests E2E (Cypress o Playwright) que prueban flujos completos en el entorno híbrido Postman+JMeter integrado:

**Flujos a testear:**
1. **Data-Driven:** Crear script → Tab "Test Data" con CSV (10 filas) → Definir assertions → Ejecutar → Tabla de resultados por fila (pass/fail).
2. **Encadenamiento de variables:** Paso 1 POST/login → Extractor JSONPath `$.token` → Paso 2 GET /users con header `Bearer {{authToken}}` → Token inyectado.
3. **Pre-conditions:** Paso 2 con pre-condition `{{authToken}} != null` → Si paso 1 falla (sin token capturado) → Paso 2 skip (no falla proyecto).
4. **Paralelismo:** Proyecto con modo Paralelo, workers=3, 6 pasos independientes → Monitor muestra 3 cards activas simultáneamente → completa en ~2X el tiempo secuencial.
5. **Auth integrada:** Paso con Bearer/JWT/Basic/ApiKey en Tab Auth → Header Authorization inyectado correctamente → todos los métodos (GET/POST/PUT/DELETE).
6. **Proxy corporativo:** Tab Auth → Proxy (HTTP/HTTPS/SOCKS5) → request vía proxy verificado en logs de ejecución.
7. **Assertions complejas:** Step con builder visual (Status=200, JSONPath.id!=null) + JavaScript assertion (responseTime<2000) → múltiples validaciones por paso.

**Herramienta:** Playwright o Cypress con fixtures y datos de prueba reproducibles.

### Criterios de aceptación

- [ ] Flujo 1: CSV import de 10 filas → tabla editable → 10 ejecuciones → 10 filas resultados con pass /fail individual.
- [ ] Flujo 2: Variable capturada en Paso 1 → visible en Paso 2 header (header Authorization con token).
- [ ] Flujo 3: Paso 2 Skipped cuando pre-condition falla (token vacío).
- [ ] Flujo 4: 3 workers activos simultáneos en monitor (cards de workers).
- [ ] Flujo 5: Todos los tipos de Auth (Bearer, JWT, Basic, ApiKey) headers correctos E2E.
- [ ] Flujo 6: Proxy request verificado (via control o log visible, sin exponer password).
- [ ] Flujo 7: Assertions builder visual + JS ambas se validan (múltiples assertions por paso).
- [ ] Tests pasan en CI/CD contra staging env.
- [ ] Screenshot comparisons para regressions visuales.
- [ ] Reports HTML detallados.
- [ ] Timeout configurado para soportar ejecuciones paralelas (no timeout prematuro).

### Dependencias

- FR-02, FR-03, FR-07, FR-08 (UI implementada con diseño híbrido).
- BK-01..BK-12 (Backend con soporte de parametrización, extractores, assertions, paralelismo).

---

## FR-T-01: Testing — Parametrización, Assertions y Captura de Variables

**ID:** FR-T-01  
**Categoría:** Testing Unitario + Integración  
**Estimación:** 4 horas  
**Estado:** No iniciado  

### Descripción

Suite de tests enfocada en validar la correctitud del **motor de parametrización, assertions y captura de variables** implementados en FR-14 y FR-15:

**Tests unitarios (React Testing Library + Vitest):**

1. **Editor de conjuntos de datos (FR-14 — Tab Parámetros):**
  - Render correcto de tabla de conjuntos de datos vacía.
  - Agregar fila → tabla actualiza con nueva fila vacía.
  - Editar celda → valor persiste en estado del componente.
  - Eliminar fila → fila desaparece de la tabla.
  - Import CSV: mock de File → tabla carga N filas correctamente.
  - Variables declaradas en URL/body se reflejan como columnas de la tabla.

2. **Builder de Assertions (FR-14 — Tab Assertions):**
  - Render de assertion vacío con campos operador/campo/valor.
  - Cambio de tipo (Status Code → Body JSONPath) cambia campos disponibles.
  - Operador "contains" vs. "equals" vs. "matches" renderiza input correcto.
  - Checkbox habilitar/deshabilitar assertion → estado se refleja en submit.
  - Assertion obligatorio si se intenta marcar caso como Listo → error si vacío.
  - Editor JavaScript de assertions: input recibe texto, sin error de sintaxis visual.

3. **Extractor de Variables (FR-15 — Panel Extractores):**
  - Render de lista vacía de extractores.
  - Agregar extractor → formulario aparece con campos correctos.
  - Fuente "Response Body JSONPath" → campo expresión visible.
  - Fuente "Response Header" → campo nombre de header visible.
  - Preview en seco: input JSON de ejemplo + expresión JSONPath → muestra valor extraído.
  - Alcance "Global" vs. "Solo este caso" → estado persiste correctamente.
  - Variable capturada aparece en el Inspector de Variables.

4. **Pre-conditions (FR-15 — Validación de dependencias):**
  - Render de pre-condition vacía.
  - Definir condición `{{authToken}} != null` → se guarda correctamente.
  - Caso con pre-condition muestra indicador ⚠️ en lista de casos.
  - Al simular variable no disponible → caso se muestra como Skipped en UI.

5. **Inspector de Variables:**
  - Render de inspector con variables mockeadas.
  - Click en variable → texto `{{nombre}}` copiado al portapapeles.
  - Badge de origen muestra paso correcto.

**Tests de integración (mock de API):**
- POST /scripts con conjuntos de datos → respuesta correcta → tabla actualiza.
- Extractor guardado vía API → aparece en lista.
- Error de API → mensaje de error mostrado en UI (no crash).

### Criterios de aceptación

- [ ] Coverage > 80% para FR-14 y FR-15 componentes.
- [ ] Tests de tabla de conjuntos de datos cubren CRUD de filas.
- [ ] Tests de assertions cubren todos los operadores y tipos de campo.
- [ ] Preview de extractor JSONPath testeado con casos válidos e inválidos.
- [ ] Pre-conditions: test de caso Skipped simulado correctamente.
- [ ] Tests de integración con API mockeada.
- [ ] Todos los tests pasan en CI/CD.

### Escenarios BDD cubiertos

- FR-14: Scenarios 1, 2, 3, 4, 5.
- FR-15: Scenarios 1, 2, 3, 4.

### Dependencias

- FR-14 (editor de casos parametrizados implementado).
- FR-15 (panel de captura de variables implementado).

---

## FR-T-02: Testing E2E — Flujos de encadenamiento de variables y ejecución paralela

**ID:** FR-T-02  
**Categoría:** Testing E2E (Playwright/Cypress)  
**Estimación:** 5 horas  
**Estado:** No iniciado  

### Descripción

Suite de tests E2E que valida los flujos críticos de **creación de proyecto, parametrización, encadenamiento de variables y ejecución paralela** contra el backend real (staging o mock):

**Flujo 1 — Proyecto nuevo + casos parametrizados:**
1. Navegar al wizard FR-13 → completar paso 1 (nombre, tipo, ambiente).
2. Completar paso 2 (5 VUs, secuencial, timeout 3000ms).
3. Confirmar → proyecto creado en estado Borrador.
4. Abrir editor FR-14 → agregar caso POST /api/login con body `{"user":"{{user}}","pass":"{{pass}}"}`.
5. Tab Parámetros → agregar 3 filas: [admin/admin123], [user1/pass1], [invalido/wrong].
6. Tab Assertions → Agregar assertion [Status Code] [equals] [200] para las 2 primeras filas.
7. Ejecutar → verificar que se ejecuta 3 veces, 2 pasan y 1 falla.

**Flujo 2 — Encadenamiento de token de autenticación:**
1. Crear proyecto con 2 casos de prueba.
2. Caso 1: POST /api/auth/login → extractor JSONPath `$.accessToken` → variable `authToken` global.
3. Caso 2: GET /api/users → Header `Authorization: Bearer {{authToken}}`.
4. Ejecutar en modo secuencial.
5. Verificar: caso 2 usa el token capturado en caso 1 (header visible en log de ejecución).
6. Verificar: si caso 1 falla y token no capturado → caso 2 se marca Skipped.

**Flujo 3 — Ejecución paralela:**
1. Crear proyecto con 6 casos independientes (sin dependencias de variables).
2. Configurar modo Paralelo, workers=3.
3. Ejecutar → monitor muestra 3 cards activas simultáneamente.
4. Verificar que los 6 casos completan.
5. Verificar que el tiempo total es aproximadamente la mitad del secuencial.

**Flujo 4 — Assertions con datos múltiples:**
1. Caso POST con 5 conjuntos de datos.
2. Assertions: Status Code = 200, body.id != null, response time < 2000ms.
3. Ejecutar → tabla de resultados muestra 5 filas con assertion pass/fail por fila.

**Flujo 5 — Import CSV y ejecución:**
1. Caso de prueba vacío → Tab Parámetros → Upload CSV con 10 filas.
2. Verificar que 10 filas cargan en la tabla.
3. Ejecutar → 10 ejecuciones del caso con cada set de datos.

### Criterios de aceptación

- [ ] Los 5 flujos E2E pasan satisfactoriamente.
- [ ] Flujo 2: token capturado y propagado correctamente (verificado en headers del log).
- [ ] Flujo 2: Skipped correcto cuando pre-condition falla.
- [ ] Flujo 3: 3 workers activos simultáneos visibles en monitor.
- [ ] Flujo 4: tabla de resultados muestra pass/fail por conjunto de datos.
- [ ] Flujo 5: import CSV funciona end-to-end.
- [ ] Tests pasan en CI/CD contra staging (o backend mockeado con WireMock).
- [ ] Reports HTML generados con capturas de pantalla en caso de fallo.
- [ ] Tiempo máximo por flujo configurado (no bloquear CI indefinidamente).

### Herramientas

- **Test runner:** Playwright (recomendado) o Cypress.
- **Backend mock:** WireMock o backend staging real.
- **Datos de prueba:** Fixtures JSON/CSV con datos de prueba reproducibles.

### Dependencias

- FR-13, FR-14, FR-15, FR-16 (UI implementada).
- BK-05, BK-07 (servicios de backend listos).
- Ambiente staging o WireMock configurado.

---

## Matriz de Trazabilidad {#matriz}

| Task ID  | Título                                                                    | Categoría         | Est. (h) | Dependencias               | Estado |
|----------|---------------------------------------------------------------------------|-------------------|----------|----------------------------|--------|
| FR-01    | Layout & Navegación (Híbrido Postman+JMeter)                             | UI/Layout         | 3        | BK-11                      | NS     |
| FR-02    | Sidebar + Colecciones + Config Proyecto (VUs, Paralelismo, Ramp-up)      | CRUD Frontend     | 4        | FR-01, BK-11               | NS     |
| FR-03    | Request Editor Avanzado (7 tabs: Builder, Auth+Proxy+HttpConfig, Test Data, Variables, Assertions, Pre/Post, Config) | Form Component | 8 | FR-01, FR-02, BK-11, BK-04, BK-05 | NS |
| FR-04    | Componente de Importación (Postman/Swagger/cURL)                         | Form Component    | 3        | FR-03, BK-08               | NS     |
| FR-05    | Vista Detalle de PerformanceScript                                       | Detail View       | 2        | FR-02, BK-11               | NS     |
| FR-06    | Vista Gestión de Secretos                                                | CRUD Frontend     | 2        | FR-01, BK-11               | NS     |
| FR-06.5  | Vista Gestión de Ambientes (Postman Environments)                        | CRUD Frontend     | 3        | FR-01, BK-05.6             | NS     |
| FR-07    | Vista Ejecución en Tiempo Real (con monitoreo paralelo por worker)       | Realtime Monitor  | 3        | FR-05, BK-07               | NS     |
| FR-08    | Panel de Resultados y Análisis (con inspector variables, diagrama dependencias) | Analysis View | 4 | FR-07, BK-10, BK-11-J | NS |
| FR-09    | Vista Historial de Ejecuciones                                           | History View      | 2        | FR-05, BK-11               | NS     |
| FR-10    | Vista Listado de Plantillas                                              | Template View     | 1.5      | FR-03, BK-09               | NS     |
| FR-11    | Tests Unitarios React (Híbrido: 7 tabs + config proyecto + paralelismo)  | Testing           | 4        | FR-02, FR-03, FR-08        | NS     |
| FR-12    | Tests E2E (Data-Driven, Encadenamiento, Pre-conditions, Paralelismo, Auth, Proxy, Assertions) | Testing E2E | 5 | FR-02, FR-03, FR-07, FR-08, BK-01.. | NS |
| **TOTAL**|                                                                           |                   | **45.5** |                            |        |

> **Nota:** Las tareas FR-13 a FR-16 (Wizard, Editor Parametrizado, Extractores, Paralelismo) y FR-T-01, FR-T-02 han sido **consolidadas** en el diseño híbrido único:
> - Configuración de proyecto ↔ FR-02
> - Parámetros, assertiones, extractores ↔ FR-03 (7 tabs)
> - Monitor paralelo ↔ FR-07, FR-08
> - Tests parametrizados y paralelismo ↔ FR-11, FR-12

### Leyenda Estatus
- NS = Not Started
- IP = In Progress
- CD = Code Complete
- TC = Test Complete
- DN = Done

---

## Resumen

### Arquitectura — Diseño Híbrido Postman + JMeter

El módulo Performance es ahora un **editor único tipo Postman que incorpora nativamente todas las funcionalidades de JMeter**, sin tareas fragmentadas:

**Componentes principales:**
1. **FR-02 (Sidebar + Proyecto):** Colecciones jerárquicas + configuración de ejecución integrada (VUs, ramp-up, modo Secuencial/Paralelo/Mixto).
2. **FR-03 (Request Editor — 7 tabs en 1 editor):**
   - Tab 1: Builder (Postman-like)
   - Tab 2: Auth (con Proxy y HTTP Config integrados)
   - Tab 3: Test Data (CSV, data-driven)
   - Tab 4: Variables & Extraction (JSONPath, pre-conditions)
   - Tab 5: Assertions (builder visual + JS)
   - Tab 6: Pre/Post Scripts
   - Tab 7: Step Config (timeout, retry, modo bloqueante)
3. **FR-07 (Ejecución en Tiempo Real):** Monitor con cards por worker, log unificado, progreso global.
4. **FR-08 (Resultados):** Inspector de variables, diagrama de dependencias, métricas y gráficas.
5. **FR-11, FR-12 (Testing):** Tests comprensivos para toda la arquitectura híbrida.

### Horas por tipo de tarea

| Grupo                             | Tareas      | Horas |
|-----------------------------------|-------------|-------|
| Layout + Configuración + Editor   | FR-01..FR-10| 34.5  |
| Testing                           | FR-11, FR-12| 9     |
| Impotación + Historial + Plantillas | FR-04, FR-09, FR-10 | 6.5 |
| Ambientes + Secretos              | FR-06, FR-06.5 | 5   |
| **Total Frontend + Testing**      |             | **45.5** |

### Path crítico

- **Flujo base:** FR-01 → FR-02 → FR-03 → FR-07 → FR-08
- **Flujo completo:** Incluye parametrización (Tab Test Data), extractores (Tab Variables), assertions (Tab Assertions), paralelismo (FR-02 config) dentro de un único editor cohesivo.
