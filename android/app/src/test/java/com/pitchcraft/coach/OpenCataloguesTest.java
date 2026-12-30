package com.pitchcraft.coach;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
public class OpenCataloguesTest {
    @Test public void openFootballParsesFreshAndArchiveScores() {
        String body = "{\"name\":\"English Premier League 2026/27\",\"matches\":["
                + "{\"round\":\"Matchday 16\",\"date\":\"2026-12-19\",\"team1\":\"Arsenal FC\","
                + "\"team2\":\"Manchester United FC\"},"
                + "{\"round\":\"Matchday 5\",\"date\":\"2026-09-20\",\"team1\":\"Fulham FC\","
                + "\"team2\":\"Manchester United FC\",\"score\":{\"ft\":[1,1]}}]}";
        List<IndexedMatch> ms = OpenCatalogues.parseOpenFootball(body, "PL");
        assertEquals(2, ms.size());
        assertEquals(null, ms.get(0).homeScore);
        assertEquals(Integer.valueOf(1), ms.get(1).homeScore);
        assertTrue(ms.get(0).attributions().get(0).contains("CC0"));
    }

    @Test public void zamalekEgyptAndWorldCupEuroFeedsExist() {
        assertTrue(OpenCatalogues.egyptFeed(2024).url.contains("eg.1.json"));
        assertTrue(OpenCatalogues.worldCupFeed(2022).url.contains("worldcup.json"));
        assertTrue(OpenCatalogues.euroFeed(2024).url.contains("euro.json"));
        assertEquals(23, OpenCatalogues.WORLD_CUP_YEARS.length);
        String wc = "{\"name\":\"World Cup 2022\",\"matches\":[{\"round\":\"Final\","
                + "\"date\":\"2022-12-18\",\"team1\":\"Argentina\",\"team2\":\"France\","
                + "\"score\":{\"ft\":[3,3]}}]}";
        assertEquals("3–3", OpenCatalogues.parseOpenFootball(wc, "WC").get(0).scoreText());
    }

    @Test public void openLigaDbFinishedOnlyScores() {
        String body = "[{\"matchID\":1,\"matchDateTimeUTC\":\"2026-12-20T17:30:00Z\","
                + "\"leagueName\":\"Bundesliga\",\"leagueSeason\":2026,\"matchIsFinished\":true,"
                + "\"group\":{\"groupName\":\"16. Spieltag\"},"
                + "\"team1\":{\"teamName\":\"Bayern\"},\"team2\":{\"teamName\":\"Dortmund\"},"
                + "\"matchResults\":[{\"resultTypeID\":2,\"pointsTeam1\":2,\"pointsTeam2\":1}]},"
                + "{\"matchID\":2,\"matchDateTimeUTC\":\"2026-12-21T17:30:00Z\","
                + "\"leagueName\":\"Bundesliga\",\"leagueSeason\":2026,\"matchIsFinished\":false,"
                + "\"team1\":{\"teamName\":\"Leipzig\"},\"team2\":{\"teamName\":\"Stuttgart\"},"
                + "\"matchResults\":[{\"resultTypeID\":2,\"pointsTeam1\":1,\"pointsTeam2\":0}]}]";
        List<IndexedMatch> ms = OpenCatalogues.parseOpenLigaDb(body);
        assertEquals(Integer.valueOf(2), ms.get(0).homeScore);
        assertEquals(null, ms.get(1).homeScore);
        assertTrue(ms.get(0).attributions().get(0).contains("ODbL"));
    }

    @Test public void refreshPolicyAndHonestLabels() {
        long now = 1_000_000_000L;
        assertTrue(CatalogueRefresh.shouldRefresh(0, now, true));
        assertFalse(CatalogueRefresh.shouldRefresh(now - 60_000, now, true));
        assertTrue(CatalogueRefresh.shouldRefresh(now - 16 * 60_000, now, true));
        assertFalse(CatalogueRefresh.shouldRefresh(now - 16 * 60_000, now, false));
        assertTrue(CatalogueRefresh.lastUpdatedLabel(now - 60_000, now).contains("Last updated"));
        assertTrue(CatalogueRefresh.delayLabel("openfootball").contains("lag"));
        assertTrue(CatalogueRefresh.recencyLabel("2026-12-21", "2026-12-21", false)
                .contains("not recorded yet"));
    }

