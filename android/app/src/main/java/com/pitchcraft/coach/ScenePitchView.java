package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;

/**
 * Flat tactical board for lessons (owner 2026-12-22: "why tactical
 * board earth shape wtf"). The Planets dome/disc/sphere pitch, its
 * neighbour peeks, limb shading and photo ghost are gone. What
 * remains is one flat, full-width board in Tifo-style board
 * language (original geometry, TifoStyle arrowheads): regulation
 * markings, flat mowing stripes and channel zones, flat numbered
 * player discs (#7/#8 gold-ringed and legible), ball, and lane
 * arrows. The camera fraction is only a gentle push-in from the
 * rest board to the settled board (AnalyseCameraModel.boardRect);
 * players/ball/lanes keep their authored positions through the
 * handoff. Lanes are tappable commit targets (>=48dp), identical
 * pre-reveal, and the reveal stays gated on the learner's commit.
 * An existing photo, when supplied, frames the board from outside
 * only -- it never bleeds through or ghosts inside the pitch.
 */
final class ScenePitchView extends View {
    interface LaneListener { void onLaneChosen(String laneId); }

    static final String LANE_INSIDE = "inside";
    static final String LANE_WIDE = "wide";
    static final String LANE_BACK = "back";

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private BoardState board;
    private float cameraFraction = 0f; // 0 rest board, 1 settled board
    private float scrubFraction = 0f;  // pull-wide progress (host state)
    private boolean lanesVisible = false;
    private boolean revealed = false;
    private LaneListener laneListener;
    static final int ACTION_LANE_BASE = 0x545200; // custom a11y action ids

    ScenePitchView(Context context) {
        super(context);
        setFocusable(true);
        setContentDescription(getContext().getString(R.string.cd_pitch_scene));
    }

    void setBoard(BoardState b) { board = b; invalidate(); }
    void setCameraFraction(float f) { cameraFraction = MotionTokens.clamp01(f); invalidate(); }
    void setScrubFraction(float f) { scrubFraction = MotionTokens.clamp01(f); invalidate(); }
    void setLanesVisible(boolean v) { lanesVisible = v; invalidate(); }
    void setRevealed(boolean r) { revealed = r; invalidate(); }
    void setLaneListener(LaneListener l) { laneListener = l; }
    float cameraFraction() { return cameraFraction; }
    float scrubFraction() { return scrubFraction; }

    // Pitch-normalised -> view coordinates: the one flat-board
    // projection (AnalyseCameraModel.project), rectangular at
    // every camera fraction.
    private float[] project(float x, float y) {
        return AnalyseCameraModel.project(x, y, getWidth(), getHeight(), cameraFraction);
    }

    private final RectF drawScratch_boardRect = new RectF();  // C-16: hoisted out of onDraw (solve-partials 2026-12-22)
    private static final float[] CHANNEL_LANES = {0.2f, 0.4f, 0.6f, 0.8f};
    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (getWidth() == 0 || getHeight() == 0) return;
        float[] r = AnalyseCameraModel.boardRect(
                getWidth(), getHeight(), cameraFraction);
        RectF boardRect = drawScratch_boardRect; boardRect.set(r[0], r[1], r[2], r[3]);

