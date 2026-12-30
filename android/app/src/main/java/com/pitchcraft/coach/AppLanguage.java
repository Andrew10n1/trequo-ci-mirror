package com.pitchcraft.coach;

import android.content.Context;
import android.content.res.Configuration;

import java.util.Locale;

/**
 * The one source of truth for app language (owner decision, confirmed
 * 27 Dec 2026): English by default, Deutsch only when the learner
 * chooses it in Settings. Before this class every surface keyed off
 * the device locale (Locale.getDefault / values-de resources), so a
 * German phone got German with no in-app choice and an English phone
 * could never choose German.
 *
 * <p>Mechanism: every activity wraps its base context here in
 * attachBaseContext. The wrap pins the configuration locale (so
 * R.string resolves values-en or values-de) and Locale.getDefault
 * (so every existing german() flag and chrome()/ui() picker follows)
 * to the Settings choice, whatever the device locale says. One
 * mechanism, no per-surface flags to drift. Changing the choice in
 * Settings recreates the activity, so the whole shell re-reads it.
 *
 * <p>Deliberate exception: a lesson body keeps its own primary
 * language where no translation exists yet (314/570 lessons have a
 * German body, 268/570 an English one, counted 27 Dec 2026); the
 * chrome around it follows this choice.
 */
final class AppLanguage {
    static final String EN = "en";
    static final String DE = "de";
    static final String KEY = "app.language";
    private static final String PREFS = "pitchcraft";

    private AppLanguage() {
    }

    /** Anything that is not an explicit German choice is English (the default). */
    static String normalize(String stored) {
        return stored != null && DE.equalsIgnoreCase(stored.trim()) ? DE : EN;
    }

    static Locale localeFor(String language) {
        return DE.equals(normalize(language)) ? Locale.GERMAN : Locale.ENGLISH;
    }

    static String current(Context context) {
        try {
            return normalize(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .getString(KEY, EN));
        } catch (ClassCastException mistyped) {
            return EN;
        }
    }

    static boolean german(Context context) {
        return DE.equals(current(context));
    }

    static void set(Context context, String language) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY, normalize(language)).apply();
    }

    /** Wrap an activity base context so resources and Locale.getDefault
     *  both follow the Settings choice, not the device locale. */
    static Context wrap(Context base) {
        Locale locale = localeFor(current(base));
        Locale.setDefault(locale);
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(locale);
        config.setLocales(new android.os.LocaleList(locale));
        return base.createConfigurationContext(config);
    }
}
