package com.pitchcraft.coach;

import static org.junit.Assert.*;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

/**
 * Cohort builders for the benchmark screen (lane E, 22 Dec 2026):
 * imported team-match lines, manual parsing with named errors, the
 * labelled SAMPLE cohort, refusal below n=8, CSV provenance and the
 * chart text alternative. Known answers worked by hand.
 */
public class BenchmarkCohortTest {

    private static StatsBombStore.Event event(String type, String team,
                                              double x, Double xg) {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.type = type;
        e.team = team;
        e.x = x;
        e.y = 40.0;
        e.xg = xg;
        return e;
    }

    private static StatsBombStore.Match match(String home, String away,
                                              boolean truncated) {
        StatsBombStore.Match m = new StatsBombStore.Match();
        m.homeTeam = home;
        m.awayTeam = away;
        m.competition = "Test League";
        m.season = "2026";
        m.date = "2026-12-01";
        m.truncated = truncated;
        // Home: 2 shots (0.30 + 0.10 xG), 4 passes. Away: 1 shot, 2 passes.
        m.events.add(event("Shot", home, 110, 0.30));
        m.events.add(event("Shot", home, 100, 0.10));
        m.events.add(event("Shot", away, 105, 0.20));
        for (int i = 0; i < 4; i++) m.events.add(event("Pass", home, 60, null));
        for (int i = 0; i < 2; i++) m.events.add(event("Pass", away, 60, null));
        return m;
    }

    @Test public void importedMatchesGiveTwoTeamLinesPerMatch() {
        List<StatsBombStore.Match> matches = new ArrayList<>();
        for (int i = 0; i < 4; i++) matches.add(match("Home" + i, "Away" + i, false));
        BenchmarkCohort.Cohort cohort = BenchmarkCohort.fromImportedMatches(
                matches, BenchmarkCohort.Metric.XG);
        assertEquals(8, cohort.entries.size());
        assertEquals(0.40, cohort.entries.get(0).value, 1e-9);
        assertEquals(0.20, cohort.entries.get(1).value, 1e-9);
        assertTrue(cohort.labelEn.contains("not independent"));
        assertTrue(cohort.labelDe.contains("nicht unabhängig"));
        // 0.40 vs four 0.40s and four 0.20s: mid-rank (4 + 0.5*4)/8 = 75.
        BenchmarkDistribution.Result r = cohort.rank("Home0", 0.40);
        assertTrue(r.valid);
        assertEquals(75.0, r.percentile, 1e-9);
    }

    @Test public void truncatedMatchesAreExcludedAndCountedNotRead() {
        List<StatsBombStore.Match> matches = new ArrayList<>();
        for (int i = 0; i < 4; i++) matches.add(match("Home" + i, "Away" + i, false));
        matches.add(match("TrimmedHome", "TrimmedAway", true));
        BenchmarkCohort.Cohort cohort = BenchmarkCohort.fromImportedMatches(
                matches, BenchmarkCohort.Metric.SHOTS);
        assertEquals(10, cohort.entries.size());
        assertTrue(Double.isNaN(cohort.entries.get(8).value));
        assertTrue(cohort.entries.get(8).label.contains("trimmed, excluded"));
        BenchmarkDistribution.Result r = cohort.rank("Home0", 2.0);
        assertTrue(r.valid);
        assertEquals(8, r.n);
        assertEquals(2, r.excludedMissing);
    }

    @Test public void unreadablePpdaIsMissingNotZero() {
        List<StatsBombStore.Match> matches = new ArrayList<>();
        matches.add(match("Home", "Away", false)); // no defensive actions
        BenchmarkCohort.Cohort cohort = BenchmarkCohort.fromImportedMatches(
                matches, BenchmarkCohort.Metric.PPDA);
        assertTrue(Double.isNaN(cohort.entries.get(0).value));
        assertFalse(BenchmarkCohort.Metric.PPDA.higherBetter);
    }

