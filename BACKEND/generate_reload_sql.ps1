param(
    [string]$CsvPath = "src\main\resources\db\changelog\seeders\data\knowledge_base_records.csv",
    [string]$OutputSql = "reload_knowledge_base.sql"
)

Set-Location $PSScriptRoot

Write-Host "Leyendo CSV..." -ForegroundColor Cyan
$rows = Import-Csv -Path $CsvPath -Encoding UTF8

# Fix mojibake: el CSV fue guardado como UTF-8 pero leido como Windows-1252,
# lo que produjo doble codificacion (ej: o-con-acento = Ã³ en lugar de o-acento).
# Para revertir: codificar el string como Windows-1252 (recupera bytes UTF-8 originales)
# y luego decodificar como UTF-8.
$win1252 = [System.Text.Encoding]::GetEncoding(1252)
$utf8    = [System.Text.Encoding]::UTF8

function Fix-Mojibake($s) {
    if ($null -eq $s -or $s -eq "") { return "" }
    try {
        $bytes = $win1252.GetBytes($s)
        return $utf8.GetString($bytes)
    } catch {
        return $s
    }
}

function Escape-Sql($s) {
    if ($null -eq $s) { return "NULL" }
    $s = $s -replace "'","''"
    $s = $s -replace "\\","\\"
    return "'$s'"
}

Write-Host "Generando SQL para $($rows.Count) registros..." -ForegroundColor Cyan

$sb = [System.Text.StringBuilder]::new()
[void]$sb.AppendLine("-- Recarga de knowledge_base_records con encoding correcto")
[void]$sb.AppendLine("-- Generado: " + (Get-Date -Format "yyyy-MM-dd HH:mm:ss"))
[void]$sb.AppendLine("")
[void]$sb.AppendLine("SET NAMES utf8mb4;")
[void]$sb.AppendLine("SET CHARACTER SET utf8mb4;")
[void]$sb.AppendLine("")
[void]$sb.AppendLine("DELETE FROM knowledge_base_records;")
[void]$sb.AppendLine("")

$count = 0
foreach ($row in $rows) {
    $sector             = Escape-Sql (Fix-Mojibake $row.sector)
    $escenario          = Escape-Sql (Fix-Mojibake $row.escenario_gherkin)
    $servicio           = Escape-Sql (Fix-Mojibake $row.servicio)
    $flujo              = Escape-Sql (Fix-Mojibake $row.flujo_negocio)
    $titulo             = Escape-Sql (Fix-Mojibake $row.titulo)
    $resumen            = Escape-Sql (Fix-Mojibake $row.resumen_descripcion)
    $precondiciones     = Escape-Sql (Fix-Mojibake $row.precondiciones)
    $pasos              = Escape-Sql (Fix-Mojibake $row.pasos_prueba)
    $resultado          = Escape-Sql (Fix-Mojibake $row.resultado_esperado)

    [void]$sb.AppendLine("INSERT INTO knowledge_base_records (sector, escenario_gherkin, servicio, flujo_negocio, titulo, resumen_descripcion, precondiciones, pasos_prueba, resultado_esperado) VALUES ($sector, $escenario, $servicio, $flujo, $titulo, $resumen, $precondiciones, $pasos, $resultado);")
    $count++
    if ($count % 500 -eq 0) { Write-Host "  Procesados: $count..." }
}

[void]$sb.AppendLine("")
[void]$sb.AppendLine("SELECT COUNT(*) as total_recargado FROM knowledge_base_records;")
[void]$sb.AppendLine("SELECT id, titulo, resultado_esperado FROM knowledge_base_records WHERE id <= 5;")

[System.IO.File]::WriteAllText(
    (Join-Path $PSScriptRoot $OutputSql),
    $sb.ToString(),
    [System.Text.Encoding]::UTF8
)

Write-Host "`n✅ SQL generado: $OutputSql ($count registros)" -ForegroundColor Green
Write-Host "   Abre ese archivo en DBeaver y ejecútalo." -ForegroundColor Yellow
