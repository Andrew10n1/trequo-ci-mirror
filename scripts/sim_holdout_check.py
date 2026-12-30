#!/usr/bin/env python3
"""Recompute the SimCalibrationHarness hold-out constants from the bundled asset.

Reads only android/app/src/main/assets/wyscout/match-2499943.json (Wyscout
public dataset, Liverpool-Manchester City 2018-01-14, CC BY 4.0; see the
sidecar beside it). Prints every constant encoded in SimCalibrationHarness
so the Java numbers can be audited against the repo-held data. No network,
no invented data. Exit 1 if a recomputed value disagrees with the encoded
constant.
"""
import collections
import json
import pathlib
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
ASSET = ROOT / "android/app/src/main/assets/wyscout/match-2499943.json"

# Constants encoded in SimCalibrationHarness.java.
ENCODED = {
    "shots": 27,
    "fouls": 18,
    "yellows": 5,
    "same_next": 13,
    "sequences": 26,
    "late_shots": 6,
    "leading_shots": 8,
    "trailing_shots": 8,
}


def minute(event):
    return event["eventSec"] / 60.0 + (0 if event["matchPeriod"] == "1H" else 45)


def main():
    data = json.loads(ASSET.read_text(encoding="utf-8"))
    events = sorted(
        data["events"],
        key=lambda e: (0 if e["matchPeriod"] == "1H" else 1, e["eventSec"]),
    )
    shots = [e for e in events if e["eventName"] == "Shot"]
    # Wyscout tag 101 marks a goal on a shot event.
    shot_goals = [e for e in shots if any(t["id"] == 101 for t in e.get("tags", []))]
    fouls = [e for e in events if e["eventName"] == "Foul"]
    yellows = 0
    for team in data["match"]["teamsData"].values():
        for player in team["formation"]["lineup"] + team["formation"]["bench"]:
            if player["yellowCards"] != "0":
                yellows += 1
    same_next = sum(1 for a, b in zip(shots, shots[1:]) if a["teamId"] == b["teamId"])
    late_shots = sum(1 for e in shots if minute(e) >= 75)

    # Game state at each shot from the shot-goal timeline (all 7 goals in
    # this match were shot-goals; final score 4-3 matches the tag count).
    teams = sorted({e["teamId"] for e in shots})
    goals = collections.Counter()
    state_shots = collections.Counter()
    goal_events = sorted(shot_goals, key=minute)
    gi = 0
    for e in shots:
        while gi < len(goal_events) and minute(goal_events[gi]) < minute(e):
            goals[goal_events[gi]["teamId"]] += 1
            gi += 1
        other = [t for t in teams if t != e["teamId"]][0]
        diff = goals[e["teamId"]] - goals[other]
        state_shots["leading" if diff > 0 else "trailing" if diff < 0 else "level"] += 1

    computed = {
        "shots": len(shots),
        "fouls": len(fouls),
        "yellows": yellows,
        "same_next": same_next,
        "sequences": len(shots) - 1,
        "late_shots": late_shots,
        "leading_shots": state_shots["leading"],
        "trailing_shots": state_shots["trailing"],
    }
    print(f"asset: {ASSET.relative_to(ROOT)}")
    print(f"match: {data['match']['label']} ({data['match']['dateutc']})")
    print(f"shot-goals (tag 101): {len(shot_goals)}; level-state shots: {state_shots['level']}")
    ok = True
    for key in sorted(ENCODED):
        match = computed[key] == ENCODED[key]
        ok = ok and match
        print(f"{key}: computed={computed[key]} encoded={ENCODED[key]} "
              f"{'OK' if match else 'MISMATCH'}")
    if not ok:
        print("FAIL: SimCalibrationHarness constants disagree with the asset",
              file=sys.stderr)
        return 1
    print("PASS: hold-out constants reproduce from the bundled asset")
    return 0


if __name__ == "__main__":
    sys.exit(main())
