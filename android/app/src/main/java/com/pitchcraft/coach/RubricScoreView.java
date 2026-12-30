package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/**
 * Lane E (UI/UX transformation, 3 Dec 2026): the one scoring system, set as elegant figures.
 *
 * Editorial direction (owner, 3 Dec 2026): the rubric is read like figures in a magazine.
 *
 * Icon-first (owner, 3 Dec 2026): the score is a mark, not a sentence. Each axis carries its chalk
 * glyph (arrow / target / eye / loop — see {@link CoachMarks}) and its score is chalk discs: N
 * filled discs in a row of 10. The numeral stays as a small caption beside the discs, for precision
 * and for screen readers. The discs count up when the row appears — the debrief's numbers arrive
 * alive (owner: more life, 3 Dec 2026).
 *
 * The four practice-rubric axes — application, specificity, evidence, reflection — are the single
 * scoring system across the Decision Trainer, the assessed-practice rubric, the competency radar and
 * the portfolio. Every score here is an average of stored {@link AssessmentHistory} entries, each of
 * which is itself an AI estimate made at the time of the attempt, never a validated measure; the view
 * says so. No score is invented: with no stored entries the view says there is nothing to average.
 *
 * T4 (dark-purple redesign, 4 Dec 2026; re-tokened to dark violet paper, 15 Dec 2026): the rubric as an FM player-ratings table — one scoring
 * system throughout, ratings 1–10 as violet serif numerals ({@link TrequoTheme#accent()}; the
 * default accent is violet #B896FF on paper), thin hairline rules (the {@link TrequoTheme#BORDER}
 * token, via {@link AnalyseHubArt#rule}), zebra rows on the raised surface. The chalk discs stay as
 * the figure beside the numeral. No scoring computation changed: {@link #average} and
 * {@link #summaryLine} are byte-identical to Lane E.
 *
 * 10/10 polish (4 Dec 2026): the header is a ruled table header — "RUBRIC · 0–10" with a thin
 * rule beneath it, like the FM data table's header — and the AI-estimate disclaimer is stated
 * once, in the summary, not twice; every row shares one padding so the table's edges run
 * straight; the numerals are large (22sp) serif gold; the axis glyph has air before its label.
 * No scoring computation changed.
 */
// Programmatic-only view (this app inflates no XML layouts); the required-data constructor is the
// only entry point, so a tools constructor would need invented data.
@android.annotation.SuppressLint("ViewConstructor")
final class RubricScoreView extends LinearLayout {
    /** The four rubric axes, in the order the assessor returns them. Shared with the portfolio self-audit. */
    static final String[] AXES = {"application", "specificity", "evidence", "reflection"};
    static final String[] AXIS_LABELS = {"Application", "Specificity", "Evidence", "Reflection"};
    static final int SCALE = 10;

    /** Averages across stored entries, plus how many attempts they come from. Pure logic. */
    static final class Averages {
        final double[] mean = new double[AXES.length];
        int attempts;
        boolean hasScores;
    }

    /** Average each axis across entries that carry scores. Entries without scores are skipped, not zeroed. */
    static Averages average(List<AssessmentHistory.Entry> entries) {
        Averages out = new Averages();
        if (entries == null) return out;
        double[] sum = new double[AXES.length];
        int[] n = new int[AXES.length];
        for (AssessmentHistory.Entry e : entries) {
            if (e == null || !e.hasScores) continue;
            out.attempts++;
            double[] values = {e.application, e.specificity, e.evidence, e.reflection};
            for (int i = 0; i < AXES.length; i++) {
                sum[i] += Math.max(0, Math.min(SCALE, values[i]));
                n[i]++;
            }
        }
        for (int i = 0; i < AXES.length; i++) {
            out.mean[i] = n[i] == 0 ? 0 : sum[i] / n[i];
            if (n[i] > 0) out.hasScores = true;
        }
        return out;
    }

