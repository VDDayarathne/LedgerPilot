$ErrorActionPreference='Stop'
$repoPath=Split-Path $PSScriptRoot
$servicePath=Join-Path $repoPath 'ledgerpilot-ai-service'
$configPath=Join-Path $repoPath 'ledgerpilot-backend\.env'
if(-not(Test-Path -LiteralPath $configPath)){throw 'Configure ledgerpilot-backend/.env with AI_SERVICE_SHARED_SECRET first.'}
$config=Get-Content -LiteralPath $configPath | ConvertFrom-StringData
if(-not $config.AI_SERVICE_SHARED_SECRET){throw 'AI_SERVICE_SHARED_SECRET is missing from the ignored backend .env.'}
$env:AI_SERVICE_SHARED_SECRET=$config.AI_SERVICE_SHARED_SECRET
if($config.DOCUMENT_SCANNER_PATH){$env:DOCUMENT_SCANNER_PATH=$config.DOCUMENT_SCANNER_PATH}
if($config.PDFTOPPM_PATH){$env:PDFTOPPM_PATH=$config.PDFTOPPM_PATH}
$python=Join-Path $servicePath '.venv\Scripts\python.exe'
if(-not(Test-Path -LiteralPath $python)){throw 'Create the OCR .venv and install requirements.txt first; see ledgerpilot-ai-service/README.md.'}
Push-Location -LiteralPath $servicePath
try{& $python -m uvicorn ledgerpilot_ocr.app:app --host 127.0.0.1 --port 8000 --no-access-log; if($LASTEXITCODE -ne 0){throw 'Local OCR startup failed.'}}
finally{Pop-Location}
