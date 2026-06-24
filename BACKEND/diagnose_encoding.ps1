# Script para diagnosticar y corregir encoding en MySQL local
param(
    [string]$MySQLHost = "localhost",
    [string]$MySQLUser = "root",
    [string]$MySQLPassword = "Colombia2025*",
    [string]$MySQLDatabase = "db_testing_kh"
)

Write-Host "=== DIAGNOSTICO DE ENCODING ===" -ForegroundColor Cyan

# 1. Verificar charset de la conexión y servidor
Write-Host "`n1. Verificando charset del servidor MySQL..." -ForegroundColor Yellow
$env:MYSQL_PWD = $MySQLPassword
$output = mysql -h $MySQLHost -u $MySQLUser $MySQLDatabase -e "SELECT @@character_set_server, @@character_set_database, @@character_set_client, @@character_set_connection, @@collation_database;" 2>&1
Write-Host $output

# 2. Verificar charset de la tabla
Write-Host "`n2. Verificando charset de la tabla knowledge_base_records..." -ForegroundColor Yellow
$output = mysql -h $MySQLHost -u $MySQLUser $MySQLDatabase -e "SHOW CREATE TABLE knowledge_base_records \G" 2>&1 | Select-String "DEFAULT CHARSET"
Write-Host $output

# 3. Buscar registros con caracteres dañados
Write-Host "`n3. Buscando registros con caracteres mal codificados..." -ForegroundColor Yellow
$badRecords = mysql -h $MySQLHost -u $MySQLUser $MySQLDatabase -e "SELECT COUNT(*) as bad_records FROM knowledge_base_records WHERE titulo LIKE '%Ã%' OR titulo LIKE '%â%' OR resultado_esperado LIKE '%Ã%' OR resultado_esperado LIKE '%â%'" 2>&1
Write-Host $badRecords

# 4. Mostrar sample
Write-Host "`n4. Mostrando sample de datos..." -ForegroundColor Yellow
Write-Host "Conectando con charset utf8mb4..." -ForegroundColor Cyan
$output = mysql -h $MySQLHost -u $MySQLUser $MySQLDatabase --default-character-set=utf8mb4 -e "SELECT id, titulo, resultado_esperado FROM knowledge_base_records LIMIT 3" 2>&1
Write-Host $output

Write-Host "`n=== SOLUCION ===" -ForegroundColor Cyan
Write-Host "Si aún ves ???, tu MySQL local probablemente no es utf8mb4." -ForegroundColor Red
Write-Host "Ejecuta estos comandos SQL:" -ForegroundColor Yellow
Write-Host @"
-- 1. Convertir base de datos a utf8mb4
ALTER DATABASE $MySQLDatabase CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

-- 2. Convertir tabla a utf8mb4
ALTER TABLE knowledge_base_records CONVERT TO CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

-- 3. Convertir columnas específicas
ALTER TABLE knowledge_base_records MODIFY titulo VARCHAR(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
ALTER TABLE knowledge_base_records MODIFY resultado_esperado LONGTEXT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
ALTER TABLE knowledge_base_records MODIFY escenario_gherkin LONGTEXT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
"@ -ForegroundColor Green

# 5. Ofrecer opción para ejecutar conversión automática
Write-Host "`nDeseas que ejecute la conversión automáticamente? (S/N): " -ForegroundColor Yellow -NoNewline
$response = Read-Host

if ($response -eq "S" -or $response -eq "s") {
    Write-Host "Ejecutando conversión a utf8mb4..." -ForegroundColor Cyan
    
    $sqlCommands = @"
ALTER DATABASE $MySQLDatabase CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
ALTER TABLE knowledge_base_records CONVERT TO CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
ALTER TABLE knowledge_base_records MODIFY titulo VARCHAR(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
ALTER TABLE knowledge_base_records MODIFY resultado_esperado LONGTEXT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
ALTER TABLE knowledge_base_records MODIFY escenario_gherkin LONGTEXT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
"@
    
    $sqlCommands | mysql -h $MySQLHost -u $MySQLUser $MySQLDatabase 2>&1 | Write-Host
    Write-Host "Conversión completada." -ForegroundColor Green
    
    Write-Host "`nVerificando resultado..." -ForegroundColor Yellow
    mysql -h $MySQLHost -u $MySQLUser $MySQLDatabase --default-character-set=utf8mb4 -e "SELECT id, titulo FROM knowledge_base_records LIMIT 3" 2>&1 | Write-Host
}
