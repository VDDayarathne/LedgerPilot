. "$PSScriptRoot/operations.ps1"
$key=[Security.Cryptography.RandomNumberGenerator]::GetBytes(32)
$text=[Text.Encoding]::UTF8.GetBytes('Synthetic local recovery probe')
$encrypted=Protect-Bundle $text $key
$decoded=Unprotect-Bundle $encrypted $key
if((Get-OpsHash $text) -ne (Get-OpsHash $decoded)){throw 'Roundtrip mismatch'}
$checks=1
function Assert-Rejected([scriptblock]$Action){$rejected=$false;try{& $Action|Out-Null}catch{$rejected=$true};if(!$rejected){throw 'Unsafe input was accepted.'}}
Assert-Rejected {Unprotect-Bundle $encrypted ([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))};$checks++
$bad=$encrypted.Clone();$bad[37]=$bad[37] -bxor 1
Assert-Rejected {Unprotect-Bundle $bad $key};$checks++
Assert-Rejected {Unprotect-Bundle ([byte[]]::new(12)) $key};$checks++
$bad=$encrypted.Clone();$bad[0]=0
Assert-Rejected {Unprotect-Bundle $bad $key};$checks++
$root=Join-Path "$PSScriptRoot/../ops-artifacts" ('operations-test-'+[Guid]::NewGuid().ToString('N'))
[IO.Directory]::CreateDirectory($root)|Out-Null;Protect-OpsPath $root
$memory=[IO.MemoryStream]::new();$zip=[IO.Compression.ZipArchive]::new($memory,[IO.Compression.ZipArchiveMode]::Create,$true)
$entry=$zip.CreateEntry('../escape.txt');$stream=$entry.Open();$stream.Write($text);$stream.Dispose();$zip.Dispose()
$path=Join-Path $root 'unsafe.lpbackup';[IO.File]::WriteAllBytes($path,(Protect-Bundle $memory.ToArray() $key))
Assert-Rejected {Read-OpsBundle $path $key};$checks++
Assert-Rejected {& "$PSScriptRoot/restore-drill.ps1" -BackupPath $path -DisposableTarget -TargetDatabase 'ledgerpilot'};$checks++
Assert-Rejected {& "$PSScriptRoot/restore-drill.ps1" -BackupPath $path -DisposableTarget -TargetDatabase 'other_database'};$checks++
$source='  `id` char(36) COLLATE utf8mb4_unicode_ci NOT NULL,'
$roundtrip='  `id` char(36) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,'
if((Get-CanonicalDumpHash $source) -ne (Get-CanonicalDumpHash $roundtrip)){throw 'Canonical DDL differs'};$checks++
if((Get-CanonicalDumpHash 'INSERT INTO t VALUES (1);') -eq (Get-CanonicalDumpHash 'INSERT INTO t VALUES (2);')){throw 'Changed row was not detected'};$checks++
[pscustomobject]@{Checks=$checks;Result='PASS';Scope='Encryption, wrong key, tamper, truncation, format, traversal, restore target boundaries, DDL and row integrity'}
