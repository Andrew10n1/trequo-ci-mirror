package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.res.Configuration;

import androidx.test.core.app.ApplicationProvider;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * German MatchDataReport lane (26 Dec 2026): the caution, the
 * structured reads and their caller labels into AnalysisConfidence,
 * the vs-last-match delta, the export text and the third names
 * resolve through german-flag overloads from the EN/DE tables,
 * mirrored key for key in strings_match_data_report.xml. English
 * mirrors the former literals exactly; German differs for every
 * key; stored read keys, event types, teams and zones are unchanged.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MatchDataReportGermanStringsTest {

    private static Context reportLocalizedContext(String language) {
        Context base = ApplicationProvider.getApplicationContext();
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(new Locale(language));
        return base.createConfigurationContext(config);
    }

    private static MatchDataReport reportFixture() {
        List<MatchDataReport.Event> events = new ArrayList<>();
        events.add(new MatchDataReport.Event("goal", "us", "attacking third", 20, 0.50));
        events.add(new MatchDataReport.Event("shot", "us", "attacking third", 0, 0));
        events.add(new MatchDataReport.Event("press", "them", "middle third", 70));
        events.add(new MatchDataReport.Event("press", "them", "middle third", 75));
        return MatchDataReport.of(events);
    }

    private static MatchDataReport.Read readByKey(List<MatchDataReport.Read> reads, String key) {
        for (MatchDataReport.Read read : reads) {
            if (key.equals(read.key)) return read;
        }
        throw new AssertionError("missing read " + key);
    }

    @Test
    public void germanDiffersForEveryReportKeyAndTablesMatchResources() throws Exception {
        Context en = reportLocalizedContext("en");
        Context de = reportLocalizedContext("de");
        GermanCopyAssert.assertTablesMatch(en, de, "mdr_", 34,
                MatchDataReportCopy.EN, MatchDataReportCopy.DE, MatchDataReportCopy.RES);
    }

    @Test
    public void englishMirrorsFormerReportLiterals() {
        MatchDataReport report = reportFixture();
        assertEquals("Only 4 events are logged. About 30 would give a steadier picture, "
                        + "so treat every line below as a question to check.",
                report.caution(false));
        assertEquals("Only 1 event is logged. About 30 would give a steadier picture, "
                        + "so treat every line below as a question to check.",
                MatchDataReport.of(Arrays.asList(
                        new MatchDataReport.Event("press", "us", "middle", 5))).caution(false));
        assertEquals("No events are logged yet, so there is nothing to read.",
                MatchDataReport.of(null).structuredReads(false).get(0).text);
        assertEquals("empty-log",
                MatchDataReport.of(null).structuredReads(false).get(0).key);
        List<MatchDataReport.Read> reads = report.structuredReads(false);
        assertEquals("1 event has no minute recorded, so it sits outside the band spread. "
                        + "Adding minutes makes the spread readable.",
                readByKey(reads, "no-minute").text);
        assertEquals("Most of your events are \u201cgoal\u201d (1), most of theirs are "
                        + "\u201cpress\u201d (2). Are you logging both sides the same way?",
                readByKey(reads, "type-asymmetry").text);
        assertEquals("Expected goals (StatsBomb provider xG, not a model): you 0.50, "
                        + "them 0.00 \u2014 first half you 0.50 / them 0.00, second half "
                        + "you 0.00 / them 0.00. Does the clip agree with the figure?",
                readByKey(reads, "xg-split").text);
        assertEquals(report.xgUncertainty("us").reading("Your xG", false) + " "
                        + report.xgUncertainty("them").reading("Their xG", false) + " "
                        + report.xgCalibration().reading(
                                "Provider xG calibration on these shots", false)
                        + " 1 shot carries no provider xG and is outside both totals "
                        + "and ranges.",
                readByKey(reads, "xg-uncertainty").text);
        assertEquals("Your events cluster in the attacking third (2 of 2). "
                        + AnalysisConfidence.proportionReading(
                                "Share of your zoned events in the attacking third", 2, 2, false)
                        + " " + AnalysisConfidence.shrinkageReading(
                                "Share in the attacking third", 2, 2, 1.0 / 3.0,
                                MatchDataReport.STEADY_LOG, "an equal-thirds prior", false)
                        + " Is that where the game was played, or where you tend to watch?",
                readByKey(reads, "zone-cluster").text);
        assertEquals(AnalysisConfidence.reliabilityReading(
                        "this report", 4, 0.75, "minute and zone recorded for", false),
                report.confidenceLine(false));
        // Fixture goal is minute 20 (band 1); the minute-0 shot has no
        // minute, so band 0 is empty and its line is null.
        assertEquals("15\u201330 min \u00b7 1 \u00b7 0", report.bandLine(1, false));
        assertEquals("Defensive third", MatchDataReport.thirdName(0, false));
        assertEquals("Middle third", MatchDataReport.thirdName(1, false));
        assertEquals("Attacking third", MatchDataReport.thirdName(2, false));
        assertEquals("Defensive third", MatchDataReport.zoneFromX(10));
        String[] export = report.exportText(false).split("\n", -1);
        assertEquals("Match data report", export[0]);
        assertEquals("=================", export[1]);
        assertEquals("4 events \u00b7 2 ours \u00b7 2 theirs.", export[3]);
    }

    @Test
    public void germanReportCopyAndStoredValuesUnchanged() {
        MatchDataReport report = reportFixture();
        List<MatchDataReport.Read> en = report.structuredReads(false);
        List<MatchDataReport.Read> de = report.structuredReads(true);
        assertEquals(en.size(), de.size());
        for (int i = 0; i < en.size(); i++) {
            assertEquals(en.get(i).key, de.get(i).key);
            assertEquals(en.get(i).band, de.get(i).band);
            assertEquals(en.get(i).count, de.get(i).count);
            assertFalse("read " + en.get(i).key + " still English",
                    de.get(i).text.equals(en.get(i).text));
        }
        assertEquals("Nur 4 Ereignisse sind erfasst. Etwa 30 würden ein stabileres Bild "
                        + "geben, behandle daher jede Zeile unten als zu prüfende Frage.",
                report.caution(true));
        assertEquals("Noch sind keine Ereignisse erfasst, daher gibt es nichts zu lesen.",
                MatchDataReport.of(null).structuredReads(true).get(0).text);
        assertEquals("1 Ereignis hat keine erfasste Minute und liegt daher außerhalb der "
                        + "Abschnittsverteilung. Minuten zu ergänzen macht die Verteilung "
                        + "lesbar.",
                readByKey(de, "no-minute").text);
        assertEquals("Die meisten deiner Ereignisse sind \u201egoal\u201c (1), die meisten "
                        + "ihrer sind \u201epress\u201c (2). Erfasst du beide Seiten auf "
                        + "dieselbe Weise?",
                readByKey(de, "type-asymmetry").text);
        assertEquals("Erwartete Tore (StatsBomb-Anbieter-xG, kein Modell): du 0.50, "
                        + "sie 0.00 \u2014 erste Halbzeit du 0.50 / sie 0.00, zweite "
                        + "Halbzeit du 0.00 / sie 0.00. Stimmt der Clip mit der Zahl "
                        + "überein?",
                readByKey(de, "xg-split").text);
        assertEquals(report.xgUncertainty("us").reading("Dein xG", true) + " "
                        + report.xgUncertainty("them").reading("Ihr xG", true) + " "
                        + report.xgCalibration().reading(
                                "Anbieter-xG-Kalibrierung an diesen Schüssen", true)
                        + " 1 Schuss trägt kein Anbieter-xG und liegt außerhalb beider "
                        + "Summen und Bereiche.",
                readByKey(de, "xg-uncertainty").text);
        assertEquals(AnalysisConfidence.reliabilityReading(
                        "diesem Bericht", 4, 0.75, "Minute und Zone erfasst für", true),
                report.confidenceLine(true));
        assertEquals("15\u201330 Min. \u00b7 1 \u00b7 0", report.bandLine(1, true));
        assertEquals("Abwehrdrittel", MatchDataReport.thirdName(0, true));
        assertEquals("Mitteldrittel", MatchDataReport.thirdName(1, true));
        assertEquals("Angriffsdrittel", MatchDataReport.thirdName(2, true));
        assertEquals("goal", report.topType("us"));
        assertEquals("press", report.topType("them"));
        assertEquals(2, report.usTotal);
        assertEquals(2, report.themTotal);
        String[] export = report.exportText(true).split("\n", -1);
        assertEquals("Spieldatenbericht", export[0]);
        assertEquals("4 Ereignisse \u00b7 2 unsere \u00b7 2 ihre.", export[3]);
    }

    @Test
    public void previousMatchDeltaLocalisesAndKeepsCounts() {
        MatchDataReport report = reportFixture();
        MatchHistoryStore.Summary prev = new MatchHistoryStore.Summary();
        prev.shotsUs = 2;
        prev.goalsUs = 0;
        prev.xgUs = 0.25;
        assertEquals("vs last match (vs unnamed, undated): shots you 2 \u2192 2 (0); "
                        + "xG you 0.25 \u2192 0.50 (+0.25); goals you 0 \u2192 1 (+1). "
                        + "Same metric, different day \u2014 what changed in the game, not "
                        + "just the numbers? Two single matches: a difference this size can "
                        + "be ordinary match-to-match variance, so the next check is the "
                        + "same metric over more matches, not a verdict on either day.",
                report.previousMatchRead(prev, false));
        assertEquals("gegen das letzte Spiel (gegen ohne Namen, ohne Datum): Schüsse du "
                        + "2 \u2192 2 (0); xG du 0.25 \u2192 0.50 (+0.25); Tore du 0 "
                        + "\u2192 1 (+1). Dieselbe Kennzahl, ein anderer Tag \u2014 was "
                        + "änderte sich im Spiel, nicht nur in den Zahlen? Zwei einzelne "
                        + "Spiele: Ein Unterschied dieser Größe kann gewöhnliche Varianz von "
                        + "Spiel zu Spiel sein, die nächste Prüfung ist daher dieselbe "
                        + "Kennzahl über mehr Spiele, kein Urteil über einen der beiden Tage.",
                report.previousMatchRead(prev, true));
        assertEquals("", report.previousMatchRead(null, true));
        assertEquals(report.reads(false).size() + 1, report.reads(prev, false).size());
        assertEquals(report.reads(true).size() + 1, report.reads(prev, true).size());
    }
}
