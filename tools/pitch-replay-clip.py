#!/usr/bin/env python3
"""Convert a pitch-replay clip folder into the one JSON file the Trequo app reads.

Why this exists
---------------
The app is plain Java and cannot read parquet (no Arrow, no pandas on the
phone). A pitch-replay clip is a folder of `match.json` + `frames.parquet`
(+ optional `view.parquet`), so the conversion happens here, on a desk or in
CI, and the app reads the result from `assets/tracking/` or a downloaded file.

Input contract (pitch-replay, `src/pitch_replay/tracking.py`, format_version 1)
-------------------------------------------------------------------------------
`match.json`
    fps, home{name,colour}, away{name,colour}, source, n_frames,
    segments[{start_frame,end_frame,usable,reason}], pitch_length=105.0,
    pitch_width=68.0, format_version=1, source_video, video_start_s,
    home_attacks (null | "left" | "right")
`frames.parquet` (or `frames.csv`, for CI machines without pyarrow)
    frame, t, track_id, role, x, y, observed, confidence
    role in home / away / referee / ball / unknown; x,y in metres, pitch
    centred on (0,0).

Output contract (`trequo.tracking-clip/1`)
------------------------------------------
    {
      "contract": "trequo.tracking-clip/1",
      "fromContract": "pitch-replay/match.json@1",
      "formatVersion": 1,
      "fps": 25.0,
      "nFrames": 750,                      contractual bound, not rows written
      "pitch": {"length": 105.0, "width": 68.0},
      "homeAttacks": null,                 "left" | "right" | null
      "source": "...", "sourceVideo": null,
      "home": {"name": "...", "colour": "#E63946"},
      "away": {"name": "...", "colour": "#2A6FDB"},
      "segments": [{"startFrame":0,"endFrame":749,"usable":true,"reason":null}],
      "frames": [
        {"frame":0,"t":0.0,"tracks":[
          {"id":12,"role":"home","x":-3.4,"y":8.0,
           "observed":true,"confidence":0.94}]}
      ],
      "view": [[0, [x,y, x,y, x,y, x,y]]]   only with --with-view
    }

Frames are sparse when a window or stride is used: each entry carries its
absolute `frame`, so segment numbering still matches the contract.

Honesty: `observed` is copied unchanged (false = the producer extrapolated
it), `confidence` is copied or null, and unusable segments are kept in the
output rather than dropped. Nothing here invents a position or a player.

Usage
-----
    python3 tools/pitch-replay-clip.py <clip-folder> -o out.json.gz
        [--start S] [--end S] [--stride N] [--with-view] [--plain]

Exit status: 0 written, 2 invalid input, 3 unreadable input.
"""
import argparse
import gzip
import json
import math
import re
import sys
from pathlib import Path

CONTRACT = "trequo.tracking-clip/1"
FROM_CONTRACT = "pitch-replay/match.json@1"
FORMAT_VERSION = 1
ROLES = ("home", "away", "referee", "ball", "unknown")
SEGMENT_REASONS = (None, "shot", "mapping")
REQUIRED_COLUMNS = ("frame", "t", "track_id", "role", "x", "y", "observed", "confidence")
PITCH_LENGTH_M = 105.0
PITCH_WIDTH_M = 68.0
COLOUR_RE = re.compile(r"#[0-9A-Fa-f]{6}")
INT32_MIN, INT32_MAX = -(2 ** 31), 2 ** 31 - 1


class ClipError(ValueError):
    """The clip does not conform to the contract, or cannot be read."""


def _scalar(value):
    """numpy scalars (int32/float64/bool_) from pandas rows -> plain Python."""
    item = getattr(value, "item", None)
    return item() if callable(item) else value


def _as_int(value, what):
    value = _scalar(value)
    if isinstance(value, bool):
        raise ClipError(f"{what} must be an integer, not a boolean")
    if isinstance(value, float):
        if not math.isfinite(value) or not value.is_integer():
            raise ClipError(f"{what} must be an integer")
        value = int(value)
    if not isinstance(value, int):
        try:
            value = int(value)
        except (TypeError, ValueError):
            raise ClipError(f"{what} must be an integer") from None
    if not INT32_MIN <= value <= INT32_MAX:
        raise ClipError(f"{what} is outside int32")
    return value


def _as_float(value, what):
    if value is None:
        raise ClipError(f"{what} must be a number")
    value = _scalar(value)
    if isinstance(value, bool):
        raise ClipError(f"{what} must be a number")
    try:
        result = float(value)
    except (TypeError, ValueError):
        raise ClipError(f"{what} must be a number") from None
    if not math.isfinite(result):
        raise ClipError(f"{what} must be finite")
    return result


