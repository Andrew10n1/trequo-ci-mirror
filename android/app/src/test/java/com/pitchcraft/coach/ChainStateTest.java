package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Connected chain (t71-content, 2026-12-31): notes -> principles ->
 * game model -> Game Lab simulation -> feedback revision -> retest,
 * read from persisted state only. The walk below is the unit-tier
 * mirror of the emulator check14 chain walk: same stored evidence,
 * same step order, restart = a fresh read of the same store.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ChainStateTest {

    private static DailySessionTest.SimStore store() {
        return new DailySessionTest.SimStore();
    }

    /** One principle in every GameLab phase, legacy raw format. */
    private static String fullModelRaw() {
        StringBuilder sb = new StringBuilder();
        for (String phase : GameLabEngine.PHASES) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(phase).append(";4-3-3;backPass:press;");
        }
        return sb.toString();
    }

    private static void seedEvidence(DailySessionTest.SimStore s, String status, long at) {
        s.put(GameLabResults.KEY, "[{\"kind\":\"stress\",\"scenarioId\":\"s1\","
                + "\"status\":\"" + status + "\",\"at\":" + at + ",\"open\":[]}]");
    }

    @Test public void emptyDeviceStartsAtObserveNotebook() {
        ChainState chain = ChainState.read(store());
        assertEquals(GameLabLoop.Step.OBSERVE, chain.step);
        assertEquals("notebook", chain.route());
        assertTrue(chain.title(false).contains("1/5"));
        assertTrue(chain.title(true).contains("1/5"));
    }

    @Test public void fullChainWalkNotesToRevisionToRetest() {
        DailySessionTest.SimStore s = store();
        // 1 notes
        assertTrue(ChainState.recordObservation(s,
                "Back pass under pressure, winger free.", 1000L));
        ChainState chain = ChainState.read(s);
        assertEquals(GameLabLoop.Step.PRINCIPLE, chain.step);
        assertEquals("model", chain.route());
        assertEquals(1, chain.notes);
        assertTrue(chain.newestNote.contains("Back pass"));
        // 2-3 principles + model coverage
        s.put("gamelab.model", fullModelRaw());
        chain = ChainState.read(s);
        assertEquals(GameLabLoop.Step.STRESS, chain.step);
        assertEquals("gamelab", chain.route());
        assertEquals(chain.phasesTotal, chain.phasesCovered);
        // 4 simulation evidence with an open point -> feedback/revise
        seedEvidence(s, "exposed", 2000L);
        chain = ChainState.read(s);
        assertEquals(GameLabLoop.Step.REVISE, chain.step);
        assertTrue(chain.openFlags > 0);
        // 5 feedback recorded as revision -> retest, persisted
        assertTrue(ChainState.recordRevision(s,
                "Revision: press only on the back pass, not every pass.", 3000L));
        chain = ChainState.read(s);
        assertEquals(GameLabLoop.Step.STRESS, chain.step);
        assertEquals(3000L, chain.revisionAt);
        assertEquals(2, chain.notes);
    }

    @Test public void persistedRestartResumesSameStep() {
        DailySessionTest.SimStore s = store();
        ChainState.recordObservation(s, "Trigger: poor touch.", 1000L);
        s.put(GameModelRules.AREAS[0].key, "press the back pass");
        ChainState before = ChainState.read(s);
        // Restart: no in-memory state carries over, only the store.
        ChainState after = ChainState.read(s);
        assertEquals(before.step, after.step);
        assertEquals(GameLabLoop.Step.MODEL, after.step);
        assertEquals(before.notes, after.notes);
        assertEquals(before.modelLines, after.modelLines);
    }

    @Test public void writtenModelLinesAreNotSentBackToPrinciple() {
        DailySessionTest.SimStore s = store();
        s.put(GameModelRules.AREAS[0].key, "one\ntwo\nthree");
        ChainState chain = ChainState.read(s);
        assertEquals(GameLabLoop.Step.MODEL, chain.step);
        assertEquals(3, chain.modelLines);
        assertEquals(0, chain.principles);
    }

    @Test public void corruptStoresDegradeToObserveNeverCrash() {
        DailySessionTest.SimStore s = store();
        s.put("notebook.entries", "not json");
        s.put("gamelab.model", ";;;garbage");
        s.put(GameLabResults.KEY, "not json");
        s.put(GameLabLoop.REVISION_KEY, "soon");
        ChainState chain = ChainState.read(s);
        assertEquals(GameLabLoop.Step.OBSERVE, chain.step);
        assertFalse(ChainState.recordObservation(s, "  ", 1L));
        assertFalse(ChainState.recordRevision(s, "", 1L));
    }

    @Test public void talkBackNamesStepCountsAndNextEnDe() {
        DailySessionTest.SimStore s = store();
        ChainState.recordObservation(s, "Note.", 1000L);
        ChainState chain = ChainState.read(s);
        String en = chain.talkBack(false);
        assertTrue(en.contains("step 2 of 5"));
        assertTrue(en.contains("1 notes"));
        String de = chain.talkBack(true);
        assertTrue(de.contains("Schritt 2 von 5"));
        assertTrue(de.contains("1 Notizen"));
        assertTrue(chain.stripLine(false).contains("Principle"));
        assertTrue(chain.stripLine(true).contains("Prinzip"));
    }

    @Test public void dailySlotAndChainAgreeOnEveryStep() {
        DailySessionTest.SimStore s = store();
        assertEquals("notebook", DailySessionPlanner.tacticsSlot(s)[0]);
        ChainState.recordObservation(s, "Note.", 1000L);
        assertEquals("model", DailySessionPlanner.tacticsSlot(s)[0]);
        s.put("gamelab.model", fullModelRaw());
        assertEquals("gamelab", DailySessionPlanner.tacticsSlot(s)[0]);
        seedEvidence(s, "partial", 2000L);
        String[] slot = DailySessionPlanner.tacticsSlot(s);
        assertEquals("gamelab", slot[0]);
        assertTrue(slot[1].contains("5/5") || slot[1].contains("Revision")
                || slot[1].contains("revision"));
    }

    @Test public void coachKOfflineStatesStayHonestNoFakeReply() {
        assertEquals(CoachKAvailability.State.OFFLINE,
                CoachKAvailability.classify(new java.net.UnknownHostException("x")));
        assertEquals(CoachKAvailability.State.NOT_CONFIGURED,
                CoachKAvailability.classifyMessage(
                        "Set your HTTPS Coach K endpoint first"));
        assertFalse(CoachKAvailability.message(
                CoachKAvailability.State.OFFLINE, false).isEmpty());
        assertFalse(CoachKAvailability.message(
                CoachKAvailability.State.OFFLINE, true).isEmpty());
    }
}
