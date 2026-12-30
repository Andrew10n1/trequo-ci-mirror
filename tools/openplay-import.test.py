"""Tests for tools/openplay-import.py (bulk-events lane, 5 Dec 2026).

Run with the scratch venv (pyarrow is only needed by the converter itself, not
by these tests):  ~/workspace/trequo-match-search-import/scratch/venv/bin/python
tools/openplay-import.test.py

Fixtures in tools/fixtures/openplay-rows-excerpt.json are REAL Parquet rows from
match 956886 (Sevilla–Barcelona, UEFA Super Cup 2015), dumped verbatim from
the maintainer's sample files — never hand-invented.
"""

import importlib.util
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
SPEC = importlib.util.spec_from_file_location(
    "openplay_import", os.path.join(HERE, "openplay-import.py"))
MOD = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(MOD)


def load_fixture():
    with open(os.path.join(HERE, "fixtures", "openplay-rows-excerpt.json"),
              encoding="utf-8") as f:
        return json.load(f)


def test_season_and_date_normalisation():
    assert MOD.season_code("2024/25") == "2425"
    assert MOD.season_code("2014/15") == "1415"
    assert MOD.season_display("1415") == "2014/15"
    assert MOD.season_display("2526") == "2025/26"
    assert MOD.iso_date("2015-08-11 00:00:00") == "2015-08-11"


def test_comp_codes_only_verified():
    assert MOD.COMP_CODES["eng"] == "Premier League"
    assert MOD.COMP_CODES["usc"] == "UEFA Super Cup"
    assert "ita" not in MOD.COMP_CODES  # in competitions.parquet, not verified live
    assert "ger" not in MOD.COMP_CODES


def test_map_event_pass_keeps_source_frame():
    fx = load_fixture()
    alves = fx["events"][0]
    assert alves["player"] == "Dani Alves"
    mapped = MOD.map_event(alves, set())
    assert mapped["type"] == "Pass"
    assert mapped["outcome"] == ""  # Successful -> complete
    # The converter keeps the source frame (0-100); the Java adapter flips y.
    assert mapped["x"] == alves["x"]
    assert mapped["y"] == alves["y"]
    assert mapped["recipient"] == ""  # the events table has no receiver field
    assert mapped["timestamp"] == "00:00:44.000"


def test_map_event_shot_goal_end_at_goal_line():
    fx = load_fixture()
    banega = fx["events"][1]
    assert banega["player"] == "Éver Banega"
    mapped = MOD.map_event(banega, set())
    assert mapped["type"] == "Shot"
    assert mapped["outcome"] == "Goal"
    # endX is the goal line (100), endY the goal-mouth point; goal_mouth_z is the
    # HEIGHT (0-100, crossbar = 100) and must NOT become a pitch coordinate.
    assert mapped["endX"] == 100.0
    assert mapped["endY"] == banega["goal_mouth_y"]
    assert abs(mapped["xg"] - 0.048873) < 0.00001
    assert mapped["bodyPart"] == "Right Foot"


def test_map_event_missed_shot():
    fx = load_fixture()
    pique = fx["events"][2]
    mapped = MOD.map_event(pique, set())
    assert mapped["type"] == "Shot"
    assert mapped["outcome"] == "Off T"
    assert mapped["endY"] == 30.0


def test_map_event_skips_markers():
    fx = load_fixture()
    assert MOD.map_event(fx["events"][3], set()) is None  # Start


def test_build_match_from_real_rows():
    fx = load_fixture()
    doc = MOD.build_match(fx["match"], fx["events"], [fx["shot"]])
    assert doc["format"] == "bulk-normalized.v1"
    assert doc["source"] == "openplay"
    assert doc["coords"] == "openplay-0-100"
    assert doc["match"]["id"] == 956886
    assert doc["match"]["date"] == "2015-08-11"
    assert doc["match"]["season"] == "2014/15"
    assert doc["match"]["home_team"] == "Barcelona"
    assert doc["match"]["away_team"] == "Sevilla"
    assert doc["match"]["home_score"] == 5
    assert doc["match"]["away_score"] == 4
    assert doc["total_events"] == 3  # 4 rows minus the Start marker
    types = [e["type"] for e in doc["events"]]
    assert types == ["Pass", "Shot", "Shot"]


def test_require_columns_fails_loudly():
    try:
        MOD.require_columns([{"a": 1}], ["a", "missing_col"], "events")
    except SystemExit as e:
        assert "missing_col" in str(e)
        assert "actual columns" in str(e)
    else:
        raise AssertionError("require_columns did not fail on a missing column")


if __name__ == "__main__":
    tests = [v for k, v in sorted(globals().items()) if k.startswith("test_")]
    failed = 0
    for t in tests:
        try:
            t()
        except Exception as e:  # noqa: BLE001 - test runner reports and continues
            failed += 1
            print("FAIL %s: %s" % (t.__name__, e))
        else:
            print("ok %s" % t.__name__)
    print("%d passed, %d failed" % (len(tests) - failed, failed))
    sys.exit(1 if failed else 0)
