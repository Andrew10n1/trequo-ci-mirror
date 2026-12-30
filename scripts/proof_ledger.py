#!/usr/bin/env python3
"""Exact-head proof ledger for Trequo CI verdicts.

Reads a JSON verdict for ONE exact commit sha, validates completeness, and
refuses to mark it PROVEN if any required field is missing or red. Emits a
ledger entry (JSON on stdout, including a markdown line) and can update the
proof line in a dashboard / checklist file between markers, idempotently.

Verdict JSON schema (all fields required unless noted):
  {
    "sha": "<hex, >=7 chars; full 40 preferred>",
    "timestamp": "<ISO-8601, optional>",
    "jobs": {"fast-gates": {"status": "passed", "duration": "02:11"},
             "android":    {"status": "passed", "duration": "11:13"},
             "emulator":   {"status": "passed", "duration": "05:43"}},
    "tests":    {"total": 123, "failed": 0, "skipped": 0},
    "lint":     {"errors": 0, "warnings": 0},
    "emulator": {"routes": "59/59", "unlabelled": 0},
    "apk":      {"name": "trequo-debug-<sha>.apk", "bytes": 19821506,
                 "sha256": "<64 hex>"},
    "renders":  {"count": 12, "inspected": true, "inspector": "parent"},
    "visual":   {"diffs": 0, "missing": 0, "untracked": 0},
    "checklist": {"total": 11, "proven_items": ["ci-apk", "..."]}
  }
  - jobs: every required job (default fast-gates,android,emulator) must be
    present with a green status (passed/success/green/ok) and a duration
    ("MM:SS", "HH:MM:SS", or seconds as a number).
  - emulator.routes: int >0, "passed/total" (must be equal), list, or
    {"passed": n, "total": n} (must be equal). unlabelled must be 0.
  - visual.*: int or list (length used); all must be 0.
  - checklist proven count is computed ONLY from the explicit proven_items
    list in the input (unique entries). It is never invented or inferred.
    Top-level "proven_items" + "checklist_total" are also accepted.
  - lint warnings are reported but only errors are red; tests skipped are
    reported but only failures are red.

Dashboard / checklist files: the proof block lives between markers
  <!-- proof-ledger:start --> ... <!-- proof-ledger:end -->
With --write the block is replaced (appended at end if markers are absent);
re-running with the same verdict changes nothing. Without --write, a
dashboard/checklist percentage that differs from the computed checklist
percentage is flagged stale (looked up in the marker block first, else on a
line mentioning checklist/proven).

Exit codes: 0 = proven and no stale files (or stale files just rewritten),
1 = not proven and/or stale dashboard/checklist, 2 = usage / IO / parse error.
--write records the verdict line even when NOT PROVEN (truthfully labelled);
the exit code still signals the failure. No desktop, no sign-in, stdlib only.

Examples:
  python3 scripts/proof_ledger.py --verdict verdict.json
  python3 scripts/proof_ledger.py --verdict verdict.json --expect-sha <head> \
      --dashboard DASHBOARD.md --checklist CHECKLIST.md --write
"""
import argparse
import json
import os
import re
import sys
from datetime import datetime, timezone

MARK_START = "<!-- proof-ledger:start -->"
MARK_END = "<!-- proof-ledger:end -->"
GREEN = {"passed", "pass", "success", "successful", "green", "ok", "succeeded"}
DEFAULT_REQUIRED_JOBS = ("fast-gates", "android", "emulator")
HEX_RE = re.compile(r"^[0-9a-fA-F]+$")
SHA256_RE = re.compile(r"^[0-9a-fA-F]{64}$")
FULL_SHA_IN_NAME_RE = re.compile(r"[0-9a-fA-F]{40}")
PCT_RE = re.compile(r"(\d+(?:\.\d+)?)\s*%")


def _is_int(v):
    return isinstance(v, int) and not isinstance(v, bool)


def _count(v):
    """int -> itself, list -> length, else None."""
    if _is_int(v):
        return v
    if isinstance(v, list):
        return len(v)
    return None


def parse_duration(v):
    """Return seconds (float) for 'MM:SS' / 'HH:MM:SS' / number, else None."""
    if isinstance(v, (int, float)) and not isinstance(v, bool):
        return float(v) if v >= 0 else None
    if isinstance(v, str):
        parts = v.strip().split(":")
        if len(parts) in (2, 3) and all(p.isdigit() for p in parts):
            nums = [int(p) for p in parts]
            if len(nums) == 2:
                return nums[0] * 60 + nums[1]
            return nums[0] * 3600 + nums[1] * 60 + nums[2]
    return None


