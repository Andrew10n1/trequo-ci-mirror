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
 * German analyse-home lane (26 Dec 2026): every user-visible literal owned
 * by AnalyseHomeScreen resolves from strings_analyse_home.xml. English
 * mirrors the former inline homeCopy strings exactly (routes, tags and
 * behaviour unchanged); German is the former inline German verbatim and
 * differs for every key. AnalyseJourney copy, model coverage/honesty
 * lines and catalogue row data are separate surfaces.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AnalyseHomeGermanStringsTest {

    private static Context localized(String language) {
        Context base = ApplicationProvider.getApplicationContext();
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(new Locale(language));
        return base.createConfigurationContext(config);
    }

    @Test
    public void englishMirrorsFormerLiterals() {
        Context en = localized("en");
        assertEquals("1 · Ask one question", en.getString(R.string.ah_question_kicker));
        assertEquals("2 · Pick a match", en.getString(R.string.ah_pick_kicker));
        assertEquals("Each result says what it has.", en.getString(R.string.ah_each_result));
        assertEquals("Search", en.getString(R.string.ah_search));
        assertEquals("Filters  ›", en.getString(R.string.ah_filters_closed));
        assertEquals("Showing 4 of 60 matches to open",
                en.getResources().getQuantityString(R.plurals.ah_showing_home, 60, 4, 60));
        assertEquals("60 catalogue matches loaded. ",
                en.getResources().getQuantityString(R.plurals.ah_catalogue_loaded, 60, 60));
        assertEquals(" Auto-refreshes on open/search when stale. ",
                en.getString(R.string.ah_auto_refresh));
        assertEquals("Deleted 3 cached catalogue feeds (incl. API-Football catalogue "
                        + "cache and Euro/UCL archive feeds) and cached index rows. "
                        + "Imported matches stay.",
                en.getResources().getQuantityString(R.plurals.ah_deleted_cached, 3, 3));
        assertEquals("Show next 60 of 120 matches",
                en.getResources().getQuantityString(R.plurals.ah_show_next, 120, 60, 120));
        assertEquals("Open Arsenal v Chelsea",
                en.getString(R.string.ah_open_match, "Arsenal v Chelsea"));
        assertEquals("Offline, no cached catalogues. Demo, saved and imported clips "
                        + "still work.",
                en.getString(R.string.ah_offline));
    }

    @Test
    public void germanDiffersForEveryAnalyseHomeKey() throws Exception {
        Context en = localized("en");
        Context de = localized("de");
        int checked = GermanCopyAssert.countKeys(en, de, "ah_");
        assertTrue("expected the full key set, checked " + checked,
                checked >= 68);
        // Former inline German, verbatim.
        assertEquals("2 · Spiel wählen", de.getString(R.string.ah_pick_kicker));
        assertEquals("Kataloge jetzt aktualisieren", de.getString(R.string.ah_refresh_now));
        assertEquals("4 von 60 Spielen zum Öffnen",
                de.getResources().getQuantityString(R.plurals.ah_showing_home, 60, 4, 60));
    }
}
