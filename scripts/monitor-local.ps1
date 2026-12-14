param([int]$Samples=10,[int]$IntervalSeconds=1,[string]$ApiUrl='http://127.0.0.1:8080',[string]$OcrUrl='http://127.0.0.1:8000',[string]$ReportPath="$PSScriptRoot/../ops-artifacts/monitor/latest.json")
$ErrorActionPreference='Stop'
if($Samples -lt 1 -or $Samples -gt 100 -or $IntervalSeconds -lt 0 -or $IntervalSeconds -gt 10){throw 'Use 1–100 samples and 0–10 seconds between samples.'}
foreach($url in @($ApiUrl,$OcrUrl)){if(([Uri]$url).Host -notin @('127.0.0.1','localhost','::1')){throw 'Local monitoring only.'}}
$samplesList=@();$alerts=@()
for($i=0;$i -lt $Samples;$i++){
    foreach($probe in @(@{name='backend-readiness';url="$ApiUrl/actuator/health/readiness"},@{name='ocr';url="$OcrUrl/health"})){
        $clock=[Diagnostics.Stopwatch]::StartNew();$up=$false
        try{$response=Invoke-RestMethod $probe.url -TimeoutSec 5;$up=$response.status -eq 'UP'}catch{}
        $clock.Stop();$samplesList+=@{service=$probe.name;up=$up;latencyMs=$clock.Elapsed.TotalMilliseconds}
        if(!$up){$alerts+="$($probe.name):NOT_READY"}
    }
    if($i -lt $Samples-1 -and $IntervalSeconds -gt 0){Start-Sleep -Seconds $IntervalSeconds}
}
$durations=@($samplesList|Where-Object service -eq 'backend-readiness'|ForEach-Object latencyMs|Sort-Object)
$p95=$durations[[Math]::Max(0,[Math]::Ceiling($durations.Count*0.95)-1)]
if($p95 -gt 1000){$alerts+='backend-readiness:P95_OVER_1000MS'}
$report=@{at=[DateTime]::UtcNow.ToString('o');samples=$samplesList;backendP95Ms=$p95;alerts=@($alerts|Select-Object -Unique);passed=$alerts.Count -eq 0}
[IO.Directory]::CreateDirectory((Split-Path ([IO.Path]::GetFullPath($ReportPath))))|Out-Null
$report|ConvertTo-Json -Depth 5|Set-Content -LiteralPath $ReportPath
$report|Select-Object at,backendP95Ms,alerts,passed
if(!$report.passed){throw 'Local health/SLO alert triggered; see the private local report.'}