def _as_bool(value, what):
    value = _scalar(value)
    if isinstance(value, bool):
        return value
    if isinstance(value, int) and value in (0, 1):
        return bool(value)
    if isinstance(value, str) and value.strip().lower() in ("true", "false", "1", "0"):
        return value.strip().lower() in ("true", "1")
    raise ClipError(f"{what} must be a boolean (or 0/1)")


def load_meta(folder):
    path = folder / "match.json"
    if not path.is_file():
        raise ClipError(f"missing {path}")
    try:
        meta = json.loads(path.read_text(encoding="utf-8"))
    except OSError as exc:
        raise ClipError(f"cannot read {path}: {exc}") from None
    except json.JSONDecodeError as exc:
        raise ClipError(f"invalid JSON in {path}: {exc}") from None
    if not isinstance(meta, dict):
        raise ClipError("match.json must contain a metadata object")
    return meta


def validate_meta(meta):
    """Same rules as pitch-replay's validate_frames, plus the pitch size rule."""
    version = meta.get("format_version")
    if version != FORMAT_VERSION:
        raise ClipError(f"unsupported format_version: {version!r} (expected {FORMAT_VERSION})")
    fps = _as_float(meta.get("fps"), "fps")
    if fps <= 0:
        raise ClipError("fps must be positive")
    n_frames = _as_int(meta.get("n_frames"), "n_frames")
    if n_frames < 1:
        raise ClipError("n_frames must be at least 1")
    length = _as_float(meta.get("pitch_length", PITCH_LENGTH_M), "pitch_length")
    width = _as_float(meta.get("pitch_width", PITCH_WIDTH_M), "pitch_width")
    if abs(length - PITCH_LENGTH_M) > 1e-6 or abs(width - PITCH_WIDTH_M) > 1e-6:
        raise ClipError(
            f"pitch is {length}x{width} m; the app's geometry is {PITCH_LENGTH_M}x{PITCH_WIDTH_M} m "
            "(re-export the clip on the canonical pitch rather than rescaling positions here)"
        )
    home_attacks = meta.get("home_attacks")
    if home_attacks not in (None, "left", "right"):
        raise ClipError("home_attacks must be left, right or null")
    for side in ("home", "away"):
        team = meta.get(side)
        if not isinstance(team, dict):
            raise ClipError(f"{side} team metadata is required")
        colour = team.get("colour")
        if not isinstance(colour, str) or not COLOUR_RE.fullmatch(colour):
            raise ClipError(f"{side}.colour must be #RRGGBB")
        if not isinstance(team.get("name", ""), str):
            raise ClipError(f"{side}.name must be a string")
    source = meta.get("source")
    if not isinstance(source, str) or not source.strip():
        raise ClipError("source must be a non-empty string")
    raw_segments = meta.get("segments")
    if not isinstance(raw_segments, list) or not raw_segments:
        raise ClipError("segments must be a non-empty list")
    segments = []
    for raw in raw_segments:
        if not isinstance(raw, dict):
            raise ClipError("each segment must be an object")
        start = _as_int(raw.get("start_frame"), "segment.start_frame")
        end = _as_int(raw.get("end_frame"), "segment.end_frame")
        usable = _as_bool(raw.get("usable"), "segment.usable")
        reason = raw.get("reason")
        if reason not in SEGMENT_REASONS:
            raise ClipError("segment reason must be shot, mapping or null")
        if not 0 <= start <= end < n_frames:
            raise ClipError("segment bounds must satisfy 0 <= start <= end < n_frames")
        segments.append({"startFrame": start, "endFrame": end,
                         "usable": usable, "reason": reason})
    return {
        "fps": fps,
        "nFrames": n_frames,
        "pitchLength": length,
        "pitchWidth": width,
        "homeAttacks": home_attacks,
        "source": source,
        "sourceVideo": meta.get("source_video"),
        "home": {"name": meta["home"].get("name", ""), "colour": meta["home"]["colour"]},
        "away": {"name": meta["away"].get("name", ""), "colour": meta["away"]["colour"]},
        "segments": segments,
    }


