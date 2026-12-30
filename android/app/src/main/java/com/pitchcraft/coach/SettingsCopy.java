package com.pitchcraft.coach;

/**
 * Settings index + language page copy, EN/DE tables mirrored key for
 * key in strings_settings_language.xml (asserted per index by
 * SettingsLanguageGermanStringsTest). The german flag comes from
 * AppLanguage: the Settings choice, English by default, never the
 * device locale. CHECKED_PERSONAL_USE German, du-form.
 */
final class SettingsCopy {
    static final int C_BACK_PROFILE = 0;
    static final int C_BACK_SETTINGS = 1;
    static final int C_OVERLINE = 2;
    static final int C_TITLE = 3;
    static final int C_SECTION_APPEARANCE_NAME = 4;
    static final int C_SECTION_APPEARANCE_SUB = 5;
    static final int C_SECTION_LANGUAGE_NAME = 6;
    static final int C_SECTION_LANGUAGE_SUB = 7;
    static final int C_SECTION_NOTIFICATIONS_NAME = 8;
    static final int C_SECTION_NOTIFICATIONS_SUB = 9;
    static final int C_SECTION_LEARNING_NAME = 10;
    static final int C_SECTION_LEARNING_SUB = 11;
    static final int C_SECTION_COACH_NAME = 12;
    static final int C_SECTION_COACH_SUB = 13;
    static final int C_SECTION_DATA_NAME = 14;
    static final int C_SECTION_DATA_SUB = 15;
    static final int C_SECTION_ABOUT_NAME = 16;
    static final int C_SECTION_ABOUT_SUB = 17;
    static final int C_LANGUAGE_KICKER = 18;
    static final int C_LANGUAGE_INTRO = 19;
    static final int C_ENGLISH_NAME = 20;
    static final int C_ENGLISH_SUB = 21;
    static final int C_GERMAN_NAME = 22;
    static final int C_GERMAN_SUB = 23;
    static final int C_SELECTED = 24;
    static final int C_LANGUAGE_NOTE = 25;

    static final String[] EN = {
            "← Profile",
            "← Settings",
            "Profile · manage",
            "Settings",
            "Appearance",
            "Accent, text size, motion",
            "Language",
            "English default, Deutsch optional",
            "Notifications",
            "Reminders and daily briefing",
            "Learning feel",
            "Haptics and quiet mode",
            "Coach K",
            "What is shared, connection",
            "Your data",
            "Backup, restore, Cloud Sync, erase",
            "About and privacy",
            "Version, credits, what leaves device",
            "APP LANGUAGE",
            "Trequo starts in English. Choose Deutsch and the whole app follows — menus, analysis and settings — whatever language your phone is set to.",
            "English",
            "Default",
            "German (Deutsch)",
            "Whole app in German",
            "Selected",
            "Lessons keep their own language where no translation exists yet; everything around them follows this choice."};

    static final String[] DE = {
            "← Profil",
            "← Einstellungen",
            "Profil · verwalten",
            "Einstellungen",
            "Erscheinungsbild",
            "Akzent, Textgröße, Bewegung",
            "Sprache",
            "Englisch Standard, Deutsch wählbar",
            "Benachrichtigungen",
            "Erinnerungen, Tagesbriefing",
            "Lerngefühl",
            "Haptik und Ruhemodus",
            "Coach K",
            "Teilen und Verbindung",
            "Deine Daten",
            "Sicherung, Wiederherstellung, Cloud Sync, Löschen",
            "Info und Datenschutz",
            "Version, Nachweise, was das Gerät verlässt",
            "APP-SPRACHE",
            "Trequo startet auf Englisch. Wählst du Deutsch, folgt die ganze App — Menüs, Analyse und Einstellungen — unabhängig von der Sprache deines Handys.",
            "Englisch",
            "Standard",
            "Deutsch",
            "Die ganze App auf Deutsch",
            "Ausgewählt",
            "Lektionen behalten ihre eigene Sprache, wo es noch keine Übersetzung gibt; alles um sie herum folgt dieser Wahl."};

    static final int[] RES = {R.string.stl_back_profile, R.string.stl_back_settings, R.string.stl_overline, R.string.stl_title, R.string.stl_section_appearance_name, R.string.stl_section_appearance_sub, R.string.stl_section_language_name, R.string.stl_section_language_sub, R.string.stl_section_notifications_name, R.string.stl_section_notifications_sub, R.string.stl_section_learning_name, R.string.stl_section_learning_sub, R.string.stl_section_coach_name, R.string.stl_section_coach_sub, R.string.stl_section_data_name, R.string.stl_section_data_sub, R.string.stl_section_about_name, R.string.stl_section_about_sub, R.string.stl_language_kicker, R.string.stl_language_intro, R.string.stl_english_name, R.string.stl_english_sub, R.string.stl_german_name, R.string.stl_german_sub, R.string.stl_selected, R.string.stl_language_note};

    private SettingsCopy() {
    }

    static String copy(boolean german, int index) {
        return german ? DE[index] : EN[index];
    }

    /** Copy index of a section name in SECTIONS order, or -1. */
    static int sectionNameIndex(int sectionOrder) {
        return C_SECTION_APPEARANCE_NAME + sectionOrder * 2;
    }
}
