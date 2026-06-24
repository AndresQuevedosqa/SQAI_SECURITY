$ErrorActionPreference = 'Stop'

$n8n = 'https://workflows-dev.sqasa.co'
$k = 'eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiJiZjAyNzY2NC1lMjY4LTRjNjAtOGFmZi00MWUzOGZmYTRlNGUiLCJpc3MiOiJuOG4iLCJhdWQiOiJwdWJsaWMtYXBpIiwiaWF0IjoxNzc0NjIzOTE2fQ.wL4Mp-odolNz3WZdGyVjSKuCb_k-vSb-CkISxh_wEBQ'
$path = 'dev/v1/strategies/generate'
$webhookId = [guid]::NewGuid().ToString()

$createJson = @"
{
  "name": "Strategy Generation DEV OpenAI v2 gpt-4o-mini",
  "nodes": [
    {
      "id": "webhook-node-01",
      "webhookId": "$webhookId",
      "parameters": {
        "httpMethod": "POST",
        "path": "dev/v1/strategies/generate",
        "authentication": "none",
        "responseMode": "responseNode",
        "options": {}
      },
      "name": "Webhook",
      "type": "n8n-nodes-base.webhook",
      "typeVersion": 2,
      "position": [-220,260]
    },
    {
      "id": "openai-node-01",
      "name": "OpenAI Chat",
      "type": "n8n-nodes-base.openAi",
      "typeVersion": 2,
      "position": [20,260],
      "parameters": {
        "model": "gpt-4o-mini",
        "messages": {
          "messageValues": [
            {
              "roleType": "system",
              "content": "Eres un lead QA y arquitecto de pruebas. Responde solo en JSON valido en espanol."
            },
            {
              "roleType": "user",
              "content": "Input Text: {{$json.body.inputText || $json.inputText}}; System Type: {{$json.body.systemType || $json.systemType}}; Stack: {{$json.body.stack || $json.stack}}; NFRs: {{$json.body.nfrs || $json.nfrs}}; Constraints: {{$json.body.constraints || $json.constraints}}"
            }
          ]
        },
        "options": {
          "temperature": 0.3
        }
      },
      "credentials": {
        "openAiApi": {
          "id": "q4mLhOwKecZkSeo2",
          "name": "OpenAi account"
        }
      }
    },
    {
      "id": "normalize-node-01",
      "name": "Normalize Output",
      "type": "n8n-nodes-base.code",
      "typeVersion": 2,
      "position": [280,260],
      "parameters": {
        "jsCode": "const out = $json ?? {}; return [{ json: { status: 'ok', data: out } }];"
      }
    },
    {
      "id": "respond-node-01",
      "name": "Respond to Webhook",
      "type": "n8n-nodes-base.respondToWebhook",
      "typeVersion": 1.4,
      "position": [540,260],
      "parameters": {
        "respondWith": "json",
        "responseBody": "={{$json}}",
        "options": {
          "responseCode": 200
        }
      }
    }
  ],
  "connections": {
    "Webhook": { "main": [[{ "node": "OpenAI Chat", "type": "main", "index": 0 }]] },
    "OpenAI Chat": { "main": [[{ "node": "Normalize Output", "type": "main", "index": 0 }]] },
    "Normalize Output": { "main": [[{ "node": "Respond to Webhook", "type": "main", "index": 0 }]] }
  },
  "settings": { "executionOrder": "v1" }
}
"@

$created = Invoke-RestMethod -Uri "$n8n/api/v1/workflows" -Method Post -Headers @{ 'X-N8N-API-KEY' = $k; 'Content-Type' = 'application/json' } -Body $createJson
$newId = $created.id
"NEW_ID=$newId"

$all = Invoke-RestMethod -Uri "$n8n/api/v1/workflows?limit=250" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Get
foreach ($w in $all.data) {
  try {
    $full = Invoke-RestMethod -Uri "$n8n/api/v1/workflows/$($w.id)" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Get
    $wh = $full.nodes | Where-Object { $_.type -eq 'n8n-nodes-base.webhook' } | Select-Object -First 1
    if ($wh -and $wh.parameters.path -eq $path -and $full.id -ne $newId -and $full.active) {
      Invoke-RestMethod -Uri "$n8n/api/v1/workflows/$($full.id)/deactivate" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Post | Out-Null
      "DEACTIVATED=$($full.id)"
    }
  } catch {}
}

$act = Invoke-WebRequest -Uri "$n8n/api/v1/workflows/$newId/activate" -Method Post -Headers @{ 'X-N8N-API-KEY' = $k } -UseBasicParsing -SkipHttpErrorCheck
"ACT_HTTP=$($act.StatusCode)"

$wf = Invoke-RestMethod -Uri "$n8n/api/v1/workflows/$newId" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Get
$oa = $wf.nodes | Where-Object { $_.type -eq 'n8n-nodes-base.openAi' } | Select-Object -First 1
$wh = $wf.nodes | Where-Object { $_.type -eq 'n8n-nodes-base.webhook' } | Select-Object -First 1
"ACTIVE=$($wf.active) MODEL=$($oa.parameters.model) OPENAI_VER=$($oa.typeVersion) WEBHOOK_ID=$($wh.webhookId)"

$payload = @{
  inputText = 'Validacion final OpenAI v2 con modelo gpt-4o-mini'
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
