#!/usr/bin/env python3
"""openplay converter (bulk-events lane, 5 Dec 2026; RECORD §3.5).

Reads the openplay Parquet release (one file per competition-season) and writes, for
ONE match, a normalized JSON file ("bulk-normalized.v1") that the Java adapter
(OpenplayAdapter) parses. Also writes a fixtures index per competition-season for the
search step (BulkFixtureIndex).

    python3 tools/openplay-import.py --list --comp eng --season 2024/25
        # writes openplay-index-eng-2425.json from matches.parquet
    python3 tools/openplay-import.py --match 956886 --comp usc --season 2014/15
        # writes openplay-956886.json from events_usc_1415.parquet + shots + matches

Why a converter, not in-app Parquet parsing: the app cannot read Parquet; the release
is ~941 MB total, so only one match's events are ever extracted. The converter runs at
build/ops time (Python + DuckDB or pyarrow), the app only ever sees the small
normalized file (~100–300 KB per match).

LIVE STATUS 5 Dec 2026: the openplay repo (github.com/nlbair/openplay) and its release
data-v0.1.0 both returned HTTP 404 on 5 Dec 2026. This converter is written against the
maintainer's own Python reader (nlbair/openplay-py, still reachable) and its real sample
Parquet fixtures — the release download path below mirrors the reader's URL pattern and
is guarded by the SHA-256 checksums, but the integration lane MUST re-check that the
repo/release is reachable again before relying on it. Use --data-dir with a local copy
of the release files when the release is unreachable.

Schema notes (verified against the real sample fixtures, 5 Dec 2026):
- events: comp, season, match_id, event_id, event_id_sub, team_event_id, minute,
  second, expanded_minute, period, team_id, team, player_id, player, type, outcome,
  x, y, end_x, end_y, is_shot, is_goal, is_touch, xg, body_part, play_pattern,
  shot_zone, shot_target, goal_mouth_y, goal_mouth_z, blocked_x, blocked_y,
  related_event_id, related_player_id, q_* (WhoScored qualifiers).
  Coordinates 0–100 both axes; EVERY team attacks toward x=100. The normalized file
  keeps the source frame (coords "openplay-0-100"); the Java adapter flips y on import.
- shots: one row per shot, with result (Goal / MissedShots / SavedShot / ShotOnPost),
  is_own_goal, xg, and the goal-mouth point. Own goals are joined from this table.
- matches: one row per match, with home/away teams and scores, date, competition,
  season, venue, and the WhoScored page URL.

Canonical type mapping (to the StatsBombStore vocabulary):
- is_shot rows are Shots: Goal -> Goal, SavedShot -> Saved, ShotOnPost -> Saved to
  Post, MissedShots -> Off T; a shots-table row with is_own_goal -> "Own Goal".
  Shot outcome comes from the shot type / is_goal, NOT from `outcome` (every shot's
  outcome is "Successful" in the sample).
- Pass: Successful -> complete (no outcome), Unsuccessful -> "Incomplete".
- Tackle / Challenge / Aerial -> Duel (Won/Lost from outcome).
- Dispossessed / Error -> Miscontrol. TakeOn -> Dribble. BallTouch -> Ball Receipt*.
- Save -> Goal Keeper. Card -> Card (outcome from the qualifier columns if present).
- Start / End / FormationChange / FormationSet / SubstitutionOff / SubstitutionOn are
  skipped (no StatsBomb equivalent; they carry no analysis value here).
- recipient is "" — the events table has no receiver field.
- period: FirstHalf -> 1, SecondHalf -> 2, FirstPeriodOfExtraTime -> 3,
  SecondPeriodOfExtraTime -> 4, PreMatch -> 0, PostGame -> 5.

No data is invented: a missing column fails loudly listing the actual columns; a
missing value becomes null/"" in the normalized file, never a guessed coordinate.
"""

import argparse
import hashlib
import json
import os
import sys
import urllib.request
from datetime import datetime, timezone

RELEASE_TAG = "data-v0.1.0"
RELEASE_BASE = "https://github.com/nlbair/openplay/releases/download/" + RELEASE_TAG
DATASET_RELEASE = "openplay data-v0.1.0 (2014/15–2025/26; 2026/27 not included)"
LICENCE = ("CC BY 4.0 — credit 'openplay (Noah Bair)'. Provenance caveat: events are "
           "derived from WhoScored match pages; WhoScored's own data rights are not "
           "addressed in the repo. Personal-use study only.")
ATTRIBUTION = ("Event data: openplay (Noah Bair) — free open data, CC BY 4.0. Events "
               "derived from WhoScored match pages; see licence note.")

# Competition codes verified against the maintainer's reader/tests (5 Dec 2026).
# The full table lives in the release's competitions.parquet — add codes only from
# that table, never by guessing.
COMP_CODES = {
    "eng": "Premier League",
    "esp": "La Liga",
    "ucl": "UEFA Champions League",
    "nla": "UEFA Nations League A",
    "usc": "UEFA Super Cup",
}

