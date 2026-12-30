package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import android.content.Context;
import android.content.res.Configuration;

import androidx.test.core.app.ApplicationProvider;

import java.util.Locale;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * German MatchLab clips lane (27 Dec 2026): the clips library and
 * clip detail resolve through one german flag from the
 * MatchLabClipsCopy tables, mirrored key for key in
 * strings_match_lab_clips.xml. English mirrors the former literals
 * exactly; German differs for every key; stored phase ids, event
 * types and clip labels are unchanged. The tags/guided/set-piece/
 * practice section bodies are separate surfaces.
 * CHECKED_PERSONAL_USE German, du-form.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MatchLabClipsGermanStringsTest {

    private static Context clipsLocalizedContext(String language) {
        Context base = ApplicationProvider.getApplicationContext();
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(new Locale(language));
        return base.createConfigurationContext(config);
    }

    @Test
    public void germanDiffersForEveryClipsKeyAndTablesMatchResources() throws Exception {
        Context en = clipsLocalizedContext("en");
        Context de = clipsLocalizedContext("de");
        GermanCopyAssert.assertTablesMatch(en, de, "mlcl_", 73,
                MatchLabClipsCopy.EN, MatchLabClipsCopy.DE, MatchLabClipsCopy.RES);
    }

    @Test
    public void englishMirrorsFormerLibraryAndDetailLiterals() {
        assertEquals("Clip removed",
                MatchLabClipsCopy.copy(false, MatchLabClipsCopy.C_REMOVED));
        assertEquals("◆ Clips for this match",
                MatchLabClipsCopy.fmt(false, MatchLabClipsCopy.C_TITLE, "◆"));
        assertEquals("1 clip for this match",
                MatchLabClipsCopy.fmt(false, MatchLabClipsCopy.C_COUNT_ONE, 1));
        assertEquals("4 clips for this match",
                MatchLabClipsCopy.fmt(false, MatchLabClipsCopy.C_COUNT_MANY, 4));
        assertEquals("Search clips by name…",
                MatchLabClipsCopy.copy(false, MatchLabClipsCopy.C_SEARCH_HINT));
        assertEquals("In poss.",
                MatchLabClipsCopy.copy(false, MatchLabClipsCopy.C_PHASE_IN));
        assertEquals("Sort: by minute",
                MatchLabClipsCopy.copy(false, MatchLabClipsCopy.C_SORT_MINUTE));
        assertEquals("No clips match this search. Clear the search or pick another band.",
                MatchLabClipsCopy.copy(false, MatchLabClipsCopy.C_EMPTY_SEARCH));
        assertEquals("1 event logged near this minute.",
                MatchLabClipsCopy.fmt(false, MatchLabClipsCopy.C_NEAR_ONE, 1));
        assertEquals("3 events logged near 63:00.",
                MatchLabClipsCopy.fmt(false, MatchLabClipsCopy.C_OBS_MANY, 3, "63:00"));
        assertEquals("← Clips",
                MatchLabClipsCopy.fmt(false, MatchLabClipsCopy.C_BACK, "←"));
        assertEquals("Open at 63:00",
                MatchLabClipsCopy.fmt(false, MatchLabClipsCopy.C_OPEN_AT, "63:00"));
        assertEquals("★ Saved view — remove",
                MatchLabClipsCopy.fmt(false, MatchLabClipsCopy.C_SAVED_REMOVE, "★"));
        assertEquals("No events logged within 5 minutes of 63'.",
                MatchLabClipsCopy.fmt(false, MatchLabClipsCopy.C_NO_EVENTS_WITHIN_MANY, 5, 63));
        assertEquals("Tags, expanded",
                MatchLabClipsCopy.fmt(false, MatchLabClipsCopy.C_EXPANDED, "Tags"));
        assertEquals("+2 more logged moments",
                MatchLabClipsCopy.fmt(false, MatchLabClipsCopy.C_MORE_MOMENTS_MANY, 2));
    }

    @Test
    public void germanClipsCopyAndStoredValuesUnchanged() {
        assertEquals("◆ Clips zu diesem Spiel",
                MatchLabClipsCopy.fmt(true, MatchLabClipsCopy.C_TITLE, "◆"));
        assertEquals("In Ballbesitz",
                MatchLabClipsCopy.copy(true, MatchLabClipsCopy.C_PHASE_IN));
        assertEquals("Off. Umschalten",
                MatchLabClipsCopy.copy(true, MatchLabClipsCopy.C_PHASE_ATT));
        assertEquals("Standard",
                MatchLabClipsCopy.copy(true, MatchLabClipsCopy.C_PHASE_SET));
        assertEquals("BELEGPROTOKOLL",
                MatchLabClipsCopy.copy(true, MatchLabClipsCopy.C_LEDGER_KICKER));
        assertEquals("Markierte Phase: In Ballbesitz.",
                MatchLabClipsCopy.fmt(true, MatchLabClipsCopy.C_DEC_TAGGED,
                        MatchLabClipsCopy.phaseDisplay(true, "in-possession")));
        assertEquals("Standardroutine entwerfen",
                MatchLabClipsCopy.copy(true, MatchLabClipsCopy.C_SECTION_SETPIECE));
        assertEquals("Diesen Clip löschen",
                MatchLabClipsCopy.copy(true, MatchLabClipsCopy.C_DELETE));
        // Stored phase ids stay canonical; English shows the id as before.
        String[] phases = {"in-possession", "out-of-possession", "attacking-transition",
                "defensive-transition", "set-piece", ""};
        for (String phase : phases) {
            assertEquals(phase, MatchLabClipsCopy.phaseDisplay(false, phase));
            assertEquals(phase, MatchClipStore.validPhase(phase));
        }
        assertFalse(MatchLabClipsCopy.phaseDisplay(true, "set-piece").equals("set-piece"));
        assertEquals("unknown-phase",
                MatchLabClipsCopy.phaseDisplay(true, "unknown-phase"));
    }
}
