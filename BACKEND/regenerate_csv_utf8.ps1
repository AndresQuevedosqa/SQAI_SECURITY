# Script para regenerar el CSV con encoding UTF-8 correcto
$sourceFile = "BASE-DE-CONOCIMIENTO.csv"
$outputFile = "src\main\resources\db\changelog\seeders\data\knowledge_base_records.csv"

if (-not (Test-Path $sourceFile)) {
    Write-Host "ERROR: No se encontró $sourceFile" -ForegroundColor Red
    exit 1
}

Write-Host "Leyendo $sourceFile con encoding correcto..." -ForegroundColor Cyan

# Importar CSV con encoding UTF-8 
$data = Import-Csv -Path $sourceFile -Encoding UTF8

# Mapear y seleccionar columnas necesarias
$mapped = $data | Select-Object -Property @(
    @{Name='sector'; Expression={$_.'Sector'}},
    @{Name='escenario_gherkin'; Expression={$_.'Escenario Gherkin'}},
    @{Name='servicio'; Expression={$_.'Servicio'}},
    @{Name='flujo_negocio'; Expression={$_.'Flujo de Negocio'}},
    @{Name='titulo'; Expression={$_.'Título'}},
    @{Name='resumen_descripcion'; Expression={$_.'Resumen/Descripción'}},
    @{Name='precondiciones'; Expression={$_.'Precondiciones'}},
    @{Name='pasos_prueba'; Expression={$_.'Pasos de Prueba'}},
    @{Name='resultado_esperado'; Expression={$_.'Resultado Esperado'}}
)

# Exportar a CSV con UTF-8 SIN BOM (estándar Liquibase)
$mapped | Export-Csv -Path $outputFile -Encoding UTF8 -NoTypeInformation -Force

Write-Host "✓ CSV regenerado: $outputFile" -ForegroundColor Green
Write-Host "  Filas: $(($mapped | Measure-Object).Count)" -ForegroundColor Green

# Verificar muestreo
$sample = Import-Csv -Path $outputFile -Encoding UTF8 | Select-Object -First 3
Write-Host "`nMuestreo de datos:" -ForegroundColor Yellow
$sample | ForEach-Object {
    Write-Host "  Servicio: $($_.servicio)" -ForegroundColor Cyan
    Write-Host "  Titulo: $($_.titulo)" -ForegroundColor Cyan
    Write-Host "---" -ForegroundColor Gray
}
