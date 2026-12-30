package com.pitchcraft.coach;
/* R9 closure cluster D (12 Dec 2026): presentation rebuilt on PremiumUi (R4) +
   PremiumShell (R5) via PremiumUi — headline/labels/numbers at rest,
   diagram/pitch/photo leads, prose in drawers. Logic, data, honesty labels
   and content descriptions unchanged. See NOTES.md in the lane package. */

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;

/**
 * The coaching instrument kit (Lane C, ui-ux-transformation, Dec 2026).
 *
 * Scope — read this before reusing it. The chalkboard is ONLY the coaching
 * instrument inside an editorial frame: pitch diagrams, chalk arrows and
 * magnetic discs where coaching actually happens (a drill diagram, the
 * analysis desk inside the player, a logged moment on a scene timeline).
 * It is NEVER a screen skin. No screen in this lane is "the board"; the
 * session is a magazine training feature, the player is an audio-first
 * feature centrepiece, the Builder is a printed worksheet. The instrument
 * lives inside those frames, nowhere else. (This replaces the superseded
 * "board is the whole app" direction of 3 Dec 2026 ~17:46 CET; see MANIFEST.)
 *
 * Other lanes: use this kit for YOUR instruments too (lesson diagrams,
 * decision moments, study overlays) so the chalk looks like one hand
 * everywhere. Do not add board backgrounds to whole screens with it.
 *
 * Colours are fixed: chalk white for the instrument, gold chalk for exactly
 * one thing per screen — the decision being made. Everything else on a
 * screen stays editorial (cream text, quiet rules, real photos).
 */
final class ChalkInstrumentKit {
    private ChalkInstrumentKit() {
    }

    /** Deep green of the board surface the instrument is drawn on (diagrams only). */
    static final int BOARD = PremiumUi.CHALK_BOARD;
    static final int BOARD_DEEP = PremiumUi.CHALK_BOARD_DEEP;
    /** Chalk white: the instrument's working colour. */
    static final int CHALK = PremiumUi.CHALK;
    static final int CHALK_DIM = PremiumUi.CHALK_DIM;
    static final int CHALK_FAINT = PremiumUi.CHALK_FAINT;
    /** Gold chalk: reserved for the ONE decision that matters on a screen. Never a ramp. */
    static final int GOLD_CHALK = PremiumUi.GOLD; // R9 premium gold

    /** Magnetic disc fills (physical magnets, not status colours). */
    static final int DISC_CREAM = PremiumUi.CHALK;
    static final int DISC_RED = PremiumUi.DISC_RED;
    static final int DISC_BLUE = PremiumUi.DISC_BLUE;

    /** Handwriting face for chalk annotations. "cursive" is the platform's
     *  handwriting family; where a device has none it falls back to serif
     *  italic. A bundled handwriting font (e.g. Caveat) is a follow-up
     *  asset, not a new dependency — see CONTRACT.md. */
    static Typeface chalkTypeface(Context c) {
        try {
            return Typeface.create("cursive", Typeface.NORMAL);
        } catch (RuntimeException e) {
            return Typeface.create(Typeface.SERIF, Typeface.ITALIC);
        }
    }

    /** Board panel background for an instrument (drill diagram, analysis desk).
     *  Deep green, soft edge, one hairline chalk rim. Never full-screen. */
    static GradientDrawable boardBackground(Context c, int cornerDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(BOARD);
        float r = c.getResources().getDisplayMetrics().density * cornerDp;
        d.setCornerRadius(r);
        d.setStroke(Math.max(1, Math.round(c.getResources().getDisplayMetrics().density)), PremiumUi.HAIRLINE);
        return d;
    }

