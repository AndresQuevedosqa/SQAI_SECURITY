# Introduction 
# Checklist de migración test_automation_id

Para asegurar una migración segura y compatible de test_case_id a test_automation_id, consulta y sigue el checklist y plan de acción en:

[../../Docs/checklist_migracion_test_automation_id.md](../../Docs/checklist_migracion_test_automation_id.md)

Este checklist es obligatorio para cualquier cambio relacionado con identificadores de test y debe ser revisado antes de cada merge o despliegue.
TODO: Give a short introduction of your project. Let this section explain the objectives or the motivation behind this project. 

# Getting Started
TODO: Guide users through getting your code up and running on their own system. In this section you can talk about:
1.	Installation process
2.	Software dependencies
3.	Latest releases
4.	API references

# Build and Test

# Build, Run & Database Migration

## Build Docker image
```sh
docker buildx build -f Dockerfile.backend --platform linux/amd64 -t docker.io/estebanmogollon/sqai-backend:v1.4.3 --push .
docker buildx build -f Dockerfile.backend --platform linux/amd64 -t acrsqai.azurecr.io/sqai-backend:v1.4.8 --push .
```

## Automatización de migraciones Liquibase
El backend ejecuta automáticamente las migraciones Liquibase al arrancar el contenedor usando el script `docker-entrypoint.sh`.

**Patrón aplicado:**
1. El entrypoint ejecuta `mvn liquibase:update` usando las variables de entorno inyectadas por Kubernetes (ConfigMap/Secret).
2. Si la migración es exitosa, arranca la aplicación Spring Boot.
3. Si la migración falla, el contenedor termina y Kubernetes reintenta.

**Fragmento relevante:**
```sh
#!/bin/sh
set -e
echo "==> Ejecutando migraciones Liquibase..."
mvn liquibase:update -Dspring.datasource.url="$SPRING_DATASOURCE_URL" \
	-Dspring.datasource.username="$SPRING_DATASOURCE_USERNAME" \
	-Dspring.datasource.password="$SPRING_DATASOURCE_PASSWORD"
echo "==> Iniciando aplicación Spring Boot..."
exec java $JAVA_OPTS -jar /app/app.jar \
	--spring.datasource.url=$SPRING_DATASOURCE_URL \
	--spring.datasource.username=$SPRING_DATASOURCE_USERNAME \
	--spring.datasource.password=$SPRING_DATASOURCE_PASSWORD
```

## Ejecución en Kubernetes
Las variables de entorno se inyectan desde ConfigMap y Secret. No se usan archivos .env en producción.

## Lecciones aprendidas y problemas solucionados
- **Liquibase idempotente:** Todos los changesets usan preConditions para evitar fallos si la tabla/columna ya existe.
- **Variables de entorno:** El backend solo toma credenciales y parámetros sensibles desde ConfigMap/Secret, nunca hardcodeados ni en .env.
- **Automatización:** El arranque del contenedor ejecuta migraciones y luego la app, evitando errores de sincronización DB-app.
- **AKS readiness:** Los manifiestos y Dockerfile cumplen buenas prácticas para despliegue en AKS.
- **Debugging:** Si la migración falla, revisar logs del pod y validar variables inyectadas.

- **Servicios utilitarios desacoplados:**
	- Se agregaron los servicios DeduplicationService (deduplicación de listas), N8NOrchestrationService (integración futura con N8N) y TimeoutMonitor (monitoreo de timeouts) como clases reutilizables y desacopladas.
	- No afectan la lógica existente y pueden integrarse de forma segura cuando se requiera.
	- Ejemplos de uso documentados en `ServiceUsageExamples.java`.

## Troubleshooting
- Si el pod backend reinicia en bucle, revisar logs para errores de migración o conexión a MySQL.
- Validar que los ConfigMap y Secret estén correctamente aplicados y referenciados en el Deployment.


# Contribute
TODO: Explain how other users and developers can contribute to make your code better. 

If you want to learn more about creating good readme files then refer the following [guidelines](https://docs.microsoft.com/en-us/azure/devops/repos/git/create-a-readme?view=azure-devops). You can also seek inspiration from the below readme files:
- [ASP.NET Core](https://github.com/aspnet/Home)
- [Visual Studio Code](https://github.com/Microsoft/vscode)
- [Chakra Core](https://github.com/Microsoft/ChakraCore)




...existing code...