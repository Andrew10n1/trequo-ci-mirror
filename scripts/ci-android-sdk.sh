#!/usr/bin/env bash
# Provision Android SDK packages for Buildkite hosted Linux steps,
# bounded so a stall fails in minutes, never hangs to the step timeout.
#
# Why this exists (2026-12-26): the android/emulator steps inlined the
# SDK bootstrap, duplicated, with none of the bounds Semaphore's proven
# bootstrap has (.semaphore/semaphore.yml: curl --retry/--max-time,
# timeout unzip, skip-if-present, timeout sdkmanager). Failure modes:
#   1. Unbounded cmdline-tools download: plain `curl -fsSL` -- one
#      network stall hung until the 90 min step timeout.
#   2. `unzip -q` without -o into a cache volume holding a partial
#      extract from a killed build prompts "replace?" on stdin and
#      hangs; a partial `latest/` then poisoned every later build
#      because the only check was `[ -x .../sdkmanager ]`.
#   3. sdkmanager ran on EVERY build, even with a warm cache volume:
#      `yes | sdkmanager --licenses` unbounded, then the package
#      install unbounded and reading the step's stdin -- an
#      unaccepted-license prompt or a stalled repository fetch hung
#      the step with no output and no verdict.
#   4. No postcondition: nothing asserted the platform/build-tools/
#      adb the Gradle build needs actually landed before Gradle ran.
#
# Usage: SOURCE this file from the step shell with the packages the
# step needs (it exports ANDROID_HOME and prepends the SDK tool dirs
# to PATH). JDK 21 must already be provisioned (scripts/ci-java21.sh):
#   . scripts/ci-android-sdk.sh "platform-tools" \
#       "platforms;android-36" "build-tools;36.0.0"
# Fast path: if sdkmanager verifies and every requested package is
# already present (warm cache volume), no network call is made at
# all. Otherwise licenses + install run bounded, with stdin closed
# for the install so a prompt fails fast instead of hanging. Returns
# non-zero (failing the step under `set -e`) if the SDK cannot be
# provisioned and verified; never soft-passes.
#
# Overrides (tests / mirrors; defaults are production):
#   TREQUO_ANDROID_HOME        SDK dir (default /opt/android-sdk,
#                              the cache-volume path in pipeline.yml)
#   TREQUO_CMDTOOLS_URL        cmdline-tools zip URL
#   TREQUO_SDK_INSTALL_TIMEOUT seconds for sdkmanager install (900)
#   TREQUO_SDK_LICENSE_TIMEOUT seconds for --licenses (180)

# Is one requested package already installed? Only packages this repo
# installs are mapped; an unknown package is "not present" so the
# install below always runs for it (sdkmanager itself is idempotent).
_trequo_sdk_pkg_present() {
  local home="$1" pkg="$2" rest
  case "$pkg" in
    platform-tools) [ -x "$home/platform-tools/adb" ] ;;
    emulator) [ -x "$home/emulator/emulator" ] ;;
    platforms\;*) rest="${pkg#platforms;}"
      [ -f "$home/platforms/$rest/android.jar" ] ;;
    build-tools\;*) rest="${pkg#build-tools;}"
      [ -x "$home/build-tools/$rest/aapt2" ] ;;
    system-images\;*) rest="${pkg#system-images;}"
      # system-images;android-34;google_apis;x86_64 ->
      # system-images/android-34/google_apis/x86_64/system.img
      [ -f "$home/system-images/$(printf '%s' "$rest" | tr ';' '/')/system.img" ] ;;
    cmdline-tools\;*) rest="${pkg#cmdline-tools;}"
      [ -x "$home/cmdline-tools/$rest/bin/sdkmanager" ] ;;
    *) return 1 ;;
  esac
}

# sdkmanager is usable only if it actually runs and reports a version,
# bounded and with stdin closed: an executable-but-corrupt cache entry
# (truncated extract, wrong arch) must trigger reprovisioning, not a
# cryptic failure -- or hang -- inside the package install.
_trequo_sdk_manager_ok() {
  local mgr="$1/cmdline-tools/latest/bin/sdkmanager" version
  [ -x "$mgr" ] || return 1
  version="$(timeout -k 5 60 "$mgr" --sdk_root="$1" --version </dev/null 2>/dev/null)" || return 1
  case "$version" in
    [0-9]*.[0-9]*) return 0 ;;
    *) return 1 ;;
  esac
}

