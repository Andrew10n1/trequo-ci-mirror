#!/usr/bin/env python3
"""Judge-subset evidence selection (UI-speed fix 2026-12-30, LANE-BRIEF s10).

The full shots set (~1150 PNGs) must never be uploaded as an artifact:
account quota blocked Sengi run97 (green tests, no frames, train could
not land). The judge needs only MANIFEST + contact sheets + the frames
of the families that changed (411/320/XL/320-DE cells), under 100 files.

Selection order (deterministic, family-first so a changed family can
never be starved by cap-/sm- evidence prefixes, the old inline picker
bug):
  1. contact sheets, ranked cap/sm/set/rp/rd/edit/capture/cd/other (<=16)
  2. changed families (--families home,profile,...): up to 8 frames
     each, cell-diverse (411, 320, XL, 320-DE/DE, hero/settled/end)
  3. every other known family present: 2 frames (411-ish + one cell),
     so per-family judging never reads UNJUDGED for a missing frame
  4. curated evidence fill (cap-/sm-/set-*/capture-/rp-/rd-/edit-/cd-)
     up to --cap total files (default 96, hard ceiling 99 incl. the
     MANIFEST pair the workflow adds)

Usage: judge_subset.py SHOTS_DIR OUT_DIR [--families a,b] [--cap 96]
Writes OUT_DIR/shots/*.jpg + OUT_DIR/judge-subset.json. Exit 2 on a
cap breach, empty selection, or a changed family starved by the byte
cap; never silently publishes everything. Byte cap defaults to 10MiB
so subset + MANIFEST pair stays under the workflow's 12MiB total
quota-safe bound (run101: quota hit, 0 artifacts, green run).
"""
import argparse
import json
import os
import sys

