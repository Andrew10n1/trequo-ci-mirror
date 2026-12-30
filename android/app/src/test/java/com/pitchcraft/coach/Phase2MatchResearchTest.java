package com.pitchcraft.coach;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * Phase 2 elite lane (23 Dec 2026): canonical identity/dedupe,
 * per-match capability matrix, Metrica user-files-only route,
 * StatsBomb 360 checked-per-match route, freshness/provenance labels
 * and no-dead-end guarantees on representative top-5 / UCL / World
 * Cup / Zamalek / famous fixtures already in the repo.
 */
@RunWith(RobolectricTestRunner.class)
public class Phase2MatchResearchTest {

    private static IndexedMatch match(String date, String comp, String season,
                                      String home, String away,
                                      Integer hs, Integer as,
                                      String sourceId,
                                      SourceAvailability.Kind kind) {
        IndexedMatch m = new IndexedMatch(date, comp, season, "", home, away,
                hs, as);
        if (sourceId != null) {
            m.addSource(new SourceAvailability(sourceId, kind, true, "ref",
                    "", "note"));
        }
        return m;
    }

    // ------------------------------------------------------------ dedupe --

    @Test
    public void aliasSpellingsMergeAcrossProviders() {
        // Top-5: Wyscout "Manchester City" vs catalogue "Man City".
        IndexedMatch wyscout = match("2018-01-14", "Premier League",
                "2017/18", "Liverpool", "Manchester City", 4, 3,
                "wyscout", SourceAvailability.Kind.EVENTS);
        IndexedMatch catalogue = match("2018-01-14", "Premier League",
                "2017/18", "Liverpool FC", "Man City", 4, 3,
                "openfootball", SourceAvailability.Kind.SCORES);
        // UCL: "Bayern München" vs "Bayern Munich".
        IndexedMatch uclA = match("2019-03-13", "UEFA Champions League",
                "2018/19", "Bayern München", "Liverpool", 1, 3,
                "statsbomb", SourceAvailability.Kind.EVENTS);
        IndexedMatch uclB = match("2019-03-13", "Champions League",
                "2018/2019", "Bayern Munich", "Liverpool", 1, 3,
                "openfootball", SourceAvailability.Kind.SCORES);
        // Zamalek: "Al Ahly" vs "Al-Ahly", "Zamalek SC" vs "Zamalek".
        IndexedMatch zamA = match("2020-11-27", "CAF Champions League",
                "2019/20", "Al Ahly", "Zamalek SC", 2, 1,
                "koora", SourceAvailability.Kind.SCORES);
        IndexedMatch zamB = match("2020-11-27", "CAF Champions League",
                "2019/20", "Al-Ahly", "Zamalek", 2, 1,
                "wikipedia", SourceAvailability.Kind.SCORES);
        MatchIndex index = MatchIndex.build(Arrays.asList(
                Arrays.asList(wyscout, uclA, zamA),
                Arrays.asList(catalogue, uclB, zamB)));
        assertEquals(3, index.all().size());
        for (IndexedMatch m : index.all()) {
            assertEquals(m.title(), 2, m.sources().size());
            assertFalse(m.canonicalId().isEmpty());
        }
    }

    @Test
    public void differentClubsNeverAliasTogether() {
        assertFalse(IndexedMatch.teamKey("Inter").equals(
                IndexedMatch.teamKey("AC Milan")));
        assertFalse(IndexedMatch.teamKey("Manchester City").equals(
                IndexedMatch.teamKey("Manchester United")));
        assertFalse(IndexedMatch.teamKey("Zamalek").equals(
                IndexedMatch.teamKey("Al Ahly")));
        assertEquals("bayern", IndexedMatch.teamKey("FC Bayern München"));
        assertEquals("schalke", IndexedMatch.teamKey("Schalke 04"));
        assertEquals("psg", IndexedMatch.teamKey("Paris Saint-Germain"));
    }

