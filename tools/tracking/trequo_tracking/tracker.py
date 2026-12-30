"""ByteTrack-style multi-object tracking, pure stdlib.

Two-stage association (the ByteTrack idea, written from scratch):
high-confidence detections are matched to tracks first; remaining tracks
then get a second chance against low-confidence detections instead of
being dropped, which keeps identities alive through partial occlusion.
Motion model: constant-velocity Kalman filter on the box centre.
Assignment: greedy by cost (IoU + centre distance gate) — deterministic
and adequate at football densities; no scipy needed.

This is the dependency-free fallback. When Ultralytics is installed the
CLI can use its tracker instead; both feed the same export.
"""
from __future__ import annotations

import math
from dataclasses import dataclass, field


@dataclass
class Detection:
    frame: int
    cls: str            # "player" | "goalkeeper" | "referee" | "ball"
    bbox: tuple         # (x1, y1, x2, y2) image pixels
    confidence: float
    colour: tuple | None = None   # median jersey RGB 0..255, if sampled
    track_id: int | None = None   # set when an external tracker ran

    @property
    def centre(self):
        x1, y1, x2, y2 = self.bbox
        return ((x1 + x2) / 2.0, (y1 + y2) / 2.0)

    @property
    def foot(self):
        """Ground contact point: bottom-centre of the box."""
        x1, y1, x2, y2 = self.bbox
        return ((x1 + x2) / 2.0, y2)


def iou(a, b) -> float:
    ax1, ay1, ax2, ay2 = a
    bx1, by1, bx2, by2 = b
    ix = max(0.0, min(ax2, bx2) - max(ax1, bx1))
    iy = max(0.0, min(ay2, by2) - max(ay1, by1))
    inter = ix * iy
    union = ((ax2 - ax1) * (ay2 - ay1) + (bx2 - bx1) * (by2 - by1) - inter)
    return inter / union if union > 0 else 0.0


class _KalmanCV:
    """Constant-velocity Kalman filter over (x, y, vx, vy), dt in frames."""

    def __init__(self, x, y):
        self.s = [x, y, 0.0, 0.0]
        self.p = [[25.0 if i == j else 0.0 for j in range(4)] for i in range(4)]
        self.q = 4.0    # process noise (px^2 / frame^3-ish, tuned loose)
        self.r = 9.0    # measurement noise (px^2)

    def predict(self, dt=1.0):
        s, p = self.s, self.p
        s[0] += s[2] * dt
        s[1] += s[3] * dt
        # P = F P F^T + Q, F = [[1,0,dt,0],[0,1,0,dt],[0,0,1,0],[0,0,0,1]]
        fp = [[p[i][j] + (dt * p[i + 2][j] if i < 2 else 0.0)
               for j in range(4)] for i in range(4)]
        new_p = [[fp[i][j] + (dt * fp[i][j + 2] if j < 2 else 0.0)
                  for j in range(4)] for i in range(4)]
        for i in range(4):
            new_p[i][i] += self.q * (dt ** 4 / 4.0 if i < 2 else dt ** 2)
        self.p = new_p
        return (s[0], s[1])

    def update(self, x, y):
        p = self.p
        # Innovation covariance S = H P H^T + R (2x2), H picks position.
        s00, s01 = p[0][0] + self.r, p[0][1]
        s10, s11 = p[1][0], p[1][1] + self.r
        det = s00 * s11 - s01 * s10
        if abs(det) < 1e-12:
            return
        inv = [[s11 / det, -s01 / det], [-s10 / det, s00 / det]]
        gain = [[p[i][0] * inv[0][0] + p[i][1] * inv[1][0],
                 p[i][0] * inv[0][1] + p[i][1] * inv[1][1]]
                for i in range(4)]
        innov = (x - self.s[0], y - self.s[1])
        for i in range(4):
            self.s[i] += gain[i][0] * innov[0] + gain[i][1] * innov[1]
        # P = (I - K H) P
        self.p = [[p[i][j] - gain[i][0] * p[0][j] - gain[i][1] * p[1][j]
                   for j in range(4)] for i in range(4)]


