$ErrorActionPreference = 'Stop'
$n8n = 'https://workflows-dev.sqasa.co'
$k   = 'eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiJiZjAyNzY2NC1lMjY4LTRjNjAtOGFmZi00MWUzOGZmYTRlNGUiLCJpc3MiOiJuOG4iLCJhdWQiOiJwdWJsaWMtYXBpIiwiaWF0IjoxNzc0NjIzOTE2fQ.wL4Mp-odolNz3WZdGyVjSKuCb_k-vSb-CkISxh_wEBQ'

$all = Invoke-RestMethod -Uri "$n8n/api/v1/workflows?limit=250" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Get

# Buscar en flujos conocidos que funcionen con LangChain openAi
$sources = @('Test Cases Generate  QA', 'Test Cases Generate DEV')

foreach ($name in $sources) {
    $wf = $all.data | Where-Object { $_.name -eq $name } | Select-Object -First 1
    if (-not $wf) { continue }

    $full = Invoke-RestMethod -Uri "$n8n/api/v1/workflows/$($wf.id)" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Get

    $aiNodes = $full.nodes | Where-Object {
        $_.type -eq '@n8n/n8n-nodes-langchain.openAi' -and
        $_.credentials -and $_.credentials.openAiApi
    }

    foreach ($n in $aiNodes) {
        "=== WF=$($wf.name) | NODE=$($n.name) | TYPE=$($n.type) | TV=$($n.typeVersion) ==="
        $n | ConvertTo-Json -Depth 15 -Compress
        ""
    }
}
