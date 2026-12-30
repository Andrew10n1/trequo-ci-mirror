#!/usr/bin/env python3
"""Lint count ratchet (verify P1-3 + C-29): Android lint debt may only shrink.

Parses lint-results-debug.xml, compares error/warning counts with the
ceilings in scripts/lint_baseline_counts.json (202/755 at CI #1058), and
fails if either count exceeds its ceiling. Ceilings themselves may only
fall (baseline_ratchet.py, no calibration path), so this cannot hide new
lint errors the way an unreviewed lint-baseline.xml could. Ceilings
are 0/0. The reviewed baseline file landed 2026-12-28 holding exactly
one issue (OldTargetApi, targetSdk 36; docs/old-target-api-36.md).
Lint then emits one informational LintBaseline pseudo-issue ("1
warning filtered by baseline") in the report XML. On a toolchain
whose lint does not know a newer API (Buildkite #210), the same
reviewed entry instead emits LintBaselineFixed as a Warning. Neither
pseudo-issue is lint debt and neither must trip the 0/0 ceilings or
per-ID ceilings, so both are excluded from counts/by_id -- but only
while the baseline file
still holds exactly the reviewed issue list below. Any other
baseline content fails here, so excluding the pseudo-issue cannot
hide new debt added to the baseline.
Per-issue-ID ceilings (scripts/lint_issue_ceilings.json, solve-partials
2026-12-22) stop new debt in one ID hiding under a falling total. The
file ships empty because no lint report was readable when it was added
(CI #1062 log 404); the CI lint-baseline dispatch step emits the first
ceilings from a real report (--write-ceilings) for review and commit.
Usage: lint_ratchet.py [lint-results-debug.xml] [--write-ceilings PATH]
Exit 0 within ceilings / 1 exceeded or report missing / 2 usage.
"""
import json, sys
import xml.etree.ElementTree as ET
from pathlib import Path

# The only issues allowed in android/app/lint-baseline.xml, reviewed
# issue by issue (2026-12-28). Adding one needs the same review and
# an explicit edit here; that edit is the audit trail.
REVIEWED_BASELINE_IDS = ["OldTargetApi"]

def baseline_issue_ids(report):
    """Issue IDs in the lint baseline beside the app module, or
    None when no baseline file exists. Report path is
    android/app/build/reports/lint-results-debug.xml, so the module
    dir is three parents up; fall back to the repo-root layout."""
    candidates = [report.resolve().parents[2] / "lint-baseline.xml",
                  Path("android/app/lint-baseline.xml")]
    for cand in candidates:
        if cand.is_file():
            root = ET.parse(cand).getroot()
            return [i.get("id", "?") for i in root.iter("issue")]
    return None

def counts(report):
    root = ET.parse(report).getroot()
    errors = warnings = 0
    by_id = {}
    for issue in root.iter("issue"):
        sev = issue.get("severity", "")
        by_id[issue.get("id", "?")] = by_id.get(issue.get("id", "?"), 0) + 1
        if sev in ("Error", "Fatal"):
            errors += 1
        elif sev == "Warning":
            warnings += 1
    return errors, warnings, by_id

def main(argv):
    report = Path(argv[1] if len(argv) > 1 else
                  "android/app/build/reports/lint-results-debug.xml")
    ceilings = json.loads((Path(__file__).parent /
                           "lint_baseline_counts.json").read_text())
    if not report.is_file():
        print(f"Android lint: NOT passing (no lint report at {report}; "
              "lint step did not produce one)")
        return 1
    errors, warnings, by_id = counts(report)
    # LintBaseline pseudo-issue: informational, not debt (see module
    # docstring). Exclude it only under the reviewed-baseline guard.
    pseudo = by_id.pop("LintBaseline", 0)
    fixed = by_id.pop("LintBaselineFixed", 0)
    # LintBaselineFixed carries Warning severity, so it inflated the
    # warning total (Buildkite #210: warnings=1 > ceiling 0) even
    # though it only reports the reviewed entry was not needed on
    # that toolchain. Remove it from the total; ceiling stays 0.
    warnings = max(0, warnings - fixed)
    pseudo += fixed
    base_ids = baseline_issue_ids(report)
    if pseudo or base_ids is not None:
        if base_ids != REVIEWED_BASELINE_IDS:
            print(f"FAIL: lint-baseline.xml holds {base_ids}, reviewed "
                  f"list is {REVIEWED_BASELINE_IDS}; review issue by "
                  "issue before changing either")
            return 1
        if pseudo:
            print(f"LintBaseline/LintBaselineFixed pseudo-issue x{pseudo} "
                  f"excluded (reviewed baseline: {base_ids})")
    top = ", ".join(f"{k}={v}" for k, v in
                    sorted(by_id.items(), key=lambda kv: -kv[1])[:8])
    print(f"Android lint: {errors} errors / {warnings} warnings "
          f"(ceilings {ceilings['errors']}/{ceilings['warnings']}; "
          f"top issues: {top or 'none'})")
    if errors > ceilings["errors"] or warnings > ceilings["warnings"]:
        print("FAIL: lint debt grew past its ceiling; fix the new "
              "findings, do not raise the ceiling")
        return 1
    if errors < ceilings["errors"] or warnings < ceilings["warnings"]:
        print("Lint debt shrank: lower scripts/lint_baseline_counts.json "
              "to the new counts in the same commit")
    # Per-issue-ID ceilings: a new ID, or growth in a known ID, fails
    # even when the totals stay under their ceilings.
    id_path = Path(__file__).parent / "lint_issue_ceilings.json"
    if "--write-ceilings" in argv:
        out = Path(argv[argv.index("--write-ceilings") + 1])
        out.write_text(json.dumps(dict(sorted(by_id.items())), indent=2) + "\n")
        print(f"lint issue ceilings written to {out}: {len(by_id)} ids")
    elif id_path.is_file():
        try:
            id_ceilings = json.loads(id_path.read_text())
        except (OSError, json.JSONDecodeError):
            print("FAIL: scripts/lint_issue_ceilings.json unreadable")
            return 1
        if id_ceilings:
            bad = [f"{k}={v} > ceiling {id_ceilings.get(k, 0)}"
                   for k, v in sorted(by_id.items())
                   if v > id_ceilings.get(k, 0)]
            for b in bad:
                print("FAIL: lint issue grew:", b)
            if bad:
                return 1
    return 0

if __name__ == "__main__":
    sys.exit(main(sys.argv))
