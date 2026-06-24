# Ejecuta el script de migración y verifica la tabla risk_analysis


# --- CONFIGURACIÓN ---
$mavenDbHost = "localhost"
$dockerDbHost = "mysql-sqai-dev"
$dbPort = "3306"
$dbName = "sqai_feat06_it"
$dbUser = "test"
$dbPass = "test"
$rootPass = "test"
$containerName = "mysql-sqai-dev"

# --- MIGRACIÓN LIQUIBASE ---
Write-Host "Configurando variables de entorno para Liquibase..."
$env:LIQUIBASE_URL = "jdbc:mysql://${mavenDbHost}:${dbPort}/${dbName}"
$env:LIQUIBASE_USERNAME = "$dbUser"
$env:LIQUIBASE_PASSWORD = "$dbPass"
Write-Host "Ejecutando migración Liquibase con variables de entorno..."
$liquibaseResult = & mvn liquibase:update
Write-Host $liquibaseResult

# Verifica la tabla en la base de datos usando Docker
Write-Host "Verificando existencia de la tabla risk_analysis usando Docker..."


# --- VERIFICACIÓN DE TABLA USANDO DOCKER ---
$query = "SHOW TABLES LIKE 'risk_analysis';"

# 1. Intenta con usuario root
Write-Host "Verificando existencia de la tabla risk_analysis usando Docker (root)..."
$checkTableRoot = docker exec $dockerDbHost mysql -uroot -p$rootPass -e "$query" $dbName

if ($checkTableRoot -match "risk_analysis") {
    Write-Host "✅ La tabla risk_analysis existe en la base de datos (root)."
} else {
    # 2. Si falla, intenta con el usuario de app
    Write-Host "No se encontró la tabla con root o acceso denegado. Intentando con usuario de app..."
    $checkTableUser = docker exec $dockerDbHost mysql -utest -ptest -e "$query" $dbName
    if ($checkTableUser -match "risk_analysis") {
        Write-Host "✅ La tabla risk_analysis existe en la base de datos (usuario app)."
    } else {
        Write-Host "❌ La tabla risk_analysis NO existe o acceso denegado. Revisa los logs de Liquibase y las credenciales."
    }
}
