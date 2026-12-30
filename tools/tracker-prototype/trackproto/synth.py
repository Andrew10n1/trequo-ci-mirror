"""Synthetic clip generator with ground truth.

No real footage is used. The clip is drawn from code: a green pitch, 12 coloured discs
(two teams of six) and one white ball, seen through a fixed perspective camera.
Ground truth is kept in pitch metres so the tracker output can be scored.
"""
import math

from .homography import estimate_homography, apply_homography

PITCH_L = 105.0
PITCH_W = 68.0
WIDTH = 320
HEIGHT = 200
FPS = 25.0

# Pitch corner (metres) -> image pixel. Far touchline is narrower: a perspective camera.
PITCH_TO_IMAGE_CORNERS = [
    ((0.0, 0.0), (20.0, 170.0)),
    ((PITCH_L, 0.0), (300.0, 170.0)),
    ((PITCH_L, PITCH_W), (260.0, 30.0)),
    ((0.0, PITCH_W), (60.0, 30.0)),
]

H_PITCH_TO_IMAGE = estimate_homography(
    [p for p, _ in PITCH_TO_IMAGE_CORNERS], [i for _, i in PITCH_TO_IMAGE_CORNERS])

BACKGROUND = bytes([40, 120, 40])
RED = bytes([220, 30, 30])
BLUE = bytes([30, 30, 220])
WHITE = bytes([255, 255, 255])

PLAYER_RADIUS_PX = 4
BALL_RADIUS_PX = 2

# Player home positions in metres: 6 columns, two rows (red row, blue row).
COLUMNS = [12.0, 28.0, 44.0, 60.0, 76.0, 92.0]
RED_ROW_Y = 22.0
BLUE_ROW_Y = 46.0


def pitch_to_image(x, y):
    return apply_homography(H_PITCH_TO_IMAGE, x, y)


def truth_at(frame_index, n_frames):
    """Ground truth for one frame: dict of object id -> (team, x_m, y_m)."""
    t = frame_index / FPS
    truth = {}
    for i, base_x in enumerate(COLUMNS):
        phase = 0.7 * i
        wx = 2.0 * math.sin(2 * math.pi * 0.25 * t + phase)
        wy = 1.5 * math.cos(2 * math.pi * 0.2 * t + phase)
        truth["RED-%02d" % (i + 1)] = ("RED", base_x + wx, RED_ROW_Y + wy)
        truth["BLUE-%02d" % (i + 1)] = ("BLUE", base_x - wx, BLUE_ROW_Y - wy)
    duration = max(n_frames - 1, 1) / FPS
    frac = min(t / duration, 1.0) if duration else 0.0
    bx = 10.0 + 85.0 * frac
    by = 34.0 + 6.0 * math.sin(2 * math.pi * frac * 2)
    truth["BALL"] = ("BALL", bx, by)
    return truth


def _disc(buf, cx, cy, r, colour):
    x0, y0 = int(round(cx)), int(round(cy))
    for y in range(y0 - r, y0 + r + 1):
        if not 0 <= y < HEIGHT:
            continue
        for x in range(x0 - r, x0 + r + 1):
            if 0 <= x < WIDTH and (x - x0) ** 2 + (y - y0) ** 2 <= r * r:
                i = (y * WIDTH + x) * 3
                buf[i:i + 3] = colour


def render_frame(frame_index, n_frames):
    """Return (rgb bytearray of WIDTH*HEIGHT*3, truth dict in pitch metres)."""
    buf = bytearray(BACKGROUND * (WIDTH * HEIGHT))
    truth = truth_at(frame_index, n_frames)
    for oid, (team, x, y) in truth.items():
        px, py = pitch_to_image(x, y)
        if team == "RED":
            _disc(buf, px, py, PLAYER_RADIUS_PX, RED)
        elif team == "BLUE":
            _disc(buf, px, py, PLAYER_RADIUS_PX, BLUE)
    ball = truth["BALL"]
    bpx, bpy = pitch_to_image(ball[1], ball[2])
    _disc(buf, bpx, bpy, BALL_RADIUS_PX, WHITE)
    return buf, truth


def generate(n_frames):
    """Yield (frame_index, rgb bytes, truth) for n_frames frames."""
    for k in range(n_frames):
        buf, truth = render_frame(k, n_frames)
        yield k, bytes(buf), truth
