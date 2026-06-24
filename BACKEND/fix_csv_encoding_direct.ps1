# Script para corregir encoding en el CSV existente
$csvPath = "src\main\resources\db\changelog\seeders\data\knowledge_base_records.csv"
$backupPath = "$csvPath.backup"

if (-not (Test-Path $csvPath)) {
    Write-Host "ERROR: No se encontro $csvPath" -ForegroundColor Red
    exit 1
}

Write-Host "Corrigiendo encoding en CSV..." -ForegroundColor Cyan

# Crear backup
Copy-Item $csvPath $backupPath -Force
Write-Host "Backup creado: $backupPath" -ForegroundColor Gray

# Leer el archivo con encoding ISO-8859-1 (la mayoría de descodificaciones UTF-8 mal hechas)
$content = Get-Content -Path $csvPath -Encoding UTF8 -Raw

# Reemplazar caracteres mal codificados por acentos correctos
$corrected = $content `
    -replace 'Ã³', 'ó' `
    -replace 'Ã¡', 'á' `
    -replace 'Ã©', 'é' `
    -replace 'Ã­', 'í' `
    -replace 'Ã±', 'ñ' `
    -replace 'Ã‡', 'Ç' `
    -replace 'Ã§', 'ç' `
    -replace 'â€¢', '•' `
    -replace 'â€™', ''' `
    -replace 'â€œ', '"' `
    -replace 'â€\x9d', '"' `
    -replace 'â€"', '–' `
    -replace 'Â«', '«' `
    -replace 'Â»', '»' `
    -replace 'â€' ', '–'

# Guardar con encoding UTF-8 limpio
[System.IO.File]::WriteAllText($csvPath, $corrected, [System.Text.Encoding]::UTF8)

Write-Host "Archivo corregido con UTF-8 limpio" -ForegroundColor Green

# Verificar primeras líneas
Write-Host "`nMuestreo del archivo corregido (primeras 3 líneas):" -ForegroundColor Yellow
Get-Content $csvPath | Select-Object -First 3 | ForEach-Object {
    Write-Host $_
}
