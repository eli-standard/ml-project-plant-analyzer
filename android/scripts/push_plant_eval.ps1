# Push prepared PlantEval images onto the running emulator/device.
# Run from repo root after: python tools/prepare_plant_eval.py
#
# Usage:
#   powershell -File android/scripts/push_plant_eval.ps1

$ErrorActionPreference = "Stop"
$repoRoot = Resolve-Path (Join-Path $PSScriptRoot "..\..")
$plantEval = Join-Path $repoRoot "PlantEval"
$adb = Join-Path $env:LOCALAPPDATA "Android\Sdk\platform-tools\adb.exe"
$remote = "/sdcard/Android/data/com.example.test/files/PlantEval"

if (-not (Test-Path $plantEval)) {
    throw "Missing $plantEval. Run: python tools/prepare_plant_eval.py"
}
if (-not (Test-Path $adb)) {
    throw "adb not found at $adb"
}

Write-Host "Devices:"
& $adb devices
Write-Host "Pushing $plantEval -> $remote"
& $adb shell "mkdir -p '$remote'"
& $adb push "$plantEval/." $remote
Write-Host "Done. In the app tap Refresh image list (source should say Device PlantEval)."
