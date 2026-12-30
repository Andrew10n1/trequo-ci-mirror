package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** The magazine-spread model: a lesson as a feature in three modes, from its own words only. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MagazineSpreadTest {

    private static JSONObject lessonJson() throws Exception {
        return new JSONObject("{"
                + "\"id\":\"l2-3\","
                + "\"title\":\"Man-oriented or zonal?\","
                + "\"outcome\":\"You can tell a man-oriented press from a zonal one.\","
                + "\"scenes\":["
                + "{\"cap\":\"First scene\",\"read\":\"Read one.\"},"
                + "{\"cap\":\"Second scene\",\"read\":\"Read two.\","
                + "\"visual\":{\"type\":\"comparison\",\"title\":\"Man-oriented or zonal\","
                + "\"caption\":\"What each defence follows, and what the unit must still do.\","
                + "\"columns\":[{\"label\":\"Man-oriented\",\"items\":[\"Follows opponents\"]},"
                + "{\"label\":\"Zonal\",\"items\":[\"Protects space\"]}],"
                + "\"basis\":\"authored\",\"authored\":true,"
                + "\"source\":\"Authored by Trequo from the lesson's own teaching points; not a book-backed figure\","
                + "\"locator\":\"lesson l2-3 teachingPoints 1-3\"}}],"
                + "\"teachingPoints\":[\"The unit shifts and hands over threats.\",\"Check the marking logic first.\"],"
                + "\"claimNotes\":[{\"label\":\"Source note\",\"note\":\"Seeger backs the trigger.\"}],"
                + "\"practicalTask\":\"Run the 5v3 overload and watch the handover.\","
                + "\"apply\":[\"Use it in the next session's pressing block.\"],"
                + "\"quiz\":[{\"q\":\"Q1\"},{\"q\":\"Q2\"}]"
                + "}");
    }

    @Test public void spreadAppliesToTracksWithRecordedSceneVisuals() {
        // Lane C (12 Dec 2026): gate widened from track 2 only to every base track
        // with scene visuals in content/scene-visuals.json (28 spread entries).
        for (int n : new int[]{1, 2, 3, 4, 6, 7}) assertTrue("track " + n, MagazineSpread.isSpreadTrack(n));
        // No scene visuals recorded for these in this branch's sidecar: no spread.
        for (int n : new int[]{0, 5, 8, 9, -1}) assertFalse("track " + n, MagazineSpread.isSpreadTrack(n));
        assertEquals(6, MagazineSpread.spreadTrackNums().length);
        // The returned gate is a copy: mutating it must not widen the real gate.
        MagazineSpread.spreadTrackNums()[0] = 5;
        assertFalse(MagazineSpread.isSpreadTrack(5));
    }

    @Test public void fromLessonBuildsKickerHeadlineAndStandfirst() throws Exception {
        MagazineSpread.Spread s = MagazineSpread.fromLesson(lessonJson(), 2, 3, 12);
        assertEquals("l2-3", s.lessonId);
        assertEquals("Track 02 · Lesson 3 / 12", s.kicker);
        assertEquals("Man-oriented or zonal?", s.headline);
        assertEquals("You can tell a man-oriented press from a zonal one.", s.standfirst);
        assertEquals(2, s.quizTotal);
    }

    @Test public void heroIsTheFirstSceneWithAVisualSpec() throws Exception {
        MagazineSpread.Spread s = MagazineSpread.fromLesson(lessonJson(), 2, 3, 12);
        assertEquals(1, s.heroVisualScene);
        assertNotNull(s.heroVisualSpec);
        assertEquals("comparison", s.heroVisualSpec.optString("type"));
        assertEquals("Man-oriented or zonal", s.heroVisualSpec.optString("title"));
    }

    @Test public void pullQuoteIsTheHeroCaptionWithItsRealLocator() throws Exception {
        MagazineSpread.Spread s = MagazineSpread.fromLesson(lessonJson(), 2, 3, 12);
        assertEquals("What each defence follows, and what the unit must still do.", s.pullQuote);
        assertTrue(s.pullQuoteAttribution.contains("lesson l2-3 teachingPoints 1-3"));
    }

    @Test public void pullQuoteFallsBackToWhyItMattersThenTeachingPoint() throws Exception {
        JSONObject noVisual = new JSONObject("{\"id\":\"l2-8\",\"title\":\"T\","
                + "\"whyItMatters\":{\"text\":\"Defence is a plan, not a mood.\",\"basis\":\"authored\",\"authored\":true},"
                + "\"teachingPoints\":[\"First point.\"]}");
        MagazineSpread.Spread s = MagazineSpread.fromLesson(noVisual, 2, 1, 4);
        assertNull(s.heroVisualSpec);
        assertEquals(-1, s.heroVisualScene);
        assertEquals("Defence is a plan, not a mood.", s.pullQuote);
        assertTrue(s.pullQuoteAttribution.contains("l2-8"));

        JSONObject pointsOnly = new JSONObject("{\"id\":\"l2-9\",\"title\":\"T\","
                + "\"teachingPoints\":[\"Big with the ball, small without.\"]}");
        MagazineSpread.Spread p = MagazineSpread.fromLesson(pointsOnly, 2, 1, 4);
        assertEquals("Big with the ball, small without.", p.pullQuote);
        assertEquals("Lesson l2-9 · teaching point 1", p.pullQuoteAttribution);
    }

    @Test public void analystNotesCarryClaimNotesAndTeachingPoints() throws Exception {
        MagazineSpread.Spread s = MagazineSpread.fromLesson(lessonJson(), 2, 3, 12);
        assertEquals(3, s.analystNotes.size());
        assertEquals("Source note", s.analystNotes.get(0).label);
        assertEquals("Seeger backs the trigger.", s.analystNotes.get(0).text);
        assertEquals("Teaching point 1", s.analystNotes.get(1).label);
        assertEquals("The unit shifts and hands over threats.", s.analystNotes.get(1).text);
    }

    @Test public void tryThisIsThePracticalTaskThenTheApplyList() throws Exception {
        MagazineSpread.Spread s = MagazineSpread.fromLesson(lessonJson(), 2, 3, 12);
        assertEquals(2, s.tryThis.size());
        assertEquals("Run the 5v3 overload and watch the handover.", s.tryThis.get(0));
        assertEquals("Use it in the next session's pressing block.", s.tryThis.get(1));
    }

    @Test public void jsonNullsNeverBecomeTheLiteralStringNull() throws Exception {
        JSONObject lesson = new JSONObject("{\"id\":\"l2-3\",\"title\":null,"
                + "\"outcome\":null,\"teachingPoints\":[\"First point.\",null],"
                + "\"scenes\":[{\"cap\":null}]}");
        MagazineSpread.Spread s = MagazineSpread.fromLesson(lesson, 2, 1, 4);
        assertEquals("", s.headline);
        assertEquals("", s.standfirst);
        assertEquals("First point.", s.pullQuote);
        assertFalse(s.pullQuote.contains("null"));
        assertEquals(1, s.analystNotes.size());
        assertEquals("Teaching point 1", s.analystNotes.get(0).label);
    }

    @Test public void emptyLessonStillSpreads() {
        MagazineSpread.Spread s = MagazineSpread.fromLesson(new JSONObject(), 2, 1, 1);
        assertEquals("", s.headline);
        assertEquals("", s.pullQuote);
        assertNull(s.heroVisualSpec);
        assertTrue(s.tryThis.isEmpty());
        assertTrue(s.analystNotes.isEmpty());
        assertNull(MagazineSpread.fromLesson(null, 2, 1, 1).heroVisualSpec);
    }

    @Test public void germanChromeNeverSilentEnglish() throws Exception {
        MagazineSpread.Spread s = MagazineSpread.fromLesson(lessonJson(), 2, 3, 12, true);
        assertEquals("Track 02 · Lektion 3 / 12", s.kicker);
        assertEquals("Lehrpunkt 1", s.analystNotes.get(1).label);
        JSONObject pointsOnly = new JSONObject("{\"id\":\"l2-9\","
                + "\"teachingPoints\":[\"Only point.\"]}");
        MagazineSpread.Spread p = MagazineSpread.fromLesson(pointsOnly, 2, 1, 4, true);
        assertEquals("Lektion l2-9 · Lehrpunkt 1", p.pullQuoteAttribution);
    }
}
