package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.HashSet;
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Registry completeness for tracking explainers (partial #5): every
 * metric the tracking stack computes (TrackingAnalytics,
 * PitchControlModel, ReplayOverlays, TrackingPhysicalAnalytics) maps
 * to a registered id with a six-part EN/DE read, and every registered
 * tracking id actually renders one. Adding a tracking metric without
 * an explainer id — or an id without a read — fails here.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MetricExplainerTrackingTest {

    /**
     * The tracking metric inventory, grouped as the explainers group
     * them. Each id covers the fields named in REPORT.md's audit table
     * (e.g. tracking-team-shape covers centroid/width/depth/compactness/
     * hull/line sizes across all three shape variants).
     */
    private static final String[] TRACKING_IDS = {
            "tracking-speed",              // pre-existing registry id
            "tracking-team-shape",
            "tracking-defensive-line",
            "tracking-compactness-by-phase",
            "tracking-pressing",
            "tracking-off-ball-runs",
            "tracking-pitch-control",
            "tracking-space-change",
            "tracking-possession",
            "tracking-derived-passes",
            "tracking-keeper-position",
            "tracking-line-breaks",
            "tracking-heatmap",
            "tracking-trails",
            "tracking-distance",
            "tracking-efforts",
            "tracking-accel-decel",
            "tracking-top-speed",
    };

    private static void assertSixParts(MetricExplainer.Explanation e) {
        assertEquals(6, e.linesEn().length);
        assertEquals(6, e.linesDe().length);
        for (String label : new String[]{"Means: ", "Does not prove: ",
                "Sample & uncertainty: ", "Next check: ",
                "Check yourself: ", "Provenance: "}) {
            assertTrue(label + " missing in " + e.metricId,
                    e.textEn().contains(label));
        }
        for (String label : new String[]{"Bedeutung: ", "Beweist nicht: ",
                "Stichprobe & Unsicherheit: ", "Nächste Prüfung: ",
                "Prüfe dich selbst: ", "Herkunft: "}) {
            assertTrue(label + " missing in " + e.metricId,
                    e.textDe().contains(label));
        }
        // No part may be an empty shell in either language.
        for (String part : new String[]{e.meansEn, e.meansDe,
                e.doesNotProveEn, e.doesNotProveDe, e.sampleEn, e.sampleDe,
                e.nextCheckEn, e.nextCheckDe, e.checkYourselfEn,
                e.checkYourselfDe, e.provenanceEn, e.provenanceDe}) {
            assertTrue(e.metricId + " has a thin part: " + part,
                    part != null && part.trim().length() >= 30);
        }
    }

    @Test
    public void trackingRegistryEnumeratesEveryTrackingMetric() {
        List<String> ids = MetricExplainer.trackingMetricIds();
        assertEquals(TRACKING_IDS.length, ids.size());
        assertEquals(ids.size(), new HashSet<>(ids).size());
        for (String id : TRACKING_IDS) {
            assertTrue(id + " not registered", ids.contains(id));
        }
        // Hub registry unchanged (Analyse-guide surface); union adds
        // the 17 new tracking ids exactly once.
        assertEquals(17, MetricExplainer.metricIds().size());
        assertEquals(17 + TRACKING_IDS.length - 1,
                MetricExplainer.allMetricIds().size());
        assertEquals(MetricExplainer.allMetricIds().size(),
                new HashSet<>(MetricExplainer.allMetricIds()).size());
    }

    @Test
    public void everyTrackingIdRendersSixPartsBothLanguages() {
        for (String id : TRACKING_IDS) {
            MetricExplainer.Explanation e = "tracking-speed".equals(id)
                    ? MetricExplainer.trackingSpeed("Winger", 8.1, 420,
                            400, 1000, 25, "demo clip",
                            MetricExplainer.DataKind.TRACKING)
                    : MetricExplainer.trackingExplanation(id, "Home",
                            "value 1.0", "Wert 1,0", 120, 200, "demo clip",
                            MetricExplainer.DataKind.TRACKING);
            assertEquals(id, e.metricId);
            assertFalse(id + " refused with data", e.refused);
            assertSixParts(e);
            assertLabel(id + " provenance must state tracking data",
                    e.provenanceEn, "tracking data");
            assertLabel(id + " sample must carry its n", e.sampleEn, "n=");
            if (!"tracking-speed".equals(id)) {
                assertLabel(id + " means must carry the value", e.meansEn, "value 1.0");
                assertLabel(id + " means DE must carry the value", e.meansDe, "Wert 1,0");
                assertLabel(id + " sample must carry coverage", e.sampleEn, "120");
                assertLabel(id + " sample must carry coverage total", e.sampleEn, "200");
            }
        }
    }

    @Test
    public void zeroObservedRefusesAndUnknownIdRefuses() {
        for (String id : TRACKING_IDS) {
            if ("tracking-speed".equals(id)) continue;
            MetricExplainer.Explanation e = MetricExplainer.trackingExplanation(
                    id, "Home", "value 1.0", "Wert 1,0", 0, 200, "demo clip",
                    MetricExplainer.DataKind.TRACKING);
            assertTrue(id + " must refuse at n=0", e.refused);
            assertSixParts(e);
            assertLabel(e.sampleEn, "n=0");
        }
        MetricExplainer.Explanation unknown =
                MetricExplainer.trackingExplanation("tracking-nope", "Home",
                        "1", "1", 10, 10, "demo clip",
                        MetricExplainer.DataKind.TRACKING);
        assertTrue(unknown.refused);
        assertSixParts(unknown);
        assertLabel(unknown.meansEn, "No explainer is registered");
    }

    @Test
    public void definitionsStateThresholdsAndAssumptions() {
        // Spot-check the honesty-critical definitions travel with reads.
        assertLabel(read("tracking-pressing").provenanceEn, "3 m");
        assertTrue(read("tracking-pitch-control").provenanceEn
                .contains("0.7 s"));
        assertTrue(read("tracking-pitch-control").doesNotProveEn
                .contains("no ball travel time"));
        assertLabel(read("tracking-possession").provenanceEn, "2.5 m");
        assertTrue(read("tracking-derived-passes").doesNotProveEn
                .contains("never be merged"));
        assertLabel(read("tracking-distance").provenanceEn, "5.5 m/s");
        assertTrue(read("tracking-accel-decel").provenanceEn
                .contains("2.5 m/s"));
        assertLabel(read("tracking-top-speed").provenanceEn, "0.4 s");
        assertLabel(read("tracking-line-breaks").provenanceEn, "3 m");
    }

    private static MetricExplainer.Explanation read(String id) {
        return MetricExplainer.trackingExplanation(id, "Home", "v", "v",
                50, 100, "demo clip", MetricExplainer.DataKind.TRACKING);
    }

    private static void assertLabel(String text, String needle) {
        org.junit.Assert.assertTrue("missing label: " + needle + " in: " + text,
                text != null && text.contains(needle));
    }
    private static void assertLabel(String message, String text, String needle) {
        org.junit.Assert.assertTrue(message + " missing: " + needle,
                text != null && text.contains(needle));
    }
}
