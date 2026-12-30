"""Pitch geometry and homography (pure stdlib).

Canonical frame (matches the app): metres from the centre spot,
x in [-52.5, 52.5] (length), y in [-34, 34] (width), pitch 105 x 68 m.
A homography maps image pixels -> pitch metres, solved from 4+ user
correspondences with normalised DLT. No position is ever invented here:
points outside the pitch are reported, not clamped.
"""
from __future__ import annotations

import math
from dataclasses import dataclass

PITCH_LENGTH_M = 105.0
PITCH_WIDTH_M = 68.0
HALF_LENGTH = PITCH_LENGTH_M / 2.0
HALF_WIDTH = PITCH_WIDTH_M / 2.0

# Named pitch landmarks in canonical metres, for calibration files.
# Standard markings: box 40.32 x 16.5 m, six-yard 18.32 x 5.5 m,
# penalty spot 11 m, centre circle radius 9.15 m.
LANDMARKS = {
    "centre_spot": (0.0, 0.0),
    "halfway_top": (0.0, HALF_WIDTH),
    "halfway_bottom": (0.0, -HALF_WIDTH),
    "corner_tl": (-HALF_LENGTH, HALF_WIDTH),
    "corner_tr": (HALF_LENGTH, HALF_WIDTH),
    "corner_bl": (-HALF_LENGTH, -HALF_WIDTH),
    "corner_br": (HALF_LENGTH, -HALF_WIDTH),
    "penalty_spot_left": (-HALF_LENGTH + 11.0, 0.0),
    "penalty_spot_right": (HALF_LENGTH - 11.0, 0.0),
    "box_corner_left_top": (-HALF_LENGTH + 16.5, 20.16),
    "box_corner_left_bottom": (-HALF_LENGTH + 16.5, -20.16),
    "box_corner_right_top": (HALF_LENGTH - 16.5, 20.16),
    "box_corner_right_bottom": (HALF_LENGTH - 16.5, -20.16),
    "six_yard_left_top": (-HALF_LENGTH + 5.5, 9.16),
    "six_yard_left_bottom": (-HALF_LENGTH + 5.5, -9.16),
    "six_yard_right_top": (HALF_LENGTH - 5.5, 9.16),
    "six_yard_right_bottom": (HALF_LENGTH - 5.5, -9.16),
    "centre_circle_top": (0.0, 9.15),
    "centre_circle_bottom": (0.0, -9.15),
}


def on_pitch(x: float, y: float, margin_m: float = 0.0) -> bool:
    return (abs(x) <= HALF_LENGTH + margin_m
            and abs(y) <= HALF_WIDTH + margin_m)


def _solve_linear(a, b):
    """Gaussian elimination with partial pivoting. a: n x n, b: n."""
    n = len(b)
    m = [row[:] + [b[i]] for i, row in enumerate(a)]
    for col in range(n):
        piv = max(range(col, n), key=lambda r: abs(m[r][col]))
        if abs(m[piv][col]) < 1e-12:
            raise ValueError("singular system (degenerate calibration points?)")
        m[col], m[piv] = m[piv], m[col]
        for r in range(col + 1, n):
            f = m[r][col] / m[col][col]
            for c in range(col, n + 1):
                m[r][c] -= f * m[col][c]
    out = [0.0] * n
    for i in range(n - 1, -1, -1):
        s = m[i][n] - sum(m[i][j] * out[j] for j in range(i + 1, n))
        out[i] = s / m[i][i]
    return out


def _normaliser(points):
    """Similarity transform centring points with mean distance sqrt(2)."""
    n = len(points)
    cx = sum(p[0] for p in points) / n
    cy = sum(p[1] for p in points) / n
    mean_d = sum(math.hypot(p[0] - cx, p[1] - cy) for p in points) / n
    if mean_d < 1e-12:
        raise ValueError("calibration points are coincident")
    s = math.sqrt(2.0) / mean_d
    return [[s, 0.0, -s * cx], [0.0, s, -s * cy], [0.0, 0.0, 1.0]]


def _mat_mul(a, b):
    return [[sum(a[i][k] * b[k][j] for k in range(3)) for j in range(3)]
            for i in range(3)]


def _mat_inv3(m):
    (a, b, c), (d, e, f), (g, h, i) = m
    det = a * (e * i - f * h) - b * (d * i - f * g) + c * (d * h - e * g)
    if abs(det) < 1e-15:
        raise ValueError("homography is not invertible")
    return [
        [(e * i - f * h) / det, (c * h - b * i) / det, (b * f - c * e) / det],
        [(f * g - d * i) / det, (a * i - c * g) / det, (c * d - a * f) / det],
        [(d * h - e * g) / det, (b * g - a * h) / det, (a * e - b * d) / det],
    ]


