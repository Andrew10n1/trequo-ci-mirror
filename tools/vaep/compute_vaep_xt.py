#!/usr/bin/env python3
"""Reference VAEP / xT computation pipeline for Trequo (analysis lane, 5 Dec 2026).

What it does
------------
1. Loads the app's bundled France-Croatia 2018 sample (StatsBomb match 8658,
   78 trimmed events) AND the full 2,978-event file for the same match.
2. Converts both to SPADL with socceraction (MIT, KU Leuven DTAI lab).
3. Rates every action with xT using the pre-trained 12x8 grid published by
   Karun Singh (https://karun.in/blog/data/open_xt_12x8_v1.json, 2017-18 PL).
4. Rates every action with VAEP using two XGBoost classifiers trained HERE
   on the full StatsBomb 2018 World Cup (64 matches) with socceraction's own
   feature/label/formula code. socceraction ships NO pre-trained VAEP model;
   the docs say "load or train models" -- training is the honest route.
5. Writes trequo-action-values.v1 JSON files the app can ship (values only,
   no Python on the phone).

Outputs (in --out, default ./out):
  actions-8658-sample.json   78 trimmed events, xT + VAEP (see caveat below)
  actions-8658-full.json     full 2,978 events, xT + VAEP (reference truth)
  vaep-models/               trained XGB boosters (JSON) + training report
  run-report.json            counts, timings, versions, determinism check data

CAVEAT -- trimmed sample vs full match
--------------------------------------
xT values are per-action (start zone -> end zone) and are valid on the
trimmed sample. VAEP values are NOT fully valid on the trimmed sample: a
VAEP game state is the last 3 actions and its label looks 10 actions ahead,
but the sample keeps only a non-contiguous subset (first 30 passes, all
shots, ...), so "previous actions" in the sample are not the previous
actions in the match. Sample VAEP numbers are a pipeline demonstration
only; the full-match file is the reference truth. The app must display
sample VAEP values with that caveat or not at all.

Determinism: XGBoost is run single-threaded with a fixed seed; the script
prints a SHA-256 of each output file so a re-run can be compared exactly.
"""
import argparse
import hashlib
import json
import sys
import time
from pathlib import Path

import pandas as pd

HERE = Path(__file__).resolve().parent
HOME_TEAM_ID = 771  # France (StatsBomb team id); Croatia is 785
GAME_ID = 8658
XT_GRID_URL = "https://karun.in/blog/data/open_xt_12x8_v1.json"
VAEP_K = 10  # goal in the next 10 actions, per Decroos et al. 2019
VAEP_NB_PREV = 3


def sha256(path: Path) -> str:
    return hashlib.sha256(path.read_bytes()).hexdigest()


def load_events(path: Path, game_id: int = GAME_ID) -> pd.DataFrame:
    """Load a StatsBomb events file into the loader-shaped DataFrame that
    socceraction's SPADL converter expects.

    Accepts the app's wrapped sample ({"events": [...]}) and a raw
    StatsBomb list. Flattening reuses the loader's own `_flatten_id`
    (dicts with id+name -> <k>_id/<k>_name, everything else -> `extra`),
    plus the loader's post-processing -- with defaults for columns the
    app's trimmed sample drops (duration, related_events, under_pressure,
    counterpress). The converter itself only reads game_id, event_id,
    period_id, timestamp, type_name, location and extra.
    """
    from socceraction.data.statsbomb.loader import _flatten_id

    raw = json.loads(path.read_text())
    events = raw["events"] if isinstance(raw, dict) else raw
    df = pd.DataFrame(_flatten_id(e) for e in events)
    df["game_id"] = game_id
    df["timestamp"] = pd.to_timedelta(df["timestamp"])
    for col, default in (
        ("under_pressure", False),
        ("counterpress", False),
    ):
        if col not in df.columns:
            df[col] = default
    if "related_events" not in df.columns:
        df["related_events"] = [[] for _ in range(len(df))]
    df["related_events"] = df["related_events"].apply(
        lambda d: d if isinstance(d, list) else []
    )
    df["under_pressure"] = df["under_pressure"].fillna(False).astype(bool)
    df["counterpress"] = df["counterpress"].fillna(False).astype(bool)
    df.rename(columns={"id": "event_id", "period": "period_id"}, inplace=True)
    return df


