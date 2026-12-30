package com.pitchcraft.coach;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;

/**
 * Shared football drawing primitives (Trequo spec 18, Instinct, 2026-11-26). Implemented, not compiled or run.
 *
 * One pitch (FIFA 105 x 68 proportions), one player symbol (team colours from TrequoTheme, white ring, optional label)
 * and one ball, used by every view that draws tactical content. The caller owns the rectangle: pass a rectangle with
 * a 105:68 aspect (see {@link #fit}); never stretch the pitch into another aspect.
 * Colours are semantic tokens, so accent palettes never recolour them.
 */
final class TacticalPitch {
    static final float LENGTH_M = 105f;
    static final float WIDTH_M = 68f;

    private TacticalPitch() {}

    /** Largest 105:68 rectangle that fits in the given area, centred. Returns {left, top, width, height}. */
    static float[] fit(float left, float top, float width, float height) {
        float ratio = LENGTH_M / WIDTH_M;
        float w = width, h = width / ratio;
        if (h > height) { h = height; w = height * ratio; }
        return new float[]{left + (width - w) / 2f, top + (height - h) / 2f, w, h};
    }

    /** Pitch surface, markings, goals and spots inside the rectangle (l, t, w, h). Uses and resets the paint style.
     *  Board hard-fail fix 2026-12-28: flat violet plate only — no
     *  gradient wash, no stripe bands (DESIGN-GATE section G/K). */
    static void drawPitch(Canvas c, Paint paint, float l, float t, float w, float h) {
        float mx = w / 105f;
        float my = h / 68f;
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(null);
        paint.setColor(TrequoWorld.BOARD_PITCH);
        c.drawRect(l, t, l + w, t + h, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(2f, w / 420f));
        paint.setColor(TrequoTheme.PITCH_LINE);
        c.drawRect(l, t, l + w, t + h, paint);
        c.drawLine(l + 52.5f * mx, t, l + 52.5f * mx, t + h, paint);
        c.drawOval(new RectF(l + (52.5f - 9.15f) * mx, t + (34f - 9.15f) * my, l + (52.5f + 9.15f) * mx, t + (34f + 9.15f) * my), paint);
        // penalty and six-yard boxes
        c.drawRect(l, t + 13.84f * my, l + 16.5f * mx, t + 54.16f * my, paint);
        c.drawRect(l + (105f - 16.5f) * mx, t + 13.84f * my, l + w, t + 54.16f * my, paint);
        c.drawRect(l, t + 24.84f * my, l + 5.5f * mx, t + 43.16f * my, paint);
        c.drawRect(l + (105f - 5.5f) * mx, t + 24.84f * my, l + w, t + 43.16f * my, paint);
        // penalty arcs, outside the box
        c.drawArc(new RectF(l + (11f - 9.15f) * mx, t + (34f - 9.15f) * my, l + (11f + 9.15f) * mx, t + (34f + 9.15f) * my), -53, 106, false, paint);
        c.drawArc(new RectF(l + (94f - 9.15f) * mx, t + (34f - 9.15f) * my, l + (94f + 9.15f) * mx, t + (34f + 9.15f) * my), 127, 106, false, paint);
        // corner arcs
        float cr = 1.2f;
        c.drawArc(new RectF(l - cr * mx, t - cr * my, l + cr * mx, t + cr * my), 0, 90, false, paint);
        c.drawArc(new RectF(l + w - cr * mx, t - cr * my, l + w + cr * mx, t + cr * my), 90, 90, false, paint);
        c.drawArc(new RectF(l + w - cr * mx, t + h - cr * my, l + w + cr * mx, t + h + cr * my), 180, 90, false, paint);
        c.drawArc(new RectF(l - cr * mx, t + h - cr * my, l + cr * mx, t + h + cr * my), 270, 90, false, paint);
        // goals
        paint.setColor(TrequoTheme.PITCH_GOAL);
        c.drawRect(l - 1.6f * mx, t + 30.34f * my, l, t + 37.66f * my, paint);
        c.drawRect(l + w, t + 30.34f * my, l + w + 1.6f * mx, t + 37.66f * my, paint);
        // spots: lavender, never gold (gold exactly once per screen)
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(TrequoTheme.PITCH_LINE);
        float spot = Math.max(2f, h * 0.007f);
        c.drawCircle(l + 52.5f * mx, t + 34f * my, spot, paint);
        c.drawCircle(l + 11f * mx, t + 34f * my, spot, paint);
        c.drawCircle(l + 94f * mx, t + 34f * my, spot, paint);
    }

