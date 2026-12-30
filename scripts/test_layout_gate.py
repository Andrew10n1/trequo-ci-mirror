#!/usr/bin/env python3
"""Tests for layout_gate.py (synthetic uiautomator hierarchies).

Run: python3 -m unittest discover -s scripts -p 'test_layout_gate.py'
Auto-discovered by run_python_tests_shard.py (scripts/test_*.py glob),
so the gate's own tests run in preflight python-tests with no new
preflight step.
"""
import json
import os
import sys
import tempfile
import unittest
import xml.etree.ElementTree as ET

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import layout_gate

DENSITY = 2.0  # 96px == 48dp


def node(**attrs):
    base = {"text": "", "content-desc": "", "resource-id": "",
            "clickable": "false", "scrollable": "false",
            "bounds": "[0,0][1080,2400]"}
    base.update(attrs)
    return "<node " + " ".join(
        f'{k}="{v}"' for k, v in base.items()) + ">{}</node>"


def hierarchy(*children):
    inner = "".join(children)
    return ET.fromstring(
        '<hierarchy rotation="0">'
        + node(bounds="[0,0][1080,2400]").format(inner)
        + "</hierarchy>")


DOCK = node(**{"resource-id": "com.pitchcraft.coach:id/dock",
               "bounds": "[0,2200][1080,2400]"}).format(
    node(text="Home", clickable="true",
         bounds="[0,2200][270,2400]").format(""))
TITLE = node(text="Train tonight", bounds="[48,96][700,180]").format("")


class LayoutGateTest(unittest.TestCase):
    def analyse(self, root, **kw):
        return layout_gate.analyse(root, DENSITY, **kw)

    def test_clean_surface_all_zero(self):
        counts, problems = self.analyse(hierarchy(TITLE, DOCK),
                                        require_dock=True)
        self.assertEqual(problems, [])
        self.assertEqual(counts["dock_found"], 1)
        for key in layout_gate.GATED:
            self.assertEqual(counts[key], 0, key)
        self.assertEqual(counts["above_fold_words"], 3)  # +Home in dock

    def test_dock_overlap_counts_outside_node_only(self):
        cta = node(text="Start", clickable="true",
                   bounds="[48,2100][1032,2300]").format("")
        counts, _ = self.analyse(hierarchy(TITLE, cta, DOCK))
        self.assertEqual(counts["dock_overlap"], 1)

    def test_edge_clip_side_and_bottom_but_not_scroller(self):
        side = node(text="Clipped", bounds="[-40,300][600,380]").format("")
        bottom = node(text="Under dock", clickable="true",
                      bounds="[48,2350][1032,2480]").format("")
        scrolled = node(scrollable="true",
                        bounds="[0,200][1080,2200]").format(
            node(text="Below fold", bounds="[48,2300][700,2450]").format(""))
        counts, _ = self.analyse(hierarchy(side, bottom, scrolled))
        self.assertEqual(counts["edge_clip"], 2)

    def test_touch_target_below_48dp(self):
        small = node(text="x", clickable="true",
                     bounds="[48,300][120,396]").format("")  # 36dp wide
        exact = node(text="y", clickable="true",
                     bounds="[48,500][144,596]").format("")  # 48dp exact
        counts, _ = self.analyse(hierarchy(small, exact))
        self.assertEqual(counts["touch_target_below_48dp"], 1)

    def test_unlabelled_clickable_and_child_label(self):
        bare = node(clickable="true", bounds="[48,300][300,500]").format("")
        labelled = node(clickable="true",
                        bounds="[48,600][300,800]").format(
            node(text="Open", bounds="[48,600][300,800]").format(""))
        described = node(clickable="true", **{"content-desc": "Close"},
                         bounds="[48,900][300,1100]").format("")
        counts, _ = self.analyse(hierarchy(bare, labelled, described))
        self.assertEqual(counts["unlabelled_clickable"], 1)

    def test_above_fold_words_over_budget(self):
        wall = node(text=" ".join(["word"] * 30),
                    bounds="[48,96][1032,400]").format("")
        counts, _ = self.analyse(hierarchy(wall), word_budget=25)
        self.assertEqual(counts["above_fold_words"], 30)
        self.assertEqual(counts["above_fold_words_over"], 5)

    def test_missing_dock_fails_closed_when_required(self):
        counts, problems = self.analyse(hierarchy(TITLE), require_dock=True)
        self.assertEqual(counts["dock_found"], 0)
        self.assertTrue(problems)

    def test_cli_baseline_ratchet_and_bad_dump(self):
        cta = node(text="Start", clickable="true",
                   bounds="[48,2100][1032,2300]").format("")
        xml = ET.tostring(hierarchy(TITLE, cta, DOCK), encoding="unicode")
        with tempfile.TemporaryDirectory() as td:
            dump = os.path.join(td, "home.xml")
            with open(dump, "w", encoding="utf-8") as fh:
                fh.write(xml)
            base = os.path.join(td, "baseline.json")
            with open(base, "w", encoding="utf-8") as fh:
                json.dump({"home": {"dock_overlap": 1}}, fh)
            argv = ["--density", str(DENSITY), "--dump", f"home={dump}"]
            self.assertEqual(layout_gate.main(argv), 1)  # over zero default
            self.assertEqual(
                layout_gate.main(argv + ["--baseline", base]), 0)
            missing = ["--density", "2", "--dump", f"home={td}/nope.xml"]
            self.assertEqual(layout_gate.main(missing), 1)  # fail closed


if __name__ == "__main__":
    unittest.main()
