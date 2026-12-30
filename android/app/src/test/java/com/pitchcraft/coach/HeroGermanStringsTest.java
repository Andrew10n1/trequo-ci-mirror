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
 * German hero lane (25 Dec 2026): the Home/Learn hero headline, CTA and card
 * chrome resolves from strings_german_hero.xml in English (byte-identical to
 * the literals it replaced) and in German, placeholders included. Lesson
 * titles/bodies are curriculum content and stay out of this gate.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class HeroGermanStringsTest {

    private static Context localized(String language) {
        Context base = ApplicationProvider.getApplicationContext();
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(new Locale(language));
        return base.createConfigurationContext(config);
    }

    @Test
    public void homeHeroEnglishUnchanged() {
        Context en = localized("en");
        assertEquals("See the game.",
                en.getString(R.string.hero_home_headline));
        assertEquals(MockHome.INITIAL_HEADLINE,
                en.getString(R.string.hero_home_headline));
        assertEquals("Tonight · 17:30", en.getString(R.string.hero_home_kicker));
        assertEquals("Start · 25 min",
                en.getString(R.string.lint_a_home_start_session, 25));
        assertEquals("Session topic: Rondo 5v2, current hero topic. Start session",
                MockHome.orbitLabel(en, "Rondo 5v2", true));
        assertEquals(MockHome.orbitLabel("Rondo 5v2", true),
                MockHome.orbitLabel(en, "Rondo 5v2", true));
        assertEquals("See the game\nclearer.", en.getString(R.string.hero_glass_title));
        assertEquals("3 blocks · 25 min, guided start to finish.",
                en.getResources().getQuantityString(R.plurals.hero_glass_blocks, 3, 3, 25));
        assertEquals("Track 03  ·  2/40",
                en.getString(R.string.hero_home_cover_track, 3, 2, 40));
    }

    @Test
    public void homeHeroGerman() {
        Context de = localized("de");
        assertEquals("Sieh das Spiel.",
                de.getString(R.string.hero_home_headline));
        assertEquals("Heute Abend · 17:30", de.getString(R.string.hero_home_kicker));
        assertEquals("Starten · 25 Min.",
                de.getString(R.string.lint_a_home_start_session, 25));
        assertEquals("Sitzungsthema: Rondo 5 gegen 2, aktuelles Hero-Thema. Sitzung starten",
                MockHome.orbitLabel(de, de.getString(R.string.hero_home_orbit_topic_3), true));
        assertEquals("Sieh das Spiel.",
                MockHome.orbitHeadline("Rondo 5 gegen 2", true,
                        de.getString(R.string.hero_home_headline)));
        assertEquals("Sieh das Spiel\nklarer.", de.getString(R.string.hero_glass_title));
        assertEquals("1 Block · 25 Min., geführt von Anfang bis Ende.",
                de.getResources().getQuantityString(R.plurals.hero_glass_blocks, 1, 1, 25));
        assertEquals("Lernpfad 03  ·  2/40",
                de.getString(R.string.hero_home_cover_track, 3, 2, 40));
        assertEquals("DAS SPIEL VERSTEHEN  ·  DAS HANDWERK MEISTERN",
                de.getString(R.string.hero_home_eyebrow));
    }

    @Test
    public void homeRouteEnglishAndGerman() {
        // Proof-judge 2026-12-29: route heading + four-lanes
        // line (and the whole first-use route block) were
        // hardcoded English below the fold in the DE frame.
        Context en = localized("en");
        Context de = localized("de");
        assertEquals("Your route \u2014 start here",
                en.getString(R.string.home_route_title_start));
        assertEquals("Four lanes, one next step each. Pick a lane; "
                        + "today's load sizes the session.",
                en.getString(R.string.home_route_four_lanes));
        assertEquals("Licence path",
                en.getString(R.string.home_route_lane_licence));
        assertEquals("25 min today",
                en.getString(R.string.home_route_load_today, 25));
        assertEquals("Got it \u2014 hide my route",
                en.getString(R.string.home_route_dismiss));
        assertEquals("Deine Route \u2014 hier geht es los",
                de.getString(R.string.home_route_title_start));
        assertEquals("Vier Bereiche, jeder mit einem nächsten Schritt. "
                        + "Wähle einen Bereich; die heutige Belastung "
                        + "bestimmt die Sitzung.",
                de.getString(R.string.home_route_four_lanes));
        assertEquals("Lizenzweg",
                de.getString(R.string.home_route_lane_licence));
        assertEquals("Spielanalyse",
                de.getString(R.string.home_route_lane_analysis));
        assertEquals("Taktiktafel",
                de.getString(R.string.home_route_lane_board));
        assertEquals("25 Min. heute",
                de.getString(R.string.home_route_load_today, 25));
        assertEquals("Verstanden \u2014 meine Route ausblenden",
                de.getString(R.string.home_route_dismiss));
        assertFalse(de.getString(R.string.home_route_four_lanes)
                .contains("Four lanes"));
    }

    @Test
    public void learnHeroEnglishAndGerman() {
        Context en = localized("en");
        Context de = localized("de");
        assertEquals("UP NEXT", en.getString(R.string.hero_learn_kicker_up_next));
        assertEquals("Keep learning", en.getString(R.string.hero_learn_cta_continue));
        assertEquals("Start lesson: Pressing", en.getString(
                R.string.hero_learn_cta_cd_start, "Pressing"));
        assertEquals("ALS NÄCHSTES", de.getString(R.string.hero_learn_kicker_up_next));
        assertEquals("WEITER", de.getString(R.string.hero_learn_kicker_continue));
        assertEquals("Weiterlernen", de.getString(R.string.hero_learn_cta_continue));
        assertEquals("Lektion starten", de.getString(R.string.hero_learn_cta_start));
        assertEquals("Nächste Lektion: Pressing",
                de.getString(R.string.hero_learn_cd_next, "Pressing"));
        assertEquals("Lernpfad 01 · Grundlagen",
                de.getString(R.string.hero_learn_track, 1, "Grundlagen"));
        assertEquals("Fortschritt im Lernpfad: 40 Prozent",
                de.getResources().getQuantityString(
                        R.plurals.hero_learn_track_progress_cd, 40, 40));
        assertFalse(de.getString(R.string.hero_learn_cta_continue)
                .equals(en.getString(R.string.hero_learn_cta_continue)));
    }
}
