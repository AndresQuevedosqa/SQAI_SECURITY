$ErrorActionPreference = 'Stop'

$n8n = 'https://workflows-dev.sqasa.co'
$k = 'eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiJiZjAyNzY2NC1lMjY4LTRjNjAtOGFmZi00MWUzOGZmYTRlNGUiLCJpc3MiOiJuOG4iLCJhdWQiOiJwdWJsaWMtYXBpIiwiaWF0IjoxNzc0NjIzOTE2fQ.wL4Mp-odolNz3WZdGyVjSKuCb_k-vSb-CkISxh_wEBQ'
$sourceId = 'zv4JD9mxFIt6GLNL'
$path = 'dev/v1/strategies/generate'

$src = Invoke-RestMethod -Uri "$n8n/api/v1/workflows/$sourceId" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Get

$open = $src.nodes | Where-Object { $_.type -eq 'n8n-nodes-base.openAi' } | Select-Object -First 1
if (-not $open) { throw 'OpenAI node not found' }
$open.parameters.messages.messageValues[0].content = 'Eres un lead QA. Responde solo JSON valido en espanol.'
$open.parameters.messages.messageValues[1].content = 'Genera una estrategia de pruebas para un sistema web con foco en seguridad, rendimiento, cobertura y mitigaciones concretas. Devuelve JSON.'

$wh = $src.nodes | Where-Object { $_.type -eq 'n8n-nodes-base.webhook' } | Select-Object -First 1
$newWebhookId = [guid]::NewGuid().ToString()
if ($wh.PSObject.Properties.Name -contains 'webhookId') { $wh.webhookId = $newWebhookId } else { $wh | Add-Member -NotePropertyName webhookId -NotePropertyValue $newWebhookId -Force }

$createBody = @{
  name = "$($src.name) PROMPTFIX $(Get-Date -Format 'yyyyMMdd-HHmmss')"
  nodes = $src.nodes
  connections = $src.connections
  settings = $src.settings
} | ConvertTo-Json -Depth 100

$created = Invoke-RestMethod -Uri "$n8n/api/v1/workflows" -Method Post -Headers @{ 'X-N8N-API-KEY' = $k; 'Content-Type' = 'application/json' } -Body $createBody
$newId = $created.id
"NEW_ID=$newId"

$all = Invoke-RestMethod -Uri "$n8n/api/v1/workflows?limit=250" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Get
foreach ($w in $all.data) {
  try {
    $full = Invoke-RestMethod -Uri "$n8n/api/v1/workflows/$($w.id)" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Get
    $wfh = $full.nodes | Where-Object { $_.type -eq 'n8n-nodes-base.webhook' } | Select-Object -First 1
    if ($wfh -and $wfh.parameters.path -eq $path -and $full.id -ne $newId -and $full.active) {
      Invoke-RestMethod -Uri "$n8n/api/v1/workflows/$($full.id)/deactivate" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Post | Out-Null
      "DEACTIVATED=$($full.id)"
    }
  } catch {}
}

$act = Invoke-WebRequest -Uri "$n8n/api/v1/workflows/$newId/activate" -Method Post -Headers @{ 'X-N8N-API-KEY' = $k } -UseBasicParsing -SkipHttpErrorCheck
"ACT_HTTP=$($act.StatusCode)"

$r = Invoke-WebRequest -Uri 'https://workflows-dev.sqasa.co/webhook/dev/v1/strategies/generate' -Method Post -ContentType 'application/json' -Body (@{ inputText='final prompt syntax test'; systemType='web' } | ConvertTo-Json) -UseBasicParsing -SkipHttpErrorCheck -TimeoutSec 180
"WEBHOOK_HTTP=$($r.StatusCode)"
$resp = $r.Content
if ($resp.Length -gt 700) { $resp = $resp.Substring(0,700) + '...' }
"WEBHOOK_BODY=$resp"

Start-Sleep -Seconds 2
$ex = Invoke-RestMethod -Uri "$n8n/api/v1/executions?limit=20&includeData=true" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Get
$last = $ex.data | Where-Object { $_.workflowId -eq $newId } | Select-Object -First 1
if ($last) {
  "LAST_EXEC_ID=$($last.id)"
  "LAST_EXEC_STATUS=$($last.status)"
  "LAST_EXEC_FINISHED=$($last.finished)"
  if ($last.data -and $last.data.resultData -and $last.data.resultData.error) {
    "LAST_EXEC_ERROR=$($last.data.resultData.error.message)"
  }
}
