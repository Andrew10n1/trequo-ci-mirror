package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

/* EN/DE track metadata overlay (translations/djugend.json tracks{...},
   train80 t1-t6 157/289) wired into the Learn surface. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrackTranslationsTest {

    private static final String ROOT = "{\"tracks\":{"
            + "\"t1\":{\"primary\":\"EN\","
            + "\"en\":{\"name\":\"Football Intelligence\",\"phase\":\"Phase I\","
            + "\"stage\":\"Foundation\",\"purpose\":\"Understand football.\","
            + "\"outcomes\":[\"Explain the system.\"],"
            + "\"chapters\":[\"Seeing the game\"]},"
            + "\"de\":{\"name\":\"Fußballintelligenz\",\"phase\":\"Phase I — Verstehen\","
            + "\"stage\":\"Grundlagen\",\"purpose\":\"Fußball verstehen.\","
            + "\"outcomes\":[\"Das System erklären.\"],"
            + "\"chapters\":[\"Das Spiel sehen\"]}},"
            + "\"t9\":{\"primary\":\"DE\","
            + "\"deBody\":{\"name\":\"Grundlagen des Trainings\","
            + "\"purpose\":\"Sicher trainieren.\"},"
            + "\"enBody\":{\"name\":\"Training foundations\","
            + "\"purpose\":\"Train safely.\"}},"
            + "\"t7\":{\"primary\":\"EN\",\"en\":{\"name\":\"High Performance\"},"
            + "\"de\":{\"name\":\"Hochleistung\"},"
            + "\"translationStatus\":{\"de\":\"missing\"}}"
            + "}}";

    private static JSONObject track(String json) throws Exception {
        return new JSONObject(json);
    }

    private static JSONObject t1() throws Exception {
        return track("{\"id\":\"t1\",\"num\":1,\"name\":\"Football Intelligence\","
                + "\"phase\":\"Phase I\",\"stage\":\"Foundation\","
                + "\"purpose\":\"Understand football.\","
                + "\"outcomes\":[\"Explain the system.\"],"
                + "\"chapters\":[{\"name\":\"Seeing the game\","
                + "\"lessonIds\":[\"f-01\",\"f-02\"]}],"
                + "\"lessons\":[{\"id\":\"f-01\"}]}");
    }

    @Test
    public void germanViewOverlaysEveryMetadataLeaf() throws Exception {
        JSONObject shown = TrackTranslations.overlay(t1(), new JSONObject(ROOT), "DE");
        assertEquals("Fußballintelligenz", shown.optString("name"));
        assertEquals("Phase I — Verstehen", shown.optString("phase"));
        assertEquals("Fußball verstehen.", shown.optString("purpose"));
        assertEquals("Das System erklären.",
                shown.optJSONArray("outcomes").optString(0));
        assertEquals("Das Spiel sehen",
                shown.optJSONArray("chapters").optJSONObject(0).optString("name"));
        // Chapter structure is never translated: lessonIds stay primary.
        assertEquals("f-02", shown.optJSONArray("chapters").optJSONObject(0)
                .optJSONArray("lessonIds").optString(1));
    }

    @Test
    public void stageStaysStructuralAndLabelCarriesTheTranslation() throws Exception {
        JSONObject shown = TrackTranslations.overlay(t1(), new JSONObject(ROOT), "DE");
        // orderByStage groups by the English stage names in both languages.
        assertEquals("Foundation", shown.optString("stage"));
        assertEquals("Foundation", LearnModel.stageOf(shown));
        assertEquals("Grundlagen", LearnModel.stageLabelOf(shown));
        JSONArray ordered = new JSONArray().put(shown);
        assertEquals(1, LearnModel.orderByStage(ordered).size());
        assertEquals("t1", LearnModel.orderByStage(ordered).get(0).optString("id"));
    }

    @Test
    public void englishViewOverlaysGermanPrimaryTrack() throws Exception {
        JSONObject primary = track("{\"id\":\"t9\",\"num\":9,"
                + "\"name\":\"Grundlagen des Trainings\","
                + "\"purpose\":\"Sicher trainieren.\"}");
        JSONObject shown = TrackTranslations.overlay(primary, new JSONObject(ROOT), "EN");
        assertEquals("Training foundations", shown.optString("name"));
        assertEquals("Train safely.", shown.optString("purpose"));
        JSONObject german = TrackTranslations.overlay(primary, new JSONObject(ROOT), "DE");
        assertEquals("Grundlagen des Trainings", german.optString("name"));
    }

    @Test
    public void trackWithoutOverlayRendersPrimaryUnchanged() throws Exception {
        JSONObject primary = track("{\"id\":\"t12\",\"name\":\"Pro Licence\"}");
        assertSame(primary,
                TrackTranslations.overlay(primary, new JSONObject(ROOT), "DE"));
        assertSame(primary, TrackTranslations.overlay(primary, new JSONObject(), "DE"));
        assertSame(primary, TrackTranslations.overlay(primary, null, "EN"));
    }

    @Test
    public void missingStatusSideNeverOverlays() throws Exception {
        JSONObject primary = track("{\"id\":\"t7\",\"name\":\"High Performance\"}");
        JSONObject shown = TrackTranslations.overlay(primary, new JSONObject(ROOT), "DE");
        assertEquals("High Performance", shown.optString("name"));
    }

    @Test
    public void mismatchedListLengthFallsBackToPrimary() throws Exception {
        JSONObject root = new JSONObject("{\"tracks\":{\"t1\":{\"en\":{},"
                + "\"de\":{\"outcomes\":[\"Eins\",\"Zwei\"]}}}}");
        JSONObject shown = TrackTranslations.overlay(t1(), root, "DE");
        assertEquals("Explain the system.",
                shown.optJSONArray("outcomes").optString(0));
        assertEquals(1, shown.optJSONArray("outcomes").length());
    }

    @Test
    public void primaryTrackIsNeverMutated() throws Exception {
        JSONObject primary = t1();
        TrackTranslations.overlay(primary, new JSONObject(ROOT), "DE");
        assertEquals("Football Intelligence", primary.optString("name"));
        assertEquals("Seeing the game", primary.optJSONArray("chapters")
                .optJSONObject(0).optString("name"));
    }

    private static final String LESSONS_ROOT = "{\"lessons\":{"
            + "\"f-01\":{\"primary\":\"EN\","
            + "\"en\":{\"title\":\"What a coach really does\"},"
            + "\"de\":{\"title\":\"Was ein Trainer wirklich tut\"},"
            + "\"translationStatus\":{\"en\":\"source\",\"de\":\"curated\"}},"
            + "\"f-02\":{\"primary\":\"DE\","
            + "\"en\":{\"title\":\"Your coaching philosophy\"},"
            + "\"de\":{\"title\":\"Deine Trainerphilosophie\"},"
            + "\"translationStatus\":{\"en\":\"curated\",\"de\":\"source\"}},"
            + "\"f-03\":{\"primary\":\"DE\","
            + "\"en\":{\"title\":\"Catenaccio: the bolt\"},"
            + "\"de\":{\"title\":\"Catenaccio: der Riegel\"},"
            + "\"translationStatus\":{\"en\":\"curated\",\"de\":\"source\"}}"
            + "}}";

    private static JSONObject stubTrack() throws Exception {
        // Shipped stub shape: English names on t1-t8, German on t9-t12,
        // prerequisites riding on the stub untouched.
        return track("{\"id\":\"t1\",\"name\":\"Football Intelligence\","
                + "\"lessons\":[{\"id\":\"f-01\",\"name\":\"What a coach really does\"},"
                + "{\"id\":\"f-03\",\"name\":\"Catenaccio: the bolt\","
                + "\"prerequisites\":[\"f-01\"]}]}");
    }

    @Test
    public void germanViewOverlaysLessonStubTitles() throws Exception {
        JSONObject primary = stubTrack();
        JSONObject shown = TrackTranslations.overlay(
                primary, new JSONObject(LESSONS_ROOT), "DE");
        JSONArray items = shown.optJSONArray("lessons");
        assertEquals("Was ein Trainer wirklich tut",
                items.optJSONObject(0).optString("name"));
        // German-primary lesson with an English stub (63 shipped): the
        // German source-side title wins even though DE is primary.
        assertEquals("Catenaccio: der Riegel",
                items.optJSONObject(1).optString("name"));
        assertEquals("f-01", items.optJSONObject(1)
                .optJSONArray("prerequisites").optString(0));
        // The shared curriculum stub is never mutated.
        assertEquals("What a coach really does",
                primary.optJSONArray("lessons").optJSONObject(0).optString("name"));
    }

    @Test
    public void englishViewOverlaysGermanStubTitlesAndKeepsEnglishStubs()
            throws Exception {
        JSONObject primary = track("{\"id\":\"t12\",\"lessons\":["
                + "{\"id\":\"f-02\",\"name\":\"Deine Trainerphilosophie\"},"
                + "{\"id\":\"f-01\",\"name\":\"What a coach really does\"}]}");
        JSONObject shown = TrackTranslations.overlay(
                primary, new JSONObject(LESSONS_ROOT), "EN");
        JSONArray items = shown.optJSONArray("lessons");
        assertEquals("Your coaching philosophy",
                items.optJSONObject(0).optString("name"));
        // Source side: the stub already is the English title, unchanged.
        assertEquals("What a coach really does",
                items.optJSONObject(1).optString("name"));
    }

    @Test
    public void stubTitlesOverlayWithoutTrackMetadataEntry() throws Exception {
        // No tracks{} entry at all: lesson titles still follow the view
        // language, and a track with nothing to change keeps identity.
        JSONObject shown = TrackTranslations.overlay(
                stubTrack(), new JSONObject(LESSONS_ROOT), "DE");
        assertEquals("Was ein Trainer wirklich tut", shown.optJSONArray("lessons")
                .optJSONObject(0).optString("name"));
        JSONObject unchanged = track("{\"id\":\"t12\",\"lessons\":["
                + "{\"id\":\"f-02\",\"name\":\"Deine Trainerphilosophie\"}]}");
        assertSame(unchanged, TrackTranslations.overlay(
                unchanged, new JSONObject(LESSONS_ROOT), "DE"));
    }

    @Test
    public void curatedTitleFallsBackOnSourceMissingAndBlank() throws Exception {
        JSONObject lessons = new JSONObject(LESSONS_ROOT).optJSONObject("lessons");
        // Source side of the primary language: its title is the
        // primary text and wins over a stub in the other language.
        assertEquals("What a coach really does",
                LessonTranslations.curatedTitle(lessons, "f-01", "EN", "Stub"));
        assertEquals("Deine Trainerphilosophie",
                LessonTranslations.curatedTitle(lessons, "f-02", "DE", "Stub"));
        assertEquals("Was ein Trainer wirklich tut",
                LessonTranslations.curatedTitle(lessons, "f-01", "DE", "Stub"));
        assertEquals("Stub", LessonTranslations.curatedTitle(
                lessons, "unknown", "DE", "Stub"));
        assertEquals("Stub", LessonTranslations.curatedTitle(
                null, "f-01", "DE", "Stub"));
    }

    @Test
    public void pairedLeafCountReadsTheShippedShape() throws Exception {
        // t1: name/phase/stage/purpose + 1 outcome + 1 chapter = 6;
        // t9: name/purpose = 2 (enBody/deBody aliases); t7: name = 1.
        assertEquals(9, TrackTranslations.countPairedLeaves(new JSONObject(ROOT)));
        assertEquals(0, TrackTranslations.countPairedLeaves(new JSONObject()));
        assertEquals(0, TrackTranslations.countPairedLeaves(null));
    }
}
