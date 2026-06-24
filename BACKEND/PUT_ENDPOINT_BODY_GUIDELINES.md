# PUT Endpoint Body Guidelines - DELETE + INSERT Strategy

## Principios Fundamentales

### 1. **IDs para Creación vs Actualización**

| Escenario | Campo `id` | Comportamiento del Backend |
|-----------|-----------|---------------------------|
| **Crear nuevo step/assertion/extractor/variable** | `"id": null` o **omitir el campo** | Backend genera UUID automáticamente v4 |
| **Actualizar existente** | `"id": "uuid-real-existente"` | Backend **DELETE** registro antiguo + **INSERT** nuevo con UUID fresco |

### 2. **Estrategia DELETE + INSERT (No UPDATE)**

Cuando se proporciona un `id` existente:
1. ✅ **DELETE** el registro antiguo de su tabla (assertions, extractors, variables)
2. ✅ **INSERT** un nuevo registro con los datos actualizados
3. ✅ El nuevo registro recibe un UUID fresco (diferente al anterior)

**Ventajas:**
- ✅ Previene datos truncados o parciales
- ✅ Garantiza completitud de datos
- ✅ Evita inconsistencias por campos no actualizados
- ✅ Asegura audit trail limpio (timestamps frescos)

### 3. **Garantía de No-Truncamiento**

Todos los campos del assertion/extractor/variable deben venir en el request:
- Si falta algún campo, se pierde datos en la actualización
- El backend **NO** hereda valores antiguos
- El DTO debe incluir: `name`, `description`, `expression`, `expected_value`, etc.

---

## Ejemplos Prácticos

### Ejemplo 1: CREAR Nuevos (sin IDs)

```json
{
  "id": "7f3a4c1b-2e5d-4f8a-9b6c-d1e2f3a4b5c6",
  "name": "New API Test",
  "scriptModel": {
    "requests": [
      {
        "id": null,
        "order": 1,
        "name": "Get Users",
        "method": "GET",
        "url": "https://api.example.com/users",
        "assertions": [
          {
            "id": null,
            "name": "Status 200",
            "assertion_type": "status_code",
            "expression": "200",
            "expected_value": "200"
          }
        ],
        "extractors": [
          {
            "id": null,
            "name": "Extract User Count",
            "extractor_type": "json",
            "expression": "$.length",
            "target_variable_name": "user_count"
          }
        ],
        "variables": [
          {
            "id": null,
            "key": "retry_attempts",
            "value": "3",
            "scope": "step"
          }
        ]
      }
    ]
  }
}
```

**Resultado:**
- Step: genera UUID ej. `a8b9c0d1-e2f3-4a5b-6c7d-8e9f0a1b2c3d`
- Assertion: genera UUID ej. `c3d4e5f6-a7b8-4c9d-0e1f-2a3b4c5d6e7f`
- Extractor: genera UUID ej. `e5f6a7b8-c9d0-4e1f-2a3b-4c5d6e7f8a9b`
- Variable: genera UUID ej. `a7b8c9d0-e1f2-4a3b-4c5d-6e7f8a9b0c1d`

---

### Ejemplo 2: ACTUALIZAR Existente (con IDs reales)

Supongamos que tenemos un assertion con ID `c3d4e5f6-a7b8-4c9d-0e1f-2a3b4c5d6e7f` que queremos actualizar:

```json
{
  "id": "7f3a4c1b-2e5d-4f8a-9b6c-d1e2f3a4b5c6",
  "name": "Updated API Test",
  "scriptModel": {
    "requests": [
      {
        "id": "a8b9c0d1-e2f3-4a5b-6c7d-8e9f0a1b2c3d",
        "order": 1,
        "name": "Get Users - Updated",
        "method": "GET",
        "url": "https://api.example.com/v2/users",
        "assertions": [
          {
            "id": "c3d4e5f6-a7b8-4c9d-0e1f-2a3b4c5d6e7f",
            "name": "Status 200 or 201",
            "description": "Aceptar ambas respuestas",
            "assertion_type": "status_code",
            "expression": "200|201",
            "expected_value": "success"
          }
        ],
        "extractors": [
          {
            "id": "e5f6a7b8-c9d0-4e1f-2a3b-4c5d6e7f8a9b",
            "name": "Extract User Count",
            "description": "Obtener total de usuarios",
            "extractor_type": "json",
            "expression": "$.data.length",
            "target_variable_name": "total_users"
          }
        ],
        "variables": [
          {
            "id": "a7b8c9d0-e1f2-4a3b-4c5d-6e7f8a9b0c1d",
            "key": "retry_attempts",
            "value": "5",
            "scope": "step"
          }
        ]
      }
    ]
  }
}
```

**Proceso en Backend:**
1. Detecta que assertion con ID `c3d4e5f6-a7b8-4c9d-0e1f-2a3b4c5d6e7f` existe
2. **DELETE** de `performance_script_assertion` donde `id = 'c3d4e5f6-a7b8-4c9d-0e1f-2a3b4c5d6e7f'`
3. **INSERT** nuevo assertion con datos actualizados + UUID generado automáticamente (ej. `f4e5d6c7-b8a9-40b1-c2d3-e4f5a6b7c8d9`)
4. Response incluye nuevo UUID