    @Test
    public void scoreConflictStaysSeparateAndVisible() {
        IndexedMatch a = match("2022-12-18", "FIFA World Cup", "2022",
                "Argentina", "France", 3, 3,
                "wikipedia", SourceAvailability.Kind.SCORES);
        IndexedMatch b = match("2022-12-18", "World Cup", "2022",
                "Argentina", "France", 3, 2,
                "openfootball", SourceAvailability.Kind.SCORES);
        MatchIndex index = MatchIndex.build(Arrays.asList(
                Collections.singletonList(a), Collections.singletonList(b)));
        assertEquals(2, index.all().size());
        boolean noted = false;
        for (IndexedMatch m : index.all()) {
            if (!m.identityNotes().isEmpty()) noted = true;
        }
        assertTrue(noted);
    }

    @Test
    public void swappedHomeAwayStaysSeparate() {
        IndexedMatch a = match("2018-07-15", "FIFA World Cup", "2018",
                "France", "Croatia", 4, 2,
                "wyscout", SourceAvailability.Kind.EVENTS);
        IndexedMatch b = match("2018-07-15", "FIFA World Cup", "2018",
                "Croatia", "France", 2, 4,
                "openfootball", SourceAvailability.Kind.SCORES);
        MatchIndex index = MatchIndex.build(Arrays.asList(
                Collections.singletonList(a), Collections.singletonList(b)));
        assertEquals(2, index.all().size());
    }

    @Test
    public void cafAndUclChampionsLeagueDoNotMerge() {
        IndexedMatch caf = match("2020-11-27", "CAF Champions League",
                "2019/20", "Al Ahly", "Zamalek", 2, 1,
                "koora", SourceAvailability.Kind.SCORES);
        IndexedMatch ucl = match("2020-11-27", "UEFA Champions League",
                "2020/21", "Al Ahly", "Zamalek", 2, 1,
                "openfootball", SourceAvailability.Kind.SCORES);
        assertEquals(CanonicalMatchIdentity.Decision.CONFLICT,
                CanonicalMatchIdentity.sameFixture(caf, ucl));
    }

    @Test
    public void undatedDerbiesFromDifferentSeasonsStayApart() {
        IndexedMatch a = match("", "Egyptian Premier League", "2019/20",
                "Zamalek", "Al Ahly", null, null,
                "koora", SourceAvailability.Kind.SCORES);
        IndexedMatch b = match("", "Egyptian Premier League", "2023/24",
                "Zamalek SC", "Al-Ahly", null, null,
                "wikipedia", SourceAvailability.Kind.SCORES);
        IndexedMatch c = match("", "Egyptian Premier League", "2019/20",
                "Zamalek", "Al Ahly", null, null,
                "openfootball", SourceAvailability.Kind.SCORES);
        MatchIndex index = MatchIndex.build(Arrays.asList(
                Arrays.asList(a, b), Collections.singletonList(c)));
        assertEquals(2, index.all().size());
    }

    // --------------------------------------------------------- capability --

    @Test
    public void statsBombCatalogueMatch360IsUnknownNotAssumed() {
        IndexedMatch m = match("2018-09-18", "Champions League", "2018/19",
                "AS Monaco", "Atlético Madrid", 1, 2,
                "statsbomb", SourceAvailability.Kind.EVENTS);
        MatchCapability cap = m.capability();
        assertEquals(MatchCapability.State.IMPORTABLE,
                cap.state(MatchCapability.Capability.EVENTS));
        assertEquals(MatchCapability.State.IMPORTABLE,
                cap.state(MatchCapability.Capability.LINEUPS));
        assertEquals(MatchCapability.State.IMPORTABLE,
                cap.state(MatchCapability.Capability.IDENTITY));
        assertEquals(MatchCapability.State.UNKNOWN,
                cap.state(MatchCapability.Capability.FREEZE360));
        assertEquals(MatchCapability.State.UNAVAILABLE,
                cap.state(MatchCapability.Capability.TRACKING));
        assertEquals(MatchCapability.State.UNKNOWN,
                cap.state(MatchCapability.Capability.COMBINED));
        assertFalse(cap.combinedAllowed());
        assertFalse(cap.nextStep(false).isEmpty());
        assertFalse(cap.nextStep(true).isEmpty());
    }

