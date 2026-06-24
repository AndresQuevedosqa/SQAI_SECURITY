$ErrorActionPreference = 'Stop'

# ============================================================
#  DEMO: Generacion Real de Estrategia de Pruebas via N8N + OpenAI
# ============================================================

$webhookUrl = 'https://workflows-dev.sqasa.co/webhook/dev/v1/strategies/generate'

# --- DATOS DE ENTRADA REALES ---
$inputData = @{
    inputText   = @"
Sistema bancario de pagos digitales con autenticacion multifactor (MFA).
Funcionalidades principales:
- Registro e ingreso de usuarios con verificacion de correo y MFA via TOTP/SMS
- Gestion de cuentas: consulta de saldo, movimientos y extractos
- Transferencias nacionales (PSE) e internacionales (SWIFT) con limites diarios configurables
- Pago de facturas y servicios publicos con agendamiento
- Recarga de telefonos y tarjetas prepago
- Modulo de inversion: CDT y fondo de ahorro programado
- Notificaciones push/email en tiempo real por cada transaccion
- Panel de administracion: gestion de usuarios, roles, bloqueo de cuentas y auditoria SARLAFT
Restricciones criticas:
- Cumplimiento normativo: regulacion SFC Colombia, ley habeas data, PCI-DSS nivel 1
- Cifrado AES-256 para datos en reposo; TLS 1.3 en transito
- Zero-downtime deployments; SLA 99.9% mensual
- Datos sensibles nunca en logs ni en cache sin ofuscation
"@
    systemType  = 'web'
    stack       = @('React 18', 'Spring Boot 3.4', 'MySQL 8', 'Redis', 'Kafka', 'Kubernetes', 'Docker')
    nfrs        = @('security', 'performance', 'availability', 'compliance', 'auditability')
    constraints = @('PCI-DSS', 'JWT', 'MFA-TOTP', 'AES-256', 'TLS-1.3', 'SARLAFT', 'zero-downtime', 'no-logs-sensibles')
} | ConvertTo-Json -Depth 8

# ============================================================
Write-Host ""
Write-Host "================================================================" -ForegroundColor Cyan
Write-Host "   DEMO: GENERACION AUTOMATICA DE ESTRATEGIA DE PRUEBAS" -ForegroundColor Cyan
Write-Host "   Motor: N8N + OpenAI (gpt-5-mini) via LangChain" -ForegroundColor Cyan
Write-Host "================================================================" -ForegroundColor Cyan

Write-Host ""
Write-Host "--- DATOS DE ENTRADA ---" -ForegroundColor Yellow
Write-Host ""
Write-Host "[ Sistema ]" -ForegroundColor White
Write-Host "  Sistema bancario de pagos digitales con MFA" -ForegroundColor Gray
Write-Host ""
Write-Host "[ Tipo de sistema ]" -ForegroundColor White
Write-Host "  web" -ForegroundColor Gray
Write-Host ""
Write-Host "[ Stack tecnologico ]" -ForegroundColor White
Write-Host "  React 18 | Spring Boot 3.4 | MySQL 8 | Redis | Kafka | Kubernetes | Docker" -ForegroundColor Gray
Write-Host ""
Write-Host "[ NFRs ]" -ForegroundColor White
Write-Host "  security | performance | availability | compliance | auditability" -ForegroundColor Gray
Write-Host ""
Write-Host "[ Restricciones ]" -ForegroundColor White
Write-Host "  PCI-DSS | JWT | MFA-TOTP | AES-256 | TLS-1.3 | SARLAFT | zero-downtime | no-logs-sensibles" -ForegroundColor Gray
Write-Host ""
Write-Host "[ Descripcion funcional ]" -ForegroundColor White
Write-Host "  - Registro/MFA via TOTP+SMS" -ForegroundColor Gray
Write-Host "  - Transferencias nacionales (PSE) e internacionales (SWIFT)" -ForegroundColor Gray
Write-Host "  - Pago de facturas, recargas, CDT e inversion programada" -ForegroundColor Gray
Write-Host "  - Panel admin: usuarios, roles, bloqueo, auditoria SARLAFT" -ForegroundColor Gray
Write-Host "  - Notificaciones push/email en tiempo real" -ForegroundColor Gray

Write-Host ""
Write-Host "----------------------------------------------------------------" -ForegroundColor DarkGray
Write-Host "  Enviando solicitud a N8N..." -ForegroundColor Magenta

$start = Get-Date

try {
    $response = Invoke-WebRequest -Uri $webhookUrl -Method Post `
        -ContentType 'application/json' -Body $inputData `
        -UseBasicParsing -TimeoutSec 180
} catch {
    Write-Host ""
    Write-Host "ERROR al llamar N8N: $($_.Exception.Message)" -ForegroundColor Red
    exit 1
}

$elapsed = ((Get-Date) - $start).TotalSeconds

