package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.res.Configuration;

import androidx.test.core.app.ApplicationProvider;

import java.util.Locale;

import org.json.JSONArray;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * German AnalysisReadout lane (26 Dec 2026): team/period/third labels,
 * the readout notes, the caller labels passed to AnalysisConfidence
 * and the AnalyseHub readout headers resolve through german-flag
 * overloads from the EN/DE tables, mirrored key for key in
 * strings_analysis_readout.xml. English mirrors the former literals
 * exactly; German differs for every key; stored team/period/zone/type
 * values are unchanged.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AnalysisReadoutGermanStringsTest {

    private static Context readoutLocalizedContext(String language) {
        Context base = ApplicationProvider.getApplicationContext();
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(new Locale(language));
        return base.createConfigurationContext(config);
    }

    private static JSONArray readoutFixture() throws Exception {
        return new JSONArray("["
                + "{\"team\":\"us\",\"period\":1,\"zone\":\"Defensive third\",\"type\":\"Turnover\"},"
                + "{\"team\":\"us\",\"period\":1,\"zone\":\"Defensive third\",\"type\":\"Turnover\"},"
                + "{\"team\":\"them\",\"period\":2,\"zone\":\"Attacking third\",\"type\":\"Shot\"},"
                + "{\"period\":0,\"zone\":\"Middle third\"}]");
    }

    @Test
    public void germanDiffersForEveryReadoutKeyAndTablesMatchResources() throws Exception {
        Context en = readoutLocalizedContext("en");
        Context de = readoutLocalizedContext("de");
        GermanCopyAssert.assertTablesMatch(en, de, "ar_", 31,
                AnalysisReadoutCopy.EN, AnalysisReadoutCopy.DE, AnalysisReadoutCopy.RES);
    }

    @Test
    public void englishMirrorsFormerReadoutLiterals() throws Exception {
        assertEquals("Us", AnalysisReadout.teamLabelFor("us", false));
        assertEquals("Opponent", AnalysisReadout.teamLabelFor("opponent", false));
        assertEquals("Unknown team", AnalysisReadout.teamLabelFor(null, false));
        assertEquals("1st half", AnalysisReadout.periodLabelFor(1, false));
        assertEquals("2nd half", AnalysisReadout.periodLabelFor(2, false));
        assertEquals("Unknown period", AnalysisReadout.periodLabelFor(0, false));
        for (int t = 0; t < AnalysisReadout.THIRDS.length; t++) {
            assertEquals(AnalysisReadout.THIRDS[t], AnalysisReadout.thirdLabelFor(t, false));
        }
        AnalysisReadout r = AnalysisReadout.ofFor(readoutFixture(), false);
        assertEquals(java.util.Arrays.asList("Turnover 2", "Shot 1", "Untyped 1"),
                r.breakdown);
        assertEquals(java.util.Arrays.asList(
                "Logged events with no recognised team: 1; with no recognised "
                        + "period: 1. They stay in the total but are never guessed "
                        + "into a team or half.",
                "This reads only the 4 events you logged. A missing event means "
                        + "not logged, not that it did not happen. Each extra event "
                        + "moves these shares, so use them to decide what to watch "
                        + "back, not as a finding.",
                "2 of 2 logged turnovers by us were in our defensive third. One "
                        + "reading to test on video: the ball is being lost where it "
                        + "is hardest to recover. The log cannot show why, or whether "
                        + "the opponent set a trap.",
                "Shots, chances and goals logged: 0 for us, 1 for the opponent. "
                        + "The log does not record shot quality, so equal counts do "
                        + "not mean an equal contest.",
                "2 events in the 1st half and 1 in the 2nd. A gap can reflect "
                        + "when you were logging as much as what happened.",
                AnalysisConfidence.proportionReading(
                        "Our share of logged events", 2, 4, false) + " "
                        + AnalysisConfidence.reliabilityReading(
                                "zone reads from this log", 4, 1.0,
                                "zone recorded for", false),
                AnalysisConfidence.proportionReading(
                        "Our logged turnovers in our defensive third", 2, 2, false)
                        + " " + AnalysisConfidence.shrinkageReading(
                                "Defensive-third turnover share", 2, 2, 1.0 / 3.0, 30,
                                "an equal-thirds prior", false),
                AnalysisConfidence.proportionReading(
                        "Our share of logged shots, chances and goals", 0, 1, false),
                AnalysisConfidence.interpretation(
                        "these counts describe what was logged, with the intervals "
                                + "showing how far a share could move on this sample "
                                + "size alone.",
                        "why anything happened, what the opponent intended, or what "
                                + "the unlogged events would show.",
                        "watch back the moments behind the biggest count, then log "
                                + "the same way next match and compare like with like.",
                        false).textFor(false)),
                r.notes);
    }

    @Test
    public void germanReadoutAndStoredValuesUnchanged() throws Exception {
        assertEquals("Wir", AnalysisReadout.teamLabelFor("us", true));
        assertEquals("Gegner", AnalysisReadout.teamLabelFor("them", true));
        assertEquals("1. Halbzeit", AnalysisReadout.periodLabelFor(1, true));
        assertEquals("Abwehrdrittel", AnalysisReadout.thirdLabelFor(0, true));
        assertEquals("Angriffsdrittel", AnalysisReadout.thirdLabelFor(2, true));
        // Canonical stored zone names never localise.
        assertEquals("Defensive third", AnalysisReadout.THIRDS[0]);
        assertEquals(0, AnalysisReadout.thirdIndex("Defensive third"));
        assertEquals(-1, AnalysisReadout.thirdIndex("Abwehrdrittel"));
        AnalysisReadout en = AnalysisReadout.ofFor(readoutFixture(), false);
        AnalysisReadout de = AnalysisReadout.ofFor(readoutFixture(), true);
        assertEquals(en.total, de.total);
        assertEquals(en.us, de.us);
        assertEquals(en.them, de.them);
        assertEquals(en.unknownTeam, de.unknownTeam);
        assertEquals(en.firstHalf, de.firstHalf);
        assertEquals(en.secondHalf, de.secondHalf);
        assertEquals(java.util.Arrays.asList("Turnover 2", "Shot 1", "Ohne Typ 1"),
                de.breakdown);
        assertEquals(en.notes.size(), de.notes.size());
        for (int i = 0; i < en.notes.size(); i++) {
            assertFalse("note " + i + " still English",
                    de.notes.get(i).equals(en.notes.get(i)));
        }
        assertEquals(AnalysisReadoutCopy.readoutFmt(true,
                        AnalysisReadoutCopy.C_NOTE_LOGGED_MANY, 4),
                de.notes.get(1));
        assertEquals(AnalysisConfidence.proportionReading(
                        AnalysisReadoutCopy.readoutCopy(true,
                                AnalysisReadoutCopy.C_SHARE_EVENTS), 2, 4, true)
                        + " " + AnalysisConfidence.reliabilityReading(
                                AnalysisReadoutCopy.readoutCopy(true,
                                        AnalysisReadoutCopy.C_RELIABILITY_WHAT),
                                4, 1.0, AnalysisReadoutCopy.readoutCopy(true,
                                        AnalysisReadoutCopy.C_COVERAGE_LABEL), true),
                de.notes.get(5));
    }
}