    /**
     * Tifo lesson scene (owner 2026-12-28, 2 boards only): flat
     * deep-violet pitch, lavender markings; gold is the arrow/ring.
     * Same 105 x 68 geometry as {@link #drawPitch}.
     */
    static void drawScenePitch(Canvas c, Paint paint, float l, float t, float w, float h) {
        float mx = w / 105f;
        float my = h / 68f;
        paint.setShader(null);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(SceneTokens.SCENE_PITCH_FLAT);
        c.drawRect(l, t, l + w, t + h, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.BUTT);
        paint.setStrokeWidth(Math.max(1.5f, w / 520f));
        paint.setColor(SceneTokens.SCENE_LINE);
        c.drawRect(l, t, l + w, t + h, paint);
        paint.setColor(SceneTokens.SCENE_LINE_SOFT);
        c.drawLine(l + 52.5f * mx, t, l + 52.5f * mx, t + h, paint);
        c.drawOval(new RectF(l + (52.5f - 9.15f) * mx, t + (34f - 9.15f) * my, l + (52.5f + 9.15f) * mx, t + (34f + 9.15f) * my), paint);
        c.drawRect(l, t + 13.84f * my, l + 16.5f * mx, t + 54.16f * my, paint);
        c.drawRect(l + (105f - 16.5f) * mx, t + 13.84f * my, l + w, t + 54.16f * my, paint);
        c.drawRect(l, t + 24.84f * my, l + 5.5f * mx, t + 43.16f * my, paint);
        c.drawRect(l + (105f - 5.5f) * mx, t + 24.84f * my, l + w, t + 43.16f * my, paint);
        c.drawArc(new RectF(l + (11f - 9.15f) * mx, t + (34f - 9.15f) * my, l + (11f + 9.15f) * mx, t + (34f + 9.15f) * my), -53, 106, false, paint);
        c.drawArc(new RectF(l + (94f - 9.15f) * mx, t + (34f - 9.15f) * my, l + (94f + 9.15f) * mx, t + (34f + 9.15f) * my), 127, 106, false, paint);
        float cr = 1.2f;
        c.drawArc(new RectF(l - cr * mx, t - cr * my, l + cr * mx, t + cr * my), 0, 90, false, paint);
        c.drawArc(new RectF(l + w - cr * mx, t - cr * my, l + w + cr * mx, t + cr * my), 90, 90, false, paint);
        c.drawArc(new RectF(l + w - cr * mx, t + h - cr * my, l + w + cr * mx, t + h + cr * my), 180, 90, false, paint);
        c.drawArc(new RectF(l - cr * mx, t + h - cr * my, l + cr * mx, t + h + cr * my), 270, 90, false, paint);
        // Goals are lavender outlines on the flat board, never filled shapes.
        paint.setColor(SceneTokens.SCENE_LINE);
        c.drawRect(l - 1.6f * mx, t + 30.34f * my, l, t + 37.66f * my, paint);
        c.drawRect(l + w, t + 30.34f * my, l + w + 1.6f * mx, t + 37.66f * my, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(SceneTokens.SCENE_LINE); // lavender spots; gold stays the arrow/ring
        float spot = Math.max(2f, h * 0.007f);
        c.drawCircle(l + 52.5f * mx, t + 34f * my, spot, paint);
        c.drawCircle(l + 11f * mx, t + 34f * my, spot, paint);
        c.drawCircle(l + 94f * mx, t + 34f * my, spot, paint);
    }

    /** Chalkboard pitch (Planning language, spec §4.1, 5 Dec 2026): flat {@link TrequoTheme#PITCH_A} fill — no
     * gradient, no mowing stripes — with chalk markings (cream, 1.5-2 dp, alpha 200) and chalk goal outlines, not
     * filled shapes. The marking geometry mirrors {@link #drawPitch}; the broadcast pitch keeps its gradient and
     * stripes. {@code density} is the display density, so the chalk widths are real dp. */
    static void drawChalkPitch(Canvas c, Paint paint, float l, float t, float w, float h, float density) {
        // Green chalkboard killed (owner 2026-12-28): every caller gets
        // the one violet tactical board. Name kept for call-site compat.
        drawVioletBoardPitch(c, paint, l, t, w, h, density);
    }

    /** Board units are 100 x 60 over a 105 x 68 m pitch: true metres
     *  between two board points (Tacbo-style passing distance). */
    static float distanceMetres(double x1, double y1, double x2, double y2) {
        double dx = (x2 - x1) * LENGTH_M / 100.0;
        double dy = (y2 - y1) * WIDTH_M / 60.0;
        return (float) Math.hypot(dx, dy);
    }

    /** Distance readout: gold hairline + lavender "12.4 m" plate at the
     *  midpoint. Gold once, plate is deep violet. */
    static void drawDistance(Canvas c, Paint paint, float x1, float y1,
                             float x2, float y2, String label, float density) {
        paint.setShader(null);
        paint.setPathEffect(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1.5f, density));
        paint.setColor(SceneTokens.SCENE_PASS);
        c.drawLine(x1, y1, x2, y2, paint);
        paint.setStyle(Paint.Style.FILL);
        float r = Math.max(2.5f, density * 2f);
        c.drawCircle(x1, y1, r, paint);
        c.drawCircle(x2, y2, r, paint);
        paint.setTextSize(Math.max(11f, density * 11f));
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        float tw = paint.measureText(label);
        float pad = density * 5f, hh = paint.getTextSize() * 0.85f;
        float mx = (x1 + x2) / 2f, my = (y1 + y2) / 2f;
        paint.setColor(SceneTokens.SCENE_LABEL_BG);
        c.drawRoundRect(new RectF(mx - tw / 2f - pad, my - hh, mx + tw / 2f + pad, my + hh), hh, hh, paint);
        paint.setColor(SceneTokens.SCENE_LINE);
        c.drawText(label, mx - tw / 2f, my + paint.getTextSize() * 0.35f, paint);
        paint.setTypeface(Typeface.DEFAULT);
    }

