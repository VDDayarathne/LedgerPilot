param([string]$ConfigPath="$PSScriptRoot/../ledgerpilot-backend/.env")
$ErrorActionPreference='Stop'
$repo=Split-Path $PSScriptRoot
$secrets=@()
if(Test-Path -LiteralPath $ConfigPath){$config=Get-Content -LiteralPath $ConfigPath -Raw|ConvertFrom-StringData;foreach($entry in $config.GetEnumerator()){if($entry.Key -match 'SECRET|PASSWORD|STORAGE_KEY' -and $entry.Value.Length -ge 20){$secrets+=$entry.Value}}}
Push-Location -LiteralPath $repo
try{
    $files=@(& git ls-files --cached --others --exclude-standard)
    if($LASTEXITCODE -ne 0){throw 'Cannot inventory repository files.'}
    $violations=@()
    foreach($name in $files){
        if($name -match '(^|/)(\.env(?:\..*)?|.*\.(?:key|pem|p12|lpbackup))$' -and $name -notmatch '\.env\.example$'){$violations+=$name;continue}
        if(!(Test-Path -LiteralPath $name -PathType Leaf)){continue}
        $item=Get-Item -LiteralPath $name;if($item.Length -gt 2MB){continue}
        $content=[IO.File]::ReadAllText($item.FullName)
        foreach($secret in $secrets){if($content.Contains($secret)){$violations+=$name;break}}
        if($content -match '-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----'){$violations+=$name}
    }
    if($violations.Count){$violations|Select-Object -Unique|Write-Output;throw 'Secret material found in candidate repository files; values suppressed.'}
    [pscustomobject]@{FilesChecked=$files.Count;Result='PASS';Scope='Private key/config filenames and exact configured local secrets; not a complete secret detector'}
}finally{Pop-Location}
