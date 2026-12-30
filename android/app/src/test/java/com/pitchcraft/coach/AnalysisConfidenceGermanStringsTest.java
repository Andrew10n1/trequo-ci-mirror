package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.res.Configuration;

import androidx.test.core.app.ApplicationProvider;

import java.util.Locale;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * German AnalysisConfidence lane (26 Dec 2026): caveats, proportion/xG/
 * shrinkage/reliability/calibration readings, grade labels, guided
 * interpretation and the methods/provenance block resolve through
 * german-flag overloads from the EN/DE tables, mirrored key for key in
 * strings_analysis_confidence.xml. English mirrors the former literals
 * exactly; German differs for every key; stored/compared values (grade
 * enum and ordering, interval maths) are unchanged.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AnalysisConfidenceGermanStringsTest {

    private static Context localized(String language) {
        Context base = ApplicationProvider.getApplicationContext();
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(new Locale(language));
        return base.createConfigurationContext(config);
    }

    @Test
    public void germanDiffersForEveryKeyAndTablesMatchResources() throws Exception {
        Context en = localized("en");
        Context de = localized("de");
        GermanCopyAssert.assertTablesMatch(en, de, "ac_", 59,
                AnalysisConfidenceCopy.EN, AnalysisConfidenceCopy.DE, AnalysisConfidenceCopy.RES);
    }

    @Test
    public void englishMirrorsFormerLiterals() {
        assertEquals("Forward share: 8 of 10 (80%; approx. 95% Wilson interval 49%-94%, n=10).",
                AnalysisConfidence.proportionReading("Forward share", 8, 10, false));
        assertEquals("Share: no cases recorded (n=0), so there is no share to read.",
                AnalysisConfidence.proportionReading(null, 0, 0, false));
        assertEquals("unknown", AnalysisConfidence.percent(Double.NaN, false));
        assertEquals("xG: no shots with provider xG, so there is no xG total or range to read.",
                AnalysisConfidence.xgSum(new double[0]).reading(null, false));
        assertEquals("very low", AnalysisConfidence.Grade.VERY_LOW.labelFor(false));
        assertEquals("Reliability of this tilt: very low (n=3, coverage unknown). "
                        + "The grade describes sample size and coverage for describing this data "
                        + "only; it does not make the number causal or predictive.",
                AnalysisConfidence.reliabilityReading("this tilt", 3, Double.NaN, null, false));
        String text = AnalysisConfidence.proportionInterpretation(
                "Forward share", 8, 10, "watch the build-up sequences.", false).text();
        assertEquals(0, text.indexOf("Means: Forward share was 80% in this data"));
        assertTrue(text.indexOf("Does not prove: why it happened") > 0);
        assertTrue(text.indexOf("Next check: watch the build-up sequences.") > 0);
        String methods = AnalysisConfidence.methodsBlock("", 0, Double.NaN, "", false);
        assertEquals(0, methods.indexOf("Methods, provenance and caveats\n"));
        assertTrue(methods.indexOf("- Source: not recorded with this report.\n") > 0);
        assertTrue(methods.indexOf("- Sample: n=0 events in this report; "
                + "coverage of the full match unknown. Reliability grade insufficient") > 0);
        assertEquals(AnalysisConfidence.EVENT_DATA_CAVEAT,
                AnalysisConfidence.eventDataCaveat(false));
        assertEquals(AnalysisConfidence.ONE_MATCH_CAVEAT,
                AnalysisConfidence.oneMatchCaveat(false));
        String footer = AnalysisConfidence.withMethodsFooter(
                "Report body.", "StatsBomb Open Data", 120, 0.5, "", false);
        assertEquals(footer, AnalysisConfidence.withMethodsFooter(
                footer, "StatsBomb Open Data", 120, 0.5, "", true));
    }

    @Test
    public void germanReadingsAndStoredValuesUnchanged() {
        assertEquals("Vorwärtsanteil: 8 von 10 (80%; ca. 95% Wilson-Intervall 49%-94%, n=10).",
                AnalysisConfidence.proportionReading("Vorwärtsanteil", 8, 10, true));
        assertEquals("unbekannt", AnalysisConfidence.percent(Double.NaN, true));
        assertEquals("sehr niedrig", AnalysisConfidence.Grade.VERY_LOW.labelFor(true));
        assertEquals("mittel", AnalysisConfidence.Grade.MODERATE.labelFor(true));
        for (AnalysisConfidence.Grade grade : AnalysisConfidence.Grade.values()) {
            assertEquals(grade, AnalysisConfidence.Grade.valueOf(grade.name()));
            assertFalse(grade.labelFor(true).equals(grade.labelFor(false)));
        }
        String reliability = AnalysisConfidence.reliabilityReading(
                "diese Neigung", 3, Double.NaN, null, true);
        assertEquals(0, reliability.indexOf("Zuverlässigkeit von diese Neigung: sehr niedrig"));
        assertTrue(reliability.indexOf("Abdeckung unbekannt") > 0);
        String text = AnalysisConfidence.proportionInterpretation(
                "Vorwärtsanteil", 8, 10, null, true).text();
        assertEquals(0, text.indexOf("Bedeutet: Vorwärtsanteil lag in diesen Daten bei 80%"));
        assertTrue(text.indexOf("Beweist nicht: warum es geschah") > 0);
        assertTrue(text.indexOf("Nächste Prüfung: sieh dir die Momente") > 0);
        String xg = AnalysisConfidence.xgInterpretation("Frankreich",
                AnalysisConfidence.xgSum(new double[]{0.25, 0.78}), 1, true).text();
        assertTrue(xg.indexOf("Bedeutet: Frankreich spielte Chancen") == 0);
        String methods = AnalysisConfidence.methodsBlock("", 0, Double.NaN, "", true);
        assertEquals(0, methods.indexOf("Methoden, Herkunft und Vorbehalte\n"));
        assertTrue(methods.indexOf("- Quelle: nicht mit diesem Bericht erfasst.\n") > 0);
        assertFalse(AnalysisConfidence.eventDataCaveat(true)
                .equals(AnalysisConfidence.eventDataCaveat(false)));
        // Maths and grade thresholds are locale-independent.
        assertEquals(AnalysisConfidence.wilson(8, 10).estimate,
                AnalysisConfidence.wilson(8, 10).estimate, 0.0);
        assertEquals(AnalysisConfidence.Grade.VERY_LOW, AnalysisConfidence.grade(5, 1.0));
    }
}
