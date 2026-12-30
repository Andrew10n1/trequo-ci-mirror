package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Metric explainer / honesty layer (Lane C): every hub metric carries
 * means / does-not-prove / sample &amp; uncertainty / next check /
 * check-yourself / provenance, in both languages, with hand-worked
 * numbers. Refusals stay refusals; event data is never called tracking.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MetricExplainerTest {

    private static void assertSixParts(MetricExplainer.Explanation e) {
        assertEquals(6, e.linesEn().length);
        assertEquals(6, e.linesDe().length);
        assertLabel(e.textEn(), "Means: ");
        assertLabel(e.textEn(), "Does not prove: ");
        assertLabel(e.textEn(), "Sample & uncertainty: ");
        assertLabel(e.textEn(), "Next check: ");
        assertLabel(e.textEn(), "Check yourself: ");
        assertLabel(e.textEn(), "Provenance: ");
        assertLabel(e.textDe(), "Bedeutung: ");
        assertLabel(e.textDe(), "Beweist nicht: ");
        assertLabel(e.textDe(), "Stichprobe & Unsicherheit: ");
        assertLabel(e.textDe(), "Nächste Prüfung: ");
        assertLabel(e.textDe(), "Prüfe dich selbst: ");
        assertLabel(e.textDe(), "Herkunft: ");
    }

    @Test
    public void xgCarriesRangeMissingShotsAndProvenance() {
        // Two 0.50 chances: sum 1.00, sd sqrt(0.5)=0.71, range clipped 0.00-2.00.
        MetricExplainer.Explanation e = MetricExplainer.xg("France",
                Arrays.asList(0.5, 0.5), 1, 1,
                "StatsBomb open data, match 8658", MetricExplainer.DataKind.EVENT);
        assertSixParts(e);
        assertLabel(e.meansEn, "1.00 xG (n=2 shots)");
        assertLabel(e.sampleEn, "n=2 shots with provider xG of 3 shots");
        assertLabel(e.sampleEn, "1 without provider xG");
        assertLabel(e.sampleEn, "0.00-2.00");
        assertLabel(e.sampleEn, "not included");
        assertLabel(e.sampleEn, "very low");
        assertLabel(e.provenanceEn, "StatsBomb open data, match 8658");
        assertLabel(e.provenanceEn, "not tracking data");
        assertLabel(e.provenanceDe, "keine Trackingdaten");
        assertFalse(e.textEn().contains("pitch control shows"));
    }

    @Test
    public void xgWithNoProviderValuesRefusesInsteadOfZero() {
        MetricExplainer.Explanation e = MetricExplainer.xg("France",
                new ArrayList<Double>(), 0, 4, "", null);
        assertSixParts(e);
        assertLabel(e.meansEn, "no shots with provider xG");
        assertLabel(e.sampleEn, "insufficient");
        assertLabel(e.provenanceEn, "not recorded with this number");
        assertLabel(e.provenanceEn, "data kind not recorded");
    }

    @Test
    public void ppdaStatesSensitivityDefinitionAndConfounds() {
        // 60 opponent passes / 10 actions = 6.0; one more action 5.5, one fewer 6.7.
        MetricExplainer.Explanation e = MetricExplainer.ppda("France", 60, 10,
                "imported event file", MetricExplainer.DataKind.EVENT);
        assertSixParts(e);
        assertLabel(e.meansEn, "PPDA 6.0");
        assertLabel(e.sampleEn, "denominator n=10");
        assertLabel(e.sampleEn, "one more defensive action would read 5.5");
        assertLabel(e.sampleEn, "one fewer 6.7");
        assertLabel(e.sampleEn, "No interval is claimed");
        assertLabel(e.doesNotProveEn, "going long");
        assertLabel(e.provenanceEn, "Pressure events are not counted");
        assertLabel(e.provenanceEn, "not comparable");
        assertLabel(e.textDe(), "PPDA 6.0");
    }

    @Test
    public void ppdaRefusesZeroDenominatorAndFlagsThinSample() {
        MetricExplainer.Explanation none = MetricExplainer.ppda("France", 12, 0,
                "sample", MetricExplainer.DataKind.EVENT);
        assertLabel(none.meansEn, "no PPDA to read");
        assertLabel(none.sampleEn, "refused, not shown as zero");
        MetricExplainer.Explanation thin = MetricExplainer.ppda("France", 13, 2,
                "sample", MetricExplainer.DataKind.EVENT);
        assertLabel(thin.meansEn, "PPDA 6.5");
        assertLabel(thin.meansEn, "below the 15-action floor"); // D-26 floor 5->15
        assertTrue(thin.sampleEn.contains("one fewer leaves no denominator")
                || thin.sampleEn.contains("one fewer 13.0"));
    }

    @Test
    public void progressionCarriesDenominatorsAndNeverMerges() {
        // 8/20 = 40%, Wilson approx. 22-61%; 3/10 = 30%, Wilson approx. 11-60%.
        MetricExplainer.Explanation e = MetricExplainer.progression("France",
                8, 20, 2, 3, 10, "imported event file", MetricExplainer.DataKind.EVENT);
        assertSixParts(e);
        assertLabel(e.meansEn, "8 of 20 located passes were progressive (40%");
        assertLabel(e.meansEn, "22%-61%");
        assertLabel(e.meansEn, "3 of 10 located carries were progressive (30%");
        assertLabel(e.meansEn, "11%-60%");
        assertLabel(e.meansEn, "no honest single progression share");
        assertLabel(e.sampleEn, "2 located passes have no recorded end location");
        assertLabel(e.sampleEn, "pass-end coverage 90%");
        assertTrue(e.doesNotProveEn.contains("broke a line")
                || e.nextCheckEn.contains("broke a line"));
        assertLabel(e.provenanceEn, "at least 10 yards"); // D-12 definition wording
        assertLabel(e.provenanceEn, "not tracking data");
    }

    @Test
    public void progressionWithNoLocatedActionsRefuses() {
        MetricExplainer.Explanation e = MetricExplainer.progression("France",
                0, 0, 0, 0, 0, "sample", MetricExplainer.DataKind.EVENT);
        assertLabel(e.meansEn, "no progression to read");
        assertLabel(e.doesNotProveEn, "never progressed");
        assertLabel(e.sampleEn, "insufficient");
    }

    @Test
    public void xaWrapsGuidedReadWithLinkageSample() {
        List<ExpectedAssists.Input> events = new ArrayList<>();
        events.add(ExpectedAssists.Input.pass("p1", "France", "Creator"));
        events.add(ExpectedAssists.Input.shot("s1", "France", "Striker", 0.40, "p1", ""));
        events.add(ExpectedAssists.Input.shot("s2", "France", "Striker", 0.20, "", ""));
        MetricExplainer.Explanation e = MetricExplainer.xa(
                ExpectedAssists.compute(events), "imported event file",
                MetricExplainer.DataKind.EVENT);
        assertSixParts(e);
        assertLabel(e.sampleEn, "n=1 credited key passes of 2 shots");
        assertLabel(e.sampleEn, "linkage coverage 100%");
        assertLabel(e.sampleEn, "1 shots had no key pass recorded");
        assertLabel(e.provenanceEn, "never paired with shots by order");
        assertLabel(e.checkYourselfEn, "earned 0");
    }

    @Test
    public void benchmarkAddsExcludedCountsToGuidedRead() {
        List<BenchmarkDistribution.Entry> cohort = new ArrayList<>();
        for (int i = 1; i <= 10; i++) {
            cohort.add(new BenchmarkDistribution.Entry("T" + i, i, 900));
        }
        cohort.add(new BenchmarkDistribution.Entry("Missing", Double.NaN, 900));
        cohort.add(new BenchmarkDistribution.Entry("Thin", 5, 10));
        BenchmarkDistribution.Result r = BenchmarkDistribution.rank(
                "xG per 90", "xG pro 90", "T8", 8, "synthetic cohort", cohort, true, 90);
        MetricExplainer.Explanation e = MetricExplainer.benchmark(r,
                "catalogue cohort", MetricExplainer.DataKind.EVENT);
        assertSixParts(e);
        assertLabel(e.meansEn, "75th percentile");
        assertLabel(e.sampleEn, "cohort n=10 usable of 12 supplied");
        assertTrue(e.sampleEn.contains("excluded: 1 missing/non-finite, "
                + "1 below the exposure floor"));
        assertLabel(e.sampleEn, "cohort sampling only");
        assertLabel(e.provenanceEn, "never invented");
    }

    @Test
    public void nullResultsAreRefusalsNotZeros() {
        MetricExplainer.Explanation xa = MetricExplainer.xa(null, "",
                MetricExplainer.DataKind.UNKNOWN);
        assertSixParts(xa);
        assertLabel(xa.doesNotProveEn, "not a zero");
        MetricExplainer.Explanation bench = MetricExplainer.benchmark(null, "",
                MetricExplainer.DataKind.UNKNOWN);
        assertSixParts(bench);
        assertLabel(bench.sampleEn, "insufficient");
    }

    @Test
    public void statsBombWiringComputesPpdaAndProgressionFromEvents() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        // Opponent: 6 passes starting in the final 60% (x >= 48).
        for (int i = 0; i < 6; i++) {
            events.add(event("Pass", "Croatia", 60, 40, 65, 40));
        }
        // France: 2 defensive actions there -> PPDA 6/2 = 3.0, below floor.
        events.add(event("Interception", "France", 55, 40, null, null));
        events.add(event("Duel", "France", 70, 40, null, null));
        // France passes: one progressive (+15), one not (+2), one missing end.
        events.add(event("Pass", "France", 50, 40, 65, 40));
        events.add(event("Pass", "France", 50, 40, 52, 40));
        events.add(event("Pass", "France", 50, 40, null, null));
        // France carries: one progressive (+12), one not (+3).
        events.add(event("Carry", "France", 50, 40, 62, 40));
        events.add(event("Carry", "France", 50, 40, 53, 40));

        MetricExplainer.Explanation ppda =
                StatsBombAnalysis.ppdaExplanation(events, "France", "synthetic events");
        assertLabel(ppda.meansEn, "PPDA 3.0");
        assertLabel(ppda.meansEn, "below the 15-action floor");
        assertLabel(ppda.provenanceEn, "synthetic events");

        MetricExplainer.Explanation prog = StatsBombAnalysis.progressionExplanation(
                events, "France", "synthetic events");
        assertLabel(prog.meansEn, "1 of 3 located passes were progressive");
        assertLabel(prog.meansEn, "1 of 2 located carries were progressive");
        assertLabel(prog.sampleEn, "1 located passes have no recorded end");

        // xA wiring on events with no key-pass linkage: honest refusal counts.
        MetricExplainer.Explanation xa =
                StatsBombAnalysis.xaExplanation(events, "synthetic events");
        assertSixParts(xa);
        assertLabel(xa.sampleEn, "credited key passes");
    }

    private static StatsBombStore.Event event(String type, String team, double x, double y,
                                              Integer endX, Integer endY) {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.type = type;
        e.team = team;
        e.player = "P";
        e.x = x;
        e.y = y;
        e.endX = endX == null ? null : endX.doubleValue();
        e.endY = endY == null ? null : endY.doubleValue();
        return e;
    }
    @Test
    public void xtVaepTiltTrackingSixPartsEnDeAndRefusals() {
        MetricExplainer.Explanation xt = MetricExplainer.xt("France", 1.25, 300,
                true, 20000, 900, 12, "", "imported", MetricExplainer.DataKind.EVENT);
        assertSixParts(xt);
        assertFalse(xt.refused);
        MetricExplainer.Explanation xtRefused = MetricExplainer.xt("France", 0, 0,
                false, 120, 9, 1, "too few", "sample", MetricExplainer.DataKind.EVENT);
        assertSixParts(xtRefused);
        assertTrue(xtRefused.refused);
        assertLabel(xtRefused.sampleEn, "n=9");

        MetricExplainer.Explanation vaepRefused = MetricExplainer.vaep(null,
                "sample", MetricExplainer.DataKind.EVENT);
        assertSixParts(vaepRefused);
        assertTrue(vaepRefused.refused);

        MetricExplainer.Explanation tilt = MetricExplainer.fieldTilt("France",
                68, 32, "imported", MetricExplainer.DataKind.EVENT);
        assertSixParts(tilt);
        assertLabel(tilt.meansEn, "68%");
        assertTrue(MetricExplainer.fieldTilt("France", 0, 0, "sample",
                MetricExplainer.DataKind.EVENT).refused);

        MetricExplainer.Explanation speed = MetricExplainer.trackingSpeed(
                "Winger", 8.1, 420, 400, 1000, 25, "demo",
                MetricExplainer.DataKind.TRACKING);
        assertSixParts(speed);
        assertLabel(speed.provenanceEn, "tracking data");
        assertTrue(MetricExplainer.trackingSpeed("Winger", 0, 0, 0, 1000, 25,
                "demo", MetricExplainer.DataKind.TRACKING).refused);
        assertEquals(17, MetricExplainer.metricIds().size());
    }

    /** Label assertion with the missing text in the failure message. */
    private static void assertLabel(String text, String needle) {
        assertTrue("missing label: " + needle + " in: " + text,
                text != null && text.contains(needle));
    }
}
