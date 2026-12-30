package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.widget.TextView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.util.ArrayList;
import java.util.List;

/**
 * Match Simulator wiring (Lane 5, 2026-12-03): the "matchsim" page is registered in
 * MainActivity, its parent is the Decision Trainer, System Back returns there, and the
 * Decision Trainer and Analyse hub entries navigate to it. The debrief seam helpers
 * (final state, match id) are pinned here too.
 *
 * <p>Written, not run: no compile, test run, device or CI was available in this lane.
 * The tests also only compile once Lanes 1–4 are in the tree, the two
 * {@code OpponentProfile} versions are merged into one (see wiring/CONTRACT.md §2.5),
 * Lane 3's {@code OnFullTimeListener} carries the decisions list (CONTRACT.md §6),
 * and the feedback-loop lane's types are present (CONTRACT.md §6);
 * until then {@code showPage("matchsim")} has no setup screen to render.
 * JVM/Robolectric structure checks only; no pixel or device claim.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
public class MatchSimulatorWiringTest {

    private static MainActivity boot() {
        MainActivity a = HubSmokeSupport.boot();
        ShadowLooper.idleMainLooper();
        return a;
    }

    private static List<View> all(View root) {
        return HubSmokeSupport.all(root);
    }

    /** Clicks the control labelled {@code text}: the view itself when clickable, else the nearest clickable ancestor. */
    private static void clickLabel(View root, String text) {
        for (View v : all(root)) {
            if ((v instanceof TextView && text.contentEquals(((TextView) v).getText()))
                    || text.contentEquals(HubSmokeSupport.desc(v))) {
                View target = v;
                while (target != null && !target.isClickable()) {
                    target = target.getParent() instanceof View ? (View) target.getParent() : null;
                }
                assertNotNull("no clickable control labelled " + text, target);
                target.performClick();
                ShadowLooper.idleMainLooper();
                return;
            }
        }
        throw new AssertionError("no control labelled " + text);
    }

    private static boolean hasLabel(View root, String text) {
        for (View v : all(root)) {
            if ((v instanceof TextView && text.contentEquals(((TextView) v).getText()))
                    || text.contentEquals(HubSmokeSupport.desc(v))) return true;
        }
        return false;
    }

    @Test
    public void parentPageMatchsimIsDecision() {
        assertEquals("decision", MainNavigation.parentPage("matchsim"));
    }

    @Test
    public void showPageMatchsimRendersSetup() {
        MainActivity a = boot();
        a.showPage("matchsim");
        ShadowLooper.idleMainLooper();
        assertEquals("matchsim", a.page);
        // The setup screen is Lane 2's MatchSetupScreen; wiring asserts only that the page renders
        // instead of falling through to Home (the switch default) or crashing.
        assertTrue("matchsim rendered nothing", a.body.getChildCount() > 0);
    }

    @Test
    public void setupMappingConvertsGameState() {
        GameLabEngine.Model model = new GameLabEngine.Model();
        MatchSetupScreen.MatchSetup ahead =
                new MatchSetupScreen.MatchSetup("counter", "cup", "ahead", 123L);
        MatchSetup engine = MainActivity.toEngineSetup(model, ahead, 3);
        assertSame("the engine uses the loaded model, never a copy", model, engine.model);
        assertEquals(MatchSetup.GAME_STATE_LEADING, engine.gameState);
        assertEquals("counter", engine.opponentId);
        assertEquals("cup", engine.context);
        assertEquals(123L, engine.seed);
        assertEquals(3, engine.difficulty);
        assertEquals(MatchSetup.GAME_STATE_TRAILING, MainActivity.toEngineSetup(model,
                new MatchSetupScreen.MatchSetup("counter", "cup", "behind", 1L), 3).gameState);
        assertEquals(MatchSetup.GAME_STATE_LEVEL, MainActivity.toEngineSetup(model,
                new MatchSetupScreen.MatchSetup("counter", "cup", "level", 1L), 3).gameState);
        // Difficulty clamping is Lane 1's MatchSetup constructor, not the wiring.
        assertEquals(5, MainActivity.toEngineSetup(model, ahead, 9).difficulty);
    }

    @Test
    public void opponentProviderServesRealProfilesAndFallsBack() {
        MainActivity.registerOpponentProvider();
        try {
            MatchSimulatorEngine.OpponentProvider p = MatchSimulatorEngine.getOpponentProvider();
            assertEquals("statsbomb", p.forId("france-2018-final").source);
            assertEquals("highPress", p.forId("no-such-team").id);
            // Lane 2 ids are hyphenated; a GameLab camelCase id misses in byId and falls back.
            assertEquals("highPress", p.forId("highPress").id);
        } finally {
            MatchSimulatorEngine.setOpponentProvider(new MatchSimulatorEngine.DefaultOpponentProvider());
        }
    }

    @Test
    public void backFromMatchsimReturnsToDecision() {
        MainActivity a = boot();
        a.showPage("decision");
        ShadowLooper.idleMainLooper();
        a.showPage("matchsim");
        ShadowLooper.idleMainLooper();
        assertEquals("matchsim", a.page);
        a.onBackPressed();
        ShadowLooper.idleMainLooper();
        assertEquals("decision", a.page);
    }

    @Test
    public void decisionTrainerButtonNavigatesToMatchsim() {
        MainActivity a = boot();
        a.showPage("decision");
        ShadowLooper.idleMainLooper();
        // R3 (13 Dec 2026): the trainer's simulator entry is a BroadcastUi tile ("Match simulator",
        // sentence case since ui20 quiet chrome) with the tap on its "Open simulator" button
        // (DecisionTrainerScreen onOpenSimulator block).
        assertTrue("Decision Trainer has no Match simulator tile", hasLabel(a.body, "Match simulator"));
        clickLabel(a.body, "Open simulator");
        assertEquals("matchsim", a.page);
    }

    @Test
    public void analyseHubCardNavigatesToMatchsim() {
        MainActivity a = boot();
        a.showPage("analyse");
        ShadowLooper.idleMainLooper();
        assertTrue("Analyse hub has no Match simulator card", hasLabel(a.body, "Match simulator"));
        clickLabel(a.body, "Match simulator");
        assertEquals("matchsim", a.page);
    }

    @Test
    public void finalStateIsLastStretchNextState() {
        GameLabEngine.Model model = new GameLabEngine.Model();
        OpponentProfile opp = MatchSimulatorEngine.defaultProfile("highPress");
        MatchState kickOff = new MatchState(0, 0, 0, 0, 0, 0, 0, "4-3-3", model, opp, 3, 1L);
        MatchState at15 = new MatchState(15, 0, 0, 0, 0, 0, 0, "4-3-3", model, opp, 3, 1L);
        MatchState at90 = new MatchState(90, 2, 1, 0, 0, 0, 0, "4-3-3", model, opp, 3, 1L);
        List<SimStretch> log = new ArrayList<>();
        log.add(new SimStretch(new ArrayList<>(), 0, 0, 0, 0, 0, 0, "", at15, false));
        log.add(new SimStretch(new ArrayList<>(), 0, 0, 0, 0, 0, 0, "", at90, false));
        assertSame("the debrief's final state is the last stretch's nextState, never kick-off",
                at90, MainActivity.finalStateOf(kickOff, log));
        assertSame("an empty log falls back to the initial state",
                kickOff, MainActivity.finalStateOf(kickOff, new ArrayList<>()));
    }

    @Test
    public void matchIdCombinesOpponentAndSeed() {
        assertEquals("france-2018-final-42",
                MainActivity.matchIdFor(new MatchSetupScreen.MatchSetup("france-2018-final", "cup", "level", 42L)));
    }

    /** Test updated to the redesign: the bottom nav has no Analyse tab since 19fec325
     * (MainActivity.java:82-85 NAV_TABS = Lernen/Studium/Entscheiden/...), and the page main put under
     * Analyse highlights Studium there (19fec325 MainActivity.java:1016, case "analyse" -> "study").
     * matchsim follows main's own grouping (it lived under Analyse), so it now highlights Studium. */
    @Test
    public void matchsimHighlightsAnalyse() {
        MainActivity a = boot();
        a.showPage("matchsim");
        ShadowLooper.idleMainLooper();
        boolean studySelected = false;
        for (int i = 0; i < a.navigation.getChildCount(); i++) {
            View item = a.navigation.getChildAt(i);
            if ("Analyse, selected".contentEquals(item.getContentDescription())) studySelected = true;
        }
        assertTrue("matchsim should highlight Analyse in the bottom nav", studySelected);
    }
}
