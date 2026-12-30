#!/usr/bin/env bash
# Local Gradle gate (tier 0: free, unlimited, runs before push so cloud
# minutes are only spent on candidates that already compile).
# Usage: bash scripts/local-gradle-gate.sh [cheap|full]
#   cheap (default, every candidate): assembleDebug + lintDebug.
#     Proven on the Muse VM 2026-12-26 (assemble 4m35s, lint 5m55s on
#     exact-main 95f21159; incremental runs are faster).
#   full (daily / when idle): cheap + testDebugUnitTest + shotsTest.
#     Unit/render tiers were NOT yet proven locally when this landed;
#     a red here is a real result to report, not to skip.
# Always builds THIS repo tree (never a scratch copy: a green on the
# wrong tree is false proof). On the Muse VM it reuses the proven
# toolchain homes when present and forces the IPv4 stack: dual-stack
# loopback leaves that VM and Gradle dies with "Unexpected type tag
# 109" (root-caused 2026-12-26). Proxy props are read from the
# environment at runtime by the VM wrapper route; no secret is stored
# in this repo, and the JVM line echoing them is filtered from output.
set -euo pipefail
cd "$(dirname "$0")/.."
mode="${1:-cheap}"
case "$mode" in cheap|full) ;; *) echo "usage: $0 [cheap|full]" >&2; exit 2 ;; esac

# Muse VM toolchain homes (no-ops on a normal machine).
[ -d "$HOME/workspace/tools/jdk21" ] && export JAVA_HOME="${JAVA_HOME:-$HOME/workspace/tools/jdk21}"
[ -d "$HOME/workspace/tools/android-sdk" ] && export ANDROID_HOME="${ANDROID_HOME:-$HOME/workspace/tools/android-sdk}"
[ -d "$HOME/workspace/tools/gradle-home" ] && export GRADLE_USER_HOME="${GRADLE_USER_HOME:-$HOME/workspace/tools/gradle-home}"
export ANDROID_SDK_ROOT="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
[ -n "${JAVA_HOME:-}" ] && export PATH="$JAVA_HOME/bin:$PATH"

# Proxy props for Java (it ignores *_PROXY env vars), parsed at runtime,
# never printed. Empty on machines without a proxy in env.
PROXY_PROPS="$(python3 - <<'PY' 2>/dev/null || true
import os, urllib.parse
u = urllib.parse.urlparse(os.environ.get("HTTPS_PROXY") or os.environ.get("https_proxy") or "")
if u.hostname:
    p = [f"-Dhttps.proxyHost={u.hostname}", f"-Dhttps.proxyPort={u.port or 3128}",
         f"-Dhttp.proxyHost={u.hostname}", f"-Dhttp.proxyPort={u.port or 3128}",
         "-Dhttp.nonProxyHosts=localhost|127.0.0.1",
         "-Dhttps.nonProxyHosts=localhost|127.0.0.1"]
    if u.username:
        p += [f"-Dhttps.proxyUser={urllib.parse.unquote(u.username)}",
              f"-Dhttp.proxyUser={urllib.parse.unquote(u.username)}"]
    if u.password:
        pw = urllib.parse.unquote(u.password)
        p += ["-Dhttps.proxyPassword=" + pw, "-Dhttp.proxyPassword=" + pw]
    print(" ".join(p))
PY
)"
TRUST_PROPS=""
[ -f "$HOME/workspace/tools/gradle-home/cacerts-egress" ] && \
  TRUST_PROPS="-Djavax.net.ssl.trustStore=$HOME/workspace/tools/gradle-home/cacerts-egress -Djavax.net.ssl.trustStorePassword=changeit"
export JAVA_TOOL_OPTIONS="-Djava.net.preferIPv4Stack=true -Djdk.http.auth.tunneling.disabledSchemes= -Djdk.http.auth.proxying.disabledSchemes= ${TRUST_PROPS} ${PROXY_PROPS}"

# OOM discipline (route switch 2026-12-26): this VM is ~6-8 GB shared
# with other lanes; unit daemon died twice under RAM pressure and
# assemble+lint were only ever proven as SEPARATE invocations.
# One phase per invocation, build JVM capped per phase (overrides
# gradle.properties -Xmx2g/workers.max=4/parallel), single worker,
# forks=1. Heap budget worst phase: client 512 + build 768 + fork
# 1024 = 2.25 GB. Heavy-job flock: a second heavy lane exits 75
# instead of OOMing both. Low available RAM also exits 75 (retry in
# a quiet window) rather than producing a false red.
export GRADLE_OPTS="-Xmx512m -Dfile.encoding=UTF-8"
if command -v flock >/dev/null 2>&1; then
  exec 9>"${TMPDIR:-/tmp}/trequo-heavy.lock"
  flock -n 9 || { echo "local-gradle-gate: heavy job already running, exit 75" >&2; exit 75; }
fi
avail_kb="$(awk '/MemAvailable/ {print $2}' /proc/meminfo 2>/dev/null || echo 99999999)"
if [ "$avail_kb" -lt 1572864 ]; then
  echo "local-gradle-gate: MemAvailable ${avail_kb}kB < 1.5GB, exit 75 (quiet window)" >&2
  free -m || true; exit 75
fi
run_gradle() {
  label="$1"; heap="$2"; shift 2
  echo "=== $label (build JVM -Xmx$heap, single worker) ==="
  free -m || true
  set +e
  (cd android && ./gradlew --no-daemon --max-workers=1 -Dorg.gradle.parallel=false "-Dorg.gradle.jvmargs=-Xmx$heap -Dfile.encoding=UTF-8 -Djava.awt.headless=true" "$@") 2>&1 \
    | grep --line-buffered -v '^Picked up JAVA_TOOL_OPTIONS:'
  local rc="${PIPESTATUS[0]}"
  set -e
  if [ "$rc" != "0" ]; then echo "$label exit=$rc (137 = OOM-killed)"; free -m || true; fi
  return "$rc"
}

echo "local-gradle-gate mode=$mode HEAD=$(git rev-parse HEAD 2>/dev/null || echo unknown)"
run_gradle assembleDebug 1024m :app:assembleDebug
run_gradle lintDebug 1280m :app:lintDebug
if [ "$mode" = "full" ]; then
  run_gradle testDebugUnitTest 768m :app:testDebugUnitTest -PtrequoTestForks=1 -PtrequoTestHeap=1024m
  run_gradle shotsTest 768m shotsTest -PtrequoTestForks=1 -PtrequoTestHeap=1024m
fi
echo "local-gradle-gate $mode PASS"
