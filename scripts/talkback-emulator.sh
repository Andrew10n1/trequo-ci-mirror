#!/usr/bin/env bash
# Real TalkBack emulator walk driver (P1 fix-all 2026-12-31).
# Enables the real TalkBack service on a free emulator, runs the
# 59/59-route focus walk + dialog trap (checks 16/17), then
# restores the previous accessibility settings. No owner device,
# no owner testing: emulator only, Muse verifies.
# Usage: scripts/talkback-emulator.sh [apk] [test-apk]
#   Defaults to the debug APK + androidTest APK from Gradle output.
set -euo pipefail
PKG=com.pitchcraft.coach
RUNNER=$PKG/com.pitchcraft.coach.TrequoVideoInstrumentation
APK=${1:-android/app/build/outputs/apk/debug/app-debug.apk}
TEST_APK=${2:-android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk}
TB=com.google.android.marvin.talkback/com.google.android.marvin.talkback.TalkBackService

adb wait-for-device
# TalkBack must exist on the image (google_apis images ship it);
# fail closed with the exact missing piece, never fake the walk.
if ! adb shell pm list packages | grep -q com.google.android.marvin.talkback; then
  echo "FAIL: TalkBack package absent on this emulator image;" >&2
  echo "use a google_apis system image (mirror/Sengi emulator job)." >&2
  exit 2
fi
PREV_SERVICES=$(adb shell settings get secure enabled_accessibility_services | tr -d '\r')
PREV_ENABLED=$(adb shell settings get secure accessibility_enabled | tr -d '\r')
restore() {
  if [ "$PREV_SERVICES" = "null" ] || [ -z "$PREV_SERVICES" ]; then
    adb shell settings delete secure enabled_accessibility_services || true
  else
    adb shell settings put secure enabled_accessibility_services "$PREV_SERVICES" || true
  fi
  adb shell settings put secure accessibility_enabled "${PREV_ENABLED/null/0}" || true
}
trap restore EXIT

adb install -r "$APK"
adb install -r "$TEST_APK"
# Provisioning gate (redfix81): AMS does not bind enabled
# accessibility services for an unprovisioned user on a fresh
# google_apis AVD (train81 Enabled={{TalkBackService}} Bound={}
# Binding={} for 30s). Emulator-only script: mark provisioned +
# setup-complete and wait for boot before enabling.
adb shell settings put global device_provisioned 1
adb shell settings put secure user_setup_complete 1
for i in $(seq 1 30); do
  [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = "1" ] && break
  sleep 1
done
adb shell pm enable --user 0 com.google.android.marvin.talkback || true
adb shell cmd package install-existing --user 0 com.google.android.marvin.talkback || true
adb shell pm enable --user 0 "$TB" || true
# Component state (redfix82): pmEnableComponent came back
# empty in mirror trains 81+82 while the package enable
# printed -- if TalkBackService ships component-disabled
# on google_apis, AMS never binds it. Name the state;
# the in-instrumentation ensureTalkBack enables the
# component via PackageManager under shell identity.
adb shell dumpsys package com.google.android.marvin.talkback \
  | grep -E "enabledComponents|disabledComponents" || true
adb shell settings put secure enabled_accessibility_services "$TB"
adb shell settings put secure accessibility_enabled 1
# Give the service time to bind before the walk asserts it.
# Bound-section check only (redfix82): a bare TalkBackService
# grep matches the Enabled services line instantly, so the
# old wait never actually waited for a bind.
talkback_bound() {
  # Bound entry sits ON the Bound line as label=TalkBack
  # (redfix84/85); skipping that line and searching following
  # lines for TalkBackService could never match, and the
  # Enabled line's TalkBackService must not count as bound.
  adb shell dumpsys accessibility | awk '
    /Bound services:/ {inbound=1}
    /Binding services:|Crashed services:|Enabled services:/ {inbound=0}
    inbound && (/label=TalkBack/ || /com\.google\.android\.marvin\.talkback/) {found=1}
    END {exit !found}'
}
for i in $(seq 1 30); do
  if talkback_bound; then break; fi
  sleep 1
done
talkback_bound || {
  echo "FAIL: TalkBack service did not bind within 30s" >&2; adb shell dumpsys accessibility | grep -iE "talkback|ui automation|enabled services|bound services|binding services|crashed" || true; exit 2; }

for shard in 0 1; do
  echo "== TalkBack walk shard $shard (routes $([ $shard = 0 ] && echo 0-29 || echo 30-58)) =="
  adb shell am instrument -w -r \
    -e trequoShard "$shard" -e trequoTalkBack 1 \
    "$RUNNER" | tee "/tmp/talkback-shard$shard.log"
  grep -q "AUDIT-TALKBACK-WALK done shard=$shard" "/tmp/talkback-shard$shard.log" || {
    echo "FAIL: shard $shard walk did not complete 59/59 union leg" >&2; exit 1; }
done
grep -q "AUDIT-TALKBACK-DIALOG done" /tmp/talkback-shard1.log || {
  echo "FAIL: dialog focus trap check did not complete" >&2; exit 1; }
echo "PASS talkback-emulator: 59/59 routes focus order/labels + dialog trap, service restored"
