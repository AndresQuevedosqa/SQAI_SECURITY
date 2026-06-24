$ErrorActionPreference = 'Stop'

# Historical maintenance script for the active FEAT-03 strategy workflow.
# For diagnosis and health validation, use BACKEND/healthcheck_strategy_workflow.ps1.
$n8n = 'https://workflows-dev.sqasa.co'
$k = 'eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiJiZjAyNzY2NC1lMjY4LTRjNjAtOGFmZi00MWUzOGZmYTRlNGUiLCJpc3MiOiJuOG4iLCJhdWQiOiJwdWJsaWMtYXBpIiwiaWF0IjoxNzc0NjIzOTE2fQ.wL4Mp-odolNz3WZdGyVjSKuCb_k-vSb-CkISxh_wEBQ'
$id = 'Q8hXYEoDwWyJSpge'

$w = Invoke-RestMethod -Uri "$n8n/api/v1/workflows/$id" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Get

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
        webhookId = '64d0f2e9-74d8-4dbc-b8af-7ab49843bcea'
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
$webhook = $verify.nodes | Where-Object { $_.type -eq 'n8n-nodes-base.webhook' } | Select-Object -First 1

"UPDATED_WORKFLOW=$id"
"ACTIVE=$($verify.active)"
"WEBHOOK_PATH=$($webhook.parameters.path)"
"RESPONSE_MODE=$($webhook.parameters.responseMode)"
