#!/usr/bin/env pwsh
# validate-env.ps1
# Valida que el archivo .env tenga valores reales y no de prueba

$envFile = Join-Path $PSScriptRoot '..' '.env'
if (!(Test-Path $envFile)) {
    Write-Error ".env file not found at $envFile"
    exit 1
}

$envVars = Get-Content $envFile | Where-Object { $_ -notmatch '^#' -and $_ -match '=' }
$failures = @()

# Define patrones de valores de prueba
$testPatterns = @(
    'localhost', '127.0.0.1', 'test', 'dummy', 'changeme', 'password', 'example', 'sample', 'default', 'root', 'admin', 'secret', 'sqai_feat06_it'
)

foreach ($line in $envVars) {
    $parts = $line -split '=', 2
    $key = $parts[0].Trim()
    $value = $parts[1].Trim()
    if ($value.Length -eq 0) {
        $failures += "$key is empty"
        continue
    }
    foreach ($pattern in $testPatterns) {
        if ($value -match $pattern) {
            $failures += "$key contains test value: $pattern"
        }
    }
}

if ($failures.Count -gt 0) {
    Write-Host "[ERROR] .env validation failed:"
    $failures | ForEach-Object { Write-Host " - $_" }
    exit 2
} else {
    Write-Host "[OK] .env validation passed: all values appear real."
}
