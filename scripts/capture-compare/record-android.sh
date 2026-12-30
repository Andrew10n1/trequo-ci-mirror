#!/usr/bin/env bash
# Record Android capture for side-by-side comparison (IMPLEMENTATION-SPEC-P1 §5.1/5.5).
# NOT tested here: no device/emulator in staging. Run on the CI runner / owner PC.
# Usage: ./record-android.sh <name> [seconds]   e.g. ./record-android.sh learn-expand 6
# Env: ADB (default adb), DEVICE (serial), BITRATE (default 12M)
set -euo pipefail
NAME="${1:?usage: record-android.sh <name> [seconds]}"; SECONDS_REC="${2:-8}"
ADB="${ADB:-adb}"; OUT="${OUT_DIR:-captures}"; mkdir -p "$OUT"
if [ "${DRY_RUN:-}" = "1" ]; then echo "DRY_RUN: would record ${SECONDS_REC}s to $OUT/$NAME.mp4 via $ADB"; exit 0; fi
"$ADB" ${DEVICE:+-s "$DEVICE"} shell wm size; "$ADB" ${DEVICE:+-s "$DEVICE"} shell wm density
# Fixed rotation recommended before recording: adb shell settings put system accelerometer_rotation 0
"$ADB" ${DEVICE:+-s "$DEVICE"} shell screenrecord --bit-rate "${BITRATE:-12M}" \
  --time-limit "$SECONDS_REC" "/sdcard/$NAME.mp4" &
REC=$!
echo "Recording ${SECONDS_REC}s — perform the trigger NOW at the same point as the reference window."
echo "Scripted taps (record coordinates per device): adb shell input tap X Y / swipe X1 Y1 X2 Y2 MS"
wait "$REC"
"$ADB" ${DEVICE:+-s "$DEVICE"} pull "/sdcard/$NAME.mp4" "$OUT/$NAME.mp4"
"$ADB" ${DEVICE:+-s "$DEVICE"} shell dumpsys gfxinfo com.pitchcraft.coach framestats > "$OUT/$NAME-gfxinfo.txt" || true
echo "Saved $OUT/$NAME.mp4 + $OUT/$NAME-gfxinfo.txt (frame pacing evidence tier: device/emulator only)"
echo "Uncut pilot (§5.5): library->Inside Run->commit->reveal->drill->edit/save/reopen->Game Model->Back restore, plus search/sheet/error-offline/animation-off."
