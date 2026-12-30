package com.pitchcraft.coach;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.animation.LinearInterpolator;

/**
 * T1 tactical pitch (376 lessons: 191 TACTICAL_PITCH + 185
 * ANCHORED_FIGURES_DATA), rendered as a flat tactical board:
 *
 *  - Flat board (owner 2026-12-22, earth/dome removed): one
 *    full-width rectangular pitch at every beat
 *    (AnalyseCameraModel flat projection, camera =
 *    T1PitchMotion.cameraAt(beat, fraction) is only a gentle
 *    push-in), regulation markings, flat numbered discs, tracked
 *    players pinned to their authored positions. No dome, no
 *    neighbour peeks, no feathered limb.
 *  - Qatar: attention/commit dim the pitch outside the lane the tracked
 *    movers actually use, with a MASK_FEATHER_DP feathered mask edge
 *    (occlusion, not a translucent sticker, and no longer the same
 *    hardcoded corner zone for every lesson). Settled frames are static.
 *  - Awwwards: anchored figures and commit markers hard-uncover
 *    (TYPE_FEATHER_DP = 0) on the 250ms/block cadence, anchored to
 *    diagram geometry or tracked movers, never floating cards.
 *  - Netflix: reveal replay fast-attack ball, ease-in-out players,
 *    authored polyline paths by arc length, fading trails.
 *  - Parallax fg/mid/bg at the token ratios (1.6/1.0/0.5).
 *
 * Honesty: no ball entity -> no ball drawn (128/376 lessons previously
 * got a fabricated centre-spot ball); no movers -> no attention mask;
 * anchored figures carry no numeric value, so no bar is drawn for them
 * (185 lessons previously drew zero-width bars over an empty pitch).
 * Pre-reveal every commit target looks identical apart from the
 * learner's own draft: no answer leakage in drawing, labels or
 * TalkBack actions. Reduced motion renders settled cadence/camera end
 * states with the same beats and gate.
 */
class TacticalPitchSurfaceView extends LessonTierSurfaceView {

    private final boolean anchoredFigures;
    private final PitchCanvas canvas;
    private ValueAnimator cadenceAnimator;
    private long cadenceElapsedMs = Long.MAX_VALUE / 2; // settled
    // Video parallax (T2 freeze-frame / T4 compact only; T1 unchanged):
    // markings BG, trails MID, players/ball FG. Chrome stays anchored.
    // Applied inside projectPx so drawing and hit-testing stay aligned
    // with the T1 camera projection instead of a canvas translate.
    private boolean videoParallax;
    // Pitch-true mechanics (owner 2026-12-27): freeze-frame treatment
    // (decision point, dashed next-action lanes, reveal ghosts) and
    // timeline phase progression (keyframed players, phase rail).
    private boolean freezeMode;
    private boolean phaseMode;

    /** Tools/preview constructor: plain lesson pitch, no anchored figures. */
    TacticalPitchSurfaceView(Context context) {
        this(context, false);
    }

    TacticalPitchSurfaceView(Context context, boolean anchoredFigures) {
        super(context);
        this.anchoredFigures = anchoredFigures;
        canvas = new PitchCanvas(context);
        canvas.setMinimumHeight(PremiumUi.dp(getContext(), 300));
        addView(canvas, new LayoutParams(LayoutParams.MATCH_PARENT, PremiumUi.dp(getContext(), 320)));
        setContentDescription(anchoredFigures ? getContext().getString(R.string.cd_lesson_figures) : getContext().getString(R.string.cd_lesson_pitch));
    }

    /** Freeze-frame treatment on the flat pitch (T2 decision lessons). */
    void setFreezeMode(boolean enabled) {
        freezeMode = enabled;
        canvas.invalidate();
    }

    boolean freezeMode() { return freezeMode; }

    /** Phase-progression pitch (editable-timeline lessons). */
    void setPhaseMode(boolean enabled) {
        phaseMode = enabled;
        canvas.invalidate();
    }

    boolean phaseMode() { return phaseMode; }

    /** Compact pitch height for surfaces that stack controls below. */
    void setPitchHeightDp(int dp) {
        canvas.setMinimumHeight(PremiumUi.dp(getContext(), Math.min(dp, 300)));
        canvas.setLayoutParams(new LayoutParams(
                LayoutParams.MATCH_PARENT, PremiumUi.dp(getContext(), dp)));
    }

    /** Current phase index in phase mode, -1 otherwise. */
    int currentPhase() {
        if (!phaseMode || data.phaseLabels.size() < 2) return -1;
        return FreezeTimelinePitchModel.phaseIndex(
                fraction, data.phaseLabels.size());
    }

    void setVideoParallax(boolean enabled) {
        videoParallax = enabled;
        canvas.invalidate();
    }

    boolean videoParallax() { return videoParallax; }

    private float parallaxPx(LessonVisualChoreography.Layer layer) {
        if (!videoParallax) return 0f;
        return LessonVisualChoreography.parallaxOffsetDp(layer, fraction)
                * getResources().getDisplayMetrics().density;
    }

    @Override protected void rebuild() { canvas.invalidate(); }
    @Override protected void refresh() {
        canvas.setContentDescription(sceneDescription());
        canvas.invalidate();
    }

    @Override void setBeat(LessonVisual.BeatKind b) {
        super.setBeat(b);
        startCadence();
    }

