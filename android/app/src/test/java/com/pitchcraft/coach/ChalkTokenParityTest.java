package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/**
 * The chalkboard's colour tokens must be the live instrument tokens (spec
 * SPEC-2026-12-05.md §1.1 — one chalk, one muted chalk, one mark gold, one board).
 * The chalkboard is drawn on the dark instrument surface, so its light pair is
 * {@code PITCH_TEXT}/{@code PITCH_MARK}, never the paper ink pair. Plain JUnit:
 * this test only reads compile-time int constants, it never calls an Android
 * API, so it runs on a plain JVM as well as under Robolectric in CI.
 */
public class ChalkTokenParityTest {
    @Test public void chalkIsTheInstrumentChalk() {
        assertEquals(PremiumUi.INSTRUMENT_CHALK, ChalkDiagram.CHALK);
        assertEquals(PremiumUi.PITCH_TEXT, ChalkDiagram.CHALK);
    }

    @Test public void chalkMutedIsTheInstrumentMutedChalk() {
        assertEquals(PremiumUi.INSTRUMENT_CHALK_MUTED, ChalkDiagram.CHALK_MUTED);
    }

    @Test public void diagramGoldIsTheUnifiedGold() {
        assertEquals(PremiumUi.PITCH_MARK, ChalkDiagram.DIAGRAM_GOLD);
        assertEquals(TrequoTheme.DIAGRAM_GOLD, ChalkDiagram.DIAGRAM_GOLD);
    }

    @Test public void pitchGreenIsTheLivePitchA() {
        assertEquals(TrequoTheme.PITCH_A, ChalkDiagram.PITCH_GREEN);
        assertEquals(TrequoTheme.PITCH_SURROUND, ChalkDiagram.PITCH_SURROUND);
    }

    @Test public void boardIsTheInstrumentBoard() {
        assertEquals(PremiumUi.INSTRUMENT_BOARD, ChalkDiagram.DIAGRAM_BOARD);
    }
}
