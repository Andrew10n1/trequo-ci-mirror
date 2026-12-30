#!/usr/bin/env python3
"""Docs-currency gate (verify P1-5): current-state docs must not carry
superseded present-tense claims. Dated historical files are exempt by not
being listed. Add a pattern here in the same commit that supersedes a
claim, so the stale line can never quietly return."""
import re, sys
from pathlib import Path

FILES = ["README.md", "docs/ARCHITECTURE.md", "docs/STATE-2026-12-22.md",
         "docs/engineering/TESTING.md", "docs/engineering/PHONE-APK-WALK.md",
         "docs/engineering/EMULATOR-GATE.md", "docs/engineering/CAPTURE-PROTOCOL.md",
         "docs/engineering/TALKBACK-DEVICE-CHECKLIST.md",
         "docs/engineering/FLAKE-LEDGER.md", ".github/workflows/ci.yml"]
BANNED = [
    (r"Redesign work is on branch", "redesign branch deleted; main-only"),
    (r"all four jobs green", "CI is 2 jobs (fast-gates, android)"),
    (r"A60/B70/C60/D45", "superseded progress line; see STATE-2026-12-22 rubric"),
    (r"D-Jugend entwurf", "D-Jugend owner-approved for personal DE"),
    (r"CI \(4 jobs\)", "CI is 2 jobs"),
    (r"exact-head CI \(4 jobs", "CI is 2 jobs"),
    (r"637 Robolectric", "stale test-class count; quote with SHA/date or not at all"),
    (r"NOT yet verified on the approved runner", "python pins verified in CI since 2026-12-21"),
    (r"Release gate: PASSED", "present-tense editorial claim; gate runs in CI now, cite the run"),
    (r"actions-runner-trequo\\_work", "runner workspace is actions-runner-trequo\\actions-runner\\_work"),
    # Round 2 (verify P1-5/P3-1): shapes that slipped the first gate.
    (r"A ~\d+% / B ~\d+%", "retired %-banner shape; see STATE rubric"),
    (r"Qatar 7, Planets 5", "superseded render scores (now 7.5/7.5/7.5/7)"),
    (r"217455eb", "superseded last-green SHA; STATE status line owns it"),
    (r"emulator-smoke\.yml", "Linux/KVM workflow deleted 2026-12-22; windows only"),
    (r"concurrency group per SHA", "single repo-wide group trequo-ci-main"),
    (r"~150 MB per APK", "APK is ~50 MB since arm64-only ABI filter"),
    (r"204 pre-existing errors", "lint count at #1058 is 202; ratchet prints live counts"),
    (r"trequo-emulator`?\s+(label )?(added|pin removed.*add)", "trequo-emulator label pin removed 2026-12-21; do not re-add"),
    (r"copy the workspace APK", "install from trequo-apks copy-out, not workspace"),
    # Round 3 (verify P1-5): the self-qualifying stale shape that let the
    # status line say "0 commits since green" through 5 landed commits.
    (r"Commits since last green: \d+ at this line's writing",
     "self-qualifying stale count; state the count + run it was true at, update per settled run"),
    (r"Commits since last green: 0\b(?!.*#\d+)",
     "zero-backlog claim must cite the green run it belongs to"),
]

def check(root=Path(".")):
    problems = []
    # STATE must carry a parseable last-green line (verify P1-5): a stale
    # or missing status line is exactly how docs contradicted green CI.
    state = root / "docs/STATE-2026-12-22.md"
    if state.is_file():
        txt = state.read_text(encoding="utf-8", errors="replace")
        if not re.search(r"Last exact-head green CI: \*\*#\d+, `[0-9a-f]{8}`", txt):
            problems.append("docs/STATE-2026-12-22.md: no parseable last-green status line")
        # Settled-run ledger (verify P1-5 round 3): every settled run since
        # the last green must be recorded, so a red/cancelled run can never
        # be silently absent while the status line looks current.
        if "Settled-run ledger" not in txt:
            problems.append("docs/STATE-2026-12-22.md: no settled-run ledger")
        elif not re.search(r"^\s*\| #\d+ \| `[0-9a-f]{8}` \|", txt, re.M):
            problems.append("docs/STATE-2026-12-22.md: settled-run ledger has no run rows")
        # D score must cite the run/head it was scored at (verify P1-6).
        for m in re.finditer(r"D = (\d+)/10 proof points", txt):
            window = txt[max(0, m.start() - 1200):m.start()]
            if not re.search(r"#\d+.*`[0-9a-f]{8}`", window, re.S):
                problems.append("docs/STATE-2026-12-22.md: D score without run/head citation")
    for rel in FILES:
        p = root / rel
        if not p.is_file():
            problems.append(f"{rel}: missing current-state doc"); continue
        for n, line in enumerate(p.read_text(encoding="utf-8", errors="replace").splitlines(), 1):
            for pat, why in BANNED:
                if re.search(pat, line):
                    problems.append(f"{rel}:{n}: stale claim /{pat}/ ({why})")
    return problems

def main():
    problems = check()
    for p in problems:
        print("FAIL:", p)
    if problems:
        return 1
    print(f"docs currency OK: {len(FILES)} current-state docs, {len(BANNED)} stale patterns absent")
    return 0

if __name__ == "__main__":
    sys.exit(main())
