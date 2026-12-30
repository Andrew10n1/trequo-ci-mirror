package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

/**
 * R6 part C stage (12 Dec 2026) — shared broadcast/editorial components for the
 * season archive, cross-match trends and the two matchday trainers (team talk,
 * substitutions), rebuilt from zero on the R4 {@link PremiumUi} foundation.
 * PremiumUi is used, never duplicated: tokens, masthead rhythm, score bug,
 * momentum/share maths and evidence dots come from there.
 *
 * <p>Design law: trophy-room numerals and a timeline spine for the archive;
 * a dots-only broadcast chart for trends (never a line, never a slope — the
 * small-n rule in {@link TrendReading} is drawn, not just stated); dressing-room
 * / touchline theatre for the trainers (score bug + minute, shirt-disc option
 * plates, consequence bars). Prose lives in drawers; honesty labels stay
 * visible beside the graphic they qualify. Motion is entrance/commit only and
 * is skipped entirely under reduced motion.
 */
final class ArchiveTrainerStage {

    private ArchiveTrainerStage() {
    }

    // ---- Pure helpers (unit-tested; graphics never overflow or lie) ----

    /** Share of the larger side, for consequence/value bars. NaN/negatives read 0. */
    static float shareOf(double value, double max) {
        if (Double.isNaN(value) || Double.isNaN(max) || max <= 0 || value <= 0) return 0f;
        return PremiumUi.clampShare((float) (value / max));
    }

    /** Two-sided share: left value against left+right. Level/empty reads even. */
    static float duelShare(double left, double right) {
        double l = Double.isNaN(left) ? 0 : Math.max(0, left);
        double r = Double.isNaN(right) ? 0 : Math.max(0, right);
        if (l + r <= 0) return 0.5f;
        return PremiumUi.clampShare((float) (l / (l + r)));
    }

    /**
     * Normalised dot height in [0,1] for the trends chart. A flat series sits
     * mid-chart — dots only, so a flat chart must not invent a slope.
     */
    static float dotHeight(double value, double min, double max) {
        if (Double.isNaN(value) || Double.isNaN(min) || Double.isNaN(max) || max <= min) return 0.5f;
        return PremiumUi.clampShare((float) ((value - min) / (max - min)));
    }

    /** Result pip for a scoreline: 'W', 'D' or 'L' from our goals. */
    static char resultKind(int goalsUs, int goalsThem) {
        if (goalsUs > goalsThem) return 'W';
        if (goalsUs < goalsThem) return 'L';
        return 'D';
    }

    /** Pips drawn for a W/D/L count, capped so a long record stays a graphic. */
    static int pipCount(int count) {
        return Math.max(0, Math.min(10, count));
    }

    /** Minute as a share of 90 for the touchline clock strip, clamped. */
    static float minuteShare(int minute) {
        return PremiumUi.clampShare(minute / 90f);
    }

    // ---- Primitives ----

    static GradientDrawable plate(Context c, int fill, int radiusDp, int stroke, int strokeDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(PremiumUi.dp(c, radiusDp));
        if (stroke != 0) g.setStroke(Math.max(1, PremiumUi.dp(c, strokeDp)), stroke);
        return g;
    }

    static TextView text(Context c, String s, float sp, int color, boolean bold) {
        return TrequoUi.text(c, s, sp, color, bold);
    }

    /** Serif display text at a PremiumUi scale step. */
    static TextView display(Context c, String s, float sp, int color) {
        TextView t = text(c, s, sp, color, true);
        t.setTypeface(EditorialUi.display(c));
        t.setLineSpacing(0, 0.95f);
        return t;
    }

