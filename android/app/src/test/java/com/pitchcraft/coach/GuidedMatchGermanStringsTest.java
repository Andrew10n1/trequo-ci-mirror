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
 * German guided-match lane (26 Dec 2026): every user-visible literal owned
 * by GuidedMatchAnalysisScreen and its GuidedMatchSections leaderboards
 * resolves from strings_guided_match.xml. English mirrors the former
 * literals exactly (routes, stored values and behaviour unchanged);
 * German differs for every key. GuidedMatchAnalysis model copy (focus,
 * phase, prediction, feedback, stage and data labels) and AnalyseJourney
 * copy are separate surfaces.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class GuidedMatchGermanStringsTest {

    private static Context localized(String language) {
        Context base = ApplicationProvider.getApplicationContext();
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(new Locale(language));
        return base.createConfigurationContext(config);
    }

    @Test
    public void englishMirrorsFormerLiterals() {
        Context en = localized("en");
        assertEquals("ANALYSE · GUIDED", en.getString(R.string.gm_kicker));
        assertEquals("Analyse a match", en.getString(R.string.gm_title));
        assertEquals("Predict. Commit. Get answered.", en.getString(R.string.gm_sub));
        assertEquals("Data arrived: 2 stored video analyses re-checked against "
                        + "StatsBomb event data.",
                en.getResources().getQuantityString(R.plurals.gm_data_arrived, 2, 2));
        assertEquals(" Fade thresholds are a starting rule, calibrated by your "
                        + "stored history.",
                en.getString(R.string.gm_fade_suffix));
        assertEquals("⇄  Arsenal — tap for Chelsea",
                en.getString(R.string.gm_board_toggle, "Arsenal", "Chelsea"));
        assertEquals("Analyse Arsenal v Chelsea. Event data",
                en.getString(R.string.gm_analyse_cd, "Arsenal v Chelsea", "Event data"));
        assertEquals("Your read (62'): press drops · decision home · change: widen",
                en.getString(R.string.gm_your_read,
                        en.getString(R.string.gm_your_read_minute, 62),
                        "press drops", "home",
                        en.getString(R.string.gm_your_read_change, "widen")));
        assertEquals("Channel mismatch: the video belongs to \"Other\", not "
                        + "\"Official\". Nothing was saved.",
                en.getString(R.string.gm_status_mismatch, "Other", "Official"));
        assertEquals("Event counts from the stored StatsBomb sample "
                        + "(trimmed — sample counts, not match totals). "
                        + "A count is not a rating.",
                en.getString(R.string.gm_counts_body,
                        en.getString(R.string.gm_counts_trimmed)));
    }

    @Test
    public void germanDiffersForEveryGuidedMatchKey() throws Exception {
        Context en = localized("en");
        Context de = localized("de");
        int checked = GermanCopyAssert.countKeys(en, de, "gm_");
        assertTrue("expected the full key set, checked " + checked,
                checked >= 189);
        assertEquals("Ein Spiel analysieren", de.getString(R.string.gm_title));
        assertEquals("Lesart festlegen", de.getString(R.string.gm_commit_read));
        assertEquals("⇄  Arsenal — tippen für Chelsea",
                de.getString(R.string.gm_board_toggle, "Arsenal", "Chelsea"));
    }
}
