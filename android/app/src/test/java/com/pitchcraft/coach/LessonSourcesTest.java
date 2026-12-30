package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Source summaries come from each lesson's own citations and never claim one book for a mixed set. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LessonSourcesTest {
    private static JSONObject lesson(String... citations) throws Exception {
        org.json.JSONArray refs = new org.json.JSONArray();
        for (String c : citations) refs.put(new JSONObject().put("citation", c));
        return new JSONObject().put("sourceReferences", refs);
    }

    @Test public void authorVariantsMergeAndCountLessonsNotCitations() throws Exception {
        List<JSONObject> ls = new ArrayList<>();
        ls.add(lesson("Tony Charles & Stuart Rook, 101 Youth Football Coaching Sessions Vol. 2", "Tony Charles and Stuart Rook, again"));
        ls.add(lesson("Horst Wein, Spielintelligenz im Fußball", "Wein, other"));
        ls.add(lesson("Horst Wein, Spielintelligenz im Fußball"));
        assertEquals(java.util.Arrays.asList("Horst Wein (2)", "Tony Charles & Stuart Rook (1)"), LessonSources.ranked(ls));
        String line = LessonSources.line(ls, 1);
        assertTrue(line, line.startsWith("Cited in these lessons: Horst Wein (2);"));
        assertTrue(line, line.contains("and 1 more"));
    }

    @Test public void noCitationsGivesNoLine() throws Exception {
        List<JSONObject> ls = new ArrayList<>();
        ls.add(new JSONObject());
        assertEquals("", LessonSources.line(ls, 3));
    }
}
