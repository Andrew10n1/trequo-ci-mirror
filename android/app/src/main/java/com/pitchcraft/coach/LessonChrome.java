package com.pitchcraft.coach;

/** Picks lesson-screen chrome text by the lesson's primary language. Pure logic for JUnit. */
final class LessonChrome {
    private LessonChrome() {
    }

    /** German choice gets the German label; every other language keeps the English one.
     *  Normalised: AppLanguage speaks lowercase "de"/"en" while
     *  LessonTranslations speaks "DE"/"EN" -- comparing raw made
     *  chrome() English even under the Deutsch Settings choice
     *  (CompactUiTest quiz back label, 2026-12-28). */
    static String pick(String language, String english, String german) {
        return LessonTranslations.DE.equals(
                LessonTranslations.normalize(language)) ? german : english;
    }
}
