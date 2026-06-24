# Troubleshooting: Liquibase y credenciales de base de datos

## Checklist para evitar errores de migración y conexión

1. **Verifica las credenciales y base de datos**
   - Usuario: `admin`
   - Contraseña: `Colombia2025*`
   - Base de datos: `db_testing_kh`
   - Host: `mysql` (en Docker Compose)

2. **Configura correctamente en `application.properties`**
   ```properties
   spring.datasource.url=jdbc:mysql://mysql:3306/db_testing_kh?useSSL=false&allowPublicKeyRetrieval=true
   spring.datasource.username=admin
   spring.datasource.password=Colombia2025*
   ```

3. **Al ejecutar migraciones o el backend localmente, asegúrate de que Maven/Liquibase use estos valores.**
   - Puedes pasar los parámetros directamente:
     ```sh
     mvn liquibase:update -Dspring.datasource.url=jdbc:mysql://mysql:3306/db_testing_kh?useSSL=false&allowPublicKeyRetrieval=true -Dspring.datasource.username=admin -Dspring.datasource.password=Colombia2025*
     ```

4. **No reutilices archivos `.env` o configuraciones antiguas que apunten a otra base o usuario.**

5. **Si la tabla `databasechangelog` no existe, es porque las migraciones no se han aplicado en la base correcta.**

6. **Consulta los secretos de Kubernetes (`02-config-secrets.yaml`) para los valores válidos en ambientes cloud.**

---
**Lección aprendida:**
Siempre valida que la configuración local y de CI apunte a la misma base y credenciales que los secretos oficiales. Esto previene errores de conexión y migraciones no aplicadas.
# Flujo Local de Migración y Arranque de la Solución SQAi

Este README describe el flujo recomendado para levantar toda la solución localmente, asegurando que las migraciones de base de datos se apliquen correctamente antes de iniciar los servicios.

## 1. Requisitos previos
- Docker y Docker Compose instalados
- Java 17+ (solo si quieres correr el backend fuera de contenedor)
- Maven (opcional, solo si quieres correr migraciones fuera de contenedor)

## 2. Levantar la base de datos

```sh
cd BACKEND
# Levanta solo la base de datos
docker compose up -d mysql
```

## 3. Ejecutar migraciones Liquibase

Puedes ejecutar las migraciones de dos formas:

### a) Usando Maven local
```sh
cd BACKEND
mvn liquibase:update
```

### b) Usando Maven en contenedor (recomendado si no tienes Maven local)
```sh
cd BACKEND
# Ejecuta migraciones usando Maven en Docker
# Asegúrate de que el contenedor mysql esté arriba
# Usa la red host solo en Linux, en Windows/Mac usa --network=backend_default

docker run --rm --network=backend_default -v %cd%:/app -w /app maven:3.9-eclipse-temurin-17 mvn liquibase:update
```

## 4. Levantar el backend y frontend

```sh
cd BACKEND
# Levanta todos los servicios (backend, frontend, selenium, etc.)
docker compose up -d
```

## 5. Validar la aplicación
- Accede a http://localhost:8080 para el backend (Swagger, API)
- Accede a http://localhost:5173 para el frontend
- Ejecuta pruebas automáticas si lo deseas

## 6. Apagar todo
```sh
cd BACKEND
docker compose down -v
```

---

## Script automatizado: `run_local_stack.ps1`

Este script automatiza el flujo anterior para Windows PowerShell.

```powershell
# run_local_stack.ps1
# Ejecuta todo el flujo local: DB, migraciones, backend, frontend

cd BACKEND
Write-Host "Levantando base de datos..."
docker compose up -d mysql

Write-Host "Ejecutando migraciones Liquibase..."
docker run --rm --network=backend_default -v $PWD:/app -w /app maven:3.9-eclipse-temurin-17 mvn liquibase:update

Write-Host "Levantando todos los servicios..."
docker compose up -d

Write-Host "Solución levantada. Backend: http://localhost:8080  Frontend: http://localhost:5173"
```

---

## Notas
- Si tienes errores de red en Docker Desktop, revisa el nombre de la red (`backend_default`) con `docker network ls`.
- Si cambias el nombre del servicio o la red, ajusta el script.
- Si necesitas limpiar todo, usa `docker compose down -v` para borrar volúmenes y datos.

---

## Workaround temporal: migración Liquibase dependiente de tabla ausente

**Contexto:**
Si el backend no arranca y los logs muestran un error Liquibase como:

```
Failed to open the referenced table 'test_automations' [Failed SQL: (1824) ALTER TABLE ... FOREIGN KEY ... REFERENCES test_automations (id)]
```

**Solución temporal:**
1. Edita `src/main/resources/db/changelog/changelog-master.xml`.
2. Comenta la línea:
   ```xml
   <include file="changesets/20260330_001_create_self_healing_event_table.xml" relativeToChangelogFile="true"/>
   ```
   Deja así:
   ```xml
   <!-- <include file="changesets/20260330_001_create_self_healing_event_table.xml" relativeToChangelogFile="true"/> -->
   ```
3. Vuelve a levantar el backend (`docker compose down -v; docker compose build backend; docker compose up -d`).

**Restaurar el changeset:**
Cuando la tabla `test_automations` esté disponible (creada por una migración previa y aplicada correctamente), descomenta la línea en el changelog y vuelve a aplicar las migraciones.

**Recomendación:**
- Mantén este workaround documentado hasta que la dependencia esté resuelta.
- Si trabajas en equipo, avisa a los demás para evitar bloqueos.
