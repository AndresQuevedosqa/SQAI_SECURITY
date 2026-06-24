# Endpoint Simplificado - POST /api/v1/performance/scripts

## ✅ Cambios Implementados

El endpoint `POST /api/v1/performance/scripts` ha sido **simplificado** para extraer automáticamente los datos desde el **JWT token**.

### Antes (Requería query parameters):
```
POST http://localhost:8081/api/v1/performance/scripts?organizationId=54a218dd-3f14-438a-b52c-e8a9568d2b78&currentUserId=user-1
```

### Ahora (Extrae del token):
```
POST http://localhost:8081/api/v1/performance/scripts
```

---

## 📝 Cómo Usar en Postman

### 1. **URL**
```
POST http://localhost:8081/api/v1/performance/scripts
```

### 2. **Headers**
```
Content-Type: application/json
Authorization: Bearer <tu_jwt_token>
```

### 3. **Body (JSON)**
```json
{
  "name": "Mi primer script",
  "description": "Script de prueba",
  "method": "GET",
  "url": "https://api.example.com/users",
  "scriptType": "POSTMAN"
}
```

### 4. **Campos Opcionales**
```json
{
  "name": "Mi script",
  "description": "Descripción opcional",
  "method": "GET|POST|PUT|DELETE|PATCH",
  "url": "https://api.example.com/endpoint",
  "scriptType": "POSTMAN|JMETER",
  "testMode": false,
  "environmentId": "env-uuid-opcional",
  "collectionId": "collection-uuid-opcional"
}
```

---

## 🔐 ¿Cómo Funciona?

El endpoint ahora:
1. **Extrae el usuario autenticado** del JWT token
2. **Obtiene la organización por defecto** del usuario
3. **Valida que el usuario tenga una organización asignada**
4. **Crea el script** sin necesidad de parámetros adicionales

---

## 📤 Respuesta Esperada

**HTTP 201 Created**
```json
{
  "id": "550e8400-e29b-41d4-a716-446655440000",
  "name": "Mi primer script",
  "description": "Script de prueba",
  "method": "GET",
  "url": "https://api.example.com/users",
  "scriptType": "POSTMAN",
  "status": "DRAFT",
  "version": 1,
  "createdBy": "user-id",
  "updatedBy": "user-id",
  "createdAt": "2026-04-22T13:35:00Z",
  "updatedAt": "2026-04-22T13:35:00Z",
  "auth": null,
  "proxy": null,
  "httpConfig": null,
  "steps": null,
  "extractors": null,
  "assertions": null,
  "preScripts": null,
  "postScripts": null
}
```

---

## ❌ Errores Comunes

### Error: "Usuario no tiene organización asignada"
**Causa**: El usuario en el JWT no tiene una organización por defecto  
**Solución**: Contacta al administrador para asignar una organización al usuario

### Error: "No authenticated user found"
**Causa**: El JWT token no es válido o ha expirado  
**Solución**: Obtén un nuevo token de autenticación

---

## 🔧 Detalles de Implementación

### Cambios en PerformanceController.java
- ✅ Inyectado `SecurityUtils` (extrae usuario del JWT)
- ✅ Eliminados los parámetros `organizationId` y `currentUserId` del endpoint
- ✅ El endpoint ahora extrae automáticamente:
  - `currentUserId` → `securityUtils.getCurrentAuthenticatedUser().getId()`
  - `organizationId` → `currentUser.getDefaultOrganization().getId()`

### Validaciones Agregadas
- ✅ Valida que el usuario autenticado tenga una organización por defecto
- ✅ Lanza excepción si no hay organización asignada (400 Bad Request)

---

## 🧪 Campos Requeridos vs Opcionales

| Campo | Tipo | Requerido | Notas |
|-------|------|-----------|-------|
| name | String | ✅ Sí | Nombre del script |
| description | String | ❌ No | Descripción del script |
| method | String | ✅ Sí | GET, POST, PUT, DELETE, PATCH |
| url | String | ✅ Sí | URL base del endpoint |
| scriptType | String | ✅ Sí | POSTMAN o JMETER |
| testMode | Boolean | ❌ No | Default: false |
| environmentId | String | ❌ No | UUID de ambiente |
| collectionId | String | ❌ No | UUID de colección |

---

## 📌 Notas Importantes

1. **Sin parámetros de query**: El endpoint es ahora más limpio y seguro
2. **Organización automática**: Se usa la organización por defecto del usuario
3. **Backward compatible**: Otros endpoints aún pueden recibir parámetros diferentemente
4. **Seguridad mejorada**: La organización viene del JWT, no del usuario

---

Última actualización: **2026-04-22**
