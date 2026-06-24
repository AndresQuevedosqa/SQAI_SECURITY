$ErrorActionPreference = 'Stop'

$n8n = 'https://workflows-dev.sqasa.co'
$apiKey = 'eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiJiZjAyNzY2NC1lMjY4LTRjNjAtOGFmZi00MWUzOGZmYTRlNGUiLCJpc3MiOiJuOG4iLCJhdWQiOiJwdWJsaWMtYXBpIiwiaWF0IjoxNzc0NjIzOTE2fQ.wL4Mp-odolNz3WZdGyVjSKuCb_k-vSb-CkISxh_wEBQ'
$targetPath = 'dev/v1/strategies/generate'
$webhookUrl = 'https://workflows-dev.sqasa.co/webhook/dev/v1/strategies/generate'

Write-Host '=== HEALTHCHECK STRATEGY WORKFLOW ===' -ForegroundColor Cyan

# 1) Workflow status
$wfList = Invoke-RestMethod -Uri "$n8n/api/v1/workflows?limit=250" -Headers @{ 'X-N8N-API-KEY' = $apiKey } -Method Get

$matches = @()
foreach ($candidate in $wfList.data) {
    $candidateWebhook = $candidate.nodes | Where-Object {
        $_.type -eq 'n8n-nodes-base.webhook' -and $_.parameters.path -eq $targetPath
    } | Select-Object -First 1

    if ($candidateWebhook) {
        $matches += [PSCustomObject]@{
            workflow = $candidate
            webhook = $candidateWebhook
        }
    }
}

if (-not $matches -or $matches.Count -eq 0) {
    Write-Host "WORKFLOW_MATCH=NONE"
    Write-Host "TARGET_PATH=$targetPath"
    Write-Host '=== HEALTHCHECK DONE ===' -ForegroundColor Yellow
    exit 1
}

$selected = $matches | Sort-Object @{ Expression = { [bool]$_.workflow.active }; Descending = $true }, @{ Expression = { $_.workflow.updatedAt }; Descending = $true } | Select-Object -First 1
$wf = $selected.workflow
$webhookNode = $selected.webhook
$openAiNode = $wf.nodes | Where-Object {
    $_.type -eq 'n8n-nodes-base.openAi' -or $_.type -eq '@n8n/n8n-nodes-langchain.openAi'
} | Select-Object -First 1

Write-Host "WORKFLOW_ID=$($wf.id)"
Write-Host "WORKFLOW_NAME=$($wf.name)"
Write-Host "WORKFLOW_ACTIVE=$($wf.active)"
Write-Host "WEBHOOK_PATH=$($webhookNode.parameters.path)"
Write-Host "WEBHOOK_ID=$($webhookNode.webhookId)"
Write-Host "WORKFLOW_MATCH_COUNT=$($matches.Count)"
Write-Host "OPENAI_NODE_PRESENT=$([bool]$openAiNode)"

$spanishFlag = $false
if ($openAiNode -and $openAiNode.parameters.messages.messageValues.Count -gt 0) {
    $spanishFlag = $openAiNode.parameters.messages.messageValues[0].content -match 'RESPONDE SIEMPRE EN ESPANOL'
}
Write-Host "PROMPT_SPANISH_FLAG=$spanishFlag"

# 2) Runtime webhook test
$payload = @{
    inputText = 'Necesito una estrategia de pruebas para login, carga de archivos y roles de usuario.'
    systemType = 'web'
    stack = @('react', 'spring-boot')
    nfrs = @('performance', 'security')
    constraints = @('no-external-apis')
} | ConvertTo-Json -Depth 10

try {
    $resp = Invoke-WebRequest -Uri $webhookUrl -Method Post -ContentType 'application/json' -Body $payload -UseBasicParsing -TimeoutSec 360
    Write-Host "WEBHOOK_STATUS=$($resp.StatusCode)"
    if ($resp.Content) {
        $preview = $resp.Content
        if ($preview.Length -gt 400) { $preview = $preview.Substring(0, 400) + '...' }
        Write-Host "WEBHOOK_RESPONSE_PREVIEW=$preview"
    }
} catch {
    if ($_.Exception.Response) {
        $status = [int]$_.Exception.Response.StatusCode
        Write-Host "WEBHOOK_STATUS=$status"
    } else {
        Write-Host "WEBHOOK_ERROR=$($_.Exception.Message)"
    }
}

# 3) Last execution
$ex = Invoke-RestMethod -Uri "$n8n/api/v1/executions?limit=5" -Headers @{ 'X-N8N-API-KEY' = $apiKey } -Method Get
$last = $ex.data | Select-Object -First 1
if ($last) {
    Write-Host "LAST_EXEC_ID=$($last.id)"
    Write-Host "LAST_EXEC_WORKFLOW_ID=$($last.workflowId)"
    Write-Host "LAST_EXEC_STATUS=$($last.status)"
    Write-Host "LAST_EXEC_FINISHED=$($last.finished)"
    Write-Host "LAST_EXEC_STARTED_AT=$($last.startedAt)"
}

Write-Host '=== HEALTHCHECK DONE ===' -ForegroundColor Green