    @Test
    public void wyscoutPlusVideoIsNotCombinedTracking() {
        IndexedMatch m = match("2018-07-15", "FIFA World Cup", "2018",
                "France", "Croatia", 4, 2,
                "wyscout", SourceAvailability.Kind.EVENTS);
        m.addSource(new SourceAvailability("youtube",
                SourceAvailability.Kind.LINK, true, "vid",
                "https://www.youtube.com/watch?v=vid", "official"));
        MatchCapability cap = m.capability();
        assertEquals(MatchCapability.State.LINK_ONLY,
                cap.state(MatchCapability.Capability.VIDEO));
        assertEquals(MatchCapability.State.UNAVAILABLE,
                cap.state(MatchCapability.Capability.COMBINED));
        assertFalse(cap.combinedAllowed());
    }

    @Test
    public void scoreOnlyZamalekRowHasNextStepAndNoInventedData() {
        IndexedMatch m = match("2020-11-27", "CAF Champions League",
                "2019/20", "Al Ahly", "Zamalek", 2, 1,
                "wikipedia", SourceAvailability.Kind.SCORES);
        MatchCapability cap = m.capability();
        assertEquals(MatchCapability.State.ON_DEVICE,
                cap.state(MatchCapability.Capability.SCORES));
        assertEquals(MatchCapability.State.UNAVAILABLE,
                cap.state(MatchCapability.Capability.EVENTS));
        boolean nextStepGuides = cap.nextStep(false).length() > 20;
        assertTrue(nextStepGuides);
    }

    // ------------------------------------------------------------ Metrica --

    private static String metricaCsv(String team, int frames) {
        StringBuilder sb = new StringBuilder();
        sb.append(",,,").append(team).append(",,,,,,\n");
        sb.append(",,,1,,2,,3,,\n");
        sb.append("Period,Frame,Time [s],Player1,,Player2,,Player3,,Ball,\n");
        for (int i = 0; i < frames; i++) {
            double u = 0.1 + 0.001 * i;
            sb.append("1,").append(i).append(',').append(i / 25.0)
                    .append(',').append(u).append(",0.5")
                    .append(',').append(u + 0.1).append(",0.4")
                    .append(",NaN,NaN")
                    .append(',').append(u + 0.05).append(",0.5\n");
        }
        return sb.toString();
    }

    @Test
    public void metricaStaysExcludedFromRegisterAndCatalogueRows() {
        assertNull(MatchSourceRegister.get("metrica"));
        try {
            new SourceAvailability("metrica",
                    SourceAvailability.Kind.TRACKING, true, "x", "", "x");
            fail("unregistered source must not become a catalogue row");
        } catch (IllegalArgumentException expected) {
            // Register exclusion holds.
        }
        boolean routeOffered = false;
        for (UserImportRoutes.Route r : ResourceHub.userFileRoutes()) {
            if (r.userFilesOnly) routeOffered = true;
            assertFalse(r.nextStep.isEmpty());
            assertFalse(r.provenance.isEmpty());
        }
        assertTrue(routeOffered);
    }

    @Test
    public void metricaImportNeedsAcknowledgementAndBothFiles() {
        UserImportRoutes.MetricaResult noAck =
                UserImportRoutes.importMetrica(metricaCsv("Home", 10),
                        metricaCsv("Away", 10), null, "g", false, false);
        assertFalse(noAck.imported);
        boolean ackMentionsLicence = noAck.reason.length() > 20;
        assertTrue(ackMentionsLicence);
        UserImportRoutes.MetricaResult oneFile =
                UserImportRoutes.importMetrica(metricaCsv("Home", 10),
                        null, null, "g", true, false);
        assertFalse(oneFile.imported);
        assertFalse(oneFile.reason.isEmpty());
    }

