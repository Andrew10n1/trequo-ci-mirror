package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * StatsBomb catalogue parsing — fixtures mirror the real files (competitions.json and
 * data/matches/43/3.json, World Cup 2018), verified live 5 Dec 2026.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class StatsBombCatalogueTest {

    static final String COMPETITIONS = "["
            + "{\"competition_id\":43,\"season_id\":3,\"country_name\":\"International\","
            + "\"competition_name\":\"FIFA World Cup\",\"competition_gender\":\"male\","
            + "\"competition_youth\":false,\"competition_international\":true,"
            + "\"season_name\":\"2018\",\"match_updated\":\"2024-06-13\","
            + "\"match_available\":\"2024-06-13\"},"
            + "{\"competition_id\":2,\"season_id\":44,\"country_name\":\"England\","
            + "\"competition_name\":\"Premier League\",\"competition_gender\":\"male\","
            + "\"competition_youth\":false,\"competition_international\":false,"
            + "\"season_name\":\"2023/2024\",\"match_updated\":\"2024-06-13\","
            + "\"match_available\":\"2024-06-13\"},"
            + "{\"competition_id\":0,\"season_id\":0,\"competition_name\":\"\"}]";

    static final String MATCHES = "["
            + "{\"match_id\":8658,\"match_date\":\"2018-07-15\",\"kick_off\":\"17:00:00.000\","
            + "\"competition\":{\"competition_id\":43,\"country_name\":\"International\","
            + "\"competition_name\":\"FIFA World Cup\"},"
            + "\"season\":{\"season_id\":3,\"season_name\":\"2018\"},"
            + "\"home_team\":{\"home_team_id\":796,\"home_team_name\":\"France\","
            + "\"home_team_gender\":\"male\",\"home_team_group\":null,\"country\":{\"id\":18,\"name\":\"France\"}},"
            + "\"away_team\":{\"away_team_id\":799,\"away_team_name\":\"Croatia\","
            + "\"away_team_gender\":\"male\",\"away_team_group\":null,\"country\":{\"id\":29,\"name\":\"Croatia\"}},"
            + "\"home_score\":4,\"away_score\":2,\"match_status\":\"available\",\"match_status_360\":\"available\","
            + "\"last_updated\":\"2024-06-13T09:19:00\",\"match_week\":7,"
            + "\"competition_stage\":{\"id\":10,\"name\":\"Final\"},"
            + "\"stadium\":{\"id\":210,\"name\":\"Luzhniki Stadium\",\"country\":{\"id\":28,\"name\":\"Russia\"}},"
            + "\"referee\":{\"id\":559,\"name\":\"Nestor Pitana\",\"country\":{\"id\":8,\"name\":\"Argentina\"}}},"
            + "{\"match_id\":8657,\"match_date\":\"2018-07-14\",\"kick_off\":\"16:00:00.000\","
            + "\"competition\":{\"competition_id\":43,\"country_name\":\"International\","
            + "\"competition_name\":\"FIFA World Cup\"},"
            + "\"season\":{\"season_id\":3,\"season_name\":\"2018\"},"
            + "\"home_team\":{\"home_team_id\":785,\"home_team_name\":\"Belgium\"},"
            + "\"away_team\":{\"away_team_id\":796,\"away_team_name\":\"France\"},"
            + "\"home_score\":2,\"away_score\":0,\"match_status\":\"available\",\"match_week\":7,"
            + "\"competition_stage\":{\"id\":9,\"name\":\"3rd Place Final\"},"
            + "\"stadium\":{\"id\":210,\"name\":\"Luzhniki Stadium\"},"
            + "\"referee\":{\"id\":1,\"name\":\"Some Ref\"}},"
            + "{\"match_id\":1,\"match_date\":\"2018-07-10\",\"kick_off\":\"20:00:00.000\","
            + "\"competition\":{\"competition_id\":43,\"country_name\":\"International\","
            + "\"competition_name\":\"FIFA World Cup\"},"
            + "\"season\":{\"season_id\":3,\"season_name\":\"2018\"},"
            + "\"home_team\":{\"home_team_id\":1,\"home_team_name\":\"France\"},"
            + "\"away_team\":{\"away_team_id\":2,\"away_team_name\":\"Belgium\"},"
            + "\"match_status\":\"not_available\"}]";

    @Test
    public void parsesCompetitionsSkippingBadRows() {
        List<StatsBombCatalogue.Competition> comps = StatsBombCatalogue.parseCompetitions(COMPETITIONS);
        assertEquals(2, comps.size());
        assertEquals(43, comps.get(0).competitionId);
        assertEquals(3, comps.get(0).seasonId);
        assertEquals("FIFA World Cup", comps.get(0).competitionName);
        assertEquals("2018", comps.get(0).seasonName);
        assertTrue(comps.get(0).international);
        assertEquals("FIFA World Cup 2018 · International", comps.get(0).label());
    }

    @Test
    public void parsesMatchesWithScoresAndStage() {
        List<StatsBombCatalogue.CatalogueMatch> ms = StatsBombCatalogue.parseMatches(MATCHES);
        assertEquals(3, ms.size());
        StatsBombCatalogue.CatalogueMatch f = ms.get(0);
        assertEquals(8658, f.matchId);
        assertEquals("2018-07-15", f.date);
        assertEquals("France", f.homeTeam);
        assertEquals("Croatia", f.awayTeam);
        assertEquals(Integer.valueOf(4), f.homeScore);
        assertEquals(Integer.valueOf(2), f.awayScore);
        assertTrue(f.hasData());
        assertEquals("Final", f.stage);
        assertEquals("France v Croatia", f.title());
        assertTrue(f.label().contains("4–2"));
    }

    @Test
    public void availableOnlyDropsUnavailable() {
        List<StatsBombCatalogue.CatalogueMatch> ms = StatsBombCatalogue.parseMatches(MATCHES);
        List<StatsBombCatalogue.CatalogueMatch> avail = StatsBombCatalogue.availableOnly(ms);
        assertEquals(2, avail.size());
        for (StatsBombCatalogue.CatalogueMatch m : avail) assertTrue(m.hasData());
    }

    @Test
    public void searchIsTokenAnd() {
        List<StatsBombCatalogue.CatalogueMatch> ms = StatsBombCatalogue.parseMatches(MATCHES);
        assertEquals(1, StatsBombCatalogue.search(ms, "croatia final").size());
        assertEquals(3, StatsBombCatalogue.search(ms, "france").size());
        assertEquals(3, StatsBombCatalogue.search(ms, "2018").size());
        assertEquals(0, StatsBombCatalogue.search(ms, "croatia arsenal").size());
        assertEquals(3, StatsBombCatalogue.search(ms, "").size());
        assertEquals(3, StatsBombCatalogue.search(ms, null).size());
    }

    @Test
    public void searchCompetitionsMatchesNameCountrySeason() {
        List<StatsBombCatalogue.Competition> comps = StatsBombCatalogue.parseCompetitions(COMPETITIONS);
        assertEquals(1, StatsBombCatalogue.searchCompetitions(comps, "world cup").size());
        assertEquals(1, StatsBombCatalogue.searchCompetitions(comps, "england 2023").size());
        assertEquals(0, StatsBombCatalogue.searchCompetitions(comps, "spain").size());
    }

    @Test
    public void seasonsForDeduplicates() {
        List<StatsBombCatalogue.Competition> comps = StatsBombCatalogue.parseCompetitions(COMPETITIONS);
        assertEquals(1, StatsBombCatalogue.seasonsFor(comps, 43).size());
        assertEquals(0, StatsBombCatalogue.seasonsFor(comps, 999).size());
    }

    @Test
    public void toFixtureKeepsIdentity() {
        StatsBombCatalogue.CatalogueMatch m = StatsBombCatalogue.parseMatches(MATCHES).get(0);
        FixtureSearch.Fixture f = StatsBombCatalogue.toFixture(m);
        assertEquals("statsbomb", f.source);
        assertEquals("8658", f.sourceFixtureId);
        assertEquals("France", f.homeTeam);
        assertTrue(f.finished);
    }

    @Test
    public void urlsUseHudlHost() {
        assertTrue(StatsBombCatalogue.competitionsUrl().startsWith(
                "https://raw.githubusercontent.com/hudl/open-data/master/data/"));
        assertEquals("https://raw.githubusercontent.com/hudl/open-data/master/data/matches/43/3.json",
                StatsBombCatalogue.matchesUrl(43, 3));
        assertEquals("https://raw.githubusercontent.com/hudl/open-data/master/data/events/8658.json",
                StatsBombCatalogue.eventsUrl(8658));
    }

    @Test
    public void garbageParsesToEmpty() {
        assertTrue(StatsBombCatalogue.parseCompetitions("not json").isEmpty());
        assertTrue(StatsBombCatalogue.parseCompetitions(null).isEmpty());
        assertTrue(StatsBombCatalogue.parseMatches("{bad").isEmpty());
        assertTrue(StatsBombCatalogue.parseMatches("").isEmpty());
    }
}
