package com.pitchcraft.coach;
/* R9 closure cluster D (12 Dec 2026): presentation rebuilt on PremiumUi (R4) +
   PremiumShell (R5) via PremiumUi — headline/labels/numbers at rest,
   diagram/pitch/photo leads, prose in drawers. Logic, data, honesty labels
   and content descriptions unchanged. See NOTES.md in the lane package. */

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Lane E (UI/UX transformation, 3 Dec 2026): the chalkboard, as an instrument — not a skin.
 *
 * Direction correction (owner, 3 Dec 2026): the app is EDITORIAL, IMMERSIVE, IMAGE-FIRST (Dweller /
 * National Geographic / Vogue references). The chalkboard is ONLY the coaching instrument inside
 * that editorial frame — pitch diagrams, chalk arrows and magnetic discs where coaching actually
 * happens (the decision moment, the lesson player, the study overlay). It is NOT the whole app's
 * skin: the board-everywhere direction (chalk dust on every card, smudges, chalk handwriting as the
 * app's voice) was tried and explicitly superseded. This file was rewritten to match: it now holds
 * only what the instrument needs.
 *
 * Rules (see CONTRACT.md for the full identity):
 * - The instrument lives on a deep green pitch panel ({@link #pitchPanel(Context)}), used ONLY
 *   around pitch diagrams. Editorial screens around it use the app's cream cards, serif display
 *   type and gold accents.
 * - Gold chalk marks exactly one thing on the board: the decision the learner must make.
 * - Chalk handwriting appears only as annotations ON the diagram (a label on the pitch, a chalk
 *   arrow). Editorial copy is set in serif/sans, never in chalk handwriting.
 * - No chat bubbles anywhere in this lane. Coach K is an editorial voice, not a chat screen.
 * - Diagrams, pitch drawings, chalk work and UI are drawn design and may be drawn. Every photograph
 *   must be a real photo (see MANIFEST.md for the photo record); this file draws no photographs.
 *
 * Pure view building on the existing tokens (TrequoTheme pitch greens, EditorialUi cream/gold).
 * Nothing here calls a model, writes a key, or changes behaviour.
 */
final class ChalkUi {
    private ChalkUi() {
    }

    /** Instrument greens: the pitch panel, darker at the edges so the diagram sits on a board. */
    static final int BOARD_DEEP = PremiumUi.CHALK_UI_BOARD_DEEP;
    static final int BOARD = PremiumUi.CHALK_UI_BOARD;
    /** Chalk white: the cream the app already ships. */
    static final int CHALK = EditorialUi.CREAM;
    static final int CHALK_DIM = PremiumUi.CHALK_UI_DIM;
    /** The one gold on the board: the decision. */
    static final int GOLD_DECISION = EditorialUi.GOLD;

    /** Deterministic wobble for hand-drawn chalk strokes: same seed, same line, every render. */
    static float jitter(int seed, int index, float amount) {
        int h = (seed * 31 + index * 17) ^ 0x5DEECE66;
        h ^= h >>> 13;
        h *= 0x5DEECE66;
        h ^= h >>> 16;
        return ((h & 0xFFFF) / 65535f - 0.5f) * 2f * amount;
    }

    /** Paint for a chalk stroke: cream, round cap, slightly soft. */
    static Paint chalkPaint(Context c, float strokeDp) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(CHALK);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1f, strokeDp * c.getResources().getDisplayMetrics().density));
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setAlpha(230);
        return p;
    }

    /** Paint for a faint chalk pitch line. */
    static Paint chalkLinePaint(Context c) {
        Paint p = chalkPaint(c, 1.75f);
        p.setAlpha(140);
        return p;
    }

    /** Paint for gold chalk: the decision mark. Nothing else on the board uses gold. */
    static Paint goldChalkPaint(Context c, float strokeDp) {
        Paint p = chalkPaint(c, strokeDp);
        p.setColor(GOLD_DECISION);
        p.setAlpha(240);
        return p;
    }

    /** The instrument panel: deep green, chalk hairline border. Wraps a pitch diagram, nothing else. */
    static LinearLayout pitchPanel(Context c) {
        LinearLayout panel = new LinearLayout(c);
        panel.setOrientation(LinearLayout.VERTICAL);
        int p = TrequoTheme.space(c, 3);
        panel.setPadding(p, p, p, p);
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{BOARD, BOARD_DEEP});
        d.setCornerRadius(PremiumUi.dp(c, PremiumUi.RADIUS_DP));
        d.setStroke(Math.max(1, Math.round(1 * c.getResources().getDisplayMetrics().density)), PremiumUi.HAIRLINE);
        panel.setBackground(d);
        panel.setContentDescription(panel.getContext().getString(R.string.cd_tactical_board_diagram));
        return panel;
    }

    /** A chalk annotation ON the diagram: small serif italic, chalk white. */
    static TextView chalkAnnotation(Context c, String value, float sp) {
        TextView t = EditorialUi.italic(c, value, Math.max(sp, PremiumUi.BODY_SP), CHALK);
        t.setLineSpacing(0, 1.1f);
        return t;
    }

    /** Magnetic player disc: a filled disc with a darker rim and a soft shadow, drawn on a Canvas. */
    static void drawDisc(Canvas cv, float x, float y, float r, int fill, Paint paint) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(PremiumUi.SHADOW_40);
        cv.drawCircle(x + r * 0.12f, y + r * 0.18f, r * 1.02f, paint);
        paint.setColor(Color.argb(255, Color.red(fill) / 2, Color.green(fill) / 2, Color.blue(fill) / 2));
        cv.drawCircle(x, y, r * 1.12f, paint);
        paint.setColor(fill);
        cv.drawCircle(x, y, r, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(PremiumUi.WHITE_35);
        paint.setStrokeWidth(Math.max(1f, r * 0.08f));
        cv.drawCircle(x, y, r * 0.92f, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    /** Chalk ring around the "you" disc: the learner's own piece on the board. */
    static void drawYouRing(Canvas cv, float x, float y, float r, Paint paint) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(CHALK);
        paint.setStrokeWidth(Math.max(1.5f, r * 0.14f));
        paint.setAlpha(235);
        cv.drawCircle(x, y, r * 1.55f, paint);
        paint.setAlpha(255);
    }

    /** A hand-drawn chalk arrow on the pitch: a wobbled shaft with a hand-drawn head. */
    static void drawChalkArrow(Canvas cv, float x1, float y1, float x2, float y2, Paint paint, float density) {
        float mx = (x1 + x2) / 2f + jitter(7, (int) (x1 + y1), 2.5f * density);
        float my = (y1 + y2) / 2f + jitter(8, (int) (x2 + y2), 2.5f * density);
        android.graphics.Path shaft = new android.graphics.Path();
        shaft.moveTo(x1, y1);
        shaft.quadTo(mx, my, x2, y2);
        cv.drawPath(shaft, paint);
        float angle = (float) Math.atan2(y2 - my, x2 - mx);
        float head = 6 * density;
        cv.drawLine(x2, y2, x2 - head * (float) Math.cos(angle - 0.45f), y2 - head * (float) Math.sin(angle - 0.45f), paint);
        cv.drawLine(x2, y2, x2 - head * (float) Math.cos(angle + 0.45f), y2 - head * (float) Math.sin(angle + 0.45f), paint);
    }

    /**
     * A chalk mark for a choice ON the board: a hand-drawn box (with a tick when checked) or circle
     * (gold chalk dot when selected — the selected option is the decision, so it takes the gold).
     * Used only for decision cues and options, where the choice happens on the board.
     */
    static final class ChalkMark extends View {
        static final int BOX = 0;
        static final int CIRCLE = 1;
        private final int kind;
        private boolean marked;
        private final Paint paint;
        private final Paint gold;
        private final android.graphics.Path drawScratch_box = new android.graphics.Path();
        private final android.graphics.Path drawScratch_tick = new android.graphics.Path();

        /** Tools/preview entry point: empty-data state, same as a freshly built view with no content yet. */
        ChalkMark(Context c) { this(c, 0); }

        ChalkMark(Context c, int kind) {
            super(c);
            this.kind = kind;
            paint = chalkPaint(c, 1.8f);
            gold = goldChalkPaint(c, 2.2f);
            setContentDescription(kind == BOX ? getContext().getString(R.string.cd_chalk_tick_box) : getContext().getString(R.string.cd_chalk_choice_circle));
        }

        void setMarked(boolean value) {
            marked = value;
            invalidate();
        }

        boolean isMarked() {
            return marked;
        }

        @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int s = Math.round(26 * getResources().getDisplayMetrics().density);
            setMeasuredDimension(s, s);
        }

        @Override protected void onDraw(Canvas cv) {
            super.onDraw(cv);
            float d = getResources().getDisplayMetrics().density;
            float pad = 4 * d;
            float w = getWidth() - 2 * pad;
            float h = getHeight() - 2 * pad;
            if (kind == BOX) {
                android.graphics.Path box = drawScratch_box; box.reset();
                box.moveTo(pad + jitter(31, 0, d), pad + h * 0.15f);
                box.lineTo(pad + w * 0.5f, pad + jitter(31, 1, d));
                box.lineTo(pad + w, pad + h * 0.2f + jitter(31, 2, d));
                box.lineTo(pad + w * 0.85f, pad + h + jitter(31, 3, d));
                box.lineTo(pad + w * 0.1f, pad + h * 0.9f);
                box.close();
                cv.drawPath(box, paint);
                if (marked) {
                    android.graphics.Path tick = drawScratch_tick; tick.reset();
                    tick.moveTo(pad + w * 0.2f, pad + h * 0.55f);
                    tick.lineTo(pad + w * 0.42f, pad + h * 0.8f);
                    tick.lineTo(pad + w * 0.85f, pad + h * 0.25f);
                    cv.drawPath(tick, paint);
                }
            } else {
                cv.drawCircle(pad + w / 2f, pad + h / 2f, Math.min(w, h) / 2f, paint);
                if (marked) {
                    gold.setStyle(Paint.Style.FILL);
                    cv.drawCircle(pad + w / 2f, pad + h / 2f, Math.min(w, h) * 0.28f, gold);
                    gold.setStyle(Paint.Style.STROKE);
                }
            }
        }
    }
}
