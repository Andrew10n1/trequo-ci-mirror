package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.List;

/** Written, not run (testing paused 2026-11-26). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LearnModelTest {
    private static JSONObject track(String id, int num, String stage, String... prereq) throws Exception {
        JSONObject t = new JSONObject().put("id", id).put("num", num).put("name", "N" + num);
        if (stage != null) t.put("stage", stage);
        t.put("prerequisites", new JSONArray(java.util.Arrays.asList(prereq)));
        return t;
    }

    @Test
    public void ordersByStageAndNeverGuessesUnknownStage() throws Exception {
        JSONArray tracks = new JSONArray().put(track("t1", 1, "Mastery")).put(track("t2", 2, null))
                .put(track("t3", 3, "Foundation")).put(track("t4", 4, "Analysis")).put(track("t5", 5, "Application"));
        List<JSONObject> out = LearnModel.orderByStage(tracks);
        assertEquals("t3", out.get(0).getString("id"));
        assertEquals("t5", out.get(1).getString("id"));
        assertEquals("t4", out.get(2).getString("id"));
        assertEquals("t1", out.get(3).getString("id"));
        assertEquals("t2", out.get(4).getString("id"));
        assertEquals(LearnModel.OTHER_STAGE, LearnModel.stageOf(out.get(4)));
    }

    @Test
    public void prerequisiteLabelsSkipUnknownIds() throws Exception {
        JSONArray tracks = new JSONArray().put(track("t1", 1, "Foundation")).put(track("t2", 2, "Analysis", "t1", "zz"));
        List<String> labels = LearnModel.prerequisiteLabels(tracks.getJSONObject(1), tracks);
        assertEquals(1, labels.size());
        assertEquals("Track 01 · N1", labels.get(0));
    }

    @Test
    public void resumeIndexIsFirstLessonBelowProficient() throws Exception {
        JSONObject t = new JSONObject().put("lessons", new JSONArray()
                .put(new JSONObject().put("id", "a")).put(new JSONObject().put("id", "b")));
        assertEquals(1, LearnModel.resumeIndex(t, id -> id.equals("a") ? 2 : 0));
        assertEquals(-1, LearnModel.resumeIndex(t, id -> 3));
    }
}
