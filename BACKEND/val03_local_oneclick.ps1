Param(
  [string]$BaseUrl = "http://localhost:8081",
  [string]$ComposeFile = "docker/docker-compose.local.yml",
  [string]$MysqlContainer = "mysql-kh",
  [string]$MysqlDatabase = "db_testing_kh",
  [string]$MysqlUser = "admin",
  [string]$MysqlPassword = "Colombia2025*",
  [string]$JwtUserEmail = "superadmin@sqasa.co",
  [string]$BackupDir = "logs/backups",
  [switch]$SkipResetMysql,
  [switch]$SkipVal04Val05
)

$ErrorActionPreference = "Stop"

function Resolve-LocalPath([string]$PathValue) {
  if ([System.IO.Path]::IsPathRooted($PathValue)) { return $PathValue }
  return Join-Path $PSScriptRoot $PathValue
}

function Ensure-Directory([string]$PathValue) {
  if (-not (Test-Path $PathValue)) {
    New-Item -ItemType Directory -Path $PathValue | Out-Null
  }
}

function Wait-BackendHealth([string]$Url, [int]$Attempts = 30, [int]$SleepSec = 4) {
  for ($i = 0; $i -lt $Attempts; $i++) {
    try {
      $resp = Invoke-WebRequest -Uri "$Url/actuator/health" -Method Get -TimeoutSec 10
      if ($resp.StatusCode -eq 200) { return $true }
    } catch {}
    Start-Sleep -Seconds $SleepSec
  }
  return $false
}

function Run-MySqlQuery([string]$Sql) {
  $cmd = "mysql -u$MysqlUser -p`"$MysqlPassword`" -D $MysqlDatabase -e `"$Sql`""
  docker exec $MysqlContainer sh -lc $cmd
}

function Get-MySqlScalar([string]$Sql) {
  $raw = Run-MySqlQuery -Sql $Sql
  $lines = $raw | Where-Object { $_ -and $_.Trim() -ne "" }
  if ($lines.Count -lt 2) {
    return $null
  }
  return $lines[1].Trim()
}

function Get-TokenVersion([string]$Email) {
  $value = Get-MySqlScalar -Sql "SELECT token_version FROM users WHERE email='$Email' LIMIT 1;"
  if ($null -eq $value) {
    throw "No se pudo obtener token_version para usuario $Email"
  }
  return [int]$value
}

function Ensure-UserDefaultOrganization([string]$Email) {
  $userId = Get-MySqlScalar -Sql "SELECT id FROM users WHERE email='$Email' LIMIT 1;"
  if ([string]::IsNullOrWhiteSpace($userId)) {
    throw "No existe usuario $Email en users"
  }

  $targetOrgId = Get-MySqlScalar -Sql "SELECT id FROM organizations WHERE slug='sqa' LIMIT 1;"
  if ([string]::IsNullOrWhiteSpace($targetOrgId)) {
    $targetOrgId = Get-MySqlScalar -Sql "SELECT id FROM organizations WHERE active=1 ORDER BY created_at ASC LIMIT 1;"
  }
  if ([string]::IsNullOrWhiteSpace($targetOrgId)) {
    throw "No hay organizaciones disponibles para asignar default org"
  }

  $membershipCount = [int](Get-MySqlScalar -Sql "SELECT COUNT(*) FROM user_organizations WHERE user_id='$userId' AND deleted_at IS NULL;")
  if ($membershipCount -eq 0) {
    Run-MySqlQuery -Sql "INSERT INTO user_organizations (id,user_id,organization_id,is_default,created_at,updated_at,deleted_at) VALUES (UUID(),'$userId','$targetOrgId',b'1',NOW(),NOW(),NULL);"
    return
  }

  Run-MySqlQuery -Sql "UPDATE user_organizations SET is_default=b'0', updated_at=NOW() WHERE user_id='$userId' AND deleted_at IS NULL;"
  $existing = [int](Get-MySqlScalar -Sql "SELECT COUNT(*) FROM user_organizations WHERE user_id='$userId' AND organization_id='$targetOrgId';")
  if ($existing -gt 0) {
    Run-MySqlQuery -Sql "UPDATE user_organizations SET is_default=b'1', deleted_at=NULL, updated_at=NOW() WHERE user_id='$userId' AND organization_id='$targetOrgId';"
  } else {
    Run-MySqlQuery -Sql "INSERT INTO user_organizations (id,user_id,organization_id,is_default,created_at,updated_at,deleted_at) VALUES (UUID(),'$userId','$targetOrgId',b'1',NOW(),NOW(),NULL);"
  }
}

