package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;

import android.content.Context;
import android.content.res.Configuration;

import androidx.test.core.app.ApplicationProvider;

import java.util.Locale;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * German MatchLab desk lane (27 Dec 2026): the your-match desk
 * chrome, figures, reads chrome and work-from-the-read card
 * (practice tasks, archive form) resolve through one german flag
 * from the MatchLabDeskCopy tables, mirrored key for key in
 * strings_match_lab_desk.xml. English mirrors the former literals
 * exactly; German differs for every key; stored read keys, lab
 * kinds and portfolio title/check are unchanged.
 * CHECKED_PERSONAL_USE German, du-form.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MatchLabDeskGermanStringsTest {

    private static Context deskLocalizedContext(String language) {
        Context base = ApplicationProvider.getApplicationContext();
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(new Locale(language));
        return base.createConfigurationContext(config);
    }

    @Test
    public void germanDiffersForEveryDeskKeyAndTablesMatchResources() throws Exception {
        Context en = deskLocalizedContext("en");
        Context de = deskLocalizedContext("de");
        GermanCopyAssert.assertTablesMatch(en, de, "mld_", 65,
                MatchLabDeskCopy.EN, MatchLabDeskCopy.DE, MatchLabDeskCopy.RES);
    }

    @Test
    public void englishMirrorsFormerDeskLiterals() {
        assertEquals("STUDY · YOUR MATCH",
                MatchLabDeskCopy.copy(false, MatchLabDeskCopy.C_DESK_KICKER));
        assertEquals("Your match",
                MatchLabDeskCopy.copy(false, MatchLabDeskCopy.C_DESK_TITLE));
        assertEquals("No match events yet",
                MatchLabDeskCopy.copy(false, MatchLabDeskCopy.C_EMPTY_TITLE));
        assertEquals("Log events on the touchline first. The data read and the clip list "
                        + "both work from that log, so there is nothing honest to show "
                        + "before it exists.",
                MatchLabDeskCopy.copy(false, MatchLabDeskCopy.C_EMPTY_BODY));
        assertEquals("↩ Session",
                MatchLabDeskCopy.fmt(false, MatchLabDeskCopy.C_SESSION_BACK, "↩"));
        assertEquals("Study, current",
                MatchLabDeskCopy.fmt(false, MatchLabDeskCopy.C_JOURNEY_CURRENT, "Study"));
        assertEquals("＋ Add a clip from this device",
                MatchLabDeskCopy.fmt(false, MatchLabDeskCopy.C_STAGE_ADD_CLIP, "＋"));
        assertEquals("◎ Shots",
                MatchLabDeskCopy.fmt(false, MatchLabDeskCopy.C_LAYER_SHOTS, "◎"));
        assertEquals("▨ where your log lived — darker is more of the match.",
                MatchLabDeskCopy.fmt(false, MatchLabDeskCopy.C_CAPTION_HEAT, "▨"));
        assertEquals("◎ your events · ● your moments · placed by third, not exact spot.",
                MatchLabDeskCopy.fmt(false, MatchLabDeskCopy.C_CAPTION_EVENTS, "◎", "●"));
        assertEquals("● Ours",
                MatchLabDeskCopy.fmt(false, MatchLabDeskCopy.C_FIG_OURS, "●"));
        assertEquals("DEFENCE · OURS 3 · THEIRS 5",
                MatchLabDeskCopy.fmt(false, MatchLabDeskCopy.C_THIRD_BAR, "DEFENCE", 3, 5));
        assertEquals("1 named.",
                MatchLabDeskCopy.fmt(false, MatchLabDeskCopy.C_PLAYERS_NAMED_ONE, 1));
        assertEquals("4 named.",
                MatchLabDeskCopy.fmt(false, MatchLabDeskCopy.C_PLAYERS_NAMED_MANY, 4));
        assertEquals("Check it worked: The log holds 30 events with minutes.",
                MatchLabDeskCopy.fmt(false, MatchLabDeskCopy.C_WORK_CHECK,
                        "The log holds 30 events with minutes."));
    }

    @Test
    public void englishPracticeTasksMirrorFormerLiterals() {
        MatchReportPractice.Task band = MatchReportPractice.taskFor(
                new MatchDataReport.Read("band-swing", "?", 3, 2), false);
        assertEquals("Log the quiet spell", band.title);
        assertEquals("Next match, log every event in the 45–60 band — the band your log "
                        + "went quiet in (2 events). Note the minute on each one, so the "
                        + "band can be read at all.",
                band.instruction);
        assertEquals("The 45–60 band holds at least as many events as the busiest band did.",
                band.check);
        MatchReportPractice.Task one = MatchReportPractice.taskFor(
                new MatchDataReport.Read("no-minute", "?", -1, 1), false);
        assertEquals("Put minutes on the log", one.title);
        assertEquals("1 event has no minute, so they sit outside the band spread. Go back "
                        + "through the log and add the minute to each one — even an "
                        + "approximate minute is better than none.",
                one.instruction);
        assertEquals("No event in the log is missing a minute.", one.check);
        MatchReportPractice.Task many = MatchReportPractice.taskFor(
                new MatchDataReport.Read("no-minute", "?", -1, 3), false);
        assertEquals("3 events have no minute, so they sit outside the band spread. Go back "
                        + "through the log and add the minute to each one — even an "
                        + "approximate minute is better than none.",
                many.instruction);
        MatchReportPractice.Task thin = MatchReportPractice.taskFor(
                new MatchDataReport.Read("thin-log", "?", -1, 20), false);
        assertEquals("Log to 30 events", thin.title);
        assertEquals("Only 20 events are logged — about 30 would give a steadier picture. "
                        + "Next match, keep logging until the count reaches 30, minutes "
                        + "included.",
                thin.instruction);
        assertEquals("The log holds 30 events with minutes.", thin.check);
        assertNull(MatchReportPractice.taskFor(
                new MatchDataReport.Read("empty-log", "?", -1, 0), true));
    }

    @Test
    public void germanDeskCopyAndStoredValuesUnchanged() {
        assertEquals("SPIELSTUDIE · DEIN SPIEL",
                MatchLabDeskCopy.copy(true, MatchLabDeskCopy.C_DESK_KICKER));
        assertEquals("Dein Spiel",
                MatchLabDeskCopy.copy(true, MatchLabDeskCopy.C_DESK_TITLE));
        assertEquals("Was das Protokoll aufwirft",
                MatchLabDeskCopy.copy(true, MatchLabDeskCopy.C_READS_TITLE));
        assertEquals("ABWEHR · UNSERE 3 · IHRE 5",
                MatchLabDeskCopy.fmt(true, MatchLabDeskCopy.C_THIRD_BAR, "ABWEHR", 3, 5));
        String[] keys = {"band-swing", "no-minute", "type-asymmetry", "zone-cluster",
                "thin-log"};
        for (String key : keys) {
            MatchDataReport.Read read = new MatchDataReport.Read(key, "?", 3, 2);
            MatchReportPractice.Task en = MatchReportPractice.taskFor(read, false);
            MatchReportPractice.Task de = MatchReportPractice.taskFor(read, true);
            assertEquals(key + " lab kind", en.labKind, de.labKind);
            assertFalse(key + " title still English", de.title.equals(en.title));
            assertFalse(key + " instruction still English",
                    de.instruction.equals(en.instruction));
            assertFalse(key + " check still English", de.check.equals(en.check));
            // The no-arg form stays the canonical stored English.
            assertEquals(en.title, MatchReportPractice.taskFor(read).title);
            assertEquals(en.check, MatchReportPractice.taskFor(read).check);
        }
        MatchReportPractice.Task bandDe = MatchReportPractice.taskFor(
                new MatchDataReport.Read("band-swing", "?", 3, 2), true);
        assertEquals("Erfasse die ruhige Phase", bandDe.title);
        assertEquals("Nächstes Spiel: Erfasse jedes Ereignis im Zeitfenster 45–60 — dem "
                        + "Zeitfenster, in dem dein Protokoll ruhig wurde (2 Ereignisse). "
                        + "Notiere bei jedem die Minute, damit das Zeitfenster überhaupt "
                        + "gelesen werden kann.",
                bandDe.instruction);
    }
}
