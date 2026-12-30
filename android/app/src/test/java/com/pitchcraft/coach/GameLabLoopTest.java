package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Owner GameLab loop (2026-12-31): notes -> principles -> game model ->
 * sparring/stress-test -> revision -> retest. Plain JUnit: GameLabLoop is
 * pure Java with no Android or org.json imports. The transitions are the
 * wiring: feedback recorded as a revision must move the loop back to
 * retest, never leave it sitting on dead text.
 */
public class GameLabLoopTest {

    @Test public void emptyDeviceStartsAtObserve() {
        assertEquals(GameLabLoop.Step.OBSERVE, GameLabLoop.step(0, 0, 0, 6, 0, 0, 0));
        assertEquals(GameLabLoop.Action.SAVE_OBSERVATION_PROMPT,
                GameLabLoop.actionFor(GameLabLoop.Step.OBSERVE));
    }

    @Test public void notesWithoutPrinciplesAskForPrinciple() {
        assertEquals(GameLabLoop.Step.PRINCIPLE, GameLabLoop.step(3, 0, 0, 6, 0, 0, 0));
    }

    @Test public void uncoveredPhaseBlocksTesting() {
        // Even with open flags stored, an empty phase is closed first.
        assertEquals(GameLabLoop.Step.MODEL, GameLabLoop.step(3, 4, 5, 6, 2, 1000, 0));
        assertEquals(GameLabLoop.Action.OPEN_EMPTY_PHASE,
                GameLabLoop.actionFor(GameLabLoop.Step.MODEL));
    }

    @Test public void coveredModelWithoutEvidenceGoesToStressTest() {
        assertEquals(GameLabLoop.Step.STRESS, GameLabLoop.step(3, 6, 6, 6, 0, 0, 0));
    }

    @Test public void openFlagsAfterEvidenceAskForRevision() {
        assertEquals(GameLabLoop.Step.REVISE, GameLabLoop.step(3, 6, 6, 6, 2, 1000, 0));
        assertEquals(GameLabLoop.Action.RECORD_REVISION,
                GameLabLoop.actionFor(GameLabLoop.Step.REVISE));
    }

    @Test public void revisionAfterEvidenceLoopsBackToRetest() {
        // The closed loop: recording feedback as a revision (newer than the
        // evidence) sends the coach to retest, even while flags are open.
        assertEquals(GameLabLoop.Step.STRESS, GameLabLoop.step(4, 6, 6, 6, 2, 1000, 2000));
    }

    @Test public void clearEvidenceAsksForHarderRetestNotDone() {
        assertEquals(GameLabLoop.Step.STRESS, GameLabLoop.step(3, 6, 6, 6, 0, 1000, 0));
    }

    @Test public void everyStepHasGuidedCopyInBothLanguages() {
        for (GameLabLoop.Step step : GameLabLoop.Step.values()) {
            for (boolean german : new boolean[]{false, true}) {
                assertFalse(GameLabLoop.explain(step, 2, 3, 4, 6, 1, german).isEmpty());
                assertTrue(GameLabLoop.example(step, german).length() > 20);
                assertFalse(GameLabLoop.next(step, german).isEmpty());
                assertFalse(GameLabLoop.uncertainty(step, german).isEmpty());
                assertFalse(GameLabLoop.actionLabel(step, german).isEmpty());
                assertTrue(GameLabLoop.stepLine(step, german).contains("\u25B6"));
            }
            // German copy must not be the English copy with a flag flipped.
            assertFalse(GameLabLoop.explain(step, 2, 3, 4, 6, 1, true)
                    .equals(GameLabLoop.explain(step, 2, 3, 4, 6, 1, false)));
            assertFalse(GameLabLoop.next(step, true).equals(GameLabLoop.next(step, false)));
        }
    }

    @Test public void explainUsesOnlyRealCounts() {
        String en = GameLabLoop.explain(GameLabLoop.Step.MODEL, 0, 7, 4, 6, 0, false);
        assertTrue(en.contains("7"));
        assertTrue(en.contains("4 of 6"));
        String de = GameLabLoop.explain(GameLabLoop.Step.REVISE, 0, 6, 6, 6, 3, true);
        assertTrue(de.contains("3"));
    }

    @Test public void revisionNoteCarriesFlagAndRetestCommitment() {
        String en = GameLabLoop.revisionNote("No rest defence", "Add a holding six", false);
        assertTrue(en.contains("No rest defence"));
        assertTrue(en.contains("Add a holding six"));
        assertTrue(en.contains("retest"));
        String de = GameLabLoop.revisionNote("", "", true);
        assertTrue(de.contains("erneut testen"));
        // No invented finding when no flag was stored.
        assertFalse(de.contains("No rest defence"));
    }

    @Test public void observationPromptIsAQuestionNotAFakeNote() {
        assertTrue(GameLabLoop.observationPrompt(false).contains("fill in"));
        assertTrue(GameLabLoop.observationPrompt(true).contains("ausfüllen"));
    }
}
