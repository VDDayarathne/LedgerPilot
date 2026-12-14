. "$PSScriptRoot/operations.ps1"
$folder=Join-Path "$PSScriptRoot/../ops-artifacts" ('bootstrap-test-'+[Guid]::NewGuid().ToString('N'))
[IO.Directory]::CreateDirectory([IO.Path]::GetFullPath($folder))|Out-Null;Protect-OpsPath $folder
$runtime=(Get-Process -Id $PID).Path
$good=Join-Path $folder 'runtime-good.json';$bad=Join-Path $folder 'runtime-bad.json'
@{path=$runtime;sha256=(Get-FileHash -LiteralPath $runtime).Hash}|ConvertTo-Json|Set-Content -LiteralPath $good
@{path=$runtime;sha256=('0'*64)}|ConvertTo-Json|Set-Content -LiteralPath $bad
$installed='C:/ProgramData/MySQL/MySQL Server 8.0/my.ini'
$before=(Get-FileHash -LiteralPath $installed).Hash
$testLog=Join-Path $folder 'test-launcher.log'
function Invoke-BootstrapTest([string]$Config,[bool]$IsolatedProfile,[int]$Expected,[string]$Stage){
    $start=[Diagnostics.ProcessStartInfo]::new("$env:WINDIR/System32/WindowsPowerShell/v1.0/powershell.exe")
    $start.UseShellExecute=$false;$start.CreateNoWindow=$true;$start.RedirectStandardOutput=$true;$start.RedirectStandardError=$true
    foreach($arg in @('-NoProfile','-File',"$PSScriptRoot/mysql-admin-bootstrap.ps1",'-Diagnose','-RuntimeConfigPath',$Config,'-LogPath',$testLog)){$start.ArgumentList.Add($arg)}
    if($IsolatedProfile){$start.Environment['USERPROFILE']=$folder;$start.Environment['ProgramFiles']=$folder}
    $process=[Diagnostics.Process]::Start($start);$output=$process.StandardOutput.ReadToEndAsync();$errorOutput=$process.StandardError.ReadToEndAsync()
    if(!$process.WaitForExit(30000)){$process.Kill($true);throw 'Bootstrap test timeout.'}
    $output.GetAwaiter().GetResult()|Out-Null;$errorOutput.GetAwaiter().GetResult()|Out-Null
    if($process.ExitCode -ne $Expected){throw 'Bootstrap returned an unexpected exit code.'}
    if((Get-Content -LiteralPath $testLog -Raw) -notmatch $Stage){throw 'Bootstrap diagnostic stage missing.'}
}
Invoke-BootstrapTest $good $false 0 'DIAGNOSTIC_ONLY_COMPLETE'
Invoke-BootstrapTest $good $true 0 'DIAGNOSTIC_ONLY_COMPLETE'
Invoke-BootstrapTest (Join-Path $folder 'missing.json') $true 1 'BOOTSTRAP_FAILED'
Invoke-BootstrapTest $bad $true 1 'RUNTIME_HASH_MISMATCH'
if((Get-FileHash -LiteralPath $installed).Hash -ne $before){throw 'Diagnostic tests changed installed configuration.'}
[pscustomobject]@{Checks=4;Result='PASS';Scope='Windows PowerShell 5.1, alternate profile, missing runtime, tampered runtime hash; no installed change'}
