package com.pitchcraft.coach;

import static org.junit.Assert.*;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Written for the profile lane. Not run: testing was paused when this was authored. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SessionEvidenceTest {
    @Test
    public void countsUniqueIdsAndLegacySeparately() {
        String json = "{\"plans\":[{\"sid\":\"a\",\"at\":5,\"input\":{\"problem\":\"private text\"}},{\"sid\":\"a\",\"at\":9},"
                + "{\"sid\":\"b\",\"at\":7,\"imported\":true},{\"at\":3},{\"sid\":\"\",\"at\":2}],\"reviews\":[{\"at\":1},{\"at\":2}]}";
        SessionEvidence e = SessionEvidence.parse(json);
        assertEquals(2, e.plansWithId);
        assertEquals(2, e.legacyEntries);
        assertEquals(1, e.imported);
        assertEquals(2, e.reviews);
        assertEquals(9L, e.latestPlanMillis);
        assertFalse(e.line("").contains("private"));
        assertTrue(e.line("").contains("planned, not delivered"));
    }

    @Test
    public void emptyAndBrokenStoresAreHonest() {
        assertTrue(SessionEvidence.parse("").isEmpty());
        assertTrue(SessionEvidence.parse("not json").isEmpty());
        assertEquals("Session Designer: no saved session plans yet.", SessionEvidence.parse("{}").line(""));
    }
}
