Param(
  [string]$BaseUrl = "http://localhost:8080",
  [string]$JwtSubject = "superadmin@sqasa.co",
  [int]$TokenVersion = -1,
  [string]$JwtSecret = "rjA60ixFSb8UfCv5tZMBQ4HmrpYp07izYe5U5d9w83aRLaJLk42QLsfXagc6DwWl",
  [string]$OutDir = "logs",
  [switch]$AutoStartBackend = $false,
  [string]$BackendDir = ".",
  [int]$StartupTimeoutSec = 90,
  [string]$MysqlContainer = "mysql-kh",
  [string]$MysqlDb = "db_testing_kh",
  [string]$MysqlUser = "admin",
  [string]$MysqlPassword = "Colombia2025*"
)

$ErrorActionPreference = "Stop"

function To-Base64Url([byte[]]$bytes) {
  [Convert]::ToBase64String($bytes).TrimEnd('=') -replace '\+', '-' -replace '/', '_'
}

function New-JwtHs256 {
  Param(
    [string]$Subject,
    [int]$Version,
    [string]$Secret
  )

  $now = [DateTimeOffset]::UtcNow.ToUnixTimeSeconds()
  $exp = $now + 3600

  $headerJson = (@{ alg = "HS256"; typ = "JWT" } | ConvertTo-Json -Compress)
  $payloadJson = (@{ sub = $Subject; tokenVersion = $Version; iat = $now; exp = $exp; roles = @("SUPER-ADMIN", "ADMIN") } | ConvertTo-Json -Compress)

  $header = To-Base64Url([Text.Encoding]::UTF8.GetBytes($headerJson))
  $payload = To-Base64Url([Text.Encoding]::UTF8.GetBytes($payloadJson))
  $unsigned = "$header.$payload"

  $hmac = [System.Security.Cryptography.HMACSHA256]::new([Text.Encoding]::UTF8.GetBytes($Secret))
  $signature = To-Base64Url($hmac.ComputeHash([Text.Encoding]::UTF8.GetBytes($unsigned)))

  return "$unsigned.$signature"
}

function Invoke-SmokeCase {
  Param(
    [string]$Name,
    [hashtable]$Headers,
    [string]$InputText,
    [int]$ExpectedStatus,
    [string]$BaseUrl
  )

  $result = [ordered]@{
    case = $Name
    expected = $ExpectedStatus
    actual = $null
    pass = $false
    body = ""
    error = ""
  }

  try {
    $resp = Invoke-WebRequest -Uri "$BaseUrl/api/v1/strategies" -Method Post -Headers $Headers -Form @{ inputText = $InputText } -SkipHttpErrorCheck -TimeoutSec 30
    $result.actual = [int]$resp.StatusCode
    if ($null -ne $resp.Content) {
      $result.body = [string]$resp.Content
    }
  } catch {
    $result.error = $_.Exception.Message
  }

  if ($result.actual -eq $ExpectedStatus) {
    $result.pass = $true
  }

  return [PSCustomObject]$result
}

function Test-PortOpen {
  Param([string]$HostName, [int]$Port)
  try {
    $probe = Test-NetConnection $HostName -Port $Port -WarningAction SilentlyContinue
    return [bool]$probe.TcpTestSucceeded
  } catch {
    return $false
  }
}

