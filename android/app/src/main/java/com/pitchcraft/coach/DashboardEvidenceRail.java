package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/**
 * Lead visual for the Profile hub: an evidence ledger built only from counts Trequo already stores.
 * The old hero led with "lessons quizzed", a completion tally that reads like a badge; this leads with
 * what the coach has actually demonstrated - a finished quiz, assessed practice, proficiency and a
 * completed coaching cycle. Each number says what it is, no step implies what the log cannot show, and
 * accent marks only steps with evidence. Geometric rules and numerals, not achievement badges.
 * Tokens from TrequoTheme only. JVM/Robolectric renders at 1.0x and 1.3x; not device proof.
 */
// Programmatic-only view (this app inflates no XML layouts); the required-data constructor is the
// only entry point, so a tools constructor would need invented data.
@android.annotation.SuppressLint("ViewConstructor")
final class DashboardEvidenceRail extends View {
    /** One stored-evidence step. count and meaning come from ProfileEvidence, never from lesson opens. */
    static final class Step {
        final int count;
        final String name;
        final String meaning;

        Step(int count, String name, String meaning) {
            this.count = count;
            this.name = name;
            this.meaning = meaning;
        }
    }

    static List<Step> steps(ProfileEvidence.Summary s) {
        return steps(s, false);
    }

    /** EN+DE same slice: ledger rows follow Settings language. */
    static List<Step> steps(ProfileEvidence.Summary s, boolean german) {
        int quizzed = s == null ? 0 : s.quizzed;
        int applied = s == null ? 0 : s.applied;
        int proficient = s == null ? 0 : s.proficient;
        int cycles = s == null ? 0 : s.cycles;
        List<Step> out = new ArrayList<>();
        out.add(new Step(quizzed, german ? "Quiz beendet" : "Quiz finished", german ? "Lektionen mit beendetem Quiz" : "lessons with a finished quiz"));
        out.add(new Step(applied, german ? "Praxis angewendet" : "Practice applied", german ? "bewertete Praxis auf diesem Ger\u00E4t" : "assessed practice passes on this device"));
        out.add(new Step(proficient, german ? "Sicher" : "Proficient", german ? "Lektionen auf Stufe 2 oder h\u00F6her" : "lessons at mastery level 2 or higher"));
        out.add(new Step(cycles, german ? "Trainerzyklen" : "Coaching cycles", german ? (cycles == 1 ? "abgeschlossener Zyklus mit Reflexion" : "abgeschlossene Zyklen mit Reflexion") : (cycles == 1 ? "completed coaching cycle with a reflection" : "completed coaching cycles with a reflection")));
        return out;
    }

    /** Full spoken reading of the same counts, with the limit of each stated once. */
    static String caption(ProfileEvidence.Summary s) {
        int lessons = s == null ? 0 : s.lessons;
        int quizzed = s == null ? 0 : s.quizzed;
        int applied = s == null ? 0 : s.applied;
        int proficient = s == null ? 0 : s.proficient;
        int cycles = s == null ? 0 : s.cycles;
        StringBuilder sb = new StringBuilder();
        if (quizzed == 0 && applied == 0 && proficient == 0 && cycles == 0) {
            sb.append("Nothing recorded yet. ");
        } else {
            sb.append(quizzed).append(" of ").append(lessons).append(" lessons quizzed. ")
                    .append(applied).append(" with assessed practice. ")
                    .append(proficient).append(" proficient or higher. ")
                    .append(cycles).append(cycles == 1 ? " coaching cycle completed. " : " coaching cycles completed. ");
        }
        return sb.append("Opening a lesson counts for nothing.").toString();
    }

    private final List<Step> steps;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    DashboardEvidenceRail(Context c, ProfileEvidence.Summary summary) {
        super(c);
        this.steps = steps(summary, AppLanguage.german(c));
        StringBuilder spoken = new StringBuilder("Evidence ledger. ").append(caption(summary)).append(" ");
        for (Step step : steps) spoken.append(step.name).append(": ").append(step.count)
                .append(" ").append(step.meaning).append(". ");
        setContentDescription(spoken.toString());
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }


    private float sp(float v) {
        return v * getResources().getDisplayMetrics().scaledDensity;
    }

    private float numberSize() {
        return sp(28f);
    }

    private float nameSize() {
        return sp(13f);
    }

    private float gap() {
        return PremiumUi.dpFloat(getContext(), 16f);
    }