    /** Playback trail (TacticalPad-style): fading lavender dots from a
     *  player's phase-start point to its current blended point. */
    static void drawTrail(Canvas c, Paint paint, float x1, float y1, float x2, float y2, float density) {
        if (Math.hypot(x2 - x1, y2 - y1) < density * 6f) return;
        paint.setShader(null);
        paint.setPathEffect(null);
        paint.setStyle(Paint.Style.FILL);
        for (int i = 1; i <= 5; i++) {
            float f = i / 6f;
            paint.setColor((SceneTokens.SCENE_LINE & PremiumUi.RGB_MASK) | ((30 + i * 28) << 24));
            c.drawCircle(x1 + (x2 - x1) * f, y1 + (y2 - y1) * f,
                    Math.max(1.5f, density * (0.8f + f * 1.4f)), paint);
        }
    }

    /** Flat violet tactical board (owner 2026-12-27): identical own
     *  105x68 geometry and chalk markings, violet plate instead of
     *  green, so the board belongs to the violet/gold identity. */
    static void drawVioletBoardPitch(Canvas c, Paint paint, float l, float t, float w, float h, float density) {
        drawBoardPitch(c, paint, l, t, w, h, density, TrequoWorld.BOARD_PITCH);
    }

    private static void drawBoardPitch(Canvas c, Paint paint, float l, float t, float w, float h, float density, int fill) {
        float mx = w / 105f;
        float my = h / 68f;
        paint.setShader(null);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(fill);
        c.drawRect(l, t, l + w, t + h, paint);
        // Flat plate only (board hard-fail 2026-12-28): the violet
        // stripe bands read as bars across the pitch on every
        // exact-head frame; depth comes from markings + markers.

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(ChalkDiagram.PITCH_LINE_WIDTH_DP * density);
        paint.setColor((EditorialUi.CREAM & PremiumUi.RGB_MASK) | (ChalkDiagram.CHALK_ALPHA << 24));
        c.drawRect(l, t, l + w, t + h, paint);
        c.drawLine(l + 52.5f * mx, t, l + 52.5f * mx, t + h, paint);
        c.drawOval(new RectF(l + (52.5f - 9.15f) * mx, t + (34f - 9.15f) * my, l + (52.5f + 9.15f) * mx, t + (34f + 9.15f) * my), paint);
        // penalty and six-yard boxes
        c.drawRect(l, t + 13.84f * my, l + 16.5f * mx, t + 54.16f * my, paint);
        c.drawRect(l + (105f - 16.5f) * mx, t + 13.84f * my, l + w, t + 54.16f * my, paint);
        c.drawRect(l, t + 24.84f * my, l + 5.5f * mx, t + 43.16f * my, paint);
        c.drawRect(l + (105f - 5.5f) * mx, t + 24.84f * my, l + w, t + 43.16f * my, paint);
        // penalty arcs, outside the box
        c.drawArc(new RectF(l + (11f - 9.15f) * mx, t + (34f - 9.15f) * my, l + (11f + 9.15f) * mx, t + (34f + 9.15f) * my), -53, 106, false, paint);
        c.drawArc(new RectF(l + (94f - 9.15f) * mx, t + (34f - 9.15f) * my, l + (94f + 9.15f) * mx, t + (34f + 9.15f) * my), 127, 106, false, paint);
        // corner arcs, 1 pitch unit (spec §1.2)
        float cr = 1f;
        c.drawArc(new RectF(l - cr * mx, t - cr * my, l + cr * mx, t + cr * my), 0, 90, false, paint);
        c.drawArc(new RectF(l + w - cr * mx, t - cr * my, l + w + cr * mx, t + cr * my), 90, 90, false, paint);
        c.drawArc(new RectF(l + w - cr * mx, t + h - cr * my, l + w + cr * mx, t + h + cr * my), 180, 90, false, paint);
        c.drawArc(new RectF(l - cr * mx, t + h - cr * my, l + cr * mx, t + h + cr * my), 270, 90, false, paint);
        // goals are chalk outlines, not filled shapes (spec §4.1)
        c.drawRect(l - 1.6f * mx, t + 30.34f * my, l, t + 37.66f * my, paint);
        c.drawRect(l + w, t + 30.34f * my, l + w + 1.6f * mx, t + 37.66f * my, paint);
        // spots: small filled chalk dots; the centre spot is 1.5 dp (spec §1.2)
        paint.setStyle(Paint.Style.FILL);
        float spot = Math.max(1.5f, ChalkDiagram.CENTRE_SPOT_DP / 2f * density);
        c.drawCircle(l + 52.5f * mx, t + 34f * my, spot, paint);
        c.drawCircle(l + 11f * mx, t + 34f * my, spot, paint);
        c.drawCircle(l + 94f * mx, t + 34f * my, spot, paint);
    }

