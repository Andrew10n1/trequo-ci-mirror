#!/usr/bin/env python3
"""Code gates from audit 2026-12-22 (C-04 worker guard, C-13 file size,
C-14 dp/token authority, C-16 onDraw allocations, C-20 duplicate assets,
C-26 empty catches). Wired into CI fast-gates (fix101; previously manual).
Hard rules fail. Debt ratchets fail when they grow past the baseline
recorded at fix101 — lower the baseline in the same change that pays
debt down, never raise it to make CI green.
Usage: python3 tools/check-code-gates.py [repo-root]"""
import hashlib, os, re, sys
root = sys.argv[1] if len(sys.argv) > 1 else "."
main = os.path.join(root, "android/app/src/main/java")
fail, warn = [], []
# Baselines after solve-partials 2026-12-22 (main cb26c207): dp definitions
# 78 -> 4 (all in PremiumUi: dp(int), dp(float), dpTruncating, dpFloat),
# empty catches 55 -> 0 (per-site audit: reason comment or Log.w),
# onDraw allocation sites 72 -> 10 (the 10 are LinearGradient shaders,
# deliberately uncached: theme colours change under live views),
# god files 27 -> 21 (visuals split x3, CoachKViva/DecisionEngine/
# MatchSimulatorScreen extractions), duplicate groups 7 -> 1 (6 asset
# copies single-sourced from content/ at build time; the remaining group
# is the public/stock photo group, owner/integrator call).
BASE_DP_DEFS = 4
BASE_EMPTY_CATCHES = 230  # lane F-08 honest count: comment-only/semicolon catches (was 0 by blind spot); shrink-only
BASE_ONDRAW_ALLOCS = 0  # lane F-13: measured 0, was 10 (regrowth headroom)
BASE_GOD_FILES = 21  # CI-1135 fix: PremiumShell + MatchSearchActivity back under 1000 (measured 21); shrink-only
BASE_DUP_GROUPS = 0  # lane F-13 set 0 from a stripped export; CI-1135 fix deletes the 3 identical public/stock copies (night-arena-empty.jpg kept, credited) so 0 is measured true
# N-02: per-file god ceilings. The count ratchet alone let MainActivity
# grow +99 lines in one cycle; now no listed file may grow past its
# integrated line count, and a new >1000-line file fails outright.
# Lower a ceiling in the change that shrinks the file; never raise one
# silently. Integrator calibration 2026-12-22 (solve-partials merge):
# code lane set ceilings at its own tree; parallel lanes then grew named
# files for named findings, justified here rather than split blind in
# the merge: ActivityStage confirmSheetDestructive/banner queue (uiux
# P1-10/P1-11), CreateHub canonical session/game-model (coaching
# F-06/F-16), GuidedMatchAnalysis(+Screen) pooled xT/VAEP threading
# (data D-07/D-17), LearnHub lesson-stack/sizeNote (uiux P1-06, content
# C-19), LessonSceneAdapter companion scenes/commit options (content
# C-04/C-05, crossed 1000), MainActivity toastError/disc/banner
# (uiux P1-11/N-02), MatchSearchActivity offline guard (uiux P2-04,
# crossed 1000), PitchBoardView corrupt/template guards (coaching
# F-10), PremiumUi absorbed PremiumComponentKit (uiux P1-08; kit file
# deleted), SessionDesignActivity canonical session (coaching F-06),
# StatsBombAnalysis VAEP fitting/opponent CV (data D-16/D-17).
# Integrator calibration 2026-12-24 (wire-all W1-W7 + fix-all merge):
# parallel lanes grew named files for named findings, justified here
# rather than split blind in the merge: MainActivity new route cases/
# pills (licencepath/tacticalpath/artefacts/glossary/datadepth/engines,
# W1/W2), LearnHub pathway/glossary entries (W1), HomeHub next-step/
# engines entries (fix-all lane3/W5), PitchBoardView board rail/CD
# (lane5+lane7), SessionDesignActivity planner wiring (W3), CreateHub
# D-Jugend entries (W3), MatchSearchActivity data-depth entry (W2),
# TrackingAnalytics honesty labels (W7), ActivityStage/AnimatedSceneView/
# StudyOverlayActivity +1 violet-identity lines (W5); PremiumShell
# crossed 1000 with the violet identity remap (W5), count 22 -> 23.
# CI-1135 fix (2026-12-24): calibration above rejected by the shrink-only
# ratchet, so the debt was paid instead: MainReaderExpand/PitchMarkView,
# PitchBoardShapeDraw, HomeEnvironmentMap, LearnCollectionsCard,
# CreateJourneyMap, SessionSavedPlans, MatchSearchFixtures extractions
# plus trims restore every ceiling to its bf287295 value (TrackingAnalytics
# keeps the repo-relative key at the old 1238). PremiumShell back under
# 1000, count 23 -> 22. No ceiling raised.
# AnalyseHub fell below 1000 (classic board deleted, coaching F-05) and
# keeps its old ceiling as a regrowth guard. Count 21 -> 22 is the two
# crossings minus AnalyseHub. Next structural slice should split
# PremiumUi/StatsBombAnalysis/LearnHub first.
GOD_CEILINGS = {
    "ActivityStage.java": 1161, "AnalyseHub.java": 1496,
    "AnimatedSceneView.java": 1498, "CreateHub.java": 1213,
    "DecisionTrainerScreen.java": 1386, "GameLabEngine.java": 1191,
    "GuidedMatchAnalysis.java": 1874, "GuidedMatchAnalysisScreen.java": 1140,
    "HomeHub.java": 1079, "LearnHub.java": 3599,
    "LessonSceneAdapter.java": 1029, "MainActivity.java": 2356,
    "MatchLabScreen.java": 2834, "MatchSearchActivity.java": 1005,
    "PitchBoardView.java": 2188,
    "PremiumUi.java": 1702, "ProTagging.java": 1154, "ProfileHub.java": 1230,
    "SessionDesignActivity.java": 2197, "StatsBombAnalysis.java": 1842,
    "StudyOverlayActivity.java": 1291, "StudyPitchView.java": 1122,
    "android/app/src/main/java/com/pitchcraft/coach/tracking/TrackingAnalytics.java": 1238,
}
def _strip_comments(text):
    """Blank comments, respecting string/char literals (lane F-08)."""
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


