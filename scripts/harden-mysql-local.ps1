param([switch]$Apply,[switch]$StopLedgerPilot,[string]$OptionFile='C:/ProgramData/MySQL/MySQL Server 8.0/my.ini',[string]$ServiceName='MySQL80',[string]$MySqlBin='C:/Program Files/MySQL/MySQL Server 8.0/bin',[string]$BackupPath,[string]$KeyPath="$PSScriptRoot/../ops-artifacts/keys/backup.key")
if($PSVersionTable.PSVersion -lt [Version]'7.4'){throw 'PowerShell 7.4 or newer is required. Windows PowerShell 5.1 cannot run the cryptography/ACL tools. Use harden-mysql-local.cmd in an Administrator window instead.'}
. "$PSScriptRoot/operations.ps1"
. "$PSScriptRoot/mysql-network.ps1"
$path=(Resolve-Path -LiteralPath $OptionFile).Path
$reviewHash=Get-OpsHash ([IO.File]::ReadAllBytes($path))
$original=[IO.File]::ReadAllText($path)
if($reviewHash -ne (Get-OpsHash ([IO.File]::ReadAllBytes($path)))){throw 'Option file changed while loading it.'}
$candidate=ConvertTo-LoopbackMysqlConfig $original
$folder=Join-Path "$PSScriptRoot/../ops-artifacts" ('mysql-hardening-'+[Guid]::NewGuid().ToString('N'))
[IO.Directory]::CreateDirectory([IO.Path]::GetFullPath($folder))|Out-Null;Protect-OpsPath $folder
$candidatePath=Join-Path $folder 'my.ini.candidate'
[IO.File]::WriteAllText($candidatePath,$candidate)
$validationData=Join-Path $folder 'validation-data';[IO.Directory]::CreateDirectory($validationData)|Out-Null
# Validate with the installed server parser, no data initialization or actual listener.
& (Join-Path $MySqlBin 'mysqld.exe') "--defaults-file=$([IO.Path]::GetFullPath($candidatePath))" "--datadir=$([IO.Path]::GetFullPath($validationData))" --log-error=stderr --validate-config
if($LASTEXITCODE -ne 0){throw 'MySQL rejected the candidate. No installed option file was changed.'}
if(!$Apply){[pscustomobject]@{Mode='Review only';Candidate=[IO.Path]::GetFullPath($candidatePath);ParserValidated=$true;InstalledConfigurationChanged=$false};return}
$identity=[Security.Principal.WindowsIdentity]::GetCurrent()
if(!([Security.Principal.WindowsPrincipal]::new($identity)).IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)){throw 'Windows administrator privileges are required to write the installed option file and restart MySQL80. No elevation is attempted.'}
if($ServiceName -notmatch '^[A-Za-z0-9_-]+$'){throw 'Invalid service name.'}
$service=Get-CimInstance Win32_Service -Filter "Name='$ServiceName'"
if(!$service -or !$service.PathName.Contains($path) -or $service.PathName -notmatch 'mysqld\.exe'){throw 'Service/option-file identity mismatch; refusing to restart an unrelated service.'}
if($StopLedgerPilot){
    Assert-Quiesced 8081
    $listeners=@(Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue)
    if($listeners.Count){
        $owners=@($listeners.OwningProcess|Select-Object -Unique)
        if($owners.Count -ne 1){throw 'Ambiguous application listener.'}
        $process=Get-CimInstance Win32_Process -Filter "ProcessId=$($owners[0])"
        $backend=[IO.Path]::GetFullPath("$PSScriptRoot/../ledgerpilot-backend")
        if($process.Name -ne 'java.exe' -or !$process.CommandLine -or !$process.CommandLine.Contains($backend) -or $process.CommandLine -notmatch 'LedgerpilotBackendApplication'){throw 'Port 8080 is not the verified LedgerPilot backend; refusing to stop it.'}
        Stop-Process -Id $owners[0] -ErrorAction Stop
        for($i=0;$i -lt 20;$i++){if(!(Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue)){break};Start-Sleep -Milliseconds 250}
    }
    Assert-Quiesced 8080
    $snapshot=& "$PSScriptRoot/backup-local.ps1" -MySqlBin $MySqlBin -KeyPath $KeyPath
    $BackupPath=$snapshot.Backup
}
if(!$BackupPath){throw 'A verified encrypted application backup is required before applying the network change.'}
$verified=Read-OpsBundle $BackupPath (Get-BackupKey $KeyPath)
$config=Get-OpsConfig "$PSScriptRoot/../ledgerpilot-backend/.env"
if($verified.Manifest.database -ne $config.Database){throw 'Backup belongs to another database.'}
Assert-Quiesced 8080;Assert-Quiesced 8081
$before=$reviewHash
$saved=Join-Path $folder 'my.ini.before';[IO.File]::Copy($path,$saved,$false)
$changed=$false
try{
    if((Get-OpsHash ([IO.File]::ReadAllBytes($path))) -ne $before){throw 'Configuration changed during review.'}
    Stop-Service -Name $ServiceName -ErrorAction Stop
    $changed=$true;[IO.File]::WriteAllText($path,$candidate)
    Start-Service -Name $ServiceName -ErrorAction Stop
    $ready=$false
    for($i=0;$i -lt 60;$i++){try{Invoke-LocalMysql $config $MySqlBin $config.Database 'SELECT 1;'|Out-Null;$ready=$true;break}catch{Start-Sleep -Seconds 1}}
    if(!$ready){throw 'MySQL did not become ready.'}
    & "$PSScriptRoot/check-mysql-network.ps1" -MySqlBin $MySqlBin|Out-Null
    [pscustomobject]@{Applied=$true;ClassicAndXProtocolLoopback=$true;OriginalConfiguration=$saved;Candidate=$candidatePath}
}catch{
    if($changed){Stop-Service -Name $ServiceName -ErrorAction SilentlyContinue;[IO.File]::Copy($saved,$path,$true);Start-Service -Name $ServiceName -ErrorAction Continue}
    throw 'Network hardening failed; the original option file was restored when modification had begun. Recheck the service and listener report before proceeding.'
}
