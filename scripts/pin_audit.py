#!/usr/bin/env python3
"""Implementation-pinning audit (verify P2-5; widened bugscan lane F-05).

Counts test-tree pins that break on intentional change rather than on
behaviour: tests reading production source files, and exact-string
contains/startsWith/endsWith assertions. Printed to the CI summary each
run; growth past CEILING fails CI. Lower the ceiling as pins are replaced
by behaviour assertions; never raise it (baseline_ratchet enforces
shrink-only vs the base SHA, with one measured-at-base recalibration path
for pattern widening: a raised ceiling is allowed only up to the count the
NEW patterns measure in the BASE tree, so widening cannot hide new pins).

Lane F found the old patterns counted 1,123 of a true ~2,181 Java pins:
`assertTrue(x.headline().contains("..."))` (receiver with a call) never
matched `[^)]*`, assertFalse/startsWith/ok(...) forms were uncounted, and
Paths.get("android/...") / getResourceAsStream source reads were missed.
JS test source reads (readFileSync in *.test.js) are now counted too.
CEILING 2255 = 2,181 Java + 74 JS measured 2026-12-24 on the partial9
integration tree (bugscan fix-all lane 4). Integrator: re-measure on the
merged tree and lower (never raise) if other lanes changed the count.
Behaviour assertions are not pins and are not counted.
Usage: pin_audit.py [test_root]
"""
import re, sys
from pathlib import Path

CEILING = 2255  # honest re-baseline 2026-12-24 (lane F-05); shrink-only
PATTERNS = {
    # One count per matching line: Files.readAllBytes(Paths.get(...)) is
    # one source-reading pin, not two.
    "source_reading": re.compile(
        r"Files\.(readAllBytes|readString|readAllLines)"
        r"|new File\(\"(?:src/|\.\./|android/|content/)"
        r"|Paths\.get\(\"|getResourceAsStream\("),
    # Receiver may itself be a call: [^\n;]* instead of [^)]*.
    "exact_string_pin": re.compile(
        r"(?:assert(?:True|False)|\bok)\b[^\n;]*"
        r"\.(?:contains|startsWith|endsWith)\(\""),
}
JS_PIN = re.compile(r"readFileSync\(")
JS_DIRS = ("tests", "api", "tools", "cloudflare")


def audit(root):
    counts = {k: 0 for k in PATTERNS}
    files = 0
    for p in sorted(root.rglob("*.java")):
        files += 1
        for line in p.read_text(encoding="utf-8", errors="replace").splitlines():
            if PATTERNS["source_reading"].search(line):
                counts["source_reading"] += 1
            counts["exact_string_pin"] += len(
                PATTERNS["exact_string_pin"].findall(line))
    return files, counts


def audit_js(repo_root):
    """readFileSync pins in JS tests (lane F-05: previously unaudited)."""
    total = 0
    for d in JS_DIRS:
        base = repo_root / d
        if not base.is_dir():
            continue
        for p in sorted(base.rglob("*.test.js")):
            total += len(JS_PIN.findall(
                p.read_text(encoding="utf-8", errors="replace")))
    return total


def measure(repo_root):
    """Total pins (Java + JS) in a repo tree; used by baseline_ratchet
    to measure the base tree with current patterns."""
    files, counts = audit(repo_root / "android/app/src/test")
    return files, counts, audit_js(repo_root)


def main(argv):
    root = Path(argv[1] if len(argv) > 1 else "android/app/src/test")
    if not root.is_dir():
        print(f"Pin audit: NOT run (no test tree at {root})")
        return 1
    files, counts = audit(root)
    # JS pins only when auditing the default in-repo test tree, so a
    # caller pointing at a scratch tree gets exactly that tree counted.
    js = audit_js(Path(".")) if len(argv) <= 1 else 0
    total = sum(counts.values()) + js
    print(f"Implementation-pinning audit: {total} pins in {files} test "
          f"files ({counts['source_reading']} source-reading, "
          f"{counts['exact_string_pin']} exact-string, {js} JS readFileSync"
          + ("" if CEILING is None else f"; ceiling {CEILING}") + ")")
    if CEILING is not None and total > CEILING:
        print("FAIL: pin count grew past ceiling; assert behaviour instead")
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
