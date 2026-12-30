package com.pitchcraft.coach;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.res.Configuration;

import androidx.test.core.app.ApplicationProvider;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Fix-all lane 5 (24 Dec 2026): god-file extractions delegate with the
 * original signatures and unchanged results, and the content-description
 * strings moved to resources resolve in English and German.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class Lane5CleanTest {

    private static Context localized(String language) {
        Context base = ApplicationProvider.getApplicationContext();
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(new Locale(language));
        return base.createConfigurationContext(config);
    }

    @Test
    public void guidedMetricsDelegationUnchangedOnEmptyInput() {
        List<StatsBombStore.Event> none = new ArrayList<>();
        assertArrayEquals(new int[]{0, 0},
                GuidedMatchAnalysis.territoryCounts(none, "Home"));
        assertEquals(0.0, GuidedMatchAnalysis.territoryShare(none, "Home"), 0.0);
        assertEquals(0.0, GuidedMatchAnalysis.xg(none, "Home"), 0.0);
        assertEquals(0, GuidedMatchAnalysis.goals(none, "Home"));
        assertEquals("Home longest consecutive-event sequence 0 actions across 0 sequences.",
                GuidedMatchAnalysis.sequenceSummary(none, "Home"));
        assertArrayEquals(GuidedMatchMetrics.territoryCounts(none, "Home"),
                GuidedMatchAnalysis.territoryCounts(none, "Home"));
    }

    @Test
    public void statsBombPer90DelegationUnchanged() {
        assertNull(StatsBombAnalysis.fitShrinkageK(null));
        assertNull(StatsBombAnalysis.fitShrinkageK(new ArrayList<>()));
        assertEquals("3", StatsBombAnalysis.trimK(3.0));
        assertEquals("2.5", StatsBombAnalysis.trimK(2.5));
        String refused = StatsBombAnalysis.per90Reading("Player 7", "pressures", 4, 12.0);
        assertEquals(StatsBombPer90.per90Reading("Player 7", "pressures", 4, 12.0), refused);
        assertEquals("Home per-90: no match.",
                StatsBombAnalysis.per90LeaderReading((StatsBombStore.Match) null, "Home"));
    }

    @Test
    public void contentDescriptionStringsEnglishAndGerman() {
        Context en = localized("en");
        Context de = localized("de");
        assertEquals("Back to Analyse", en.getString(R.string.cd_back_to_analyse));
        assertEquals("Zurück zur Analyse", de.getString(R.string.cd_back_to_analyse));
        assertEquals("Search drills by aim, name or area",
                en.getString(R.string.cd_search_drills));
        assertEquals("Übungen nach Ziel, Name oder Bereich suchen",
                de.getString(R.string.cd_search_drills));
        assertEquals("Start the session", en.getString(R.string.cd_start_session));
        assertEquals("Einheit starten", de.getString(R.string.cd_start_session));
        assertEquals("Hide details", en.getString(R.string.lint_b_hide_details));
    }
}
