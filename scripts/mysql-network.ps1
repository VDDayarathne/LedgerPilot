Set-StrictMode -Version Latest
$ErrorActionPreference='Stop'
function ConvertTo-LoopbackMysqlConfig([string]$Text) {
    if($Text -match '(?im)^\s*!include'){throw 'Review included MySQL option files before automatic hardening.'}
    $lines=$Text -split '\r?\n';$result=[Collections.Generic.List[string]]::new();$server=$false;$seen=$false
    foreach($line in $lines){
        if($line -match '^\s*\[([^\]]+)\]\s*(?:[#;].*)?$'){
            if($server){$result.Add('bind-address=127.0.0.1');$result.Add('mysqlx-bind-address=127.0.0.1')}
            $server=$Matches[1] -ieq 'mysqld'
            if($server){if($seen){throw 'Multiple mysqld sections require manual review.'};$seen=$true}
        }
        if($server -and $line -match '^\s*(?:loose[-_])?(bind[-_]address|mysqlx[-_]bind[-_]address)\s*='){continue}
        if($server -and $line -match '^\s*admin[-_]address\s*=\s*(.*)$'){
            if($Matches[1].Trim() -match '^(?:""|\x27\x27)?\s*(?:[#;].*)?$'){$result.Add($line)}else{$result.Add('admin-address=127.0.0.1')}
            continue
        }
        $result.Add($line)
    }
    if(!$seen){throw 'A mysqld option section is required.'}
    if($server){$result.Add('bind-address=127.0.0.1');$result.Add('mysqlx-bind-address=127.0.0.1')}
    return ($result -join "`r`n")
}
function Test-LoopbackAddress([string]$Address){
    $parsed=$null
    return [Net.IPAddress]::TryParse($Address,[ref]$parsed) -and [Net.IPAddress]::IsLoopback($parsed)
}
function Assert-LocalMysqlListeners($Listeners){
    if(@($Listeners).Count -eq 0){throw 'No MySQL listener evidence is available.'}
    foreach($listener in $Listeners){if(!(Test-LoopbackAddress $listener.LocalAddress)){throw 'MySQL has a non-loopback listener.'}}
}
