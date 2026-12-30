package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.List;
import java.util.Random;
import org.junit.Test;

/**
 * Calibration-fixture tests (Lane S1, 12 Dec 2026; sample expanded 29 Dec 2026):
 * simulated distributions must land within stated tolerance of the calibration
 * sample — 54 StatsBomb matches, 1,274 shots (see {@link SimCalibration}).
 * Deterministic seeds throughout. Tolerances reflect the sample: e.g. set-piece
 * goal share rests on 130 shot-goals, so its band is wide; shot rates rest on
 * 1,274 shots, so theirs is tighter. Simulated goals are checked against the
 * sample's xG per 90 (2.31), NOT its 2.63 goals/match — finishing ran ahead of
 * chance quality and the model deliberately does not reproduce that.
 *
 * <p>Pure JUnit, no Android/org.json.
 */
public class SimCalibrationTest {

    private static final int MATCHES = 2000;

    @Test public void calibratedDistributionsMatchSampleWithinTolerance() {
        long goals = 0, shots = 0, spShots = 0, spGoals = 0, pens = 0;
        long yellows = 0, lateGoals = 0, sameNext = 0, sequences = 0;
        long levelShots = 0, leadingShots = 0, trailingShots = 0;
        double xg = 0.0;
        for (int i = 0; i < MATCHES; i++) {
            CalibratedMatchEngine.Result r = CalibratedMatchEngine.simulate(20261212L + i);
            goals += r.totalGoals();
            shots += r.totalShots();
            xg += r.xgFor + r.xgAgainst;
            spShots += r.setPieceShots;
            spGoals += r.setPieceGoals;
            pens += r.penalties;
            yellows += r.yellows;
            lateGoals += r.lateGoals;
            int lastTeam = -1;
            int[] g = {0, 0};
            for (CalibratedMatchEngine.Event e : r.events) {
                if (!isShot(e)) continue;
                if (lastTeam >= 0) {
                    sequences++;
                    if (lastTeam == e.team) sameNext++;
                }
                lastTeam = e.team;
                int diff = g[e.team] - g[1 - e.team];
                if (diff > 0) leadingShots++;
                else if (diff < 0) trailingShots++;
                else levelShots++;
                if (CalibratedMatchEngine.Event.GOAL.equals(e.type)) g[e.team]++;
            }
        }
        double shotsPerMatch = shots / (double) MATCHES;
        // Sample: 23.6 shots/match incl. stoppage; 22.2 per 90. Tolerance ±2.
        assertEquals(22.2, shotsPerMatch, 2.0);
        // Sample provider xG 2.31 per 90; goals follow xG, not 2.63 goals/match.
        assertEquals(2.31, xg / MATCHES, 0.45);
        assertEquals(2.31, goals / (double) MATCHES, 0.5);
        // Sample xG/shot 0.104. Tolerance ±0.025.
        assertEquals(0.104, xg / shots, 0.025);
        // Sample set-piece shot share 465/1274 = 0.365. Tolerance ±0.06.
        assertEquals(0.365, spShots / (double) shots, 0.06);
        // Sample set-piece goal share 37/130 = 0.285. Tolerance ±0.10.
        assertEquals(0.285, spGoals / (double) goals, 0.10);
        // Sample penalties 0.30/match (n=16). Tolerance ±0.25.
        assertEquals(0.30, pens / (double) MATCHES, 0.25);
        // Sample yellows 3.2/match. Tolerance ±0.6.
        assertEquals(3.2, yellows / (double) MATCHES, 0.6);
        // Sample late-goal (75'+) share 24/130 = 0.185. Tolerance ±0.08.
        assertEquals(0.185, lateGoals / (double) goals, 0.08);
        // Sample same-team-next-shot 769/1220 = 0.630. Tolerance ±0.07.
        assertEquals(0.630, sameNext / (double) sequences, 0.07);
        // Game state on 54 matches: trailing teams shoot a little more than
        // leading teams (sample rates 11.7 vs 10.5 per 90; the six-match
        // trailing surge shrank to a small effect), near parity in simulation.
        assertTrue("trailing shots " + trailingShots + " vs leading " + leadingShots,
                trailingShots > leadingShots * 0.85
                        && trailingShots < leadingShots * 1.15);
        assertTrue(levelShots > 0);
    }

