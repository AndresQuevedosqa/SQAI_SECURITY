$ErrorActionPreference = 'Stop'

$n8n = 'https://workflows-dev.sqasa.co'
$k = 'eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiJiZjAyNzY2NC1lMjY4LTRjNjAtOGFmZi00MWUzOGZmYTRlNGUiLCJpc3MiOiJuOG4iLCJhdWQiOiJwdWJsaWMtYXBpIiwiaWF0IjoxNzc0NjIzOTE2fQ.wL4Mp-odolNz3WZdGyVjSKuCb_k-vSb-CkISxh_wEBQ'
$id = 'xKAIs9SsujRI6wbi'

$w = Invoke-RestMethod -Uri "$n8n/api/v1/workflows/$id" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Get
$openai = $w.nodes | Where-Object { $_.type -eq 'n8n-nodes-base.openAi' } | Select-Object -First 1
if (-not $openai) { throw 'No OpenAI node found in workflow.' }

$systemPrompt = @"
Eres un arquitecto experto en estrategias de pruebas de software.
Debes responder SIEMPRE en espanol y SIEMPRE en JSON valido, sin markdown.

Genera una estrategia de pruebas completa con esta estructura:
{
  "scope": "...",
  "scope_details": ["..."],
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

Recuerda: responde solo JSON valido y en espanol.
"@

$openai.parameters.messages.messageValues[0].content = $systemPrompt
$openai.parameters.messages.messageValues[1].content = $userPrompt

$body = @{
  name = $w.name
  nodes = $w.nodes
  connections = $w.connections
  settings = $w.settings
} | ConvertTo-Json -Depth 120

Invoke-RestMethod -Uri "$n8n/api/v1/workflows/$id" -Headers @{ 'X-N8N-API-KEY' = $k; 'Content-Type' = 'application/json' } -Method Put -Body $body | Out-Null

$check = Invoke-RestMethod -Uri "$n8n/api/v1/workflows/$id" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Get
$checkOpenAI = $check.nodes | Where-Object { $_.type -eq 'n8n-nodes-base.openAi' } | Select-Object -First 1

"UPDATED_WORKFLOW=$id"
"SYSTEM_PROMPT_HEAD=" + $checkOpenAI.parameters.messages.messageValues[0].content.Substring(0,90)
"USER_PROMPT_HEAD=" + $checkOpenAI.parameters.messages.messageValues[1].content.Substring(0,90)
