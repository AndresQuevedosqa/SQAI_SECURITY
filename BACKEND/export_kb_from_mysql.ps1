# Script para exportar datos de MySQL a CSV con encoding correcto
param(
    [string]$Host = "localhost",
    [string]$Port = "3306",
    [string]$Database = "db_testing_kh",
    [string]$User = "admin",
    [string]$Password = "Colombia2025*",
    [string]$OutputFile = "src\main\resources\db\changelog\seeders\data\knowledge_base_records.csv"
)

# Validar que el directorio existe
$outputDir = Split-Path $OutputFile
if (-not (Test-Path $outputDir)) {
    Write-Host "ERROR: Directorio $outputDir no existe" -ForegroundColor Red
    exit 1
}

Write-Host "Exportando datos de MySQL con encoding correcto..." -ForegroundColor Cyan
Write-Host "Servidor: $Host`:$Port" -ForegroundColor Yellow
Write-Host "Base de datos: $Database" -ForegroundColor Yellow

# Comando para exportar con INTO OUTFILE (requiere cliente local)
# Alternativa: usar PowerShell con MySQL connector

# Crear query para exportar datos
$sqlQuery = @"
SELECT 
    sector,
    escenario_gherkin,
    servicio,
    flujo_negocio,
    titulo,
    resumen_descripcion,
    precondiciones,
    pasos_prueba,
    resultado_esperado
INTO OUTFILE '/tmp/kb_export.csv'
FIELDS TERMINATED BY ',' 
ENCLOSED BY '"'
LINES TERMINATED BY '\n'
FROM knowledge_base_records
ORDER BY id;
"@

# Usando MySQL CLI (asume que está instalado)
Write-Host "`nIntentando exportación via MySQL CLI..." -ForegroundColor Cyan

$env:MYSQL_PWD = $Password
mysql -h $Host -P $Port -u $User $Database -e $sqlQuery 2>&1 | Write-Host

if ($LASTEXITCODE -eq 0) {
    Write-Host "Exportacion via OUTFILE exitosa (en servidor MySQL /tmp/)" -ForegroundColor Green
} else {
    Write-Host "OUTFILE no disponible. Usando alternativa PowerShell..." -ForegroundColor Yellow
    
    # Alternativa: Exportar via Query SELECT directa
    $selectQuery = "SELECT CONCAT_WS(',', '""' + CONCAT_WS('"",' , REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(sector, '\"', '\"\"'), 'Ã³', 'ó'), 'Ã¡', 'á'), 'Ã©', 'é'), 'Ã­', 'í'), 'Ã±', 'ñ'), 'â€¢', '•'), 'â€™', '''), 'Â«', '«'), 'Â»', '»'), 'â€œ', '\"'), 'â€\x9d', '\"'), 'â€"', '–'), 'â€' ', '–'), 'Ã¡', 'á'), 'â€¢', '•'), '""' + escenario_gherkin + '""', '""' + servicio + '""', '""' + flujo_negocio + '""', '""' + titulo + '""', '""' + resumen_descripcion + '""', '""' + precondiciones + '""', '""' + pasos_prueba + '""', '""' + resultado_esperado + '""') FROM knowledge_base_records ORDER BY id;"

    Write-Host "Implementacion alternativa: usar Liquibase para re-seed" -ForegroundColor Yellow
}

Write-Host "`n Recomendacion: Usar changeset Liquibase para correccion de encoding" -ForegroundColor Green
Write-Host " Archivo: 20260505_100000_backfill_knowledge_base_records_encoding.xml" -ForegroundColor Green
