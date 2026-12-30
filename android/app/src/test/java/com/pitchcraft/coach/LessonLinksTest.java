package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** LessonLinks (lane L4, P2). Hand-worked answers, plus one read of the real curriculum asset. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LessonLinksTest {

    @Test
    public void unknownLessonIdsAreReportedInSessionOrder() {
        List<String> session = Arrays.asList("l1-1", "zz", null, "");
        List<String> unknown = LessonLinks.unknownLessonIds(session, Collections.singletonList("l1-1"));
        assertEquals(Arrays.asList("zz", "", ""), unknown);
    }

    @Test
    public void allResolvedGivesNoUnknownIds() {
        List<String> unknown = LessonLinks.unknownLessonIds(
                Arrays.asList("l1-1", "l1-2"), Arrays.asList("l1-1", "l1-2", "l1-3"));
        assertTrue(unknown.isEmpty());
    }

    @Test
    public void unresolvedLinksSkipNullAndReportUnknownTargets() {
        Map<String, String> links = new HashMap<>();
        links.put("analysisMissionId", "m1");
        links.put("practiceTaskId", null);
        links.put("transferTaskId", "t9");
        assertEquals(Collections.singletonList("transferTaskId=t9"),
                LessonLinks.unresolvedLinks(links, Collections.singletonList("m1")));
    }

    @Test
    public void blankLinkIsReportedBecauseBlankIsNeverATarget() {
        Map<String, String> links = new HashMap<>();
        links.put("practiceTaskId", "");
        assertEquals(Collections.singletonList("practiceTaskId="),
                LessonLinks.unresolvedLinks(links, Collections.<String>emptyList()));
    }

    @Test
    public void noLinksMeansNothingToReport() {
        assertTrue(LessonLinks.unresolvedLinks(null, Collections.singletonList("m1")).isEmpty());
        assertTrue(LessonLinks.unresolvedLinks(new HashMap<String, String>(), Collections.<String>emptyList()).isEmpty());
    }

    @Test
    public void linksOfReadsValuesAndJsonNullsAsNull() throws Exception {
        JSONObject lesson = new JSONObject(
                "{\"id\":\"l1-1\",\"links\":{\"analysisMissionId\":\"m1\",\"practiceTaskId\":null}}");
        Map<String, String> links = LessonLinks.linksOf(lesson);
        assertEquals("m1", links.get("analysisMissionId"));
        assertNull(links.get("practiceTaskId"));
        assertNull(links.get("transferTaskId"));
    }

    @Test
    public void lessonWithoutLinksObjectHasAllNullLinks() throws Exception {
        Map<String, String> links = LessonLinks.linksOf(new JSONObject("{\"id\":\"l1-1\"}"));
        assertEquals(3, links.size());
        assertNull(links.get("analysisMissionId"));
        assertNull(links.get("practiceTaskId"));
        assertNull(links.get("transferTaskId"));
    }

    /** The small copy of content/lessons.json in src/test/resources (same shape as the real file). */
    private static String fixture() throws Exception {
        try (InputStream in = LessonLinksTest.class.getResourceAsStream("/lesson-links/lessons-fixture.json")) {
            assertNotNull(in);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    public void lessonIdsAreReadFromTheFileInOrderAndBadEntriesSkipped() throws Exception {
        assertEquals(Arrays.asList("f-01", "f-02", "b-01", "a-01", "p-120"),
                LessonLinks.lessonIdsFromJson(fixture()));
    }

    @Test
    public void blankNonStringAndMissingIdsGiveNoIds() {
        assertTrue(LessonLinks.lessonIdsFromJson("{\"lessons\":[{\"id\":\"\"},{\"id\":1},{\"x\":1}]}").isEmpty());
    }

    @Test
    public void unknownIdsFromTheFileAreReportedNotInvented() throws Exception {
        List<String> unknown = LessonLinks.unknownLessonIdsFromJson(
                Arrays.asList("f-01", "p-121", "f-48", "p-120"), fixture());
        assertEquals(Arrays.asList("p-121", "f-48"), unknown);
    }

    @Test
    public void malformedOrMissingFileMakesEverySessionLessonUnknown() {
        List<String> session = Collections.singletonList("f-01");
        assertEquals(session, LessonLinks.unknownLessonIdsFromJson(session, "{not json"));
        assertEquals(session, LessonLinks.unknownLessonIdsFromJson(session, null));
        assertEquals(session, LessonLinks.unknownLessonIdsFromJson(session, "{\"count\":0}"));
    }

    @Test
    public void fileLinkArraysAreNotReadAsLinkFields() throws Exception {
        JSONObject first = new JSONObject(fixture()).getJSONArray("lessons").getJSONObject(0);
        Map<String, String> links = LessonLinks.linksOf(first);
        assertNull(links.get("analysisMissionId"));
        assertNull(links.get("practiceTaskId"));
        assertNull(links.get("transferTaskId"));
    }

    @Test
    public void realCurriculumResolvesItsOwnIdsAndFlagsAnInventedOne() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        CurriculumRepository repo = new CurriculumRepository(context);
        List<String> ids = repo.lessonIds();
        assertFalse(ids.isEmpty());

        List<String> unknown = LessonLinks.unknownLessonIds(
                Arrays.asList(ids.get(0), "l99-99"), ids);
        assertEquals(Collections.singletonList("l99-99"), unknown);

        // curriculum.json has no link fields yet, so every lesson's links are null and nothing is reported.
        for (String id : ids) {
            assertTrue(LessonLinks.unresolvedLinks(LessonLinks.linksOf(repo.lesson(id)),
                    Collections.<String>emptyList()).isEmpty());
        }
    }
}