def to_spadl(df_events: pd.DataFrame) -> pd.DataFrame:
    import socceraction.spadl as spadl

    return spadl.statsbomb.convert_to_actions(df_events, HOME_TEAM_ID)


def rate_xt(actions: pd.DataFrame, grid_path: Path) -> pd.Series:
    """xT for successful ball-moving actions; NaN/None elsewhere by design
    (xT does not value failed actions, shots or defensive actions)."""
    import socceraction.spadl as spadl
    import socceraction.xthreat as xthreat

    model = xthreat.load_model(str(grid_path))
    ltr = spadl.play_left_to_right(actions, HOME_TEAM_ID)
    mov = xthreat.get_successful_move_actions(ltr)
    values = model.rate(mov)
    out = pd.Series([None] * len(actions), index=actions.index, dtype=object)
    out.loc[mov.index] = [round(float(v), 6) for v in values]
    return out


def vaep_xfns():
    """The 13 documented VAEP feature transformers (socceraction docs table)."""
    import socceraction.vaep.features as fs

    return [
        fs.actiontype,
        fs.result,
        fs.bodypart,
        fs.time,
        fs.startlocation,
        fs.endlocation,
        fs.startpolar,
        fs.endpolar,
        fs.movement,
        fs.team,
        fs.time_delta,
        fs.space_delta,
        fs.goalscore,
    ]


def train_vaep(train_actions: pd.DataFrame, out_dir: Path):
    """Train P(scores) and P(concedes) XGB classifiers on SPADL actions.
    Returns (models, feature_names, report). Follows the socceraction VAEP
    docs (features -> labels -> classifier -> formula) exactly."""
    import socceraction.vaep.features as fs
    import socceraction.vaep.labels as lab
    from xgboost import XGBClassifier

    xfns = vaep_xfns()
    t0 = time.time()
    # VAEP feature fns read type_name/result_name: add_names() first.
    # Actions must ALREADY be left-to-right (per-game, in the caller):
    # fs.gamestates groups by game/period but has no per-game home id, so
    # a single play_left_to_right call here would corrupt every game whose
    # home team is not the id passed. Do not re-add it.
    import socceraction.spadl as spadl

    train_actions = spadl.add_names(train_actions.copy())
    gamestates = fs.gamestates(train_actions, VAEP_NB_PREV)
    X = pd.concat([fn(gamestates) for fn in xfns], axis=1)
    feature_names = list(X.columns)
    Y = pd.concat(
        [lab.scores(train_actions, nr_actions=VAEP_K),
         lab.concedes(train_actions, nr_actions=VAEP_K)],
        axis=1,
    )
    print(f"  VAEP train matrix: {X.shape[0]} game states x {len(feature_names)} features",
          flush=True)
    print(f"  label rates: scores={Y['scores'].mean():.4f} concedes={Y['concedes'].mean():.4f}",
          flush=True)
    models = {}
    for col in ("scores", "concedes"):
        clf = XGBClassifier(
            n_estimators=200,
            max_depth=5,
            learning_rate=0.1,
            subsample=0.9,
            colsample_bytree=0.9,
            n_jobs=1,  # single-threaded => deterministic
            random_state=42,
            eval_metric="logloss",
        )
        clf.fit(X, Y[col])
        models[col] = clf
        booster_path = out_dir / f"vaep-{col}.json"
        clf.get_booster().save_model(str(booster_path))
        print(f"  trained {col}: saved {booster_path.name}", flush=True)
    report = {
        "trained_on": "StatsBomb Open Data, FIFA World Cup 2018 (competition 43, season 3), all 64 matches",
        "n_game_states": int(X.shape[0]),
        "n_features": len(feature_names),
        "feature_names": feature_names,
        "nb_prev_actions": VAEP_NB_PREV,
        "k_actions_ahead": VAEP_K,
        "classifier": "xgboost.XGBClassifier(n_estimators=200, max_depth=5, learning_rate=0.1, subsample=0.9, colsample_bytree=0.9, n_jobs=1, random_state=42)",
        "label_rate_scores": round(float(Y["scores"].mean()), 6),
        "label_rate_concedes": round(float(Y["concedes"].mean()), 6),
        "train_seconds": round(time.time() - t0, 1),
    }
    return models, feature_names, report, xfns