        // Flat pitch surface: opaque token green, sharp rectangle.
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(PremiumUi.LESSON_SURFACE_PITCH);
        canvas.drawRect(boardRect, paint);
        // Flat mowing stripes along the length (no shading curve):
        // alternate bands one flat step lighter.
        paint.setColor(shadeColor(PremiumUi.LESSON_SURFACE_PITCH, 1.18f));
        int stripes = 10;
        for (int i = 0; i < stripes; i += 2) {
            float[] a = project(i / (float) stripes, 0f);
            float[] b = project((i + 1) / (float) stripes, 0f);
            canvas.drawRect(a[0], boardRect.top, b[0], boardRect.bottom, paint);
        }
        // Channel zones (five vertical lanes of the pitch, drawn as
        // faint lengthwise separators): wide / half-space / centre.
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1.5f, getWidth() * 0.003f));
        paint.setColor(PremiumUi.WHITE_18);
        for (float y : CHANNEL_LANES) {
            float[] a = project(0f, y);
            float[] b = project(1f, y);
            canvas.drawLine(a[0], a[1], b[0], b[1], paint);
        }
        drawPitchMarkings(canvas);
        // Board edge: one clean white boundary, full strength.
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(2f, getWidth() * 0.005f));
        paint.setColor(PremiumUi.WHITE);
        canvas.drawRect(boardRect, paint);

        if (board == null) return;
        // Commit lanes from the ball carrier; answer never pre-highlighted.
        if (lanesVisible) drawLanes(canvas);
        drawPlayersAndBall(canvas);
    }

    /** Flat numbered discs + ball. No gradients, no specular, no
     *  limb foreshortening: every disc is the same flat token with
     *  a legible numeral; #7/#8 carry the gold tracked ring. */
    private void drawPlayersAndBall(Canvas canvas) {
        float r = Math.max(20f, getWidth() * 0.043f);
        paint.setTextAlign(Paint.Align.CENTER);
        int np = board.players.size();
        float[][] rawPos = new float[np][];
        float[] radii = new float[np];
        for (int i = 0; i < np; i++) {
            BoardState.Player q = board.players.get(i);
            rawPos[i] = project(q.x, q.y);
            radii[i] = r;
        }
        // Authored positions never move; only drawn centres separate
        // so close discs (#7/#2) stay individually legible.
        float[][] drawnPos = AnalyseCameraModel.separateDiscs(rawPos, radii);
        for (int pi = 0; pi < np; pi++) {
            BoardState.Player p = board.players.get(pi);
            float[] pos = drawnPos[pi];
            boolean ours = p.number == 7 || p.number == 8 || p.number == 10;
            int base = ours ? PremiumUi.SCENE_OURS : PremiumUi.SCENE_OPPONENT;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(base);
            canvas.drawCircle(pos[0], pos[1], r, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(2f, r * 0.12f));
            paint.setColor(PremiumUi.WHITE);
            canvas.drawCircle(pos[0], pos[1], r, paint);
            if (p.number == 7 || p.number == 8) {
                paint.setStrokeWidth(Math.max(2.5f, r * 0.14f));
                paint.setColor(PremiumUi.TIFO_GOLD);
                canvas.drawCircle(pos[0], pos[1], r * 1.22f, paint);
            }
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(PremiumUi.WHITE);
            paint.setTypeface(Typeface.create(
                    "sans-serif-medium", Typeface.BOLD));
            paint.setTextSize(r * 1.05f);
            canvas.drawText(String.valueOf(p.number),
                    pos[0], pos[1] + r * 0.38f, paint);
            paint.setTypeface(null);
        }
        // Ball at the carrier's drawn foot (separation may have
        // nudged #7; the ball follows the figure, not the numeral).
        float[] ball = ballDrawPos(r);
        float[] authoredBall = project(board.ballX, board.ballY);
        for (int pi = 0; pi < np; pi++) {
            if (Math.hypot(rawPos[pi][0] - authoredBall[0],
                    rawPos[pi][1] - authoredBall[1]) < r * 0.5f) {
                float[] off = AnalyseCameraModel.carrierBallOffsetPx(
                        board.ballX, r);
                ball = new float[]{drawnPos[pi][0] + off[0],
                        drawnPos[pi][1] + off[1]};
                break;
            }
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(PremiumUi.WHITE);
        canvas.drawCircle(ball[0], ball[1], r * 0.45f, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(2f, r * 0.10f));
        paint.setColor(PremiumUi.SCENE_BALL_INK);
        canvas.drawCircle(ball[0], ball[1], r * 0.45f, paint);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawCircle(ball[0], ball[1], r * 0.14f, paint);
    }

    private void drawSegment(Canvas canvas, float x0, float y0,
                             float x1, float y1) {
        float[] a = project(x0, y0);
        float[] b = project(x1, y1);
        canvas.drawLine(a[0], a[1], b[0], b[1], paint);
    }

    private void drawRectPitch(Canvas canvas, float[] rect) {
        drawSegment(canvas, rect[0], rect[1], rect[2], rect[1]);
        drawSegment(canvas, rect[2], rect[1], rect[2], rect[3]);
        drawSegment(canvas, rect[2], rect[3], rect[0], rect[3]);
        drawSegment(canvas, rect[0], rect[3], rect[0], rect[1]);
    }

    /**
     * Regulation pitch markings on the flat board: halfway line,
     * centre circle + spot, both penalty and six-yard boxes,
     * penalty spots and arcs, corner arcs, both goals. Geometry
     * from AnalyseCameraModel (105x68 proportions).
     */
    private void drawPitchMarkings(Canvas canvas) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(2f, getWidth() * 0.004f));
        paint.setColor(PremiumUi.WHITE_70);
        drawSegment(canvas, 0.5f, 0f, 0.5f, 1f); // halfway
        Path circle = new Path();
        for (int i = 0; i <= 64; i++) {
            float[] pt = AnalyseCameraModel.centreCirclePoint(
                    (float) (i / 64f * 2f * Math.PI));
            float[] px = project(pt[0], pt[1]);
            if (i == 0) circle.moveTo(px[0], px[1]);
            else circle.lineTo(px[0], px[1]);
        }
        circle.close();
        canvas.drawPath(circle, paint);
        for (boolean attacking : new boolean[]{false, true}) {
            drawRectPitch(canvas, AnalyseCameraModel.penaltyBox(attacking));
            drawRectPitch(canvas, AnalyseCameraModel.sixYardBox(attacking));
            Path arc = new Path();
            boolean pen = false;
            for (int i = 0; i <= 48; i++) {
                float theta = (float) (-Math.PI / 2f + i / 48f * Math.PI);
                float[] pt = AnalyseCameraModel.penaltyArcPoint(attacking, theta);
                if (pt == null) { pen = false; continue; }
                float[] px = project(pt[0], pt[1]);
                if (!pen) { arc.moveTo(px[0], px[1]); pen = true; }
                else arc.lineTo(px[0], px[1]);
            }
            canvas.drawPath(arc, paint);
        }
        // Corner arcs (1m radius, pitch-space quarter ellipses).
        for (float cx : new float[]{0f, 1f}) for (float cy : new float[]{0f, 1f}) {
            Path corner = new Path();
            for (int i = 0; i <= 12; i++) {
                float theta = (float) (i / 12f * Math.PI / 2f);
                float x = cx + (cx == 0f ? 1f : -1f)
                        * (1f / 105f) * (float) Math.cos(theta);
                float y = cy + (cy == 0f ? 1f : -1f)
                        * (1f / 68f) * (float) Math.sin(theta);
                float[] px = project(x, y);
                if (i == 0) corner.moveTo(px[0], px[1]);
                else corner.lineTo(px[0], px[1]);
            }
            canvas.drawPath(corner, paint);
        }
        // Spots: centre + both penalty spots.
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(PremiumUi.WHITE_80);
        float spotR = Math.max(2.5f, getWidth() * 0.006f);
        float[][] spots = {{0.5f, 0.5f},
                AnalyseCameraModel.penaltySpot(false),
                AnalyseCameraModel.penaltySpot(true)};
        for (float[] sp : spots) {
            float[] px = project(sp[0], sp[1]);
            canvas.drawCircle(px[0], px[1], spotR, paint);
        }
        // Both goals: flat white goal frames on each goal line.
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(PremiumUi.WHITE);
        paint.setStrokeWidth(Math.max(3f, getWidth() * 0.008f));
        drawSegment(canvas, 0f, 0.42f, 0f, 0.58f);
        drawSegment(canvas, 1f, 0.42f, 1f, 0.58f);
    }

    /** Token colour scaled toward white (factor >1) or black
     *  (<1), alpha preserved. Pure; flat stripe tone derives from
     *  the pitch token instead of a loose colour literal. */
    static int shadeColor(int color, float factor) {
        // Pure bit arithmetic, no android.graphics.Color calls: this
        // is unit-tested on the plain JVM where Color is not mocked.
        float f = Math.max(0f, factor);
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        return (color & PremiumUi.ALPHA_100)
                | (Math.min(255, Math.round(r * f
                        + (f > 1f ? (255 - r) * (f - 1f) * 0.6f : 0f))) << 16)
                | (Math.min(255, Math.round(g * f
                        + (f > 1f ? (255 - g) * (f - 1f) * 0.6f : 0f))) << 8)
                | Math.min(255, Math.round(b * f
                        + (f > 1f ? (255 - b) * (f - 1f) * 0.6f : 0f)));
    }

    private float[][] laneTargets() {
        // Inside lane to #8's run, wide lane down the touchline, back to support.
        return new float[][]{{0.88f, 0.55f}, {0.92f, 0.88f}, {0.55f, 0.45f}};
    }

    /** Drawn ball position: the authored ball point, stepped to
     *  the carrier's near foot when it coincides with a player
     *  centre (insideRun ball == #7 centre covered the numeral).
     *  Lanes start from the drawn ball, not the hidden centre. */
    private float[] ballDrawPos(float playerRadiusPx) {
        float[] ball = project(board.ballX, board.ballY);
        for (BoardState.Player p : board.players) {
            float[] pos = project(p.x, p.y);
            if (Math.hypot(pos[0] - ball[0], pos[1] - ball[1])
                    < playerRadiusPx * 0.5f) {
                float[] off = AnalyseCameraModel.carrierBallOffsetPx(
                        board.ballX, playerRadiusPx);
                return new float[]{ball[0] + off[0], ball[1] + off[1]};
            }
        }
        return ball;
    }

    /** Lane arrows in Tifo board language: straight run/pass line
     *  with TifoStyle arrowhead barbs and a flat endpoint ring.
     *  Identical pre-reveal; only the committed lane recolours. */
    private void drawLanes(Canvas canvas) {
        if (board == null) return;
        float[] from = ballDrawPos(Math.max(20f, getWidth() * 0.043f));
        String[] ids = {LANE_INSIDE, LANE_WIDE, LANE_BACK};
        float barb = Math.max(12f, getWidth() * 0.032f);
        for (int i = 0; i < ids.length; i++) {
            boolean chosen = ids[i].equals(board.choiceLaneId);
            // Before reveal every lane looks identical: no answer leakage.
            int colour = chosen ? PremiumUi.SCENE_LANE_CHOSEN : PremiumUi.WHITE_90;
            float[] to = project(laneTargets()[i][0], laneTargets()[i][1]);
            drawArrow(canvas, from, to, colour, barb);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(2.5f, getWidth() * 0.006f));
            paint.setColor(colour);
            canvas.drawCircle(to[0], to[1],
                    Math.max(10f, getWidth() * 0.022f), paint);
        }
        if (revealed && board.choiceLaneId != null) {
            // Reveal: ball path through the committed lane only.
            int idx = LANE_INSIDE.equals(board.choiceLaneId) ? 0
                    : LANE_WIDE.equals(board.choiceLaneId) ? 1 : 2;
            float[] to = project(laneTargets()[idx][0], laneTargets()[idx][1]);
            drawArrow(canvas, from, to, PremiumUi.SCENE_REVEAL, barb * 1.2f);
        }
    }

    private void drawArrow(Canvas canvas, float[] from, float[] to,
                           int colour, float barbPx) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(Math.max(3f, getWidth() * 0.007f));
        paint.setColor(colour);
        canvas.drawLine(from[0], from[1], to[0], to[1], paint);
        double[] barbs = TifoStyle.arrowBarbs(from[0], from[1], to[0], to[1]);
        // TifoStyle barbs are dp-sized; scale the direction to the
        // board-sized barb so the head reads at board scale.
        double dx = barbs[0] - to[0], dy = barbs[1] - to[1];
        double len = Math.hypot(dx, dy);
        if (len > 0.01) {
            float s = (float) (barbPx / len);
            canvas.drawLine(to[0], to[1],
                    to[0] + (float) dx * s, to[1] + (float) dy * s, paint);
            canvas.drawLine(to[0], to[1],
                    to[0] + (float) (barbs[2] - to[0]) * s,
                    to[1] + (float) (barbs[3] - to[1]) * s, paint);
        }
        paint.setStrokeCap(Paint.Cap.BUTT);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_UP && lanesVisible && board != null) {
            String lane = laneAt(e.getX(), e.getY());
            if (lane != null) {
                performClick();
                if (laneListener != null) laneListener.onLaneChosen(lane);
                return true;
            }
        }
        return super.onTouchEvent(e);
    }

    @Override public boolean performClick() { return super.performClick(); }

    /** Lane hit-test with >=48dp targets around each lane end. */
    String laneAt(float x, float y) {
        if (board == null) return null;
        float minTargetPx = 48f * getResources().getDisplayMetrics().density;
        String[] ids = {LANE_INSIDE, LANE_WIDE, LANE_BACK};
        float[][] targets = laneTargets();
        String best = null;
        float bestDist = Float.MAX_VALUE;
        for (int i = 0; i < ids.length; i++) {
            float[] to = project(targets[i][0], targets[i][1]);
            float d = (float) Math.hypot(x - to[0], y - to[1]);
            if (d < minTargetPx && d < bestDist) { bestDist = d; best = ids[i]; }
        }
        return best;
    }

    // TalkBack lanes: identical wording pre-reveal, no answer leakage.
    private static final String[] LANE_LABELS = {
            "Choose inside lane", "Choose wide lane", "Choose pass back"};
    private static final String[] LANE_IDS = {LANE_INSIDE, LANE_WIDE, LANE_BACK};

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setContentDescription(board == null ? "Pitch scene"
                : "Pitch scene. Number 7 wide, number 8 inside, ball at feet."
                + (lanesVisible && !revealed ? " Choose a lane before the reveal." : ""));
        if (lanesVisible && !revealed) {
            for (int i = 0; i < LANE_IDS.length; i++) {
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(
                        ACTION_LANE_BASE + i, LANE_LABELS[i]));
            }
        }
    }

    @Override public boolean performAccessibilityAction(int action, Bundle args) {
        int i = action - ACTION_LANE_BASE;
        if (lanesVisible && !revealed && i >= 0 && i < LANE_IDS.length) {
            performClick();
            if (laneListener != null) laneListener.onLaneChosen(LANE_IDS[i]);
            return true;
        }
        return super.performAccessibilityAction(action, args);
    }
}
