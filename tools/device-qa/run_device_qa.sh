#!/usr/bin/env bash
# Device QA for the Android app, runnable on any branch.
#
# What it does (Robolectric, no emulator):
#   1. Renders the core pages at 390 dp and 768 dp, font scale 1.0 and 2.0 (DeviceQaMatrixTest).
#      One PNG per page goes to android/app/build/device-qa/<tag>/.
#   2. Checks touch targets (48 dp), text contrast (WCAG AA) and clipped text. Findings go to
#      android/app/build/device-qa/findings.txt.
#   3. Runs the existing accessibility lane tests (AccessibilityLane10Test).
#
# It does NOT cover: a real device or emulator, TalkBack traversal, empty/loading/error states
# (those need per-screen fixtures), or rotation on hardware.
#
# Usage:
#   tools/device-qa/run_device_qa.sh            # run, print summary, exit 0 even with findings
#   tools/device-qa/run_device_qa.sh --strict   # also exit 1 if any finding or test fails
#
# Environment:
#   ANDROID_HOME        Android SDK (or android/local.properties with sdk.dir=...)
#   GRADLE_INIT_SCRIPT  optional Gradle init script, e.g. to point repositories at a mirror when
#                       Maven Central rate-limits (429). Not needed normally.
set -u

STRICT=0
[ "${1:-}" = "--strict" ] && STRICT=1

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
ANDROID_DIR="$ROOT/android"
OUT="$ANDROID_DIR/app/build/device-qa"

if [ -z "${ANDROID_HOME:-}" ] && ! grep -q '^sdk.dir=' "$ANDROID_DIR/local.properties" 2>/dev/null; then
  echo "device-qa: set ANDROID_HOME or create android/local.properties with sdk.dir" >&2
  exit 2
fi

INIT_ARGS=()
if [ -n "${GRADLE_INIT_SCRIPT:-}" ]; then
  INIT_ARGS=(-I "$GRADLE_INIT_SCRIPT")
fi

rm -rf "$OUT"
mkdir -p "$OUT"

cd "$ANDROID_DIR" || exit 2
./gradlew "${INIT_ARGS[@]}" testDebugUnitTest \
  --tests 'com.pitchcraft.coach.DeviceQaMatrixTest' \
  --tests 'com.pitchcraft.coach.AccessibilityLane10Test' \
  --console=plain
GRADLE_STATUS=$?

echo
echo "== Device QA summary =="
if [ -f "$OUT/findings.txt" ]; then
  echo "Renders:"
  find "$OUT" -name '*.png' | sed "s|$OUT/||" | sort | sed 's/^/  /'
  echo "Findings by check (page, check, detail in $OUT/findings.txt):"
  grep -v '^## ' "$OUT/findings.txt" | awk -F'\t' 'NF>=2 {print $2}' | sort | uniq -c | sed 's/^/  /'
  FINDINGS=$(grep -v '^## ' "$OUT/findings.txt" | grep -c . || true)
else
  echo "  No findings file: the matrix test did not run. See the Gradle output above."
  FINDINGS=-1
fi
echo "Gradle exit status: $GRADLE_STATUS"
echo "Not verified here: real device or emulator, TalkBack, empty/loading/error states."

if [ "$STRICT" -eq 1 ] && { [ "$GRADLE_STATUS" -ne 0 ] || [ "$FINDINGS" -ne 0 ]; }; then
  exit 1
fi
exit 0
