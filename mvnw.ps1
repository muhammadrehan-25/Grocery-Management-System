param([Parameter(ValueFromRemainingArguments=$true)][string[]]$Goals)
$ErrorActionPreference = 'Stop'
$mavenVersion = '3.9.11'
$toolDirectory = Join-Path $PSScriptRoot '.tools'
$mavenExecutable = Join-Path $toolDirectory "apache-maven-$mavenVersion/bin/mvn.cmd"
if (-not (Test-Path -LiteralPath $mavenExecutable)) {
    New-Item -ItemType Directory -Path $toolDirectory -Force | Out-Null
    $archivePath = Join-Path $toolDirectory 'maven.zip'
    Invoke-WebRequest -Uri "https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/$mavenVersion/apache-maven-$mavenVersion-bin.zip" -OutFile $archivePath
    Expand-Archive -LiteralPath $archivePath -DestinationPath $toolDirectory -Force
}
if (-not $Goals) { $Goals = @('test') }
Push-Location $PSScriptRoot
try {
    & $mavenExecutable -B -ntp "-Dmaven.repo.local=$PSScriptRoot/.m2/repository" @Goals
    $result = $LASTEXITCODE
} finally { Pop-Location }
exit $result