def load_frames(folder, n_frames):
    """frames.parquet when pyarrow is present, else frames.csv (CI machines)."""
    parquet = folder / "frames.parquet"
    if parquet.is_file():
        try:
            import pandas as pd
        except ImportError:
            raise ClipError(
                "frames.parquet needs pandas + pyarrow; install them or pass a clip "
                "that ships frames.csv"
            ) from None
        try:
            return pd.read_parquet(parquet)
        except (OSError, ValueError) as exc:
            raise ClipError(f"cannot read {parquet}: {exc}") from None
        except ImportError:
            raise ClipError(
                "frames.parquet needs pandas + pyarrow; install them or pass a clip "
                "that ships frames.csv"
            ) from None
    csv = folder / "frames.csv"
    if csv.is_file():
        try:
            import pandas as pd
        except ImportError:
            raise ClipError("frames.csv needs pandas") from None
        try:
            return pd.read_csv(csv)
        except (OSError, ValueError) as exc:
            raise ClipError(f"cannot read {csv}: {exc}") from None
    raise ClipError(f"{folder} has neither frames.parquet nor frames.csv")


def validate_frames(frames, meta):
    missing = [c for c in REQUIRED_COLUMNS if c not in frames.columns]
    if missing:
        raise ClipError("missing columns: " + ", ".join(missing))
    rows = []
    seen = set()
    last_frame = -1
    frame_times = {}
    for row in frames[list(REQUIRED_COLUMNS)].itertuples(index=False):
        frame = _as_int(row.frame, "frame")
        track_id = _as_int(row.track_id, "track_id")
        if not 0 <= frame < meta["nFrames"]:
            raise ClipError(f"frame {frame} outside clip bounds 0..{meta['nFrames'] - 1}")
        role = str(_scalar(row.role))
        if role not in ROLES:
            raise ClipError(f"role {role!r} must be one of " + ", ".join(ROLES))
        key = (frame, track_id)
        if key in seen:
            raise ClipError(f"duplicate (frame, track_id) = {key}")
        seen.add(key)
        t = _as_float(row.t, "t")
        known_t = frame_times.setdefault(frame, t)
        if abs(known_t - t) > 1e-6:
            raise ClipError(f"frame {frame} carries more than one t ({known_t} vs {t})")
        raw_confidence = _scalar(row.confidence)
        if raw_confidence is None or (
            isinstance(raw_confidence, float) and math.isnan(raw_confidence)
        ):
            confidence = None
        else:
            confidence = _as_float(raw_confidence, "confidence")
        rows.append({
            "frame": frame,
            "t": t,
            "id": track_id,
            "role": role,
            "x": _as_float(row.x, "x"),
            "y": _as_float(row.y, "y"),
            "observed": _as_bool(row.observed, "observed"),
            "confidence": confidence,
        })
        if frame < last_frame:
            raise ClipError("frames must be ordered by frame")
        last_frame = frame
    if not rows:
        raise ClipError("the clip has no frame rows")
    return rows


def load_view(folder):
    path = folder / "view.parquet"
    if not path.is_file():
        return None
    try:
        import pandas as pd
        view = pd.read_parquet(path)
    except ImportError:
        raise ClipError("view.parquet needs pandas + pyarrow") from None
    except (OSError, ValueError) as exc:
        raise ClipError(f"cannot read {path}: {exc}") from None
    if not {"frame", "polygon"} <= set(view.columns):
        raise ClipError("view requires frame and polygon columns")
    out = []
    for row in view[["frame", "polygon"]].itertuples(index=False):
        frame = _as_int(row.frame, "view frame")
        polygon = [float(v) for v in row.polygon]
        if len(polygon) % 2 or not 6 <= len(polygon) <= 16:
            raise ClipError(f"view frame {frame}: polygon needs 3 to 8 vertices")
        out.append([frame, [round(v, 3) for v in polygon]])
    out.sort(key=lambda item: item[0])
    return out


def select_rows(rows, fps, start_s, end_s, stride):
    if start_s is not None and (not math.isfinite(start_s) or start_s < 0):
        raise ClipError("--start must be a non-negative number of seconds")
    if end_s is not None and (not math.isfinite(end_s) or (start_s is not None and end_s < start_s)):
        raise ClipError("--end must be at least --start")
    if stride < 1:
        raise ClipError("--stride must be at least 1")
    first = math.ceil((start_s or 0.0) * fps - 1e-7)
    stop = math.ceil(end_s * fps - 1e-7) if end_s is not None else None
    kept = []
    for row in rows:
        frame = row["frame"]
        if first and frame < first:
            continue
        if stop is not None and frame >= stop:
            continue
        if stride > 1 and (frame - first) % stride != 0:
            continue
        kept.append(row)
    if not kept:
        raise ClipError("the window selected no frames")
    return kept


