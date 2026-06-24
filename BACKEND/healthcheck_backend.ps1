# PowerShell script: Health check para backend Spring Boot

$backendUrl = "http://localhost:8080"

Write-Host "[HealthCheck] Verificando /actuator/health..."
$response = Invoke-WebRequest -Uri "$backendUrl/actuator/health" -UseBasicParsing -ErrorAction SilentlyContinue
if ($response.StatusCode -eq 200) {
    Write-Host "[OK] /actuator/health: Status 200 (UP)"
} else {
    Write-Host "[ERROR] /actuator/health: Status $($response.StatusCode)"
    exit 1
}

Write-Host "[HealthCheck] Verificando endpoint /api/v1/strategies..."
$response = Invoke-WebRequest -Uri "$backendUrl/api/v1/strategies" -UseBasicParsing -ErrorAction SilentlyContinue
if ($response.StatusCode -eq 200) {
    Write-Host "[OK] /api/v1/strategies: Status 200 (OK)"
} else {
    Write-Host "[ERROR] /api/v1/strategies: Status $($response.StatusCode)"
    exit 1
}

Write-Host "[HealthCheck] Health check backend finalizado correctamente."
exit 0
