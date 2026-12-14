param([string]$ConfigPath="$PSScriptRoot/../ledgerpilot-backend/.env",[string]$MySqlBin='C:/Program Files/MySQL/MySQL Server 8.0/bin',[string]$Destination="$PSScriptRoot/../ops-artifacts/backups",[string]$KeyPath="$PSScriptRoot/../ops-artifacts/keys/backup.key",[int]$BackendPort=8080)
. "$PSScriptRoot/operations.ps1"
Assert-Quiesced $BackendPort
$config=Get-OpsConfig $ConfigPath
$root=if($config.Values.ContainsKey('DOCUMENT_STORAGE_ROOT')){$config.Values.DOCUMENT_STORAGE_ROOT}else{'./uploads/documents'}
if(![IO.Path]::IsPathRooted($root)){$root=Join-Path $config.Directory $root}
$key=Get-BackupKey $KeyPath -Create
[IO.Directory]::CreateDirectory([IO.Path]::GetFullPath($Destination))|Out-Null;Protect-OpsPath $Destination
$path=Join-Path $Destination ('ledgerpilot-'+[DateTime]::UtcNow.ToString('yyyyMMddTHHmmssfffZ')+'-'+[Guid]::NewGuid().ToString('N')+'.lpbackup')
$bundle=New-OpsBundle $config $MySqlBin $root $key
[IO.File]::WriteAllBytes($path,$bundle);Protect-OpsPath $path
$verified=Read-OpsBundle $path $key
[pscustomobject]@{Backup=[IO.Path]::GetFullPath($path);Sha256=(Get-OpsHash $bundle);Entries=$verified.Files.Count;Verified=$true}
