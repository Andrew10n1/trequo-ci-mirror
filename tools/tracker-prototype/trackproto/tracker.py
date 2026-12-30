"""ByteTrack-style tracker (two-stage association, one pool per class).

Re-implemented from the published ByteTrack idea (Zhang et al., 2022; MIT-licensed reference
code at github.com/FoundationVision/ByteTrack). No code is copied, so no MIT notice is needed
here. Simplifications, all stated in the README:
- Motion model: constant velocity from the last two matched positions, no Kalman filter.
- Association: greedy by IoU instead of the Hungarian (lapjv) solver. Fine for 6-a-side
  scenes with well-separated players, can swap identities in crowded scenes.
"""
from dataclasses import dataclass, field


@dataclass
class Track:
    track_id: int
    cx: float
    cy: float
    half: float
    vx: float = 0.0
    vy: float = 0.0
    hits: int = 1
    misses: int = 0
    history: list = field(default_factory=list)  # (frame_index, cx, cy) for matched frames


def _iou(ax, ay, ah, bx, by, bh):
    x1 = max(ax - ah, bx - bh)
    y1 = max(ay - ah, by - bh)
    x2 = min(ax + ah, bx + bh)
    y2 = min(ay + ah, by + bh)
    iw = max(0.0, x2 - x1)
    ih = max(0.0, y2 - y1)
    inter = iw * ih
    if inter <= 0.0:
        return 0.0
    union = (2 * ah) ** 2 + (2 * bh) ** 2 - inter
    return inter / union


class ByteTrackLite:
    def __init__(self, high_thresh=0.5, low_thresh=0.1, new_track_thresh=0.5,
                 match_iou=0.3, max_age=15):
        self.high_thresh = high_thresh
        self.low_thresh = low_thresh
        self.new_track_thresh = new_track_thresh
        self.match_iou = match_iou
        self.max_age = max_age
        self.tracks = []
        self._next_id = 1
        self.stats = {"matched_high": 0, "matched_low": 0, "new_tracks": 0, "stage2_candidates": 0}

    def _associate(self, tracks, dets, frame_index):
        """Greedy IoU matching of predicted track boxes to detections. Returns matches, unmatched tracks, unmatched dets."""
        pairs = []
        for ti, t in enumerate(tracks):
            px = t.cx + t.vx
            py = t.cy + t.vy
            for di, d in enumerate(dets):
                iou = _iou(px, py, t.half, d.cx, d.cy, d.half)
                if iou >= self.match_iou:
                    pairs.append((iou, ti, di))
        pairs.sort(reverse=True)
        used_t, used_d, matches = set(), set(), []
        for iou, ti, di in pairs:
            if ti in used_t or di in used_d:
                continue
            used_t.add(ti)
            used_d.add(di)
            matches.append((ti, di))
        unmatched_t = [ti for ti in range(len(tracks)) if ti not in used_t]
        unmatched_d = [di for di in range(len(dets)) if di not in used_d]
        return matches, unmatched_t, unmatched_d

    def _update_track(self, t, det, frame_index):
        new_vx = det.cx - t.cx
        new_vy = det.cy - t.cy
        t.vx = 0.5 * t.vx + 0.5 * new_vx
        t.vy = 0.5 * t.vy + 0.5 * new_vy
        t.cx, t.cy, t.half = det.cx, det.cy, det.half
        t.hits += 1
        t.misses = 0
        t.history.append((frame_index, det.cx, det.cy))

    def update(self, dets, frame_index, next_id_source=None):
        """Advance one frame. dets: list of Detection (one class). Returns the matched tracks this frame."""
        high = [d for d in dets if d.score >= self.high_thresh]
        low = [d for d in dets if self.low_thresh <= d.score < self.high_thresh]

        active = [t for t in self.tracks if t.misses <= self.max_age]
        matches, unmatched_t, unmatched_d = self._associate(active, high, frame_index)
        matched_now = []
        for ti, di in matches:
            self._update_track(active[ti], high[di], frame_index)
            matched_now.append(active[ti])
            self.stats["matched_high"] += 1

        # Stage 2: low-score detections may only rescue tracks that missed stage 1.
        remaining = [active[ti] for ti in unmatched_t]
        self.stats["stage2_candidates"] += len(remaining)
        matches2, still_unmatched, _ = self._associate(remaining, low, frame_index)
        for ti, di in matches2:
            self._update_track(remaining[ti], low[di], frame_index)
            matched_now.append(remaining[ti])
            self.stats["matched_low"] += 1
        rescued = {id(remaining[ti]) for ti, _ in matches2}
        for t in remaining:
            if id(t) not in rescued:
                t.misses += 1

        # New tracks from unmatched high-score detections.
        for di in unmatched_d:
            d = high[di]
            if d.score < self.new_track_thresh:
                continue
            tid = self._next_id if next_id_source is None else next_id_source()
            if next_id_source is None:
                self._next_id += 1
            t = Track(track_id=tid, cx=d.cx, cy=d.cy, half=d.half)
            t.history.append((frame_index, d.cx, d.cy))
            self.tracks.append(t)
            matched_now.append(t)
            self.stats["new_tracks"] += 1

        self.tracks = [t for t in self.tracks if t.misses <= self.max_age]
        return matched_now