@dataclass
class Track:
    track_id: int
    cls: str
    observations: list = field(default_factory=list)  # Detection, by frame
    hits: int = 0
    age_since_seen: int = 0
    born_frame: int = 0
    last_frame: int = -1
    _kf: _KalmanCV | None = None
    _last_bbox: tuple | None = None
    _predicted_centre: tuple | None = None

    @property
    def mean_confidence(self):
        if not self.observations:
            return 0.0
        return sum(d.confidence for d in self.observations) / len(self.observations)

    def median_colour(self):
        cols = [d.colour for d in self.observations if d.colour is not None]
        if not cols:
            return None
        return tuple(sorted(c[i] for c in cols)[len(cols) // 2]
                     for i in range(3))


class ByteStyleTracker:
    """Track one class at a time (players, ball separately)."""

    def __init__(self, high_conf=0.5, low_conf=0.15, max_age=30,
                 min_hits=3, max_centre_dist_px=120.0):
        self.high_conf = high_conf
        self.low_conf = low_conf
        self.max_age = max_age          # frames a lost track is kept
        self.min_hits = min_hits        # detections before a track is real
        self.max_centre_dist_px = max_centre_dist_px
        self._tracks: list[Track] = []
        self._next_id = 1
        self.finished: list[Track] = []

    def _cost(self, track: Track, det: Detection):
        """None = gated out. Lower is better."""
        pred = track._predicted_centre
        cx, cy = det.centre
        dist = math.hypot(cx - pred[0], cy - pred[1])
        if dist > self.max_centre_dist_px:
            return None
        overlap = iou(track._last_bbox, det.bbox)
        return (1.0 - overlap) + dist / self.max_centre_dist_px

    def _associate(self, tracks, dets):
        pairs = []
        for ti, track in enumerate(tracks):
            for di, det in enumerate(dets):
                cost = self._cost(track, det)
                if cost is not None:
                    pairs.append((cost, ti, di))
        pairs.sort()
        used_t, used_d, matches = set(), set(), []
        for _cost, ti, di in pairs:
            if ti in used_t or di in used_d:
                continue
            used_t.add(ti)
            used_d.add(di)
            matches.append((tracks[ti], dets[di]))
        rest_t = [t for i, t in enumerate(tracks) if i not in used_t]
        rest_d = [d for i, d in enumerate(dets) if i not in used_d]
        return matches, rest_t, rest_d

    def _apply(self, track: Track, det: Detection):
        det.track_id = track.track_id
        track.observations.append(det)
        track.hits += 1
        track.age_since_seen = 0
        track.last_frame = det.frame
        track._last_bbox = det.bbox
        cx, cy = det.centre
        track._kf.update(cx, cy)

    def update(self, frame: int, detections):
        """Feed one frame's detections (single class). Returns live tracks."""
        for track in self._tracks:
            track._predicted_centre = track._kf.predict()
            track.age_since_seen += 1
        high = [d for d in detections if d.confidence >= self.high_conf]
        low = [d for d in detections
               if self.low_conf <= d.confidence < self.high_conf]
        # Stage 1: confident detections. Stage 2 (ByteTrack): low-conf
        # detections may only continue existing tracks, never start one.
        matches, rest_t, rest_high = self._associate(self._tracks, high)
        for track, det in matches:
            self._apply(track, det)
        matches2, rest_t, _rest_low = self._associate(rest_t, low)
        for track, det in matches2:
            self._apply(track, det)
        for det in rest_high:
            cx, cy = det.centre
            track = Track(track_id=self._next_id, cls=det.cls,
                          born_frame=frame, _kf=_KalmanCV(cx, cy),
                          _last_bbox=det.bbox, _predicted_centre=(cx, cy))
            self._next_id += 1
            self._apply(track, det)
            self._tracks.append(track)
        survivors = []
        for track in self._tracks:
            if track.age_since_seen > self.max_age:
                if track.hits >= self.min_hits:
                    self.finished.append(track)
                # tentative tracks that never confirmed are discarded as
                # likely false positives (counted by the caller via births)
            else:
                survivors.append(track)
        self._tracks = survivors
        return [t for t in self._tracks if t.hits >= self.min_hits]

    def finish(self):
        """All confirmed tracks, including still-live ones."""
        out = list(self.finished)
        out.extend(t for t in self._tracks if t.hits >= self.min_hits)
        return sorted(out, key=lambda t: t.track_id)

    @property
    def total_births(self):
        return self._next_id - 1
