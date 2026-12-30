package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.HashMap;
import java.util.Map;
import org.junit.Test;

/**
 * Philosophy lab (owner direction 27 Dec 2026): test your own ideas,
 * decisions, tactics and philosophy building in simulation and get feedback.
 * Pins discrimination (answered pressing philosophy beats empty model and
 * beats exposed pressing), the noise band (identical variants), ablation
 * ranking, policy derivation, tensions and EN/DE feedback.
 */
public class SimPhilosophyLabTest {

    /** Pressing with trigger + rest defence + second build idea. */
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

    /** Pressing with no cue and no cover — the exposed philosophy. */
    private static GameLabEngine.Model exposedModel() {
        GameLabEngine.Model m = new GameLabEngine.Model();
        m.add("buildUp", "goalKick", "playThrough");
        m.add("defend", "ballLoss", "press");
        m.add("transDef", "ballLoss", "counterPress");
        return m;
    }

    private static SimPhilosophyLab.Config small() {
        return new SimPhilosophyLab.Config(null, new int[]{3}, 8, 42L, true);
    }

    @Test public void answeredPhilosophyBeatsEmptyModel() {
        SimPhilosophyLab.Report report = SimPhilosophyLab.test(
                new MatchSimulatorEngine(),
                SimPhilosophyLab.Variant.of("Press with cover", answeredModel()),
                SimPhilosophyLab.Variant.of("Empty model", new GameLabEngine.Model()),
                small());
        assertEquals(32, report.matches);
        assertEquals(SimPhilosophyLab.Verdict.STRONGER, report.verdict);
        assertTrue(report.processDiff > 1.96 * report.processStandardError);
        assertEquals(4, report.opponents.size());
        assertNotNull(report.strongest());
        assertNotNull(report.weakest());
        assertTrue(report.summaryLine(false).indexOf("training model") >= 0);
        assertTrue(report.summaryLine(true).indexOf("Trainingsmodell") >= 0);
        assertFalse(report.feedbackLines(false).isEmpty());
        assertFalse(report.feedbackLines(true).isEmpty());
    }

    @Test public void exposedPressingIsWeakerAndNamed() {
        SimPhilosophyLab.Report report = SimPhilosophyLab.test(
                new MatchSimulatorEngine(),
                SimPhilosophyLab.Variant.of("Press, no cover", exposedModel()),
                SimPhilosophyLab.Variant.of("Press with cover", answeredModel()),
                small());
        assertEquals(SimPhilosophyLab.Verdict.WEAKER, report.verdict);
        assertTrue(report.variant.meanExposure > report.baseline.meanExposure);
        boolean tensionNamed = false;
        for (String t : report.tensions) {
            if (t.contains("rest defence") || t.contains("cue")) tensionNamed = true;
        }
        assertTrue("tensions name the gap", tensionNamed);
        assertTrue(report.nextExperiment(false).indexOf("rest defence") >= 0);
    }

    @Test public void identicalVariantsAreWithinNoise() {
        SimPhilosophyLab.Report report = SimPhilosophyLab.test(
                new MatchSimulatorEngine(),
                SimPhilosophyLab.Variant.of("Same", answeredModel()),
                SimPhilosophyLab.Variant.of("Same", answeredModel()),
                small());
        assertEquals(SimPhilosophyLab.Verdict.WITHIN_NOISE, report.verdict);
        assertEquals(0.0, report.processDiff, 1e-9);
    }

    @Test public void ablationRanksPrinciples() {
        SimPhilosophyLab.Report report = SimPhilosophyLab.test(
                new MatchSimulatorEngine(),
                SimPhilosophyLab.Variant.of("Press with cover", answeredModel()),
                SimPhilosophyLab.Variant.of("Empty model", new GameLabEngine.Model()),
                small());
        assertEquals(7, report.principles.size());
        for (int i = 1; i < report.principles.size(); i++) {
            assertTrue(report.principles.get(i - 1).value
                    >= report.principles.get(i).value);
        }
        // Rest defence or press must carry measurable weight in this model.
        boolean carrier = false;
        for (SimPhilosophyLab.PrincipleValue p : report.principles) {
            if (("restDefence".equals(p.action) || "press".equals(p.action))
                    && p.value > 0) carrier = true;
        }
        assertTrue(carrier);
    }

