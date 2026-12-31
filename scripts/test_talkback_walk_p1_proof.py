#!/usr/bin/env python3
"""TalkBack-walk P1 pins: 59/59 routes checks 14+15, dialog
trap, service-required fail-closed (fix-all 2026-12-31).
Source pins only; emulator TalkBack run is the proof tier."""
import os, unittest
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8") as f: return f.read()
class TalkBackWalkP1ProofTest(unittest.TestCase):
    def test_talkback_walk_59_of_59_and_dialog_trap(self):
        src = read("android/app/src/androidTest/java/com/pitchcraft/coach/TrequoVideoInstrumentation.java")
        for m in ("talkBackWalkAllRoutes","dialogFocusTrap","AUDIT-TALKBACK-WALK done",
                  "AUDIT-TALKBACK-DIALOG done","union=59/59","trequoTalkBack",
                  "ACTION_ACCESSIBILITY_FOCUS","final int total = 18",
                  "FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES",
                  "AUDIT-MOTION-WARM","target: google_apis","AUDIT-MOTION-PRESENT",
                  "AUDIT-ANR-DISMISS","pm enable ","AUDIT-TALKBACK-DUMPSYS",
                  "getInstalledAccessibilityServiceList",
                  "settings delete secure enabled_accessibility_services",
                  "pm enable --user 0","retoggle","AUDIT-ANR-CLEAR",
                  "clearSystemDialogs","talkBackBoundInDumpsys",
                  "via=dumpsys","method=","user_setup_complete",
                  "device_provisioned","forceStopLauncher","isEmulator",
                  "com.google.android.apps.nexuslauncher","stableMs=",
                  "getPixels","componentState",
                  "adoptShellPermissionIdentity",
                  "CHANGE_COMPONENT_ENABLED_STATE",
                  "setComponentEnabledSetting",
                  "getComponentEnabledSetting",
                  "writeTalkBackSettings(tbFull)",
                  "enabledComponents","disabledComponents",
                  "AUDIT-TALKBACK-AMSLOG","uiAutomationFlags",
                  "samplePixelsScaled","AUDIT-TALKBACK-PREENABLE",
                  "via=dumpsys-prebound","label=TalkBack",
                  # Redfix85: no-arg getUiAutomation() is
                  # getUiAutomation(0) and flipped the
                  # connection back to suppressing flags at
                  # every call site incl. shell(), unbinding
                  # the pre-bound TalkBack before check16 and
                  # inside the prebound check itself. The
                  # override is the single chokepoint; the
                  # probe preserves before any retoggle.
                  "public android.app.UiAutomation getUiAutomation()",
                  "preboundProbe","via=am-prebound",
                  "AUDIT-TALKBACK-PREBOUND where=onStart",
                  # Redfix86: Pixel Launcher ANR was the active
                  # window through traversal prep, motion and
                  # chain TalkBack (focusable=3 ANR nodes), and
                  # the dock-shrink injected swipe targeted that
                  # system window -> injection uid failure. The
                  # sweep must run before each of those checks
                  # and immediately before the injected swipe.
                  'clearSystemDialogs("traversal-prep")',
                  'clearSystemDialogs("motion")',
                  'clearSystemDialogs("motion-dock")',
                  'clearSystemDialogs("chain-talkback")',
                  # Redfix87: TalkBack bound reaching reduced
                  # motion moved its focus-recovery highlight
                  # inside the capture window (firstMid=0.0,
                  # midLast=0.774); focus must be pinned to
                  # persistent dock chrome before the motion
                  # sequences and again before reduced, and
                  # the assert log must name interval diffs +
                  # end focus. Floors/ceiling unchanged.
                  'pinAccessibilityFocusToDock("motion")',
                  'pinAccessibilityFocusToDock("reduced")',
                  "AUDIT-MOTION-FOCUS-PIN",
                  "accessibilityFocusDescription",
                  "intervals="):
            self.assertIn(m, src)
        # Proof train89: shard0 video stub tier synthesises the
        # clip on-device (mirror excludes the androidTest asset)
        # and check18 executes APK-identity/perf/import-fuzz
        # exact-head on shard0. Stub pass must stay labelled.
        for m in ("AUDIT-VIDEO-CLIP source=synthesised",
                  "AUDIT-VIDEO-CLIP source=asset",
                  "tier=stub-shell","AUDIT-VIDEO-SHELL",
                  "synthesiseClip","fillTestPattern",
                  "apkIdentityPerfFuzzGate","AUDIT-APK-IDENTITY",
                  "AUDIT-IMPORT-FUZZ cases=5/5","AUDIT-PERF",
                  "APK_CERT_PIN","unrecorded-execute-only",
                  "n <= 8 || n == 18"):
            self.assertIn(m, src)
        sh = read("scripts/talkback-emulator.sh")
        for m in ("enabled_accessibility_services","com.google.android.marvin.talkback",
                  "trap restore EXIT","59/59","settings delete secure",
                  "pm enable --user 0","dumpsys accessibility",
                  "user_setup_complete","device_provisioned",
                  "talkback_bound","Bound services",
                  "enabledComponents","disabledComponents",
                  "label=TalkBack"):
            self.assertIn(m, sh)
        shard = read("scripts/run-connected-shard.sh")
        # Single invocation (redfix84): train84 mirror inlined
        # pre-enable as emulator-runner script lines, each in
        # its own sh -c, so bound was lost (bound= empty). The
        # shard runner must invoke the checked-in script once
        # per attempt and never inline the steps again.
        for m in ("preenable_talkback","talkback-preenable.sh",
                  'SHARD="$shard"'):
            self.assertIn(m, shard)
        self.assertEqual(shard.count("talkback-preenable.sh"), 3,
                         "comment x2 + single invocation only")
        pre = read("scripts/talkback-preenable.sh")
        for m in ("AUDIT-TALKBACK-PREENABLE bound=${bound}",
                  "bound=false","Bound services","label=TalkBack",
                  "enabled_accessibility_services","device_provisioned",
                  "user_setup_complete","pm enable --user 0",
                  "accessibility_enabled 1"):
            self.assertIn(m, pre)
        # Bound parse must not count the Enabled line: the
        # terminator rule clears b before the match rule.
        self.assertIn("Enabled services:", pre)
        # Redfix86: unlabelled chip rails are not focus stops.
        # A fitting HorizontalScrollView is not scrollable, so
        # focusWalk's pure-scroll exemption cannot save it
        # (train86 modelstudio). Every chip/card rail factory
        # must drop input focus like RoutePills/pageScroll.
        for rel in ("android/app/src/main/java/com/pitchcraft/coach/ProToolUi.java",
                    "android/app/src/main/java/com/pitchcraft/coach/EditorialUi.java",
                    "android/app/src/main/java/com/pitchcraft/coach/SignatureChips.java",
                    "android/app/src/main/java/com/pitchcraft/coach/ReviewUi.java",
                    "android/app/src/main/java/com/pitchcraft/coach/StudyLogScreen.java"):
            rail = read(rel)
            self.assertIn("HorizontalScrollView", rail)
            self.assertIn("setFocusable(false)", rail, rel)
            self.assertIn("setFocusableInTouchMode(false)", rail, rel)
if __name__ == "__main__": unittest.main()
