package com.pitchcraft.coach;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Fix-lane data tests (audit D-02..D-30). Pure logic, no network. */
@RunWith(RobolectricTestRunner.class)
public class DataFix162Test {

    @Test public void freshFeedsIncludeUclUelDfb() {
        List<String> ids = new ArrayList<>();
        for (OpenCatalogues.Feed f : OpenCatalogues.freshFeeds(2026)) ids.add(f.id);
        assertTrue(ids.contains("oldb-ucl-2026"));
        assertTrue(ids.contains("oldb-uel-2026"));
        assertTrue(ids.contains("oldb-dfb-2026"));
    }

    @Test public void archiveOnDemandByYear() {
        assertEquals(2015, OpenCatalogues.queryYear("Arsenal 2015"));
        assertEquals(-1, OpenCatalogues.queryYear("Arsenal"));
        List<OpenCatalogues.Feed> wc = OpenCatalogues.archiveFeedsForQuery("World Cup 2014");
        // LANE2-MATCHES: year routing also loads UCL/league seasons.
        assertTrue(wc.stream().anyMatch(f -> f.url.contains("2014/worldcup.json")));
        List<OpenCatalogues.Feed> league = OpenCatalogues.archiveFeedsForQuery("Arsenal 2015");
        assertTrue(league.size() >= 10); // two seasons x top5+egypt
        assertTrue(OpenCatalogues.archiveFeedsForQuery("Arsenal").isEmpty());
        assertFalse(OpenCatalogues.COVERAGE_LINE.contains("archive from 2010/11 (OpenFootball"));
    }

    @Test public void progressiveDefinition() {
        // completed, outside defensive 40%, >=10 closer to goal
        assertTrue(StatsBombStore.isProgressive(60.0, 40.0, 75.0, 40.0, true));
        // incomplete never counts
        assertFalse(StatsBombStore.isProgressive(60.0, 40.0, 75.0, 40.0, false));
        // own-third start excluded
        assertFalse(StatsBombStore.isProgressive(30.0, 40.0, 50.0, 40.0, true));
        // sideways dx without closing distance does not count
        assertFalse(StatsBombStore.isProgressive(60.0, 10.0, 70.0, 10.0, true));
        // into the box counts
        assertTrue(StatsBombStore.isProgressive(95.0, 40.0, 105.0, 40.0, true));
    }

    @Test public void benchmarkSamplePlausibleAndSubjectExcluded() {
        for (BenchmarkCohort.Metric m : BenchmarkCohort.Metric.values()) {
            for (BenchmarkDistribution.Entry e : BenchmarkCohort.sample(m).entries) {
                if (m == BenchmarkCohort.Metric.PASS_COMPLETION
                        || m == BenchmarkCohort.Metric.FIELD_TILT) {
                    assertTrue(e.value >= 0 && e.value <= 100);
                }
                assertTrue(Double.isFinite(e.value));
            }
        }
        BenchmarkCohort.Cohort c = BenchmarkCohort.sample(BenchmarkCohort.Metric.XG);
        String label = c.entries.get(0).label;
        BenchmarkDistribution.Result r = c.rankExcludingSubject(label, c.entries.get(0).value);
        assertEquals(c.entries.size() - 1, r.n);
    }

    @Test public void xtRefusesSingleMatchAndNoXg() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        for (int i = 0; i < 300; i++) {
            StatsBombStore.Event e = new StatsBombStore.Event();
            e.type = "Pass"; e.team = "A"; e.player = "P";
            e.x = 60.0; e.y = 40.0; e.endX = 70.0; e.endY = 40.0;
            events.add(e);
        }
        ExpectedThreat.Fit fit = ExpectedThreat.fit(events);
        assertFalse(fit.available);
        assertTrue(fit.unavailableReason.contains("300"));
        assertTrue(fit.unavailableReason.contains("5000"));
    }

    @Test public void vaepBandOrdinal() {
        assertEquals("strongly positive", VaepModel.Report.band(1.5));
        assertEquals("near zero", VaepModel.Report.band(0.1));
        assertEquals("strongly negative", VaepModel.Report.band(-2.0));
        String cal = VaepModel.calibrationReading(new ArrayList<>());
        assertTrue(cal.contains("not shown"));
        assertTrue(cal.contains("0 pooled actions"));
    }

    @Test public void importedIndexIncludesWyscoutAnd11footy() {
        List<ImportedMatches.Record> records = new ArrayList<>();
        for (String source : new String[]{"statsbomb", "wyscout", "11footy"}) {
            ImportedMatches.Record r = new ImportedMatches.Record();
            r.sourceId = source; r.sourceMatchId = "1"; r.storeMatchId = 7;
            r.homeTeam = "Home"; r.awayTeam = "Away"; r.date = "2018-01-01";
            records.add(r);
        }
        List<IndexedMatch> out = AnalyseIndex.fromImported(records);
        assertEquals(3, out.size());
        for (IndexedMatch m : out) {
            assertEquals(IndexedMatch.Level.EVENTS, m.level());
        }
    }

    @Test public void catalogueChoiceIsVideoOnlyAndQuestionRanksEventsFirst() {
        GuidedMatchAnalysis.Choice c = GuidedMatchAnalysis.fromCatalogue(
                "Arsenal v Chelsea", "Premier League", "2015-01-01");
        assertFalse(c.hasEventData);
        assertEquals("Arsenal", c.home);
        assertTrue(c.dataLabel().contains("VIDEO ONLY"));
        IndexedMatch scores = new IndexedMatch("2020-01-01", "PL", "", "",
                "A", "B", 1, 0);
        scores.addSource(new SourceAvailability("openfootball",
                SourceAvailability.Kind.SCORES, true, "x", "", ""));
        IndexedMatch events = new IndexedMatch("2019-01-01", "PL", "", "",
                "C", "D", 1, 0);
        events.addSource(new SourceAvailability("wyscout",
                SourceAvailability.Kind.EVENTS, true, "1", "", ""));
        List<IndexedMatch> ranked = AnalyseJourney.rankForQuestion(
                Arrays.asList(scores, events), "press");
        assertEquals("C", ranked.get(0).home);
        assertEquals(2, ranked.size()); // nothing hidden
    }

    @Test public void apiFootballCatalogueAndPlanMessage() {
        assertEquals(4, FixtureSearch.ApiFootball.CATALOGUE.length);
        assertTrue(FixtureSearch.ApiFootball.catalogueUrl("team", 1040, 2024)
                .contains("team=1040"));
        String msg = FixtureSearch.ApiFootball.planBlockMessage("plan error", 2026);
        assertTrue(msg.contains("2022-2024"));
        assertTrue(msg.contains("plan block"));
    }

    @Test public void resourceHubWiringLabelsHonest() {
        for (ResourceHub.Resource r : ResourceHub.all()) {
            assertTrue(r.label().contains(r.wiring.label));
            if (r.title.contains("IDSSE") || r.title.contains("SkillCorner Open")) {
                assertFalse(r.how.contains("Already wired"));
            }
            if (r.title.equals("Own xG model")) {
                assertTrue(r.how.contains("Not built"));
            }
        }
    }

    @Test public void per90RefusalAndAdjustedRates() {
        assertTrue(StatsBombAnalysis.per90Reading("P", "pressures", 5, 20)
                .contains("refused"));
        assertTrue(StatsBombAnalysis.per90Reading("P", "pressures", 10, 90)
                .contains("10.00 per 90"));
        String adj = StatsBombAnalysis.adjustedRatesReading(new ArrayList<>(), "A");
        assertTrue(adj.contains("Not opponent-strength adjusted"));
    }
}
