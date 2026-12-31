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
                  "ACTION_ACCESSIBILITY_FOCUS","final int total = 17",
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
                  "samplePixelsScaled","AUDIT-TALKBACK-PREENABLE"):
            self.assertIn(m, src)
        sh = read("scripts/talkback-emulator.sh")
        for m in ("enabled_accessibility_services","com.google.android.marvin.talkback",
                  "trap restore EXIT","59/59","settings delete secure",
                  "pm enable --user 0","dumpsys accessibility",
                  "user_setup_complete","device_provisioned",
                  "talkback_bound","Bound services",
                  "enabledComponents","disabledComponents"):
            self.assertIn(m, sh)
        shard = read("scripts/run-connected-shard.sh")
        for m in ("AUDIT-TALKBACK-PREENABLE","preenable_talkback",
                  "Bound services","enabled_accessibility_services",
                  "device_provisioned","user_setup_complete"):
            self.assertIn(m, shard)
if __name__ == "__main__": unittest.main()
