#!/usr/bin/env python3
"""Clickable census ratchet pins (P0 proof lane 2026-12-31).

Static denominator floors measured exactly at base 06356a9c:
setOnClickListener 354/140 files, setClickable(true) 233/110,
contentDescription refs 990/246, 59 canonical routes. Counts may
grow (new controls) but the census denominator may never shrink
below these floors, clickable-bearing files with zero
contentDescription refs may never exceed the 4 named at base, and
ClickableCensusTest runtime baselines may never exceed the ceilings
in clickable_census_baseline.json (lower toward 0 only; -1 =
uncalibrated until integrator preflight prints exact counts).
"""
import json
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
BASE = json.loads((ROOT / "scripts" / "clickable_census_baseline.json")
                  .read_text())
MAIN = ROOT / "android/app/src/main/java"
TEST_JAVA = (ROOT / "android/app/src/test/java/com/pitchcraft/coach"
             / "ClickableCensusTest.java")


def static_counts():
    pats = {"setOnClickListener": r"setOnClickListener",
            "setClickable_true": r"setClickable\(true\)",
            "contentDescription_refs": r"[Cc]ontentDescription"}
    tot = {k: 0 for k in pats}
    files = {k: 0 for k in pats}
    zero_cd = []
    for f in sorted(MAIN.rglob("*.java")):
        t = f.read_text(errors="replace")
        c = {k: len(re.findall(v, t)) for k, v in pats.items()}
        for k, v in c.items():
            tot[k] += v
            if v:
                files[k] += 1
        if (c["setOnClickListener"] or c["setClickable_true"]) \
                and c["contentDescription_refs"] == 0:
            zero_cd.append(f.name)
    return tot, files, zero_cd


class ClickableCensusRatchetTest(unittest.TestCase):
    def test_static_denominator_never_shrinks(self):
        tot, files, _ = static_counts()
        fl = BASE["static_floors"]
        self.assertGreaterEqual(tot["setOnClickListener"],
                                fl["setOnClickListener"])
        self.assertGreaterEqual(files["setOnClickListener"],
                                fl["setOnClickListener_files"])
        self.assertGreaterEqual(tot["setClickable_true"],
                                fl["setClickable_true"])
        self.assertGreaterEqual(files["setClickable_true"],
                                fl["setClickable_true_files"])
        self.assertGreaterEqual(tot["contentDescription_refs"],
                                fl["contentDescription_refs"])
        self.assertGreaterEqual(files["contentDescription_refs"],
                                fl["contentDescription_files"])

    def test_zero_cd_clickable_files_never_grow(self):
        _, _, zero_cd = static_counts()
        self.assertLessEqual(
            set(zero_cd), set(BASE["clickable_files_zero_cd_ceiling"]),
            "new clickable file(s) with zero contentDescription refs: "
            + str(sorted(set(zero_cd)
                         - set(BASE["clickable_files_zero_cd_ceiling"]))))

    def test_runtime_baselines_never_raise(self):
        java = TEST_JAVA.read_text()
        for name, ceiling in BASE["runtime_ceilings"].items():
            m = re.search(name + r"\s*=\s*(-?\d+)\s*;", java)
            self.assertIsNotNone(m, name + " missing from census test")
            val = int(m.group(1))
            if ceiling >= 0:
                self.assertGreaterEqual(val, 0, name + " uncalibrated")
                if name == "BASELINE_CLICKABLES_FLOOR":
                    self.assertGreaterEqual(
                        val, ceiling,
                        name + " denominator floor shrank")
                else:
                    self.assertLessEqual(
                        val, ceiling,
                        name + " raised above ceiling; lower toward 0")
        routes = re.search(r"BASELINE_ROUTES\s*=\s*(\d+)\s*;", java)
        self.assertIsNotNone(routes)
        self.assertGreaterEqual(int(routes.group(1)),
                                BASE["static_floors"]["routes_canonical"])


if __name__ == "__main__":
    unittest.main()
