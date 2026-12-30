package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import androidx.test.core.app.ApplicationProvider;
import java.util.HashSet;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Additive `chapters` data: every lesson of a chaptered track is in exactly
 * one chapter, in global order inside it; flat tracks have none. Counts are
 * post-B/A-migration (2026-12-24): 170 legacy lessons moved into flat
 * t10/t11 and were stripped from their old chapters, so t7 keeps only its
 * 4-lesson Pro rest (l7-20..l7-23) in its single remaining chapter.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ChaptersDataTest {
    @Test public void chaptersCoverEveryLessonOnceInGlobalOrder() throws Exception {
        JSONArray tracks = new CurriculumRepository(ApplicationProvider.getApplicationContext()).tracks();
        int chapters = 0, covered = 0;
        for (int t = 0; t < tracks.length(); t++) {
            JSONObject track = tracks.getJSONObject(t);
            String id = track.getString("id");
            JSONArray lessons = track.getJSONArray("lessons");
            JSONArray ch = track.optJSONArray("chapters");
            // t1/t5/t8 and UEFA pathway tracks t9-t11 are flat (no chapters);
            // t2/t3/t4/t6/t7 and Pro t12 are chaptered (570-lesson set).
            if (id.equals("t1") || id.equals("t5") || id.equals("t8") || id.equals("t9") || id.equals("t10") || id.equals("t11")) { assertTrue(id + " stays flat", ch == null); continue; }
            // Exact post-migration chapter counts (was 5/6/18/6/3/8 = 46
            // before the B/A move stripped moved lessons from chapters).
            int expectedChapters = id.equals("t2") ? 4 : id.equals("t3") ? 5
                    : id.equals("t4") ? 16 : id.equals("t6") ? 4
                    : id.equals("t7") ? 1 : 8; // t12
            assertTrue(id + " has chapters", ch != null);
            assertEquals(id + " chapter count", expectedChapters, ch.length());
            java.util.Map<String, Integer> pos = new java.util.HashMap<>();
            for (int i = 0; i < lessons.length(); i++) pos.put(lessons.getJSONObject(i).getString("id"), i);
            Set<String> seen = new HashSet<>();
            for (int c = 0; c < ch.length(); c++) {
                JSONObject chapter = ch.getJSONObject(c);
                assertTrue(chapter.getString("name").trim().length() > 3);
                JSONArray ids = chapter.getJSONArray("lessonIds");
                assertTrue(ids.length() > 0);
                int last = -1;
                for (int k = 0; k < ids.length(); k++) {
                    String lid = ids.getString(k);
                    assertTrue(id + " unknown lesson " + lid, pos.containsKey(lid));
                    assertTrue(id + " duplicate " + lid, seen.add(lid));
                    assertTrue(id + " chapter " + chapter.getString("name") + " out of global order at " + lid, pos.get(lid) > last);
                    last = pos.get(lid);
                }
                chapters++;
            }
            assertEquals(id + " covers every lesson", lessons.length(), seen.size());
            covered += seen.size();
        }
        assertEquals("t2/t3/t4/t6/t7/t12 chapters after B/A migration", 38, chapters);
        // 12+15+119+8+4 chaptered legacy rests + 120 Pro; the other 170
        // legacy lessons now live in flat t10/t11.
        assertEquals(278, covered);
    }

    @Test public void formatLineIsHonestAboutWhatLessonsHave() throws Exception {
        CurriculumRepository repo = new CurriculumRepository(ApplicationProvider.getApplicationContext());
        java.util.List<JSONObject> two = new java.util.ArrayList<>();
        two.add(repo.lesson("l4-1")); two.add(repo.lesson("l4-2"));
        assertEquals("Both lessons have a scene diagram, story mode, a quiz, a practical task and a critique.", LessonFormats.describe(two));
        JSONObject textOnly = new JSONObject("{\"scenes\":[{\"cap\":\"c\",\"read\":\"Text.\"}]}");
        java.util.List<JSONObject> mixed = new java.util.ArrayList<>();
        mixed.add(repo.lesson("l4-1")); mixed.add(textOnly);
        String line = LessonFormats.describe(mixed);
        assertTrue(line, line.startsWith("Both lessons have story mode."));
        assertTrue(line, line.contains("a scene diagram in 1 of 2"));
        assertEquals("", LessonFormats.describe(new java.util.ArrayList<JSONObject>()));
    }
}
