#!/usr/bin/env bash
# Home motion recording (owner: no recording, no pass).
# Runs inside mirror emulator job after connected tests
# (stripped APK installed). Stub assets = motion tier only.
#
# Root cause of the 2026-12-31 launcher recording: the TalkBack
# "Allow Android Accessibility Suite to send you notifications?"
# dialog sat over the Pixel Launcher; blind coordinate taps and
# swipes drove the launcher/dialog, the app never reached the
# foreground, and the old mCurrentFocus grep did not prove the
# app was the visible window. This version proves foreground
# from a uiautomator dump (root package) BEFORE recording,
# dismisses permission dialogs by their dumped bounds (never
# blind taps), relaunches until the dump shows the app, and
# fails loudly without claiming a recording if it cannot.
set -uo pipefail
OUT="${1:-home-motion.mp4}"
PKG=com.pitchcraft.coach
LOG=home-motion-launch.log
rm -f "$OUT" home-motion-ui.xml
adb shell rm -f /sdcard/home-motion.mp4 /sdcard/ui.xml || true
: > "$LOG"

adb shell settings put global animator_duration_scale 1
adb shell settings put global transition_animation_scale 1
adb shell settings put global window_animation_scale 1
adb shell settings put secure enabled_accessibility_services '' || true
adb shell settings put secure accessibility_enabled 0 || true
adb shell am force-stop com.google.android.marvin.talkback || true
adb shell pm grant com.google.android.marvin.talkback android.permission.POST_NOTIFICATIONS || true
adb shell appops set --uid com.google.android.marvin.talkback POST_NOTIFICATION allow || true
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS || true
adb shell appops set --uid "$PKG" POST_NOTIFICATION allow || true

# Deterministic APK: the exact debug output path, never a
# glob head-1 pick; a missing APK or a failed install is a
# loud failure, never swallowed (checker holes 2026-12-31).
APK="android/app/build/outputs/apk/debug/app-debug.apk"
echo "apk=$APK" >> "$LOG"
if [ ! -f "$APK" ]; then
  echo "home-motion: FAIL APK not found at $APK" >&2; cat "$LOG"; exit 1
fi
if ! adb install -r "$APK" >> "$LOG" 2>&1; then
  echo "home-motion: FAIL adb install failed (see $LOG)" >&2; cat "$LOG"; exit 1
fi
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS || true

dump_ui() {
  # Remove BOTH copies first: a stale device /sdcard/ui.xml
  # must never be pulled as a fresh dump (false foreground).
  rm -f home-motion-ui.xml
  adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || return 1
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || return 1
  adb shell test -s /sdcard/ui.xml || return 1
  adb pull /sdcard/ui.xml home-motion-ui.xml >/dev/null 2>&1 || return 1
  [ -s home-motion-ui.xml ]
}

# Tap the centre of the node whose text matches $1, using dumped
# bounds. Returns 1 when no such node is on screen.
tap_text() {
  local bounds x1 y1 x2 y2
  bounds=$(grep -o "text=\"$1\"[^>]*bounds=\"\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]\"" home-motion-ui.xml \
    | head -1 | grep -o '\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]' | tr -d '[]' | tr ',' ' ')
  [ -n "$bounds" ] && [ -s home-motion-ui.xml ] || return 1
  read -r x1 y1 x2 y2 <<EOF
$bounds
EOF
  [ "$x2" -gt "$x1" ] && [ "$y2" -gt "$y1" ] || return 1
  echo "tap '$1' at $(( (x1 + x2) / 2 )),$(( (y1 + y2) / 2 ))" >> "$LOG"
  adb shell input tap $(( (x1 + x2) / 2 )) $(( (y1 + y2) / 2 ))
}

app_foreground() {
  dump_ui || return 1
  # Root node package is the visible window's package; a
  # permission dialog reports its own package instead.
  head -c 600 home-motion-ui.xml | grep -q "package=\"$PKG\"" || return 1
  grep -q 'to send you notifications' home-motion-ui.xml && return 1
  return 0
}

launch_app() {
  adb shell am force-stop "$PKG" || true
  adb shell cmd activity start -W -n "$PKG/.MainActivity" >> "$LOG" 2>&1 || \
    adb shell am start -W -a android.intent.action.MAIN \
      -c android.intent.category.LAUNCHER -n "$PKG/.MainActivity" >> "$LOG" 2>&1 || true
}

