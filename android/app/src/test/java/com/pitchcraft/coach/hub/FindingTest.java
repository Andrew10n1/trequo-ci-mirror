package com.pitchcraft.coach.hub;

import static org.junit.Assert.assertEquals;

import java.util.List;
import org.junit.Test;

public class FindingTest {

    private static Finding withCount(int count) {
        return new Finding("S1", "t", "d", count, List.of(), EvidenceLabel.YOUR_TAGS);
    }

    @Test
    public void fourOccurrencesAreThin() {
        assertEquals(Finding.SampleSize.THIN, withCount(4).sampleSize());
        assertEquals("thin", withCount(4).sampleSize().display());
    }

    @Test
    public void fiveOccurrencesAreEnough() {
        assertEquals(Finding.SampleSize.ENOUGH, withCount(5).sampleSize());
        assertEquals("enough", withCount(5).sampleSize().display());
    }

    @Test
    public void zeroOccurrencesAreThin() {
        assertEquals(Finding.SampleSize.THIN, withCount(0).sampleSize());
    }
}
