# Automatiza la detección y restauración del changeset dependiente de test_automations
# Uso: Ejecuta este script desde BACKEND/

$changelog = "src/main/resources/db/changelog/changelog-master.xml"
$changesetLine = '<include file="changesets/20260330_001_create_self_healing_event_table.xml" relativeToChangelogFile="true"/>'
$commentedLine = '<!-- <include file="changesets/20260330_001_create_self_healing_event_table.xml" relativeToChangelogFile="true"/> -->'

# 1. Verifica si la tabla test_automations existe en la base de datos
function Test-TestAutomationsTable {
    $mysqlContainer = "mysql-sqai-dev"
    $query = "SHOW TABLES LIKE 'test_automations';"
    $result = docker exec $mysqlContainer mysql -uroot -pColombia2025* -e "$query" sqai_feat06_it 2>$null
    return $result -match "test_automations"
}

# 2. Restaura el changeset si la tabla existe y está comentado
function Restore-Changeset {
    $content = Get-Content $changelog -Raw
    if ($content -like "*<!-- $changesetLine*" -and (Test-TestAutomationsTable)) {
        Write-Host "Restaurando changeset: descomentando línea en changelog-master.xml..."
        $content = $content -replace [regex]::Escape($commentedLine),$changesetLine
        Set-Content $changelog $content
        Write-Host "Línea restaurada. Ejecuta las migraciones Liquibase."
    } elseif ($content -like "*$changesetLine*" -and !(Test-TestAutomationsTable)) {
        Write-Host "La tabla test_automations no existe. Comentando línea en changelog-master.xml..."
        $content = $content -replace [regex]::Escape($changesetLine),$commentedLine
        Set-Content $changelog $content
        Write-Host "Línea comentada. Puedes levantar el backend sin ese changeset."
    } else {
        Write-Host "No se requiere acción. Estado actual:"
        if ($content -like "*<!-- $changesetLine*" ) { Write-Host "- Línea ya comentada." }
        if ($content -like "*$changesetLine*" ) { Write-Host "- Línea ya activa." }
    }
}

Restore-Changeset
