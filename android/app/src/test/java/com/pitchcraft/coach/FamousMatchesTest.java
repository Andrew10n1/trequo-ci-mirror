package com.pitchcraft.coach;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** LANE2-MATCHES: famous catalogue + archive routing + no dead ends. */
@RunWith(RobolectricTestRunner.class)
public class FamousMatchesTest {

    private static List<IndexedMatch> search(String text) {
        MatchIndex.Query q = new MatchIndex.Query();
        q.text = text;
        return AnalyseIndex.build(new ArrayList<>(), new ArrayList<>()).search(q);
    }

    @Test public void famousSearchableByNicknameAndCategory() {
        assertFalse(search("famous").isEmpty());
        assertTrue(search("istanbul").stream()
                .anyMatch(m -> m.date.equals("2005-05-25")));
        assertTrue(search("remontada").stream()
                .anyMatch(m -> m.home.equals("Barcelona")));
        assertTrue(search("maracanazo").stream()
                .anyMatch(m -> m.date.equals("1950-07-16")));
        assertTrue(search("zamalek famous").stream()
                .anyMatch(m -> m.date.equals("2020-11-27")));
        assertTrue(search("aguero").stream()
                .anyMatch(m -> m.date.equals("2012-05-13")));
    }

    @Test public void afconFinalsAndMaracanazoOrientation() {
        // CAF coverage was club-only: no AFCON famous pick existed.
        List<IndexedMatch> all = FamousMatches.all();
        assertTrue(all.stream().anyMatch(m -> m.date.equals("2006-02-10")
                && m.home.equals("Egypt") && m.away.equals("Ivory Coast")));
        assertTrue(all.stream().anyMatch(m -> m.date.equals("2008-02-10")
                && m.home.equals("Cameroon") && m.away.equals("Egypt")));
        assertTrue(all.stream().anyMatch(m -> m.date.equals("2010-01-31")
                && m.home.equals("Egypt") && m.away.equals("Ghana")));
        assertTrue(all.stream().anyMatch(m -> m.date.equals("2024-02-11")
                && m.home.equals("Nigeria") && m.away.equals("Ivory Coast")));
        assertTrue(search("gedo").stream()
                .anyMatch(m -> m.date.equals("2010-01-31")));
        assertTrue(search("haller").stream()
                .anyMatch(m -> m.date.equals("2024-02-11")));
        // Maracanazo was listed reversed (Uruguay 2-1 Brazil); the
        // fixture is Brazil 1-2 Uruguay, as every other source keys it.
        assertTrue(all.stream().anyMatch(m -> m.date.equals("1950-07-16")
                && m.home.equals("Brazil") && m.away.equals("Uruguay")));
        assertFalse(all.stream().anyMatch(m -> m.date.equals("1950-07-16")
                && m.home.equals("Uruguay")));
    }

    @Test public void everyFamousPickHasHonestNextStep() {
        for (IndexedMatch m : FamousMatches.all()) {
            assertFalse(m.title(), m.sources().isEmpty());
            String status = m.plainStatus();
            assertTrue(m.title() + ": " + status,
                    status.contains("guided") || status.contains("import"));
        }
        // Score-only classics never claim event data.
        for (IndexedMatch m : search("mineirazo")) {
            assertTrue(m.level() == IndexedMatch.Level.SCORES);
        }
    }

    @Test public void archiveRoutingNeedsNoMagicWords() {
        List<String> ids2014 = new ArrayList<>();
        for (OpenCatalogues.Feed f
                : OpenCatalogues.archiveFeedsForQuery("Germany Argentina 2014")) {
            ids2014.add(f.id);
        }
        assertEquals(Boolean.TRUE, ids2014.contains("of-wc-2014"));
        List<String> ids2005 = new ArrayList<>();
        for (OpenCatalogues.Feed f
                : OpenCatalogues.archiveFeedsForQuery("Liverpool Milan 2005")) {
            ids2005.add(f.id);
        }
        assertEquals(Boolean.TRUE, ids2005.stream().anyMatch(id -> id.startsWith("oldb-ucl-")));
        assertTrue(OpenCatalogues.archiveFeedsForQuery("Arsenal").isEmpty());
        assertFalse(OpenCatalogues.COVERAGE_LINE.isEmpty());
    }
}
