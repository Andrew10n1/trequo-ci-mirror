#!/usr/bin/env bash
# One unit-test shard on Buildkite linux-small (2 vCPU / 4 GB).
# Build #67 root cause: the whole fast tier (4920 tests, 792 classes)
# in ONE fork on 2 vCPU cannot finish inside the 1200s phase bound;
# the OVERFLOW kill was throughput, not a hang. Four parallel shard
# steps (first-letter ranges in android/app/build.gradle, union =
# full fast tier) each run ~1/4 of the classes on their own agent.
# Usage: ci-unit-shard.sh <0|1|2|3>
# Buildkite #210 OOM daemon: fork heap 1024m->896m and forkEvery
# 40->20 so Robolectric sandbox/metaspace accumulation restarts
# twice as often; build JVM stays 896m (compile-proven warm).
# Buildkite #212: shards OOM again; fork 896->768m, forkEvery
# 20->10, and the build JVM gets the metaspace/code/direct caps
# it lacked (defaults are unbounded metaspace on a 4 GB shape),
# G1 + ExitOnOutOfMemoryError, build-cache/VFS-watch off cold.
set -euo pipefail
SHARD="${1:?shard 0..3}"
echo "BUILDKITE_COMMIT=$BUILDKITE_COMMIT HEAD=$(git rev-parse HEAD) SHARD=$SHARD"
test "$(git rev-parse HEAD)" = "$BUILDKITE_COMMIT"
export TREQUO_EXPECTED_SHA="$BUILDKITE_COMMIT"
command -v python3 >/dev/null 2>&1 || { apt-get update -qq && apt-get install -y -qq python3 python3-pip; }
command -v unzip >/dev/null 2>&1 || { apt-get update -qq && apt-get install -y -qq unzip; }
. scripts/ci-java21.sh
. scripts/ci-android-sdk.sh "platform-tools" "platforms;android-36" "build-tools;36.0.0"
bash scripts/ci-x11-libs.sh android
export QT_QPA_PLATFORM=offscreen
unset DISPLAY XAUTHORITY || true
du -sh /root/.gradle/caches /root/.gradle/wrapper /opt/android-sdk /opt/jdk21 2>/dev/null || true
echo "=== unit shard $SHARD (timeout 1200s, $(date -u +%H:%M:%SZ)) ==="
free -m || true
rc=0
(cd android && TREQUO_VERSION_CODE="$BUILDKITE_BUILD_NUMBER" timeout -k 30 1200 ./gradlew --no-daemon --console=plain --max-workers=1 -Dorg.gradle.parallel=false -Dorg.gradle.workers.max=1 "-Dorg.gradle.jvmargs=-Xmx896m -XX:MaxMetaspaceSize=320m -XX:ReservedCodeCacheSize=96m -XX:MaxDirectMemorySize=128m -XX:+UseG1GC -XX:MaxGCPauseMillis=200 -XX:+ExitOnOutOfMemoryError -Xss512k -Dfile.encoding=UTF-8 -Djava.awt.headless=true" -Dorg.gradle.caching=false -Dorg.gradle.vfs.watch=false -PtrequoTestForks=1 -PtrequoTestHeap=768m -PtrequoForkEvery=10 -PtrequoUnitShard="$SHARD" testDebugUnitTest) || rc=$?
echo "unit shard $SHARD exit=$rc (124 = phase timeout, 137 = OOM on 4 GB shape)"
if [ "$rc" != "0" ]; then free -m || true; fi
exit "$rc"