function Start-BackendIfNeeded {
  Param(
    [string]$ProjectDir,
    [string]$LogsDir,
    [int]$TimeoutSec,
    [string]$HostName,
    [int]$Port
  )

  if (Test-PortOpen -HostName $HostName -Port $Port) {
    return @{ started = $false; pid = $null; log = $null }
  }

  if (-not $AutoStartBackend) {
    Write-Host "[ERROR] Backend no disponible en $BaseUrl (TcpTestSucceeded=False)." -ForegroundColor Red
    exit 2
  }

  if (-not (Test-Path $LogsDir)) {
    New-Item -ItemType Directory -Path $LogsDir | Out-Null
  }

  $stamp = Get-Date -Format "yyyyMMdd-HHmmss"
  $startupLog = Join-Path $LogsDir ("backend-startup-" + $stamp + ".log")

  # Resolución robusta del directorio del backend
  $resolvedProjectPath = $null
  try {
    $resolvedProjectPath = (Resolve-Path $ProjectDir -ErrorAction Stop).Path
  } catch {
    Write-Host "[ERROR] No se pudo resolver el directorio BackendDir: $ProjectDir" -ForegroundColor Red
    exit 2
  }
  # Verifica que exista pom.xml en el directorio
  $pomPath = Join-Path $resolvedProjectPath "pom.xml"
  if (-not (Test-Path $pomPath)) {
    Write-Host "[ERROR] No se encontró pom.xml en $resolvedProjectPath. Verifica el parámetro -BackendDir." -ForegroundColor Red
    exit 2
  }

  $command = @(
    '$env:SPRING_PROFILES_ACTIVE=''prod''',
    '$env:AI_BACKEND_ENDPOINT=''http://localhost:9999''',
    '$env:AI_BACKEND_API_KEY=''test-key''',
    '$env:INVEST_WEBHOOK_API_KEY=''test-invest-key''',
    '$env:INVEST_WEBHOOK_API_KEY_HEADER_NAME=''X-API-KEY''',
    '$env:OPENAI_API_KEY=''test-openai-key''',
    '$env:OPENAI_ORGANIZATION_ID=''test-org''',
    '$env:OPENAI_MODEL=''gpt-4o-mini''',
    '$env:TEST_CASE_VECTOR_SYNC_ENDPOINT=''http://localhost:9999/vector-sync''',
    '$env:TEST_CASE_PRIORITIZE_ENDPOINT=''http://localhost:9999/prioritize''',
    '$env:TEST_CASE_SIMILITUDE_ENDPOINT=''http://localhost:9999/similitude''',
    'mvn org.springframework.boot:spring-boot-maven-plugin:3.4.0:run *>&1 | Tee-Object -FilePath ''' + $startupLog + ''''
  ) -join '; '

  $proc = Start-Process -FilePath "pwsh" -ArgumentList "-NoProfile", "-Command", $command -WorkingDirectory $resolvedProjectPath -WindowStyle Hidden -PassThru

  $deadline = (Get-Date).AddSeconds($TimeoutSec)
  while ((Get-Date) -lt $deadline) {
    Start-Sleep -Seconds 2
    if (Test-PortOpen -HostName $HostName -Port $Port) {
      return @{ started = $true; pid = $proc.Id; log = $startupLog }
    }
    if ($proc.HasExited) {
      Write-Host "[ERROR] El backend finalizó durante el arranque. Revisar: $startupLog" -ForegroundColor Red
      exit 2
    }
  }

  Write-Host "[ERROR] Timeout esperando backend en $BaseUrl. Revisar: $startupLog" -ForegroundColor Red
  exit 2
}

$uri = [Uri]$BaseUrl
$hostName = $uri.Host
$port = if ($uri.IsDefaultPort) { if ($uri.Scheme -eq "https") { 443 } else { 80 } } else { $uri.Port }

if (-not (Test-Path $OutDir)) {
  New-Item -ItemType Directory -Path $OutDir | Out-Null
}

$backendStart = Start-BackendIfNeeded -ProjectDir $BackendDir -LogsDir $OutDir -TimeoutSec $StartupTimeoutSec -HostName $hostName -Port $port

$portUp = Test-PortOpen -HostName $hostName -Port $port

# Resolve token_version dynamically from DB if not explicitly provided
$resolvedTokenVersion = $TokenVersion
if ($resolvedTokenVersion -lt 0) {
  try {
    $tvQuery = "SELECT token_version FROM users WHERE email='$JwtSubject' LIMIT 1;"
    $tvRaw = docker exec $MysqlContainer mysql -u $MysqlUser "-p$MysqlPassword" $MysqlDb --skip-column-names -e $tvQuery 2>$null
    $tvRaw = ($tvRaw | Where-Object { $_ -match '^\d+$' } | Select-Object -First 1)
    if ($tvRaw -match '^\d+$') {
      $resolvedTokenVersion = [int]$tvRaw
      Write-Host "[INFO] tokenVersion resuelto desde DB: $resolvedTokenVersion" -ForegroundColor Cyan
    } else {
      $resolvedTokenVersion = 0
      Write-Host "[WARN] No se pudo leer tokenVersion desde DB; usando 0 por defecto" -ForegroundColor Yellow
    }
  } catch {
    $resolvedTokenVersion = 0
    Write-Host "[WARN] Error consultando DB: $($_.Exception.Message); usando tokenVersion=0" -ForegroundColor Yellow
  }
}

$jwt = New-JwtHs256 -Subject $JwtSubject -Version $resolvedTokenVersion -Secret $JwtSecret
$authHeaders = @{ Authorization = "Bearer $jwt" }

$cases = @(
  @{ name = "4h.1"; headers = $authHeaders; expected = 400; input = "Muy corto" },
  @{ name = "4h.2"; headers = $authHeaders; expected = 400; input = "Mi email es test@example.com y necesito mas contenido para superar los 150 caracteres obligatorios. Lorem ipsum dolor sit amet, consectetur adipiscing elit. Sed do eiusmod tempor incididunt ut labore." },
  @{ name = "4h.4"; headers = @{}; expected = 403; input = "Lorem ipsum dolor sit amet, consectetur adipiscing elit. Sed do eiusmod tempor incididunt ut labore et dolore magna aliqua. Ut enim ad minim veniam quis nostrud." }
)

$results = @()
foreach ($c in $cases) {
  $r = Invoke-SmokeCase -Name $c.name -Headers $c.headers -InputText $c.input -ExpectedStatus $c.expected -BaseUrl $BaseUrl
  $results += $r
  Write-Host ("{0} expected={1} actual={2} pass={3}" -f $r.case, $r.expected, $r.actual, $r.pass)
}

$stamp = Get-Date -Format "yyyyMMdd-HHmmss"
$jsonPath = Join-Path $OutDir ("smoke-strategy-validation-" + $stamp + ".json")
$txtPath = Join-Path $OutDir ("smoke-strategy-validation-" + $stamp + ".txt")

$summary = [ordered]@{
  baseUrl = $BaseUrl
  tcpTestSucceeded = $portUp
  executedAt = (Get-Date).ToString("s")
  backendAutoStarted = $backendStart.started
  backendPid = $backendStart.pid
  backendStartupLog = $backendStart.log
  allPassed = ($results | Where-Object { -not $_.pass } | Measure-Object).Count -eq 0
  results = $results
}

$summary | ConvertTo-Json -Depth 8 | Set-Content -Path $jsonPath -Encoding UTF8

$lines = @()
$lines += "Smoke Strategy Validation"
$lines += "BaseUrl: $BaseUrl"
$lines += "TcpTestSucceeded: $portUp"
$lines += "BackendAutoStarted: " + $backendStart.started
if ($backendStart.pid) { $lines += "BackendPid: " + $backendStart.pid }
if ($backendStart.log) { $lines += "BackendStartupLog: " + $backendStart.log }
$lines += "ExecutedAt: " + (Get-Date).ToString("s")
$lines += ""
foreach ($r in $results) {
  $lines += ("{0} expected={1} actual={2} pass={3}" -f $r.case, $r.expected, $r.actual, $r.pass)
  if ($r.body) { $lines += ("body=" + $r.body) }
  if ($r.error) { $lines += ("error=" + $r.error) }
  $lines += ""
}
$lines += "allPassed=" + $summary.allPassed
$lines | Set-Content -Path $txtPath -Encoding UTF8

Write-Host "JSON: $jsonPath"
Write-Host "TEXT: $txtPath"

if ($summary.allPassed) {
  exit 0
}

exit 1
