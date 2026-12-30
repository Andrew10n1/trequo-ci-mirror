package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Gaps in the catalogue's search and availability rules that the existing tests do not cover. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class StatsBombCatalogueGapTest {

    private static final String MATCHES = "["
            + "{\"match_id\":1,\"match_date\":\"2018-07-15\",\"kick_off\":\"18:00:00.000\","
            + "\"competition\":{\"competition_id\":43,\"country_name\":\"International\",\"competition_name\":\"FIFA World Cup\"},"
            + "\"season\":{\"season_id\":3,\"season_name\":\"2018\"},"
            + "\"home_team\":{\"home_team_id\":7,\"home_team_name\":\"France\"},"
            + "\"away_team\":{\"away_team_id\":8,\"away_team_name\":\"Croatia\"},"
            + "\"home_score\":4,\"away_score\":2,\"match_status\":\"available\",\"match_week\":7,"
            + "\"competition_stage\":{\"name\":\"Final\"},\"stadium\":{\"name\":\"Luzhniki\"}},"
            + "{\"match_id\":2,\"match_date\":\"2026-12-09\",\"kick_off\":\"17:00:00.000\","
            + "\"competition\":{\"competition_id\":99,\"country_name\":\"Egypt\",\"competition_name\":\"Egyptian Premier League\"},"
            + "\"season\":{\"season_id\":1,\"season_name\":\"2026/27\"},"
            + "\"home_team\":{\"home_team_id\":9,\"home_team_name\":\"Zamalek\"},"
            + "\"away_team\":{\"away_team_id\":10,\"away_team_name\":\"Al Masry\"},"
            + "\"home_score\":1,\"away_score\":1,\"match_status\":\"unavailable\",\"match_week\":14,"
            + "\"competition_stage\":{\"name\":\"Regular season\"},\"stadium\":{\"name\":\"Cairo\"}}"
            + "]";

    @Test
    public void emptyQueryReturnsEveryMatch() {
        List<StatsBombCatalogue.CatalogueMatch> all = StatsBombCatalogue.parseMatches(MATCHES);
        assertEquals(2, StatsBombCatalogue.search(all, "").size());
        assertEquals(2, StatsBombCatalogue.search(all, "   ").size());
    }

    @Test
    public void queryWithNoHitsReturnsEmptyNotAnError() {
        List<StatsBombCatalogue.CatalogueMatch> all = StatsBombCatalogue.parseMatches(MATCHES);
        assertTrue(StatsBombCatalogue.search(all, "Barcelona").isEmpty());
    }

    @Test
    public void availabilityIgnoresCaseAndDropsUnavailableMatches() {
        List<StatsBombCatalogue.CatalogueMatch> all = StatsBombCatalogue.parseMatches(MATCHES);
        List<StatsBombCatalogue.CatalogueMatch> available = StatsBombCatalogue.availableOnly(all);
        assertEquals(1, available.size());
        assertEquals("France", available.get(0).homeTeam);
        assertTrue(available.get(0).hasData());
        assertFalse(all.get(1).hasData());
    }

    @Test
    public void labelShowsScoreDateAndCompetition() {
        StatsBombCatalogue.CatalogueMatch m = StatsBombCatalogue.parseMatches(MATCHES).get(0);
        String label = m.label();
        assertTrue(label.startsWith("France v Croatia 4–2"));
        assertTrue(label.contains("2018-07-15"));
        assertTrue(label.contains("FIFA World Cup"));
        assertTrue(label.contains("Final"));
    }

    @Test
    public void nullListsAreSafe() {
        assertTrue(StatsBombCatalogue.search(null, "france").isEmpty());
        assertTrue(StatsBombCatalogue.availableOnly(null).isEmpty());
    }
}
