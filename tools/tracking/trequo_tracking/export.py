"""Export to the app's clip contract + a mirror validator (pure stdlib).

Contract (android/.../tracking/PitchReplayClip.java, mirrored 2026-12-23):
  contract="trequo.tracking-clip/1", fromContract="pitch-replay/match.json@1",
  formatVersion=1, fps in 0.5..120, nFrames in 1..200000, pitch exactly
  105x68, homeAttacks "left"|"right"|null, source non-empty string,
  home/away {name, colour "#RRGGBB"}, segments non-empty and not
  contradictory [{startFrame,endFrame,usable,reason in
  shot|mapping|null}], frames ordered (<=30000 written), optional period
  1..5 non-decreasing, timestamps finite, >=0, strictly increasing inside
  a period and sampling-consistent with fps, each frame >=1 track
  {id int >=0 and role-stable across the clip, role in
  home|away|referee|ball|unknown, x, y pitch metres centre-origin within
  a 5 m run-off margin, observed bool, confidence optional 0..1}, at most
  one ball and at most 11 per team per frame, (frame,id) unique.
  Violations are counted and refused together, as on the phone.
  TrackingImport caps imports at 7500 frames.

validate_clip() re-checks every rule above so a bad file fails here,
on the PC, instead of on the phone. Extra keys are ignored by the app
parser; provenance rides in "producer" and in the source string.
"""
from __future__ import annotations

import math
import re

CONTRACT = "trequo.tracking-clip/1"
FROM_CONTRACT = "pitch-replay/match.json@1"
FORMAT_VERSION = 1
ROLES = {"home", "away", "referee", "ball", "unknown"}
SEGMENT_REASONS = {"shot", "mapping"}
MAX_IMPORT_FRAMES = 7500  # TrackingImport.MAX_FRAMES
MIN_FPS = 0.5
MAX_FPS = 120.0
MAX_N_FRAMES = 200000
MAX_WRITTEN_FRAMES = 30000
POSITION_MARGIN_M = 5.0
MAX_PER_TEAM_PER_FRAME = 11
_COLOUR = re.compile(r"#[0-9A-Fa-f]{6}$")
PROVENANCE = "DETECTED_FROM_VIDEO"


class ClipError(ValueError):
    pass


def build_clip(*, fps, n_frames, frames, source, home_name, home_colour,
               away_name, away_colour, home_attacks=None,
               source_video=None, producer=None):
    """frames: [{frame:int, t:float, tracks:[{id,role,x,y,observed,
    confidence}]}] — frames with no tracks must already be omitted
    (the app refuses them); n_frames is the contractual bound."""
    clip = {
        "contract": CONTRACT,
        "fromContract": FROM_CONTRACT,
        "formatVersion": FORMAT_VERSION,
        "fps": float(fps),
        "nFrames": int(n_frames),
        "pitch": {"length": 105.0, "width": 68.0},
        "homeAttacks": home_attacks,
        "source": source,
        "sourceVideo": source_video,
        "home": {"name": home_name, "colour": home_colour},
        "away": {"name": away_name, "colour": away_colour},
        "segments": [{"startFrame": 0, "endFrame": int(n_frames) - 1,
                      "usable": True, "reason": None}],
        "frames": frames,
        "producer": producer or {},
    }
    validate_clip(clip)
    return clip


