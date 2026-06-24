$ErrorActionPreference = 'Stop'
$n8n = 'https://workflows-dev.sqasa.co'
$k   = 'eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiJiZjAyNzY2NC1lMjY4LTRjNjAtOGFmZi00MWUzOGZmYTRlNGUiLCJpc3MiOiJuOG4iLCJhdWQiOiJwdWJsaWMtYXBpIiwiaWF0IjoxNzc0NjIzOTE2fQ.wL4Mp-odolNz3WZdGyVjSKuCb_k-vSb-CkISxh_wEBQ'

$ex = Invoke-RestMethod -Uri "$n8n/api/v1/executions?limit=30&includeData=true" `
        -Headers @{ 'X-N8N-API-KEY' = $k } -Method Get

foreach ($e in $ex.data) {
    if ($e.status -ne 'success') { continue }
    if (-not $e.data.resultData.runData) { continue }
    $rd = $e.data.resultData.runData
    $aiNodes = $rd.PSObject.Properties.Name | Where-Object {
        $_ -match 'Generacion|Analizador|Requisitos|TestFinder|Alternos|OpenAI|Model'
    }
    if (-not $aiNodes) { continue }

    foreach ($nn in $aiNodes) {
        try {
            $branch = $rd.$nn[0].data.main
            foreach ($b in $branch) {
                foreach ($it in $b) {
                    if (-not $it.json) { continue }
                    $j   = $it.json
                    $raw = ($j | ConvertTo-Json -Depth 12 -Compress)
                    if ($raw.Length -gt 700) { $raw = $raw.Substring(0,700) + '...' }
                    "EXEC=$($e.id)|WF=$($e.workflowId)|NODE=$nn"
                    $raw
                    ""
                }
            }
        } catch {}
    }
}
