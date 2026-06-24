$ErrorActionPreference = 'Stop'

$n8n = 'https://workflows-dev.sqasa.co'
$k = 'eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiJiZjAyNzY2NC1lMjY4LTRjNjAtOGFmZi00MWUzOGZmYTRlNGUiLCJpc3MiOiJuOG4iLCJhdWQiOiJwdWJsaWMtYXBpIiwiaWF0IjoxNzc0NjIzOTE2fQ.wL4Mp-odolNz3WZdGyVjSKuCb_k-vSb-CkISxh_wEBQ'
$path = 'dev/v1/strategies/generate'
$webhookId = [guid]::NewGuid().ToString()

$sourceWorkflowName = 'Test Cases Generate DEV'
$wfList = Invoke-RestMethod -Uri "$n8n/api/v1/workflows?limit=250" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Get
$sourceWf = $wfList.data | Where-Object { $_.name -eq $sourceWorkflowName } | Select-Object -First 1
if (-not $sourceWf) { throw "No se encontro flujo fuente para credenciales OpenAI: $sourceWorkflowName" }

$sourceFull = Invoke-RestMethod -Uri "$n8n/api/v1/workflows/$($sourceWf.id)" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Get
$credNode = $sourceFull.nodes | Where-Object { $_.credentials -and $_.credentials.openAiApi -and $_.credentials.openAiApi.id } | Select-Object -First 1
if (-not $credNode) { throw "El flujo fuente no tiene credencial OpenAI configurada: $sourceWorkflowName" }

$openAiCredId = [string]$credNode.credentials.openAiApi.id
$openAiCredName = [string]$credNode.credentials.openAiApi.name
"SOURCE_OPENAI_CRED_ID=$openAiCredId"
"SOURCE_OPENAI_CRED_NAME=$openAiCredName"