    /** Deterministic wobble for a hand-drawn line: the same endpoints always
     *  draw the same line (no per-frame random, so nothing shimmers). */
    private static float wobble(float x0, float y0, float x1, float y1, float amp) {
        long seed = (long) (x0 * 31 + y0 * 17 + x1 * 13 + y1 * 7);
        seed = (seed ^ (seed >>> 13)) * 0x5DEECE66DL;
        return ((seed >>> 16) % 1000 / 1000f - 0.5f) * 2f * amp;
    }

    /** One chalk line: three short segments with a small sideways wobble,
     *  drawn twice (a faint wide pass, then the line) so it reads as chalk,
     *  not vector. */
    static void chalkLine(Canvas c, Paint p, float x0, float y0, float x1, float y1, float widthDp, int colour) {
        float d = widthDp;
        Path path = new Path();
        float mx = (x0 + x1) / 2f + wobble(x0, y0, x1, y1, d * 1.2f);
        float my = (y0 + y1) / 2f + wobble(x1, y1, x0, y0, d * 1.2f);
        path.moveTo(x0, y0);
        path.quadTo(mx, my, x1, y1);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(colour);
        p.setAlpha(70);
        p.setStrokeWidth(d * 2.2f);
        c.drawPath(path, p);
        p.setAlpha(235);
        p.setStrokeWidth(d);
        c.drawPath(path, p);
        p.setAlpha(255);
    }

    /** A chalk arrow: wobbly shaft plus a hand-drawn head (two short strokes). */
    static void chalkArrow(Canvas c, Paint p, float x0, float y0, float x1, float y1, float widthDp, int colour) {
        chalkLine(c, p, x0, y0, x1, y1, widthDp, colour);
        double a = Math.atan2(y1 - y0, x1 - x0);
        float head = widthDp * 7f;
        float hx1 = (float) (x1 - head * Math.cos(a - 0.5));
        float hy1 = (float) (y1 - head * Math.sin(a - 0.5));
        float hx2 = (float) (x1 - head * Math.cos(a + 0.5));
        float hy2 = (float) (y1 - head * Math.sin(a + 0.5));
        chalkLine(c, p, x1, y1, hx1, hy1, widthDp, colour);
        chalkLine(c, p, x1, y1, hx2, hy2, widthDp, colour);
    }

    /** Hand-drawn pitch inside rect: outline, halfway line, centre circle,
     *  both boxes and spots — the diagram the coach actually draws on.
     *  Proportions follow a 105 x 68 pitch. */
    static void chalkPitch(Canvas c, Paint p, RectF pitch) {
        float d = Math.max(1f, pitch.width() / 105f);
        float w = 1.6f * d;
        chalkLine(c, p, pitch.left, pitch.top, pitch.right, pitch.top, w, CHALK);
        chalkLine(c, p, pitch.right, pitch.top, pitch.right, pitch.bottom, w, CHALK);
        chalkLine(c, p, pitch.right, pitch.bottom, pitch.left, pitch.bottom, w, CHALK);
        chalkLine(c, p, pitch.left, pitch.bottom, pitch.left, pitch.top, w, CHALK);
        chalkLine(c, p, pitch.centerX(), pitch.top, pitch.centerX(), pitch.bottom, w, CHALK);
        // centre circle (two chalk arcs read as one hand-drawn circle)
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(CHALK);
        p.setAlpha(235);
        p.setStrokeWidth(w);
        c.drawArc(new RectF(pitch.centerX() - pitch.width() * 0.09f, pitch.centerY() - pitch.width() * 0.09f,
                pitch.centerX() + pitch.width() * 0.09f, pitch.centerY() + pitch.width() * 0.09f), 20, 320, false, p);
        p.setAlpha(255);
        // boxes: penalty box depth 16.5/105, width 40.32/68; six-yard 5.5/105, width 18.32/68
        float pw = pitch.width(), ph = pitch.height();
        RectF box = new RectF(pitch.left, pitch.centerY() - ph * 40.32f / 68f / 2f,
                pitch.left + pw * 16.5f / 105f, pitch.centerY() + ph * 40.32f / 68f / 2f);
        chalkLine(c, p, box.left, box.top, box.right, box.top, w, CHALK);
        chalkLine(c, p, box.right, box.top, box.right, box.bottom, w, CHALK);
        chalkLine(c, p, box.right, box.bottom, box.left, box.bottom, w, CHALK);
        RectF box2 = new RectF(pitch.right - pw * 16.5f / 105f, pitch.centerY() - ph * 40.32f / 68f / 2f,
                pitch.right, pitch.centerY() + ph * 40.32f / 68f / 2f);
        chalkLine(c, p, box2.left, box2.top, box2.right, box2.top, w, CHALK);
        chalkLine(c, p, box2.left, box2.top, box2.left, box2.bottom, w, CHALK);
        chalkLine(c, p, box2.left, box2.bottom, box2.right, box2.bottom, w, CHALK);
        // spots
        p.setStyle(Paint.Style.FILL);
        p.setColor(CHALK);
        c.drawCircle(pitch.left + pw * 11f / 105f, pitch.centerY(), 1.6f * d, p);
        c.drawCircle(pitch.right - pw * 11f / 105f, pitch.centerY(), 1.6f * d, p);
        c.drawCircle(pitch.centerX(), pitch.centerY(), 1.6f * d, p);
    }

