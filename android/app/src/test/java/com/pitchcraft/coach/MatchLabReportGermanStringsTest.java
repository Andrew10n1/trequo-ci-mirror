package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.res.Configuration;

import androidx.test.core.app.ApplicationProvider;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * German MatchLabReport lane (26 Dec 2026): the lab report and its
 * embeds (MatchClipStore.line, PracticalPortfolio.labLine/dateText,
 * ClipGuided prompts and challenges) resolve through german-flag
 * overloads from the EN/DE tables, mirrored key for key in
 * strings_match_lab_report.xml. English mirrors the former literals
 * exactly; German differs for every key except the "Clips"/"Quiz: "
 * loanwords and the punctuation-only routine-reason template;
 * stored phase/event ids, routine values, labels, answers and lab
 * kinds/titles are unchanged.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MatchLabReportGermanStringsTest {

    private static Context localizedContext(String language) {
        Context base = ApplicationProvider.getApplicationContext();
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(new Locale(language));
        return base.createConfigurationContext(config);
    }

    @Test
    public void germanTablesMatchResourcesKeyForKey() throws Exception {
        Context en = localizedContext("en");
        Context de = localizedContext("de");
        GermanCopyAssert.assertTablesMatch(en, de, "mlr_", 58,
                MatchLabReportCopy.EN, MatchLabReportCopy.DE, MatchLabReportCopy.RES, "mlr_clips", "mlr_kind_quiz", "mlr_routine_reason");
    }

    @Test
    public void emptyReportIsExactInEnglishAndGerman() {
        assertEquals("Match lab report\n================\n\n"
                        + "Live data\n---------\n"
                        + "No events are logged yet, so there is nothing to read.\n\n"
                        + "Clips\n-----\nNo clips recorded.\n\n"
                        + "Recorded practice\n-----------------\n"
                        + "Nothing recorded yet. Practice from a clip is recorded in the "
                        + "portfolio only when you finish it.\n\n"
                        + "These are questions the log raises and work you recorded, not "
                        + "findings. The app does not infer causes or grade the performance.\n",
                MatchLabReport.build(null, null, null, false));
        assertEquals("Spiel-Laborbericht\n================\n\n"
                        + "Live-Daten\n---------\n"
                        + "Noch sind keine Ereignisse erfasst, daher gibt es nichts zu lesen.\n\n"
                        + "Clips\n-----\nKeine Clips aufgezeichnet.\n\n"
                        + "Aufgezeichnete Praxis\n-----------------\n"
                        + "Noch nichts aufgezeichnet. Praxis aus einem Clip wird erst im "
                        + "Portfolio aufgezeichnet, wenn du sie abschließt.\n\n"
                        + "Das sind Fragen, die das Protokoll aufwirft, und Arbeit, die du "
                        + "aufgezeichnet hast, keine Befunde. Die App leitet keine Ursachen "
                        + "ab und bewertet die Leistung nicht.\n",
                MatchLabReport.build(null, null, null, true));
    }

    @Test
    public void clipAndLabLinesAreExactAndStoredValuesStayRaw() {
        MatchClipStore.Clip clip = new MatchClipStore.Clip();
        clip.label = "Press clip";
        clip.minute = 63;
        clip.phase = "set-piece";
        clip.eventId = "statsbomb:8658:677";
        clip.startMs = 12_000;
        clip.endMs = 48_000;
        clip.guidedAnswer = "They pressed the trigger.";
        clip.selfMark = 3;
        clip.routineDelivery = "inswinger";
        clip.routineTarget = "near post";
        clip.routineLogic = "block the keeper";
        clip.routineVerdict = "worked";
        clip.routineReason = "first contact won";
        PracticalPortfolio.LabEntry entry = new PracticalPortfolio.LabEntry();
        entry.kind = PracticalPortfolio.LabEntry.KIND_DRILL;
        entry.title = "Third-man run";
        entry.detail = "Ran it twice";
        entry.at = 0;

        String[] en = MatchLabReport.build(null, Arrays.asList(clip),
                Arrays.asList(entry), false).split("\n", -1);
        assertEquals("· Press clip · 63:00 · set-piece · event statsbomb:8658:677"
                + " · in 12s, out 48s", en[9]);
        assertEquals("  Guided — Solutions — What are your options from here? "
                + "Which one do you take, and why?", en[10]);
        assertEquals("  Answer — They pressed the trigger.", en[11]);
        assertEquals("  Self-mark — 3 of 4 evaluate lines seen.", en[12]);
        assertEquals("  Set-piece routine — delivery: inswinger, target: near post, "
                + "logic: block the keeper", en[13]);
        assertEquals("  Routine verdict — worked: first contact won", en[14]);
        assertEquals("· date not recorded · Drill: Third-man run — Ran it twice", en[18]);

        String[] de = MatchLabReport.build(null, Arrays.asList(clip),
                Arrays.asList(entry), true).split("\n", -1);
        assertEquals("· Press clip · 63:00 · set-piece · Ereignis statsbomb:8658:677"
                + " · Einstieg 12s, Ausstieg 48s", de[9]);
        assertEquals("  Geführt — Lösungen — Welche Optionen hast du von hier? "
                + "Welche nimmst du, und warum?", de[10]);
        assertEquals("  Antwort — They pressed the trigger.", de[11]);
        assertEquals("  Selbstbewertung — 3 von 4 Bewertungszeilen gesehen.", de[12]);
        assertEquals("  Standardsituation-Routine — Ausführung: inswinger, Ziel: near post, "
                + "Logik: block the keeper", de[13]);
        assertEquals("  Routine-Urteil — worked: first contact won", de[14]);
        assertEquals("· Datum nicht erfasst · Übung: Third-man run — Ran it twice", de[18]);
        assertEquals(en.length, de.length);
    }

    @Test
    public void guidedChallengesAndDatesLocaliseWithoutTouchingStoredValues() {
        assertEquals("Structures — Which shape are you in? What does each unit do "
                        + "when the ball moves?",
                ClipGuided.guidedQuestion("", false));
        assertEquals("Strukturen — In welcher Form stehst du? Was tut jede Einheit, "
                        + "wenn sich der Ball bewegt?",
                ClipGuided.guidedQuestion("", true));
        ClipGuided.Challenge en = ClipGuided.challengeFor("Press won", false);
        ClipGuided.Challenge de = ClipGuided.challengeFor("Press won", true);
        assertEquals("ch1", de.id);
        assertEquals("The bypassed press", en.title);
        assertEquals("Das überspielte Pressing", de.title);
        assertEquals(4, de.evaluate.length);
        assertEquals("Nenne den Auslöser — was lud zum Pressing ein.", de.evaluate[0]);
        assertEquals("date not recorded", PracticalPortfolio.dateText(0, false));
        assertEquals("Datum nicht erfasst", PracticalPortfolio.dateText(0, true));
        MatchClipStore.Clip untitled = new MatchClipStore.Clip();
        assertEquals("Untitled clip · Start of the clip", MatchClipStore.line(untitled, false));
        assertEquals("Clip ohne Titel · Anfang des Clips", MatchClipStore.line(untitled, true));
    }
}