    /** One-line plain-language summary, from stored entries only. */
    static String summaryLine(Averages averages) {
        if (averages == null || !averages.hasScores) {
            return "No assessed practice scored yet. Finish an assessed practice task and the rubric appears here.";
        }
        int weakest = 0;
        for (int i = 1; i < AXES.length; i++) if (averages.mean[i] < averages.mean[weakest]) weakest = i;
        return "Across " + averages.attempts + " assessed attempt" + (averages.attempts == 1 ? "" : "s")
                + ", the lowest axis is " + AXIS_LABELS[weakest] + " at " + format(averages.mean[weakest])
                + " of 10. Every score is an AI estimate from the attempt, not a validated measure.";
    }

    private final Averages averages;

    private RubricScoreView(Context c, Averages averages) {
        super(c);
        this.averages = averages == null ? new Averages() : averages;
        setOrientation(LinearLayout.VERTICAL);
        setTag("rubric-score-view");
        if (!this.averages.hasScores) {
            addView(TrequoUi.headingText(c, "No rubric scores yet",
                    TrequoTheme.TEXT_HEADING, TrequoTheme.TEXT));
            addView(TrequoUi.text(c, summaryLine(this.averages),
                    TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_MUTED, false));
            setContentDescription(summaryLine(this.averages));
            return;
        }
        // Ruled table header: the scale, then a thin rule — the table starts below it. The
        // AI-estimate disclaimer is stated once, in the summary below the rows, not here as well.
        TextView header = TrequoUi.headingText(c, "RUBRIC · 0–10",
                TrequoTheme.TEXT_LABEL, TrequoTheme.TEXT_MUTED);
        addView(header);
        View headRule = AnalyseHubArt.rule(c);
        LinearLayout.LayoutParams hrp = new LinearLayout.LayoutParams(-1, -2);
        hrp.topMargin = TrequoTheme.space(c, 1);
        hrp.bottomMargin = TrequoTheme.space(c, 1);
        addView(headRule, hrp);
        for (int i = 0; i < AXES.length; i++) addView(axisRow(c, i));
        TextView summary = TrequoUi.text(c, summaryLine(this.averages),
                TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
        sp.topMargin = TrequoTheme.space(c, 3);
        addView(summary, sp);
        StringBuilder spoken = new StringBuilder("Rubric averages. ");
        for (int i = 0; i < AXES.length; i++) {
            spoken.append(AXIS_LABELS[i]).append(" ").append(format(this.averages.mean[i])).append(" of 10. ");
        }
        spoken.append(summaryLine(this.averages));
        setContentDescription(spoken.toString());
    }

    /** Build the view from stored assessment history. Callers pass what {@link AssessmentHistory} already collected. */
    static RubricScoreView view(Context c, List<AssessmentHistory.Entry> entries) {
        return new RubricScoreView(c, average(entries));
    }

    /** One axis as a ratings-table row (T4): chalk glyph, violet serif numeral, score discs as the
     * figure, thin paper rule underneath. Odd rows carry the raised surface — zebra rows, so the
     * table reads like an FM player-ratings page. */
    private LinearLayout axisRow(Context c, int axis) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
        row.setLayoutParams(rp);
        // One padding for every row — zebra only changes the background. Padding only the odd
        // rows left the glyphs, labels and numerals on a ragged edge, and the old 12dp top
        // margin on every row doubled the separation the rules already give.
        int pad = TrequoTheme.space(c, 2);
        row.setPadding(pad, pad, pad, pad);
        if (axis % 2 == 1) {
            row.setBackgroundColor(TrequoTheme.SURFACE_RAISED);
        }
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(-2, -2);
        gp.rightMargin = TrequoTheme.space(c, 2);
        row.addView(new AxisGlyphView(c, axis), gp);
        LinearLayout copy = new LinearLayout(c);
        copy.setOrientation(LinearLayout.VERTICAL);
        TextView label = TrequoUi.text(c, AXIS_LABELS[axis].toUpperCase(java.util.Locale.ROOT),
                TrequoTheme.TEXT_LABEL, TrequoTheme.TEXT_MUTED, true);
        label.setLetterSpacing(0.12f);
        copy.addView(label);
        LinearLayout discs = new LinearLayout(c);
        discs.setOrientation(LinearLayout.HORIZONTAL);
        discs.setGravity(Gravity.CENTER_VERTICAL);
        discs.addView(new ScoreDiscsView(c, averages.mean[axis], SCALE));
        // The rating as a large gold numeral: the number is the rating, the discs are the figure.
        TextView numeral = TrequoUi.text(c, format(averages.mean[axis]),
                TrequoTheme.TEXT_TITLE, TrequoTheme.accent(), true);
        numeral.setTypeface(TrequoType.display(c));
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(-2, -2);
        np.leftMargin = TrequoTheme.space(c, 2);
        discs.addView(numeral, np);
        discs.addView(TrequoUi.text(c, "/ 10", TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
        copy.addView(discs);
        row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1f));
        TrequoA11y.group(row, AXIS_LABELS[axis] + ": " + format(averages.mean[axis]) + " of 10.");
        LinearLayout wrap = new LinearLayout(c);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.addView(row);
        wrap.addView(AnalyseHubArt.rule(c));
        return wrap;
    }

