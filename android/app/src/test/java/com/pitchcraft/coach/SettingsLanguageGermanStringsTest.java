package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.test.core.app.ApplicationProvider;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/**
 * Settings index + language page German (27 Dec 2026): one whole
 * residual surface. Tables mirror strings_settings_language.xml per
 * index, English mirrors the former index literals, German differs
 * for every key except the Coach K name. CHECKED_PERSONAL_USE
 * German, du-form. The render test boots with Deutsch chosen in
 * Settings on an English device and shoots index + language page
 * at 411dp and 320dp.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SettingsLanguageGermanStringsTest {

    private static Context localized(String language) {
        Context base = ApplicationProvider.getApplicationContext();
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(new Locale(language));
        return base.createConfigurationContext(config);
    }

    @Test public void tablesMatchResourcesAndGermanDiffers() throws Exception {
        GermanCopyAssert.assertTablesMatch(localized("en"), localized("de"), "stl_", 26,
                SettingsCopy.EN, SettingsCopy.DE, SettingsCopy.RES,
                "stl_section_coach_name");
    }

    @Test public void englishMirrorsFormerIndexLiterals() {
        assertEquals("Settings", SettingsCopy.copy(false, SettingsCopy.C_TITLE));
        assertEquals("Appearance",
                SettingsCopy.copy(false, SettingsCopy.C_SECTION_APPEARANCE_NAME));
        assertEquals("Accent, text size, motion",
                SettingsCopy.copy(false, SettingsCopy.C_SECTION_APPEARANCE_SUB));
        assertEquals("Your data",
                SettingsCopy.copy(false, SettingsCopy.C_SECTION_DATA_NAME));
        assertEquals("Einstellungen", SettingsCopy.copy(true, SettingsCopy.C_TITLE));
        assertEquals("Sprache",
                SettingsCopy.copy(true, SettingsCopy.C_SECTION_LANGUAGE_NAME));
    }

    @Test public void languageSectionIsInSettingsIndex() {
        assertTrue(SettingsScreen.isSection("language"));
        boolean found = false;
        for (String[] s : SettingsScreen.SECTIONS) {
            if ("language".equals(s[0])) found = true;
        }
        assertTrue(found);
    }

    private static List<String> texts(View root) {
        List<String> out = new ArrayList<>();
        collect(root, out);
        return out;
    }

    private static void collect(View v, List<String> out) {
        if (v instanceof TextView) out.add(((TextView) v).getText().toString());
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    private static void shoot(MainActivity a, String name) throws Exception {
        int w = a.getResources().getDisplayMetrics().widthPixels;
        int h = a.getResources().getDisplayMetrics().heightPixels;
        ShadowLooper.idleMainLooper();
        View root = a.getWindow().getDecorView();
        for (int pass = 0; pass < 2; pass++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, w, h);
            ShadowLooper.idleMainLooper();
        }
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File dir = new File("build/shots");
        assertTrue(dir.mkdirs() || dir.isDirectory());
        File out = new File(dir, name + ".png");
        try (FileOutputStream fos = new FileOutputStream(out)) {
            assertTrue(bmp.compress(Bitmap.CompressFormat.PNG, 100, fos));
        }
        assertTrue(name + " too small " + out.length(), out.length() > 10_000);
        System.out.println("STL-SHOT " + name + " " + w + "x" + h + " " + out.length() + "B");
    }

    private MainActivity bootGermanSettings(String section) {
        // English device, Deutsch chosen in Settings: the choice governs.
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        MainActivity a = Robolectric.buildActivity(MainActivity.class)
                .create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        ShadowLooper.idleMainLooper();
        a.settingsSection = section;
        a.showPage("settings");
        ShadowLooper.idleMainLooper();
        return a;
    }

    @Test
    @Config(sdk = 34, qualifiers = "en-w411dp-h891dp-xxhdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void germanSettingsIndexAndLanguage411() throws Exception {
        MainActivity a = bootGermanSettings("");
        List<String> index = texts(a.body);
        assertTrue(index.toString(), index.contains(SettingsCopy.copy(true, SettingsCopy.C_TITLE)));
        assertTrue(index.contains(SettingsCopy.copy(true, SettingsCopy.C_SECTION_LANGUAGE_NAME)));
        assertTrue(index.contains(SettingsCopy.copy(true, SettingsCopy.C_SECTION_APPEARANCE_NAME)));
        shoot(a, "stl-de-411-settings-index");
        a.settingsSection = "language";
        a.showPage("settings");
        ShadowLooper.idleMainLooper();
        List<String> page = texts(a.body);
        assertTrue(page.toString(), page.contains(SettingsCopy.copy(true, SettingsCopy.C_GERMAN_NAME)));
        assertTrue(page.contains(SettingsCopy.copy(true, SettingsCopy.C_GERMAN_SUB)));
        shoot(a, "stl-de-411-settings-language");
    }

    @Test
    @Config(sdk = 34, qualifiers = "en-w320dp-h640dp-xxhdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void germanSettingsIndexAndLanguage320() throws Exception {
        MainActivity a = bootGermanSettings("");
        assertTrue(texts(a.body).contains(SettingsCopy.copy(true, SettingsCopy.C_TITLE)));
        shoot(a, "stl-de-320-settings-index");
        a.settingsSection = "language";
        a.showPage("settings");
        ShadowLooper.idleMainLooper();
        assertTrue(texts(a.body).contains(SettingsCopy.copy(true, SettingsCopy.C_GERMAN_NAME)));
        shoot(a, "stl-de-320-settings-language");
    }
}
