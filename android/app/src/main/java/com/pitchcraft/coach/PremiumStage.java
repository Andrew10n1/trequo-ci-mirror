package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

/**
 * Premium stage components (UI/UX rework R1, 12 Dec 2026): the visual
 * vocabulary that replaces cards-and-text on Heute and in the session
 * player. Broadcast graphics x editorial magazine x Football Manager:
 * the pitch as canvas, typography as a design element, data as graphic,
 * paragraphs behind tap-to-expand. Presentation only — no learning
 * logic, no data of its own; every value is passed in by the caller.
 */
final class PremiumStage {
    private PremiumStage() {
    }

    /** Gold tick + tracked label: the broadcast lower-third kicker. */
    static LinearLayout kicker(Context c, String text, int color) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        View tick = TrequoA11y.decorative(new View(c));
        tick.setBackgroundColor(TrequoTheme.DIAGRAM_GOLD);
        row.addView(tick, new LinearLayout.LayoutParams(PremiumUi.dp(c, 18), Math.max(2, PremiumUi.dp(c, 2))));
        TextView label = EditorialUi.label(c, text, color);
        label.setTag("trequo-kicker");
        label.setLetterSpacing(0.18f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.leftMargin = PremiumUi.dp(c, 8);
        row.addView(label, lp);
        return row;
    }

    /** Huge display numeral — the number IS the graphic. */
    static TextView bigNumber(Context c, String value, float sp, int color) {
        TextView t = new TextView(c);
        t.setText(value);
        t.setTextSize(sp);
        t.setTypeface(EditorialUi.display(c));
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        t.setLineSpacing(0f, 0.95f);
        return t;
    }

    /** Editorial pull-quote: large italic serif, generous leading. */
    static TextView pullQuote(Context c, String text, float sp) {
        TextView t = EditorialUi.italic(c, text, sp, TrequoTheme.TEXT);
        t.setLineSpacing(0f, 1.12f);
        return t;
    }

    /** Thin composition (slice 3): one disclosure component owns this now. */
    static LinearLayout expandable(Context c, String label, String body, String tag) {
        return PremiumUi.disclosure(c, PremiumUi.DisclosureStyle.PLAIN, label, null,
                PremiumUi.disclosureBodyPlain(c, body), false, tag, null);
    }

    /** Glass panel: translucent ink, hairline border, deep radius. */
    static LinearLayout glass(Context c) {
        LinearLayout panel = new LinearLayout(c);
        panel.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(PremiumUi.SURFACE_85);
        shape.setCornerRadius(PremiumUi.dp(c, 24));
        shape.setStroke(Math.max(1, PremiumUi.dp(c, 1)), PremiumUi.GOLD_20);
        panel.setBackground(shape);
        int pad = PremiumUi.dp(c, 20);
        panel.setPadding(pad, pad, pad, pad);
        return panel;
    }

