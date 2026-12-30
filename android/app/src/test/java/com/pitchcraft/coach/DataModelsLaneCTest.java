package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.pitchcraft.coach.tracking.PitchSourceLabel;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Lane C data-10 (22 Dec 2026): label-defect fixes + cohort/model
 * depth. Synthetic pools prove arithmetic, gates and labels only;
 * they never validate coefficients against real football.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DataModelsLaneCTest {

    // ---- helpers ---------------------------------------------------------

    private static StatsBombStore.Event event(String type, String team,
                                              String player, int minute,
                                              int second, double x, double y,
                                              Double endX, Double endY,
                                              String outcome, Double xg) {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.type = type;
        e.team = team;
        e.player = player;
        e.period = 1;
        e.minute = minute;
        e.second = second;
        e.x = x;
        e.y = y;
        e.endX = endX;
        e.endY = endY;
        e.outcome = outcome == null ? "" : outcome;
        e.xg = xg;
        return e;
    }

    private static StatsBombStore.Match match(long id, String home,
                                              String away) {
        StatsBombStore.Match m = new StatsBombStore.Match();
        m.id = id;
        m.homeTeam = home;
        m.awayTeam = away;
        return m;
    }

    // ---- 1a per-90 leader beyond top-5 volume ----------------------------

    @Test
    public void per90LeaderSearchesBeyondTopFiveVolume() {
        StatsBombStore.Match m = match(1, "A", "B");
        for (int p = 0; p < 5; p++) {
            String name = "Volume" + p;
            m.lineupMinutes.put(name, 90.0);
            for (int i = 0; i < 10; i++) {
                m.events.add(event("Pressure", "A", name, i, 0,
                        80, 40, null, null, "", null));
            }
        }
        // 6th by volume, but 6 pressures in 30 minutes = 18 per 90.
        m.lineupMinutes.put("Sprinter", 30.0);
        for (int i = 0; i < 6; i++) {
            m.events.add(event("Pressure", "A", "Sprinter", i, 0,
                    80, 40, null, null, "", null));
        }
        String reading = StatsBombAnalysis.per90LeaderReading(m, "A");
        assertTrue(reading, reading.contains("Sprinter"));
        assertTrue(reading, reading.contains("all 6 players"));
        assertTrue(reading, reading.contains("18.00 per 90"));
    }

    // ---- 1b tracking source classification --------------------------------

    @Test
    public void trackingSourceNeverDefaultsToMeasured() {
        assertEquals(PitchSourceLabel.Source.DEMO,
                PitchSourceLabel.classifyClipSource(
                        "Synthetic demo clip (not a real match)"));
        assertEquals(PitchSourceLabel.Source.DETECTED,
                PitchSourceLabel.classifyClipSource(
                        "Detected from video: RF-DETR Small INT8 on device"));
        assertEquals(PitchSourceLabel.Source.IMPORTED_TRACKING,
                PitchSourceLabel.classifyClipSource(
                        "User-imported tracking CSV picked file"));
        assertEquals(PitchSourceLabel.Source.IMPORTED_TRACKING,
                PitchSourceLabel.classifyClipSource("SkillCorner open data"));
        assertEquals(PitchSourceLabel.Source.MEASURED_TRACKING,
                PitchSourceLabel.classifyClipSource(
                        "IDSSE (DFL / TRACAB) J03WMX bundled snippet"));
        assertEquals(PitchSourceLabel.Source.UNKNOWN_CLIP,
                PitchSourceLabel.classifyClipSource("some producer"));
        assertEquals(PitchSourceLabel.Source.UNKNOWN_CLIP,
                PitchSourceLabel.classifyClipSource(""));

        PitchSourceLabel.Decision demo = PitchSourceLabel.decide(
                new PitchSourceLabel.Feed(PitchSourceLabel.Source.DEMO,
                        "demo", Double.NaN, false, ""));
        assertTrue(demo.showable());
        assertTrue(demo.label(), demo.label().contains("not a real match"));
        assertFalse(demo.label(), demo.label().contains("Measured"));

        PitchSourceLabel.Decision imported = PitchSourceLabel.decide(
                new PitchSourceLabel.Feed(
                        PitchSourceLabel.Source.IMPORTED_TRACKING,
                        "picked file", Double.NaN, false, ""));
        assertTrue(imported.label(),
                imported.label().contains("not verified measured"));
    }

    // ---- 1c real calendar dates --------------------------------------------

    @Test
    public void feb31IsNotADate() {
        assertFalse(AnalyseHomeScreen.isIsoDateOrEmpty("2026-02-31"));
        assertFalse(AnalyseHomeScreen.isIsoDateOrEmpty("2026-04-31"));
        assertFalse(AnalyseHomeScreen.isIsoDateOrEmpty("2023-02-29"));
        assertTrue(AnalyseHomeScreen.isIsoDateOrEmpty("2024-02-29"));
        assertTrue(AnalyseHomeScreen.isIsoDateOrEmpty("2026-01-31"));
        assertEquals("", OpenFootballFixtures.isoDate(
                "Feb", "31", null, "2023/24"));
        assertEquals("2024-02-29", OpenFootballFixtures.isoDate(
                "Feb", "29", null, "2023/24"));
    }

    // ---- 1d benchmark pool mean excludes subject match ----------------------

    @Test
    public void benchmarkPoolMeanIsLeaveOneMatchOut() {
        List<StatsBombStore.Match> pool = new ArrayList<>();
        pool.add(xgMatch(1, "A", 6.0, "B", 0.0));
        pool.add(xgMatch(2, "B", 0.0, "C", 2.0));
        pool.add(xgMatch(3, "B", 0.0, "D", 2.0));
        pool.add(xgMatch(4, "B", 0.0, "E", 2.0));
        BenchmarkCohort.Cohort cohort = BenchmarkCohort
                .fromImportedMatchesAdjusted(pool, BenchmarkCohort.Metric.XG);
        double valueA = Double.NaN;
        for (BenchmarkDistribution.Entry e : cohort.entries) {
            if (e.label.startsWith("A")) valueA = e.value;
        }
        // LOO pool mean = (12 - 6) / 6 = 1.0; B prior = (6 + 3*1)/6 = 1.5;
        // adjusted A = 6 * 1.0 / 1.5 = 4.0 (old self-including mean: 5.14).
        assertEquals(4.0, valueA, 1e-9);
        assertTrue(cohort.labelEn, cohort.labelEn.contains("leave-one-match-out"));
        assertTrue(cohort.labelDe, cohort.labelDe.contains("Leave-one-match-out"));
    }

    private static StatsBombStore.Match xgMatch(long id, String home,
                                                double homeXg, String away,
                                                double awayXg) {
        StatsBombStore.Match m = match(id, home, away);
        addXgShots(m, home, homeXg);
        addXgShots(m, away, awayXg);
        return m;
    }

    /** Team xG total as realistic shots: provider xG is per-shot and
     *  must lie in [0, 1] (providerCounts excludes anything outside),
     *  so a 6.0 total is twelve 0.5 shots, never one 6.0 shot. */
    private static void addXgShots(StatsBombStore.Match m, String team,
                                   double totalXg) {
        double remaining = totalXg;
        int minute = 10;
        while (remaining > 1e-9) {
            double shotXg = Math.min(0.5, remaining);
            m.events.add(event("Shot", team, team + " scorer", minute++, 0,
                    110, 40, null, null, "Saved", shotXg));
            remaining -= shotXg;
        }
    }

    // ---- 1e stratified holdout is pool-order independent --------------------

    @Test
    public void holdoutSplitIgnoresPoolOrder() {
        double[] stratum = {50, 10, 40, 20, 60, 30, 5, 45, 15};
        long[] hash = {11, 22, 33, 44, 55, 66, 77, 88, 99};
        boolean[] flags = HoldoutSplit.stratified(stratum, hash);
        int held = 0;
        for (boolean f : flags) if (f) held++;
        assertEquals(3, held);
        // Permute the pool; the same identities must be held out.
        int[] perm = {8, 3, 0, 5, 1, 7, 2, 6, 4};
        double[] stratum2 = new double[9];
        long[] hash2 = new long[9];
        for (int i = 0; i < 9; i++) {
            stratum2[i] = stratum[perm[i]];
            hash2[i] = hash[perm[i]];
        }
        boolean[] flags2 = HoldoutSplit.stratified(stratum2, hash2);
        for (int i = 0; i < 9; i++) {
            assertEquals("identity " + perm[i], flags[perm[i]], flags2[i]);
        }
    }

    @Test
    public void vaepSplitIgnoresPoolOrder() {
        List<List<VaepModel.Action>> pool = new ArrayList<>();
        for (int m = 0; m < 9; m++) {
            List<VaepModel.Action> actions = new ArrayList<>();
            for (int i = 0; i < 40 + m; i++) {
                boolean goal = i % (7 + m) == 0;
                actions.add(new VaepModel.Action(i, "", 1, i, 0,
                        "T" + m, "P", "Pass", VaepModel.Type.PASS,
                        goal ? VaepModel.Result.GOAL
                                : VaepModel.Result.SUCCESS,
                        60, 40, 60 + m, 40, false, false));
            }
            pool.add(actions);
        }
        boolean[] flags = VaepFitting.stratifiedHoldout(pool);
        List<List<VaepModel.Action>> reversed = new ArrayList<>();
        for (int i = pool.size() - 1; i >= 0; i--) reversed.add(pool.get(i));
        boolean[] flags2 = VaepFitting.stratifiedHoldout(reversed);
        for (int i = 0; i < pool.size(); i++) {
            assertEquals(flags[i], flags2[pool.size() - 1 - i]);
        }
    }

    // ---- 2 cohort depth ------------------------------------------------------

    @Test
    public void roleMapping() {
        assertEquals(PlayerCohorts.Role.GOALKEEPER,
                PlayerCohorts.roleOf("Goalkeeper"));
        assertEquals(PlayerCohorts.Role.DEFENCE,
                PlayerCohorts.roleOf("Right Wing Back"));
        assertEquals(PlayerCohorts.Role.DEFENSIVE_MIDFIELD,
                PlayerCohorts.roleOf("Center Defensive Midfield"));
        assertEquals(PlayerCohorts.Role.MIDFIELD,
                PlayerCohorts.roleOf("Left Center Midfield"));
        assertEquals(PlayerCohorts.Role.ATTACKING_MIDFIELD_WING,
                PlayerCohorts.roleOf("Left Wing"));
        assertEquals(PlayerCohorts.Role.FORWARD,
                PlayerCohorts.roleOf("Center Forward"));
        assertEquals(PlayerCohorts.Role.UNKNOWN,
                PlayerCohorts.roleOf(""));
    }

    /** 10 midfielders, every metric monotonic in the index. */
    private static List<StatsBombStore.Match> midfielderPool() {
        List<StatsBombStore.Match> pool = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            StatsBombStore.Match m = match(i + 1, "T" + i, "Opp" + i);
            String player = "P" + i;
            m.lineupMinutes.put(player, 90.0);
            for (int p = 0; p < 40; p++) {
                StatsBombStore.Event e = event("Pass", "T" + i, player,
                        p, 0, 50, 40, 62.0, 40.0,
                        p < 20 + 2 * i ? "" : "Incomplete", null);
                e.position = "Center Midfield";
                m.events.add(e);
            }
            // Teammate volume so possession denominators clear the floor.
            for (int p = 0; p < 200; p++) {
                m.events.add(event("Pass", "T" + i, "Mate" + i, p % 90, 0,
                        40, 40, 45.0, 40.0, "", null));
            }
            for (int p = 0; p < 150; p++) {
                m.events.add(event("Pass", "Opp" + i, "Q" + i, p % 90, 0,
                        40, 40, 45.0, 40.0, "", null));
            }
            for (int p = 0; p < 2 * i; p++) {
                StatsBombStore.Event e = event("Pressure", "T" + i, player,
                        p, 0, 80, 40, null, null, "", null);
                e.position = "Center Midfield";
                m.events.add(e);
            }
            for (int s = 0; s < i; s++) {
                StatsBombStore.Event e = event("Shot", "T" + i, player,
                        50 + s, 0, 105, 40, null, null, "Saved", 0.1);
                e.position = "Center Midfield";
                m.events.add(e);
            }
            for (int d = 0; d < i; d++) {
                StatsBombStore.Event e = event("Interception", "T" + i,
                        player, 60 + d, 0, 60, 40, null, null, "", null);
                e.position = "Center Midfield";
                m.events.add(e);
            }
            pool.add(m);
        }
        return pool;
    }

    @Test
    public void rolePercentileSimilarityAndPossession() {
        PlayerCohorts.Pool pool = PlayerCohorts.pool(midfielderPool());
        PlayerCohorts.PlayerLine p9 = pool.find("P9", "T9");
        BenchmarkDistribution.Result pct = PlayerCohorts.rolePercentile(
                pool, p9, PlayerCohorts.PlayerMetric.XG_PER90);
        assertTrue(pct.reasonEn, pct.valid);
        assertTrue("percentile " + pct.percentile, pct.percentile >= 99.0);

        PlayerCohorts.Similarity sim = PlayerCohorts.similarPlayers(
                pool, "P5", "T5", 3);
        assertTrue(sim.refusalEn, sim.valid);
        assertEquals(3, sim.nearest.size());
        String nearest = sim.nearest.get(0).label;
        assertTrue(nearest, nearest.startsWith("P4") || nearest.startsWith("P6"));
        assertTrue(sim.reading(false).contains("not a scouting grade"));
        assertTrue(sim.reading(true).contains("keine"));

        String possession = PlayerCohorts.possessionAdjustedReading(p9, false);
        assertTrue(possession, possession.contains("per 100 team passes"));
        assertTrue(possession, possession.contains("descriptive"));

        PlayerCohorts.Ranking ranking = PlayerCohorts.per90Ranking(pool,
                PlayerCohorts.PlayerMetric.XG_PER90, 30.0, 3);
        assertEquals("P9", ranking.rows.get(0).line.player);
        assertTrue(ranking.reading(false).contains("not only the top 5"));
    }

    @Test
    public void similarityRefusesThinPoolWithCounts() {
        List<StatsBombStore.Match> thin = midfielderPool().subList(0, 3);
        PlayerCohorts.Similarity sim = PlayerCohorts.similarPlayers(
                PlayerCohorts.pool(thin), "P1", "T1", 3);
        assertFalse(sim.valid);
        assertTrue(sim.refusalEn, sim.refusalEn.contains("only 3"));
        PlayerCohorts.Similarity teams = PlayerCohorts.similarTeams(
                thin, "T1", 3);
        assertFalse(teams.valid);
        assertTrue(teams.refusalEn, teams.refusalEn.contains("refused"));
    }


    @Test
    public void similarTeamsSuccess() {
        List<StatsBombStore.Match> pool = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            for (int m = 0; m < 3; m++) {
                StatsBombStore.Match match = match(i * 3 + m + 1,
                        "T" + i, "Dummy");
                for (int p = 0; p < 10 + i; p++) {
                    match.events.add(event("Pass", "T" + i, "P", p, 0,
                            85, 40, 90.0, 40.0, p < i ? "Incomplete" : "",
                            null));
                }
                for (int p = 0; p < i; p++) {
                    match.events.add(event("Pass", "T" + i, "P", 30 + p, 0,
                            50, 40, 62.0, 40.0, "", null));
                    match.events.add(event("Shot", "T" + i, "P", 50 + p, 0,
                            105, 40, null, null, "Saved", 0.1));
                    match.events.add(event("Pressure", "T" + i, "P",
                            60 + p, 0, 80, 40, null, null, "", null));
                }
                for (int d = 0; d < 5; d++) {
                    match.events.add(event("Duel", "T" + i, "P", d, 0,
                            60, 40, null, null, "", null));
                    match.events.add(event("Duel", "Dummy", "Q", d, 0,
                            60, 40, null, null, "", null));
                }
                for (int p = 0; p < 10; p++) {
                    match.events.add(event("Pass", "Dummy", "Q", p, 0,
                            85, 40, 90.0, 40.0, "", null));
                }
                pool.add(match);
            }
        }
        PlayerCohorts.Similarity sim = PlayerCohorts.similarTeams(
                pool, "T5", 3);
        assertTrue(sim.refusalEn, sim.valid);
        assertEquals(3, sim.nearest.size());
    }

    // ---- 3a xPass -------------------------------------------------------------

    @Test
    public void xpassAssumedOrderingAndThinRefusal() {
        StatsBombStore.Event shortPass = event("Pass", "A", "P", 1, 0,
                30, 40, 35.0, 40.0, "", null);
        shortPass.underPressure = false;
        StatsBombStore.Event longPass = event("Pass", "A", "P", 2, 0,
                30, 40, 95.0, 10.0, "", null);
        longPass.underPressure = true;
        double pShort = PassCompletionModel.probability(
                PassCompletionModel.ASSUMED,
                PassCompletionModel.features(shortPass));
        double pLong = PassCompletionModel.probability(
                PassCompletionModel.ASSUMED,
                PassCompletionModel.features(longPass));
        assertTrue(pShort > 0.85);
        assertTrue(pLong < pShort - 0.3);

        PassCompletionModel.Result thin = PassCompletionModel.fit(
                Arrays.asList(match(1, "A", "B")));
        assertFalse(thin.fitted);
        assertTrue(thin.label(false).contains("ASSUMED"));
        assertTrue(Arrays.equals(thin.coefficients,
                PassCompletionModel.ASSUMED));
        assertTrue(thin.reading(false).contains("ASSUMED"));
        assertTrue(thin.reading(true).contains("ANGENOMMEN"));
    }

    @Test
    public void xpassFitsWhenPoolEarnsIt() {
        List<StatsBombStore.Match> pool = new ArrayList<>();
        for (int m = 0; m < 6; m++) {
            StatsBombStore.Match match = match(m + 1, "A" + m, "B" + m);
            for (int i = 0; i < 400; i++) {
                boolean isLong = i % 2 == 0;
                boolean complete = ((i * 37 + m * 11) % 100)
                        < (isLong ? 40 : 95);
                StatsBombStore.Event e = event("Pass", "A" + m, "P",
                        i % 90, i % 60, 30, 40,
                        isLong ? 90.0 : 35.0, 40.0,
                        complete ? "" : "Incomplete", null);
                e.underPressure = i % 3 == 0;
                match.events.add(e);
            }
            pool.add(match);
        }
        PassCompletionModel.Result result = PassCompletionModel.fit(pool);
        assertTrue(result.reading(false), result.fitted);
        assertTrue(result.label(false).contains("FITTED"));
        assertTrue("distance coef " + result.coefficients[1],
                result.coefficients[1] < 0);
        assertTrue(result.fittedLogLoss < result.baseRateLogLoss);
        assertTrue(result.fittedLogLoss < result.assumedLogLoss);

        PassCompletionModel.Line line = PassCompletionModel.line(
                result, pool.get(0).events, "A0", "P");
        assertFalse(line.refused);
        assertEquals(400, line.passes);
        PassCompletionModel.Line thinLine = PassCompletionModel.line(
                result, pool.get(0).events.subList(0, 10), "A0", "P");
        assertTrue(thinLine.refused);
    }

    // ---- 3b GK descriptive ------------------------------------------------------

    @Test
    public void goalkeeperDescriptiveWithRefusal() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            events.add(event("Shot", "Opp", "S", i, 0, 105, 40,
                    null, null, i < 4 ? "Goal" : "Saved", 0.3));
        }
        MatchModels.Goalkeeper gk = MatchModels.goalkeeper(events, "A");
        assertFalse(gk.refused);
        assertEquals(20, gk.onTarget);
        assertEquals(4, gk.goalsConceded);
        assertEquals(2.0, gk.preventedVsPreShot(), 1e-9);
        assertTrue(gk.reading(false).contains("NOT xGOT/PSxG"));
        assertTrue(gk.reading(true).contains("NICHT xGOT/PSxG"));

        MatchModels.Goalkeeper thin = MatchModels.goalkeeper(
                events.subList(0, 5), "A");
        assertTrue(thin.refused);
        assertTrue(thin.reading(false).contains("refused"));
    }

    // ---- 3c set-piece value -------------------------------------------------------

    private static void addCorners(StatsBombStore.Match m, String team,
                                   int count, double shotXg, int startMinute) {
        for (int i = 0; i < count; i++) {
            int minute = startMinute + i * 10;
            StatsBombStore.Event corner = event("Pass", team, "Taker",
                    minute, 0, 120, 0, 108.0, 40.0, "", null);
            corner.passType = "Corner";
            corner.playPattern = "From Corner";
            m.events.add(corner);
            StatsBombStore.Event shot = event("Shot", team, "Head",
                    minute, 10, 110, 40, null, null, "Saved", shotXg);
            shot.playPattern = "From Corner";
            m.events.add(shot);
        }
    }

    @Test
    public void setPieceValueVsPoolBaseline() {
        StatsBombStore.Match subject = match(1, "A", "B");
        addCorners(subject, "A", 6, 0.2, 5);
        List<StatsBombStore.Match> pool = new ArrayList<>();
        pool.add(subject);
        for (int i = 0; i < 4; i++) {
            StatsBombStore.Match m = match(10 + i, "C", "D");
            addCorners(m, "C", 5, 0.1, 3);
            addCorners(m, "D", 5, 0.1, 4);
            pool.add(m);
        }
        MatchModels.SetPieceValue value = MatchModels.setPieceValue(
                pool, subject, "A");
        assertFalse(value.reading(false), value.refused);
        assertEquals(6, value.deliveries);
        assertEquals(0.2, value.xgPerDelivery(), 1e-9);
        assertEquals(40, value.baselineDeliveries);
        assertEquals(0.1, value.baselineXgPerDelivery, 1e-9);
        assertTrue(value.reading(false).contains("this match excluded"));

        MatchModels.SetPieceValue thin = MatchModels.setPieceValue(
                Arrays.asList(subject), subject, "A");
        assertTrue(thin.refused);
    }

    // ---- 3d sequences ---------------------------------------------------------------

    @Test
    public void sequenceSegmentation() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        int index = 0;
        for (int s = 0; s < 25; s++) {
            int minute = s * 3;
            StatsBombStore.Event p1 = event("Pass", "A", "P", minute, 0,
                    30, 40, 60.0, 40.0, "", null);
            p1.index = index++;
            events.add(p1);
            StatsBombStore.Event p2 = event("Pass", "A", "P", minute, 20,
                    60, 40, 88.0, 40.0, "", null);
            p2.index = index++;
            events.add(p2);
            StatsBombStore.Event shot = event("Shot", "A", "P", minute, 40,
                    105, 40, null, null, "Saved", 0.2);
            shot.index = index++;
            events.add(shot);
            StatsBombStore.Event opp = event("Pass", "B", "Q", minute + 1, 0,
                    40, 40, 45.0, 40.0, "", null);
            opp.index = index++;
            events.add(opp);
        }
        MatchModels.Sequences seq = MatchModels.sequences(events, "A");
        assertFalse(seq.reading(false), seq.refused);
        assertEquals(25, seq.sequences);
        assertEquals(25, seq.reachedFinalThird);
        assertEquals(25, seq.endedShot);
        assertEquals(25, seq.buildUpSequences);
        assertTrue(seq.reading(false).contains("reconstructed"));
        assertTrue(MatchModels.sequences(events.subList(0, 8), "A").refused);
    }

    // ---- 3e Elo ------------------------------------------------------------------------

    @Test
    public void eloDescriptiveWithAssumedConstants() {
        List<StatsBombStore.Match> pool = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            StatsBombStore.Match m = match(i + 1, "Strong", "Weak");
            m.date = String.format("2026-01-%02d", i + 1);
            m.homeScore = 2;
            m.awayScore = 0;
            pool.add(m);
        }
        MatchModels.Elo elo = MatchModels.elo(pool);
        assertFalse(elo.refused);
        assertTrue(elo.find("Strong").rating > 1500.0);
        assertTrue(elo.find("Weak").rating < 1500.0);
        assertTrue(elo.expectedScore("Strong", "Weak") > 0.5);
        assertTrue(elo.reading(false).contains("ASSUMED K=20"));
        assertTrue(MatchModels.elo(pool.subList(0, 5)).refused);
    }

    // ---- 4 export bundle ------------------------------------------------------------------

    @Test
    public void exportBundleCarriesProvenanceCoefficientsCoverage() {
        List<StatsBombStore.Match> pool = midfielderPool();
        String json = AnalysisExportBundle.build(
                pool, pool.get(0), "T0", "test pool \"quoted\"");
        assertTrue(json.contains("\"schema\": \"trequo.analysis-export/1\""));
        assertTrue(json.contains("test pool \\\"quoted\\\""));
        assertTrue(json.contains("\"coefficients\""));
        assertTrue(json.contains("\"coverage\""));
        assertTrue(json.contains("FITTED"));
        assertTrue(json.contains("\"per90RankingXg\""));
        assertTrue(json.contains("\"de\""));
        // Deterministic: same input, same bytes.
        assertEquals(json, AnalysisExportBundle.build(
                pool, pool.get(0), "T0", "test pool \"quoted\""));
        assertEquals("\"a\\\"b\\n\"", AnalysisExportBundle.quote("a\"b\n"));
        assertEquals("null", AnalysisExportBundle.num(Double.NaN));
    }
}
