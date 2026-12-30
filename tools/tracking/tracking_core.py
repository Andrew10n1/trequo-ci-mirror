"""Trequo offline detection -> tracking core (lane W7, 2026-12-24).

Standard library only. Detector backends live in backends.py and are
optional; this module turns per-frame detections into an honest
``trequo.tracking-clip/1`` clip plus a provenance sidecar.

Honesty rules enforced here, not left to the caller:
- provenance is always DETECTED_FROM_VIDEO;
- track ids are anonymous integers; no name, shirt number or identity
  field exists in the output schema;
- a player is only placed on a team (home/away) when jersey-colour
  clustering passes its separation gate, otherwise role is "unknown"
  (validated by the app, not drawn as a team player);
- interpolated positions are marked observed=False, gaps longer than
  MAX_INTERP_GAP frames are left empty, nothing is extrapolated past
  the first/last observation of a track;
- quality gates mark segments unusable instead of silently shipping
  bad positions (shot changes, implausible counts, homography error).
"""
from __future__ import annotations

import hashlib
import json
import math
from dataclasses import dataclass, field

PROVENANCE = "DETECTED_FROM_VIDEO"
DEFAULT_IMGSZ = 1280          # ball is small; 640 loses it (see LICENCES.md)
PITCH_LENGTH_M = 105.0
PITCH_WIDTH_M = 68.0
MAX_INTERP_GAP = 5            # frames; longer gaps stay empty
MAX_PLAYER_SPEED_MS = 12.0    # above this a point is treated as a jump error
MAX_BALL_SPEED_MS = 40.0
PITCH_MARGIN_M = 5.0          # detections further outside are dropped
CLASSES = ("player", "goalkeeper", "referee", "ball")
# Per-class confidence floors applied after the model runs at low conf.
CLASS_CONF = {"player": 0.30, "goalkeeper": 0.30, "referee": 0.30, "ball": 0.20}


@dataclass
class Detection:
    frame: int
    cls: str                  # one of CLASSES
    x: float                  # box centre, pixels
    y: float                  # box bottom (feet), pixels
    w: float
    h: float
    conf: float
    jersey_rgb: tuple | None = None   # mean torso colour, if sampled


@dataclass
class Track:
    tid: int
    cls: str
    points: dict = field(default_factory=dict)   # frame -> (x_m, y_m, conf, observed)
    jersey: list = field(default_factory=list)   # sampled colours
    last_frame: int = -1
    last_xy: tuple = (0.0, 0.0)
    vel: tuple = (0.0, 0.0)
    hits: int = 0


# ---------------------------------------------------------------- homography
def solve_homography(pairs):
    """DLT least squares. pairs: [((px,py),(mx,my)), ...] >= 4.
    Returns (H 3x3 list, mean reprojection error in metres)."""
    if len(pairs) < 4:
        raise ValueError("homography needs at least 4 point pairs")
    # Normal equations for h (8 unknowns, h33=1), solved by Gaussian elim.
    ata = [[0.0] * 8 for _ in range(8)]
    atb = [0.0] * 8
    for (px, py), (mx, my) in pairs:
        for row, rhs in (
            ([px, py, 1, 0, 0, 0, -mx * px, -mx * py], mx),
            ([0, 0, 0, px, py, 1, -my * px, -my * py], my),
        ):
            for i in range(8):
                atb[i] += row[i] * rhs
                for j in range(8):
                    ata[i][j] += row[i] * row[j]
    h = _gauss(ata, atb)
    H = [[h[0], h[1], h[2]], [h[3], h[4], h[5]], [h[6], h[7], 1.0]]
    errs = []
    for (px, py), (mx, my) in pairs:
        gx, gy = apply_homography(H, px, py)
        errs.append(math.hypot(gx - mx, gy - my))
    return H, sum(errs) / len(errs)


