param([Parameter(Mandatory)][string]$RecoveryRoot,[switch]$UseCachedGradle,[switch]$RotateSigningKey)
. "$PSScriptRoot/operations.ps1"
. "$PSScriptRoot/tooling.ps1"
Initialize-LedgerJava
Assert-Quiesced 8081
$root=(Resolve-Path -LiteralPath $RecoveryRoot).Path
$report=Get-Content -LiteralPath (Join-Path $root 'drill-report.json') -Raw|ConvertFrom-Json
if($report.database -notmatch '^ledgerpilot_(test|recovery_[a-z0-9_]+)$'){throw 'Recovery app requires an isolated schema.'}
$config=Get-OpsConfig "$PSScriptRoot/../ledgerpilot-backend/.env"
$secrets=Get-Content -LiteralPath (Join-Path $root 'recovery-secrets.json') -Raw|ConvertFrom-Json -AsHashtable
foreach($entry in $config.Values.GetEnumerator()){[Environment]::SetEnvironmentVariable($entry.Key,$entry.Value,'Process')}
foreach($entry in $secrets.GetEnumerator()){[Environment]::SetEnvironmentVariable($entry.Key,$entry.Value,'Process')}
if($RotateSigningKey){$env:AUTH_JWT_SECRET=[Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(48))}
$env:DB_URL="jdbc:mysql://$($config.Host):$($config.Port)/$($report.database)"
$env:DOCUMENT_STORAGE_ROOT=Join-Path $root 'documents'
$env:DOCUMENT_WORKER_ENABLED='false'
$env:APP_EXPENSES_REMINDERS_ENABLED='false'
$env:SPRING_PROFILES_ACTIVE='dev'
$env:SERVER_PORT='8081'
$env:SERVER_ADDRESS='127.0.0.1'
$backend=Join-Path (Split-Path $PSScriptRoot) 'ledgerpilot-backend'
$gradle=Get-LedgerGradle $backend -UseCachedGradle:$UseCachedGradle
Push-Location -LiteralPath $backend
try{& $gradle --console=plain bootRun;if($LASTEXITCODE -ne 0){throw 'Recovery application startup failed.'}}finally{Pop-Location}