    @Test public void policyDerivesFromPhilosophyAndOverrides() {
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        GameLabEngine.Model m = answeredModel();
        MatchSetup setup = new MatchSetup(m, "counter", "",
                MatchSetup.GAME_STATE_LEVEL, 42L, 3);
        SimMoment kickOff = engine.moments(setup).get(0);
        assertEquals(MatchSimulatorEngine.OPTION_PRESS_HIGH,
                SimPhilosophyLab.choose(
                        SimPhilosophyLab.Variant.of("Press", m), kickOff));

        Map<String, String> policy = new HashMap<>();
        policy.put(SimMoment.KIND_KICK_OFF, MatchSimulatorEngine.OPTION_DROP_DEEP);
        assertEquals(MatchSimulatorEngine.OPTION_DROP_DEEP,
                SimPhilosophyLab.choose(
                        new SimPhilosophyLab.Variant("Sit deep today", m, policy, null),
                        kickOff));

        // A policy option not offered at the moment is ignored, never invented.
        policy.put(SimMoment.KIND_KICK_OFF, MatchSimulatorEngine.OPTION_PUSH_FOR_GOAL);
        assertEquals(MatchSimulatorEngine.OPTION_PRESS_HIGH,
                SimPhilosophyLab.choose(
                        new SimPhilosophyLab.Variant("Bad policy", m, policy, null),
                        kickOff));
    }

    @Test public void summaryShowsNominalRangeNotBareSe() {
        SimPhilosophyLab.Report report = SimPhilosophyLab.test(
                new MatchSimulatorEngine(),
                SimPhilosophyLab.Variant.of("Press with cover", answeredModel()),
                SimPhilosophyLab.Variant.of("Empty model", new GameLabEngine.Model()),
                small());
        assertTrue(report.processRangeLow() <= report.processDiff);
        assertTrue(report.processDiff <= report.processRangeHigh());
        assertEquals(report.processDiff - 1.96 * report.processStandardError,
                report.processRangeLow(), 1e-9);
        String en = report.summaryLine(false);
        String de = report.summaryLine(true);
        assertTrue(en, en.contains("nominal 95% range"));
        assertTrue(en, en.contains("paired SE"));
        assertTrue(en, en.contains("not calibrated coverage"));
        assertTrue(en, en.contains("|diff| > 0.05"));
        assertTrue(de, de.contains("nominaler 95%-Bereich"));
        assertTrue(de, de.contains("keine kalibrierte Abdeckung"));
        assertTrue(de, de.contains("Unsicherheit"));
    }

    @Test public void extremesAndAblationCarrySelectionCaveat() {
        SimPhilosophyLab.Report report = SimPhilosophyLab.test(
                new MatchSimulatorEngine(),
                SimPhilosophyLab.Variant.of("Press with cover", answeredModel()),
                SimPhilosophyLab.Variant.of("Empty model", new GameLabEngine.Model()),
                small());
        for (SimPhilosophyLab.OpponentLine line : report.opponents) {
            assertFalse(Double.isNaN(line.processStandardError));
            assertTrue(line.processRangeLow() <= line.processDiff);
            assertTrue(line.processDiff <= line.processRangeHigh());
            assertEquals(8, line.matches);
        }
        for (SimPhilosophyLab.PrincipleValue value : report.principles) {
            assertTrue(value.matches > 0);
            assertTrue(value.rangeLow() <= value.value);
            assertTrue(value.value <= value.rangeHigh());
        }
        assertFalse(Double.isNaN(report.exposureStandardError));
        String en = String.join("\n", report.feedbackLines(false));
        String de = String.join("\n", report.feedbackLines(true));
        assertTrue(en, en.contains("Nominally holds best"));
        assertTrue(en, en.contains("picked after seeing all 4 opponents"));
        assertTrue(en, en.contains("not a proven ranking"));
        assertTrue(en, en.contains("paired diff"));
        assertTrue(en, en.contains("ablation on"));
        assertTrue(de, de.contains("Nominal hält es am besten"));
        assertTrue(de, de.contains("keine bewiesene Rangfolge"));
        assertTrue(de, de.contains("gepaarte Differenz"));
    }

    @Test public void withinNoiseNextStepIsMoreSeedsNotEdgeHolds() {
        SimPhilosophyLab.Profile profile = new SimPhilosophyLab.Profile(
                "Same", 24, 5.0, 0.5, 0, 0, 40, 0.1, 0, 0);
        SimPhilosophyLab.Report report = new SimPhilosophyLab.Report(
                SimPhilosophyLab.Verdict.WITHIN_NOISE, profile, profile,
                0.04, 0.10, java.util.Collections.<SimPhilosophyLab.OpponentLine>emptyList(),
                java.util.Collections.<SimPhilosophyLab.PrincipleValue>emptyList(),
                java.util.Collections.<String>emptyList(), 24);
        assertTrue(report.summaryLine(false).contains("not honestly separable"));
        assertTrue(report.summaryLine(true).contains("nicht ehrlich trennbar"));
        String next = report.nextExperiment(false);
        assertTrue(next, next.contains("more seeds"));
        assertTrue(next, next.contains("no honest ranking yet"));
        assertFalse(next, next.contains("check the edge holds"));
        String nextDe = report.nextExperiment(true);
        assertTrue(nextDe, nextDe.contains("mehr Seeds"));
        assertTrue(nextDe, nextDe.contains("keine ehrliche Rangfolge"));
    }

