Param(
  [string]$BaseUrl = "http://localhost:8080",
  [string]$N8nEndpoint = "https://workflows-dev.sqasa.co/webhook/dev/v1/strategies/generate",
  [string]$SupabaseHost = "embeddings-dev.sqasa.co",
  [int]$SupabasePort = 443,
  [string]$OutDir = "logs",
  [string]$ComposeFile = "docker/docker-compose.val02.yml"
)

$ErrorActionPreference = "Stop"

function Add-Check($name, $ok, $detail) {
  return [PSCustomObject]@{ check = $name; pass = [bool]$ok; detail = $detail }
}

if (-not (Test-Path $OutDir)) {
  New-Item -ItemType Directory -Path $OutDir | Out-Null
}

$checks = @()

# C1 internet
try {
  $ping = Test-NetConnection 8.8.8.8 -Port 53 -WarningAction SilentlyContinue
  $checks += Add-Check "Internet outbound" $ping.TcpTestSucceeded ("8.8.8.8:53 -> " + $ping.TcpTestSucceeded)
} catch {
  $checks += Add-Check "Internet outbound" $false $_.Exception.Message
}

# C2 N8N reachable
try {
  $uri = [Uri]$N8nEndpoint
  $n8nPort = if ($uri.IsDefaultPort) { 443 } else { $uri.Port }
  $n8nProbe = Test-NetConnection $uri.Host -Port $n8nPort -WarningAction SilentlyContinue
  $checks += Add-Check "N8N host reachable" $n8nProbe.TcpTestSucceeded ($uri.Host + ":" + $n8nPort)
} catch {
  $checks += Add-Check "N8N host reachable" $false $_.Exception.Message
}

# C3 Supabase reachable
try {
  $sbProbe = Test-NetConnection $SupabaseHost -Port $SupabasePort -WarningAction SilentlyContinue
  $checks += Add-Check "Supabase host reachable" $sbProbe.TcpTestSucceeded ($SupabaseHost + ":" + $SupabasePort)
} catch {
  $checks += Add-Check "Supabase host reachable" $false $_.Exception.Message
}

# C4 health backend
try {
  $h = Invoke-WebRequest -Uri "$BaseUrl/actuator/health" -Method Get -TimeoutSec 20 -SkipHttpErrorCheck
  $ok = ($h.StatusCode -eq 200)
  $checks += Add-Check "Backend health" $ok ("HTTP=" + $h.StatusCode)
} catch {
  $checks += Add-Check "Backend health" $false $_.Exception.Message
}

# C5 compose file exists
$checks += Add-Check "Compose file exists" (Test-Path $ComposeFile) $ComposeFile

# Checklist artifacts
$summary = [ordered]@{
  executedAt = (Get-Date).ToString("s")
  baseUrl = $BaseUrl
  n8nEndpoint = $N8nEndpoint
  supabase = "$SupabaseHost`:$SupabasePort"
  checks = $checks
  allPassed = (($checks | Where-Object { -not $_.pass } | Measure-Object).Count -eq 0)
  evidenceChecklist = @(
    "docker ps muestra backend+mysql running",
    "GET /actuator/health -> status UP",
    "POST /api/v1/strategies -> HTTP 202 + jobId",
    "Polling job termina en COMPLETED o FAILED controlado",
    "Conectividad saliente a N8N/Supabase validada",
    "Reinicio de backend conserva adjuntos en volumen"
  )
}

$jsonFile = Join-Path $OutDir ("val03-local-equivalent-" + (Get-Date -Format "yyyyMMdd-HHmmss") + ".json")
$txtFile = Join-Path $OutDir ("val03-local-equivalent-" + (Get-Date -Format "yyyyMMdd-HHmmss") + ".txt")

$summary | ConvertTo-Json -Depth 8 | Set-Content -Path $jsonFile -Encoding UTF8

$lines = @()
$lines += "VAL-03 Local Equivalente"
$lines += "ExecutedAt: $($summary.executedAt)"
$lines += ""
$lines += "Checks"
foreach ($c in $checks) {
  $lines += ("- " + $c.check + " => " + $c.pass + " (" + $c.detail + ")")
}
$lines += ""
$lines += "Checklist de evidencia"
foreach ($e in $summary.evidenceChecklist) {
  $lines += ("- [ ] " + $e)
}
$lines | Set-Content -Path $txtFile -Encoding UTF8

Write-Host "JSON: $jsonFile"
Write-Host "TEXT: $txtFile"
if ($summary.allPassed) { exit 0 }
exit 1
