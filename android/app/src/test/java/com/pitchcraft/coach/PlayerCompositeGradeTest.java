package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Composite player grade (29 Dec 2026): role-cohort percentiles with
 * disclosed weights, jackknife cohort-composition interval, withheld
 * below floors. Synthetic lines prove arithmetic and gates only,
 * never real-player validity.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PlayerCompositeGradeTest {

    private static PlayerCohorts.PlayerLine line(String name, String team,
            PlayerCohorts.Role role, double minutes, int passes,
            int complete, int progressive, int pressures, int defensive,
            int shots, double xg) {
        return new PlayerCohorts.PlayerLine(name, team, role, "pos", 10,
                minutes, true, false, passes, complete, progressive,
                pressures, defensive, shots, xg, 4000, 3500);
    }

    private static PlayerCohorts.PlayerLine forward(String name,
            double minutes, double xg) {
        return line(name, "T-" + name, PlayerCohorts.Role.FORWARD, minutes,
                400, 320, 40, 60, 20, 30, xg);
    }

    /** Subject plus {@code peers} identical forwards. */
    private static PlayerCohorts.Pool identicalPool(
            PlayerCohorts.PlayerLine subject, int peers) {
        List<PlayerCohorts.PlayerLine> lines = new ArrayList<>();
        lines.add(subject);
        for (int i = 0; i < peers; i++) {
            lines.add(forward("P" + i, 900.0, 5.0));
        }
        return new PlayerCohorts.Pool(lines, 20, 1, 0);
    }

    @Test
    public void identicalCohortGradesFiftyWithZeroJackknife() {
        PlayerCohorts.PlayerLine subject = forward("Subject", 900.0, 5.0);
        PlayerCompositeGrade.Grade g =
                PlayerCompositeGrade.grade(identicalPool(subject, 8), subject);
        assertTrue(g.valid);
        assertEquals(8, g.peers);
        assertEquals(6, g.metricsUsed);
        assertTrue(g.droppedEn.isEmpty());
        // Every component is a mid-rank tie: (0 + 0.5*8)/8 = 50.
        assertEquals(50.0, g.grade, 1e-9);
        assertEquals(0.0, g.jackknifeSe, 1e-9);
        assertEquals(50.0, g.low, 1e-9);
        assertEquals(50.0, g.high, 1e-9);
        assertEquals(0.0, g.spread, 1e-9);
        double weightSum = 0;
        for (double w : g.weights) weightSum += w;
        assertEquals(1.0, weightSum, 1e-9);
        // 900 minutes but only 8 peers: weaker leg decides.
        assertEquals("LOW", g.confidence());
    }

    @Test
    public void bestOnEveryMetricGradesHundredAndIntervalClamps() {
        PlayerCohorts.PlayerLine subject = line("Star", "T-Star",
                PlayerCohorts.Role.FORWARD, 900.0, 400, 400, 90, 120, 60,
                60, 12.0);
        PlayerCompositeGrade.Grade g =
                PlayerCompositeGrade.grade(identicalPool(subject, 12), subject);
        assertTrue(g.valid);
        assertEquals(100.0, g.grade, 1e-9);
        assertTrue(g.high <= 100.0);
        assertTrue(g.low <= g.grade);
        assertEquals("MEDIUM", g.confidence());
        String en = g.reading(false);
        String de = g.reading(true);
        assertTrue(en.indexOf("n=12") >= 0);
        assertTrue(de.indexOf("n=12") >= 0);
        assertTrue(en.indexOf("not a league grade") >= 0);
        assertTrue(de.indexOf("keine Liganote") >= 0);
        assertTrue(en.indexOf("Guided:") >= 0);
        assertTrue(de.indexOf("Geführt:") >= 0);
        assertFalse(en.equals(de));
    }

    @Test
    public void droppedMetricRenormalisesWeightsAndIsNamed() {
        // 20 passes: pass completion has no subject value (floor 30).
        PlayerCohorts.PlayerLine subject = line("Subject", "T-Subject",
                PlayerCohorts.Role.FORWARD, 900.0, 20, 16, 40, 60, 20, 30,
                5.0);
        PlayerCompositeGrade.Grade g =
                PlayerCompositeGrade.grade(identicalPool(subject, 8), subject);
        assertTrue(g.valid);
        assertEquals(5, g.metricsUsed);
        assertEquals(1, g.droppedEn.size());
        assertTrue(g.droppedEn.get(0).indexOf("pass completion") >= 0);
        assertTrue(g.droppedDe.get(0).indexOf("Passquote") >= 0);
        // Forward xG weight 0.35 renormalised over 0.90 surviving weight.
        assertEquals(0.35 / 0.90, g.weights[0], 1e-9);
        assertEquals(0.0, g.weights[5], 1e-9);
        assertEquals(50.0, g.grade, 1e-9);
    }

    @Test
    public void jackknifeWidensWithSplitCohort() {
        // Half the peers below the subject on xG, half above; every
        // other metric tied. Leaving one peer out must move the grade.
        PlayerCohorts.PlayerLine subject = forward("Subject", 900.0, 5.0);
        List<PlayerCohorts.PlayerLine> lines = new ArrayList<>();
        lines.add(subject);
        for (int i = 0; i < 4; i++) lines.add(forward("Low" + i, 900.0, 1.0));
        for (int i = 0; i < 4; i++) lines.add(forward("High" + i, 900.0, 9.0));
        PlayerCohorts.Pool pool = new PlayerCohorts.Pool(lines, 20, 1, 0);
        PlayerCompositeGrade.Grade g =
                PlayerCompositeGrade.grade(pool, subject);
        assertTrue(g.valid);
        // xG percentile 50, all else 50: grade 50, but SE > 0.
        assertEquals(50.0, g.grade, 1e-9);
        assertTrue(g.jackknifeSe > 0);
        assertTrue(g.low < 50.0 && g.high > 50.0);
        // Student-t df=7 at the n=8 floor, not the normal 1.96.
        assertEquals(2.365, g.intervalMultiplier, 1e-9);
        assertEquals(g.grade - 2.365 * g.jackknifeSe, g.low, 1e-9);
        assertTrue(g.reading(false).indexOf("t df=7") >= 0);
        assertTrue(g.reading(true).indexOf("±2,37") >= 0
                || g.reading(true).indexOf("±2,36") >= 0);
    }

    @Test
    public void withheldBelowFloorsAndForKeeperAndUnknown() {
        PlayerCohorts.PlayerLine cameo = forward("Cameo", 100.0, 5.0);
        PlayerCompositeGrade.Grade thin = PlayerCompositeGrade.grade(
                identicalPool(cameo, 12), cameo);
        assertFalse(thin.valid);
        assertEquals("NONE", thin.confidence());
        assertTrue(thin.reading(false).indexOf("270") >= 0);
        assertTrue(thin.reading(true).indexOf("270") >= 0);

        PlayerCohorts.PlayerLine subject = forward("Subject", 900.0, 5.0);
        PlayerCompositeGrade.Grade fewPeers = PlayerCompositeGrade.grade(
                identicalPool(subject, 5), subject);
        assertFalse(fewPeers.valid);
        assertEquals(5, fewPeers.peers);
        assertTrue(fewPeers.reading(false).indexOf("n=5") >= 0);
        assertTrue(fewPeers.reading(true).indexOf("n=5") >= 0);

        PlayerCohorts.PlayerLine keeper = line("Keeper", "T-Keeper",
                PlayerCohorts.Role.GOALKEEPER, 900.0, 400, 320, 40, 60, 20,
                30, 5.0);
        PlayerCompositeGrade.Grade gk = PlayerCompositeGrade.grade(
                identicalPool(keeper, 12), keeper);
        assertFalse(gk.valid);
        assertTrue(gk.reading(false).indexOf("goalkeeping") >= 0);
        assertTrue(gk.reading(true).indexOf("Torwartspiel") >= 0);

        PlayerCohorts.PlayerLine ghost = line("Ghost", "T-Ghost",
                PlayerCohorts.Role.UNKNOWN, 900.0, 400, 320, 40, 60, 20,
                30, 5.0);
        assertFalse(PlayerCompositeGrade.grade(
                identicalPool(ghost, 12), ghost).valid);
        assertFalse(PlayerCompositeGrade.grade(null, null).valid);
    }

    @Test
    public void poolReadingPicksMostExposedOutfieldPlayerOfTeam() {
        List<PlayerCohorts.PlayerLine> lines = new ArrayList<>();
        lines.add(line("Keeper", "Alpha", PlayerCohorts.Role.GOALKEEPER,
                1800.0, 400, 320, 40, 60, 20, 30, 0.0));
        lines.add(line("AlphaNine", "Alpha", PlayerCohorts.Role.FORWARD,
                900.0, 400, 320, 40, 60, 20, 30, 5.0));
        lines.add(line("AlphaSub", "Alpha", PlayerCohorts.Role.FORWARD,
                300.0, 400, 320, 40, 60, 20, 30, 5.0));
        for (int i = 0; i < 10; i++) {
            lines.add(forward("P" + i, 900.0, 5.0));
        }
        PlayerCohorts.Pool pool = new PlayerCohorts.Pool(lines, 20, 1, 0);
        String en = PlayerCompositeGrade.poolReading(pool, "Alpha", false);
        assertTrue(en.indexOf("AlphaNine") >= 0);
        assertTrue(en.indexOf("most pooled minutes") >= 0);
        String de = PlayerCompositeGrade.poolReading(pool, "Alpha", true);
        assertTrue(de.indexOf("AlphaNine") >= 0);
        assertFalse(en.equals(de));
        String none = PlayerCompositeGrade.poolReading(pool, "Beta", false);
        assertTrue(none.indexOf("withheld") >= 0);
    }

    @Test
    public void intervalBasesConfidenceAndLevelComponentsAreHonest() {
        // Identical cohort: every component ties at 50, so no component
        // is strongest or weakest, and German confidence is German.
        PlayerCohorts.PlayerLine subject = forward("Subject", 900.0, 5.0);
        PlayerCompositeGrade.Grade g =
                PlayerCompositeGrade.grade(identicalPool(subject, 8), subject);
        assertTrue(g.reading(false).indexOf("Components level") >= 0);
        assertTrue(g.reading(false).indexOf("Strongest component") < 0);
        assertTrue(g.reading(true).indexOf("Komponenten gleichauf") >= 0);
        assertTrue(g.reading(true).indexOf("Verlässlichkeit niedrig") >= 0);
        assertTrue(g.reading(true).indexOf("LOW") < 0);
        assertEquals("niedrig", g.confidence(true));

        // Per-metric base: 4 of 12 peers have no pass-completion value,
        // so that component ranks on n=8 while the cohort header is n=12.
        List<PlayerCohorts.PlayerLine> lines = new ArrayList<>();
        lines.add(subject);
        for (int i = 0; i < 8; i++) lines.add(forward("P" + i, 900.0, 5.0));
        for (int i = 0; i < 4; i++) {
            lines.add(line("Thin" + i, "T-Thin" + i,
                    PlayerCohorts.Role.FORWARD, 900.0, 20, 16, 40, 60, 20,
                    30, 5.0));
        }
        PlayerCompositeGrade.Grade based = PlayerCompositeGrade.grade(
                new PlayerCohorts.Pool(lines, 20, 1, 0), subject);
        assertTrue(based.valid);
        assertEquals(12, based.peers);
        assertEquals(8, based.bases[5]);
        assertTrue(based.reading(false).indexOf("n=12") >= 0);
        assertTrue(based.reading(false).indexOf("(n=8)") >= 0);
        assertTrue(based.reading(true).indexOf("(n=8)") >= 0);

        // Unreadable minutes never slip past the floor (NaN < 270 is
        // false): withheld with the reason in both languages.
        PlayerCohorts.PlayerLine nan = forward("Nan", Double.NaN, 5.0);
        PlayerCompositeGrade.Grade withheld =
                PlayerCompositeGrade.grade(identicalPool(nan, 12), nan);
        assertFalse(withheld.valid);
        assertTrue(withheld.reading(false).indexOf("unreadable") >= 0);
        assertTrue(withheld.reading(true).indexOf("nicht lesbar") >= 0);
    }

    @Test
    public void roleWeightsSumToOneAndRefusedRolesHaveNone() {
        for (PlayerCohorts.Role role : PlayerCohorts.Role.values()) {
            double[] w = PlayerCompositeGrade.weightsFor(role);
            if (role == PlayerCohorts.Role.GOALKEEPER
                    || role == PlayerCohorts.Role.UNKNOWN) {
                assertTrue(w == null);
            } else {
                double sum = 0;
                for (double v : w) sum += v;
                assertEquals(1.0, sum, 1e-9);
                assertEquals(PlayerCohorts.SIMILARITY_METRICS.length,
                        w.length);
            }
        }
    }
}