    @Override protected void onDetachedFromWindow() {
        if (cadenceAnimator != null) { cadenceAnimator.cancel(); cadenceAnimator = null; }
        super.onDetachedFromWindow();
    }

    /**
     * Awwwards cadence clock for anchored figures / commit markers and
     * the Qatar mask wipe, from beat entry. Reduced motion (or animator
     * scale 0) settles instantly: same end frame, no motion.
     */
    private void startCadence() {
        if (cadenceAnimator != null) { cadenceAnimator.cancel(); cadenceAnimator = null; }
        int blocks = Math.max(data.items.size(), data.options.size());
        long span = Math.max(T1PitchMotion.cadenceSpanMs(blocks),
                MotionTokens.HERO_SWAP_MS);
        if (reducedMotion
                || MotionTokens.scaledMs(getContext(), (int) span) <= 0) {
            cadenceElapsedMs = Long.MAX_VALUE / 2;
            canvas.invalidate();
            return;
        }
        cadenceElapsedMs = 0L;
        cadenceAnimator = ValueAnimator.ofFloat(0f, (float) span);
        cadenceAnimator.setDuration(
                MotionTokens.scaledMs(getContext(), (int) span));
        cadenceAnimator.setInterpolator(new LinearInterpolator());
        cadenceAnimator.addUpdateListener(a -> {
            cadenceElapsedMs = Math.round((Float) a.getAnimatedValue());
            canvas.invalidate();
        });
        cadenceAnimator.start();
    }

    /** Neutral scene narration: identity/positions only, never the answer. */
    String sceneDescription() {
        boolean de = locale == LessonVisual.Locale.DE;
        StringBuilder sb = new StringBuilder(de ? "Spielfeld. " : "Pitch. ");
        if (!data.players.isEmpty()) {
            sb.append(de ? "Spieler " : "Players ");
            for (LessonSurfaceModel.PlayerMark p : data.players) {
                sb.append('#').append(p.number).append(' ');
            }
            sb.append(". ");
        }
        if (data.ballPresent) sb.append(de ? "Ball im Spiel. " : "Ball in play. ");
        if (anchoredFigures && !data.items.isEmpty()) {
            sb.append(data.items.size())
                    .append(de ? " verankerte Punkte. " : " anchored points. ");
        }
        if (beat == LessonVisual.BeatKind.COMMIT && !revealed) {
            sb.append(de
                    ? "Triff deine Entscheidung, bevor die Auflösung erscheint."
                    : "Make your decision before the reveal.");
        }
        if (freezeMode) {
            FreezeTimelinePitchModel.Freeze freeze =
                    FreezeTimelinePitchModel.freeze(data);
            if (freeze != null) {
                if (revealed) {
                    sb.append(de
                            ? " Die hohlen Markierungen zeigen die Positionen im Standbild."
                            : " Hollow markers show the frozen-frame positions.");
                } else {
                    sb.append(de
                            ? " Standbild: der goldene Ring markiert den Entscheidungspunkt, "
                                    + freeze.lanes.size()
                                    + " gestrichelte Linien zeigen mögliche nächste Aktionen."
                            : " Frozen frame: the gold ring marks the decision point, "
                                    + freeze.lanes.size()
                                    + " dashed lanes show possible next actions.");
                }
            }
        }
        int phase = currentPhase();
        if (phase >= 0) {
            sb.append(' ').append(LessonSurfaceModel.Chrome.PHASE.text(locale))
                    .append(' ').append(phase + 1).append('/')
                    .append(data.phaseLabels.size()).append(": ")
                    .append(data.phaseLabels.get(phase));
        }
        return sb.toString().trim();
    }

    /** Player position honouring phase keyframes in phase mode. */
    float[] playerPos(LessonSurfaceModel.PlayerMark p, float run) {
        return playerPosAt(p, fraction, run);
    }

    float[] playerPosAt(LessonSurfaceModel.PlayerMark p, float f, float run) {
        if (phaseMode && data.phaseLabels.size() >= 2) {
            return FreezeTimelinePitchModel.phasePoint(
                    p.path, data.phaseLabels.size(), f);
        }
        return new float[]{p.xAt(run), p.yAt(run)};
    }

    /** Ball position honouring phase keyframes in phase mode. */
    float[] ballPos(float[] path, float bf) {
        return ballPosAt(path, fraction, bf);
    }

    float[] ballPosAt(float[] path, float f, float bf) {
        if (phaseMode && data.phaseLabels.size() >= 2) {
            return FreezeTimelinePitchModel.phasePoint(
                    path, data.phaseLabels.size(), f);
        }
        return T1PitchMotion.pathPointAt(path, bf);
    }

    float camera() { return T1PitchMotion.cameraAt(beat, fraction); }

    /** Project pitch-normalised coords, with the layer's parallax offset. */
    float[] projectPx(float x, float y, int w, int h, float layerRatio) {
        float[] p = AnalyseCameraModel.project(x, y, w, h, camera());
        // Flat board: players/ball/markings share one rectangular
        // projection; no layer parallax detaches figures from it.
        if (videoParallax) {
            LessonVisualChoreography.Layer layer =
                    layerRatio > MotionTokens.PARALLAX_MID
                            ? LessonVisualChoreography.Layer.FOREGROUND
                            : layerRatio < MotionTokens.PARALLAX_MID
                                    ? LessonVisualChoreography.Layer.BACKGROUND
                                    : LessonVisualChoreography.Layer.MIDGROUND;
            p[0] += parallaxPx(layer);
        }
        return p;
    }

