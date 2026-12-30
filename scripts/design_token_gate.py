#!/usr/bin/env python3
"""Design-token ratchet gate (refactor slice 1, 12 Dec 2026).

Behaviour-preserving tooling: counts design-system debt in the Android
sources and fails if any count rises above the recorded baseline. Debt may
only shrink. Regenerate the baseline deliberately, in the same commit as a
slice that reduces it, with --write-baseline.

Counts:
  raw_hex_outside_tokens  0xAARRGGBB literals outside token-authority files
  off_scale_dp            dp(N) literals off the 4/8 spacing scale
  kit_classes             *Ui/*Stage/*Kit presentation-authority classes
  window_insets_refs      WindowInsets references (floor, not ceiling)
  gold_hex_outside_tokens raw gold #E3C078 literals outside token files
                          (gold-once churn: a screen may spend gold once
                          via the token; a new raw literal is a second,
                          uncounted spend)
  gradient_constructions  new Linear/Radial/SweepGradient shader sites
                          (flat #201438, no gradient wash/glow churn;
                          imports alone do not count)

Usage:
  python3 scripts/design_token_gate.py [source_root]
  python3 scripts/design_token_gate.py [source_root] --write-baseline

Exit 0 = at or below baseline (and insets at or above floor), 1 = regressed,
2 = baseline missing/unreadable.
"""
import json
import re
import sys
from pathlib import Path

TOKEN_FILES = {
    "CraftGate.java", "PremiumUi.java", "TrequoTheme.java",
    "TrequoTokens.java", "EditorialUi.java", "TrequoWorld.java",
    # Scene-renderer tokens split out of PremiumUi (C-13 ceiling, 27 Dec 2026).
    "SceneTokens.java",
}
SPACING_SCALE = {0, 1, 2, 4, 8, 12, 16, 24, 32, 48, 64}
HEX_RE = re.compile(r"0x[0-9A-Fa-f]{8}\b")
DP_RE = re.compile(r"\bdp\(\s*(-?\d+)\s*\)")
# Qualified/bare two-arg forms: PremiumUi.dp(ctx, N), MockUi.dp(a, N),
# dp(a, N) via static import (pre-consolidation spellings included so
# the count is comparable across the C-14 rewrite).
DP2_RE = re.compile(
    r"(?:\b\w+\.dp(?:Float|Truncating|Px)?|(?<![\w.])dp)"
    r"\((?:[^()]|\([^()]*\))*?,\s*(-?\d+)\s*\)")
KIT_RE = re.compile(r"(Ui|Stage|Kit)\.java$")
GOLD_RE = re.compile(r"0x[0-9A-Fa-f]{2}E3C078\b|#E3C078\b", re.IGNORECASE)
GRADIENT_RE = re.compile(
    r"new\s+(?:android\.graphics\.)?(?:Linear|Radial|Sweep)Gradient\s*\(")


def count_debt(root: Path) -> dict:
    counts = {"raw_hex_outside_tokens": 0, "off_scale_dp": 0,
              "kit_classes": 0, "window_insets_refs": 0,
              "gold_hex_outside_tokens": 0, "gradient_constructions": 0}
    for path in sorted(root.rglob("*.java")):
        text = path.read_text(encoding="utf-8", errors="replace")
        if path.name not in TOKEN_FILES:
            counts["raw_hex_outside_tokens"] += len(HEX_RE.findall(text))
            counts["gold_hex_outside_tokens"] += len(GOLD_RE.findall(text))
        counts["gradient_constructions"] += len(GRADIENT_RE.findall(text))
        counts["off_scale_dp"] += sum(
            1 for n in DP_RE.findall(text) + DP2_RE.findall(text)
            if abs(int(n)) not in SPACING_SCALE)
        if KIT_RE.search(path.name):
            counts["kit_classes"] += 1
        counts["window_insets_refs"] += text.count("WindowInsets")
    return counts


def main(argv) -> int:
    unknown = [a for a in argv[1:] if a.startswith("--") and a != "--write-baseline"]
    if unknown:
        print(f"FAIL: unknown argument(s): {' '.join(unknown)}")
        return 2
    args = [a for a in argv[1:] if not a.startswith("--")]
    if len(args) > 1:
        print("FAIL: expected at most one source root")
        return 2
    root = Path(args[0]) if args else Path(
        "android/app/src/main/java/com/pitchcraft/coach")
    if not root.is_dir():
        # A missing root used to count as zero debt and PASS (and
        # --write-baseline would have recorded that zero).
        print(f"FAIL: source directory not found: {root}")
        return 2
    baseline_path = Path(__file__).with_name("design_token_baseline.json")
    counts = count_debt(root)
    if "--write-baseline" in argv:
        baseline_path.write_text(json.dumps(counts, indent=2) + "\n")
        print(f"baseline written: {counts}")
        return 0
    try:
        baseline = json.loads(baseline_path.read_text())
    except (OSError, json.JSONDecodeError) as exc:
        print(f"FAIL: baseline unreadable ({exc}); run --write-baseline "
              "on merged main and commit the result")
        return 2
    if not isinstance(baseline, dict):
        print("FAIL: baseline is not a JSON object")
        return 2
    failed = False
    for key, value in counts.items():
        base = baseline.get(key)
        if base is not None and (not isinstance(base, int) or isinstance(base, bool) or base < 0):
            print(f"FAIL: {key} baseline is not a non-negative integer: {base!r}")
            failed = True
            continue
        if base is None:
            print(f"FAIL: {key} missing from baseline")
            failed = True
        elif key == "window_insets_refs" and value < base:
            print(f"FAIL: {key} {value} < floor {base}")
            failed = True
        elif key != "window_insets_refs" and value > base:
            print(f"FAIL: {key} {value} > baseline {base} "
                  "(debt may only shrink)")
            failed = True
        else:
            print(f"ok: {key} {value} (baseline {base})")
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
