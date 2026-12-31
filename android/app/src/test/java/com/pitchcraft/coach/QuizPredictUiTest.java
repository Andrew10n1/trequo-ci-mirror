package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Phase 4 UI draft tests (lane D staging): no pre-commit leakage, stepped
 * commit → reveal, honesty markers, blocker accrual exclusion, 48dp targets,
 * TalkBack traversal chain, self-assessment as self-report.
 * Draft only until run under the Android/JVM gate on the exact candidate.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class QuizPredictUiTest {

    private static final String MODEL = "MODEL-ANSWER-TEXT";
    private static final String QUOTE = "exact source wording";

    private static final class MapKv implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) {
            String v = map.get(key);
            return v == null ? fallback : v;
        }
        public void put(String key, String value) { map.put(key, value); }
    }

    private static JSONObject asset() throws Exception {
        return new JSONObject("{"
                + "\"schemaVersion\":1,\"count\":2,\"checkNeeded\":1,\"blockers\":1,"
                + "\"items\":["
                + "{\"id\":\"f-01-predict-1\",\"lessonId\":\"f-01\",\"prompt\":\"Predict?\","
                + "\"answerKeyStatus\":\"authored-rubric-from-final-claim\","
                + "\"checkNeeded\":true,\"accrualExcluded\":false},"
                + "{\"id\":\"a-21-predict-1\",\"lessonId\":\"a-21\",\"prompt\":\"Predict 2?\","
                + "\"answerKeyStatus\":\"authored-rubric-blocker-pending-owner-approval\","
                + "\"checkNeeded\":false,\"accrualExcluded\":true}],"
                + "\"rubrics\":{"
                + "\"f-01-predict-1\":{\"modelAnswer\":\"" + MODEL + "\",\"exactQuote\":\"" + QUOTE + "\","
                + "\"synthesisLabelled\":true,\"sourceLinks\":[\"https://example.org\"]},"
                + "\"a-21-predict-1\":{\"modelAnswer\":\"BLOCKER-MODEL\",\"exactQuote\":\"\","
                + "\"synthesisLabelled\":false,\"sourceLinks\":[]}}}");
    }

    private Activity activity() {
        return Robolectric.buildActivity(Activity.class).create().get();
    }

    private static List<View> walk(View root) {
        List<View> out = new ArrayList<>();
        out.add(root);
        if (root instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) root;
            for (int i = 0; i < g.getChildCount(); i++) out.addAll(walk(g.getChildAt(i)));
        }
        return out;
    }

    private static String allText(View root) {
        StringBuilder sb = new StringBuilder();
        for (View v : walk(root)) {
            if (v instanceof TextView) sb.append(((TextView) v).getText()).append('\n');
            if (v.getContentDescription() != null) sb.append(v.getContentDescription()).append('\n');
            if (v instanceof EditText && ((EditText) v).getHint() != null) {
                sb.append(((EditText) v).getHint()).append('\n');
            }
        }
        return sb.toString();
    }

    private static Button buttonWith(View root, String label) {
        for (View v : walk(root)) {
            if (v instanceof Button && label.equals(String.valueOf(((Button) v).getText()))) {
                return (Button) v;
            }
        }
        return null;
    }

    private static EditText firstField(View root) {
        for (View v : walk(root)) if (v instanceof EditText) return (EditText) v;
        return null;
    }

    @Test public void noAnswerLeakageBeforeCommitOrReveal() throws Exception {
        QuizPredictStore.resetForTests();
        QuizPredictStore.load(asset());
        MapKv kv = new MapKv();
        View root = QuizPredictUi.build(activity(), kv, QuizPredictStore.byId("f-01-predict-1"));
        assertNotNull(root);
        String before = allText(root);
        assertTrue(before.contains("Predict?"));
        assertFalse("modelAnswer must not be in hierarchy pre-commit", before.contains(MODEL));
        assertFalse("exactQuote must not leak pre-commit", before.contains(QUOTE));
        assertFalse(before.contains("example.org"));

        // Empty commit is refused and still reveals nothing.
        buttonWith(root, "Commit my answer").performClick();
        assertFalse(QuizPredictStore.hasCommitted(kv, "f-01-predict-1"));
        assertFalse(allText(root).contains(MODEL));

        // Commit locks the original; rubric still absent until explicit reveal.
        firstField(root).setText("my decision + reason");
        buttonWith(root, "Commit my answer").performClick();
        assertEquals("my decision + reason",
                QuizPredictStore.committedText(kv, "f-01-predict-1"));
        String committed = allText(root);
        assertTrue(committed.contains("my decision + reason"));
        assertFalse("committed is not revealed", committed.contains(MODEL));

        buttonWith(root, "Reveal the model answer").performClick();
        String revealed = allText(root);
        assertTrue(revealed.contains(MODEL));
        assertTrue(revealed.contains(QUOTE));
        assertTrue("checkNeeded marker", revealed.contains("Source check pending"));
        assertTrue("synthesis label verbatim",
                revealed.contains("Trequo synthesis (labelled, no external page)"));
        assertTrue("self-report labelled, not a score", revealed.contains("not a score"));
    }

    @Test public void blockerOutOfRotationEntirely() throws Exception {
        QuizPredictStore.resetForTests();
        QuizPredictStore.load(asset());
        // Audit C-01: the blocker item cannot be reached at all.
        assertNull(QuizPredictStore.byId("a-21-predict-1"));
        assertTrue(QuizPredictStore.forLesson("a-21").isEmpty());
        assertEquals(1, QuizPredictStore.blockedCount());
        // Defence in depth: the accrual gate still refuses a flagged item.
        QuizPredictStore.Item blocker = new QuizPredictStore.Item();
        blocker.id = "a-21-predict-1";
        blocker.accrualExcluded = true;
        assertFalse(QuizPredictUi.countsTowardAccrual(blocker));
        assertTrue(QuizPredictUi.countsTowardAccrual(QuizPredictStore.byId("f-01-predict-1")));
        assertFalse(QuizPredictUi.countsTowardAccrual(null));
    }

    @Test public void selfAssessmentStoredAndEditPreservesOriginal() throws Exception {
        QuizPredictStore.resetForTests();
        QuizPredictStore.load(asset());
        MapKv kv = new MapKv();
        QuizPredictStore.commit(kv, "f-01-predict-1", "original");
        View root = QuizPredictUi.build(activity(), kv, QuizPredictStore.byId("f-01-predict-1"));
        buttonWith(root, "Reveal the model answer").performClick();
        buttonWith(root, "Partly matched").performClick();
        assertEquals("partly", QuizPredictStore.selfAssessment(kv, "f-01-predict-1"));
        assertTrue(allText(root).contains("Selected: Partly matched"));

        firstField(root).setText("revised after reveal");
        buttonWith(root, "Save edit").performClick();
        assertEquals("original", QuizPredictStore.committedText(kv, "f-01-predict-1"));
        assertEquals("revised after reveal", QuizPredictStore.editedText(kv, "f-01-predict-1"));
    }

    @Test public void guidedNextStepAfterRevealConsultsAccrualGate() throws Exception {
        QuizPredictStore.resetForTests();
        QuizPredictStore.load(asset());
        QuizPredictStore.Item eligible = QuizPredictStore.byId("f-01-predict-1");
        QuizPredictStore.Item blocker = new QuizPredictStore.Item();
        blocker.id = "a-21-predict-1";
        blocker.accrualExcluded = true;
        // Pure mapping: no self-report yet still guides, never dead-ends.
        assertEquals(QuizPredictStrings.NEXT_CHOOSE,
                QuizPredictUi.nextStepKey(eligible, ""));
        assertEquals(QuizPredictStrings.NEXT_MATCHED,
                QuizPredictUi.nextStepKey(eligible, "matched"));
        assertEquals(QuizPredictStrings.NEXT_MATCHED_BLOCKER,
                QuizPredictUi.nextStepKey(blocker, "matched"));
        assertEquals(QuizPredictStrings.NEXT_PARTLY,
                QuizPredictUi.nextStepKey(eligible, "partly"));
        assertEquals(QuizPredictStrings.NEXT_MISSED,
                QuizPredictUi.nextStepKey(eligible, "missed"));
        assertEquals(QuizPredictStrings.NEXT_MATCHED_BLOCKER,
                QuizPredictUi.nextStepKey(null, "matched"));

        // UI: next step is present after reveal and follows the self-report.
        MapKv kv = new MapKv();
        QuizPredictStore.commit(kv, "f-01-predict-1", "original");
        View root = QuizPredictUi.build(activity(), kv, eligible);
        assertFalse("no next step before reveal",
                allText(root).contains("Next step:"));
        buttonWith(root, "Reveal the model answer").performClick();
        assertTrue(allText(root).contains("rate how close you were"));
        buttonWith(root, "Matched").performClick();
        String matched = allText(root);
        assertTrue(matched.contains("eligible for completion credit"));
        assertTrue(matched.contains("not a score"));
        buttonWith(root, "Missed").performClick();
        assertTrue(allText(root).contains("revisit this lesson"));

        // Blocker items are out of rotation (audit C-01): no UI path
        // builds one, and the pure mapping above stays honest if one
        // ever slips through.
    }

    @Test public void targets48dpAndTraversalChainPinned() throws Exception {
        QuizPredictStore.resetForTests();
        QuizPredictStore.load(asset());
        Activity a = activity();
        View root = QuizPredictUi.build(a, new MapKv(), QuizPredictStore.byId("f-01-predict-1"));
        int minPx = Math.round(48 * a.getResources().getDisplayMetrics().density);
        List<View> views = walk(root);
        for (View v : views) {
            if (v instanceof Button || v instanceof EditText) {
                assertTrue("48dp target", v.getMinimumHeight() >= minPx
                        || ((TextView) v).getMinHeight() >= minPx);
            }
        }
        // Child order = TalkBack order, pinned with traversal links.
        ViewGroup group = (ViewGroup) root;
        for (int i = 0; i + 1 < group.getChildCount(); i++) {
            assertEquals(group.getChildAt(i + 1).getId(),
                    group.getChildAt(i).getAccessibilityTraversalBefore());
            assertEquals(group.getChildAt(i).getId(),
                    group.getChildAt(i + 1).getAccessibilityTraversalAfter());
        }
    }

    @Test public void predictWordsCappedDeWholeHeroSp() throws Exception {
        // Lesson19: visible caps whole, DE compound hero step-down,
        // framed hero present, 64dp floor.
        assertEquals("one two three\u2026",
                QuizPredictUi.visibleWords("one two three four", 3));
        assertEquals("short", QuizPredictUi.visibleWords(" short ", 8));
        assertEquals(24f, QuizPredictUi.heroSpFor("Kurzer Begriff", 1f), 0.01f);
        assertEquals(20f, QuizPredictUi.heroSpFor(
                "Pressingausloeser erkennen", 1f), 0.01f);
        assertEquals(18f, QuizPredictUi.heroSpFor(
                "Verteidigungsverbundverschiebung erkennen", 1f), 0.01f);
        assertTrue(QuizPredictUi.heroSpFor("Begriff", 1.85f) < 24f);
        assertEquals(64, QuizPredictUi.MIN_TARGET_DP);
        QuizPredictStore.resetForTests();
        QuizPredictStore.load(asset());
        View root = QuizPredictUi.build(activity(), new MapKv(),
                QuizPredictStore.byId("f-01-predict-1"));
        assertNotNull(root.findViewWithTag("lesson-predict-hero"));
    }

    @Test public void unavailableStoreHidesFeatureAndStringsParity() throws Exception {
        QuizPredictStore.resetForTests();
        assertNull(QuizPredictUi.build(activity(), new MapKv(), null));
        QuizPredictStore.load(new JSONObject("{\"schemaVersion\":1,\"items\":[],\"rubrics\":{}}"));
        QuizPredictStore.Item ghost = new QuizPredictStore.Item();
        ghost.id = "nope";
        assertNull("no fake items", QuizPredictUi.build(activity(), new MapKv(), ghost));
        // Chrome strings live in resources now: EN base and DE resolve for real.
        assertEquals("Predict first", activity().getString(QuizPredictStrings.HEADING));
        android.content.res.Configuration de = new android.content.res.Configuration(
                activity().getResources().getConfiguration());
        de.setLocale(java.util.Locale.GERMAN);
        assertEquals("Erst vorhersagen", activity().createConfigurationContext(de)
                .getString(QuizPredictStrings.HEADING));
        assertEquals(QuizPredictUi.Phase.PROMPT, QuizPredictUi.phase(false, true));
        assertEquals(QuizPredictUi.Phase.COMMITTED, QuizPredictUi.phase(true, false));
        assertEquals(QuizPredictUi.Phase.REVEALED, QuizPredictUi.phase(true, true));
    }
}
