#!/usr/bin/env python3
"""Generate the synthetic demo clip bundled in the app's assets/tracking/.

The clip is small (90 frames at 25 fps, 3.6 s), clearly labelled synthetic,
and exercises every honesty rule the app asserts: an extrapolated stretch for
home 7, a shot segment the analytics must skip, a loose ball, and one gap in
the written frames so frame lookup has to stay sparse-safe.

Regenerate after changing the shape of the contract:

    python3 tools/make-demo-clip.py

Output: android/app/src/main/assets/tracking/pitch-replay-clip-demo.json
(plain JSON: the Android asset pipeline already serves it verbatim, and a
3 KB clip does not need its own decompression step on the phone).
"""
import gzip
import json
import math
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "android/app/src/main/assets/tracking/pitch-replay-clip-demo.json"

FPS = 25.0
N_FRAMES = 90
SEGMENTS = [
    {"startFrame": 0, "endFrame": 59, "usable": True, "reason": None},
    {"startFrame": 60, "endFrame": 89, "usable": False, "reason": "shot"},
]


def position(frame, track):
    """Smooth synthetic paths, in metres, pitch centred on (0, 0)."""
    t = frame / FPS
    if track == 7:  # home, drifting along the left touchline
        return -20.0 + 8.0 * math.sin(t), -5.0 + 3.0 * math.cos(t)
    if track == 8:  # home, holding midfield
        return -5.0 + 2.0 * math.cos(t), 8.0
    if track == 9:  # away, marking home 7
        return -20.0 + 8.0 * math.sin(t) + 1.2, -5.0 + 3.0 * math.cos(t) - 1.0
    if track == 12:  # referee, trailing play
        return -10.0 + 4.0 * math.sin(t), 0.0
    if track == 1:  # ball, with the passing sequence
        return -20.0 + 8.0 * math.sin(t), -5.0 + 3.0 * math.cos(t)
    raise ValueError(track)


def main():
    frames = []
    for frame in range(N_FRAMES):
        if frame % 10 == 9:  # sparse-write gaps: the reader must skip cleanly
            continue
        t = frame / FPS
        tracks = []
        for track, role in ((7, "home"), (8, "home"), (9, "away"), (12, "referee"), (1, "ball")):
            x, y = position(frame, track)
            observed = not (track == 7 and 20 <= frame <= 24)  # extrapolated stretch
            tracks.append({
                "id": track,
                "role": role,
                "x": round(x, 3),
                "y": round(y, 3),
                "observed": observed,
                "confidence": round(0.95 if observed else 0.35, 3),
            })
        frames.append({"frame": frame, "t": round(t, 6), "tracks": tracks})

    payload = {
        "contract": "trequo.tracking-clip/1",
        "fromContract": "pitch-replay/match.json@1",
        "formatVersion": 1,
        "fps": FPS,
        "nFrames": N_FRAMES,
        "pitch": {"length": 105.0, "width": 68.0},
        "homeAttacks": "left",
        "source": "Synthetic demo clip (not a real match)",
        "sourceVideo": None,
        "home": {"name": "Demo Home", "colour": "#E63946"},
        "away": {"name": "Demo Away", "colour": "#2A6FDB"},
        "segments": SEGMENTS,
        "frames": frames,
    }
    text = json.dumps(payload, ensure_ascii=False, separators=(",", ":"))
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text(text, encoding="utf-8")
    observed = sum(1 for f in frames for tr in f["tracks"] if tr["observed"])
    extrapolated = sum(1 for f in frames for tr in f["tracks"] if not tr["observed"])
    print(f"wrote {OUT.relative_to(ROOT)}")
    print(f"frames written {len(frames)} of {N_FRAMES}, tracks 5, "
          f"observed {observed}, extrapolated {extrapolated}")


if __name__ == "__main__":
    main()
