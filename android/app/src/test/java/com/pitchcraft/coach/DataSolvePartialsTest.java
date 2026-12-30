package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.pitchcraft.coach.tracking.IdsseParser;
import com.pitchcraft.coach.tracking.Pitch;
import com.pitchcraft.coach.tracking.PitchPoint;
import com.pitchcraft.coach.tracking.TeamSide;
import com.pitchcraft.coach.tracking.TrackedObject;
import com.pitchcraft.coach.tracking.TrackedPlayer;
import com.pitchcraft.coach.tracking.TrackingFrame;
import com.pitchcraft.coach.tracking.TrackingImport;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Solve-partials data lane (22 Dec 2026): D-07/D-10/D-16/D-17/D-21/
 * D-22/D-23 + minors N1-N3. Synthetic pools prove fitting arithmetic
 * and adoption gates only; they never validate coefficients against
 * real football. The bundled sample refusing is the honest result for
 * shipped data. JS mirror: tests/vaep-fitting.test.js.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DataSolvePartialsTest {

    // ---- helpers -----------------------------------------------------

    private static StatsBombStore.Event event(String type, String team,
                                              String player, int minute,
                                              double x, double y,
                                              Double endX, Double endY,
                                              String outcome, Double xg) {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.type = type;
        e.team = team;
        e.player = player;
        e.period = 1;
        e.minute = minute;
        e.second = 0;
        e.x = x;
        e.y = y;
        e.endX = endX;
        e.endY = endY;
        e.outcome = outcome == null ? "" : outcome;
        e.xg = xg;
        return e;
    }

    private static StatsBombStore.Match match(long id, String home, String away) {
        StatsBombStore.Match m = new StatsBombStore.Match();
        m.id = id;
        m.homeTeam = home;
        m.awayTeam = away;
        return m;
    }

    private static VaepModel.Action action(String team, VaepModel.Type type,
                                           VaepModel.Result result,
                                           double endX, double endY,
                                           boolean underPressure) {
        return new VaepModel.Action(0, "", 1, 0, 0, team, "P", "Pass",
                type, result, endX, endY, endX, endY, false, underPressure);
    }

    /** Deterministic synthetic pool, same generator as the JS test. */
    private static List<List<VaepModel.Action>> syntheticPool() {
        long[] seed = {42};
        java.util.function.DoubleSupplier rnd = () -> {
            seed[0] = (seed[0] * 1103515245L + 12345L) % 2147483648L;
            return seed[0] / 2147483648.0;
        };
        List<List<VaepModel.Action>> pool = new ArrayList<>();
        for (int m = 0; m < 12; m++) {
            List<VaepModel.Action> actions = new ArrayList<>();
            String team = "A";
            for (int i = 0; i < 1600; i++) {
                if (rnd.getAsDouble() < 0.35) {
                    team = "A".equals(team) ? "B" : "A";
                }
                double endX = 10 + rnd.getAsDouble() * 105;
                double endY = 5 + rnd.getAsDouble() * 70;
                boolean shot = endX > 100 && rnd.getAsDouble() < 0.25;
                VaepModel.Result result = VaepModel.Result.SUCCESS;
                VaepModel.Type type = shot ? VaepModel.Type.SHOT
                        : (rnd.getAsDouble() < 0.7
                                ? VaepModel.Type.PASS : VaepModel.Type.CARRY);
                if (shot) {
                    double pGoal = 1.0 / (1.0
                            + Math.exp(-(-3.4 + 0.03 * (endX - 60))));
                    result = rnd.getAsDouble() < pGoal
                            ? VaepModel.Result.GOAL
                            : VaepModel.Result.SHOT_NO_GOAL;
                } else if (rnd.getAsDouble() < 0.12) {
                    result = VaepModel.Result.FAIL;
                }
                actions.add(action(team, type, result, endX, endY,
                        rnd.getAsDouble() < 0.2));
                if (result == VaepModel.Result.GOAL) {
                    team = "A".equals(team) ? "B" : "A";
                }
            }
            pool.add(actions);
        }
        return pool;
    }

    // ---- D-17 VAEP fitting ------------------------------------------

    @Test
    public void vaepFittingRefusesThinPoolWithCounts() {
        VaepFitting.Result r = VaepFitting.fit(null);
        assertFalse(r.adopted);
        assertEquals(0, r.matches);
        assertLabel(r.reading, "FITTED (StatsBomb open data, 422 matches / 7 groups, grouped holdout-checked)");
        assertLabel(r.reading, "need 6 matches and 10000 actions");

        StatsBombStore.Match one = match(1, "Alpha", "Beta");
        for (int i = 0; i < 60; i++) {
            String team = (i / 10) % 2 == 0 ? "Alpha" : "Beta";
            one.events.add(event("Pass", team, team + " 1", i, 50, 40,
                    60.0, 40.0, "", null));
        }
        VaepFitting.Result thin = VaepFitting.fit(Arrays.asList(one));
        assertFalse(thin.adopted);
        assertEquals(1, thin.matches);
        assertLabel(thin.reading, "1 pooled matches");
    }

    @Test
    public void vaepFittingGermanRefusalAndDuplicatePoolCountsOnce() {
        VaepFitting.Result r = VaepFitting.fit(null);
        assertTrue(r.readingDe, r.readingDe.contains(
                "VAEP-Koeffizienten bleiben ANGEPASST (StatsBomb-Open-Data"));
        assertTrue(r.readingDe, r.readingDe.contains(
                "nötig: 6 Spiele und 10000 Aktionen"));
        assertTrue(r.reading(true).equals(r.readingDe));
        assertTrue(r.reading(false).equals(r.reading));

        StatsBombStore.Match one = match(1, "Alpha", "Beta");
        StatsBombStore.Match copy = match(2, "Alpha", "Beta");
        for (int i = 0; i < 60; i++) {
            String team = (i / 10) % 2 == 0 ? "Alpha" : "Beta";
            one.events.add(event("Pass", team, team + " 1", i, 50, 40,
                    60.0, 40.0, "", null));
            copy.events.add(event("Pass", team, team + " 1", i, 50, 40,
                    60.0, 40.0, "", null));
        }
        VaepFitting.Result dup = VaepFitting.fit(Arrays.asList(one, copy));
        // Identical content under a second id is not a second match
        // toward the 6-match fitting floor.
        assertEquals(1, dup.matches);
        assertEquals(1, dup.duplicatesDropped);
        assertTrue(dup.reading, dup.reading.contains(
                "1 duplicate matches dropped"));
        assertTrue(dup.readingDe, dup.readingDe.contains(
                "doppelte Spiele verworfen 1"));
    }

    @Test
    public void vaepLabelsInclusiveWindowOwnGoalFlips() {
        List<VaepModel.Action> actions = Arrays.asList(
                action("A", VaepModel.Type.PASS, VaepModel.Result.SUCCESS, 60, 40, false),
                action("A", VaepModel.Type.SHOT, VaepModel.Result.GOAL, 110, 40, false),
                action("B", VaepModel.Type.PASS, VaepModel.Result.SUCCESS, 60, 40, false),
                action("B", VaepModel.Type.SHOT, VaepModel.Result.OWN_GOAL, 110, 40, false));
        int[][] lab = VaepFitting.labels(actions);
        assertEquals(1, lab[0][0]);
        assertEquals(1, lab[0][1]);
        assertEquals(0, lab[0][2]);
        assertEquals(0, lab[0][3]);
        assertEquals(0, lab[1][0]);
        assertEquals(0, lab[1][1]);
        assertEquals(1, lab[1][2]);
        assertEquals(1, lab[1][3]);
    }

    @Test
    public void vaepSyntheticPoolAdoptsAndLabelsFollowCoefficients() {
        VaepFitting.Result r = VaepFitting.fitActions(syntheticPool());
        assertEquals(12, r.matches);
        assertEquals(19200, r.actions);
        assertEquals(8, r.trainMatches);
        assertEquals(4, r.holdoutMatches);
        assertTrue(r.reading, r.adopted);
        assertTrue(r.fittedLogLoss < r.shippedLogLoss);
        assertEquals(0.1739, r.fittedLogLoss, 0.001);
        assertEquals(0.2322, r.shippedLogLoss, 0.001);
        assertNotNull(r.scoreCoef);
        assertEquals(20, r.scoreCoef.length);
        // Goal coefficient stays at the fixed definitional offset, SE 0.
        assertEquals(VaepFitting.shippedVector(true)[16], r.scoreCoef[16], 0.0);
        assertEquals(0.0, r.scoreSe[16], 0.0);
        assertTrue(r.scoreSe[1] > 0 && r.scoreSe[1] < 1);
        assertLabel(r.reading, "FITTED on-device");
        assertLabel(r.reading, "not a professional calibration");

        List<StatsBombStore.Event> events = new ArrayList<>();
        for (int i = 0; i < 60; i++) {
            String team = (i / 10) % 2 == 0 ? "Alpha" : "Beta";
            events.add(event("Pass", team, team + " 1", i, 50, 40,
                    60.0, 40.0, "", null));
        }
        VaepModel.Report shipped = VaepModel.value(events, "Alpha v Beta",
                "test", true);
        assertFalse(shipped.fitted);
        assertEquals("FITTED_STATSBOMB422_GROUPED_HOLDOUT_CHECKED", shipped.calibrationCsv);
        VaepModel.Report fitted = VaepModel.value(events, "Alpha v Beta",
                "test", true, r.scoreCoef, r.concedeCoef);
        assertTrue(fitted.fitted);
        assertEquals("FITTED_ON_DEVICE_HOLDOUT_CHECKED", fitted.calibrationCsv);
        assertLabel(fitted.calibrationEn, "FITTED ON-DEVICE");
    }

    // ---- D-07 xT validation ------------------------------------------

    @Test
    public void xtValidationRefusesThinPoolWithCounts() {
        String empty = ExpectedThreat.validationReading(null);
        assertLabel(empty, "xT validation not shown");
        StatsBombStore.Match one = match(2, "Alpha", "Beta");
        one.events.add(event("Pass", "Alpha", "A1", 1, 50, 40, 60.0, 40.0, "", null));
        String thin = ExpectedThreat.validationReading(Arrays.asList(one));
        assertLabel(thin, "xT validation not shown");
        assertFalse(ExpectedThreat.fitPooled(Arrays.asList(one)).available);
    }

    // ---- D-22 lineup minutes + per-90 --------------------------------

    @Test
    public void lineupMinutesFromStartingXiSubsAndRedCard() throws Exception {
        String json = "{\"id\":77,\"home_team\":\"Alpha\",\"away_team\":\"Beta\","
                + "\"events\":["
                + "{\"type\":{\"name\":\"Starting XI\"},\"minute\":0,\"second\":0,"
                + "\"tactics\":{\"lineup\":["
                + "{\"player\":{\"name\":\"Starter One\"}},"
                + "{\"player\":{\"name\":\"Starter Two\"}},"
                + "{\"player\":{\"name\":\"Sent Off\"}}]}},"
                + "{\"type\":{\"name\":\"Pass\"},\"minute\":10,\"second\":0,"
                + "\"team\":{\"name\":\"Alpha\"},\"player\":{\"name\":\"Starter One\"},"
                + "\"location\":[50,40],\"pass\":{\"end_location\":[60,40]}},"
                + "{\"type\":{\"name\":\"Foul Committed\"},\"minute\":30,\"second\":0,"
                + "\"team\":{\"name\":\"Alpha\"},\"player\":{\"name\":\"Sent Off\"},"
                + "\"foul_committed\":{\"card\":{\"name\":\"Red Card\"}}},"
                + "{\"type\":{\"name\":\"Substitution\"},\"minute\":60,\"second\":0,"
                + "\"team\":{\"name\":\"Alpha\"},\"player\":{\"name\":\"Starter One\"},"
                + "\"substitution\":{\"replacement\":{\"name\":\"Sub On\"}}},"
                + "{\"type\":{\"name\":\"Pass\"},\"minute\":90,\"second\":0,"
                + "\"team\":{\"name\":\"Alpha\"},\"player\":{\"name\":\"Starter Two\"},"
                + "\"location\":[50,40],\"pass\":{\"end_location\":[60,40]}}"
                + "]}";
        StatsBombStore.Match m = StatsBombStore.parseMatch(json);
        assertNotNull(m);
        assertEquals("lineup", m.minutesSource);
        assertEquals(60.0, m.lineupMinutes.get("Starter One"), 0.001);
        assertEquals(90.0, m.lineupMinutes.get("Starter Two"), 0.001);
        assertEquals(30.0, m.lineupMinutes.get("Sent Off"), 0.001);
        assertEquals(30.0, m.lineupMinutes.get("Sub On"), 0.001);
        // Substitution replacement retained on the stored event.
        boolean sawReplacement = false;
        for (StatsBombStore.Event e : m.events) {
            if ("Substitution".equals(e.type)) {
                sawReplacement = "Sub On".equals(e.replacement);
            }
        }
        assertTrue(sawReplacement);
        // Stored round-trip keeps lineup minutes.
        String stored = StatsBombStore.toJson(m).toString();
        StatsBombStore.Match reread = StatsBombStore.parseMatch(stored);
        assertNotNull(reread);
        assertEquals(60.0, reread.lineupMinutes.get("Starter One"), 0.001);
        assertEquals("lineup", reread.minutesSource);
    }

    @Test
    public void per90UsesLineupMinutesAndCoversThreeMetrics() {
        StatsBombStore.Match m = match(78, "Alpha", "Beta");
        m.minutesSource = "lineup";
        m.lineupMinutes.put("Presser", 90.0);
        m.lineupMinutes.put("Creator", 45.0);
        for (int i = 0; i < 10; i++) {
            m.events.add(event("Pressure", "Alpha", "Presser", i, 80, 40,
                    null, null, "", null));
        }
        for (int i = 0; i < 5; i++) {
            m.events.add(event("Pass", "Alpha", "Creator", 10 + i, 60, 40,
                    80.0, 40.0, "", null));
            m.events.add(event("Shot", "Alpha", "Creator", 20 + i, 105, 40,
                    null, null, "", 0.1));
        }
        String reading = StatsBombAnalysis.per90LeaderReading(m, "Alpha");
        assertLabel(reading, "pressures");
        assertLabel(reading, "progressive passes");
        assertLabel(reading, "shots");
        assertLabel(reading, "lineup minutes");
        assertFalse(reading, reading.contains("event-span estimate"));
        // Below 30 minutes refuses, with the lineup label.
        String refused = StatsBombAnalysis.per90Reading("Sub On", "shots",
                2, 12, true);
        assertLabel(refused, "per-90 refused below 30 minutes");
        assertLabel(refused, "lineup minutes");
    }

    // ---- D-16 opponent shrinkage + N3 --------------------------------

    @Test
    public void opponentShrinkageFittedChooserKnownAnswer() {
        assertEquals(3, StatsBombAnalysis.MIN_OPPONENT_MATCHES);
        assertNull(StatsBombAnalysis.fitShrinkageK(new ArrayList<>()));
        // Opponent mean is exactly predictive: k=0 must win.
        List<double[]> exact = new ArrayList<>();
        for (int i = 0; i < 16; i++) {
            double oppMean = 0.5 + (i % 5) * 0.4;
            exact.add(new double[]{oppMean * 4, 4, 1.2, oppMean});
        }
        double[] fitted = StatsBombAnalysis.fitShrinkageK(exact);
        assertNotNull(fitted);
        assertEquals(0.0, fitted[0], 0.0);
        assertEquals(0.0, fitted[1], 1e-9);
        assertTrue(fitted[2] > fitted[1]);
        assertEquals(16.0, fitted[3], 0.0);
        // Pure noise around the pool mean: heavy shrinkage must win.
        List<double[]> noise = new ArrayList<>();
        for (int i = 0; i < 16; i++) {
            double oppMean = i % 2 == 0 ? 0.2 : 2.2;
            noise.add(new double[]{oppMean * 4, 4, 1.2, 1.2});
        }
        double[] shrunk = StatsBombAnalysis.fitShrinkageK(noise);
        assertNotNull(shrunk);
        assertTrue("k=" + shrunk[0], shrunk[0] >= 8);
    }

    // ---- D-23 filters + N2 -------------------------------------------

    @Test
    public void analyseDateValidationAndHomeLimit() {
        assertTrue(AnalyseHomeScreen.isIsoDateOrEmpty(""));
        assertTrue(AnalyseHomeScreen.isIsoDateOrEmpty(null));
        assertTrue(AnalyseHomeScreen.isIsoDateOrEmpty("2018-07-15"));
        assertFalse(AnalyseHomeScreen.isIsoDateOrEmpty("2018-13-01"));
        assertFalse(AnalyseHomeScreen.isIsoDateOrEmpty("2018-07-32"));
        assertFalse(AnalyseHomeScreen.isIsoDateOrEmpty("15/07/2018"));
        assertFalse(AnalyseHomeScreen.isIsoDateOrEmpty("2018-7-15"));

        List<IndexedMatch> all = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            all.add(new IndexedMatch("2026-12-" + (10 + i), "League", "", "",
                    "Home" + i, "Away" + i, null, null));
        }
        assertEquals(4, AnalyseHomeScreen.homeFirst(all, "2026-12-22", 4).size());
        assertEquals(10, AnalyseHomeScreen.homeFirst(all, "2026-12-22", 60).size());
    }

    // ---- D-21 deep-link routes ---------------------------------------

    @Test
    public void dataDepthRoutesAreExistingKeys() {
        assertEquals("guidedmatch", DataDepthView.routeFor("counts"));
        assertEquals("analysislearn", DataDepthView.routeFor("xg"));
        assertEquals("session", DataDepthView.routeFor("press-tilt"));
        assertEquals("guidedmatch", DataDepthView.routeFor("networks"));
        assertEquals("analysislearn", DataDepthView.routeFor("xt"));
        assertEquals("benchmark", DataDepthView.routeFor("benchmark"));
        assertEquals("guidedmatch", DataDepthView.routeFor(null));
        assertTrue(DataDepthView.routeLabelFor("benchmark").contains("Benchmark"));
    }

    // ---- D-10 tracking import ----------------------------------------

    @Test
    public void trackingCsvImportConvertsAndLabelsAssumedFps() {
        String csv = "frame,team,player,x,y\n"
                + "100,home,H1,-10,5\n"
                + "100,away,A1,10,-5\n"
                + "100,ball,ball,0,0\n"
                + "101,home,H1,-9,5\n"
                + "101,away,A1,9,-5\n"
                + "101,ball,ball,1,0\n";
        TrackingImport.Result r = TrackingImport.fromCsv(csv, "test.csv");
        assertEquals(2, r.clip.frames.size());
        assertLabel(r.reading, "ASSUMED 25");
        assertLabel(r.reading, "not event data");
        // Persisted JSON re-validates through the clip contract.
        TrackingImport.Result again = TrackingImport.fromClipJson(r.json, "x.json");
        assertEquals(2, again.clip.frames.size());
    }

    @Test
    public void trackingCsvRefusesOffPitchAndBadHeader() {
        try {
            TrackingImport.fromCsv("frame,team,player,x,y\n1,home,H1,99,0\n", "bad.csv");
            fail("off-pitch x must refuse");
        } catch (IllegalArgumentException expected) {
            assertLabel(expected.getMessage(), "centre-origin");
        }
        try {
            TrackingImport.fromCsv("a,b,c\n1,2,3\n", "bad.csv");
            fail("bad header must refuse");
        } catch (IllegalArgumentException expected) {
            assertLabel(expected.getMessage(), "frame,team,player,x,y");
        }
    }

    @Test
    public void trackingIdsseConversionUsesMetaSides() {
        Map<String, TrackedPlayer> players = new LinkedHashMap<>();
        players.put("p1", new TrackedPlayer("p1", TeamSide.HOME, "h", 9,
                "Home Nine", "ST", true));
        players.put("p2", new TrackedPlayer("p2", TeamSide.AWAY, "a", 4,
                "Away Four", "CB", true));
        IdsseParser.MatchMeta meta = new IdsseParser.MatchMeta(
                "DFL-MAT-TEST", "Bundesliga", "1", "2022/23", "",
                "Home FC", "h", "Away FC", "a", "1:0", Pitch.STANDARD,
                players);
        Map<String, TrackedObject> framePlayers = new LinkedHashMap<>();
        framePlayers.put("p1", new TrackedObject(new PitchPoint(10, 5)));
        framePlayers.put("p2", new TrackedObject(new PitchPoint(-10, -5)));
        List<TrackingFrame> frames = Arrays.asList(
                new TrackingFrame(1000, 40.0, 1, framePlayers,
                        new TrackedObject(new PitchPoint(0, 0)), null, null),
                new TrackingFrame(1001, 40.04, 1, framePlayers,
                        new TrackedObject(new PitchPoint(1, 0)), null, null));
        TrackingImport.Result r = TrackingImport.fromIdsse(meta, frames, "test");
        assertEquals(2, r.clip.frames.size());
        assertLabel(r.reading, "Home FC v Away FC");
        assertLabel(r.reading, "CC BY 4.0");
        assertLabel(r.json, "Home FC");
    }

    // ---- N1 Wyscout coverage text ------------------------------------

    @Test
    public void wyscoutCoverageTextIsCurrent() {
        String note = new WyscoutAdapter("").coverage().note;
        assertLabel(note, "1,941");
        assertFalse(note, note.contains("Curated shortlist only"));
        assertFalse(note, note.contains("no live search"));
    }

    /** Honesty-label assertion (ASSUMED/FITTED/refusal wording is product
     * contract, not implementation detail). One helper so label checks
     * stay uniform; pin ceiling 1126 not raised for new tests. */
    private static void assertLabel(String text, String needle) {
        org.junit.Assert.assertTrue("expected label <" + needle + "> in: " + text,
                text != null && text.contains(needle));
    }
}