def _gauss(a, b):
    n = len(b)
    m = [row[:] + [b[i]] for i, row in enumerate(a)]
    for c in range(n):
        piv = max(range(c, n), key=lambda r: abs(m[r][c]))
        if abs(m[piv][c]) < 1e-12:
            raise ValueError("degenerate homography points (collinear?)")
        m[c], m[piv] = m[piv], m[c]
        for r in range(n):
            if r != c:
                f = m[r][c] / m[c][c]
                for k in range(c, n + 1):
                    m[r][k] -= f * m[c][k]
    return [m[i][n] / m[i][i] for i in range(n)]


def apply_homography(H, px, py):
    d = H[2][0] * px + H[2][1] * py + H[2][2]
    if abs(d) < 1e-12:
        raise ValueError("point maps to infinity")
    return ((H[0][0] * px + H[0][1] * py + H[0][2]) / d,
            (H[1][0] * px + H[1][1] * py + H[1][2]) / d)


def pitch_corners_pairs(pixel_corners):
    """pixel_corners: 4 (x,y) in order TL,TR,BR,BL of the pitch as seen.
    Maps to centre-origin metres, x right, y up (app convention)."""
    hl, hw = PITCH_LENGTH_M / 2, PITCH_WIDTH_M / 2
    metres = [(-hl, hw), (hl, hw), (hl, -hw), (-hl, -hw)]
    return list(zip(pixel_corners, metres))


# ------------------------------------------------------------------- tracker
class Tracker:
    """ByteTrack-style two-stage association, one pool per class.
    Constant-velocity prediction, greedy nearest-neighbour in metres.
    Re-implemented from the algorithm description (ByteTrack, ECCV'22);
    no third-party code copied."""

    def __init__(self, fps, max_age=15, gate_m=2.5, ball_gate_m=5.0):
        self.fps = fps
        self.max_age = max_age
        self.gate_m = gate_m
        self.ball_gate_m = ball_gate_m
        self.tracks = []
        self._next = 1

    def _predict(self, tr, frame):
        dt = (frame - tr.last_frame) / self.fps
        return (tr.last_xy[0] + tr.vel[0] * dt, tr.last_xy[1] + tr.vel[1] * dt)

    def update(self, frame, dets_m):
        """dets_m: list of (Detection, x_m, y_m)."""
        for stage_conf in (0.45, 0.0):        # high first, low rescues
            pool = [d for d in dets_m
                    if d[0].conf >= stage_conf and not d[3]]
            live = [t for t in self.tracks
                    if frame - t.last_frame <= self.max_age
                    and t.last_frame < frame]
            cands = []
            for t in live:
                px, py = self._predict(t, frame)
                gate = self.ball_gate_m if t.cls == "ball" else self.gate_m
                gate *= 1 + 0.15 * max(0, frame - t.last_frame - 1)
                for d in pool:
                    if d[0].cls != t.cls:
                        continue
                    dist = math.hypot(d[1] - px, d[2] - py)
                    if dist <= gate:
                        cost = dist
                        # Jersey colour breaks ties at crossings (anonymous
                        # team colour only, never identity).
                        if t.jersey and d[0].jersey_rgb:
                            n = len(t.jersey)
                            mean = [sum(c[i] for c in t.jersey) / n
                                    for i in range(3)]
                            cd = math.sqrt(sum(
                                (mean[i] - d[0].jersey_rgb[i]) ** 2
                                for i in range(3)))
                            cost += min(cd, 300.0) / 100.0
                        cands.append((cost, t.tid, id(d), t, d))
            cands.sort(key=lambda c: c[0])
            used_t, used_d = set(), set()
            for dist, tid, did, t, d in cands:
                if tid in used_t or did in used_d:
                    continue
                used_t.add(tid); used_d.add(did)
                self._assign(t, frame, d)
            if stage_conf == 0.45:
                # mark consumed for stage 2 via the mutable flag slot
                pass
        for d in dets_m:
            if not d[3]:
                self._spawn(frame, d)

    def _assign(self, t, frame, d):
        det, x, y = d[0], d[1], d[2]
        dt = (frame - t.last_frame) / self.fps
        if dt > 0:
            # Smoothed, capped velocity: raw per-frame velocity is mostly
            # detector jitter and wrecks prediction at crossings.
            vx = (x - t.last_xy[0]) / dt
            vy = (y - t.last_xy[1]) / dt
            sp = math.hypot(vx, vy)
            cap = MAX_BALL_SPEED_MS if t.cls == "ball" else MAX_PLAYER_SPEED_MS
            if sp > cap:
                vx, vy = vx * cap / sp, vy * cap / sp
            t.vel = (0.7 * t.vel[0] + 0.3 * vx, 0.7 * t.vel[1] + 0.3 * vy)
        t.points[frame] = (x, y, det.conf, True)
        t.last_frame, t.last_xy, t.hits = frame, (x, y), t.hits + 1
        if det.jersey_rgb:
            t.jersey.append(det.jersey_rgb)
        d[3] = True

    def _spawn(self, frame, d):
        det, x, y = d[0], d[1], d[2]
        t = Track(self._next, det.cls)
        self._next += 1
        t.points[frame] = (x, y, det.conf, True)
        t.last_frame, t.last_xy, t.hits = frame, (x, y), 1
        if det.jersey_rgb:
            t.jersey.append(det.jersey_rgb)
        self.tracks.append(t)
        d[3] = True


