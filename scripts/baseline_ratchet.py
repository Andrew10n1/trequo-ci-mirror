#!/usr/bin/env python3
"""Baseline-shrink ratchet (verify P1-2): gate baselines may only move in
the debt-shrinking direction relative to the base SHA, mechanically.
Debt keys may only fall; floor keys (window_insets_refs) may only rise.
Usage: baseline_ratchet.py <base_sha>   (env TREQUO_EXPECTED_BASE fallback)
Exit 0 ok / no base (push of first commit), 1 violation, 2 setup error."""
import io, json, os, subprocess, sys, tarfile, tempfile
from pathlib import Path

FILES = {  # path -> floor keys
    "scripts/design_token_baseline.json": {"window_insets_refs"},
    "scripts/ui_dialog_baseline.json": set(),
    "scripts/duplicate_baseline.json": set(),
    # Lint debt ceilings (verify P1-3): may only fall; no calibration
    # path, so raising a ceiling to hide new lint debt always fails.
    "scripts/lint_baseline_counts.json": set(),
    # Lane F-07: per-issue lint ceilings were not ratcheted at all, so
    # once populated they could be raised freely.
    "scripts/lint_issue_ceilings.json": set(),
}

def at_base(base, path):
    r = subprocess.run(["git", "show", f"{base}:{path}"],
                       capture_output=True, text=True)
    if r.returncode != 0:
        return None  # new file at this head; nothing to ratchet against
    try:
        return json.loads(r.stdout)
    except json.JSONDecodeError:
        return "UNPARSEABLE"

def measured_at_base(base, path):
    """Debt actually present in the base tree, counted with the current
    gate logic. A ceiling may be calibrated up to this measured value
    (stale-baseline first run, fix162) but never above it: raising to
    hide debt added in the same commit still fails, because that debt
    is not in the base tree."""
    if path.endswith("lint_baseline_counts.json"):
        return {}  # no calibration: lint ceilings shrink only
    try:
        arc = subprocess.run(
            ["git", "archive", base, "android/app/src/main/java"],
            capture_output=True, check=True).stdout
        with tempfile.TemporaryDirectory() as td:
            tarfile.open(fileobj=io.BytesIO(arc)).extractall(td)
            coach = Path(td) / "android/app/src/main/java/com/pitchcraft/coach"
            sys.path.insert(0, str(Path(__file__).resolve().parent))
            if path.endswith("design_token_baseline.json"):
                import design_token_gate
                return design_token_gate.count_debt(coach)
            if path.endswith("ui_dialog_baseline.json"):
                import ui_dialog_gate
                return ui_dialog_gate.count_debt(coach)
            if path.endswith("duplicate_baseline.json"):
                import duplicate_sweep
                r = duplicate_sweep.sweep([str(coach)])
                return {"helper_definitions": r["helper_definitions"],
                        "near_dup_pairs": len(r["near_duplicate_pairs"]),
                        "forked_paths": len(r["forked_paths"])}
    except Exception as e:  # calibration unavailable: fail closed
        print(f"ratchet: calibration measurement failed ({e})")
    return {}


def pin_ceiling_at(base):
    """CEILING value in scripts/pin_audit.py at base, or None."""
    if not base:
        return None
    r = subprocess.run(["git", "show", f"{base}:scripts/pin_audit.py"],
                       capture_output=True, text=True)
    if r.returncode != 0:
        return None
    m = __import__("re").search(r"^CEILING = (\d+|None)", r.stdout, __import__("re").M)
    return int(m.group(1)) if m and m.group(1) != "None" else None

def pin_measured_at_base(base):
    if not base:
        return None
    try:
        arc = subprocess.run(
            ["git", "archive", base, "android/app/src/test",
             "tests", "api", "tools", "cloudflare"],
            capture_output=True, check=True).stdout
        with tempfile.TemporaryDirectory() as td:
            tarfile.open(fileobj=io.BytesIO(arc)).extractall(td)
            sys.path.insert(0, str(Path(__file__).resolve().parent))
            import pin_audit
            _files, counts, js = pin_audit.measure(Path(td))
            return sum(counts.values()) + js
    except Exception as e:  # fail closed
        print(f"ratchet: pin calibration measurement failed ({e})")
    return None


CODE_GATE_BASELINES = ("BASE_DP_DEFS", "BASE_EMPTY_CATCHES",
                       "BASE_ONDRAW_ALLOCS", "BASE_GOD_FILES",
                       "BASE_DUP_GROUPS")