    /** A magnetic disc with depth: soft shadow, bright top edge, dark rim,
     *  centred label. Gold ring only when {@code goldRing} — the decision. */
    static void magneticDisc(Canvas c, Paint p, float cx, float cy, float r, int fill, String label, boolean goldRing) {
        // shadow: the magnet sits ON the board
        p.setStyle(Paint.Style.FILL);
        p.setColor(PremiumUi.SHADOW_33);
        c.drawCircle(cx + r * 0.14f, cy + r * 0.18f, r * 0.96f, p);
        // body
        p.setColor(fill);
        c.drawCircle(cx, cy, r, p);
        // top-light: a smaller, lighter arc reads as a raised edge
        p.setColor(PremiumUi.WHITE_33);
        c.drawArc(new RectF(cx - r * 0.82f, cy - r * 0.82f, cx + r * 0.82f, cy + r * 0.82f), 200, 140, false, p);
        // rim
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1f, r * 0.10f));
        p.setColor(PremiumUi.DISC_INK);
        c.drawCircle(cx, cy, r * 0.96f, p);
        if (goldRing) {
            p.setStrokeWidth(Math.max(1.5f, r * 0.16f));
            p.setColor(GOLD_CHALK);
            c.drawCircle(cx, cy, r * 1.18f, p);
        }
        if (label != null && !label.isEmpty()) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(fill == DISC_CREAM ? PremiumUi.DISC_INK : PremiumUi.WHITE);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTypeface(Typeface.DEFAULT_BOLD);
            p.setTextSize(r * 0.95f);
            c.drawText(label, cx, cy + r * 0.34f, p);
            p.setTextAlign(Paint.Align.LEFT);
        }
    }

    /** Chalk paint for freehand annotation strokes: chalk white, soft alpha,
     *  round joins — the stroke looks drawn, not plotted. */
    static void chalkStrokePaint(Paint p, float widthDp, int colour) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeWidth(widthDp);
        p.setColor(colour);
        p.setAlpha(232);
    }

    /** A pinned chalk note: small rotated-label look is faked with a chalk
     *  underline squiggle under the text, drawn by the caller after laying
     *  the text out. Returns the squiggle path for the given text bounds. */
    static Path underlineSquiggle(float left, float baseline, float width, float amp) {
        Path path = new Path();
        path.moveTo(left, baseline);
        int n = Math.max(2, (int) (width / 14f));
        for (int i = 1; i <= n; i++) {
            float x = left + width * i / n;
            float y = baseline + ((i % 2 == 0) ? amp : -amp);
            path.lineTo(x, y);
        }
        return path;
    }
}
