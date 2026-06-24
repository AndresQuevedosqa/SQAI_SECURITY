$ErrorActionPreference = 'Stop'

$n8n = 'https://workflows-dev.sqasa.co'
$k = 'eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiJiZjAyNzY2NC1lMjY4LTRjNjAtOGFmZi00MWUzOGZmYTRlNGUiLCJpc3MiOiJuOG4iLCJhdWQiOiJwdWJsaWMtYXBpIiwiaWF0IjoxNzc0NjIzOTE2fQ.wL4Mp-odolNz3WZdGyVjSKuCb_k-vSb-CkISxh_wEBQ'
$id = 'fpwpgWUqowLrOaAG'

$w = Invoke-RestMethod -Uri "$n8n/api/v1/workflows/$id" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Get

$systemPrompt = @"
Eres un arquitecto experto en estrategias de pruebas de software.
Debes responder SIEMPRE en espanol y SIEMPRE en JSON valido, sin markdown ni texto adicional.

Genera una estrategia de pruebas completa con esta estructura:
{
  "scope": "alcance general de pruebas",
  "scope_details": ["detalle1", "detalle2"],
  "risks": [{"risk":"...","impact":"alto|medio|bajo","mitigation":"..."}],
  "test_types": [{"type":"unit|integration|e2e|performance|security|load","description":"...","tools":["..."],"estimated_coverage":"..."}],
  "coverage_estimate": "75-95%",
  "automation_strategy": "...",
  "rationale_coverage": "...",
  "timeline_estimate_days": "...",
  "resource_requirements": {"qa_engineers": 2, "automation_engineers": 1, "tools": "..."}
}

Contexto de entrada:
- Tipo de sistema: {{$json.systemType}}
- Stack tecnologico: {{$json.stack}}
- NFRs: {{$json.nfrs}}
- Restricciones: {{$json.constraints}}
- Texto base: {{$json.inputText}}
"@

$userPrompt = @"
Genera la estrategia de pruebas en ESPANOL con base en:
- Input Text: {{$json.inputText}}
- System Type: {{$json.systemType}}
- Tech Stack: {{$json.stack}}
- NFRs: {{$json.nfrs}}
- Constraints: {{$json.constraints}}

Responde solo JSON valido en espanol.
"@

$nodes = @(
    @{
        parameters = @{
            httpMethod = 'POST'
            path = 'dev/v1/strategies/generate'
            authentication = 'none'
            responseMode = 'responseNode'
            options = @{}
        }
        type = 'n8n-nodes-base.webhook'
        typeVersion = 2
        position = @(-200, 260)
        id = '3f3da257-a1e2-4e59-90f8-4fcf824bf2f0'
        name = 'Webhook'
        webhookId = 'e5fffc7b-da38-4393-8547-f156ab844bed'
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
            options = @{ temperature = 0.2 }
        }
        type = 'n8n-nodes-base.openAi'
        typeVersion = 1
        position = @(40, 260)
        id = 'a1aa2f9e-2d7b-4bb1-a0cc-9d00fbd45f01'
        name = 'OpenAI Chat'
    },
    @{
        parameters = @{
            respondWith = 'allIncomingItems'
            options = @{ responseCode = 200 }
        }
        type = 'n8n-nodes-base.respondToWebhook'
        typeVersion = 1.4
        position = @(300, 260)
        id = '20fcc9c6-f870-4712-9f6d-32a392d6a5ef'
        name = 'Respond to Webhook'
    }
)

$connections = @{
    'Webhook' = @{ main = @(@(@{ node = 'OpenAI Chat'; type = 'main'; index = 0 })) }
    'OpenAI Chat' = @{ main = @(@(@{ node = 'Respond to Webhook'; type = 'main'; index = 0 })) }
}

$body = @{
    name = $w.name
    nodes = $nodes
    connections = $connections
    settings = @{ executionOrder = 'v1' }
} | ConvertTo-Json -Depth 100

Invoke-RestMethod -Uri "$n8n/api/v1/workflows/$id" -Headers @{ 'X-N8N-API-KEY' = $k; 'Content-Type' = 'application/json' } -Method Put -Body $body | Out-Null
Invoke-RestMethod -Uri "$n8n/api/v1/workflows/$id/deactivate" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Post | Out-Null
Invoke-RestMethod -Uri "$n8n/api/v1/workflows/$id/activate" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Post | Out-Null

$verify = Invoke-RestMethod -Uri "$n8n/api/v1/workflows/$id" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Get
$openai = $verify.nodes | Where-Object { $_.type -eq 'n8n-nodes-base.openAi' } | Select-Object -First 1
$webhook = $verify.nodes | Where-Object { $_.type -eq 'n8n-nodes-base.webhook' } | Select-Object -First 1

"UPDATED_WORKFLOW=$id"
"ACTIVE=$($verify.active)"
"WEBHOOK_PATH=$($webhook.parameters.path)"
"WEBHOOK_ID=$($webhook.webhookId)"
"PROMPT_HEAD_SYSTEM=" + $openai.parameters.messages.messageValues[0].content.Substring(0,80)
"PROMPT_HEAD_USER=" + $openai.parameters.messages.messageValues[1].content.Substring(0,80)
