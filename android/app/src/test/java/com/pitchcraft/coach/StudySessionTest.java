package com.pitchcraft.coach;

import static org.junit.Assert.*;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.HashMap;
import java.util.Map;

/**
 * The study session: the link between a curated match and its StatsBomb data, saved and
 * loaded whole, and its video seek. Events live in the StatsBomb store, never in the
 * session — so these tests pin the link, not the data.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class StudySessionTest {

    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) { return map.containsKey(key) ? map.get(key) : fallback; }
        public void put(String key, String value) { map.put(key, value); }
    }

    private static StudyMatches.Match curatedFranceCroatia() {
        StudyMatches.Match m = new StudyMatches.Match();
        m.id = "fra-cro-2018-final";
        m.home = "France";
        m.away = "Croatia";
        m.date = "2018-07-15";
        m.youtubeId = "7Fau-IwbuJc";
        m.kind = StudyMatches.KIND_FULL_MATCH;
        return m;
    }

    private static StatsBombStore.Match dataFranceCroatia() throws Exception {
        JSONObject match = new JSONObject();
        match.put("id", 8658);
        match.put("date", "2018-07-15");
        match.put("home_team", "France");
        match.put("away_team", "Croatia");
        match.put("home_score", 4);
        match.put("away_score", 2);
        JSONObject file = new JSONObject();
        file.put("format", "statsbomb-sample.v1");
        file.put("sample", true);
        file.put("match", match);
        JSONArray events = new JSONArray();
        JSONObject shot = new JSONObject();
        shot.put("id", "s1");
        shot.put("type", new JSONObject().put("name", "Shot"));
        shot.put("team", new JSONObject().put("name", "France"));
        shot.put("period", 1);
        shot.put("minute", 18);
        shot.put("second", 30);
        shot.put("location", new JSONArray().put(102).put(40));
        shot.put("shot", new JSONObject().put("outcome", new JSONObject().put("name", "Goal")));
        events.put(shot);
        file.put("events", events);
        return StatsBombStore.parseMatch(file.toString());
    }

    @Test
    public void linkJoinsCuratedMatchToItsDataByFixture() throws Exception {
        StatsBombStore.Match data = dataFranceCroatia();
        assertNotNull(data);
        assertEquals(8658, data.id);
        StudySession s = StudySession.link(curatedFranceCroatia(),
                java.util.Collections.singletonList(data));
        assertEquals("8658", s.id);
        assertEquals(8658, s.statsBombMatchId);
        assertEquals("fra-cro-2018-final", s.curatedId);
        assertEquals("France v Croatia", s.title());
        assertEquals("7Fau-IwbuJc", s.videoId);
        assertEquals("France", s.focusTeam);
    }

    @Test
    public void linkWithoutDataFallsBackToTheVideoId() {
        StudySession s = StudySession.link(curatedFranceCroatia(), new java.util.ArrayList<>());
        assertEquals("7Fau-IwbuJc", s.id);
        assertEquals(0, s.statsBombMatchId);
        assertFalse(s.hasData(new StatsBombStore(new MapStore())));
        assertFalse(s.isReady(new StatsBombStore(new MapStore())));
        assertTrue(s.hasYouTube());
    }

    @Test
    public void sessionIsReadyWhenDataAndVideoMeet() throws Exception {
        MapStore map = new MapStore();
        StatsBombStore sbStore = new StatsBombStore(map);
        StatsBombStore.Match data = dataFranceCroatia();
        sbStore.save(StatsBombStore.toJson(data).toString());
        StudySession s = StudySession.link(curatedFranceCroatia(), sbStore.all());
        assertTrue(s.hasData(sbStore));
        assertTrue(s.isReady(sbStore));
        assertEquals(1, s.events(sbStore).size());
        assertTrue(StatsBombStore.isGoal(s.events(sbStore).get(0)));
    }

    @Test
    public void seekAddsTheKickoffOffset() throws Exception {
        StatsBombStore.Match data = dataFranceCroatia();
        StudySession s = StudySession.forCurated(curatedFranceCroatia(), data, "France");
        s.kickoffOffsetMs = 45_000;
        // 18:30 on the match clock, 45 seconds into the video before kick-off.
        assertEquals(45_000 + 18 * 60_000 + 30_000, s.seekMsFor(data.events.get(0)));
        s.kickoffOffsetMs = 0;
        assertEquals(18 * 60_000 + 30_000, s.seekMsFor(data.events.get(0)));
    }

    @Test
    public void jsonRoundTripKeepsTheLink() throws Exception {
        StudySession s = StudySession.link(curatedFranceCroatia(),
                java.util.Collections.singletonList(dataFranceCroatia()));
        s.kickoffOffsetMs = 30_000;
        StudySession back = StudySession.fromJson(s.toJson());
        assertEquals(s.id, back.id);
        assertEquals("8658", back.id);
        assertEquals("fra-cro-2018-final", back.curatedId);
        assertEquals(8658, back.statsBombMatchId);
        assertEquals("France v Croatia", back.title());
        assertEquals("7Fau-IwbuJc", back.videoId);
        assertEquals(30_000, back.kickoffOffsetMs);
    }

    @Test
    public void toStudyMatchSharesTheLogLanesId() throws Exception {
        StudySession s = StudySession.link(curatedFranceCroatia(),
                java.util.Collections.singletonList(dataFranceCroatia()));
        StudyLogStore.StudyMatch current = s.toStudyMatch();
        assertEquals("8658", current.id);
        assertEquals("France v Croatia", current.title);
        assertEquals("7Fau-IwbuJc", current.youtubeVideoId);
    }

    @Test
    public void storeSavesLoadsAndRemovesById() throws Exception {
        StudySessionStore store = new StudySessionStore(new MapStore());
        assertEquals(0, store.count());
        StudySession s = StudySession.link(curatedFranceCroatia(),
                java.util.Collections.singletonList(dataFranceCroatia()));
        assertTrue(store.save(s));
        assertEquals(1, store.count());
        StudySession loaded = store.load("8658");
        assertNotNull(loaded);
        assertEquals("France v Croatia", loaded.title());
        assertNull(store.load("sb-unknown"));
        // Saving again replaces instead of duplicating.
        assertTrue(store.save(s));
        assertEquals(1, store.count());
        store.remove("8658");
        assertEquals(0, store.count());
    }

    @Test
    public void clockBridgeHoldsTheLastPublishedClock() {
        StudyClockBridge.clear();
        assertEquals(-1, StudyClockBridge.live().currentPositionMs());
        assertFalse(StudyClockBridge.live().isPlaying());
        StudyClockBridge.publishFixed(63_000, 5_400_000);
        assertEquals(63_000, StudyClockBridge.live().currentPositionMs());
        assertEquals(5_400_000, StudyClockBridge.live().durationMs());
        StudyClockBridge.clear();
        assertEquals(-1, StudyClockBridge.live().currentPositionMs());
    }

    @Test
    public void forImportedBuildsDataSession() throws Exception {
        ImportedMatches.Record rec = new ImportedMatches.Record();
        rec.sourceId = "statsbomb";
        rec.sourceMatchId = "8658";
        rec.storeMatchId = 8658;
        rec.homeTeam = "France";
        rec.awayTeam = "Croatia";
        rec.youtubeId = "7Fau-IwbuJc";
        StudySession s = StudySession.forImported(rec, dataFranceCroatia());
        assertEquals("8658", s.id);
        assertEquals(8658, s.statsBombMatchId);
        assertEquals("France v Croatia", s.title());
        assertEquals("7Fau-IwbuJc", s.videoId);
        assertEquals("France", s.focusTeam);
        assertEquals("", s.curatedId);
    }

    @Test
    public void forImportedVideoOnlyUsesVideoId() {
        ImportedMatches.Record rec = new ImportedMatches.Record();
        rec.sourceId = "fixture";
        rec.sourceMatchId = "f1";
        rec.homeTeam = "Arsenal FC";
        rec.awayTeam = "Manchester City FC";
        rec.videoOnly = true;
        rec.youtubeId = "dQw4w9WgXcQ";
        StudySession s = StudySession.forImported(rec, null);
        assertEquals("dQw4w9WgXcQ", s.id);
        assertEquals(0, s.statsBombMatchId);
        assertEquals("Arsenal FC v Manchester City FC", s.title());
        assertTrue(s.hasYouTube());
    }
}
