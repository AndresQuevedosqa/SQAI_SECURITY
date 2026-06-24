$ErrorActionPreference = 'Stop'
$n8n = 'https://workflows-dev.sqasa.co'
$k   = 'eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiJiZjAyNzY2NC1lMjY4LTRjNjAtOGFmZi00MWUzOGZmYTRlNGUiLCJpc3MiOiJuOG4iLCJhdWQiOiJwdWJsaWMtYXBpIiwiaWF0IjoxNzc0NjIzOTE2fQ.wL4Mp-odolNz3WZdGyVjSKuCb_k-vSb-CkISxh_wEBQ'

$targets = @('Test Cases Generate DEV', 'Test Cases Generate  QA', 'Priorización de Casos de Prueba DEV', 'Priorización de Casos de Prueba QA')

$all = Invoke-RestMethod -Uri "$n8n/api/v1/workflows?limit=250" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Get

foreach ($name in $targets) {
    $wf = $all.data | Where-Object { $_.name -eq $name } | Select-Object -First 1
    if (-not $wf) { continue }

    $ex = Invoke-RestMethod -Uri "$n8n/api/v1/executions?workflowId=$($wf.id)&limit=5&includeData=true" `
            -Headers @{ 'X-N8N-API-KEY' = $k } -Method Get

    foreach ($e in $ex.data) {
        if ($e.status -ne 'success') { continue }
        $rd = $e.data.resultData.runData
        if (-not $rd) { continue }

        $nodeNames = $rd.PSObject.Properties.Name | Where-Object {
            $_ -match 'openAi|OpenAI|Generacion|Analizador|Requisitos|TestFinder|Model|Validador|Alternos'
        }

        foreach ($nn in $nodeNames) {
            try {
                $runs = $rd.$nn
                foreach ($run in $runs) {
                    $items = $run.data.main
                    foreach ($branch in $items) {
                        foreach ($item in $branch) {
                            if (-not $item.json) { continue }
                            $j = $item.json
                            $txt = ''
                            if ($j.text)     { $txt = [string]$j.text }
                            elseif ($j.output)   { $txt = [string]$j.output }
                            elseif ($j.response) { $txt = [string]$j.response }
                            elseif ($j.content)  { $txt = [string]$j.content }
                            else { $txt = ($j | ConvertTo-Json -Depth 8 -Compress) }

                            if ($txt.Trim() -eq '') { continue }
                            if ($txt.Length -gt 600) { $txt = $txt.Substring(0, 600) }
                            $txt = $txt.Replace("`r", ' ').Replace("`n", ' ')
                            Write-Host "=== WF=$($wf.name) | EXEC=$($e.id) | NODE=$nn ==="
                            Write-Host $txt
                            Write-Host ""
                        }
                    }
                }
            } catch {}
        }
        # solo el primer exec exitoso por flujo
        break
    }
}
