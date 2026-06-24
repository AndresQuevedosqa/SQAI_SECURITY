$ErrorActionPreference = 'Stop'

$n8n = 'https://workflows-dev.sqasa.co'
$k = 'eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiJiZjAyNzY2NC1lMjY4LTRjNjAtOGFmZi00MWUzOGZmYTRlNGUiLCJpc3MiOiJuOG4iLCJhdWQiOiJwdWJsaWMtYXBpIiwiaWF0IjoxNzc0NjIzOTE2fQ.wL4Mp-odolNz3WZdGyVjSKuCb_k-vSb-CkISxh_wEBQ'

$w = Invoke-RestMethod -Uri "$n8n/api/v1/workflows?limit=250" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Get
$wfMap = @{}
foreach ($x in $w.data) { $wfMap[$x.id] = $x.name }

$ex = Invoke-RestMethod -Uri "$n8n/api/v1/executions?limit=120&includeData=true" -Headers @{ 'X-N8N-API-KEY' = $k } -Method Get
foreach ($e in $ex.data) {
  if ($e.status -ne 'success') { continue }
  $rd = $e.data.resultData.runData
  if (-not $rd) { continue }
  $hasOA = $rd.PSObject.Properties.Name -contains 'OpenAI Chat'
  if (-not $hasOA) { continue }

  $sample = ''
  try {
    $items = $rd.'OpenAI Chat'[0].data.main[0]
    if ($items -and $items[0] -and $items[0].json) {
      if ($items[0].json.text) { $sample = [string]$items[0].json.text }
      elseif ($items[0].json.message) { $sample = [string]$items[0].json.message }
      else { $sample = ($items[0].json | ConvertTo-Json -Depth 6 -Compress) }
    }
  } catch {}

  if ($sample.Length -gt 180) { $sample = $sample.Substring(0, 180) }
  $sample = $sample.Replace("`r", ' ').Replace("`n", ' ')
  "EXEC=$($e.id)|WF_ID=$($e.workflowId)|WF_NAME=$($wfMap[$e.workflowId])|SAMPLE=$sample"
}
