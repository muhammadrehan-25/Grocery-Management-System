$ErrorActionPreference = 'Stop'
& "$PSScriptRoot/mvnw.ps1" javafx:run
exit $LASTEXITCODE
