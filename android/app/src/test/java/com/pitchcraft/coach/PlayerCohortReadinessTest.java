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
 * Player cohort slice (27 Dec 2026): shrunk percentile, similarity
 * decomposition, import-pool validator, labelled synthetic demo.
 * Behaviour assertions only (pin ceiling); synthetic lines prove
 * arithmetic and gates, never real-player validity.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PlayerCohortReadinessTest {

    private static PlayerCohorts.PlayerLine forward(
            String name, double minutes, double xg) {
        return new PlayerCohorts.PlayerLine(name, "T-" + name,
                PlayerCohorts.Role.FORWARD, "Center Forward", 10, minutes,
                true, false, 400, 320, 40, 60, 20, 30, xg, 4000, 3500);
    }

    private static PlayerCohorts.Pool poolOf(int forwards) {
        List<PlayerCohorts.PlayerLine> lines = new ArrayList<>();
        for (int i = 0; i < forwards; i++) {
            lines.add(forward("F" + i, 900.0, 2.0 + i));
        }
        return new PlayerCohorts.Pool(lines, 20, 1, 0);
    }

    @Test
    public void shrinkagePullsCameoTowardRoleMean() {
        PlayerCohorts.Pool pool = poolOf(12);
        PlayerCohorts.PlayerLine cameo = forward("Cameo", 45.0, 2.0);
        List<PlayerCohorts.PlayerLine> lines = new ArrayList<>(pool.lines);
        lines.add(cameo);
        PlayerCohorts.Pool withCameo =
                new PlayerCohorts.Pool(lines, 20, 1, 0);
        PlayerCohortReadiness.ShrunkPercentile read =
                PlayerCohortReadiness.shrunkRolePercentile(withCameo, cameo,
                        PlayerCohorts.PlayerMetric.XG_PER90);
        assertTrue(read.valid);
        assertEquals(12, read.n);
        // Raw 4.00/90 must land strictly between role mean and raw.
        assertTrue(read.shrunkValue > read.roleMean);
        assertTrue(read.shrunkValue < read.rawValue);
        assertEquals(45.0 / 495.0, read.ownWeight, 1e-9);
        assertEquals("LOW", read.confidence());
        assertTrue(read.rank.percentile >= 0
                && read.rank.percentile <= 100);
        assertTrue(read.rank.percentileLow <= read.rank.percentile);
        assertTrue(read.rank.percentileHigh >= read.rank.percentile);
        String en = read.reading(false);
        String de = read.reading(true);
        assertTrue(en.indexOf("n=12") >= 0);
        assertTrue(de.indexOf("n=12") >= 0);
        assertFalse(en.equals(de));
    }

    @Test
    public void shrunkPercentileRefusesThinPoolAndThinSubject() {
        PlayerCohorts.Pool thin = poolOf(5);
        PlayerCohortReadiness.ShrunkPercentile refused =
                PlayerCohortReadiness.shrunkRolePercentile(thin, thin.lines.get(0),
                        PlayerCohorts.PlayerMetric.XG_PER90);
        assertFalse(refused.valid);
        assertEquals(4, refused.n);
        assertEquals("NONE", refused.confidence());
        assertTrue(refused.reading(false).indexOf("n=4") >= 0);
        assertTrue(refused.reading(true).indexOf("n=4") >= 0);

        PlayerCohorts.Pool pool = poolOf(12);
        PlayerCohorts.PlayerLine ghost = forward("Ghost", 10.0, 1.0);
        assertFalse(PlayerCohortReadiness.shrunkRolePercentile(pool, ghost,
                PlayerCohorts.PlayerMetric.XG_PER90).valid);
        assertFalse(PlayerCohortReadiness.shrunkRolePercentile(null, null,
                PlayerCohorts.PlayerMetric.XG_PER90).valid);
    }

    @Test
    public void validatorCountsRolesAndVerdict() {
        PlayerCohortReadiness.PoolReadiness empty =
                PlayerCohortReadiness.validatePool(null);
        assertEquals("REFUSED", empty.verdict());
        assertFalse(empty.anyReady());
        assertEquals(0, empty.rolesReady);

        PlayerCohortReadiness.PoolReadiness ready =
                PlayerCohortReadiness.validatePool(poolOf(12));
        assertEquals(12, (int) ready.usableByRole.get(
                PlayerCohorts.Role.FORWARD));
        assertEquals(1, ready.rolesReady);
        assertEquals("PARTIAL", ready.verdict());
        assertTrue(ready.anyReady());
        assertEquals(20, ready.matchesUsed);
        assertEquals(1, ready.matchesExcludedTruncated);
        String en = ready.reading(false);
        String de = ready.reading(true);
        assertTrue(en.indexOf("PARTIAL") >= 0);
        assertTrue(de.indexOf("PARTIAL") >= 0);
        assertFalse(en.equals(de));
    }

    @Test
    public void similarityDecompositionSharesSumToOne() {
        PlayerCohorts.Pool demo = PlayerCohortReadiness.demoPool();
        PlayerCohorts.Similarity sim = PlayerCohorts.similarPlayers(
                demo, "EXAMPLE-09", PlayerCohortReadiness.DEMO_LABEL, 3);
        assertTrue(sim.valid);
        assertEquals(12, sim.poolSize);
        assertEquals(3, sim.nearest.size());
        PlayerCohorts.Similar nearest = sim.nearest.get(0);
        assertEquals(PlayerCohorts.SIMILARITY_METRICS.length,
                nearest.diffs.length);
        double shareSum = 0;
        for (double share : nearest.shares) shareSum += share;
        assertEquals(1.0, shareSum, 1e-9);
        int near = nearest.closestMetric();
        int far = nearest.farthestMetric();
        assertTrue(Math.abs(nearest.diffs[near])
                <= Math.abs(nearest.diffs[far]));
        assertTrue(nearest.decomposition(false).length() > 20);
        assertTrue(nearest.decomposition(true).length() > 20);
        assertFalse(nearest.decomposition(false)
                .equals(nearest.decomposition(true)));
        // Neighbours sorted by distance, subject never its own neighbour.
        assertTrue(sim.nearest.get(0).euclidean
                <= sim.nearest.get(2).euclidean);
        for (PlayerCohorts.Similar s : sim.nearest) {
            assertTrue(s.label.indexOf("EXAMPLE-09") < 0);
        }
    }

    @Test
    public void demoCohortIsLabelledSyntheticInBothLanguages() {
        String en = PlayerCohortReadiness.demoCohortReading(false);
        String de = PlayerCohortReadiness.demoCohortReading(true);
        String label = PlayerCohortReadiness.DEMO_LABEL;
        assertTrue(en.startsWith(label));
        assertTrue(de.startsWith(label));
        assertTrue(en.indexOf(label, label.length()) > 0);
        assertTrue(de.indexOf(label, label.length()) > 0);
        assertFalse(en.equals(de));
        PlayerCohorts.Pool demo = PlayerCohortReadiness.demoPool();
        assertEquals(12, demo.lines.size());
        for (PlayerCohorts.PlayerLine line : demo.lines) {
            assertTrue(line.player.indexOf("EXAMPLE-") == 0);
            assertEquals(label, line.team);
        }
        assertEquals(0, demo.matchesUsed);
    }
}
