package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

/**
 * Premium analytics presentation primitives for the Match Study, data-depth and Game Model surfaces
 * (2026-12-14). Presentation only: every value passed in is already computed and stored by the
 * analysis engines; nothing here invents a number, a source or a verdict.
 *
 * <p>Patterns borrowed from expensive tools, rendered with plain Views/Canvas to keep the native
 * architecture: provenance strip (Impect's digital glossary / StatsBomb attribution), sparkline
 * and small multiples (Stripe/Tableau), and tabular figures (all of them). Gold stays reserved for
 * one signal — the focus value or the best cell — never for decoration.
 */
final class PremiumAnalyticsUi {

    private PremiumAnalyticsUi() {
    }

    /** Existing EN/DE pattern (ShellWidgets.ui): German device language gets the German label. */
    private static String pick(String english, String german) {
        return "de".equals(Locale.getDefault().getLanguage()) ? german : english;
    }

    /** Spoken number without fake precision: 1.33 stays 1.33, 2.0 reads as 2. */
    private static String num(float v) {
        return v == Math.round(v)
                ? String.valueOf(Math.round(v))
                : String.format(Locale.getDefault(), "%.2f", v);
    }


    /** One provenance strip under a graphic: what it measures, where it came from, its n, and what
     *  it is NOT. Mirrors the glossary/attribution discipline of paid analytics tools. All four
     *  lines are caller-supplied from real data; empty parts are omitted, never invented. */
    static LinearLayout provenance(Context c, String definition, String source, String sample,
                                   String notThis) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, PremiumUi.dp(c, 6), 0, PremiumUi.dp(c, 6));
        if (definition != null && !definition.isEmpty()) {
            box.addView(caption(c, "MEASURES · " + definition.toUpperCase(Locale.ROOT)));
        }
        if (source != null && !source.isEmpty()) {
            box.addView(caption(c, "SOURCE · " + source));
        }
        if (sample != null && !sample.isEmpty()) {
            TextView n = caption(c, "SAMPLE · " + sample);
            PremiumUi.tabular(n);
            box.addView(n);
        }
        if (notThis != null && !notThis.isEmpty()) {
            TextView limit = caption(c, "NOT · " + notThis);
            limit.setTextColor(TrequoTheme.WARNING);
            box.addView(limit);
        }
        StringBuilder spoken = new StringBuilder();
        for (int i = 0; i < box.getChildCount(); i++) {
            if (i > 0) spoken.append(". ");
            spoken.append(((TextView) box.getChildAt(i)).getText());
        }
        box.setContentDescription(spoken.toString());
        return box;
    }

    /** A tiny trend line with no axes — shape at a glance. One muted stroke; the last point in
     *  gold is the only signal. Draws in one user-controlled moment (no looping). */
    static final class SparkView extends View {
        private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float[] values = new float[0];

        public SparkView(Context c) {
            super(c);
            line.setColor(TrequoTheme.TEXT_MUTED);
            line.setStrokeWidth(Math.max(2f, 2f * c.getResources().getDisplayMetrics().density));
            line.setStyle(Paint.Style.STROKE);
            dot.setColor(PremiumUi.GOLD);
            dot.setStyle(Paint.Style.FILL);
            setMinimumHeight(Math.round(40 * c.getResources().getDisplayMetrics().density));
        }

        void setValues(float[] v) {
            setValues(v, null);
        }

        /** Values plus the spoken shape. Fewer than two values is stated, never drawn as a trend. */
        void setValues(float[] v, String label) {
            this.values = v == null ? new float[0] : v;
            String head = (label == null || label.isEmpty() ? "" : label + ". ")
                    + pick("Trend line", "Verlaufslinie") + ": ";
            if (values.length == 0) {
                setContentDescription(head + pick(
                        "no values yet, so there is no trend to read",
                        "noch keine Werte, also kein Verlauf abzulesen"));
            } else if (values.length == 1) {
                setContentDescription(head + pick(
                        "one value, " + num(values[0]) + ". One value is not a trend yet",
                        "ein Wert, " + num(values[0]) + ". Ein Wert ist noch kein Verlauf"));
            } else {
                float min = Float.POSITIVE_INFINITY, max = Float.NEGATIVE_INFINITY;
                for (float x : values) { min = Math.min(min, x); max = Math.max(max, x); }
                setContentDescription(head + pick(
                        values.length + " values, first " + num(values[0])
                                + ", last " + num(values[values.length - 1])
                                + ", lowest " + num(min) + ", highest " + num(max),
                        values.length + " Werte, erster " + num(values[0])
                                + ", letzter " + num(values[values.length - 1])
                                + ", niedrigster " + num(min) + ", höchster " + num(max)));
            }
            invalidate();
        }

        /** Gold marks only the focus/strongest panel; other last points stay muted. */
        void setFocus(boolean focus) {
            dot.setColor(focus ? PremiumUi.GOLD : TrequoTheme.TEXT_MUTED);
            invalidate();
        }

    private final Path drawScratch_p = new Path();  // C-16: hoisted out of onDraw (solve-partials 2026-12-22)
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (values.length == 0) return; // nothing stored: draw nothing, the label says so
            if (values.length == 1) {
                // One honest point at centre height; no invented line through it.
                canvas.drawCircle(getWidth() / 2f, getHeight() / 2f,
                        3f * getResources().getDisplayMetrics().density, dot);
                return;
            }
            float min = Float.POSITIVE_INFINITY, max = Float.NEGATIVE_INFINITY;
            for (float v : values) { min = Math.min(min, v); max = Math.max(max, v); }
            float span = max - min;
            if (span <= 0f) span = 1f;
            float pad = getPaddingLeft();
            float w = getWidth() - pad - getPaddingRight();
            float h = getHeight() - getPaddingTop() - getPaddingBottom();
            Path p = drawScratch_p; p.reset();
            float lastX = pad, lastY = getPaddingTop() + h;
            for (int i = 0; i < values.length; i++) {
                float x = pad + (w * i) / (values.length - 1);
                float y = getPaddingTop() + h - ((values[i] - min) / span) * h;
                if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
                lastX = x; lastY = y;
            }
            canvas.drawPath(p, line);
            canvas.drawCircle(lastX, lastY,
                    3f * getResources().getDisplayMetrics().density, dot);
        }
    }

    /** A row of value-encoded cells (heat strip) — a proportion compressed into a shape.
     *  The fill alpha is the share; the gold stroke marks only the focus cell. */
    static LinearLayout heatStrip(Context c, float[] shares, int focusIndex) {
        return heatStrip(c, shares, focusIndex, null);
    }

    /** As above, with a name per cell so TalkBack reads what each share belongs to. */
    static LinearLayout heatStrip(Context c, float[] shares, int focusIndex, String[] labels) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        int cellH = PremiumUi.dp(c, 10);
        for (int i = 0; i < shares.length; i++) {
            View cell = new View(c);
            float share = PremiumUi.clampShare(shares[i]);
            android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
            // Coach's Notebook: sienna accent on paper, alpha = the share. No Royal Purple gold.
            int sienna = PremiumUi.GOLD;
            g.setColor(Color.argb(Math.round(40 + 215 * share),
                    Color.red(sienna), Color.green(sienna), Color.blue(sienna)));
            g.setCornerRadius(PremiumUi.dp(c, 3));
            if (i == focusIndex) g.setStroke(Math.max(1, PremiumUi.dp(c, 1)), PremiumUi.GOLD);
            cell.setBackground(g);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, cellH, 1f);
            lp.leftMargin = i > 0 ? PremiumUi.dp(c, 3) : 0;
            row.addView(cell, lp);
        }
        if (shares.length == 0) {
            row.setContentDescription(pick("Heat strip: no cells, nothing to read yet",
                    "Wärmestreifen: keine Zellen, noch nichts abzulesen"));
            return row;
        }
        StringBuilder spoken = new StringBuilder(pick("Heat strip", "Wärmestreifen"));
        for (int i = 0; i < shares.length; i++) {
            String name = labels != null && i < labels.length && labels[i] != null && !labels[i].isEmpty()
                    ? labels[i] : pick("cell ", "Zelle ") + (i + 1);
            spoken.append(i == 0 ? ": " : ", ").append(name).append(' ')
                    .append(Math.round(PremiumUi.clampShare(shares[i]) * 100))
                    .append(pick(" percent", " Prozent"));
            if (i == focusIndex) spoken.append(pick(" (focus)", " (Fokus)"));
        }
        row.setContentDescription(spoken.toString());
        return row;
    }

    /** Small multiples: the same spark shape for 2–4 entities on one shared scale. One kicker
     *  per panel; gold only on the strongest panel. */
    static LinearLayout smallMultiples(Context c, String[] labels, float[][] series, int best) {
        LinearLayout wrap = new LinearLayout(c);
        wrap.setOrientation(LinearLayout.VERTICAL);
        float min = Float.POSITIVE_INFINITY, max = Float.NEGATIVE_INFINITY;
        for (float[] s : series) if (s != null) for (float v : s) { min = Math.min(min, v); max = Math.max(max, v); }
        float lo = min, hi = max;
        int panels = Math.min(labels.length, series.length);
        StringBuilder spoken = new StringBuilder();
        for (int i = 0; i < panels; i++) {
            wrap.addView(PremiumUi.kicker(c, labels[i]));
            float[] raw = series[i] == null ? new float[0] : series[i];
            float[] scaled = new float[raw.length];
            for (int j = 0; j < scaled.length; j++) {
                scaled[j] = hi - lo <= 0f ? 0.5f : (raw[j] - lo) / (hi - lo);
            }
            SparkView spark = new SparkView(c);
            // Spoken values are the raw series, not the shared-scale drawing coordinates.
            spark.setValues(raw, labels[i]);
            spark.setFocus(i == best);
            // The line itself is scaled for shape; keep the drawing on the shared scale.
            spark.values = scaled;
            wrap.addView(spark, new LinearLayout.LayoutParams(-1, PremiumUi.dp(c, 48)));
            if (raw.length < 2) {
                wrap.addView(caption(c, pick(
                        "Not enough values for a trend yet (n=" + raw.length + ")",
                        "Noch nicht genug Werte für einen Verlauf (n=" + raw.length + ")")));
            }
            if (spoken.length() > 0) spoken.append(". ");
            spoken.append(spark.getContentDescription());
        }
        wrap.setContentDescription(spoken.toString());
        return wrap;
    }

    /** One labelled evidence line: observation / hypothesis / decision / test.
     *  The label is the kicker; the value is body text. No verdict is added. */
    static LinearLayout evidenceLine(Context c, String kind, String text) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.VERTICAL);
        row.addView(PremiumUi.kicker(c, kind.toUpperCase(Locale.ROOT)));
        TextView v = TrequoUi.text(c, text, PremiumUi.BODY_SP, TrequoTheme.TEXT_SECONDARY, false);
        row.addView(v);
        return row;
    }

    private static TextView caption(Context c, String s) {
        TextView t = TrequoUi.text(c, s, TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
        t.setPadding(0, PremiumUi.dp(c, 2), 0, 0);
        return t;
    }
}