def validate_clip(clip: dict) -> None:
    """Raise ClipError on the first contract violation (mirror of
    PitchReplayClip.parse; keep the two in step)."""
    def need(cond, msg):
        if not cond:
            raise ClipError(msg)

    need(clip.get("contract") == CONTRACT,
         f"unsupported contract: {clip.get('contract')!r}")
    need(clip.get("fromContract") == FROM_CONTRACT,
         f"unsupported source contract: {clip.get('fromContract')!r}")
    need(clip.get("formatVersion") == FORMAT_VERSION,
         f"unsupported formatVersion: {clip.get('formatVersion')!r}")
    fps = clip.get("fps")
    need(isinstance(fps, (int, float)) and math.isfinite(fps)
         and MIN_FPS <= fps <= MAX_FPS,
         f"fps {fps!r} is outside the credible sampling range "
         f"{MIN_FPS}..{MAX_FPS}")
    n_frames = clip.get("nFrames")
    need(isinstance(n_frames, int) and 1 <= n_frames <= MAX_N_FRAMES,
         f"nFrames {n_frames!r} is outside 1..{MAX_N_FRAMES}")
    pitch = clip.get("pitch") or {}
    need(abs(pitch.get("length", 0) - 105.0) <= 1e-6
         and abs(pitch.get("width", 0) - 68.0) <= 1e-6,
         "pitch must be exactly 105x68 m")
    need(clip.get("homeAttacks") in (None, "left", "right"),
         "homeAttacks must be left, right or null")
    need(isinstance(clip.get("source"), str) and clip["source"].strip(),
         "source must be a non-empty string")
    for side in ("home", "away"):
        team = clip.get(side) or {}
        need(bool(_COLOUR.match(str(team.get("colour", "")))),
             f"{side}.colour must be #RRGGBB")
    segments = clip.get("segments") or []
    need(len(segments) > 0, "segments must not be empty")
    for i, seg in enumerate(segments):
        need(seg.get("reason") in (None, "shot", "mapping"),
             f"segments[{i}].reason must be shot, mapping or null")
        need(0 <= seg["startFrame"] <= seg["endFrame"] < n_frames,
             f"segments[{i}] bounds must satisfy 0 <= start <= end < nFrames")
    contradictions = sum(
        1 for i, a in enumerate(segments) for b in segments[i + 1:]
        if bool(a.get("usable")) != bool(b.get("usable"))
        and a["startFrame"] <= b["endFrame"]
        and b["startFrame"] <= a["endFrame"])
    need(contradictions == 0,
         f"{contradictions} segment pair(s) contradict each other "
         "(usable and unusable over the same frames)")
    frames = clip.get("frames") or []
    need(len(frames) > 0, "the clip has no frames")
    need(len(frames) <= MAX_WRITTEN_FRAMES,
         f"the clip writes {len(frames)} frames (cap {MAX_WRITTEN_FRAMES})")
    seen = set()
    role_by_id = {}
    last = -1
    last_period = 1
    last_t = None
    bad = {"coords": 0, "confidence": 0, "ids": 0, "role_flips": 0,
           "team_overflow": 0, "times": 0, "sampling": 0}
    for i, frame in enumerate(frames):
        idx = frame["frame"]
        need(0 <= idx < n_frames, f"frames[{i}].frame outside clip bounds")
        need(idx > last, "frames must be ordered by frame")
        period = frame.get("period", 1)
        need(isinstance(period, int) and 1 <= period <= 5,
             f"frames[{i}].period {period!r} is outside 1..5")
        need(period >= last_period,
             f"frames[{i}].period goes backwards ({period} after {last_period})")
        t = frame["t"]
        need(isinstance(t, (int, float)) and math.isfinite(t),
             f"frames[{i}].t must be finite")
        if t < 0:
            bad["times"] += 1
        elif last >= 0 and period == last_period and last_t is not None:
            dt = t - last_t
            expected = (idx - last) / fps
            if dt <= 0:
                bad["times"] += 1
            elif dt < expected * 0.25 or dt > expected * 4.0 + 1.0:
                bad["sampling"] += 1
        last = idx
        last_period = period
        last_t = t
        tracks = frame.get("tracks") or []
        need(len(tracks) > 0, f"frames[{i}] has no tracks")
        balls = 0
        home = away = 0
        for j, track in enumerate(tracks):
            need(track.get("role") in ROLES,
                 f"frames[{i}].tracks[{j}] role must be one of {sorted(ROLES)}")
            if not isinstance(track.get("id"), int) or track["id"] < 0:
                bad["ids"] += 1
            previous_role = role_by_id.setdefault(track.get("id"), track["role"])
            if previous_role != track["role"]:
                bad["role_flips"] += 1
            key = (idx, track["id"])
            need(key not in seen, f"duplicate (frame, track_id) = {key}")
            seen.add(key)
            need(math.isfinite(track["x"]) and math.isfinite(track["y"]),
                 f"frames[{i}].tracks[{j}] x,y must be finite")
            if (abs(track["x"]) > 105.0 / 2 + POSITION_MARGIN_M
                    or abs(track["y"]) > 68.0 / 2 + POSITION_MARGIN_M):
                bad["coords"] += 1
            need(isinstance(track.get("observed"), bool),
                 f"frames[{i}].tracks[{j}].observed must be a boolean")
            conf = track.get("confidence")
            if conf is not None and not (math.isfinite(conf) and 0.0 <= conf <= 1.0):
                bad["confidence"] += 1
            if track["role"] == "ball":
                balls += 1
            elif track["role"] == "home":
                home += 1
            elif track["role"] == "away":
                away += 1
        need(balls <= 1, f"frames[{i}] has more than one ball")
        if home > MAX_PER_TEAM_PER_FRAME or away > MAX_PER_TEAM_PER_FRAME:
            bad["team_overflow"] += 1
    violations = sum(bad.values())
    need(violations == 0,
         f"clip validation refused {violations} violation(s): "
         f"{bad['coords']} position(s) outside pitch metres, "
         f"{bad['confidence']} confidence value(s) outside 0..1, "
         f"{bad['ids']} negative/non-integer track id(s), "
         f"{bad['role_flips']} track role flip(s), "
         f"{bad['team_overflow']} frame(s) with more than "
         f"{MAX_PER_TEAM_PER_FRAME} players on a team, "
         f"{bad['times']} bad timestamp(s), "
         f"{bad['sampling']} sampling step(s) inconsistent with fps {fps}")
