$ErrorActionPreference = 'Stop'
$k = 'eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiJiZjAyNzY2NC1lMjY4LTRjNjAtOGFmZi00MWUzOGZmYTRlNGUiLCJpc3MiOiJuOG4iLCJhdWQiOiJwdWJsaWMtYXBpIiwiaWF0IjoxNzc0NjIzOTE2fQ.wL4Mp-odolNz3WZdGyVjSKuCb_k-vSb-CkISxh_wEBQ'

# Eliminar workflow roto
try {
  $del = Invoke-WebRequest -Uri 'https://workflows-dev.sqasa.co/api/v1/workflows/6E9X76kKkZ1uRIEk' -Method Delete -Headers @{ 'X-N8N-API-KEY' = $k } -UseBasicParsing
  "DELETE_BROKEN=$($del.StatusCode)"
} catch {
  "DELETE_BROKEN=ERR:$($_.Exception.Message)"
}

# Verificar que el usuario prompt NO tiene newlines en la expresion
$script = Get-Content '.\tmp_post_canonical_strategy_json.ps1' -Raw
$contentLine = ($script -split "`n") | Where-Object { $_ -match '"content": "=\{\{' } | Select-Object -First 1
"EXPR_LINE_LENGTH=$($contentLine.Trim().Length)"
$hasNewlineInExpr = $contentLine -match '\\n'
"EXPR_HAS_BACKSLASH_N=$hasNewlineInExpr"

# Si hay \n en la expresion, el test de que NO haya newlines reales
# La expresion debe estar completamente en 1 sola linea (lo que tenemos ahora)
"EXPR_PREVIEW=$($contentLine.Trim().Substring(0, [Math]::Min(120, $contentLine.Trim().Length)))"