    /** Caption prose, rationed: one block, secondary colour, never a wall. */
    static TextView caption(Context c, String s) {
        return text(c, s, PremiumUi.BODY_SP - 2f, TrequoTheme.TEXT_SECONDARY, false);
    }

    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static LinearLayout.LayoutParams matchWrap(int topDp, Context c) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = PremiumUi.dp(c, topDp);
        return p;
    }

    /** Deep broadcast plate with page padding; the theatre surface. */
    static LinearLayout theatre(Context c, int stroke) {
        LinearLayout box = column(c);
        box.setBackground(plate(c, PremiumUi.DEEP, PremiumUi.RADIUS_DP,
                stroke == 0 ? PremiumUi.HAIRLINE : stroke, stroke == 0 ? 1 : 2));
        int p = PremiumUi.dp(c, PremiumUi.PAGE_PAD_DP);
        box.setPadding(p, PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP), p, PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP));
        return box;
    }

    /** Raised plate for option/issue rows. */
    static LinearLayout raisedPlate(Context c, boolean selected) {
        LinearLayout box = column(c);
        applyOption(c, box, selected);
        int p = PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP);
        box.setPadding(p, p, p, p);
        return box;
    }

    /** Selected option = raised surface + 2dp gold border; rest = surface + hairline. */
    static void applyOption(Context c, View row, boolean selected) {
        row.setBackground(plate(c,
                selected ? PremiumUi.RAISED : TrequoTheme.SURFACE,
                PremiumUi.RADIUS_DP,
                selected ? PremiumUi.GOLD : PremiumUi.HAIRLINE,
                selected ? 2 : 1));
        row.setSelected(selected);
    }

    /** Entrance: fade/rise, staggered, capped. Reduced motion = already there. */
    static void entrance(View v, int index) {
        if (v == null || TrequoTheme.reduceMotion(v.getContext())) return;
        v.setAlpha(0f);
        v.setTranslationY(PremiumUi.dp(v.getContext(), 18));
        v.animate().alpha(1f).translationY(0f)
                .setStartDelay(SessionMotion.staggerDelayMs(index))
                .setDuration(TrequoTheme.MOTION_CARD_MS).setInterpolator(SessionMotion.interpolator())
                .start();
    }

    /** Ghost trophy-room numeral behind a hero title (year, minute, verdict). */
    static FrameLayout ghostHero(Context c, String ghost, LinearLayout content) {
        FrameLayout frame = new FrameLayout(c);
        frame.setBackground(plate(c, PremiumUi.DEEP, PremiumUi.RADIUS_DP, PremiumUi.HAIRLINE, 1));
        TextView g = display(c, ghost == null ? "" : ghost, 88f, PremiumUi.HAIRLINE);
        g.setAlpha(0.55f);
        g.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        g.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams gp = new FrameLayout.LayoutParams(-2, -2,
                Gravity.END | Gravity.CENTER_VERTICAL);
        gp.rightMargin = PremiumUi.dp(c, 8);
        frame.addView(g, gp);
        int p = PremiumUi.dp(c, PremiumUi.PAGE_PAD_DP);
        content.setPadding(p, PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP), p, PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP));
        frame.addView(content, new FrameLayout.LayoutParams(-1, -2));
        return frame;
    }

    /** Empty state as a quiet plate: ghost dash, headline, one caption. */
    static LinearLayout emptyPlate(Context c, String title, String detail) {
        LinearLayout box = theatre(c, 0);
        box.addView(display(c, "—", PremiumUi.NUMERAL_SP, PremiumUi.GOLD));
        TextView t = display(c, title, PremiumUi.TITLE_SP, TrequoTheme.TEXT);
        box.addView(t, matchWrap(6, c));
        if (detail != null && !detail.isEmpty()) box.addView(caption(c, detail), matchWrap(6, c));
        box.setContentDescription(title + (detail == null || detail.isEmpty() ? "" : ". " + detail));
        return box;
    }

    /**
     * Prose drawer: 56dp header (title + chevron), content on tap. The header
     * carries the expanded/collapsed state in its content description, matching
     * the app fold convention. Returns the content column to fill.
     */
    static LinearLayout drawer(Context c, LinearLayout parent, String title, boolean defaultOpen) {
        LinearLayout shell = column(c);
        shell.setBackground(plate(c, TrequoTheme.SURFACE, PremiumUi.RADIUS_DP, PremiumUi.HAIRLINE, 1));
        int p = PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP);
        shell.setPadding(p, PremiumUi.dp(c, 6), p, PremiumUi.dp(c, 6));
        final boolean[] open = {defaultOpen};
        final TextView head = text(c, "", PremiumUi.BODY_SP, TrequoTheme.TEXT, true);
        head.setMinHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setClickable(true);
        TrequoA11y.buttonRole(head);
        head.setFocusable(true);
        final LinearLayout content = column(c);
        content.setPadding(0, 0, 0, PremiumUi.dp(c, 10));
        Runnable apply = () -> {
            head.setText(head.getContext().getString(R.string.ui_disclosure_label,
                    open[0] ? "▾" : "▸", title));
            head.setContentDescription(head.getContext().getString(open[0] ? R.string.ui_expanded_cd
                    : R.string.ui_collapsed_cd, title));
            content.setVisibility(open[0] ? View.VISIBLE : View.GONE);
        };
        apply.run();
        head.setOnClickListener(v -> {
            open[0] = !open[0];
            apply.run();
        });
        shell.addView(head, new LinearLayout.LayoutParams(-1, -2));
        shell.addView(content, new LinearLayout.LayoutParams(-1, -2));
        parent.addView(shell, matchWrap(12, c));
        return content;
    }

    /** Shirt-number disc: gold ring, serif numeral. The team-sheet mark. */
    static TextView shirtDisc(Context c, String number, boolean selected, boolean disabled) {
        TextView disc = display(c, number == null ? "" : number, PremiumUi.TITLE_SP,
                disabled ? TrequoTheme.TEXT_MUTED : PremiumUi.GOLD);
        disc.setGravity(Gravity.CENTER);
        GradientDrawable ring = new GradientDrawable();
        ring.setShape(GradientDrawable.OVAL);
        ring.setColor(selected ? PremiumUi.RAISED : PremiumUi.DEEP);
        ring.setStroke(Math.max(1, PremiumUi.dp(c, selected ? 2 : 1)),
                disabled ? PremiumUi.HAIRLINE : PremiumUi.GOLD);
        disc.setBackground(ring);
        int size = PremiumUi.dp(c, PremiumUi.TOUCH_DP);
        disc.setLayoutParams(new LinearLayout.LayoutParams(size, size));
        disc.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return disc;
    }

    /**
     * Consequence bar: one label, gold left share against hairline right share,
     * value numerals at both ends. What followed, as a graphic — the sentence
     * that qualifies it stays as the caption underneath, supplied by the caller.
     */
    static LinearLayout consequenceBar(Context c, String label, String leftLabel, double left,
                                       String rightLabel, double right,
                                       String leftValue, String rightValue) {
        LinearLayout box = column(c);
        if (label != null && !label.isEmpty()) box.addView(PremiumUi.kicker(c, label));
        LinearLayout ends = new LinearLayout(c);
        ends.setOrientation(LinearLayout.HORIZONTAL);
        ends.setGravity(Gravity.CENTER_VERTICAL);
        TextView lv = display(c, leftValue, PremiumUi.TITLE_SP, PremiumUi.GOLD);
        TextView ll = text(c, leftLabel, PremiumUi.LABEL_SP, TrequoTheme.TEXT_MUTED, true);
        ll.setLetterSpacing(PremiumUi.LABEL_TRACKING);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(0, -2, 1f);
        llp.leftMargin = PremiumUi.dp(c, 8);
        TextView rl = text(c, rightLabel, PremiumUi.LABEL_SP, TrequoTheme.TEXT_MUTED, true);
        rl.setLetterSpacing(PremiumUi.LABEL_TRACKING);
        rl.setGravity(Gravity.END);
        TextView rv = display(c, rightValue, PremiumUi.TITLE_SP, TrequoTheme.TEXT);
        LinearLayout.LayoutParams rvp = new LinearLayout.LayoutParams(-2, -2);
        rvp.leftMargin = PremiumUi.dp(c, 8);
        ends.addView(lv);
        ends.addView(ll, llp);
        ends.addView(rl, new LinearLayout.LayoutParams(0, -2, 1f));
        ends.addView(rv, rvp);
        box.addView(ends, matchWrap(6, c));
        box.addView(PremiumUi.momentumBar(c, duelShare(left, right), null), matchWrap(8, c));
        box.setContentDescription((label == null ? "" : label + ". ")
                + leftLabel + " " + leftValue + ", " + rightLabel + " " + rightValue);
        return box;
    }

    /** Single value bar (trends rows, shot xG): gold fill against hairline track. */
    static LinearLayout valueBar(Context c, float share, boolean best) {
        LinearLayout bar = new LinearLayout(c);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        View fill = new View(c);
        fill.setBackground(plate(c, best ? PremiumUi.GOLD : TrequoTheme.TEXT_SECONDARY,
                PremiumUi.RADIUS_SMALL_DP, 0, 0));
        View track = new View(c);
        track.setBackground(plate(c, PremiumUi.HAIRLINE, PremiumUi.RADIUS_SMALL_DP, 0, 0));
        float s = PremiumUi.clampShare(share);
        bar.addView(fill, new LinearLayout.LayoutParams(0, PremiumUi.dp(c, 8), Math.max(0.02f, s)));
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, PremiumUi.dp(c, 8), Math.max(0.02f, 1f - s));
        tp.leftMargin = PremiumUi.dp(c, 3);
        bar.addView(track, tp);
        return bar;
    }

    /** W/D/L pips: gold wins, hollow draws, rose losses. Numerals stay beside them. */
    static LinearLayout wdlPips(Context c, int wins, int draws, int losses) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        addPips(c, row, pipCount(wins), PremiumUi.GOLD, true);
        addPips(c, row, pipCount(draws), TrequoTheme.TEXT_MUTED, false);
        addPips(c, row, pipCount(losses), TrequoTheme.ERROR, true);
        row.setContentDescription(String.format(Locale.ROOT, "W%d D%d L%d", wins, draws, losses));
        return row;
    }

    private static void addPips(Context c, LinearLayout row, int count, int color, boolean filled) {
        for (int i = 0; i < count; i++) {
            View pip = new View(c);
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(filled ? color : PremiumUi.TRANSPARENT);
            g.setStroke(Math.max(1, PremiumUi.dp(c, 1)), color);
            pip.setBackground(g);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(PremiumUi.dp(c, 10), PremiumUi.dp(c, 10));
            if (row.getChildCount() > 0) p.leftMargin = PremiumUi.dp(c, 5);
            row.addView(pip, p);
        }
    }

    /** Touchline clock strip: gold elapsed share of 90, minute numeral at the end. */
    static LinearLayout clockStrip(Context c, int minute) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout bar = valueBar(c, minuteShare(minute), true);
        row.addView(bar, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView m = display(c, minute + "′", PremiumUi.TITLE_SP, PremiumUi.GOLD);
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(-2, -2);
        mp.leftMargin = PremiumUi.dp(c, 12);
        row.addView(m, mp);
        row.setContentDescription(minute + " minutes");
        return row;
    }

    /**
     * Broadcast dot chart: one dot per match on a deep plate with pitch-green
     * gridlines. Dots only — no connecting line at any count (small-n rule).
     * The best value is a larger gold ring; the rest are cream dots.
     */
    static View dotChart(Context c, double[] values, int bestIndex, String contentDescription) {
        DotChart chart = new DotChart(c, values == null ? new double[0] : values, bestIndex);
        chart.setLayoutParams(new LinearLayout.LayoutParams(-1, PremiumUi.dp(c, 150)));
        chart.setContentDescription(contentDescription);
        return chart;
    }

    private static final class DotChart extends View {
        private final double[] values;
        private final int bestIndex;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        DotChart(Context c, double[] values, int bestIndex) {
            super(c);
            this.values = values;
            this.bestIndex = bestIndex;
            setBackground(plate(c, PremiumUi.DEEP, PremiumUi.RADIUS_DP, PremiumUi.HAIRLINE, 1));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;
            float padX = PremiumUi.dp(getContext(), 28);
            float padTop = PremiumUi.dp(getContext(), 24);
            float padBottom = PremiumUi.dp(getContext(), 24);
            // Pitch gridlines: quarters, quiet green on deep purple.
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1f, PremiumUi.dp(getContext(), 1) / 2f));
            paint.setColor(TrequoTheme.PITCH_B);
            paint.setAlpha(90);
            for (int i = 0; i <= 4; i++) {
                float y = padTop + (h - padTop - padBottom) * i / 4f;
                canvas.drawLine(padX, y, w - padX, y, paint);
            }
            paint.setAlpha(255);
            if (values.length == 0) return;
            double min = Double.POSITIVE_INFINITY;
            double max = Double.NEGATIVE_INFINITY;
            for (double v : values) {
                min = Math.min(min, v);
                max = Math.max(max, v);
            }
            float spanX = w - padX * 2;
            for (int i = 0; i < values.length; i++) {
                float x = values.length == 1 ? w / 2f : padX + spanX * i / (values.length - 1f);
                float y = h - padBottom - dotHeight(values[i], min, max) * (h - padTop - padBottom);
                boolean best = i == bestIndex;
                float r = PremiumUi.dp(getContext(), best ? 9 : 6);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(best ? PremiumUi.GOLD : TrequoTheme.TEXT);
                canvas.drawCircle(x, y, r, paint);
                if (best) {
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(PremiumUi.dp(getContext(), 2));
                    paint.setColor(PremiumUi.GOLD);
                    canvas.drawCircle(x, y, r + PremiumUi.dp(getContext(), 5), paint);
                }
            }
        }
    }
}
