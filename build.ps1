[CmdletBinding()]
param(
    [switch]$Offline
)

$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot

function Find-Jdk {
    $candidates = @()
    if ($env:JAVA_HOME) { $candidates += $env:JAVA_HOME }
    $candidates += @(
        'C:\Program Files\Java\jdk-21',
        'C:\Program Files\Java\jdk-25',
        'C:\Program Files\Java\jdk-24',
        'C:\Program Files\Java\latest'
    )

    foreach ($candidate in $candidates) {
        if (-not $candidate -or -not (Test-Path (Join-Path $candidate 'bin\javac.exe'))) {
            continue
        }
        $releaseFile = Join-Path $candidate 'release'
        if (Test-Path $releaseFile) {
            $release = Get-Content $releaseFile -Raw
            if ($release -match 'JAVA_VERSION="(2[1-9]|[3-9][0-9])') {
                return $candidate
            }
        }
    }

    throw 'JDK 21+ not found. Install JDK 21 or set JAVA_HOME.'
}

$jdk = Find-Jdk
$env:JAVA_HOME = $jdk
$env:Path = (Join-Path $jdk 'bin') + ';' + $env:Path

$mvn = $null
if ($env:MAVEN_HOME -and (Test-Path (Join-Path $env:MAVEN_HOME 'bin\mvn.cmd'))) {
    $mvn = Join-Path $env:MAVEN_HOME 'bin\mvn.cmd'
} else {
    $command = Get-Command mvn.cmd -ErrorAction SilentlyContinue
    if ($command) { $mvn = $command.Source }
}
if (-not $mvn) {
    throw 'Maven not found. Install Maven 3.9+ or set MAVEN_HOME.'
}

$mavenArgs = @('clean', 'package')
if ($Offline) {
    $localRepo = Join-Path $root '.m2repo'
    if (-not (Test-Path $localRepo)) {
        throw "Offline build requires local repository: $localRepo"
    }
    $mavenArgs = @('-o', "-Dmaven.repo.local=$localRepo") + $mavenArgs
}

Write-Host "JDK:   $jdk"
Write-Host "Maven: $mvn"
Write-Host "Building RanGuns..."

& $mvn @mavenArgs
if ($LASTEXITCODE -ne 0) {
    throw "Maven build failed with exit code $LASTEXITCODE"
}

$jar = Join-Path $root 'target\RanGuns-1.18.4.jar'
if (-not (Test-Path $jar)) {
    throw "Build finished but artifact is missing: $jar"
}

$size = [math]::Round((Get-Item $jar).Length / 1KB, 1)
Write-Host ""
Write-Host "Done: $jar ($size KB)"