    @Test public void shotXgDistributionShapeIsEmpiricalNotUniform() {
        Random rng = new Random(42L);
        int n = 20000;
        double sum = 0.0;
        int belowFive = 0;
        int bigChances = 0;
        for (int i = 0; i < n; i++) {
            double xg = SimCalibration.sampleShotXg(rng, 1.0);
            sum += xg;
            if (xg < 0.05) belowFive++;
            if (xg >= 0.30) bigChances++;
        }
        // Sample non-penalty: mean 0.095, ~45% below 0.05, ~6% at 0.30+.
        assertEquals(0.095, sum / n, 0.02);
        assertEquals(0.45, belowFive / (double) n, 0.08);
        assertTrue(bigChances / (double) n > 0.03);
    }

    @Test public void stretchEngineFullMatchesStayNearCalibratedShotRates() {
        // The decision-stretch engine (flagship surface) over full matches with an
        // answered model: total shots should stay in a realistic band around the
        // calibrated 21/match, not the old handful of model-only chances.
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        int matches = 300;
        long shots = 0;
        long goals = 0;
        double xg = 0.0;
        for (int i = 0; i < matches; i++) {
            MatchSetup setup = new MatchSetup(answeredModel(), "lowBlock", "test",
                    MatchSetup.GAME_STATE_LEVEL, 777000L + i, 3);
            MatchState state = engine.initial(setup);
            for (SimMoment moment : engine.moments(setup)) {
                String option = moment.options.get(0).id;
                SimStretch stretch = engine.resolve(state,
                        new SimDecision(moment.id, option, "because the model says so"));
                for (SimEvent e : stretch.events) {
                    if (SimEvent.TYPE_CHANCE.equals(e.type)
                            || SimEvent.TYPE_GOAL.equals(e.type)
                            || SimEvent.TYPE_EXPOSURE.equals(e.type)
                            || (SimEvent.TYPE_SETPIECE.equals(e.type) && e.xg >= 0)) {
                        shots++;
                    }
                }
                xg += stretch.xgIllustrativeFor + stretch.xgIllustrativeAgainst;
                state = stretch.nextState;
            }
            goals += state.goalsFor + state.goalsAgainst;
        }
        double shotsPerMatch = shots / (double) matches;
        assertTrue("stretch shots/match " + shotsPerMatch + " outside 14..30",
                shotsPerMatch >= 14 && shotsPerMatch <= 30);
        double xgPerMatch = xg / matches;
        assertTrue("stretch xG/match " + xgPerMatch + " outside 1.6..4.2",
                xgPerMatch >= 1.6 && xgPerMatch <= 4.2);
        assertTrue("stretch goals/match " + (goals / (double) matches),
                goals / (double) matches <= 4.5);
    }

    @Test public void modelNotesStateSampleAndSimplifications() {
        List<String> notes = SimCalibration.modelNotes();
        String joined = String.join(" ", notes);
        assertEquals(54, SimCalibration.SAMPLE_MATCHES);
        assertEquals(1274, SimCalibration.SAMPLE_SHOTS);
        assertTrue(joined.contains("Simplified"));
        assertTrue(joined.contains("not a prediction"));
        assertEquals("Chance rates calibrated on 54 StatsBomb matches (1274 shots); "
                + "your model's effects are training modifiers. Not a prediction.",
                SimCalibration.calibrationCaption());
        assertEquals("Chancenraten kalibriert an 54 StatsBomb-Spielen (1274 Sch\u00fcsse); "
                + "die Effekte deines Modells sind Trainings-Modifikatoren. "
                + "Keine Prognose.",
                SimCalibration.calibrationCaption(true));
        // German notes carry the German sample label, not silent English.
        assertEquals("Kalibriert an " + SimCalibration.SAMPLE_LABEL_DE
                + ". Turnierfu\u00dfball, kein Liga- oder "
                + "Jugend-Durchschnitt \u2014 nimm die Raten als Turnier-Stichprobe.",
                SimCalibration.modelNotes(true).get(0));
        assertTrue(!SimCalibration.SAMPLE_LABEL_DE.equals(SimCalibration.SAMPLE_LABEL));
        // Guided example/next step in both languages: exact penultimate note.
        assertEquals("Try it: run the same setup twice. If the scoreline changes but total "
                + "xG barely moves, that gap is noise, not your model failing \u2014 judge "
                + "the process (shots and xG) over several runs, never one result. "
                + "Next, change one thing only (for example your pressing height) and "
                + "compare the xG totals again.",
                notes.get(notes.size() - 2));
        List<String> notesDe = SimCalibration.modelNotes(true);
        assertEquals("Probier es aus: Lass dieselbe Aufstellung zweimal laufen. \u00c4ndert "
                + "sich das Ergebnis, aber das Gesamt-xG kaum, ist diese L\u00fccke "
                + "Rauschen, kein Versagen deines Modells \u2014 beurteile den Prozess "
                + "(Sch\u00fcsse und xG) \u00fcber mehrere L\u00e4ufe, nie ein einzelnes "
                + "Ergebnis. \u00c4ndere als N\u00e4chstes nur eine Sache (zum Beispiel "
                + "deine Pressingh\u00f6he) und vergleiche die xG-Summen erneut.",
                notesDe.get(notesDe.size() - 2));
    }

