# FEAT-SEC-01: Plan de Trabajo Frontend

**Feature:** Generación y Gestión de Casos de Prueba de Seguridad Básicas  
**Capa:** Frontend (UI, Componentes, Integración con APIs Backend)  
**Versión:** 1.0  
**Fecha:** 2026-05-28  
**Basado en:** spec_refinado_FEAT-SEC-01 v2  
**Responsable:** Equipo Frontend

---

## 📋 Tabla de Contenidos

1. [Orden de Implementación](#orden-de-implementación)
2. [Tareas Frontend](#tareas-frontend)
3. [Tareas de Testing Frontend](#tareas-de-testing-frontend)
4. [Tareas de Documentación Funcional](#tareas-de-documentación-funcional)
5. [Matriz de Dependencias](#matriz-de-dependencias)
6. [Stack Tecnológico Recomendado](#stack-tecnológico-recomendado)
7. [Guía de Integración con APIs Backend](#guía-de-integración-con-apis-backend)

---

## Orden de Implementación

### Fases Recomendadas

```
FASE 1: Infraestructura UI y Navegación (1.5 horas)
└─ FRONTEND-TASK-001: Componente Generador de Casos — Interfaz Principal

FASE 2: Modo Generador con IA (2.5 horas)
├─ FRONTEND-TASK-002: Componente Generador — Modo 1: Generación con IA
└─ FRONTEND-TASK-003: Componente Editor de Casos — Modal de Edición

FASE 3: Modo Biblioteca de Casos (4 horas)
├─ FRONTEND-TASK-004: Componente Biblioteca de Casos — Modo 2: Listado
├─ FRONTEND-TASK-005: Componente Detalle de Caso
└─ FRONTEND-TASK-006: Gestión de Estados — UI de Transiciones

FASE 4: Exportación y Notificaciones (3 horas)
├─ FRONTEND-TASK-007: Exportación a Jira — UI e Integración
└─ FRONTEND-TASK-008: Notificaciones Visuales — Casos Críticos

FASE 5: Control de Acceso (1 hora)
└─ FRONTEND-TASK-009: Control de Acceso — Ocultación de UI sin Permisos

FASE 6: Testing Frontend (8.5 horas)
├─ TEST-TASK-006: Tests E2E — Generador con IA (UI + Backend)
├─ TEST-TASK-007: Tests E2E — Control de Acceso y Permisos
└─ TEST-TASK-008: Tests E2E — Casos Críticos y Notificaciones

FASE 7: Documentación Funcional (2 horas)
└─ DOC-TASK-002: Guía de Usuario — Manual Funcional
```

**Total Frontend:** ~22.5 horas (~3 días con 1 dev full-time o 2 devs en paralelo)

---

## Tareas Frontend

### FRONTEND-TASK-001: Componente Generador de Casos — Interfaz Principal

**Descripción:**  
Crear la UI principal del Generador con dos modos en pestañas: "Generar / Crear nuevo" (Modo 1) y "Biblioteca de casos" (Modo 2) (§2.1 spec refinada).

**Especificación técnica:**
- Componente raíz: `SecurityTestCaseGenerator.vue` (Vue 3 + TypeScript) o `SecurityTestCaseGenerator.tsx` (React)
- Estructura JSX/Template:
  ```vue
  <template>
    <div class="security-test-generator">
      <!-- Header con contexto del proyecto -->
      <div class="generator-header">
        <h1>Generador de Casos de Prueba de Seguridad</h1>
        <p class="project-context">Proyecto: {{ projectName }}</p>
      </div>
      
      <!-- Tabs de los dos modos -->
      <TabsComponent>
        <Tab label="Generar / Crear nuevo" icon="sparkles">
          <GeneratorModeComponent />
        </Tab>
        <Tab label="Biblioteca de casos" icon="library">
          <CasesLibraryComponent />
        </Tab>
      </TabsComponent>
    </div>
  </template>
  ```

- Props:
  - `projectId` (UUID, required)
  - `projectName` (string)
  - `userRole` (Admin | QA_SECURITY | LIDER_QA)

- State:
  - `activeTab` (string: 'generator' | 'library')
  - `projectContext` (object con datos del proyecto)

- Comportamiento:
  - Cambio de tab mantiene estado del componente (no destruye subcomponentes)
  - Proyecto activo visible siempre en header
  - Enlace desde menú: "Diseño de casos de prueba" → "Generador de casos de prueba de seguridad básica"

- Rutas:
  - `/projects/{projectId}/security-cases` → componente principal
  - `/projects/{projectId}/security-cases/{caseId}` → detalle de caso

**Trazabilidad:**
- Satisface: §2 (Ubicación en la plataforma), §2.1 (Estructura de navegación)

**Dependencias:**
- BACKEND-TASK-005 (APIs disponibles)
- Componentes reutilizables: TabsComponent (del design system)

**Estimación:** 1.5 horas

**Criterios de Aceptación (UI):**
- ✅ Componente renderiza sin errores
- ✅ Tabs cargadas correctamente
- ✅ Cambio de tab mantiene estado
- ✅ Proyecto activo visible en header
- ✅ Responsive (funciona en mobile/tablet/desktop)
- ✅ Accesibilidad: ARIA labels, keyboard navigation

---

### FRONTEND-TASK-002: Componente Generador — Modo 1: Generación con IA

**Descripción:**  
Implementar interfaz de generación asistida por IA: selector de prompt, input del usuario, botón generar, spinner de carga (3-6 minutos) y presentación de casos sugeridos.

**Especificación técnica:**
- Componente: `GeneratorModeComponent.vue` (Vue 3 + TypeScript)
- Secciones:
  1. **Formulario de solicitud:**
     - Label: "Tipo de prueba de seguridad"
     - Selector (dropdown/select): 6 opciones (§4.1.1)
       - Seguridad Web Básica
       - Seguridad API REST
       - Autenticación y Sesiones
       - Control de Acceso
       - Validación de Inputs
       - OWASP Top 10
     - Label: "Información a analizar"
     - Textarea multiline:
       - Placeholder: "Ingresa una Historia de Usuario, descripción de endpoint, flujo funcional, reglas de negocio, tipo de autenticación o datos sensibles..."
       - Min height: 150px
       - Max: 5000 caracteres con contador
     - Botón "Generar": 
       - Color: primary blue
       - Icono: sparkles
       - Estado: disabled mientras se procesa
       - Texto alternativo al procesar: "Generando..." (3-6 minutos)

  2. **Estado de carga:**
     - Spinner visible durante generación
     - Timer: "Tiempo estimado: 3-6 minutos"
     - Contador: "Tiempo transcurrido: X minutos"
     - Animación de espera (opcional: progress bar con estimaciones)
     - Canción o placeholder: "Mientras esperas, revisa la especificación de seguridad..."

  3. **Presentación de casos generados:**
     - Tabla temporal (no guardada) con casos sugeridos
     - Columnas:
       - Checkbox (seleccionar para guardar)
       - Título
       - Categoría OWASP
       - Severidad (badge con color)
       - Acciones (botones)
     - Acciones por caso:
       - 👁️ "Expandir": abre detalle inline o modal
       - ✏️ "Editar": abre modal de edición (FRONTEND-TASK-003)
       - 🗑️ "Eliminar": quita caso de la tabla
       - ✅ "Guardar": POST a backend (transición a estado Generado)
       - ❌ "Rechazar": descarta sin guardar

  4. **Flujo visual:**
     ```
     Usuario selecciona prompt + escribe input
              ↓
     Presiona "Generar"
              ↓
     Spinner visible (3-6 min)
              ↓
     Tabla de casos aparece
              ↓
     Usuario edita/elimina/guarda por cada caso
              ↓
     Casos guardados desaparecen de tabla (se van a Biblioteca)
     ```

- State management:
  - `promptType` (string, null)
  - `inputContent` (string)
  - `generatedCases` (array de casos)
  - `isLoading` (boolean)
  - `loadingTime` (number, segundos)
  - `error` (string, null)

- API calls:
  - `POST /api/v1/projects/{projectId}/security-test-cases/generate-from-ai`
    - Body: { promptType, input, inputType? }
    - Esperar: 3-6 minutos
    - Response: array de casos (ver FEAT-SEC-01_N8N_FLOW_SPECIFICATIONS.md)
  
- Error handling:
  - Si timeout (408): "La generación tardó demasiado. Intenta nuevamente."
  - Si N8N offline (503): "El servicio de generación no está disponible. Intenta más tarde."
  - Si respuesta inválida (422): "Los casos generados no son válidos. Contacta a soporte."
  - Si red error: "Error de conexión. Verifica tu internet."

- UX:
  - Validación en tiempo real: textarea debe tener mín 50 caracteres para habilitar botón
  - Mensaje de éxito al guardar cada caso: "Caso guardado exitosamente"
  - Opción: guardar todos de una vez con botón "Guardar todos"

**Trazabilidad:**
- Satisface: §4.1 (Generación de casos), §5 (Flujo principal pasos 2-7)

**Dependencias:**
- FRONTEND-TASK-001 (componente padre)
- BACKEND-TASK-006 (N8N integration)

**Estimación:** 2.5 horas

**Criterios de Aceptación (UI):**
- ✅ Dropdown de prompts cargado con 6 opciones
- ✅ Textarea acepta input multiline con contador
- ✅ Botón "Generar" deshabilitado si input < 50 caracteres
- ✅ POST a generación exitoso, spinner visible 3-6 minutos
- ✅ Casos presentados en tabla editable
- ✅ Botones Editar/Eliminar/Guardar/Rechazar funcionales
- ✅ Casos guardados desaparecen de tabla inmediatamente
- ✅ Error handling visual y mensajes claros
- ✅ Responsive y accesible

---

### FRONTEND-TASK-003: Componente Editor de Casos — Modal de Edición

**Descripción:**  
Crear modal/drawer para editar campos de un caso individual. Validación de campos obligatorios, categoría OWASP, severidad, y mostrar restricciones según rol del usuario.

**Especificación técnica:**
- Componente: `SecurityTestCaseEditorModal.vue` (Vue 3 + Composition API)
- Modal properties:
  - Ancho: 80% en desktop, 95% en mobile
  - Altura: auto, scroll si contenido largo
  - Cerrable con ✕ o botón "Cancelar"
  - Overlay semi-transparente

- Formulario (dentro del modal):
  - Pestañas o acordeones para secciones:
    1. **Información básica:**
       - Título (text input, 10-150 caracteres, obligatorio)
       - Descripción (textarea, 20-500 caracteres, obligatorio)
       - Severidad (dropdown: Crítico, Alto, Medio, Bajo, Informativo, default Medio, obligatorio)
       - Categoría OWASP (dropdown: Injection, XSS, Broken Access Control, Token Validation, API Security, obligatorio)
       
    2. **Detalles técnicos:**
       - Módulo (text input, obligatorio)
       - Tipo de activo (radio buttons: Web, API, Mobile, Other, obligatorio)
       - Precondiciones (textarea, obligatorio)
       - Pasos de prueba (textarea con formateo, obligatorio)
       - Resultado esperado (textarea, obligatorio)
       
    3. **Información adicional (opcional):**
       - Endpoint (text input)
       - Método HTTP (dropdown: GET, POST, PUT, DELETE, PATCH)
       - Parámetros entrada (textarea)
       - Payload ejemplo (textarea)
       - Rol requerido (text input)
       - Etiquetas (tags input)

  - Validación en tiempo real:
    - Campos obligatorios resaltados con asterisco y borde rojo si vacíos
    - Contador de caracteres en text areas
    - Error específico bajo cada campo (ej: "Debe tener mín. 10 caracteres")
    - Scroll automático al primer error al intentar guardar

  - Severidad por defecto: "Medio" (RN-02)
  - Categoría OWASP: validación obligatoria (RN-01)

  - Estados:
    - Nuevo caso: campos vacíos, severidad = "Medio"
    - Edición de existente: campos prellenados
    - Borrador: puede guardar incompleto (solamente con título, proyecto, creador)

- Botones (footer del modal):
  - "Guardar": guarda completo si todos obligatorios llenan, POST/PUT a backend
  - "Guardar como Borrador": permite incompleto, estado Borrador
  - "Cancelar": cierra modal sin guardar (confirmación si hay cambios)

- Restricciones por rol (visible en UI):
  - Admin: todos los campos editables
  - Líder QA: todos editables excepto eliminación
  - QA Security: todos editables excepto eliminación y reabrir cerrados

- Response handling:
  - ✅ Exitoso (201/200): cierra modal, muestra toast "Caso guardado"
  - ❌ Error (400): resalta campos con error
  - ❌ Error (403): muestra "No tienes permisos para esta acción"
  - ❌ Error (500): muestra "Error al guardar. Intenta nuevamente"

**Trazabilidad:**
- Satisface: §7.2 (Validación de campos obligatorios), §4.3 (Modelo de datos), RN-02 (Severidad por defecto Medio)

**Dependencias:**
- FRONTEND-TASK-002 (se abre desde generador)
- BACKEND-TASK-005 (PUT/POST endpoints)

**Estimación:** 2 horas

**Criterios de Aceptación (UI):**
- ✅ Formulario con todos los campos
- ✅ Validación en tiempo real visible
- ✅ Botón "Guardar" deshabilitado si faltan obligatorios
- ✅ Botón "Guardar como Borrador" permite incompleto
- ✅ Severidad por defecto "Medio"
- ✅ Categoría OWASP obligatoria (bloquea guardado)
- ✅ Scroll al primer error
- ✅ Responsive y accesible

---

### FRONTEND-TASK-004: Componente Biblioteca de Casos — Modo 2: Listado

**Descripción:**  
Implementar tabla de casos con búsqueda, filtros, ordenamiento y estado vacío (§4.5, §7.1 spec refinada).

**Especificación técnica:**
- Componente: `CasesLibraryComponent.vue` (Vue 3 + TypeScript)
- Estructura:
  ```
  CasesLibraryComponent
  ├── Sub-pestañas (internas)
  │   ├── Aprobados
  │   ├── En revisión
  │   ├── Cerrados
  │   ├── Rechazados
  │   └── Mis borradores
  ├── Barra de búsqueda
  ├── Panel de filtros (colapsable)
  ├── Tabla de casos
  └── Paginación
  ```

- Sub-pestañas (tabs internas):
  - **Aprobados**: estado = "Aprobado" (por defecto)
  - **En revisión**: estado = "En revisión"
  - **Cerrados**: estado = "Cerrado"
  - **Rechazados**: estado = "Rechazado"
  - **Mis borradores**: estado = "Borrador" AND creador = usuario actual

- Búsqueda libre:
  - Barra de búsqueda arriba de la tabla
  - Placeholder: "Buscar por título, descripción, ID, endpoint..."
  - Filtra en tiempo real (debounced 300ms)
  - Full-text sobre: título, descripción, ID, endpoint, etiquetas, creador

- Filtros (panel colapsable a la izquierda o desplegable):
  - **Funcionales:**
    - Proyecto (si acceso multi-proyecto)
    - Módulo/Componente (dropdown o select multiple)
    - Tipo de activo (checkboxes: Web, API, Mobile, Other)
  
  - **Seguridad:**
    - Categoría OWASP (select: Injection, XSS, Broken Access Control, Token Validation, API Security)
    - Severidad (checkboxes: Crítico, Alto, Medio, Bajo, Informativo)
    - Prioridad (dropdown: 1-5)
  
  - **Operativos:**
    - Estado (pre-seleccionado según tab activa)
    - Creador (select con search)
    - Origen (radio: IA, Manual, Importado)
    - Rango de fechas (datepickers: creación, última actualización)

  - Botones: "Aplicar filtros", "Limpiar filtros"
  - Filtros se aplican instantáneamente al cambiar (live filtering)

- Filtros rápidos (pills/chips):
  - "🔍 Mis casos"
  - "⚠️ Casos críticos" (severidad = Crítico)
  - "⏳ Pendientes de revisión" (estado = En revisión)
  - "📅 Cerrados esta semana" (estado = Cerrado AND fecha > hace 7 días)
  - "📤 Exportados a Jira" (estado_integración_jira = Exportado)

- Tabla:
  - Columnas (reordables opcionalmente):
    - ☐ Checkbox (seleccionar múltiples)
    - ID (enlace a detalle)
    - Título
    - Estado (badge: colores según estado)
    - Severidad (icono con color: 🔴 Crítico, 🟠 Alto, 🟡 Medio, 🟢 Bajo, ⚪ Informativo)
    - Categoría OWASP
    - Creador
    - Fecha creación
    - Última modificación
    - Acciones (botones dropdown: Ver, Editar, Exportar Jira, Más opciones)

  - Ordenamiento:
    - Clickeable en headers de columnas
    - Flechas: ↑ ASC, ↓ DESC
    - Casos críticos SIEMPRE al inicio (ordenados por fecha DESC)
    - Por defecto: fecha creación DESC

  - Opciones: Ordenar por: fecha creación, severidad, prioridad, estado, nombre, última modificación

  - Paginación:
    - Filas por página: selector (10, 20, 50, 100)
    - Número de página visible
    - Botones: << < > >>
    - Total de registros: "Mostrando 1-20 de 150 casos"

  - Filas con hover:
    - Background ligero
    - Acciones destacadas

- Estado vacío (§7.1):
  - Cuando no hay casos:
    ```
    [Imagen de ilustración vacía]
    "Aún no existen casos de prueba de seguridad para este proyecto."
    "Crea el primer caso manualmente o utiliza el generador asistido por IA 
     para iniciar la cobertura de seguridad."
    
    [Botones de acción]
    "➕ Crear caso de seguridad"
    "✨ Generar con IA"
    ```

- Acciones bulk (cuando hay casos seleccionados):
  - "📤 Exportar a Jira" (múltiples)
  - "🗂️ Cambiar estado"
  - "🗑️ Eliminar" (solo Admin)

- Loading state:
  - Spinner mientras carga datos
  - Skeleton loaders en filas de tabla

- API calls:
  - GET /api/v1/projects/{projectId}/security-test-cases?estado=Aprobado&limit=20&offset=0&search=...&...
  - Parámetros query: estado, search, módulo, severidad, owasp, etc., limit, offset

**Trazabilidad:**
- Satisface: §4.5 (Gestión del listado), §7.1 (Estado vacío), §2.1 (Biblioteca de casos)
- Reglas de negocio: RN-03 (Casos críticos priorizados), RN-06 (Visibilidad aislada por proyecto)

**Dependencias:**
- FRONTEND-TASK-001 (componente padre)
- BACKEND-TASK-005 (APIs de listado)

**Estimación:** 3 horas

**Criterios de Aceptación (UI):**
- ✅ Tabla renderiza con datos
- ✅ Búsqueda filtra en tiempo real
- ✅ Filtros combinables y aplicados
- ✅ Filtros rápidos (pills) funcionan
- ✅ Ordenamiento por múltiples campos
- ✅ Paginación funcional (limit, offset)
- ✅ Casos críticos al inicio siempre
- ✅ Estado vacío guiado con acciones
- ✅ Responsive y accesible

---

### FRONTEND-TASK-005: Componente Detalle de Caso

**Descripción:**  
Crear vista de detalle de un caso individual con información completa, historial de cambios, y acciones según rol (editar, cambiar estado, exportar a Jira).

**Especificación técnica:**
- Componente: `SecurityTestCaseDetailView.vue` (Vue 3 + TypeScript)
- Ruta: `/projects/{projectId}/security-cases/{caseId}`
- Layout:
  ```
  ┌─────────────────────────────────────┐
  │ [← Volver] Caso #SEC-123            │
  │ Estado: [Aprobado] 🟢               │
  │ Severidad: [Crítico] 🔴             │
  └─────────────────────────────────────┘
  
  ┌─────────────────────────────────────┐
  │ Información Principal               │
  │ ├─ Título                           │
  │ ├─ Descripción                      │
  │ ├─ Categoría OWASP                  │
  │ └─ Módulo / Tipo de Activo          │
  └─────────────────────────────────────┘
  
  ┌─────────────────────────────────────┐
  │ Detalles Técnicos                   │
  │ ├─ Precondiciones                   │
  │ ├─ Pasos de Prueba                  │
  │ ├─ Resultado Esperado               │
  │ ├─ Endpoint                         │
  │ └─ Payload Ejemplo                  │
  └─────────────────────────────────────┘
  
  ┌─────────────────────────────────────┐
  │ Integración Jira                    │
  │ Estado: Exportado ✅                │
  │ Link: JIRA-1234                     │
  │ [Reintentar Exportación]            │
  └─────────────────────────────────────┘
  
  ┌─────────────────────────────────────┐
  │ Historial de Auditoría (expandible) │
  │ ├─ 2026-05-28 14:30 | Creado       │
  │ ├─ 2026-05-28 14:45 | Estado→Rev.  │
  │ └─ 2026-05-28 15:00 | Aprobado     │
  └─────────────────────────────────────┘
  
  ┌─────────────────────────────────────┐
  │ [Editar] [Cambiar Estado] [Más...]  │
  └─────────────────────────────────────┘
  ```

- Secciones:

  1. **Header (info crucial):**
     - Botón "← Volver" (back navigation)
     - ID y Título
     - Estado (badge con color)
     - Severidad (badge con color)
     - Botón "⭐ Destacar" (opcionalmente favorito)

  2. **Información Principal (read-only o editable según permisos):**
     - Título
     - Descripción
     - Estado actual (badge)
     - Severidad (editable solo para Admin, Líder QA, QA Security)
     - Categoría OWASP
     - Módulo, Tipo de Activo

  3. **Detalles Técnicos (read-only excepto con permiso EDIT):**
     - Precondiciones
     - Pasos de Prueba (con formato: Step 1, Step 2, etc.)
     - Resultado Esperado
     - Endpoint Afectado (enlace si es URL)
     - Método HTTP
     - Parámetros Entrada
     - Payload Ejemplo

  4. **Metadata (read-only):**
     - Proyecto
     - Creador (nombre + avatar)
     - Fecha Creación
     - Última Modificación (usuario + fecha)
     - Origen (IA/Manual/Importado)
     - Versión

  5. **Integración Jira (conditional):**
     - Estado: "No iniciado", "Exportado", "Pendiente de exportación", "Error"
     - Badge con color según estado
     - Si "Exportado": Link al ticket Jira (abre en nueva ventana)
     - Si "Pendiente": Botón "🔄 Reintentar Exportación"
     - Si error: Tooltip con detalles del error

  6. **Historial de Auditoría (expandible/collapsible):**
     - Tabla con columnas: Acción, Usuario, Fecha, Hora, Detalles
     - Ordenado por fecha DESC (más reciente primero)
     - Acciones mostradas: CREATE, UPDATE, STATE_CHANGE, SEVERITY_CHANGE, DELETE, EXPORT_TO_JIRA, REOPEN
     - Detalles: valores anteriores vs. nuevos (diff view opcional)

  7. **Acciones (según estado y permisos):**
     - Botón "✏️ Editar": abre modal de edición (FRONTEND-TASK-003)
     - Botón "🔄 Cambiar Estado": abre modal de transición (FRONTEND-TASK-006)
     - Botón "📤 Exportar a Jira": abre dialog (FRONTEND-TASK-007)
     - Botón "🗑️ Eliminar": solo Admin, pide confirmación
     - Botón "⋯ Más opciones": dropdown con acciones adicionales
       - Duplicar caso
       - Exportar como PDF
       - Compartir link
       - Copiar a portapapeles

- Transiciones permitidas visibles (según rol):
  - En revisión → Aprobado / Rechazado
  - Aprobado → Cerrado
  - Cerrado → En revisión (si Líder QA/Admin)
  - Cerrado → Eliminado (si Admin)

- Loading state: skeleton loaders

- Error handling: si caso no existe (404), muestra página de error

- URL compartible: usuario puede copiar URL y compartir con otros (con permisos)

**Trazabilidad:**
- Satisface: §2.1 (Acceso a detalle mediante URL), §4.4 (Ciclo de vida), §4.6 (Integración Jira)

**Dependencias:**
- FRONTEND-TASK-001 (componente padre)
- BACKEND-TASK-005 (GET /{id} con auditoría)

**Estimación:** 2.5 horas

**Criterios de Aceptación (UI):**
- ✅ Detalle cargado correctamente desde API
- ✅ Auditoría mostrada con historial completo y ordenado
- ✅ Botones de acción visibles según estado y rol
- ✅ Link a Jira funcional si existe ticket
- ✅ URL compartible y accesible
- ✅ Responsive y accesible

---

### FRONTEND-TASK-006: Gestión de Estados — UI de Transiciones

**Descripción:**  
Implementar UI para cambios de estado (modal con justificación, validación de transiciones permitidas, confirmación visual).

**Especificación técnica:**
- Componente: `StateTransitionModal.vue`
- Modal properties:
  - Título: "Cambiar estado del caso"
  - Contenido: formulario con opciones de transición

- Flujo:
  1. Usuario presiona botón "🔄 Cambiar Estado" en detalle
  2. Modal abre mostrando transiciones permitidas desde estado actual (según matriz §4.4)
  3. Usuario selecciona nuevo estado en radio buttons o dropdown
  4. Si transición requiere justificación (reapertura, rechazo), campo texto aparece
  5. Usuario confirma con botón "Cambiar Estado"
  6. PATCH a backend: `/api/v1/projects/{projectId}/security-test-cases/{id}/state`
  7. Modal cierra, caso actualizado en UI

- Estados y transiciones permitidas (matriz §4.4):
  ```
  Generado:
    → En revisión ✅
  
  En revisión:
    → Aprobado ✅
    → Rechazado ✅ (requiere justificación)
  
  Aprobado:
    → Cerrado ✅
  
  Rechazado:
    → Cerrado ✅
  
  Cerrado:
    → En revisión ✅ (requiere justificación, solo Líder QA/Admin)
    → Eliminado ✅ (solo Admin)
  ```

- Validaciones:
  - Solo mostrar transiciones permitidas en radio buttons
  - Justificación obligatoria para:
    - Rechazo (En revisión → Rechazado)
    - Reapertura (Cerrado → En revisión)
  - Confirmación explícita antes de rechazar o cerrar

- Campos:
  - Selector de estado (radio buttons con descripción corta):
    ```
    ⚪ Aprobado
       "Caso validado y listo para ejecución"
    
    ⚪ Rechazado
       "Caso descartado o no aplicable"
       └─ Justificación: [textarea] (required)
    
    ⚪ Cerrado
       "Caso completado o sin acciones pendientes"
    ```

  - Botones: "Cambiar Estado" (color: primary), "Cancelar"

- Error handling:
  - Si transición no permitida en backend: mostrar error "Esta transición no es permitida"
  - Si falla PATCH: "Error al cambiar estado. Intenta nuevamente"
  - Si usuario sin permisos: "No tienes permisos para realizar esta acción"

**Trazabilidad:**
- Satisface: §4.4 (Ciclo de vida — transiciones permitidas)

**Dependencias:**
- FRONTEND-TASK-005 (detalle donde se abre)
- BACKEND-TASK-004 (validación en service)

**Estimación:** 1.5 horas

**Criterios de Aceptación (UI):**
- ✅ Modal muestra solo transiciones permitidas
- ✅ Justificación obligatoria y visible para transiciones que la requieren
- ✅ PATCH exitoso actualiza UI inmediatamente
- ✅ Error handling visual
- ✅ Responsive

---

### FRONTEND-TASK-007: Exportación a Jira — UI e Integración

**Descripción:**  
Crear interfaz para exportar casos a Jira, mostrar estado de integración, manejar fallos y permitir reintentos.

**Especificación técnica:**
- Componente: `JiraExportDialog.vue`
- Modal/Dialog:
  - Título: "Exportar a Jira"
  - Contenido: formulario de confirmación

- Flujo:
  1. Usuario en detalle presiona "📤 Exportar a Jira"
  2. Dialog abre con confirmación:
     - "¿Deseas exportar este caso a Jira?"
     - Resumen del caso (título, severidad, categoría)
     - Si no configurado: selector de proyecto/tipo issue en Jira
  3. Usuario confirma
  4. POST a `/api/v1/projects/{projectId}/security-test-cases/{id}/export-to-jira`
  5. Spinner visible durante envío
  6. Resultado:
     - ✅ Éxito: "Caso exportado. Ticket Jira: [JIRA-1234]" con link
     - ❌ Fallo: "No fue posible enviar el caso a Jira. La solicitud quedó pendiente para reintento."

- Badge de estado en listado y detalle:
  - ✅ Exportado (verde): "Exportado" + link a ticket Jira
  - ⏳ Pendiente de exportación (amarillo): "Pendiente" + botón "🔄 Reintentar"
  - ❌ Error (rojo): "Error" + tooltip con detalles

- Componente de estado (reusable):
  ```vue
  <JiraExportStatus :case="case" @retry="retryExport" />
  ```

- Botón "🔄 Reintentar Envío":
  - Visible solo si estado = "Pendiente de exportación"
  - POST a `/api/v1/projects/{projectId}/security-test-cases/{id}/retry-jira-export`
  - Feedback: "Reintenando envío..." → spinner
  - Resultado: éxito o error (mismo flujo que exportación)

- Mensajes según estado:
  - Exportado: Verde, checkmark, "Exportado el {fecha}" + link
  - Pendiente: Amarillo, reloj, "Esperando reintento automático..." + botón reintentar manual
  - Error: Rojo, X, "Error: {detalles}" + tooltip

**Trazabilidad:**
- Satisface: §4.6 (Integración con Jira — exportación, fallo, reintento)

**Dependencias:**
- FRONTEND-TASK-005 (detalle)
- BACKEND-TASK-007 (APIs Jira)

**Estimación:** 2 horas

**Criterios de Aceptación (UI):**
- ✅ Exportación exitosa crea link a Jira
- ✅ Fallo muestra badge "Pendiente de exportación"
- ✅ Botón "Reintentar" visible y funcional
- ✅ Mensajes consistentes con especificación
- ✅ Responsive y accesible

---

### FRONTEND-TASK-008: Notificaciones Visuales — Casos Críticos

**Descripción:**  
Implementar notificaciones visuales de UI para casos críticos: badge en listado, ícono de alerta, priorización, y notificación toast al crear/cambiar a crítico.

**Especificación técnica:**
- UI elementos:
  1. **En listado (FRONTEND-TASK-004):**
     - Badge rojo "Crítico" en columna de severidad
     - Icono de alerta (⚠️) junto a título
     - Highlight/background ligero rojo en fila
     - Casos críticos SIEMPRE al inicio (ordenados por fecha DESC)

  2. **En detalle (FRONTEND-TASK-005):**
     - Severidad mostrada prominentemente: "Severidad: 🔴 Crítico"
     - Banner de alerta en top: "⚠️ Este es un caso crítico. Requiere atención inmediata."

  3. **Toast notifications:**
     - Título: "Caso crítico creado"
     - Icono: ⚠️
     - Mensaje: "El caso '{TÍTULO}' fue marcado como crítico. Se ha notificado al equipo de seguridad."
     - Botón de acción: "Ver caso" (navega a detalle)
     - Duración: 5 segundos (no auto-cierra si usuario interactúa)
     - Color: rojo/naranja

  4. **En operaciones:**
     - Al crear un caso con severidad Crítico → toast aparece inmediatamente
     - Al cambiar severidad a Crítico → toast aparece
     - Al cambiar de Crítico a otra severidad → toast: "La severidad fue actualizada"

- Comportamiento de críticos:
  - Siempre al inicio en listados (por defecto, ordenados por fecha DESC)
  - Ordenamiento explícito: "Críticos primero" (setting de usuario si aplica)
  - Búsqueda rápida: filtro "Casos críticos" con 1 click

- CSS/Styling:
  - Badge rojo: #E53935 o similar
  - Icono: ⚠️ o 🔴
  - Highlight fila: rgba(229, 57, 53, 0.1) u overlay suave

**Trazabilidad:**
- Satisface: RN-03 (Tratamiento prioritario de casos críticos — interfaz)

**Dependencias:**
- FRONTEND-TASK-004 (listado)
- FRONTEND-TASK-005 (detalle)

**Estimación:** 1 hora

**Criterios de Aceptación (UI):**
- ✅ Badge rojo visible en casos Crítico
- ✅ Icono de alerta renderizado
- ✅ Toast aparece al crear/cambiar a Crítico
- ✅ Casos críticos ordenados al inicio
- ✅ Banner de alerta en detalle
- ✅ Responsive y accesible

---

### FRONTEND-TASK-009: Control de Acceso — Ocultación de UI sin Permisos

**Descripción:**  
Implementar ocultación de menú, botones y funcionalidades según rol del usuario (§3.2 spec refinada).

**Especificación técnica:**
- Comportamiento de acceso:
  1. **Menú no visible sin permisos:**
     - Menú "Generador de casos de prueba de seguridad" **oculto** si usuario no tiene permiso CREATE_SECURITY_CASE
     - Si accede por URL directa sin permisos: muestra página con mensaje:
       ```
       "No tienes permisos para acceder a este módulo."
       [← Volver]
       ```
     - HTTP 403 Forbidden con error page elegante

  2. **Botones condicionales según permisos:**
     - "📤 Exportar a Jira": visible si tiene EXPORT_TO_JIRA
     - "✏️ Editar": visible si tiene EDIT_SECURITY_CASE
     - "🗑️ Eliminar": visible si tiene DELETE_SECURITY_CASE (solo Admin)
     - "🔄 Cambiar Estado": visible según transición permitida en matriz
     - "🔄 Cambiar Severidad": visible si tiene APPROVE_SECURITY_CASE

  3. **Directiva de gating (Vue):**
     ```vue
     <button v-can="'EXPORT_TO_JIRA'" @click="exportToJira">
       📤 Exportar a Jira
     </button>
     ```
     - Usar directiva custom `v-can` que:
       - Llama a PermissionService
       - Consulta con backend: `v_user_security_permissions`
       - Oculta elemento si permiso no presente

  4. **Comportamiento de error:**
     - Intento de acceso no autorizado → registrado en auditoría (backend)
     - UI muestra error amable al usuario
     - No expone detalles técnicos de permisos

- Directiva custom (ejemplo Vue 3):
  ```typescript
  app.directive('can', (el, binding) => {
    const permission = binding.value
    const hasPermission = checkPermission(permission)
    if (!hasPermission) {
      el.style.display = 'none'
    }
  })
  ```

- Funciones helper:
  - `hasPermission(permission: string): boolean`
  - `can(permission: string): boolean`
  - `canTransition(currentState, targetState): boolean` (basado en matriz)

- Testing:
  - Botones deshabilitados/ocultos para roles sin permisos
  - URLs directas redirigen a 403 sin permisos
  - Intentos de acceso sin permisos registrados

**Trazabilidad:**
- Satisface: §3.2 (Control de acceso al módulo), RN-05 (Creación restringida por permisos)

**Dependencias:**
- FRONTEND-TASK-001 (componente principal)
- BACKEND-TASK-002 (permisos en BD)

**Estimación:** 1 hora

**Criterios de Aceptación (UI):**
- ✅ Menú oculto sin permisos
- ✅ URL directa muestra 403 con mensaje
- ✅ Botones visibles/ocultos según permisos
- ✅ Intento no autorizado maneja gracefully
- ✅ Responsive y accesible

---

## Tareas de Testing Frontend

### TEST-TASK-006: Tests E2E — Generador con IA (UI + Backend)

**Descripción:**  
Tests end-to-end del flujo completo de generación: usuario selecciona prompt, ingresa input, espera respuesta, edita, guarda, ve en biblioteca.

**Especificación técnica:**
- Framework: Cypress 13+ o Playwright 1.40+
- Setup:
  - Backend mock con respuestas N8N pre-configuradas
  - BD de prueba con datos iniciales
  - Usuario autenticado como QA Security

- Escenario completo (happy path):
  ```
  1. Usuario accede a /projects/TEST-PROJECT-1/security-cases
  2. Ve tab "Generar / Crear nuevo" seleccionado
  3. Observa formulario vacío: selector de prompt, textarea input
  4. Selecciona "Seguridad Web Básica" del dropdown
  5. Escribe en textarea: "Historia de Usuario: Como admin, debo crear proyectos..."
  6. Presiona botón "Generar"
  7. Spinner visible con "Tiempo estimado: 3-6 minutos"
  8. Espera simulada: 5 segundos (en test, no 3-6 min)
  9. Tabla de casos aparece con 5 casos generados
  10. Usuario edita caso #1: cambia severidad de "Medio" a "Alto"
  11. Modal se abre con formulario de edición
  12. Usuario presiona "Guardar"
  13. Modal cierra, caso editado queda en tabla
  14. Usuario presiona "Guardar" en caso #1
  15. Toast: "Caso guardado exitosamente"
  16. Caso desaparece de tabla
  17. Usuario cambia a tab "Biblioteca de casos"
  18. Ve caso en estado "Generado" en tabla
  19. Abre detalle del caso presionando sobre él
  20. Verifica todos los campos están prellenados
  21. Presiona "Cambiar Estado"
  22. Modal de transición abre con opción "Aprobado"
  23. Usuario confirma
  24. Estado del caso cambió a "Aprobado"
  25. Presiona "📤 Exportar a Jira"
  26. Dialog de confirmación aparece
  27. Usuario confirma
  28. Spinner mientras se exporta
  29. Éxito: "Ticket Jira: JIRA-1234" con link
  30. Estado de integración muestra "Exportado" ✅
  ```

- Pasos de test (Cypress):
  ```javascript
  describe('FEAT-SEC-01: Generador E2E', () => {
    it('flujo completo: generar → editar → guardar → cambiar estado → exportar', () => {
      cy.login('qa-security@sqai.com')
      cy.visit('/projects/TEST-PROJECT-1/security-cases')
      cy.get('[data-cy=tab-generator]').should('have.class', 'active')
      
      cy.get('[data-cy=prompt-select]').select('Seguridad Web Básica')
      cy.get('[data-cy=input-textarea]').type('Historia de usuario...')
      cy.get('[data-cy=generate-button]').click()
      
      cy.get('[data-cy=loading-spinner]').should('be.visible')
      cy.get('[data-cy=cases-table]', { timeout: 10000 }).should('exist')
      
      // ... más steps
    })
  })
  ```

- Mock de N8N:
  - Interceptar POST a `/api/v1/projects/.../generate-from-ai`
  - Retornar fixture JSON con 5 casos válidos
  - Simular latencia: 2 segundos

- Assertions:
  - Elementos visibles en orden correcto
  - Valores guardados en BD
  - Estados transicionados correctamente
  - Links a Jira funcionan (mock)

**Trazabilidad:**
- Satisface: §5 (Flujo principal), CA-001, CA-007

**Dependencias:**
- FRONTEND-TASK-002, FRONTEND-TASK-003, FRONTEND-TASK-004, BACKEND-TASK-006

**Estimación:** 3 horas

**Criterios de Aceptación (Testing):**
- ✅ Flujo completo ejecutado sin errores
- ✅ Casos guardados correctamente en BD
- ✅ Estados transicionados correctamente
- ✅ Exportación exitosa a Jira (mock)
- ✅ Todos los elementos visuales presentes

---

### TEST-TASK-007: Tests E2E — Control de Acceso y Permisos

**Descripción:**  
Tests E2E que validan permisos: usuario sin permisos no accede, usuario QA Security crea casos, Líder QA aprueba, Admin elimina.

**Especificación técnica:**
- Framework: Cypress 13+
- Escenarios (tests separados):

  1. **Usuario sin permisos:**
     ```
     - Intenta acceder a /projects/TEST-PROJECT-1/security-cases
     - Menú oculto (no aparece en sidebar)
     - Página muestra 403: "No tienes permisos para acceder a este módulo"
     - URL en historial pero no accesible
     ```

  2. **Usuario QA Security:**
     ```
     - Login como qa-security@sqai.com
     - Menú visible: "Generador de casos de seguridad"
     - Crea caso con "Generar con IA"
     - Ve caso en "Biblioteca de casos"
     - Presiona "Cambiar Estado" → En revisión
     - Presiona "Aprobar"
     - NO ve botón "Eliminar"
     - NO ve botón "Reabrir" (solo Líder QA/Admin)
     ```

  3. **Usuario Líder QA:**
     ```
     - Login como lider-qa@sqai.com
     - Ve casos de múltiples QA Security del proyecto
     - Presiona "Reabrir" en caso Cerrado (visible para Líder QA)
     - Solicita justificación, usuario escribe
     - Estado cambia a "En revisión"
     - NO ve botón "Eliminar"
     ```

  4. **Usuario Admin:**
     ```
     - Login como admin@sqai.com
     - Ve todos los casos de la organización
     - Presiona "Eliminar" en caso
     - Confirmación: "¿Estás seguro?"
     - Usuario confirma
     - Caso desaparece (eliminación lógica)
     - Aparece en auditoría como "Eliminado"
     ```

- Fixtures/Setup:
  - BD con múltiples usuarios en diferentes roles
  - Casos de prueba en diferentes estados

- Assertions:
  - Menús visibles/ocultos según rol
  - Botones de acción disponibles/no disponibles
  - Transiciones permitidas según rol
  - Acciones registradas en auditoría

**Trazabilidad:**
- Satisface: §3.2 (Control de acceso), CA-003
- Reglas de Negocio: RN-05, RN-06

**Dependencias:**
- FRONTEND-TASK-009 (control de acceso)
- BACKEND-TASK-002 (permisos en BD)

**Estimación:** 2 horas

**Criterios de Aceptación (Testing):**
- ✅ Usuarios sin permisos bloqueados
- ✅ Menú visible/oculto según permisos
- ✅ Acciones permitidas/denegadas según rol
- ✅ Visualización aislada por proyecto
- ✅ Auditoría registra intentos no autorizados

---

### TEST-TASK-008: Tests E2E — Casos Críticos y Notificaciones

**Descripción:**  
Tests E2E que validan tratamiento de casos críticos: priorización visual, notificaciones, restricción de cierre sin evidencia.

**Especificación técnica:**
- Framework: Cypress 13+
- Escenarios:

  1. **Crear caso crítico:**
     ```
     - Usuario genera caso con N8N mock
     - Abre caso en modal de edición
     - Cambia severidad a "Crítico"
     - Presiona "Guardar"
     - Toast aparece: "Caso crítico creado" ⚠️
     - Toast desaparece después de 5 segundos
     - En biblioteca, caso aparece al inicio (primero en lista)
     - Badge rojo "Crítico" visible
     ```

  2. **Priorización en lista:**
     ```
     - En biblioteca, existen casos: Medio, Alto, Crítico
     - Ordenamiento por defecto: Crítico primero (por fecha DESC)
     - Otros casos abajo
     - Filtro "Casos críticos" muestra solo Crítico
     ```

  3. **Restricción de cierre sin evidencia:**
     ```
     - Usuario abre caso Crítico en detalle
     - Presiona "Cambiar Estado" → Cerrado
     - Sistema bloquea: "Casos críticos requieren evidencia"
     - Usuario añade comentario/evidencia en campo
     - Presiona "Cerrado" nuevamente
     - Estado cambia exitosamente
     ```

  4. **Banner de alerta:**
     ```
     - Caso Crítico abierto en detalle
     - Banner naranja aparece en top: "⚠️ Este es un caso crítico..."
     - Banner desaparece si severidad cambia a no-crítica
     ```

- Fixtures:
  - Caso mock en severidad Crítico
  - Notificaciones capturadas (si aplica)

- Assertions:
  - Toast visible con mensaje correcto
  - Orden de casos respeta críticos primero
  - Cierre sin evidencia bloqueado
  - Banner mostrado para críticos

**Trazabilidad:**
- Satisface: RN-03 (Tratamiento prioritario)

**Dependencias:**
- FRONTEND-TASK-008 (notificaciones)
- BACKEND-TASK-004 (validación de cierre)

**Estimación:** 1.5 horas

**Criterios de Aceptación (Testing):**
- ✅ Toast de notificación aparece al crear/cambiar a Crítico
- ✅ Casos críticos priorizados visualmente
- ✅ Cierre sin evidencia bloqueado
- ✅ Cierre con evidencia exitoso
- ✅ Banner de alerta mostrado

---

## Tareas de Documentación Funcional

### DOC-TASK-002: Guía de Usuario — Manual Funcional

**Descripción:**  
Documentar cómo usar el módulo: acceso, generación con IA, búsqueda, filtros, exportación a Jira, gestión de casos críticos.

**Contenido:**

1. **Introducción y Objetivos**
   - Qué es el módulo de Casos de Prueba de Seguridad
   - Beneficios para QA
   - Que NO es: no ejecuta los casos (ejecución es FEAT-SEC-02)

2. **Acceso y Permisos**
   - Dónde encontrar el módulo en el menú
   - Quién puede acceder (roles)
   - Si no tienes acceso: cómo solicitarlo

3. **Flujo Principal: Generación de Casos con IA**
   - Paso a paso: seleccionar prompt → ingresar información → generar
   - Tiempos estimados (3-6 minutos)
   - Qué hacer mientras espera
   - Editar casos generados
   - Guardar vs. Rechazar
   - Dónde aparecen los casos guardados

4. **Biblioteca de Casos: Consulta y Gestión**
   - Cómo acceder a la biblioteca
   - Sub-pestañas: Aprobados, En revisión, Cerrados, Rechazados, Mis borradores
   - Búsqueda: ejemplos de búsquedas útiles
   - Filtros: cómo combinarlos, cuándo usarlos
   - Ordenamiento: casos críticos primero
   - Paginación

5. **Detalle de Caso: Información Completa**
   - Qué información contiene un caso
   - Cómo abrir un caso desde tabla
   - URL directa y compartible
   - Historial de auditoría: quién hizo qué y cuándo

6. **Gestión de Estado: Ciclo de Vida del Caso**
   - Estados posibles: Borrador, Generado, En revisión, Aprobado, Rechazado, Cerrado
   - Transiciones permitidas
   - Cuándo usar cada estado
   - Cambiar estado: pasos con capturas

7. **Casos Críticos: Notificaciones y Restricciones**
   - Qué es un caso crítico
   - Cómo identificarlos (badge rojo)
   - Dónde aparecen (inicio de lista)
   - Notificaciones al equipo
   - Restricción: no se pueden cerrar sin evidencia
   - Cambiar severidad: cuándo y cómo

8. **Exportación a Jira: Integración**
   - Cuándo exportar (estados permitidos)
   - Botón "Exportar a Jira"
   - Estados de exportación: Exportado, Pendiente, Error
   - Reintentar exportación fallida
   - Link al ticket Jira

9. **Casos de Uso Comunes**
   - Caso 1: "Generar 5 casos de seguridad para nuevo login endpoint"
   - Caso 2: "Revisar y aprobar casos para auditoría"
   - Caso 3: "Exportar casos a Jira para ejecución"
   - Caso 4: "Filtrar casos críticos para investigación"

10. **FAQ (Preguntas Frecuentes)**
    - "¿Cuánto tarda la generación?" → 3-6 minutos
    - "¿Puedo editar un caso ya generado?" → Sí, en cualquier estado
    - "¿Se ejecutan los casos desde aquí?" → No, ver FEAT-SEC-02
    - "¿Puedo compartir un caso con compañeros?" → Sí, URL compartible
    - "¿Qué pasa si genero por error casos inútiles?" → Puedes rechazarlos o deletearlos

11. **Screenshots/GIFs**
    - Flujo generación (5-6 pantallazos)
    - Flujo biblioteca (3-4 pantallazos)
    - Cambio de estado (2 pantallazos)
    - Exportación a Jira (2 pantallazos)

12. **Troubleshooting**
    - "Error: 'No tienes permisos'" → Contacta a admin
    - "Error: 'Caso no guardado'" → Verifica conexión, intenta nuevamente
    - "N8N tardó más de 10 minutos" → Intenta generar nuevamente
    - "Jira dice ticket ya existe" → Verificar si ya fue exportado

13. **Contacto y Soporte**
    - Email/canal de soporte
    - Reportar bugs: dónde y cómo

**Formato:** Markdown en `README_FEAT-SEC-01_USER_GUIDE.md`
- Incluir badges, emojis, tablas
- Ejemplos prácticos
- Capturas de pantalla (PNG)
- GIFs de flujos clave

**Dependencias:**
- Frontend completado

**Estimación:** 2 horas

**Criterios de Aceptación (Docs):**
- ✅ Guía clara y fácil de seguir
- ✅ Todos los flujos principales documentados
- ✅ Screenshots actualizadas y legibles
- ✅ Ejemplos prácticos
- ✅ FAQ cubre preguntas comunes
- ✅ Troubleshooting útil

---

## Matriz de Dependencias

| Tarea | Fase | Dependencias | Duración | Paralizable |
|-------|------|---|---|---|
| FRONTEND-TASK-001 | 1 | BACKEND-TASK-005 | 1.5h | No |
| FRONTEND-TASK-002 | 2 | TASK-001, BACKEND-TASK-006 | 2.5h | No |
| FRONTEND-TASK-003 | 2 | TASK-002 | 2h | Sí, con TASK-002 |
| FRONTEND-TASK-004 | 3 | TASK-001, BACKEND-TASK-005 | 3h | Sí, con TASK-002/003 |
| FRONTEND-TASK-005 | 3 | TASK-001, BACKEND-TASK-005 | 2.5h | Sí, con TASK-004 |
| FRONTEND-TASK-006 | 3 | TASK-005, BACKEND-TASK-004 | 1.5h | Sí, con TASK-005 |
| FRONTEND-TASK-007 | 4 | TASK-005, BACKEND-TASK-007 | 2h | Sí, con TASK-006 |
| FRONTEND-TASK-008 | 4 | TASK-004, TASK-005 | 1h | Sí, con TASK-007 |
| FRONTEND-TASK-009 | 5 | TASK-001, BACKEND-TASK-002 | 1h | No |
| TEST-TASK-006 | 6 | TASK-002, TASK-003, TASK-004 | 3h | No |
| TEST-TASK-007 | 6 | TASK-009, BACKEND-TASK-002 | 2h | Sí, con TEST-TASK-006 |
| TEST-TASK-008 | 6 | TASK-008, BACKEND-TASK-004 | 1.5h | Sí, con otros tests |
| DOC-TASK-002 | 7 | Todas frontend | 2h | No |

---

## Stack Tecnológico Recomendado

### Framework & Lenguaje
- **Vue 3** (Composition API) O **React 18+** (Hooks)
- **TypeScript 5+** (strongly recommended)
- **Vite 5+** (build tool) o **Create React App 5+**

### Routing
- **Vue Router 4** (Vue) o **React Router 6+** (React)
- Rutas: `/projects/{projectId}/security-cases`, `/projects/{projectId}/security-cases/{caseId}`

### State Management
- **Pinia** (Vue) o **Redux Toolkit** / **Zustand** (React)
- Para: user authentication, permissions, project context

### HTTP Client
- **Axios 1.6+** o **Fetch API**
- Interceptores para auth (JWT)
- Error handling globalizado

### UI Components
- **Material UI 5+**, **Ant Design 5+**, o **Tailwind CSS 3+**
- O componentes custom del design system de SQAi
- Componentes reutilizables: Tabs, Modal, Table, Dropdown, Toast

### Form Handling
- **VeeValidate 4+** (Vue) + **Yup**/**Zod** para validación
- O **React Hook Form** + **Zod** (React)
- Validación en tiempo real

### Testing
- **Cypress 13+** (E2E)
- O **Playwright 1.40+** (E2E alternativa)
- **Vitest** (unit tests)
- **Testing Library** (component tests)

### Date/Time
- **Day.js** o **date-fns** (lightweight)

### Notifications/Toast
- Componente custom o librería: **Toastify**, **Sonner**, **react-hot-toast**

### Development Tools
- **ESLint** (linting)
- **Prettier** (code formatting)
- **Husky** (git hooks)

---

## Guía de Integración con APIs Backend

### Base URL
```javascript
const API_BASE_URL = process.env.REACT_APP_API_URL || 'http://localhost:8080/api/v1'
```

### Endpoints Consumidos por Frontend

#### Listar casos
```
GET /projects/{projectId}/security-test-cases
Query params: estado, search, módulo, severidad, owasp, creador, origin, 
             fecha_creacion_from, fecha_creacion_to, limit, offset, sort

Response: {
  status: 'success',
  data: [
    {
      id: 'uuid',
      titulo: 'string',
      estado: 'enum',
      severidad: 'enum',
      categoriaOwasp: 'enum',
      modulo: 'string',
      creador: { id, nombre, avatar },
      fechaCreacion: 'ISO date',
      ...
    }
  ],
  totalCount: number,
  page: number,
  pageSize: number
}
```

#### Obtener detalle
```
GET /projects/{projectId}/security-test-cases/{caseId}

Response: {
  status: 'success',
  data: { ...case object completo... },
  auditTrail: [ ...historial... ]
}
```

#### Crear caso
```
POST /projects/{projectId}/security-test-cases
Body: { titulo, descripcion, categoriaOwasp, severidad, modulo, tipo_activo, precondiciones, pasos, resultado_esperado, ... }

Response: { status: 'success', data: { id, ...caso... } }
```

#### Cambiar estado
```
PATCH /projects/{projectId}/security-test-cases/{caseId}/state
Body: { newState, justification: 'optional' }

Response: { status: 'success', data: { ...caso actualizado... } }
```

#### Cambiar severidad
```
PATCH /projects/{projectId}/security-test-cases/{caseId}/severity
Body: { newSeverity }

Response: { status: 'success', data: { ...caso actualizado... } }
```

#### Generar con IA
```
POST /projects/{projectId}/security-test-cases/generate-from-ai
Body: { promptType, input, inputType: 'optional' }

Response: {
  status: 'success',
  data: [ { titulo, descripcion, categoriaOwasp, ... }, ... ]
}
```

#### Exportar a Jira
```
POST /projects/{projectId}/security-test-cases/{caseId}/export-to-jira

Response: { status: 'success', data: { ticketJiraId: 'JIRA-1234', ... } }
```

#### Reintentar exportación
```
POST /projects/{projectId}/security-test-cases/{caseId}/retry-jira-export

Response: { status: 'success', data: { ...caso... } }
```

#### Obtener auditoría
```
GET /projects/{projectId}/security-test-cases/{caseId}/audit-trail

Response: { status: 'success', data: [ { accion, usuario, fecha, valores_anteriores, valores_nuevos, ... }, ... ] }
```

### Headers Requeridos
```javascript
headers: {
  'Content-Type': 'application/json',
  'Authorization': `Bearer ${jwtToken}`,
  'X-Project-ID': projectId,  // si el backend lo requiere
  'X-Trace-ID': generateTraceId()  // para debugging
}
```

### Error Responses
```javascript
// Error 400 Bad Request
{ status: 'error', error: 'Validación falló', details: { campo: 'error específico' } }

// Error 403 Forbidden
{ status: 'error', error: 'No tienes permisos para esta acción' }

// Error 404 Not Found
{ status: 'error', error: 'Caso no encontrado' }

// Error 409 Conflict
{ status: 'error', error: 'Transición de estado no permitida' }

// Error 500 Internal Server Error
{ status: 'error', error: 'Error interno del servidor' }
```

---

**Documento generado por:** GitHub Copilot  
**Fecha:** 2026-05-28  
**Versión:** 1.0  
**Duración Total Frontend:** ~22.5 horas (~3 días full-time)