Write-Host "  Tiempo de respuesta: $([math]::Round($elapsed,1))s" -ForegroundColor Magenta
Write-Host "  HTTP Status: $($response.StatusCode)" -ForegroundColor Magenta
Write-Host "----------------------------------------------------------------" -ForegroundColor DarkGray

if ($response.StatusCode -ne 200) {
    Write-Host "FALLO: HTTP $($response.StatusCode)" -ForegroundColor Red
    Write-Host $response.Content
    exit 1
}

$result = $response.Content | ConvertFrom-Json
if ($result.status -ne 'ok') {
    Write-Host "FALLO: status=$($result.status)" -ForegroundColor Red
    Write-Host ($response.Content | ConvertTo-Json -Depth 10)
    exit 1
}

$s = $result.strategy

Write-Host ""
Write-Host "================================================================" -ForegroundColor Green
Write-Host "   RESULTADO REAL OBTENIDO DE N8N + OpenAI" -ForegroundColor Green
Write-Host "   Source: $($result.source)" -ForegroundColor Green
Write-Host "================================================================" -ForegroundColor Green

Write-Host ""
Write-Host "[ ALCANCE ]" -ForegroundColor Cyan
Write-Host "  $($s.scope)" -ForegroundColor White

Write-Host ""
Write-Host "[ DETALLES DEL ALCANCE ]" -ForegroundColor Cyan
foreach ($d in $s.scope_details) {
    Write-Host "  • $d" -ForegroundColor White
}

Write-Host ""
Write-Host "[ RIESGOS IDENTIFICADOS ($($s.risks.Count)) ]" -ForegroundColor Cyan
$i = 1
foreach ($r in $s.risks) {
    Write-Host "  [$i] $($r.risk)" -ForegroundColor Yellow
    Write-Host "      Impacto   : $($r.impact)" -ForegroundColor White
    Write-Host "      Mitigacion: $($r.mitigation)" -ForegroundColor Gray
    $i++
}

Write-Host ""
Write-Host "[ TIPOS DE PRUEBA ($($s.test_types.Count)) ]" -ForegroundColor Cyan
foreach ($tt in $s.test_types) {
    Write-Host "  ▶ $($tt.type)" -ForegroundColor Yellow
    Write-Host "    $($tt.description)" -ForegroundColor White
    Write-Host "    Herramientas : $($tt.tools -join ', ')" -ForegroundColor Gray
    Write-Host "    Cobertura est: $($tt.estimated_coverage)" -ForegroundColor Gray
}

Write-Host ""
Write-Host "[ COBERTURA ESTIMADA ]" -ForegroundColor Cyan
Write-Host "  $($s.coverage_estimate)" -ForegroundColor White

Write-Host ""
Write-Host "[ ESTRATEGIA DE AUTOMATIZACION ]" -ForegroundColor Cyan
Write-Host "  $($s.automation_strategy)" -ForegroundColor White

Write-Host ""
Write-Host "[ FUNDAMENTO DE COBERTURA ]" -ForegroundColor Cyan
Write-Host "  $($s.rationale_coverage)" -ForegroundColor White

Write-Host ""
Write-Host "[ CRONOGRAMA ESTIMADO ]" -ForegroundColor Cyan
Write-Host "  $($s.timeline_estimate_days)" -ForegroundColor White

Write-Host ""
Write-Host "[ RECURSOS REQUERIDOS ]" -ForegroundColor Cyan
Write-Host "  Ingenieros QA        : $($s.resource_requirements.qa_engineers)" -ForegroundColor White
Write-Host "  Ingenieros Automation: $($s.resource_requirements.automation_engineers)" -ForegroundColor White
Write-Host "  Herramientas         : $($s.resource_requirements.tools)" -ForegroundColor White

Write-Host ""
Write-Host "================================================================" -ForegroundColor Green
Write-Host "   VALIDACION: Campos del schema presentes" -ForegroundColor Green
Write-Host "================================================================" -ForegroundColor Green

$requiredFields = @('scope','scope_details','risks','test_types','coverage_estimate','automation_strategy','rationale_coverage','timeline_estimate_days','resource_requirements')
$allOk = $true
foreach ($f in $requiredFields) {
    $present = $null -ne $s.$f
    $icon = if ($present) { "[OK]" } else { "[FALTA]" }
    $color = if ($present) { "Green" } else { "Red" }
    Write-Host "  $icon  $f" -ForegroundColor $color
    if (-not $present) { $allOk = $false }
}

Write-Host ""
if ($allOk) {
    Write-Host "  ✔  Todos los campos requeridos presentes. Estrategia VALIDA." -ForegroundColor Green
} else {
    Write-Host "  ✘  Faltan campos. Estrategia INCOMPLETA." -ForegroundColor Red
}
Write-Host ""
Write-Host "  Riesgos     : $($s.risks.Count)" -ForegroundColor White
Write-Host "  Tipos prueba: $($s.test_types.Count)" -ForegroundColor White
Write-Host "  Tiempo N8N  : $([math]::Round($elapsed,1)) segundos" -ForegroundColor White
Write-Host ""
Write-Host "================================================================" -ForegroundColor Green
