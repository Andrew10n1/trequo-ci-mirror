#!/usr/bin/env python3
"""APK-identity P1 pins: apksigner verify, cert SHA-256 pin
fail-closed, install -r preserves data (fix-all 2026-12-31;
was missing 1 of 2/36). Source pins only; emulator upgrade
run is the proof tier."""
import os, unittest
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8") as f: return f.read()
class ApkIdentityP1ProofTest(unittest.TestCase):
    def test_apk_identity_gate_contract(self):
        sh = read("scripts/apk-identity-gate.sh")
        for m in ("apksigner","verify --verbose","certificate SHA-256 digest",
                  "apk-cert-fingerprint.txt","install -r","upgrade-marker","versionCode"):
            self.assertIn(m.lower(), sh.lower())
        self.assertIn("apksigner verify --print-certs",
                      read("scripts/apk-cert-fingerprint.txt"))
if __name__ == "__main__": unittest.main()
