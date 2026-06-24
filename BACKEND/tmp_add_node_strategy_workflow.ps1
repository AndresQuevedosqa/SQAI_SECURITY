$ErrorActionPreference = 'Stop'

$n8n = 'https://workflows-dev.sqasa.co'
$k = 'eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiJiZjAyNzY2NC1lMjY4LTRjNjAtOGFmZi00MWUzOGZmYTRlNGUiLCJpc3MiOiJuOG4iLCJhdWQiOiJwdWJsaWMtYXBpIiwiaWF0IjoxNzc0NjIzOTE2fQ.wL4Mp-odolNz3WZdGyVjSKuCb_k-vSb-CkISxh_wEBQ'
$targetPath = 'dev/v1/strategies/generate'

$all = Invoke-RestMethod -Uri "$n8n/api/v1/workflows?limit=250" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Get
$wf = $null
foreach ($w in $all.data) {
  try {
    $tmp = Invoke-RestMethod -Uri "$n8n/api/v1/workflows/$($w.id)" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Get
    $wh = $tmp.nodes | Where-Object { $_.type -eq 'n8n-nodes-base.webhook' } | Select-Object -First 1
    if ($tmp.active -and $wh -and $wh.parameters.path -eq $targetPath) {
      $wf = $tmp
      break
    }
  } catch {}
}
if (-not $wf) { throw 'No active workflow found for target path' }
"TARGET_WF=$($wf.id) NAME=$($wf.name)"

$openName = 'OpenAI Chat'
$respondName = 'Respond to Webhook'
$normalizeName = 'Normalize Output'

$openNode = $wf.nodes | Where-Object { $_.name -eq $openName } | Select-Object -First 1
$respondNode = $wf.nodes | Where-Object { $_.name -eq $respondName } | Select-Object -First 1
if (-not $openNode -or -not $respondNode) { throw 'Required nodes OpenAI Chat / Respond to Webhook not found' }

$existing = $wf.nodes | Where-Object { $_.name -eq $normalizeName } | Select-Object -First 1
if (-not $existing) {
  $newNode = [ordered]@{
    id = 'normalize-output-node'
    name = $normalizeName
    type = 'n8n-nodes-base.code'
    typeVersion = 2
    position = @(220, 260)
    parameters = [ordered]@{
      jsCode = "const out = $json ?? {}; return [{ json: { status: 'ok', data: out } }];"
    }
  }
  $wf.nodes += $newNode
  'NODE_ADDED=True'
} else {
  $existing.type = 'n8n-nodes-base.code'
  $existing.typeVersion = 2
  $existing.parameters = [ordered]@{
    jsCode = "const out = $json ?? {}; return [{ json: { status: 'ok', data: out } }];"
  }
  'NODE_ADDED=False_NODE_UPDATED=True'
}

if (-not $wf.connections) {
  $wf | Add-Member -NotePropertyName connections -NotePropertyValue @{} -Force
}

if ($wf.connections.PSObject.Properties.Name -contains $openName) {
  $wf.connections.$openName = @{ main = @(@(@{ node = $normalizeName; type = 'main'; index = 0 })) }
} else {
  $wf.connections | Add-Member -NotePropertyName $openName -NotePropertyValue @{ main = @(@(@{ node = $normalizeName; type = 'main'; index = 0 })) } -Force
}

if ($wf.connections.PSObject.Properties.Name -contains $normalizeName) {
  $wf.connections.$normalizeName = @{ main = @(@(@{ node = $respondName; type = 'main'; index = 0 })) }
} else {
  $wf.connections | Add-Member -NotePropertyName $normalizeName -NotePropertyValue @{ main = @(@(@{ node = $respondName; type = 'main'; index = 0 })) } -Force
}

$body = [ordered]@{
  name = $wf.name
  nodes = $wf.nodes
  connections = $wf.connections
  settings = $wf.settings
} | ConvertTo-Json -Depth 100

$u = Invoke-WebRequest -Uri "$n8n/api/v1/workflows/$($wf.id)" -Method Put -Headers @{ 'X-N8N-API-KEY' = $k; 'Content-Type' = 'application/json' } -Body $body -UseBasicParsing -SkipHttpErrorCheck
"PUT_HTTP=$($u.StatusCode)"

$a = Invoke-WebRequest -Uri "$n8n/api/v1/workflows/$($wf.id)/activate" -Method Post -Headers @{ 'X-N8N-API-KEY' = $k } -UseBasicParsing -SkipHttpErrorCheck
"ACT_HTTP=$($a.StatusCode)"

$verify = Invoke-RestMethod -Uri "$n8n/api/v1/workflows/$($wf.id)" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Get
"VERIFY_ACTIVE=$($verify.active)"
$hasNorm = [bool]($verify.nodes | Where-Object { $_.name -eq $normalizeName } | Select-Object -First 1)
"VERIFY_NODE_PRESENT=$hasNorm"
"VERIFY_CONN=$($verify.connections | ConvertTo-Json -Depth 12 -Compress)"