@dataclass
class Homography:
    """3x3 image->pitch homography plus calibration quality."""

    matrix: list  # 3x3, row-major
    rms_error_m: float
    max_error_m: float
    n_points: int

    def apply(self, u: float, v: float):
        m = self.matrix
        w = m[2][0] * u + m[2][1] * v + m[2][2]
        if abs(w) < 1e-12:
            return None  # point on the horizon line: no pitch position
        return ((m[0][0] * u + m[0][1] * v + m[0][2]) / w,
                (m[1][0] * u + m[1][1] * v + m[1][2]) / w)

    def inverse(self) -> "Homography":
        return Homography(_mat_inv3(self.matrix), self.rms_error_m,
                          self.max_error_m, self.n_points)


def solve_homography(image_points, pitch_points) -> Homography:
    """Normalised DLT from >=4 correspondences (least squares if more).

    Raises ValueError on too few / degenerate points. Reprojection error
    is reported in pitch metres so callers can gate on it.
    """
    if len(image_points) != len(pitch_points):
        raise ValueError("image/pitch point counts differ")
    if len(image_points) < 4:
        raise ValueError(
            f"pitch calibration needs at least 4 points, got {len(image_points)}")
    t_img = _normaliser(image_points)
    t_pitch = _normaliser(pitch_points)

    def xform(t, p):
        w = t[2][0] * p[0] + t[2][1] * p[1] + t[2][2]
        return ((t[0][0] * p[0] + t[0][1] * p[1] + t[0][2]) / w,
                (t[1][0] * p[0] + t[1][1] * p[1] + t[1][2]) / w)

    # Unknowns h0..h7 with h8 = 1 (valid unless the true h8 is ~0, which
    # cannot happen for a broadcast view of a ground plane).
    ata = [[0.0] * 8 for _ in range(8)]
    atb = [0.0] * 8
    for ip, pp in zip(image_points, pitch_points):
        u, v = xform(t_img, ip)
        x, y = xform(t_pitch, pp)
        rows = [([u, v, 1.0, 0.0, 0.0, 0.0, -x * u, -x * v], x),
                ([0.0, 0.0, 0.0, u, v, 1.0, -y * u, -y * v], y)]
        for row, rhs in rows:
            for i in range(8):
                atb[i] += row[i] * rhs
                for j in range(8):
                    ata[i][j] += row[i] * row[j]
    h = _solve_linear(ata, atb)
    h_norm = [[h[0], h[1], h[2]], [h[3], h[4], h[5]], [h[6], h[7], 1.0]]
    matrix = _mat_mul(_mat_inv3(t_pitch), _mat_mul(h_norm, t_img))
    scale = matrix[2][2]
    if abs(scale) > 1e-15:
        matrix = [[v / scale for v in row] for row in matrix]

    errors = []
    probe = Homography(matrix, 0.0, 0.0, len(image_points))
    for ip, pp in zip(image_points, pitch_points):
        got = probe.apply(*ip)
        if got is None:
            raise ValueError("calibration point maps to the horizon")
        errors.append(math.hypot(got[0] - pp[0], got[1] - pp[1]))
    rms = math.sqrt(sum(e * e for e in errors) / len(errors))
    return Homography(matrix, rms, max(errors), len(image_points))


def load_calibration(data: dict) -> Homography:
    """Calibration JSON: {"points": [{"image": [u, v],
    "pitch": [x, y] | "landmark": "centre_spot"}, ...]}."""
    points = data.get("points")
    if not isinstance(points, list):
        raise ValueError("calibration JSON needs a 'points' list")
    image_pts, pitch_pts = [], []
    for i, p in enumerate(points):
        img = p.get("image")
        if not (isinstance(img, list) and len(img) == 2):
            raise ValueError(f"calibration points[{i}].image must be [u, v]")
        if "pitch" in p:
            pitch = p["pitch"]
            if not (isinstance(pitch, list) and len(pitch) == 2):
                raise ValueError(f"calibration points[{i}].pitch must be [x, y]")
            pitch_pts.append((float(pitch[0]), float(pitch[1])))
        elif p.get("landmark") in LANDMARKS:
            pitch_pts.append(LANDMARKS[p["landmark"]])
        else:
            raise ValueError(
                f"calibration points[{i}] needs 'pitch' [x,y] or a known "
                f"'landmark' (one of {sorted(LANDMARKS)})")
        image_pts.append((float(img[0]), float(img[1])))
    return solve_homography(image_pts, pitch_pts)
