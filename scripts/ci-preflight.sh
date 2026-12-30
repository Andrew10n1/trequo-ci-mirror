#!/usr/bin/env bash
# Trequo hosted-candidate preflight. Updated by Instinct, 19 December 2026.
set -euo pipefail
cd "$(dirname "$0")/.."
: "${TREQUO_EXPECTED_SHA:?Exact candidate SHA is required}"
# GITHUB_ENV exists only on GitHub Actions. Semaphore/Buildkite/CircleCI/local
# do not set it, so requiring it killed every non-GitHub cloud job in prologue.
# Fallback: append export lines to TREQUO_ENV_FILE (default /tmp/trequo-env.sh,
# which the Semaphore jobs already source) so later steps still get the
# validated toolchain vars. GitHub behaviour is unchanged when GITHUB_ENV is set.
TREQUO_ENV_FILE="${TREQUO_ENV_FILE:-/tmp/trequo-env.sh}"
[[ $TREQUO_EXPECTED_SHA =~ ^[0-9a-f]{40}$ && $(git rev-parse HEAD) == "$TREQUO_EXPECTED_SHA" ]] || {
  echo 'Checkout does not match the exact full candidate SHA.' >&2; exit 2;
}
if [[ -n ${TREQUO_EXPECTED_BASE:-} ]]; then
  [[ $TREQUO_EXPECTED_BASE =~ ^[0-9a-f]{40}$ && $TREQUO_EXPECTED_BASE != "$TREQUO_EXPECTED_SHA" ]] || { echo 'Expected base must be a distinct full SHA.' >&2; exit 2; }
  # Check that the predeclared base itself is available in this limited checkout.
  git merge-base --is-ancestor "$TREQUO_EXPECTED_BASE" "$TREQUO_EXPECTED_SHA"
  git diff --check "$TREQUO_EXPECTED_BASE" "$TREQUO_EXPECTED_SHA"
fi
toolchain_vars="$(awk '
  /^#/ || /^$/ { next }
  /^(TREQUO_JAVA_DISTRIBUTION|TREQUO_JAVA_VERSION|TREQUO_NODE_VERSION|TREQUO_PYTHON_VERSION|TREQUO_COMPILE_SDK|TREQUO_BUILD_TOOLS|TREQUO_ROBOLECTRIC_VERSION|TREQUO_EMULATOR_API)=[A-Za-z0-9._-]+$/ {
    split($0, parts, "="); if (seen[parts[1]]++) exit 2; print; count++; next;
  }
  { exit 2 }
  END { if (count != 8) exit 2 }
' scripts/ci-toolchain.env)"
if [[ -n ${GITHUB_ENV:-} ]]; then
  printf '%s\n' "$toolchain_vars" >> "$GITHUB_ENV"
else
  # Values are awk-validated [A-Za-z0-9._-]+ above, safe to export unquoted.
  printf 'export %s\n' $toolchain_vars >> "$TREQUO_ENV_FILE"
  echo "GITHUB_ENV unset (non-GitHub CI); toolchain vars exported via $TREQUO_ENV_FILE"
fi
printf 'Candidate %s; tree %s\n' "$TREQUO_EXPECTED_SHA" "$(git rev-parse 'HEAD^{tree}')"
