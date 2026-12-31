#!/usr/bin/env bash
# TalkBack pre-enable, single invocation (redfix84).
#
# Train84 mirror 52935996436: the pre-enable steps were inline
# lines in the android-emulator-runner `script:` block, and that
# runner executes every line in its own `sh -c` -- `bound=false`,
# the wait loop and the echo ran in three different shells, so
# the log read AUDIT-TALKBACK-PREENABLE bound= (empty) and the
# wait result was unknowable. The device-side steps themselves
# did run: dumpsys before gradle showed
#   Bound services:{Service[label=TalkBack, ...]}
#   Enabled services:{{com.google.android.marvin.talkback/
#     com.google.android.marvin.talkback.TalkBackService}}
# yet checks 16/17 still failed service=off, because the
# in-instrumentation bound check could never see that Bound
# entry (it skipped the Bound line itself and searched the
# following lines for TalkBackService, while the Bound entry
# reads label=TalkBack on the Bound line) and ensureTalkBack
# then retoggled the settings, unbinding the pre-bound service
# and failing to rebind under UiAutomation. This script is the
# one-invocation half of the fix: all state lives in this one
# process, bound=true/false is logged exactly, and the Bound
# parse matches the real dumpsys format. The instrumentation
# half preserves a pre-bound service instead of retoggling it.
#
# Usage: SERIAL=emulator-5554 SHARD=1 bash scripts/talkback-preenable.sh
# Mirror template must invoke exactly that one line (see report);
# scripts/run-connected-shard.sh invokes it the same way before
# each shard attempt. No soft-fail: bound=false/absent is logged
# exactly and checks 16/17 still assert real accessibility
# focus, so a service that never binds still fails the walk.
# Exit is always 0 so chain/census/states/motion evidence in
# the same shard run is never lost to a pre-enable failure.
set -u
SERIAL="${SERIAL:-emulator-5554}"
SHARD="${SHARD:-unknown}"
TB="com.google.android.marvin.talkback/com.google.android.marvin.talkback.TalkBackService"

adb_sh() { timeout -k 5 10 adb -s "$SERIAL" shell "$@" </dev/null; }

# Bound-section parse: the entry sits ON the Bound services
# line as Service[label=TalkBack, ...]; the Enabled services
# line that follows carries the TalkBackService component and
# must not count as bound (train83 Enabled={{TalkBackService}}
# with Bound={} was not bound). Terminators clear the flag
# before the match rule runs, so only the Bound line and any
# continuation lines before Binding/Crashed/Enabled can match.
talkback_bound() {
  adb_sh dumpsys accessibility 2>/dev/null | awk '
    /Bound services:/ { b=1 }
    /Binding services:|Crashed services:|Enabled services:/ { b=0 }
    b && (/label=TalkBack/ || /com\.google\.android\.marvin\.talkback/) { f=1 }
    END { exit !f }'
}

if ! adb_sh pm list packages com.google.android.marvin.talkback 2>/dev/null | grep -q talkback; then
  echo "AUDIT-TALKBACK-PREENABLE bound=false absent package=com.google.android.marvin.talkback shard=${SHARD}"
  exit 0
fi

# Provisioning + component state before the settings write, so
# AMS evaluates an enabled component for a provisioned user
# (redfix81/82 levers, now before UiAutomation ever connects).
adb_sh settings put global device_provisioned 1 >/dev/null 2>&1 || true
adb_sh settings put secure user_setup_complete 1 >/dev/null 2>&1 || true
adb_sh pm enable --user 0 com.google.android.marvin.talkback >/dev/null 2>&1 || true
adb_sh cmd package install-existing --user 0 com.google.android.marvin.talkback >/dev/null 2>&1 || true
adb_sh pm unsuspend --user 0 com.google.android.marvin.talkback >/dev/null 2>&1 || true
adb_sh settings put secure enabled_accessibility_services "$TB" >/dev/null 2>&1 || true
adb_sh settings put secure accessibility_enabled 1 >/dev/null 2>&1 || true

bound=false
for _ in $(seq 1 30); do
  if talkback_bound; then bound=true; break; fi
  sleep 1
done
echo "AUDIT-TALKBACK-PREENABLE bound=${bound} shard=${SHARD}"
adb_sh dumpsys accessibility 2>/dev/null | grep -iE "talkback|ui automation|enabled services|bound services|binding services|crashed" || true
exit 0
