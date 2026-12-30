package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Data helpers extracted from MatchLabScreen (audit item 6, 10 Dec 2026). Goal counting by
 * team is also covered by StudyWorkbenchTest against the parsed sample; this class covers
 * the label, session and id helpers the extraction moved with it.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MatchLabDataTest {

    @Test public void goalsForTeamCountsByTeamAndHandlesNulls() {
        List<StudyMatchSample.Goal> goals = new ArrayList<>();
        StudyMatchSample.Goal cro = new StudyMatchSample.Goal();
        cro.team = "CRO";
        goals.add(cro);
        StudyMatchSample.Goal fra = new StudyMatchSample.Goal();
        fra.team = "FRA";
        goals.add(fra);
        goals.add(null);
        assertEquals(1, MatchLabData.goalsForTeam(goals, "CRO"));
        assertEquals(1, MatchLabData.goalsForTeam(goals, "FRA"));
        assertEquals(0, MatchLabData.goalsForTeam(goals, "ENG"));
        assertEquals(0, MatchLabData.goalsForTeam(null, "CRO"));
        assertEquals(0, MatchLabData.goalsForTeam(new ArrayList<>(), "CRO"));
    }

    @Test public void passNameStripsCountSuffix() {
        assertEquals("Brozovic", MatchLabData.passName("Brozovic (99)"));
        assertEquals("Brozovic", MatchLabData.passName("Brozovic"));
        assertEquals("X (1)", MatchLabData.passName("X (1) (2)"));
    }

    @Test public void mineSessionUsesLatestEventDay() throws Exception {
        JSONArray events = new JSONArray("[{\"time\":1700000000000},{\"t\":1700000001000}]");
        assertEquals(StudySession.key(1700000001000L), MatchLabData.mineSession(events));
        assertEquals(StudySession.today(), MatchLabData.mineSession(null));
        assertEquals(StudySession.today(), MatchLabData.mineSession(new JSONArray()));
    }

    @Test public void matchIdsSkipEventsWithNoTimestamp() throws Exception {
        JSONArray arr = new JSONArray("[{\"time\":1000,\"type\":\"pass\"},{\"t\":2000,\"type\":\"shot\"},{\"foo\":1}]");
        Set<String> ids = MatchLabData.matchIds(arr);
        assertEquals(2, ids.size());
        assertTrue(ids.contains(MatchReviewEngine.eventId(1000L, arr.getJSONObject(0))));
        assertTrue(ids.contains(MatchReviewEngine.eventId(2000L, arr.getJSONObject(1))));
        assertTrue(MatchLabData.matchIds(null).isEmpty());
        assertTrue(MatchLabData.matchIds(new JSONArray()).isEmpty());
    }
}
