package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

/** german-residual6: the 3 authored board-template names and
 *  their 6 phase names are canonical EN data (curriculum
 *  boardTemplates keys, stored phase names) that showed raw
 *  in a German room. Display labels localise EN+DE; the
 *  canonical keys and coach-typed names never change. */
public class BoardTemplateNamesGermanTest {
    private static final String[][] TEMPLATES = {
            {"Build-up vs mid block (2 phases)",
                    "Spielaufbau gegen den Mittelfeldblock (2 Phasen)"},
            {"High press & win (2 phases)",
                    "Hohes Pressing und Ballgewinn (2 Phasen)"},
            {"Low block & counter (2 phases)",
                    "Tiefer Block und Konter (2 Phasen)"},
    };
    private static final String[][] PHASES = {
            {"Starting shape \u2014 3+2 base",
                    "Ausgangsform \u2014 3+2-Basis"},
            {"Escape the first line, switch",
                    "Erste Linie \u00FCberspielen, Seite wechseln"},
            {"Press trigger \u2014 striker curves onto CB",
                    "Pressingausl\u00F6ser \u2014 St\u00FCrmer kurvt auf den IV"},
            {"Win high, strike quickly",
                    "Hoch gewinnen, schnell zuschlagen"},
            {"Compact 4-4-2, cover shadows",
                    "Kompaktes 4-4-2, Deckungsschatten"},
            {"Win it deep \u2014 counter in 5 seconds",
                    "Tief gewinnen \u2014 Konter in 5 Sekunden"},
    };

    @Test public void templateNamesLocaliseEnDe() {
        assertEquals(3, TEMPLATES.length);
        for (String[] pair : TEMPLATES) {
            assertEquals(pair[0],
                    TacticalBoardTools.boardTemplateLabel(pair[0], false));
            assertEquals(pair[1],
                    TacticalBoardTools.boardTemplateLabel(pair[0], true));
            assertNotEquals(pair[0], pair[1]);
        }
    }

    @Test public void phaseNamesLocaliseEnDe() {
        assertEquals(6, PHASES.length);
        for (String[] pair : PHASES) {
            assertEquals(pair[0],
                    TacticalBoardTools.boardTemplatePhaseLabel(pair[0], false));
            assertEquals(pair[1],
                    TacticalBoardTools.boardTemplatePhaseLabel(pair[0], true));
            assertNotEquals(pair[0], pair[1]);
        }
    }

    @Test public void coachTypedNamesShowVerbatim() {
        assertEquals("My own template",
                TacticalBoardTools.boardTemplateLabel("My own template", true));
        assertEquals("Phase 1",
                TacticalBoardTools.boardTemplatePhaseLabel("Phase 1", true));
        assertNull(TacticalBoardTools.boardTemplateLabel(null, true));
        assertNull(TacticalBoardTools.boardTemplatePhaseLabel(null, true));
    }
}
