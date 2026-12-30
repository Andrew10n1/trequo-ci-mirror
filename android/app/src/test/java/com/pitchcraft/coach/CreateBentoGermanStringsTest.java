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
 * Create bento German lane: every visible label and spoken
 * description owned by CreateBentoView resolves from
 * strings_create_bento.xml. English mirrors the former hardcoded
 * literals exactly; German is real German (the DE render formerly
 * kept "Create." / "Tactical board" / "Start a session" /
 * "6 tools" verbatim). "Analyse", "D-Jugend" and "Coach K" are
 * identical in both languages by design.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CreateBentoGermanStringsTest {

    private static Context localized(String language) {
        Context base = ApplicationProvider.getApplicationContext();
        Configuration config = new Configuration(
                base.getResources().getConfiguration());
        config.setLocale(new Locale(language));
        return base.createConfigurationContext(config);
    }

    @Test
    public void englishMirrorsFormerLiterals() {
        Context en = localized("en");
        assertEquals("Create.", en.getString(R.string.create_bento_title));
        assertEquals("Tactical board",
                en.getString(R.string.create_bento_tactical_board));
        assertEquals("Start a session",
                en.getString(R.string.create_bento_start_session));
        assertEquals("6 tools",
                en.getString(R.string.create_bento_tools_count));
        assertEquals("Workshop",
                en.getString(R.string.create_bento_workshop));
        assertEquals("Continue the plan",
                en.getString(R.string.create_bento_continue_plan));
        assertEquals("Map a game situation",
                en.getString(R.string.create_bento_map_situation));
        assertEquals("1 saved scenario", en.getResources()
                .getQuantityString(R.plurals.create_bento_saved_scenarios, 1, 1));
        assertEquals("3 saved scenarios", en.getResources()
                .getQuantityString(R.plurals.create_bento_saved_scenarios, 3, 3));
    }

    @Test
    public void germanIsGerman() {
        Context de = localized("de");
        assertEquals("Erstellen.", de.getString(R.string.create_bento_title));
        assertEquals("Taktiktafel",
                de.getString(R.string.create_bento_tactical_board));
        assertEquals("Einheit starten",
                de.getString(R.string.create_bento_start_session));
        assertEquals("6 Werkzeuge",
                de.getString(R.string.create_bento_tools_count));
        assertEquals("Werkstatt",
                de.getString(R.string.create_bento_workshop));
        assertEquals("Plan fortsetzen",
                de.getString(R.string.create_bento_continue_plan));
        assertEquals("Einheitenplaner",
                de.getString(R.string.create_bento_session_builder));
        assertEquals("Spielmodell",
                de.getString(R.string.create_bento_game_model));
        assertEquals("Neue Übung",
                de.getString(R.string.create_bento_new_drill));
        assertEquals("1 gespeichertes Szenario", de.getResources()
                .getQuantityString(R.plurals.create_bento_saved_scenarios, 1, 1));
        assertEquals("3 gespeicherte Szenarien", de.getResources()
                .getQuantityString(R.plurals.create_bento_saved_scenarios, 3, 3));
        assertEquals("2 Blöcke · 45 Minuten geplant", de.getResources()
                .getQuantityString(R.plurals.create_bento_peek_plan, 2, 2, 45));
    }

    @Test
    public void germanDiffersFromEnglish() {
        Context en = localized("en");
        Context de = localized("de");
        int[] ids = {
                R.string.create_bento_title,
                R.string.create_bento_tactical_board,
                R.string.create_bento_start_session,
                R.string.create_bento_tools_count,
                R.string.create_bento_workshop,
                R.string.create_bento_continue_plan,
                R.string.create_bento_peek_cd,
                R.string.create_bento_plan_kicker,
                R.string.create_bento_session_builder,
                R.string.create_bento_analyse_clip,
                R.string.create_bento_matches_footage,
                R.string.create_bento_youth_kicker,
                R.string.create_bento_djugend_sub,
                R.string.create_bento_learn_kicker,
                R.string.create_bento_game_model,
                R.string.create_bento_game_model_sub,
                R.string.create_bento_make_kicker,
                R.string.create_bento_new_drill,
                R.string.create_bento_new_drill_sub,
                R.string.create_bento_ask_kicker,
                R.string.create_bento_coach_k_sub,
                R.string.create_bento_pro_tool,
                R.string.create_bento_map_situation,
                R.string.create_bento_board_cd_empty,
        };
        for (int id : ids) {
            assertFalse(de.getResources().getResourceEntryName(id),
                    en.getString(id).equals(de.getString(id)));
        }
    }
}
