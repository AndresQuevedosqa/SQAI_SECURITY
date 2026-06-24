Param(
  [string]$BaseUrl = "http://localhost:8080",
  [string]$JwtSubject = "superadmin@sqasa.co",
  [int]$TokenVersion = 1,
  [string]$JwtSecret = "rjA60ixFSb8UfCv5tZMBQ4HmrpYp07izYe5U5d9w83aRLaJLk42QLsfXagc6DwWl",
  [string]$OutDir = "logs",
  [switch]$AutoStartBackend,
  [int]$StartupTimeoutSec = 180,
  [string]$AiBackendEndpoint = "https://workflows-dev.sqasa.co/webhook/dev/v1/strategies/generate",
  [string]$AiBackendApiKey = "",
  [string]$AttachmentsPath = "attachments",
  [int]$PollMaxAttempts = 80,
  [int]$PollIntervalSec = 3
)

$ErrorActionPreference = "Stop"

$scriptRoot = if ($PSScriptRoot) { $PSScriptRoot } else { (Get-Location).Path }

function Resolve-LocalPath([string]$PathValue) {
  if ([string]::IsNullOrWhiteSpace($PathValue)) {
    return $scriptRoot
  }

  if ([System.IO.Path]::IsPathRooted($PathValue)) {
    return $PathValue
  }

  return Join-Path $scriptRoot $PathValue
}

function To-Base64Url([byte[]]$bytes) {
  [Convert]::ToBase64String($bytes).TrimEnd('=') -replace '\+', '-' -replace '/', '_'
}

function New-JwtHs256([string]$Subject, [int]$Version, [string]$Secret) {
  $now = [DateTimeOffset]::UtcNow.ToUnixTimeSeconds()
  $exp = $now + 3600
  $headerJson = (@{ alg = "HS256"; typ = "JWT" } | ConvertTo-Json -Compress)
  $payloadJson = (@{ 
    sub = $Subject
    tokenVersion = $Version
    iat = $now
    exp = $exp
    roles = @("ADMIN","QA_LEAD","ANALYST")
    org_id = "test-org-001"
    permissions = @("STRATEGY_GENERATE","STRATEGY_REVIEW","STRATEGY_APPROVE")
  } | ConvertTo-Json -Compress)
  $header = To-Base64Url([Text.Encoding]::UTF8.GetBytes($headerJson))
  $payload = To-Base64Url([Text.Encoding]::UTF8.GetBytes($payloadJson))
  $unsigned = "$header.$payload"
  $hmac = [System.Security.Cryptography.HMACSHA256]::new([Text.Encoding]::UTF8.GetBytes($Secret))
  $signature = To-Base64Url($hmac.ComputeHash([Text.Encoding]::UTF8.GetBytes($unsigned)))
  return "$unsigned.$signature"
}

function Test-PortOpen([string]$HostName, [int]$Port) {
  try {
    $probe = Test-NetConnection $HostName -Port $Port -WarningAction SilentlyContinue
    return [bool]$probe.TcpTestSucceeded
  } catch {
    return $false
  }
}

