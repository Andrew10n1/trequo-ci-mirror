#!/usr/bin/env bash
# Provision the X11/GL/audio runtime libraries the Android emulator
# and Robolectric native graphics link against, on minimal hosted
# Linux images (Buildkite linux-small, Ubuntu 22.04).
#
# Why this exists (2026-12-26): the emulator binary links libX11 and
# friends unconditionally -- `-no-window -no-audio` does not unlink
# them -- so on an image without them it dies at startup with
# "libX11.so.6: cannot open shared object file" before KVM, boot, or
# any route is proven. Robolectric native-graphics shot classes
# (the gated cd-* renders) hit the same class through AWT/native
# runtime loading. Neither failure is an app failure, and neither
# may be soft-passed: a step that cannot load its renderer has no
# render/emulator proof to give.
#
# Usage: bash scripts/ci-x11-libs.sh [android|emulator]
# Exit 0 only if every required soname resolves after provisioning.
# Install is bounded (update 300s, install 600s, stdin closed) so a
# stall fails in minutes, never hangs to the 90 min step timeout.
#
# Overrides (tests / mirrors; defaults are production):
#   TREQUO_X11_LDCONFIG  ldconfig binary   (default ldconfig)
#   TREQUO_X11_APT_GET   apt-get binary    (default apt-get)
set -u

label="${1:-ci}"
ldconfig_bin="${TREQUO_X11_LDCONFIG:-ldconfig}"
apt_get_bin="${TREQUO_X11_APT_GET:-apt-get}"

# Sonames, not package names: the postcondition is what the dynamic
# linker can actually resolve, however the image provided it.
required_sonames="libX11.so.6 libXext.so.6 libXrender.so.1 libXtst.so.6
libXi.so.6 libXcursor.so.1 libXrandr.so.2 libXcomposite.so.1
libXdamage.so.1 libXfixes.so.3 libxkbcommon.so.0 libxkbfile.so.1
libGL.so.1 libEGL.so.1 libpulse.so.0 libasound.so.2 libnss3.so
libfontconfig.so.1 libfreetype.so.6 libdbus-1.so.3"

# Ubuntu 22.04 package names for the sonames above. libasound2 is
# the 22.04 name (24.04 renamed it libasound2t64); the fallback
# below tries both so an image bump does not re-break this.
packages="libx11-6 libxext6 libxrender1 libxtst6 libxi6 libxcursor1
libxrandr2 libxcomposite1 libxdamage1 libxfixes3 libxkbcommon0
libxkbfile1 libgl1 libegl1 libpulse0 libnss3 libfontconfig1
libfreetype6 libdbus-1-3"

missing_sonames() {
  local cache soname missing=""
  cache="$("$ldconfig_bin" -p 2>/dev/null)" || cache=""
  for soname in $required_sonames; do
    case "$cache" in
      *"$soname"*) ;;
      *) missing="$missing $soname" ;;
    esac
  done
  printf '%s' "$missing"
}

missing="$(missing_sonames)"
if [ -z "$missing" ]; then
  echo "ci-x11-libs ($label): all X11/GL runtime libraries already present"
  exit 0
fi
echo "ci-x11-libs ($label): missing runtime libraries:$missing"

if ! command -v "$apt_get_bin" >/dev/null 2>&1; then
  echo "ci-x11-libs ($label): no apt-get to provision:$missing" >&2
  echo "Renderer/emulator tier NOT PROVEN on this image; failing honestly." >&2
  exit 1
fi

export DEBIAN_FRONTEND=noninteractive
timeout -k 10 300 "$apt_get_bin" update -qq </dev/null || {
  echo "ci-x11-libs ($label): apt-get update failed/timed out" >&2; exit 1; }
# shellcheck disable=SC2086 # package list is a fixed literal above
timeout -k 10 600 "$apt_get_bin" install -y -qq --no-install-recommends \
  $packages </dev/null || {
  echo "ci-x11-libs ($label): apt-get install failed/timed out" >&2; exit 1; }
timeout -k 10 300 "$apt_get_bin" install -y -qq --no-install-recommends \
  libasound2 </dev/null 2>/dev/null \
  || timeout -k 10 300 "$apt_get_bin" install -y -qq \
       --no-install-recommends libasound2t64 </dev/null \
  || echo "ci-x11-libs ($label): no libasound2/libasound2t64 package; postcondition decides" >&2
"$ldconfig_bin" 2>/dev/null || true

missing="$(missing_sonames)"
if [ -n "$missing" ]; then
  echo "ci-x11-libs ($label): still missing after install:$missing" >&2
  echo "Renderer/emulator tier NOT PROVEN on this image; failing honestly." >&2
  exit 1
fi
echo "ci-x11-libs ($label): X11/GL runtime libraries provisioned and verified"
