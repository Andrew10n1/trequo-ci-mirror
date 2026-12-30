package com.pitchcraft.coach;

import static org.junit.Assert.*;

import org.junit.Test;

import java.util.List;

/** Coach K idempotent send, honest failure, evidence tags, viva gate. */
public class CoachKTurnModelTest {

    @Test public void sendIsIdempotentAndStaleAnswersDropped() {
        CoachKTurnModel m = new CoachKTurnModel();
        assertEquals(CoachKTurnModel.Phase.EMPTY, m.phase());
        assertFalse(m.send("q1")); // blank draft
        m.setDraft("Why did our press break?");
        assertTrue(m.send("q1"));
        assertTrue(m.isPending());
        assertFalse(m.send("q2")); // rapid duplicate ignored
        assertEquals(1, m.sendCount());
        assertFalse(m.onAnswered("q2")); // stale id dropped
        assertTrue(m.onAnswered("q1"));
        assertEquals(CoachKTurnModel.Phase.ANSWERED, m.phase());
        assertEquals("", m.draft());
        assertEquals("Coach K answered.", m.statusLine());
    }

    @Test public void offlineFailureKeepsQuestionAndRetryReusesId() {
        CoachKTurnModel m = new CoachKTurnModel();
        m.setDraft("Check the rest defence");
        assertTrue(m.send("q9"));
        assertTrue(m.onFailed("q9", CoachKAvailability.State.OFFLINE));
        assertEquals(CoachKTurnModel.Phase.FAILED_QUEUED, m.phase());
        assertEquals("Check the rest defence", m.draft());
        // Honest availability copy (CoachKAvailability): the state is
        // named as unreachable with the connection check, not the old
        // bare "offline" word the pre-honesty line carried.
        assertTrue(m.statusLine().contains("can't be reached"));
        assertTrue(m.statusLine().contains("Check your connection"));
        assertTrue(m.statusLine().contains("kept"));
        assertTrue(m.retry());
        assertEquals("q9", m.pendingId()); // same id, never a second question
        assertTrue(m.onAnswered("q9"));
    }

    @Test public void evidenceTagsPreservedNeverUpgraded() {
        assertEquals(CoachKTurnModel.Evidence.FACT,
                CoachKTurnModel.classifyLine(
                        CoachKEvidenceLabels.FACT_TAG + ": 12 recoveries"));
        assertEquals(CoachKTurnModel.Evidence.INTERPRETATION,
                CoachKTurnModel.classifyLine(
                        CoachKEvidenceLabels.INTERPRETATION_TAG + ": too narrow"));
        assertEquals(CoachKTurnModel.Evidence.UNAVAILABLE,
                CoachKTurnModel.classifyLine("xG was 1.4"));
        assertEquals(CoachKTurnModel.Evidence.UNAVAILABLE,
                CoachKTurnModel.classifyLine(null));
    }

    @Test public void answerBlocksAndStaggerTiming() {
        List<String> blocks = CoachKTurnModel.answerBlocks(
                "First block.\n\nSecond block.\n\n\nThird.");
        assertEquals(3, blocks.size());
        assertEquals("Second block.", blocks.get(1));
        assertEquals(0, CoachKTurnModel.answerBlocks(null).size());
        assertEquals(0L, CoachKTurnModel.blockDelayMs(0, true));
        assertEquals(250L, CoachKTurnModel.blockDelayMs(1, true));
        assertEquals(500L, CoachKTurnModel.blockDelayMs(2, true));
        assertEquals(0L, CoachKTurnModel.blockDelayMs(2, false)); // anim-off
    }

    @Test public void vivaFeedbackAbsentBeforeCommit() {
        CoachKTurnModel.VivaGate g = new CoachKTurnModel.VivaGate();
        assertFalse(g.isCommitted());
        assertNull(g.feedback()); // structurally absent, cannot leak
        assertNull(g.committed());
        assertFalse(g.commit("  ", "rubric"));
        assertTrue(g.commit("We screened the pivot.", "Cue named."));
        assertEquals("Cue named.", g.feedback());
        assertFalse(g.commit("Second try", "other")); // recorded once
        assertEquals("We screened the pivot.", g.committed());
        CoachKTurnModel.VivaGate restored =
                CoachKTurnModel.VivaGate.restored(null, "leaked?");
        assertFalse(restored.isCommitted());
        assertNull(restored.feedback());
    }
}
