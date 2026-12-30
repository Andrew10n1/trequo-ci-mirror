package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.view.View;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** The cycle's session stage points at Drill Library drills by keyword overlap only, and says so. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CycleRelatedDrillsTest {
    private static MainActivity sessionStage(String problem) throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        a.analyse.startWorkflow(new JSONArray().put(new JSONObject().put("type", "Goal").put("minute", 12)), problem);
        a.analyse.saveWorkflowStage("board", new JSONObject().put("v", "b"));
        a.showPage("session");
        return a;
    }

    private static int tagged(MainActivity a) {
        int n = 0;
        for (View v : HubSmokeSupport.all(a.body))
            if (v.getTag() != null && v.getTag().toString().startsWith("related-drill:")) n++;
        return n;
    }

    private static boolean has(MainActivity a, String id) {
        for (View v : HubSmokeSupport.all(a.body)) if (("related-drill:" + id).equals(String.valueOf(v.getTag()))) return true;
        return false;
    }

    private static ActivityStage.ChoiceField focusSpinner(MainActivity a) {
        for (View v : HubSmokeSupport.all(a.body)) if (v instanceof ActivityStage.ChoiceField
                && v.getContentDescription() != null
                && v.getContentDescription().toString().startsWith("Coaching idea:"))
            return (ActivityStage.ChoiceField) v;
        throw new AssertionError("focus picker missing");
    }

    private static void choose(MainActivity a, String name) {
        focusSpinner(a).performClick();
        org.robolectric.shadows.ShadowLooper.idleMainLooper();
        HubSmokeSupport.tapSheet(name);
        org.robolectric.shadows.ShadowLooper.idleMainLooper();
    }

    private static List<String> ids(String concept) {
        java.util.ArrayList<String> out = new java.util.ArrayList<>();
        for (DrillLibraryData.Match m : DrillLibraryData.forConcept(concept)) out.add(m.drill.id);
        return out;
    }

    @Test public void nothingIsSuggestedUntilTheCoachPicksAnIdea() throws Exception {
        MainActivity a = sessionStage("Our pressing triggers are late and the opponent plays through our press.");
        assertEquals("typed text is never read", 0, tagged(a));
        assertTrue(HubSmokeSupport.hasText(a.body, "Pick the coaching idea this plan trains"));
        assertTrue(HubSmokeSupport.hasText(a.body, "Open Drill Library"));
    }

    @Test public void proseThatOnlyLooksLikeAConceptSuggestsNothing() throws Exception {
        String[] misleading = {"The local press criticised our defensive shape.", "She scored from the back post.",
                "We finish training with a warm-down.", "Their striker shot wide from six yards.",
                "Regain your confidence after exams.", "He counters the argument with a clever point."};
        for (String problem : misleading) assertEquals(problem, 0, tagged(sessionStage(problem)));
    }

    @Test public void pickingPressingShowsOnlyThePressingDrills() throws Exception {
        MainActivity a = sessionStage("Our team struggles to keep a clear plan in games.");
        choose(a, "Pressing together");
        assertTrue(has(a, "press"));
        assertTrue(has(a, "seeger-presszones"));
        assertFalse(has(a, "rondo"));
        assertFalse(has(a, "boxshape"));
        assertEquals(2, tagged(a));
        assertTrue(HubSmokeSupport.hasText(a.body, "trains the team to press together"));
    }

    @Test public void drillCardsCarryOwnMetaWhyAndOneDescription() throws Exception {
        MainActivity a = sessionStage("Our team struggles to keep a clear plan in games.");
        choose(a, "Pressing together");
        // Both cards share the concept reason; each must still show its
        // own meta/why (cd renders showed identical flat cards), carry a
        // single content description, and fake no button role.
        java.util.Set<String> descriptions = new java.util.HashSet<>();
        int cards = 0;
        for (View v : HubSmokeSupport.all(a.body))
            if (v.getTag() != null && v.getTag().toString().startsWith("related-drill:")) {
                cards++;
                assertNotNull(v.getContentDescription());
                descriptions.add(v.getContentDescription().toString());
                assertFalse("informational card, no fake button", v.isClickable());
            }
        assertEquals(2, cards);
        assertEquals("cards differ beyond the shared reason", 2, descriptions.size());
        for (String d : descriptions) {
            assertTrue(d, d.contains("players"));
            assertTrue(d, d.contains("trains the team to press together"));
        }
        assertTrue(HubSmokeSupport.hasText(a.body, "01"));
        assertTrue(HubSmokeSupport.hasText(a.body, "02"));
    }

    @Test public void changingTheIdeaReplacesTheList() throws Exception {
        MainActivity a = sessionStage("Our team struggles to keep a clear plan in games.");
        choose(a, "Pressing together");
        choose(a, "Keeping possession");
        assertTrue(has(a, "rondo"));
        assertFalse(has(a, "press"));
    }

    @Test public void theChoiceIsRememberedWhenTheStageIsReopened() throws Exception {
        MainActivity a = sessionStage("Our team struggles to keep a clear plan in games.");
        choose(a, "Finishing");
        assertEquals("Finishing", a.store.get("cycle.drillFocus", ""));
        a.showPage("session");
        org.robolectric.shadows.ShadowLooper.idleMainLooper();
        assertTrue(has(a, "finbox"));
    }

    @Test public void mappingsMatchWhatEachDrillActuallyTrains() {
        assertEquals(java.util.Arrays.asList("buildup"), ids("Building up from the back"));
        assertFalse("linebreak is vertical passing, not build-up", ids("Building up from the back").contains("linebreak"));
        assertEquals(java.util.Arrays.asList("overlap"), ids("Overlapping runs on the wing"));
        assertTrue(ids("Passing under an overload").contains("seeger-5v3"));
        assertTrue(ids("Scanning and quick decisions").contains("wein-2v2-four-goals"));
    }

    @Test public void everyConceptHasRealDrillsAndUnknownNamesGiveNone() {
        for (String name : DrillLibraryData.conceptNames()) {
            assertFalse(name, DrillLibraryData.forConcept(name).isEmpty());
            for (DrillLibraryData.Match m : DrillLibraryData.forConcept(name)) assertNotNull(m.drill);
        }
        assertEquals(12, DrillLibraryData.conceptNames().size()); // "Defending a 1v1" removed with its U8-U10 drills (16 Dec 2026)
        assertTrue(DrillLibraryData.forConcept("pressing").isEmpty());
        assertTrue(DrillLibraryData.forConcept("").isEmpty());
        assertTrue(DrillLibraryData.forConcept(null).isEmpty());
    }

    @Test public void openDrillLibraryButtonStartsTheLibraryScreen() throws Exception {
        MainActivity a = sessionStage("Our team struggles to keep a clear plan in games.");
        android.widget.Button open = HubSmokeSupport.nonNull("open", HubSmokeSupport.button(a.body, "Open Drill Library"));
        HubSmokeSupport.tap(open);
        android.content.Intent started = org.robolectric.Shadows.shadowOf(a).getNextStartedActivity();
        assertNotNull(started);
        assertEquals(DrillLibraryActivity.class.getName(), started.getComponent().getClassName());
    }
}