# Family -> filename tokens that mark a frame as that family's.
# Order matters: lesson before learn, matchlab/search before generic.
FAMILIES = {
    # DockMotion shoots capture-dock-rest/shrunk/restored on the
    # home page (train43 proof): family-less before, so
    # render_assertions --family home and the judge subset's
    # changed-family pick never saw the dock-shrink frames.
    # DockMotion train52 route settle shoots
    # capture-route-sessionplayer (train52 proof): route name
    # alone matched no token (Home-tab room per RouteRegistry).
    # Train54: capture-route-issue/-diagnostic settle frames
    # (home-parent Home rooms per RouteRegistry; route names
    # alone matched no token).
    # Train57: capture-route-debrief settle frame (home-parent
    # Home room per RouteRegistry; family-less before).
    "home": ("home", "capture-dock", "capture-route-sessionplayer",
             "capture-route-issue", "capture-route-diagnostic",
             "capture-route-debrief"),
    # DockMotion secondary-route settle shoots
    # capture-route-examples (train45 proof): the examples
    # route name alone matched no token.
    # DockMotion train47 route settle shoots
    # capture-route-masterclasses/-licencepath/-proveit
    # (train47 proof): route names alone matched no token.
    # DockMotion train48 route settle shoots
    # capture-route-tacticalpath/-artefacts/-glossary/
    # -substitution (train48 proof): route names alone matched
    # no token.
    # DockMotion train49 route settle shoots
    # capture-route-feedback/-feed/-teamtalk/-portfolio
    # (train49 proof): route names alone matched no token
    # (feed would substring-match nothing; feedback/portfolio
    # are Learn-tab rooms per RouteRegistry).
    "learn": ("learn", "capture-route-examples",
              "capture-route-masterclasses",
              "capture-route-licencepath", "capture-route-proveit",
              "capture-route-tacticalpath", "capture-route-artefacts",
              "capture-route-glossary", "capture-route-substitution",
              "capture-route-feedback", "capture-route-feed",
              "capture-route-teamtalk", "capture-route-portfolio"),
    "lesson": ("lesson",),
    # AnalyseDetailShots shoots an-* scroll states (train42
    # proof): family-less before, so render_assertions --family
    # analyse and the judge subset never saw them.
    # Same for capture-route-halftime (train47 proof).
    # DockMotion train51 route settle shoots
    # capture-route-benchmark/-engines/-datadepth/
    # -vaepvalidation (train51 proof): route names alone
    # matched no token (Analyse-tab rooms per RouteRegistry).
    "analyse": ("analyse", "analysis", "cap-statsbomb", "cap-wyscout", "an-",
                "capture-route-clipimport", "capture-route-halftime",
                "capture-route-benchmark", "capture-route-engines",
                "capture-route-datadepth",
                # Train55: capture-route-matchvideo/-videoembed
                # settle frames (Analyse rooms per RouteRegistry;
                # route names alone matched no token).
                "capture-route-vaepvalidation",
                "capture-route-matchvideo",
                # Train56: capture-route-analysisguide/-analysislearn
                # settle frames (Analyse rooms per RouteRegistry;
                # analysislearn substring-matched learn before).
                "capture-route-videoembed",
                "capture-route-analysisguide",
                "capture-route-analysislearn"),
    # Detail-state frame prefixes (train41 proof): CreateDetail
    # shoots cr-*, BoardDetail bd2-*, BoardPlayback bp-* and the
    # session builder session-*; without these tokens those
    # states were family-less, so render_assertions --family
    # create/board never saw them and the judge subset could
    # starve the very states the redesign iteration changed.
    "board": ("board", "bd2-", "bp-"),
    # DockMotion train46 route settle shoots capture-route-model
    # and capture-route-drillnew (train46 proof): the route
    # names alone matched no token.
    # DockMotion train50 route settle shoots
    # capture-route-matchweek/-livematchday/-modelstudio/
    # -constraint (train50 proof): matchweek/livematchday/
    # constraint matched no token (Create-tab rooms per
    # RouteRegistry); modelstudio pinned explicitly.
    "create": ("create", "cr-", "session-", "capture-route-model",
               "capture-route-drillnew", "capture-route-matchweek",
               "capture-route-livematchday",
               "capture-route-modelstudio",
               "capture-route-constraint",
               # Train52: capture-route-gamelab/-djugend settle
               # frames (Create-tab rooms per RouteRegistry).
               "capture-route-gamelab", "capture-route-djugend",
               # Train54: capture-route-djugendplaner settle
               # frame pinned explicitly (djugend-parent Create
               # room; only matched via the djugend substring).
               "capture-route-djugendplaner",
               # Train56: capture-route-djugenddrills/-djugendlessons
               # settle frames (D-Jugend tab deep links, Create
               # rooms per RouteRegistry; djugendlessons
               # substring-matched lesson before).
               "capture-route-djugenddrills",
               "capture-route-djugendlessons",
               # Train58: capture-route-session settle frame
               # (create->session switch; family-less before,
               # "session-" token does not match it).
               "capture-route-session"),
    # Same for capture-route-notebook / capture-route-players.
    # Train52: capture-route-sync settle frame (Profile-family
    # room per RouteRegistry, sync section rewritten train52).
    # Train54: capture-route-idp settle frame (players-parent
    # Profile room per RouteRegistry).
    # Train57: capture-route-growth settle frame (growth alias
    # folds into Profile; family-less before).
    "profile": ("profile", "capture-route-notebook",
                "capture-route-players", "capture-route-sync",
                "capture-route-idp", "capture-route-growth"),
    # DockMotion tab-settle shoots capture-tab-coach (train44
    # proof): the coach page name alone matched no token, so that
    # settle frame was family-less in render/judge mapping while
    # every other capture-tab-* frame mapped via its page name.
    "coachk": ("coachk", "coach-k", "capture-coach", "capture-tab-coach",
               "capture-route-viva"),
    "search": ("search", "sm-search"),
    # Train53: capture-route-review/-studymatch/-guidedmatch/
    # -studylog settle frames (study-parent MatchLab rooms per
    # RouteRegistry; route names alone matched no token).
    "matchlab": ("matchlab", "matchsim", "sm-matchlab",
                 "capture-route-decide", "capture-route-review",
                 "capture-route-studymatch",
                 "capture-route-guidedmatch",
                 # Train55: capture-route-trackingclip/-tagger
                 # settle frames (study/matchlab-parent MatchLab
                 # rooms per RouteRegistry; family-less before).
                 "capture-route-studylog",
                 "capture-route-trackingclip",
                 # Train57: capture-route-decision settle frame
                 # (decision alias of decide, MatchLab sibling;
                 # family-less before). capture-route-matchlab
                 # already maps via the matchlab token.
                 "capture-route-tagger",
                 "capture-route-decision"),
    "settings": ("set-", "settings"),
}
SHEET_RANK = ("contact-cap-", "contact-sm-", "contact-set-",
              "contact-rp-", "contact-rd-", "contact-edit-",
              "contact-capture-", "contact-cd-", "contact-other-")
CELL_TOKENS = ("411", "320de", "320xl", "320", "xl", "de411", "-de-",
               "hero", "settled", "settle", "-end")
FILL_PREFIXES = ("cap-", "sm-", "capture-", "rp-", "rd-", "edit-",
                 "cd-", "set-")
HARD_CEILING = 99


def family_of(name):
    low = name.lower()
    # analysehome contains "home": without precedence every
    # analysehome frame (capture-tab-analysehome, rd-analysehome)
    # mapped to home and analyse judging starved (train44 proof).
    if "analysehome" in low:
        return "analyse"
    # Train56: analysislearn contains "learn" and djugendlessons
    # contains "lesson"; without precedence those settle frames
    # mapped to learn/lesson and analyse/create judging starved
    # (parents analysisguide/djugend per RouteRegistry).
    if "analysislearn" in low or "analysisguide" in low:
        return "analyse"
    if "djugendlessons" in low or "djugenddrills" in low:
        return "create"
    for family, tokens in FAMILIES.items():
        if any(tok in low for tok in tokens):
            return family
    return None


def cell_rank(name):
    low = name.lower()
    for i, tok in enumerate(CELL_TOKENS):
        if tok in low:
            return i
    return len(CELL_TOKENS)


