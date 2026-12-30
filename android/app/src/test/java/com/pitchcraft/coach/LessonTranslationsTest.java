package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/* Two-way EN/DE lesson text (schema: content/schemas/lesson-translations.schema.md). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LessonTranslationsTest {

    private static final String TRANSLATIONS = "{"
            + "\"f-01\":{\"primary\":\"EN\",\"secondary\":\"DE\","
            + "\"en\":{\"title\":\"Pressing\",\"claim\":\"Press high\"},"
            + "\"de\":{\"title\":\"Pressing DE\"},"
            + "\"translationStatus\":{\"en\":\"source\",\"de\":\"curated\"}}}";

    private static final String LANGUAGE = "{\"lessonLanguage\":{\"f-01\":\"EN\",\"f-02\":\"DE\"}}";

    private static JSONObject json(String s) throws Exception {
        return new JSONObject(s);
    }

    @Test
    public void primaryComesFromTranslationsThenLanguageMapThenEnglish() throws Exception {
        JSONObject translations = json(TRANSLATIONS);
        JSONObject language = json(LANGUAGE);
        assertEquals("EN", LessonTranslations.primaryLanguage(translations, language, "f-01"));
        assertEquals("DE", LessonTranslations.primaryLanguage(translations, language, "f-02"));
        assertEquals("EN", LessonTranslations.primaryLanguage(translations, language, "f-99"));
        assertEquals("EN", LessonTranslations.primaryLanguage(null, null, null));
    }

    @Test
    public void primaryViewShowsTheLessonOwnText() throws Exception {
        String shown = LessonTranslations.textFor(json(TRANSLATIONS), "f-01", "EN", "EN",
                "title", "Pressing from the lesson file");
        assertEquals("Pressing from the lesson file", shown);
    }

    @Test
    public void germanViewReadsTheTranslatedField() throws Exception {
        String shown = LessonTranslations.textFor(json(TRANSLATIONS), "f-01", "DE", "EN",
                "title", "Pressing from the lesson file");
        assertEquals("Pressing DE", shown);
        assertTrue(LessonTranslations.hasTranslation(json(TRANSLATIONS), "f-01", "DE", "title"));
    }

    @Test
    public void missingTranslatedFieldFallsBackToPrimaryText() throws Exception {
        String shown = LessonTranslations.textFor(json(TRANSLATIONS), "f-01", "DE", "EN",
                "claim", "Press high from the lesson file");
        assertEquals("Press high from the lesson file", shown);
        assertFalse(LessonTranslations.hasTranslation(json(TRANSLATIONS), "f-01", "DE", "claim"));
    }

    @Test
    public void unknownLessonFallsBackWithoutError() throws Exception {
        String shown = LessonTranslations.textFor(json(TRANSLATIONS), "f-404", "DE", "EN",
                "title", "Fallback");
        assertEquals("Fallback", shown);
        assertEquals("", LessonTranslations.status(json(TRANSLATIONS), "f-404", "DE"));
    }

    @Test
    public void statusIsReadPerLanguage() throws Exception {
        JSONObject translations = json(TRANSLATIONS);
        assertEquals("source", LessonTranslations.status(translations, "f-01", "EN"));
        assertEquals("curated", LessonTranslations.status(translations, "f-01", "de"));
    }

    @Test
    public void glossaryMatchesEitherLanguageIgnoringCaseAndSpace() throws Exception {
        JSONArray glossary = new JSONArray(
                "[{\"de\":\"Gegenpressing\",\"en\":\"counter-pressing\",\"note\":\"Win it back fast\",\"dfbTerm\":true}]");
        assertEquals("Win it back fast",
                LessonTranslations.glossaryEntry(glossary, "  Counter-Pressing ").optString("note"));
        assertEquals("counter-pressing",
                LessonTranslations.glossaryEntry(glossary, "GEGENPRESSING").optString("en"));
        assertNull(LessonTranslations.glossaryEntry(glossary, "offside trap"));
        assertNull(LessonTranslations.glossaryEntry(glossary, "   "));
    }

    @Test
    public void iconOffersTheLanguageThatIsNotPrimary() {
        assertEquals("DE", LessonTranslations.otherLanguage("EN"));
        assertEquals("EN", LessonTranslations.otherLanguage("de"));
        assertEquals("DE", LessonTranslations.otherLanguage(null));
    }

    @Test
    public void termLineLeadsWithTheViewLanguage() throws Exception {
        JSONObject entry = new JSONObject(
                "{\"de\":\"Gegenpressing\",\"en\":\"counter-pressing\",\"note\":\"Win it back fast\"}");
        assertEquals("Gegenpressing · counter-pressing. Win it back fast",
                LessonTranslations.termLine(entry, "DE"));
        assertEquals("counter-pressing · Gegenpressing. Win it back fast",
                LessonTranslations.termLine(entry, "EN"));
        assertEquals("", LessonTranslations.termLine(null, "DE"));
    }

    @Test
    public void termLineReadsTheNoteInTheViewLanguage() throws Exception {
        JSONObject entry = new JSONObject("{\"de\":\"Pressing\",\"en\":\"pressing\","
                + "\"note_en\":\"Attack the ball after losing it.\",\"note_de\":\"Angriff nach Ballverlust.\"}");
        assertEquals("Pressing · pressing. Angriff nach Ballverlust.", LessonTranslations.termLine(entry, "DE"));
        assertEquals("pressing · Pressing. Attack the ball after losing it.", LessonTranslations.termLine(entry, "EN"));
    }

    @Test
    public void normalizeDefaultsToEnglish() {
        assertEquals("DE", LessonTranslations.normalize(" de "));
        assertEquals("EN", LessonTranslations.normalize("fr"));
        assertEquals("EN", LessonTranslations.normalize(null));
    }

    @Test
    public void primaryViewOverlaysCuratedQuizWhenShippedQuizIsOtherLanguage()
            throws Exception {
        // Body EN, shipped quiz DE (7 lessons, audit 2026-12-30): the EN
        // reader must get the curated EN quiz, body stays primary.
        JSONObject translations = json("{\"l7-11\":{\"primary\":\"EN\","
                + "\"en\":{\"title\":\"Active Areas\",\"quiz\":[{\"q\":\"Where?\"}]},"
                + "\"de\":{\"title\":\"Aktive Bereiche\",\"quiz\":[{\"q\":\"Wo?\"}]},"
                + "\"translationStatus\":{\"en\":\"curated\",\"de\":\"curated\"}}}");
        JSONObject lesson = json("{\"title\":\"Active Areas\","
                + "\"outcome\":\"English body\",\"quiz\":[{\"q\":\"Wo?\"}]}");
        JSONObject shown = LessonTranslations.overlay(lesson, translations, "l7-11", "EN");
        assertEquals("Where?", shown.getJSONArray("quiz").getJSONObject(0).getString("q"));
        assertEquals("English body", shown.getString("outcome"));
        JSONObject shownDe = LessonTranslations.overlay(lesson, translations, "l7-11", "DE");
        assertEquals("Wo?", shownDe.getJSONArray("quiz").getJSONObject(0).getString("q"));
        assertEquals("Aktive Bereiche", shownDe.getString("title"));
    }

    @Test
    public void englishViewOverlaysConceptVisualTextOnly() throws Exception {
        // Residual audit 2026-12-30: 141 DE-primary visual scenes, EN
        // title+quiz over German visual labels. Tree + comparison +
        // before/after text overlays; type/basis/source/locator, scene
        // geometry keys and the shared primary object stay untouched.
        JSONObject translations = json("{\"f-01\":{\"primary\":\"DE\","
                + "\"de\":{\"title\":\"Was ein Trainer tut\"},"
                + "\"en\":{\"title\":\"What a coach does\",\"scenes\":[{\"visual\":{"
                + "\"title\":\"Four tasks, one look\",\"caption\":\"Every observation.\","
                + "\"root\":{\"label\":\"What a coach really does\",\"children\":["
                + "{\"label\":\"Task: does it fit?\"},{\"label\":\"Space: too big?\"}]}}},"
                + "{\"visual\":{\"title\":\"Ability is not confidence\",\"columns\":["
                + "{\"label\":\"Ability\",\"items\":[\"The skill is there\"]},"
                + "{\"label\":\"Confidence\",\"items\":[\"Dared in a match\"]}]}},"
                + "{\"visual\":{\"title\":\"Before and after\","
                + "\"before\":{\"label\":\"Watches\",\"points\":[\"Nobody calls\"]},"
                + "\"after\":{\"label\":\"Reads the line\",\"points\":[\"Call before the pass\"]}}}]},"
                + "\"translationStatus\":{\"de\":\"source\",\"en\":\"curated\"}}}");
        JSONObject lesson = json("{\"title\":\"Was ein Trainer tut\",\"scenes\":["
                + "{\"cap\":\"Szene\",\"visual\":{\"type\":\"tree\",\"title\":\"Vier Aufgaben\","
                + "\"caption\":\"Jede Beobachtung.\",\"basis\":\"authored\","
                + "\"source\":\"Authored by Trequo\",\"locator\":\"lesson f-01\","
                + "\"root\":{\"label\":\"Was ein Trainer wirklich tut\",\"children\":["
                + "{\"label\":\"Aufgabe?\"},{\"label\":\"Raum?\"}]}}},"
                + "{\"visual\":{\"type\":\"comparison\",\"title\":\"Koennen\",\"columns\":["
                + "{\"label\":\"Koennen\",\"items\":[\"Fertigkeit ist da\"]},"
                + "{\"label\":\"Zutrauen\",\"items\":[\"Im Spiel gewagt\"]}]}},"
                + "{\"visual\":{\"type\":\"beforeafter\",\"title\":\"Vorher\","
                + "\"before\":{\"label\":\"Schaut zu\",\"points\":[\"Niemand ruft\"]},"
                + "\"after\":{\"label\":\"Liest die Linie\",\"points\":[\"Ansage vor dem Pass\"]}}}]}");
        JSONObject shown = LessonTranslations.overlay(lesson, translations, "f-01", "EN");
        JSONArray scenes = shown.getJSONArray("scenes");
        JSONObject tree = scenes.getJSONObject(0).getJSONObject("visual");
        assertEquals("Four tasks, one look", tree.getString("title"));
        assertEquals("Every observation.", tree.getString("caption"));
        assertEquals("Task: does it fit?",
                tree.getJSONObject("root").getJSONArray("children")
                        .getJSONObject(0).getString("label"));
        assertEquals("tree", tree.getString("type"));
        assertEquals("authored", tree.getString("basis"));
        assertEquals("Authored by Trequo", tree.getString("source"));
        assertEquals("lesson f-01", tree.getString("locator"));
        assertEquals("Szene", scenes.getJSONObject(0).getString("cap"));
        JSONObject comparison = scenes.getJSONObject(1).getJSONObject("visual");
        assertEquals("Confidence", comparison.getJSONArray("columns")
                .getJSONObject(1).getString("label"));
        assertEquals("Dared in a match", comparison.getJSONArray("columns")
                .getJSONObject(1).getJSONArray("items").getString(0));
        JSONObject beforeAfter = scenes.getJSONObject(2).getJSONObject("visual");
        assertEquals("Call before the pass", beforeAfter.getJSONObject("after")
                .getJSONArray("points").getString(0));
        // Primary object never mutated.
        assertEquals("Vier Aufgaben", lesson.getJSONArray("scenes")
                .getJSONObject(0).getJSONObject("visual").getString("title"));
    }

    @Test
    public void visualOverlayKeepsPrimaryOnBlankOrLengthMismatch() throws Exception {
        JSONObject translations = json("{\"f-02\":{\"primary\":\"DE\","
                + "\"en\":{\"title\":\"T\",\"scenes\":[{\"visual\":{\"title\":\"  \","
                + "\"root\":{\"label\":\"Root\",\"children\":[{\"label\":\"Only one\"}]}}}]},"
                + "\"translationStatus\":{\"de\":\"source\",\"en\":\"curated\"}}}");
        JSONObject lesson = json("{\"title\":\"T DE\",\"scenes\":[{\"visual\":{"
                + "\"type\":\"tree\",\"title\":\"Titel\",\"root\":{\"label\":\"Wurzel\","
                + "\"children\":[{\"label\":\"Eins\"},{\"label\":\"Zwei\"}]}}}]}");
        JSONObject visual = LessonTranslations.overlay(lesson, translations, "f-02", "EN")
                .getJSONArray("scenes").getJSONObject(0).getJSONObject("visual");
        assertEquals("Titel", visual.getString("title"));
        assertEquals("Root", visual.getJSONObject("root").getString("label"));
        assertEquals("Eins", visual.getJSONObject("root").getJSONArray("children")
                .getJSONObject(0).getString("label"));
        assertEquals(2, visual.getJSONObject("root").getJSONArray("children").length());
    }

    @Test
    public void primaryViewSourceSideReturnsLessonUnchanged() throws Exception {
        JSONObject lesson = json("{\"title\":\"Pressing\",\"quiz\":[{\"q\":\"Q?\"}]}");
        JSONObject shown = LessonTranslations.overlay(
                lesson, json(TRANSLATIONS), "f-01", "EN");
        assertEquals("Q?", shown.getJSONArray("quiz").getJSONObject(0).getString("q"));
    }
}