PERIODS = {
    "PreMatch": 0,
    "FirstHalf": 1,
    "SecondHalf": 2,
    "FirstPeriodOfExtraTime": 3,
    "SecondPeriodOfExtraTime": 4,
    "PostGame": 5,
}

SKIP_TYPES = {
    "Start", "End", "FormationChange", "FormationSet",
    "SubstitutionOff", "SubstitutionOn",
    # Markers with no StatsBomb equivalent: the corner kick itself is a Pass, the
    # penalty is the Shot, the offside is the pass outcome.
    "CornerAwarded", "PenaltyFaced", "OffsideProvoked",
}

DUEL_TYPES = {"Tackle", "Challenge", "Aerial"}

# Keeper actions with no distinct StatsBomb type: all are Goal Keeper.
KEEPER_TYPES = {"KeeperPickup", "KeeperSweeper", "Punch", "Claim", "Smother"}


def season_display(season):
    """'1415' (the release's 4-digit code) -> '2014/15' (the app's season form)."""
    s = (season or "").strip()
    if len(s) == 4 and s.isdigit():
        return "20%s/%s" % (s[:2], s[2:])
    if "/" in s:
        return s
    return s


def iso_date(value):
    """'2015-08-11 00:00:00' (the matches table) -> '2015-08-11'."""
    return clean_str(value)[:10]


def season_code(season):
    """'2024/25' -> '2425' (the reader's normalisation, openplay-py _data.py)."""
    s = (season or "").strip()
    if "/" in s:
        a, b = s.split("/", 1)
        return a[-2:] + b[:2]
    return s


def load_parquet(path):
    """Reads one Parquet file with DuckDB if present, else pyarrow. Returns a list of
    dict rows. Raises a clear error naming the missing library when neither exists."""
    if not os.path.exists(path):
        raise SystemExit("missing file: " + path)
    try:
        import duckdb
        con = duckdb.connect()
        rel = con.read_parquet(path)
        cols = [d[0] for d in rel.description]
        return [dict(zip(cols, row)) for row in rel.fetchall()]
    except ImportError:
        pass
    try:
        import pyarrow.parquet as pq
        return pq.read_table(path).to_pylist()
    except ImportError:
        raise SystemExit(
            "need DuckDB or pyarrow to read Parquet: "
            "pip install duckdb   (or: pip install pyarrow)")


def require_columns(rows, needed, where):
    if not rows:
        raise SystemExit("empty table: " + where)
    have = set(rows[0].keys())
    missing = [c for c in needed if c not in have]
    if missing:
        raise SystemExit(
            "schema drift in %s: missing columns %s; actual columns: %s"
            % (where, missing, sorted(have)))


def fetch(url, dest):
    """Downloads one release file (no auth needed for a public release)."""
    req = urllib.request.Request(url, headers={"User-Agent": "trequo-openplay-import/1.0"})
    with urllib.request.urlopen(req, timeout=120) as resp, open(dest, "wb") as out:
        while True:
            chunk = resp.read(1 << 20)
            if not chunk:
                break
            out.write(chunk)
    return dest


def verify_sha256(path, checksums):
    name = os.path.basename(path)
    want = checksums.get(name)
    if want is None:
        raise SystemExit("no checksum in checksums.json for " + name)
    h = hashlib.sha256()
    with open(path, "rb") as f:
        while True:
            chunk = f.read(1 << 20)
            if not chunk:
                break
            h.update(chunk)
    if h.hexdigest() != want:
        raise SystemExit("SHA-256 mismatch for %s: got %s, want %s"
                         % (name, h.hexdigest(), want))
    return True


def ensure_release_file(data_dir, name):
    """Returns the local path of one release file, downloading + verifying it first
    when it is not already present. The release is currently 404 (5 Dec 2026) — a
    local copy via --data-dir is the working path until the repo is reachable again."""
    path = os.path.join(data_dir, name)
    if os.path.exists(path):
        return path
    os.makedirs(data_dir, exist_ok=True)
    checksums_path = os.path.join(data_dir, "checksums.json")
    if not os.path.exists(checksums_path):
        fetch(RELEASE_BASE + "/checksums.json", checksums_path)
    with open(checksums_path, encoding="utf-8") as f:
        checksums = json.load(f)
    fetch(RELEASE_BASE + "/" + name, path)
    verify_sha256(path, checksums)
    return path


def clean_str(v):
    if v is None:
        return ""
    return str(v)


def clean_num(v):
    if v is None:
        return None
    try:
        f = float(v)
    except (TypeError, ValueError):
        return None
    if f != f or f in (float("inf"), float("-inf")):
        return None
    return f