    @Test public void manualParsingLabelsErrorsAndGermanDecimals() {
        BenchmarkCohort.Cohort cohort = BenchmarkCohort.parseManual(
                "Team A; 1,42\nTeam B, 0.88\n1.05\nnot a value\n# comment\n\n"
                        + "Team C; 2.10; 900",
                "U13 league", BenchmarkCohort.Metric.XG);
        assertEquals(4, cohort.entries.size());
        assertEquals("Team A", cohort.entries.get(0).label);
        assertEquals(1.42, cohort.entries.get(0).value, 1e-9);
        assertEquals(0.88, cohort.entries.get(1).value, 1e-9);
        assertEquals(1.05, cohort.entries.get(2).value, 1e-9);
        assertEquals(900.0, cohort.entries.get(3).exposure, 1e-9);
        assertEquals(1, cohort.errors.size());
        assertTrue(cohort.errors.get(0).contains("line 4"));
        assertTrue(cohort.labelEn.contains("manual"));
        assertTrue(cohort.labelEn.contains("U13 league"));
    }

    @Test public void manualCohortBelowEightRefuses() {
        BenchmarkCohort.Cohort cohort = BenchmarkCohort.parseManual(
                "A; 1\nB; 2\nC; 3", "", BenchmarkCohort.Metric.XG);
        BenchmarkDistribution.Result r = cohort.rank("A", 1.0);
        assertFalse(r.valid);
        assertTrue(r.headlineEn().contains("only 3 usable"));
        assertTrue(r.headlineDe().contains("nur 3 nutzbare"));
    }

    @Test public void sampleCohortIsLabelledSampleEverywhere() {
        BenchmarkCohort.Cohort cohort =
                BenchmarkCohort.sample(BenchmarkCohort.Metric.XG);
        assertEquals(12, cohort.entries.size());
        for (BenchmarkDistribution.Entry e : cohort.entries) {
            assertTrue(e.label.contains("SAMPLE"));
            assertTrue(e.label.contains("not a real team"));
        }
        BenchmarkDistribution.Result r = cohort.rank("My team", 1.47);
        assertTrue(r.valid);
        assertTrue(r.headlineEn().contains("SAMPLE"));
        String csv = BenchmarkCohort.csvDocument(cohort, r);
        assertTrue(csv.contains("SAMPLE"));
        assertTrue(csv.contains("cohort source: SAMPLE"));
    }

    @Test public void csvReusesEngineRowAndListsCohort() {
        BenchmarkCohort.Cohort cohort = BenchmarkCohort.parseManual(
                "A; 1\nB; 2\nC; 3\nD; 4\nE; 5\nF; 6\nG; 7\nH; 8\nI; 9\nJ; 10",
                "pool", BenchmarkCohort.Metric.XG);
        BenchmarkDistribution.Result r = cohort.rank("Subject", 8.0);
        assertTrue(r.valid);
        String csv = BenchmarkCohort.csvDocument(cohort, r);
        assertTrue(csv.startsWith("subject,metric,subject_value,percentile"));
        assertTrue(csv.contains(r.csvRow()));
        assertTrue(csv.contains("\"J\",10.00"));
        assertTrue(csv.contains("manual values typed by the coach: pool"));
    }

    @Test public void chartTextAlternativeCarriesTheDistribution() {
        BenchmarkCohort.Cohort cohort =
                BenchmarkCohort.sample(BenchmarkCohort.Metric.XG);
        BenchmarkDistribution.Result r = cohort.rank("My team", 1.47);
        String en = BenchmarkCohort.chartTextAlternative(r, false);
        assertTrue(en.contains("median"));
        assertTrue(en.contains("middle half"));
        assertTrue(en.contains("12 usable entries"));
        assertTrue(en.contains("marked value is My team"));
        String de = BenchmarkCohort.chartTextAlternative(r, true);
        assertTrue(de.contains("Median"));
        assertTrue(de.contains("markierte Wert ist My team"));
    }

    @Test public void metricAndSourceFallbacksAreSafe() {
        assertEquals(BenchmarkCohort.Metric.XG,
                BenchmarkCohort.Metric.fromName("nope"));
        assertEquals(BenchmarkCohort.Metric.PPDA,
                BenchmarkCohort.Metric.fromName("PPDA"));
        assertEquals(BenchmarkCohort.Source.IMPORTED,
                BenchmarkCohort.sourceFromName(null));
        assertNull(BenchmarkCohort.parseNumber("NaN"));
        assertNull(BenchmarkCohort.parseNumber("abc"));
        assertEquals(1.23, BenchmarkCohort.parseNumber("1,23"), 1e-9);
    }
}
