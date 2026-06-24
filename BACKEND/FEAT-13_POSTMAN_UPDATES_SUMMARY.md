# FEAT-13 — Actualización a Arquitectura Postman-like

**Fecha:** 16 Abril 2026  
**Versión:** 2.0 (Postman-like)  
**Cambios principales:** Integración de patrones visuales y funcionales de Postman

---

## 📊 Resumen de Cambios

El documento **FEAT-13_ATOMIC_TASKS_BREAKDOWN.md** ha sido completamente reconfigurado para implementar una **arquitectura y UX tipo Postman**. Esto afecta tanto al Backend como al Frontend, y cómo se modelan las características del módulo.

### Comparativa: Antes vs Después

| Aspecto | **Antes (v1)** | **Después (v2 — Postman-like)** |
|---|---|---|
| Modelo de datos | Script plano, URL base fija | **Collections** (jerarquía) + **Environments** (variables {{var}}) |
| Gestión de requests | Formulario tradicional | **Editor visual Postman-like** con tabs |
| Variables | Secretos estáticos | **Variables dinámicas de Ambiente** ({{apiKey}}, {{baseUrl}}, etc.) |
| Pre/Post scripts | No incluido | **Pre-request Scripts** (JavaScript) + **Tests/Assertions** (Postman-style) |
| Interfaz Frontend | Layout plano | **Sidebar jerárquico Collections** + **Panel central con tabs** |
| Import | Postman/Swagger/cURL | **Postman-compatible Collections** in/out |
| Ambientes | Campo "environment" | **Entidad firstclass** con variables, import/export |
| UI paradigm | Formulario CRUD | **Postman UI/UX** (method dropdown, key-value editors, etc.) |

---

## 🎯 Nouvelles Tareas Backend

### BK-05.5: PerformanceCollectionService

- **Propósito:** Gestionar colecciones (análogo a Postman Collections)
- **Responsabilidades:**
  - Crear/editar/eliminar colecciones
  - Agrupar scripts dentro de colecciones
  - Reordenar scripts (drag-drop friendly)
  - Exportar colección como JSON (Postman-compatible)
- **Estimación:** 2.5 horas
- **Impacto:** Permite jerarquía Organization → Collection → Script

### BK-05.6: PerformanceEnvironmentService

- **Propósito:** Gestionar ambientes y variables dinámicas
- **Responsabilidades:**
  - Crear/editar/eliminar ambientes
  - Gestionar variables per-ambiente ({{variable}})
  - Resolver variables dinámicamente en requests
  - Validar referencias de variables
  - Soportar variables tipo Secret (no visibles)
- **Estimación:** 3 horas
- **Impacto:** Habilita parametrización dinámica análoga a Postman Environments

### Database Schema Enhancements (BK-01)

**Nuevas tablas:**
```sql
- performance_collection
- performance_environment
- performance_environment_variable
- performance_script_pre_script
- performance_script_post_script
```

**Cambios en tuplas existentes:**
- `performance_script` ahora referencia `performance_collection_id` y `performance_environment_id`

---

## 🎯 Nuevas Tareas Frontend

### FR-03: Editor de Requests (Postman Builder)

- **Layout Postman-like:** URL bar with method dropdown
- **Tabs:**
  - **Builder:** Constructor visual (Params, Body, Headers)
  - **Config:** Metadatos del script
  - **Pre-request Script:** JavaScript ejecutable
  - **Tests:** Assertions/validaciones Postman-style
  - **Auth:** Selector de Auth Provider
- **Features:**
  - Syntax highlighting (JSON, XML, JavaScript)
  - Variables inline con {{variable}} autocomplete
  - Key-value editors (Postman UI)
  - Variable Inspector (muestra contexto dinámico)
  - Draft auto-saves
- **Estimación:** 5 horas (vs 4 en v1)

### FR-06.5: Gestión de Ambientes (Postman Environments)

