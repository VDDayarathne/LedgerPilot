. "$PSScriptRoot/mysql-network.ps1"
function Assert-Rejected([scriptblock]$Action){$failed=$false;try{& $Action|Out-Null}catch{$failed=$true};if(!$failed){throw 'Unsafe network configuration was accepted.'}}
$source="[client]`nport=3308`n[mysqld]`nport=3308`nbind_address=*`nmysqlx-bind-address=::`n[mysql]`nprompt=local`n"
$converted=ConvertTo-LoopbackMysqlConfig $source
if($converted -notmatch 'bind-address=127.0.0.1' -or $converted -notmatch 'mysqlx-bind-address=127.0.0.1' -or $converted -notmatch '\[client\]\r\nport=3308' -or $converted -notmatch '\[mysql\]\r\nprompt=local'){throw 'Option transformation lost unrelated settings.'}
if($converted -ne (ConvertTo-LoopbackMysqlConfig $converted)){throw 'Transformation is not idempotent.'}
Assert-Rejected {ConvertTo-LoopbackMysqlConfig '[client]'}
Assert-Rejected {ConvertTo-LoopbackMysqlConfig "[mysqld]`n[mysqld]"}
Assert-Rejected {ConvertTo-LoopbackMysqlConfig "!include hidden.ini`n[mysqld]"}
foreach($address in @('0.0.0.0','::','192.168.1.4','*','localhost','')){Assert-Rejected {Assert-LocalMysqlListeners @(@{LocalAddress=$address})}}
Assert-Rejected {Assert-LocalMysqlListeners @()}
Assert-LocalMysqlListeners @(@{LocalAddress='127.0.0.1'},@{LocalAddress='::1'})
$admin=ConvertTo-LoopbackMysqlConfig "[mysqld]`nadmin_address=0.0.0.0"
if($admin -notmatch 'admin-address=127.0.0.1'){throw 'Admin interface is not restricted.'}
$disabled=ConvertTo-LoopbackMysqlConfig "[mysqld]`nadmin_address= `n"
if($disabled -match 'admin-address=127.0.0.1'){throw 'Disabled admin interface was enabled.'}
[pscustomobject]@{Checks=15;Result='PASS';Scope='Both protocols, active/disabled admin bindings, section preservation, idempotency, includes/duplicates, wildcard/LAN/empty evidence rejection'}