    /**
     * Hit-test at drawn positions: nearest spatial option, else nearest
     * tracked player -- but a player tap is only a choice when no
     * labelled options exist, so an unlisted id can never be committed
     * alongside real options.
     */
    String targetAt(float px, float py, int width, int height) {
        float minPx = minTargetPx();
        String best = null;
        double bestDist = Double.MAX_VALUE;
        for (LessonSurfaceModel.Option o : data.options) {
            if (!o.spatial()) continue;
            float[] p = projectPx(o.x, o.y, width, height, MotionTokens.PARALLAX_FG);
            double d = Math.hypot(px - p[0], py - p[1]);
            if (d <= minPx && d < bestDist) { bestDist = d; best = o.id; }
        }
        if (best != null || !data.options.isEmpty()) return best;
        float run = T1PitchMotion.runFraction(fraction);
        for (LessonSurfaceModel.PlayerMark p : data.players) {
            float[] pos = projectPx(p.xAt(run), p.yAt(run), width, height,
                    MotionTokens.PARALLAX_FG);
            double d = Math.hypot(px - pos[0], py - pos[1]);
            if (d <= minPx && d < bestDist) {
                bestDist = d;
                best = "player-" + p.number;
            }
        }
        return best;
    }

    private final class PitchCanvas extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        static final int ACTION_TARGET_BASE = 0x545300;

        PitchCanvas(Context context) {
            super(context);
            setFocusable(true);
            // BlurMaskFilter feather needs software rendering on device.
            setLayerType(LAYER_TYPE_SOFTWARE, null);
        }

        @Override protected void onDraw(Canvas c) {
            super.onDraw(c);
            int w = getWidth(), h = getHeight();
            if (w == 0 || h == 0) return;
            drawSurroundAndPeek(c, w, h);
            drawPitch(c, w, h);
            drawAttentionMask(c, w, h);
            if (freezeMode && !revealed) drawFreezeLanes(c, w, h);
            drawTrailsAndPlayers(c, w, h);
            if (freezeMode) drawFreezeDecision(c, w, h);
            if (phaseMode) drawPhaseRail(c, w, h);
            if (anchoredFigures || data.players.isEmpty()) {
                drawAnchoredFigures(c, w, h);
            }
            drawOptionMarkers(c, w, h);
            if (data.players.isEmpty() && data.items.isEmpty()
                    && !data.ballPresent) {
                // Honest empty scene (missing body): pending copy, no
                // fabricated players, ball or figures.
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(PremiumUi.WHITE);
                paint.setTextAlign(Paint.Align.CENTER);
                paint.setTextSize(PremiumUi.dp(getContext(), 14));
                c.drawText(LessonSurfaceModel.pendingLabel(locale),
                        w / 2f, h / 2f, paint);
            }
        }

        /** BG layer: dark surround framing the flat board. */
        private void drawSurroundAndPeek(Canvas c, int w, int h) {
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(null);
            paint.setColor(PremiumUi.LESSON_SURROUND);
            c.drawRect(0, 0, w, h, paint);
        }

        private Path pitchPath(int w, int h, float layerRatio) {
            float[] tl = projectPx(0, 0, w, h, layerRatio);
            float[] tr = projectPx(1, 0, w, h, layerRatio);
            float[] br = projectPx(1, 1, w, h, layerRatio);
            float[] bl = projectPx(0, 1, w, h, layerRatio);
            Path path = new Path();
            path.moveTo(tl[0], tl[1]);
            path.lineTo(tr[0], tr[1]);
            path.lineTo(br[0], br[1]);
            path.lineTo(bl[0], bl[1]);
            path.close();
            return path;
        }

