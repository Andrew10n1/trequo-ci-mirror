package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.HashSet;
import java.util.Set;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Chain guide (content-next87, 2026-12-31): every station of
 * notes -> principles -> game model -> Game Lab -> feedback teaches
 * its exit criterion, a weak/strong contrast and a self-check in
 * English and German; the principle station quotes the coach's own
 * newest note back; the model station names the first phase without
 * a principle; the stress station distinguishes first test, retest
 * after revision and harder retest from stored timestamps only.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ChainGuideTest {

    @Test public void everyStationTeachesDoneWeakStrongCheckEnDe() {
        Set<String> en = new HashSet<>();
        Set<String> de = new HashSet<>();
        for (GameLabLoop.Step step : GameLabLoop.Step.values()) {
            for (boolean german : new boolean[]{false, true}) {
                String done = ChainGuide.doneWhen(step, german);
                String weak = ChainGuide.weak(step, german);
                String strong = ChainGuide.strong(step, german);
                String check = ChainGuide.check(step, german);
                String answer = ChainGuide.checkAnswer(step, german);
                assertTrue(step + " done", done.length() > 40);
                assertTrue(step + " weak", weak.length() > 40);
                assertTrue(step + " strong", strong.length() > 40);
                assertTrue(step + " check", check.contains("?"));
                assertTrue(step + " answer", answer.length() > 40);
                assertFalse(done.equals(weak));
                // No invented score or percentage in teaching content.
                for (String text : new String[]{done, weak, strong, check, answer}) {
                    assertFalse(text.contains("%"));
                }
                (german ? de : en).add(done);
                (german ? de : en).add(weak);
                (german ? de : en).add(strong);
                (german ? de : en).add(check);
            }
        }
        // 5 stations x 4 unique texts per language, no templated repeat.
        assertEquals(20, en.size());
        assertEquals(20, de.size());
    }

    @Test public void principleStationQuotesOwnNewestNoteBack() {
        DailySessionTest.SimStore s = new DailySessionTest.SimStore();
        ChainState.recordObservation(s,
                "Their left back kept playing back to the keeper.", 1000L);
        ChainState chain = ChainState.read(s);
        assertEquals(GameLabLoop.Step.PRINCIPLE, chain.step);
        assertTrue(chain.why(false).contains("left back kept playing back"));
        assertTrue(chain.why(true).contains("left back kept playing back"));
        assertTrue(chain.why(false).contains("if-then"));
        // Carry-forward is station-scoped, never invented elsewhere.
        assertEquals("", ChainGuide.carryForward(
                GameLabLoop.Step.OBSERVE, "a note", false));
        assertEquals("", ChainGuide.carryForward(
                GameLabLoop.Step.PRINCIPLE, "  ", false));
        String longNote = ChainGuide.carryForward(GameLabLoop.Step.PRINCIPLE,
                "word word word word word word word word word word " + "word word word word word word word word word word " + "word word word word word word word word word word " + "word word word word word word word word word word ", false);
        assertTrue(longNote.length() < 160);
        assertTrue(longNote.contains("\u2026"));
    }

    @Test public void modelStationNamesFirstPhaseWithoutPrinciple() {
        DailySessionTest.SimStore s = new DailySessionTest.SimStore();
        ChainState.recordObservation(s, "Note.", 1000L);
        // Principles in the first two phases only.
        s.put("gamelab.model",
                GameLabEngine.PHASES[0] + ";4-3-3;backPass:press;\n"
                        + GameLabEngine.PHASES[1] + ";4-3-3;wideReceiver:overload;");
        ChainState chain = ChainState.read(s);
        assertEquals(GameLabLoop.Step.MODEL, chain.step);
        assertEquals(GameLabEngine.PHASES[2], chain.firstEmptyPhase);
        assertTrue(chain.doneWhen(false).contains(
                ChainGuide.phaseName(GameLabEngine.PHASES[2], false)));
        assertTrue(chain.doneWhen(true).contains(
                ChainGuide.phaseName(GameLabEngine.PHASES[2], true)));
        assertFalse(chain.doneWhen(true).equals(chain.doneWhen(false)));
    }

    @Test public void stressKindDistinguishesFirstRetestHarder() {
        assertTrue(ChainGuide.stressKind(0L, 0L, false).contains("First test"));
        assertTrue(ChainGuide.stressKind(2000L, 3000L, false).contains("Retest"));
        assertTrue(ChainGuide.stressKind(2000L, 1000L, false)
                .contains("Harder retest"));
        assertTrue(ChainGuide.stressKind(0L, 0L, true).contains("Erster Test"));
        assertTrue(ChainGuide.stressKind(2000L, 3000L, true)
                .contains("Erneuter Test"));
    }

    @Test public void dailySlotAndTalkBackCarryGuideContent() {
        DailySessionTest.SimStore s = new DailySessionTest.SimStore();
        ChainState.recordObservation(s, "Poor touch, we never jumped.", 1000L);
        String[] slot = DailySessionPlanner.tacticsSlot(s);
        assertEquals("model", slot[0]);
        // Daily why: own note carried forward + station self-check.
        assertTrue(slot[2].contains("Poor touch") || slot[2].contains("Selbstcheck")
                || slot[2].contains("Self-check"));
        ChainState chain = ChainState.read(s);
        assertTrue(chain.talkBack(false).contains("Done when"));
        assertTrue(chain.talkBack(false).contains("Self-check"));
        assertTrue(chain.talkBack(true).contains("Fertig, wenn"));
        assertTrue(chain.talkBack(true).contains("Selbstcheck"));
        assertTrue(chain.contrast(false).contains("Weak:"));
        assertTrue(chain.contrast(false).contains("Strong:"));
        assertTrue(chain.contrast(true).contains("Schwach:"));
        assertTrue(chain.contrast(true).contains("Stark:"));
        assertTrue(chain.check(false).contains("Good answer:"));
        assertTrue(chain.check(true).contains("Gute Antwort:"));
    }

    @Test public void phaseNamesCoverAllPhasesEnDe() {
        for (String phase : GameLabEngine.PHASES) {
            assertFalse(ChainGuide.phaseName(phase, false).isEmpty());
            assertFalse(ChainGuide.phaseName(phase, true).isEmpty());
            assertFalse(ChainGuide.phaseName(phase, false)
                    .equals(ChainGuide.phaseName(phase, true)));
        }
        assertEquals("unknownPhase", ChainGuide.phaseName("unknownPhase", false));
        assertEquals("", ChainGuide.phaseName(null, true));
    }
}
