Param(
  [string]$AiBackendEndpoint = "https://workflows-dev.sqasa.co/webhook/dev/v1/strategies/generate",
  [string]$AiBackendApiKey = "test-api-key"
)

$ErrorActionPreference = "Stop"

$env:SPRING_PROFILES_ACTIVE = "test"
$env:SPRING_SECURITY_JWT_SECRET = "rjA60ixFSb8UfCv5tZMBQ4HmrpYp07izYe5U5d9w83aRLaJLk42QLsfXagc6DwWl"

$env:AI_BACKEND_ENDPOINT = $AiBackendEndpoint
$env:AI_BACKEND_API_KEY = $AiBackendApiKey
$env:AI_BACKEND_API_KEY_HEADER_NAME = "X-API-KEY"

$env:TEST_CASE_VECTOR_SYNC_ENDPOINT = "https://workflows-dev.sqasa.co/webhook/api/sync-embeddings"
$env:TEST_CASE_PRIORITIZE_ENDPOINT = "https://workflows-dev.sqasa.co/webhook/qa/v1/test-cases/prioritization"
$env:TEST_CASE_PRIORITIZE_TIMEOUT_MS = "1800000"
$env:TEST_CASE_SIMILITUDE_ENDPOINT = "https://workflows-dev.sqasa.co/webhook/qa/v1/test-cases/similar"
$env:TEST_CASE_SIMILITUDE_TIMEOUT_MS = "1500000"

$env:INVEST_WEBHOOK_API_KEY = "test-invest-key"
$env:INVEST_WEBHOOK_API_KEY_HEADER_NAME = "X-API-KEY"

$env:OPENAI_API_KEY = "test-openai-key"
$env:OPENAI_ORGANIZATION_ID = "test-org"
$env:OPENAI_MODEL = "gpt-4o-mini"

Write-Host "Starting backend in test profile..."
mvn org.springframework.boot:spring-boot-maven-plugin:3.4.0:run