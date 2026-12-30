#!/usr/bin/env bash
# Provision a verified Temurin JDK 21 for Buildkite hosted Linux steps.
#
# Why this exists (2026-12-26): the Buildkite default Linux image
# (Ubuntu 22.04) ships docker/git-lfs/node/aws-cli and NO Java, so the
# android/emulator steps must bootstrap JDK 21 themselves (Robolectric
# SDK 36 requires Java 21; source level stays 17, see
# scripts/ci-toolchain.env). The old inline bootstrap in
# .buildkite/pipeline.yml had four failure modes, duplicated in both
# steps so a fix in one drifted from the other:
#   1. Cache poisoning: `[ -x /opt/jdk21/bin/java ]` accepted ANY
#      executable java from the cache volume -- wrong major, JRE-only
#      (no javac), wrong arch, or a truncated extract all passed the
#      check and then failed cryptically inside sdkmanager/Gradle.
#   2. Invalid JAVA_HOME: a PATH java 21 was trusted and JAVA_HOME
#      derived as dirname(dirname(readlink java)); for a distro shim
#      (/usr/bin/java) that yields JAVA_HOME=/usr, which Gradle
#      rejects as an invalid JDK directory.
#   3. Unbounded download: plain `curl -fsSL` with no retry/timeout --
#      a transient network stall hung until the 90 min step timeout
#      or failed the whole step on one blip. Semaphore's proven
#      bootstrap bounds this (--retry 3 --max-time 300); mirror it.
#   4. No postcondition: nothing asserted the provisioned java/javac
#      actually report major 21 before the expensive SDK/Gradle work.
#
# Usage: SOURCE this file from the step shell (it exports JAVA_HOME
# and prepends $JAVA_HOME/bin to PATH):
#   . scripts/ci-java21.sh
# It returns non-zero (and, under the step's `set -e`, fails the step)
# if no verified JDK 21 can be provisioned. It never soft-passes:
# a step that cannot get JDK 21 has no Android proof to give.
#
# Overrides (tests / mirrors; defaults are production):
#   TREQUO_JDK21_HOME  install/cache dir   (default /opt/jdk21)
#   TREQUO_JDK21_URL   tarball URL         (default Adoptium latest 21)
#   TREQUO_JDK21_ARCH  x64|aarch64         (default: from uname -m)

# A candidate home is a usable JDK 21 only if BOTH java and javac are
# executable there and java reports major 21. The javac requirement is
# what rejects JREs and /usr-style shim homes.
_trequo_jdk21_ok() {
  local home="$1" version
  [ -n "$home" ] && [ -x "$home/bin/java" ] && [ -x "$home/bin/javac" ] || return 1
  version="$("$home/bin/java" -version 2>&1 | head -1)" || return 1
  case "$version" in
    *'version "21.'*|*'version "21"'*) return 0 ;;
    *) return 1 ;;
  esac
}

_trequo_jdk21_use() {
  export JAVA_HOME="$1"
  case ":$PATH:" in
    *":$JAVA_HOME/bin:"*) ;;
    *) export PATH="$JAVA_HOME/bin:$PATH" ;;
  esac
  echo "JDK 21 provisioned: JAVA_HOME=$JAVA_HOME"
  "$JAVA_HOME/bin/java" -version
  "$JAVA_HOME/bin/javac" -version
}

_trequo_jdk21_main() {
  local target="${TREQUO_JDK21_HOME:-/opt/jdk21}"
  local arch="${TREQUO_JDK21_ARCH:-}"
  if [ -z "$arch" ]; then
    case "$(uname -m)" in
      x86_64|amd64) arch="x64" ;;
      aarch64|arm64) arch="aarch64" ;;
      *) echo "ci-java21: unsupported machine arch '$(uname -m)'; cannot provision JDK 21" >&2; return 1 ;;
    esac
  fi
  local url="${TREQUO_JDK21_URL:-https://api.adoptium.net/v3/binary/latest/21/ga/linux/${arch}/jdk/hotspot/normal/eclipse}"

  # 1. Cache volume hit -- only if it verifies as a real JDK 21.
  if _trequo_jdk21_ok "$target"; then
    _trequo_jdk21_use "$target"; return 0
  fi
  if [ -e "$target/bin/java" ]; then
    echo "ci-java21: cached $target is not a verified JDK 21 (wrong major/JRE/corrupt); reprovisioning" >&2
  fi

  # 2. A pre-set JAVA_HOME or PATH java -- only if the derived home
  #    verifies (javac present + major 21). Never trust the shim path.
  if _trequo_jdk21_ok "${JAVA_HOME:-}"; then
    _trequo_jdk21_use "$JAVA_HOME"; return 0
  fi
  local path_java path_home
  path_java="$(command -v java 2>/dev/null || true)"
  if [ -n "$path_java" ]; then
    path_home="$(dirname "$(dirname "$(readlink -f "$path_java")")")"
    if _trequo_jdk21_ok "$path_home"; then
      _trequo_jdk21_use "$path_home"; return 0
    fi
  fi

  # 3. Download Temurin 21, bounded like the proven Semaphore
  #    bootstrap, extract to staging, verify, only then install.
  #    Installing after verification means a bad download can never
  #    poison the cache volume for the next build.
  local staging tarball parent
  parent="$(dirname "$target")"
  if ! mkdir -p "$parent" 2>/dev/null || [ ! -w "$parent" ]; then
    echo "ci-java21: $parent not writable; falling back to /tmp/jdk21" >&2
    target="/tmp/jdk21"; parent="/tmp"
  fi
  staging="$(mktemp -d "$parent/.jdk21-staging.XXXXXX")" || return 1
  tarball="$(mktemp /tmp/jdk21.XXXXXX.tar.gz)" || { rm -rf "$staging"; return 1; }
  echo "ci-java21: downloading Temurin JDK 21 ($arch) from $url"
  if ! curl -fsSL --retry 3 --retry-delay 5 --connect-timeout 20 \
        --max-time 300 --retry-max-time 300 "$url" -o "$tarball"; then
    echo "ci-java21: JDK 21 download failed (bounded retries exhausted)" >&2
    rm -rf "$staging" "$tarball"; return 1
  fi
  if ! timeout -k 5 120 tar -xzf "$tarball" -C "$staging" --strip-components=1; then
    echo "ci-java21: JDK 21 tarball extract failed" >&2
    rm -rf "$staging" "$tarball"; return 1
  fi
  rm -f "$tarball"
  if ! _trequo_jdk21_ok "$staging"; then
    echo "ci-java21: downloaded JDK does not verify as JDK 21 with javac; refusing to install" >&2
    rm -rf "$staging"; return 1
  fi
  # Install into the (possibly cache-volume-mounted) target: clear its
  # contents, never the mountpoint itself, then move staging in.
  mkdir -p "$target" || { rm -rf "$staging"; return 1; }
  find "$target" -mindepth 1 -maxdepth 1 -exec rm -rf {} + || { rm -rf "$staging"; return 1; }
  # cp -a + rm instead of mv: staging and target may be different
  # filesystems (cache volume vs image layer).
  cp -a "$staging/." "$target/" || { rm -rf "$staging"; return 1; }
  rm -rf "$staging"
  if ! _trequo_jdk21_ok "$target"; then
    echo "ci-java21: installed JDK at $target failed verification" >&2
    return 1
  fi
  _trequo_jdk21_use "$target"
}

_trequo_jdk21_main
