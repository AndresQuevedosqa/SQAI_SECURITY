$ErrorActionPreference = 'Stop'

$n8n = 'https://workflows-dev.sqasa.co'
$k = 'eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiJiZjAyNzY2NC1lMjY4LTRjNjAtOGFmZi00MWUzOGZmYTRlNGUiLCJpc3MiOiJuOG4iLCJhdWQiOiJwdWJsaWMtYXBpIiwiaWF0IjoxNzc0NjIzOTE2fQ.wL4Mp-odolNz3WZdGyVjSKuCb_k-vSb-CkISxh_wEBQ'
$sourceId = '9CbTTDidAJtsKCtd'
$targetPath = 'dev/v1/strategies/generate'

$src = Invoke-RestMethod -Uri "$n8n/api/v1/workflows/$sourceId" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Get
$createBody = @{
  name = "$($src.name) REREG $(Get-Date -Format 'yyyyMMdd-HHmmss')"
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
    $wh = $full.nodes | Where-Object { $_.type -eq 'n8n-nodes-base.webhook' } | Select-Object -First 1
    if ($wh -and $wh.parameters.path -eq $targetPath -and $full.id -ne $newId -and $full.active) {
      Invoke-RestMethod -Uri "$n8n/api/v1/workflows/$($full.id)/deactivate" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Post | Out-Null
      "DEACTIVATED=$($full.id)"
    }
  } catch {}
}

$act = Invoke-WebRequest -Uri "$n8n/api/v1/workflows/$newId/activate" -Method Post -Headers @{ 'X-N8N-API-KEY' = $k } -UseBasicParsing -SkipHttpErrorCheck
"ACT_HTTP=$($act.StatusCode)"
if ($act.Content) {
  $c = $act.Content
  if ($c.Length -gt 300) { $c = $c.Substring(0, 300) + '...' }
  "ACT_BODY=$c"
}

$wf = Invoke-RestMethod -Uri "$n8n/api/v1/workflows/$newId" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Get
$oa = $wf.nodes | Where-Object { $_.type -eq 'n8n-nodes-base.openAi' } | Select-Object -First 1
$wh = $wf.nodes | Where-Object { $_.type -eq 'n8n-nodes-base.webhook' } | Select-Object -First 1
"ACTIVE=$($wf.active) OPENAI_VER=$($oa.typeVersion) WEBHOOK_ID=$($wh.webhookId)"

$payload = @{
  inputText = 'Smoke OpenAI v2 post reimport'
  systemType = 'web'
  stack = @('React', 'Spring Boot')
  nfrs = @('security', 'performance')
  constraints = @('JWT')
} | ConvertTo-Json -Depth 8

$r = Invoke-WebRequest -Uri 'https://workflows-dev.sqasa.co/webhook/dev/v1/strategies/generate' -Method Post -ContentType 'application/json' -Body $payload -UseBasicParsing -SkipHttpErrorCheck -TimeoutSec 180
"WEBHOOK_HTTP=$($r.StatusCode)"
$p = $r.Content
if ($p.Length -gt 600) { $p = $p.Substring(0, 600) + '...' }
"WEBHOOK_BODY=$p"

Start-Sleep -Seconds 2
$ex = Invoke-RestMethod -Uri "$n8n/api/v1/executions?limit=20" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Get
$last = $ex.data | Where-Object { $_.workflowId -eq $newId } | Select-Object -First 1
if ($last) {
  "LAST_EXEC_ID=$($last.id)"
  "LAST_EXEC_STATUS=$($last.status)"
  "LAST_EXEC_FINISHED=$($last.finished)"
} else {
  'LAST_EXEC=NOT_FOUND'
}
