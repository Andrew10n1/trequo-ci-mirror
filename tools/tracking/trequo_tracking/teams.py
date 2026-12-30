"""Team assignment by jersey colour clustering (pure stdlib).

Deterministic 2-means over each track's median jersey colour. Referees
and goalkeepers wear different kits and will land in whichever cluster
is nearer — that is a known limit, surfaced via per-track assignment
confidence (distance margin), never hidden. If the detector labelled a
track "referee", the pipeline keeps that role and excludes it here.
"""
from __future__ import annotations

import math


def _dist(a, b):
    return math.sqrt(sum((a[i] - b[i]) ** 2 for i in range(3)))


def cluster_teams(colours: dict, home_colour=None):
    """colours: {track_id: (r, g, b)}. Returns {track_id: (side, conf)}
    with side "home"/"away", plus (home_centroid, away_centroid).

    home_colour: optional (r,g,b) hint; the nearer centroid is "home".
    Without a hint the split is arbitrary but stable, and the caller
    must label it as such.
    """
    items = [(tid, c) for tid, c in colours.items() if c is not None]
    if len(items) < 2:
        return {}, (None, None)
    # Farthest-point initialisation: deterministic, no RNG.
    first = items[0][1]
    second = max(items, key=lambda kv: _dist(kv[1], first))[1]
    centroids = [tuple(float(v) for v in first),
                 tuple(float(v) for v in second)]
    assignment = {}
    for _ in range(50):
        changed = False
        groups = [[], []]
        for tid, colour in items:
            k = 0 if _dist(colour, centroids[0]) <= _dist(colour, centroids[1]) else 1
            groups[k].append(colour)
            if assignment.get(tid) != k:
                assignment[tid] = k
                changed = True
        for k in range(2):
            if groups[k]:
                centroids[k] = tuple(
                    sum(c[i] for c in groups[k]) / len(groups[k])
                    for i in range(3))
        if not changed:
            break
    home_k = 0
    if home_colour is not None:
        home_k = 0 if (_dist(home_colour, centroids[0])
                       <= _dist(home_colour, centroids[1])) else 1
    out = {}
    for tid, colour in items:
        d_home = _dist(colour, centroids[home_k])
        d_away = _dist(colour, centroids[1 - home_k])
        side = "home" if d_home <= d_away else "away"
        # Margin confidence: 1 at a centroid, 0.5 exactly between them.
        total = d_home + d_away
        conf = 0.5 + 0.5 * abs(d_home - d_away) / total if total > 0 else 0.5
        out[tid] = (side, round(conf, 3))
    return out, (centroids[home_k], centroids[1 - home_k])


def hex_to_rgb(text: str):
    text = text.strip().lstrip("#")
    if len(text) != 6:
        raise ValueError(f"colour must be #RRGGBB, got {text!r}")
    return tuple(int(text[i:i + 2], 16) for i in (0, 2, 4))


def rgb_to_hex(rgb) -> str:
    return "#" + "".join(f"{max(0, min(255, round(v))):02X}" for v in rgb)