def code_gate_baselines(text):
    """BASE_* constants, UIUX budgets and GOD_CEILINGS from
    tools/check-code-gates.py (lane F-07: hard-coded baselines were
    raiseable in one line no ratchet saw)."""
    import re
    out = {}
    for name in CODE_GATE_BASELINES:
        m = re.search(rf"^{name} = (\d+)", text, re.M)
        if m:
            out[name] = int(m.group(1))
    m = re.search(r"_budgets = \{([^}]*)\}", text)
    if m:
        for k, v in re.findall(r'"([^"]+)": (\d+)', m.group(1)):
            out[f"budget:{k}"] = int(v)
    m = re.search(r"GOD_CEILINGS = \{(.*?)\n\}", text, re.S)
    if m:
        for k, v in re.findall(r'"([^"]+)": (\d+)', m.group(1)):
            out[f"god:{k}"] = int(v)
    return out


def check_code_gate_baselines(base, root):
    problems = []
    cur_p = root / "tools/check-code-gates.py"
    if not base or not cur_p.is_file():
        return problems
    r = subprocess.run(["git", "show", f"{base}:tools/check-code-gates.py"],
                       capture_output=True, text=True)
    if r.returncode != 0:
        return problems
    old = code_gate_baselines(r.stdout)
    cur = code_gate_baselines(cur_p.read_text(errors="replace"))
    for key, val in cur.items():
        if key in old and val > old[key]:
            # Empty-catch recalibration (lane F-08): the old pattern was
            # blind to comment-only catches; allow the raise only up to
            # what the new pattern measures in the base tree.
            if key == "BASE_EMPTY_CATCHES":
                measured = empty_catches_at_base(base)
                if measured_val is not None and val <= measured_val:
                    print(f"ratchet: BASE_EMPTY_CATCHES recalibrated "
                          f"{old[key]} -> {val} (new pattern measures "
                          f"{measured} at base)")
                    continue
            problems.append(f"tools/check-code-gates.py:{key} baseline "
                            f"raised {old[key]} -> {val} (ratchet: shrink only)")
        elif key not in old and key.startswith("god:"):
            # Renaming a basename key to its repo-relative path (lane
            # F-08) is not a new ceiling if the value did not rise.
            base_name = "god:" + key.rsplit("/", 1)[-1]
            if base_name in old and val <= old[base_name]:
                print(f"ratchet: {key} renamed from {base_name} "
                      f"({old[base_name]} -> {val})")
            else:
                problems.append(f"tools/check-code-gates.py:{key} new god-file "
                                "ceiling (split the file; do not add a ceiling)")
    for key in old:
        if key not in cur and not key.startswith("god:"):
            problems.append(f"tools/check-code-gates.py:{key} baseline "
                            "removed (removal hides debt)")
    return problems


def _strip_comments(text):
    """Same string-aware stripping as tools/check-code-gates.py, so the
    base measurement and the gate count the same thing."""
    out, i, n = [], 0, len(text)
    while i < n:
        two = text[i:i + 2]
        if two == "//":
            j = text.find("\n", i)
            j = n if j < 0 else j
            out.append(" " * (j - i)); i = j
        elif two == "/*":
            j = text.find("*/", i + 2)
            j = n if j < 0 else j + 2
            out.append("".join("\n" if c == "\n" else " " for c in text[i:j]))
            i = j
        elif text[i] in "\"'":
            q, j = text[i], i + 1
            while j < n and text[j] != q:
                j += 2 if text[j] == "\\" else 1
            j = min(j + 1, n)
            out.append(text[i:j]); i = j
        else:
            out.append(text[i]); i += 1
    return "".join(out)


def empty_catches_at_base(base):
    import re
    try:
        arc = subprocess.run(
            ["git", "archive", base, "android/app/src/main/java"],
            capture_output=True, check=True).stdout
        total = 0
        with tempfile.TemporaryDirectory() as td:
            tarfile.open(fileobj=io.BytesIO(arc)).extractall(td)
            for p in Path(td).rglob("*.java"):
                code = _strip_comments(p.read_text(errors="replace"))
                total += len(re.findall(
                    r"catch\s*\([^)]*\)\s*\{[\s;]*\}", code))
        return total
    except Exception as e:  # fail closed
        print(f"ratchet: empty-catch calibration failed ({e})")
    return None