    @Test public void invalidCalibrationInputsFailFastInsteadOfInventingNumbers() {
        // NaN xG used to survive the clamp; infinity became 0.92, negative the floor.
        expectIllegalArgument(() -> SimCalibration.clampXg(Double.NaN));
        expectIllegalArgument(() -> SimCalibration.clampXg(Double.POSITIVE_INFINITY));
        expectIllegalArgument(() -> SimCalibration.clampXg(-0.5));
        assertEquals(0.005, SimCalibration.clampXg(0.0), 0.0);
        assertEquals(0.92, SimCalibration.clampXg(1.5), 0.0);
        expectIllegalArgument(
                () -> SimCalibration.sampleShotXg(new Random(1L), Double.NaN));
        expectIllegalArgument(() -> SimCalibration.sampleShotXg(new Random(1L), 0.0));
        expectIllegalArgument(() -> SimCalibration.sampleShotXg(new Random(1L), -2.0));
        // NaN lambda used to read as 0 events; infinity/large hit a silent cap of 39.
        expectIllegalArgument(() -> SimCalibration.poisson(new Random(1L), Double.NaN));
        expectIllegalArgument(
                () -> SimCalibration.poisson(new Random(1L), Double.POSITIVE_INFINITY));
        expectIllegalArgument(() -> SimCalibration.poisson(new Random(1L), -1.0));
        expectIllegalArgument(() -> SimCalibration.poisson(new Random(1L), 100.0));
        assertEquals(0, SimCalibration.poisson(new Random(1L), 0.0));
        // At the disclosed ceiling the draw is real, not truncated at 39.
        Random rng = new Random(7L);
        long total = 0;
        int draws = 2000;
        for (int i = 0; i < draws; i++) {
            total += SimCalibration.poisson(rng, SimCalibration.MAX_POISSON_LAMBDA);
        }
        assertEquals(SimCalibration.MAX_POISSON_LAMBDA, total / (double) draws, 1.5);
    }

    @Test public void unknownPlayPatternIsNamedNotLabelledOpenPlay() {
        assertEquals("in open play", SimCalibration.patternLabel(SimCalibration.PATTERN_REGULAR));
        assertEquals("play pattern not recorded", SimCalibration.patternLabel(null));
        assertEquals("play pattern not recorded", SimCalibration.patternLabel("bogus"));
        assertEquals("Spielmuster nicht erfasst", SimCalibration.patternLabel(null, true));
        assertEquals("aus dem Spiel heraus",
                SimCalibration.patternLabel(SimCalibration.PATTERN_REGULAR, true));
        assertEquals(1.0, SimCalibration.patternQuality(SimCalibration.PATTERN_OTHER), 0.0);
        expectIllegalArgument(() -> SimCalibration.patternQuality("bogus"));
        expectIllegalArgument(() -> SimCalibration.patternQuality(null));
    }

    private static void expectIllegalArgument(Runnable r) {
        try {
            r.run();
        } catch (IllegalArgumentException expected) {
            return;
        }
        fail("expected IllegalArgumentException");
    }

    @Test public void deterministicForSeed() {
        CalibratedMatchEngine.Result a = CalibratedMatchEngine.simulate(12345L);
        CalibratedMatchEngine.Result b = CalibratedMatchEngine.simulate(12345L);
        assertEquals(a.totalGoals(), b.totalGoals());
        assertEquals(a.totalShots(), b.totalShots());
        assertEquals(a.xgFor, b.xgFor, 0.0);
    }

    private static boolean isShot(CalibratedMatchEngine.Event e) {
        return CalibratedMatchEngine.Event.SHOT.equals(e.type)
                || CalibratedMatchEngine.Event.GOAL.equals(e.type)
                || CalibratedMatchEngine.Event.PENALTY.equals(e.type);
    }

    private static GameLabEngine.Model answeredModel() {
        GameLabEngine.Model m = new GameLabEngine.Model();
        m.add("buildUp", "goalKick", "playThrough");
        m.add("buildUp", "keeperHolds", "longBall");
        m.add("attack", "wideReceiver", "switchPlay");
        m.add("attack", "ballLoss", "restDefence");
        m.add("defend", "backPass", "press");
        m.add("transDef", "ballLoss", "counterPress");
        m.add("transAtt", "ballWon", "directCounter");
        m.roles.get("attack").put(5, "holdingSix");
        return m;
    }
}
