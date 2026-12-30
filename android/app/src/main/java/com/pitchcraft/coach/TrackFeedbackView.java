package com.pitchcraft.coach;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Per-track feedback view (Trequo feedback loop, Lane F, 2026-12-03).
 *
 * <p>Renders a {@link TrackFeedback.Model} as a summary that guides the next step — show it,
 * don't write a wall of text. Reading order is the answer to "what do I do next in this
 * track": the next lesson first (cream primary action in a glass panel), then one bar per
 * competency, weakest first, then the evidence-coverage radar. Weak areas are distinct by
 * colour (WARNING amber) and by position (first); on-track areas use editorial gold; areas
 * with no evidence show an empty bar and muted "No evidence yet" — never a zero score.
 *
 * <p>Visual language is the editorial cream/gold system the redesigned hubs already use:
 * {@link EditorialUi#CREAM} / {@link EditorialUi#GOLD} / {@link EditorialUi#GLASS}, serif
 * display type from {@link EditorialUi#display(Context)}, {@link TrequoUi#primaryButton} as
 * the one primary action, and the existing {@link CompetencyRadarView} for evidence coverage
 * (its documented meaning — coverage from stored evidence, not a score — is exactly what is
 * plotted: lessons with a recorded score per competency over lessons in the track). Semantic
 * colours come from {@link TrequoTheme} only; nothing here invents a colour meaning. The
 * view reads the model and nothing else: every number on screen traces to the single
 * rubric/mastery system documented in {@link TrackFeedback} and CONTRACT.md.
 *
 * <p>Presentation only: no store reads, no writes, no model calls. The caller owns opening
 * the recommended lesson (pass an {@link Opener}; a null opener hides the button).
 * Implemented, not compiled or run.
 */
final class TrackFeedbackView {
    static final String TAG = "track-feedback";

    /** Opens a lesson from the track. Implemented by the caller (LearnHub lesson flow). */
    interface Opener {
        void openLesson(String lessonId);
    }

    private TrackFeedbackView() {
    }

    static View view(Context c, final TrackFeedback.Model model, final Opener opener) {
        LinearLayout outer = new LinearLayout(c);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setTag(TAG);
        outer.setContentDescription(spoken(model));

        TextView kicker = TrequoUi.text(c, "TRACK FEEDBACK", TrequoTheme.TEXT_LABEL, EditorialUi.GOLD, true);
        kicker.setLetterSpacing(0.12f);
        outer.addView(kicker);

        String title = model.trackName == null || model.trackName.isEmpty() ? "This track" : model.trackName;
        if (model.trackNum > 0) title = "Track " + String.format(java.util.Locale.ROOT, "%02d", model.trackNum) + " · " + title;
        TextView heading = TrequoUi.text(c, title, TrequoTheme.TEXT_TITLE, EditorialUi.CREAM, false);
        heading.setTypeface(EditorialUi.display(c));
        heading.setIncludeFontPadding(false);
        heading.setPadding(0, TrequoTheme.space(c, 1), 0, TrequoTheme.space(c, 1));
        outer.addView(heading);

        TextView counts = TrequoUi.text(c, model.summaryLine, TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
        counts.setPadding(0, 0, 0, TrequoTheme.space(c, 4));
        outer.addView(counts);

        outer.addView(nextPanel(c, model, opener));
        outer.addView(barsSection(c, model));
        outer.addView(radarSection(c, model));
        if (model.trackLevelExercises > 0) {
            TextView trackNote = TrequoUi.text(c,
                    "Includes " + model.trackLevelExercises
                            + (model.trackLevelExercises == 1 ? " track-level scored exercise" : " track-level scored exercises")
                            + " — the same evidence the Training-methodology radar row reads.",
                    TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
            trackNote.setPadding(0, TrequoTheme.space(c, 2), 0, 0);
            outer.addView(trackNote);
        }

        TextView honesty = TrequoUi.text(c,
                "All scores are Coach K AI estimates from saved assessed practice, not validated measures. "
                        + "Opening a lesson adds no evidence; only a finished quiz or an assessed practice task does.",
                TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
        honesty.setPadding(0, TrequoTheme.space(c, 4), 0, 0);
        outer.addView(honesty);
        return outer;
    }

    /** The next step, first and largest: lesson name, one reason line, one cream action. */
    private static View nextPanel(Context c, final TrackFeedback.Model model, final Opener opener) {
        LinearLayout panel = new LinearLayout(c);
        panel.setOrientation(LinearLayout.VERTICAL);
        int p = TrequoTheme.space(c, 4);
        panel.setPadding(p, p, p, p);
        panel.setBackground(TrequoUi.fill(c, EditorialUi.GLASS, 4, EditorialUi.GLASS_BORDER, 1));
        panel.setTag("track-feedback-next");

        String kickerText = model.next.trackComplete ? "TRACK COMPLETE — REVISIT" : "NEXT IN THIS TRACK";
        TextView kicker = TrequoUi.text(c, kickerText, TrequoTheme.TEXT_LABEL, EditorialUi.GOLD, true);
        kicker.setLetterSpacing(0.12f);
        panel.addView(kicker);

        if (model.next.lessonId == null || model.next.lessonId.isEmpty()) {
            TextView empty = TrequoUi.text(c, "No lessons in this track yet.", TrequoTheme.TEXT_HEADING, EditorialUi.CREAM, false);
            empty.setTypeface(EditorialUi.display(c));
            empty.setPadding(0, TrequoTheme.space(c, 1), 0, 0);
            panel.addView(empty);
        } else {
            TextView lesson = TrequoUi.text(c, model.next.lessonName, TrequoTheme.TEXT_TITLE, EditorialUi.CREAM, false);
            lesson.setTypeface(EditorialUi.display(c));
            lesson.setIncludeFontPadding(false);
            lesson.setPadding(0, TrequoTheme.space(c, 1), 0, TrequoTheme.space(c, 1));
            panel.addView(lesson);
            TextView reason = TrequoUi.text(c, model.next.reason, TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
            reason.setPadding(0, 0, 0, TrequoTheme.space(c, 3));
            panel.addView(reason);
            if (opener != null) {
                String actionLabel = "revisit".equals(model.next.action) ? "Revisit lesson" : "Open lesson";
                final String lessonId = model.next.lessonId;
                TextView button = TrequoUi.primaryButton(c, actionLabel, () -> opener.openLesson(lessonId));
                button.setContentDescription(actionLabel + ": " + model.next.lessonName + ". " + model.next.reason);
                panel.addView(button, new LinearLayout.LayoutParams(-1, -2));
            }
        }
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = TrequoTheme.space(c, 5);
        panel.setLayoutParams(params);
        return panel;
    }

    /** One horizontal bar per competency, weakest first. Colour and position mark weak areas. */
    private static View barsSection(Context c, TrackFeedback.Model model) {
        LinearLayout section = new LinearLayout(c);
        section.setOrientation(LinearLayout.VERTICAL);
        TextView label = TrequoUi.text(c, "WHERE YOU STAND", TrequoTheme.TEXT_LABEL, EditorialUi.GOLD, true);
        label.setLetterSpacing(0.12f);
        section.addView(label);
        for (TrackFeedback.Dimension dim : model.dimensions) section.addView(barRow(c, dim));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = TrequoTheme.space(c, 2);
        section.setLayoutParams(params);
        return section;
    }

    private static View barRow(Context c, TrackFeedback.Dimension dim) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(0, TrequoTheme.space(c, 2), 0, TrequoTheme.space(c, 2));
        row.setTag("track-feedback-bar-" + dim.key);

        LinearLayout head = new LinearLayout(c);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView name = TrequoUi.text(c, dim.label, TrequoTheme.TEXT_BODY,
                dim.weak ? TrequoTheme.WARNING : EditorialUi.CREAM, dim.weak);
        head.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
        if (dim.weak) {
            TextView flag = TrequoUi.text(c, "NEEDS WORK", TrequoTheme.TEXT_LABEL, TrequoTheme.WARNING, true);
            flag.setLetterSpacing(0.08f);
            flag.setPadding(TrequoTheme.space(c, 2), 0, TrequoTheme.space(c, 2), 0);
            head.addView(flag);
        }
        String value = dim.hasEvidence
                ? TrackFeedback.scoreText(dim.mean) + " / 10 · pass " + TrackFeedback.scoreText(dim.threshold)
                : "No evidence yet";
        TextView score = TrequoUi.text(c, value, TrequoTheme.TEXT_CAPTION,
                dim.weak ? TrequoTheme.WARNING : TrequoTheme.TEXT_MUTED, dim.weak);
        head.addView(score);
        row.addView(head);

        // Bar: weight split, so the fill length is the mean itself — no text-only claim.
        LinearLayout bar = new LinearLayout(c);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackground(TrequoUi.fill(c, TrequoTheme.SURFACE_RAISED, 1, 0, 0));
        int height = Math.round(8 * c.getResources().getDisplayMetrics().density);
        LinearLayout.LayoutParams barParams = new LinearLayout.LayoutParams(-1, height);
        barParams.topMargin = TrequoTheme.space(c, 1);
        bar.setLayoutParams(barParams);
        if (dim.hasEvidence) {
            View fill = new View(c);
            fill.setBackground(TrequoUi.fill(c, dim.weak ? TrequoTheme.WARNING : EditorialUi.GOLD, 1, 0, 0));
            LinearLayout.LayoutParams fillParams = new LinearLayout.LayoutParams(0, -1, (float) dim.mean);
            bar.addView(fill, fillParams);
            View rest = new View(c);
            bar.addView(rest, new LinearLayout.LayoutParams(0, -1, (float) (10.0 - dim.mean)));
        }
        row.addView(bar);
        row.setContentDescription(TrackFeedback.dimensionLine(dim));
        return row;
    }

    /** The existing radar, plotted with evidence coverage per competency — its documented meaning. */
    private static View radarSection(Context c, TrackFeedback.Model model) {
        LinearLayout section = new LinearLayout(c);
        section.setOrientation(LinearLayout.VERTICAL);
        TextView label = TrequoUi.text(c, "EVIDENCE COVERAGE", TrequoTheme.TEXT_LABEL, EditorialUi.GOLD, true);
        label.setLetterSpacing(0.12f);
        label.setPadding(0, TrequoTheme.space(c, 3), 0, 0);
        section.addView(label);
        List<String> axes = new ArrayList<>();
        List<Float> coverage = new ArrayList<>();
        for (TrackFeedback.Dimension dim : model.dimensions) {
            axes.add(dim.label);
            coverage.add(model.lessons <= 0 ? 0f : (float) dim.lessonsWithEvidence / model.lessons);
        }
        CompetencyRadarView radar = new CompetencyRadarView(c, axes, coverage);
        int height = Math.round(280 * c.getResources().getDisplayMetrics().density);
        section.addView(radar, new LinearLayout.LayoutParams(-1, height));
        TextView caption = TrequoUi.text(c,
                "Coverage is how many lessons in this track have an assessed score for each area — not a grade.",
                TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
        section.addView(caption);
        return section;
    }

    private static String spoken(TrackFeedback.Model model) {
        StringBuilder out = new StringBuilder();
        out.append(model.trackName == null || model.trackName.isEmpty() ? "Track feedback" : "Track feedback for " + model.trackName);
        out.append(". ").append(model.summaryLine).append(". ");
        if (model.next.lessonId != null && !model.next.lessonId.isEmpty()) {
            out.append("Next: ").append(model.next.lessonName).append(". ").append(model.next.reason).append(" ");
        }
        for (TrackFeedback.Dimension dim : model.dimensions) out.append(TrackFeedback.dimensionLine(dim)).append(". ");
        return out.toString();
    }
}