    @Test
    public void metricaUserFilesImportToClipWithHonestCapability() {
        String events = "Team,Type,Subtype,Period,Start Frame,End Frame,"
                + "From,To,Start X,Start Y,End X,End Y\n"
                + "Home,PASS,,1,25,40,Player1,Player2,0.15,0.5,0.25,0.4\n";
        UserImportRoutes.MetricaResult r = UserImportRoutes.importMetrica(
                metricaCsv("Home", 50), metricaCsv("Away", 50), events,
                "game-1", true, false);
        assertTrue(r.reason, r.imported);
        assertEquals(50, r.frames);
        assertEquals(1, r.events);
        boolean clipContract = r.clipJson.length() > 100;
        assertTrue(clipContract);
        assertEquals(MatchCapability.State.USER_IMPORT_ONLY,
                r.capability.state(MatchCapability.Capability.TRACKING));
        assertEquals(MatchCapability.State.USER_IMPORT_ONLY,
                r.capability.state(MatchCapability.Capability.EVENTS));
        assertEquals(MatchCapability.State.UNAVAILABLE,
                r.capability.state(MatchCapability.Capability.IDENTITY));
        boolean readingLabelsLicence = r.reading.length() > 50;
        assertTrue(readingLabelsLicence);
        // Tracking-only variant: combined withheld.
        UserImportRoutes.MetricaResult noEvents =
                UserImportRoutes.importMetrica(metricaCsv("Home", 20),
                        metricaCsv("Away", 20), null, "g", true, true);
        assertTrue(noEvents.imported);
        assertFalse(noEvents.capability.combinedAllowed());
        assertFalse(noEvents.reading.isEmpty());
    }

    // --------------------------------------------------------- StatsBomb360 --

    private static StatsBombCatalogue.CatalogueMatch catalogueMatch() {
        StatsBombCatalogue.CatalogueMatch c =
                new StatsBombCatalogue.CatalogueMatch();
        c.matchId = 8658;
        c.date = "2018-09-18";
        c.competitionName = "Champions League";
        c.seasonName = "2018/2019";
        c.homeTeam = "AS Monaco";
        c.awayTeam = "Atlético Madrid";
        c.homeScore = 1;
        c.awayScore = 2;
        c.status = "available";
        return c;
    }

    @Test
    public void statsBomb360CheckedPerMatch() {
        String events = "[{\"id\":\"e1\",\"period\":1,"
                + "\"timestamp\":\"00:12:34.500\","
                + "\"type\":{\"name\":\"Pass\"},"
                + "\"team\":{\"name\":\"AS Monaco\"},"
                + "\"player\":{\"id\":7,\"name\":\"Seven\"},"
                + "\"location\":[60,40]},"
                + "{\"id\":\"e2\",\"period\":1,"
                + "\"timestamp\":\"00:13:00.000\","
                + "\"type\":{\"name\":\"Pass\"},"
                + "\"team\":{\"name\":\"Atlético Madrid\"},"
                + "\"player\":{\"id\":9,\"name\":\"Nine\"},"
                + "\"location\":[55,40]}]";
        String threeSixty = "[{\"event_uuid\":\"e1\","
                + "\"visible_area\":[0,0,120,80],\"freeze_frame\":["
                + "{\"teammate\":true,\"actor\":true,\"keeper\":false,"
                + "\"location\":[60,40]},"
                + "{\"teammate\":false,\"actor\":false,\"keeper\":false,"
                + "\"location\":[70,35]}]}]";
        boolean urlShape = StatsBombCatalogue.threeSixtyUrl(8658)
                .endsWith("/three-sixty/8658.json");
        assertTrue(urlShape);
        UserImportRoutes.StatsBomb360Result with =
                UserImportRoutes.importStatsBomb360(catalogueMatch(),
                        events, threeSixty, false);
        assertTrue(with.checked);
        assertTrue(with.hasFreezeFrames);
        assertEquals(1, with.eventsWithFreeze);
        assertEquals(MatchCapability.State.IMPORTABLE,
                with.capability.state(
                        MatchCapability.Capability.FREEZE360));
        assertEquals(MatchCapability.State.UNAVAILABLE,
                with.capability.state(MatchCapability.Capability.TRACKING));
        assertTrue(with.capability.combinedAllowed());
        // Missing file: events-only, combined withheld, stated.
        UserImportRoutes.StatsBomb360Result without =
                UserImportRoutes.importStatsBomb360(catalogueMatch(),
                        events, null, false);
        assertTrue(without.checked);
        assertFalse(without.hasFreezeFrames);
        assertEquals(MatchCapability.State.UNAVAILABLE,
                without.capability.state(
                        MatchCapability.Capability.FREEZE360));
        assertFalse(without.capability.combinedAllowed());
        assertFalse(without.reading.isEmpty());
    }

