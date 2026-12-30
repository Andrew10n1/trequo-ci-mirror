package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Freeze-frame shot analysis + guided mission (Match Lab M2, 12 Dec 2026).
 * Geometry fixtures are hand-computed in the comments; the bundled-sample test
 * pins the honest absence (23 shots, zero freeze frames — trimming dropped them).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class FreezeFrameShotTest {

    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) {
            return map.containsKey(key) ? map.get(key) : fallback;
        }
        public void put(String key, String value) { map.put(key, value); }
    }

    private static StatsBombStore.FreezePlayer player(String name, String position,
                                                      boolean teammate, double x, double y) {
        StatsBombStore.FreezePlayer f = new StatsBombStore.FreezePlayer();
        f.player = name;
        f.position = position;
        f.teammate = teammate;
        f.x = x;
        f.y = y;
        return f;
    }

    /**
     * Shooter (108,40), goal centre (120,40): distance 12 yd.
     * Angle: vectors (12,-4),(12,4), cos = (144-16)/160 = 0.8, angle 36.87°.
     * Lane is the horizontal segment y=40, x in (108,120), half-width 2 yd:
     *  - A (114,40): on the segment, 6 yd away -> in lane.
     *  - B (114,43): 3 yd off the segment -> not in lane.
     *  - C (102,40): behind the shooter -> never between shooter and goal.
     * Nearest opponent outfielder: A and C tie at 6.0 yd; A is listed first and
     * a strict less-than keeps A. Goalkeeper (118,42): 2 yd off line, +2 centre.
     */
    private static StatsBombStore.Event fixtureShot() {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.id = "shot-1";
        e.type = "Shot";
        e.team = "France";
        e.player = "Shooter";
        e.minute = 58;
        e.period = 2;
        e.x = 108.0;
        e.y = 40.0;
        e.xg = 0.40;
        e.outcome = "Saved";
        e.bodyPart = "Right Foot";
        e.shotTechnique = "Normal";
        e.shotType = "Open Play";
        e.firstTime = Boolean.TRUE;
        e.underPressure = Boolean.TRUE;
        e.playPattern = "From Counter";
        e.freezeFrame.add(player("Mate", "Left Wing", true, 100, 30));
        e.freezeFrame.add(player("A", "Right Center Back", false, 114, 40));
        e.freezeFrame.add(player("B", "Left Center Back", false, 114, 43));
        e.freezeFrame.add(player("C", "Right Back", false, 102, 40));
        e.freezeFrame.add(player("Keeper", "Goalkeeper", false, 118, 42));
        return e;
    }

    @Test
    public void laneNearestAndGoalkeeperAreHandComputed() {
        FreezeFrameShot.Analysis a = FreezeFrameShot.analyse(fixtureShot());
        assertNotNull(a);
        assertTrue(a.freezeAvailable);
        assertEquals(1, a.teammatesInFrame);
        assertEquals(4, a.opponentsInFrame);
        assertEquals(1, a.laneDefenders.size());
        assertEquals("A", a.laneDefenders.get(0).player);
        assertEquals("A", a.nearestDefender.player);
        assertEquals(6.0, a.nearestDefenderYards, 0.001);
        assertEquals("Keeper", a.goalkeeper.player);
        assertEquals(2.0, a.goalkeeperOffLineYards, 0.001);
        assertEquals(2.0, a.goalkeeperOffCentreYards, 0.001);
        assertEquals(12.0, a.distanceYards, 0.001);
        assertEquals(36.87, a.angleDegrees, 0.05);
        assertTrue("xG 0.40 >= derived 0.30 threshold", a.bigChanceProfile);
        assertTrue(a.contextLine().contains("first time"));
        assertTrue(a.contextLine().contains("under pressure"));
        assertTrue(a.contextLine().contains("big-chance profile, derived"));
        assertTrue(a.freezeLine().contains("1 defender in the shooting lane (A)"));
    }

    @Test
    public void absentFrameIsHonestNeverInvented() {
        StatsBombStore.Event e = fixtureShot();
        e.freezeFrame.clear();
        e.x = 90.0;
        e.y = 20.0;
        e.xg = 0.05;
        e.outcome = "Off T";
        FreezeFrameShot.Analysis a = FreezeFrameShot.analyse(e);
        assertNotNull(a);
        assertFalse(a.freezeAvailable);
        assertNull(a.nearestDefender);
        assertNull(a.goalkeeper);
        assertTrue(a.laneDefenders.isEmpty());
        assertFalse(a.bigChanceProfile);
        // sqrt(30^2 + 20^2) = 36.06 yd.
        assertEquals(36.06, a.distanceYards, 0.01);
        assertTrue(a.freezeLine().contains("No freeze frame in this file"));
        assertTrue(a.freezeLine().contains("nothing is estimated"));
        assertNull(FreezeFrameShot.analyse(null));
        StatsBombStore.Event pass = fixtureShot();
        pass.type = "Pass";
        assertNull(FreezeFrameShot.analyse(pass));
    }

    @Test
    public void parserKeepsFreezeAndContextAndRoundTrips() throws Exception {
        String raw = "{\"id\":\"s1\",\"type\":{\"name\":\"Shot\"},"
                + "\"team\":{\"name\":\"France\"},\"player\":{\"name\":\"Shooter\"},"
                + "\"minute\":58,\"second\":3,\"period\":2,\"location\":[108,40],"
                + "\"under_pressure\":true,\"play_pattern\":{\"name\":\"From Counter\"},"
                + "\"shot\":{\"statsbomb_xg\":0.4,\"technique\":{\"name\":\"Volley\"},"
                + "\"type\":{\"name\":\"Open Play\"},\"outcome\":{\"name\":\"Saved\"},"
                + "\"body_part\":{\"name\":\"Right Foot\"},\"first_time\":true,"
                + "\"freeze_frame\":[{\"location\":[114,40],"
                + "\"player\":{\"name\":\"A\"},\"position\":{\"name\":\"Right Center Back\"},"
                + "\"teammate\":false},{\"location\":[118,42],"
                + "\"player\":{\"name\":\"Keeper\"},\"position\":{\"name\":\"Goalkeeper\"},"
                + "\"teammate\":false}]}}";
        StatsBombStore.Event e = StatsBombStore.parseEvent(new JSONObject(raw));
        assertNotNull(e);
        assertEquals("Volley", e.shotTechnique);
        assertEquals("Open Play", e.shotType);
        assertEquals(Boolean.TRUE, e.firstTime);
        assertEquals(Boolean.TRUE, e.underPressure);
        assertEquals(2, e.freezeFrame.size());
        assertEquals("A", e.freezeFrame.get(0).player);
        assertTrue(e.freezeFrame.get(1).isGoalkeeper());

        StatsBombStore.Event back = StatsBombStore.parseEvent(StatsBombStore.eventToJson(e));
        assertNotNull(back);
        assertEquals("Volley", back.shotTechnique);
        assertEquals(Boolean.TRUE, back.firstTime);
        assertEquals(Boolean.TRUE, back.underPressure);
        assertEquals(2, back.freezeFrame.size());
        assertEquals(114.0, back.freezeFrame.get(0).x, 0.001);
    }

    @Test
    public void jsonNullFieldsReadAsAbsentNotTheStringNull() throws Exception {
        String raw = "{\"type\":\"Shot\",\"team\":\"France\",\"player\":\"Shooter\","
                + "\"x\":108,\"y\":40,\"bodyPart\":null,\"shotTechnique\":null,"
                + "\"firstTime\":null,\"underPressure\":null}";
        StatsBombStore.Event e = StatsBombStore.parseEvent(new JSONObject(raw));
        assertNotNull(e);
        assertEquals("", e.bodyPart);
        assertEquals("", e.shotTechnique);
        assertNull(e.firstTime);
        assertNull(e.underPressure);
        assertTrue(e.freezeFrame.isEmpty());
    }

    @Test
    public void missionGradesAgainstOutcomeXgAndNamedCue() {
        FreezeFrameShot.Analysis a = FreezeFrameShot.analyse(fixtureShot());
        assertEquals(FreezeFrameShot.Call.SAVE, FreezeFrameShot.actualCall(a.shot));

        FreezeFrameShot.Grade right = FreezeFrameShot.grade(
                a, FreezeFrameShot.Call.SAVE, 2, FreezeFrameShot.Reason.LANE);
        assertTrue(right.correct);
        assertTrue(right.explain.contains("Provider xG 0.40"));
        assertTrue(right.explain.contains("1 defender(s) stood in it"));

        FreezeFrameShot.Grade sureWrong = FreezeFrameShot.grade(
                a, FreezeFrameShot.Call.GOAL, 3, FreezeFrameShot.Reason.GOALKEEPER);
        assertFalse(sureWrong.correct);
        assertTrue(sureWrong.explain.contains("You were sure"));
        assertTrue(sureWrong.explain.contains("2.0 yd off the line"));

        StatsBombStore.Event noFrame = fixtureShot();
        noFrame.freezeFrame.clear();
        FreezeFrameShot.Grade unavailableCue = FreezeFrameShot.grade(
                FreezeFrameShot.analyse(noFrame), FreezeFrameShot.Call.MISS, 1,
                FreezeFrameShot.Reason.NEAREST_DEFENDER);
        assertTrue(unavailableCue.explain.contains("that cue was not available"));
    }

    @Test
    public void missionRotationWorkedExampleAndBaseRate() {
        List<FreezeFrameShot.Analysis> all = new ArrayList<>();
        for (String outcome : Arrays.asList("Saved", "Off T", "Goal", "Off T")) {
            StatsBombStore.Event e = fixtureShot();
            e.outcome = outcome;
            all.add(FreezeFrameShot.analyse(e));
        }
        // Commonest call class is MISS, 2 of 4.
        assertEquals(0.5, FreezeFrameShot.baseRate(all), 0.001);
        FreezeFrameShot.Mission m0 = FreezeFrameShot.mission(all, 0);
        assertNotNull(m0);
        assertEquals("Saved", m0.attempt.shot.outcome);
        assertEquals("Off T", m0.workedExample.shot.outcome);
        FreezeFrameShot.Mission m1 = FreezeFrameShot.mission(all, 1);
        assertEquals("Off T", m1.attempt.shot.outcome);
        assertEquals("Saved", m1.workedExample.shot.outcome);
        assertTrue(FreezeFrameShot.workedExampleLine(m0.workedExample)
                .contains("Worked example"));
        assertNull(FreezeFrameShot.mission(all.subList(0, 1), 0));
        assertEquals(-1.0, FreezeFrameShot.baseRate(new ArrayList<>()), 0.001);
    }

    @Test
    public void evidenceStoreDerivesCorrectnessAndRefusesCorruptBlob() {
        MapStore map = new MapStore();
        FreezeFrameShot.Store store = new FreezeFrameShot.Store(map);
        assertEquals(-1.0, store.rollingRate(), 0.001);
        assertTrue(store.record(8658, "s1", FreezeFrameShot.Call.SAVE,
                FreezeFrameShot.Call.SAVE, 2, FreezeFrameShot.Reason.LANE, true, 0.4, 1L));
        assertTrue(store.record(8658, "s2", FreezeFrameShot.Call.GOAL,
                FreezeFrameShot.Call.MISS, 3, FreezeFrameShot.Reason.GOALKEEPER,
                false, null, 2L));
        assertEquals(2, store.count());
        assertEquals(1, store.correctCount());
        assertEquals(0.5, store.rollingRate(), 0.001);

        map.map.put(FreezeFrameShot.Store.KEY, "{corrupt");
        assertFalse(store.record(8658, "s3", FreezeFrameShot.Call.GOAL,
                FreezeFrameShot.Call.GOAL, 1, FreezeFrameShot.Reason.LANE, true, 0.9, 3L));
        assertEquals("{corrupt", map.map.get(FreezeFrameShot.Store.KEY));
    }

    @Test
    public void threeStagesFadeScaffoldingOnEvidence() {
        assertEquals(FreezeFrameShot.Stage.GUIDED, FreezeFrameShot.stageFor(0));
        assertEquals(FreezeFrameShot.Stage.GUIDED,
                FreezeFrameShot.stageFor(FreezeFrameShot.GUIDED_ROUNDS - 1));
        assertEquals(FreezeFrameShot.Stage.TRY_ON_MY_OWN,
                FreezeFrameShot.stageFor(FreezeFrameShot.GUIDED_ROUNDS));
        assertTrue(FreezeFrameShot.stageLine(0).contains("Stage 1 of 3"));
        assertTrue(FreezeFrameShot.stageLine(99).contains("Stage 2 of 3"));
        assertTrue(FreezeFrameShot.stageLine(99).contains("feedback"));
        String prompts = FreezeFrameShot.guidedPrompts(
                FreezeFrameShot.analyse(fixtureShot()));
        assertTrue(prompts.contains("gold-ringed defenders in the lane"));
        assertTrue(prompts.contains("squared goalkeeper"));
    }

    @Test
    public void bundledSampleHasNoFreezeFramesAndSaysSo() throws Exception {
        String[] paths = {
            "src/main/assets/statsbomb/sample-france-croatia-2018-final.json",
            "android/app/src/main/assets/statsbomb/sample-france-croatia-2018-final.json",
            "app/src/main/assets/statsbomb/sample-france-croatia-2018-final.json",
        };
        File found = null;
        for (String p : paths) {
            File f = new File(p);
            if (f.isFile()) { found = f; break; }
        }
        assertNotNull("bundled sample not found from " + new File(".").getAbsolutePath(), found);
        String json = new String(Files.readAllBytes(found.toPath()), StandardCharsets.UTF_8);
        StatsBombStore.Match match = StatsBombStore.parseMatch(json);
        assertNotNull(match);
        List<FreezeFrameShot.Analysis> all = FreezeFrameShot.analyses(match.events);
        assertEquals(23, all.size());
        int firstTime = 0;
        for (FreezeFrameShot.Analysis a : all) {
            assertFalse("trimmed sample dropped freeze frames", a.freezeAvailable);
            assertNull("sample carries no under_pressure", a.shot.underPressure);
            assertFalse("technique survives trimming", a.shot.shotTechnique.isEmpty());
            if (Boolean.TRUE.equals(a.shot.firstTime)) firstTime++;
        }
        assertEquals(6, firstTime);
        assertTrue(FreezeFrameShot.summaryLine(all).contains("none with a freeze frame"));
    }
}