- **Propósito:** Interfaz para gestionar ambientes y variables
- **Features:**
  - Tabla/cards de ambientes (CRUD)
  - Key-value editor para variables (Postman-style)
  - Selector de tipo (Text, Secret, Number, Boolean)
  - Import/Export como JSON
  - Preview de valores resueltos
  - Validación de referencias
- **Estimación:** 3 horas
- **Impacto:** Permite switching de "ambientes" entre staging/qa/dev/prod

### FR-02: Sidebar Jerárquico (Postman Collections)

- **Layout tipo Postman:** Sidebar expandible con estructura Collection → Scripts
- **Features:**
  - Árbol jerárquico (expandable/collapsible)
  - Búsqueda en tiempo real
  - Filtros por estado/tipo
  - Context menu (nueva colección, nuevo script, editar, duplicar, eliminar)
  - Selector de Ambiente (dropdown Postman-style)
  - Drag-drop reordenamiento
- **Estimación:** 3 horas

---

## 📈 Statistiques Actualizadas

| Métrica | **v1** | **v2 (Postman)** | **Cambio** |
|---|---|---|---|
| Total tareas | 48 | 51 | +3 |
| Tareas Backend | 12 | 14 | +2 (BK-05.5, BK-05.6) |
| Tareas Frontend | 10 | 11 | +1 (FR-06.5) |
| Esfuerzo secuencial | ~135h | ~145h | +10h |
| Esfuerzo paralelizado | ~65h | ~70h | +5h |

---

## 🏗️ Impacto en Arquitectura

### Backend

```
DB Schema:
  Organization
    ├─ Collection
    │   └─ Script
    │       ├─ Step
    │       ├─ Pre-request Script
    │       └─ Post-request (Tests)
    ├─ Environment
    │   ├─ Variable ({{base_url}}, {{api_key}}, ...)
    │   └─ Secret Variables
    └─ Execution

Services:
  PerformanceCollectionService (NEW)
  PerformanceEnvironmentService (NEW)
  PerformanceScriptService (existing)
  PerformanceExecutionService (existing)
```

### Frontend

```
Layout (Postman-like):
┌─────────────────────────────────────────────────┐
│  Header (Logo, User, Environment selector)      │
├──────────────────┬──────────────────────────────┤
│  Sidebar         │  Main Panel (Dynamic)        │
│  Collections     │  ┌────────────────────────┐  │
│  ├─ Collection A │  │ Tabs:                  │  │
│  │  ├─ Script 1  │  │ [Builder] Config Auth  │  │
│  │  ├─ Script 2  │  │                        │  │
│  │  └─ ...       │  │ URL bar with method    │  │
│  ├─ Collection B │  │ [GET] {{baseUrl}}/api  │  │
│  │  └─ ...       │  │                        │  │
│  │               │  │ [Params] [Body] [...]  │  │
│  │ [+] New       │  │                        │  │
│  │ Search...     │  └────────────────────────┘  │
│  │               │                               │
│  │ Env Selector  │                               │
│  │ [► Staging]   │                               │
│                  │                               │
└──────────────────┴──────────────────────────────┘
```

---

## 🔄 Flujos Principales (Postman-aware)

### 1. Crear Script en Colección

```
User selects Collection
  ↓
Clicks [+ New Request]
  ↓
Editor abre con tabs (Builder, Config, Pre-script, Tests)
  ↓
Usuario configura:
  - Method (GET, POST, etc.)
  - URL con {{variables}} del ambiente
  - Params, Headers, Body (key-value editors Postman-style)
  - Pre-request Script (JavaScript)
  - Tests/Assertions
  ↓
Save → Script guardado en Collection
```

### 2. Usar Ambiente

```
User selects Environment from dropdown
  ↓
Variables {{apiKey}}, {{baseUrl}} se resuelven en tiempo real
  ↓
Request se ejecuta con valores del ambiente
  ↓
En siguiente switch a otro ambiente → variables se re-resuelven
```

### 3. Gestionar Variables de Ambiente

