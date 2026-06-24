 # run_local_stack.ps1
# Ejecuta todo el flujo local: DB, migraciones, backend, frontend
Write-Host "Levantando base de datos..."
docker compose up -d mysql

Write-Host "Ejecutando migraciones Liquibase..."
	$localPath = $(Get-Location)
	docker run --rm --network=backend_default -v "${localPath}:/app" -w /app maven:3.9-eclipse-temurin-17 mvn liquibase:update

Write-Host "Levantando todos los servicios..."
docker compose up -d

Write-Host "Solución levantada. Backend: http://localhost:8080  Frontend: http://localhost:5173"
