$ErrorActionPreference = 'Stop'

$url = 'https://workflows-dev.sqasa.co/webhook/dev/v1/strategies/generate'

$cases = @(
  @{
    name = 'CASE-1 FINTECH'
    body = @{
      projectName    = 'App Microcreditos Pro'
      inputText      = 'App fintech mobile para microcreditos con scoring ML, onboarding biometrico, desembolso instantaneo y cobranza automatizada por wallet.'
      systemType     = 'mobile'
      metodologia    = 'Scrum'
      sprintDuracion = '2 semanas'
      stack          = @('Flutter', 'Spring Boot', 'PostgreSQL', 'Redis', 'Kubernetes')
      nfrs           = @('security', 'latency', 'fraud-prevention')
      constraints    = @('MFA', 'KYC', 'PCI-DSS', 'no-plain-logs')
    }
  },
  @{
    name = 'CASE-2 E-LEARNING'
    body = @{
      projectName    = 'EduProctor Platform'
      inputText      = 'Plataforma e-learning web con examenes proctoring, videostreaming en vivo, certificados digitales y anti-cheating con deteccion de anomalias.'
      systemType     = 'web'
      metodologia    = 'Kanban'
      sprintDuracion = '1 semana'
      stack          = @('React', 'Node.js', 'MongoDB', 'WebRTC', 'AWS S3')
      nfrs           = @('availability', 'scalability', 'integrity')
      constraints    = @('GDPR', 'FERPA', 'multi-tenant')
    }
  },
  @{
    name = 'CASE-3 IOT SALUD'
    body = @{
      projectName    = 'VitalMonitor IoT Hospital'
      inputText      = 'Sistema IoT hospitalario para monitoreo remoto de signos vitales, alertas de emergencia en tiempo real, interoperabilidad HL7/FHIR y trazabilidad clinica.'
      systemType     = 'iot'
      metodologia    = 'SAFe'
      sprintDuracion = '2 semanas'
      stack          = @('Angular', 'Java', 'TimescaleDB', 'Kafka', 'Docker')
      nfrs           = @('reliability', 'real-time', 'compliance')
      constraints    = @('HIPAA', 'audit-trail', 'encryption-at-rest')
    }
  },
  @{
    name = 'CASE-4 LOGISTICA'
    body = @{
      projectName    = 'RouteIQ Ultima Milla'
      inputText      = 'Suite de logistica y rutas para ultima milla con optimizacion de recorridos, geocercas, telemetria vehicular y prediccion ETA con IA.'
      systemType     = 'web'
      metodologia    = 'Scrum'
      sprintDuracion = '3 semanas'
      stack          = @('Vue', 'Go', 'MySQL', 'RabbitMQ', 'Mapbox')
      nfrs           = @('performance', 'availability', 'cost-efficiency')
      constraints    = @('SOC2', 'RBAC', 'zero-downtime')
    }
  }
)

$rows = @()

