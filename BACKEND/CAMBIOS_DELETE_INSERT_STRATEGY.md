# Resumen de Cambios - DELETE + INSERT Strategy

**Fecha:** 2026-04-30  
**Status:** ✅ DEPLOYED  
**Build:** OK | **Deploy:** All 6 containers running

---

## Cambios Realizados

### 1. Lógica de Sincronización en `PerformanceSavedScriptService.java`

Se modificaron tres métodos privados para implementar la estrategia **DELETE + INSERT**:

#### `syncStepAssertions()`
- ✅ Si `id` es null → Backend genera UUID automáticamente
- ✅ Si `id` existe → DELETE el assertion antiguo + INSERT nuevo con UUID fresco
- ✅ Todos los campos (name, description, assertion_type, expression, expected_value) se persisten completamente
- ✅ Orphan cleanup: elimina assertions no incluidos en el request

#### `syncStepExtractors()`
- ✅ Si `id` es null → Backend genera UUID automáticamente
- ✅ Si `id` existe → DELETE el extractor antiguo + INSERT nuevo con UUID fresco
- ✅ Todos los campos (name, description, extractor_type, expression, target_variable_name) se persisten completamente
- ✅ Orphan cleanup: elimina extractors no incluidos en el request

#### `syncStepVariables()`
- ✅ Si `id` es null → Backend genera UUID automáticamente
- ✅ Si `id` existe → DELETE la variable antigua + INSERT nueva con UUID fresco
- ✅ Todos los campos (key, value, scope) se persisten completamente
- ✅ Orphan cleanup: elimina variables no incluidas en el request

---

## Beneficios de DELETE + INSERT vs UPDATE

| Aspecto | UPDATE (Anterior) | DELETE + INSERT (Nuevo) |
|--------|------------------|------------------------|
| **Truncamiento de datos** | Riesgo si campos no incluidos | ✅ Garantizado: inserta todo fresco |
| **Datos parciales** | Puede mantener valores antiguos | ✅ No: todos los datos nuevos |
| **Consistencia** | Potencial inconsistencia | ✅ Garantizado: registro completamente nuevo |
| **Audit trail** | Timestamps antiguos | ✅ Frescos timestamps |
| **UUID del registro** | Se mantiene igual | Cambia (nuevo UUID) |

---

## Guía de Uso para Testing

### Escenario 1: Crear Nuevos (First-Time)

```bash
PUT /api/v1/performance/scripts/saved/{SCRIPT_ID}
```

**Body:**
```json
{
  "scriptModel": {
    "requests": [
      {
        "id": null,
        "order": 1,
        "name": "New Request",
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
            "name": "extract_count",
            "extractor_type": "json",
            "expression": "$.length",
            "target_variable_name": "count"
          }
        ],
        "variables": [
          {
            "id": null,
            "key": "timeout",
            "value": "5000",
            "scope": "step"
          }
        ]
      }
    ]
  }
}
```

**Response:**
```json
{
  "scriptModel": {
    "requests": [
      {
        "id": "a8b9c0d1-e2f3-4a5b-6c7d-8e9f0a1b2c3d",
        "assertions": [
          {
            "id": "c3d4e5f6-a7b8-4c9d-0e1f-2a3b4c5d6e7f",
            "name": "Status 200"
          }
        ],
        "extractors": [
          {
            "id": "e5f6a7b8-c9d0-4e1f-2a3b-4c5d6e7f8a9b",
            "name": "extract_count"
          }
        ],
        "variables": [
          {
            "id": "a7b8c9d0-e1f2-4a3b-4c5d-6e7f8a9b0c1d",
            "key": "timeout"
          }
        ]
      }
    ]
  }
}
```

✅ **Verificación:**
```sql
SELECT id, name, created_at, updated_at 
FROM performance_script_assertion 
WHERE step_id = 'a8b9c0d1-e2f3-4a5b-6c7d-8e9f0a1b2c3d' 
ORDER BY created_at DESC;
```

---

### Escenario 2: Actualizar Existente (DELETE + INSERT)

Supongamos que recuperamos la assertion con UUID `c3d4e5f6-a7b8-4c9d-0e1f-2a3b4c5d6e7f` de paso anterior.

```bash
PUT /api/v1/performance/scripts/saved/{SCRIPT_ID}
```

**Body (con ID existente):**
```json
{
  "scriptModel": {
    "requests": [
      {
        "id": "a8b9c0d1-e2f3-4a5b-6c7d-8e9f0a1b2c3d",
        "assertions": [
          {
            "id": "c3d4e5f6-a7b8-4c9d-0e1f-2a3b4c5d6e7f",
            "name": "Status 200 o 201",
            "description": "Aceptar ambos códigos",
            "assertion_type": "status_code",
            "expression": "200|201",
            "expected_value": "success"
          }
        ]
      }
    ]
  }
}
```

