$ErrorActionPreference = "Stop"

# Locate jpackage from JAVA_HOME or PATH
$jpackage = $null
if ($env:JAVA_HOME -and (Test-Path "$env:JAVA_HOME\bin\jpackage.exe")) {
    $jpackage = "$env:JAVA_HOME\bin\jpackage.exe"
} else {
    $cmd = Get-Command jpackage -ErrorAction SilentlyContinue
    if ($cmd) {
        $jpackage = $cmd.Source
    }
}

if (-not $jpackage) {
    throw "jpackage.exe was not found. Ensure JDK 17+ (with jpackage) is set in JAVA_HOME or PATH."
}

Write-Host "Using jpackage: $jpackage"
Write-Host "Building Maven package and copying runtime dependencies..."
mvn clean package
if ($LASTEXITCODE -ne 0) {
    throw "Maven build failed with exit code $LASTEXITCODE"
}

$inputDir = Join-Path $PSScriptRoot "target\jpackage-input"
$mainJar = Join-Path $PSScriptRoot "target\bead-studio-1.0-SNAPSHOT.jar"
Copy-Item -Path $mainJar -Destination $inputDir -Force

$distDir = Join-Path $PSScriptRoot "target\dist"
$appDir = Join-Path $distDir "BeadScheme Studio"
if (Test-Path $appDir) {
    Remove-Item -Path $appDir -Recurse -Force
}
New-Item -ItemType Directory -Path $distDir -Force | Out-Null

Write-Host "Generating standalone Windows executable via jpackage..."
& $jpackage `
    --type app-image `
    --name "BeadScheme Studio" `
    --app-version "1.0.0" `
    --vendor "dishvets" `
    --input $inputDir `
    --main-jar "bead-studio-1.0-SNAPSHOT.jar" `
    --main-class "com.dishvets.beadstudio.Launcher" `
    --dest $distDir `
    --java-options "--enable-native-access=ALL-UNNAMED"

if ($LASTEXITCODE -ne 0) {
    throw "jpackage failed with exit code $LASTEXITCODE"
}

$exePath = Join-Path $appDir "BeadScheme Studio.exe"
Write-Host "Successfully created executable: $exePath"
