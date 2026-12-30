#!/usr/bin/env python3
"""Gate: every lesson has one individually authored visual scene.

Checks content/lesson-visual-scenes.json against the 570 batch specs:
exact id coverage, schema, bilingual labels, edge/beat references, and
anti-template diversity (no two lessons may share the same node-label set
+ composition + rounded geometry signature).
"""
import glob
import json
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
COMPOSITIONS = {"pitch", "half-pitch", "channel", "timeline", "tree",
                "comparison", "orbit", "grid", "ladder", "map", "lab", "board"}
KINDS = {"player", "opponent", "ball", "coach", "object", "data", "space",
         "decision", "goal", "document", "group"}
ROLES = {"focal", "support", "opponent", "context", "outcome"}
EDGE_KINDS = {"pass", "run", "press", "link", "cause", "choice", "feedback", "measure"}
BEATS = ["situation", "attention", "commit", "reveal", "transfer"]


def unit(v):
    return isinstance(v, (int, float)) and 0 <= v <= 1


def main():
    specs = []
    for path in sorted(glob.glob(os.path.join(
            ROOT, "content", "lesson-visuals", "*.json"))):
        specs += json.load(open(path, encoding="utf-8"))["lessons"]
    scenes = json.load(open(os.path.join(
        ROOT, "content", "lesson-visual-scenes.json"),
        encoding="utf-8"))["scenes"]
    errors = []
    expected = [s["id"] for s in specs]
    if set(scenes) != set(expected):
        errors.append(f"coverage {len(scenes)} != {len(expected)}; "
                      f"missing={sorted(set(expected) - set(scenes))[:8]} "
                      f"extra={sorted(set(scenes) - set(expected))[:8]}")
    signatures = {}
    for lesson_id in expected:
        scene = scenes.get(lesson_id)
        if not scene:
            continue
        def fail(msg):
            errors.append(f"{lesson_id}: {msg}")
        if scene.get("composition") not in COMPOSITIONS:
            fail("composition")
        if not str(scene.get("basis", "")).strip():
            fail("basis")
        focal = scene.get("focal") or {}
        if not (unit(focal.get("x")) and unit(focal.get("y"))
                and 0.08 <= focal.get("r", 0) <= 0.3
                and str(focal.get("labelEn", "")).strip()
                and str(focal.get("labelDe", "")).strip()):
            fail("focal")
        nodes = scene.get("nodes") or []
        if not 5 <= len(nodes) <= 9:
            fail(f"nodes={len(nodes)}")
        ids = set()
        for node in nodes:
            if node.get("id") in ids:
                fail("duplicate node id")
            ids.add(node.get("id"))
            if node.get("kind") not in KINDS or node.get("role") not in ROLES:
                fail("node kind/role")
            if not (str(node.get("labelEn", "")).strip()
                    and str(node.get("labelDe", "")).strip()):
                fail("node labels")
            if not all(unit(node.get(k)) for k in ("x", "y", "x2", "y2")):
                fail("node coords")
        edges = scene.get("edges") or []
        if not 4 <= len(edges) <= 9:
            fail(f"edges={len(edges)}")
        for edge in edges:
            if edge.get("from") not in ids or edge.get("to") not in ids:
                fail("edge ref")
            if edge.get("kind") not in EDGE_KINDS:
                fail("edge kind")
            if not -0.35 <= edge.get("curve", 99) <= 0.35:
                fail("edge curve")
        zones = scene.get("zones") or []
        if not 1 <= len(zones) <= 3:
            fail(f"zones={len(zones)}")
        beats = scene.get("beats") or {}
        for beat in BEATS:
            if (beats.get(beat) or {}).get("focus") not in ids:
                fail(f"beat {beat} focus")
        signature = (
            scene.get("composition"),
            tuple(sorted(n["labelEn"].lower() for n in nodes)),
            tuple(sorted((round(n["x"], 1), round(n["y"], 1)) for n in nodes)),
        )
        if signature in signatures:
            fail(f"template duplicate of {signatures[signature]}")
        signatures[signature] = lesson_id
    if errors:
        print("lesson-visual-scenes FAIL")
        for error in errors[:40]:
            print(" ", error)
        return 1
    print(f"lesson-visual-scenes PASS {len(scenes)}/570 individual scenes")
    return 0


if __name__ == "__main__":
    sys.exit(main())
