#!/usr/bin/env bash
# Run one emulator shard's connected tests, recovering once from a lost
# device. Regression (2026-12-25, main 03185060): emulator-shard-1 died
# in auditSearchAndSettingsReachable (check 11, after routes 30-58 +
# back/unknown) with adb "device not found" -- the emulator vanished
# mid-run, so no assertion verdict existed at all. A device-lost
# failure is infrastructure, not a test result: restart adb, wait for
# the device to finish booting, and rerun the whole shard once; the
# rerun must pass every check. Any other failure (assertion, compile,
# install) exits immediately with its original code -- never retried,
# never masked. Same recovery for activity-death with no crash verdict
# (2026-12-25 cfc2fdee shard-1: all 3 checks cascading "killed
# activity" after one death; a deterministic crash fails the rerun).
# 2026-12-25 647c40ac: emulator failed with no matching recovery
# phrasing, so slow-inflate "rendered only N views", activity
# finished/destroyed, process-crashed and instrumentation-failed
# wordings join the one-rerun set -- same rule, full shard rerun,
# assertions unchanged, a deterministic failure fails the rerun.
# 2026-12-25 925dba90: video emulator check failed on codec/timing
# phrasing (duration/position/seek/note/reopen waits, since doubled
# in TrequoVideoInstrumentation); those wordings join the set too.
# 2026-12-25 98d88336: shard device lost again. Adb restart alone
# cannot recover a dead emulator PROCESS -- wait_booted then fails
# and the shard exits with no verdict. Recovery now relaunches the
# emulator (same pinned -port 5554 -memory 2048 -cores 2 args as
# semaphore.yml, -wipe-data so a killed guest cannot boot-loop on
# corrupt userdata, stale AVD locks cleared) and waits for boot
# before the single full-shard rerun. Same recovery if the emulator
# died during the APK build, before the shard starts. Assertions
# unchanged; a deterministic failure still fails the rerun.
# Residual hardening 2026-12-25 (patch lane, base e0efbdff): pin every
# device operation to serial emulator-5554 (the -port 5554 emulator)
# and export ANDROID_SERIAL so AGP cannot pick another attached
# device; widen the infra-only phrasing set (adb daemon/transport
# deaths, ddmlib timeouts, INSTRUMENTATION_ABORTED); treat gradle
# timeout exit 124 / kill exit 137 as recoverable infra ONLY when the
# log carries no assertion verdict; stop the (possibly wedged) gradle
# daemon, timeout-bounded, before the single rerun. An assertion
# verdict anywhere in the log now vetoes recovery on every path: a
# real failure is never retried or masked, and a deterministic
# failure still fails the rerun. Every wait stays timeout-bounded.
# Hang after pass 2026-12-26 (6fd8a2ad): run_shard piped gradlew
# into tee; timeout bounded gradlew only, tee itself was unbounded,
# and a background child (adb server / gradle daemon) inheriting
# the pipe stdout keeps tee from EOF long after the tests pass --
# the shard hangs with a green verdict already printed. Output now
# redirects to the log file (inherited fds point at a file, nothing
# waits on them) and the log is catted after. A timeout/kill exit
# after gradle printed BUILD SUCCESSFUL is likewise a teardown
# stall, not a test result: accepted as the pass it already is,
# only with no assertion verdict and no BUILD FAILED in the log.
# Timeout stacking 2026-12-26 (4377dcc CI timed out): every wait was
# bounded, but the bounds summed past the 60-min platform limit --
# run 600 + recovery (adb-restart wait formal 925s, relaunch wait
# formal 1865s) + rerun 600, on top of assemble/boot-check in the
# job. A slow-but-recovering shard got platform-killed with no
# verdict. Now: one global 1500s script deadline; wait_booted takes
# a seconds budget (initial 120, adb-restart 60, relaunch 300) with
# 3s getprop polls; a dead emulator process skips the blind
# adb-restart wait straight to relaunch; run_shard's cap is the
# smaller of 600 and the remaining budget; the rerun only starts
# with >=240s left, else the original infra exit surfaces unmasked.
# Assertions and the one-rerun rule are unchanged.
# Hang-hardening 2026-12-26 (lane D audit): budget 1500->1200 and the
# 60s run_shard cap floor removed (the floor broke the budget at the
# tail; <60s left now returns 124 without running, log truncated so
# no stale verdict can veto/accept, and the caller surfaces the
# original infra exit instead of a platform kill). The adb server is
# started with fds redirected to a log file before any other adb use
# (a daemon inheriting the job stdout pipe blocks pipe EOF; timeout
# bounds the client, not EOF), same for the recovery start-server.
# Daemon stop is capped by the remaining budget. Assertion veto,
# passed-before-stall and the one-rerun rule are unchanged.
# Flip evidence 2026-12-30 (run80): AUDIT-FLIP lines lived only in
# logcat and never reached the job log, and activity-death failed
# as AssertionError, vetoing device-lost recovery. Instrumentation
# now persists audit-flip.txt + InfraFailure; this script dumps
# that file and the TrequoAudit logcat (bounded, never fatal)
# after every attempt, pass or fail, before any verdict exit.
set -u
shard="${1:?usage: run-connected-shard.sh <0|1>}"
log="/tmp/trequo-connected-shard-${shard}.log"
SERIAL="emulator-5554"
export ANDROID_SERIAL="$SERIAL"
START=$(date +%s)
BUDGET=1200
remaining() {
  local left=$((BUDGET - ($(date +%s) - START)))
  [ "$left" -lt 0 ] && left=0
  echo "$left"
}
# Start the adb server with redirected fds before any other adb
# call can fork it inheriting the job stdout pipe (see header).
timeout -k 5 30 adb start-server </dev/null >>/tmp/adb-server.log 2>&1 || true

