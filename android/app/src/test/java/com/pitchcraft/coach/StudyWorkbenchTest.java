package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * The study workbench: the France–Croatia sample parses from real StatsBomb data, the pitch-map
 * geometry plots the log honestly, moments and clips carry their session and stay with their
 * match, and the session key is the calendar date.
 *
 * The embedded excerpt below is three REAL shots from the bundled asset
 * (study_france_croatia_2018.json): Vida 20', Rakitic 23', Perisic 27' — copied verbatim, not
 * invented. The full asset's totals (23 shots, 846 passes, 6 goals, xG 1.098 / 1.48) are
 * verified at packaging time against the StatsBomb source, not here: loading the asset needs
 * an Activity, and this test covers pure logic only, like the views it supports.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class StudyWorkbenchTest {

    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) { return map.containsKey(key) ? map.get(key) : fallback; }
        public void put(String key, String value) { map.put(key, value); }
    }

    /** Three real shots from the asset, plus the one real goal among them. No passes in the excerpt. */
    private static final String EXCERPT = "{"
            + "\"source\":\"StatsBomb Open Data (statsbomb/open-data), competition 43 season 3, match 8658.\","
            + "\"match\":{\"home\":\"France\",\"away\":\"Croatia\",\"homeScore\":4,\"awayScore\":2,"
            + "\"date\":\"2018-07-15\",\"stage\":\"Final\",\"competition\":\"World Cup 2018\","
            + "\"stadium\":\"Luzhniki\",\"referee\":\"N\\u00e9stor Fabi\\u00e1n Pitana\","
            + "\"homeManager\":\"Didier Deschamps\",\"awayManager\":\"Zlatko Dali\\u0107\","
            + "\"homeFormation\":\"4-4-2\",\"awayFormation\":\"4-3-3\","
            + "\"minuteNote\":\"Minutes are StatsBomb event minutes.\"},"
            + "\"players\":[\"Domagoj Vida\",\"Ivan Rakiti\\u0107\",\"Ivan Peri\\u0161i\\u0107\"],"
            + "\"shots\":["
            + "{\"m\":20,\"t\":\"00:20:51.227\",\"team\":\"CRO\",\"player\":\"Domagoj Vida\",\"x\":112.0,\"y\":49.0,\"ex\":119.0,\"ey\":36.6,\"xg\":0.128,\"outcome\":\"Off T\",\"kind\":\"Open Play\",\"body\":\"Head\"},"
            + "{\"m\":23,\"t\":\"00:23:34.907\",\"team\":\"CRO\",\"player\":\"Ivan Rakiti\\u0107\",\"x\":108.0,\"y\":29.0,\"ex\":120.0,\"ey\":47.5,\"xg\":0.0695,\"outcome\":\"Off T\",\"kind\":\"Open Play\",\"body\":\"Left Foot\"},"
            + "{\"m\":27,\"t\":\"00:27:53.880\",\"team\":\"CRO\",\"player\":\"Ivan Peri\\u0161i\\u0107\",\"x\":105.0,\"y\":32.0,\"ex\":120.0,\"ey\":43.6,\"xg\":0.0839,\"outcome\":\"Goal\",\"kind\":\"Open Play\",\"body\":\"Left Foot\"}"
            + "],"
            + "\"goals\":[{\"m\":27,\"broadcast\":28,\"team\":\"CRO\",\"scorer\":\"Ivan Peri\\u0161i\\u0107\",\"how\":\"Open Play\",\"xg\":0.0839}],"
            + "\"passes\":[]"
            + "}";

    @Test
    public void sampleParsesRealShotsAndGoal() {
        StudyMatchSample s = StudyMatchSample.parse(EXCERPT);
        assertTrue(s.loaded());
        assertEquals("France", s.home);
        assertEquals("Croatia", s.away);
        assertEquals(4, s.homeScore);
        assertEquals(2, s.awayScore);
        assertEquals("Final", s.stage);
        assertEquals(3, s.shots.size());
        assertEquals(3, s.shotsFor("CRO").size());
        assertEquals(0, s.shotsFor("FRA").size());
        assertEquals(1, s.goals.size());
        assertEquals("Ivan Peri\u0161i\u0107", s.goals.get(0).scorer);
        assertEquals(27, s.goals.get(0).minute);
        assertEquals(28, s.goals.get(0).broadcast);
        assertEquals(0.0839, s.goals.get(0).xg, 0.0001);
    }

    @Test
    public void goalsForTeamCountsTheOwnGoalForItsTeam() {
        // T3 (4 Dec 2026): the data table's Goals row counts parsed goals by team. The excerpt
        // holds one goal, Croatia's — France counts 0, never an invented goal.
        StudyMatchSample s = StudyMatchSample.parse(EXCERPT);
        assertEquals(1, MatchLabData.goalsForTeam(s.goals, "CRO"));
        assertEquals(0, MatchLabData.goalsForTeam(s.goals, "FRA"));
        assertEquals(0, MatchLabData.goalsForTeam(null, "FRA"));
        assertEquals(0, MatchLabData.goalsForTeam(new ArrayList<>(), "CRO"));
    }

    @Test
    public void sampleShotCoordinatesAndXgAreReal() {
        StudyMatchSample s = StudyMatchSample.parse(EXCERPT);
        StudyMatchSample.Shot vida = s.shots.get(0);
        assertEquals("Domagoj Vida", vida.player);
        assertEquals(20, vida.minute);
        assertEquals(112.0 / 120.0, vida.x01(), 0.0001);
        assertEquals(49.0 / 80.0, vida.y01(), 0.0001);
        assertEquals(0.128, vida.xg, 0.0001);
        assertFalse(vida.goal());
        StudyMatchSample.Shot perisic = s.shots.get(2);
        assertTrue(perisic.goal());
        double xg = 0;
        for (StudyMatchSample.Shot sh : s.shots) xg += sh.xg;
        assertEquals(0.128 + 0.0695 + 0.0839, xg, 0.0001);
        assertEquals("sample:shot:27:Ivan Peri\u0161i\u0107", StudyMatchSample.shotId(perisic));
    }

    @Test
    public void sampleDecisiveFallsBackToFirstShotWithoutPogbaGoal() {
        StudyMatchSample s = StudyMatchSample.parse(EXCERPT);
        // The excerpt has no Pogba goal, so the default is the first shot — never an invented one.
        assertEquals("Domagoj Vida", s.decisiveDefault().player);
        assertEquals(0, s.passesFor("CRO", null).size());
        assertEquals("study:fra-cro-2018", StudyMatchSample.MATCH_ID);
    }

    @Test
    public void sampleParseNeverInventsOnBadInput() {
        assertFalse(StudyMatchSample.parse(null).loaded());
        assertFalse(StudyMatchSample.parse("").loaded());
        assertFalse(StudyMatchSample.parse("nope").loaded());
        assertFalse(StudyMatchSample.parse("{}").loaded());
    }

    @Test
    public void plotPointsSitAtThirdCentresWithGoldenStagger() {
        List<MatchDataReport.Event> events = new ArrayList<>();
        events.add(new MatchDataReport.Event("shot", "us", "Defensive third", 10));
        events.add(new MatchDataReport.Event("shot", "us", "Defensive third", 20));
        events.add(new MatchDataReport.Event("shot", "them", "Attacking third", 30));
        events.add(new MatchDataReport.Event("press", "us", "Middle third", 40));
        events.add(new MatchDataReport.Event("shot", "us", "", 50));
        MatchDataReport r = MatchDataReport.of(events);
        List<MatchDataReport.PlotPoint> pts = r.plotPoints();
        assertEquals(5, pts.size());
        assertEquals(1.0 / 6, pts.get(0).x, 0.0001);
        assertEquals(5.0 / 6, pts.get(2).x, 0.0001);
        assertEquals(0.5, pts.get(3).x, 0.0001);
        assertEquals(0.5, pts.get(4).x, 0.0001); // no zone falls back to the middle third
        // The stagger is deterministic: first in a third sits at 0.16, the next at 0.16 + 0.68 * 0.618...
        assertEquals(0.16, pts.get(0).y, 0.0001);
        assertEquals(0.16 + 0.68 * 0.61803398875, pts.get(1).y, 0.0001);
        for (MatchDataReport.PlotPoint p : pts) assertTrue(p.y >= 0.16 && p.y <= 0.84);
        assertTrue(pts.get(0).timed);
    }

    @Test
    public void plotPointsKeepGoalsAndUntimedEventsHonest() {
        List<MatchDataReport.Event> events = new ArrayList<>();
        events.add(new MatchDataReport.Event("Goal", "us", "Attacking third", 58));
        events.add(new MatchDataReport.Event("press", "them", "Middle third", 0));
        List<MatchDataReport.PlotPoint> pts = MatchDataReport.of(events).plotPoints();
        assertTrue(pts.get(0).goal);
        assertFalse(pts.get(1).goal);
        assertFalse(pts.get(1).timed); // no minute: plotted by third, never as if timed
        assertEquals(0, pts.get(1).xg, 0.0); // a hand-logged event carries no xG
        assertEquals("Attacking third", MatchDataReport.thirdName(2));
        assertEquals("Defensive third", MatchDataReport.thirdName(0));
        assertEquals("Middle third", MatchDataReport.thirdName(1));
    }

    @Test
    public void bandHeightsNormaliseAndHeatCountsPerThird() {
        List<MatchDataReport.Event> events = new ArrayList<>();
        events.add(new MatchDataReport.Event("press", "us", "Defensive third", 5));
        events.add(new MatchDataReport.Event("press", "us", "Defensive third", 10));
        events.add(new MatchDataReport.Event("press", "them", "Attacking third", 80));
        MatchDataReport r = MatchDataReport.of(events);
        float[] h = r.bandHeights();
        assertEquals(1.0f, h[0], 0.001f);
        assertEquals(0.5f, h[5], 0.001f);
        assertEquals(0.0f, h[2], 0.001f);
        assertEquals(2, r.heat(0, 0));
        assertEquals(1, r.heat(2, 5));
        assertEquals(0, r.heat(0, 1));
        assertEquals(0, r.heat(3, 0));
        assertEquals(0, r.heat(0, 6));
        assertEquals(2, r.zoneCount("us", 0));
        assertEquals(1, r.zoneCount("them", 2));
        assertEquals(0, r.zoneCount("us", 2));
    }

    @Test
    public void momentsStayWithTheirMatchAndSession() {
        MapStore map = new MapStore();
        StudyMomentStore store = new StudyMomentStore(map);
        Set<String> ids = new HashSet<>();
        ids.add("e1");
        ids.add("e2");
        StudyMomentStore.Moment saved = store.add("Press won", "us", 12, 0.8, 0.3,
                "Won it high", ids, "2026-12-03");
        assertNotNull(saved);
        assertEquals(1, store.count());
        assertEquals(1, store.forMatch(new HashSet<>(java.util.Arrays.asList("e2", "e9"))).size());
        assertEquals(0, store.forMatch(new HashSet<>(java.util.Arrays.asList("other"))).size());
        assertEquals(0, store.forMatch(new HashSet<>()).size());
        // The session survives a write/read round trip.
        StudyMomentStore.Moment back = StudyMomentStore.parse(map.get(StudyMomentStore.KEY, "")).get(0);
        assertEquals("2026-12-03", back.session);
        assertEquals("Press won · 12' · Won it high", StudyMomentStore.line(back));
        assertEquals(2, StudyMomentStore.thirdOf(0.8));
        assertEquals(0, StudyMomentStore.thirdOf(0.1));
        assertEquals(1, StudyMomentStore.thirdOf(0.5));
        store.remove(saved.id);
        assertEquals(0, store.count());
    }

    @Test
    public void momentStoreRejectsEmptyTypeAndUnreadableJson() {
        StudyMomentStore store = new StudyMomentStore(new MapStore());
        assertNull(store.add("  ", "us", 10, 0.5, 0.5, "note", new HashSet<>()));
        assertEquals(0, StudyMomentStore.parse("nope").size());
        assertEquals(0, StudyMomentStore.parse("{\"moments\":[{\"id\":\"a\"}]}").size());
    }

    @Test
    public void clipNearestToAndSessionRoundTrip() {
        MapStore map = new MapStore();
        MatchClipStore store = new MatchClipStore(map);
        Set<String> ids = new HashSet<>(java.util.Arrays.asList("e1"));
        store.add("Early", "content://video/1", 10, ids);
        MatchClipStore.Clip mid = store.add("Their second goal", "content://video/2", 63, ids, "2026-12-03");
        store.add("Late", "content://video/3", 90, ids);
        assertEquals(mid.id, store.nearestTo(60).id);
        assertEquals("content://video/1", store.nearestTo(0).uri);
        assertEquals("content://video/3", store.nearestTo(120).uri);
        MatchClipStore.Clip back = MatchClipStore.parse(map.get(MatchClipStore.KEY, "")).get(1);
        assertEquals("2026-12-03", back.session);
        assertEquals("", MatchClipStore.parse(map.get(MatchClipStore.KEY, "")).get(0).session);
    }

    @Test
    public void sessionKeyIsTheCalendarDate() {
        String today = StudySession.today();
        assertTrue(today.matches("\\d{4}-\\d{2}-\\d{2}"));
        assertTrue(StudySession.isToday(today));
        assertFalse(StudySession.isToday("2000-01-01"));
        assertEquals("3 December 2026", StudySession.display("2026-12-03"));
        assertEquals("garbage", StudySession.display("garbage"));
        assertEquals("", StudySession.display(""));
    }
}