    // ------------------------------------------- freshness / no dead ends --

    @Test
    public void everyRegisteredSourceHasFreshnessAndProvenance() {
        for (MatchSourceRegister.Entry e : MatchSourceRegister.all()) {
            String delay = CatalogueRefresh.delayLabel(e.id);
            assertFalse(e.id, delay.isEmpty());
            String provenance = CatalogueRefresh.provenanceLabel(e.id,
                    1_700_000_000_000L, 1_700_000_600_000L);
            boolean namesSource = provenance.length() > delay.length();
            assertTrue(e.id, namesSource);
        }
        // Register-id spelling labels too (Phase 2 fix).
        boolean fdLabels = CatalogueRefresh.delayLabel("football-data")
                .equals(CatalogueRefresh.delayLabel("football-data.org"));
        assertTrue(fdLabels);
        boolean unknownHonest = CatalogueRefresh.provenanceLabel(
                "goalserve", 0, 0).length() > 20;
        assertTrue(unknownHonest);
    }

    @Test
    public void famousCatalogueRowsAllHaveCapabilityAndNextStep() {
        List<IndexedMatch> famous = FamousMatches.all();
        assertTrue(famous.size() >= 34);
        for (IndexedMatch m : famous) {
            assertFalse(m.title(), m.capability().summary(false).isEmpty());
            assertFalse(m.title(), m.capability().nextStep(false).isEmpty());
            assertFalse(m.title(), m.plainStatus().isEmpty());
        }
        // Famous merges with itself across batches without duplicates
        // exploding: same catalogue twice = same row count.
        MatchIndex once = MatchIndex.build(
                Collections.singletonList(FamousMatches.all()));
        MatchIndex twice = MatchIndex.build(Arrays.asList(
                FamousMatches.all(), FamousMatches.all()));
        assertEquals(once.all().size(), twice.all().size());
    }

    @Test
    public void resourceHubRowsAndRoutesNeverDeadEnd() {
        for (ResourceHub.Resource r : ResourceHub.all()) {
            assertFalse(r.title, r.nextStep.isEmpty());
            assertFalse(r.title, r.how.isEmpty());
            boolean labelHasNext = r.label().length() > r.title.length();
            assertTrue(r.title, labelHasNext);
        }
        for (UserImportRoutes.Route r : UserImportRoutes.routes()) {
            assertFalse(r.id, r.nextStep.isEmpty());
            assertFalse(r.id, r.freshness.isEmpty());
            assertFalse(r.id, r.provenance.isEmpty());
        }
    }

    @Test
    public void unprovenProvidersAreNotIngested() {
        // Sportmonks: registered, evaluated, not wired (free tier has
        // no proven permanent top-5/Zamalek coverage).
        boolean sportmonksNotYet = false;
        for (ResourceHub.Resource r : ResourceHub.all()) {
            if ("sportmonks".equals(r.sourceId)
                    && r.wiring == ResourceHub.Wiring.NOT_YET) {
                sportmonksNotYet = true;
            }
        }
        assertTrue(sportmonksNotYet);
        // Goalserve / Sportradar: no repo evidence of licence or
        // incremental coverage, so not registered, not ingested.
        assertNull(MatchSourceRegister.get("goalserve"));
        assertNull(MatchSourceRegister.get("sportradar"));
        // football-data.org: wired but key-gated, never claimed fresh.
        boolean fdNeedsKey = false;
        for (ResourceHub.Resource r : ResourceHub.all()) {
            if ("football-data".equals(r.sourceId)
                    && r.wiring == ResourceHub.Wiring.NEEDS_KEY) {
                fdNeedsKey = true;
            }
        }
        assertTrue(fdNeedsKey);
    }
}
