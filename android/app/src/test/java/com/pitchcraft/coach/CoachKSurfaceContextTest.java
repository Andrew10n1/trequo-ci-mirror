package com.pitchcraft.coach;

import static org.junit.Assert.*;

import org.junit.Test;

/** Contextual Coach K on the four surfaces: bounded, labelled, no player or welfare data. Plain JVM. */
public class CoachKSurfaceContextTest {
    @Test
    public void blocksPlayerChildAndWelfareLabelsOnEverySurface() {
        for (CoachKSurfaceContext.Surface s : CoachKSurfaceContext.Surface.values()) {
            CoachKSurfaceContext.Builder b = new CoachKSurfaceContext.Builder(s)
                    .fact("Player name", "Sam")
                    .fact("Child health note", "asthma")
                    .fact("Parent email", "x@example.com")
                    .fact("Possession", "54%");
            String out = b.build();
            assertFalse(out.contains("Sam"));
            assertFalse(out.contains("asthma"));
            assertFalse(out.contains("example.com"));
            assertTrue(out.contains("Possession: 54%"));
            assertEquals(3, b.dropped().size());
        }
    }

    @Test
    public void missingFactSaysNotRecordedAndReadingsAreTagged() {
        String out = new CoachKSurfaceContext.Builder(CoachKSurfaceContext.Surface.SESSION_PLANNER)
                .fact("Session objective", "")
                .reading("Plan more rondos.")
                .build();
        assertTrue(out.contains("Session objective: not recorded"));
        assertTrue(out.contains(CoachKEvidenceLabels.INTERPRETATION_TAG + ": Plan more rondos."));
        assertTrue(out.startsWith("Context: Session planner."));
    }

    @Test
    public void outputStaysUnderBudget() {
        StringBuilder long1 = new StringBuilder();
        for (int i = 0; i < 800; i++) long1.append('x');
        String out = new CoachKSurfaceContext.Builder(CoachKSurfaceContext.Surface.TACTICS_BOARD)
                .fact("Shape", long1.toString())
                .fact("Notes", long1.toString())
                .build();
        assertTrue(out.length() <= CoachKSurfaceContext.MAX_CHARS);
        assertTrue(out.endsWith("…"));
    }
}
