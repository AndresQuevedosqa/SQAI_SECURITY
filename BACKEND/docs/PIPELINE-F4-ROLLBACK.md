# Pipeline F4 — Procedimiento de rollback

Documenta cómo revertir un deploy fallido o problemático del backend `ca-sqai-backend-dev` en centralus.

## Cuándo aplicar rollback

| Síntoma | Severidad |
|---|---|
| Pipeline pasa stages Build + Deploy pero falla en Verify (health probe timeout) | Alta — revisar rápido |
| Pipeline pasa todo en verde pero la app empieza a fallar minutos/horas después | Alta |
| Dev team reporta regresión funcional (login roto, endpoint específico, etc.) | Media-Alta |
| Pipeline pasa pero un endpoint cambia formato y rompe SPA | Alta |

## Estrategia recomendada — Rollback por revisión activa

Azure Container Apps mantiene **histórico de revisiones**. Cada `az containerapp update --image` crea una nueva revisión sin borrar las anteriores. Activar una revisión anterior es atómico (segundos) y no requiere rebuild.

### Paso 1 — Identificar la revisión anterior buena

```bash
az containerapp revision list \
  --name ca-sqai-backend-dev \
  --resource-group rg-dev \
  --query "[].{name:name, active:properties.active, createdTime:properties.createdTime, image:properties.template.containers[0].image, replicas:properties.replicas, healthState:properties.healthState}" \
  --output table
```

Identifica la revisión `active=true` (la mala) y la inmediatamente anterior (`active=false` y `healthState=Healthy`). Anota su `name` (formato `ca-sqai-backend-dev--XXXXX`).

### Paso 2 — Activar la revisión anterior

```bash
az containerapp revision activate \
  --revision <NAME-REVISION-ANTERIOR> \
  --name ca-sqai-backend-dev \
  --resource-group rg-dev
```

ACA cambia el tráfico atómicamente. En 30-60 segundos el rollback está completado.

### Paso 3 — Verificar

```bash
FQDN=$(az containerapp show -n ca-sqai-backend-dev -g rg-dev --query "properties.configuration.ingress.fqdn" -o tsv)
curl -sI "https://$FQDN/actuator/health"
# Esperado: HTTP 200 ó 401 (Spring Security activo)
```

Desde el browser, probar el flujo de login. Si funciona, rollback exitoso.

### Paso 4 — Desactivar la revisión problemática

Para evitar que ACA escale a esa revisión (si tiene `single` traffic mode no debería pasar, pero por higiene):

```bash
az containerapp revision deactivate \
  --revision <NAME-REVISION-MALA> \
  --name ca-sqai-backend-dev \
  --resource-group rg-dev
```

### Paso 5 — Notificar al equipo

Mensaje sugerido en el canal:
> "Rollback aplicado en ca-sqai-backend-dev. Revisión activa: `<NAME-ANTERIOR>` (imagen `v1.X-YYY`). Causa: <descripción del bug>. La revisión `<NAME-MALA>` está desactivada. Investigación en curso antes de re-pipeline."

## Rollback alternativo — Re-disparar pipeline en commit anterior

Si por algún motivo prefieres traer el código viejo + rebuild (más lento, ~10-15 min):

```bash
# Identificar commit bueno (típicamente HEAD~1 si el último commit es el problemático)
cd path/to/BACKEND
git log --oneline migracionmayo | head -10

# Crear nuevo commit que revierte el malo
git revert <SHA-MALO>
git push origin migracionmayo

# Esto dispara el pipeline automáticamente. Esperar build + verify.
```

⚠️ Este enfoque solo sirve si el problema está en el código (no en variables de entorno, secrets, infra Azure, etc.).

## Rollback de configuración (env vars, secrets)

Si el rollback es por un cambio de variable o secret (no de código):

```bash
# Ver env vars de la revisión actual
az containerapp show -n ca-sqai-backend-dev -g rg-dev \
  --query "properties.template.containers[0].env" --output json

# Revertir variable específica
az containerapp update -n ca-sqai-backend-dev -g rg-dev \
  --set-env-vars "VAR_NAME=valor-anterior"

# Eliminar variable agregada por error
az containerapp update -n ca-sqai-backend-dev -g rg-dev \
  --remove-env-vars VAR_AGREGADA_POR_ERROR
```

Para secrets en Key Vault:
1. Verificar versiones disponibles: `az keyvault secret list-versions --vault-name kv-sqai-dev-central --name <secret>`
2. Activar versión anterior: `az keyvault secret set-attributes --vault-name kv-sqai-dev-central --name <secret> --version <SHA-anterior> --enabled true`

## Casos especiales

### Pipeline falla en stage Build

No hay revisión nueva ni rollback necesario — la imagen vieja sigue corriendo. Investigar:
- ¿Compila el código? `mvn compile -DskipTests` localmente
- ¿Lombok / dependencies OK?
- Logs del ACR build: Azure Portal → ACR `acrsqaidev` → Tasks → run

### Pipeline falla en stage Deploy

Imagen ya está en ACR pero el `az containerapp update` falló:
- Verificar permisos del Service Connection (`sqai-aca-dev`) sobre `ca-sqai-backend-dev`
- Verificar el SKU del ACA tiene capacidad (raro, pero posible)
- Re-disparar manualmente: `az pipelines run --id 15 --branch migracionmayo`

### Pipeline falla en stage Verify (timeout health)

Imagen ya está en ACA pero el pod no responde 200 en 5 min:
- Revisar logs: `az containerapp logs show -n ca-sqai-backend-dev -g rg-dev --container backend --tail 100`
- Causas comunes:
  - Liquibase lock stale → `UPDATE DATABASECHANGELOGLOCK SET LOCKED=0 ...`
  - Falta env var nuevo que el código requiere → agregarlo y re-disparar
  - DB connection failure → revisar firewall MySQL
- Si en 15 min no se resuelve → rollback paso a paso de arriba

## Mantenimiento de revisiones viejas

ACA mantiene hasta 100 revisiones por app. Para limpiar viejas (>30 días sin tráfico):

```bash
# Listar inactivas mayores a 30 días
az containerapp revision list -n ca-sqai-backend-dev -g rg-dev \
  --query "[?properties.active==false].{name:name, createdTime:properties.createdTime}" \
  --output table

# Borrar específicamente (opcional, ACA hace garbage collection automático)
az containerapp revision deactivate --revision <name> -n ca-sqai-backend-dev -g rg-dev
```

## Contactos en caso de incidente

| Rol | Persona |
|---|---|
| Owner Azure (rg-dev) | diego.montoya@sqasa.co |
| Admin Azure DevOps (FUSION SQAI) | (asignar) |
| Service Connection `sqai-aca-dev` | Maneja Managed Identity `id-sqai-backend-dev` |

## Referencias

- Plan migración: `SQAi_AI/Docs/PLAN-MIGRACION-ACA.md`
- Pipeline YAML: `BACKEND/azure-pipelines-backend-aca.yml`
- Variable group: `sqai-aca-dev-pipeline` (en DevOps Library)
- Última actualización: 2026-06-04 (F4 setup)
