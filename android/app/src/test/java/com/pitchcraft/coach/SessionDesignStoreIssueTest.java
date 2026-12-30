package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * The Builder's issue fields survive save/reopen (Lane C, Dec 2026), and a
 * plan never duplicates on re-save — the pinned lifecycle behaviour, here
 * at the store layer. JVM only.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SessionDesignStoreIssueTest {

    private static SessionDesignStore store() {
        return new SessionDesignStore(androidx.test.core.app.ApplicationProvider.getApplicationContext());
    }

    private static SessionDesignEngine.Plan planWithIssue() {
        SessionDesignEngine.Plan plan = new SessionDesignEngine.Plan();
        plan.date = "2026-12-03";
        plan.lessonId = "f-26";
        plan.matchRef = "France–Croatia 2018";
        plan.decision = "Press after the first pass";
        plan.debrief = "Rest defence held";
        return plan;
    }

    private static SessionDesignEngine.Plan savedWithSid(SessionDesignStore s, String sid) {
        for (JSONObject p : s.savedPlans()) {
            if (sid.equals(p.optString("sid", null))) return s.restorePlan(p);
        }
        return null;
    }

    @Test public void reSavingSamePlanDoesNotDuplicate() {
        SessionDesignStore s = store();
        SessionDesignEngine.Plan plan = planWithIssue();
        SessionDesignEngine.Input in = new SessionDesignEngine.Input();
        s.recordPlan(plan, in);
        s.recordPlan(plan, in);
        int count = 0;
        for (JSONObject p : s.savedPlans()) if (plan.sid.equals(p.optString("sid", null))) count++;
        assertEquals(1, count);
    }

    @Test public void issueFieldsRoundTripThroughSaveAndRestore() {
        SessionDesignStore s = store();
        SessionDesignEngine.Plan plan = planWithIssue();
        s.recordPlan(plan, new SessionDesignEngine.Input());
        SessionDesignEngine.Plan back = savedWithSid(s, plan.sid);
        assertTrue(back != null);
        assertEquals("2026-12-03", back.date);
        assertEquals("f-26", back.lessonId);
        assertEquals("France–Croatia 2018", back.matchRef);
        assertEquals("Press after the first pass", back.decision);
        assertEquals("Rest defence held", back.debrief);
    }

    @Test public void oldEntryWithoutIssueRestoresEmpty() throws Exception {
        SessionDesignStore s = store();
        JSONObject old = new JSONObject();
        old.put("sid", "sd-old");
        old.put("approach", "game-first");
        old.put("steps", new JSONArray());
        SessionDesignEngine.Plan back = s.restorePlan(old);
        assertTrue(back != null);
        assertEquals("", back.date);
        assertEquals("", back.lessonId);
        assertEquals("", back.matchRef);
        assertEquals("", back.decision);
        assertEquals("", back.debrief);
    }

    @Test public void importDraftCarriesIssueFields() throws Exception {
        SessionDesignStore s = store();
        JSONObject draft = new JSONObject();
        draft.put("version", 1);
        draft.put("source", "match-review");
        draft.put("problem", "The press breaks after the first pass");
        draft.put("principle", "Rest defence first");
        draft.put("date", "2026-12-03");
        draft.put("lessonId", "f-26");
        draft.put("matchRef", "France–Croatia 2018");
        SessionDesignEngine.Plan plan = s.importDraft(draft);
        assertEquals("2026-12-03", plan.date);
        assertEquals("f-26", plan.lessonId);
        assertEquals("France–Croatia 2018", plan.matchRef);
    }
}
