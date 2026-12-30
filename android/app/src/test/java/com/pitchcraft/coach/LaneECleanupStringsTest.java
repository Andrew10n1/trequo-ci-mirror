package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;

import android.content.Context;
import android.content.res.Configuration;

import androidx.test.core.app.ApplicationProvider;

import java.util.Locale;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Bugscan lane E (24 Dec 2026): the 13 PluralsCandidate strings converted to
 * real plurals and the shared format/disclosure strings resolve correctly in
 * English and German, singular and plural.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LaneECleanupStringsTest {

    private static Context localized(String language) {
        Context base = ApplicationProvider.getApplicationContext();
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(new Locale(language));
        return base.createConfigurationContext(config);
    }

    @Test
    public void pluralsSingularAndPluralEnglish() {
        Context en = localized("en");
        assertEquals("Show all 1 match  ›", en.getResources().getQuantityString(
                R.plurals.lint_a_analyse_show_all_matches, 1, 1));
        assertEquals("Show all 9 matches  ›", en.getResources().getQuantityString(
                R.plurals.lint_a_analyse_show_all_matches, 9, 9));
        assertEquals("1 match hidden — no longer available on YouTube.",
                en.getResources().getQuantityString(R.plurals.lint_b_matches_hidden, 1, 1));
        assertEquals("3 logged moments — tap a magnet on the timeline to jump there.",
                en.getResources().getQuantityString(R.plurals.lint_b_logged_moments, 3, 3));
        assertEquals("1 chapter added to your session page.",
                en.getResources().getQuantityString(
                        R.plurals.lint_a_matchreview_chapters_added, 1, 1));
    }

    @Test
    public void pluralsSingularAndPluralGerman() {
        Context de = localized("de");
        // German singular drops "Alle" (plural-only): "1 Spiel anzeigen".
        assertEquals("1 Spiel anzeigen  ›", de.getResources().getQuantityString(
                R.plurals.lint_a_analyse_show_all_matches, 1, 1));
        assertEquals("Alle 9 Spiele anzeigen  ›", de.getResources().getQuantityString(
                R.plurals.lint_a_analyse_show_all_matches, 9, 9));
        assertEquals("1 protokollierter Moment — tippe auf eine Markierung in der "
                        + "Zeitleiste, um dorthin zu springen.",
                de.getResources().getQuantityString(R.plurals.lint_b_logged_moments, 1, 1));
    }

    @Test
    public void sharedFormatAndDisclosureStrings() {
        Context en = localized("en");
        Context de = localized("de");
        assertEquals("Title  ▾", en.getString(R.string.ui_disclosure_label, "Title", "▾"));
        assertEquals("2 / 5", en.getString(R.string.ui_two_parts_slash, 2, 5));
        assertEquals("Delete?", en.getString(R.string.ui_confirm_question, "Delete"));
        assertEquals("Period 2. Kick-off", en.getString(R.string.tracking_period_status, 2, "Kick-off"));
        assertEquals("Periode 2. Anstoß", de.getString(R.string.tracking_period_status, 2, "Anstoß"));
        assertEquals("Details, expanded", en.getString(R.string.ui_expanded_cd, "Details"));
        assertEquals("Details, ausgeklappt", de.getString(R.string.ui_expanded_cd, "Details"));
        assertEquals("Choose: Home. Tap to change.",
                en.getString(R.string.ui_choose_cd, en.getString(R.string.ui_choose), "Home"));
    }
}
