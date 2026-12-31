package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.util.HashMap;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Inline reader checks come from the lesson's own quiz; JVM structure checks only. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ReaderQuizChecksTest {
    private static final class Sink implements KnowledgeCheckHook.AnswerSink {
        final HashMap<String, Boolean> got = new HashMap<>();
        @Override public boolean isAnswered(String id) { return got.containsKey(id); }
        @Override public void onAnswered(String id, boolean ok) { got.put(id, ok); }
    }

    private static TextView find(View v, String text) {
        if (v instanceof TextView && ((TextView) v).getText().toString().equals(text)) return (TextView) v;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) {
            TextView t = find(((ViewGroup) v).getChildAt(i), text);
            if (t != null) return t;
        }
        return null;
    }

    @Test public void questionMapping() {
        assertEquals(-1, ReaderQuizChecks.questionFor(0));
        assertEquals(0, ReaderQuizChecks.questionFor(1));
        assertEquals(-1, ReaderQuizChecks.questionFor(2));
        assertEquals(1, ReaderQuizChecks.questionFor(3));
        assertEquals(2, ReaderQuizChecks.questionFor(5));
        assertEquals(-1, ReaderQuizChecks.questionFor(7));
    }

    @Test public void labelIsBilingual() {
        assertEquals("CHECK YOURSELF", ReaderQuizChecks.checkLabel(false));
        assertEquals("PR\u00dcFE DICH SELBST", ReaderQuizChecks.checkLabel(true));
    }

    @Test public void blankOrDuplicateOptionsShowNoCheck() throws Exception {
        org.json.JSONObject ok = new org.json.JSONObject(
                "{\"q\":\"Pick one?\",\"opts\":[\"A\",\"B\"],\"correct\":0}");
        assertTrue(ReaderQuizChecks.validItem(ok, ok.getJSONArray("opts"), 0));
        org.json.JSONObject blank = new org.json.JSONObject(
                "{\"q\":\"Pick one?\",\"opts\":[\"A\",\"  \"],\"correct\":0}");
        assertFalse(ReaderQuizChecks.validItem(blank, blank.getJSONArray("opts"), 0));
        org.json.JSONObject dup = new org.json.JSONObject(
                "{\"q\":\"Pick one?\",\"opts\":[\"Same\",\"same\"],\"correct\":0}");
        assertFalse(ReaderQuizChecks.validItem(dup, dup.getJSONArray("opts"), 0));
        assertFalse(ReaderQuizChecks.validItem(ok, ok.getJSONArray("opts"), 5));
    }

    @Test public void checkUsesTheLessonsOwnFirstQuizQuestionAndStoresTheAnswer() throws Exception {
        android.content.Context c = RuntimeEnvironment.getApplication();
        CurriculumRepository repo = new CurriculumRepository(c);
        String id = "f-13";
        org.json.JSONObject item = repo.lesson(id).getJSONArray("quiz").getJSONObject(0);
        ReaderQuizChecks checks = new ReaderQuizChecks(c);
        Sink sink = new Sink();
        View v = checks.createCheck(c, id, 1, sink);
        assertNotNull(v);
        assertEquals(ReaderQuizChecks.TAG, v.getTag());
        assertNotNull("question hero is the lesson's own, capped whole",
                find(v, ReaderQuizChecks.visibleWords(item.getString("q"), 14)));
        int correct = item.getInt("correct");
        TextView wrong = find(v, ReaderQuizChecks.visibleWords(
                item.getJSONArray("opts").getString((correct + 1) % item.getJSONArray("opts").length()), 6));
        wrong.performClick();
        assertEquals(Boolean.FALSE, sink.got.get("q0"));
        find(v, ReaderQuizChecks.visibleWords(item.getJSONArray("opts").getString(correct), 6)).performClick();
        assertEquals("first answer stays", Boolean.FALSE, sink.got.get("q0"));
        assertNull(checks.createCheck(c, id, 2, sink));
    }

    @Test public void checkWordsCappedDeWholeGoldOnce() {
        // Lesson17: visible caps whole (label 4 + question 14 +
        // first option 6 <= 25 above the fold), DE compounds step
        // the hero size down instead of breaking mid-word.
        assertEquals("one two three\u2026",
                ReaderQuizChecks.visibleWords("one two three four", 3));
        assertEquals("short", ReaderQuizChecks.visibleWords(" short ", 14));
        assertEquals(28f, ReaderQuizChecks.questionSpFor("Kurze Frage?", 1f), 0.01f);
        assertEquals(21f, ReaderQuizChecks.questionSpFor(
                "Pressingausloeser erkennen?", 1f), 0.01f);
        assertEquals(20f, ReaderQuizChecks.questionSpFor(
                "Verteidigungsverbundverschiebung erkennen?", 1f), 0.01f);
        assertTrue(ReaderQuizChecks.questionSpFor("Frage?", 1.3f) < 28f);
    }

    @Test public void answeredCheckShowsTheAnswerWhenReopened() throws Exception {
        android.content.Context c = RuntimeEnvironment.getApplication();
        new CurriculumRepository(c); // seed shared curriculum; cold peek would return no check
        Sink sink = new Sink();
        sink.got.put("q0", true);
        View v = new ReaderQuizChecks(c).createCheck(c, "f-13", 1, sink);
        assertNotNull(v);
        boolean shown = false;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) {
            View ch = ((ViewGroup) v).getChildAt(i);
            if (ch instanceof TextView && ((TextView) ch).getText().toString().startsWith("Answered earlier")) shown = ch.getVisibility() == View.VISIBLE;
        }
        assertTrue(shown);
    }
}
