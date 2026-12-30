package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

/**
 * Expected assists (state-of-art lane C): synthetic known-answer cases
 * worked by hand, mirroring tests/expected-assists.test.js so the Java
 * and JS engines cannot drift. Fixture: 9 shots, total xG 1.95, credited
 * xA 0.95, linkage coverage 5/8. Pure Java — no Robolectric needed.
 */
public class ExpectedAssistsTest {

    private static List<ExpectedAssists.Input> fixture() {
        List<ExpectedAssists.Input> out = new ArrayList<>(Arrays.asList(
                ExpectedAssists.Input.pass("p1", "A", "Creator One"),
                ExpectedAssists.Input.pass("p2", "A", "Creator One"),
                ExpectedAssists.Input.pass("p3", "A", "Creator Two"),
                ExpectedAssists.Input.pass("p4", "B", "Creator Three"),
                ExpectedAssists.Input.pass("p5", "A", "Shooter One"),
                ExpectedAssists.Input.pass("p6", "B", "Creator Three"),
                ExpectedAssists.Input.shot("s1", "A", "Shooter One", 0.40, "p1", "Goal"),
                ExpectedAssists.Input.shot("s2", "A", "Shooter Two", 0.10, "p2", ""),
                ExpectedAssists.Input.shot("s3", "A", "Shooter One", 0.25, "p3", ""),
                ExpectedAssists.Input.shot("s4", "A", "Shooter Two", 0.50, "", ""),
                ExpectedAssists.Input.shot("s5", "A", "Shooter One", 0.30, "missing", ""),
                ExpectedAssists.Input.shot("s6", "B", "Shooter Three", 0.20, "p4", "Goal"),
                ExpectedAssists.Input.shot("s7", "A", "Shooter One", 0.15, "p5", ""),
                ExpectedAssists.Input.shot("s8", "A", "Shooter Two", 0.05, "p6", ""),
                ExpectedAssists.Input.shot("s9", "A", "Shooter Two", null, "p1", ""),
                ExpectedAssists.Input.shot("s1", "A", "Shooter One", 0.40, "p1", "Goal")));
        return out;
    }

    private static ExpectedAssists.PlayerLine line(ExpectedAssists.Result r, String player) {
        for (ExpectedAssists.PlayerLine p : r.players) {
            if (p.player.equals(player)) return p;
        }
        fail("no line for " + player);
        return null;
    }

    @Test
    public void xaCreditsKeyPasserAndXagAddsOwnXg() {
        ExpectedAssists.Result r = ExpectedAssists.compute(fixture());
        assertTrue(r.valid);
        assertEquals(1.95, r.totalXg, 1e-9);
        assertEquals(0.95, r.creditedXa, 1e-9);
        ExpectedAssists.PlayerLine c1 = line(r, "Creator One");
        assertEquals(2, c1.keyPasses);
        assertEquals(1, c1.assists);
        assertEquals(0.50, c1.xa, 1e-9); // 0.40 + 0.10
        assertEquals(0.50, c1.xag, 1e-9);
        // Interval: var = .4*.6 + .1*.9 = .33, sd .5745, .50 +/- 1.126.
        assertEquals(0.0, c1.xaLow, 1e-9);
        assertEquals(1.63, c1.xaHigh, 0.01);
        ExpectedAssists.PlayerLine s1 = line(r, "Shooter One");
        assertEquals(4, s1.shots);
        assertEquals(1, s1.goals);
        assertEquals(1.10, s1.xg, 1e-9); // .40+.25+.30+.15
        assertEquals(1.10, s1.xag, 1e-9);
        assertEquals("Shooter One", r.players.get(0).player); // sorted by xAG
        assertEquals(0.25, line(r, "Creator Two").xa, 1e-9);
        assertEquals(0.20, line(r, "Creator Three").xa, 1e-9);
    }

    @Test
    public void coverageBucketsCountedNeverZeroed() {
        ExpectedAssists.Result r = ExpectedAssists.compute(fixture());
        assertEquals(9, r.shots);
        assertEquals(8, r.shotsWithXg);
        assertEquals(1, r.shotsNoXg);
        assertEquals(8, r.shotsWithKeyPassId);
        assertEquals(5, r.resolved);
        assertEquals(4, r.credited);
        assertEquals(1, r.unresolved);
        assertEquals(1, r.noKeyPass);
        assertEquals(1, r.linkedNoXg);
        assertEquals(1, r.selfLinked);
        assertEquals(1, r.crossTeam);
        assertEquals(1, r.duplicateIds);
        assertEquals(0.50, r.unassistedXg, 1e-9);
        assertEquals(0.30, r.unresolvedXg, 1e-9);
        assertEquals(0.20, r.anomalyXg, 1e-9);
        assertEquals(0.625, r.linkageCoverage, 1e-9);
        assertEquals(4.0 / 9.0, r.assistedShare, 1e-9);
        assertEquals("very low", r.gradeLabel); // AnalysisConfidence: n=4
        assertEquals(r.totalXg,
                r.creditedXa + r.unassistedXg + r.unresolvedXg + r.anomalyXg, 1e-9);
        ExpectedAssists.TeamLine a = r.teams.get(0);
        assertEquals("A", a.team);
        assertEquals(8, a.shots);
        assertEquals(1.75, a.xg, 1e-9);
        assertEquals(0.75, a.xa, 1e-9);
        assertEquals(2.50, a.xag, 1e-9); // double-counts, labelled in guided text
        assertTrue(r.headlineEn().contains("linkage coverage 63%"));
        assertTrue(r.headlineDe().contains("Verknüpfungsabdeckung 63%"));
        assertEquals(3, r.guidedEn().length);
        assertTrue(r.guidedDe()[1].contains("Beweist nicht"));
        assertTrue(r.csvRow(line(r, "Creator One"))
                .contains("\"Creator One\",\"A\",0,0.00,2,0.50,0.50"));
    }

