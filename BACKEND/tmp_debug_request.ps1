function To-Base64Url([byte[]]$bytes) {
  [Convert]::ToBase64String($bytes).TrimEnd('=') -replace '\+', '-' -replace '/', '_'
}

$secret = 'rjA60ixFSb8UfCv5tZMBQ4HmrpYp07izYe5U5d9w83aRLaJLk42QLsfXagc6DwWl'
$now = [DateTimeOffset]::UtcNow.ToUnixTimeSeconds()
$exp = $now + 3600

$headerJson = (@{ alg = 'HS256'; typ = 'JWT' } | ConvertTo-Json -Compress)
$payloadJson = (@{
  sub = 'superadmin@sqasa.co'
  tokenVersion = 0
  iat = $now
  exp = $exp
  roles = @('ADMIN','QA_LEAD','ANALYST')
  org_id = 'test-org-001'
  permissions = @('STRATEGY_GENERATE','STRATEGY_REVIEW','STRATEGY_APPROVE')
} | ConvertTo-Json -Compress)

$header = To-Base64Url([Text.Encoding]::UTF8.GetBytes($headerJson))
$payload = To-Base64Url([Text.Encoding]::UTF8.GetBytes($payloadJson))
$unsigned = "$header.$payload"
$hmac = [System.Security.Cryptography.HMACSHA256]::new([Text.Encoding]::UTF8.GetBytes($secret))
$signature = To-Base64Url($hmac.ComputeHash([Text.Encoding]::UTF8.GetBytes($unsigned)))
$jwt = "$unsigned.$signature"

$headers = @{ Authorization = "Bearer $jwt"; 'Accept-Language' = 'es' }
$input = 'Como usuario registrado, quiero recuperar mi contrasena mediante email, para poder acceder a mi cuenta cuando la olvide. Criterios de aceptacion: el enlace de recuperacion expira en 30 minutos, el usuario recibe email en menos de 2 minutos, y solo se permite un enlace activo por cuenta al mismo tiempo. Tambien se debe registrar auditoria completa por evento.'

$response = Invoke-WebRequest -Uri 'http://localhost:8081/api/v1/strategies' -Method Post -Headers $headers -Form @{
  inputText = $input
  systemType = 'web'
  stack = 'react,spring-boot'
  nfrs = 'performance'
  constraints = 'no-external-apis'
} -SkipHttpErrorCheck

Write-Host "STATUS=$($response.StatusCode)"
Write-Host "BODY=$($response.Content)"