foreach ($c in $cases) {
  $payload = $c.body | ConvertTo-Json -Depth 8
  $start = Get-Date

  try {
    $r = Invoke-WebRequest -Uri $url -Method Post -ContentType 'application/json' -Body $payload -UseBasicParsing -TimeoutSec 360
    $elapsed = [math]::Round(((Get-Date) - $start).TotalSeconds, 1)

    $obj = $r.Content | ConvertFrom-Json
    $s = $obj.strategy

    $mdText      = if ($s -and $s.documento_markdown) { [string]$s.documento_markdown } else { '' }
    $mdPreview   = $mdText.Substring(0, [Math]::Min(120, $mdText.Length))
    $riesgos     = if ($s -and $s.alcance -and $s.alcance.riesgos) { [int]$s.alcance.riesgos.Count } else { 0 }
    $riesgo0     = if ($riesgos -gt 0) { [string]$s.alcance.riesgos[0].descripcion } else { '' }
    $ciclos      = if ($s -and $s.planeacion -and $s.planeacion.ciclos) { [int]$s.planeacion.ciclos.Count } else { 0 }
    $metricasCnt = if ($s -and $s.metricas) { [int]$s.metricas.Count } else { 0 }
    $roles       = if ($s -and $s.gobierno -and $s.gobierno.roles) { [int]$s.gobierno.roles.Count } else { 0 }

    $bytes = [Text.Encoding]::UTF8.GetBytes($r.Content)
    $hash  = [Convert]::ToHexString([System.Security.Cryptography.SHA256]::HashData($bytes)).Substring(0, 16)

    $rows += [pscustomobject]@{
      Caso         = $c.name
      Http         = $r.StatusCode
      Segundos     = $elapsed
      Version      = $obj.version
      MdLen        = $mdText.Length
      Riesgos      = $riesgos
      Ciclos       = $ciclos
      Metricas     = $metricasCnt
      Roles        = $roles
      Hash16       = $hash
      MdPreview    = $mdPreview
      PrimerRiesgo = $riesgo0
    }
  }
  catch {
    $rows += [pscustomobject]@{
      Caso         = $c.name
      Http         = 'ERR'
      Segundos     = '-'
      Version      = '-'
      MdLen        = 0
      Riesgos      = 0
      Ciclos       = 0
      Metricas     = 0
      Roles        = 0
      Hash16       = '-'
      MdPreview    = $_.Exception.Message.Substring(0, [Math]::Min(80, $_.Exception.Message.Length))
      PrimerRiesgo = '-'
    }
  }
}

Write-Host ''
Write-Host '=== RESUMEN 4 EJECUCIONES v2 ===' -ForegroundColor Cyan
$rows | Select-Object Caso, Http, Segundos, Version, MdLen, Riesgos, Ciclos, Metricas, Roles, Hash16 | Format-Table -AutoSize

Write-Host ''
Write-Host '=== DETALLE POR CASO ===' -ForegroundColor Cyan
foreach ($x in $rows) {
  Write-Host "[$($x.Caso)]" -ForegroundColor Yellow
  Write-Host "  http=$($x.Http)  t=$($x.Segundos)s  version=$($x.Version)  hash=$($x.Hash16)"
  Write-Host "  MdLen=$($x.MdLen)  Riesgos=$($x.Riesgos)  Ciclos=$($x.Ciclos)  Metricas=$($x.Metricas)  Roles=$($x.Roles)"
  Write-Host "  MdPreview: $($x.MdPreview)"
  Write-Host "  PrimerRiesgo: $($x.PrimerRiesgo)"
}

$uniqueHashes    = ($rows | Select-Object -ExpandProperty Hash16  | Where-Object { $_ -ne '-' } | Select-Object -Unique).Count
$uniquePreviews  = ($rows | Select-Object -ExpandProperty MdPreview | Where-Object { $_ -ne '-' } | Select-Object -Unique).Count
$allV2           = ($rows | Where-Object { $_.Version -eq 'v2' }).Count

Write-Host ''
Write-Host '=== VALIDACION NO-STUB v2 ===' -ForegroundColor Cyan
Write-Host "UNIQUE_HASHES=$uniqueHashes"
Write-Host "UNIQUE_MD_PREVIEWS=$uniquePreviews"
Write-Host "CASES_VERSION_V2=$allV2"

if ($uniqueHashes -ge 4 -and $uniquePreviews -ge 4 -and $allV2 -ge 4) {
  Write-Host 'RESULT=SALIDAS_DIFERENTES_REALES_V2' -ForegroundColor Green
} elseif ($uniqueHashes -ge 4) {
  Write-Host 'RESULT=HASHES_UNICOS_OK_REVISAR_V2' -ForegroundColor Yellow
} else {
  Write-Host 'RESULT=REVISAR_DIFERENCIAS' -ForegroundColor Red
}