def build_payload(meta, rows, view, with_view):
    by_frame = {}
    for row in rows:
        by_frame.setdefault(row["frame"], []).append(row)
    frames = []
    for frame in sorted(by_frame):
        tracks = sorted(by_frame[frame], key=lambda r: (r["id"], ROLES.index(r["role"])))
        frames.append({
            "frame": frame,
            "t": round(tracks[0]["t"], 6),
            "tracks": [
                {
                    "id": t["id"],
                    "role": t["role"],
                    "x": round(t["x"], 3),
                    "y": round(t["y"], 3),
                    "observed": t["observed"],
                    "confidence": None if t["confidence"] is None else round(t["confidence"], 4),
                }
                for t in tracks
            ],
        })
    payload = {
        "contract": CONTRACT,
        "fromContract": FROM_CONTRACT,
        "formatVersion": FORMAT_VERSION,
        "fps": meta["fps"],
        "nFrames": meta["nFrames"],
        "pitch": {"length": meta["pitchLength"], "width": meta["pitchWidth"]},
        "homeAttacks": meta["homeAttacks"],
        "source": meta["source"],
        "sourceVideo": meta["sourceVideo"],
        "home": meta["home"],
        "away": meta["away"],
        "segments": meta["segments"],
        "frames": frames,
    }
    if with_view and view:
        payload["view"] = view
    return payload


def report(payload, rows):
    observed = sum(1 for r in rows if r["observed"])
    usable_frames = 0
    unusable_frames = 0
    for segment in payload["segments"]:
        span = segment["endFrame"] - segment["startFrame"] + 1
        if segment["usable"]:
            usable_frames += span
        else:
            unusable_frames += span
    tracks = {r["id"] for r in rows}
    return (
        f"frames written {len(payload['frames'])} of {payload['nFrames']} "
        f"({payload['nFrames'] - len(payload['frames'])} outside the window/stride)\n"
        f"tracks {len(tracks)}, rows {len(rows)}, observed {observed}, "
        f"extrapolated {len(rows) - observed}\n"
        f"usable frames {usable_frames}, unusable frames {unusable_frames} "
        "(kept in segments, never counted as play)"
    )


def convert(folder, out, start_s=None, end_s=None, stride=1,
            with_view=False, gzip_output=None):
    folder = Path(folder)
    if not folder.is_dir():
        raise ClipError(f"not a clip folder: {folder}")
    meta = validate_meta(load_meta(folder))
    rows = validate_frames(load_frames(folder, meta["nFrames"]), meta)
    rows = select_rows(rows, meta["fps"], start_s, end_s, stride)
    view = load_view(folder) if with_view else None
    payload = build_payload(meta, rows, view, with_view)
    text = json.dumps(payload, ensure_ascii=False, sort_keys=False, separators=(",", ":"))
    out = Path(out)
    out.parent.mkdir(parents=True, exist_ok=True)
    if gzip_output is None:
        gzip_output = out.suffix == ".gz"
    if gzip_output:
        with gzip.open(out, "wt", encoding="utf-8", compresslevel=9) as handle:
            handle.write(text)
    else:
        out.write_text(text, encoding="utf-8")
    return payload, rows


def main(argv=None):
    parser = argparse.ArgumentParser(
        description="Convert a pitch-replay clip folder into the JSON the Trequo app reads.")
    parser.add_argument("folder", help="clip folder (match.json + frames.parquet|frames.csv)")
    parser.add_argument("-o", "--out", required=True,
                        help="output file; ends in .gz for gzip (recommended)")
    parser.add_argument("--start", type=float, default=None, help="window start, seconds")
    parser.add_argument("--end", type=float, default=None, help="window end, seconds (exclusive)")
    parser.add_argument("--stride", type=int, default=1, help="keep every Nth frame")
    parser.add_argument("--with-view", action="store_true",
                        help="carry the camera footprint (view.parquet) through")
    parser.add_argument("--plain", action="store_true", help="write plain JSON, never gzip")
    args = parser.parse_args(argv)
    try:
        payload, rows = convert(args.folder, args.out, args.start, args.end,
                                args.stride, args.with_view, False if args.plain else None)
    except ClipError as exc:
        print(f"error: {exc}", file=sys.stderr)
        return 2
    except OSError as exc:
        print(f"error: cannot read clip: {exc}", file=sys.stderr)
        return 3
    print(f"wrote {args.out}")
    print(report(payload, rows))
    return 0


if __name__ == "__main__":
    sys.exit(main())
