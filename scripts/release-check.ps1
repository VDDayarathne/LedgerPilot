param([switch]$UseCachedGradle,[switch]$Offline)
$ErrorActionPreference='Stop'
& "$PSScriptRoot/check-secrets.ps1"
& "$PSScriptRoot/test-operations.ps1"
& "$PSScriptRoot/test-mysql-network.ps1"
& "$PSScriptRoot/test-mysql-bootstrap.ps1"
& "$PSScriptRoot/verify.ps1" -UseCachedGradle:$UseCachedGradle
. "$PSScriptRoot/tooling.ps1"
$repo=Split-Path $PSScriptRoot
$gradle=Get-LedgerGradle (Join-Path $repo 'ledgerpilot-backend') -UseCachedGradle:$UseCachedGradle
Push-Location (Join-Path $repo 'ledgerpilot-backend')
try{& $gradle --console=plain dependencyInventory;if($LASTEXITCODE -ne 0){throw 'Dependency inventory failed.'}}finally{Pop-Location}
if(!$Offline){
    & (Join-Path $repo 'ledgerpilot-ai-service/.venv/Scripts/python.exe') "$PSScriptRoot/audit-dependencies.py"
    if($LASTEXITCODE -ne 0){throw 'Dependency advisory gate failed or could not be reached.'}
    Push-Location (Join-Path $repo 'ledgerpilot-frontend')
    try{& npm.cmd audit --audit-level=moderate;if($LASTEXITCODE -ne 0){throw 'Frontend advisory gate failed.'}}finally{Pop-Location}
}else{Write-Warning 'Offline verification skips current advisory lookups; this is not a release security pass.'}
Write-Output 'Application release checks passed. Run launch-check.ps1 for local MySQL network restrictions. Deployment, legal retention decisions and external security review remain separate launch gates.'
