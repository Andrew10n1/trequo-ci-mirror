package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * R6 part D: arena presentation helpers never lie — shares clamp, state
 * words exist for every colour, honesty chips are never blank, and
 * above-fold labels stay inside the R4 text budget.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ProveItArenaUiTest {

    @Test
    public void minuteShareClampsToMatch() {
        assertEquals(0f, ProveItArenaUi.minuteShare(0), 0.001f);
        assertEquals(0f, ProveItArenaUi.minuteShare(-5), 0.001f);
        assertEquals(0.5f, ProveItArenaUi.minuteShare(45), 0.001f);
        assertEquals(1f, ProveItArenaUi.minuteShare(90), 0.001f);
        assertEquals(1f, ProveItArenaUi.minuteShare(97), 0.001f);
    }

    @Test
    public void gateShareNeverOverflows() {
        assertEquals(1f, ProveItArenaUi.gateShare(0, 0), 0.001f);
        assertEquals(0f, ProveItArenaUi.gateShare(0, 2), 0.001f);
        assertEquals(0.5f, ProveItArenaUi.gateShare(1, 2), 0.001f);
        assertEquals(1f, ProveItArenaUi.gateShare(9, 2), 0.001f);
        assertEquals(1f, ProveItArenaUi.artefactShare(9999,
                CapstoneProtocol.MIN_ARTEFACT_CHARS), 0.001f);
        assertTrue(ProveItArenaUi.artefactShare(10,
                CapstoneProtocol.MIN_ARTEFACT_CHARS) < 1f);
    }

    @Test
    public void reasoningPassedCountsFourChecks() {
        assertEquals(0, ProveItArenaUi.reasoningPassed(false, false, false, false));
        assertEquals(2, ProveItArenaUi.reasoningPassed(true, false, true, false));
        assertEquals(4, ProveItArenaUi.reasoningPassed(true, true, true, true));
    }

    @Test
    public void labelsAreWordsNotColourOnly() {
        assertEquals("LOCKED", ProveItArenaUi.stageStateWord(0));
        assertEquals("READY", ProveItArenaUi.stageStateWord(1));
        assertEquals("SUBMITTED", ProveItArenaUi.stageStateWord(2));
        assertEquals("UEFA C", ProveItArenaUi.stageShortLabel("Foundation — UEFA C"));
        assertEquals("UEFA PRO", ProveItArenaUi.stageShortLabel("UEFA Pro"));
        assertEquals("Pressing trigger",
                ProveItArenaUi.principleLabel("pressing-trigger"));
        assertEquals("Principle", ProveItArenaUi.principleLabel(""));
        assertEquals("A", ProveItArenaUi.optionLetter(0));
        assertEquals("D", ProveItArenaUi.optionLetter(3));
        assertEquals("STRONG", ProveItArenaUi.verdictWord("strong"));
        assertEquals("—", ProveItArenaUi.verdictWord(""));
    }

    @Test
    public void counterexampleChipHonoursW3Status() {
        assertEquals("COUNTEREXAMPLE · VERIFIED",
                ProveItArenaUi.counterexampleChip("verified", true));
        assertEquals("COUNTEREXAMPLE · ILLUSTRATION",
                ProveItArenaUi.counterexampleChip("illustrative", false));
        assertEquals("COUNTEREXAMPLE · UNVERIFIED",
                ProveItArenaUi.counterexampleChip("unverified", false));
        assertEquals("COUNTEREXAMPLE · UNVERIFIED",
                ProveItArenaUi.counterexampleChip("", false));
        // German chrome: same statuses, never upgraded.
        assertEquals("GEGENBEISPIEL · GEPRÜFT",
                ProveItArenaUi.counterexampleChip("verified", true, true));
        assertEquals("GEGENBEISPIEL · ILLUSTRATION",
                ProveItArenaUi.counterexampleChip("illustrative", false, true));
        assertEquals("GEGENBEISPIEL · UNGEPRÜFT",
                ProveItArenaUi.counterexampleChip("", false, true));
    }

    @Test
    public void germanArenaChromeRoutesAndEnglishDelegatesUnchanged() {
        // Behaviour only: DE words exist and differ, EN delegates equal
        // the german=false route, gates/labels keep their arity/meaning.
        for (int state = 0; state <= 2; state++) {
            org.junit.Assert.assertNotEquals(ProveItArenaUi.stageStateWord(state),
                    ProveItArenaUi.stageStateWord(state, true));
            assertEquals(ProveItArenaUi.stageStateWord(state),
                    ProveItArenaUi.stageStateWord(state, false));
            assertFalse(ProveItArenaUi.stageStateWord(state, true).trim().isEmpty());
        }
        org.junit.Assert.assertNotEquals(ProveItArenaUi.principleLabel(""),
                ProveItArenaUi.principleLabel("", true));
        assertEquals(ProveItArenaUi.principleLabel("pressing-trigger"),
                ProveItArenaUi.principleLabel("pressing-trigger", true));
        assertEquals(CapstoneProtocol.LICENCE_LABEL, CapstoneProtocol.licenceLabel(false));
        assertEquals(CapstoneProtocol.COMPLETENESS_LABEL,
                CapstoneProtocol.completenessLabel(false));
        org.junit.Assert.assertNotEquals(CapstoneProtocol.LICENCE_LABEL,
                CapstoneProtocol.licenceLabel(true));
        org.junit.Assert.assertNotEquals(CapstoneProtocol.COMPLETENESS_LABEL,
                CapstoneProtocol.completenessLabel(true));
        CapstoneProtocol.Definition def = CapstoneProtocol.definitions().get(3);
        java.util.List<String> en = CapstoneProtocol.lockReasons(def, 0, 0, 10);
        java.util.List<String> de = CapstoneProtocol.lockReasons(def, 0, 0, 10, true);
        assertEquals(en, CapstoneProtocol.lockReasons(def, 0, 0, 10, false));
        assertEquals(en.size(), de.size());
        assertEquals(2, de.size());
        for (int i = 0; i < en.size(); i++) {
            org.junit.Assert.assertNotEquals(en.get(i), de.get(i));
            assertFalse(de.get(i).trim().isEmpty());
        }
        assertTrue(CapstoneProtocol.lockReasons(def, 9, 10, 10, true).isEmpty());
    }

    @Test
    public void aboveFoldLabelsWithinTextBudget() {
        assertTrue(ProveItArenaUi.labelWithinBudget("PREPARATION, NOT A LICENCE"));
        assertTrue(ProveItArenaUi.labelWithinBudget("COMMIT BEFORE REVEAL · NO RE-ATTEMPT"));
        assertTrue(ProveItArenaUi.labelWithinBudget("SCHEMATIC — NO POSITIONS INVENTED"));
        assertFalse(ProveItArenaUi.labelWithinBudget(
                "one two three four five six seven eight nine ten"));
    }
}