def _diverse(frames, limit):
    """Cell-diverse pick: one frame per cell token first, then fill."""
    ordered = sorted(frames, key=lambda n: (cell_rank(n), n))
    picks, seen_cells = [], set()
    for name in ordered:
        cell = cell_rank(name)
        if cell not in seen_cells and len(picks) < limit:
            picks.append(name)
            seen_cells.add(cell)
    for name in ordered:
        if len(picks) >= limit:
            break
        if name not in picks:
            picks.append(name)
    return picks


def select(names, sheets, changed=(), cap=96):
    """Pure selection. Returns [(src_rel, dst_name, width), ...]."""
    if cap > HARD_CEILING:
        raise ValueError(f"cap {cap} > hard ceiling {HARD_CEILING}")
    names = sorted(n for n in names if n.endswith(".png"))
    sheets = sorted(
        (n for n in sheets if n.endswith(".png")),
        key=lambda n: (next((i for i, p in enumerate(SHEET_RANK)
                             if n.startswith(p)), len(SHEET_RANK)), n))
    picks, taken = [], set()

    def add(src, width):
        dst = os.path.basename(src)[:-4] + ".jpg"
        if dst in taken or len(picks) >= cap:
            return
        taken.add(dst)
        picks.append((src, dst, width))

    for sheet in sheets[:16]:
        add("contact/" + sheet, 1472)
    by_family = {}
    for name in names:
        fam = family_of(name)
        if fam:
            by_family.setdefault(fam, []).append(name)
    changed = [f for f in changed if f in FAMILIES]
    for fam in changed:
        for name in _diverse(by_family.get(fam, []), 8):
            add(name, 720)
    for fam in FAMILIES:
        if fam in changed:
            continue
        for name in _diverse(by_family.get(fam, []), 2):
            add(name, 720)
    for prefix in FILL_PREFIXES:
        for name in names:
            if name.startswith(prefix):
                add(name, 720)
    return picks


def write_order(picks, changed=()):
    """Byte-cap write priority: changed-family frames first, then
    contact sheets, then the rest (relative order preserved).

    select() lists sheets first; writing in that order let large
    sheets eat the byte cap and starve the very families the train
    changed. Changed frames are the evidence that must survive.
    """
    changed = set(changed)
    def tier(pick):
        src, dst, _ = pick
        if src.startswith("contact/"):
            return 1
        return 0 if family_of(dst) in changed else 2
    return sorted(picks, key=tier)  # stable: keeps select() order in tier


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("shots")
    parser.add_argument("out")
    parser.add_argument("--families", default="",
                        help="comma list of changed families, e.g. home,profile")
    parser.add_argument("--cap", type=int, default=96)
    parser.add_argument("--byte-cap", type=int, default=10 * 1024 * 1024)
    args = parser.parse_args(argv)
    changed = [f.strip() for f in args.families.split(",") if f.strip()]
    unknown = [f for f in changed if f not in FAMILIES]
    if unknown:
        print(f"FAIL: unknown families {unknown}; known {sorted(FAMILIES)}")
        return 2
    contact = os.path.join(args.shots, "contact")
    sheets = os.listdir(contact) if os.path.isdir(contact) else []
    names = os.listdir(args.shots)
    try:
        picks = select(names, sheets, changed, args.cap)
    except ValueError as e:
        print(f"FAIL: {e}")
        return 2
    if not picks:
        print("FAIL: judge-subset selection empty (no shots?)")
        return 2
    from PIL import Image
    out_shots = os.path.join(args.out, "shots")
    os.makedirs(out_shots, exist_ok=True)
    total, written = 0, []
    for src, dst, width in write_order(picks, changed):
        with Image.open(os.path.join(args.shots, src)) as im:
            im = im.convert("RGB")
            im.thumbnail((width, width * 3))
            im.save(os.path.join(out_shots, dst), quality=80)
        size = os.path.getsize(os.path.join(out_shots, dst))
        if total + size > args.byte_cap:
            # Skip, do not break: a later smaller frame may still fit.
            # The skipped file is removed and NOT counted in total
            # (old code counted it, overstating manifest bytes).
            os.remove(os.path.join(out_shots, dst))
            print(f"byte cap {args.byte_cap}: skipped {dst} ({size}B, "
                  f"{len(written)} files/{total}B kept)")
            continue
        total += size
        written.append(dst)
    if not written:
        print("FAIL: judge-subset wrote 0 files under byte cap")
        return 2
    present = {family_of(n) for n in written if family_of(n)}
    starved = [f for f in changed if f not in present]
    if starved:
        print(f"FAIL: changed families {starved} starved by byte cap "
              f"{args.byte_cap} ({len(written)} files/{total}B written)")
        return 2
    manifest = dict(changed_families=changed, cap=args.cap,
                    files=len(written), bytes=total,
                    families_present=sorted({family_of(n) for n in written
                                             if family_of(n)}),
                    picks=written)
    with open(os.path.join(args.out, "judge-subset.json"), "w") as f:
        json.dump(manifest, f, indent=2, sort_keys=True)
        f.write("\n")
    print(f"judge-subset: {len(written)} files, {total} bytes, "
          f"changed={changed or 'none'}, "
          f"families={manifest['families_present']}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
