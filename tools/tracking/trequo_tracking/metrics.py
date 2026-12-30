"""Speed/distance with smoothing and sanity caps (pure stdlib).

Positions are DETECTED_FROM_VIDEO estimates, not measurements: jitter in
the box foot point becomes phantom speed, so speeds are computed on a
centred moving-average track and any step implying an impossible speed
is excluded from distance and counted, never silently absorbed.
"""
from __future__ import annotations

import math

MAX_PLAYER_SPEED_MPS = 12.0   # above the fastest recorded sprint speeds
MAX_BALL_SPEED_MPS = 45.0     # a struck ball; above this is a misdetect


def smooth(points, window=5):
    """Centred moving average over [(frame, x, y), ...] (frame-sorted).

    Only consecutive-frame runs are smoothed together; a gap restarts
    the window so smoothing never bridges an occlusion.
    """
    if window <= 1 or len(points) < 3:
        return list(points)
    half = window // 2
    out = []
    for i, (frame, _x, _y) in enumerate(points):
        xs, ys = [], []
        for j in range(max(0, i - half), min(len(points), i + half + 1)):
            if abs(points[j][0] - frame) <= half and \
                    all(points[k + 1][0] - points[k][0] == 1
                        for k in range(min(i, j), max(i, j))):
                xs.append(points[j][1])
                ys.append(points[j][2])
        out.append((frame, sum(xs) / len(xs), sum(ys) / len(ys)))
    return out


def track_metrics(points, fps, max_speed_mps=MAX_PLAYER_SPEED_MPS,
                  smooth_window=5):
    """points: [(frame, x_m, y_m)] observed only. Returns dict with
    distance_m, mean/max speed (smoothed, capped steps excluded),
    implausible_steps count and observed seconds."""
    if len(points) < 2 or fps <= 0:
        return {"distance_m": 0.0, "mean_speed_mps": 0.0,
                "max_speed_mps": 0.0, "implausible_steps": 0,
                "observed_seconds": 0.0, "speed_samples": 0}
    pts = smooth(sorted(points), smooth_window)
    distance = 0.0
    speeds = []
    implausible = 0
    observed_seconds = 0.0
    for (f0, x0, y0), (f1, x1, y1) in zip(pts, pts[1:]):
        dt = (f1 - f0) / fps
        if dt <= 0:
            continue
        step = math.hypot(x1 - x0, y1 - y0)
        speed = step / dt
        if speed > max_speed_mps:
            implausible += 1
            continue
        distance += step
        speeds.append(speed)
        observed_seconds += dt
    return {
        "distance_m": round(distance, 2),
        "mean_speed_mps": round(sum(speeds) / len(speeds), 3) if speeds else 0.0,
        "max_speed_mps": round(max(speeds), 3) if speeds else 0.0,
        "implausible_steps": implausible,
        "observed_seconds": round(observed_seconds, 2),
        "speed_samples": len(speeds),
    }
