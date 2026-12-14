param([switch]$UseCachedGradle,[switch]$SkipBuild)
$ErrorActionPreference='Stop'
$failures=@()
if(!$SkipBuild){try{& "$PSScriptRoot/release-check.ps1" -UseCachedGradle:$UseCachedGradle}catch{$failures+='LOCAL_RELEASE_CHECK_FAILED'}}
try{& "$PSScriptRoot/check-mysql-network.ps1"|Out-Null}catch{$failures+='MYSQL_NETWORK_RESTRICTION_PENDING'}
try{
    $ocr=Invoke-RestMethod 'http://127.0.0.1:8000/health' -TimeoutSec 5
    if($ocr.status -ne 'UP' -or !$ocr.workerResourceContainment){$failures+='OCR_RESOURCE_CONTAINMENT_UNAVAILABLE'}
    if(!$ocr.workerIdentityIsolation){$failures+='OCR_IDENTITY_ISOLATION_PENDING'}
    if(!$ocr.workerNetworkIsolation){$failures+='OCR_EGRESS_ISOLATION_PENDING'}
}catch{$failures+='OCR_CONTAINMENT_EVIDENCE_UNAVAILABLE'}
$report=@{at=[DateTime]::UtcNow.ToString('o');passed=$failures.Count -eq 0;buildChecked=!$SkipBuild;findings=$failures;scope='Local technical checks only; independent infrastructure/legal/security acceptance remains separate'}
$path="$PSScriptRoot/../ops-artifacts/local-launch-check.json"
$report|ConvertTo-Json|Set-Content -LiteralPath $path
$report|ConvertTo-Json
if($failures.Count){throw 'Local launch gate remains blocked; consult the recorded findings. No deployment was attempted.'}