**Beneficios:**
- ✅ Todos los campos se persisten completamente (no hay truncamiento)
- ✅ Nuevo UUID facilita auditoría
- ✅ Timestamps frescos (`created_at`, `updated_at`)

---

### Ejemplo 3: MIX (Algunos nuevos, algunos actualizables)

```json
{
  "id": "7f3a4c1b-2e5d-4f8a-9b6c-d1e2f3a4b5c6",
  "name": "Mixed Operations Test",
  "scriptModel": {
    "requests": [
      {
        "id": "a8b9c0d1-e2f3-4a5b-6c7d-8e9f0a1b2c3d",
        "order": 1,
        "name": "Login - No cambios",
        "method": "POST",
        "url": "https://api.example.com/auth",
        "assertions": [
          {
            "id": "c3d4e5f6-a7b8-4c9d-0e1f-2a3b4c5d6e7f",
            "name": "Token received",
            "assertion_type": "json",
            "expression": "$.token",
            "expected_value": "exists"
          },
          {
            "id": null,
            "name": "Status code valid",
            "description": "Nueva assertion",
            "assertion_type": "status_code",
            "expression": "200",
            "expected_value": "200"
          }
        ],
        "extractors": [
          {
            "id": "e5f6a7b8-c9d0-4e1f-2a3b-4c5d6e7f8a9b",
            "name": "extract_token",
            "extractor_type": "json",
            "expression": "$.token",
            "target_variable_name": "auth_token"
          }
        ],
        "variables": [
          {
            "id": null,
            "key": "test_user",
            "value": "john@example.com",
            "scope": "step"
          }
        ]
      }
    ]
  }
}
```

**Resultado:**
- Assertion existente (`c3d4e5f6...`): DELETE + INSERT con nuevo UUID
- Assertion nuevo (`id: null`): INSERT directo con UUID generado
- Extractor existente (`e5f6a7b8...`): DELETE + INSERT
- Variable nueva (`id: null`): INSERT directo

---

## Tabla de Referencia: Campos Requeridos por Entity

### Assertion (al actualizar, incluir TODOS estos campos)
```json
{
  "id": "uuid-existente-o-null",
  "name": "string",
  "description": "string (opcional)",
  "assertion_type": "status_code|json|xpath|regex",
  "expression": "string",
  "expected_value": "string"
}
```

### Extractor (al actualizar, incluir TODOS estos campos)
```json
{
  "id": "uuid-existente-o-null",
  "name": "string",
  "description": "string (opcional)",
  "extractor_type": "json|xpath|regex",
  "expression": "string",
  "target_variable_name": "string"
}
```

### Variable (al actualizar, incluir TODOS estos campos)
```json
{
  "id": "uuid-existente-o-null",
  "key": "string",
  "value": "string",
  "scope": "step|global"
}
```

---

## Validaciones de Seguridad

### ✅ VALIDO: Creación
```json
{
  "id": null,
  "name": "New Item",
  "assertion_type": "json",
  "expression": "$.field",
  "expected_value": "value"
}
```

### ✅ VALIDO: Actualización completa
```json
{
  "id": "f4e5d6c7-b8a9-40b1-c2d3-e4f5a6b7c8d9",
  "name": "Updated Item",
  "description": "Now with description",
  "assertion_type": "status_code",
  "expression": "200|201",
  "expected_value": "success"
}
```

### ❌ INVALIDO: Actualización parcial (causaría truncamiento)
```json
{
  "id": "f4e5d6c7-b8a9-40b1-c2d3-e4f5a6b7c8d9",
  "name": "Updated Item"
  // Falta: description, assertion_type, expression, expected_value
}
```

---

## Logging y Debugging

El backend genera logs para cada operación:

```
DEBUG: Deleted existing assertion [f4e5d6c7-b8a9-40b1-c2d3-e4f5a6b7c8d9] for replacement with fresh data
DEBUG: Saved assertion [a1b2c3d4-e5f6-4a7b-8c9d-0e1f2a3b4c5d] with fresh UUID for step [step-123]
DEBUG: Deleted orphaned assertion [old-uuid-not-in-request]
```

**Verificar BD:**
```sql
-- Verificar que el assertion antiguo fue eliminado
SELECT * FROM performance_script_assertion 
WHERE id = 'f4e5d6c7-b8a9-40b1-c2d3-e4f5a6b7c8d9';
-- Resultado: 0 rows

-- Verificar que el nuevo assertion existe
SELECT id, name, expression, expected_value, created_at, updated_at 
FROM performance_script_assertion 
WHERE step_id = 'step-uuid' 
ORDER BY created_at DESC LIMIT 1;
-- Resultado: nuevo UUID con datos completos
```

---

## Flujo de Testing Recomendado

1. **Crear:** POST body con `id: null` para assertions/extractors/variables
2. **Recuperar:** GET `/api/v1/performance/scripts/saved/{scriptId}` y anotar UUIDs generados
3. **Actualizar:** PUT con IDs reales recuperados en paso 2
4. **Verificar BD:** Confirmar DELETE + INSERT (no UPDATE)
5. **Verificar Response:** Nuevos UUIDs en response, datos completos

