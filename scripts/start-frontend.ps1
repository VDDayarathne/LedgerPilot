$ErrorActionPreference = 'Stop'
$frontendPath = Join-Path (Split-Path $PSScriptRoot) 'ledgerpilot-frontend'
Push-Location -LiteralPath $frontendPath
try {
    if (-not (Test-Path -LiteralPath 'node_modules')) { & npm.cmd ci; if ($LASTEXITCODE -ne 0) { throw 'Dependency installation failed.' } }
    & npm.cmd run dev -- --host 127.0.0.1 --strictPort
    if ($LASTEXITCODE -ne 0) { throw 'Frontend startup failed. Check whether port 5173 is already in use.' }
} finally { Pop-Location }
