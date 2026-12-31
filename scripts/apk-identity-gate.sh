#!/usr/bin/env bash
# APK install/upgrade/signing identity gate (P1 fix-all
# 2026-12-31; was missing 1 of 2/36 in the detail matrix:
# signing keyword 0 test refs, no fingerprint pin).
#
# What it proves, on a free emulator, no owner testing:
#   1. apksigner verify passes on old + new APK (v2/v3 schemes).
#   2. Signer cert SHA-256 fingerprint is IDENTICAL old vs new
#      and equals the pin in scripts/apk-cert-fingerprint.txt
#      (or $TREQUO_CERT_SHA256). No pin = fail closed: the
#      integrator records the pin from the first verified
#      install APK; a fingerprint is never invented here.
#   3. Package id + versionCode read back via aapt2 badging;
#      new versionCode must be > old (real upgrade, not reinstall).
#   4. adb install -r upgrade preserves app data: a marker
#      written into app-private storage after installing old
#      must survive installing new over it, and the app must
#      still launch (MainActivity resumed, no fatal in logcat).
#
# Usage: scripts/apk-identity-gate.sh OLD.apk NEW.apk
# Env: APKSIGNER, AAPT2 (default: from PATH / Android SDK),
#      TREQUO_CERT_SHA256 pin override, ADB_SERIAL for emulator.
set -euo pipefail
OLD=${1:?usage: apk-identity-gate.sh OLD.apk NEW.apk}
NEW=${2:?usage: apk-identity-gate.sh OLD.apk NEW.apk}
PKG=com.pitchcraft.coach
APKSIGNER=${APKSIGNER:-apksigner}
AAPT2=${AAPT2:-aapt2}
PIN_FILE="$(dirname "$0")/apk-cert-fingerprint.txt"
PIN=${TREQUO_CERT_SHA256:-}
if [ -z "$PIN" ] && [ -f "$PIN_FILE" ]; then
  PIN=$(grep -Eo '[0-9a-fA-F]{64}' "$PIN_FILE" | head -1 || true)
fi
if [ -z "$PIN" ]; then
  echo "FAIL: no cert fingerprint pin (set TREQUO_CERT_SHA256 or" >&2
  echo "record scripts/apk-cert-fingerprint.txt from the first" >&2
  echo "verified install APK). Refusing to guess identity." >&2
  exit 2
fi
PIN=$(echo "$PIN" | tr 'A-F' 'a-f')

cert_sha() { # $1=apk -> signer cert sha256 lowercase hex
  "$APKSIGNER" verify --verbose --print-certs "$1" \
    | grep -i "Signer #1 certificate SHA-256 digest" \
    | grep -Eo '[0-9a-fA-F]{64}' | head -1 | tr 'A-F' 'a-f'
}
badging() { "$AAPT2" dump badging "$1" | head -1; }
# Anchor on a space: unanchored name= also matches
# platformBuildVersionName=/compileSdkVersionCodename=.
field() { echo "$1" | sed -n "s/.* $2='\([^']*\)'.*/\1/p"; }

for apk in "$OLD" "$NEW"; do
  echo "== apksigner verify $apk =="
  "$APKSIGNER" verify --verbose "$apk"
done
OLD_CERT=$(cert_sha "$OLD"); NEW_CERT=$(cert_sha "$NEW")
echo "old cert sha256=$OLD_CERT"
echo "new cert sha256=$NEW_CERT"
echo "pinned       =$PIN"
[ "$OLD_CERT" = "$NEW_CERT" ] || {
  echo "FAIL: signer changed across upgrade (install would be rejected / data lost)" >&2; exit 1; }
[ "$NEW_CERT" = "$PIN" ] || {
  echo "FAIL: signer does not match pinned fingerprint" >&2; exit 1; }

OLD_BADGE=$(badging "$OLD"); NEW_BADGE=$(badging "$NEW")
OLD_PKG=$(field "$OLD_BADGE" name); NEW_PKG=$(field "$NEW_BADGE" name)
OLD_VC=$(field "$OLD_BADGE" versionCode); NEW_VC=$(field "$NEW_BADGE" versionCode)
echo "old $OLD_PKG versionCode=$OLD_VC"
echo "new $NEW_PKG versionCode=$NEW_VC"
[ "$OLD_PKG" = "$PKG" ] && [ "$NEW_PKG" = "$PKG" ] || {
  echo "FAIL: package id is not $PKG" >&2; exit 1; }
[ "$NEW_VC" -gt "$OLD_VC" ] || {
  echo "FAIL: new versionCode $NEW_VC not > old $OLD_VC (not an upgrade)" >&2; exit 1; }

echo "== emulator upgrade-preserves-data =="
adb wait-for-device
adb uninstall "$PKG" >/dev/null 2>&1 || true
adb install "$OLD"
adb shell am start -W -n "$PKG/.MainActivity" >/dev/null
sleep 3
# Marker in app-private storage. run-as needs a debuggable build
# (the debug install path); for a release APK seed via the app's
# own first-run store instead and read it back the same way --
# the gate fails closed if neither route can write the marker.
MARKER="trequo-upgrade-marker-$$"
if adb shell run-as "$PKG" sh -c "echo $MARKER > files/upgrade-marker.txt" 2>/dev/null; then
  echo "marker seeded via run-as"
else
  echo "FAIL: cannot seed data marker (non-debuggable APK and no" >&2
  echo "seed route); upgrade-preserves-data unproven, not claimed." >&2
  exit 2
fi
adb install -r "$NEW"
GOT=$(adb shell run-as "$PKG" cat files/upgrade-marker.txt | tr -d '\r\n')
[ "$GOT" = "$MARKER" ] || {
  echo "FAIL: data marker lost across upgrade: got '$GOT'" >&2; exit 1; }
INSTALLED_VC=$(adb shell dumpsys package "$PKG" \
  | grep -m1 versionCode | grep -Eo '[0-9]+' | head -1)
[ "$INSTALLED_VC" = "$NEW_VC" ] || {
  echo "FAIL: installed versionCode $INSTALLED_VC != new $NEW_VC" >&2; exit 1; }
adb logcat -c
adb shell am force-stop "$PKG"
adb shell am start -W -n "$PKG/.MainActivity" | grep -q "Status: ok" || {
  echo "FAIL: upgraded app did not launch" >&2; exit 1; }
sleep 3
if adb logcat -d -b crash | grep -q "$PKG"; then
  echo "FAIL: crash buffer mentions $PKG after upgrade launch" >&2; exit 1
fi
echo "PASS apk-identity-gate: apksigner verify old+new, cert pin match,"
echo "package $PKG versionCode $OLD_VC->$NEW_VC, install -r preserved data, launch ok"
