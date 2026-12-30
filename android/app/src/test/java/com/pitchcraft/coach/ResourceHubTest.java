package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ResourceHubTest {

    @Test
    public void everyResourceIsRegisteredGuidedAndNextStepped() {
        assertTrue(ResourceHub.all().size() >= 30);
        for (ResourceHub.Resource r : ResourceHub.all()) {
            MatchSourceRegister.require(r.sourceId);
            assertFalse(r.gives.isEmpty());
            assertFalse(r.how.isEmpty());
            assertFalse(r.nextStep.isEmpty());
            assertTrue(r.url.length() > 8);
            assertFalse(r.label().isEmpty());
        }
    }

    @Test
    public void allCategoriesCovered() {
        for (ResourceHub.Category c : ResourceHub.Category.values()) {
            assertFalse(ResourceHub.byCategory(c).isEmpty());
            assertFalse(ResourceHub.categoryTitle(c).isEmpty());
        }
    }

    @Test
    public void personalAndLinkOnlyNeverShip() {
        for (String id : new String[]{"thesportsdb", "sportmonks", "highlightly",
                "fjelstul", "youtube", "scorebat", "fbref", "understat",
                "fotmob", "football-data-co-uk", "clubelo"}) {
            assertFalse(id, MatchSourceRegister.isShippable(id));
        }
        assertTrue(MatchSourceRegister.isShippable("martj42"));
        assertTrue(MatchSourceRegister.isShippable("wikimedia-commons"));
    }

    @Test
    public void everyRegisteredSourceIsInHubAndNoDeadSearchUrl() {
        java.util.Set<String> hubIds = new java.util.HashSet<>();
        for (ResourceHub.Resource r : ResourceHub.all()) {
            hubIds.add(r.sourceId);
            assertTrue(r.title, r.label().contains(
                    MatchSourceRegister.require(r.sourceId).attribution));
            String search = ResourceHub.searchUrl(r.sourceId, "Zamalek");
            assertTrue(r.title + " -> " + search, search.length() > 8);
        }
        for (MatchSourceRegister.Entry e : MatchSourceRegister.all()) {
            assertTrue("registered but not in hub: " + e.id,
                    hubIds.contains(e.id));
            assertFalse("empty termsUrl: " + e.id, e.termsUrl.isEmpty());
        }
    }

    @Test
    public void searchUrlsEncodeQuery() {
        assertEquals("https://www.youtube.com/results?search_query=Zamalek%20CAF",
                ResourceHub.searchUrl("youtube", "Zamalek CAF"));
        assertTrue(ResourceHub.searchUrl("fbref", "Arsenal").startsWith("https://fbref.com/"));
    }
}