    /**
     * Broadcast phase rail: one segment per phase, completed cream,
     * current gold and taller, upcoming faint; numerals under segments.
     * Replaces a row of bare numbers with a graphic that reads at a glance.
     */
    static LinearLayout phaseRail(Context c, int total, int active) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.BOTTOM);
        for (int i = 0; i < total; i++) {
            LinearLayout cell = new LinearLayout(c);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            View segment = new View(c);
            GradientDrawable shape = new GradientDrawable();
            shape.setCornerRadius(PremiumUi.dp(c, 3));
            shape.setColor(i < active ? PremiumUi.PITCH_TEXT
                    : i == active ? TrequoTheme.DIAGRAM_GOLD : PremiumUi.CREAM_20);
            segment.setBackground(shape);
            cell.addView(segment, new LinearLayout.LayoutParams(-1, PremiumUi.dp(c, i == active ? 6 : 3)));
            TextView number = EditorialUi.label(c, String.format(Locale.ROOT, "%02d", i + 1),
                    i == active ? TrequoTheme.DIAGRAM_GOLD : TrequoTheme.TEXT_MUTED);
            number.setGravity(Gravity.CENTER);
            number.setPadding(0, PremiumUi.dp(c, 4), 0, 0);
            cell.addView(number, new LinearLayout.LayoutParams(-1, -2));
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, -2, 1f);
            if (i > 0) cp.leftMargin = PremiumUi.dp(c, 6);
            // The rail speaks as one stop; segment + numeral are decorative.
            cell.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            row.addView(cell, cp);
        }
        int current = Math.max(0, Math.min(active, Math.max(0, total - 1)));
        return TrequoA11y.group(row, total <= 0 ? "Phase rail"
                : "Phase " + (current + 1) + " of " + total);
    }


    /**
     * The session journey drawn on a pitch: nodes along an attacking
     * route, current node gold and larger, route as a dashed gold line.
     * Pure graphic — the tappable rows below it carry the actions and
     * the words; this view is decorative for accessibility.
     */
    static final class JourneyPitchView extends View {
        private final int nodes;
        private final int lit;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.DashPathEffect routeDash;
        private final float[] drawScratch_xs;
        private final float[] drawScratch_ys;
        private android.graphics.Shader pitchShader;

        /** Tools/preview entry point: empty-data state, same as a freshly built view with no content yet. */
        JourneyPitchView(Context c) { this(c, 0, 0); }

        JourneyPitchView(Context c, int nodes, int lit) {
            super(c);
            this.nodes = Math.max(1, nodes);
            routeDash = new android.graphics.DashPathEffect(
                    new float[]{PremiumUi.dp(c, 7), PremiumUi.dp(c, 6)}, 0);
            drawScratch_xs = new float[this.nodes];
            drawScratch_ys = new float[this.nodes];
            this.lit = lit;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            int w = MeasureSpec.getSize(widthSpec);
            setMeasuredDimension(w, PremiumUi.dp(getContext(), 150));
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            float pad = PremiumUi.dp(getContext(), 10);
            pitchShader = new android.graphics.LinearGradient(0, pad, 0, h - pad,
                    TrequoTheme.PITCH_B, TrequoTheme.PITCH_C, android.graphics.Shader.TileMode.CLAMP);
        }

        private final RectF drawScratch_pitch = new RectF();
        private final RectF drawScratch_inner = new RectF();
        private final Path drawScratch_route = new Path();  // C-16: hoisted out of onDraw (solve-partials 2026-12-22)
        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            float pad = PremiumUi.dp(getContext(), 10);
            RectF pitch = drawScratch_pitch; pitch.set(pad, pad, w - pad, h - pad);
            // Pitch: deep green gradient field, gold-tinted surround line.
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(pitchShader);
            canvas.drawRoundRect(pitch, PremiumUi.dp(getContext(), 18), PremiumUi.dp(getContext(), 18), paint);
            paint.setShader(null);
            // Markings.
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1f, PremiumUi.dp(getContext(), 1)));
            paint.setColor(TrequoTheme.PITCH_LINE);
            RectF inner = drawScratch_inner; inner.set(pitch.left + PremiumUi.dp(getContext(), 10), pitch.top + PremiumUi.dp(getContext(), 10),
                    pitch.right - PremiumUi.dp(getContext(), 10), pitch.bottom - PremiumUi.dp(getContext(), 10));
            canvas.drawRoundRect(inner, PremiumUi.dp(getContext(), 10), PremiumUi.dp(getContext(), 10), paint);
            canvas.drawLine(w / 2f, inner.top, w / 2f, inner.bottom, paint);
            canvas.drawCircle(w / 2f, h / 2f, PremiumUi.dp(getContext(), 26), paint);
            float boxW = PremiumUi.dp(getContext(), 44);
            float boxH = PremiumUi.dp(getContext(), 64);
            canvas.drawRect(inner.left, h / 2f - boxH / 2f, inner.left + boxW, h / 2f + boxH / 2f, paint);
            canvas.drawRect(inner.right - boxW, h / 2f - boxH / 2f, inner.right, h / 2f + boxH / 2f, paint);
            // Route: an attacking curve through the nodes, left to right.
            float[] xs = drawScratch_xs;
            float[] ys = drawScratch_ys;
            for (int i = 0; i < nodes; i++) {
                float t = nodes == 1 ? 0.5f : (float) i / (nodes - 1);
                xs[i] = inner.left + PremiumUi.dp(getContext(), 26) + t * (inner.width() - PremiumUi.dp(getContext(), 52));
                ys[i] = h / 2f + (float) Math.sin(t * Math.PI * 1.15) * -PremiumUi.dp(getContext(), 30)
                        + (i % 2 == 0 ? PremiumUi.dp(getContext(), 10) : -PremiumUi.dp(getContext(), 6));
            }
            Path route = drawScratch_route; route.reset();
            route.moveTo(xs[0], ys[0]);
            for (int i = 1; i < nodes; i++) {
                float cx = (xs[i - 1] + xs[i]) / 2f;
                route.cubicTo(cx, ys[i - 1], cx, ys[i], xs[i], ys[i]);
            }
            paint.setColor(TrequoTheme.DIAGRAM_GOLD);
            paint.setStrokeWidth(Math.max(2f, PremiumUi.dp(getContext(), 2)));
            paint.setPathEffect(routeDash);
            canvas.drawPath(route, paint);
            paint.setPathEffect(null);
            // Nodes.
            paint.setTextAlign(Paint.Align.CENTER);
            for (int i = 0; i < nodes; i++) {
                boolean current = i == lit;
                float r = PremiumUi.dp(getContext(), current ? 17 : 13);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(current ? TrequoTheme.DIAGRAM_GOLD : PremiumUi.GROUND_90);
                canvas.drawCircle(xs[i], ys[i], r, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(1f, PremiumUi.dp(getContext(), 1)));
                paint.setColor(current ? TrequoTheme.DIAGRAM_GOLD : PremiumUi.CREAM_60);
                canvas.drawCircle(xs[i], ys[i], r, paint);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(current ? PremiumUi.ON_GOLD_DARK : PremiumUi.PITCH_TEXT);
                paint.setTextSize(PremiumUi.dp(getContext(), current ? 13 : 11));
                paint.setTypeface(EditorialUi.display(getContext()));
                Paint.FontMetrics fm = paint.getFontMetrics();
                canvas.drawText(String.format(Locale.ROOT, "%02d", i + 1), xs[i],
                        ys[i] - (fm.ascent + fm.descent) / 2f, paint);
            }
        }
    }
}
