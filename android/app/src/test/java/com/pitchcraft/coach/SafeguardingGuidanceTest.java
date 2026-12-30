package com.pitchcraft.coach;

import static org.junit.Assert.*;

import org.junit.Test;

/** Safeguarding guidance content: every section grounded, sourced, and honest about its limits. */
public class SafeguardingGuidanceTest {

    @Test
    public void everySectionHasTitleBodyAndSource() {
        assertTrue(SafeguardingGuidance.SECTIONS.length >= 6);
        for (SafeguardingGuidance.Section s : SafeguardingGuidance.SECTIONS) {
            assertFalse(s.title.trim().isEmpty());
            assertFalse(s.body.trim().isEmpty());
            assertFalse(s.source.trim().isEmpty());
        }
    }

    @Test
    public void sourcesAreRealUrls() {
        assertTrue(SafeguardingGuidance.SOURCES.length >= 6);
        for (String source : SafeguardingGuidance.SOURCES) {
            assertTrue(source, source.contains("http://") || source.contains("https://"));
        }
    }

    @Test
    public void coversUefaFaDfbAndFifa() {
        String all = joined();
        assertTrue(all, all.contains("UEFA"));
        assertTrue(all, all.contains("The FA"));
        assertTrue(all, all.contains("DFB"));
        assertTrue(all, all.contains("FIFA"));
    }

    @Test
    public void reportSectionNamesRealRoutesAndNumbers() {
        String all = joined();
        assertTrue(all, all.contains("Safeguarding@TheFA.com"));
        assertTrue(all, all.contains("0800 169 1863"));
        assertTrue(all, all.contains("0808 800 5000"));
        assertTrue(all, all.contains("SafeSport@dfb.de"));
        assertTrue(all, all.contains("0800 11 222 00"));
    }

    @Test
    public void headInjurySectionStatesIfInDoubtSitThemOut() {
        String all = joined();
        assertTrue(all, all.contains("If in doubt, sit them out"));
        assertTrue(all, all.contains("must not return to play on the day"));
    }

    @Test
    public void nothingClaimsCertificationOrCompliance() {
        for (SafeguardingGuidance.Section s : SafeguardingGuidance.SECTIONS) {
            assertFalse(s.title, s.body.toLowerCase().contains("certif"));
        }
        assertTrue(SafeguardingGuidance.NOT_COMPLIANCE,
                SafeguardingGuidance.NOT_COMPLIANCE.contains("does not replace"));
    }

    private static String joined() {
        StringBuilder b = new StringBuilder();
        for (SafeguardingGuidance.Section s : SafeguardingGuidance.SECTIONS) {
            b.append(s.title).append('\n').append(s.body).append('\n').append(s.source).append('\n');
        }
        for (String s : SafeguardingGuidance.SOURCES) b.append(s).append('\n');
        return b.toString();
    }
}
