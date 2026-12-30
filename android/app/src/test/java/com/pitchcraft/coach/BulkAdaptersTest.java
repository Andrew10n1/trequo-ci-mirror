package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Arrays;
import java.util.List;

/**
 * Tests for the bulk-events adapters (5 Dec 2026). Every fixture below is copied verbatim
 * from a real source file — the openplay and IMPECT excerpts are the converters' own
 * output for matches 956886 and 122838 (run live 5 Dec 2026), the Wyscout excerpts are
 * raw mirror rows from match 2499943 (downloaded live 5 Dec 2026). Nothing is invented:
 * the expected coordinates are the documented mappings applied to those real values.
 *
 * <p>Coordinate evidence (docs/bulk-events-format.md §3): the full-back test proves the
 * openplay and IMPECT frames flip y while the Wyscout frame does not. These tests pin
 * that: Barcelona LB Mathieu (openplay y 98.0) lands at LOW canonical y (1.6), RB Dani
 * Alves (y 16.8) at HIGH y (66.56); Bayern LB Davies (adj y +28.3) lands at LOW y
 * (6.71); Liverpool LB Robertson (raw y 5) lands at LOW y (4.0), RB Gomez (raw y 90)
 * at HIGH y (72.0).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class BulkAdaptersTest {

    private static final double DELTA = 0.01;

    // ---- openplay: converter output for match 956886, Sevilla–Barcelona, 11 Aug 2015 ----
    private static final String OPENPLAY_JSON =
            "{\"format\":\"bulk-normalized.v1\",\"source\":\"openplay\","
            + "\"coords\":\"openplay-0-100\","
            + "\"dataset_release\":\"openplay data-v0.1.0 (2014/15–2025/26; 2026/27 not included)\","
            + "\"fetched_at\":\"2026-12-05T10:30:00Z\",\"licence\":\"CC BY 4.0\","
            + "\"attribution\":\"openplay (Noah Bair)\","
            + "\"match\":{\"id\":956886,\"date\":\"2015-08-11\",\"competition\":\"UEFA Super Cup\","
            + "\"season\":\"2014/15\",\"stage\":\"\",\"home_team\":\"Barcelona\",\"away_team\":\"Sevilla\","
            + "\"home_score\":5,\"away_score\":4},\"total_events\":4,\"events\":["
            // Jérémy Mathieu (Barcelona LB) — source y 98.0 (HIGH: the openplay frame flips).
            + "{\"id\":\"1778913821\",\"index\":12,\"period\":1,\"minute\":0,\"second\":28,"
            + "\"timestamp\":\"00:00:28.000\",\"type\":\"Pass\",\"team\":\"Barcelona\","
            + "\"player\":\"Jérémy Mathieu\",\"recipient\":\"\",\"position\":\"\",\"playPattern\":\"\","
            + "\"x\":48.20000076293945,\"y\":98.0,\"endX\":41.0,\"endY\":83.19999694824219,"
            + "\"outcome\":\"\",\"xg\":null,\"bodyPart\":\"\"},"
            // Dani Alves (Barcelona RB) — source y 16.8 (LOW).
            + "{\"id\":\"2011983163\",\"index\":16,\"period\":1,\"minute\":0,\"second\":44,"
            + "\"timestamp\":\"00:00:44.000\",\"type\":\"Pass\",\"team\":\"Barcelona\","
            + "\"player\":\"Dani Alves\",\"recipient\":\"\",\"position\":\"\",\"playPattern\":\"\","
            + "\"x\":44.599998474121094,\"y\":16.799999237060547,\"endX\":59.5,"
            + "\"endY\":16.200000762939453,\"outcome\":\"\",\"xg\":null,\"bodyPart\":\"\"},"
            // Éver Banega's goal (free kick) — xG 0.04887, goal-mouth end (100, 54.6).
            + "{\"id\":\"394064257\",\"index\":24,\"period\":1,\"minute\":2,\"second\":37,"
            + "\"timestamp\":\"00:02:37.000\",\"type\":\"Shot\",\"team\":\"Sevilla\","
            + "\"player\":\"Éver Banega\",\"recipient\":\"\",\"position\":\"\","
            + "\"playPattern\":\"Direct Freekick\",\"x\":80.69999694824219,\"y\":62.29999923706055,"
            + "\"endX\":100.0,\"endY\":54.599998474121094,\"outcome\":\"Goal\","
            + "\"xg\":0.04887299984693527,\"bodyPart\":\"Right Foot\"},"
            // Gerard Piqué's missed header from a corner.
            + "{\"id\":\"1131320317\",\"index\":116,\"period\":1,\"minute\":10,\"second\":4,"
            + "\"timestamp\":\"00:10:04.000\",\"type\":\"Shot\",\"team\":\"Barcelona\","
            + "\"player\":\"Gerard Piqué\",\"recipient\":\"\",\"position\":\"\","
            + "\"playPattern\":\"From Corner\",\"x\":89.5,\"y\":46.599998474121094,"
            + "\"endX\":100.0,\"endY\":30.0,\"outcome\":\"Off T\",\"xg\":0.06951899826526642,"
            + "\"bodyPart\":\"Head\"}]}";

    // ---- IMPECT: converter output for match 122838, Werder–Bayern, 18 Aug 2023 ----
    private static final String IMPECT_JSON =
            "{\"format\":\"bulk-normalized.v1\",\"source\":\"impect\","
            + "\"coords\":\"impect-metres-centre\","
            + "\"dataset_release\":\"IMPECT Open Data iteration 743 (Bundesliga 2023/24)\","
            + "\"fetched_at\":\"2026-12-05T10:45:00Z\",\"licence\":\"non-commercial\","
            + "\"attribution\":\"IMPECT Open Data\","
            + "\"match\":{\"id\":122838,\"date\":\"2023-08-18\",\"competition\":\"Bundesliga\","
            + "\"season\":\"2023/24\",\"stage\":\"1. Spieltag\",\"home_team\":\"SV Werder Bremen\","
            + "\"away_team\":\"FC Bayern München\",\"home_score\":0,\"away_score\":4,"
            + "\"score_derived_from_events\":true},\"total_events\":3,\"events\":["
            // Alphonso Davies (Bayern LB) — adj y +28.3 (HIGH: the adj frame flips).
            + "{\"id\":\"4858179121\",\"index\":20,\"period\":1,\"minute\":0,\"second\":37,"
            + "\"timestamp\":\"00:00:37.000\",\"type\":\"Pass\",\"team\":\"FC Bayern München\","
            + "\"player\":\"Alphonso Davies\",\"recipient\":\"\",\"position\":\"\","
            + "\"playPattern\":\"\",\"x\":7.6,\"y\":28.3,\"endX\":11.6,\"endY\":21.8,"
            + "\"outcome\":\"Incomplete\",\"xg\":null,\"bodyPart\":\"Head\","
            + "\"source_position\":\"LEFT_WINGBACK_DEFENDER\",\"xt\":0.002712},"
            // Leroy Sané's goal — xG 0.40655, end at the goal line (52.5, 2.617).
            + "{\"id\":\"4858179239\",\"index\":136,\"period\":1,\"minute\":3,\"second\":12,"
            + "\"timestamp\":\"00:03:12.000\",\"type\":\"Shot\",\"team\":\"FC Bayern München\","
            + "\"player\":\"Leroy Sané\",\"recipient\":\"\",\"position\":\"\",\"playPattern\":\"\","
            + "\"x\":39.3,\"y\":-5.5,\"endX\":52.5,\"endY\":2.6173913043478265,\"outcome\":\"Goal\","
            + "\"xg\":0.40655,\"bodyPart\":\"Right Foot\",\"source_position\":\"RIGHT_WINGER\","
            + "\"xt\":0.315637},"
            // Davies pass with packing 2 (KPI 0) and xt.
            + "{\"id\":\"4858179156\",\"index\":54,\"period\":1,\"minute\":1,\"second\":12,"
            + "\"timestamp\":\"00:01:12.000\",\"type\":\"Pass\",\"team\":\"FC Bayern München\","
            + "\"player\":\"Alphonso Davies\",\"recipient\":\"Kingsley Coman\",\"position\":\"\","
            + "\"playPattern\":\"\",\"x\":-9.6,\"y\":27.8,\"endX\":-1.4,\"endY\":28.9,"
            + "\"outcome\":\"\",\"xg\":null,\"bodyPart\":\"\","
            + "\"source_position\":\"LEFT_WINGBACK_DEFENDER\",\"packing\":2,\"xt\":0.001643}]}";

    // ---- Wyscout: raw mirror rows from match 2499943, Liverpool–Man City, 14 Jan 2018 ----
    private static final String WYSCOUT_JSON =
            "{\"teams\":{\"1612\":{\"team\":{\"wyId\":1612,\"name\":\"Liverpool\","
            + "\"officialName\":\"Liverpool FC\"}},"
            + "\"1625\":{\"team\":{\"wyId\":1625,\"name\":\"Manchester City\","
            + "\"officialName\":\"Manchester City FC\"}}},"
            + "\"players\":{\"1612\":["
            + "{\"player\":{\"wyId\":222220,\"firstName\":\"Andrew\",\"lastName\":\"Robertson\"}},"
            + "{\"player\":{\"wyId\":257899,\"firstName\":\"Joe\",\"lastName\":\"Gomez\"}},"
            + "{\"player\":{\"wyId\":7868,\"firstName\":\"Alex\",\"lastName\":\"Oxlade-Chamberlain\"}},"
            + "{\"player\":{\"wyId\":15808,\"firstName\":\"Roberto\","
            + "\"lastName\":\"Firmino Barbosa de Oliveira\"}}],"
            + "\"1625\":[{\"player\":{\"wyId\":71654,\"firstName\":\"Ederson\","
            + "\"lastName\":\"Santana de Moraes\"}}]},\"events\":["
            // Robertson (Liverpool LB) — raw y 5 (LOW: the Wyscout frame does NOT flip).
            + "{\"eventId\":8,\"subEventName\":\"Simple pass\",\"tags\":[{\"id\":1801}],"
            + "\"playerId\":222220,\"positions\":[{\"y\":5,\"x\":30},{\"y\":11,\"x\":41}],"
            + "\"matchId\":2499943,\"eventName\":\"Pass\",\"teamId\":1612,\"matchPeriod\":\"1H\","
            + "\"eventSec\":64.25770499999999,\"subEventId\":85,\"id\":220933027},"
            // Joe Gomez (Liverpool RB) — raw y 90 (HIGH).
            + "{\"eventId\":8,\"subEventName\":\"Simple pass\",\"tags\":[{\"id\":1802}],"
            + "\"playerId\":257899,\"positions\":[{\"y\":90,\"x\":59},{\"y\":94,\"x\":68}],"
            + "\"matchId\":2499943,\"eventName\":\"Pass\",\"teamId\":1612,\"matchPeriod\":\"1H\","
            + "\"eventSec\":78.365139,\"subEventId\":85,\"id\":220933034},"
            // Oxlade-Chamberlain's goal — tags 101 (GOAL), 402 (right foot), 1205 (GOAL_LOW_LEFT).
            + "{\"eventId\":10,\"subEventName\":\"Shot\",\"tags\":[{\"id\":101},{\"id\":402},"
            + "{\"id\":201},{\"id\":1205},{\"id\":1801}],\"playerId\":7868,"
            + "\"positions\":[{\"y\":68,\"x\":81},{\"y\":0,\"x\":0}],\"matchId\":2499943,"
            + "\"eventName\":\"Shot\",\"teamId\":1612,\"matchPeriod\":\"1H\","
            + "\"eventSec\":528.586171,\"subEventId\":100,\"id\":220933208},"
            // Firmino's foul with a yellow card (tag 1702) — two events.
            + "{\"eventId\":2,\"subEventName\":\"Out of game foul\",\"tags\":[{\"id\":1702}],"
            + "\"playerId\":15808,\"positions\":[{\"y\":44,\"x\":89},{\"y\":0,\"x\":0}],"
            + "\"matchId\":2499943,\"eventName\":\"Foul\",\"teamId\":1612,\"matchPeriod\":\"2H\","
            + "\"eventSec\":846.0418370000002,\"subEventId\":23,\"id\":220934350},"
            // Ederson's save — the keeper's own location is positions[1] (19, 32).
            + "{\"eventId\":9,\"subEventName\":\"Save attempt\",\"tags\":[{\"id\":101},"
            + "{\"id\":1205},{\"id\":1802}],\"playerId\":71654,"
            + "\"positions\":[{\"y\":100,\"x\":100},{\"y\":32,\"x\":19}],\"matchId\":2499943,"
            + "\"eventName\":\"Save attempt\",\"teamId\":1625,\"matchPeriod\":\"1H\","
            + "\"eventSec\":529.693599,\"subEventId\":91,\"id\":220933268},"
            // Head pass carrying the interception tag (1401) — Interception + Pass.
            + "{\"eventId\":8,\"subEventName\":\"Head pass\",\"tags\":[{\"id\":1401},{\"id\":1802}],"
            + "\"playerId\":70086,\"positions\":[{\"y\":22,\"x\":39},{\"y\":54,\"x\":33}],"
            + "\"matchId\":2499943,\"eventName\":\"Pass\",\"teamId\":1625,\"matchPeriod\":\"1H\","
            + "\"eventSec\":412.080011,\"subEventId\":82,\"id\":220933238}]}";

    private static final String OPENPLAY_INDEX_JSON =
            "{\"source\":\"openplay\",\"dataset_release\":\"openplay data-v0.1.0\","
            + "\"fetched_at\":\"2026-12-05T10:30:00Z\",\"fixtures\":["
            + "{\"source\":\"openplay\",\"source_fixture_id\":\"956886\","
            + "\"home_team\":\"Barcelona\",\"away_team\":\"Sevilla\","
            + "\"competition\":\"UEFA Super Cup\",\"season\":\"2014/15\",\"stage\":\"\","
            + "\"date\":\"2015-08-11\",\"home_score\":5,\"away_score\":4,\"finished\":true,"
            + "\"venue\":\"Boris Paichadze Stadium\",\"note\":\"\"}]}";

    // Two entries copied verbatim from assets/wyscout-shortlist.json.
    private static final String SHORTLIST_JSON =
            "{\"source\":\"wyscout\",\"entries\":["
            + "{\"source_fixture_id\":\"2499943\",\"home_team\":\"Liverpool\","
            + "\"away_team\":\"Manchester City\",\"competition\":\"England\","
            + "\"season\":\"2017/18\",\"stage\":\"Premier League\",\"date\":\"2018-01-14\","
            + "\"home_score\":4,\"away_score\":3,\"finished\":true,"
            + "\"source_file\":\"matches_England.json\","
            + "\"note\":\"Liverpool 4–3 Man City — the game that ended City's unbeaten run.\"},"
            + "{\"source_fixture_id\":\"2058017\",\"home_team\":\"France\",\"away_team\":\"Croatia\","
            + "\"competition\":\"World Cup\",\"season\":\"2018\",\"stage\":\"Final\","
            + "\"date\":\"2018-07-15\",\"home_score\":4,\"away_score\":2,\"finished\":true,"
            + "\"source_file\":\"matches_World_Cup.json\","
            + "\"note\":\"World Cup final 2018 — France 4–2 Croatia in Moscow.\"}]}";

    private static FixtureSearch.Fixture fixture(String source, String id, String home,
                                                 String away, String comp, String season,
                                                 String date) {
        FixtureSearch.Fixture f = new FixtureSearch.Fixture();
        f.source = source;
        f.sourceFixtureId = id;
        f.homeTeam = home;
        f.awayTeam = away;
        f.competition = comp;
        f.season = season;
        f.date = date;
        return f;
    }

    private static StatsBombRefresh.Fetcher fixedFetcher(final String body) {
        return new StatsBombRefresh.Fetcher() {
            @Override
            public String fetch(String url) {
                return body;
            }
        };
    }

    private static StatsBombStore.Event byId(StatsBombStore.Match m, String id) {
        for (StatsBombStore.Event e : m.events) {
            if (id.equals(e.id)) return e;
        }
        return null;
    }

    // ---- BulkMatchParser: frame mapping ----

    @Test
    public void openplayFrameFlipsY() {
        double[] p = BulkMatchParser.mapPoint(BulkMatchParser.COORDS_OPENPLAY, 48.2, 98.0);
        assertEquals(57.84, p[0], DELTA);
        assertEquals(1.6, p[1], DELTA);
        double[] q = BulkMatchParser.mapPoint(BulkMatchParser.COORDS_OPENPLAY, 44.6, 16.8);
        assertEquals(53.52, q[0], DELTA);
        assertEquals(66.56, q[1], DELTA);
    }

    @Test
    public void impectFrameFlipsY() {
        double[] p = BulkMatchParser.mapPoint(BulkMatchParser.COORDS_IMPECT, 7.6, 28.3);
        assertEquals(68.69, p[0], DELTA);
        assertEquals(6.71, p[1], DELTA);
        double[] q = BulkMatchParser.mapPoint(BulkMatchParser.COORDS_IMPECT, -52.5, -34.0);
        assertEquals(0.0, q[0], DELTA);
        assertEquals(80.0, q[1], DELTA);
    }

    @Test
    public void unknownFrameIsRefused() {
        double[] p = BulkMatchParser.mapPoint("statsbomb-120-80", 50.0, 50.0);
        assertTrue(Double.isNaN(p[0]));
        assertTrue(Double.isNaN(p[1]));
        assertNull(BulkMatchParser.parseNormalized(
                "{\"format\":\"bulk-normalized.v1\",\"source\":\"openplay\","
                + "\"coords\":\"statsbomb-120-80\",\"match\":{\"id\":1},\"events\":[]}"));
    }

    // ---- openplay ----

    @Test
    public void openplayParsesRealMatch() {
        StatsBombStore.Match m = OpenplayAdapter.parseNormalized(OPENPLAY_JSON);
        assertNotNull(m);
        assertEquals(1000000956886L, m.id);
        assertEquals("2015-08-11", m.date);
        assertEquals("Barcelona", m.homeTeam);
        assertEquals("Sevilla", m.awayTeam);
        assertEquals(Integer.valueOf(5), m.homeScore);
        assertEquals(Integer.valueOf(4), m.awayScore);
        assertEquals(4, m.events.size());
        assertEquals(1796466600000L, m.refreshedAtMs);

        // Mathieu (LB): source y 98.0 (HIGH) -> canonical LOW y 1.6 — the flip.
        StatsBombStore.Event mathieu = byId(m, "1778913821");
        assertNotNull(mathieu);
        assertEquals("Pass", mathieu.type);
        assertEquals(57.84, mathieu.x, DELTA);
        assertEquals(1.6, mathieu.y, DELTA);
        assertEquals(49.2, mathieu.endX, DELTA);
        assertEquals(13.44, mathieu.endY, DELTA);
        // Alves (RB): source y 16.8 (LOW) -> canonical HIGH y 66.56.
        StatsBombStore.Event alves = byId(m, "2011983163");
        assertNotNull(alves);
        assertEquals(53.52, alves.x, DELTA);
        assertEquals(66.56, alves.y, DELTA);
        // Banega's goal: end at the goal line, xG kept.
        StatsBombStore.Event goal = byId(m, "394064257");
        assertNotNull(goal);
        assertEquals("Shot", goal.type);
        assertEquals("Goal", goal.outcome);
        assertEquals(96.84, goal.x, DELTA);
        assertEquals(30.16, goal.y, DELTA);
        assertEquals(120.0, goal.endX, DELTA);
        assertEquals(36.32, goal.endY, DELTA);
        assertEquals(0.04887, goal.xg, 0.0001);
        assertEquals("Right Foot", goal.bodyPart);
        // Piqué's missed header.
        StatsBombStore.Event missed = byId(m, "1131320317");
        assertEquals("Off T", missed.outcome);
        assertEquals(56.0, missed.endY, DELTA);
        assertEquals(0.06952, missed.xg, 0.0001);
        assertEquals("Head", missed.bodyPart);
    }

    @Test
    public void openplayRefusesOtherSources() {
        assertNull(OpenplayAdapter.parseNormalized(IMPECT_JSON));
        assertNull(OpenplayAdapter.parseNormalized("not json"));
        assertNull(OpenplayAdapter.parseNormalized(null));
    }

    @Test
    public void openplayCompCodesOnlyVerified() {
        assertEquals("eng", OpenplayAdapter.compCode("Premier League"));
        assertEquals("esp", OpenplayAdapter.compCode("La Liga"));
        assertEquals("ucl", OpenplayAdapter.compCode("UEFA Champions League"));
        assertEquals("usc", OpenplayAdapter.compCode("UEFA Super Cup"));
        // Serie A / Bundesliga / Ligue 1 / Europa League codes are NOT verified
        // (they live in the unreachable release's competitions.parquet) — never guessed.
        assertNull(OpenplayAdapter.compCode("Serie A"));
        assertNull(OpenplayAdapter.compCode("Bundesliga"));
        assertNull(OpenplayAdapter.compCode(null));
    }

    @Test
    public void openplayImportMatchViaFetcher() throws Exception {
        FixtureSearch.Fixture f = fixture("openplay", "956886", "Barcelona", "Sevilla",
                "UEFA Super Cup", "2014/15", "2015-08-11");
        OpenplayAdapter a = new OpenplayAdapter("https://example.invalid/openplay");
        StatsBombStore.Match m = a.importMatch(f, fixedFetcher(OPENPLAY_JSON));
        assertNotNull(m);
        assertEquals(1000000956886L, m.id);
        assertEquals("", a.lastReason());
    }

    @Test
    public void openplayImportRefusesWrongSourceAndNoBaseUrl() throws Exception {
        FixtureSearch.Fixture api = fixture("api-football", "123", "Barcelona", "Sevilla",
                "UEFA Super Cup", "2014/15", "2015-08-11");
        OpenplayAdapter a = new OpenplayAdapter("https://example.invalid/openplay");
        assertNull(a.importMatch(api, fixedFetcher(OPENPLAY_JSON)));
        assertTrue(a.lastReason().contains("openplay fixtures index"));

        FixtureSearch.Fixture f = fixture("openplay", "956886", "Barcelona", "Sevilla",
                "UEFA Super Cup", "2014/15", "2015-08-11");
        OpenplayAdapter unconfigured = new OpenplayAdapter();
        assertNull(unconfigured.importMatch(f, fixedFetcher(OPENPLAY_JSON)));
        assertTrue(unconfigured.lastReason().contains("base URL"));
    }

    @Test
    public void openplayCoverageAndLicence() {
        OpenplayAdapter a = new OpenplayAdapter();
        assertEquals("openplay", a.sourceId());
        assertTrue(a.coverage().hasPassPositions);
        assertTrue(a.coverage().hasShotXg);
        assertTrue(a.coverage().hasShotPositions);
        assertTrue(a.coverage().hasLineups);
        assertTrue(a.licenceNote().contains("CC BY 4.0"));
        assertTrue(a.licenceNote().contains("WhoScored"));
        assertTrue(a.attribution().contains("openplay (Noah Bair)"));
        assertTrue(a.datasetRelease().contains("2026/27 not included"));
    }

    // ---- IMPECT ----

    @Test
    public void impectParsesRealMatch() {
        BulkEventSources.DetailedImport d = ImpectAdapter.parseDetailed(IMPECT_JSON);
        assertNotNull(d);
        StatsBombStore.Match m = d.match;
        assertEquals(3000000122838L, m.id);
        assertEquals("2023-08-18", m.date);
        assertEquals("SV Werder Bremen", m.homeTeam);
        assertEquals("FC Bayern München", m.awayTeam);
        assertEquals(Integer.valueOf(0), m.homeScore);
        assertEquals(Integer.valueOf(4), m.awayScore);
        assertEquals(3, m.events.size());

        // Davies (LB): adj y +28.3 (HIGH) -> canonical LOW y 6.71 — the flip.
        StatsBombStore.Event davies = byId(m, "4858179121");
        assertNotNull(davies);
        assertEquals("Pass", davies.type);
        assertEquals("Incomplete", davies.outcome);
        assertEquals("Head", davies.bodyPart);
        assertEquals(68.69, davies.x, DELTA);
        assertEquals(6.71, davies.y, DELTA);
        assertEquals(73.26, davies.endX, DELTA);
        assertEquals(14.35, davies.endY, DELTA);
        // Sané's goal: end at the goal line, xG from KPI 82.
        StatsBombStore.Event sane = byId(m, "4858179239");
        assertNotNull(sane);
        assertEquals("Shot", sane.type);
        assertEquals("Goal", sane.outcome);
        assertEquals(104.91, sane.x, DELTA);
        assertEquals(46.47, sane.y, DELTA);
        assertEquals(120.0, sane.endX, DELTA);
        assertEquals(36.92, sane.endY, DELTA);
        assertEquals(0.40655, sane.xg, 0.0001);
        // Packing (KPI 0) and xt (pxT.team) ride along per event id.
        assertEquals(1, d.packing.size());
        assertEquals("4858179156", d.packing.get(0).eventId);
        assertEquals(2.0, d.packing.get(0).packing, DELTA);
        assertEquals(3, d.xtByEventId.size());
        assertEquals(0.002712, d.xtByEventId.get("4858179121"), 0.000001);
        assertEquals("Kingsley Coman", byId(m, "4858179156").recipient);
    }

    @Test
    public void impectImportDetailedViaFetcher() throws Exception {
        FixtureSearch.Fixture f = fixture("impect", "122838", "SV Werder Bremen",
                "FC Bayern München", "Bundesliga", "2023/24", "2023-08-18");
        ImpectAdapter a = new ImpectAdapter(743, "https://example.invalid/impect");
        BulkEventSources.DetailedImport d = a.importDetailed(f, fixedFetcher(IMPECT_JSON));
        assertNotNull(d);
        assertEquals(3000000122838L, d.match.id);
        assertEquals("", a.lastReason());
        assertTrue(a.coverage().hasShotXg);
        assertTrue(a.coverage().note.contains("packing"));
        assertTrue(a.licenceNote().contains("Non-commercial") || a.licenceNote().contains("non-commercial"));
    }

    // ---- Wyscout ----

    @Test
    public void wyscoutParsesRealMatch() {
        FixtureSearch.Fixture f = fixture("wyscout", "2499943", "Liverpool",
                "Manchester City", "England", "2017/18", "2018-01-14");
        f.homeScore = 4;
        f.awayScore = 3;
        StatsBombStore.Match m = WyscoutAdapter.parseRaw(WYSCOUT_JSON, f);
        assertNotNull(m);
        assertEquals(2000002499943L, m.id);
        assertEquals("Liverpool", m.homeTeam);
        assertEquals("Manchester City", m.awayTeam);
        assertEquals(Integer.valueOf(4), m.homeScore);
        assertEquals(Integer.valueOf(3), m.awayScore);
        // 6 raw events -> 8 canonical (the foul adds a Card, the pass adds an Interception).
        assertEquals(8, m.events.size());

        // Robertson (LB): raw y 5 (LOW) -> canonical LOW y 4.0 — NO flip.
        StatsBombStore.Event robbo = byId(m, "220933027");
        assertNotNull(robbo);
        assertEquals("Pass", robbo.type);
        assertEquals("Andrew Robertson", robbo.player);
        assertEquals(36.0, robbo.x, DELTA);
        assertEquals(4.0, robbo.y, DELTA);
        assertEquals(49.2, robbo.endX, DELTA);
        assertEquals(8.8, robbo.endY, DELTA);
        assertEquals(1, robbo.minute);
        assertEquals(4, robbo.second);
        assertEquals("", robbo.outcome);
        // Gomez (RB): raw y 90 (HIGH) -> canonical HIGH y 72.0.
        StatsBombStore.Event gomez = byId(m, "220933034");
        assertNotNull(gomez);
        assertEquals("Joe Gomez", gomez.player);
        assertEquals(70.8, gomez.x, DELTA);
        assertEquals(72.0, gomez.y, DELTA);
        assertEquals("Incomplete", gomez.outcome);
        // Oxlade-Chamberlain's goal: zone tag 1205 (GOAL_LOW_LEFT) -> end (120, 36).
        StatsBombStore.Event shot = byId(m, "220933208");
        assertNotNull(shot);
        assertEquals("Shot", shot.type);
        assertEquals("Goal", shot.outcome);
        assertEquals("Right Foot", shot.bodyPart);
        assertEquals(97.2, shot.x, DELTA);
        assertEquals(54.4, shot.y, DELTA);
        assertEquals(120.0, shot.endX, DELTA);
        assertEquals(36.0, shot.endY, DELTA);
        assertEquals(8, shot.minute);
        assertEquals(48, shot.second);
        // Firmino's foul + the extra Card event from tag 1702.
        StatsBombStore.Event foul = byId(m, "220934350");
        assertNotNull(foul);
        assertEquals("Foul Committed", foul.type);
        assertEquals(106.8, foul.x, DELTA);
        assertEquals(35.2, foul.y, DELTA);
        assertEquals(59, foul.minute);
        StatsBombStore.Event card = byId(m, "220934350-card");
        assertNotNull(card);
        assertEquals("Card", card.type);
        assertEquals("Yellow Card", card.outcome);
        // Ederson's save: the keeper's own location (19, 32) -> (22.8, 25.6).
        // kloppy inverts it into the shooter's frame; Trequo keeps the keeper's frame.
        StatsBombStore.Event save = byId(m, "220933268");
        assertNotNull(save);
        assertEquals("Goal Keeper", save.type);
        assertEquals(22.8, save.x, DELTA);
        assertEquals(25.6, save.y, DELTA);
        // Interception tag on a pass: Interception inserted BEFORE the pass, both kept.
        StatsBombStore.Event inter = byId(m, "220933238-interception");
        assertNotNull(inter);
        assertEquals("Interception", inter.type);
        StatsBombStore.Event pass = byId(m, "220933238");
        assertNotNull(pass);
        assertEquals("Pass", pass.type);
        assertTrue(m.events.indexOf(inter) < m.events.indexOf(pass));
    }

    @Test
    public void wyscoutScoresDerivedWhenFixtureHasNone() {
        FixtureSearch.Fixture f = fixture("wyscout", "2499943", "Liverpool",
                "Manchester City", "England", "2017/18", "2018-01-14");
        StatsBombStore.Match m = WyscoutAdapter.parseRaw(WYSCOUT_JSON, f);
        assertNotNull(m);
        assertEquals(Integer.valueOf(1), m.homeScore);
        assertEquals(Integer.valueOf(0), m.awayScore);
    }

    @Test
    public void wyscoutRefusesMismatchedTeams() {
        FixtureSearch.Fixture f = fixture("wyscout", "2499943", "Liverpool",
                "Arsenal", "England", "2017/18", "2018-01-14");
        assertNull(WyscoutAdapter.parseRaw(WYSCOUT_JSON, f));
    }

    @Test(expected = IllegalArgumentException.class)
    public void wyscoutRequiresMetaFixture() {
        WyscoutAdapter.parseRaw(WYSCOUT_JSON, null);
    }

    @Test
    public void wyscoutPassOutcomeNextEventRule() throws Exception {
        // Synthetic rule test (not a real row): a pass with no accuracy tag whose
        // next event is Offside -> "Pass Offside"; Interruption -> "Out".
        JSONObject offside = new JSONObject("{\"eventId\":6}");
        JSONObject interruption = new JSONObject("{\"eventId\":5}");
        assertEquals("Pass Offside",
                WyscoutAdapter.passOutcomeWithNext(Arrays.<Integer>asList(), offside));
        assertEquals("Out",
                WyscoutAdapter.passOutcomeWithNext(Arrays.<Integer>asList(), interruption));
        assertEquals("",
                WyscoutAdapter.passOutcomeWithNext(Arrays.<Integer>asList(1801), offside));
        assertEquals("Incomplete",
                WyscoutAdapter.passOutcomeWithNext(Arrays.<Integer>asList(1802), offside));
    }

    @Test
    public void wyscoutShotZones() {
        // kloppy's zone sets verbatim (wyscout_tags.py): 1205 GOAL_LOW_LEFT -> y 45
        // in the 0-100 frame -> 36.0 canonical; 1210 OUT_LOW_RIGHT -> 60 -> 48.0;
        // 1218 POST_CENTER_LEFT -> 55.38 -> 44.304.
        double[] goal = WyscoutAdapter.shotEndCoords(Arrays.asList(1205), new double[]{90, 40});
        assertEquals(120.0, goal[0], DELTA);
        assertEquals(36.0, goal[1], DELTA);
        double[] out = WyscoutAdapter.shotEndCoords(Arrays.asList(1210), new double[]{90, 40});
        assertEquals(48.0, out[1], DELTA);
        double[] post = WyscoutAdapter.shotEndCoords(Arrays.asList(1218), new double[]{90, 40});
        assertEquals(44.304, post[1], 0.001);
        double[] blocked = WyscoutAdapter.shotEndCoords(
                Arrays.asList(2101), new double[]{90, 40});
        assertEquals(90.0, blocked[0], DELTA);
        assertEquals(40.0, blocked[1], DELTA);
    }

    @Test
    public void wyscoutImportMatchViaFetcher() throws Exception {
        FixtureSearch.Fixture f = fixture("wyscout", "2499943", "Liverpool",
                "Manchester City", "England", "2017/18", "2018-01-14");
        WyscoutAdapter a = new WyscoutAdapter(SHORTLIST_JSON);
        StatsBombStore.Match m = a.importMatch(f, fixedFetcher(WYSCOUT_JSON));
        assertNotNull(m);
        assertEquals(2000002499943L, m.id);
        assertEquals("", a.lastReason());
        assertFalse(a.coverage().hasShotXg);
        assertTrue(a.coverage().note.contains("No xG"));
        assertTrue(a.licenceNote().contains("CC BY 4.0"));
        assertTrue(a.datasetRelease().contains("10.6084/m9.figshare.c.4415000.v5"));
    }

    @Test
    public void wyscoutImportRefusesOffShortlist() throws Exception {
        FixtureSearch.Fixture f = fixture("api-football", "999", "Liverpool",
                "Arsenal", "England", "2017/18", "2018-01-14");
        WyscoutAdapter a = new WyscoutAdapter(SHORTLIST_JSON);
        assertNull(a.importMatch(f, fixedFetcher(WYSCOUT_JSON)));
        assertTrue(a.lastReason().contains("shortlist"));
        // An API-Football fixture that IS on the shortlist resolves by identity.
        FixtureSearch.Fixture onList = fixture("api-football", "999", "Liverpool",
                "Manchester City", "England", "2017/18", "2018-01-14");
        StatsBombStore.Match m = a.importMatch(onList, fixedFetcher(WYSCOUT_JSON));
        assertNotNull(m);
        assertEquals(2000002499943L, m.id);
    }

    // ---- shared: fixtures index, shortlist, snapshot labels ----

    @Test
    public void fixturesIndexParses() {
        List<FixtureSearch.Fixture> list = BulkFixtureIndex.parse(OPENPLAY_INDEX_JSON);
        assertEquals(1, list.size());
        FixtureSearch.Fixture f = list.get(0);
        assertEquals("openplay", f.source);
        assertEquals("956886", f.sourceFixtureId);
        assertEquals("Barcelona", f.homeTeam);
        assertEquals("Sevilla", f.awayTeam);
        assertEquals("2015-08-11", f.date);
        assertEquals(Integer.valueOf(5), f.homeScore);
        assertTrue(f.finished);
        assertEquals(0, BulkFixtureIndex.parse("not json").size());
        assertEquals(0, BulkFixtureIndex.parse(null).size());
    }

    @Test
    public void shortlistParses() {
        List<WyscoutShortlist.Entry> entries = WyscoutShortlist.parse(SHORTLIST_JSON);
        assertEquals(2, entries.size());
        assertEquals("2499943", entries.get(0).fixture.sourceFixtureId);
        assertEquals("matches_England.json", entries.get(0).sourceFile);
        assertTrue(entries.get(0).note.contains("unbeaten run"));
        FixtureSearch.Fixture f = fixture("api-football", "x", "France", "Croatia",
                "World Cup", "2018", "2018-07-15");
        assertNotNull(WyscoutShortlist.find(entries, f));
        FixtureSearch.Fixture other = fixture("api-football", "x", "France", "Belgium",
                "World Cup", "2018", "2018-07-10");
        assertNull(WyscoutShortlist.find(entries, other));
    }

    @Test
    public void snapshotAgeLabel() {
        // 2026-12-05T00:00:00Z = 1796428800000.
        assertEquals("openplay data-v0.1.0 · fetched 2026-12-05",
                BulkSnapshot.ageLabel("openplay data-v0.1.0", 1796428800000L));
        assertEquals("snapshot · fetched date unknown",
                BulkSnapshot.ageLabel("", 0));
        assertEquals("openplay-956886.json",
                BulkSnapshot.fileName("openplay", "956886"));
        assertEquals("impect-122838.json",
                BulkSnapshot.fileName("impect", "122838"));
    }

    @Test
    public void nullFixtureOrFetcherThrows() throws Exception {
        OpenplayAdapter a = new OpenplayAdapter("https://example.invalid/openplay");
        try {
            a.importMatch(null, fixedFetcher(OPENPLAY_JSON));
            assertTrue("expected IllegalArgumentException", false);
        } catch (IllegalArgumentException expected) {
            // expected: a null fixture is a caller bug, not a missing match.
        }
        try {
            a.importMatch(fixture("openplay", "956886", "Barcelona", "Sevilla",
                    "UEFA Super Cup", "2014/15", "2015-08-11"), null);
            assertTrue("expected IllegalArgumentException", false);
        } catch (IllegalArgumentException expected) {
            // expected.
        }
    }

    @Test
    public void namespacedIdsCannotCollideAcrossSources() {
        // Integration decision (RECORD §15): prefix x 10^12 + native id. The three
        // staged matches share no native id range with StatsBomb (ids < 10^8), and
        // the prefixes keep the bulk sources apart from each other.
        assertEquals(1000000956886L, BulkEventSources.namespacedMatchId("openplay", 956886L));
        assertEquals(2000002499943L, BulkEventSources.namespacedMatchId("wyscout", 2499943L));
        assertEquals(3000000122838L, BulkEventSources.namespacedMatchId("impect", 122838L));
        assertEquals(1000000956886L, BulkMatchParser.parseNormalized(OPENPLAY_JSON).id);
        assertEquals(3000000122838L, ImpectAdapter.parseNormalized(IMPECT_JSON).id);
    }

    @Test
    public void namespacedIdRefusesUnknownSourceAndHugeNativeId() {
        try {
            BulkEventSources.namespacedMatchId("statsbomb", 8658L);
            fail("unknown source must throw");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("unknown bulk source"));
        }
        try {
            BulkEventSources.namespacedMatchId("openplay", 1000000000000L);
            fail("native id at the namespace base must throw");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("out of namespace range"));
        }
    }
}
