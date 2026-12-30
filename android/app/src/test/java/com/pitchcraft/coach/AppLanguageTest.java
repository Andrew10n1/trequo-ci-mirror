package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.res.Configuration;

import androidx.test.core.app.ApplicationProvider;

import java.util.Locale;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Locale source of truth (27 Dec 2026): English by default, Deutsch
 * only by Settings choice. Both mismatch combinations are pinned:
 * German device + no choice stays English, English device + Deutsch
 * choice goes German, for resources and Locale.getDefault alike.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AppLanguageTest {

    private Locale previous;

    @Before public void rememberLocale() {
        previous = Locale.getDefault();
    }

    @After public void restoreLocale() {
        Locale.setDefault(previous);
    }

    private static Context deviceContext(String language) {
        Context base = ApplicationProvider.getApplicationContext();
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(new Locale(language));
        return base.createConfigurationContext(config);
    }

    @Test public void normalizeDefaultsToEnglish() {
        assertEquals(AppLanguage.EN, AppLanguage.normalize(null));
        assertEquals(AppLanguage.EN, AppLanguage.normalize(""));
        assertEquals(AppLanguage.EN, AppLanguage.normalize("fr"));
        assertEquals(AppLanguage.EN, AppLanguage.normalize("en"));
        assertEquals(AppLanguage.DE, AppLanguage.normalize("de"));
        assertEquals(AppLanguage.DE, AppLanguage.normalize(" DE "));
    }

    @Test public void germanDeviceWithoutChoiceStaysEnglish() {
        Context device = deviceContext("de");
        AppLanguage.set(device, AppLanguage.EN);
        Context wrapped = AppLanguage.wrap(device);
        assertEquals("en", wrapped.getResources().getConfiguration()
                .getLocales().get(0).getLanguage());
        assertEquals("en", Locale.getDefault().getLanguage());
        assertFalse(AppLanguage.german(device));
        assertEquals("Settings", wrapped.getString(R.string.stl_title));
    }

    @Test public void englishDeviceWithGermanChoiceGoesGerman() {
        Context device = deviceContext("en");
        AppLanguage.set(device, AppLanguage.DE);
        Context wrapped = AppLanguage.wrap(device);
        assertEquals("de", wrapped.getResources().getConfiguration()
                .getLocales().get(0).getLanguage());
        assertEquals("de", Locale.getDefault().getLanguage());
        assertTrue(AppLanguage.german(device));
        assertEquals("Einstellungen", wrapped.getString(R.string.stl_title));
        // The german() flags every Analyse surface reads follow too.
        assertTrue(AnalysisConfidence.german());
        assertTrue(MetricExplainerView.german());
    }

    @Test public void unsetChoiceIsEnglishDefault() {
        Context device = deviceContext("de");
        device.getSharedPreferences("pitchcraft", Context.MODE_PRIVATE)
                .edit().remove(AppLanguage.KEY).commit();
        assertEquals(AppLanguage.EN, AppLanguage.current(device));
        assertEquals("en", AppLanguage.wrap(device).getResources()
                .getConfiguration().getLocales().get(0).getLanguage());
    }
}
