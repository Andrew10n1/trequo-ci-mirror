package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * Tests for {@link MatchSimulatorHalfTimeView} (Lane 3, Match UI, 2026-12-03).
 *
 * <p>Robolectric, repo style ({@code @Config(sdk = 34)}). The core rule under test: an
 * empty defended note blocks continuing, and the note that does get sent is the coach's
 * own words, carried in the {@link SimDecision}. Written, not run here — no Java/Android
 * toolchain, device or CI is available in this environment (see MANIFEST.md).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MatchSimulatorHalfTimeViewTest {
    private static final long SEED = 20261203L;

    private static GameLabEngine.Model exposedModel() {
        GameLabEngine.Model m = new GameLabEngine.Model();
        m.add("buildUp", "goalKick", "playThrough");
        m.add("defend", "backPass", "press");
        m.add("transDef", "ballLoss", "counterPress");
        return m;
    }

    private static final class Fixture {
        final MatchSimulatorEngine engine = new MatchSimulatorEngine();
        final MatchState state;
        final SimMoment halfTime;
        final List<SimStretch> log = new ArrayList<>();
        final List<SimDecision> decisions = new ArrayList<>();
        final MatchSimulatorHalfTimeView view;

        Fixture() {
            MatchSetup setup = new MatchSetup(exposedModel(), "highPress", "training match",
                    MatchSetup.GAME_STATE_LEVEL, SEED, 3);
            state = engine.initial(setup);
            SimMoment ht = null;
            for (SimMoment m : engine.moments(setup)) {
                if (SimMoment.KIND_HALF_TIME.equals(m.kind)) ht = m;
            }
            assertNotNull(ht);
            halfTime = ht;
            SimStretch first = engine.resolve(state,
                    new SimDecision(MatchSimulatorEngine.MOMENT_KICK_OFF,
                            MatchSimulatorEngine.OPTION_PRESS_HIGH, ""));
            log.add(first);
            view = new MatchSimulatorHalfTimeView(RuntimeEnvironment.getApplication(), first.nextState,
                    halfTime, log, List.of("Pressing with no declared cover"), decisions::add);
        }
    }

    @Test public void emptyNoteBlocksContinuing() {
        Fixture f = new Fixture();
        assertFalse(f.view.canContinue());
        assertFalse("no option picked and no note — must block", f.view.tryContinue());
        assertTrue(f.decisions.isEmpty());
        // Picking an option alone is not enough: the note is still required.
        f.view.optionCards().get(0).performClick();
        assertFalse(f.view.canContinue());
        assertFalse(f.view.tryContinue());
        assertTrue(f.decisions.isEmpty());
    }

    @Test public void defendedNotePassesThroughInTheDecision() {
        Fixture f = new Fixture();
        f.view.optionCards().get(0).performClick();
        f.view.noteEdit().setText("Add rest defence — we were exposed twice; the risk is sitting too deep.");
        assertTrue(f.view.canContinue());
        assertTrue(f.view.tryContinue());
        assertEquals(1, f.decisions.size());
        SimDecision d = f.decisions.get(0);
        assertEquals(MatchSimulatorEngine.MOMENT_HALF_TIME, d.momentId);
        assertEquals(f.halfTime.options.get(0).id, d.optionId);
        assertEquals("Add rest defence — we were exposed twice; the risk is sitting too deep.",
                d.defendedNote);
        assertTrue(d.hasDefendedNote());
    }

    @Test public void whitespaceOnlyNoteBlocksContinuing() {
        Fixture f = new Fixture();
        f.view.optionCards().get(0).performClick();
        f.view.noteEdit().setText("   ");
        assertFalse(f.view.canContinue());
        assertFalse(f.view.tryContinue());
        assertTrue(f.decisions.isEmpty());
    }

    @Test public void halfTimeShowsIllustrativeXgFromTheLog() {
        Fixture f = new Fixture();
        double expected = f.log.get(0).xgIllustrativeFor;
        assertEquals(expected, MatchSimulatorHalfTimeView.sumXgFor(f.log), 0.0001);
        assertEquals(f.log.get(0).xgIllustrativeAgainst,
                MatchSimulatorHalfTimeView.sumXgAgainst(f.log), 0.0001);
        assertEquals(f.log.get(0).triggersFor, MatchSimulatorHalfTimeView.sumTriggersFor(f.log));
        assertEquals(f.log.get(0).restDefenceExposed,
                MatchSimulatorHalfTimeView.sumRestDefenceExposed(f.log));
    }
}
