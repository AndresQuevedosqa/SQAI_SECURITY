$ErrorActionPreference = 'Stop'

$n8n = 'https://workflows-dev.sqasa.co'
$k = 'eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiJiZjAyNzY2NC1lMjY4LTRjNjAtOGFmZi00MWUzOGZmYTRlNGUiLCJpc3MiOiJuOG4iLCJhdWQiOiJwdWJsaWMtYXBpIiwiaWF0IjoxNzc0NjIzOTE2fQ.wL4Mp-odolNz3WZdGyVjSKuCb_k-vSb-CkISxh_wEBQ'

$srcPath = 'C:\Users\dmont\Documents\PoyectosSQA\GeneracionEstrategiadePrueba\n8n_strategy_generation_workflow.json'
$src = Get-Content -Raw -Path $srcPath | ConvertFrom-Json

$systemPrompt = $src.nodes[1].parameters.messages.messageValues[0].content
$userPrompt = $src.nodes[1].parameters.messages.messageValues[1].content

# Compatible workflow body: Webhook -> OpenAI -> Respond (responseNode)
$nodes = @(
    @{
        parameters = @{
            httpMethod = 'POST'
            path = 'dev/v1/strategies/generate'
            authentication = 'none'
            responseMode = 'responseNode'
            options = @{}
        }
        id = 'webhook-input-es'
        name = 'Webhook'
        type = 'n8n-nodes-base.webhook'
        typeVersion = 2
        position = @(-160, 280)
    },
    @{
        parameters = @{
            model = 'gpt-4'
            messages = @{
                messageValues = @(
                    @{ content = $systemPrompt; roleType = 'system' },
                    @{ content = $userPrompt; roleType = 'user' }
                )
            }
            options = @{ temperature = 0.3 }
        }
        id = 'openai-llm-es'
        name = 'OpenAI Chat'
        type = 'n8n-nodes-base.openAi'
        typeVersion = 1
        position = @(120, 280)
    },
    @{
        parameters = @{
            respondWith = 'allIncomingItems'
            options = @{ responseCode = 200 }
        }
        id = 'respond-webhook-es'
        name = 'Respond to Webhook'
        type = 'n8n-nodes-base.respondToWebhook'
        typeVersion = 1.4
        position = @(400, 280)
    }
)

$connections = @{
    'Webhook' = @{ main = @(@(@{ node = 'OpenAI Chat'; type = 'main'; index = 0 })) }
    'OpenAI Chat' = @{ main = @(@(@{ node = 'Respond to Webhook'; type = 'main'; index = 0 })) }
}

$createBody = @{
    name = 'Strategy Generation DEV ES'
    nodes = $nodes
    connections = $connections
    settings = @{ executionOrder = 'v1' }
} | ConvertTo-Json -Depth 100

$created = Invoke-RestMethod -Uri "$n8n/api/v1/workflows" -Method Post -Headers @{ 'X-N8N-API-KEY' = $k; 'Content-Type' = 'application/json' } -Body $createBody
$newId = $created.id

# Ensure webhookId exists (some instances leave it null on create)
$wf = Invoke-RestMethod -Uri "$n8n/api/v1/workflows/$newId" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Get
$wh = $wf.nodes | Where-Object { $_.type -eq 'n8n-nodes-base.webhook' } | Select-Object -First 1
if (-not ($wh.PSObject.Properties.Name -contains 'webhookId') -or [string]::IsNullOrWhiteSpace($wh.webhookId)) {
    $newWebhookId = [guid]::NewGuid().ToString()
    if ($wh.PSObject.Properties.Name -contains 'webhookId') {
        $wh.webhookId = $newWebhookId
    } else {
        $wh | Add-Member -NotePropertyName webhookId -NotePropertyValue $newWebhookId
    }
    $fixBody = @{
        name = $wf.name
        nodes = $wf.nodes
        connections = $wf.connections
        settings = $wf.settings
    } | ConvertTo-Json -Depth 100
    Invoke-RestMethod -Uri "$n8n/api/v1/workflows/$newId" -Method Put -Headers @{ 'X-N8N-API-KEY' = $k; 'Content-Type' = 'application/json' } -Body $fixBody | Out-Null
}

# Deactivate old strategy workflows to avoid route collision
$all = Invoke-RestMethod -Uri "$n8n/api/v1/workflows?limit=250" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Get
$strategyWf = $all.data | Where-Object { $_.name -like 'Strategy Generation*' -and $_.id -ne $newId -and $_.active -eq $true }
foreach ($old in $strategyWf) {
    try { Invoke-RestMethod -Uri "$n8n/api/v1/workflows/$($old.id)/deactivate" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Post | Out-Null } catch {}
}

# Activate new workflow
Invoke-RestMethod -Uri "$n8n/api/v1/workflows/$newId/activate" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Post | Out-Null

# Verify workflow config and prompt language
$verify = Invoke-RestMethod -Uri "$n8n/api/v1/workflows/$newId" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Get
$openai = $verify.nodes | Where-Object { $_.type -eq 'n8n-nodes-base.openAi' } | Select-Object -First 1
$webhook = $verify.nodes | Where-Object { $_.type -eq 'n8n-nodes-base.webhook' } | Select-Object -First 1

"NEW_WORKFLOW_ID=$newId"
"NEW_WORKFLOW_NAME=$($verify.name)"
"NEW_ACTIVE=$($verify.active)"
"NEW_WEBHOOK_PATH=$($webhook.parameters.path)"
"NEW_WEBHOOK_ID=$($webhook.webhookId)"
"OPENAI_NODE_PRESENT=$([bool]$openai)"
"PROMPT_HAS_SPANISH_FLAG=$($openai.parameters.messages.messageValues[0].content -match 'RESPONDE SIEMPRE EN ESPANOL')"

# Runtime test
$url = 'https://workflows-dev.sqasa.co/webhook/dev/v1/strategies/generate'
$payload = '{"inputText":"Necesito una estrategia de pruebas para una app web con autenticacion y carga de archivos.","systemType":"web","stack":["react","spring-boot"],"nfrs":["performance","security"],"constraints":["no-external-apis"]}'
try {
    $resp = Invoke-WebRequest -Uri $url -Method Post -ContentType 'application/json' -Body $payload -UseBasicParsing -TimeoutSec 90
    "WEBHOOK_STATUS=$($resp.StatusCode)"
} catch {
    if ($_.Exception.Response) {
        "WEBHOOK_STATUS=$([int]$_.Exception.Response.StatusCode)"
    } else {
        "WEBHOOK_ERR=$($_.Exception.Message)"
    }
}

# Last execution check
try {
    $ex = Invoke-RestMethod -Uri "$n8n/api/v1/executions?limit=5" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Get
    $last = $ex.data | Select-Object -First 1
    "LAST_EXEC_WORKFLOW_ID=$($last.workflowId)"
    "LAST_EXEC_STATUS=$($last.status)"
} catch {}
