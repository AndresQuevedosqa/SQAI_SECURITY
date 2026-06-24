# Corregir encoding del CSV usando Import/Export
$csvPath = "src\main\resources\db\changelog\seeders\data\knowledge_base_records.csv"

Write-Host "Leyendo CSV con Import-Csv..." -ForegroundColor Cyan
$data = @()

# Leer linea por linea y hacer reemplazos
$lines = Get-Content -Path $csvPath -Encoding UTF8
$headerLine = $lines[0]
Write-Host "Header: $headerLine" -ForegroundColor Yellow

# Procesar líneas y limpiar encoding
foreach ($line in $lines[1..($lines.Count-1)]) {
    # Reemplazar patrones comunes de encoding dañado
    $cleaned = $line
    
    # Reemplazos básicos sin caracteres especiales en el script
    # Usar caracteres Unicode escapados
    $cleaned = $cleaned -replace '\xC3\xB3', 'ó'     # ó
    $cleaned = $cleaned -replace '\xC3\xA1', 'á'     # á  
    $cleaned = $cleaned -replace '\xC3\xA9', 'é'     # é
    $cleaned = $cleaned -replace '\xC3\xAD', 'í'     # í
    
    # Bullet y otros
    # $cleaned = $cleaned -replace '\xE2\x80\xA2', '•'   # bullet
    
    $data += $cleaned
}

# Guardar con UTF-8 limpio
$data | Out-File -FilePath $csvPath -Encoding UTF8 -Force

Write-Host "CSV corregido y guardado con UTF-8" -ForegroundColor Green
Write-Host "Primeras 2 lineas:" -ForegroundColor Yellow
($data | Select-Object -First 2) | ForEach-Object { Write-Host $_ }
