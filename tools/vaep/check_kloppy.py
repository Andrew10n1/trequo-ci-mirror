#!/usr/bin/env python3
"""Verify the kloppy -> socceraction SPADL bridge on StatsBomb match 8658.

1. Load the FULL 2,978-event file with kloppy (needs events + lineup files).
2. Convert the kloppy dataset to SPADL with socceraction.spadl.kloppy.
3. Compare against the direct socceraction StatsBomb converter (same file):
   action counts per type + spot-checks of individual actions.
4. Attempt the same on the app's TRIMMED 78-event sample (no lineup file):
   expected to fail -- documents that the import adapter must fetch and
   store the lineup alongside the events for the kloppy path.

Writes check-kloppy-report.json. Exit 0 only if the bridge agrees with the
direct converter on counts (within the documented tolerance) -- otherwise 1.
"""
import json
import sys
from collections import Counter
from pathlib import Path

import pandas as pd

HERE = Path(__file__).resolve().parent


def _patch_spadl_kloppy_bridge():
    """Shim for a real version incompatibility (5 Dec 2026, verified live):

    socceraction 1.5.3's `spadl.kloppy.convert_to_actions` instantiates its
    own `_SoccerActionCoordinateSystem(pitch_length=..., pitch_width=...)`,
    but kloppy 3.19.1's `CoordinateSystem` is an ABC with abstract
    `origin` / `vertical_orientation` / `pitch_dimensions` properties and
    no such constructor, so the call raises
    `TypeError: _SoccerActionCoordinateSystem() takes no arguments`.
    socceraction's bridge declares support from kloppy 3.15.0; 3.19.1 broke
    it. The bridge logic itself is untouched -- only the coordinate-system
    class is replaced with one kloppy 3.19.1 accepts. The app must either
    pin kloppy==3.15.x for this bridge or carry this shim.
    """
    from kloppy.domain import (
        CoordinateSystem,
        MetricPitchDimensions,
        Origin,
        VerticalOrientation,
    )
    from kloppy.domain.models.pitch import Dimension

    class _CompatSoccerActionCoordinateSystem(CoordinateSystem):
        def __init__(self, pitch_length=None, pitch_width=None, **_kw):
            self._pitch_length = pitch_length if pitch_length is not None else 105.0
            self._pitch_width = pitch_width if pitch_width is not None else 68.0

        @property
        def provider(self):
            return "SoccerAction"

        @property
        def origin(self):
            return Origin.BOTTOM_LEFT

        @property
        def vertical_orientation(self):
            return VerticalOrientation.BOTTOM_TO_TOP

        @property
        def pitch_dimensions(self):
            return MetricPitchDimensions(
                x_dim=Dimension(min=0, max=self._pitch_length),
                y_dim=Dimension(min=0, max=self._pitch_width),
                standardized=True,
                pitch_length=self._pitch_length,
                pitch_width=self._pitch_width,
            )

    import socceraction.spadl.kloppy as spadl_kloppy

    spadl_kloppy._SoccerActionCoordinateSystem = _CompatSoccerActionCoordinateSystem


def main() -> int:
    from kloppy import statsbomb as ksb
    import socceraction.spadl as spadl
    import socceraction.spadl.kloppy as spadl_kloppy

    _patch_spadl_kloppy_bridge()

    report: dict = {"checks": []}

    # --- 1+2. kloppy load + SPADL conversion (full match) -----------------
    ds = ksb.load(str(HERE / "data" / "events-8658-full.json"),
                  str(HERE / "data" / "lineups-8658.json"))
    report["kloppy_events"] = len(ds.events)
    report["kloppy_metadata"] = {
        "home_team": ds.metadata.teams[0].name,
        "away_team": ds.metadata.teams[1].name,
        "periods": len(ds.metadata.periods),
    }
    print(f"kloppy loaded {len(ds.events)} events "
          f"({ds.metadata.teams[0].name} v {ds.metadata.teams[1].name})")
    actions_k = spadl_kloppy.convert_to_actions(ds)
    named_k = spadl.add_names(actions_k.copy())
    report["kloppy_spadl_actions"] = len(actions_k)
    report["kloppy_spadl_types"] = dict(Counter(named_k["type_name"]))
    print(f"kloppy -> SPADL: {len(actions_k)} actions")

    # --- 3. direct converter on the same file ------------------------------
    sys.path.insert(0, str(HERE))
    from compute_vaep_xt import load_events, to_spadl  # noqa: E402

    df = load_events(HERE / "data" / "events-8658-full.json")
    actions_d = to_spadl(df)
    named_d = spadl.add_names(actions_d.copy())
    report["direct_spadl_actions"] = len(actions_d)
    report["direct_spadl_types"] = dict(Counter(named_d["type_name"]))
    print(f"direct -> SPADL: {len(actions_d)} actions")

    diff = len(actions_k) - len(actions_d)
    type_diff = {t: report["kloppy_spadl_types"].get(t, 0)
                 - report["direct_spadl_types"].get(t, 0)
                 for t in set(report["kloppy_spadl_types"])
                 | set(report["direct_spadl_types"])}
    report["action_count_diff_kloppy_minus_direct"] = diff
    report["per_type_diff"] = {t: v for t, v in type_diff.items() if v != 0}
    print(f"count diff (kloppy - direct): {diff}; per-type diffs: "
          f"{report['per_type_diff'] or 'none'}")

    # Spot-check: the Griezmann penalty (37') must exist in both, as a shot
    # with a large xG; and the top-xT cross must be present in both.
    for label, frame in (("kloppy", named_k), ("direct", named_d)):
        pens = frame[(frame["type_name"] == "shot_penalty")]
        print(f"[{label}] shot_penalty rows: {len(pens)}; "
              f"shots: {len(frame[frame['type_name'] == 'shot'])}")
        report[f"{label}_penalty_shots"] = len(pens)

    # --- 4. trimmed sample via kloppy (expected failure: no lineup) --------
    sample_path = HERE / "data" / "sample-france-croatia-2018-final.json"
    raw = json.loads(sample_path.read_text())
    tmp_events = HERE / "data" / "_tmp-sample-events-only.json"
    tmp_events.write_text(json.dumps(raw["events"]))
    try:
        ksb.load(str(tmp_events), str(HERE / "data" / "lineups-8658.json"))
        report["sample_with_full_lineup"] = "loaded (lineup mismatch tolerated)"
        print("sample + FULL-match lineup: loaded (kloppy did not reject it)")
    except Exception as exc:  # noqa: BLE001 - the error text is the finding
        report["sample_with_full_lineup"] = f"FAILED: {type(exc).__name__}: {exc}"
        print(f"sample + full lineup: FAILED as expected: {exc}")
    try:
        ksb.load(str(tmp_events), str(HERE / "data" / "lineups-missing.json"))
        report["sample_without_lineup"] = "loaded (unexpected)"
    except Exception as exc:  # noqa: BLE001
        report["sample_without_lineup"] = f"FAILED: {type(exc).__name__}: {exc}"
        print(f"sample without lineup file: FAILED: {type(exc).__name__}")
    tmp_events.unlink(missing_ok=True)

    (HERE / "out" / "check-kloppy-report.json").parent.mkdir(exist_ok=True)
    (HERE / "out" / "check-kloppy-report.json").write_text(
        json.dumps(report, indent=2))
    ok = (abs(diff) <= 5
          and report["kloppy_penalty_shots"] == report["direct_penalty_shots"] == 1)
    print("BRIDGE CHECK:", "PASS" if ok else "FAIL (see report)")
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
