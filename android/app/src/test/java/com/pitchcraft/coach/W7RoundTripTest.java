package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import java.util.Arrays;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

/** Create, save, close and reopen checks. Each "reopen" builds a brand new MainActivity on the same SharedPreferences file. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class W7RoundTripTest {
    private static MainActivity open(String destination) {
        MainActivity a = HubSmokeSupport.boot();
        HubSmokeSupport.tapNav(a, "Create");
        if ("Session Builder".equals(destination)) {
            // Visual-first Create hub: Session Builder is the hero action, not a grid card.
            // An empty plan offers "Start a session"; a saved plan offers "Continue the plan".
            View hero = HubSmokeSupport.buttonStarting(a.body, "Start a session");
            if (hero == null) hero = HubSmokeSupport.buttonStarting(a.body, "Continue the plan");
            HubSmokeSupport.tap(HubSmokeSupport.nonNull("Session Builder hero action", hero));
        } else if ("Model map".equals(destination)) {
            // The model map is the "My team · Tactics" door on My team (players), not Create (16 Dec 2026).
            a.showPage("players");
            ShadowLooper.idleMainLooper();
            HubSmokeSupport.tap(HubSmokeSupport.nonNull("Tactics door", HubSmokeSupport.textContaining(a.body, "Shape and principles in play")));
        } else if ("Tactical Board".equals(destination)) {
            a.showPage("board"); // classic board; Create card opens boardpro (fix162)
            ShadowLooper.idleMainLooper();
        } else {
            HubSmokeSupport.tap(HubSmokeSupport.nonNull(destination, HubSmokeSupport.descStarting(a.body, destination)));
        }
        return a;
    }

    private static PitchBoardView board(MainActivity a) {
        for (View v : HubSmokeSupport.all(a.body)) if (v instanceof PitchBoardView) return (PitchBoardView) v;
        throw new AssertionError("No PitchBoardView");
    }

    @Test public void sessionSurvivesReopen() {
        MainActivity a = open("Session Builder");
        HubSmokeSupport.editWithHint(a.body, "Session title").setText("Pressing U14");
        // Test updated to the redesign (19fec325 CreateHub, chapters): the add form opens from the
        // "Add a chapter to this session" icon (:451-455), the chapter row reads "Chapter N: name, M
        // minutes" (:326) and the total stands in "THE SESSION · N CHAPTER · M MINUTES" (:272).
        HubSmokeSupport.tap(HubSmokeSupport.descStarting(a.body, "Just create a chapter (skip the ladder)"));
        ShadowLooper.idleMainLooper();
        HubSmokeSupport.justCreateField(a.body, "Chapter name").setText("Rondo");
        HubSmokeSupport.justCreateField(a.body, "Minutes").setText("15");
        HubSmokeSupport.justCreateField(a.body, "Coaching focus / constraint").setText("Two touch");
        HubSmokeSupport.button(a.body, "Add chapter").performClick();
        ShadowLooper.idleMainLooper();
        MainActivity b = open("Session Builder");
        assertEquals("Pressing U14", HubSmokeSupport.editWithHint(b.body, "Session title").getText().toString());
        assertTrue(HubSmokeSupport.descStarting(b.body, "Chapter 1: Rondo, 15 minutes") != null);
        assertEquals("1", HubSmokeSupport.statValue(b.body, "Chapters"));
        assertEquals("15", HubSmokeSupport.statValue(b.body, "Minutes"));
    }

    @Test public void gameModelPrincipleSurvivesReopen() {
        MainActivity a = open("Model map");
        GameModelRules.Area area = GameModelRules.topLevel().get(0);
        HubSmokeSupport.buttonStarting(a.body, area.label).performClick();
        ShadowLooper.idleMainLooper();
        Button add = HubSmokeSupport.button(a.body, "Add to " + area.label);
        HubSmokeSupport.editWithHint(a.body, "Add a principle")
                .setText("Counter-press for five seconds");
        add.performClick();
        ShadowLooper.idleMainLooper();
        MainActivity b = open("Model map");
        HubSmokeSupport.buttonStarting(b.body, area.label).performClick();
        ShadowLooper.idleMainLooper();
        assertTrue(HubSmokeSupport.hasText(b.body, "1. Counter-press for five seconds"));
    }

    @Test public void boardScenarioSurvivesReopenWithPhases() {
        MainActivity a = open("Tactical Board");
        PitchBoardView v = board(a);
        v.setScenarioName("W7 press trap");
        HubSmokeSupport.descButton(a.body, "Add phase").performClick();
        ShadowLooper.idleMainLooper();
        int phases = v.phaseCount();
        v.saveScenario();
        MainActivity b = open("Tactical Board");
        PitchBoardView w = board(b);
        int idx = Arrays.asList(w.scenarioNames()).indexOf("W7 press trap");
        assertTrue("scenario listed after reopen", idx >= 0);
        assertTrue(w.loadScenario(idx));
        assertEquals(phases, w.phaseCount());
        assertEquals("W7 press trap", w.scenarioName());
    }

    @Test public void legacyAndUnknownPreferencesArePreserved() {
        android.content.SharedPreferences p = RuntimeEnvironment.getApplication().getSharedPreferences("pitchcraft", Context.MODE_PRIVATE);
        p.edit().putString("legacy.key.keep", "kept").putString("session.title", "Old title").putString(TrequoTheme.ACCENT_KEY, "pitch_green").commit();
        MainActivity a = open("Session Builder");
        HubSmokeSupport.editWithHint(a.body, "Learning objective").setText("Obj");
        MainActivity b = open("Session Builder");
        assertEquals("Old title", HubSmokeSupport.editWithHint(b.body, "Session title").getText().toString());
        assertEquals("kept", p.getString("legacy.key.keep", ""));
        assertEquals("pitch_green", p.getString(TrequoTheme.ACCENT_KEY, ""));
        assertEquals("Obj", p.getString("session.objective", ""));
    }
}
