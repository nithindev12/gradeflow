<#
  Builds a Windows version of the GradeFlow desktop app that runs without installing Java.

  Output, in the dist\ folder:
    GradeFlow\GradeFlow.exe            the app (keep the whole GradeFlow folder together)
    GradeFlow-<version>-windows.zip    that folder zipped, ready to share
    GradeFlow-<version>.jar            for macOS / Linux users who have Java 17 or later

  Needs JDK 17+ (it includes jpackage) and Maven. From the project folder run:
    powershell -ExecutionPolicy Bypass -File packaging\build-windows.ps1
  Add -SkipBuild to reuse an existing target\gradeflow-<version>-all.jar.
#>
param(
    [string]$Version = '1.0.0',
    [switch]$SkipBuild
)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

if (-not $SkipBuild) {
    Write-Host 'Building and testing the desktop app (mvn clean package)...'
    & mvn -q -B clean package
    if ($LASTEXITCODE -ne 0) { throw 'The Maven build failed; see the messages above.' }
}
$jar = Join-Path $root "target\gradeflow-$Version-all.jar"
if (-not (Test-Path $jar)) { throw "Not found: $jar (run without -SkipBuild)" }

$dist    = Join-Path $root 'dist'
$staging = Join-Path $dist 'input'
$appDir  = Join-Path $dist 'GradeFlow'
$zip     = Join-Path $dist "GradeFlow-$Version-windows.zip"
foreach ($path in $staging, $appDir, $zip) {
    if (Test-Path $path) { Remove-Item -Recurse -Force $path }
}
New-Item -ItemType Directory -Force $staging | Out-Null
Copy-Item $jar (Join-Path $staging 'gradeflow.jar')

Write-Host 'Creating GradeFlow.exe with its own Java runtime (jpackage)...'
# Modules from: jdeps --print-module-deps --ignore-missing-deps --multi-release 17 <jar>
& jpackage --type app-image --name GradeFlow --app-version $Version `
    --vendor 'GradeFlow' --description 'GradeFlow - Semester Grade Management' `
    --icon (Join-Path $PSScriptRoot 'windows\GradeFlow.ico') `
    --input $staging --main-jar gradeflow.jar --main-class com.gradeflow.Main `
    --add-modules 'java.base,java.compiler,java.desktop,java.sql' `
    --jlink-options '--strip-debug --strip-native-commands --no-man-pages --no-header-files --compress=2' `
    --dest $dist
if ($LASTEXITCODE -ne 0) { throw 'jpackage failed; see the messages above.' }
Remove-Item -Recurse -Force $staging

$readme = @"
GradeFlow $Version - Semester Grade Management (Windows)

HOW TO RUN
  1. Unzip this folder anywhere (for example Desktop or Documents).
  2. Open the GradeFlow folder and double-click GradeFlow.exe.
     Keep the whole folder together: GradeFlow.exe needs the "app" and "runtime" folders next to it.
  3. Optional: right-click GradeFlow.exe > Show more options > Send to > Desktop (create shortcut).

No installation and no Java needed: Java is included.

"WINDOWS PROTECTED YOUR PC"
  Windows shows this for apps downloaded from the internet that are not code-signed.
  Click "More info", then "Run anyway". This is only needed the first time.

YOUR DATA
  Saved on this computer in %APPDATA%\GradeFlow (paste that into File Explorer's address bar).
  Works fully offline. Deleting the GradeFlow program folder does not delete your data.
"@
Set-Content -Path (Join-Path $appDir 'README.txt') -Value $readme -Encoding UTF8

Write-Host 'Zipping...'
Compress-Archive -Path $appDir -DestinationPath $zip
Copy-Item $jar (Join-Path $dist "GradeFlow-$Version.jar") -Force

$folderMb = [math]::Round(((Get-ChildItem $appDir -Recurse -File | Measure-Object Length -Sum).Sum) / 1MB, 1)
$zipMb = [math]::Round((Get-Item $zip).Length / 1MB, 1)
Write-Host ''
Write-Host "Done. App folder: $appDir ($folderMb MB)"
Write-Host "      Share this: $zip ($zipMb MB)"
Write-Host "      For macOS/Linux (needs Java 17+): $(Join-Path $dist "GradeFlow-$Version.jar")"