    /** Two columns at design width/scale; one column when the rail
     *  itself is narrow (<340dp, i.e. a 320dp window) or type is XL,
     *  where a half-width cell clipped "Coaching cycles" mid-word
     *  (names were drawn single-line, unclipped into the next cell).
     *  Pure. */
    static int columns(int widthDp, float fontScale) {
        return 1; // Lane A redo: hairline rows, no 2-col stat boxes
    }

    private int columnsFor(int widthPx) {
        float density = getResources().getDisplayMetrics().density;
        int widthDp = density > 0 ? Math.round(widthPx / density) : 0;
        return columns(widthDp, getResources().getConfiguration().fontScale);
    }

    private float cellWidth(int width, int cols) {
        return cols == 1 ? width : (width - gap()) / 2f;
    }

    private TextPaint namePaint() {
        TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        tp.setTypeface(TrequoType.sansSemibold(getContext()));
        tp.setTextSize(nameSize());
        tp.setColor(TrequoTheme.TEXT_SECONDARY);
        return tp;
    }

    /** Step name wraps whole inside its cell (was one drawText line
     *  that ran into the neighbouring cell at 320dp/XL). */
    private StaticLayout wrapName(String text, int width) {
        return StaticLayout.Builder.obtain(text, 0, text.length(), namePaint(), Math.max(1, width))
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).build();
    }

    /** Row height is the same measurement the draw pass uses (name line, 64dp floor). */
    private float rowHeight(int cellW) {
        // Visible sublabels cut (above-fold words <=25); each
        // step's meaning stays in the spoken description above,
        // so no number loses what it is. Row = name line only.
        float name = 0;
        for (Step step : steps) {
            name = Math.max(name, wrapName(step.name, cellW).getHeight());
        }
        return Math.max(PremiumUi.dpFloat(getContext(), 64),
                PremiumUi.dpFloat(getContext(), 12) + name + PremiumUi.dpFloat(getContext(), 12));
    }

    @Override
    protected void onMeasure(int w, int h) {
        int width = MeasureSpec.getSize(w);
        int cols = columnsFor(width);
        int rows = (steps.size() + cols - 1) / cols;
        float row = rowHeight(Math.round(cellWidth(width, cols)));
        setMeasuredDimension(width, Math.round(PremiumUi.dpFloat(getContext(), 2)
                + row * rows + gap() * (rows - 1) + PremiumUi.dpFloat(getContext(), 2)));
    }

    @Override
    protected void onDraw(Canvas cv) {
        int width = getWidth();
        int cols = columnsFor(width);
        int rows = (steps.size() + cols - 1) / cols;
        float cw = cellWidth(width, cols);
        float row = rowHeight(Math.round(cw));

        p.setStyle(Paint.Style.FILL);
        p.setColor(TrequoTheme.BORDER);
        if (cols == 2) {
            cv.drawRect(cw + gap() / 2f - Math.max(1f, PremiumUi.dpFloat(getContext(), 0.5f)), PremiumUi.dpFloat(getContext(), 4), cw + gap() / 2f + Math.max(1f, PremiumUi.dpFloat(getContext(), 0.5f)), getHeight() - PremiumUi.dpFloat(getContext(), 4), p);
        }
        for (int r = 1; r < rows; r++) {
            float dividerY = PremiumUi.dpFloat(getContext(), 2) + r * row + (r - 0.5f) * gap();
            cv.drawRect(0, dividerY - Math.max(1f, PremiumUi.dpFloat(getContext(), 0.5f)), width,
                    dividerY + Math.max(1f, PremiumUi.dpFloat(getContext(), 0.5f)), p);
        }

        for (int i = 0; i < steps.size(); i++) {
            Step step = steps.get(i);
            float x = (i % cols) * (cw + gap());
            float y = PremiumUi.dpFloat(getContext(), 2) + (i / cols) * (row + gap());

            // Lane A redo: name + meaning left, figure right.
            p.setTextAlign(Paint.Align.RIGHT);
            p.setTypeface(TrequoType.monoMedium(getContext()));
            p.setTextSize(numberSize());
            p.setColor(step.count > 0 ? TrequoTheme.TEXT : TrequoTheme.TEXT_MUTED); // gold-once: CTA only
            cv.drawText(String.valueOf(step.count), x + cw,
                    y + PremiumUi.dpFloat(getContext(), 12) + numberSize(), p);
            p.setTextAlign(Paint.Align.LEFT);

            StaticLayout name = wrapName(step.name,
                    Math.round(cw - PremiumUi.dpFloat(getContext(), 64)));
            float nameTop = y + PremiumUi.dpFloat(getContext(), 12);
            cv.save();
            cv.translate(x, nameTop);
            name.draw(cv);
            cv.restore();

        }
    }
}
