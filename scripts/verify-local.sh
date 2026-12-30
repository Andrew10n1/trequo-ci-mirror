#!/usr/bin/env bash
# Trequo exact-candidate verifier. Updated by Instinct, 19 December 2026.
# Usage: bash scripts/verify-local.sh [--android] [--editorial] --base <full main SHA>
#        bash scripts/verify-local.sh --fast [--changed <base>]
#                                               (dev subset via scripts/preflight.py; no base
#                                               required, dirty tree allowed, NOT exact-candidate
#                                               or pre-push evidence -- preflight.py --full is)
# Editorial status is reported separately. A software pass never releases content or verifies a device.
set -euo pipefail
cd "$(dirname "$0")/.."
base= android=0 editorial=0 fast=0 changed=
while (( $# )); do
  case "$1" in
    --base) [[ $# -gt 1 ]] || exit 2; base=$2; shift 2 ;;
    --android) android=1; shift ;;
    --editorial) editorial=1; shift ;;
    --fast) fast=1; shift ;;
    --changed) [[ $# -gt 1 ]] || exit 2; changed=$2; shift 2 ;;
    *) printf 'Unknown option: %s\n' "$1" >&2; exit 2 ;;
  esac
done
if (( fast )); then
  # Dev subset, delegated to the canonical preflight runner: same step set
  # as the old inline list, deduplicated (the inline copy listed several
  # steps twice, the second time via an undefined `step`, and died under
  # set -u), run in parallel with per-step timing. --changed <base>
  # narrows further by smart selection. Neither is exact-candidate or
  # pre-push evidence; `python3 scripts/preflight.py --full` is.
  export COACH_LIVE_TESTS=0
  if [[ -n $changed ]]; then
    exec python3 scripts/preflight.py --changed "$changed"
  else
    exec python3 scripts/preflight.py --fast
  fi
fi
[[ $base =~ ^[0-9a-f]{40}$ ]] || { echo 'Use the full expected previous main SHA with --base.' >&2; exit 2; }
head=$(git rev-parse --verify HEAD)
tree=$(git rev-parse --verify 'HEAD^{tree}')
[[ $base != "$head" ]] || { echo 'Expected previous main and candidate must be distinct.' >&2; exit 2; }
git merge-base --is-ancestor "$base" "$head" || { echo 'Expected base is not present as a candidate ancestor.' >&2; exit 2; }
[[ -z $(git status --porcelain) ]] || { echo 'Exact candidate verification requires a clean tree.' >&2; exit 2; }
LOGDIR=${VERIFY_LOG_DIR:-$(mktemp -d "${TMPDIR:-/tmp}/trequo-verify.XXXXXX")}
mkdir -p "$LOGDIR"
export COACH_LIVE_TESTS=0
fail=0
printf 'head=%s tree=%s base=%s\n' "$head" "$tree" "$base"
step() {
  local name=$1 code=0; shift
  "$@" > "$LOGDIR/$name.log" 2>&1 || code=$?
  printf '%s exit=%d\n' "$name" "$code"
  if (( code != 0 )); then fail=1; fi
}
step npm-test npm test
step rights-test npm run content:credibility:test
step npm-check npm run check
step npm-lint npm run lint
step diff-check git diff --check "$base" "$head"
step content-report npm run content:report
step python-tests python3 -I -m unittest discover -s scripts -p 'test_*.py'
step capture-compare-tests bash -c 'cd scripts/capture-compare && python3 -I -m unittest test_capture_compare'
step legacy-chrome python3 -I scripts/ui_dialog_gate.py android/app/src/main/java/com/pitchcraft/coach
step dead-code python3 -I tools/dead-code-gate.py .
step secret-scan python3 -I scripts/security_scan.py
step design-token python3 -I scripts/design_token_gate.py
step duplicate-sweep python3 -I scripts/duplicate_sweep.py --root android/app/src/main/java --baseline scripts/duplicate_baseline.json
step photo-credit python3 -I scripts/photo_credit_check.py
step python-deps python3 -I scripts/check_python_deps.py
step baseline-ratchet python3 -I scripts/baseline_ratchet.py "$base"
step docs-currency python3 -I scripts/docs_currency_gate.py
step wireall-w6 python3 -I scripts/check_wireall_gates.py .
if (( editorial )); then
  editorial_rc=0
  npm run content:gate > "$LOGDIR/editorial.log" 2>&1 || editorial_rc=$?
  printf 'editorial-release-gate exit=%d (separate from software)\n' "$editorial_rc"
else
  echo 'editorial-release-gate Not verified (not requested)'
fi
if (( android )); then
  # This manifest is plain checked-in version data; it does not install packages or authorize a runner.
  . scripts/ci-toolchain.env
  export ANDROID_HOME=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}
  if [[ -z $ANDROID_HOME || ! -f $ANDROID_HOME/platforms/android-$TREQUO_COMPILE_SDK/android.jar || ! -d $ANDROID_HOME/build-tools/$TREQUO_BUILD_TOOLS ]]; then
    printf 'android Not verified: need SDK %s and Build Tools %s\n' "$TREQUO_COMPILE_SDK" "$TREQUO_BUILD_TOOLS"
    fail=1
  else
    export ANDROID_SDK_ROOT=$ANDROID_HOME
    step android-fast bash -c 'cd android && ./gradlew testDebugUnitTest assembleDebug --continue'
    step android-shots bash -c 'cd android && ./gradlew shotsTest'
    step apk-sha256 sha256sum android/app/build/outputs/apk/debug/app-debug.apk
    step evidence-renders bash -c 'for f in cd-1x.png capture-home-settled.png capture-learn-settle.png rd-new-home.png rd-new-learn.png rd-new-analyse.png rd-new-create.png rd-new-profile.png; do test -s "android/app/build/shots/$f" || { echo "missing evidence render: $f"; exit 1; }; done; ls android/app/build/shots/capture-gallery-t*.png >/dev/null'
    step android-lint bash -c 'cd android && ./gradlew lintDebug || true'  # ratchet below decides
    step lint-ratchet python3 -I scripts/lint_ratchet.py android/app/build/reports/lint-results-debug.xml
    step evidence-gate python3 -I scripts/visual_evidence_gate.py android/app/build/shots
    step contact-sheets python3 -I scripts/render_contact_sheet.py android/app/build/shots --candidate-sha "$head" --min-count 130
    step visual-gate python3 -I scripts/visual_compare.py compare android/visual-baselines android/app/build/shots --diff-dir android/app/build/visual-diffs --unexpected warn --json-out android/app/build/visual-diffs/compare.json
  fi
else
  echo 'android Not verified (not requested)'
fi
[[ $(git rev-parse --verify HEAD) == "$head" && -z $(git status --porcelain) ]] || { echo 'Candidate changed during the run.' >&2; exit 2; }
if (( fail == 0 )); then echo 'REQUESTED SOFTWARE STEPS PASSED (local; not device evidence)'; else echo 'SOFTWARE STEPS FAILED OR REQUIRED CHECK WAS UNAVAILABLE'; fi
printf 'Private local logs: %s\n' "$LOGDIR"
exit "$fail"