    /** Tifo grammar, own geometry: ringed key player. */
    static void drawKeyRing(Canvas c, Paint paint, float x, float y,
            float r, float density) {
        paint.setShader(null); paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(2f, 2.5f * density));
        paint.setColor(PremiumUi.MARK_GOLD);
        c.drawCircle(x, y, r, paint);
        paint.setColor((PremiumUi.ACCENT_VIOLET & PremiumUi.RGB_MASK) | (90 << 24));
        c.drawCircle(x, y, r * 1.45f, paint);
    }

    /** Space disc: the free zone reads before any label does. */
    static void drawSpaceDisc(Canvas c, Paint paint, float x, float y,
            float r) {
        paint.setShader(null); paint.setStyle(Paint.Style.FILL);
        paint.setColor((PremiumUi.ACCENT_VIOLET & PremiumUi.RGB_MASK) | (36 << 24));
        c.drawCircle(x, y, r, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, r / 28f));
        paint.setColor((PremiumUi.ACCENT_VIOLET & PremiumUi.RGB_MASK) | (110 << 24));
        c.drawCircle(x, y, r, paint);
    }

    /** One huge arrow = the lesson (Tifo clarity, own geometry). */
    static void drawHugeArrow(Canvas c, Paint paint, float x1, float y1,
            float x2, float y2, float density) {
        paint.setShader(null); paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(Math.max(5f, 7f * density));
        paint.setColor(PremiumUi.MARK_GOLD);
        c.drawLine(x1, y1, x2, y2, paint);
        double ang = Math.atan2(y2 - y1, x2 - x1);
        float head = 22f * density;
        android.graphics.Path p = new android.graphics.Path();
        p.moveTo(x2, y2);
        p.lineTo(x2 - head * (float) Math.cos(ang - 0.42),
                y2 - head * (float) Math.sin(ang - 0.42));
        p.lineTo(x2 - head * (float) Math.cos(ang + 0.42),
                y2 - head * (float) Math.sin(ang + 0.42));
        p.close();
        paint.setStyle(Paint.Style.FILL);
        c.drawPath(p, paint);
    }

    /** Player symbol: team disc with a ring and an optional short label. */
    static void drawPlayer(Canvas c, Paint paint, float x, float y, float r, boolean opponent, String label) {
        // Soft contact shadow: disc sits on the board, not pasted over it.
        paint.setStyle(Paint.Style.FILL);
        paint.setColor((TrequoTheme.BG & PremiumUi.RGB_MASK) | (90 << 24));
        c.drawCircle(x, y + r * 0.16f, r * 0.96f, paint);
        paint.setStyle(Paint.Style.FILL);
        // Two quiet kit colours (board hard-fail 2026-12-28): lavender
        // disc for us, violet disc for them — no orange/pink rival,
        // no gold disc competing with the screen's one gold.
        paint.setColor(opponent ? TrequoWorld.COURT : TrequoWorld.WHITE);
        c.drawCircle(x, y, r, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(2f, r / 7f));
        paint.setColor((TrequoTheme.BALL & PremiumUi.RGB_MASK) | (225 << 24));
        c.drawCircle(x, y, r, paint);
        // Inner hairline ring: flat disc gains a board-magnet edge.
        paint.setStrokeWidth(Math.max(1f, r / 14f));
        paint.setColor((TrequoTheme.BALL & PremiumUi.RGB_MASK) | (110 << 24));
        c.drawCircle(x, y, r * 0.78f, paint);
        if (label != null && !label.isEmpty()) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(opponent ? TrequoWorld.WHITE : TrequoTheme.BG);
            paint.setTypeface(Typeface.DEFAULT_BOLD);
            paint.setTextSize(r * (label.length() > 2 ? 0.97f : 1.29f));
            c.drawText(label, x - paint.measureText(label) / 2f, y + paint.getTextSize() * 0.35f, paint);
            paint.setTypeface(Typeface.DEFAULT);
        }
        paint.setStyle(Paint.Style.FILL);
    }

    /** Ball symbol. Radius is about 0.63 of the player radius. */
    static void drawBall(Canvas c, Paint paint, float x, float y, float r) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(TrequoTheme.BALL);
        c.drawCircle(x, y, r, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1.5f, r / 6.6f));
        paint.setColor(TrequoTheme.BG);
        c.drawCircle(x, y, r, paint);
        // Centre pentagon dot + seam ticks, so the ball reads at small sizes.
        paint.setStyle(Paint.Style.FILL);
        c.drawCircle(x, y, r * 0.34f, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, r / 8f));
        for (int i = 0; i < 5; i++) {
            double a = Math.toRadians(-90 + i * 72);
            c.drawLine(x + (float) (Math.cos(a) * r * 0.34f), y + (float) (Math.sin(a) * r * 0.34f),
                    x + (float) (Math.cos(a) * r * 0.92f), y + (float) (Math.sin(a) * r * 0.92f), paint);
        }
        paint.setStyle(Paint.Style.FILL);
    }
}