function Start-BackendIfNeeded([string]$BaseUrl) {
  $uri = [Uri]$BaseUrl
  $hostName = $uri.Host
  $port = if ($uri.IsDefaultPort) { if ($uri.Scheme -eq "https") { 443 } else { 80 } } else { $uri.Port }

  if (Test-PortOpen -HostName $hostName -Port $port) {
    return @{ started = $false; pid = $null }
  }

  if (-not $AutoStartBackend) {
    throw "Backend no disponible en $BaseUrl y -AutoStartBackend no fue indicado"
  }

  $resolvedOutDir = Resolve-LocalPath $OutDir

  if (-not (Test-Path $resolvedOutDir)) {
    New-Item -ItemType Directory -Path $resolvedOutDir | Out-Null
  }

  $startupLog = Join-Path $resolvedOutDir ("backend-startup-val04-" + (Get-Date -Format "yyyyMMdd-HHmmss") + ".log")
  $effectiveApiKey = if ([string]::IsNullOrWhiteSpace($AiBackendApiKey)) { "test-api-key" } else { $AiBackendApiKey }
  $cmd = @(
    '$env:SPRING_DATASOURCE_URL=''jdbc:mysql://localhost:3306/sqai_feat06_it?useSSL=false&allowPublicKeyRetrieval=true''',
    '$env:SPRING_DATASOURCE_USERNAME=''test''',
    '$env:SPRING_DATASOURCE_PASSWORD=''test''',
    '$env:SPRING_JPA_HIBERNATE_DDL_AUTO=''none''',
    '$env:SPRING_JPA_SHOW_SQL=''false''',
    '$env:SPRING_JPA_PROPERTIES_HIBERNATE_DIALECT=''org.hibernate.dialect.MySQL8Dialect''',
    '$env:SPRING_SECURITY_JWT_SECRET=''rjA60ixFSb8UfCv5tZMBQ4HmrpYp07izYe5U5d9w83aRLaJLk42QLsfXagc6DwWl''',
    '$env:AI_BACKEND_ENDPOINT=''' + $AiBackendEndpoint + '''',
    '$env:AI_BACKEND_API_KEY=''' + $effectiveApiKey + '''',
    '$env:AI_BACKEND_API_KEY_HEADER_NAME=''X-API-KEY''',
    '$env:TEST_CASE_VECTOR_SYNC_ENDPOINT=''https://workflows-dev.sqasa.co/webhook/api/sync-embeddings''',
    '$env:TEST_CASE_PRIORITIZE_ENDPOINT=''https://workflows-dev.sqasa.co/webhook/qa/v1/test-cases/prioritization''',
    '$env:TEST_CASE_SIMILITUDE_ENDPOINT=''https://workflows-dev.sqasa.co/webhook/qa/v1/test-cases/similar''',
    '$env:INVEST_WEBHOOK_API_KEY=''test-invest-key''',
    '$env:INVEST_WEBHOOK_API_KEY_HEADER_NAME=''X-API-KEY''',
    '$env:OPENAI_API_KEY=''test-openai-key''',
    '$env:OPENAI_ORGANIZATION_ID=''test-org''',
    '$env:OPENAI_MODEL=''gpt-4o-mini''',
    'mvn org.springframework.boot:spring-boot-maven-plugin:3.4.0:run *>&1 | Tee-Object -FilePath ''' + $startupLog + ''''
  ) -join '; '

  $proc = Start-Process -FilePath "pwsh" -ArgumentList "-NoProfile", "-Command", $cmd -WorkingDirectory $scriptRoot -WindowStyle Hidden -PassThru

  $deadline = (Get-Date).AddSeconds($StartupTimeoutSec)
  while ((Get-Date) -lt $deadline) {
    Start-Sleep -Seconds 2
    if (Test-PortOpen -HostName $hostName -Port $port) {
      return @{ started = $true; pid = $proc.Id; startupLog = $startupLog }
    }
    if ($proc.HasExited) {
      throw "Backend finalizó durante arranque. Revisar: $startupLog"
    }
  }

  throw "Timeout esperando backend en $BaseUrl"
}

function Invoke-Generate([string]$BaseUrl, [hashtable]$Headers, [string]$InputText, [string]$FilePath) {
  $uri = "$BaseUrl/api/v1/strategies"

  $httpClient = [System.Net.Http.HttpClient]::new()
  $httpClient.Timeout = [TimeSpan]::FromSeconds(120)
  foreach ($key in $Headers.Keys) {
    $httpClient.DefaultRequestHeaders.TryAddWithoutValidation($key, $Headers[$key]) | Out-Null
  }

  $multipart = [System.Net.Http.MultipartFormDataContent]::new()
  $multipart.Add([System.Net.Http.StringContent]::new($InputText), "inputText")
  $multipart.Add([System.Net.Http.StringContent]::new("web"), "systemType")
  $multipart.Add([System.Net.Http.StringContent]::new("react,spring-boot"), "stack")
  $multipart.Add([System.Net.Http.StringContent]::new("performance"), "nfrs")
  $multipart.Add([System.Net.Http.StringContent]::new("no-external-apis"), "constraints")

  if (-not [string]::IsNullOrWhiteSpace($FilePath) -and (Test-Path $FilePath)) {
    $fileBytes = [System.IO.File]::ReadAllBytes($FilePath)
    $fileContent = [System.Net.Http.ByteArrayContent]::new($fileBytes)
    $ext = [System.IO.Path]::GetExtension($FilePath).ToLower()
    $mimeType = switch ($ext) {
      ".pdf"  { "application/pdf" }
      ".docx" { "application/vnd.openxmlformats-officedocument.wordprocessingml.document" }
      ".doc"  { "application/msword" }
      ".txt"  { "text/plain" }
      default { "application/octet-stream" }
    }
    $fileContent.Headers.ContentType = [System.Net.Http.Headers.MediaTypeHeaderValue]::Parse($mimeType)
    $multipart.Add($fileContent, "inputFile", [System.IO.Path]::GetFileName($FilePath))
  }

  $response = $httpClient.PostAsync($uri, $multipart).GetAwaiter().GetResult()
  $statusCode = [int]$response.StatusCode
  $content = $response.Content.ReadAsStringAsync().GetAwaiter().GetResult()
  $httpClient.Dispose()

  return [PSCustomObject]@{ StatusCode = $statusCode; Content = $content }
}

function Wait-Job([string]$BaseUrl, [hashtable]$Headers, [string]$JobId) {
  for ($i = 1; $i -le $PollMaxAttempts; $i++) {
    $resp = Invoke-WebRequest -Uri "$BaseUrl/api/v1/strategies/jobs/$JobId" -Method Get -Headers $Headers -SkipHttpErrorCheck -TimeoutSec 60
    if ($resp.StatusCode -ne 200) {
      return @{ status = "HTTP_" + $resp.StatusCode; raw = $resp.Content }
    }

    $job = $resp.Content | ConvertFrom-Json
    if ($job.status -in @("COMPLETED","FAILED","EXPIRED")) {
      return @{ status = $job.status; job = $job }
    }

    Start-Sleep -Seconds $PollIntervalSec
  }

  return @{ status = "TIMEOUT" }
}

$resolvedOutDir = Resolve-LocalPath $OutDir
$resolvedAttachmentsPath = Resolve-LocalPath $AttachmentsPath

if (-not (Test-Path $resolvedOutDir)) {
  New-Item -ItemType Directory -Path $resolvedOutDir | Out-Null
}

$backendInfo = Start-BackendIfNeeded -BaseUrl $BaseUrl
$token = New-JwtHs256 -Subject $JwtSubject -Version $TokenVersion -Secret $JwtSecret
$headers = @{ Authorization = "Bearer $token"; "Accept-Language" = "es" }

# Create local fixtures if they do not exist
$fixturesDir = Join-Path $scriptRoot "fixtures"
if (-not (Test-Path $fixturesDir)) { New-Item -ItemType Directory -Path $fixturesDir | Out-Null }

$pdfPath = Join-Path $fixturesDir "sample-invoice.pdf"
$docxPath = Join-Path $fixturesDir "sample-requirement.docx"

if (-not (Test-Path $pdfPath)) {
  Invoke-WebRequest -Uri "https://www.w3.org/WAI/ER/tests/xhtml/testfiles/resources/pdf/dummy.pdf" -OutFile $pdfPath -TimeoutSec 60
}
if (-not (Test-Path $docxPath)) {
  Invoke-WebRequest -Uri "https://calibre-ebook.com/downloads/demos/demo.docx" -OutFile $docxPath -TimeoutSec 60
}

$longInput = @"
Como usuario registrado, quiero recuperar mi contraseña mediante email, para poder acceder a mi cuenta cuando la olvide.
Criterios de aceptación: el enlace de recuperación expira en 30 minutos, el usuario recibe email en menos de 2 minutos,
y solo se permite un enlace activo por cuenta al mismo tiempo. También se debe registrar auditoría completa por evento.
"@

$results = [ordered]@{}
$results.executedAt = (Get-Date).ToString("s")
$results.baseUrl = $BaseUrl
$results.backend = $backendInfo

# VAL-04: text-only generation
try {
  $r4 = Invoke-Generate -BaseUrl $BaseUrl -Headers $headers -InputText $longInput -FilePath ""
  $r4Body = $null
  if ($r4.Content) { $r4Body = $r4.Content | ConvertFrom-Json }
  $val04 = [ordered]@{ http = [int]$r4.StatusCode; ok202 = ([int]$r4.StatusCode -eq 202); jobId = $r4Body.jobId }

  if ($val04.ok202 -and $val04.jobId) {
    $j4 = Wait-Job -BaseUrl $BaseUrl -Headers $headers -JobId $val04.jobId
    $val04.finalStatus = $j4.status
    if ($j4.job) { $val04.strategyId = $j4.job.strategyId; $val04.progressPct = $j4.job.progressPct }
  }
  $results.VAL04 = $val04
} catch {
  $results.VAL04 = [ordered]@{ error = $_.Exception.Message }
}

# VAL-05: with PDF upload
try {
  $r5 = Invoke-Generate -BaseUrl $BaseUrl -Headers $headers -InputText $longInput -FilePath $pdfPath
  $r5Body = $null
  if ($r5.Content) { $r5Body = $r5.Content | ConvertFrom-Json }
  $val05 = [ordered]@{ http = [int]$r5.StatusCode; ok202 = ([int]$r5.StatusCode -eq 202); jobId = $r5Body.jobId; fixturePdf = $pdfPath; fixtureDocx = $docxPath }

  if ($val05.ok202 -and $val05.jobId) {
    $j5 = Wait-Job -BaseUrl $BaseUrl -Headers $headers -JobId $val05.jobId
    $val05.finalStatus = $j5.status
    if ($j5.job) { $val05.strategyId = $j5.job.strategyId; $val05.progressPct = $j5.job.progressPct }
  }

  $val05.attachmentsExists = Test-Path $resolvedAttachmentsPath
  if ($val05.attachmentsExists) {
    $files = Get-ChildItem $resolvedAttachmentsPath -Recurse -File -ErrorAction SilentlyContinue | Select-Object -First 10 FullName
    $val05.attachmentsSample = $files
  }

  $results.VAL05 = $val05
} catch {
  $results.VAL05 = [ordered]@{ error = $_.Exception.Message; fixturePdf = $pdfPath }
}

$jsonFile = Join-Path $resolvedOutDir ("val04-val05-results-" + (Get-Date -Format "yyyyMMdd-HHmmss") + ".json")
$txtFile = Join-Path $resolvedOutDir ("val04-val05-results-" + (Get-Date -Format "yyyyMMdd-HHmmss") + ".txt")

$results | ConvertTo-Json -Depth 8 | Set-Content -Path $jsonFile -Encoding UTF8

$lines = @()
$lines += "VAL-04 / VAL-05 Execution"
$lines += "BaseUrl: $BaseUrl"
$lines += "ExecutedAt: $($results.executedAt)"
$lines += ""
$lines += "VAL-04"
$lines += ($results.VAL04 | ConvertTo-Json -Depth 6)
$lines += ""
$lines += "VAL-05"
$lines += ($results.VAL05 | ConvertTo-Json -Depth 6)
$lines | Set-Content -Path $txtFile -Encoding UTF8

Write-Host "JSON: $jsonFile"
Write-Host "TEXT: $txtFile"
if ($results.VAL04.ok202 -and $results.VAL05.ok202) { exit 0 }
exit 1
