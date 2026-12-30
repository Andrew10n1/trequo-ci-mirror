package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

/**
 * Model-vs-reality debrief tests (Lane S1, 12 Dec 2026). Pure JUnit.
 */
public class SimModelDebriefTest {

    @Test public void debriefReadsMatchAgainstCalibratedDistributions() {
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        GameLabEngine.Model m = new GameLabEngine.Model();
        m.add("buildUp", "goalKick", "playThrough");
        m.add("buildUp", "keeperHolds", "longBall");
        m.add("attack", "wideReceiver", "switchPlay");
        m.add("attack", "ballLoss", "restDefence");
        m.add("defend", "backPass", "press");
        m.add("transDef", "ballLoss", "counterPress");
        MatchSetup setup = new MatchSetup(m, "lowBlock", "test",
                MatchSetup.GAME_STATE_TRAILING, 4242L, 3);
        MatchState state = engine.initial(setup);
        List<SimStretch> log = new ArrayList<>();
        for (SimMoment moment : engine.moments(setup)) {
            SimStretch stretch = engine.resolve(state,
                    new SimDecision(moment.id, moment.options.get(0).id, "defended"));
            log.add(stretch);
            state = stretch.nextState;
        }
        SimModelDebrief.Debrief debrief = SimModelDebrief.build(state, log);
        assertEquals(4, debrief.reads.size());
        for (SimModelDebrief.Read read : debrief.reads) {
            assertTrue(read.score >= 0.0 && read.score <= 10.0);
            assertTrue(!read.evidence.isEmpty());
        }
        assertTrue(debrief.coachKChallenge.startsWith("Coach K:"));
        assertEquals(SimCalibration.calibrationCaption(false), debrief.caption);
        assertEquals(91, debrief.momentumByMinute.length);
        assertTrue(debrief.shotsFor + debrief.shotsAgainst > 0);
        // Shot events carry calibrated xG and pattern for the debrief to read.
        boolean sawXg = false;
        for (SimStretch s : log) {
            for (SimEvent e : s.events) {
                if (e.xg >= 0) {
                    sawXg = true;
                    assertTrue(e.xg <= 0.92);
                    assertTrue(!e.pattern.isEmpty());
                }
            }
        }
        assertTrue(sawXg);
    }

    @Test public void debriefToleratesEmptyLog() {
        SimModelDebrief.Debrief debrief = SimModelDebrief.build(null, null);
        assertEquals(4, debrief.reads.size());
        assertEquals(0, debrief.shotsFor);
    }
}
