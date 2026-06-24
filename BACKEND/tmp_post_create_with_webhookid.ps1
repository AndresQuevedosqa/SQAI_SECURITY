$ErrorActionPreference = 'Stop'

$n8n = 'https://workflows-dev.sqasa.co'
$k = 'eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiJiZjAyNzY2NC1lMjY4LTRjNjAtOGFmZi00MWUzOGZmYTRlNGUiLCJpc3MiOiJuOG4iLCJhdWQiOiJwdWJsaWMtYXBpIiwiaWF0IjoxNzc0NjIzOTE2fQ.wL4Mp-odolNz3WZdGyVjSKuCb_k-vSb-CkISxh_wEBQ'
$path = 'dev/v1/strategies/generate'
$newWebhookId = [guid]::NewGuid().ToString()

$createJson = @"
{
  "name": "Strategy Generation DEV OpenAI v2 POST wWebhookId",
  "nodes": [
    {
      "id": "webhook-node-01",
      "webhookId": "$newWebhookId",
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
      "position": [-220, 260]
    },
    {
      "id": "openai-node-01",
      "parameters": {
        "model": "gpt-4",
        "messages": {
          "messageValues": [
            {
              "roleType": "system",
              "content": "Eres un lead QA. Responde solo en JSON valido en espanol."
            },
            {
              "roleType": "user",
              "content": "Input Text: {{$json.body.inputText || $json.inputText}}; System Type: {{$json.body.systemType || $json.systemType}}"
            }
          ]
        },
        "options": { "temperature": 0.3 }
      },
      "name": "OpenAI Chat",
      "type": "n8n-nodes-base.openAi",
      "typeVersion": 2,
      "position": [40, 260],
      "credentials": {
        "openAiApi": {
          "id": "q4mLhOwKecZkSeo2",
          "name": "OpenAi account"
        }
      }
    },
    {
      "id": "normalize-node-01",
      "parameters": {
        "jsCode": "const out = $json ?? {}; return [{ json: { status: 'ok', data: out } }];"
      },
      "name": "Normalize Output",
      "type": "n8n-nodes-base.code",
      "typeVersion": 2,
      "position": [300, 260]
    },
    {
      "id": "respond-node-01",
      "parameters": {
        "respondWith": "json",
        "responseBody": "={{$json}}",
        "options": { "responseCode": 200 }
      },
      "name": "Respond to Webhook",
      "type": "n8n-nodes-base.respondToWebhook",
      "typeVersion": 1.4,
      "position": [560, 260]
    }
  ],
  "connections": {
    "Webhook": {
      "main": [[{ "node": "OpenAI Chat", "type": "main", "index": 0 }]]
    },
    "OpenAI Chat": {
      "main": [[{ "node": "Normalize Output", "type": "main", "index": 0 }]]
    },
    "Normalize Output": {
      "main": [[{ "node": "Respond to Webhook", "type": "main", "index": 0 }]]
    }
  },
  "settings": {
    "executionOrder": "v1"
  }
}
"@

$created = Invoke-RestMethod -Uri "$n8n/api/v1/workflows" -Method Post -Headers @{ 'X-N8N-API-KEY' = $k; 'Content-Type' = 'application/json' } -Body $createJson
$newId = $created.id
"NEW_ID=$newId WEBHOOK_ID_SET=$newWebhookId"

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

$a = Invoke-WebRequest -Uri "$n8n/api/v1/workflows/$newId/activate" -Method Post -Headers @{ 'X-N8N-API-KEY' = $k } -UseBasicParsing -SkipHttpErrorCheck
"ACT_HTTP=$($a.StatusCode)"

$wf = Invoke-RestMethod -Uri "$n8n/api/v1/workflows/$newId" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Get
$wh = $wf.nodes | Where-Object { $_.type -eq 'n8n-nodes-base.webhook' } | Select-Object -First 1
"ACTIVE=$($wf.active) WEBHOOK_ID_NOW=$($wh.webhookId)"

$r = Invoke-WebRequest -Uri 'https://workflows-dev.sqasa.co/webhook/dev/v1/strategies/generate' -Method Post -ContentType 'application/json' -Body (@{ inputText='post-only-webhookid-test'; systemType='web' } | ConvertTo-Json) -UseBasicParsing -SkipHttpErrorCheck -TimeoutSec 120
"WEBHOOK_HTTP=$($r.StatusCode)"
$body = $r.Content
if ($body.Length -gt 600) { $body = $body.Substring(0,600) + '...' }
"WEBHOOK_BODY=$body"