def map_event(row, own_goal_ids):
    """One events row -> one normalized event dict, or None to skip the row."""
    etype = clean_str(row.get("type"))
    if not etype or etype in SKIP_TYPES:
        return None
    is_shot = bool(row.get("is_shot"))
    event_id = clean_str(row.get("event_id"))
    minute = int(row.get("minute") or 0)
    second = int(row.get("second") or 0)
    out = {
        "id": event_id,
        "index": int(row.get("team_event_id") or 0),
        "period": PERIODS.get(clean_str(row.get("period")), 0),
        "minute": minute,
        "second": second,
        # The events table has no clock timestamp; the match clock is derived from
        # minute/second, which are real.
        "timestamp": "%02d:%02d:%02d.000" % (minute // 60, minute % 60, second),
        "type": "",
        "team": clean_str(row.get("team")),
        "player": clean_str(row.get("player")),
        "recipient": "",
        "position": "",
        "playPattern": clean_str(row.get("play_pattern")),
        "x": clean_num(row.get("x")),
        "y": clean_num(row.get("y")),
        "endX": clean_num(row.get("end_x")),
        "endY": clean_num(row.get("end_y")),
        "outcome": "",
        "xg": clean_num(row.get("xg")) if is_shot else None,
        "bodyPart": clean_str(row.get("body_part")),
    }
    outcome = clean_str(row.get("outcome"))
    if is_shot:
        out["type"] = "Shot"
        if event_id in own_goal_ids:
            out["outcome"] = "Own Goal"
        elif etype == "Goal" or bool(row.get("is_goal")):
            out["outcome"] = "Goal"
        elif etype == "SavedShot":
            out["outcome"] = "Saved"
        elif etype == "ShotOnPost":
            out["outcome"] = "Saved to Post"
        else:  # MissedShots
            out["outcome"] = "Off T"
        # The shot ends at the goal mouth: x = 100 (the goal line, source frame),
        # y = goal_mouth_y (across the mouth, 0–100, 50 = centre). goal_mouth_z is
        # the HEIGHT (0–100, crossbar = 100) — the 2D model has no z, so it is
        # dropped, never mapped onto y.
        out["endX"] = 100.0
        out["endY"] = clean_num(row.get("goal_mouth_y"))
        return out
    if etype == "Pass":
        out["type"] = "Pass"
        out["outcome"] = "" if outcome == "Successful" else "Incomplete"
    elif etype in DUEL_TYPES:
        out["type"] = "Duel"
        out["outcome"] = "Won" if outcome == "Successful" else "Lost"
    elif etype in ("Dispossessed", "Error"):
        out["type"] = "Miscontrol"
    elif etype == "TakeOn":
        out["type"] = "Dribble"
    elif etype == "BallTouch":
        out["type"] = "Ball Receipt*"
    elif etype == "Save":
        out["type"] = "Goal Keeper"
    elif etype in KEEPER_TYPES:
        out["type"] = "Goal Keeper"
    elif etype == "BlockedPass":
        out["type"] = "Pass"
        out["outcome"] = "Blocked"
    elif etype == "GoodSkill":
        out["type"] = "Dribble"
    elif etype == "Card":
        out["type"] = "Card"
    elif etype == "Clearance":
        out["type"] = "Clearance"
    elif etype == "Interception":
        out["type"] = "Interception"
    elif etype == "Foul":
        out["type"] = "Foul Committed"
    elif etype == "OffsidePass":
        out["type"] = "Pass"
        out["outcome"] = "Pass Offside"
    elif etype == "OffsideGiven":
        out["type"] = "Offside"
    elif etype == "BallRecovery":
        out["type"] = "Ball Recovery"
    elif etype == "Goal":
        # A Goal row that is not flagged is_shot (should not happen) — keep it.
        out["type"] = "Shot"
        out["outcome"] = "Own Goal" if event_id in own_goal_ids else "Goal"
    else:
        # Any other type passes through verbatim: the Java parser accepts the
        # canonical vocabulary, and an unknown openplay type is visible in the
        # normalized file rather than silently dropped.
        out["type"] = etype
    return out


def build_match(match_row, event_rows, shot_rows):
    require_columns(event_rows, ["match_id", "type", "x", "y"], "events")
    own_goal_ids = {clean_str(r.get("event_id")) for r in shot_rows
                    if r.get("is_own_goal")}
    events = []
    for row in event_rows:
        if str(row.get("match_id")) != str(match_row.get("match_id")):
            continue
        mapped = map_event(row, own_goal_ids)
        if mapped is not None:
            events.append(mapped)
    events.sort(key=lambda e: (e["period"], e["minute"], e["second"], e["index"]))
    for i, e in enumerate(events):
        e["index"] = i
    match = {
        "id": int(match_row.get("match_id")),
        "date": iso_date(match_row.get("date")),
        "competition": clean_str(match_row.get("competition")),
        "season": season_display(match_row.get("season")),
        "stage": "",
        "home_team": clean_str(match_row.get("home_team")),
        "away_team": clean_str(match_row.get("away_team")),
        "home_score": match_row.get("home_score"),
        "away_score": match_row.get("away_score"),
    }
    return {
        "format": "bulk-normalized.v1",
        "source": "openplay",
        "coords": "openplay-0-100",
        "dataset_release": DATASET_RELEASE,
        "fetched_at": datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
        "licence": LICENCE,
        "attribution": ATTRIBUTION,
        "match": match,
        "total_events": len(events),
        "events": events,
    }


def build_index(match_rows, comp, season):
    fixtures = []
    for row in match_rows:
        if clean_str(row.get("comp")) != comp:
            continue
        # The matches table stores seasons as 4-digit codes ("1415"); the CLI takes
        # the human form ("2014/15") — compare the codes.
        if season_code(row.get("season")) != season_code(season):
            continue
        fixtures.append({
            "source": "openplay",
            "source_fixture_id": str(row.get("match_id")),
            "home_team": clean_str(row.get("home_team")),
            "away_team": clean_str(row.get("away_team")),
            "competition": clean_str(row.get("competition")),
            "season": season_display(row.get("season")),
            "stage": "",
            "date": iso_date(row.get("date")),
            "home_score": row.get("home_score"),
            "away_score": row.get("away_score"),
            "finished": bool(row.get("home_score") is not None
                             and row.get("away_score") is not None),
            "venue": clean_str(row.get("venue")),
            "note": "",
        })
    fixtures.sort(key=lambda f: f["date"])
    return {
        "source": "openplay",
        "dataset_release": DATASET_RELEASE,
        "fetched_at": datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
        "licence": LICENCE,
        "fixtures": fixtures,
    }


def main(argv=None):
    ap = argparse.ArgumentParser(description="openplay -> bulk-normalized.v1 converter")
    ap.add_argument("--comp", required=True, help="competition code, e.g. eng, usc")
    ap.add_argument("--season", required=True, help="season, e.g. 2024/25")
    ap.add_argument("--data-dir", default=".",
                    help="folder holding the release Parquet files (downloaded there if missing)")
    ap.add_argument("--out-dir", default=".",
                    help="folder to write the normalized file / index into")
    ap.add_argument("--list", action="store_true",
                    help="write the fixtures index for this competition-season")
    ap.add_argument("--match", help="openplay match_id to convert, e.g. 956886")
    args = ap.parse_args(argv)

    comp = args.comp.lower()
    if comp not in COMP_CODES:
        print("unknown comp code %r — verified codes: %s"
              % (comp, sorted(COMP_CODES)), file=sys.stderr)
        return 2
    scode = season_code(args.season)
    events_name = "events_%s_%s.parquet" % (comp, scode)

    if args.list:
        matches_path = ensure_release_file(args.data_dir, "matches.parquet")
        rows = load_parquet(matches_path)
        require_columns(rows, ["match_id", "comp", "season", "home_team", "away_team",
                               "date"], "matches.parquet")
        index = build_index(rows, comp, args.season)
        out_path = os.path.join(args.out_dir,
                                "openplay-index-%s-%s.json" % (comp, scode))
        with open(out_path, "w", encoding="utf-8") as f:
            json.dump(index, f, indent=2, ensure_ascii=False)
        print("wrote %s (%d fixtures)" % (out_path, len(index["fixtures"])))
        return 0

    if not args.match:
        ap.error("--match is required without --list")
    events_path = ensure_release_file(args.data_dir, events_name)
    matches_path = ensure_release_file(args.data_dir, "matches.parquet")
    shots_path = ensure_release_file(args.data_dir, "shots.parquet")
    event_rows = load_parquet(events_path)
    match_rows = load_parquet(matches_path)
    shot_rows = load_parquet(shots_path)
    require_columns(match_rows, ["match_id", "home_team", "away_team", "date",
                                 "competition", "season"], "matches.parquet")
    match_row = None
    for row in match_rows:
        if str(row.get("match_id")) == str(args.match):
            match_row = row
            break
    if match_row is None:
        print("match %s not in matches.parquet" % args.match, file=sys.stderr)
        return 1
    doc = build_match(match_row, event_rows, shot_rows)
    out_path = os.path.join(args.out_dir, "openplay-%s.json" % args.match)
    with open(out_path, "w", encoding="utf-8") as f:
        json.dump(doc, f, indent=2, ensure_ascii=False)
    print("wrote %s (%d events, %s %s-%s)"
          % (out_path, doc["total_events"], doc["match"]["home_team"],
             doc["match"]["home_score"], doc["match"]["away_score"]))
    return 0


if __name__ == "__main__":
    sys.exit(main())