def fmt_duration(seconds):
    seconds = int(round(seconds))
    if seconds >= 3600:
        return "%d:%02d:%02d" % (seconds // 3600, (seconds % 3600) // 60, seconds % 60)
    return "%02d:%02d" % (seconds // 60, seconds % 60)


def _routes(value, problems):
    """Normalise emulator routes to (passed, total) or (None, None)."""
    if _is_int(value):
        if value <= 0:
            problems.append("emulator.routes must be > 0")
            return None, None
        return value, value
    if isinstance(value, list):
        if not value:
            problems.append("emulator.routes list is empty")
            return None, None
        return len(value), len(value)
    if isinstance(value, str):
        m = re.fullmatch(r"\s*(\d+)\s*/\s*(\d+)\s*", value)
        if m:
            passed, total = int(m.group(1)), int(m.group(2))
            if total <= 0 or passed != total:
                problems.append("emulator.routes %s is not fully passed" % value)
            return passed, total
    if isinstance(value, dict):
        passed, total = value.get("passed"), value.get("total")
        if _is_int(passed) and _is_int(total):
            if total <= 0 or passed != total:
                problems.append("emulator.routes %d/%d is not fully passed" % (passed, total))
            return passed, total
    problems.append("emulator.routes missing or unrecognised: %r" % (value,))
    return None, None


def validate(verdict, required_jobs=DEFAULT_REQUIRED_JOBS, expect_sha=None):
    """Return (problems, warnings, normalised dict). proven == not problems."""
    problems, warnings, norm = [], [], {}
    if not isinstance(verdict, dict):
        return ["verdict is not a JSON object"], [], {}

    sha = verdict.get("sha")
    if not isinstance(sha, str) or len(sha) < 7 or not HEX_RE.match(sha):
        problems.append("sha missing or not hex (>=7 chars): %r" % (sha,))
        sha = sha if isinstance(sha, str) else ""
    sha = sha.lower()
    norm["sha"] = sha
    if expect_sha:
        exp = expect_sha.strip().lower()
        if not (sha.startswith(exp) or exp.startswith(sha)) or min(len(sha), len(exp)) < 7:
            problems.append("sha %s does not match expected exact head %s" % (sha, exp))

    jobs = verdict.get("jobs")
    norm_jobs = {}
    if not isinstance(jobs, dict) or not jobs:
        problems.append("jobs missing or empty")
        jobs = {}
    for name in required_jobs:
        if name not in jobs:
            problems.append("required job missing: %s" % name)
    for name, job in sorted(jobs.items()):
        if not isinstance(job, dict):
            problems.append("job %s is not an object" % name)
            continue
        status = str(job.get("status", "")).strip().lower()
        if status not in GREEN:
            problems.append("job %s status is not green: %r" % (name, job.get("status")))
        seconds = parse_duration(job.get("duration"))
        if seconds is None:
            problems.append("job %s duration missing/unparseable: %r" % (name, job.get("duration")))
        norm_jobs[name] = {"status": status or None,
                           "duration_seconds": seconds,
                           "duration": fmt_duration(seconds) if seconds is not None else None}
    norm["jobs"] = norm_jobs

    tests = verdict.get("tests") if isinstance(verdict.get("tests"), dict) else {}
    if not tests:
        problems.append("tests missing")
    total, failed, skipped = tests.get("total"), tests.get("failed"), tests.get("skipped")
    if not _is_int(total) or total <= 0:
        problems.append("tests.total missing or <= 0: %r" % (total,))
    if not _is_int(failed):
        problems.append("tests.failed missing: %r" % (failed,))
    elif failed != 0:
        problems.append("tests.failed = %d (must be 0)" % failed)
    if not _is_int(skipped) or skipped < 0:
        problems.append("tests.skipped missing or < 0: %r" % (skipped,))
    norm["tests"] = {"total": total, "failed": failed, "skipped": skipped}

    lint = verdict.get("lint") if isinstance(verdict.get("lint"), dict) else {}
    if not lint:
        problems.append("lint missing")
    errors, lint_warnings = lint.get("errors"), lint.get("warnings")
    if not _is_int(errors):
        problems.append("lint.errors missing: %r" % (errors,))
    elif errors != 0:
        problems.append("lint.errors = %d (must be 0)" % errors)
    if not _is_int(lint_warnings) or lint_warnings < 0:
        problems.append("lint.warnings missing or < 0: %r" % (lint_warnings,))
    elif lint_warnings:
        warnings.append("lint.warnings = %d" % lint_warnings)
    norm["lint"] = {"errors": errors, "warnings": lint_warnings}

    emu = verdict.get("emulator") if isinstance(verdict.get("emulator"), dict) else {}
    if not emu:
        problems.append("emulator missing")
    passed, routes_total = _routes(emu.get("routes"), problems) if emu else (None, None)
    unlabelled = _count(emu.get("unlabelled"))
    if unlabelled is None:
        problems.append("emulator.unlabelled missing: %r" % (emu.get("unlabelled"),))
    elif unlabelled != 0:
        problems.append("emulator.unlabelled = %d (must be 0)" % unlabelled)
    norm["emulator"] = {"routes_passed": passed, "routes_total": routes_total,
                        "unlabelled": unlabelled}

    apk = verdict.get("apk") if isinstance(verdict.get("apk"), dict) else {}
    if not apk:
        problems.append("apk missing")
    name, nbytes, digest = apk.get("name"), apk.get("bytes"), apk.get("sha256")
    if not isinstance(name, str) or not name.strip():
        problems.append("apk.name missing")
        name = name if isinstance(name, str) else ""
    else:
        embedded = FULL_SHA_IN_NAME_RE.findall(name)
        if sha and len(sha) == 40 and embedded and sha not in [e.lower() for e in embedded]:
            problems.append("apk.name embeds a different sha than verdict sha %s" % sha)
    if not _is_int(nbytes) or nbytes <= 0:
        problems.append("apk.bytes missing or <= 0: %r" % (nbytes,))
    if not isinstance(digest, str) or not SHA256_RE.match(digest):
        problems.append("apk.sha256 missing or not 64 hex")
        digest = digest if isinstance(digest, str) else ""
    norm["apk"] = {"name": name, "bytes": nbytes, "sha256": digest.lower()}

    renders = verdict.get("renders") if isinstance(verdict.get("renders"), dict) else {}
    if not renders:
        problems.append("renders missing")
    rcount, inspected, inspector = renders.get("count"), renders.get("inspected"), renders.get("inspector")
    if not _is_int(rcount) or rcount <= 0:
        problems.append("renders.count missing or <= 0: %r" % (rcount,))
    if inspected is not True:
        problems.append("renders.inspected is not true: %r" % (inspected,))
    elif not isinstance(inspector, str) or not inspector.strip():
        problems.append("renders.inspector missing although inspected=true")
    norm["renders"] = {"count": rcount, "inspected": inspected is True,
                       "inspector": inspector if isinstance(inspector, str) else None}

    visual = verdict.get("visual") if isinstance(verdict.get("visual"), dict) else {}
    if not visual:
        problems.append("visual missing")
    norm_visual = {}
    for key in ("diffs", "missing", "untracked"):
        value = _count(visual.get(key))
        if value is None:
            problems.append("visual.%s missing: %r" % (key, visual.get(key)))
        elif value != 0:
            problems.append("visual.%s = %d (must be 0)" % (key, value))
        norm_visual[key] = value
    norm["visual"] = norm_visual

    checklist = verdict.get("checklist") if isinstance(verdict.get("checklist"), dict) else {}
    proven_items = checklist.get("proven_items", verdict.get("proven_items"))
    checklist_total = checklist.get("total", verdict.get("checklist_total"))
    if not isinstance(proven_items, list) or not all(
            isinstance(i, str) and i.strip() for i in proven_items or []):
        problems.append("checklist.proven_items missing or not a list of names "
                        "(proven count is only ever taken from this explicit list)")
        proven_items = []
    unique_items = sorted(set(proven_items))
    if len(unique_items) != len(proven_items):
        problems.append("checklist.proven_items contains duplicates")
    if not _is_int(checklist_total) or checklist_total <= 0:
        problems.append("checklist.total missing or <= 0: %r" % (checklist_total,))
        checklist_total = None
    elif len(unique_items) > checklist_total:
        problems.append("checklist proven %d exceeds total %d" % (len(unique_items), checklist_total))
    percent = None
    if checklist_total:
        percent = int(round(100.0 * len(unique_items) / checklist_total))
    norm["checklist"] = {"proven": len(unique_items), "total": checklist_total,
                         "percent": percent, "proven_items": unique_items}
    return problems, warnings, norm


def markdown_line(norm, proven, problems):
    sha = norm.get("sha") or "unknown"
    short = sha[:8]
    check = norm.get("checklist") or {}
    checklist_txt = "%s/%s (%s%%)" % (check.get("proven"), check.get("total"), check.get("percent"))
    if not proven:
        return "- [ ] `%s` NOT PROVEN — checklist %s — problems: %s" % (
            short, checklist_txt, "; ".join(problems) if problems else "unknown")
    jobs = norm.get("jobs") or {}
    jobs_txt = ", ".join("%s %s" % (n, jobs[n]["duration"]) for n in sorted(jobs))
    tests, lint, emu = norm["tests"], norm["lint"], norm["emulator"]
    apk, renders, visual = norm["apk"], norm["renders"], norm["visual"]
    return ("- [x] `%s` PROVEN — jobs: %s — tests %d total/%d failed/%d skipped — "
            "lint %d errors/%d warnings — emulator routes %d/%d, unlabelled %d — "
            "APK `%s` %d bytes sha256 `%s` — renders %d inspected by %s — "
            "visual diffs %d/missing %d/untracked %d — checklist %s proven") % (
        short, jobs_txt, tests["total"], tests["failed"], tests["skipped"],
        lint["errors"], lint["warnings"], emu["routes_passed"], emu["routes_total"],
        emu["unlabelled"], apk["name"], apk["bytes"], apk["sha256"],
        renders["count"], renders["inspector"],
        visual["diffs"], visual["missing"], visual["untracked"], checklist_txt)


def build_entry(verdict, required_jobs=DEFAULT_REQUIRED_JOBS, expect_sha=None, now=None):
    problems, warnings, norm = validate(verdict, required_jobs, expect_sha)
    proven = not problems
    entry = {
        "sha": norm.get("sha"),
        "short_sha": (norm.get("sha") or "")[:8],
        "proven": proven,
        "problems": problems,
        "warnings": warnings,
        "generated_at": now or datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
        "verdict_timestamp": verdict.get("timestamp") if isinstance(verdict, dict) else None,
    }
    entry.update(norm)
    entry["markdown_line"] = markdown_line(norm, proven, problems)
    return entry


def extract_percent(text):
    """Checklist percentage from a dashboard/checklist file, or None."""
    start, end = text.find(MARK_START), text.find(MARK_END)
    if 0 <= start < end:
        m = PCT_RE.search(text[start:end])
        if m:
            return float(m.group(1))
    for line in text.splitlines():
        low = line.lower()
        if ("checklist" in low or "proven" in low) and "%" in line:
            m = PCT_RE.search(line)
            if m:
                return float(m.group(1))
    return None


def update_marked_block(text, line):
    """Replace (or append) the proof-ledger marker block. Idempotent."""
    block = "%s\n%s\n%s" % (MARK_START, line, MARK_END)
    start, end = text.find(MARK_START), text.find(MARK_END)
    if 0 <= start < end:
        return text[:start] + block + text[end + len(MARK_END):]
    sep = "" if not text or text.endswith("\n") else "\n"
    return text + sep + "\n" + block + "\n"


def check_file(path, computed_percent, write, line):
    """Return dict describing stale state; optionally rewrite the block."""
    with open(path, "r", encoding="utf-8") as fh:
        text = fh.read()
    found = extract_percent(text)
    stale = computed_percent is not None and found is not None and found != computed_percent
    result = {"path": path, "found_percent": found,
              "computed_percent": computed_percent, "stale": stale, "written": False}
    if write:
        new_text = update_marked_block(text, line)
        if new_text != text:
            tmp = path + ".tmp-proof-ledger"
            with open(tmp, "w", encoding="utf-8") as fh:
                fh.write(new_text)
            os.replace(tmp, path)
            result["written"] = True
        result["stale_after_write"] = False
    return result


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--verdict", required=True, help="JSON verdict file")
    parser.add_argument("--dashboard", help="dashboard file to stale-check / update")
    parser.add_argument("--checklist", help="checklist file to stale-check / update")
    parser.add_argument("--write", action="store_true",
                        help="update dashboard/checklist proof block between markers")
    parser.add_argument("--expect-sha", help="exact head sha the verdict must match")
    parser.add_argument("--required-jobs", default=",".join(DEFAULT_REQUIRED_JOBS),
                        help="comma-separated required job names")
    parser.add_argument("--json-out", help="also write the ledger entry JSON here")
    parser.add_argument("--now", help="override generated_at (ISO-8601, for tests)")
    args = parser.parse_args(argv)

    try:
        with open(args.verdict, "r", encoding="utf-8") as fh:
            verdict = json.load(fh)
    except (OSError, ValueError) as exc:
        print("proof_ledger: cannot read verdict: %s" % exc, file=sys.stderr)
        return 2

    required = tuple(j.strip() for j in args.required_jobs.split(",") if j.strip())
    entry = build_entry(verdict, required, args.expect_sha, args.now)
    computed = (entry.get("checklist") or {}).get("percent")

    stale_any = False
    for label, path in (("dashboard", args.dashboard), ("checklist_file", args.checklist)):
        if not path:
            continue
        try:
            result = check_file(path, computed, args.write, entry["markdown_line"])
        except OSError as exc:
            print("proof_ledger: cannot access %s: %s" % (path, exc), file=sys.stderr)
            return 2
        entry[label] = result
        if result["stale"] and not args.write:
            stale_any = True
            entry["warnings"].append(
                "stale %s %%: file says %s%%, computed checklist is %s%% (%s)"
                % (label, result["found_percent"], computed, path))

    print(json.dumps(entry, indent=2, sort_keys=True))
    if args.json_out:
        with open(args.json_out, "w", encoding="utf-8") as fh:
            json.dump(entry, fh, indent=2, sort_keys=True)
            fh.write("\n")
    return 0 if entry["proven"] and not stale_any else 1


if __name__ == "__main__":
    sys.exit(main())