    /** The axis glyph, drawn in chalk. See {@link CoachMarks#drawAxisMark}. */
    private static final class AxisGlyphView extends View {
        private final int axis;
        private final Paint chalk = new Paint(Paint.ANTI_ALIAS_FLAG);

        AxisGlyphView(Context c, int axis) {
            super(c);
            this.axis = axis;
            chalk.setStyle(Paint.Style.STROKE);
            chalk.setColor(TrequoTheme.TEXT);
            chalk.setStrokeWidth(Math.max(2f, c.getResources().getDisplayMetrics().density * 1.5f));
            chalk.setStrokeCap(Paint.Cap.ROUND);
            setContentDescription(AXIS_LABELS[axis]);
        }

        @Override protected void onMeasure(int w, int h) {
            int size = Math.round(28 * getResources().getDisplayMetrics().density);
            setMeasuredDimension(size, size);
        }

        @Override protected void onDraw(Canvas cv) {
            super.onDraw(cv);
            float r = Math.min(getWidth(), getHeight()) * 0.38f;
            CoachMarks.drawAxisMark(cv, getWidth() / 2f, getHeight() / 2f, r, axis, chalk);
        }
    }

    /** N filled chalk discs in a row of total; the fill counts up over ~600 ms when the view appears. */
    private static final class ScoreDiscsView extends View {
        private final int total;
        private final int target;
        private int shown = 0;
        private final Paint filled = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint empty = new Paint(Paint.ANTI_ALIAS_FLAG);

        ScoreDiscsView(Context c, double score, int total) {
            super(c);
            this.total = total;
            this.target = Math.max(0, Math.min(total, (int) Math.round(score)));
            filled.setStyle(Paint.Style.FILL);
            filled.setColor(TrequoTheme.accent());
            empty.setStyle(Paint.Style.STROKE);
            empty.setColor(TrequoTheme.BORDER);
            empty.setStrokeWidth(Math.max(1f, c.getResources().getDisplayMetrics().density));
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            // Audit item 5 (10 Dec 2026): reduced motion shows the final count
            // at once — the count-up is decoration, the number is the content.
            if (TrequoTheme.reduceMotion(getContext())) {
                shown = target;
                invalidate();
                return;
            }
            // Count up: the debrief's numbers arrive alive. A second attach restarts from zero; harmless.
            android.animation.ValueAnimator anim = android.animation.ValueAnimator.ofInt(0, target);
            anim.setDuration(MotionTokens.PULSE_MS);
            anim.addUpdateListener(a -> {
                shown = (int) a.getAnimatedValue();
                invalidate();
            });
            anim.start();
        }

        @Override protected void onMeasure(int w, int h) {
            float d = getResources().getDisplayMetrics().density;
            float r = 4f * d;
            float gap = 3f * d;
            setMeasuredDimension(Math.round(total * 2 * r + (total - 1) * gap), Math.round(2 * r + 4 * d));
        }

        @Override protected void onDraw(Canvas cv) {
            super.onDraw(cv);
            float d = getResources().getDisplayMetrics().density;
            float r = 4f * d;
            float gap = 3f * d;
            CoachMarks.drawDiscs(cv, 0, getHeight() / 2f, r, gap, shown, total, filled, empty);
        }
    }

    static String format(double value) {
        return value == Math.rint(value) ? String.valueOf((int) value)
                : String.format(java.util.Locale.ROOT, "%.1f", value);
    }
}
