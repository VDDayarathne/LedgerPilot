# PowerShell 7/.NET only. No cloud, container, SQL credentials in arguments, or plaintext dump files.
Set-StrictMode -Version Latest
$ErrorActionPreference='Stop'
if(-not ('LedgerPilotBoundedReader' -as [type])){Add-Type -TypeDefinition @'
using System; using System.IO; using System.Text; using System.Threading.Tasks;
public static class LedgerPilotBoundedReader {
  public static async Task<string> Read(StreamReader reader, int limit) {
    var output = new StringBuilder(); var buffer = new char[8192]; int count;
    while ((count = await reader.ReadAsync(buffer, 0, buffer.Length)) > 0) {
      if (output.Length + count > limit) throw new IOException("MySQL output exceeds local backup limit.");
      output.Append(buffer, 0, count);
    }
    return output.ToString();
  }
}
'@}
function Get-OpsConfig([string]$Path) {
    $config=Get-Content -LiteralPath $Path -Raw | ConvertFrom-StringData
    if($config.DB_URL -notmatch '^jdbc:mysql://(localhost|127\.0\.0\.1):(\d+)/([a-zA-Z0-9_]+)(?:\?.*)?$'){throw 'Operations require an explicit local MySQL URL and port.'}
    @{Host=$Matches[1];Port=$Matches[2];Database=$Matches[3];Values=$config;Directory=(Split-Path (Resolve-Path -LiteralPath $Path).Path)}
}
function Protect-OpsPath([string]$Path) {
    if($IsWindows){
        $identity=[System.Security.Principal.WindowsIdentity]::GetCurrent().Name
        $item=Get-Item -LiteralPath $Path
        $acl=[IO.FileSystemAclExtensions]::GetAccessControl($item,[Security.AccessControl.AccessControlSections]::Access)
        $acl.SetAccessRuleProtection($true,$false)
        foreach($existing in $acl.GetAccessRules($true,$true,[Security.Principal.SecurityIdentifier])){$acl.RemoveAccessRuleSpecific($existing)}
        if(Test-Path -LiteralPath $Path -PathType Container){$rule=[System.Security.AccessControl.FileSystemAccessRule]::new($identity,'FullControl','ContainerInherit,ObjectInherit','None','Allow')}
        else{$rule=[System.Security.AccessControl.FileSystemAccessRule]::new($identity,'FullControl','Allow')}
        $acl.AddAccessRule($rule);[IO.FileSystemAclExtensions]::SetAccessControl($item,$acl)
    }else{& chmod 600 $Path;if($LASTEXITCODE -ne 0){throw 'Cannot restrict backup permissions.'}}
}
function Get-BackupKey([string]$Path,[switch]$Create) {
    if(!(Test-Path -LiteralPath $Path)){
        if(!$Create){throw 'Backup key is missing; recovery cannot proceed.'}
        $parent=Split-Path ([IO.Path]::GetFullPath($Path));[IO.Directory]::CreateDirectory($parent)|Out-Null;Protect-OpsPath $parent
        $key=[Security.Cryptography.RandomNumberGenerator]::GetBytes(32)
        [IO.File]::WriteAllText($Path,[Convert]::ToBase64String($key));Protect-OpsPath $Path
    }
    $key=[Convert]::FromBase64String([IO.File]::ReadAllText($Path).Trim())
    if($key.Length -ne 32){throw 'Backup key must contain 32 random base64-encoded bytes.'}
    return ,$key
}
function Invoke-LocalMysql($Config,[string]$BinDirectory,[string]$Database,[string]$Sql,[switch]$Dump) {
    if($Database -notmatch '^[a-zA-Z0-9_]+$'){throw 'Invalid database name.'}
    $exe=Join-Path $BinDirectory $(if($Dump){'mysqldump.exe'}else{'mysql.exe'})
    if(!(Test-Path -LiteralPath $exe)){throw 'Official installed MySQL command-line tools are required.'}
    $start=[Diagnostics.ProcessStartInfo]::new($exe);$start.UseShellExecute=$false;$start.CreateNoWindow=$true
    $start.RedirectStandardOutput=$true;$start.RedirectStandardError=$true;$start.RedirectStandardInput=$true
    # Child-only environment avoids credentials in the process command line and temporary option files.
    $start.Environment['MYSQL_PWD']=$Config.Values.DB_PASSWORD
    foreach($arg in @("--host=$($Config.Host)","--port=$($Config.Port)","--user=$($Config.Values.DB_USERNAME)")){$start.ArgumentList.Add($arg)}
    if($Dump){foreach($arg in @('--single-transaction','--skip-lock-tables','--no-tablespaces','--set-gtid-purged=OFF','--hex-blob','--skip-comments','--order-by-primary','--skip-dump-date')){$start.ArgumentList.Add($arg)}}
    else{foreach($arg in @('--batch','--skip-column-names','--binary-mode','--default-character-set=utf8mb4')){$start.ArgumentList.Add($arg)}}
    $start.ArgumentList.Add($Database)
    $process=[Diagnostics.Process]::Start($start)
    $output=[LedgerPilotBoundedReader]::Read($process.StandardOutput,128MB);$errors=[LedgerPilotBoundedReader]::Read($process.StandardError,1MB)
    if(!$Dump){$process.StandardInput.Write($Sql)};$process.StandardInput.Close()
    if(!$process.WaitForExit(120000)){ $process.Kill($true);throw 'MySQL operation timed out.' }
    $result=$output.GetAwaiter().GetResult();$message=$errors.GetAwaiter().GetResult()
    if($process.ExitCode -ne 0){throw 'MySQL operation failed. Check local database permissions and tool compatibility; credentials/output are intentionally suppressed.'}
    return $result
}
function Get-OpsHash([byte[]]$Bytes){[Convert]::ToHexString([Security.Cryptography.SHA256]::HashData($Bytes))}
function Get-CanonicalDumpHash([string]$Sql){
    # MySQL can add an explicit CHARACTER SET already implied by a column COLLATE on round-trip.
    # Normalize that redundant DDL spelling only; INSERT rows and all values stay byte-for-byte checked.
    $canonical=[regex]::Replace($Sql,'(?m)^(  `[^`]+` [^\r\n]*?) CHARACTER SET ([a-z0-9]+) COLLATE \2_', '$1 COLLATE $2_')
    Get-OpsHash ([Text.Encoding]::UTF8.GetBytes($canonical))
}
function Assert-Quiesced([int]$Port=8080){
    $client=[Net.Sockets.TcpClient]::new()
    try{if($client.ConnectAsync('127.0.0.1',$Port).Wait(500) -and $client.Connected){throw 'Stop the local backend before a consistent database/filesystem snapshot.'}}
    catch [AggregateException]{}finally{$client.Dispose()}
}
function Protect-Bundle([byte[]]$Plain,[byte[]]$Key){
    if($Plain.Length -gt 512MB){throw 'Local backup size exceeds 512 MiB; use a reviewed streaming backup solution.'}
    $nonce=[Security.Cryptography.RandomNumberGenerator]::GetBytes(12);$tag=[byte[]]::new(16);$cipher=[byte[]]::new($Plain.Length)
    $aes=[Security.Cryptography.AesGcm]::new($Key,16)
    try{$aes.Encrypt($nonce,$Plain,$cipher,$tag,[Text.Encoding]::UTF8.GetBytes('LedgerPilot backup v1'))}finally{$aes.Dispose()}
    $stream=[IO.MemoryStream]::new();$stream.Write([Text.Encoding]::ASCII.GetBytes('LPBK0001'));$stream.Write($nonce);$stream.Write($tag);$stream.Write($cipher);return ,$stream.ToArray()
}
function Unprotect-Bundle([byte[]]$Encrypted,[byte[]]$Key){
    if($Encrypted.Length -lt 36 -or $Encrypted.Length -gt 512MB+36 -or [Text.Encoding]::ASCII.GetString($Encrypted,0,8) -ne 'LPBK0001'){throw 'Invalid backup envelope.'}
    $plain=[byte[]]::new($Encrypted.Length-36);$aes=[Security.Cryptography.AesGcm]::new($Key,16)
    try{$aes.Decrypt($Encrypted[8..19],$Encrypted[36..($Encrypted.Length-1)],$Encrypted[20..35],$plain,[Text.Encoding]::UTF8.GetBytes('LedgerPilot backup v1'))}finally{$aes.Dispose()}
    return ,$plain
}
function New-OpsBundle($Config,[string]$BinDirectory,[string]$StorageRoot,[byte[]]$Key){
    if(!(Test-Path -LiteralPath $StorageRoot -PathType Container)){throw 'Document storage root is missing.'}
    $root=(Resolve-Path -LiteralPath $StorageRoot).Path
    if((Get-Item -LiteralPath $root).Attributes -band [IO.FileAttributes]::ReparsePoint){throw 'Symlink/reparse storage roots are forbidden.'}
    $sql=Invoke-LocalMysql $Config $BinDirectory $Config.Database '' -Dump
    $files=[ordered]@{'database.sql'=[Text.Encoding]::UTF8.GetBytes($sql)}
    $secrets=[ordered]@{}
    foreach($name in @('DOCUMENT_STORAGE_KEY','BANK_IMPORT_STORAGE_KEY','MFA_STORAGE_KEY','AUTH_JWT_SECRET','AI_SERVICE_SHARED_SECRET')){if($Config.Values.ContainsKey($name)){$secrets[$name]=$Config.Values[$name]}}
    $files['recovery-secrets.json']=[Text.Encoding]::UTF8.GetBytes(($secrets|ConvertTo-Json))
    $objects=Get-ChildItem -LiteralPath $root -Recurse -Force
    [long]$estimated=$files['database.sql'].Length
    foreach($file in $objects){if(!$file.PSIsContainer){$estimated+=$file.Length}}
    if($estimated -gt 256MB){throw 'Local uncompressed backup limit is 256 MiB; use reviewed streaming tools for larger data.'}
    foreach($file in $objects){
        if($file.Attributes -band [IO.FileAttributes]::ReparsePoint){throw 'Symlink/reparse points are forbidden in a backup source.'}
        if($file.PSIsContainer){continue}
        $relative=[IO.Path]::GetRelativePath($root,$file.FullName).Replace('\','/')
        if($relative -notmatch '^[a-f0-9-]{36}/[a-f0-9-]{36}\.bin$'){throw 'Unexpected file in document storage.'}
        if($file.Length -gt 10MB+28){throw 'Stored document exceeds its limit.'}
        $files['documents/'+$relative]=[IO.File]::ReadAllBytes($file.FullName)
    }
    $schema=(Invoke-LocalMysql $Config $BinDirectory $Config.Database "SELECT DEFAULT_CHARACTER_SET_NAME,DEFAULT_COLLATION_NAME FROM information_schema.schemata WHERE SCHEMA_NAME='$($Config.Database)';").Trim() -split "`t"
    $manifest=[ordered]@{version=1;createdAt=[DateTime]::UtcNow.ToString('o');database=$Config.Database;charset=$schema[0];collation=$schema[1];files=@()}
    foreach($entry in $files.GetEnumerator()){$manifest.files+=@{path=$entry.Key;sha256=(Get-OpsHash $entry.Value);bytes=$entry.Value.Length}}
    $files['manifest.json']=[Text.Encoding]::UTF8.GetBytes(($manifest|ConvertTo-Json -Depth 5))
    $memory=[IO.MemoryStream]::new();$zip=[IO.Compression.ZipArchive]::new($memory,[IO.Compression.ZipArchiveMode]::Create,$true)
    try{foreach($entry in $files.GetEnumerator()){$target=$zip.CreateEntry($entry.Key);$stream=$target.Open();try{$stream.Write($entry.Value)}finally{$stream.Dispose()}}}finally{$zip.Dispose()}
    return ,(Protect-Bundle $memory.ToArray() $Key)
}
function Read-OpsBundle([string]$Path,[byte[]]$Key){
    if((Get-Item -LiteralPath $Path).Length -gt 512MB+36){throw 'Backup size limit.'}
    $plain=Unprotect-Bundle ([IO.File]::ReadAllBytes($Path)) $Key
    $zip=[IO.Compression.ZipArchive]::new([IO.MemoryStream]::new($plain),[IO.Compression.ZipArchiveMode]::Read)
    $files=@{};[long]$total=0
    try{foreach($entry in $zip.Entries){
        if($entry.FullName -notmatch '^(database\.sql|recovery-secrets\.json|manifest\.json|documents/[a-f0-9-]{36}/[a-f0-9-]{36}\.bin)$' -or $files.ContainsKey($entry.FullName)){throw 'Unexpected or duplicate backup entry.'}
        $total+=$entry.Length;if($total -gt 512MB){throw 'Expanded backup size limit.'}
        $memory=[IO.MemoryStream]::new();$stream=$entry.Open();try{$stream.CopyTo($memory)}finally{$stream.Dispose()};$files[$entry.FullName]=$memory.ToArray()
    }}finally{$zip.Dispose()}
    foreach($required in @('database.sql','recovery-secrets.json','manifest.json')){if(!$files.ContainsKey($required)){throw 'Incomplete backup.'}}
    $manifest=[Text.Encoding]::UTF8.GetString($files['manifest.json'])|ConvertFrom-Json
    if($manifest.version -ne 1 -or $manifest.files.Count -ne $files.Count-1){throw 'Invalid manifest.'}
    foreach($item in $manifest.files){if(!$files.ContainsKey($item.path) -or (Get-OpsHash $files[$item.path]) -ne $item.sha256 -or $files[$item.path].Length -ne $item.bytes){throw 'Backup content integrity failed.'}}
    @{Manifest=$manifest;Files=$files}
}
