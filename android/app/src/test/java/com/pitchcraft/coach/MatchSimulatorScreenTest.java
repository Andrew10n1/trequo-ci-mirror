package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * Tests for {@link MatchSimulatorScreen} (Lane 3, Match UI, 2026-12-03).
 *
 * <p>Robolectric, repo style ({@code @Config(sdk = 34)}). The tests drive the REAL engine
 * (Lane 1) — there is no fake engine, because {@link MatchSimulatorEngine} is a concrete
 * class: a model that presses with a trigger and no rest defence, against the built-in
 * high-press training opponent, gives the full five-moment script (kick-off, adjustment,
 * half-time, red-card, final). Written, not run here — no Java/Android toolchain, device
 * or CI is available in this environment (see MANIFEST.md).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MatchSimulatorScreenTest {
    private static final long SEED = 20261203L;

    /** Presses with a trigger and counter-presses, but keeps no rest defence — exposed model. */
    private static GameLabEngine.Model exposedModel() {
        GameLabEngine.Model m = new GameLabEngine.Model();
        m.add("buildUp", "goalKick", "playThrough");
        m.add("defend", "backPass", "press");
        m.add("transDef", "ballLoss", "counterPress");
        return m;
    }

    private static MatchSetup setup(GameLabEngine.Model m) {
        return new MatchSetup(m, "highPress", "training match", MatchSetup.GAME_STATE_LEVEL, SEED, 3);
    }

    private static final class Fixture {
        final MatchSimulatorEngine engine = new MatchSimulatorEngine();
        final LinearLayout root = new LinearLayout(RuntimeEnvironment.getApplication());
        final List<MatchState> fullTimeStates = new ArrayList<>();
        final List<List<SimStretch>> fullTimeLogs = new ArrayList<>();
        final List<List<SimDecision>> fullTimeDecisions = new ArrayList<>();
        MatchSimulatorScreen screen;
        MatchState initial;

        Fixture() {
            List<SimMoment> moments = engine.moments(setup(exposedModel()));
            initial = engine.initial(setup(exposedModel()));
            screen = new MatchSimulatorScreen(RuntimeEnvironment.getApplication(), root, engine,
                    moments, initial, () -> { }, (state, log, decisions) -> {
                        fullTimeStates.add(state);
                        fullTimeLogs.add(log);
                        fullTimeDecisions.add(decisions);
                    });
            screen.render();
        }

        Fixture(List<SimMoment> moments, MatchState initialState) {
            initial = initialState;
            screen = new MatchSimulatorScreen(RuntimeEnvironment.getApplication(), root, engine,
                    moments, initial, () -> { }, (state, log, decisions) -> {
                        fullTimeStates.add(state);
                        fullTimeLogs.add(log);
                        fullTimeDecisions.add(decisions);
                    });
            screen.render();
        }
    }

    private static View findByTag(View v, String tag) {
        if (tag.equals(v.getTag())) return v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View found = findByTag(g.getChildAt(i), tag);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static MatchSimulatorHalfTimeView findHalfTime(View v) {
        if (v instanceof MatchSimulatorHalfTimeView) return (MatchSimulatorHalfTimeView) v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                MatchSimulatorHalfTimeView found = findHalfTime(g.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }

    private static String allText(View v) {
        StringBuilder sb = new StringBuilder();
        if (v instanceof TextView) sb.append(((TextView) v).getText()).append('\n');
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) sb.append(allText(g.getChildAt(i)));
        }
        return sb.toString();
    }

    /** Picks the first enabled option card on the current decision card, then decides. */
    private static void decideFirstOption(Fixture f) {        boolean picked = false;
        for (LinearLayout c : f.screen.optionCards()) {
            if (c.isEnabled()) { c.performClick(); picked = true; break; }
        }
        assertTrue("an enabled option must exist", picked);
        View decide = findByTag(f.root, "sim.decide");
        assertNotNull("Decide button must exist", decide);
        decide.performClick();
    }

    /** Matchday (lane 7a): picks the first team talk and kicks off. */
    private static void kickOff(Fixture f) {
        assertFalse("team talk starts undone", f.screen.teamTalkDone());
        boolean picked = false;
        for (LinearLayout c : f.screen.teamTalkCards()) {
            if (c.isEnabled()) { c.performClick(); picked = true; break; }
        }
        assertTrue("a team-talk row must exist", picked);
        View kickOff = findByTag(f.root, "sim.teamtalk.kickoff");
        assertNotNull("Kick off button must exist", kickOff);
        kickOff.performClick();
        assertTrue("kick-off completes the team talk", f.screen.teamTalkDone());
    }

    @Test public void decisionCardShowsAllOptions() {
        Fixture f = new Fixture();
        kickOff(f);
        SimMoment first = f.screen.currentMomentPublic();
        assertNotNull(first);
        assertEquals(MatchSimulatorEngine.MOMENT_KICK_OFF, first.id);
        assertEquals(first.options.size(), f.screen.optionCards().size());
        String text = allText(f.root);
        for (SimOption o : first.options) assertTrue(text, text.contains(o.label));
        assertTrue(text, text.contains("Training model — not a prediction"));
    }

    @Test public void subOptionDisablesAtFiveSubs() {
        GameLabEngine.Model m = exposedModel();
        MatchState fiveSubs = new MatchState(60, 0, 0, 0, 40, 40, 5, "4-3-3", m,
                MatchSimulatorEngine.defaultProfile("highPress"), 3, SEED);
        List<SimMoment> moments = new ArrayList<>();
        moments.add(new SimMoment("test-60", 60, SimMoment.KIND_RED_CARD, "Minute 60 — test",
                "Situation.", List.of(
                        new SimOption(MatchSimulatorEngine.OPTION_SUB_FRESH_LEGS, "Fresh legs", "Sub."),
                        new SimOption(MatchSimulatorEngine.OPTION_KEEP_SHAPE, "Keep shape", "Stay."))));
        Fixture f = new Fixture(moments, fiveSubs);
        View sub = findByTag(f.root, "sim.option." + MatchSimulatorEngine.OPTION_SUB_FRESH_LEGS);
        assertNotNull(sub);
        assertFalse("sub card must be disabled at 5 subs", sub.isEnabled());
        View keep = findByTag(f.root, "sim.option." + MatchSimulatorEngine.OPTION_KEEP_SHAPE);
        assertNotNull(keep);
        assertTrue("other options stay enabled", keep.isEnabled());
        assertTrue(allText(f.root), allText(f.root).contains("No subs left"));
    }

    @Test public void decideChainsStateThroughNextState() {
        Fixture f = new Fixture();
        kickOff(f);
        MatchState before = f.screen.state();
        decideFirstOption(f);
        assertEquals(1, f.screen.log().size());
        assertNotSame("resolve() must not mutate its input — the screen chains via nextState",
                before, f.screen.state());
        assertEquals("kick-off stretch ends at 15'", 15, f.screen.state().minute);
        assertNotNull("pitch shows the stretch", f.screen.pitchView());
        assertTrue(f.screen.pitchView().eventCount() > 0);
        assertTrue(f.screen.timelineView().plottedEvents().size() > 0);
        View cont = findByTag(f.root, "sim.continue");
        assertNotNull("Continue appears after a stretch", cont);
        cont.performClick();
        assertEquals(1, f.screen.currentMomentIndex());
        assertEquals(MatchSimulatorEngine.MOMENT_ADJUSTMENT_15, f.screen.currentMomentPublic().id);
    }

    @Test public void halfTimeMomentOpensHalfTimeViewNotDecisionCard() {
        Fixture f = new Fixture();
        kickOff(f);
        decideFirstOption(f);
        findByTag(f.root, "sim.continue").performClick();
        decideFirstOption(f);
        findByTag(f.root, "sim.continue").performClick();
        assertEquals(MatchSimulatorEngine.MOMENT_HALF_TIME, f.screen.currentMomentPublic().id);
        assertNotNull("half-time view replaces the decision card", findHalfTime(f.root));
        assertTrue("no normal option cards at half-time", f.screen.optionCards().isEmpty());
        assertTrue(allText(f.root), allText(f.root).contains("Half-time"));
    }

    /** Drives a kicked-off fixture to full time, defending the half-time change. */
    private static void driveToFullTime(Fixture f) {
        for (int guard = 0; guard < 10 && !f.screen.isFullTime(); guard++) {
            MatchSimulatorHalfTimeView ht = findHalfTime(f.root);
            if (ht != null) {
                boolean picked = false;
                for (LinearLayout c : ht.optionCards()) {
                    if (c.isEnabled()) { c.performClick(); picked = true; break; }
                }
                assertTrue(picked);
                ht.noteEdit().setText("Add rest defence — we were exposed twice; the risk is sitting too deep.");
                View cont = findByTag(f.root, "sim.halftime.continue");
                assertNotNull(cont);
                cont.performClick();
            } else if (findByTag(f.root, "sim.continue") != null) {
                findByTag(f.root, "sim.continue").performClick();
            } else {
                decideFirstOption(f);
            }
        }
    }

    @Test public void fullDriveReachesFullTimeAndFiresDebriefHook() {
        Fixture f = new Fixture();
        kickOff(f);
        driveToFullTime(f);
        assertTrue("the drive must reach full time", f.screen.isFullTime());
        assertEquals(90, f.screen.state().minute);
        assertEquals("one stretch per moment", 5, f.screen.log().size());
        // The half-time stretch (third) records the defended note — read, never invented.
        assertTrue(f.screen.log().get(2).defendedNotePresent);
        assertTrue(allText(f.root), allText(f.root).contains("Full time"));
        View debrief = findByTag(f.root, "sim.fulltime.debrief");
        assertNotNull(debrief);
        debrief.performClick();
        assertEquals(1, f.fullTimeStates.size());
        assertEquals(5, f.fullTimeLogs.get(0).size());
        assertEquals("one decision per stretch", 5, f.fullTimeDecisions.get(0).size());
        assertEquals(5, f.screen.decisions().size());
        assertFalse("half-time decision carries the defended note", f.fullTimeDecisions.get(0).get(2).defendedNote.isEmpty());
    }

    @Test public void teamTalkComesBeforeKickOffAndBlocksItUntilPicked() {
        Fixture f = new Fixture();
        assertFalse("team talk starts undone", f.screen.teamTalkDone());
        assertEquals(3, f.screen.teamTalkCards().size());
        assertTrue("no decision cards before the talk", f.screen.optionCards().isEmpty());
        View kickOff = findByTag(f.root, "sim.teamtalk.kickoff");
        assertNotNull(kickOff);
        assertFalse("kick off stays disabled until a talk is picked", kickOff.isEnabled());
        kickOff.performClick();
        assertFalse("a disabled kick-off does nothing", f.screen.teamTalkDone());
        String text = allText(f.root);
        assertTrue(text, text.contains("Matchday"));
        assertTrue(text, text.contains("Calm and clear"));
        assertTrue(text, text.contains("Demand intensity"));
        assertTrue(text, text.contains("Trust the plan"));
    }

    @Test public void teamTalkChoiceIsRecorded() {
        Fixture f = new Fixture();
        f.screen.teamTalkCards().get(1).performClick();
        assertEquals("demand", f.screen.teamTalkId());
        findByTag(f.root, "sim.teamtalk.kickoff").performClick();
        assertTrue(f.screen.teamTalkDone());
        assertEquals("Demand intensity", f.screen.teamTalkLabel());
    }

    @Test public void fullTimeShowsTheNewspaperReportWithTalkAndNote() {
        Fixture f = new Fixture();
        kickOff(f);
        driveToFullTime(f);
        assertTrue("the drive must reach full time", f.screen.isFullTime());
        String text = allText(f.root);
        assertTrue(text, text.contains("Full time"));
        assertTrue(text, text.contains("Simulated match"));
        assertTrue(text, text.contains("Calm and clear"));
        assertTrue(text, text.contains("Add rest defence — we were exposed twice"));
        assertNotNull("the report keeps the debrief hook", findByTag(f.root, "sim.fulltime.debrief"));
    }

    @Test public void optionIdsAreEngineConstantsNeverLabels() {
        Fixture f = new Fixture();
        for (SimOption o : f.screen.currentMomentPublic().options) {
            assertTrue("every option id must be from the engine vocabulary, got: " + o.id,
                    MatchSimulatorScreenTest.isKnownOption(o.id));
        }
    }

    private static boolean isKnownOption(String id) {
        switch (id) {
            case MatchSimulatorEngine.OPTION_PRESS_HIGH:
            case MatchSimulatorEngine.OPTION_COUNTER_PRESS:
            case MatchSimulatorEngine.OPTION_DROP_DEEP:
            case MatchSimulatorEngine.OPTION_HOLD_POSSESSION:
            case MatchSimulatorEngine.OPTION_PLAY_THROUGH:
            case MatchSimulatorEngine.OPTION_GO_LONG:
            case MatchSimulatorEngine.OPTION_SWITCH_PLAY:
            case MatchSimulatorEngine.OPTION_KEEP_SHAPE:
            case MatchSimulatorEngine.OPTION_ADD_REST_DEFENCE:
            case MatchSimulatorEngine.OPTION_SUB_FRESH_LEGS:
            case MatchSimulatorEngine.OPTION_PULL_BACK:
            case MatchSimulatorEngine.OPTION_KEEP_INTENSITY:
            case MatchSimulatorEngine.OPTION_PUSH_FOR_GOAL:
            case MatchSimulatorEngine.OPTION_PROTECT_LEAD:
                return true;
            default:
                return false;
        }
    }
}
