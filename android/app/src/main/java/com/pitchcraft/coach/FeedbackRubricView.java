package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/**
 * The rubric score as a picture, not a paragraph (Lane C, 3 Dec 2026). A four-axis radar in the
 * same drawing language as CompetencyRadarView: three grid rings, accent fill at 0.20 alpha,
 * accent edge and dots, muted 11sp axis labels, density-scaled. The four axes are observation
 * (top), interpretation (right), falsification (bottom) and principle (left); each axis runs
 * 0-10, so the shape IS the score — the user sees at a glance which axis is strong and which is
 * weak. Each axis carries a short label (the axis name plus the rubric's one-line note, cut to
 * a short label, never a paragraph) and no drawn numerals; the numeric scores live in the
 * content description for accessibility.
 *
 * This view is deliberately NOT the competency radar. CompetencyRadarView plots evidence
 * coverage from stored fields and its caption says the radius is not a score. Here the radius
 * IS the 0-10 rubric score, and the content description and caption say so. The two radars must
 * never be confused: a rubric shape must never be read as competency coverage, and a coverage
 * shape must never be read as a score.
 */
// Programmatic-only view (this app inflates no XML layouts); the required-data constructor is the
// only entry point, so a tools constructor would need invented data.
@android.annotation.SuppressLint("ViewConstructor")
final class FeedbackRubricView extends View {
    /** Short axis labels, clockwise from the top. */
    static final String[] AXIS_LABELS = {"Observe", "Interpret", "Test", "Principle"};
    static final String[] AXIS_LABELS_DE = {"Beobachten", "Deuten", "Testen", "Prinzip"};
    /** Caption to place above the view, in the ProfileHub radar-caption style. */
    static final String CAPTION = "FEEDBACK RUBRIC · EACH AXIS 0–10, SHAPE IS THE SCORE";
    static final String CAPTION_DE = "RÜCKMELDUNGS-RUBRIK · JEDE ACHSE 0–10, FORM IST DIE WERTUNG";

    static boolean german() {
        return "de".equals(java.util.Locale.getDefault().getLanguage());
    }

    static String captionFor(boolean german) {
        return german ? CAPTION_DE : CAPTION;
    }

    static String[] axisLabels(boolean german) {
        return german ? AXIS_LABELS_DE : AXIS_LABELS;
    }
    private static final int MAX_NOTE_CHARS = 30;

    private final FeedbackRubric.RubricResult result;
    private final Paint grid = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint axis = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint note = new Paint(Paint.ANTI_ALIAS_FLAG);

    FeedbackRubricView(Context c, FeedbackRubric.RubricResult result) {
        super(c);
        this.result = result == null
                ? new FeedbackRubric.RubricResult(0, 0, 0, 0, "", "", "", "")
                : result;
        grid.setStyle(Paint.Style.STROKE);
        grid.setColor(TrequoTheme.BORDER);
        grid.setStrokeWidth(Math.max(1f, density() * 0.75f));
        axis.setStyle(Paint.Style.STROKE);
        axis.setColor(TrequoTheme.BORDER);
        axis.setStrokeWidth(Math.max(1f, density() * 0.5f));
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(withAlpha(TrequoTheme.accent(), 0.20f));
        edge.setStyle(Paint.Style.STROKE);
        edge.setColor(TrequoTheme.accent());
        edge.setStrokeWidth(Math.max(2f, density() * 1.5f));
        dot.setStyle(Paint.Style.FILL);
        dot.setColor(TrequoTheme.accent());
        label.setColor(TrequoTheme.TEXT_MUTED);
        label.setTextSize(PremiumUi.LABEL_SP * c.getResources().getDisplayMetrics().scaledDensity);
        label.setTextAlign(Paint.Align.CENTER);
        note.setColor(TrequoTheme.TEXT_MUTED);
        note.setTextSize(PremiumUi.LABEL_SP * c.getResources().getDisplayMetrics().scaledDensity);
        note.setTextAlign(Paint.Align.CENTER);
        if (german()) {
            setContentDescription("Wertungen der Rückmeldungs-Rubrik von 10: Beobachtung "
                    + this.result.observation
                    + ", Deutung " + this.result.interpretation
                    + ", Widerlegung " + this.result.falsification
                    + ", Prinzip " + this.result.principle
                    + ". Die Form zeigt die Wertungen. Rubrik-Rückmeldung, keine Meisterschaft.");
        } else {
            setContentDescription("Feedback rubric scores out of 10: observation " + this.result.observation
                    + ", interpretation " + this.result.interpretation
                    + ", falsification " + this.result.falsification
                    + ", principle " + this.result.principle
                    + ". The shape shows the scores. Rubric feedback, not mastery.");
        }
    }

