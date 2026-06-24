$ErrorActionPreference = 'Stop'

# Historical maintenance script for the active FEAT-03 strategy workflow.
# For diagnosis and health validation, use BACKEND/healthcheck_strategy_workflow.ps1.
$n8n = 'https://workflows-dev.sqasa.co'
$k = 'eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiJiZjAyNzY2NC1lMjY4LTRjNjAtOGFmZi00MWUzOGZmYTRlNGUiLCJpc3MiOiJuOG4iLCJhdWQiOiJwdWJsaWMtYXBpIiwiaWF0IjoxNzc0NjIzOTE2fQ.wL4Mp-odolNz3WZdGyVjSKuCb_k-vSb-CkISxh_wEBQ'
$id = 'Q8hXYEoDwWyJSpge'

$w = Invoke-RestMethod -Uri "$n8n/api/v1/workflows/$id" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Get
$webhook = $w.nodes | Where-Object { $_.type -eq 'n8n-nodes-base.webhook' } | Select-Object -First 1
$openai = $w.nodes | Where-Object { $_.type -eq 'n8n-nodes-base.openAi' } | Select-Object -First 1
if (-not $webhook) { throw 'Webhook node not found' }
if (-not $openai) { throw 'OpenAI node not found' }

$webhook.parameters | Add-Member -NotePropertyName responseMode -NotePropertyValue 'responseNode' -Force

$systemPrompt = @'
Eres un experto en aseguramiento de calidad de software (QA) con amplia experiencia en proyectos agiles. Tu especialidad es disenar estrategias de pruebas completas, basadas en riesgo, alineadas con las metas del negocio y coherentes con Scrum, Kanban y SAFe.

Tu respuesta SIEMPRE debe incluir DOS bloques, en este orden:
1) DOCUMENTO MARKDOWN ESTRUCTURADO
2) REPRESENTACION JSON ESTRUCTURADA

Reglas:
- Markdown con H1/H2/H3, tablas, listas, indice y separadores ---.
- Despues, bloque ```json ... ``` valido y parseable.
- Claves JSON en snake_case y en espanol.
- Nunca omitas secciones; si falta info, declara supuestos y recomendaciones.
'@

$userPrompt = @'
Proyecto: {{$json.nombre_proyecto || $json.project_name || "Proyecto SQAi"}}
Contexto de negocio: {{$json.contexto || $json.context || $json.inputText || "No especificado"}}
Metodologia agil: {{$json.metodologia || $json.methodology || "Scrum"}} — Sprints de {{$json.sprint_duracion || $json.sprint_duration || "2 semanas"}}
Restricciones conocidas: {{$json.restricciones || $json.constraints || "Sin restricciones explicitas"}}

Insumos del proyecto:
---
{{$json.insumos || $json.inputText || "No se recibieron insumos estructurados"}}
---

Genera la estrategia completa incluyendo obligatoriamente:
1. ALCANCE Y VISION INTEGRAL
2. PLANEACION DE PRUEBAS
3. ENTORNO Y DATOS DE PRUEBA
4. GESTION DE CAMBIOS Y AUTOMATIZACION
5. TRAZABILIDAD
6. GOBIERNO Y ROLES
7. GESTION DE DEFECTOS
8. METRICAS Y VISIBILIDAD

Salida obligatoria y en este orden:
1) Documento Markdown profesional
2) Bloque ```json``` valido con schema equivalente
'@

$openai.parameters.messages.messageValues[0].content = $systemPrompt
$openai.parameters.messages.messageValues[1].content = $userPrompt

$body = @{
  name = $w.name
  nodes = $w.nodes
  connections = $w.connections
  settings = $w.settings
} | ConvertTo-Json -Depth 100

Invoke-RestMethod -Uri "$n8n/api/v1/workflows/$id" -Headers @{ 'X-N8N-API-KEY' = $k; 'Content-Type' = 'application/json' } -Method Put -Body $body | Out-Null
Invoke-RestMethod -Uri "$n8n/api/v1/workflows/$id/deactivate" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Post | Out-Null
Invoke-RestMethod -Uri "$n8n/api/v1/workflows/$id/activate" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Post | Out-Null

$check = Invoke-RestMethod -Uri "$n8n/api/v1/workflows/$id" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Get
$chkWebhook = $check.nodes | Where-Object { $_.type -eq 'n8n-nodes-base.webhook' } | Select-Object -First 1
$chkOpenai = $check.nodes | Where-Object { $_.type -eq 'n8n-nodes-base.openAi' } | Select-Object -First 1

"UPDATED_WORKFLOW=$id"
"ACTIVE=$($check.active)"
"RESPONSE_MODE=$($chkWebhook.parameters.responseMode)"
"PROMPT_HEAD_SYSTEM=" + $chkOpenai.parameters.messages.messageValues[0].content.Substring(0, 80)
"PROMPT_HEAD_USER=" + $chkOpenai.parameters.messages.messageValues[1].content.Substring(0, 80)