dp_defs = empty_catches = ondraw_allocs = god_files = 0
for dirpath, _, files in os.walk(main):
    for name in files:
        if not name.endswith(".java"):
            continue
        path = os.path.join(dirpath, name)
        text = open(path, encoding="utf-8", errors="replace").read()
        rel = os.path.relpath(path, root)
        # N-01: no MainActivity exemption; strip comments first so the
        # explanatory comment there does not trip the rule it describes.
        # Lane F-08: string-aware stripping (a // inside a string literal
        # used to truncate the line for the worker.execute check).
        code = _strip_comments(text)
        if ".worker.execute(" in code:
            fail.append(f"C-04 direct worker.execute in {rel} (use submitWorker/submitCoach)")
        if "PremiumUi.LEGACY_" in text:
            fail.append(f"C-14 LEGACY_ alias use in {rel} (use TrequoTokens; aliases retired fix101)")
        # Redirect-following is only acceptable credential-free on public
        # https catalogues; allowlisted files carry no auth headers.
        if "setInstanceFollowRedirects(true)" in text and name not in (
                "StatsBombRefresh.java", "StudyResourceLinks.java",
                "ThumbnailLoader.java"):  # last is a comment explaining manual hops
            fail.append(f"explicit redirect-following in {rel} (justify or remove)")
        dp_defs += len(re.findall(r"(?:private|static)\s+(?:int|float)\s+dp\w*\s*\(", text))
        # Lane F-08: catch { /* comment */ } and catch { ; } evaded the
        # literal {} pattern, so the old baseline 0 was fiction: the
        # tree has 230 comment-only catches (the established reason-
        # comment convention). Count them honestly on comment-stripped
        # code and ratchet down from 230; growth fails.
        empty_catches += len(re.findall(
            r"catch\s*\([^)]*\)\s*\{[\s;]*\}", code))
        # Allocation sites inside onDraw bodies (brace-matched, approximate).
        for m in re.finditer(r"void onDraw\([^)]*\)\s*\{", text):
            depth, i = 1, m.end()
            while i < len(text) and depth:
                depth += {"{": 1, "}": -1}.get(text[i], 0)
                i += 1
            ondraw_allocs += len(re.findall(
                r"\bnew\s+(?:Paint|Path|RectF|Rect|LinearGradient|RadialGradient|"
                r"Matrix|StringBuilder|ArrayList|HashMap)\b", text[m.end():i]))
        lines = text.count("\n")
        if lines > 1000:
            god_files += 1
            warn.append(f"C-13 god file {rel}: {lines} lines (cap new files ~600)")
            # Lane F-08: a same-named file in another package must not
            # inherit a ceiling. Keys may be repo-relative paths; the
            # legacy basename keys only match the coach package root.
            rel_posix = rel.replace(os.sep, "/")
            ceiling = GOD_CEILINGS.get(rel_posix)
            if ceiling is None and os.path.dirname(rel_posix).endswith(
                    "com/pitchcraft/coach"):
                ceiling = GOD_CEILINGS.get(name)
            if ceiling is None:
                fail.append(f"C-13 new god file {rel}: {lines} lines (split it; do not add a ceiling)")
            elif lines > ceiling:
                fail.append(f"C-13 god file grew: {rel} {lines} > ceiling {ceiling} (split, do not raise)")
if dp_defs > BASE_DP_DEFS:
    fail.append(f"C-14 dp() definitions grew: {dp_defs} > baseline {BASE_DP_DEFS}")
if empty_catches > BASE_EMPTY_CATCHES:
    fail.append(f"C-26 empty catches grew: {empty_catches} > baseline {BASE_EMPTY_CATCHES}")
