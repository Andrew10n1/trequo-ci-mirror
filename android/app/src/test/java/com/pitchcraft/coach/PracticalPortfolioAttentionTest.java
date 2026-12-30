package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Lane F: the quiet admin badge and ordering for the portfolio drawer. Pure logic, no Android.
 * Written, not run (no toolchain in this lane).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PracticalPortfolioAttentionTest {

    private static PracticalPortfolio.Qualification qual(String name, long expiresAt) {
        PracticalPortfolio.Qualification q = new PracticalPortfolio.Qualification();
        q.name = name;
        q.expiresAt = expiresAt;
        return q;
    }

    @Test
    public void attentionLineIsEmptyWhenNothingNeedsAttention() {
        PracticalPortfolio p = new PracticalPortfolio();
        assertEquals("", p.attentionLine(1_000_000L));
        p.qualifications.add(qual("UEFA B", 0L));
        assertEquals("", p.attentionLine(1_000_000L));
    }

    @Test
    public void attentionLineCountsExpiredAndExpiring() {
        long now = 1_700_000_000_000L;
        PracticalPortfolio p = new PracticalPortfolio();
        p.qualifications.add(qual("Expired", now - PracticalPortfolio.DAY_MS));
        p.qualifications.add(qual("Soon", now + 30L * PracticalPortfolio.DAY_MS));
        p.qualifications.add(qual("Later", now + 300L * PracticalPortfolio.DAY_MS));
        assertEquals("2 qualifications need attention", p.attentionLine(now));
        PracticalPortfolio one = new PracticalPortfolio();
        one.qualifications.add(qual("Soon", now + 30L * PracticalPortfolio.DAY_MS));
        assertEquals("1 qualification needs attention", one.attentionLine(now));
    }

    @Test
    public void sortedByExpiryPutsExpiredFirstAndNoExpiryLast() {
        long now = 1_700_000_000_000L;
        PracticalPortfolio p = new PracticalPortfolio();
        p.qualifications.add(qual("No expiry", 0L));
        p.qualifications.add(qual("Later", now + 300L * PracticalPortfolio.DAY_MS));
        p.qualifications.add(qual("Expired", now - 5L * PracticalPortfolio.DAY_MS));
        p.qualifications.add(qual("Soon", now + 10L * PracticalPortfolio.DAY_MS));
        List<PracticalPortfolio.Qualification> sorted = p.sortedByExpiry(now);
        assertEquals("Expired", sorted.get(0).name);
        assertEquals("Soon", sorted.get(1).name);
        assertEquals("Later", sorted.get(2).name);
        assertEquals("No expiry", sorted.get(3).name);
        // Ordering only: nothing is hidden or removed.
        assertEquals(4, sorted.size());
    }

    @Test
    public void disclaimerStillStatesNoVerification() {
        String disclaimer = PracticalPortfolio.disclaimer();
        assertTrue(disclaimer.contains("does not verify qualifications"));
        assertTrue(disclaimer.contains("not an accredited qualification"));
        assertFalse(disclaimer.toLowerCase(java.util.Locale.ROOT).contains("cpd hours"));
    }
}
