param([Parameter(Mandatory)][string]$RecoveryRoot)
$ErrorActionPreference='Stop'
$root=(Resolve-Path -LiteralPath $RecoveryRoot).Path
$base='http://127.0.0.1:8081/api/v1'
$session=Invoke-RestMethod "$base/auth/login" -Method Post -ContentType 'application/json' -Body (@{email='finance-review@ledgerpilot.example.test';password='Local review only! 2026'}|ConvertTo-Json)
$oldToken=$session.accessToken
$listener=Get-NetTCPConnection -LocalPort 8081 -State Listen
$clonePid=@($listener.OwningProcess|Select-Object -Unique)
if($clonePid.Count -ne 1 -or (Get-Process -Id $clonePid[0]).ProcessName -ne 'java'){throw 'Expected isolated recovery Java listener is missing.'}
if(Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue){throw 'Stop the ordinary backend during the isolated rotation drill.'}
Stop-Process -Id $clonePid[0]
$pwsh=(Get-Process -Id $PID).Path
$script=Join-Path $PSScriptRoot 'start-recovery.ps1'
# Explicit quoting is for Start-Process argument serialization; only known local paths are used.
foreach($path in @($root,$script)){if($path.Contains('"')){throw 'Unsupported quote in local path.'}}
$arguments='-NoProfile -File "'+$script+'" -RecoveryRoot "'+$root+'" -UseCachedGradle -RotateSigningKey'
Start-Process -FilePath $pwsh -ArgumentList $arguments -WindowStyle Hidden -RedirectStandardOutput (Join-Path $root 'rotation-startup.log') -RedirectStandardError (Join-Path $root 'rotation-startup-error.log')|Out-Null
$up=$false
for($i=0;$i -lt 90;$i++){
    try{if((Invoke-RestMethod 'http://127.0.0.1:8081/actuator/health/readiness' -TimeoutSec 2).status -eq 'UP'){$up=$true;break}}catch{}
    Start-Sleep -Seconds 1
}
if(!$up){throw 'Rotated recovery app did not become ready.'}
$status=0
try{Invoke-RestMethod "$base/auth/me" -Headers @{Authorization="Bearer $oldToken"}|Out-Null}catch{$status=[int]$_.Exception.Response.StatusCode}
if($status -ne 401){throw 'Pre-rotation access token was not rejected.'}
& "$PSScriptRoot/verify-recovery.ps1" -RecoveryRoot $root|Out-Null
$report=@{oldAccessTokenRejected=$true;newLoginAndFinancialRecoveryPassed=$true;at=[DateTime]::UtcNow.ToString('o')}
$report|ConvertTo-Json|Set-Content -LiteralPath (Join-Path $root 'key-rotation-report.json')
$report|ConvertTo-Json
