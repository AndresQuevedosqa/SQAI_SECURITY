$ErrorActionPreference = 'Stop'

# Historical maintenance script for the active FEAT-03 strategy workflow.
# For diagnosis and health validation, use BACKEND/healthcheck_strategy_workflow.ps1.
$n8n = 'https://workflows-dev.sqasa.co'
$k = 'eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiJiZjAyNzY2NC1lMjY4LTRjNjAtOGFmZi00MWUzOGZmYTRlNGUiLCJpc3MiOiJuOG4iLCJhdWQiOiJwdWJsaWMtYXBpIiwiaWF0IjoxNzc0NjIzOTE2fQ.wL4Mp-odolNz3WZdGyVjSKuCb_k-vSb-CkISxh_wEBQ'
$id = 'Q8hXYEoDwWyJSpge'

$w = Invoke-RestMethod -Uri "$n8n/api/v1/workflows/$id" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Get

# Keep existing nodes/prompts, fix only connection structure and ensure responseNode mode.
$webhook = $w.nodes | Where-Object { $_.type -eq 'n8n-nodes-base.webhook' } | Select-Object -First 1
if (-not $webhook) { throw 'Webhook node not found' }
$webhook.parameters.responseMode = 'responseNode'

$connections = @{
  'Webhook' = @{
    main = @(
      @(
        @{ node = 'OpenAI Chat'; type = 'main'; index = 0 }
      )
    )
  }
  'OpenAI Chat' = @{
    main = @(
      @(
        @{ node = 'Respond to Webhook'; type = 'main'; index = 0 }
      )
    )
  }
}

$body = @{
  name = $w.name
  nodes = $w.nodes
  connections = $connections
  settings = $w.settings
} | ConvertTo-Json -Depth 100

Invoke-RestMethod -Uri "$n8n/api/v1/workflows/$id" -Headers @{ 'X-N8N-API-KEY' = $k; 'Content-Type' = 'application/json' } -Method Put -Body $body | Out-Null
Invoke-RestMethod -Uri "$n8n/api/v1/workflows/$id/deactivate" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Post | Out-Null
Invoke-RestMethod -Uri "$n8n/api/v1/workflows/$id/activate" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Post | Out-Null

$check = Invoke-RestMethod -Uri "$n8n/api/v1/workflows/$id" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Get
"UPDATED_WORKFLOW=$id"
"ACTIVE=$($check.active)"
"CONNECTIONS_OK=" + (($check.connections.'Webhook'.main[0][0].node -eq 'OpenAI Chat') -and ($check.connections.'OpenAI Chat'.main[0][0].node -eq 'Respond to Webhook'))
"RESPONSE_MODE=" + (($check.nodes | Where-Object { $_.type -eq 'n8n-nodes-base.webhook' } | Select-Object -First 1).parameters.responseMode)
