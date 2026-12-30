package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Lane 6 deepening 4: the debrief names what counts as improvement, and a weakest domain
 * that repeats earns the harder job (2026-12-04). The Android view itself is not executed
 * here; only logic and persistence. Written, not run: no compile / test / device / CI is
 * possible in this environment.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SessionDebriefDeepening4Test {

    private static final long NOW = 1_800_000_000_000L;

    private static SessionDebrief.LoopResult scored(String id, String domain,
                                                    int o, int i, int f, int p) {
        return new SessionDebrief.LoopResult(id, domain, o, i, f, p, "confirmed", "", false);
    }

    private static SessionDebrief firstSession() {
        return SessionDebrief.build("lesson-1",
                Arrays.asList(scored("ex-1", "observation", 5, 5, 5, 5)), null, NOW);
    }

    private static SessionDebrief secondSession(SessionDebrief previous) {
        return SessionDebrief.build("lesson-2", Arrays.asList(
                scored("ex-1", "observation", 7, 5, 3, 5),
                scored("ex-2", "falsification", 7, 5, 3, 5)), previous, NOW + 1000);
    }

    @Test
    public void debriefNamesWhatCountsAsImprovement() {
        SessionDebrief second = secondSession(firstSession());
        assertEquals("Improvement counts when Test reaches 6/10 next session (was 3/10).",
                second.focus.improvementBar);
        List<String> lines = second.focus.lines(second);
        assertTrue(lines.contains("Improvement counts when Test reaches 6/10 next session (was 3/10)."));
        // The practice task is still the last line of the focus.
        assertTrue(lines.get(lines.size() - 1).startsWith("Practice task: "));
    }

    @Test
    public void improvementBarSurvivesTheJsonRoundTrip() throws Exception {
        SessionDebrief second = secondSession(firstSession());
        SessionDebrief back = SessionDebrief.fromJson(second.toJson().toString());
        assertEquals(second.focus.improvementBar, back.focus.improvementBar);
        assertEquals(second.focus.practiceTask.title, back.focus.practiceTask.title);
    }

    @Test
    public void improvementBarStaysAboveWhenTheDomainAlreadyPasses() {
        assertEquals("Improvement counts when Observe stays above 7/10 next session (was 8/10).",
                SessionDebrief.improvementBarFor(0, 8.0));
        assertEquals("Improvement counts when Principle reaches 6/10 next session (was 5/10).",
                SessionDebrief.improvementBarFor(3, 5.0));
        assertEquals("", SessionDebrief.improvementBarFor(2, -1));
        assertEquals("", SessionDebrief.improvementBarFor(9, 5.0));
    }

    @Test
    public void emptySessionHasNoImprovementBar() {
        SessionDebrief d = SessionDebrief.build("s1",
                new java.util.ArrayList<SessionDebrief.LoopResult>(), null, NOW);
        assertEquals("", d.focus.improvementBar);
        assertTrue(d.focus.lines(d).isEmpty());
    }

    @Test
    public void weakestAgainEarnsTheHarderJob() {
        SessionDebrief previous = SessionDebrief.build("s-prev",
                Arrays.asList(scored("ex-1", "falsification", 8, 8, 3, 8)), null, NOW);
        assertEquals("falsification", previous.focus.domains.get(0));
        SessionDebrief current = SessionDebrief.build("s-cur",
                Arrays.asList(scored("ex-1", "falsification", 7, 7, 4, 7)), previous, NOW + 1000);
        assertEquals("falsification", current.focus.domains.get(0));
        assertEquals("Improvement counts when Test reaches 6/10 next session (was 4/10).",
                current.focus.improvementBar);
        assertNotNull(current.focus.practiceTask);
        assertEquals(PracticeTask.Kind.FIND_COUNTER_EXAMPLE, current.focus.practiceTask.kind);
        assertTrue(current.focus.practiceTask.instruction.contains("weakest again"));
        assertTrue(current.focus.practiceTask.check.contains("counter-example"));
        List<String> lines = current.focus.lines(current);
        assertTrue(lines.get(lines.size() - 1).startsWith("Practice task: "));
    }

    @Test
    public void aNewWeakestDomainKeepsTheSingleSessionJob() {
        SessionDebrief previous = SessionDebrief.build("s-prev",
                Arrays.asList(scored("ex-1", "falsification", 8, 8, 3, 8)), null, NOW);
        // Current session weakest is observation instead: a new weakness, not a repeat.
        SessionDebrief current = SessionDebrief.build("s-cur",
                Arrays.asList(scored("ex-1", "observation", 3, 8, 8, 8)), previous, NOW + 1000);
        assertEquals("observation", current.focus.domains.get(0));
        assertEquals(PracticeTask.Kind.RUN_DRILL, current.focus.practiceTask.kind);
        assertFalse(current.focus.practiceTask.instruction.contains("weakest again"));
    }
}
