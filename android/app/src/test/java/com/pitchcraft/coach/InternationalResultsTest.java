package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

public class InternationalResultsTest {

    private static final String CSV =
            "date,home_team,away_team,home_score,away_score,tournament,city,country,neutral\n"
            + "1872-11-30,Scotland,England,0,0,Friendly,Glasgow,Scotland,FALSE\n"
            + "2019-06-21,Egypt,Zimbabwe,1,0,African Cup of Nations,Cairo,Egypt,FALSE\n"
            + "2019-07-19,Algeria,Senegal,1,0,African Cup of Nations,\"Cairo, Egypt\",Egypt,TRUE\n"
            + "2026-06-11,Mexico,South Africa,,,FIFA World Cup,Mexico City,Mexico,FALSE\n";

    @Test
    public void parseKeepsFactsAttributionAndBlankScores() {
        List<IndexedMatch> out = InternationalResults.parse(CSV);
        assertEquals(4, out.size());
        assertEquals("Egypt", out.get(1).home);
        assertEquals(Integer.valueOf(1), out.get(1).homeScore);
        assertEquals("African Cup of Nations", out.get(1).competition);
        assertTrue(out.get(2).stage.contains("neutral venue"));
        assertTrue(out.get(2).stage.contains("Cairo, Egypt"));
        assertNull(out.get(3).homeScore);
        assertEquals("martj42", out.get(1).sources().get(0).sourceId);
        assertTrue(out.get(1).sources().get(0).note.contains("CC0"));
    }

    @Test
    public void sliceBoundsCacheToOneYearOrRecentTwo() {
        String y2019 = InternationalResults.sliceForCache(CSV, 2019);
        assertEquals(2, InternationalResults.parse(y2019).size());
        String recent = InternationalResults.sliceForCache(CSV, 0);
        // Most recent year is 2026, so 2025-2026 rows only.
        assertEquals(1, InternationalResults.parse(recent).size());
        assertEquals("", InternationalResults.sliceForCache("", 2019));
    }

    @Test
    public void routingByYearAndInternationalWords() {
        boolean egypt2019 = false;
        for (OpenCatalogues.Feed f
                : OpenCatalogues.archiveFeedsForQuery("Egypt 2019")) {
            if ("martj42-2019".equals(f.id)) egypt2019 = true;
        }
        assertTrue(egypt2019);
        boolean recent = false;
        for (OpenCatalogues.Feed f
                : OpenCatalogues.archiveFeedsForQuery("AFCON qualifiers")) {
            if ("martj42-recent".equals(f.id)) recent = true;
        }
        assertTrue(recent);
        assertTrue(OpenCatalogues.archiveFeedsForQuery("Arsenal").isEmpty());
        assertEquals(1872, OpenCatalogues.queryYear("Scotland England 1872"));
        assertFalse(InternationalResults.wantsRecent("Zamalek"));
    }

    @Test
    public void freshFeedsIncludeGermanPathway() {
        boolean bl2 = false, bl3 = false;
        for (OpenCatalogues.Feed f : OpenCatalogues.freshFeeds(2026)) {
            if ("oldb-bl2-2026".equals(f.id)) bl2 = true;
            if ("oldb-bl3-2026".equals(f.id)) bl3 = true;
        }
        assertTrue(bl2);
        assertTrue(bl3);
    }
}
