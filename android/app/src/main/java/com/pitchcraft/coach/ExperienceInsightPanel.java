package com.pitchcraft.coach;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Insight / evidence component for Home (architecture 11 and 13). It states the current development
 * focus, explains why that step is next, and names one next challenge. Every claim comes from the
 * read-only {@link CoachIntelligenceEvidence} snapshot; nothing is inferred and no live Coach K call
 * is made. When there is no stored evidence the panel says so and marks the step CONCEPTUAL.
 * Pure view building, no device verification.
 */
final class ExperienceInsightPanel {
    static final String FOCUS_LABEL = "YOUR CURRENT DEVELOPMENT FOCUS";
    static final String WHY_LABEL = "WHY THIS IS NEXT";
    static final String CHALLENGE_LABEL = "YOUR NEXT CHALLENGE";

    private ExperienceInsightPanel() {
    }

    static final class Focus {
        String title;
        String why;
        String challenge;
        String basis;
        String limit;
        boolean conceptual;
        boolean quiz;
        boolean practice;
        boolean board;
        boolean match;
    }

    /** Derives the panel copy from stored evidence only. {@code nextLessonName} is authored, not a finding. */
    static Focus derive(CoachIntelligenceEvidence.Snapshot s, String nextLessonName) {
        Focus f = new Focus();
        f.limit = s.limit;
        f.quiz = s.quizzed > 0;
        f.practice = s.practiced > 0;
        f.board = s.boardCurrent > 0 || s.boardScenarios > 0 || s.boardPhases > 0;
        f.match = s.matchEvents > 0 || s.matchReviews > 0 || s.analysisNotes > 0;
        String next = nextLessonName == null ? "" : nextLessonName.trim();

        if (!s.hasEvidence()) {
            f.conceptual = true;
            f.title = "Record one piece of evidence";
            f.why = "Nothing stored yet: no quiz, practice, board or match evidence. Opening a lesson records nothing.";
            f.challenge = next.isEmpty()
                    ? "Finish a quiz, save a board scenario or log a match observation."
                    : "Use " + next + " to create your first stored quiz result.";
            f.basis = "STORED EVIDENCE: none recorded";
            return f;
        }

        f.basis = "STORED EVIDENCE: " + s.reading;
        if (!s.lowQuizTitles.isEmpty()) {
            String title = s.lowQuizTitles.get(0);
            f.title = "Revisit: " + title;
            f.why = "A stored quiz result in " + title + " is below 60%. That is a finished quiz, not a measured weakness.";
            f.challenge = "Retake " + title + ", then show you can apply it away from the lesson.";
            f.conceptual = false;
        } else if (s.practiced > 0) {
            f.title = "Apply what you already practised";
            f.why = s.practiced + " lesson" + (s.practiced == 1 ? "" : "s")
                    + " have assessed practice recorded. Practice is recorded work, not proof of transfer.";
            f.challenge = next.isEmpty()
                    ? "Take one decision scenario and check you can apply it in a new situation."
                    : "Take " + next + " into a decision scenario.";
            f.conceptual = true;
        } else if (s.boardCurrent > 0 || s.boardScenarios > 0) {
            f.title = "Give your board work a question";
            f.why = "Stored board work exists. A saved structure is work in progress, not an assessed outcome.";
            f.challenge = "Use a saved scenario to test one decision, then record what happened.";
            f.conceptual = true;
        } else if (s.matchEvents > 0 || s.matchReviews > 0 || s.analysisNotes > 0) {
            f.title = "Turn your match log into a question";
            f.why = "Match events and observations are logged. The log cannot show cause or events that were not recorded.";
            f.challenge = "Pick one logged event and check an alternative reading of it.";
            f.conceptual = true;
        } else {
            f.title = next.isEmpty() ? "Continue the authored sequence" : "Next in the authored sequence: " + next;
            f.why = "Stored results show completion, not competency. The next step follows the authored order, not an assessment.";
            f.challenge = "Work through " + (next.isEmpty() ? "the next lesson" : next) + " and record a result.";
            f.conceptual = true;
        }
        return f;
    }

    /** A left-rule evidence panel, not a generic card. */
    static LinearLayout create(Context c, Focus f) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setTag("experience-insight-panel");

        int ruleWidth = Math.max(2, Math.round(2 * c.getResources().getDisplayMetrics().density));
        View rule = new View(c);
        rule.setBackgroundColor(TrequoTheme.accent());
        box.addView(rule, new LinearLayout.LayoutParams(ruleWidth, -1));

        LinearLayout copy = new LinearLayout(c);
        copy.setOrientation(LinearLayout.VERTICAL);
        int pad = TrequoTheme.space(c, 3);
        copy.setPadding(pad, 0, 0, 0);

        copy.addView(label(c, FOCUS_LABEL, TrequoTheme.accent()));
        TextView title = TrequoUi.text(c, f.title, 24, TrequoTheme.TEXT, true);
        title.setTypeface(TrequoType.display(c));
        title.setPadding(0, TrequoTheme.space(c, 1), 0, 0);
        copy.addView(title);

        copy.addView(label(c, WHY_LABEL, TrequoTheme.TEXT_MUTED));
        // Why-this-is-next is the explanation, not a preview: wrap whole at any font scale.
        TextView why = body(c, f.why, TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY);
        copy.addView(why);

        // A visual evidence meter: four segments from stored counts, never a score.
        LinearLayout meter = new LinearLayout(c);
        meter.setOrientation(LinearLayout.HORIZONTAL);
        boolean[] present = {f.quiz, f.practice, f.board, f.match};
        float density = c.getResources().getDisplayMetrics().density;
        int segmentWidth = Math.round(26 * density);
        int segmentHeight = Math.max(2, Math.round(3 * density));
        for (boolean on : present) {
            View segment = new View(c);
            segment.setBackgroundColor(on ? TrequoTheme.accent() : TrequoTheme.BORDER);
            LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(segmentWidth, segmentHeight);
            sp.rightMargin = TrequoTheme.space(c, 1);
            meter.addView(segment, sp);
        }
        LinearLayout.LayoutParams meterParams = new LinearLayout.LayoutParams(-1, -2);
        meterParams.topMargin = TrequoTheme.space(c, 2);
        copy.addView(meter, meterParams);

        copy.addView(label(c, CHALLENGE_LABEL, TrequoTheme.accent()));
        TextView challenge = body(c, f.challenge, TrequoTheme.TEXT_BODY, TrequoTheme.TEXT);
        copy.addView(challenge);

        String limit = (f.conceptual ? "CONCEPTUAL: " : "LIMIT: ") + (f.limit == null ? "" : f.limit);
        TextView limitView = body(c, limit, TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED);
        copy.addView(limitView);

        box.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
        box.setContentDescription(FOCUS_LABEL + ". " + f.title + ". " + WHY_LABEL + ". " + f.why
                + ". " + CHALLENGE_LABEL + ". " + f.challenge);
        return box;
    }

    private static TextView label(Context c, String value, int color) {
        TextView t = TrequoUi.text(c, value, TrequoTheme.TEXT_LABEL, color, true);
        t.setLetterSpacing(.1f);
        t.setPadding(0, TrequoTheme.space(c, 2), 0, 0);
        return t;
    }

    private static TextView body(Context c, String value, float size, int color) {
        TextView t = TrequoUi.text(c, value, size, color, false);
        t.setPadding(0, TrequoTheme.space(c, 1), 0, 0);
        return t;
    }
}