def check(base, root=Path(".")):
    problems = []
    # Pin ceiling (verify P2-5) lives in code, not JSON: shrink-only.
    pin_p = root / "scripts/pin_audit.py"
    if pin_p.is_file():
        m = __import__("re").search(r"^CEILING = (\d+|None)",
                                    pin_p.read_text(errors="replace"),
                                    __import__("re").M)
        cur_ceiling = int(m.group(1)) if m and m.group(1) != "None" else None
        old_ceiling = pin_ceiling_at(base)
        if old_ceiling is not None and cur_ceiling is None:
            problems.append("scripts/pin_audit.py: CEILING removed "
                            "(removal hides pin growth)")
        elif old_ceiling is not None and cur_ceiling > old_ceiling:
            # Pattern-widening recalibration (lane F-05): allowed only up
            # to what the NEW patterns measure in the BASE tree, so the
            # honest higher count cannot hide pins added in this change.
            measured = pin_measured_at_base(base)
            if measured is not None and cur_ceiling <= measured:
                print(f"ratchet: pin CEILING recalibrated {old_ceiling} -> "
                      f"{cur_ceiling} (new patterns measure {measured} at base)")
            else:
                problems.append(f"scripts/pin_audit.py: pin CEILING raised "
                                f"{old_ceiling} -> {cur_ceiling} (ratchet: shrink only)")
    problems += check_code_gate_baselines(base, root)
    measured_cache = {}

    def measured(path):
        if path not in measured_cache:
            measured_cache[path] = measured_at_base(base, path)
        return measured_cache[path]

    for path, floors in FILES.items():
        cur_p = root / path
        if not cur_p.is_file():
            if path.endswith("duplicate_baseline.json"):
                problems.append(f"{path}: missing (run apply_verify --init-duplicate-baseline on the landing tree)")
            else:
                problems.append(f"{path}: missing")
            continue
        try:
            cur = json.loads(cur_p.read_text())
        except (OSError, json.JSONDecodeError) as e:
            problems.append(f"{path}: unreadable ({e})"); continue
        old = at_base(base, path) if base else None
        if old is None:
            print(f"ratchet: {path} new at this head, values {cur}"); continue
        if old == "UNPARSEABLE":
            problems.append(f"{path}: baseline at base {base[:8]} unparseable"); continue
        for key, val in cur.items():
            if not isinstance(val, int) or isinstance(val, bool):
                problems.append(f"{path}:{key} not an integer: {val!r}"); continue
            if key not in old and key not in floors and val > 0:
                # Lane F-07: a NEW debt key is a new ceiling; adding one
                # above zero hides debt the base never had. (First
                # population of lint_issue_ceilings.json is the named
                # exception: it lands via the dispatch generation step
                # and must be reviewed in that commit, then this rule
                # keeps it shrink-only. While the base file is {} every
                # populated key is new, so exempt that one transition.)
                # Churn-gate calibration (2026-12-29): a new key may also
                # enter at or below what the NEW gate logic measures in
                # the BASE tree (same rule as a raised ceiling / pin
                # recalibration above), so first counting existing debt
                # is not blocked, while debt added in this same commit
                # still fails because it is not in the base tree.
                if path.endswith("lint_issue_ceilings.json") and old == {}:
                    pass
                else:
                    measured_val = measured(path).get(key)
                    if measured_val is not None and val <= measured_val:
                        print(f"ratchet: {path}:{key} new key calibrated "
                              f"at {val} (measured at base: {measured_val})")
                    else:
                        problems.append(
                            f"{path}:{key} new debt ceiling {val} "
                            "(new keys may only enter at 0 or at/below "
                            "the base-tree measurement)")
            if key in old:
                if key in floors and val < old[key]:
                    problems.append(f"{path}:{key} floor lowered {old[key]} -> {val}")
                elif key not in floors and val > old[key]:
                    measured_val = measured(path).get(key)
                    if measured_val is not None and val <= measured_val:
                        print(f"ratchet: {path}:{key} calibrated {old[key]} -> {val} "
                              f"(measured at base: {measured_val})")
                    else:
                        problems.append(f"{path}:{key} debt ceiling raised {old[key]} -> {val} (ratchet: shrink only)")
        for key in old:
            if key not in cur:
                problems.append(f"{path}:{key} dropped from baseline (key removal hides debt)")
    return problems

def main(argv):
    base = argv[1] if len(argv) > 1 else os.environ.get("TREQUO_EXPECTED_BASE", "")
    if base and (len(base) != 40 or any(c not in "0123456789abcdef" for c in base)):
        print("baseline_ratchet: base must be a full lowercase SHA or empty"); return 2
    problems = check(base)
    for p in problems:
        print("FAIL:", p)
    if problems:
        return 1
    print("baseline ratchet OK: no ceiling raised, no floor lowered, no key dropped")
    return 0

if __name__ == "__main__":
    sys.exit(main(sys.argv))
