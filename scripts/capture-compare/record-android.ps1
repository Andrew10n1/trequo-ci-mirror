# Windows counterpart of record-android.sh (CAPTURE-PROTOCOL.md).
# NOT tested on a device/emulator yet: first run is the test, and every
# step fails closed with a named reason. ASCII only; keep it that way.
# Usage: .\record-android.ps1 -Name learn-expand -Seconds 6 [-Serial emulator-5554]
# Records one take with adb screenrecord, pulls it, and saves display
# metadata, animation scales, gfxinfo framestats and the file hash beside
# it. Motion capture needs animations ON: this script reports the scales
# and warns if they are not 1, it never changes them.
param(
  [Parameter(Mandatory = $true)][string]$Name,
  [int]$Seconds = 8,
  [string]$Serial = '',
  [string]$OutDir = 'captures'
)
$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $false

if ($Name -notmatch '^[A-Za-z0-9][A-Za-z0-9._-]*$') { throw 'Name must be a plain file name: letters, digits, dot, dash, underscore' }
if ($Seconds -lt 1 -or $Seconds -gt 180) { throw 'Seconds must be 1..180 (screenrecord hard limit)' }

$sdk = if ($env:ANDROID_SDK_ROOT) { $env:ANDROID_SDK_ROOT } else { $env:ANDROID_HOME }
$adb = $null
if ($sdk -and (Test-Path (Join-Path $sdk 'platform-tools\adb.exe'))) {
  $adb = Join-Path $sdk 'platform-tools\adb.exe'
} elseif (Get-Command adb -ErrorAction SilentlyContinue) {
  $adb = 'adb'
} else {
  throw 'adb not found: set ANDROID_SDK_ROOT/ANDROID_HOME or put platform-tools on PATH'
}

$ErrorActionPreference = 'Continue'
$devicesOut = & $adb devices 2>&1 | Out-String
$ErrorActionPreference = 'Stop'
$ready = @()
foreach ($line in ($devicesOut -split "`r?`n")) {
  if ($line -match '^(\S+)\s+device\s*$') { $ready += $Matches[1] }
}
if ($Serial) {
  if ($ready -notcontains $Serial) { throw "serial $Serial is not a ready device (adb devices shows: $($ready -join ', '))" }
} elseif ($ready.Count -eq 1) {
  $Serial = $ready[0]
} elseif ($ready.Count -eq 0) {
  throw 'no ready device/emulator in adb devices; start one or connect the phone, then rerun'
} else {
  throw "multiple ready devices ($($ready -join ', ')); pass -Serial to pick exactly one"
}

New-Item -ItemType Directory -Force $OutDir | Out-Null
$meta = Join-Path $OutDir "$Name-meta.txt"
$lines = @()
$lines += "name=$Name seconds=$Seconds serial=$Serial"
foreach ($probe in @(
    @('wm', 'size'), @('wm', 'density'),
    @('getprop', 'ro.build.version.release'), @('getprop', 'ro.build.version.sdk'),
    @('settings', 'get', 'global', 'window_animation_scale'),
    @('settings', 'get', 'global', 'transition_animation_scale'),
    @('settings', 'get', 'global', 'animator_duration_scale'))) {
  $ErrorActionPreference = 'Continue'
  $value = (& $adb -s $Serial shell @probe 2>$null | Out-String).Trim()
  $ErrorActionPreference = 'Stop'
  $lines += "$($probe -join ' ')=$value"
  if ($probe[0] -eq 'settings' -and $value -ne '1' -and $value -ne '1.0') {
    Write-Warning "$($probe[3]) is $value, not 1: motion capture will not match the reference. Restore with: adb shell settings put global $($probe[3]) 1"
  }
}
$lines | Out-File -Encoding utf8 $meta
$lines | ForEach-Object { Write-Host $_ }

Write-Host "Recording ${Seconds}s on $Serial - perform the trigger NOW at the same point as the reference window."
& $adb -s $Serial shell screenrecord --bit-rate 12M --time-limit $Seconds "/sdcard/$Name.mp4"
if ($LASTEXITCODE -ne 0) { throw "screenrecord failed: $LASTEXITCODE" }
$mp4 = Join-Path $OutDir "$Name.mp4"
& $adb -s $Serial pull "/sdcard/$Name.mp4" $mp4
if ($LASTEXITCODE -ne 0) { throw "adb pull failed: $LASTEXITCODE" }
if (-not (Test-Path $mp4) -or (Get-Item $mp4).Length -eq 0) { throw "recording missing/empty: $mp4" }

$ErrorActionPreference = 'Continue'
& $adb -s $Serial shell dumpsys gfxinfo com.pitchcraft.coach framestats |
  Out-File -Encoding utf8 -Width 8192 (Join-Path $OutDir "$Name-gfxinfo.txt")
$ErrorActionPreference = 'Stop'

$hash = (Get-FileHash $mp4 -Algorithm SHA256).Hash
"sha256=$hash size=$((Get-Item $mp4).Length)" | Tee-Object (Join-Path $OutDir "$Name-sha256.txt")
Write-Host "Saved $mp4 + $meta + gfxinfo (frame pacing evidence tier: device/emulator only, this run only)"
