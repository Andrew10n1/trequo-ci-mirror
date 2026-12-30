package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import android.content.Context;
import android.content.res.Configuration;

import androidx.test.core.app.ApplicationProvider;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import org.json.JSONArray;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * DE deep-scroll silent-English fix (29 Dec 2026, proof-judge-1131
 * residual #1): the below-fold hub strings that were hardcoded English
 * in CreateHub/LearnHub/ProfileHub/HomeHub now resolve from
 * strings_deep_scroll.xml in both languages, and Profile's next step
 * follows the Settings language instead of defaulting to English.
 * CHECKED_PERSONAL_USE German, du-form.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DeepScrollGermanStringsTest {

    private static Context localized(String language) {
        Context base = ApplicationProvider.getApplicationContext();
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(new Locale(language));
        return base.createConfigurationContext(config);
    }

    private static final int[] RES = {
            R.string.deep_create_drill,
            R.string.deep_create_drill_sub,
            R.string.deep_learn_more,
            R.string.deep_profile_settings_backup,
            R.string.deep_profile_settings_backup_sub,
            R.string.deep_profile_continue_evidence,
            R.string.deep_home_plan_from_problem,
            R.string.deep_home_route,
            R.string.deep_create_drill_library,
            R.string.deep_create_notebook,
            R.string.deep_create_notebook_sub,
            R.string.deep_create_constraint,
            R.string.deep_create_constraint_sub,
            R.string.deep_profile_more,
            R.string.deep_profile_notebook,
            R.string.deep_profile_notebook_sub,
            R.string.deep_profile_players,
            R.string.deep_profile_players_sub,
            R.string.deep_profile_portfolio,
            R.string.deep_profile_portfolio_sub,
    };

    private static final String[] EN = {
            "Create a drill",
            "Your own drill, in the library",
            "More in Learn",
            "Settings & backup",
            "Backup, settings and Cloud Sync",
            "Continue building evidence",
            "Plan from a problem",
            "The route",
            "Drill Library",
            "Notebook",
            "Search observations, lesson answers and ideas",
            "Constraint designer",
            "Space, numbers, rules \u2014 predict, test, compare",
            "More",
            "Football Notebook",
            "Notes and lesson solutions",
            "Players & Welfare",
            "Plans and welfare checks",
            "Practical portfolio",
            "Qualifications and your evidence",
    };

    private static final String[] DE = {
            "Übung erstellen",
            "Deine eigene Übung, in der Bibliothek",
            "Mehr in Lernen",
            "Einstellungen & Sicherung",
            "Sicherung, Einstellungen und Cloud Sync",
            "Sammle weiter Belege",
            "Von einem Problem aus planen",
            "Die Route",
            "\u00dcbungsbibliothek",
            "Notizbuch",
            "Beobachtungen, Lektionsantworten und Ideen durchsuchen",
            "Constraint-Designer",
            "Raum, Zahlen, Regeln \u2014 vorhersagen, testen, vergleichen",
            "Mehr",
            "Fu\u00dfball-Notizbuch",
            "Notizen und Lektionsl\u00f6sungen",
            "Spieler & Wohlbefinden",
            "Pl\u00e4ne und Wohlbefinden-Checks",
            "Praxis-Portfolio",
            "Qualifikationen und deine Belege",
    };

    @Test public void deepScrollStringsResolveInBothLanguages() {
        Context en = localized("en");
        Context de = localized("de");
        for (int i = 0; i < RES.length; i++) {
            assertEquals(EN[i], en.getString(RES[i]));
            assertEquals(DE[i], de.getString(RES[i]));
            assertNotEquals(EN[i], DE[i]);
        }
        assertEquals("12 drills with diagrams",
                en.getResources().getQuantityString(R.plurals.deep_create_drill_library_sub, 12, 12));
        assertEquals("12 \u00dcbungen mit Diagrammen",
                de.getResources().getQuantityString(R.plurals.deep_create_drill_library_sub, 12, 12));
    }

    @Test public void profileNextStepFollowsLanguage() throws Exception {
        Map<String, String> map = new HashMap<>();
        KeyValueStore store = new KeyValueStore() {
            public String get(String key, String fallback) {
                return map.containsKey(key) ? map.get(key) : fallback;
            }
            public void put(String key, String value) { map.put(key, value); }
        };
        JSONArray tracks = new JSONArray("[{\"id\":\"t1\",\"name\":\"One\","
                + "\"stage\":\"Foundation\",\"lessons\":[{\"id\":\"a\",\"name\":\"A\"}]}]");
        ProfileEvidence.Summary s = ProfileEvidence.compute(tracks, store);
        assertEquals("Start your first lesson quiz", ProfileEvidence.nextStep(s, false));
        assertEquals("Starte dein erstes Lektionsquiz", ProfileEvidence.nextStep(s, true));
    }
}