    @Test public void freshFeedsCoverTop5() {
        List<OpenCatalogues.Feed> feeds = OpenCatalogues.freshFeeds(2026);
        String all = feeds.toString();
        assertEquals(16, feeds.size()); // 9 open + UCL/UEL/DFB (D-04) + 2./3. Liga + 2 Koora personal
        assertTrue(OpenCatalogues.COVERAGE_LINE.contains("Zamalek"));
        assertTrue(OpenCatalogues.COVERAGE_LINE.contains("CAF"));
        // Current Egypt season is probed as a recent feed, archive stays archive.
        boolean probe = false;
        for (OpenCatalogues.Feed f : feeds) {
            if (OpenCatalogues.isEgyptCurrentFeed(f, 2026)) probe = f.recent;
        }
        assertTrue(probe);
        assertFalse(OpenCatalogues.egyptFeed(2024).recent);
        // Personal-use fresh route: Koora facts, labelled, robots-guarded.
        assertTrue(OpenCatalogues.CAF_EGYPT_GUIDANCE.contains("personal use"));
        assertTrue(OpenCatalogues.CAF_EGYPT_GUIDANCE.contains("API-Football"));
        assertTrue(OpenCatalogues.CAF_EGYPT_GUIDANCE.contains("Koora Now"));
        assertTrue(OpenCatalogues.CAF_EGYPT_GUIDANCE.contains("do not redistribute"));
        assertEquals("https://koora.now/en/", OpenCatalogues.KOORA_NOW_URL);
        assertTrue(OpenCatalogues.KOORA_NOW_LABEL.contains("personal education/research only"));
        assertTrue(OpenCatalogues.KOORA_NOW_LABEL.contains("do not redistribute"));
        assertTrue(OpenCatalogues.kooraUrlAllowed(
                "https://koora.now/en/matches/egypt-premier-league-552/"));
        assertTrue(OpenCatalogues.kooraUrlAllowed("https://koora.now/en/matches/today/"));
        assertFalse(OpenCatalogues.kooraUrlAllowed("https://koora.now/en/api/matches"));
        assertFalse(OpenCatalogues.kooraUrlAllowed(
                "https://koora.now/en/match/x-vs-y-1/live/"));
        assertFalse(OpenCatalogues.kooraUrlAllowed("https://koora.now/en/?q=zamalek"));
    }

    @Test public void apiFootballGuidanceIsExactAndHonestAboutFreePlan() {
        // Exact verified IDs and season-2024 counts, with provenance.
        String cat = OpenCatalogues.API_FOOTBALL_CATALOGUE;
        assertTrue(cat.contains("Zamalek SC team 1040"));
        assertTrue(cat.contains("Egypt Premier League 233"));
        assertTrue(cat.contains("CAF Champions League 12"));
        assertTrue(cat.contains("Africa Cup of Nations 6"));
        assertTrue(cat.contains("100 requests/day"));
        assertTrue(cat.contains("seasons 2022-2024 only"));
        assertTrue(cat.contains("Zamalek 45"));
        assertTrue(cat.contains("148"));
        assertTrue(cat.contains("225"));
        assertTrue(cat.contains("never presented as fresh"));
        // Free key = archive; fresh route is Koora personal fetch.
        String g = OpenCatalogues.CAF_EGYPT_GUIDANCE;
        assertTrue(g.contains("current season blocked"));
        assertTrue(g.contains("Koora Now"));
        assertTrue(g.contains("personal use"));
        assertFalse(g.contains("For fresh CAF/Egypt fixtures and scores: 1) add your free"));
        assertTrue(OpenCatalogues.COVERAGE_LINE.contains("2022-2024"));
        assertTrue(OpenCatalogues.COVERAGE_LINE.contains("personal-use only"));
    }

    @Test public void kooraTextParserKeepsFactsOnly() {
        String html = "<html><body><h2>Recent results</h2>"
                + "<h3>Monday 14 December</h3><p>Round 11</p>"
                + "<div>Smouha</div><div>Full-time</div><div>1</div>"
                + "<div>5:00 PM 0</div><div>Zamalek SC</div>"
                + "<h3>Wednesday 23 December</h3><p>Round 12</p>"
                + "<div>Zamalek SC</div><div>Not started</div>"
                + "<div>8:00 PM</div><div>El Geish</div>"
                + "<h3>Monday 4 January</h3><p>Round 14</p>"
                + "<div>Zamalek SC</div><div>Not started</div>"
                + "<div>5:00 PM</div><div>Wadi Degla</div>"
                + "</body></html>";
        List<IndexedMatch> ms = OpenCatalogues.parseKoora(
                html, "Egypt Premier League", 2026);
        assertEquals(3, ms.size());
        assertEquals("2026-12-14", ms.get(0).date);
        assertEquals(Integer.valueOf(1), ms.get(0).homeScore);
        assertEquals(Integer.valueOf(0), ms.get(0).awayScore);
        assertEquals("Zamalek SC", ms.get(0).away);
        assertEquals(null, ms.get(1).homeScore);
        // January belongs to the next calendar year of the season.
        assertEquals("2027-01-04", ms.get(2).date);
        assertTrue(ms.get(0).attributions().get(0).contains("personal-use only"));
        assertEquals("koora", ms.get(0).sources().get(0).sourceId);
    }

    @Test public void kooraJsonLdParserAndEmptyPage() {
        String html = "<script type=\"application/ld+json\">"
                + "{\"@type\":\"SportsEvent\",\"startDate\":\"2026-12-19T17:00:00Z\","
                + "\"homeTeam\":{\"name\":\"Zamalek SC\"},"
                + "\"awayTeam\":{\"name\":\"Young Africans\"},"
                + "\"homeScore\":3,\"awayScore\":1,"
                + "\"url\":\"https://koora.now/en/match/zamalek-vs-young-africans-1/\"}"
                + "</script>";
        List<IndexedMatch> ms = OpenCatalogues.parseKoora(
                html, "CAF Champions League", 2026);
        assertEquals(1, ms.size());
        assertEquals("2026-12-19", ms.get(0).date);
        assertEquals(Integer.valueOf(3), ms.get(0).homeScore);
        assertTrue(OpenCatalogues.parseKoora("<html>no matches</html>",
                "Egypt", 2026).isEmpty());
        assertTrue(OpenCatalogues.parseKoora("", "Egypt", 2026).isEmpty());
    }
}