        /** MID layer: flat pitch, markings. */
        private void drawPitch(Canvas c, int w, int h) {
            Path pitch = pitchPath(w, h, MotionTokens.PARALLAX_MID);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(PremiumUi.LESSON_SURFACE_PITCH);
            c.drawPath(pitch, paint);
            // Flat plate only: stripe bands are a board hard fail
            // (2026-12-28 exact-head matrix, all widths).
            // Channel zones: faint lengthwise separators.
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1.5f, w * 0.003f));
            paint.setColor(PremiumUi.WHITE_18);
            for (float y : new float[]{0.2f, 0.4f, 0.6f, 0.8f}) {
                line(c, w, h, 0, y, 1, y);
            }
            drawMarkings(c, w, h);
            // Clean white board boundary, full strength.
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(2f, w * 0.005f));
            paint.setColor(PremiumUi.WHITE);
            c.drawPath(pitch, paint);
        }

        private void line(Canvas c, int w, int h,
                          float x0, float y0, float x1, float y1) {
            float[] a = projectPx(x0, y0, w, h, MotionTokens.PARALLAX_MID);
            float[] b = projectPx(x1, y1, w, h, MotionTokens.PARALLAX_MID);
            c.drawLine(a[0], a[1], b[0], b[1], paint);
        }

        private void drawMarkings(Canvas c, int w, int h) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(2f, w * 0.004f));
            paint.setColor(PremiumUi.WHITE_70);
            line(c, w, h, 0.5f, 0, 0.5f, 1);                    // halfway
            Path circle = new Path();
            for (int i = 0; i <= 48; i++) {
                float[] pt = AnalyseCameraModel.centreCirclePoint(
                        (float) (i / 48f * Math.PI * 2));
                float[] p = projectPx(pt[0], pt[1], w, h,
                        MotionTokens.PARALLAX_MID);
                if (i == 0) circle.moveTo(p[0], p[1]);
                else circle.lineTo(p[0], p[1]);
            }
            circle.close();
            c.drawPath(circle, paint);
            for (boolean attacking : new boolean[]{false, true}) {
                float[] box = AnalyseCameraModel.penaltyBox(attacking);
                float[] six = AnalyseCameraModel.sixYardBox(attacking);
                for (float[] rect : new float[][]{box, six}) {
                    line(c, w, h, rect[0], rect[1], rect[2], rect[1]);
                    line(c, w, h, rect[2], rect[1], rect[2], rect[3]);
                    line(c, w, h, rect[2], rect[3], rect[0], rect[3]);
                    line(c, w, h, rect[0], rect[3], rect[0], rect[1]);
                }
                Path arc = new Path();
                boolean pen = false;
                for (int i = 0; i <= 36; i++) {
                    float theta = (float) (-Math.PI / 2f + i / 36f * Math.PI);
                    float[] pt = AnalyseCameraModel.penaltyArcPoint(
                            attacking, theta);
                    if (pt == null) { pen = false; continue; }
                    float[] px = projectPx(pt[0], pt[1], w, h,
                            MotionTokens.PARALLAX_MID);
                    if (!pen) { arc.moveTo(px[0], px[1]); pen = true; }
                    else arc.lineTo(px[0], px[1]);
                }
                c.drawPath(arc, paint);
            }
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(PremiumUi.WHITE_80);
            float spotR = Math.max(2.5f, w * 0.006f);
            float[][] spots = {{0.5f, 0.5f},
                    AnalyseCameraModel.penaltySpot(false),
                    AnalyseCameraModel.penaltySpot(true)};
            for (float[] sp : spots) {
                float[] px = projectPx(sp[0], sp[1], w, h,
                        MotionTokens.PARALLAX_MID);
                c.drawCircle(px[0], px[1], spotR, paint);
            }
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(3f, w * 0.008f));
            paint.setColor(PremiumUi.WHITE);
            line(c, w, h, 0, 0.42f, 0, 0.58f);
            line(c, w, h, 1, 0.42f, 1, 0.58f);
        }

        /**
         * Qatar attention mask: dim everything outside the movers' lane,
         * feathered edge, wiping in over the hero-swap duration on beat
         * entry. No movers -> no mask (nothing invented).
         */
        private void drawAttentionMask(Canvas c, int w, int h) {
            if (revealed) return;
            if (beat != LessonVisual.BeatKind.ATTENTION
                    && beat != LessonVisual.BeatKind.COMMIT) return;
            float[] zone = T1PitchMotion.attentionZone(data.players,
                    data.ballPresent, data.ballPath);
            if (zone == null) return;
            float wipe = MotionTokens.easeInOutCubic(LessonSurfaceModel.clamp01(
                    cadenceElapsedMs / (float) MotionTokens.HERO_SWAP_MS));
            if (wipe <= 0.01f) return;
            Path lane = new Path();
            float[] a = projectPx(zone[0], zone[1], w, h, MotionTokens.PARALLAX_MID);
            float[] b = projectPx(zone[2], zone[1], w, h, MotionTokens.PARALLAX_MID);
            float[] d = projectPx(zone[2], zone[3], w, h, MotionTokens.PARALLAX_MID);
            float[] e = projectPx(zone[0], zone[3], w, h, MotionTokens.PARALLAX_MID);
            lane.moveTo(a[0], a[1]); lane.lineTo(b[0], b[1]);
            lane.lineTo(d[0], d[1]); lane.lineTo(e[0], e[1]);
            lane.close();
            int layer = c.saveLayer(0, 0, w, h, null);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(PremiumUi.BLACK);
            paint.setAlpha(Math.round(255f * 0.45f * wipe));
            c.drawPath(pitchPath(w, h, MotionTokens.PARALLAX_MID), paint);
            paint.setAlpha(255);
            Paint hole = new Paint(Paint.ANTI_ALIAS_FLAG);
            hole.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
            hole.setColor(PremiumUi.WHITE);
            hole.setMaskFilter(new BlurMaskFilter(
                    MotionTokens.MASK_FEATHER_DP * getResources()
                            .getDisplayMetrics().density / 2f,
                    BlurMaskFilter.Blur.NORMAL));
            c.drawPath(lane, hole);
            c.restoreToCount(layer);
            // Lane edge stays legible over the feather.
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(2f, w * 0.005f));
            paint.setColor(PremiumUi.SCENE_LANE_CHOSEN);
            paint.setAlpha(Math.round(255f * 0.8f * wipe));
            c.drawPath(lane, paint);
            paint.setAlpha(255);
        }

        /** FG layer: fading authored-path trails, tracked players, ball. */
        private void drawTrailsAndPlayers(Canvas c, int w, int h) {
            float run = T1PitchMotion.runFraction(fraction);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            for (LessonSurfaceModel.PlayerMark p : data.players) {
                if (!p.moves() || run <= 0.01f) continue;
                paint.setStrokeWidth(Math.max(2f, w * 0.006f));
                int segments = 12;
                float[] prev = null;
                for (int i = 0; i <= segments; i++) {
                    float f = run * i / segments;
                    float[] at = playerPosAt(p, fraction * i / segments, f);
                    float[] pos = projectPx(at[0], at[1], w, h,
                            MotionTokens.PARALLAX_FG);
                    if (prev != null) {
                        int base = p.ours ? 0x93C5FD : 0xFCA5A5;
                        paint.setColor(base | (Math.round(
                                255f * 0.75f * i / segments) << 24));
                        c.drawLine(prev[0], prev[1], pos[0], pos[1], paint);
                    }
                    prev = pos;
                }
            }
            paint.setStrokeCap(Paint.Cap.BUTT);
            if (data.ballPresent) drawBall(c, w, h);
            paint.setTextAlign(Paint.Align.CENTER);
            for (LessonSurfaceModel.PlayerMark p : data.players) {
                float[] at = playerPos(p, run);
                float[] pos = projectPx(at[0], at[1], w, h, MotionTokens.PARALLAX_FG);
                float r = PremiumUi.dp(getContext(), 15); // flat disc, same size everywhere
                paint.setStyle(Paint.Style.FILL);
                boolean draft = ("player-" + p.number).equals(selectedChoiceId);
                paint.setColor(p.ours ? PremiumUi.SCENE_OURS
                        : PremiumUi.SCENE_OPPONENT);
                c.drawCircle(pos[0], pos[1], r, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(2f, w * 0.005f));
                paint.setColor(draft ? PremiumUi.SCENE_LANE_CHOSEN
                        : PremiumUi.WHITE);
                c.drawCircle(pos[0], pos[1], r, paint);
                if (draft) c.drawCircle(pos[0], pos[1], r + PremiumUi.dp(getContext(), 4), paint);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(PremiumUi.WHITE);
                paint.setTextSize(r * 1.05f);
                c.drawText(String.valueOf(p.number), pos[0],
                        pos[1] + r * 0.38f, paint);
            }
        }

        private void drawBall(Canvas c, int w, int h) {
            float bf = T1PitchMotion.ballFraction(fraction);
            float[] path = data.ballPath != null ? data.ballPath
                    : new float[]{data.ballX0, data.ballY0,
                            data.ballX1, data.ballY1};
            // Fading ball trail along the authored path.
            if (bf > 0.01f) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeCap(Paint.Cap.ROUND);
                paint.setStrokeWidth(Math.max(2f, w * 0.005f));
                float[] prev = null;
                for (int i = 0; i <= 12; i++) {
                    float[] pt = ballPosAt(path, fraction * i / 12f, bf * i / 12f);
                    float[] pos = projectPx(pt[0], pt[1], w, h,
                            MotionTokens.PARALLAX_FG);
                    if (prev != null) {
                        paint.setColor(0xFFFFFF
                                | (Math.round(255f * 0.8f * i / 12f) << 24));
                        c.drawLine(prev[0], prev[1], pos[0], pos[1], paint);
                    }
                    prev = pos;
                }
                paint.setStrokeCap(Paint.Cap.BUTT);
            }
            float[] pt = ballPos(path, bf);
            float[] pos = projectPx(pt[0], pt[1], w, h,
                    MotionTokens.PARALLAX_FG);
            float r = PremiumUi.dp(getContext(), 7); // flat ball
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(PremiumUi.WHITE);
            c.drawCircle(pos[0], pos[1], r, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1.5f, w * 0.003f));
            paint.setColor(PremiumUi.SCENE_BALL_INK);
            c.drawCircle(pos[0], pos[1], r, paint);
        }

        /**
         * Freeze-frame next-action options: dashed violet lanes from
         * the decision point, identical style for every option (the
         * authored consequence never shapes them, so no answer leaks).
         * Shown only before commit; the reveal replaces them with the
         * consequence replay and ghost markers.
         */
        private void drawFreezeLanes(Canvas c, int w, int h) {
            FreezeTimelinePitchModel.Freeze freeze =
                    FreezeTimelinePitchModel.freeze(data);
            if (freeze == null) return;
            float[] from = projectPx(freeze.decisionX, freeze.decisionY,
                    w, h, MotionTokens.PARALLAX_FG);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeWidth(Math.max(2.5f, w * 0.006f));
            paint.setColor(PremiumUi.ACCENT_VIOLET);
            paint.setAlpha(220);
            float dash = PremiumUi.dp(getContext(), 8);
            paint.setPathEffect(new DashPathEffect(
                    new float[]{dash, dash * 0.7f}, 0f));
            for (float[] lane : freeze.lanes) {
                float[] to = projectPx(lane[0], lane[1], w, h,
                        MotionTokens.PARALLAX_FG);
                // Stop short of the receiver disc / space point.
                double len = Math.hypot(to[0] - from[0], to[1] - from[1]);
                if (len < PremiumUi.dp(getContext(), 24)) continue;
                float inset = (float) (PremiumUi.dp(getContext(), 16) / len);
                float tipX = to[0] - (to[0] - from[0]) * inset;
                float tipY = to[1] - (to[1] - from[1]) * inset;
                Path line = new Path();
                line.moveTo(from[0], from[1]);
                line.lineTo(tipX, tipY);
                c.drawPath(line, paint);
                paint.setPathEffect(null);
                double[] barbs = TifoStyle.arrowBarbs(
                        from[0], from[1], tipX, tipY);
                double bl = Math.hypot(barbs[0] - tipX, barbs[1] - tipY);
                if (bl > 0.01) {
                    float bs = (float) (Math.max(11f, w * 0.03f) / bl);
                    c.drawLine(tipX, tipY,
                            tipX + (float) (barbs[0] - tipX) * bs,
                            tipY + (float) (barbs[1] - tipY) * bs, paint);
                    c.drawLine(tipX, tipY,
                            tipX + (float) (barbs[2] - tipX) * bs,
                            tipY + (float) (barbs[3] - tipY) * bs, paint);
                }
                paint.setPathEffect(new DashPathEffect(
                        new float[]{dash, dash * 0.7f}, 0f));
            }
            paint.setPathEffect(null);
            paint.setAlpha(255);
            paint.setStrokeCap(Paint.Cap.BUTT);
        }

        /**
         * The one gold accent: ring + halo on the decision point.
         * After commit it shrinks to a marker and hollow ghost discs
         * stay at every frozen position (the "before" against the
         * consequence replay's "after"), joined by dotted ghost trails.
         */
        private void drawFreezeDecision(Canvas c, int w, int h) {
            FreezeTimelinePitchModel.Freeze freeze =
                    FreezeTimelinePitchModel.freeze(data);
            if (freeze == null) return;
            if (revealed) {
                float r = PremiumUi.dp(getContext(), 16);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(2f, w * 0.005f));
                float dash = PremiumUi.dp(getContext(), 4);
                for (LessonSurfaceModel.PlayerMark p : data.players) {
                    float[] ghost = projectPx(p.x0, p.y0, w, h,
                            MotionTokens.PARALLAX_FG);
                    float run = T1PitchMotion.runFraction(fraction);
                    float[] now = projectPx(p.xAt(run), p.yAt(run), w, h,
                            MotionTokens.PARALLAX_FG);
                    if (Math.hypot(now[0] - ghost[0], now[1] - ghost[1])
                            > r * 0.6f) {
                        paint.setColor(PremiumUi.WHITE_40);
                        paint.setPathEffect(new DashPathEffect(
                                new float[]{dash, dash}, 0f));
                        Path trail = new Path();
                        trail.moveTo(ghost[0], ghost[1]);
                        trail.lineTo(now[0], now[1]);
                        c.drawPath(trail, paint);
                        paint.setPathEffect(null);
                        paint.setColor(p.ours
                                ? PremiumUi.SCENE_OURS
                                : PremiumUi.SCENE_OPPONENT);
                        paint.setAlpha(160);
                        c.drawCircle(ghost[0], ghost[1], r, paint);
                        paint.setAlpha(255);
                    }
                }
            }
            float[] pos = projectPx(freeze.decisionX, freeze.decisionY,
                    w, h, MotionTokens.PARALLAX_FG);
            float ringR = PremiumUi.dp(getContext(), revealed ? 12 : 24);
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(PremiumUi.TIFO_GOLD);
            paint.setAlpha(revealed ? 170 : 90);
            paint.setStrokeWidth(PremiumUi.dp(getContext(), 8));
            c.drawCircle(pos[0], pos[1], ringR + PremiumUi.dp(getContext(), 4), paint);
            paint.setAlpha(255);
            paint.setStrokeWidth(Math.max(3f, w * 0.007f));
            c.drawCircle(pos[0], pos[1], ringR, paint);
        }

        /**
         * Timeline phase rail: one tick per phase along the pitch foot,
         * filled to the scrub position, current phase in gold. The
         * phase label itself is real text below the pitch (host), so
         * TalkBack and 320dp never depend on canvas type.
         */
        private void drawPhaseRail(Canvas c, int w, int h) {
            int phases = data.phaseLabels.size();
            if (phases < 2) return;
            float left = PremiumUi.dp(getContext(), 16);
            float right = w - PremiumUi.dp(getContext(), 16);
            float y = h - PremiumUi.dp(getContext(), 16);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeWidth(Math.max(3f, w * 0.007f));
            paint.setColor(PremiumUi.WHITE_20);
            c.drawLine(left, y, right, y, paint);
            paint.setColor(PremiumUi.ACCENT_VIOLET);
            c.drawLine(left, y,
                    left + (right - left) * LessonSurfaceModel.clamp01(fraction),
                    y, paint);
            int current = currentPhase();
            paint.setStyle(Paint.Style.FILL);
            for (int i = 0; i < phases; i++) {
                float x = left + (right - left) * i / (float) (phases - 1);
                paint.setColor(i == current
                        ? PremiumUi.TIFO_GOLD : PremiumUi.WHITE_80);
                c.drawCircle(x, y,
                        PremiumUi.dp(getContext(), i == current ? 8 : 4), paint);
            }
            paint.setStrokeCap(Paint.Cap.BUTT);
        }

        /**
         * Awwwards anchored figures: teaching-point blocks pinned to
         * diagram geometry (or tracked movers), hard-occlusion cadence
         * uncover. No numeric figure exists for these lessons, so no
         * bar/value is drawn -- the block is the figure, honestly.
         */
        private void drawAnchoredFigures(Canvas c, int w, int h) {
            int shown = Math.min(4, data.items.size());
            float blockW = Math.min(w * 0.46f, PremiumUi.dp(getContext(), 200));
            float blockH = PremiumUi.dp(getContext(), 46);
            for (int i = 0; i < shown; i++) {
                LessonSurfaceModel.SubjectItem item = data.items.get(i);
                float progress = T1PitchMotion.cadenceProgress(
                        cadenceElapsedMs, i);
                if (progress <= 0.01f) continue;
                float[] anchor = anchorPx(item, i, w, h);
                float left = clamp(anchor[0] - blockW / 2f, PremiumUi.dp(getContext(), 6), w - blockW - PremiumUi.dp(getContext(), 6));
                float top = clamp(anchor[1] - blockH - PremiumUi.dp(getContext(), 10), PremiumUi.dp(getContext(), 6),
                        h - blockH - PremiumUi.dp(getContext(), 6));
                c.save();
                // Hard occlusion uncover: clip grows, no feather, no fade.
                c.clipRect(left, top, left + blockW * progress, top + blockH);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(PremiumUi.LESSON_SURROUND_85);
                c.drawRoundRect(new RectF(left, top, left + blockW,
                        top + blockH), PremiumUi.dp(getContext(), 8), PremiumUi.dp(getContext(), 8), paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(1.5f, w * 0.003f));
                paint.setColor(PremiumUi.LESSON_SURFACE_SKY);
                c.drawRoundRect(new RectF(left, top, left + blockW,
                        top + blockH), PremiumUi.dp(getContext(), 8), PremiumUi.dp(getContext(), 8), paint);
                // Index chip + label (existing teaching-point copy only).
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(PremiumUi.LESSON_SURFACE_SKY);
                c.drawCircle(left + PremiumUi.dp(getContext(), 16), top + blockH / 2f, PremiumUi.dp(getContext(), 11), paint);
                paint.setColor(PremiumUi.SCENE_BALL_INK);
                paint.setTextAlign(Paint.Align.CENTER);
                paint.setTextSize(PremiumUi.dp(getContext(), 12));
                c.drawText(String.valueOf(i + 1), left + PremiumUi.dp(getContext(), 16),
                        top + blockH / 2f + PremiumUi.dp(getContext(), 4), paint);
                paint.setColor(PremiumUi.WHITE);
                paint.setTextAlign(Paint.Align.LEFT);
                paint.setTextSize(PremiumUi.dp(getContext(), 12));
                drawWrapped(c, label(item.labelEn, item.labelDe),
                        left + PremiumUi.dp(getContext(), 34), top + PremiumUi.dp(getContext(), 18), blockW - PremiumUi.dp(getContext(), 42), PremiumUi.dp(getContext(), 15));
                if (item.value > 0f) { // only verified values get a bar
                    paint.setColor(PremiumUi.LESSON_SURFACE_SKY);
                    c.drawRect(left + PremiumUi.dp(getContext(), 34), top + blockH - PremiumUi.dp(getContext(), 8),
                            left + PremiumUi.dp(getContext(), 34) + (blockW - PremiumUi.dp(getContext(), 42)) * item.value,
                            top + blockH - PremiumUi.dp(getContext(), 4), paint);
                }
                c.restore();
                // Anchor tick from block to its landmark.
                paint.setStyle(Paint.Style.STROKE);
                paint.setColor(PremiumUi.PITCH_SKY_67);
                paint.setStrokeWidth(Math.max(1.5f, w * 0.003f));
                c.drawLine(left + blockW / 2f, top + blockH,
                        anchor[0], anchor[1], paint);
            }
        }

        private float[] anchorPx(LessonSurfaceModel.SubjectItem item, int i,
                                 int w, int h) {
            if (item.anchored()) {
                return projectPx(item.anchorX, item.anchorY, w, h,
                        MotionTokens.PARALLAX_FG);
            }
            // Anchor to tracked movers in turn; else a settled grid slot.
            java.util.List<LessonSurfaceModel.PlayerMark> movers =
                    new java.util.ArrayList<>();
            for (LessonSurfaceModel.PlayerMark p : data.players) {
                if (p.moves()) movers.add(p);
            }
            float run = T1PitchMotion.runFraction(fraction);
            if (!movers.isEmpty()) {
                LessonSurfaceModel.PlayerMark p = movers.get(i % movers.size());
                return projectPx(p.xAt(run), p.yAt(run), w, h,
                        MotionTokens.PARALLAX_FG);
            }
            if (!data.players.isEmpty()) {
                LessonSurfaceModel.PlayerMark p =
                        data.players.get(i % data.players.size());
                return projectPx(p.xAt(run), p.yAt(run), w, h,
                        MotionTokens.PARALLAX_FG);
            }
            return projectPx(0.28f + 0.44f * (i % 2), 0.3f + 0.4f * (i / 2),
                    w, h, MotionTokens.PARALLAX_FG);
        }

        /** Two-line ellipsised label inside an anchored block. */
        private void drawWrapped(Canvas c, String text, float x, float y,
                                 float maxW, float lineH) {
            if (text == null) return;
            String rest = text.trim();
            for (int line = 0; line < 2 && !rest.isEmpty(); line++) {
                if (paint.measureText(rest) <= maxW) {
                    c.drawText(rest, x, y + line * lineH, paint);
                    return;
                }
                int cut = paint.breakText(rest, true, maxW, null);
                if (line == 1) {
                    String clipped = rest.substring(0, Math.max(0, cut - 1));
                    c.drawText(clipped + "…", x, y + line * lineH, paint);
                    return;
                }
                int space = rest.lastIndexOf(' ', cut);
                if (space <= 0) space = cut;
                c.drawText(rest.substring(0, space), x, y + line * lineH, paint);
                rest = rest.substring(space).trim();
            }
        }

        private float clamp(float v, float lo, float hi) {
            return Math.max(lo, Math.min(Math.max(lo, hi), v));
        }

        /**
         * Commit markers: identical pre-reveal, cadence-uncovered, lane
         * lines from the ball (ScenePitch grammar). Only the learner's
         * draft and, post-commit, the alternate marker differ.
         */
        private void drawOptionMarkers(Canvas c, int w, int h) {
            if (beat != LessonVisual.BeatKind.COMMIT && !revealed) return;
            float r = Math.max(PremiumUi.dp(getContext(), 14), w * 0.035f);
            paint.setTextAlign(Paint.Align.CENTER);
            int idx = 0;
            for (LessonSurfaceModel.Option o : data.options) {
                if (!o.spatial()) { idx++; continue; }
                float progress = revealed ? 1f
                        : T1PitchMotion.cadenceProgress(cadenceElapsedMs, idx);
                if (progress > 0.01f) {
                    float[] pos = projectPx(o.x, o.y, w, h,
                            MotionTokens.PARALLAX_FG);
                    boolean draft = o.id.equals(selectedChoiceId);
                    boolean alternate = revealed
                            && o.id.equals(alternateChoiceId);
                    if (data.ballPresent && !revealed) {
                        float bf = T1PitchMotion.ballFraction(fraction);
                        float[] path = data.ballPath != null ? data.ballPath
                                : new float[]{data.ballX0, data.ballY0,
                                        data.ballX1, data.ballY1};
                        float[] bp = T1PitchMotion.pathPointAt(path, bf);
                        float[] from = projectPx(bp[0], bp[1], w, h,
                                MotionTokens.PARALLAX_FG);
                        paint.setStyle(Paint.Style.STROKE);
                        paint.setStrokeWidth(Math.max(3f, w * 0.006f));
                        paint.setColor(draft
                                ? PremiumUi.SCENE_LANE_CHOSEN : PremiumUi.WHITE_67);
                        float tipX = from[0] + (pos[0] - from[0]) * progress;
                        float tipY = from[1] + (pos[1] - from[1]) * progress;
                        c.drawLine(from[0], from[1], tipX, tipY, paint);
                        // Tifo arrowhead barbs at the lane tip.
                        double[] barbs = TifoStyle.arrowBarbs(
                                from[0], from[1], tipX, tipY);
                        double bl = Math.hypot(barbs[0] - tipX,
                                barbs[1] - tipY);
                        if (bl > 0.01 && progress >= 1f) {
                            float bs = (float) (Math.max(12f, w * 0.032f) / bl);
                            c.drawLine(tipX, tipY,
                                    tipX + (float) (barbs[0] - tipX) * bs,
                                    tipY + (float) (barbs[1] - tipY) * bs, paint);
                            c.drawLine(tipX, tipY,
                                    tipX + (float) (barbs[2] - tipX) * bs,
                                    tipY + (float) (barbs[3] - tipY) * bs, paint);
                        }
                    }
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(draft ? PremiumUi.SCENE_LANE_CHOSEN
                            : alternate ? PremiumUi.LESSON_SURFACE_SKY
                            : PremiumUi.WHITE);
                    c.drawCircle(pos[0], pos[1], r * progress, paint);
                    if (progress >= 1f) {
                        paint.setColor(PremiumUi.SCENE_BALL_INK);
                        paint.setTextSize(r * 1.1f);
                        c.drawText(String.valueOf((char) ('A' + idx)),
                                pos[0], pos[1] + r * 0.38f, paint);
                    }
                }
                idx++;
            }
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getActionMasked() == MotionEvent.ACTION_UP
                    && beat == LessonVisual.BeatKind.COMMIT && !revealed) {
                String id = targetAt(e.getX(), e.getY(), getWidth(), getHeight());
                if (id != null) {
                    performClick();
                    reportSelection(id);
                    return true;
                }
            }
            return super.onTouchEvent(e);
        }

        @Override public boolean performClick() { return super.performClick(); }

        @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.setContentDescription(sceneDescription());
            if (beat == LessonVisual.BeatKind.COMMIT && !revealed) {
                int i = 0;
                for (LessonSurfaceModel.Option o : data.options) {
                    // Neutral labels only: option text, no correctness hint.
                    info.addAction(new AccessibilityNodeInfo.AccessibilityAction(
                            ACTION_TARGET_BASE + i,
                            label(o.labelEn, o.labelDe)));
                    i++;
                }
            }
        }

        @Override public boolean performAccessibilityAction(int action, Bundle args) {
            int i = action - ACTION_TARGET_BASE;
            if (beat == LessonVisual.BeatKind.COMMIT && !revealed
                    && i >= 0 && i < data.options.size()) {
                performClick();
                reportSelection(data.options.get(i).id);
                return true;
            }
            return super.performAccessibilityAction(action, args);
        }
    }
}
