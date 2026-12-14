param([switch]$UseCachedGradle)
. "$PSScriptRoot\tooling.ps1"
Initialize-LedgerJava
$backendPath = Join-Path (Split-Path $PSScriptRoot) 'ledgerpilot-backend'
$gradleCommand = Get-LedgerGradle $backendPath -UseCachedGradle:$UseCachedGradle
if (-not (Test-Path -LiteralPath (Join-Path $backendPath '.env')) -and -not $env:DB_PASSWORD) {
    throw 'Create ledgerpilot-backend/.env from .env.example with local database credentials and a random JWT secret first.'
}
$env:SPRING_PROFILES_ACTIVE = 'dev'
Push-Location -LiteralPath $backendPath
try { & $gradleCommand --console=plain bootRun; if ($LASTEXITCODE -ne 0) { throw 'Backend startup failed.' } }
finally { Pop-Location }