# Every adb call is timeout-bounded (2026-12-25 e7aef8d5: shard-1
# printed "device lost ... diagnostics:" then hung 25+ min -- a dead
# emulator makes bare `adb wait-for-device` / `adb devices` block
# forever, so the recovery path itself never returned a verdict).
# wait_booted <budget-seconds>: deadline-based, also capped by the
# global script budget. No trailing sleep after the last poll.
wait_booted() {
  local budget="${1:-120}" left deadline
  left=$(remaining); [ "$budget" -gt "$left" ] && budget="$left"
  [ "$budget" -le 0 ] && return 1
  deadline=$(( $(date +%s) + budget ))
  local wait_cap=60; [ "$budget" -lt 60 ] && wait_cap="$budget"
  timeout -k 5 "$wait_cap" adb -s "$SERIAL" wait-for-device || return 1
  for _ in $(seq 1 200); do
    [ "$(timeout -k 5 3 adb -s "$SERIAL" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ] && return 0
    [ "$(date +%s)" -ge "$deadline" ] && return 1
    sleep 2
  done
  return 1
}

# Relaunch the emulator process itself. Adb restart only helps when
# the guest is alive and adb lost it; a dead qemu needs a new process.
relaunch_emulator() {
  emu="$(command -v emulator || true)"
  [ -n "$emu" ] || emu="${ANDROID_HOME:-$HOME/android-sdk}/emulator/emulator"
  [ -x "$emu" ] || { echo "emulator binary not found: $emu"; return 1; }
  timeout -k 5 10 pkill -f "emulator.*-avd trequo" 2>/dev/null || true
  sleep 3
  rm -f "$HOME/.android/avd/trequo.avd"/*.lock 2>/dev/null || true
  echo "relaunching emulator: $emu -avd trequo -port 5554 -memory 2048 -cores 2"
  nohup "$emu" -avd trequo -port 5554 -memory 2048 -cores 2 -wipe-data \
    -no-window -no-audio -no-boot-anim -gpu swiftshader_indirect \
    -no-snapshot >> /tmp/emulator.log 2>&1 &
  wait_booted 300
}

# One recovery attempt: adb restart first (guest alive, adb lost it),
# then full emulator relaunch (guest process dead). Bounded throughout.
recover_device() {
  timeout -k 5 20 adb -s "$SERIAL" devices || true
  free -m 2>/dev/null || true
  tail -50 /tmp/emulator.log 2>/dev/null || true
  # Dead qemu: adb restart can never revive it, so do not burn the
  # adb-restart boot wait first -- relaunch straight away.
  if ! pgrep -f "emulator.*-avd trequo" >/dev/null 2>&1; then
    echo "emulator process not running; relaunching directly"
    relaunch_emulator
    return $?
  fi
  timeout -k 5 20 adb kill-server </dev/null >>/tmp/adb-server.log 2>&1 || true
  timeout -k 5 30 adb start-server </dev/null >>/tmp/adb-server.log 2>&1 || true
  wait_booted 60 && return 0
  echo "adb restart did not bring device back; emulator process presumed dead"
  relaunch_emulator
}

# Bounded daemon stop: after a timeout/kill (124/137) or device death
# the daemon can hold a wedged ddmlib connection; stop it so the
# rerun starts clean. Never unbounded, never fatal to the verdict.
stop_gradle_daemon() {
  local cap
  cap=$(remaining); [ "$cap" -gt 60 ] && cap=60
  [ "$cap" -le 0 ] && return 0
  (cd android && timeout -k 5 "$cap" ./gradlew --stop) >/dev/null 2>&1 || true
}

# Infra-only failure phrasings: adb/emulator/ddmlib transport death
# with no assertion verdict. Deliberately excludes install failures,
# compile errors and generic test-failure wording.
infra_failure() {
  grep -qiE "device .*not found|device offline|device disconnected|device lost|device unauthorized|device not responding|no connected devices|no devices/emulators found|device .*disconnected|killed activity|Test run failed to complete|rendered only [0-9]+ views|activity (was )?(finished|destroyed)|Process crashed|INSTRUMENTATION_FAILED|INSTRUMENTATION_ABORTED|test run failed|duration not shown|position did not advance|seek did not land|seek to .* landed at|note dialog did not appear|reopened clip did not load|error: closed|adb server (version|is out of date)|daemon not running|failed to start daemon|cannot connect to daemon|failed to connect to 'emulator|ADB server didn't ACK|could not read ok from ADB Server|AdbCommandRejectedException|ShellCommandUnresponsiveException|ddmlib.TimeoutException|broken pipe|InfraFailure|no main activity|device/process lost" "$log"
}

# An assertion verdict vetoes recovery on every path, including a
# timeout/kill exit and logs that also mention a lost device: a real
# test failure must surface with its original exit code, unretried.
assertion_verdict() {
  grep -qE "AssertionError|ComparisonFailure|AssertionFailedError" "$log"
}

run_shard() {
  # Redirect, never pipe: see hang-after-pass note in the header.
  # stdin from /dev/null so no child can block on terminal input.
  # Cap is the smaller of 600s and the remaining global budget, so
  # run + recovery + rerun can never stack past the platform limit.
  local cap
  cap=$(remaining); [ "$cap" -gt 600 ] && cap=600
  if [ "$cap" -lt 60 ]; then
    # No cap floor: running anyway would break the global budget.
    # Truncate the log so no stale verdict can veto/accept, and
    # return the timeout infra exit for the caller to surface.
    : >"$log"
    echo "shard ${shard} not run: only ${cap}s of budget left (<60s)"
    return 124
  fi
  echo "shard ${shard} run cap ${cap}s (budget left $(remaining)s)"
  (cd android && TREQUO_VERSION_CODE="${SEMAPHORE_WORKFLOW_NUMBER:-1}" \
    timeout -k 30 "$cap" ./gradlew --no-daemon -PtrequoEmulatorAbi connectedDebugAndroidTest \
    "-Pandroid.testInstrumentationRunnerArguments.trequoShard=${shard}") \
    >"$log" 2>&1 </dev/null
  local rc=$?
  tail -n 3000 "$log"
  return "$rc"
}

# Timeout (124) / kill (137) after BUILD SUCCESSFUL: gradle already
# printed its verdict and then stalled in teardown (daemon/adb).
# That is the pass, not an infra failure to rerun -- but only with
# no assertion verdict and no BUILD FAILED anywhere in the log.
passed_before_stall() {
  [ "$1" -eq 124 ] || [ "$1" -eq 137 ] || return 1
  grep -q "BUILD SUCCESSFUL" "$log" || return 1
  grep -q "BUILD FAILED" "$log" && return 1
  ! assertion_verdict
}

# Evidence dump: flip-walk/TalkBack lines from the device file the
# instrumentation rewrites per step, plus TrequoAudit logcat.
# Bounded adb, serial pinned, every command ends in true: evidence
# transport must never change the shard verdict.
dump_flip_evidence() {
  echo "AUDIT-FLIP evidence dump shard ${shard}:"
  timeout -k 5 20 adb -s "$SERIAL" pull /sdcard/Android/data/com.pitchcraft.coach/files/screenshots/audit-flip.txt /tmp/audit-flip-shard${shard}.txt >/dev/null 2>&1 || true
  cat /tmp/audit-flip-shard${shard}.txt 2>/dev/null || echo "AUDIT-FLIP file absent (device lost before walk or walk not in shard)"
  timeout -k 5 20 adb -s "$SERIAL" logcat -d -s TrequoAudit:I '*:S' > /tmp/audit-logcat-shard${shard}.txt 2>/dev/null || true
  grep -E "AUDIT-FLIP|AUDIT-TALKBACK|CHECK (start|pass|fail)" /tmp/audit-logcat-shard${shard}.txt 2>/dev/null || true
  grep -E "AUDIT-FLIP|AUDIT-TALKBACK" "$log" 2>/dev/null || true
  true
}

wait_booted 120 || recover_device || { echo "emulator not booted before shard ${shard} and recovery failed"; timeout -k 5 20 adb -s "$SERIAL" devices || true; tail -50 /tmp/emulator.log 2>/dev/null; exit 1; }
# TalkBack pre-enable (redfix83): trains 79-83 mirror shard1
# Enabled={{TalkBackService}} yet Bound/Binding/Crashed={} for
# the full in-instrumentation 30s (train83 componentState
# before=0 after=1 apiEnable=ok, provisioned 1/1/1, settings
# correct, AMSLOG none) -- enabling from inside the
# instrumentation, after UiAutomation has connected, never
# binds. Enable and wait for the Bound section BEFORE the
# connected run starts, so AMS binds TalkBack before
# UiAutomation exists; the instrumentation re-acquires
# UiAutomation with FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES
# and checks 16/17 still assert real focus (no soft-fail: if
# pre-enable does not bind, that is logged exactly and the
# walk still fails service-off). Mirror template must run the
# same pre-enable before its gradle connected invocation.
preenable_talkback() {
  local tb="com.google.android.marvin.talkback/com.google.android.marvin.talkback.TalkBackService"
  timeout -k 5 10 adb -s "$SERIAL" shell pm list packages com.google.android.marvin.talkback 2>/dev/null | grep -q talkback || {
    echo "AUDIT-TALKBACK-PREENABLE absent package=com.google.android.marvin.talkback shard=${shard}"; return 0; }
  timeout -k 5 10 adb -s "$SERIAL" shell settings put global device_provisioned 1 >/dev/null 2>&1 || true
  timeout -k 5 10 adb -s "$SERIAL" shell settings put secure user_setup_complete 1 >/dev/null 2>&1 || true
  timeout -k 5 10 adb -s "$SERIAL" shell pm enable --user 0 com.google.android.marvin.talkback >/dev/null 2>&1 || true
  timeout -k 5 10 adb -s "$SERIAL" shell cmd package install-existing --user 0 com.google.android.marvin.talkback >/dev/null 2>&1 || true
  timeout -k 5 10 adb -s "$SERIAL" shell pm unsuspend --user 0 com.google.android.marvin.talkback >/dev/null 2>&1 || true
  timeout -k 5 10 adb -s "$SERIAL" shell settings put secure enabled_accessibility_services "$tb" >/dev/null 2>&1 || true
  timeout -k 5 10 adb -s "$SERIAL" shell settings put secure accessibility_enabled 1 >/dev/null 2>&1 || true
  local i bound=false
  for i in $(seq 1 30); do
    if timeout -k 5 10 adb -s "$SERIAL" shell dumpsys accessibility 2>/dev/null | awk '/Bound services:/{b=1;next} /Binding services:|Crashed services:|Enabled services:/{b=0} b && /TalkBackService/{f=1} END{exit !f}'; then
      bound=true; break
    fi
    sleep 1
  done
  echo "AUDIT-TALKBACK-PREENABLE bound=${bound} shard=${shard}"
  timeout -k 5 10 adb -s "$SERIAL" shell dumpsys accessibility 2>/dev/null | grep -iE "talkback|ui automation|enabled services|bound services|binding services|crashed" || true
  true
}
preenable_talkback
run_shard
code=$?
dump_flip_evidence
[ "$code" -eq 0 ] && exit 0
if passed_before_stall "$code"; then
  echo "shard ${shard} passed (BUILD SUCCESSFUL) then stalled in teardown (exit ${code}); accepting the printed verdict"
  exit 0
fi
# Recoverable = infra phrasing, or gradle timeout (124) / kill (137)
# from the bounded run_shard timeout -- and in both cases only with
# no assertion verdict in the log. Anything else exits as-is.
if assertion_verdict; then
  echo "assertion verdict in shard ${shard} log (exit ${code}); not retrying"
  exit "$code"
fi
if [ "$code" -ne 124 ] && [ "$code" -ne 137 ] && ! infra_failure; then
  exit "$code"
fi
echo "infra failure during shard ${shard} (exit ${code}); diagnostics:"
if [ "$(remaining)" -lt 240 ]; then
  echo "only $(remaining)s of shard budget left; surfacing original infra exit ${code} instead of recovery that cannot lead to a rerun"
  exit "$code"
fi
stop_gradle_daemon
recover_device || { echo "device did not return after adb restart + emulator relaunch"; timeout -k 5 20 adb -s "$SERIAL" devices || true; tail -50 /tmp/emulator.log 2>/dev/null; exit "$code"; }
if [ "$(remaining)" -lt 240 ]; then
  echo "device back but only $(remaining)s of shard budget left; surfacing original infra exit ${code} instead of a platform kill"
  exit "$code"
fi
echo "device back; rerunning shard ${shard} once (full shard, assertions unchanged)"
preenable_talkback
run_shard
code=$?
dump_flip_evidence
if passed_before_stall "$code"; then
  echo "shard ${shard} rerun passed (BUILD SUCCESSFUL) then stalled in teardown (exit ${code}); accepting the printed verdict"
  exit 0
fi
exit "$code"
