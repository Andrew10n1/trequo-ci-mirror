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
 * German match-search lane (26 Dec 2026): every user-visible literal owned
 * by MatchSearchActivity resolves from strings_match_search.xml. English
 * mirrors the former hardcoded strings exactly (routes, tags and behaviour
 * unchanged); German differs for every key. Model constants, ResourceHub
 * labels and catalogue/fixture row data are separate surfaces.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MatchSearchGermanStringsTest {

    private static Context localized(String language) {
        Context base = ApplicationProvider.getApplicationContext();
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(new Locale(language));
        return base.createConfigurationContext(config);
    }

    @Test
    public void englishMirrorsFormerLiterals() {
        Context en = localized("en");
        assertEquals("ANALYSE · SEARCH FOR A MATCH", en.getString(R.string.ms_kicker));
        assertEquals("Find a match to study", en.getString(R.string.ms_title));
        assertEquals("← Back", en.getString(R.string.ms_back));
        assertEquals("Browse the StatsBomb catalogue (free, no key)",
                en.getString(R.string.ms_browse_statsbomb_pill));
        assertEquals("Search fixtures: API-Football (free tier, 100/day)"
                        + " — needs a key in Settings",
                en.getString(R.string.ms_needs_key_suffix,
                        en.getString(R.string.ms_api_football_pill)));
        assertEquals("● Season 2024", en.getString(R.string.ms_season_selected, 2024));
        assertEquals("80 matches. Scores/fixtures only here; next step adds event data "
                        + "where available or saves video-only for analysis.",
                en.getResources().getQuantityString(R.plurals.ms_open_matches_count, 80, 80));
        assertEquals("Showing first 80 — narrow the search.",
                en.getString(R.string.ms_showing_first, 80));
        assertEquals("Skip data — save as video-only (needs an official video next)",
                en.getString(R.string.ms_skip_data_pill));
        assertEquals("Done — back to the picker", en.getString(R.string.ms_done_picker));
        assertEquals("No connection. Catalogues need the network; "
                        + "your saved matches still work offline.",
                en.getString(R.string.ms_no_connection));
    }

    @Test
    public void germanDiffersForEveryMatchSearchKey() throws Exception {
        Context en = localized("en");
        Context de = localized("de");
        int checked = GermanCopyAssert.countKeys(en, de, "ms_");
        assertTrue("expected the full key set, checked " + checked,
                checked >= 80);
        // The connectivity pre-flight in addCataloguePill exempts labels
        // naming StatsBomb; both German labels keep the name (exact text).
        assertEquals("Im StatsBomb-Katalog stöbern (kostenlos, kein Schlüssel nötig)",
                de.getString(R.string.ms_browse_statsbomb_pill));
        assertEquals("StatsBomb-Daten importieren (alle Ereignisse, persönliche Recherche)",
                de.getString(R.string.ms_import_statsbomb_pill));
    }
}
