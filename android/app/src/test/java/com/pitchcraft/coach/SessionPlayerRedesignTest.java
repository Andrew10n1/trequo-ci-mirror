package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.drawable.ColorDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

/**
 * Session + player redesign (transform-session-player, 11 Dec 2026): the debrief as an FM
 * match-report / player-ratings table — domain means as large gold serif numerals, zebra
 * rows, overall on top — in the feedback-loop debrief, and the verdict page's rubric
 * numerals in editorial gold. Written, not run here (no Android SDK on this VM); CI is
 * the proof.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SessionPlayerRedesignTest {

    private static final long T0 = 1_700_000_000_000L;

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

    private static List<TextView> findAllText(View root, String exact) {
        List<TextView> out = new ArrayList<>();
        for (TextView t : texts(root)) {
            if (exact.equals(String.valueOf(t.getText()))) out.add(t);
        }
        return out;
    }

    private static View findTag(View root, Object tag) {
        if (tag != null && tag.equals(root.getTag())) return root;
        if (root instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) root;
            for (int i = 0; i < g.getChildCount(); i++) {
                View found = findTag(g.getChildAt(i), tag);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static ViewGroup parentOf(View root, View child) {
        if (root instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) root;
            for (int i = 0; i < g.getChildCount(); i++) {
                if (g.getChildAt(i) == child) return g;
                ViewGroup deeper = parentOf(g.getChildAt(i), child);
                if (deeper != null) return deeper;
            }
        }
        return null;
    }

    /** A scored session: means 7 / 6 / 8 / 5, overall 7 (rounded from 6.5). */
    private static SessionDebrief scoredDebrief() throws Exception {
        JSONObject means = new JSONObject()
                .put("observation", 7).put("interpretation", 6)
                .put("falsification", 8).put("principle", 5);
        JSONObject o = new JSONObject()
                .put("v", 1).put("sessionId", "2026-12-11").put("finishedAt", T0)
                .put("exercises", new org.json.JSONArray().put("e1").put("e2"))
                .put("exercisesDone", 2).put("means", means).put("rubricResults", 2)
                .put("confirmed", 2).put("challenged", 1).put("unavailable", 0);
        return SessionDebrief.fromJson(o);
    }

    /** The feedback-loop debrief carries the ratings table: title, gold numerals, zebra rows. */
    @Test
    public void feedbackDebriefRatingsTableIsGoldWithZebraRows() throws Exception {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        SessionDebrief debrief = scoredDebrief();
        assertNotNull(debrief);
        LinearLayout card = FeedbackLoopDebriefView.build(activity, debrief, null);
        assertNotNull(findTag(card, FeedbackLoopDebriefView.RATINGS_TAG));
        assertNotNull(findText(card, "SESSION RATINGS"));
        for (String numeral : new String[]{"7", "6", "8", "5"}) {
            TextView n = findText(card, numeral);
            assertNotNull(numeral, n);
            assertEquals(TrequoTokens.GOLD, n.getCurrentTextColor());
        }
        // The Test row (8, third domain row) is odd-numbered in the table, so it is zebra-raised.
        TextView eight = findText(card, "8");
        ViewGroup row = parentOf(card, eight);
        assertNotNull(row);
        assertTrue(row.getBackground() instanceof ColorDrawable);
        assertEquals(TrequoTheme.SURFACE_RAISED, ((ColorDrawable) row.getBackground()).getColor());
    }

    /** A session with no rubric scores has no ratings table and says so instead. */
    @Test
    public void feedbackDebriefWithoutRubricHasNoRatingsTable() throws Exception {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        JSONObject o = new JSONObject()
                .put("v", 1).put("sessionId", "2026-12-11").put("finishedAt", T0)
                .put("exercises", new org.json.JSONArray()).put("exercisesDone", 0)
                .put("rubricResults", 0);
        SessionDebrief debrief = SessionDebrief.fromJson(o);
        assertNotNull(debrief);
        LinearLayout card = FeedbackLoopDebriefView.build(activity, debrief, null);
        assertNull(findTag(card, FeedbackLoopDebriefView.RATINGS_TAG));
        assertNotNull(findText(card, "No feedback recorded this session."));
    }

    /** The verdict page's rubric numerals are editorial gold, with the short scale label. */
    @Test
    public void verdictRubricNumeralsAreEditorialGold() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        SessionDebriefView.Debrief d = new SessionDebriefView.Debrief();
        d.hasPractice = true;
        d.practiceModule = "Pressing trigger";
        d.practiceDate = "11 Dec 2026";
        d.practicePassed = "passed (AI estimate)";
        d.practiceScores = "application 7 · specificity 6 · evidence 8 · reflection 5 / 10";
        d.practiceApplication = 7;
        d.practiceSpecificity = 6;
        d.practiceEvidence = 8;
        d.practiceReflection = 5;
        d.nextStep = "Take the next decision scenario.";
        d.nextSessionLabel = "Session · 12 Dec 2026";
        SessionDebriefView view = SessionDebriefView.view(activity, d, () -> { });
        // R3 (13 Dec 2026): the verdict page's rubric is BroadcastUi.metricBar rows — one muted
        // axis label, the score as a single gold serif numeral in "7/10" form.
        assertNotNull(findText(view, "RUBRIC · AI ESTIMATE"));
        for (String numeral : new String[]{"7", "6", "8", "5"}) { // ratings table: bare numeral, axis label carries scale
            List<TextView> matches = findAllText(view, numeral);
            assertTrue(numeral, !matches.isEmpty());
            boolean gold = false;
            for (TextView n : matches) {
                if (n.getCurrentTextColor() == TrequoTokens.GOLD) gold = true;
            }
            assertTrue("numeral " + numeral + " must be editorial gold", gold);
        }
    }
}
