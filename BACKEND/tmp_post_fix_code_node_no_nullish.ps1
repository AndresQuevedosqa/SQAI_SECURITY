$ErrorActionPreference = 'Stop'

$n8n = 'https://workflows-dev.sqasa.co'
$k = 'eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiJiZjAyNzY2NC1lMjY4LTRjNjAtOGFmZi00MWUzOGZmYTRlNGUiLCJpc3MiOiJuOG4iLCJhdWQiOiJwdWJsaWMtYXBpIiwiaWF0IjoxNzc0NjIzOTE2fQ.wL4Mp-odolNz3WZdGyVjSKuCb_k-vSb-CkISxh_wEBQ'
$sourceId = 'nYLdzEq3K12SKbas'
$path = 'dev/v1/strategies/generate'

$src = Invoke-RestMethod -Uri "$n8n/api/v1/workflows/$sourceId" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Get

# Fix JS code for older runtime compatibility (no nullish coalescing)
$norm = $src.nodes | Where-Object { $_.name -eq 'Normalize Output' } | Select-Object -First 1
if (-not $norm) { throw 'Normalize Output node not found' }
$norm.parameters.jsCode = "const out = ($json !== undefined && $json !== null) ? $json : {}; return [{ json: { status: 'ok', data: out } }];"

$newWebhookId = [guid]::NewGuid().ToString()
$wh = $src.nodes | Where-Object { $_.type -eq 'n8n-nodes-base.webhook' } | Select-Object -First 1
if ($wh.PSObject.Properties.Name -contains 'webhookId') { $wh.webhookId = $newWebhookId } else { $wh | Add-Member -NotePropertyName webhookId -NotePropertyValue $newWebhookId -Force }

$createBody = @{
  name = "$($src.name) JSFIX $(Get-Date -Format 'yyyyMMdd-HHmmss')"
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

$wf = Invoke-RestMethod -Uri "$n8n/api/v1/workflows/$newId" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Get
$oa = $wf.nodes | Where-Object { $_.type -eq 'n8n-nodes-base.openAi' } | Select-Object -First 1
$wfn = $wf.nodes | Where-Object { $_.name -eq 'Normalize Output' } | Select-Object -First 1
"ACTIVE=$($wf.active) OPENAI_VER=$($oa.typeVersion) MODEL=$($oa.parameters.model)"
"NORM_CODE=$($wfn.parameters.jsCode)"

$payload = @{
  inputText = 'Validacion final after JS fix'
  systemType = 'web'
  stack = @('React','Spring Boot')
  nfrs = @('security','performance')
  constraints = @('JWT')
} | ConvertTo-Json -Depth 8

$r = Invoke-WebRequest -Uri 'https://workflows-dev.sqasa.co/webhook/dev/v1/strategies/generate' -Method Post -ContentType 'application/json' -Body $payload -UseBasicParsing -SkipHttpErrorCheck -TimeoutSec 180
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
} else {
  'LAST_EXEC=NOT_FOUND'
}
