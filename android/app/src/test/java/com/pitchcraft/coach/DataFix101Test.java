package com.pitchcraft.coach;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Fix101 data lane: pick routes, wiring labels, VAEP banding, pooled xT,
 *  opponent prior, per-90, cache clear, percentile delegation. No network. */
@RunWith(RobolectricTestRunner.class)
public class DataFix101Test {

    private static KeyValueStore mapStore(Map<String, String> map) {
        return new KeyValueStore() {
            public String get(String k, String f) { return map.getOrDefault(k, f); }
            public void put(String k, String v) { map.put(k, v); }
            public void remove(String k) { map.remove(k); }
        };
    }

    @Test public void wyscoutPickIsImportableNotOnDevice() {
        List<IndexedMatch> rows = WyscoutMatchIndex.parse(
                "[{\"wyId\":2499943,\"label\":\"Arsenal - Chelsea, 2 - 1\","
                        + "\"dateutc\":\"2018-01-03 19:45:00\",\"gameweek\":22,"
                        + "\"status\":\"Played\",\"competitionId\":364}]",
                "matches_England.json");
        assertEquals(1, rows.size());
        AnalyseSelection sel = AnalyseSelection.of(rows.get(0));
        assertTrue(sel.hasEvents());
        assertEquals(0, sel.storeMatchId());
        assertEquals("2499943", sel.wyscoutRef());
        assertTrue(rows.get(0).plainStatus().contains("importable"));
        assertTrue(rows.get(0).plainStatus().contains("not on this device"));
    }

    @Test public void importedPickCarriesStoreIdThroughSaveLoad() {
        ImportedMatches.Record r = new ImportedMatches.Record();
        r.sourceId = "11footy"; r.sourceMatchId = "f1"; r.storeMatchId = 4242;
        r.homeTeam = "A"; r.awayTeam = "B"; r.date = "2024-01-01";
        r.competition = "League"; r.season = "2023/24";
        List<IndexedMatch> rows = AnalyseIndex.fromImported(Arrays.asList(r));
        assertEquals(1, rows.size());
        assertTrue(rows.get(0).plainStatus().contains("on this device"));
        Map<String, String> map = new HashMap<>();
        AnalyseSelection.of(rows.get(0)).save(mapStore(map));
        AnalyseSelection back = AnalyseSelection.load(mapStore(map));
        assertEquals(4242, back.storeMatchId());
        assertEquals("11footy", back.eventSource().sourceId);
    }

    @Test public void resourceHubWiringMatchesHowText() {
        for (ResourceHub.Resource res : ResourceHub.all()) {
            String how = res.how;
            if (how.startsWith("Wired") || how.startsWith("Built in")) {
                assertEquals(res.title, ResourceHub.Wiring.WIRED, res.wiring);
            }
            if (how.startsWith("Not wired") || how.startsWith("Not built")
                    || how.startsWith("Demo clip only")) {
                assertEquals(res.title, ResourceHub.Wiring.NOT_YET, res.wiring);
            }
            if (how.startsWith("Link only") || how.startsWith("Link/manual")) {
                assertEquals(res.title, ResourceHub.Wiring.LINK_ONLY, res.wiring);
            }
            assertTrue(res.label().contains("[" + res.wiring.label + "]"));
        }
    }

    @Test public void vaepBandedInBothLanguages() {
        assertEquals("positive", VaepModel.Report.band(0.5));
        assertEquals("positiv", VaepModel.Report.bandDe(0.5));
        assertEquals("stark negativ", VaepModel.Report.bandDe(-2.0));
    }

    @Test public void pooledXtRefusesWithCountsAndCalibrationRefuses() {
        StatsBombStore.Match m = new StatsBombStore.Match();
        m.homeTeam = "A"; m.awayTeam = "B";
        ExpectedThreat.Fit fit = ExpectedThreat.fitPooled(Arrays.asList(m));
        assertFalse(fit.available);
        assertTrue(fit.unavailableReason.contains("5000"));
        String cal = VaepModel.calibrationReading(Arrays.asList(m));
        assertTrue(cal.contains("not shown"));
        assertTrue(cal.contains("FITTED"));
    }

    @Test public void opponentAdjustedRefusesBelowThreeOpponentMatches() {
        StatsBombStore.Match m = new StatsBombStore.Match();
        m.homeTeam = "A"; m.awayTeam = "B";
        String s = StatsBombAnalysis.opponentAdjustedXgReading(
                Arrays.asList(m), m, "A");
        assertTrue(s.contains("not shown"));
        assertTrue(s.contains("need 3"));
    }

    @Test public void per90LeaderRefusesThinMinutes() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            StatsBombStore.Event e = new StatsBombStore.Event();
            e.type = "Pressure"; e.team = "A"; e.player = "P1";
            e.minute = 10 + i; e.second = 0; e.index = i;
            events.add(e);
        }
        String s = StatsBombAnalysis.per90LeaderReading(events, "A");
        assertTrue(s.contains("volume leader"));
        assertTrue(s.contains("per-90 refused"));
    }

    @Test public void clearCacheClearsApiFootballAndEuroArchive() {
        Map<String, String> map = new HashMap<>();
        map.put("apifootball.cache.team.1040.2023", "body");
        map.put("apifootball.cache.team.1040.2023.at", "1");
        KeyValueStore kv = mapStore(map);
        // Seed a euro archive feed through the loader's own key shape.
        String euroKey = OpenCatalogueLoader.cacheKey(OpenCatalogues.euroFeed(2016));
        map.put(euroKey, "body");
        int cleared = OpenCatalogueLoader.clearCache(kv, 2026);
        assertTrue(cleared >= 2);
        assertFalse(map.containsKey("apifootball.cache.team.1040.2023"));
        assertFalse(map.containsKey(euroKey));
    }

    @Test public void percentileDelegatesMidRank() {
        List<Double> cohort = Arrays.asList(1.0, 2.0, 3.0, 4.0, 5.0, 6.0, 7.0, 8.0);
        assertEquals(50.0, MultiMatchProfile.percentile(4.5, cohort, true), 0.001);
        assertEquals(50.0, MultiMatchProfile.percentile(4.5, cohort, false), 0.001);
        assertTrue(Double.isNaN(MultiMatchProfile.percentile(1.0,
                Arrays.asList(1.0, 2.0), true)));
    }

    @Test public void adjustedCohortRefusesRateMetrics() {
        BenchmarkCohort.Cohort c = BenchmarkCohort.fromImportedMatchesAdjusted(
                new ArrayList<>(), BenchmarkCohort.Metric.PPDA);
        assertFalse(c.errors.isEmpty());
        assertTrue(c.labelEn.contains("ASSUMED"));
    }
}
