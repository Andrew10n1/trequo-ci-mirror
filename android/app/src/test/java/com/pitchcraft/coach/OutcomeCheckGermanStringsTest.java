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
 * German OutcomeCheck lane (26 Dec 2026): metric labels/definitions,
 * the check line, judge notes and the MatchLab "Tested next time"
 * fold resolve through german-flag overloads from the EN/DE tables,
 * mirrored key for key in strings_outcome_check.xml. English mirrors
 * the former literals exactly; German differs for every key; stored
 * values (metric/status names, team names, canonical EN judge note,
 * thresholds) are unchanged.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class OutcomeCheckGermanStringsTest {

    private static Context outcomeLocalizedContext(String language) {
        Context base = ApplicationProvider.getApplicationContext();
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(new Locale(language));
        return base.createConfigurationContext(config);
    }

    private static OutcomeCheck.Check outcomeCheckFixture(OutcomeCheck.Status status,
                                                          Double observed, String note) {
        return new OutcomeCheck.Check("oc-1-0", 1000L, "matchlab", "We shoot more",
                "France", OutcomeCheck.Metric.SHOTS, 5, true, 0, 8658L,
                status, observed, 42L, 2000L, note);
    }

    @Test
    public void germanDiffersForEveryOutcomeKeyAndTablesMatchResources() throws Exception {
        Context en = outcomeLocalizedContext("en");
        Context de = outcomeLocalizedContext("de");
        GermanCopyAssert.assertTablesMatch(en, de, "oc_", 48,
                OutcomeCheckCopy.EN, OutcomeCheckCopy.DE, OutcomeCheckCopy.RES);
    }

    @Test
    public void englishMirrorsFormerOutcomeLiterals() {
        assertEquals("Final-third ball wins",
                OutcomeCheck.Metric.FINAL_THIRD_WINS.metricLabelFor(false));
        assertEquals("Ball Recovery + Interception, x \u2265 80",
                OutcomeCheck.Metric.FINAL_THIRD_WINS.metricDefinitionFor(false));
        assertEquals("Team xG", OutcomeCheck.Metric.TEAM_XG.metricLabelFor(false));
        for (OutcomeCheck.Metric metric : OutcomeCheck.Metric.values()) {
            assertEquals(metric.label, metric.metricLabelFor(false));
            assertEquals(metric.definition, metric.metricDefinitionFor(false));
            assertEquals(metric.label.toLowerCase(Locale.ROOT),
                    metric.metricLineLabelFor(false));
        }
        assertEquals("\u201cWe shoot more\u201d \u2014 France, at least 5 shots. "
                        + "Not tested yet \u2014 import the next match, then check.",
                OutcomeCheck.lineFor(
                        outcomeCheckFixture(OutcomeCheck.Status.PENDING, null, ""), false));
        assertEquals("\u201cWe shoot more\u201d \u2014 France, at least 5 shots. "
                        + "Confirmed: 7 happened.",
                OutcomeCheck.lineFor(
                        outcomeCheckFixture(OutcomeCheck.Status.CONFIRMED, 7.0, ""), false));
        assertEquals("\u201cWe shoot more\u201d \u2014 France, at least 5 shots. "
                        + "Did not happen: 3.",
                OutcomeCheck.lineFor(
                        outcomeCheckFixture(OutcomeCheck.Status.REFUTED, 3.0, ""), false));
        String note = OutcomeCheckCopy.outcomeCopy(false,
                OutcomeCheckCopy.C_NOTE_UNCOMPUTABLE);
        assertEquals("The metric could not be computed from this match.", note);
        assertEquals("\u201cWe shoot more\u201d \u2014 France, at least 5 shots. "
                        + "Could not be checked. " + note,
                OutcomeCheck.lineFor(
                        outcomeCheckFixture(OutcomeCheck.Status.UNCHECKABLE, null, note), false));
        assertEquals("Shots", OutcomeCheck.metricLabelsFor(false)[4]);
    }

    @Test
    public void germanOutcomeLineAndStoredValuesUnchanged() {
        assertEquals("Ballgewinne im letzten Drittel",
                OutcomeCheck.Metric.FINAL_THIRD_WINS.metricLabelFor(true));
        assertEquals("Schüsse", OutcomeCheck.metricLabelsFor(true)[4]);
        for (OutcomeCheck.Metric metric : OutcomeCheck.Metric.values()) {
            assertEquals(metric, OutcomeCheck.Metric.valueOf(metric.name()));
            assertFalse(metric.metricLabelFor(true).equals(metric.metricLabelFor(false)));
            assertFalse(metric.metricDefinitionFor(true)
                    .equals(metric.metricDefinitionFor(false)));
        }
        for (OutcomeCheck.Status status : OutcomeCheck.Status.values()) {
            assertEquals(status, OutcomeCheck.Status.valueOf(status.name()));
        }
        assertEquals("\u201eWe shoot more\u201c \u2014 France, mindestens 5 Schüsse. "
                        + "Noch nicht getestet \u2014 importiere das nächste Spiel "
                        + "und prüfe dann.",
                OutcomeCheck.lineFor(
                        outcomeCheckFixture(OutcomeCheck.Status.PENDING, null, ""), true));
        assertEquals("\u201eWe shoot more\u201c \u2014 France, mindestens 5 Schüsse. "
                        + "Bestätigt: 7 eingetreten.",
                OutcomeCheck.lineFor(
                        outcomeCheckFixture(OutcomeCheck.Status.CONFIRMED, 7.0, ""), true));
        // Stored note stays canonical EN; only the display maps to German.
        String storedNote = OutcomeCheckCopy.outcomeCopy(false,
                OutcomeCheckCopy.C_NOTE_XT_UNFITTED);
        assertTrue(storedNote.indexOf("too few") > 0);
        String germanLine = OutcomeCheck.lineFor(
                outcomeCheckFixture(OutcomeCheck.Status.UNCHECKABLE, null, storedNote), true);
        assertTrue(germanLine.indexOf("Konnte nicht geprüft werden.") > 0);
        assertTrue(germanLine.indexOf("zu wenige verortete Aktionen") > 0);
        assertEquals("foreign note", OutcomeCheck.noteForDisplay("foreign note", true));
        assertEquals(storedNote, OutcomeCheck.noteForDisplay(storedNote, false));
    }
}