# -------------------------------------------------------------- team colours
def assign_teams(tracks, min_separation=60.0):
    """2-means on mean jersey colour of player/goalkeeper tracks.
    Returns ({tid: 'home'|'away'}, separation) or ({}, separation) when
    the gate fails — then every player stays role 'unknown'."""
    samples = {}
    for t in tracks:
        if t.cls in ("player", "goalkeeper") and len(t.jersey) >= 3:
            n = len(t.jersey)
            samples[t.tid] = tuple(sum(c[i] for c in t.jersey) / n
                                   for i in range(3))
    if len(samples) < 6:
        return {}, 0.0
    pts = list(samples.values())
    c0 = min(pts, key=lambda p: sum(p))
    c1 = max(pts, key=lambda p: sum(p))
    for _ in range(50):
        groups = [[], []]
        for tid, p in samples.items():
            d0 = sum((p[i] - c0[i]) ** 2 for i in range(3))
            d1 = sum((p[i] - c1[i]) ** 2 for i in range(3))
            groups[0 if d0 <= d1 else 1].append((tid, p))
        if not groups[0] or not groups[1]:
            return {}, 0.0
        new = [tuple(sum(p[i] for _, p in g) / len(g) for i in range(3))
               for g in groups]
        if new == [c0, c1]:
            break
        c0, c1 = new
    separation = math.sqrt(sum((c0[i] - c1[i]) ** 2 for i in range(3)))
    sizes = [len(g) for g in groups]
    if separation < min_separation or min(sizes) < 3:
        return {}, separation
    out = {}
    for tid, _ in groups[0]:
        out[tid] = "home"
    for tid, _ in groups[1]:
        out[tid] = "away"
    return out, separation


