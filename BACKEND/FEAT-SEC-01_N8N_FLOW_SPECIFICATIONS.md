# FEAT-SEC-01: Especificaciones de N8N para Generación de Casos de Prueba de Seguridad

**Versión:** 1.0  
**Fecha:** 2026-05-28  
**Audiencia:** Equipo de N8N, Encargado del flujo de IA  
**Basado en:** spec_refinado_FEAT-SEC-01 §4.1, §4.1.1, §4.1.2

---

## 📋 Tabla de Contenidos

1. [Resumen Ejecutivo](#resumen-ejecutivo)
2. [Opciones de Prompts Disponibles](#opciones-de-prompts-disponibles)
3. [Prompt Maestro (Flexible)](#prompt-maestro-flexible)
4. [Prompts Especializados](#prompts-especializados)
5. [Estructura de Inputs](#estructura-de-inputs)
6. [Salida Esperada](#salida-esperada)
7. [JSON Schema para Validación](#json-schema-para-validación)
8. [Error Handling](#error-handling)
9. [Ejemplos Completos](#ejemplos-completos)

---

## Resumen Ejecutivo

El módulo de Generación de Casos de Prueba de Seguridad de SQAi requiere un flujo N8N que:

1. **Recibe** una llamada HTTP con:
   - Tipo de prompt de seguridad (6 opciones)
   - Insumo base del usuario (Historia de Usuario, descripción de endpoint, flujo funcional, etc.)
   - Contexto del proyecto

2. **Procesa** el insumo con IA para generar casos de prueba de seguridad clasificados por OWASP

3. **Retorna** un JSON estructurado con múltiples casos de prueba listos para guardarse en BD

4. **Valida** que la respuesta cumpla el schema especificado antes de enviar al backend

5. **Gestiona errores** con timeouts, reintentos y logging

---

## Opciones de Prompts Disponibles

El usuario de SQAi puede elegir uno de los siguientes prompts especializados:

| # | Nombre | Descripción | Enfoque Principal | Categorías OWASP Esperadas |
|---|--------|---|---|---|
| 1 | **Seguridad Web Básica** | Validaciones generales para aplicaciones web | Input validation, autenticación, sesiones, control de acceso | XSS, Injection, Broken Access Control |
| 2 | **Seguridad API REST** | Pruebas específicas para APIs REST/JSON | Autenticación API, rate limiting, CORS, validación de tokens | Token Validation, API Security, Injection |
| 3 | **Autenticación y Sesiones** | Enfoque profundo en mecanismos de login y gestión de sesiones | Manejo seguro de credenciales, expiración, session fixation | Token Validation, Broken Access Control |
| 4 | **Control de Acceso** | Validación de permisos y roles | RBAC, ABAC, escalación de privilegios | Broken Access Control |
| 5 | **Validación de Inputs** | Pruebas exhaustivas de sanitización y validación | SQL Injection, XSS, command injection | Injection, XSS |
| 6 | **OWASP Top 10** | Cobertura completa de Top 10 OWASP 2021 | A01-A10 OWASP | Todos |

---

## Prompt Maestro (Flexible)

Este es el prompt **general y flexible** que puede adaptarse a cualquiera de las 6 opciones. El backend envía el tipo de prompt y el insumo, y N8N usa este template base.

### Estructura General

```
Eres un experto en seguridad de aplicaciones y pruebas de seguridad (OWASP). 

Tu tarea es generar casos de prueba de seguridad bien estructurados basados en el tipo de prueba solicitado y la información funcional proporcionada.

## CONTEXTO

**Tipo de prueba solicitada:** {PROMPT_TYPE}
**Información funcional proporcionada:** {USER_INPUT}
**Proyecto:** {PROJECT_NAME}
**Organización:** {ORG_NAME}

## INSTRUCCIONES GENERALES

1. **Genera ENTRE 3 y 7 casos de prueba** de seguridad relevantes para el contexto dado.
   - Si hay pocos detalles, genera 3-4 casos amplios.
   - Si hay muchos detalles, genera 5-7 casos específicos.

2. **Cada caso debe incluir:**
   - Título corto y descriptivo
   - Descripción detallada del objetivo de prueba
   - Categoría OWASP (una sola de: Injection, XSS, Broken Access Control, Token Validation, API Security)
   - Módulo o componente afectado (inferido del insumo)
   - Tipo de activo (Web, API, Móvil, Otro)
   - Precondiciones necesarias para ejecutar el caso
   - Pasos de prueba detallados (paso 1, paso 2, ..., paso N)
   - Resultado esperado (comportamiento seguro esperado)
   - Severidad estimada (Crítico, Alto, Medio, Bajo, Informativo)
   - Endpoint afectado (si aplica)
   - Método HTTP (GET, POST, PUT, DELETE, PATCH, si aplica)
   - Parámetros de entrada o payload de ejemplo
   - Rol requerido para ejecutar (si aplica)

3. **Valida que cada caso sea:**
   - Ejecutable manualmente por un QA
   - Específico y no genérico
   - Libre de información sensible (PII, credenciales reales, etc.)
   - Alineado con OWASP Top 10

4. **Revisa la categoría OWASP** asignada a cada caso:
   - Si el tipo de prueba es "Seguridad Web Básica" → enfoca en XSS, Injection, Broken Access Control
   - Si es "Seguridad API REST" → enfoca en Token Validation, API Security, Injection
   - Si es "Autenticación y Sesiones" → enfoca en Token Validation
   - Si es "Control de Acceso" → enfoca en Broken Access Control
   - Si es "Validación de Inputs" → enfoca en Injection, XSS
   - Si es "OWASP Top 10" → distribuye entre las 5 categorías disponibles

5. **Severidad por defecto:**
   - Genera severidad inicial (Crítico, Alto, Medio, Bajo, Informativo)
   - El usuario podrá ajustarla después en la UI

6. **Prioridad automática (calculada internamente en el backend):**
   - Crítico → Prioridad 1
   - Alto → Prioridad 2
   - Medio → Prioridad 3
   - Bajo → Prioridad 4
   - Informativo → Prioridad 5

## FORMATO DE SALIDA

Retorna un JSON válido en el siguiente formato (ver schema en §7):

\`\`\`json
{
  "success": true,
  "status": "generated",
  "generatedAt": "2026-05-28T14:30:00Z",
  "promptType": "{PROMPT_TYPE}",
  "inputType": "{INPUT_TYPE}",
  "caseCount": 5,
  "cases": [
    {
      "title": "...",
      "description": "...",
      "owaspCategory": "Injection",
      "module": "...",
      "assetType": "Web|API|Mobile|Other",
      "preconditions": "...",
      "testSteps": "Step 1: ...\nStep 2: ...",
      "expectedResult": "...",
      "severity": "Medio",
      "endpoint": "...",
      "httpMethod": "GET|POST|PUT|DELETE|PATCH",
      "inputParameters": "...",
      "requiredRole": "...",
      "tags": ["..."]
    },
    ...
  ],
  "warnings": [],
  "metadata": {
    "model": "gpt-4 / claude-3 / etc.",
    "tokensUsed": 2341,
    "processingTimeMs": 5240
  }
}
\`\`\`

---

## ESPECIFICACIONES ADICIONALES

{PROMPT_SPECIFIC_SECTION}

---

## VALIDACIONES FINALES

- ❌ Rechaza si:
  - Menos de 3 casos generados
  - Algún caso sin título o descripción
  - Categoría OWASP inválida
  - JSON malformado

- ⚠️ Advierte (warnings) si:
  - Algún caso contiene datos sensibles (será sanitizado en backend)
  - Dificultad detectada muy alta o muy baja

---

Ahora, procesa la solicitud y retorna el JSON.
```

---

## Prompts Especializados

### 1. Prompt: Seguridad Web Básica

```
{PROMPT_MAESTRO}

PROMPT_SPECIFIC_SECTION = """
## ENFOQUE: Seguridad Web Básica

Genera casos de prueba enfocados en vulnerabilidades comunes de aplicaciones web:
- Cross-Site Scripting (XSS)
- SQL Injection
- Control de acceso deficiente
- Validación insuficiente de inputs
- Manejo inseguro de sesiones

Considera:
- Formularios y endpoints HTTP
- Autenticación y autorización básica
- Almacenamiento de datos en navegador (cookies, localStorage)
- Redirecciones y navegación

Ejemplos de categorías OWASP esperadas:
- Injection (SQL Injection, comando injection)
- XSS (Reflected, Stored)
- Broken Access Control (acceso a recursos no autorizados)
"""
```

---

### 2. Prompt: Seguridad API REST

```
{PROMPT_MAESTRO}

PROMPT_SPECIFIC_SECTION = """
## ENFOQUE: Seguridad API REST

Genera casos de prueba específicos para APIs REST/JSON:
- Validación de tokens (JWT, OAuth, API Key)
- Autenticación de API
- Autorización granular
- Rate limiting
- CORS misconfiguration
- Validación de input en payloads JSON
- Respuestas que exponen información sensible

Considera:
- Métodos HTTP (GET, POST, PUT, DELETE, PATCH)
- Headers de autenticación (Authorization, API-Key)
- Payloads JSON en body
- Códigos de estado HTTP
- Respuestas de error informativas

Ejemplos de categorías OWASP esperadas:
- Token Validation (JWT tampering, token replay)
- API Security (API enumeration, mass assignment)
- Injection (JSON injection)
- Broken Access Control (acceso a datos de otros usuarios)
"""
```

---

### 3. Prompt: Autenticación y Sesiones

```
{PROMPT_MAESTRO}

PROMPT_SPECIFIC_SECTION = """
## ENFOQUE: Autenticación y Sesiones

Genera casos de prueba profundos sobre mecanismos de login y gestión de sesiones:
- Ataques de fuerza bruta en login
- Reutilización de sesiones (Session Fixation)
- Expiración insuficiente de tokens
- Gestión insegura de credenciales
- Recuperación de contraseña insegura
- Multi-factor authentication (MFA) bypass
- Validación de email/teléfono en signup

Considera:
- Credenciales por defecto
- Contraseñas débiles
- Tokens sin expiración
- Cookies sin httpOnly/Secure flags
- Logout incompleto

Ejemplos de categorías OWASP esperadas:
- Token Validation (token lifetime, token tampering)
- Broken Access Control (session hijacking)
- Injection (en campos de credenciales)
"""
```

---

### 4. Prompt: Control de Acceso

```
{PROMPT_MAESTRO}

PROMPT_SPECIFIC_SECTION = """
## ENFOQUE: Control de Acceso

Genera casos de prueba enfocados en validación de permisos y roles:
- Escalación de privilegios
- Acceso a recursos no autorizados
- Cambio de roles sin validación
- IDOR (Insecure Direct Object Reference)
- Falta de verificación de autorización
- Bypasseo de permisos via URL tampering o parameter manipulation

Considera:
- Roles (Admin, User, Guest, etc.)
- Permisos granulares (read, write, delete)
- Recursos compartidos vs privados
- Cambio de usuario ID en URL/request
- Acceso a reports/exports sin validación
- Herramientas administrativas expuestas

Ejemplos de categorías OWASP esperadas:
- Broken Access Control (IDOR, escalación, bypasseo)
"""
```

---

### 5. Prompt: Validación de Inputs

```
{PROMPT_MAESTRO}

PROMPT_SPECIFIC_SECTION = """
## ENFOQUE: Validación de Inputs

Genera casos de prueba exhaustivos sobre sanitización y validación:
- SQL Injection (clásico, ciego, time-based)
- Command Injection
- XSS (stored, reflected, DOM-based)
- Path Traversal
- Format String
- Buffer Overflow (si aplica)
- Validación de tipos de datos
- Longitud de inputs no validada

Considera:
- Campos de formulario
- Parámetros GET/POST
- Headers HTTP
- Archivos upload
- JSON/XML parsing
- Regular expressions inseguras

Ejemplos de categorías OWASP esperadas:
- Injection (SQL, Command, XPath, LDAP)
- XSS (todas las variantes)
"""
```

---

### 6. Prompt: OWASP Top 10

```
{PROMPT_MAESTRO}

PROMPT_SPECIFIC_SECTION = """
## ENFOQUE: OWASP Top 10 (2021)

Genera casos de prueba que cubran ampliamente el Top 10 OWASP 2021:
- A01: Broken Access Control
- A02: Cryptographic Failures
- A03: Injection
- A04: Insecure Design
- A05: Security Misconfiguration
- A06: Vulnerable and Outdated Components
- A07: Authentication and Session Management Failures
- A08: Software and Data Integrity Failures
- A09: Logging and Monitoring Failures
- A10: Server-Side Request Forgery (SSRF)

Distribuye los casos entre las categorías OWASP disponibles en el sistema:
- Injection (cubre A03, A01)
- XSS (cubre A03)
- Broken Access Control (cubre A01, A02)
- Token Validation (cubre A07)
- API Security (cubre A05, A08)

Genera entre 5-7 casos que den cobertura amplia.

Ejemplos de categorías OWASP esperadas:
- Todas las 5 disponibles en proporción equilibrada
"""
```

---

## Estructura de Inputs

El backend enviará uno de los siguientes tipos de insumo. N8N debe interpretar el tipo y adaptar el procesamiento.

### INPUT TYPES (valores permitidos)

```
1. HISTORIA_DE_USUARIO
2. DESCRIPCION_ENDPOINT
3. FLUJO_FUNCIONAL
4. REGLAS_DE_NEGOCIO
5. TIPO_AUTENTICACION
6. DATOS_SENSIBLES
7. LIBRE (combinación de los anteriores)
```

### Estructura JSON del Request HTTP

```json
{
  "promptType": "Seguridad Web Básica|Seguridad API REST|Autenticación y Sesiones|Control de Acceso|Validación de Inputs|OWASP Top 10",
  "inputType": "HISTORIA_DE_USUARIO|DESCRIPCION_ENDPOINT|FLUJO_FUNCIONAL|REGLAS_DE_NEGOCIO|TIPO_AUTENTICACION|DATOS_SENSIBLES|LIBRE",
  "inputContent": "texto libre del usuario (multiline)",
  "projectId": "UUID o ID del proyecto",
  "projectName": "Nombre del proyecto (ej: SQAi Platform)",
  "organizationName": "Nombre de la organización (ej: SQA Intelligence)",
  "userId": "UUID del usuario que solicitó la generación",
  "language": "es|en",
  "additionalContext": "contexto adicional opcional (stack tecnológico, ambiente, etc.)"
}
```

### Ejemplos de Insumos por Tipo

#### Ejemplo 1: HISTORIA_DE_USUARIO

```
inputContent = """
Como usuario administrador, quiero poder crear nuevos proyectos de prueba 
para que mi equipo pueda trabajar en ellos. 

El sistema debe validar que el nombre del proyecto sea único en la organización,
la descripción sea clara, y se debe asignar un propietario.

El flujo es:
1. Admin completa formulario con: Nombre, Descripción, Propietario
2. Sistema valida unicidad del nombre (BD check)
3. Se crea el proyecto
4. Se notifica al propietario por email
5. Se redirige a la página del proyecto
"""
```

#### Ejemplo 2: DESCRIPCION_ENDPOINT

```
inputContent = """
Endpoint: POST /api/v1/users/login
Parámetros: email (string), password (string)
Respuesta exitosa: {token: JWT, expiresIn: 3600, user: {id, email, role}}
Respuesta error: {error: "Invalid credentials"}
Autenticación: No requiere (es el login)
Rate limit: 5 intentos por IP / 15 minutos
Logs: Registra intentos fallidos con email e IP origen
"""
```

#### Ejemplo 3: FLUJO_FUNCIONAL

```
inputContent = """
Flujo de exportación de casos de prueba:
1. Usuario selecciona casos del listado (checkbox)
2. Presiona botón "Exportar"
3. Elige formato (Excel, PDF, CSV)
4. Sistema genera archivo
5. Se descarga automáticamente
6. Se registra en auditoría: usuario, fecha, formato, cantidad de casos

El flujo solo es visible para roles: QA, Líder QA, Admin
Usuarios sin permisos no ven el botón
"""
```

#### Ejemplo 4: REGLAS_DE_NEGOCIO

```
inputContent = """
Reglas para casos de prueba críticos:
- Severidad Crítico requiere aprobación de Líder QA
- No pueden cerrarse sin evidencia anexada o comentario
- Notificación automática al crear o cambiar a Crítico
- Aparecen priorizados en el listado (al inicio)
- No pueden ser asignados a usuarios sin permiso de seguridad
"""
```

#### Ejemplo 5: TIPO_AUTENTICACION

```
inputContent = """
Autenticación: JWT Bearer Token
Token expira en: 1 hora
Refresh token: disponible, expira en 7 días
Almacenamiento: localStorage (SPA)
Headers: Authorization: Bearer {token}
Validaciones: Firma JWT, expiración, claims (sub, rol, org)
No hay MFA
"""
```

#### Ejemplo 6: DATOS_SENSIBLES

```
inputContent = """
Datos sensibles involucrados:
- Email de usuario (PII)
- Números de teléfono
- Hashes de contraseña
- Tokens JWT
- Información de proyecto (puede ser confidencial)
Se debe validar que no se expongan en:
- Respuestas de error
- Logs públicos
- Almacenamiento inseguro en navegador
"""
```

---

## Salida Esperada

N8N debe retornar un JSON estructurado que cumplan con el schema especificado en la siguiente sección. Este JSON será validado en el backend antes de guardarse.

### Estructura Base de Respuesta

```json
{
  "success": true,
  "status": "generated|error|timeout",
  "generatedAt": "ISO 8601 timestamp",
  "promptType": "Seguridad Web Básica",
  "inputType": "HISTORIA_DE_USUARIO",
  "caseCount": 5,
  "cases": [
    {
      "title": "Validar prevención de SQL Injection en formulario de login",
      "description": "Verifica que el endpoint de login valide y sanitice correctamente los inputs para prevenir SQL Injection clásico y ciego.",
      "owaspCategory": "Injection",
      "module": "Autenticación",
      "assetType": "Web",
      "preconditions": "Sistema disponible, acceso a formulario de login, base de datos con tabla users activa",
      "testSteps": "Step 1: Acceder a formulario de login\nStep 2: En campo email ingresar: admin' OR '1'='1\nStep 3: En campo password ingresar: cualquier valor\nStep 4: Presionar login\nStep 5: Verificar respuesta del servidor",
      "expectedResult": "El servidor rechaza el login con mensaje genérico (ej: 'Invalid credentials'). No expone estructura de BD ni permite bypass.",
      "severity": "Crítico",
      "endpoint": "POST /api/v1/users/login",
      "httpMethod": "POST",
      "inputParameters": "email (string), password (string)",
      "payloadExample": "{\"email\": \"admin' OR '1'='1\", \"password\": \"test\"}",
      "requiredRole": null,
      "tags": ["login", "injection", "owasp-top-10"],
      "origin": "AI"
    },
    ...
  ],
  "warnings": [
    {
      "caseIndex": 1,
      "message": "El endpoint no cuenta con rate limiting. Se recomienda implementar después de aprobar el caso."
    }
  ],
  "metadata": {
    "model": "gpt-4-turbo",
    "tokensUsed": 3421,
    "processingTimeMs": 4532
  }
}
```

---

## JSON Schema para Validación

El backend utilizará el siguiente JSON Schema para validar que cada respuesta de N8N cumpla con la estructura esperada. Incluye este schema en la lógica de validación de N8N.

```json
{
  "$schema": "http://json-schema.org/draft-07/schema#",
  "title": "Security Test Cases Generation Response",
  "type": "object",
  "required": ["success", "status", "generatedAt", "promptType", "inputType", "caseCount", "cases"],
  "properties": {
    "success": {
      "type": "boolean",
      "description": "Indica si la generación fue exitosa"
    },
    "status": {
      "type": "string",
      "enum": ["generated", "error", "timeout"],
      "description": "Estado de la generación"
    },
    "generatedAt": {
      "type": "string",
      "format": "date-time",
      "description": "Timestamp ISO 8601 de cuándo se generó"
    },
    "promptType": {
      "type": "string",
      "enum": [
        "Seguridad Web Básica",
        "Seguridad API REST",
        "Autenticación y Sesiones",
        "Control de Acceso",
        "Validación de Inputs",
        "OWASP Top 10"
      ],
      "description": "Tipo de prompt utilizado"
    },
    "inputType": {
      "type": "string",
      "enum": [
        "HISTORIA_DE_USUARIO",
        "DESCRIPCION_ENDPOINT",
        "FLUJO_FUNCIONAL",
        "REGLAS_DE_NEGOCIO",
        "TIPO_AUTENTICACION",
        "DATOS_SENSIBLES",
        "LIBRE"
      ],
      "description": "Tipo de insumo proporcionado"
    },
    "caseCount": {
      "type": "integer",
      "minimum": 3,
      "maximum": 7,
      "description": "Número de casos generados (3-7)"
    },
    "cases": {
      "type": "array",
      "minItems": 3,
      "maxItems": 7,
      "items": {
        "type": "object",
        "required": [
          "title",
          "description",
          "owaspCategory",
          "module",
          "assetType",
          "preconditions",
          "testSteps",
          "expectedResult",
          "severity"
        ],
        "properties": {
          "title": {
            "type": "string",
            "minLength": 10,
            "maxLength": 150,
            "description": "Título corto del caso"
          },
          "description": {
            "type": "string",
            "minLength": 20,
            "maxLength": 500,
            "description": "Descripción detallada del objetivo"
          },
          "owaspCategory": {
            "type": "string",
            "enum": [
              "Injection",
              "XSS",
              "Broken Access Control",
              "Token Validation",
              "API Security"
            ],
            "description": "Categoría OWASP del caso (obligatorio)"
          },
          "module": {
            "type": "string",
            "minLength": 5,
            "maxLength": 100,
            "description": "Módulo o componente afectado"
          },
          "assetType": {
            "type": "string",
            "enum": ["Web", "API", "Mobile", "Other"],
            "description": "Tipo de activo evaluado"
          },
          "preconditions": {
            "type": "string",
            "minLength": 10,
            "maxLength": 300,
            "description": "Condiciones previas para ejecutar"
          },
          "testSteps": {
            "type": "string",
            "minLength": 20,
            "maxLength": 1000,
            "description": "Pasos detallados (formato: 'Step 1: ...\nStep 2: ...')"
          },
          "expectedResult": {
            "type": "string",
            "minLength": 20,
            "maxLength": 500,
            "description": "Resultado esperado (comportamiento seguro)"
          },
          "severity": {
            "type": "string",
            "enum": ["Crítico", "Alto", "Medio", "Bajo", "Informativo"],
            "description": "Severidad estimada"
          },
          "endpoint": {
            "type": ["string", "null"],
            "pattern": "^(GET|POST|PUT|DELETE|PATCH)?\\s*/.*",
            "maxLength": 200,
            "description": "Endpoint afectado (ej: 'POST /api/v1/users/login')"
          },
          "httpMethod": {
            "type": ["string", "null"],
            "enum": ["GET", "POST", "PUT", "DELETE", "PATCH", null],
            "description": "Método HTTP"
          },
          "inputParameters": {
            "type": ["string", "null"],
            "maxLength": 300,
            "description": "Parámetros o campos de entrada"
          },
          "payloadExample": {
            "type": ["string", "null"],
            "maxLength": 500,
            "description": "Ejemplo de payload malicioso o de prueba (sin datos reales)"
          },
          "requiredRole": {
            "type": ["string", "null"],
            "enum": ["Admin", "QA", "User", "Guest", null],
            "description": "Rol requerido para ejecutar (opcional)"
          },
          "tags": {
            "type": "array",
            "items": {
              "type": "string",
              "maxLength": 30
            },
            "maxItems": 5,
            "description": "Etiquetas para clasificación"
          },
          "origin": {
            "type": "string",
            "enum": ["AI"],
            "description": "Origen del caso (siempre 'AI' para N8N)"
          }
        },
        "additionalProperties": false
      },
      "description": "Array de casos generados"
    },
    "warnings": {
      "type": "array",
      "items": {
        "type": "object",
        "properties": {
          "caseIndex": {
            "type": "integer",
            "description": "Índice del caso al que aplica la advertencia (0-based)"
          },
          "message": {
            "type": "string",
            "description": "Mensaje de advertencia"
          }
        },
        "required": ["caseIndex", "message"]
      },
      "description": "Array de advertencias (opcional)"
    },
    "metadata": {
      "type": "object",
      "properties": {
        "model": {
          "type": "string",
          "description": "Modelo de IA usado (gpt-4, claude-3, etc.)"
        },
        "tokensUsed": {
          "type": "integer",
          "description": "Tokens consumidos en la generación"
        },
        "processingTimeMs": {
          "type": "integer",
          "description": "Tiempo de procesamiento en milisegundos"
        }
      },
      "description": "Metadata de la generación"
    }
  },
  "additionalProperties": false
}
```

---

## Error Handling

### Errores Esperados y Respuestas

#### Error: Timeout (> 10 minutos)

```json
{
  "success": false,
  "status": "timeout",
  "error": "La generación de casos tardó más de 10 minutos. Intente nuevamente.",
  "errorCode": "GEN_TIMEOUT",
  "generatedAt": "2026-05-28T14:35:00Z"
}
```

**Backend Response:** HTTP 408 Request Timeout

---

#### Error: Input Inválido

```json
{
  "success": false,
  "status": "error",
  "error": "El insumo proporcionado no es válido o es demasiado corto.",
  "errorCode": "INVALID_INPUT",
  "details": "inputContent debe tener mínimo 50 caracteres",
  "generatedAt": "2026-05-28T14:35:00Z"
}
```

**Backend Response:** HTTP 422 Unprocessable Entity

---

#### Error: Prompt Type No Soportado

```json
{
  "success": false,
  "status": "error",
  "error": "Tipo de prompt no soportado.",
  "errorCode": "INVALID_PROMPT_TYPE",
  "supportedTypes": [
    "Seguridad Web Básica",
    "Seguridad API REST",
    "Autenticación y Sesiones",
    "Control de Acceso",
    "Validación de Inputs",
    "OWASP Top 10"
  ],
  "generatedAt": "2026-05-28T14:35:00Z"
}
```

**Backend Response:** HTTP 400 Bad Request

---

#### Error: Generación Exitosa pero Con Casos Incompletos

```json
{
  "success": false,
  "status": "error",
  "error": "Generación completada pero casos no validados.",
  "errorCode": "INVALID_SCHEMA",
  "details": "Caso #2: campo 'testSteps' vacío, campo 'owaspCategory' inválido",
  "generatedAt": "2026-05-28T14:35:00Z"
}
```

**Backend Response:** HTTP 422 Unprocessable Entity

---

### Reintentos Automáticos en Backend

El backend implementará reintentos automáticos:

- **Timeout (408):** Reintento después de 30 segundos (max 3 intentos)
- **5xx (N8N error):** Reintento después de 60 segundos (max 2 intentos)
- **4xx (Error de usuario):** Sin reintento automático, error inmediato

---

## Ejemplos Completos

### Ejemplo 1: Request HTTP

**POST** `/api/v1/projects/{projectId}/security-test-cases/generate-from-ai`

```json
{
  "promptType": "Seguridad API REST",
  "inputType": "DESCRIPCION_ENDPOINT",
  "inputContent": "Endpoint: POST /api/v1/projects/{projectId}/cases\nAutenticación: JWT Bearer Token\nAutorización: Requiere rol 'QA' o 'Admin'\nPayload: {title: string, description: string, severity: enum}\nRespuesta: 201 Created con case object + ID\nRate limit: 100 requests/hour por usuario\nLogs: Registra creación con usuario, timestamp, payload anonimizado",
  "projectId": "proj-12345",
  "projectName": "SQAi Platform",
  "organizationName": "SQA Intelligence",
  "userId": "user-9876",
  "language": "es",
  "additionalContext": "Frontend React, Backend Java Spring Boot, BD MySQL"
}
```

---

### Ejemplo 2: Response N8N (Exitosa)

```json
{
  "success": true,
  "status": "generated",
  "generatedAt": "2026-05-28T14:32:15Z",
  "promptType": "Seguridad API REST",
  "inputType": "DESCRIPCION_ENDPOINT",
  "caseCount": 5,
  "cases": [
    {
      "title": "Validar expiración y rotación de tokens JWT",
      "description": "Verifica que los tokens JWT expiren correctamente después de la duración configurada y que el endpoint de refresh genere nuevos tokens válidos.",
      "owaspCategory": "Token Validation",
      "module": "Autenticación / JWT",
      "assetType": "API",
      "preconditions": "Sistema disponible, usuario autenticado con token válido, conocer la duración configurada del token (ej: 1 hora)",
      "testSteps": "Step 1: Obtener token JWT válido mediante login\nStep 2: Decodificar token y confirmar exp claim\nStep 3: Esperar a que el token expire (o usar fecha futura en token manipulado)\nStep 4: Intentar llamar endpoint protegido con token expirado\nStep 5: Verificar que servidor retorna 401 Unauthorized\nStep 6: Usar refresh token para obtener nuevo access token\nStep 7: Validar que nuevo token permite acceso",
      "expectedResult": "El servidor rechaza tokens expirados con HTTP 401 y mensaje 'Unauthorized'. El refresh token genera nuevo access token válido con nuevo exp claim.",
      "severity": "Alto",
      "endpoint": "POST /api/v1/projects/{projectId}/cases",
      "httpMethod": "POST",
      "inputParameters": "title (string, required), description (string, required), severity (enum: Crítico|Alto|Medio|Bajo|Informativo)",
      "payloadExample": "{\"title\": \"Test case\", \"description\": \"...\", \"severity\": \"Medio\"}",
      "requiredRole": "QA",
      "tags": ["jwt", "token-expiration", "api-security"],
      "origin": "AI"
    },
    {
      "title": "Detectar escalación de privilegios mediante manipulación de JWT",
      "description": "Valida que no sea posible modificar claims del JWT (ej: rol) sin invalidar la firma, permitiendo escalación de privilegios no autorizados.",
      "owaspCategory": "Token Validation",
      "module": "Autenticación / JWT",
      "assetType": "API",
      "preconditions": "Sistema disponible, usuario autenticado con rol 'QA', acceso a herramienta de decodificación/manipulación JWT",
      "testSteps": "Step 1: Obtener token JWT de usuario con rol 'QA'\nStep 2: Decodificar token y extraer payload\nStep 3: Modificar claim 'role' a 'Admin' en el payload\nStep 4: Re-codificar el token (sin nueva firma válida)\nStep 5: Intentar usar token manipulado en endpoint administrativo\nStep 6: Verificar resultado",
      "expectedResult": "El servidor rechaza el token manipulado con HTTP 401 o 403, indicando firma inválida o token inválido. No permite acceso administrativo.",
      "severity": "Crítico",
      "endpoint": "POST /api/v1/projects/{projectId}/cases",
      "httpMethod": "POST",
      "inputParameters": "Authorization header con token manipulado",
      "payloadExample": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiJ1c2VyLTEyMzQiLCJyb2xlIjoiQWRtaW4ifQ.invalid_signature",
      "requiredRole": null,
      "tags": ["jwt-tampering", "privilege-escalation", "token-validation"],
      "origin": "AI"
    },
    {
      "title": "Validar autenticación de API con API Key",
      "description": "Verifica que el servidor rechace solicitudes sin API Key válida o con clave expirada/revocada.",
      "owaspCategory": "Token Validation",
      "module": "Autenticación / API Key",
      "assetType": "API",
      "preconditions": "Sistema usa autenticación mediante API Key, acceso a gestión de API Keys, contar con API Key válida y una revocada",
      "testSteps": "Step 1: Intentar llamar endpoint sin header 'X-API-Key'\nStep 2: Intentar con API Key vacía\nStep 3: Intentar con API Key inválida (string aleatorio)\nStep 4: Intentar con API Key revocada\nStep 5: Llamar con API Key válida\nStep 6: Comparar respuestas",
      "expectedResult": "Sin API Key, con vacía o inválida: HTTP 401 Unauthorized. Con clave revocada: HTTP 403 Forbidden. Con clave válida: HTTP 200 OK con respuesta.",
      "severity": "Alto",
      "endpoint": "POST /api/v1/projects/{projectId}/cases",
      "httpMethod": "POST",
      "inputParameters": "X-API-Key header",
      "payloadExample": "curl -H 'X-API-Key: invalid_key' https://api.example.com/...",
      "requiredRole": null,
      "tags": ["api-key", "authentication", "api-security"],
      "origin": "AI"
    },
    {
      "title": "Detección de acceso no autorizado a recursos de otros usuarios (IDOR)",
      "description": "Valida que un usuario no pueda acceder a casos de prueba o proyectos de otros usuarios utilizando manipulación de IDs en la URL o payload.",
      "owaspCategory": "Broken Access Control",
      "module": "Autorización / Proyectos y Casos",
      "assetType": "API",
      "preconditions": "Sistema disponible, dos usuarios diferentes: user1 y user2, ambos autenticados, user1 conoce el projectId de user2",
      "testSteps": "Step 1: User1 obtiene token válido\nStep 2: User1 intenta acceder GET /api/v1/projects/{user2ProjectId}/cases\nStep 3: User1 intenta listar casos del proyecto de user2\nStep 4: Intentar modificar un caso de user2: PATCH /api/v1/projects/{user2ProjectId}/cases/{caseId}\nStep 5: Verificar que User1 no tiene acceso",
      "expectedResult": "El servidor retorna HTTP 403 Forbidden o 404 Not Found. User1 no puede ver ni modificar recursos de user2. Los proyectos están aislados por usuario/rol.",
      "severity": "Crítico",
      "endpoint": "GET /api/v1/projects/{projectId}/cases",
      "httpMethod": "GET",
      "inputParameters": "projectId (URL param), token JWT de usuario diferente",
      "payloadExample": null,
      "requiredRole": null,
      "tags": ["idor", "access-control", "authorization"],
      "origin": "AI"
    },
    {
      "title": "Rate limiting en endpoints de creación de casos",
      "description": "Valida que el servidor implemente rate limiting para prevenir abuso y DoS en operaciones de creación.",
      "owaspCategory": "API Security",
      "module": "Rate Limiting",
      "assetType": "API",
      "preconditions": "Conocer el límite configurado (ej: 100 requests/hour por usuario), token válido",
      "testSteps": "Step 1: Configurar script que haga 150 requests POST al endpoint de creación en corto tiempo\nStep 2: Ejecutar primer lote de 100 requests\nStep 3: Verificar que todos retornan 201 Created\nStep 4: Ejecutar siguiente request (101)\nStep 5: Verificar respuesta y headers de rate limit",
      "expectedResult": "Primeros 100 requests exitosos (201). Request 101 retorna HTTP 429 Too Many Requests con header 'Retry-After' indicando cuándo reintentar.",
      "severity": "Medio",
      "endpoint": "POST /api/v1/projects/{projectId}/cases",
      "httpMethod": "POST",
      "inputParameters": "Payload estándar de creación de caso",
      "payloadExample": "{\"title\": \"Test\", \"description\": \"...\", \"severity\": \"Medio\"}",
      "requiredRole": "QA",
      "tags": ["rate-limiting", "dos-prevention", "api-security"],
      "origin": "AI"
    }
  ],
  "warnings": [],
  "metadata": {
    "model": "gpt-4-turbo",
    "tokensUsed": 4521,
    "processingTimeMs": 5342
  }
}
```

---

### Ejemplo 3: Modelo de Almacenamiento en Backend (ilustrativo)

Después de validar el JSON, el backend transforma la respuesta de N8N y guarda en BD:

```python
# Pseudocódigo (ilustrativo)
for case in n8n_response['cases']:
    security_test_case = SecurityTestCase(
        title=case['title'],
        description=case['description'],
        owasp_category=case['owaspCategory'],  # Injection, XSS, etc.
        severity=case['severity'],  # Por defecto Medio, aquí puede ser otro
        state='Generado',  # Estado inicial
        module=case['module'],
        asset_type=case['assetType'],
        preconditions=case['preconditions'],
        test_steps=case['testSteps'],
        expected_result=case['expectedResult'],
        endpoint=case.get('endpoint'),
        http_method=case.get('httpMethod'),
        input_parameters=case.get('inputParameters'),
        payload_example=case.get('payloadExample'),
        required_role=case.get('requiredRole'),
        tags=case.get('tags', []),
        origin='IA',
        priority=calculate_priority(case['severity']),
        project_id=request.project_id,
        creator_id=request.user_id,
        created_at=datetime.now(),
        version=1
    )
    db.session.add(security_test_case)
    db.session.commit()
    audit_log(action='CREATE', case_id=security_test_case.id, user_id=request.user_id)
```

---

## Notas Importantes para N8N

1. **Timeout:** La generación puede tardar 3-6 minutos. Configura timeout de N8N a mínimo 10 minutos.

2. **Reintentos:** Si hay fallos ocasionales, implementa reintentos en N8N (ej: 3 reintentos con backoff exponencial).

3. **Logging:** Registra cada solicitud y respuesta para debugging. Incluye:
   - Timestamp de inicio/fin
   - Prompt type e input type
   - Cantidad de tokens usados
   - Errores si los hay

4. **Sanitización:** Aunque el backend sanitizará, intenta no generar datos sensibles en los payloads de ejemplo.

5. **Modelo de IA:** Puedes usar GPT-4, Claude-3, o similar. Documentar cuál usas en metadata.response.

6. **Validación de Schema:** Antes de retornar, N8N puede hacer una validación básica del JSON contra el schema.

7. **Testing:** Prueba cada prompt tipo (6 opciones) × cada input tipo (7 opciones) = al menos 42 casos de prueba para cubrir combinaciones.

---

**Versión:** 1.0  
**Última actualización:** 2026-05-28  
**Contacto:** Equipo de Backend / Arquitectura