    @Test
    public void absentLinkageRefusesInBothLanguages() {
        ExpectedAssists.Result r = ExpectedAssists.compute(Arrays.asList(
                ExpectedAssists.Input.shot("s1", "A", "Shooter One", 0.40, "", "Goal"),
                ExpectedAssists.Input.shot("s2", "A", "Shooter Two", 0.10, "", "")));
        assertFalse(r.valid);
        assertEquals(2, r.shots);
        assertEquals(0.50, r.totalXg, 1e-9); // counted, not zeroed
        assertTrue(r.players.isEmpty());
        assertTrue(r.reasonEn.contains("none of the 2 shots records a key-pass link"));
        assertTrue(r.reasonDe.contains("keiner der 2 Schüsse"));
        assertTrue(r.guidedEn()[1].contains("does not prove nobody created"));
    }

    @Test
    public void trimmedSampleShapeCreditsNothingOnAGuess() {
        // Bundled France-Croatia sample shape: ids present, passes cut.
        ExpectedAssists.Result r = ExpectedAssists.compute(Arrays.asList(
                ExpectedAssists.Input.shot("s1", "A", "Shooter One", 0.40, "cut-1", ""),
                ExpectedAssists.Input.shot("s2", "A", "Shooter Two", 0.10, "cut-2", ""),
                ExpectedAssists.Input.shot("s3", "B", "Shooter Three", 0.20, "", "")));
        assertFalse(r.valid);
        assertEquals(2, r.unresolved);
        assertEquals(0.50, r.unresolvedXg, 1e-9);
        assertTrue(r.reasonEn.contains("none resolves in this file"));
        assertTrue(r.reasonDe.contains("keine löst sich in dieser Datei auf"));
    }

    @Test
    public void invalidProviderXgIsUnknownNeverClamped() {
        // 1.5 must not credit 1.00 xA, -0.20 must not read as recorded
        // 0.00, NaN must not poison totals: all three count unknown.
        ExpectedAssists.Result r = ExpectedAssists.compute(Arrays.asList(
                ExpectedAssists.Input.pass("p1", "A", "Creator One"),
                ExpectedAssists.Input.shot("s1", "A", "Shooter One", 1.5, "p1", "Goal"),
                ExpectedAssists.Input.shot("s2", "A", "Shooter One", -0.20, "p1", ""),
                ExpectedAssists.Input.shot("s3", "A", "Shooter Two", Double.NaN, "p1", ""),
                ExpectedAssists.Input.shot("s4", "A", "Shooter Two", 0.25, "p1", "")));
        assertTrue(r.valid);
        assertEquals(3, r.invalidXg);
        assertEquals(3, r.linkedNoXg);
        assertEquals(1, r.credited);
        assertEquals(0.25, r.creditedXa, 1e-9);
        assertEquals(0.25, r.totalXg, 1e-9);
        assertEquals(1, r.shotsWithXg);
        assertTrue(r.headlineEn().contains("3 shot(s) carried unusable provider xG"));
        assertTrue(r.headlineDe().contains("unverwertbares Anbieter-xG"));
        assertTrue(r.guidedEn()[0].contains("never clamped"));
        assertTrue(r.guidedDe()[0].contains("nie geklemmt"));
        // Recorded 0.00 stays usable; only out-of-range is invalid.
        ExpectedAssists.Result zero = ExpectedAssists.compute(Arrays.asList(
                ExpectedAssists.Input.pass("p1", "A", "Creator One"),
                ExpectedAssists.Input.shot("s1", "A", "Shooter One", 0.0, "p1", "")));
        assertEquals(0, zero.invalidXg);
        assertEquals(1, zero.credited);
        // All-invalid linkage refuses with the count, EN+DE.
        ExpectedAssists.Result refused = ExpectedAssists.compute(Arrays.asList(
                ExpectedAssists.Input.pass("p1", "A", "Creator One"),
                ExpectedAssists.Input.shot("s1", "A", "Shooter One", 1.5, "p1", "")));
        assertFalse(refused.valid);
        assertEquals(1, refused.invalidXg);
        assertTrue(refused.reasonEn.contains("unusable provider xG"));
        assertTrue(refused.reasonDe.contains("unverwertbares Anbieter-xG"));
    }

    @Test
    public void emptyAndXgLessLinkageRefuseWithoutThrowing() {
        assertFalse(ExpectedAssists.compute(null).valid);
        assertFalse(ExpectedAssists.compute(new ArrayList<ExpectedAssists.Input>()).valid);
        ExpectedAssists.Result noXg = ExpectedAssists.compute(Arrays.asList(
                ExpectedAssists.Input.pass("p1", "A", "Creator One"),
                ExpectedAssists.Input.shot("s1", "A", "Shooter One", null, "p1", "")));
        assertFalse(noXg.valid);
        assertEquals(1, noXg.resolved);
        assertTrue(noXg.reasonEn.contains("none of their shots carries provider xG"));
    }
}
