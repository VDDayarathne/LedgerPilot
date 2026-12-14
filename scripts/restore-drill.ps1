param([Parameter(Mandatory)][string]$BackupPath,[Parameter(Mandatory)][switch]$DisposableTarget,[string]$TargetDatabase='ledgerpilot_test',[string]$ConfigPath="$PSScriptRoot/../ledgerpilot-backend/.env",[string]$MySqlBin='C:/Program Files/MySQL/MySQL Server 8.0/bin',[string]$KeyPath="$PSScriptRoot/../ops-artifacts/keys/backup.key",[string]$RecoveryRoot="$PSScriptRoot/../ops-artifacts/recovery")
. "$PSScriptRoot/operations.ps1"
if(!$DisposableTarget -or $TargetDatabase -notmatch '^ledgerpilot_(test|recovery_[a-z0-9_]+)$'){throw 'Only explicitly disposable isolated test/recovery schemas can be restored.'}
Assert-Quiesced 8080
Assert-Quiesced 8081
$config=Get-OpsConfig $ConfigPath
if($TargetDatabase -eq $config.Database){throw 'Restoring over the application database is forbidden.'}
$key=Get-BackupKey $KeyPath
$backup=Read-OpsBundle $BackupPath $key # Authenticate all contents before touching any target.
$started=[DateTime]::UtcNow
$root=Join-Path ([IO.Path]::GetFullPath($RecoveryRoot)) ([Guid]::NewGuid().ToString('N'))
[IO.Directory]::CreateDirectory($root)|Out-Null;Protect-OpsPath $root
# Preserve the disposable target too: recovery drills do not discard its previous state.
$baselineConfig=@{Host=$config.Host;Port=$config.Port;Database=$TargetDatabase;Values=$config.Values}
$baselineSql=Invoke-LocalMysql $config $MySqlBin $TargetDatabase '' -Dump
[IO.File]::WriteAllBytes((Join-Path $root 'prior-test-state.lpbackup'),(Protect-Bundle ([Text.Encoding]::UTF8.GetBytes($baselineSql)) $key))
$sql=[Text.Encoding]::UTF8.GetString($backup.Files['database.sql'])
if($backup.Manifest.charset -notmatch '^[a-z0-9_]+$' -or $backup.Manifest.collation -notmatch '^[a-z0-9_]+$'){throw 'Invalid database encoding metadata.'}
# Dumps are generated without CREATE DATABASE/USE; reject unexpected database routing.
if($sql -match '(?im)^\s*(CREATE\s+DATABASE|USE\s+|DROP\s+DATABASE)'){throw 'Cross-database SQL in backup is forbidden.'}
Invoke-LocalMysql $config $MySqlBin $TargetDatabase "ALTER DATABASE $TargetDatabase CHARACTER SET $($backup.Manifest.charset) COLLATE $($backup.Manifest.collation);"|Out-Null
$tables=(Invoke-LocalMysql $config $MySqlBin $TargetDatabase "SELECT TABLE_NAME FROM information_schema.tables WHERE TABLE_SCHEMA='$TargetDatabase' AND TABLE_TYPE='BASE TABLE';").Trim() -split '\r?\n'
$clear='SET FOREIGN_KEY_CHECKS=0;'
foreach($table in $tables){if(!$table){continue};if($table -notmatch '^[A-Za-z0-9_]+$'){throw 'Unexpected target table name; refusing automatic test reset.'};$clear+='DROP TABLE `'+$TargetDatabase+'`.`'+$table+'`;'}
$clear+='SET FOREIGN_KEY_CHECKS=1;'
Invoke-LocalMysql $config $MySqlBin $TargetDatabase $clear|Out-Null
Invoke-LocalMysql $config $MySqlBin $TargetDatabase $sql|Out-Null
$roundtrip=Invoke-LocalMysql $config $MySqlBin $TargetDatabase '' -Dump
if((Get-CanonicalDumpHash $sql) -ne (Get-CanonicalDumpHash $roundtrip)){throw 'Restored database differs from the deterministic snapshot.'}
foreach($entry in $backup.Files.GetEnumerator()){
    if($entry.Key.StartsWith('documents/')){$path=Join-Path $root $entry.Key;[IO.Directory]::CreateDirectory((Split-Path $path))|Out-Null;[IO.File]::WriteAllBytes($path,$entry.Value);if((Get-OpsHash ([IO.File]::ReadAllBytes($path))) -ne (Get-OpsHash $entry.Value)){throw 'Recovered object differs.'}}
}
$secretsPath=Join-Path $root 'recovery-secrets.json';[IO.File]::WriteAllBytes($secretsPath,$backup.Files['recovery-secrets.json']);Protect-OpsPath $secretsPath
# Restored sessions are never reusable, even on an isolated clone.
Invoke-LocalMysql $config $MySqlBin $TargetDatabase 'UPDATE refresh_sessions SET revoked_at=UTC_TIMESTAMP(6) WHERE revoked_at IS NULL;'|Out-Null
$report=[ordered]@{database=$TargetDatabase;recoveryRoot=$root;databaseCanonicalDumpMatches=$true;allObjectHashesMatch=$true;restoredSessionsRevoked=$true;elapsedSeconds=([DateTime]::UtcNow-$started).TotalSeconds;backupCreatedAt=$backup.Manifest.createdAt;verifiedAt=[DateTime]::UtcNow.ToString('o')}
$report|ConvertTo-Json|Set-Content -LiteralPath (Join-Path $root 'drill-report.json')
[pscustomobject]$report
