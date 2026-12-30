"""Pitch homography: maps image pixels to pitch metres (0..105 x 0..68, y bottom-to-top).

Pure Python, standard library only (the repo rule is no new dependency without owner approval).
"""


def solve_linear(a, b):
    """Solve a * x = b by Gaussian elimination with partial pivoting."""
    n = len(a)
    m = [list(row) + [b[i]] for i, row in enumerate(a)]
    for col in range(n):
        pivot = max(range(col, n), key=lambda r: abs(m[r][col]))
        if abs(m[pivot][col]) < 1e-12:
            raise ValueError("singular system: points are degenerate (collinear or repeated)")
        m[col], m[pivot] = m[pivot], m[col]
        for r in range(n):
            if r != col and m[r][col] != 0.0:
                f = m[r][col] / m[col][col]
                for c in range(col, n + 1):
                    m[r][c] -= f * m[col][c]
    return [m[i][n] / m[i][i] for i in range(n)]


def estimate_homography(src, dst):
    """Return the 3x3 homography H (as nested lists) that maps src points to dst points.

    src and dst are lists of (x, y) pairs, at least four, with no three collinear.
    Solved by least squares on the DLT equations (normal equations, h33 fixed to 1).
    """
    if len(src) < 4 or len(src) != len(dst):
        raise ValueError("need at least four matching point pairs")
    rows, rhs = [], []
    for (x, y), (u, v) in zip(src, dst):
        rows.append([x, y, 1.0, 0.0, 0.0, 0.0, -u * x, -u * y])
        rhs.append(u)
        rows.append([0.0, 0.0, 0.0, x, y, 1.0, -v * x, -v * y])
        rhs.append(v)
    n = 8
    ata = [[sum(r[i] * r[j] for r in rows) for j in range(n)] for i in range(n)]
    atb = [sum(r[i] * b for r, b in zip(rows, rhs)) for i in range(n)]
    h = solve_linear(ata, atb)
    return [[h[0], h[1], h[2]], [h[3], h[4], h[5]], [h[6], h[7], 1.0]]


def apply_homography(h, x, y):
    """Map one point through H."""
    w = h[2][0] * x + h[2][1] * y + h[2][2]
    return ((h[0][0] * x + h[0][1] * y + h[0][2]) / w,
            (h[1][0] * x + h[1][1] * y + h[1][2]) / w)