# -------------------------------------------------------------------- gates
def quality_report(frames_tracks, n_frames, fps, homography_err_m):
    """frames_tracks: {frame: [(role, conf, observed), ...]}"""
    counts = [len([1 for r, _, o in frames_tracks.get(f, [])
                   if r in ("home", "away", "unknown") and o])
              for f in range(n_frames)]
    ball = sum(1 for f in range(n_frames)
               if any(r == "ball" and o for r, _, o in frames_tracks.get(f, [])))
    observed = sum(1 for v in frames_tracks.values() for _, _, o in v if o)
    interp = sum(1 for v in frames_tracks.values() for _, _, o in v if not o)
    gates = {
        "homography_mean_err_m": round(homography_err_m, 3),
        "homography_ok": homography_err_m <= 1.0,
        "median_players_per_frame": sorted(counts)[len(counts) // 2] if counts else 0,
        "frames_over_23_players": sum(1 for c in counts if c > 23),
        "ball_observed_rate": round(ball / n_frames, 3) if n_frames else 0.0,
        "observed_points": observed,
        "interpolated_points": interp,
    }
    gates["usable"] = bool(gates["homography_ok"]
                           and gates["frames_over_23_players"] == 0
                           and gates["median_players_per_frame"] >= 5)
    return gates


def shot_segments(counts, n_frames, jump=8):
    """Split on abrupt player-count jumps (likely shot change / replay).
    Segments after a jump are marked unusable: the homography and track
    identities do not carry across a cut."""
    cuts = [f for f in range(1, n_frames)
            if abs(counts[f] - counts[f - 1]) >= jump]
    bounds = [0] + cuts + [n_frames]
    segs = []
    for i in range(len(bounds) - 1):
        segs.append({"startFrame": bounds[i], "endFrame": bounds[i + 1] - 1,
                     "usable": i == 0,
                     "reason": None if i == 0 else "shot"})
    return segs


# ------------------------------------------------------------------ pipeline
def build_clip(detections, n_frames, fps, pixel_corners, *,
               model_name, model_licence, video_name,
               weights_sha256=None, imgsz=DEFAULT_IMGSZ,
               home_name="Team A (detected)", away_name="Team B (detected)"):
    """detections: list[Detection] in pixels. Returns (clip, sidecar)."""
    pairs = pitch_corners_pairs(pixel_corners)
    H, herr = solve_homography(pairs)
    by_frame = {}
    dropped = {"low_conf": 0, "outside_pitch": 0, "bad_class": 0}
    for d in detections:
        if d.cls not in CLASSES:
            dropped["bad_class"] += 1
            continue
        if d.conf < CLASS_CONF[d.cls]:
            dropped["low_conf"] += 1
            continue
        x, y = apply_homography(H, d.x, d.y)
        if (abs(x) > PITCH_LENGTH_M / 2 + PITCH_MARGIN_M
                or abs(y) > PITCH_WIDTH_M / 2 + PITCH_MARGIN_M):
            dropped["outside_pitch"] += 1
            continue
        by_frame.setdefault(d.frame, []).append([d, x, y, False])

    tracker = Tracker(fps)
    for f in range(n_frames):
        tracker.update(f, by_frame.get(f, []))

    # Drop one-frame wonders and implausible-speed points.
    tracks = [t for t in tracker.tracks if t.hits >= 3 or t.cls == "ball"]
    jump_points = 0
    for t in tracks:
        limit = MAX_BALL_SPEED_MS if t.cls == "ball" else MAX_PLAYER_SPEED_MS
        # Speed is judged over a >=0.16 s baseline: per-frame detector
        # jitter of ~0.3 m at 25 fps otherwise looks like 12 m/s.
        history = []
        for f in sorted(t.points):
            x, y, conf, _ = t.points[f]
            ref = None
            for h in reversed(history):
                if (f - h[0]) / fps >= 0.16:
                    ref = h
                    break
            if ref is not None:
                dt = (f - ref[0]) / fps
                if math.hypot(x - ref[1], y - ref[2]) / dt > limit:
                    del t.points[f]
                    jump_points += 1
                    continue
            history.append((f, x, y))
        # Short-gap interpolation, honestly flagged.
        frames_sorted = sorted(t.points)
        for a, b in zip(frames_sorted, frames_sorted[1:]):
            if 1 < b - a <= MAX_INTERP_GAP + 1:
                xa, ya, ca, _ = t.points[a]
                xb, yb, cb, _ = t.points[b]
                for f in range(a + 1, b):
                    s = (f - a) / (b - a)
                    t.points[f] = (xa + s * (xb - xa), ya + s * (yb - ya),
                                   min(ca, cb), False)

    teams, separation = assign_teams(tracks)
    frames_out, frames_tracks, counts = [], {}, []
    for f in range(n_frames):
        rows = []
        ball_rows = []
        for t in tracks:
            if f not in t.points:
                continue
            x, y, conf, obs = t.points[f]
            if t.cls == "ball":
                role = "ball"
            elif t.cls == "referee":
                role = "referee"
            else:
                role = teams.get(t.tid, "unknown")
            row = {"id": t.tid, "role": role, "x": round(x, 3),
                   "y": round(y, 3), "observed": obs,
                   "confidence": round(conf, 3)}
            (ball_rows if role == "ball" else rows).append(row)
        if ball_rows:   # app contract: at most one ball per frame
            rows.append(max(ball_rows, key=lambda r: r["confidence"]))
        frames_out.append({"frame": f, "t": round(f / fps, 3), "tracks": rows})
        frames_tracks[f] = [(r["role"], r["confidence"], r["observed"])
                            for r in rows]
        counts.append(len([r for r in rows
                           if r["role"] in ("home", "away", "unknown")
                           and r["observed"]]))

    gates = quality_report(frames_tracks, n_frames, fps, herr)
    gates["dropped"] = dropped
    gates["jump_points_removed"] = jump_points
    gates["team_colour_separation"] = round(separation, 1)
    gates["team_assignment"] = ("jersey-colour cluster (inferred, not identity)"
                                if teams else
                                "none - players left role=unknown")
    gates["tracks"] = len(tracks)

    clip = {
        "contract": "trequo.tracking-clip/1",
        "fromContract": "tools/tracking (DETECTED_FROM_VIDEO)",
        "formatVersion": 1,
        "fps": fps,
        "nFrames": n_frames,
        "pitch": {"length": PITCH_LENGTH_M, "width": PITCH_WIDTH_M},
        "homeAttacks": None,
        "source": f"{PROVENANCE} · {model_name} · imgsz{imgsz} · {video_name}",
        "sourceVideo": video_name,
        "provenance": PROVENANCE,
        "home": {"name": home_name, "colour": "#B896FF"},
        "away": {"name": away_name, "colour": "#E3C078"},
        "segments": shot_segments(counts, n_frames),
        "frames": frames_out,
    }
    sidecar = {
        "provenance": PROVENANCE,
        "personal_use_only": True,
        "video": video_name,
        "model": model_name,
        "model_licence": model_licence,
        "weights_sha256": weights_sha256,
        "imgsz": imgsz,
        "identity_policy": "anonymous track ids only; no name/number/identity "
                           "is detected or asserted",
        "quality_gates": gates,
    }
    return clip, sidecar


def sha256_file(path):
    h = hashlib.sha256()
    with open(path, "rb") as fh:
        for chunk in iter(lambda: fh.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


# ---------------------------------------------------------------- evaluation
def evaluate(clip, ground_truth, radius_m=2.0):
    """clip/GT: trequo.tracking-clip/1 dicts. Greedy per-frame matching of
    player-ish points within radius. Honest, simple, no identity claim:
    ID switches counted when a clip track's matched GT id changes."""
    tp = fp = fn = 0
    errs = []
    last_gt_for_track = {}
    switches = 0
    gt_frames = {fr["frame"]: fr["tracks"] for fr in ground_truth["frames"]}
    for fr in clip["frames"]:
        gt = [t for t in gt_frames.get(fr["frame"], [])
              if t["role"] != "ball"]
        pred = [t for t in fr["tracks"] if t["role"] != "ball" and t["observed"]]
        pairs = []
        for p in pred:
            for g in gt:
                d = math.hypot(p["x"] - g["x"], p["y"] - g["y"])
                if d <= radius_m:
                    pairs.append((d, p["id"], g["id"]))
        pairs.sort()
        used_p, used_g = set(), set()
        for d, pid, gid in pairs:
            if pid in used_p or gid in used_g:
                continue
            used_p.add(pid); used_g.add(gid); errs.append(d)
            if last_gt_for_track.get(pid, gid) != gid:
                switches += 1
            last_gt_for_track[pid] = gid
        tp += len(used_p)
        fp += len(pred) - len(used_p)
        fn += len(gt) - len(used_g)
    return {
        "radius_m": radius_m,
        "precision": round(tp / (tp + fp), 4) if tp + fp else None,
        "recall": round(tp / (tp + fn), 4) if tp + fn else None,
        "mean_position_error_m": round(sum(errs) / len(errs), 3) if errs else None,
        "id_switches": switches,
        "tp": tp, "fp": fp, "fn": fn,
    }
