# Builds a portable Windows application image with its own Java runtime.
param([string]$OutputName = 'GroceryShop',[switch]$VerifyUI)
$ErrorActionPreference = 'Stop'
if ($OutputName -notmatch '^[A-Za-z0-9_-]+$') { throw 'Use a simple folder name containing letters, digits, hyphens or underscores.' }
$verificationGoals = @('test')
if ($VerifyUI) { $verificationGoals += '-Dshop.uiTests=true' }
& "$PSScriptRoot/mvnw.ps1" @verificationGoals
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
$inputFolder = Join-Path $PSScriptRoot ('target/package-input/' + [guid]::NewGuid().ToString('N'))
$destination = Join-Path $PSScriptRoot "dist/0.2.1/$OutputName"
if (Test-Path -LiteralPath $destination) { throw "Output already exists: $destination. Choose a different OutputName to preserve the previous build." }
New-Item -ItemType Directory -Path $inputFolder -Force | Out-Null
& jar --create --file "$inputFolder/grocery-desktop.jar" -C "$PSScriptRoot/target/classes" .
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
$fxLibraries = Get-ChildItem -LiteralPath "$PSScriptRoot/.m2/repository/org/openjfx" -Filter '*-win.jar' -Recurse
foreach ($library in $fxLibraries) { Copy-Item -LiteralPath $library.FullName -Destination $inputFolder }
foreach ($dependency in @('org/xerial/sqlite-jdbc/3.50.3.0','org/slf4j/slf4j-api/2.0.17','org/slf4j/slf4j-nop/2.0.17')) {
    Get-ChildItem -LiteralPath "$PSScriptRoot/.m2/repository/$dependency" -Filter '*.jar' | Copy-Item -Destination $inputFolder
}
$outputParent = Join-Path $PSScriptRoot 'dist/0.2.1'
New-Item -ItemType Directory -Path $outputParent -Force | Out-Null
& jpackage --type app-image --input $inputFolder --dest $outputParent --name $OutputName --main-jar grocery-desktop.jar --main-class pk.shop.Launcher --app-version '0.2.1' --vendor 'Grocery Shop' --icon "$PSScriptRoot/src/main/resources/pk/shop/app-icon.ico" --add-modules 'java.se,jdk.unsupported' --java-options '--enable-native-access=ALL-UNNAMED'
exit $LASTEXITCODE
