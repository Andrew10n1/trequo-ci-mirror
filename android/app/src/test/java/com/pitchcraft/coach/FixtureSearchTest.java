package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Fixture search: API-Football + football-data.org parsers (shapes verified live 5 Dec 2026). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class FixtureSearchTest {

    static final String API_FOOTBALL = "{"
            + "\"response\":[{"
            + "\"fixture\":{\"id\":1208138,\"referee\":\"M. Oliver\",\"timezone\":\"UTC\","
            + "\"date\":\"2026-06-11T17:00:00+00:00\","
            + "\"periods\":{\"first\":1781770800,\"second\":1781774400},"
            + "\"venue\":{\"id\":556,\"name\":\"MetLife Stadium\",\"city\":\"New York\"},"
            + "\"status\":{\"long\":\"Match Finished\",\"short\":\"FT\",\"elapsed\":90}},"
            + "\"league\":{\"id\":1,\"name\":\"World Cup\",\"country\":\"World\","
            + "\"logo\":\"x\",\"flag\":null,\"season\":2026,\"round\":\"Group Stage - 1\"},"
            + "\"teams\":{\"home\":{\"id\":1,\"name\":\"Mexico\",\"logo\":\"x\",\"winner\":true},"
            + "\"away\":{\"id\":2,\"name\":\"South Africa\",\"logo\":\"y\",\"winner\":false}},"
            + "\"goals\":{\"home\":2,\"away\":1},"
            + "\"score\":{\"halftime\":{\"home\":1,\"away\":0},\"fulltime\":{\"home\":2,\"away\":1},"
            + "\"extratime\":{\"home\":null,\"away\":null},\"penalty\":{\"home\":null,\"away\":null}}"
            + "},{"
            + "\"fixture\":{\"id\":1208139,\"date\":\"2026-06-12T20:00:00+00:00\","
            + "\"venue\":{\"id\":1,\"name\":\"SoFi Stadium\"},"
            + "\"status\":{\"long\":\"Not Started\",\"short\":\"NS\",\"elapsed\":null}},"
            + "\"league\":{\"id\":1,\"name\":\"World Cup\",\"country\":\"World\",\"season\":2026,"
            + "\"round\":\"Group Stage - 1\"},"
            + "\"teams\":{\"home\":{\"id\":3,\"name\":\"USA\"},\"away\":{\"id\":4,\"name\":\"Wales\"}},"
            + "\"goals\":{\"home\":null,\"away\":null},\"score\":{}}"
            + "]}";

    static final String FOOTBALL_DATA = "{"
            + "\"matches\":[{"
            + "\"id\":502234,\"utcDate\":\"2026-08-15T16:30:00Z\",\"status\":\"FINISHED\",\"stage\":\"REGULAR_SEASON\","
            + "\"homeTeam\":{\"id\":57,\"name\":\"Arsenal FC\"},"
            + "\"awayTeam\":{\"id\":65,\"name\":\"Manchester City FC\"},"
            + "\"score\":{\"winner\":\"HOME_TEAM\",\"duration\":\"REGULAR\","
            + "\"fullTime\":{\"home\":2,\"away\":0},\"halfTime\":{\"home\":1,\"away\":0}},"
            + "\"competition\":{\"id\":2021,\"name\":\"Premier League\",\"code\":\"PL\",\"type\":\"LEAGUE\"},"
            + "\"season\":{\"id\":2287,\"startDate\":\"2026-08-01\",\"endDate\":\"2027-05-31\",\"currentMatchday\":1}"
            + "},{"
            + "\"id\":502235,\"utcDate\":\"2026-08-16T13:00:00Z\",\"status\":\"SCHEDULED\",\"stage\":\"REGULAR_SEASON\","
            + "\"homeTeam\":{\"id\":64,\"name\":\"Liverpool FC\"},"
            + "\"awayTeam\":{\"id\":61,\"name\":\"Chelsea FC\"},"
            + "\"score\":{\"winner\":null,\"duration\":\"REGULAR\",\"fullTime\":{\"home\":null,\"away\":null}},"
            + "\"competition\":{\"id\":2021,\"name\":\"Premier League\"},"
            + "\"season\":{\"id\":2287,\"startDate\":\"2026-08-01\"}"
            + "}]}";

    @Test
    public void apiFootballParsesFinishedAndScheduled() {
        List<FixtureSearch.Fixture> fs = FixtureSearch.ApiFootball.parse(API_FOOTBALL);
        assertEquals(2, fs.size());
        FixtureSearch.Fixture f = fs.get(0);
        assertEquals("api-football", f.source);
        assertEquals("1208138", f.sourceFixtureId);
        assertEquals("Mexico", f.homeTeam);
        assertEquals("South Africa", f.awayTeam);
        assertEquals("2026-06-11", f.date);
        assertEquals("World Cup", f.competition);
        assertEquals("2026", f.season);
        assertEquals(Integer.valueOf(2), f.homeScore);
        assertEquals(Integer.valueOf(1), f.awayScore);
        assertTrue(f.finished);
        assertEquals("MetLife Stadium", f.venue);
        FixtureSearch.Fixture g = fs.get(1);
        assertFalse(g.finished);
        assertNull(g.homeScore);
    }

    @Test
    public void footballDataParsesFinishedAndScheduled() {
        List<FixtureSearch.Fixture> fs = FixtureSearch.FootballDataOrg.parse(FOOTBALL_DATA);
        assertEquals(2, fs.size());
        FixtureSearch.Fixture f = fs.get(0);
        assertEquals("football-data.org", f.source);
        assertEquals("502234", f.sourceFixtureId);
        assertEquals("Arsenal FC", f.homeTeam);
        assertEquals("Manchester City FC", f.awayTeam);
        assertEquals("2026-08-15", f.date);
        assertEquals("Premier League", f.competition);
        assertEquals("2026", f.season);
        assertEquals(Integer.valueOf(2), f.homeScore);
        assertEquals(Integer.valueOf(0), f.awayScore);
        assertTrue(f.finished);
        assertFalse(fs.get(1).finished);
    }

    @Test
    public void searchIsTokenAndAcrossFields() {
        List<FixtureSearch.Fixture> fs = FixtureSearch.ApiFootball.parse(API_FOOTBALL);
        assertEquals(1, FixtureSearch.search(fs, "mexico world").size());
        assertEquals(1, FixtureSearch.search(fs, "2026-06-12").size());
        assertEquals(0, FixtureSearch.search(fs, "mexico wales").size());
        assertEquals(2, FixtureSearch.search(fs, "").size());
    }

    @Test
    public void onDateAndForTeam() {
        List<FixtureSearch.Fixture> fs = FixtureSearch.FootballDataOrg.parse(FOOTBALL_DATA);
        assertEquals(1, FixtureSearch.onDate(fs, "2026-08-15").size());
        assertEquals(0, FixtureSearch.onDate(fs, "2026-08-17").size());
        assertEquals(1, FixtureSearch.forTeam(fs, "arsenal").size());
        assertEquals(1, FixtureSearch.forTeam(fs, "chelsea").size());
        assertEquals(0, FixtureSearch.forTeam(fs, "").size());
    }

    @Test
    public void sameFixtureMatchesAcrossSources() {
        FixtureSearch.Fixture a = FixtureSearch.ApiFootball.parse(API_FOOTBALL).get(0);
        FixtureSearch.Fixture b = new FixtureSearch.Fixture();
        b.source = "football-data.org";
        b.sourceFixtureId = "999";
        b.homeTeam = "mexico";
        b.awayTeam = "South Africa";
        b.competition = "World Cup";
        b.date = "2026-06-11";
        assertTrue(a.sameFixture(b));
        b.date = "2026-06-12";
        assertFalse(a.sameFixture(b));
    }

    @Test
    public void urlsAreWellFormed() {
        assertEquals("https://v3.football.api-sports.io/fixtures?league=1&season=2026&from=2026-06-11&to=2026-06-28",
                FixtureSearch.ApiFootball.fixturesUrl(1, 2026, "2026-06-11", "2026-06-28"));
        assertEquals("https://v3.football.api-sports.io/fixtures?date=2026-06-11",
                FixtureSearch.ApiFootball.fixturesByDateUrl("2026-06-11"));
        assertEquals("https://api.football-data.org/v4/matches?dateFrom=2026-08-15&dateTo=2026-08-16",
                FixtureSearch.FootballDataOrg.matchesUrl("2026-08-15", "2026-08-16"));
        assertEquals("https://api.football-data.org/v4/competitions/PL/matches",
                FixtureSearch.FootballDataOrg.competitionMatchesUrl("PL"));
    }

    @Test
    public void garbageParsesToEmpty() {
        assertTrue(FixtureSearch.ApiFootball.parse("nope").isEmpty());
        assertTrue(FixtureSearch.ApiFootball.parse(null).isEmpty());
        assertTrue(FixtureSearch.FootballDataOrg.parse("{}").isEmpty());
        assertTrue(FixtureSearch.FootballDataOrg.parse("").isEmpty());
    }

    @Test
    public void apiFootballCatalogueIdsAndFreePlanWindow() {
        // Verified 21 Dec 2026 with the owner's key (key never in repo).
        assertEquals(1040, FixtureSearch.ApiFootball.ZAMALEK_TEAM_ID);
        assertEquals(233, FixtureSearch.ApiFootball.EGYPT_PREMIER_LEAGUE_ID);
        assertEquals(12, FixtureSearch.ApiFootball.CAF_CHAMPIONS_LEAGUE_ID);
        assertEquals(6, FixtureSearch.ApiFootball.AFCON_LEAGUE_ID);
        assertEquals(100, FixtureSearch.API_FOOTBALL_DAILY_LIMIT);
        assertTrue(FixtureSearch.ApiFootball.freePlanCoversSeason(2022));
        assertTrue(FixtureSearch.ApiFootball.freePlanCoversSeason(2024));
        assertFalse(FixtureSearch.ApiFootball.freePlanCoversSeason(2021));
        // Current season is blocked on the free plan: not fresh data.
        assertFalse(FixtureSearch.ApiFootball.freePlanCoversSeason(2026));
        assertEquals("https://v3.football.api-sports.io/fixtures?team=1040&season=2024",
                FixtureSearch.ApiFootball.fixturesByTeamUrl(
                        FixtureSearch.ApiFootball.ZAMALEK_TEAM_ID, 2024));
        assertEquals("https://v3.football.api-sports.io/fixtures?league=12&season=2024",
                FixtureSearch.ApiFootball.fixturesByLeagueUrl(
                        FixtureSearch.ApiFootball.CAF_CHAMPIONS_LEAGUE_ID, 2024));
        assertTrue(FixtureSearch.ApiFootball.PROVENANCE.contains("API-Football"));
        assertTrue(FixtureSearch.ApiFootball.PROVENANCE.contains("not fresh"));
    }

    @Test
    public void apiFootballPlanErrorIsSurfacedNotEmptyFresh() {
        String blocked = "{\"errors\":{\"plan\":\"Free plans do not have access "
                + "to this season, try from 2022 to 2024.\"},\"response\":[]}";
        assertTrue(FixtureSearch.ApiFootball.planError(blocked).contains("2022 to 2024"));
        assertTrue(FixtureSearch.ApiFootball.parse(blocked).isEmpty());
        assertEquals("", FixtureSearch.ApiFootball.planError(API_FOOTBALL));
        assertEquals("", FixtureSearch.ApiFootball.planError(null));
        assertEquals("", FixtureSearch.ApiFootball.planError("{\"errors\":[]}"));
    }
}