def rate_vaep(actions: pd.DataFrame, models, xfns,
              home_team_id: int = HOME_TEAM_ID) -> pd.DataFrame:
    """Predict P(scores)/P(concedes) per game state and apply the VAEP
    formula. Returns a DataFrame with offensive/defensive/vaep columns,
    indexed like `actions` (first rows are NaN: no full 3-action state)."""
    import socceraction.vaep.features as fs
    import socceraction.vaep.formula as vaepformula
    import socceraction.spadl as spadl

    actions = spadl.add_names(actions.copy())  # feature fns need *_name cols
    actions = spadl.play_left_to_right(actions, home_team_id)
    gamestates = fs.gamestates(actions, VAEP_NB_PREV)
    X = pd.concat([fn(gamestates) for fn in xfns], axis=1)
    # fs.gamestates returns a LIST [current, prev1, prev2]; the current-action
    # frame (index 0) carries the row index the predictions align to.
    yhat = pd.DataFrame(index=gamestates[0].index)
    for col in ("scores", "concedes"):
        yhat[col] = models[col].predict_proba(X)[:, 1]
    values = vaepformula.value(actions, yhat["scores"], yhat["concedes"])
    return values


def build_output(match_meta, actions, xt_values, vaep_values, xg_by_event,
                 model_info, player_names, team_names):
    import socceraction.spadl as spadl

    named = spadl.add_names(actions.copy())
    out_actions = []
    for idx, row in named.iterrows():
        vaep = vaep_values.loc[idx] if idx in vaep_values.index else None
        orig_id = actions.at[idx, "original_event_id"]
        # Synthetic dribbles inserted by socceraction have NO source event
        # (original_event_id is NaN); interception-passes share their pass's
        # event id, so event_id is NOT unique -- spadl_index is the key.
        event_id = str(orig_id) if pd.notna(orig_id) else None
        # SPADL time_seconds restarts at 0 every period; the match minute is
        # the period offset (45 min per period) plus the period elapsed time.
        # (Found 5 Dec 2026: without the offset every 2nd-half action read
        # 45 minutes early -- Pogba's 59' goal showed as 13'.)
        period_id = int(row["period_id"])
        minute = (period_id - 1) * 45 + int(row["time_seconds"] // 60)
        out_actions.append(
            {
                "event_id": event_id,
                "spadl_index": int(idx),
                "period": period_id,
                "minute": minute,
                "second": int(row["time_seconds"] % 60),
                "team": team_names.get(int(row["team_id"])),
                "player": player_names.get(int(row["player_id"])),
                "type": row.get("type_name"),
                "result": row.get("result_name"),
                "bodypart": row.get("bodypart_name"),
                "start": [round(float(row["start_x"]), 2), round(float(row["start_y"]), 2)],
                "end": [round(float(row["end_x"]), 2), round(float(row["end_y"]), 2)],
                "xg": xg_by_event.get(event_id),
                "xt_value": xt_values.loc[idx],
                "vaep_value": (round(float(vaep["vaep_value"]), 6) if vaep is not None
                               and pd.notna(vaep["vaep_value"]) else None),
                "vaep_offensive": (round(float(vaep["offensive_value"]), 6) if vaep is not None
                                   and pd.notna(vaep["offensive_value"]) else None),
                "vaep_defensive": (round(float(vaep["defensive_value"]), 6) if vaep is not None
                                   and pd.notna(vaep["defensive_value"]) else None),
            }
        )
    return {
        "format": "trequo-action-values.v1",
        "match": match_meta,
        "model": model_info,
        "n_spadl_actions": len(out_actions),
        "n_with_xt": sum(1 for a in out_actions if a["xt_value"] is not None),
        "n_with_vaep": sum(1 for a in out_actions if a["vaep_value"] is not None),
        "actions": out_actions,
    }


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--sample", default=str(HERE / "data" / "sample-france-croatia-2018-final.json"))
    ap.add_argument("--full", default=str(HERE / "data" / "events-8658-full.json"))
    ap.add_argument("--xt-grid", default=str(HERE / "data" / "open_xt_12x8_v1.json"))
    ap.add_argument("--out", default=str(HERE / "out"))
    ap.add_argument("--skip-vaep-train", action="store_true",
                    help="rate xT only (no VAEP training); VAEP columns stay null")
    ap.add_argument("--load-vaep-models", default=None,
                    help="dir with trained vaep-scores.json / vaep-concedes.json "
                         "(+ training-report.json) from an earlier run; "
                         "rates VAEP without retraining")
    args = ap.parse_args()
    out_dir = Path(args.out)
    (out_dir / "vaep-models").mkdir(parents=True, exist_ok=True)

    import socceraction

    print(f"socceraction {socceraction.__version__}")
    print(f"sample: {args.sample}\nfull:   {args.full}")

    # --- xT grid: download once, cache, load from the cached file --------
    grid_path = Path(args.xt_grid)
    if not grid_path.exists():
        import requests

        r = requests.get(XT_GRID_URL, timeout=60)
        r.raise_for_status()
        grid_path.write_bytes(r.content)
        print(f"downloaded xT grid ({len(r.content)} bytes) -> {grid_path}")
    grid = json.loads(grid_path.read_text())
    print(f"xT grid: {len(grid)} rows x {len(grid[0])} cols (12x8, Karun Singh 2017-18 PL)")

    match_meta = {
        "id": GAME_ID,
        "home_team": "France",
        "away_team": "Croatia",
        "home_team_id": HOME_TEAM_ID,
        "away_team_id": 785,
        "date": "2018-07-15",
        "competition": "FIFA World Cup 2018, Final",
        "home_score": 4,
        "away_score": 2,
        "source": "StatsBomb Open Data (StatsBomb Public Data User Agreement)",
        "source_url": "https://github.com/statsbomb/open-data",
    }

    # --- VAEP training on the full 2018 World Cup -------------------------
    # LOCAL loader on purpose: the remote StatsBombLoader goes through
    # statsbombpy + requests-cache, which writes a fresh multi-hundred-MB
    # sqlite cache DB into /tmp per session -- on this box /tmp is a 512 MB
    # tmpfs, and the run died (silently, mid-write) when it filled up on
    # 5 Dec 2026. The corpus below was downloaded once with curl into
    # data/statsbomb-open-data/ (see fetch-training-data.sh); the loader
    # reads it from disk, no network, no cache DB.
    models = xfns = vaep_report = None
    if args.load_vaep_models:
        from xgboost import XGBClassifier

        models_dir = Path(args.load_vaep_models)
        models = {}
        for col in ("scores", "concedes"):
            clf = XGBClassifier()
            clf.load_model(str(models_dir / f"vaep-{col}.json"))
            models[col] = clf
        vaep_report = json.loads(
            (models_dir / "training-report.json").read_text()
        )
        # NOTE: do NOT add a "loaded_from" path to the report -- it is
        # embedded in the output files, and a path would make re-runs
        # byte-differ from the training run. Determinism matters more.
        xfns = vaep_xfns()
        print(f"loaded trained VAEP models from {models_dir}", flush=True)
    elif not args.skip_vaep_train:
        from socceraction.data.statsbomb import StatsBombLoader

        print("loading 2018 World Cup (competition 43, season 3) via "
              "StatsBombLoader(getter='local') ...", flush=True)
        sbl = StatsBombLoader(
            getter="local",
            root=str(HERE / "data" / "statsbomb-open-data" / "data"),
        )
        games = sbl.games(competition_id=43, season_id=3)
        print(f"  {len(games)} games", flush=True)
        all_actions = []
        for n, (_, g) in enumerate(games.iterrows()):
            ev = sbl.events(int(g["game_id"]))
            import socceraction.spadl as spadl

            game_actions = spadl.statsbomb.convert_to_actions(
                ev, int(g["home_team_id"])
            )
            # Left-to-right PER GAME, with that game's own home team id.
            # (Fixed 5 Dec 2026: the first training run called
            # play_left_to_right once on the concatenated frame with
            # France's id, which rotated the HOME team's locations 180
            # degrees in the 63 games France did not play in -- verified
            # live: away-team goals landed at x=4-8 instead of x=82-101.
            # The run3 models were trained on that corrupted data and were
            # discarded; see NOTES.md.)
            game_actions = spadl.play_left_to_right(
                game_actions, int(g["home_team_id"])
            )
            all_actions.append(game_actions)
            del ev  # keep peak memory down; 64 games convert in one process
            import gc

            gc.collect()
            if (n + 1) % 8 == 0:
                print(f"  ... {n + 1}/{len(games)} games converted", flush=True)
        train_actions = pd.concat(all_actions, ignore_index=True)
        print(f"  training SPADL actions: {len(train_actions)}", flush=True)
        models, _fn, vaep_report, xfns = train_vaep(train_actions, out_dir / "vaep-models")
        (out_dir / "vaep-models" / "training-report.json").write_text(
            json.dumps(vaep_report, indent=2, allow_nan=False)
        )

    model_info = {
        "xt": {
            "framework": "Expected Threat (xT), Karun Singh 2019",
            "grid": "12x8, 2017-18 Premier League values, cached from " + XT_GRID_URL,
            "grid_file": "data/open_xt_12x8_v1.json",
        },
        "vaep": vaep_report
        or {"status": "not trained in this run (--skip-vaep-train); values are null"},
    }

    report = {"versions": {}, "files": {}}
    for label, path in (("sample", args.sample), ("full", args.full)):
        df_events = load_events(Path(path))
        raw = json.loads(Path(path).read_text())
        raw_events = raw["events"] if isinstance(raw, dict) else raw
        xg_by_event = {}
        player_names, team_names = {}, {}
        for e in raw_events:
            shot = e.get("shot") or {}
            if isinstance(shot, dict) and shot.get("statsbomb_xg") is not None:
                xg_by_event[str(e["id"])] = round(float(shot["statsbomb_xg"]), 6)
            if e.get("player"):
                player_names[int(e["player"]["id"])] = e["player"]["name"]
            if e.get("team"):
                team_names[int(e["team"]["id"])] = e["team"]["name"]
        actions = to_spadl(df_events)
        print(f"[{label}] events={len(df_events)} -> SPADL actions={len(actions)}", flush=True)
        xt_values = rate_xt(actions, grid_path)
        vaep_values = (
            rate_vaep(actions, models, xfns)
            if models is not None
            else pd.DataFrame(
                {
                    "offensive_value": float("nan"),
                    "defensive_value": float("nan"),
                    "vaep_value": float("nan"),
                },
                index=actions.index,
            )
        )
        payload = build_output(match_meta, actions, xt_values, vaep_values,
                               xg_by_event, model_info, player_names, team_names)
        if label == "sample":
            payload["caveat"] = (
                "TRIMMED SAMPLE: VAEP game states use the previous 3 actions in "
                "THIS file, which are not the previous 3 actions in the match "
                "(only a non-contiguous subset was kept). Sample VAEP values are "
                "a pipeline demonstration, not match truth. xT values are "
                "per-action and valid. Use the full-match file for true values."
            )
        out_path = out_dir / f"actions-8658-{label}.json"
        out_path.write_text(json.dumps(payload, indent=2, ensure_ascii=False, allow_nan=False))
        print(f"[{label}] wrote {out_path} sha256={sha256(out_path)[:16]} "
              f"xt={payload['n_with_xt']} vaep={payload['n_with_vaep']}", flush=True)
        report["files"][label] = {
            "events_in": len(df_events),
            "spadl_actions": len(actions),
            "n_with_xt": payload["n_with_xt"],
            "n_with_vaep": payload["n_with_vaep"],
            "sha256": sha256(out_path),
        }

    import kloppy
    import xgboost

    report["versions"] = {
        "socceraction": socceraction.__version__,
        "kloppy": kloppy.__version__,
        "pandas": pd.__version__,
        "xgboost": xgboost.__version__,
    }
    (out_dir / "run-report.json").write_text(json.dumps(report, indent=2, allow_nan=False))
    print(json.dumps(report, indent=2, allow_nan=False))
    return 0


if __name__ == "__main__":
    sys.exit(main())