FG_OK=0
for attempt in 1 2 3 4 5; do
  launch_app
  sleep 3
  for dismiss in 1 2 3; do
    if app_foreground; then FG_OK=1; break; fi
    # Dismiss whatever permission dialog is actually shown,
    # by its own bounds; then re-dump before deciding.
    # "Wait" first: a Pixel Launcher ANR dialog ("isn't
    # responding", Close app/Wait) sat over the app on
    # mirror run 53025680448 shard1 and blocked foreground
    # proof for all 5 attempts. Never tap "Close app".
    tap_text "Wait" || tap_text "Allow" || tap_text "Don.t allow" || tap_text "OK" || break
    sleep 2
  done
  if [ "$FG_OK" != 1 ] && app_foreground; then FG_OK=1; fi
  [ "$FG_OK" = 1 ] && break
  echo "attempt $attempt: app not foreground, dump head:" >> "$LOG"
  head -c 600 home-motion-ui.xml >> "$LOG" 2>/dev/null; echo >> "$LOG"
  adb shell dumpsys activity activities 2>/dev/null \
    | grep -m1 -E 'topResumedActivity|ResumedActivity' >> "$LOG" || true
done

if [ "$FG_OK" != 1 ]; then
  echo "home-motion: FAIL app never foreground (see $LOG + home-motion-ui.xml)" >&2
  cat "$LOG"
  exit 1
fi
echo "home-motion: foreground proven by UI dump package=$PKG" | tee -a "$LOG"
# Populated-Home gate: degraded Home (stub curriculum) must
# not pass as Home motion. The dump that proved foreground
# must show the Start door and no degraded retry/headline.
if grep -qE 'TRY AGAIN|Content unavailable|ERNEUT VERSUCHEN' home-motion-ui.xml; then
  echo "home-motion: FAIL degraded Home (content unavailable) - populated Home not proven" >&2
  cat "$LOG"; exit 1
fi
if ! grep -qiE 'start' home-motion-ui.xml; then
  echo "home-motion: FAIL no Start door in UI dump - populated Home not proven" >&2
  cat "$LOG"; exit 1
fi
echo "home-motion: populated Home proven by UI dump (Start door, no degraded state)" | tee -a "$LOG"

adb shell screenrecord --time-limit 20 --bit-rate 8000000 /sdcard/home-motion.mp4 &
REC=$!
sleep 2
adb shell input swipe 540 1400 540 600 600
sleep 2
adb shell input swipe 540 1400 540 600 600
sleep 2
adb shell input swipe 540 600 540 1400 600
sleep 2
if ! app_foreground; then
  echo "home-motion: FAIL app left foreground during recording" >&2
  wait "$REC" || true
  adb pull /sdcard/home-motion.mp4 "$OUT" || true
  cat "$LOG"
  exit 1
fi
if ! wait "$REC"; then
  echo "home-motion: FAIL screenrecord exited nonzero" >&2; cat "$LOG"; exit 1
fi
if ! app_foreground; then
  echo "home-motion: FAIL app not foreground after recording" >&2
  adb pull /sdcard/home-motion.mp4 "$OUT" || true
  cat "$LOG"; exit 1
fi
if ! adb pull /sdcard/home-motion.mp4 "$OUT"; then
  echo "home-motion: FAIL pull of recording failed" >&2; cat "$LOG"; exit 1
fi
test -s "$OUT" || { echo "home-motion: FAIL recording empty" >&2; exit 1; }
# Validate the recording itself, not just its size: a real
# video stream with frames and duration (ffprobe where the
# runner provides it; absence is named, never silent).
if command -v ffprobe >/dev/null 2>&1; then
  PROBE=$(ffprobe -v error -select_streams v:0 \
    -show_entries stream=codec_name,width,height,nb_frames \
    -show_entries format=duration \
    -of default=noprint_wrappers=1 "$OUT" 2>&1) || {
    echo "home-motion: FAIL ffprobe rejected $OUT" >&2; echo "$PROBE"; exit 1; }
  echo "$PROBE" >> "$LOG"
  echo "$PROBE" | grep -q "codec_name=" || {
    echo "home-motion: FAIL no video stream in $OUT" >&2; exit 1; }
  W=$(echo "$PROBE" | sed -n 's/^width=//p' | head -1)
  H=$(echo "$PROBE" | sed -n 's/^height=//p' | head -1)
  [ "${W:-0}" -ge 720 ] && [ "${H:-0}" -ge 720 ] || {
    echo "home-motion: FAIL recording dimensions ${W}x${H}" >&2; exit 1; }
  DUR=$(echo "$PROBE" | sed -n 's/^duration=//p' | head -1)
  awk "BEGIN{exit !($DUR >= 5)}" || {
    echo "home-motion: FAIL recording too short: ${DUR}s" >&2; exit 1; }
else
  echo "home-motion: FAIL ffprobe unavailable - recording cannot be validated" >&2
  cat "$LOG"; exit 1
fi
# Verified post-record foreground re-check with a FRESH dump
# (dump_ui removes the device copy first), after the pull.
if ! app_foreground; then
  echo "home-motion: FAIL app not foreground at post-record re-check" >&2
  cat "$LOG"; exit 1
fi
echo "home-motion recorded: $OUT $(stat -c%s "$OUT") bytes, app foreground before+during+after+post-record"
