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
 * German analyse-journey lane (26 Dec 2026): every user-visible literal
 * owned by AnalyseJourney resolves from strings_analyse_journey.xml.
 * English mirrors the former inline strings exactly (stored question
 * ids, routes and behaviour unchanged); German is the former inline
 * German verbatim and differs for every key.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AnalyseJourneyGermanStringsTest {

    private static Context localized(String language) {
        Context base = ApplicationProvider.getApplicationContext();
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(new Locale(language));
        return base.createConfigurationContext(config);
    }

    @Test
    public void englishMirrorsFormerLiterals() {
        Context en = localized("en");
        assertEquals("Question", en.getString(R.string.aj_step_question));
        assertEquals("Why did we concede?", en.getString(R.string.aj_q_concede_label));
        assertEquals("Space behind · cover shadow",
                en.getString(R.string.aj_q_concede_look_for));
        assertEquals("Open one below. Look for: Between lines · weak side.",
                en.getString(R.string.aj_next_pick_body, "Between lines · weak side"));
        assertEquals("3 saved. Then ask: Through us, or around us?",
                en.getResources().getQuantityString(R.plurals.aj_next_reopen_body, 3, 3,
                        "Through us, or around us?"));
        assertEquals("For \"Did the press work?\" look for: "
                        + "First jump · lock-on · second ball.",
                en.getString(R.string.aj_card_cue, "Did the press work?",
                        "First jump · lock-on · second ball"));
        assertEquals("Your question: Where was the space? Look for: "
                        + "Between lines · weak side. Then: "
                        + "Who could receive facing forward?",
                AnalyseJourney.carryLine(en, "space"));
        assertEquals("Offline. Start on-device.",
                en.getString(R.string.aj_next_offline_title));
        assertEquals("Learn to read the numbers.",
                en.getString(R.string.aj_learn_title));
    }

    @Test
    public void germanDiffersForEveryAnalyseJourneyKey() throws Exception {
        Context en = localized("en");
        Context de = localized("de");
        int checked = GermanCopyAssert.countKeys(en, de, "aj_");
        assertTrue("expected the full key set, checked " + checked,
                checked >= 89);
        // Former inline German, verbatim.
        assertEquals("Frage", de.getString(R.string.aj_step_question));
        assertEquals("Warum haben wir ein Tor kassiert?",
                de.getString(R.string.aj_q_concede_label));
        assertEquals("Öffne eins unten. Achte auf: Zwischen den Linien · schwache Seite.",
                de.getString(R.string.aj_next_pick_body,
                        "Zwischen den Linien · schwache Seite"));
        assertEquals("Deine Frage: Wo war der Raum? Achte auf: "
                        + "Zwischen den Linien · schwache Seite. Dann: "
                        + "Wer konnte mit Blick nach vorne empfangen?",
                AnalyseJourney.carryLine(de, "space"));
    }
}
