# Cargar variables de BACKEND/.env y ejecutar el test de integración Supabase en PowerShell

# 1. Instala el módulo dotenv si no lo tienes:
# Install-Module -Name dotenv.net -Scope CurrentUser -Force

# 2. Carga las variables del archivo .env
Import-Module dotenv.net
$envPath = Join-Path $PSScriptRoot '.env'
if (Test-Path $envPath) {
    Dotenv -Path $envPath | Out-Null
}

# 3. Ejecuta el test de integración Supabase
cd BACKEND
mvn -Dtest=SupabaseConnectionIT test
