# Deliberately Windows PowerShell 5.1 compatible; do not load the crypto helpers here.
param([switch]$Diagnose,[string]$RuntimeConfigPath="$PSScriptRoot/powershell-runtime.local",[string]$LogPath="$PSScriptRoot/harden-mysql-last-run.log")
$ErrorActionPreference='Stop'
$log=$LogPath
function Write-BootstrapStage([string]$Stage){[IO.File]::AppendAllText($log,([DateTime]::UtcNow.ToString('o')+' PID='+$PID+' '+$Stage+[Environment]::NewLine))}
function Get-BootstrapHash([string]$Path){
    $algorithm=[Security.Cryptography.SHA256]::Create();$stream=[IO.File]::OpenRead($Path)
    try{return [BitConverter]::ToString($algorithm.ComputeHash($stream)).Replace('-','')}finally{$stream.Dispose();$algorithm.Dispose()}
}
try{
    Write-BootstrapStage ('BOOTSTRAP_STARTED PS='+$PSVersionTable.PSVersion.ToString())
    $administrator=([Security.Principal.WindowsPrincipal]::new([Security.Principal.WindowsIdentity]::GetCurrent())).IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)
    Write-BootstrapStage ('WINDOWS_ADMINISTRATOR='+$administrator)
    Import-Module (Join-Path $PSHOME 'Modules/Microsoft.PowerShell.Security/Microsoft.PowerShell.Security.psd1') -ErrorAction Stop
    $candidates=@()
    if(Test-Path -LiteralPath $RuntimeConfigPath){
        $local=Get-Content -LiteralPath $RuntimeConfigPath -Raw|ConvertFrom-Json
        $candidates+=@{Path=$local.path;Hash=$local.sha256}
    }
    $candidates+=@{Path=(Join-Path $env:ProgramFiles 'PowerShell/7/pwsh.exe');Hash=$null}
    $candidates+=@{Path=(Join-Path $env:USERPROFILE '.cache/codex-runtimes/codex-primary-runtime/dependencies/native/powershell/pwsh.exe');Hash=$null}
    $selected=$null
    foreach($candidate in $candidates){
        if(!(Test-Path -LiteralPath $candidate.Path -PathType Leaf)){continue}
        if([IO.Path]::GetFileName($candidate.Path) -ine 'pwsh.exe'){continue}
        if($candidate.Hash -and (Get-BootstrapHash $candidate.Path) -ne $candidate.Hash){Write-BootstrapStage 'RUNTIME_HASH_MISMATCH';continue}
        $signature=Get-AuthenticodeSignature -LiteralPath $candidate.Path
        if($signature.Status -ne 'Valid' -or !$signature.SignerCertificate -or $signature.SignerCertificate.Subject -notmatch 'O=Microsoft Corporation(?:,|$)'){Write-BootstrapStage 'RUNTIME_SIGNATURE_REJECTED';continue}
        $versionText=& $candidate.Path -NoProfile -Command '$PSVersionTable.PSVersion.ToString()'
        if($LASTEXITCODE -ne 0){Write-BootstrapStage 'RUNTIME_PROBE_FAILED';continue}
        $version=$null
        if(![Version]::TryParse(($versionText|Out-String).Trim(),[ref]$version) -or $version -lt [Version]'7.4'){Write-BootstrapStage 'RUNTIME_TOO_OLD';continue}
        $selected=$candidate.Path;Write-BootstrapStage ('RUNTIME_SELECTED PS='+$version);break
    }
    if(!$selected){throw 'No trusted PowerShell 7.4+ runtime was found. See the diagnostic log; no configuration was changed.'}
    if($Diagnose){Write-BootstrapStage 'DIAGNOSTIC_ONLY_COMPLETE';Write-Output ('Diagnostic only; Windows administrator='+$administrator+'; trusted PowerShell found. No change applied.');exit 0}
    if(!$administrator){throw 'This is not a Windows Administrator token. Right-click harden-mysql-local.cmd and choose Run as administrator. MySQL root login is different.'}
    $stream=[IO.File]::OpenRead((Join-Path $PSScriptRoot '../ledgerpilot-backend/.env'));$stream.Dispose()
    Write-BootstrapStage 'APPLICATION_CONFIG_READABLE'
    Write-BootstrapStage 'ENTERING_HARDENING_SCRIPT'
    & $selected -NoProfile -File (Join-Path $PSScriptRoot 'harden-mysql-local.ps1') -Apply -StopLedgerPilot
    $result=$LASTEXITCODE
    Write-BootstrapStage ('HARDENING_EXIT='+$result)
    exit $result
}catch{
    Write-BootstrapStage ('BOOTSTRAP_FAILED TYPE='+$_.Exception.GetType().Name)
    Write-Error $_.Exception.Message -ErrorAction Continue
    exit 1
}
