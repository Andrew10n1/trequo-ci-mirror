package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;

/**
 * Lane 6 — Data Depth (P3-5): the data-depth ladder for S16, six rungs from
 * hand-logged counts to benchmarking with stated limits.
 *
 * <p>Pure data, no Android dependency: plain JUnit, no Robolectric runner.
 */
public class DataDepthLadderTest {

    @Test
    public void ladderHasExactlySixRungsInOrder() {
        List<DataDepthLadder.Rung> rungs = DataDepthLadder.all();
        assertEquals(6, rungs.size());
        assertEquals(DataDepthLadder.RUNGS, 6);
        for (int i = 0; i < 6; i++) {
            assertEquals(i + 1, rungs.get(i).number);
        }
        assertEquals("counts", rungs.get(0).id);
        assertEquals("xg", rungs.get(1).id);
        assertEquals("press-tilt", rungs.get(2).id);
        assertEquals("networks", rungs.get(3).id);
        assertEquals("xt", rungs.get(4).id);
        assertEquals("benchmark", rungs.get(5).id);
    }

    @Test
    public void everyRungStatesItsQuestionMethodProvenanceAndLimits() {
        for (DataDepthLadder.Rung rung : DataDepthLadder.all()) {
            assertFalse("rung " + rung.number + " has no title", rung.title.isEmpty());
            assertFalse("rung " + rung.number + " has no question", rung.question.isEmpty());
            assertFalse("rung " + rung.number + " has no needs", rung.needs.isEmpty());
            assertFalse("rung " + rung.number + " has no method", rung.method.isEmpty());
            assertFalse("rung " + rung.number + " has no provenance", rung.provenance.isEmpty());
            assertFalse("rung " + rung.number + " has no limits", rung.limits.isEmpty());
        }
        // Rung 1 names the provider-counts method; rung 2 names xG; rung 3 names PPDA.
        assertTrue(DataDepthLadder.rung(1).method.contains("providerCounts"));
        assertTrue(DataDepthLadder.rung(2).method.contains("teamXg"));
        assertTrue(DataDepthLadder.rung(3).method.contains("ppda"));
        assertTrue(DataDepthLadder.rung(3).method.contains("fieldTilt"));
        assertTrue(DataDepthLadder.rung(4).method.contains("passNetwork"));
        // Provenance is labelled on every rung: provider, Trequo-computed, or both.
        assertEquals("provider", DataDepthLadder.rung(1).provenance);
        assertEquals("provider", DataDepthLadder.rung(2).provenance);
        assertEquals("Trequo-computed", DataDepthLadder.rung(3).provenance);
        assertEquals("Trequo-computed", DataDepthLadder.rung(4).provenance);
        assertEquals("Trequo-computed", DataDepthLadder.rung(5).provenance);
        assertEquals("provider + Trequo-computed", DataDepthLadder.rung(6).provenance);
        // Rung 6 names the canonical 12 as the benchmark set and demands the n.
        assertTrue(DataDepthLadder.rung(6).method.contains("canonical 12"));
        assertTrue(DataDepthLadder.rung(6).limits.contains("n"));
    }

    @Test
    public void fullStreamRungsSaySo() {
        assertTrue(DataDepthLadder.rung(1).requiresFullStream);
        assertFalse(DataDepthLadder.rung(2).requiresFullStream);
        assertTrue(DataDepthLadder.rung(3).requiresFullStream);
        assertTrue(DataDepthLadder.rung(4).requiresFullStream);
        assertTrue(DataDepthLadder.rung(5).requiresFullStream);
        assertFalse(DataDepthLadder.rung(6).requiresFullStream);
    }

    @Test
    public void rungLookupAndNextRung() {
        assertEquals("counts", DataDepthLadder.rung(1).id);
        assertEquals("benchmark", DataDepthLadder.rung(6).id);
        assertNull(DataDepthLadder.rung(0));
        assertNull(DataDepthLadder.rung(7));
        assertEquals(2, DataDepthLadder.next(DataDepthLadder.rung(1)).number);
        assertNull(DataDepthLadder.next(DataDepthLadder.rung(6)));
        assertNull(DataDepthLadder.next(null));
        assertEquals(3, DataDepthLadder.nextRung(2).number);
        assertNull(DataDepthLadder.nextRung(6));
    }

    @Test
    public void tableCaptionStatesTitleMatchSampleSizeAndLimits() {
        DataDepthLadder.Rung rung = DataDepthLadder.rung(2);
        String caption = DataDepthLadder.tableCaption(rung, "France v Croatia", 78);
        assertTrue(caption.contains("xG as quantity"));
        assertTrue(caption.contains("France v Croatia"));
        assertTrue(caption.contains("n=78"));
        assertTrue(caption.contains("StatsBomb Open Data"));
        assertTrue(caption.contains(rung.limits));
        assertEquals("", DataDepthLadder.tableCaption(null, "France v Croatia", 78));
        String emptyMatch = DataDepthLadder.tableCaption(rung, "", 0);
        assertTrue(emptyMatch.contains("this match"));
        assertTrue(emptyMatch.contains("n=0"));
    }

    @Test
    public void germanTableCaptionStatesLimitsAndSourceInGermanForEveryRung() {
        for (DataDepthLadder.Rung rung : DataDepthLadder.all()) {
            String caption = DataDepthLadder.tableCaption(rung,
                    "Frankreich gegen Kroatien", 78, true);
            assertTrue(caption, caption.contains("n=78"));
            assertTrue(caption, caption.contains("Quelle: StatsBomb Open Data."));
            // The EN limits sentence must not leak into the DE caption.
            assertFalse(caption, caption.contains(rung.limits));
            assertFalse(caption, caption.contains("Source:"));
        }
        String xg = DataDepthLadder.tableCaption(DataDepthLadder.rung(2), "", -3, true);
        assertTrue(xg, xg.contains("xG als Menge"));
        assertTrue(xg, xg.contains("dieses Spiel"));
        assertTrue(xg, xg.contains("n=0"));
        assertTrue(xg, xg.contains("kein Urteil"));
        assertTrue(xg, xg.contains("Nie ein Ergebnis daraus ablesen."));
        String benchmark = DataDepthLadder.tableCaption(
                DataDepthLadder.rung(6), "A gegen B", 12, true);
        assertTrue(benchmark, benchmark.contains("ein Regal, keine Liga"));
        assertTrue(benchmark, benchmark.contains("eine Zahl ohne n wird nicht gezeigt"));
        assertEquals("", DataDepthLadder.tableCaption(null, "A gegen B", 12, true));
    }
}
