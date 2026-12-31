#!/usr/bin/env bash
# Home motion recording (owner: no recording, no pass).
# Runs inside mirror emulator job after connected tests
# (stripped APK installed). Stub assets = motion tier only.
set -euo pipefail
OUT="${1:-home-motion.mp4}"
adb shell settings put global animator_duration_scale 1
adb shell settings put global transition_animation_scale 1
adb shell settings put global window_animation_scale 1
adb shell screenrecord --time-limit 25 --bit-rate 8000000 /sdcard/home-motion.mp4 &
REC=$!
sleep 1
adb shell am force-stop com.pitchcraft.coach
adb shell am start -n com.pitchcraft.coach/.MainActivity
sleep 4
adb shell input swipe 540 1800 540 600 600
sleep 2
adb shell input swipe 540 1800 540 600 600
sleep 2
adb shell input swipe 540 600 540 1800 600
sleep 2
adb shell uiautomator dump /sdcard/ui.xml >/dev/null
adb pull /sdcard/ui.xml "$(dirname "$OUT")/home-motion-ui.xml" >/dev/null
wait "$REC"
adb pull /sdcard/home-motion.mp4 "$OUT"
test -s "$OUT"
echo "home-motion recorded: $OUT $(stat -c%s "$OUT") bytes"