_trequo_sdk_main() {
  local home="${TREQUO_ANDROID_HOME:-/opt/android-sdk}"
  local url="${TREQUO_CMDTOOLS_URL:-https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip}"
  local install_timeout="${TREQUO_SDK_INSTALL_TIMEOUT:-900}"
  local license_timeout="${TREQUO_SDK_LICENSE_TIMEOUT:-180}"
  if [ "$#" -eq 0 ]; then
    echo "ci-android-sdk: no packages requested; refusing to guess" >&2
    return 1
  fi
  local -a pkgs=("$@")
  export ANDROID_HOME="$home"
  export ANDROID_SDK_ROOT="$home"

  # 1. cmdline-tools: reuse only a verified sdkmanager. Otherwise
  #    download bounded/retrying (Semaphore-proven bounds), extract
  #    to staging with unzip -o (never an overwrite prompt), verify,
  #    only then install -- a bad fetch cannot poison the cache.
  if ! _trequo_sdk_manager_ok "$home"; then
    if [ -e "$home/cmdline-tools/latest/bin/sdkmanager" ]; then
      echo "ci-android-sdk: cached sdkmanager does not verify; reprovisioning" >&2
    fi
    local staging zip parent
    parent="$(dirname "$home")"
    if ! mkdir -p "$parent" 2>/dev/null || [ ! -w "$parent" ]; then
      echo "ci-android-sdk: $parent not writable; falling back to /tmp/android-sdk" >&2
      home="/tmp/android-sdk"; parent="/tmp"
      export ANDROID_HOME="$home" ANDROID_SDK_ROOT="$home"
    fi
    staging="$(mktemp -d "$parent/.cmdtools-staging.XXXXXX")" || return 1
    zip="$(mktemp /tmp/cmdtools.XXXXXX.zip)" || { rm -rf "$staging"; return 1; }
    echo "ci-android-sdk: downloading cmdline-tools from $url"
    if ! curl -fsSL --retry 3 --retry-delay 5 --connect-timeout 20 \
          --max-time 300 --retry-max-time 300 "$url" -o "$zip"; then
      echo "ci-android-sdk: cmdline-tools download failed (bounded retries exhausted)" >&2
      rm -rf "$staging" "$zip"; return 1
    fi
    if ! timeout -k 5 120 unzip -o -q "$zip" -d "$staging"; then
      echo "ci-android-sdk: cmdline-tools unzip failed" >&2
      rm -rf "$staging" "$zip"; return 1
    fi
    rm -f "$zip"
    if [ ! -x "$staging/cmdline-tools/bin/sdkmanager" ]; then
      echo "ci-android-sdk: downloaded zip has no cmdline-tools/bin/sdkmanager; refusing to install" >&2
      rm -rf "$staging"; return 1
    fi
    # Install into cmdline-tools/latest: clear its contents, never the
    # SDK dir itself (it is the cache-volume mountpoint). cp -a + rm
    # instead of mv: staging and target may be different filesystems.
    mkdir -p "$home/cmdline-tools/latest" || { rm -rf "$staging"; return 1; }
    find "$home/cmdline-tools/latest" -mindepth 1 -maxdepth 1 \
      -exec rm -rf {} + || { rm -rf "$staging"; return 1; }
    cp -a "$staging/cmdline-tools/." "$home/cmdline-tools/latest/" \
      || { rm -rf "$staging"; return 1; }
    rm -rf "$staging"
    if ! _trequo_sdk_manager_ok "$home"; then
      echo "ci-android-sdk: installed sdkmanager failed verification" >&2
      return 1
    fi
  fi
  local mgr="$home/cmdline-tools/latest/bin/sdkmanager"
  case ":$PATH:" in
    *":$home/cmdline-tools/latest/bin:"*) ;;
    *) export PATH="$home/cmdline-tools/latest/bin:$home/platform-tools:$home/emulator:$PATH" ;;
  esac
  echo "ci-android-sdk: sdkmanager $("$mgr" --sdk_root="$home" --version </dev/null 2>/dev/null) at $home"

  # 2. Fast path: every requested package already present (warm cache
  #    volume) -- no licenses prompt, no repository fetch, no hang.
  local pkg missing=0
  for pkg in "${pkgs[@]}"; do
    _trequo_sdk_pkg_present "$home" "$pkg" || missing=1
  done
  if [ "$missing" -eq 0 ]; then
    echo "ci-android-sdk: all requested packages already present; skipping sdkmanager install"
    return 0
  fi

  # 3. Licenses, bounded. `yes` answers the prompts; timeout kills a
  #    stalled sdkmanager (yes then dies on SIGPIPE). Failure here is
  #    not fatal by itself -- the install below is the real gate and
  #    fails fast on closed stdin if a license is still unaccepted.
  echo "ci-android-sdk: accepting licenses (bounded ${license_timeout}s)"
  yes | timeout -k 10 "$license_timeout" "$mgr" --sdk_root="$home" \
    --licenses >/dev/null 2>&1 || \
    echo "ci-android-sdk: --licenses did not complete cleanly; install will surface any unaccepted license" >&2

  # 4. Install, bounded, stdin closed: a prompt gets EOF and fails in
  #    seconds instead of hanging to the 90 min step timeout; a
  #    stalled download is killed at the bound with an honest verdict.
  echo "ci-android-sdk: installing ${pkgs[*]} (bounded ${install_timeout}s)"
  local rc=0
  timeout -k 10 "$install_timeout" "$mgr" --sdk_root="$home" \
    "${pkgs[@]}" </dev/null || rc=$?
  if [ "$rc" -ne 0 ]; then
    if [ "$rc" -eq 124 ] || [ "$rc" -eq 137 ]; then
      echo "ci-android-sdk: sdkmanager install TIMED OUT after ${install_timeout}s (rc=$rc); SDK NOT provisioned" >&2
    else
      echo "ci-android-sdk: sdkmanager install failed rc=$rc; SDK NOT provisioned" >&2
    fi
    return 1
  fi

  # 5. Postcondition: every requested package verifiably on disk
  #    before Gradle/emulator work starts.
  for pkg in "${pkgs[@]}"; do
    if ! _trequo_sdk_pkg_present "$home" "$pkg"; then
      echo "ci-android-sdk: package '$pkg' still missing after install; SDK NOT provisioned" >&2
      return 1
    fi
  done
  echo "ci-android-sdk: provisioned ${pkgs[*]}"
}

_trequo_sdk_main "$@"
