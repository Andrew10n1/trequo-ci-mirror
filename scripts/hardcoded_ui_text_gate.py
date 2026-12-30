#!/usr/bin/env python3
"""Churn gate: hardcoded UI text in Java (proof-2001).

churn_gate.py gates DE silent-English in string *resources*. It does
not see copy hardcoded in Java: a literal handed straight to a UI
setter renders identically in EN and DE, so DE silently shows English
(and EN copy bypasses resource review). This gate counts, over
android/app/src/main/java/**/*.java:

- setter_multiword_literals: string literals with >=2 words of 3+
  letters passed inside a direct UI text setter call (setText,
  setContentDescription, setHint, setTitle, setSubtitle, setMessage,
  setError, announceForAccessibility), including concatenated
  fragments and literals nested in a call inside the setter.
- setter_word_literals: same, >=1 such word (single-word labels).

Both are ratcheted at the measured baseline in
hardcoded_ui_text_baseline.json: growth fails, shrinkage is welcome
and should lower the baseline in the same commit. Move copy to
values/values-en/values-de resources to shrink the count.

Scope is deliberately precise, not total: custom text builders, data
copy in arrays/JSON, and literals assigned to variables first are NOT
counted (separate sweeps own those); comments and char literals are
not counted. Fails closed: a missing Java tree or unreadable baseline
is an error, never a silent zero.

Run: python3 scripts/hardcoded_ui_text_gate.py [repo-root]
"""
import json
import re
import sys
from pathlib import Path

WORD = re.compile(r"[A-Za-zÀ-ÿ]{3,}")
SETTERS = ("setText", "setContentDescription", "setHint", "setTitle",
           "setSubtitle", "setMessage", "setError",
           "announceForAccessibility")
SETTER_RE = re.compile(r"\b(" + "|".join(SETTERS) + r")\s*\(")
JAVA_DIR = "android/app/src/main/java"
BASELINE = "scripts/hardcoded_ui_text_baseline.json"
ESCAPES = {"n": "\n", "t": "\t", "r": "\r", "b": "\b", "f": "\f"}


def _decode(raw):
    out, i = [], 0
    while i < len(raw):
        if raw[i] == "\\" and i + 1 < len(raw):
            nxt = raw[i + 1]
            if nxt == "u" and i + 5 < len(raw) + 1:
                try:
                    out.append(chr(int(raw[i + 2:i + 6], 16)))
                    i += 6
                    continue
                except ValueError:
                    pass
            out.append(ESCAPES.get(nxt, nxt))
            i += 2
        else:
            out.append(raw[i])
            i += 1
    return "".join(out)


TOKEN_RE = re.compile(
    r"//[^\n]*|/\*.*?\*/"
    r"|\"\"\"(.*?)\"\"\""
    r'|"((?:\\.|[^"\\])*)"'
    r"|'(?:\\.|[^'\\])*'",
    re.S)


def literals(src):
    """Yield (offset, decoded value) for string literals, skipping
    line/block comments and char literals."""
    for m in TOKEN_RE.finditer(src):
        if m.group(1) is not None:
            yield m.start(), m.group(1)
        elif m.group(2) is not None:
            yield m.start(), _decode(m.group(2))


def _setter_spans(src):
    """(open, close) offsets of every UI setter call, paren-matched
    while skipping literals and comments. Computed once per file so
    counting stays linear-ish over ~950 files."""
    spans = []
    for m in SETTER_RE.finditer(src):
        i, n, depth = m.end() - 1, len(src), 0
        while i < n:
            if src.startswith("//", i):
                j = src.find("\n", i)
                i = n if j < 0 else j + 1
                continue
            if src.startswith("/*", i):
                j = src.find("*/", i + 2)
                i = n if j < 0 else j + 2
                continue
            ch = src[i]
            if ch in "\"'":
                j = i + 1
                while j < n and src[j] != ch:
                    j += 2 if src[j] == "\\" else 1
                i = j + 1
                continue
            if ch == "(":
                depth += 1
            elif ch == ")":
                depth -= 1
                if depth == 0:
                    spans.append((m.end() - 1, i))
                    break
            i += 1
    return spans


def count_source(src):
    counts = {"setter_multiword_literals": 0, "setter_word_literals": 0}
    spans = _setter_spans(src)
    if not spans:
        return counts
    starts = [a for a, _ in spans]
    import bisect
    for pos, lit in literals(src):
        words = WORD.findall(lit)
        if not words:
            continue
        k = bisect.bisect_right(starts, pos) - 1
        if k < 0 or pos > spans[k][1]:
            # A later-starting span cannot contain pos if the nearest
            # earlier span already closed before it only when spans do
            # not nest across statements; check nested spans too.
            if not any(a < pos < b for a, b in spans):
                continue
        counts["setter_word_literals"] += 1
        if len(words) >= 2 and " " in lit.strip():
            counts["setter_multiword_literals"] += 1
    return counts


def count(root):
    java = Path(root) / JAVA_DIR
    if not java.is_dir():
        raise FileNotFoundError(f"missing Java tree {java}")
    total = {"setter_multiword_literals": 0, "setter_word_literals": 0}
    files = sorted(java.rglob("*.java"))
    if not files:
        raise ValueError(f"no Java files under {java}")
    for f in files:
        c = count_source(f.read_text(encoding="utf-8", errors="replace"))
        for k in total:
            total[k] += c[k]
    return total


def main(argv=None):
    root = Path(argv[0]) if argv else Path(__file__).resolve().parent.parent
    try:
        baseline = json.loads((root / BASELINE).read_text(encoding="utf-8"))
        counts = count(root)
    except (OSError, ValueError) as exc:
        print(f"hardcoded_ui_text_gate: FAILED closed: {exc}", file=sys.stderr)
        return 1
    over = {k: (counts[k], baseline.get(k, 0))
            for k in counts if counts[k] > baseline.get(k, 0)}
    print(json.dumps({"counts": counts, "baseline": baseline},
                     indent=2, sort_keys=True))
    if over:
        print(f"hardcoded_ui_text_gate: FAILED over baseline {over} "
              "(move copy to string resources, EN+DE)", file=sys.stderr)
        return 1
    print("hardcoded_ui_text_gate: PASS", file=sys.stderr)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
