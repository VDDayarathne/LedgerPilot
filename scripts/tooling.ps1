$ErrorActionPreference = 'Stop'

function Initialize-LedgerJava {
    $candidates = @($env:JAVA_HOME, "$env:ProgramFiles\Java\jdk-21")
    $candidates += @(Get-ChildItem -LiteralPath "$env:ProgramFiles\Eclipse Adoptium" -Directory -ErrorAction SilentlyContinue | Where-Object Name -like 'jdk-21*' | ForEach-Object FullName)
    foreach ($candidate in $candidates) {
        if ($candidate -and (Test-Path -LiteralPath "$candidate\release")) {
            $release = Get-Content -LiteralPath "$candidate\release" -Raw
            if ($release -match 'JAVA_VERSION="21[.\"]') {
                $env:JAVA_HOME = $candidate
                $env:PATH = "$candidate\bin;$env:PATH"
                return
            }
        }
    }
    throw 'A Java 21 JDK is required. Install one from an official vendor and set JAVA_HOME.'
}

function Get-LedgerGradle([string]$BackendPath, [switch]$UseCachedGradle) {
    if ($UseCachedGradle) {
        $cache = Join-Path $env:USERPROFILE '.gradle\wrapper\dists\gradle-9.2.1-bin'
        $command = Get-ChildItem -LiteralPath $cache -Filter gradle.bat -Recurse -ErrorAction SilentlyContinue | Select-Object -First 1
        if (-not $command) { throw 'Verified fallback Gradle 9.2.1 is not cached. Omit -UseCachedGradle to use the project wrapper.' }
        Write-Warning 'Using locally cached Gradle 9.2.1; the project wrapper remains pinned to 9.7.1.'
        return $command.FullName
    }
    return (Join-Path $BackendPath 'gradlew.bat')
}
