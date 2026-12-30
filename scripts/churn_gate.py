#!/usr/bin/env python3
"""Churn gate: DE silent-English in string resources (proof-1831).

Wireall already gates string-name parity across values/values-en/
values-de. It does not gate the values: a German entry copied from
English passes parity while the DE UI silently shows English. This
gate counts, over every *.xml in values-en vs values-de:

- de_identical_multiword: same name, byte-identical non-empty value
  with >=2 words of 3+ letters. Baseline 0 at 0295c196 (3816 names
  per locale); any new multi-word copy-paste fails.
- de_identical_word: same name, identical value with >=1 word of 3+
  letters (legit cognates/brands: Trequo, Pause, Analyse, Coach K).
  Ratcheted at the measured baseline; growth fails, shrinkage is
  welcome and should lower the baseline in the same commit.

Counts only; this does not prove DE copy quality, layout, or that
hardcoded Java strings are translated (separate sweeps own that).
Fails closed: missing locale dir, unparseable XML, or a name present
in one locale only is an error, never a silent zero.

Run: python3 scripts/churn_gate.py [repo-root]
"""
import json
import os
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

WORD = re.compile(r"[A-Za-zÀ-ÿ]{3,}")
RES = "android/app/src/main/res"


def load_locale(res_dir, locale):
    path = Path(res_dir) / locale
    if not path.is_dir():
        raise FileNotFoundError(f"missing locale dir {path}")
    out = {}
    for f in sorted(path.glob("*.xml")):
        for el in ET.parse(f).getroot():
            name = el.get("name")
            if not name:
                continue
            if el.tag == "string":
                out[name] = ("".join(el.itertext()) or "").strip()
            elif el.tag in ("plurals", "string-array"):
                out[name] = "|".join(
                    ("".join(i.itertext()) or "").strip() for i in el)
    if not out:
        raise ValueError(f"no strings parsed in {path}")
    return out


def count(res_dir):
    en = load_locale(res_dir, "values-en")
    de = load_locale(res_dir, "values-de")
    only_en = sorted(set(en) - set(de))
    only_de = sorted(set(de) - set(en))
    if only_en or only_de:
        raise ValueError(
            f"locale name mismatch en-only={only_en[:5]} de-only={only_de[:5]}")
    identical = [k for k in en if en[k] and en[k] == de[k]]
    return {
        "de_identical_multiword": sum(
            1 for k in identical if len(WORD.findall(en[k])) >= 2),
        "de_identical_word": sum(
            1 for k in identical if len(WORD.findall(en[k])) >= 1),
    }


def main(argv):
    root = Path(argv[1]) if len(argv) > 1 else Path(
        os.environ.get("TREQUO_REPO", Path(__file__).resolve().parent.parent))
    baseline = json.loads(
        (Path(__file__).resolve().parent / "churn_baseline.json").read_text())
    try:
        counts = count(root / RES)
    except (FileNotFoundError, ValueError, ET.ParseError) as e:
        print(f"churn_gate FAILED (fail-closed): {e}")
        return 1
    bad = [f"{k}={v} > baseline {baseline[k]}"
           for k, v in counts.items() if v > baseline[k]]
    for k, v in counts.items():
        print(f"churn {k}: {v} (baseline {baseline[k]})")
    if bad:
        print("churn_gate FAILED: " + "; ".join(bad))
        return 1
    print("churn_gate PASS")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