**Log esperado:**
```
DEBUG: Deleted existing assertion [c3d4e5f6-a7b8-4c9d-0e1f-2a3b4c5d6e7f] for replacement with fresh data
DEBUG: Saved assertion [f4e5d6c7-b8a9-40b1-c2d3-e4f5a6b7c8d9] with fresh UUID for step [a8b9c0d1-e2f3-4a5b-6c7d-8e9f0a1b2c3d]
```

**Response:**
```json
{
  "scriptModel": {
    "requests": [
      {
        "assertions": [
          {
            "id": "f4e5d6c7-b8a9-40b1-c2d3-e4f5a6b7c8d9",
            "name": "Status 200 o 201",
            "description": "Aceptar ambos códigos",
            "expression": "200|201",
            "expected_value": "success"
          }
        ]
      }
    ]
  }
}
```

✅ **Verificación en BD:**
```sql
-- El assertion ANTIGUO debe estar eliminado
SELECT COUNT(*) FROM performance_script_assertion 
WHERE id = 'c3d4e5f6-a7b8-4c9d-0e1f-2a3b4c5d6e7f';
-- Resultado: 0 rows

-- El assertion NUEVO debe existir con datos completos
SELECT id, name, description, expression, expected_value, created_at 
FROM performance_script_assertion 
WHERE id = 'f4e5d6c7-b8a9-40b1-c2d3-e4f5a6b7c8d9';
-- Resultado: 1 row con todos los campos completos
```

---

## Validaciones Implementadas

✅ **No truncamiento:**
- Todos los campos del DTO deben incluirse en el request
- El backend NO hereda valores antiguos
- INSERT nuevo = datos completamente nuevos

✅ **UUID automático:**
- Para creación (`id: null`) → genera UUID v4 en backend
- Para actualización (con `id`) → genera UUID v4 diferente del anterior

✅ **Completitud de datos:**
- Si falta un campo obligatorio → INSERT falla (error en logs)
- BD mantiene integridad referencial (step_id NOT NULL)
- Timestamps frescos en cada INSERT

✅ **Orphan cleanup:**
- Assertions/extractors/variables NO incluidos en request → DELETED
- Previene datos huérfanos en BD

---

## Campos Obligatorios por Entity

### PerformanceScriptAssertion
```json
{
  "id": "uuid-o-null",
  "name": "string",
  "assertion_type": "status_code|json|xpath|regex",
  "expression": "string",
  "expected_value": "string",
  "description": "string (opcional)"
}
```

### PerformanceScriptExtractor
```json
{
  "id": "uuid-o-null",
  "name": "string",
  "extractor_type": "json|xpath|regex",
  "expression": "string",
  "target_variable_name": "string",
  "description": "string (opcional)"
}
```

### PerformanceScriptVariable
```json
{
  "id": "uuid-o-null",
  "key": "string",
  "value": "string",
  "scope": "step|global"
}
```

---

## Debugging

### Ver logs del backend:
```bash
docker logs kraken-hydra-backend-local -f --tail 50
```

### Buscar logs de DELETE+INSERT:
```bash
docker logs kraken-hydra-backend-local 2>&1 | grep -i "deleted\|saved.*fresh"
```

### Verificar estado de BD:
```bash
docker exec mysql-kh mysql -uroot -proot -Dkraken_hydra -e \
  "SELECT id, step_id, name, expression, created_at FROM performance_script_assertion ORDER BY created_at DESC LIMIT 10;"
```

---

## Archivos Modificados

1. **PerformanceSavedScriptService.java** (3 métodos):
   - `syncStepAssertions()` - Nuevos UUIDs en actualización
   - `syncStepExtractors()` - Nuevos UUIDs en actualización
   - `syncStepVariables()` - Nuevos UUIDs en actualización

2. **PUT_ENDPOINT_BODY_GUIDELINES.md** (Nuevo):
   - Documentación completa de uso
   - Ejemplos de creación vs actualización
   - Validaciones de seguridad
   - Flujos de testing

---

## Próximos Pasos para Testing

1. ✅ **Crear:** Envía request con `id: null` para assertions
2. ✅ **Recuperar:** GET `/scripts/saved/{scriptId}` y anota los UUIDs
3. ✅ **Actualizar:** PUT con IDs reales y datos completos (todos los campos)
4. ✅ **Verificar:** BD debe mostrar DELETE + INSERT (no UPDATE)
5. ✅ **Validar:** Nuevos UUIDs en response vs antiguos

---

## Containerización Verificada

```
✔ Image docker-backend:latest       Built (23.6s)
✔ Container selenium-hub            Running
✔ Container mysql-kh                Healthy
✔ Container healenium-db            Healthy  
✔ Container healenium-backend       Running
✔ Container kraken-hydra-backend    Started
```

**Status:** 🟢 Listo para testing

