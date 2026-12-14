param([string]$ConfigPath="$PSScriptRoot/../ledgerpilot-backend/.env",[string]$MySqlBin='C:/Program Files/MySQL/MySQL Server 8.0/bin',[string]$ReportPath="$PSScriptRoot/../ops-artifacts/mysql-network.json")
. "$PSScriptRoot/operations.ps1"
. "$PSScriptRoot/mysql-network.ps1"
$config=Get-OpsConfig $ConfigPath
$values=(Invoke-LocalMysql $config $MySqlBin $config.Database 'SELECT @@port,@@bind_address,@@mysqlx_port,@@mysqlx_bind_address;').Trim() -split "`t"
if($values.Count -ne 4 -or $values[0] -ne $config.Port){throw 'MySQL endpoint identity mismatch.'}
$primary=@(Get-NetTCPConnection -LocalPort ([int]$values[0]) -State Listen -ErrorAction Stop)
$pids=@($primary.OwningProcess|Select-Object -Unique)
if($pids.Count -ne 1){throw 'Ambiguous MySQL listener owner.'}
$listeners=@(Get-NetTCPConnection -State Listen -OwningProcess $pids[0] -ErrorAction Stop)
$findings=@()
try{Assert-LocalMysqlListeners $listeners}catch{$findings+='NON_LOOPBACK_MYSQL_LISTENER'}
foreach($binding in @($values[1],$values[3])){foreach($address in ($binding -split ',')){if(!(Test-LoopbackAddress $address.Trim())){$findings+='NON_LOOPBACK_MYSQL_BINDING'}}}
$report=[ordered]@{at=[DateTime]::UtcNow.ToString('o');passed=$findings.Count -eq 0;bindings=@{classic=$values[1];xProtocol=$values[3]};listeners=@($listeners|Select-Object LocalAddress,LocalPort);findings=@($findings|Select-Object -Unique)}
[IO.Directory]::CreateDirectory((Split-Path ([IO.Path]::GetFullPath($ReportPath))))|Out-Null
Protect-OpsPath (Split-Path ([IO.Path]::GetFullPath($ReportPath)))
$report|ConvertTo-Json -Depth 5|Set-Content -LiteralPath $ReportPath
[pscustomobject]$report
if(!$report.passed){throw 'MySQL network launch gate failed. Both classic and X Protocol must be loopback-only; see the local administrator fix.'}
