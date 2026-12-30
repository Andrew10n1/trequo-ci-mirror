package com.pitchcraft.coach;

import static org.junit.Assert.*;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 10/10 polish (4 Dec 2026): pins the observable fixes of the Feedback polish pass — the gold
 * reserve on the Feedback page, the cover's single kicker and serif-italic standfirst, the
 * debrief's cue line with no dangling "Cue reading", the rubric's short ruled header, and the
 * competency map's muted kicker and quiet levels. Written, not run (no toolchain here).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class FeedbackPolishTest {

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

    private static int countText(View root, String exact) {
        int n = 0;
        for (TextView t : texts(root)) {
            if (exact.equals(String.valueOf(t.getText()))) n++;
        }
        return n;
    }

    private static KeyValueStore stubStore() {
        Map<String, String> m = new HashMap<>();
        return new KeyValueStore() {
            public String get(String k, String d) { return m.containsKey(k) ? m.get(k) : d; }
            public void put(String k, String v) { m.put(k, v); }
        };
    }

    private static FeedbackScreen.Host host() {
        return new FeedbackScreen.Host() {
            public void openDecide() { }
            public void openCoachK(CoachKContext context) { }
            public void openPortfolio() { }
            public void openLesson(String lessonId) { }
            public void openSession() { }
            public void openTomorrow() { }
        };
    }

    /** Gold on the Feedback page is the rubric numerals only: journey and Portfolio buttons are quiet. */
    @Test
    public void feedbackSecondaryButtonsAreMutedAndCoverKickerAppearsOnce() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        LinearLayout body = new LinearLayout(activity);
        FeedbackScreen.render(activity, body, stubStore(), new JSONArray(), new JSONArray(), () -> { }, host());
        for (String label : new String[]{"\u2190 Session", "Tomorrow \u2192", "Portfolio"}) {
            TextView b = findText(body, label);
            assertNotNull(label, b);
            assertNotEquals(label + " must not be gold", TrequoTheme.accent(), b.getCurrentTextColor());
        }
        // The header carries the kicker once, muted; the cover no longer repeats it in gold.
        assertEquals(1, countText(body, "FEEDBACK · THE DEBRIEF"));
        assertNotNull(findText(body, "Your debrief."));
        assertNotNull(findText(body, "Finish a decision scenario or a lesson quiz to create evidence."));
    }

    /** A stored attempt without a cue reading leaves no dangling "Cue reading" in the debrief. */
    @Test
    public void debriefOmitsEmptyCueReading() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        SessionDebriefView.Debrief d = new SessionDebriefView.Debrief();
        d.hasDecision = true;
        d.decisionVerdict = "Strong fit";
        d.decisionTitle = "Press after losing the ball";
        d.decisionReading = "";
        d.decisionRevisit = "Revisit in 7 days.";
        d.nextStep = "Take the next decision scenario.";
        d.nextSessionLabel = "Session · 5 Dec 2026";
        SessionDebriefView view = SessionDebriefView.view(activity, d, () -> { });
        for (TextView t : texts(view)) {
            assertFalse("cue line must not dangle: " + t.getText(),
                    String.valueOf(t.getText()).contains("Cue reading"));
        }
        assertNotNull(findText(view, "Revisit in 7 days."));
    }

    /** The rubric header is the short scale label; the disclaimer lives in the summary, once. */
    @Test
    public void rubricHeaderIsShortAndNumeralsStayGold() {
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
        assertNotNull(findText(view, "RUBRIC · 0–10"));
        assertNull(findText(view, "RUBRIC · 0–10 · AI ESTIMATE, NOT A VALIDATED MEASURE"));
        for (String numeral : new String[]{"7", "6", "8", "5"}) {
            TextView n = findText(view, numeral);
            assertNotNull(numeral, n);
            assertEquals(TrequoTheme.accent(), n.getCurrentTextColor());
        }
    }

    /** The competency map's kicker is muted and a demonstrated level is quiet text, not gold. */
    @Test
    public void competencyMapKickerMutedAndLevelNotGold() throws Exception {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        DashboardCompetencyModel.Model model = buildWithEvidence();
        View view = DashboardCompetencyModel.view(activity, model);
        TextView kicker = findText(view, "NEXT PRIORITY");
        assertNotNull(kicker);
        assertEquals(TrequoTheme.TEXT_MUTED, kicker.getCurrentTextColor());
        TextView level = findText(view, "Demonstrated in saved decisions");
        assertNotNull(level);
        assertNotEquals(TrequoTheme.accent(), level.getCurrentTextColor());
    }

    // Minimal evidence setup, after DashboardCompetencyModelTest: one scenario goes risky to
    // strong, so the Decision-making row is demonstrated and the map has a next priority.
    private static final long T0 = 1_700_000_000_000L;
    private static final long DAY = 86_400_000L;
    private static final long NOW = T0 + 5 * DAY;

    private static DashboardCompetencyModel.Model buildWithEvidence() throws Exception {
        JSONArray scenarios = new JSONArray();
        scenarios.put(new JSONObject().put("id", "s1").put("title", "Press trigger"));
        scenarios.put(new JSONObject().put("id", "s2").put("title", "Rest defence shape"));
        JSONArray lessons = new JSONArray();
        lessons.put(new JSONObject().put("id", "l1-1").put("name", "Pressing triggers"));
        JSONArray tracks = new JSONArray();
        tracks.put(new JSONObject().put("id", "t1").put("name", "Pressing")
                .put("competencies", new JSONArray().put("Read pressing triggers")).put("lessons", lessons));
        JSONObject a1 = new JSONObject().put("id", "dt-1").put("scenarioId", "s1").put("optionId", "o1")
                .put("cueIds", new JSONArray()).put("reasoning", "The trigger matters because the pass is forced")
                .put("verdict", "risky").put("cueReading", "thin").put("at", T0).put("box", 0).put("due", T0);
        JSONObject a2 = new JSONObject().put("id", "dt-2").put("scenarioId", "s1").put("optionId", "o1")
                .put("cueIds", new JSONArray()).put("reasoning", "The trigger matters because the pass is forced")
                .put("verdict", "strong").put("cueReading", "complete").put("at", T0 + 3 * DAY).put("box", 2)
                .put("due", NOW + 21 * DAY);
        JSONObject a3 = new JSONObject().put("id", "dt-3").put("scenarioId", "s2").put("optionId", "o1")
                .put("cueIds", new JSONArray()).put("reasoning", "The trigger matters because the pass is forced")
                .put("verdict", "defensible").put("cueReading", "partial").put("at", T0 + DAY).put("box", 0)
                .put("due", T0 + DAY);
        JSONArray attempts = new JSONArray().put(a1).put(a2).put(a3);
        Map<String, String> m = new HashMap<>();
        m.put(DecisionEngine.KEY, new JSONObject().put("attempts", attempts).toString());
        m.put("quiz.l1-1", "2/5");
        m.put("mastery.l1-1", "2");
        m.put("practice.submissions.l1-1", "[{\"module\":\"Pressing trigger\",\"passed\":false,\"assessedAt\":" + T0 + "}]");
        m.put("match.events", "[{\"team\":\"us\",\"type\":\"Goal\",\"zone\":\"Attacking third\",\"minute\":78,\"time\":" + T0 + "}]");
        KeyValueStore store = new KeyValueStore() {
            public String get(String k, String d) { return m.containsKey(k) ? m.get(k) : d; }
            public void put(String k, String v) { m.put(k, v); }
        };
        return DashboardCompetencyModel.build(scenarios, ProfileEvidence.compute(tracks, store), store, NOW);
    }
}
