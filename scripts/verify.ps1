param([switch]$UseCachedGradle)
. "$PSScriptRoot\tooling.ps1"
Initialize-LedgerJava
$repoPath = Split-Path $PSScriptRoot
$backendPath = Join-Path $repoPath 'ledgerpilot-backend'
$gradleCommand = Get-LedgerGradle $backendPath -UseCachedGradle:$UseCachedGradle
if ($env:LEDGERPILOT_TEST_DB_URL -and $env:LEDGERPILOT_TEST_DB_URL -notmatch '/ledgerpilot_test(?:\?|$)') {
    throw 'Integration tests must use the dedicated ledgerpilot_test database.'
}
Push-Location -LiteralPath $backendPath
try { & $gradleCommand --console=plain test --rerun-tasks; if ($LASTEXITCODE -ne 0) { throw 'Backend checks failed.' } }
finally { Pop-Location }
Push-Location -LiteralPath (Join-Path $repoPath 'ledgerpilot-frontend')
try {
    & npm.cmd run lint; if ($LASTEXITCODE -ne 0) { throw 'Frontend lint failed.' }
    & npm.cmd run build; if ($LASTEXITCODE -ne 0) { throw 'Frontend build failed.' }
} finally { Pop-Location }
Write-Output 'Backend and frontend checks passed; checking local OCR.'

$servicePath=Join-Path $repoPath 'ledgerpilot-ai-service'
$python=Join-Path $servicePath '.venv\Scripts\python.exe'
if(-not(Test-Path -LiteralPath $python)){throw 'Install the local OCR development requirements in its .venv before running the complete verification suite.'}
Push-Location -LiteralPath $servicePath
try{
    & $python -m pytest tests -q
    if($LASTEXITCODE -ne 0){throw 'Local OCR tests failed.'}
    & $python -m pip check
    if($LASTEXITCODE -ne 0){throw 'Local OCR dependencies are inconsistent.'}
}finally{Pop-Location}
Write-Output 'LedgerPilot backend, frontend, and local OCR verification passed.'