    @Test public void tiedOpponentsSayNoSeparation() {
        SimPhilosophyLab.Profile profile = new SimPhilosophyLab.Profile(
                "Idea", 16, 5.0, 0.5, 0, 0, 40, 0.1, 0, 0);
        java.util.List<SimPhilosophyLab.OpponentLine> lines =
                new java.util.ArrayList<>();
        lines.add(new SimPhilosophyLab.OpponentLine("a", "Alpha", 8, 0.20, 0.05, 0, 5.2));
        lines.add(new SimPhilosophyLab.OpponentLine("b", "Beta", 8, 0.20, 0.05, 0, 5.2));
        SimPhilosophyLab.Report report = new SimPhilosophyLab.Report(
                SimPhilosophyLab.Verdict.STRONGER, profile, profile,
                0.20, 0.04, lines,
                java.util.Collections.<SimPhilosophyLab.PrincipleValue>emptyList(),
                java.util.Collections.<String>emptyList(), 16);
        String en = String.join("\n", report.feedbackLines(false));
        String de = String.join("\n", report.feedbackLines(true));
        assertTrue(en, en.contains("No opponent separation"));
        assertTrue(en, en.contains("no honest ranking"));
        assertTrue(de, de.contains("Keine Gegner-Trennung"));
        assertTrue(de, de.contains("keine ehrliche Rangfolge"));
    }

    @Test public void untestedVerdictIsWithheldWithNextStep() {
        SimPhilosophyLab.Profile profile = new SimPhilosophyLab.Profile(
                "Idea", 0, 0, 0, 0, 0, 0, 0, 0, 0);
        SimPhilosophyLab.Report report = new SimPhilosophyLab.Report(
                SimPhilosophyLab.Verdict.UNTESTED, profile, profile,
                0, 0, java.util.Collections.<SimPhilosophyLab.OpponentLine>emptyList(),
                java.util.Collections.<SimPhilosophyLab.PrincipleValue>emptyList(),
                java.util.Collections.<String>emptyList(), 0);
        assertTrue(report.summaryLine(false).contains("verdict withheld"));
        assertTrue(report.summaryLine(false).contains("Next step"));
        assertTrue(report.summaryLine(true).contains("Urteil zurückgehalten"));
        assertTrue(report.summaryLine(true).contains("Nächster Schritt"));
    }

    @Test public void tensionsAreGermanInGermanFeedback() {
        SimPhilosophyLab.Report report = SimPhilosophyLab.test(
                new MatchSimulatorEngine(),
                SimPhilosophyLab.Variant.of("Press, no cover", exposedModel()),
                SimPhilosophyLab.Variant.of("Press with cover", answeredModel()),
                small());
        String de = String.join("\n", report.feedbackLines(true));
        assertTrue(de, de.contains("Spannung:"));
        assertTrue(de, de.contains("Restverteidigung"));
        assertFalse(de, de.contains("Tension:"));
        assertFalse(de, de.contains("Written model:"));
        assertFalse(report.tensionsDe.isEmpty());
        for (String t : report.tensionsDe) assertFalse(t, t.startsWith("Tension:"));
    }

    @Test public void deterministicForSameConfig() {
        SimPhilosophyLab.Report a = SimPhilosophyLab.test(new MatchSimulatorEngine(),
                SimPhilosophyLab.Variant.of("Press with cover", answeredModel()),
                SimPhilosophyLab.Variant.of("Empty", new GameLabEngine.Model()), small());
        SimPhilosophyLab.Report b = SimPhilosophyLab.test(new MatchSimulatorEngine(),
                SimPhilosophyLab.Variant.of("Press with cover", answeredModel()),
                SimPhilosophyLab.Variant.of("Empty", new GameLabEngine.Model()), small());
        assertEquals(a.processDiff, b.processDiff, 0.0);
        assertEquals(a.variant.meanExposure, b.variant.meanExposure, 0.0);
    }
}
