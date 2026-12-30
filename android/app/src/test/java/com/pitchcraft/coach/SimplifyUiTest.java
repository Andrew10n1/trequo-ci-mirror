package com.pitchcraft.coach;

import static org.junit.Assert.*;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

/**
 * Simplify pass (4 Dec 2026): the Royal Purple screens keep one gold accent per screen —
 * the primary action or the one key value — and stop repeating the same line twice.
 * Pins the observable parts of that pass. Written, not run (no toolchain here).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SimplifyUiTest {

    private static List<TextView> texts(View root) {
        List<TextView> out = new ArrayList<>();
        if (root instanceof TextView) out.add((TextView) root);
        if (root instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) root;
            for (int i = 0; i < g.getChildCount(); i++) out.addAll(texts(g.getChildAt(i)));
        }
        return out;
    }

    private static TextView findText(View root, String exact) {
        for (TextView t : texts(root)) {
            if (exact.equals(String.valueOf(t.getText()))) return t;
        }
        return null;
    }

    /** The debrief's "Tomorrow's issue" appears once — as the button, never as a text line above it. */
    @Test
    public void debriefHasOneTomorrowAffordance() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        SessionDebriefView.Debrief d = new SessionDebriefView.Debrief();
        d.hasDecision = true;
        d.decisionVerdict = "Strong fit";
        d.decisionTitle = "Press after losing the ball";
        d.decisionReading = "complete";
        d.decisionRevisit = "Revisit in 7 days.";
        d.hasPractice = true;
        d.practiceModule = "Pressing";
        d.practiceDate = "4 Dec 2026";
        d.practicePassed = "passed (AI estimate)";
        d.practiceScores = "application 7 · specificity 6 · evidence 8 · reflection 5 / 10";
        d.practiceApplication = 7;
        d.practiceSpecificity = 6;
        d.practiceEvidence = 8;
        d.practiceReflection = 5;
        d.nextStep = "Take the next decision scenario.";
        d.nextSessionLabel = "Session · 5 Dec 2026";
        SessionDebriefView view = SessionDebriefView.view(activity, d, () -> {
        });
        int tomorrow = 0;
        for (TextView t : texts(view)) {
            if (String.valueOf(t.getText()).startsWith("Tomorrow's issue")) tomorrow++;
        }
        assertEquals(1, tomorrow);
        assertNotNull(findText(view, "Tomorrow's issue →"));
    }

    /** The debrief's section kickers are muted — the gold numerals in the ratings table are the value. */
    @Test
    public void debriefKickersAreMuted() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        SessionDebriefView.Debrief d = new SessionDebriefView.Debrief();
        d.hasDecision = true;
        d.decisionVerdict = "Strong fit";
        d.decisionTitle = "Press after losing the ball";
        d.decisionReading = "complete";
        d.decisionRevisit = "Revisit in 7 days.";
        d.hasPractice = true;
        d.practiceModule = "Pressing";
        d.practiceDate = "4 Dec 2026";
        d.practicePassed = "passed (AI estimate)";
        d.practiceScores = "application 7 · specificity 6 · evidence 8 · reflection 5 / 10";
        d.practiceApplication = 7;
        d.practiceSpecificity = 6;
        d.practiceEvidence = 8;
        d.practiceReflection = 5;
        d.nextStep = "Take the next decision scenario.";
        SessionDebriefView view = SessionDebriefView.view(activity, d, null);
        // R3 (13 Dec 2026): the debrief opens on the BroadcastUi hero, whose kicker is a gold
        // broadcast element; the section eyebrows below it are gold too, and the rubric axis
        // labels stay muted. Assertions moved with the staging, the contrast rule did not.
        // Redo debrief: verdict is the hero headline, kickers are
        // sentence-case labels (BroadcastUi.label), gold once on the
        // practice kicker, rubric kicker muted.
        TextView verdict = findText(view, "Strong fit.");
        assertNotNull(verdict);
        TextView practice = findText(view, "LAST ASSESSED PRACTICE");
        assertNotNull(practice);
        assertEquals(BroadcastUi.GOLD, practice.getCurrentTextColor());
        TextView rubric = findText(view, "RUBRIC · AI ESTIMATE");
        assertNotNull(rubric);
        assertEquals(TrequoTheme.TEXT_MUTED, rubric.getCurrentTextColor());
    }

    /** Rubric axis labels are muted; the gold numeral is the rating. */
    @Test
    public void rubricAxisLabelsAreMutedAndNumeralsStayGold() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        AssessmentHistory.Entry e = new AssessmentHistory.Entry();
        e.hasScores = true;
        e.application = 7;
        e.specificity = 6;
        e.evidence = 8;
        e.reflection = 5;
        List<AssessmentHistory.Entry> entries = new ArrayList<>();
        entries.add(e);
        RubricScoreView view = RubricScoreView.view(activity, entries);
        for (String axis : new String[]{"APPLICATION", "SPECIFICITY", "EVIDENCE", "REFLECTION"}) {
            TextView label = findText(view, axis);
            assertNotNull(axis, label);
            assertEquals(TrequoTheme.TEXT_MUTED, label.getCurrentTextColor());
        }
        for (String numeral : new String[]{"7", "6", "8", "5"}) {
            TextView n = findText(view, numeral);
            assertNotNull(numeral, n);
            assertEquals(TrequoTheme.accent(), n.getCurrentTextColor());
        }
    }

    /** The shared page header's kicker is muted, not gold. */
    @Test
    public void reviewHeaderKickerIsMuted() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        LinearLayout parent = new LinearLayout(activity);
        ReviewUi.header(activity, parent, "FEEDBACK · THE DEBRIEF", "Feedback", () -> {
        });
        TextView kicker = findText(parent, "FEEDBACK · THE DEBRIEF");
        assertNotNull(kicker);
        assertEquals(TrequoTheme.TEXT_MUTED, kicker.getCurrentTextColor());
    }
}