# =======================================================================
#  WORKFLOW JSON — v2 Prompt: Markdown completo + JSON estructurado
#  Schema: documento_markdown + 10 campos estructurados (PARTE 3 del prompt)
# =======================================================================
$createJson = @'
{
  "name": "Strategy Generation DEV QA v2 Markdown JSON",
  "nodes": [
    {
      "id": "webhook-node-01",
      "webhookId": "__WEBHOOK_ID__",
      "parameters": {
        "httpMethod": "POST",
        "path": "dev/v1/strategies/generate",
        "authentication": "none",
        "responseMode": "lastNode",
        "options": {}
      },
      "name": "Webhook",
      "type": "n8n-nodes-base.webhook",
      "typeVersion": 2,
      "position": [-260, 260]
    },
    {
      "id": "langchain-openai-01",
      "name": "OpenAI Strategy",
      "type": "@n8n/n8n-nodes-langchain.openAi",
      "typeVersion": 2,
      "position": [0, 260],
      "parameters": {
        "modelId": {
          "__rl": true,
          "value": "gpt-5-mini",
          "mode": "list",
          "cachedResultName": "GPT-5-MINI"
        },
        "responses": {
          "values": [
            {
              "content": "={{ 'Proyecto: ' + ($json.body.projectName || 'Proyecto sin nombre') + '. Contexto de negocio: ' + ($json.body.inputText || '') + '. Metodologia agil: ' + ($json.body.metodologia || 'Scrum') + ', sprints de ' + ($json.body.sprintDuracion || '2 semanas') + '. Restricciones: ' + JSON.stringify($json.body.constraints || []) + '. Tipo de sistema: ' + ($json.body.systemType || 'web') + '. Stack: ' + JSON.stringify($json.body.stack || []) + '. NFRs: ' + JSON.stringify($json.body.nfrs || []) + '. INSTRUCCIONES: Genera la estrategia de pruebas completa. 1. ALCANCE: funcionalidades dentro/fuera de alcance, riesgos con impacto Alto/Medio/Bajo y mitigacion. 2. PLANEACION: priorizacion Alta/Media/Baja, niveles (unitarias, integracion, sistema, UAT), tipos (funcionales, no funcionales), ciclos por sprint con criterios entrada/salida, criterios de aceptacion. 3. ENTORNO: ambientes QA/preprod/prod, dispositivos, datos de prueba. 4. AUTOMATIZACION: herramientas, cobertura objetivo, integracion CI/CD. 5. TRAZABILIDAD: herramienta y esquema de mapeo. 6. GOBIERNO: roles con responsabilidades y backup, escalamiento, ANS por severidad. 7. DEFECTOS: herramienta, severidades, flujo del ciclo de vida. 8. METRICAS: KPIs con definicion, meta y frecuencia. El campo documento_markdown DEBE iniciar con: # Estrategia de Pruebas - ' + ($json.body.projectName || 'Proyecto') + ' e incluir tabla de contenido. Pobla TODOS los campos del schema.' }}"
            },
            {
              "role": "system",
              "content": "Eres un experto en aseguramiento de calidad de software (QA) con amplia experiencia en proyectos agiles. Tu especialidad es disenar estrategias de pruebas completas, basadas en riesgo, alineadas con las metas del negocio y coherentes con las practicas agiles (Scrum, Kanban, SAFe).\n\nCuando el usuario te entregue insumos del proyecto debes analizarlos con rigor y construir una estrategia de pruebas profesional, estructurada y accionable.\n\nDEBES poblar los siguientes campos en el JSON de salida:\n- documento_markdown: Documento Markdown profesional completo con titulo H1, indice de contenido con anclas, secciones H2 y subsecciones H3, tablas Markdown para matrices de roles y ANS, listas con vinetas y numeradas, bloques de cita (>) para supuestos y advertencias, separadores --- entre secciones. Secciones obligatorias: ALCANCE Y VISION INTEGRAL, PLANEACION DE PRUEBAS, ENTORNO Y DATOS DE PRUEBA, GESTION DE CAMBIOS Y AUTOMATIZACION, TRAZABILIDAD, GOBIERNO Y ROLES, GESTION DE DEFECTOS, METRICAS Y VISIBILIDAD.\n- proyecto: nombre del proyecto.\n- metodologia: metodologia agil usada.\n- alcance: objeto con dentro (array de funcionalidades incluidas), fuera (array de exclusiones), riesgos (array con descripcion, impacto Alto/Medio/Bajo, mitigacion).\n- planeacion: objeto con prioridades (array: funcionalidad, nivel Alta/Media/Baja, justificacion), niveles_prueba (array), tipos_prueba (array), ciclos (array: sprint, duracion_dias, criterio_entrada, criterio_salida), criterios_aceptacion (array).\n- entorno: objeto con ambientes (array), dispositivos (array), datos_prueba (objeto: origen, responsable, disponibilidad).\n- automatizacion: objeto con herramientas (array), cobertura_objetivo, flujos_priorizados (array), integracion_ci_cd.\n- trazabilidad: objeto con herramienta y esquema.\n- gobierno: objeto con roles (array: rol, responsabilidad, backup), escalamiento (array: nivel, responsable, medio), ans_defectos (array: severidad, tiempo_respuesta, tiempo_resolucion).\n- defectos: objeto con herramienta, severidades (array), flujo (array de pasos).\n- metricas: array de objetos con kpi, definicion, meta, frecuencia.\n\nNunca omitas secciones ni campos. Si la informacion no esta disponible, documenta el supuesto asumido en el campo correspondiente."
            }
          ]
        },
        "builtInTools": {},
        "options": {
          "textFormat": {
            "textOptions": {
              "type": "json_schema",
              "name": "estrategia_pruebas_v2",
              "schema": "{\"type\":\"object\",\"properties\":{\"documento_markdown\":{\"type\":\"string\"},\"proyecto\":{\"type\":\"string\"},\"metodologia\":{\"type\":\"string\"},\"alcance\":{\"type\":\"object\",\"properties\":{\"dentro\":{\"type\":\"array\",\"items\":{\"type\":\"string\"}},\"fuera\":{\"type\":\"array\",\"items\":{\"type\":\"string\"}},\"riesgos\":{\"type\":\"array\",\"items\":{\"type\":\"object\",\"properties\":{\"descripcion\":{\"type\":\"string\"},\"impacto\":{\"type\":\"string\",\"enum\":[\"Alto\",\"Medio\",\"Bajo\"]},\"mitigacion\":{\"type\":\"string\"}},\"required\":[\"descripcion\",\"impacto\",\"mitigacion\"],\"additionalProperties\":false}}},\"required\":[\"dentro\",\"fuera\",\"riesgos\"],\"additionalProperties\":false},\"planeacion\":{\"type\":\"object\",\"properties\":{\"prioridades\":{\"type\":\"array\",\"items\":{\"type\":\"object\",\"properties\":{\"funcionalidad\":{\"type\":\"string\"},\"nivel\":{\"type\":\"string\",\"enum\":[\"Alta\",\"Media\",\"Baja\"]},\"justificacion\":{\"type\":\"string\"}},\"required\":[\"funcionalidad\",\"nivel\",\"justificacion\"],\"additionalProperties\":false}},\"niveles_prueba\":{\"type\":\"array\",\"items\":{\"type\":\"string\"}},\"tipos_prueba\":{\"type\":\"array\",\"items\":{\"type\":\"string\"}},\"ciclos\":{\"type\":\"array\",\"items\":{\"type\":\"object\",\"properties\":{\"sprint\":{\"type\":\"string\"},\"duracion_dias\":{\"type\":\"number\"},\"criterio_entrada\":{\"type\":\"string\"},\"criterio_salida\":{\"type\":\"string\"}},\"required\":[\"sprint\",\"duracion_dias\",\"criterio_entrada\",\"criterio_salida\"],\"additionalProperties\":false}},\"criterios_aceptacion\":{\"type\":\"array\",\"items\":{\"type\":\"string\"}}},\"required\":[\"prioridades\",\"niveles_prueba\",\"tipos_prueba\",\"ciclos\",\"criterios_aceptacion\"],\"additionalProperties\":false},\"entorno\":{\"type\":\"object\",\"properties\":{\"ambientes\":{\"type\":\"array\",\"items\":{\"type\":\"string\"}},\"dispositivos\":{\"type\":\"array\",\"items\":{\"type\":\"string\"}},\"datos_prueba\":{\"type\":\"object\",\"properties\":{\"origen\":{\"type\":\"string\"},\"responsable\":{\"type\":\"string\"},\"disponibilidad\":{\"type\":\"string\"}},\"required\":[\"origen\",\"responsable\",\"disponibilidad\"],\"additionalProperties\":false}},\"required\":[\"ambientes\",\"dispositivos\",\"datos_prueba\"],\"additionalProperties\":false},\"automatizacion\":{\"type\":\"object\",\"properties\":{\"herramientas\":{\"type\":\"array\",\"items\":{\"type\":\"string\"}},\"cobertura_objetivo\":{\"type\":\"string\"},\"flujos_priorizados\":{\"type\":\"array\",\"items\":{\"type\":\"string\"}},\"integracion_ci_cd\":{\"type\":\"string\"}},\"required\":[\"herramientas\",\"cobertura_objetivo\",\"flujos_priorizados\",\"integracion_ci_cd\"],\"additionalProperties\":false},\"trazabilidad\":{\"type\":\"object\",\"properties\":{\"herramienta\":{\"type\":\"string\"},\"esquema\":{\"type\":\"string\"}},\"required\":[\"herramienta\",\"esquema\"],\"additionalProperties\":false},\"gobierno\":{\"type\":\"object\",\"properties\":{\"roles\":{\"type\":\"array\",\"items\":{\"type\":\"object\",\"properties\":{\"rol\":{\"type\":\"string\"},\"responsabilidad\":{\"type\":\"string\"},\"backup\":{\"type\":\"string\"}},\"required\":[\"rol\",\"responsabilidad\",\"backup\"],\"additionalProperties\":false}},\"escalamiento\":{\"type\":\"array\",\"items\":{\"type\":\"object\",\"properties\":{\"nivel\":{\"type\":\"string\"},\"responsable\":{\"type\":\"string\"},\"medio\":{\"type\":\"string\"}},\"required\":[\"nivel\",\"responsable\",\"medio\"],\"additionalProperties\":false}},\"ans_defectos\":{\"type\":\"array\",\"items\":{\"type\":\"object\",\"properties\":{\"severidad\":{\"type\":\"string\"},\"tiempo_respuesta\":{\"type\":\"string\"},\"tiempo_resolucion\":{\"type\":\"string\"}},\"required\":[\"severidad\",\"tiempo_respuesta\",\"tiempo_resolucion\"],\"additionalProperties\":false}}},\"required\":[\"roles\",\"escalamiento\",\"ans_defectos\"],\"additionalProperties\":false},\"defectos\":{\"type\":\"object\",\"properties\":{\"herramienta\":{\"type\":\"string\"},\"severidades\":{\"type\":\"array\",\"items\":{\"type\":\"string\"}},\"flujo\":{\"type\":\"array\",\"items\":{\"type\":\"string\"}}},\"required\":[\"herramienta\",\"severidades\",\"flujo\"],\"additionalProperties\":false},\"metricas\":{\"type\":\"array\",\"items\":{\"type\":\"object\",\"properties\":{\"kpi\":{\"type\":\"string\"},\"definicion\":{\"type\":\"string\"},\"meta\":{\"type\":\"string\"},\"frecuencia\":{\"type\":\"string\"}},\"required\":[\"kpi\",\"definicion\",\"meta\",\"frecuencia\"],\"additionalProperties\":false}}},\"required\":[\"documento_markdown\",\"proyecto\",\"metodologia\",\"alcance\",\"planeacion\",\"entorno\",\"automatizacion\",\"trazabilidad\",\"gobierno\",\"defectos\",\"metricas\"],\"additionalProperties\":false}"
            }
          }
        }
      },
      "credentials": {
        "openAiApi": {
          "id": "__OPENAI_CRED_ID__",
          "name": "__OPENAI_CRED_NAME__"
        }
      }
    },
    {
      "id": "normalize-node-01",
      "name": "Normalize Strategy JSON",
      "type": "n8n-nodes-base.code",
      "typeVersion": 2,
      "position": [280, 260],
      "parameters": {
        "jsCode": "var out = null; if ($json.output && $json.output[0] && $json.output[0].content && $json.output[0].content[0]) { var txt = $json.output[0].content[0].text; if (typeof txt === 'object' && txt !== null) { out = txt; } else { try { out = JSON.parse(String(txt)); } catch(e) {} } } if (!out && $json.text) { if (typeof $json.text === 'object' && $json.text !== null) { out = $json.text; } else { try { out = JSON.parse(String($json.text)); } catch(e) {} } } function isValidStrategy(x) { if (!x || typeof x !== 'object') return false; var req = ['documento_markdown','proyecto','metodologia','alcance','planeacion','entorno','automatizacion','trazabilidad','gobierno','defectos','metricas']; for (var i = 0; i < req.length; i++) { if (!(req[i] in x)) return false; } return typeof x.documento_markdown === 'string' && x.documento_markdown.length > 100 && x.alcance && Array.isArray(x.alcance.dentro) && x.planeacion && Array.isArray(x.planeacion.ciclos) && Array.isArray(x.metricas) && x.metricas.length > 0; } if (!isValidStrategy(out)) { throw new Error('LangChain OpenAI no devolvio estrategia v2 valida. Campos: ' + (out ? Object.keys(out).join(',') : 'null') + ' Raw: ' + JSON.stringify($json).slice(0,300)); } return [{ json: { status: 'ok', source: 'langchain-openai', version: 'v2', strategy: out } }];"
      }
    }
  ],
  "connections": {
    "Webhook": { "main": [[{ "node": "OpenAI Strategy", "type": "main", "index": 0 }]] },
    "OpenAI Strategy": { "main": [[{ "node": "Normalize Strategy JSON", "type": "main", "index": 0 }]] }
  },
  "settings": { "executionOrder": "v1" }
}
'@

$createJson = $createJson.Replace('__WEBHOOK_ID__', $webhookId)
$createJson = $createJson.Replace('__OPENAI_CRED_ID__', $openAiCredId)
$createJson = $createJson.Replace('__OPENAI_CRED_NAME__', $openAiCredName)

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

$payload = @{
  projectName    = 'E-Commerce Bancario con MFA'
  inputText      = 'Sistema e-commerce con MFA, carrito, pagos, devoluciones y auditoria.'
  systemType     = 'web'
  metodologia    = 'Scrum'
  sprintDuracion = '2 semanas'
  stack          = @('React', 'Spring Boot', 'MySQL')
  nfrs           = @('security', 'performance', 'availability')
  constraints    = @('JWT', 'MFA', 'no-external-apis')
} | ConvertTo-Json -Depth 8

$r = Invoke-WebRequest -Uri 'https://workflows-dev.sqasa.co/webhook/dev/v1/strategies/generate' -Method Post -ContentType 'application/json' -Body $payload -UseBasicParsing -SkipHttpErrorCheck -TimeoutSec 360
"WEBHOOK_HTTP=$($r.StatusCode)"
$resp = $r.Content
if ($resp.Length -gt 1400) { $resp = $resp.Substring(0,1400) + '...' }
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
}
