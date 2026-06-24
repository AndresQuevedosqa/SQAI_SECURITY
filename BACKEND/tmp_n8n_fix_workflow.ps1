$ErrorActionPreference = 'Stop'

$n8n = 'https://workflows-dev.sqasa.co'
$k = 'eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiJiZjAyNzY2NC1lMjY4LTRjNjAtOGFmZi00MWUzOGZmYTRlNGUiLCJpc3MiOiJuOG4iLCJhdWQiOiJwdWJsaWMtYXBpIiwiaWF0IjoxNzc0NjIzOTE2fQ.wL4Mp-odolNz3WZdGyVjSKuCb_k-vSb-CkISxh_wEBQ'
$id = 'xKAIs9SsujRI6wbi'

$workflow = Invoke-RestMethod -Uri "$n8n/api/v1/workflows/$id" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Get

$systemPrompt = @"
=== SYSTEM PROMPT ===
You are an expert QA strategy architect with 15+ years of experience in test automation and quality assurance.

Your task is to generate a comprehensive testing strategy JSON response.

CRITICAL REQUIREMENTS:
1. RESPOND ONLY WITH VALID JSON - NO MARKDOWN, NO EXPLANATIONS
2. Use JSON with fields: scope, scope_details, risks, test_types, coverage_estimate, automation_strategy, rationale_coverage, timeline_estimate_days, resource_requirements.

CONTEXT:
- System Type: {{$json.systemType}}
- Tech Stack: {{$json.stack}}
- NFRs: {{$json.nfrs}}
- Constraints: {{$json.constraints}}
- Input Text: {{$json.inputText}}
"@

$userPrompt = @"
Please generate a comprehensive testing strategy based on these requirements:
Input Text: {{$json.inputText}}
System Type: {{$json.systemType}}
Tech Stack: {{$json.stack}}
Non-Functional Requirements: {{$json.nfrs}}
Constraints: {{$json.constraints}}

Remember: RESPOND ONLY WITH JSON, NO EXPLANATION.
"@

$nodes = @(
    @{
        parameters = @{
            httpMethod   = 'POST'
            path         = 'dev/v1/strategies/generate'
            authentication = 'none'
            responseMode = 'responseNode'
            options      = @{}
        }
        id          = '8d6cc2dc-0f6f-4fc7-a423-a6a8f3e6fb01'
        name        = 'Webhook'
        type        = 'n8n-nodes-base.webhook'
        typeVersion = 2
        position    = @(250, 300)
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
        id          = '5a26f8d4-8d87-4dd4-b5d4-8cb11a6ea902'
        name        = 'OpenAI Chat'
        type        = 'n8n-nodes-base.openAi'
        typeVersion = 1
        position    = @(520, 300)
    },
    @{
        parameters = @{
            respondWith = 'allIncomingItems'
            options = @{ responseCode = 200 }
        }
        id          = '7c79bc7f-b772-45af-9726-e7421d66f72c'
        name        = 'Respond to Webhook'
        type        = 'n8n-nodes-base.respondToWebhook'
        typeVersion = 1.4
        position    = @(820, 300)
    }
)

$connections = @{
    'Webhook' = @{ main = @(@(@{ node = 'OpenAI Chat'; type = 'main'; index = 0 })) }
    'OpenAI Chat' = @{ main = @(@(@{ node = 'Respond to Webhook'; type = 'main'; index = 0 })) }
}

$bodyObj = @{
    name = $workflow.name
    nodes = $nodes
    connections = $connections
    settings = @{ executionOrder = 'v1' }
}

$body = $bodyObj | ConvertTo-Json -Depth 100

$updated = Invoke-RestMethod -Uri "$n8n/api/v1/workflows/$id" -Headers @{ 'X-N8N-API-KEY' = $k; 'Content-Type' = 'application/json' } -Method Put -Body $body
Write-Host "UPDATED_ID=$($updated.id)"

$activated = Invoke-RestMethod -Uri "$n8n/api/v1/workflows/$id/activate" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Post
Write-Host "ACTIVATED=$($activated.active)"

$verify = Invoke-RestMethod -Uri "$n8n/api/v1/workflows/$id" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Get
Write-Host "VERIFY_ACTIVE=$($verify.active)"

$webhookNode = $verify.nodes | Where-Object { $_.type -eq 'n8n-nodes-base.webhook' }
$webhookNode | ConvertTo-Json -Depth 20 | Write-Host
