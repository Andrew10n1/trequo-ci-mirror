package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import androidx.test.core.app.ApplicationProvider;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

/**
 * Immersive learning environment: five authored phases, adaptive start from stored evidence, real tactical
 * consequences and no navigation clutter. JVM/Robolectric structure checks only; no pixel or device claim.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
public class ImmersivePhaseSessionTest {
    private static final String LESSON = "l4-27";

    private static void seed(String key, String value) {
        new PitchCraftStore(ApplicationProvider.getApplicationContext()).put(key, value);
    }

    private static MainActivity bootLearn() {
        MainActivity a = HubSmokeSupport.boot();
        HubSmokeSupport.tapNav(a, "Learn");
        ShadowLooper.idleMainLooper();
        return a;
    }

    private static View session(MainActivity a) {
        for (View v : HubSmokeSupport.all(a.getWindow().getDecorView()))
            if ("immersive.phase-session".equals(v.getTag())) return v;
        return null;
    }

    private static View tagged(View root, String tag) {
        for (View v : HubSmokeSupport.all(root)) if (tag.equals(v.getTag())) return v;
        return null;
    }

    private static TextView exact(View root, String text) {
        for (View v : HubSmokeSupport.all(root))
            if (v instanceof TextView && !(v instanceof Button) && text.contentEquals(((TextView) v).getText())) return (TextView) v;
        return null;
    }

    /**
     * First Button whose visible label equals the string, else whose authored label (content
     * description) does. Rework R1 (13 Dec 2026) draws decision options as "A   &lt;option&gt;" and
     * the session close control as "✕", so the authored text is the description on those.
     */
    private static Button button(View root, String text) {
        for (View v : HubSmokeSupport.all(root))
            if (v instanceof Button && text.contentEquals(((Button) v).getText())) return (Button) v;
        for (View v : HubSmokeSupport.all(root))
            if (v instanceof Button && text.contentEquals(String.valueOf(v.getContentDescription()))) return (Button) v;
        return null;
    }

    private static void tap(View v) {
        assertNotNull("missing control", v);
        v.performClick();
        ShadowLooper.idleMainLooper();
    }

    private static void tapText(View root, String label) {
        for (View v : HubSmokeSupport.all(root)) {
            if (v instanceof TextView && label.contentEquals(((TextView) v).getText())) {
                v.performClick();
                ShadowLooper.idleMainLooper();
                return;
            }
        }
        throw new AssertionError("no text control " + label);
    }

    private static void openSession(MainActivity a) {
        tapText(a.body, "Enter the learning environment");
    }

    @Test public void planHasFiveAuthoredPhasesAndStartsAtEntryWithoutEvidence() throws Exception {
        MainActivity a = bootLearn();
        ImmersivePhasePlan.Plan plan = ImmersivePhasePlan.build(a.curriculum, new StoreKeyValue(a.store), LESSON);
        assertEquals("ENTER,SEE,DECIDE,APPLY,RETAIN", ImmersivePhasePlan.PHASES);
        for (String phase : ImmersivePhasePlan.PHASES.split(",")) assertNotNull("phase " + phase + " needs authored data", plan.phase(phase));
        assertEquals("ENTER", plan.phases.get(plan.start).name);
        assertTrue(plan.reason.contains("No stored evidence yet"));
        assertFalse("no invented weakness", plan.reason.contains("weakness"));
    }

    @Test public void savedQuizResultSelectsRetentionFirstWithAnHonestReason() throws Exception {
        seed("quiz." + LESSON, "1/4");
        MainActivity a = bootLearn();
        ImmersivePhasePlan.Plan plan = ImmersivePhasePlan.build(a.curriculum, new StoreKeyValue(a.store), LESSON);
        assertEquals("RETAIN", plan.phases.get(plan.start).name);
        assertTrue("reason must quote the saved result", plan.reason.contains("1 of 4"));
        assertFalse("a result is not a labelled weakness", plan.reason.contains("weakness"));
    }

    @Test public void overlayReplacesTheLearningEnvironmentWithoutNavigation() {
        MainActivity a = bootLearn();
        View entry = tagged(a.body, "immersive.session-entry");
        assertNotNull("Learn must offer one editorial entry into the learning environment", entry);
        String id = ImmersiveJourney.sessionLessonId(a);
        assertTrue("reason comes from real evidence", ImmersiveJourney.sessionReason(a, a.curriculum, new StoreKeyValue(a.store), id).contains("No stored evidence"));
        openSession(a);

        View overlay = session(a);
        assertNotNull("a full-screen learning environment opens", overlay);
        ViewGroup decor = (ViewGroup) a.getWindow().getDecorView();
        assertEquals("overlay covers the whole environment", decor.getChildAt(decor.getChildCount() - 1), overlay);
        assertEquals(ViewGroup.LayoutParams.MATCH_PARENT, overlay.getLayoutParams().height);
        assertNotNull("phase rail", tagged(overlay, "immersive.phase-rail"));
        assertNotNull("only one phase is shown at a time", tagged(overlay, "immersive.phase-body"));
        assertTrue("the first phase is the authored entry", HubSmokeSupport.hasText(overlay, "01 / ENTER"));
        assertFalse("no generic hub cards inside the environment", HubSmokeSupport.hasText(overlay, "8 tracks"));
    }

    @Test public void phasesAdvanceProgressivelyAndDecisionShowsAnAuthoredConsequence() {
        MainActivity a = bootLearn();
        String id = ImmersiveJourney.sessionLessonId(a);
        JSONObject selected = a.curriculum.lesson(id);
        openSession(a);
        View overlay = session(a);
        tap(button(overlay, "Enter the situation"));
        assertTrue("SEE reveals the authored scene caption",
                HubSmokeSupport.hasText(overlay, selected.optJSONArray("scenes").optJSONObject(0).optString("cap")));
        tap(button(overlay, "Continue"));
        assertTrue("DECIDE asks for a real choice", HubSmokeSupport.hasText(overlay, "YOUR DECISION"));

        JSONObject item = ImmersivePhasePlan.build(a.curriculum, new StoreKeyValue(a.store), id)
                .phase("DECIDE").quizItem;
        String wrong = item.optJSONArray("opts").optString(item.optInt("correct") == 0 ? 1 : 0);
        tap(button(overlay, wrong));
        assertNotNull("an authored consequence follows the choice", tagged(overlay, "immersive.consequence"));
        assertTrue("consequence is authored material, not invented feedback",
                HubSmokeSupport.hasText(overlay, item.optString("why")));
        tap(button(overlay, "Continue"));
        assertTrue("APPLY carries the authored practical task",
                HubSmokeSupport.hasText(overlay, selected.optString("practicalTask")));
    }

    @Test public void retentionRecordsTheRealAnswerWithoutClaimingMastery() {
        // Seed the weak result on the lesson today's plan opens (the one Learn shows), not a fixed id.
        MainActivity a = bootLearn();
        String lesson = ImmersiveJourney.sessionLessonId(a);
        seed("quiz." + lesson, "1/4");
        assertEquals("the weak result does not move the session lesson", lesson, ImmersiveJourney.sessionLessonId(a));
        int before = a.store.getInt("mastery." + lesson, 0);
        openSession(a);
        View overlay = session(a);
        assertTrue("weak saved result starts at RETAIN", HubSmokeSupport.hasText(overlay, "05 / RETAIN"));
        ImmersivePhasePlan.Plan plan = ImmersivePhasePlan.build(a.curriculum, new StoreKeyValue(a.store), lesson);
        JSONObject item = plan.phase("RETAIN").quizItem;
        String correct = item.optJSONArray("opts").optString(item.optInt("correct"));
        tap(button(overlay, correct));
        String log = new PitchCraftStore(a).get("retrieval.log.v1", "[]");
        assertTrue("real answer is logged for later recall", log.contains(lesson) && log.contains("\"correct\":true"));
        assertTrue("authored explanation is shown", HubSmokeSupport.hasText(overlay, item.optString("why")));
        assertEquals("a recall check never grants mastery", before, a.store.getInt("mastery." + lesson, 0));
    }

    @Test public void decisionCannotBeSkippedAndOnlyTheFirstChoiceLocks() {
        MainActivity a = bootLearn();
        openSession(a);
        View overlay = session(a);
        tap(button(overlay, "Enter the situation"));
        tap(button(overlay, "Continue"));
        assertTrue("DECIDE asks for a real choice", HubSmokeSupport.hasText(overlay, "YOUR DECISION"));
        Button next = button(overlay, "Continue");
        assertNotNull("DECIDE keeps its way on", next);
        assertFalse("Continue cannot skip the decision commit", next.isEnabled());
        assertTrue("the gate says what is needed", HubSmokeSupport.hasText(overlay, "Choose one to continue"));

        JSONObject item = ImmersivePhasePlan.build(a.curriculum, new StoreKeyValue(a.store),
                ImmersiveJourney.sessionLessonId(a)).phase("DECIDE").quizItem;
        String first = item.optJSONArray("opts").optString(0);
        tap(button(overlay, first));
        assertTrue("committing the choice unlocks the way on", button(overlay, "Continue").isEnabled());
        assertEquals("the commit prompt is hidden once committed", View.GONE, hintView(overlay).getVisibility());
    }

    @Test public void retentionLogsTheRetrievalOnceAndReTapsAreInert() {
        // Seed the weak result on the lesson today's plan opens (the one Learn shows), not a fixed id.
        MainActivity a = bootLearn();
        String lesson = ImmersiveJourney.sessionLessonId(a);
        seed("quiz." + lesson, "1/4");
        assertEquals("the weak result does not move the session lesson", lesson, ImmersiveJourney.sessionLessonId(a));
        openSession(a);
        View overlay = session(a);
        assertTrue("weak saved result starts at RETAIN", HubSmokeSupport.hasText(overlay, "05 / RETAIN"));
        JSONObject item = ImmersivePhasePlan.build(a.curriculum, new StoreKeyValue(a.store), lesson)
                .phase("RETAIN").quizItem;
        String correct = item.optJSONArray("opts").optString(item.optInt("correct"));
        tap(button(overlay, correct));
        tap(button(overlay, correct));
        String log = new PitchCraftStore(a).get("retrieval.log.v1", "[]");
        assertEquals("one recall attempt is recorded once, never per re-tap",
                1, occurrences(log, lesson));
    }

    private static int occurrences(String haystack, String needle) {
        int n = 0;
        for (int at = haystack.indexOf(needle); at >= 0; at = haystack.indexOf(needle, at + needle.length())) n++;
        return n;
    }

    private static View hintView(View root) {
        if (root instanceof TextView
                && "Choose one to continue".contentEquals(((TextView) root).getText())) return root;
        if (root instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) root;
            for (int i = 0; i < g.getChildCount(); i++) {
                View found = hintView(g.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }

    @Test public void exitRemovesTheEnvironmentAndRestoresTheHub() {
        MainActivity a = bootLearn();
        openSession(a);
        assertNotNull(session(a));
        tap(button(session(a), "Exit"));
        assertEquals(null, session(a));
        assertEquals("learn", a.page);
    }
}
