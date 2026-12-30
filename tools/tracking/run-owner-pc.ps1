# Trequo DETECTED_FROM_VIDEO - one-step owner-PC run (Windows PowerShell)
# Personal, unpublished use only. Read LICENCES.md first: the default
# football weights route is AGPL-3.0 (Ultralytics YOLO fine-tune).
#
# Usage (from the repo root, after this lane lands):
#   powershell -ExecutionPolicy Bypass -File tools\tracking\run-owner-pc.ps1 `
#     -Video "D:\clips\my-match.mp4" -Corners "200,150 1720,130 1880,950 40,980"
# Corners: pitch corners in pixels, TL TR BR BL, from a representative
# frame (open the clip, note pixel coords of the four pitch corners).
# Optional clean-licence route: -Backend rfdetr (Apache-2.0, COCO
# person/ball only, no referee/goalkeeper classes).
param(
  [Parameter(Mandatory=$true)][string]$Video,
  [Parameter(Mandatory=$true)][string]$Corners,
  [ValidateSet("yolo","rfdetr")][string]$Backend = "yolo",
  [int]$Imgsz = 1280,
  [int]$Stride = 1
)
$ErrorActionPreference = "Stop"
$Here = Split-Path -Parent $MyInvocation.MyCommand.Path
$Venv = Join-Path $Here ".venv"
$Py = Join-Path $Venv "Scripts\python.exe"

if (-not (Test-Path $Video)) { throw "Video not found: $Video" }
if (-not (Test-Path $Py)) {
  Write-Host "Creating venv (one time)..."
  python -m venv $Venv
  & $Py -m pip install --upgrade pip
}
Write-Host "Installing detector deps (one time, large download)..."
if ($Backend -eq "yolo") {
  & $Py -m pip install "ultralytics" "opencv-python" "huggingface_hub"
} else {
  & $Py -m pip install "rfdetr" "opencv-python"
}

$Out = [System.IO.Path]::ChangeExtension($Video, ".tracking.json")
if ($Backend -eq "yolo") {
  $Weights = Join-Path $Here "weights\football-players-yolov8x.pt"
  if (-not (Test-Path $Weights)) {
    New-Item -ItemType Directory -Force (Split-Path $Weights) | Out-Null
    Write-Host "Downloading football weights (AGPL-3.0, see LICENCES.md)..."
    # gianpaj/football-players-detection-1, weights/best.pt
    # YOLOv8x fine-tune, classes ball/goalkeeper/player/referee.
    Invoke-WebRequest -Uri "https://huggingface.co/gianpaj/football-players-detection-1/resolve/main/weights/best.pt" -OutFile $Weights
  }
  Write-Host "LICENCE FLAG: AGPL-3.0 weights - personal unpublished use only."
  & $Py (Join-Path $Here "trequo_detect.py") --backend yolo `
    --video $Video --weights $Weights --corners $Corners `
    --imgsz $Imgsz --stride $Stride --out $Out
} else {
  & $Py (Join-Path $Here "trequo_detect.py") --backend rfdetr `
    --video $Video --corners $Corners `
    --imgsz $Imgsz --stride $Stride --out $Out
}
Write-Host "Done. Clip: $Out"
Write-Host "Provenance + quality gates: $Out.provenance.json"
Write-Host "Import the .tracking.json in Trequo; it is labelled DETECTED_FROM_VIDEO."