    FeedbackRubric.RubricResult result() {
        return result;
    }

    /** Per-axis fractions 0..1 (score / 10) in axis order: observation, interpretation, falsification, principle. */
    float[] fractions() {
        return fractions(result);
    }

    /** Per-axis fractions 0..1 for any result, without a view. */
    static float[] fractions(FeedbackRubric.RubricResult result) {
        if (result == null) return new float[]{0f, 0f, 0f, 0f};
        return new float[]{
                clamp01(result.observation / 10f),
                clamp01(result.interpretation / 10f),
                clamp01(result.falsification / 10f),
                clamp01(result.principle / 10f)
        };
    }

    /** The one-line note per axis, shortened to a label (never a paragraph). */
    static String shortNote(String noteText) {
        if (noteText == null) return "";
        String trimmed = noteText.trim();
        if (trimmed.length() <= MAX_NOTE_CHARS) return trimmed;
        return trimmed.substring(0, MAX_NOTE_CHARS - 1).trim() + "…";
    }

    private float density() {
        return getResources().getDisplayMetrics().density;
    }

    @Override
    protected void onMeasure(int w, int h) {
        int wanted = Math.round(280 * density());
        super.onMeasure(w, MeasureSpec.makeMeasureSpec(Math.max(wanted,
                MeasureSpec.getSize(h)), MeasureSpec.EXACTLY));
    }

    private final Path drawScratch_p = new Path();
    private final Path drawScratch_area = new Path();  // C-16: hoisted out of onDraw (solve-partials 2026-12-22)
    @Override
    protected void onDraw(Canvas cv) {
        super.onDraw(cv);
        float[] values = fractions();
        int n = AXIS_LABELS.length;
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float radius = Math.min(getWidth(), getHeight()) / 2f - 38f * density();
        if (radius <= 0) return;

        for (int ring = 1; ring <= 3; ring++) {
            Path p = drawScratch_p; p.reset();
            for (int i = 0; i < n; i++) {
                float a = angle(i, n);
                float r = radius * ring / 3f;
                float x = cx + (float) Math.cos(a) * r;
                float y = cy + (float) Math.sin(a) * r;
                if (i == 0) p.moveTo(x, y);
                else p.lineTo(x, y);
            }
            p.close();
            cv.drawPath(p, grid);
        }
        Path area = drawScratch_area; area.reset();
        String[] notes = {
                result.observationNote, result.interpretationNote,
                result.falsificationNote, result.principleNote
        };
        for (int i = 0; i < n; i++) {
            float a = angle(i, n);
            float value = values[i];
            float r = radius * value;
            float x = cx + (float) Math.cos(a) * r;
            float y = cy + (float) Math.sin(a) * r;
            float ax = cx + (float) Math.cos(a) * radius;
            float ay = cy + (float) Math.sin(a) * radius;
            cv.drawLine(cx, cy, ax, ay, axis);
            if (i == 0) area.moveTo(x, y);
            else area.lineTo(x, y);
            cv.drawCircle(x, y, 3.5f * density(), dot);
            float tx = cx + (float) Math.cos(a) * (radius + 18f * density());
            float ty = cy + (float) Math.sin(a) * (radius + 18f * density());
            cv.drawText(axisLabels(german())[i], tx, ty + 4f * density(), label);
            cv.drawText(shortNote(notes[i]), tx, ty + (4f + 13f) * density(), note);
        }
        area.close();
        cv.drawPath(area, fill);
        cv.drawPath(area, edge);
    }

    private static float angle(int i, int n) {
        return (float) (-Math.PI / 2 + 2 * Math.PI * i / n);
    }

    private static float clamp01(float value) {
        return Math.max(0f, Math.min(1f, value));
    }

    private static int withAlpha(int color, float a) {
        return Color.argb(Math.round(255 * a), Color.red(color), Color.green(color), Color.blue(color));
    }
}
