$ErrorActionPreference = 'Stop'
$n8n = 'https://workflows-dev.sqasa.co'
$k   = 'eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiJiZjAyNzY2NC1lMjY4LTRjNjAtOGFmZi00MWUzOGZmYTRlNGUiLCJpc3MiOiJuOG4iLCJhdWQiOiJwdWJsaWMtYXBpIiwiaWF0IjoxNzc0NjIzOTE2fQ.wL4Mp-odolNz3WZdGyVjSKuCb_k-vSb-CkISxh_wEBQ'

$all = Invoke-RestMethod -Uri "$n8n/api/v1/workflows?limit=250" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Get
$wf  = $all.data | Where-Object { $_.name -eq 'Test Cases Generate DEV' } | Select-Object -First 1
"WF_ID=$($wf.id) WF_ACTIVE=$($wf.active)"

$ex = Invoke-RestMethod -Uri "$n8n/api/v1/executions?workflowId=$($wf.id)&limit=3&includeData=true" `
        -Headers @{ 'X-N8N-API-KEY' = $k } -Method Get

foreach ($e in $ex.data) {
    "EXEC=$($e.id) STATUS=$($e.status)"
    if (-not $e.data.resultData.runData) { continue }
    $rd = $e.data.resultData.runData
    "  NODES: $($rd.PSObject.Properties.Name -join ' | ')"
    foreach ($nn in $rd.PSObject.Properties.Name) {
        try {
            $item = $rd.$nn[0].data.main[0][0].json
            $raw = ($item | ConvertTo-Json -Depth 10 -Compress)
            if ($raw.Length -gt 500) { $raw = $raw.Substring(0,500) + '...' }
            "  --- NODE=$nn ---"
            $raw
        } catch {}
    }
    ""
}
