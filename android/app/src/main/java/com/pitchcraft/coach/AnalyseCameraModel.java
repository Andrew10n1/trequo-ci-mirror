package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Analyse camera + evidence model. Pure geometry/scheduling so capture
 * iteration tunes numbers here, not in each screen.
 *
 * <p>FLAT BOARD (owner 2026-12-22: "why tactical board earth shape
 * wtf"): the Planets dome/disc/sphere pitch is gone. At every camera
 * fraction the pitch is one flat, full-width rectangle with regulation
 * markings (Tifo-style board language); the camera fraction only
 * push-ins gently from the rest board to the settled board, so the
 * same players/ball/lanes ride one rectangular projection through the
 * handoff and never arc, shrink at a limb, or sit on a planet. No
 * neighbour peeks, no sphere shading, no photo ghost inside the board.
 *
 * <p>Honesty is enforced in the type: an UNAVAILABLE evidence row cannot
 * carry a numeric value, and a MEASURED/DETECTED row must carry one plus
 * its source note. No invented data, no placeholder zero.
 */
final class AnalyseCameraModel {

    private AnalyseCameraModel() {}

    // -- Flat-board projection (pitch-normalised x: 0 own goal -> 1
    //    attacking, y: 0 top touchline -> 1 bottom, BoardState). --

    /** Rest board: 93%W, 7%..93%H. Settled board: 97%W, 4%..96%H.
     *  Full-width at both ends; the push-in is the whole camera move. */
    static final float BOARD_REST_MARGIN_X = 0.035f;
    static final float BOARD_REST_TOP = 0.07f;
    static final float BOARD_REST_BOTTOM = 0.93f;
    static final float BOARD_SETTLED_MARGIN_X = 0.015f;
    static final float BOARD_SETTLED_TOP = 0.04f;
    static final float BOARD_SETTLED_BOTTOM = 0.96f;

    /** Board rectangle {left, top, right, bottom} in view px at a
     *  camera fraction. Rectangular at every fraction: top edge is
     *  straight, corners are corners, width >= 93%W. Pure. */
    static float[] boardRect(float widthPx, float heightPx,
                             float cameraFraction) {
        float t = MotionTokens.easeInOutCubic(
                MotionTokens.clamp01(cameraFraction));
        float margin = widthPx * (BOARD_REST_MARGIN_X
                + (BOARD_SETTLED_MARGIN_X - BOARD_REST_MARGIN_X) * t);
        float top = heightPx * (BOARD_REST_TOP
                + (BOARD_SETTLED_TOP - BOARD_REST_TOP) * t);
        float bottom = heightPx * (BOARD_REST_BOTTOM
                + (BOARD_SETTLED_BOTTOM - BOARD_REST_BOTTOM) * t);
        return new float[]{margin, top, widthPx - margin, bottom};
    }

    /**
     * Projected point in view pixels: a plain rectangular mapping
     * into boardRect. Landmarks (#7/#8/ball/goal/lane ends) keep
     * their authored pitch positions at every fraction; only the
     * board's gentle push-in moves them, monotonically.
     */
    static float[] project(float x, float y, float widthPx,
                           float heightPx, float cameraFraction) {
        float[] r = boardRect(widthPx, heightPx, cameraFraction);
        return new float[]{r[0] + x * (r[2] - r[0]),
                r[1] + y * (r[3] - r[1])};
    }

    /** Landmark continuity check for capture: max drift of a pinned point per fraction step. */
    static float landmarkDriftPx(float x, float y, float w, float h, float fromF, float toF) {
        float[] a = project(x, y, w, h, fromF);
        float[] b = project(x, y, w, h, toF);
        return (float) Math.hypot(b[0] - a[0], b[1] - a[1]);
    }

    /** Parallax offset for a layer at a given camera/scroll travel, px. */
    static float parallaxOffsetPx(float travelPx, float layerRatio) {
        return travelPx * layerRatio;
    }

    static float foregroundOffsetPx(float travelPx) {
        return parallaxOffsetPx(travelPx, MotionTokens.PARALLAX_FG);
    }

    static float backgroundOffsetPx(float travelPx) {
        return parallaxOffsetPx(travelPx, MotionTokens.PARALLAX_BG);
    }

    /**
     * Drawn-ball offset (px) when the ball sits at a carrier's feet:
     * BoardState.insideRun puts the ball exactly on #7's centre, so
     * the ball disc (0.45r) covered the numeral. The authored
     * position is data truth and does not move; the drawn ball steps
     * to the near-side foot, toward pitch centre horizontally, so
     * its edge clears the numeral glyph and the tracked ring. Pure;
     * the caller applies it only when ball and carrier coincide.
     */
    static float[] carrierBallOffsetPx(float ballX, float playerRadiusPx) {
        float towardCentre = ballX > 0.5f ? -1f : 1f;
        return new float[]{towardCentre * playerRadiusPx * 1.42f,
                playerRadiusPx * 0.88f};
    }

    /**
     * Drawn-disc separation (owner 2026-12-22): authored player
     * positions are data truth and never move, but on the flat board
     * #7 (0.72,0.82) and #2 (0.78,0.80) project closer than one
     * disc diameter, so the pair drew as overlapping stickers
     * with #2 eating #7's ring. This nudges DRAWN centres apart
     * (pairwise, deterministic, a few passes) until discs clear
     * each other by 8% of their radii sum; identities, order and
     * authored positions are untouched. Pure.
     */
    static float[][] separateDiscs(float[][] pos, float[] radii) {
        float[][] out = new float[pos.length][2];
        for (int i = 0; i < pos.length; i++) {
            out[i][0] = pos[i][0]; out[i][1] = pos[i][1];
        }
        for (int pass = 0; pass < 4; pass++) {
            for (int i = 0; i < out.length; i++) {
                for (int j = i + 1; j < out.length; j++) {
                    float dx = out[j][0] - out[i][0];
                    float dy = out[j][1] - out[i][1];
                    float min = (radii[i] + radii[j]) * 1.08f;
                    float d = (float) Math.hypot(dx, dy);
                    if (d >= min) continue;
                    if (d < 0.01f) { dx = 1f; dy = 0f; d = 1f; }
                    float push = (min - d) / 2f;
                    float ux = dx / d, uy = dy / d;
                    out[i][0] -= ux * push; out[i][1] -= uy * push;
                    out[j][0] += ux * push; out[j][1] += uy * push;
                }
            }
        }
        return out;
    }

    // -- Pitch markings (cycle 2): real markings in pitch-normalised
    //    coordinates (x 0 own goal -> 1 attacking, y 0 top -> 1
    //    bottom), regulation proportions on a 105x68 pitch, drawn
    //    through project() so boxes/circle/arc foreshorten with the
    //    disc and settle straight on the board. Renders-931: the
    //    surface carried only a latitude/meridian wireframe -- a
    //    globe grid, not a pitch. --
    /** Penalty box: 16.5m deep, 40.32m wide. */
    static final float BOX_DEPTH = 16.5f / 105f;
    static final float BOX_HALF_WIDTH = (40.32f / 68f) / 2f;
    /** Six-yard box: 5.5m deep, 18.32m wide. */
    static final float SIX_DEPTH = 5.5f / 105f;
    static final float SIX_HALF_WIDTH = (18.32f / 68f) / 2f;
    /** Penalty spot: 11m from goal. */
    static final float PENALTY_SPOT_DEPTH = 11f / 105f;
    /** Centre-circle / penalty-arc radius 9.15m, per axis. */
    static final float CIRCLE_RADIUS_X = 9.15f / 105f;
    static final float CIRCLE_RADIUS_Y = 9.15f / 68f;

    /** Box rect {x0,y0,x1,y1} for one end (attacking = x near 1). */
    static float[] penaltyBox(boolean attacking) {
        return attacking
                ? new float[]{1f - BOX_DEPTH, 0.5f - BOX_HALF_WIDTH,
                        1f, 0.5f + BOX_HALF_WIDTH}
                : new float[]{0f, 0.5f - BOX_HALF_WIDTH,
                        BOX_DEPTH, 0.5f + BOX_HALF_WIDTH};
    }

    static float[] sixYardBox(boolean attacking) {
        return attacking
                ? new float[]{1f - SIX_DEPTH, 0.5f - SIX_HALF_WIDTH,
                        1f, 0.5f + SIX_HALF_WIDTH}
                : new float[]{0f, 0.5f - SIX_HALF_WIDTH,
                        SIX_DEPTH, 0.5f + SIX_HALF_WIDTH};
    }

    static float[] penaltySpot(boolean attacking) {
        return new float[]{attacking ? 1f - PENALTY_SPOT_DEPTH
                : PENALTY_SPOT_DEPTH, 0.5f};
    }

    /** Point on the centre circle at angle theta (radians). */
    static float[] centreCirclePoint(float theta) {
        return new float[]{0.5f + CIRCLE_RADIUS_X * (float) Math.cos(theta),
                0.5f + CIRCLE_RADIUS_Y * (float) Math.sin(theta)};
    }

    /**
     * Point on a penalty arc at angle theta around the spot, or
     * null where the arc runs inside the box (that part is not
     * drawn in a real marking). Theta 0 points away from goal
     * (toward centre) for both ends.
     */
    static float[] penaltyArcPoint(boolean attacking, float theta) {
        float[] spot = penaltySpot(attacking);
        float dir = attacking ? -1f : 1f;
        float x = spot[0] + dir * CIRCLE_RADIUS_X * (float) Math.cos(theta);
        float y = spot[1] + CIRCLE_RADIUS_Y * (float) Math.sin(theta);
        float[] box = penaltyBox(attacking);
        if (x > box[0] && x < box[2]) return null;
        return new float[]{x, y};
    }

    // -- Evidence rows with provenance. --

    enum Provenance { MEASURED, DETECTED, UNAVAILABLE }

    static final class EvidenceRow {
        final String title;
        final String value;       // null iff UNAVAILABLE -- enforced below
        final Provenance provenance;
        final String note;        // source / why unavailable; never empty
        final String anchorId;    // figure/lane this row is anchored to, may be ""

        EvidenceRow(String title, String value, Provenance provenance, String note, String anchorId) {
            if (title == null || title.isEmpty()) throw new IllegalArgumentException("title");
            if (note == null || note.isEmpty()) throw new IllegalArgumentException("note");
            if (provenance == Provenance.UNAVAILABLE && value != null) {
                throw new IllegalArgumentException("unavailable row must not carry a value");
            }
            if (provenance != Provenance.UNAVAILABLE && (value == null || value.isEmpty())) {
                throw new IllegalArgumentException("measured/detected row needs a value");
            }
            this.title = title; this.value = value; this.provenance = provenance;
            this.note = note; this.anchorId = anchorId == null ? "" : anchorId;
        }

        static EvidenceRow unavailable(String title, String why, String anchorId) {
            return new EvidenceRow(title, null, Provenance.UNAVAILABLE, why, anchorId);
        }

        /** One plain line for TalkBack and saved copy; unavailable says so, no number. */
        String line() {
            switch (provenance) {
                case MEASURED: return title + ": " + value + " (Measured, " + note + ")";
                case DETECTED: return title + ": " + value + " (Detected, " + note + ")";
                default: return title + ": unavailable (" + note + ")";
            }
        }
    }

    /** Awwwards stagger schedule: delay per block index, ms (before animator scale). */
    static long staggerDelayMs(int index) {
        return index <= 0 ? 0L : (long) MotionTokens.DATA_STAGGER_MS * index;
    }

    // -- Anchored data figures --
    // A figure is pinned to a pitch landmark, never floated in a card:
    // its anchor point is the landmark's projection, so when the camera
    // pushes (HeroState.pushScaleAt) or travels to the board, the figure
    // travels with the subject it describes. Landmarks use the same
    // pitch-normalised convention as project()/BoardState.
    static float[] landmark(String anchorId) {
        if (anchorId == null) return null;
        switch (anchorId) {
            case "ball": return new float[]{0.72f, 0.62f};
            case "player7": return new float[]{0.86f, 0.30f};
            case "player8": return new float[]{0.82f, 0.55f};
            case "goal": return new float[]{1f, 0.50f};
            case "touchline": return new float[]{0.50f, 0f};
            case "centre": return new float[]{0.50f, 0.50f};
            default: return null;
        }
    }

    /**
     * Anchor point (view px) for an evidence row's figure at a camera
     * fraction, or null when the row carries no known landmark -- the
     * caller then renders it in flow, never at an invented position.
     */
    static float[] figureAnchorPx(EvidenceRow row, float w, float h,
                                  float cameraFraction) {
        if (row == null) return null;
        float[] lm = landmark(row.anchorId);
        if (lm == null) return null;
        return project(lm[0], lm[1], w, h, cameraFraction);
    }

    /**
     * Anchor point under the Awwwards two-push camera: the landmark
     * scales about the subject pivot with the world, so a figure pinned
     * here stays on its player/track while push 1 and push 2 travel.
     * Pure; {@code scale} is HeroState.pushScaleAt(elapsed).
     */
    static float[] pushedAnchorPx(float landmarkX, float landmarkY,
                                  float w, float h, float scale,
                                  float pivotX, float pivotY) {
        float px = w * pivotX, py = h * pivotY;
        return new float[]{px + (landmarkX * w - px) * scale,
                py + (landmarkY * h - py) * scale};
    }

    // -- Subject pivot + anchored data figures (Awwwards) --
    // One source for the subject: the ringed player in the 362x292
    // track space. Photo focus, camera pivot, tracks scale and data
    // anchoring all read these, so the subject cannot drift between
    // layers. The second tracked player anchors the moment figure.
    static final float SUBJECT_X = 210f / 362f;
    static final float SUBJECT_Y = 120f / 292f;
    static final float PLAYER2_X = 250f / 362f;
    static final float PLAYER2_Y = 140f / 292f;

    // -- Ring behind subject + display cap (Awwwards) --
    // Reference: one large hairline ring BEHIND the subject mass
    // (the mass occludes its lower arc), not a small reticle/glow
    // drawn over the player. The photo has no subject cutout, so
    // the occlusion is drawn honestly as geometry: a single-stroke
    // ring centred on the landmark whose lower arc is missing
    // where the subject body sits below the landmark. Radius is a
    // fraction of world height so the ring scales with the frame
    // and with the camera (Tracks draws it in world space).
    // CI978 rd-new-analyse: at 0.17H (r=121dp on a 713dp world)
    // the ring struck the passes figure's "292", the share
    // label's last letters and the Luzhniki date line, and the
    // player-2 marker sat on "2018". 0.125H (r=89dp, still 43%W
    // across) plus the wider south gap below keeps every drawn
    // arc point clear of figures, date and title at rest.
    static final float RING_RADIUS_FRACTION_H = 0.125f;
    /** Arc start/sweep (Android degrees, 0=east, clockwise): the
     *  100-degree gap is centred on due south (90), the subject
     *  mass below the landmark; arc ends sit at cy+0.64r, above
     *  the date/title zone (CI978: 80-degree ends at cy+0.77r
     *  landed on the date line). */
    static final float RING_ARC_START_DEG = 140f;
    static final float RING_ARC_SWEEP_DEG = 260f;
    /** Analyse-only display size. Shared hero 52sp cap ~36dp read
     *  half the reference share and the 14dp occluder cut was 39%
     *  of that cap; 76sp cap ~53dp moves toward the measured
     *  9.4-11.1%H reference band as far as portrait width allows
     *  (a literal %H transfer overflows, see HeroState) and makes
     *  the 16dp cut the settled-occluder lower-third (30%). */
    static final float DISPLAY_SP = 76f;
    static final float DISPLAY_CAP_FRACTION = 0.70f;
    /** Plateau height above the display baseline: the lower-third
     *  cap cut, measured from the baseline the cap actually sits
     *  on, not from the title view's bottom edge. */
    static final int OCCLUDER_DEPTH_DP = 16;
    /** Descent allowance under that baseline inside the title box
     *  (76sp headline, includeFontPadding off): the old occluder
     *  height was title-margin + depth alone, so its plateau
     *  landed at/below the baseline (renders-931 analysehome),
     *  slicing the descender stems of "Analyse" and leaving the
     *  terminal ball orphaned as a dot under the l/y. The plateau
     *  must clear the whole descent so the fill below it swallows
     *  the descenders whole. */
    static final int TITLE_DESCENT_DP = 18;

    /** Occluder view height (dp) for a title whose box bottom sits
     *  {@code titleBottomMarginDp} above the hero foot: plateau at
     *  baseline + OCCLUDER_DEPTH_DP. Pure. */
    static int occluderHeightDp(int titleBottomMarginDp) {
        return Math.max(0, titleBottomMarginDp)
                + OCCLUDER_DEPTH_DP + TITLE_DESCENT_DP;
    }

    /** Tracked-player marker radii (dp). The old 4dp dots read as
     *  specks inside the 238dp ring (renders-931); markers are
     *  figures anchored on the landmarks, sized to read at hero
     *  scale without becoming a reticle over the subject. */
    static final int SUBJECT_MARKER_RADIUS_DP = 6;
    static final int PLAYER2_MARKER_RADIUS_DP = 5;

    /** Subject leader direction (unit, NW): the trail approaches
     *  the ring radially from the figure side. */
    static final float LEADER_DIR_X = -0.88f;
    static final float LEADER_DIR_Y = -0.47f;
    /** Leader start distance as a ring-radius multiple: a short
     *  trail wholly outside the circumference (the old cubic
     *  started 1.53r out and its control points bowed across the
     *  ring). Segment start->ringLeaderEndPx is radial, so every
     *  point is at distance >= r from the centre. */
    static final float LEADER_START_RADIUS_FRACTION = 1.22f;

    /** Start point (px) of the subject leader trail. Pure. */
    static float[] subjectLeaderStartPx(float cx, float cy, float radiusPx) {
        float len = (float) Math.hypot(LEADER_DIR_X, LEADER_DIR_Y);
        float d = Math.max(0f, radiusPx) * LEADER_START_RADIUS_FRACTION;
        return new float[]{cx + LEADER_DIR_X / len * d,
                cy + LEADER_DIR_Y / len * d};
    }

    /** Second-player trail offset (dp) from its landmark: up-right,
     *  away from the moment figure centred below the marker. The
     *  old trail was drawn in the anisotropic 362x292 track space
     *  stretched over the tall hero, so it ran 90dp+ down-left and
     *  struck through "MOMENT 3 OF 7" (renders-931). In isotropic
     *  dp the trail stays above the marker and clear of the label
     *  at every camera scale. */
    static final int PLAYER2_TRAIL_DX_DP = 38;
    static final int PLAYER2_TRAIL_DY_DP = -32;

    /** Start point (px) of the second-player trail. Pure. */
    static float[] player2TrailStartPx(float px, float py, float dpPx) {
        return new float[]{px + PLAYER2_TRAIL_DX_DP * dpPx,
                py + PLAYER2_TRAIL_DY_DP * dpPx};
    }

    /** Trail end (px): on the marker edge facing the trail start,
     *  never crossing the marker to its centre. Pure. */
    static float[] player2TrailEndPx(float px, float py, float dpPx) {
        float[] start = player2TrailStartPx(px, py, dpPx);
        float dx = start[0] - px, dy = start[1] - py;
        float len = (float) Math.hypot(dx, dy);
        float r = (PLAYER2_MARKER_RADIUS_DP + 2) * dpPx;
        if (len <= 0f) return new float[]{px, py};
        return new float[]{px + dx / len * r, py + dy / len * r};
    }

    static float ringRadiusPx(float heightPx) {
        return Math.max(0f, heightPx) * RING_RADIUS_FRACTION_H;
    }

    static float displayCapDp() {
        return DISPLAY_SP * DISPLAY_CAP_FRACTION;
    }

    /** Point where a leader from (fromX,fromY) meets the ring:
     *  leaders terminate ON the circumference, never crossing the
     *  subject to its centre dot. Pure. */
    static float[] ringLeaderEndPx(float cx, float cy, float radiusPx,
                                   float fromX, float fromY) {
        float dx = fromX - cx, dy = fromY - cy;
        float len = (float) Math.hypot(dx, dy);
        if (len <= 0f || radiusPx <= 0f) return new float[]{cx, cy};
        return new float[]{cx + dx / len * radiusPx,
                cy + dy / len * radiusPx};
    }

    /**
     * Translation (px) that keeps a data figure anchored to its
     * landmark through the two-push camera: the landmark's pushed
     * position minus its rest position, clamped per axis so a figure
     * at the frame edge travels with the world without leaving the
     * frame or covering the pill. At scale 1 the translation is 0;
     * a figure anchored to the subject pivot itself stays pinned
     * (the subject is what the camera closes on). Pure.
     */
    static float[] anchorTranslationPx(float landmarkX, float landmarkY,
                                       float w, float h, float scale,
                                       float clampXPx, float clampYPx) {
        float[] rest = pushedAnchorPx(landmarkX, landmarkY, w, h, 1f,
                SUBJECT_X, SUBJECT_Y);
        float[] pushed = pushedAnchorPx(landmarkX, landmarkY, w, h, scale,
                SUBJECT_X, SUBJECT_Y);
        return new float[]{
                Math.max(-clampXPx, Math.min(clampXPx, pushed[0] - rest[0])),
                Math.max(-clampYPx, Math.min(clampYPx, pushed[1] - rest[1]))};
    }

    /**
     * Top-left slot (dp) for a data figure anchored to a landmark in
     * the world frame: the figure's anchor corner sits at the
     * landmark fraction of the frame plus a signed offset (above-left
     * of the ringed subject, below-right of the second player, as in
     * MockAnalyse), then clamps inside the frame with a 12dp margin
     * and above {@code maxBottomDp} so a figure can never slide into
     * the title/controls zone or under the dock. Pure; the caller
     * still translates the figure with anchorTranslationPx through
     * the two-push camera, so slot + translation = landmark travel.
     */
    static int[] figureSlotDp(float landmarkX, float landmarkY,
                              int widthDp, int heroDp,
                              int figureWidthDp, int figureHeightDp,
                              int offsetXDp, int offsetYDp, int maxBottomDp) {
        int x = Math.round(landmarkX * widthDp) + offsetXDp;
        int y = Math.round(landmarkY * heroDp) + offsetYDp;
        int maxX = Math.max(12, widthDp - 12 - figureWidthDp);
        int maxY = Math.max(12, Math.min(heroDp, maxBottomDp) - figureHeightDp);
        return new int[]{Math.max(12, Math.min(maxX, x)),
                Math.max(12, Math.min(maxY, y))};
    }

    /**
     * Clamp a figure's laid-out left edge inside its world frame with
     * {@code marginPx} to spare on both sides. figureSlotDp clamps
     * against the width estimated at build time; this clamps against
     * the frame's real laid-out width, so a window narrower than the
     * display (multi-window, resize) can never leave figure text past
     * the right edge. Pure.
     */
    static int clampFigureLeftPx(int leftPx, int figureWidthPx,
                                 int frameWidthPx, int marginPx) {
        if (frameWidthPx <= 0 || figureWidthPx <= 0) return leftPx;
        int maxLeft = Math.max(marginPx,
                frameWidthPx - marginPx - figureWidthPx);
        return Math.max(marginPx, Math.min(maxLeft, leftPx));
    }

    /**
     * Clamp a figure's camera translation so travelling with its
     * landmark never carries it out of the frame: the slot already
     * sits at the frame margin, so an unclamped push translation
     * would slide its text past the right edge (clipped by the
     * world). Pure.
     */
    static float clampFigureTranslationXPx(float txPx, int leftPx,
                                           int figureWidthPx,
                                           int frameWidthPx, int marginPx) {
        if (frameWidthPx <= 0 || figureWidthPx <= 0) return txPx;
        float minTx = marginPx - leftPx;
        float maxTx = frameWidthPx - marginPx - figureWidthPx - leftPx;
        if (maxTx < minTx) maxTx = minTx;
        return Math.max(minTx, Math.min(maxTx, txPx));
    }

    static List<Long> staggerScheduleMs(int blocks) {
        List<Long> out = new ArrayList<>();
        for (int i = 0; i < Math.max(0, blocks); i++) out.add(staggerDelayMs(i));
        return Collections.unmodifiableList(out);
    }

    /**
     * Stepped equivalent for animation-off / TalkBack: camera fractions the
     * Next/Back steps visit, same landmarks and learning, no motion.
     */
    static final float[] STEPPED_CAMERA = {0f, 0.5f, 1f};

    static float steppedCamera(int step) {
        int i = Math.max(0, Math.min(STEPPED_CAMERA.length - 1, step));
        return STEPPED_CAMERA[i];
    }
}