```
Click "Manage Environments"
  ↓
Abre vista de Environments (similar a Postman)
  ↓
User edit ambiente:
  - Agrega variables (basUrl, apiKey, token, timeout, etc.)
  - Tipos: Text, Secret, Number, Boolean
  - Secret variables no visibles después de guardar
  ↓
Click "Export" → JSON descargable (Postman-compatible)
```

---

## 📝 Referencias a Postman

**Features emuladas de Postman:**

1. **Collections:** Jerarquía de solicitudes organizadas
2. **Environments:** Variables {{var}} resolubles per-ambiente
3. **Pre-request Scripts:** Código JavaScript pre-ejecución
4. **Tests:** Validaciones post-respuesta (Postman-style)
5. **Request Builder:** Tab-based editor visual (Method, URL, Params, Body, Auth)
6. **Variable Inspector:** Preview de variables activas
7. **Import/Export:** Colecciones en JSON (compatible Postman)
8. **Key-Value Editors:** Para headers, params, form-data

**No implementado en v2.0:**
- Scripts de Collection-level (solo request-level)
- Postman Flows (visually linked requests)
- Postman Cloud sync
- Role-based access dentro de colecciones (puede agregarse después)

---

## 🚀 Path Crítico (Actualizado)

```
BK-01 (Schema +Collections+Env)
  ↓
BK-02 (JPA Entities +Collection+Environment)
  ↓
BK-03 (Repos)
  ↓
BK-04 (Validator)
  ↓
[Paralelo]
BK-05 (ScriptService)
BK-05.5 (CollectionService) ← NEW
BK-05.6 (EnvironmentService) ← NEW
BK-06 (SecretService)
BK-07 (ExecutionService)
BK-09 (TemplateService)
BK-10 (ResultsService)
  ↓
BK-11 (Controller)
  ↓
[Paralelo]
FR-01 (Layout Postman-like)
FR-02 (Sidebar Collections)
FR-03 (Editor de Requests)
FR-06.5 (Ambientes) ← NEW
FR-07 (Ejecución Realtime)
FR-08 (Resultados)
```

**Estimación:** ~70 horas en paralelo máximo

---

## 📋 Matriz de Impacto

| Componente | Cambio | Impacto |
|---|---|---|
| **Database** | +3 tablas (Collection, Environment, Env Variables, Pre/Post Scripts) | Alto (schema foundation) |
| **Backend Services** | +2 nuevos servicios (Collection, Environment) | Medio (nuevas responsabilidades) |
| **API Contracts** | +2 nuevos controladores (collections, environments) | Medio (nuevos endpoints) |
| **Frontend Components** | Rediseño completo a Postman-style | Alto (UI fundamental) |
| **UI/UX** | Cambio paradigma (Postman-like) | Alto (visual y funcional) |
| **Testing** | +tests para nuevos servicios/components | Bajo (cuantitativo) |
| **n8n Workflows** | Sin cambios en diseño (usan APIs existentes) | Bajo (transparente) |

---

## ✅ Validación de Lineamientos Originales

- ✅ **Granularidad:** Todas < 4-5 horas
- ✅ **Trazabilidad:** Cada tarea mapea a RN, escenarios BDD, especificación
- ✅ **Orden y dependencias:** Respeta lógica técnica, diagrama incluido
- ✅ **Testing:** Tests unitarios + integración + E2E
- ✅ **Documentación:** README, API, manual usuario, técnica, guías
- ✅ **n8n integration:** Workflows para eventos, scheduled tasks, webhooks
- ✅ **Postman-like:** Nuevo — Collections, Environments, Request Builder visual, Pre-scripts, Tests

---

## 📚 Documentación de Referencia

- **FEAT-13_ATOMIC_TASKS_BREAKDOWN.md** — Plan técnico completo (actualizado)
- **FEAT-13_functional_spec_v6.md** — Especificación funcional original
- **FEAT-13_technical_spec.md** — Especificación técnica original

---

**Estado:** ✅ Listo para iniciación de desarrollo  
**Versión documento:** 2.0 (Postman-like)  
**Última actualización:** 16 Abril 2026