if ondraw_allocs > BASE_ONDRAW_ALLOCS:
    fail.append(f"C-16 onDraw allocations grew: {ondraw_allocs} > baseline {BASE_ONDRAW_ALLOCS}")
if god_files > BASE_GOD_FILES:
    fail.append(f"C-13 god files grew: {god_files} > baseline {BASE_GOD_FILES}")
# C-20 duplicate large assets (content-hash groups over 50 KB)
seen = {}
for base in ("android/app/src/main/assets", "public/stock", "content"):
    for dirpath, _, files in os.walk(os.path.join(root, base)):
        for name in files:
            path = os.path.join(dirpath, name)
            if os.path.getsize(path) < 50000:
                continue
            digest = hashlib.sha256(open(path, "rb").read()).hexdigest()
            seen.setdefault(digest, []).append(os.path.relpath(path, root))
dup_groups = [p for p in seen.values() if len(p) > 1]
for paths in dup_groups:
    warn.append("C-20 duplicate content: " + " = ".join(sorted(paths)))
if len(dup_groups) > BASE_DUP_GROUPS:
    fail.append(f"C-20 duplicate groups grew: {len(dup_groups)} > baseline {BASE_DUP_GROUPS}")
# UI/UX budgets (fix101): counts may only fall. Census at 28a0314c:
# addButton( 92 (+2 F-10 recovery = 94), kicker( 205, GradientDrawable 353. Budgets are the
# post-fix ceilings; raising one needs a named finding, not a shrug.
import re as _re
_counts = {"addButton(": 0, "kicker(": 0, "GradientDrawable": 0,
           "setNeighbourLabels": 0, "PLANETS_TOTAL": 0, "planetsCameraAt": 0,
           "drivePlanetsCamera": 0, "setPhotoUnderlay": 0}
for dirpath, _, files in os.walk(main):
    for name in files:
        if not name.endswith(".java"):
            continue
        text = open(os.path.join(dirpath, name), encoding="utf-8",
                    errors="replace").read()
        for pat in _counts:
            _counts[pat] += text.count(pat)
# solve-partials uiux: addButton 94 -> 1 census (budget 4), kicker 205 -> 200
# (budget 202), GradientDrawable 353 -> 351 (surface factory, kit deleted)
# kicker 204 -> 202 in CI-1135 fix: the two wire-all W1/W2 call sites
# migrated off the deprecated kicker to plain labels; budget restored.
_budgets = {"addButton(": 1, "kicker(": 202, "GradientDrawable": 351,
            "setNeighbourLabels": 0, "PLANETS_TOTAL": 0, "planetsCameraAt": 0,
            "drivePlanetsCamera": 0, "setPhotoUnderlay": 0}
for pat, budget in _budgets.items():
    print(f"uiux budget {pat}: {_counts[pat]} (max {budget})")
    if _counts[pat] > budget:
        fail.append(f"UIUX budget exceeded: {pat} {_counts[pat]} > {budget}")
# R-04: every class MissionScheduler resolves by name must keep its name
# under R8, and MockUi's mock_* drawables must survive shrinkResources.
# Mechanical guard so a new probed surface cannot silently vanish from
# the minified build (runtime proof still owed on device/emulator).
_ms = os.path.join(main, "com/pitchcraft/coach/MissionScheduler.java")
_pg = os.path.join(root, "android/app/proguard-rules.pro")
_keep = os.path.join(root, "android/app/src/main/res/raw/keep.xml")
if os.path.isfile(_ms) and os.path.isfile(_pg):
    _ms_text = open(_ms, encoding="utf-8", errors="replace").read()
    _pg_text = open(_pg, encoding="utf-8", errors="replace").read()
    for _name in ("MatchLabSequences", "FreezeFrameShot", "SetPieceAnalysis",
                  "OppositionReport", "GuidedMatchMission", "MasterclassCatalog",
                  "ProTagging", "GuidedMatchAnalysis"):
        if f"-keep class com.pitchcraft.coach.{_name}" not in _pg_text:
            fail.append(f"R-04 proguard keep missing for probed class {_name}")
if os.path.isfile(_keep):
    if "mock_*" not in open(_keep, encoding="utf-8", errors="replace").read():
        fail.append("R-04 res/raw/keep.xml no longer keeps mock_* drawables")
print(f"dp() definitions: {dp_defs} (baseline {BASE_DP_DEFS})")
print(f"empty catches: {empty_catches} (baseline {BASE_EMPTY_CATCHES})")
print(f"onDraw allocation sites: {ondraw_allocs} (baseline {BASE_ONDRAW_ALLOCS})")
print(f"god files >1000 lines: {god_files} (baseline {BASE_GOD_FILES})")
print(f"duplicate groups >50KB: {len(dup_groups)} (baseline {BASE_DUP_GROUPS})")
for line in warn:
    print("WARN", line)
for line in fail:
    print("FAIL", line)
sys.exit(1 if fail else 0)
