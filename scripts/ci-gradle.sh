#!/usr/bin/env bash
# Bounded Gradle proof runner for Semaphore (2026-12-26 hang).
# Main 4377dcc: android / android-release-lint / emulator /
# emulator-shard-1 all STOPPED at ~30min with no error verdict --
# work done or nearly done, then silence (BUILD SUCCESSFUL printed
# in shard-1, assembleRelease successful before lint, packageDebug
# at 96%). Same class as the 6fd8a2ad shard tee stall: Gradle's
# daemon/worker processes inherit the job's stdout pipe, so the
# runner waits for pipe EOF long after the build verdict; and the
# 1800s timeout bound equalled the ~30min platform stop, so it
# could never fire first and return a verdict.
# Fix, no gate weakened: --no-daemon (no daemon left holding fds;
# build cache still applies), output redirected to a log file with
# stdin closed (inherited fds point at a file, nothing waits on
# them), log catted after, exit code is Gradle's directly, bound
# 900s (>> longest legit proof step ~7min, matches b74bc61e caps) so a
# real hang fails with 124 and the partial log instead of STOPPED.
# TREQUO_GRADLE_TIMEOUT override is clamped to [60,900] (2026-12-26
# lane D: an unclamped env value could silently unbound the cap;
# garbage falls back to 900). Log cat is bounded and verdict-neutral.
# Usage (from repo root): bash scripts/ci-gradle.sh <name> -- <args>
set -u
name="${1:?usage: ci-gradle.sh <name> -- <gradle args>}"
shift
[ "${1:-}" = "--" ] && shift
log="/tmp/trequo-gradle-${name}.log"
bound="${TREQUO_GRADLE_TIMEOUT:-900}"
case "$bound" in ''|*[!0-9]*) bound=900 ;; esac
[ "$bound" -lt 60 ] && bound=60
[ "$bound" -gt 900 ] && bound=900
start=$(date +%s)
(cd android && timeout -k 30 "$bound" ./gradlew --no-daemon "$@") \
  >"$log" 2>&1 </dev/null
rc=$?
timeout -k 5 60 cat "$log" || true
# Best-effort cleanup of any lingering Gradle daemon/worker so no
# orphan keeps job fds or locks into the epilogue. Never fatal and
# never changes the verdict above.
timeout -k 5 20 pkill -f 'org\.gradle\.(launcher\.daemon|process\.internal\.worker)' \
  >/dev/null 2>&1 || true
echo "ci-gradle ${name}: exit=${rc} wall=$(( $(date +%s) - start ))s bound=${bound}s"
exit "$rc"
