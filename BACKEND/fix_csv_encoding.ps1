# Regenerar CSV con encoding UTF-8
$sourceFile = "BASE-DE-CONOCIMIENTO.csv"
$outputFile = "src\main\resources\db\changelog\seeders\data\knowledge_base_records.csv"

if (-not (Test-Path $sourceFile)) {
    Write-Host "ERROR: No se encontro BASE-DE-CONOCIMIENTO.csv" -ForegroundColor Red
    exit 1
}

Write-Host "Leyendo archivo fuente..." -ForegroundColor Cyan

# Importar con UTF-8
$data = Import-Csv -Path $sourceFile -Encoding UTF8

# Mapear columnas
$mapped = $data | Select-Object -Property @(
    @{Name='sector'; Expression={$_.'Sector'}},
    @{Name='escenario_gherkin'; Expression={$_.'Escenario Gherkin'}},
    @{Name='servicio'; Expression={$_.'Servicio'}},
    @{Name='flujo_negocio'; Expression={$_.'Flujo de Negocio'}},
    @{Name='titulo'; Expression={$_.'Titulo'}},
    @{Name='resumen_descripcion'; Expression={$_.'Resumen/Descripcion'}},
    @{Name='precondiciones'; Expression={$_.'Precondiciones'}},
    @{Name='pasos_prueba'; Expression={$_.'Pasos de Prueba'}},
    @{Name='resultado_esperado'; Expression={$_.'Resultado Esperado'}}
)

# Exportar con UTF-8
$mapped | Export-Csv -Path $outputFile -Encoding UTF8 -NoTypeInformation -Force

$count = ($mapped | Measure-Object).Count
Write-Host "Exito: $count registros exportados a $outputFile" -ForegroundColor Green
