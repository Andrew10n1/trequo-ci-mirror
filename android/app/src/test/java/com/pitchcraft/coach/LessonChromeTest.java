package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Lesson chrome follows the lesson's own primary language, not the device locale. */
public class LessonChromeTest {
    @Test public void germanPrimaryUsesGermanChrome() {
        assertEquals("Taktiktafel", LessonChrome.pick("DE", "Tactical Board", "Taktiktafel"));
    }

    @Test public void appLanguageLowercaseGermanUsesGermanChrome() {
        // AppLanguage.current() returns "de", not "DE".
        assertEquals("Taktiktafel", LessonChrome.pick("de", "Tactical Board", "Taktiktafel"));
    }

    @Test public void englishPrimaryKeepsEnglishChrome() {
        assertEquals("Tactical Board", LessonChrome.pick("EN", "Tactical Board", "Taktiktafel"));
    }

    @Test public void unknownLanguageFallsBackToEnglish() {
        assertEquals("Tactical Board", LessonChrome.pick(null, "Tactical Board", "Taktiktafel"));
    }
}
