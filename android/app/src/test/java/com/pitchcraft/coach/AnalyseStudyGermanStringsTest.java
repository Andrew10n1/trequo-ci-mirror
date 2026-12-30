package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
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
 * German AnalyseHub + MatchLab chrome lane (27 Dec 2026): every
 * user-visible literal owned by AnalyseHub and the MatchLabScreen
 * entry/sample chrome resolves from strings_analyse_study.xml.
 * English mirrors the former literals exactly; stored event
 * type/zone values stay canonical EN (position-mapped in the log
 * form, display-mapped in the summary). German is
 * CHECKED_PERSONAL_USE, du-form, and differs for every key.
 * MatchAnalysisAreas area copy and MatchLab deep story/clip copy
 * are separate surfaces.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AnalyseStudyGermanStringsTest {

    private static Context localized(String language) {
        Context base = ApplicationProvider.getApplicationContext();
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(new Locale(language));
        return base.createConfigurationContext(config);
    }

    @Test
    public void englishMirrorsFormerLiterals() {
        Context en = localized("en");
        assertEquals("← Study", en.getString(R.string.ahu_back_study));
        assertEquals("Match analysis", en.getString(R.string.ahu_match_analysis));
        assertEquals("Key pass", en.getString(R.string.ahu_type_key_pass));
        assertEquals("Defensive third", en.getString(R.string.ahu_zone_defensive));
        assertEquals("12 MATCH EVENTS", en.getString(R.string.ahu_match_events, 12));
        assertEquals("3 US   ·   2 OPP", en.getString(R.string.ahu_tally, 3, 2));
        assertEquals("Clear all 5 logged events? This cannot be undone.",
                en.getResources().getQuantityString(R.plurals.ahu_clear_body, 5, 5));
        assertEquals("Match evidence · 1 logged event",
                en.getResources().getQuantityString(R.plurals.ahu_evidence_match, 1, 1));
        assertEquals("Session plan · Pressing · 2 blocks",
                en.getResources().getQuantityString(
                        R.plurals.ahu_evidence_session, 2, "Pressing", 2));
        assertEquals("Continue · Tactical Board",
                en.getString(R.string.ahu_continue_step, "Tactical Board"));
        assertEquals("Complete the match step first.",
                en.getString(R.string.ahu_complete_first,
                        en.getString(R.string.ahu_prereq_match)));
        assertEquals("Your match", en.getString(R.string.mlc_your_match));
        assertEquals("9 events · Ours 5 · Theirs 4 · Today",
                en.getResources().getQuantityString(R.plurals.mlc_events_line, 9, 9, 5, 4, "Today"));
        assertEquals("The final France won without the ball",
                en.getString(R.string.mlc_sample_title));
        assertEquals("Decide →", en.getString(R.string.mlc_decide, "→"));
        assertEquals("MATCH DATA", en.getString(R.string.mlc_match_data));
    }

    @Test
    public void germanDiffersForEveryKey() throws Exception {
        Context en = localized("en");
        Context de = localized("de");
        int hub = GermanCopyAssert.countKeys(en, de, "ahu_");
        int lab = GermanCopyAssert.countKeys(en, de, "mlc_");
        assertTrue("expected the full key set, checked " + (hub + lab),
                hub + lab >= 187);
        assertEquals("Spielanalyse", de.getString(R.string.ahu_match_analysis));
        assertEquals("Schlüsselpass", de.getString(R.string.ahu_type_key_pass));
        assertEquals("Pressing-Ballgewinn", de.getString(R.string.ahu_type_press_won));
        assertEquals("Angriffsdrittel", de.getString(R.string.ahu_zone_attacking));
        assertEquals("Alle 5 protokollierten Ereignisse löschen? "
                        + "Das kann nicht rückgängig gemacht werden.",
                de.getResources().getQuantityString(R.plurals.ahu_clear_body, 5, 5));
        assertEquals("Schließe zuerst den Schritt Spiel ab.",
                de.getString(R.string.ahu_complete_first,
                        de.getString(R.string.ahu_prereq_match)));
        assertEquals("Dein Spiel", de.getString(R.string.mlc_your_match));
        assertEquals("Studienwerkzeuge", de.getString(R.string.mlc_study_tools));
        assertEquals("Ballgewinne im Angriffsdrittel",
                de.getString(R.string.mlc_stat_final_third_wins));
    }
}