$backupDirResolved = Resolve-LocalPath $BackupDir
Ensure-Directory $backupDirResolved

$timestamp = Get-Date -Format "yyyyMMdd-HHmmss"
$backupFile = Join-Path $backupDirResolved "users-migration-replace-$timestamp.sql"

Write-Host "[1/7] Validando que MySQL local esté disponible..."
docker ps --format "{{.Names}}" | Select-String "^$MysqlContainer$" | Out-Null

Write-Host "[2/7] Generando backup selectivo de usuarios/roles/permisos..."
"SET FOREIGN_KEY_CHECKS=0;" | Set-Content -Path $backupFile -Encoding UTF8
$dumpCmd = 'mysqldump -u{0} -p"{1}" --set-gtid-purged=OFF --single-transaction --skip-triggers --no-create-info --no-tablespaces --replace {2} users user_profiles user_roles user_organizations user_sessions user_login_history roles permissions role_permissions organizations external_tokens' -f $MysqlUser, $MysqlPassword, $MysqlDatabase
docker exec $MysqlContainer sh -lc $dumpCmd | Add-Content -Path $backupFile -Encoding UTF8
if ($LASTEXITCODE -ne 0) {
  throw "Fallo mysqldump del backup de usuarios (exitCode=$LASTEXITCODE)"
}
"SET FOREIGN_KEY_CHECKS=1;" | Add-Content -Path $backupFile -Encoding UTF8

if (-not $SkipResetMysql) {
  Write-Host "[3/7] Reiniciando stack local con reset de volumen MySQL..."
  Push-Location (Split-Path (Resolve-LocalPath $ComposeFile) -Parent)
  try {
    docker compose -f (Split-Path (Resolve-LocalPath $ComposeFile) -Leaf) down -v
    docker compose -f (Split-Path (Resolve-LocalPath $ComposeFile) -Leaf) up -d
  }
  finally {
    Pop-Location
  }

  Write-Host "[4/7] Esperando backend healthy en $BaseUrl..."
  if (-not (Wait-BackendHealth -Url $BaseUrl)) {
    throw "Backend no alcanzó estado healthy en $BaseUrl"
  }

  Write-Host "[5/7] Restaurando backup de usuarios en MySQL..."
  $restoreCmd = 'mysql -u{0} -p"{1}" {2}' -f $MysqlUser, $MysqlPassword, $MysqlDatabase
  Get-Content $backupFile | docker exec -i $MysqlContainer sh -lc $restoreCmd
  if ($LASTEXITCODE -ne 0) {
    throw "Fallo restore de usuarios en MySQL (exitCode=$LASTEXITCODE)"
  }
}
else {
  Write-Host "[3/7] Skip reset habilitado: se conserva stack actual."
}

Write-Host "[6/7] Ejecutando validación local equivalente VAL-03..."
& (Join-Path $PSScriptRoot "val03_local_equivalente.ps1") -BaseUrl $BaseUrl -ComposeFile $ComposeFile
if ($LASTEXITCODE -ne 0) {
  throw "Fallo validación VAL-03 equivalente (exitCode=$LASTEXITCODE)"
}

if (-not $SkipVal04Val05) {
  Ensure-UserDefaultOrganization -Email $JwtUserEmail
  $tokenVersion = Get-TokenVersion -Email $JwtUserEmail
  Write-Host "[7/7] Ejecutando VAL-04/VAL-05 con token_version=$tokenVersion para $JwtUserEmail..."
  & (Join-Path $PSScriptRoot "val04_val05_execute.ps1") -BaseUrl $BaseUrl -AttachmentsPath "attachments" -TokenVersion $tokenVersion -PollMaxAttempts 80 -PollIntervalSec 3
  if ($LASTEXITCODE -ne 0) {
    throw "Fallo validación VAL-04/VAL-05 (exitCode=$LASTEXITCODE)"
  }
}
else {
  Write-Host "[7/7] Skip VAL-04/VAL-05 habilitado."
}

Write-Host "----------------------------------------"
Write-Host "OK: ejecución one-click finalizada"
Write-Host "Backup usado: $backupFile"
Write-Host "BaseUrl: $BaseUrl"