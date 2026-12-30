package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Lane D bug-scan regressions (2026-12-24): board/lesson/quiz/content. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LaneDBugscanTest {

    @Test public void coachSetupAcceptsTrailingSlashTutorEndpoint() {
        assertEquals(CoachApi.Setup.READY_INSTALL_TOKEN,
                CoachApi.setupState("https://example.com/api/tutor/", "", ""));
        assertEquals(CoachApi.Setup.READY_INSTALL_TOKEN,
                CoachApi.setupState("https://example.com/api/tutor", "", ""));
    }

    @Test public void coachErrorReplyIsCapped() {
        StringBuilder big = new StringBuilder();
        for (int i = 0; i < 5000; i++) big.append('x');
        try {
            CoachApi.replyFromResponse("{\"reply\":\"" + big + "\"}", 503);
            fail("expected throw");
        } catch (IllegalStateException e) {
            assertTrue(e.getMessage().length() <= 500);
        }
    }

    @Test public void boardStateClampsAndSanitisesCoordinates() {
        BoardState s = new BoardState(
                Collections.singletonList(new BoardState.Player(7, Float.NaN, 2f)),
                -1f, Float.POSITIVE_INFINITY, "d", null);
        assertEquals(0.5f, s.players.get(0).x, 0.001f);
        assertEquals(1f, s.players.get(0).y, 0.001f);
        assertEquals(0f, s.ballX, 0.001f);
        assertEquals(1f, s.ballY, 0.001f);
        assertEquals(0, new BoardState(null, 0.5f, 0.5f, "d", null).players.size());
    }

    @Test public void separateParksNaNMarkersAndMetresClamp() {
        double[][] ours = {{Double.NaN, Double.NaN}, {50, 30}};
        BoardFormations.separate(ours, new double[0][2]);
        assertTrue(!Double.isNaN(ours[0][0]) && !Double.isNaN(ours[0][1]));
        assertTrue(Math.hypot(ours[0][0] - ours[1][0], ours[0][1] - ours[1][1])
                >= BoardFormations.MIN_SEPARATION - 0.01);
        float[] m = BoardFormations.metres(150, -10);
        assertEquals(105f, m[0], 0.01f);
        assertEquals(0f, m[1], 0.01f);
    }

    @Test public void lessonGateIgnoresSelfPrerequisite() throws Exception {
        JSONObject item = new JSONObject("{\"id\":\"l1\",\"prerequisites\":[\"l1\"]}");
        assertTrue(LessonGate.unlocked(item, null, id -> 0));
        JSONObject blocked = new JSONObject("{\"id\":\"l2\",\"prerequisites\":[\"l2\",\"l1\"]}");
        assertEquals("l1", LessonGate.blocker(blocked, null, id -> 0));
    }

    @Test public void authoredSceneRejectsDuplicateIdsAndDanglingEdges() throws Exception {
        String base = "\"composition\":\"x\",\"focal\":{\"x\":0.5,\"y\":0.5,\"labelEn\":\"f\"},"
                + "\"zones\":[],\"beats\":{}";
        String nodes = "\"nodes\":[{\"id\":\"a\",\"labelEn\":\"A\"},{\"id\":\"b\",\"labelEn\":\"B\"},"
                + "{\"id\":\"c\",\"labelEn\":\"C\"}]";
        JSONObject ok = new JSONObject("{" + base + "," + nodes
                + ",\"edges\":[{\"from\":\"a\",\"to\":\"b\"},{\"from\":\"b\",\"to\":\"c\"}]}");
        assertNotNull(LessonAuthoredScene.parse(ok));
        JSONObject dup = new JSONObject("{" + base
                + ",\"nodes\":[{\"id\":\"a\",\"labelEn\":\"A\"},{\"id\":\"a\",\"labelEn\":\"B\"},"
                + "{\"id\":\"c\",\"labelEn\":\"C\"}]"
                + ",\"edges\":[{\"from\":\"a\",\"to\":\"c\"},{\"from\":\"c\",\"to\":\"a\"}]}");
        assertNull(LessonAuthoredScene.parse(dup));
        JSONObject dangling = new JSONObject("{" + base + "," + nodes
                + ",\"edges\":[{\"from\":\"a\",\"to\":\"zz\"},{\"from\":\"b\",\"to\":\"c\"}]}");
        assertNull(LessonAuthoredScene.parse(dangling));
    }

    @Test public void drillLibraryDedupesIdsFirstWins() throws Exception {
        JSONObject drills = new JSONObject("{\"drills\":["
                + "{\"id\":\"d1\",\"nameDe\":\"First\"},{\"id\":\"d1\",\"nameDe\":\"Second\"}]}");
        List<DJugendDrillLibrary.Drill> lib = DJugendDrillLibrary.load(drills, null);
        assertEquals(1, lib.size());
        assertEquals("First", lib.get(0).nameDe);
    }

    @Test public void djugendDecodeClampsTimerIndexAndSurvivesBadItems() throws Exception {
        String text = "{\"date\":\"2026-12-24\",\"total\":60,\"items\":[42,{\"kind\":\"lesson\"}],"
                + "\"drills\":[\"gone\"],\"currentIndex\":5,\"pausedSec\":-3}";
        DJugendRun.Active run = DJugendRun.decode(text, Collections.emptyList());
        assertNotNull(run);
        assertEquals(-1, run.currentIndex);
        assertEquals(0, run.pausedSec);
        assertEquals(1, run.session.planItems.size());
        assertNotNull(DJugendRun.decode("{\"drills\":[\"x\"]}", null));
    }

    @Test public void equipmentDoesNotMatchTorwartOrTraining() {
        DJugendDrillLibrary.Drill d = new DJugendDrillLibrary.Drill("d1", "Torwart-Training",
                "", "Training mit dem Torwart", "aim", Collections.emptyList(),
                Collections.emptyList(), Collections.emptyList(), "Torwart",
                Arrays.asList("u12"), Collections.emptyList(), 10, true, "", "", "",
                "none", "", "", 0, 0);
        DJugendSessionEngine.Session s = new DJugendSessionEngine.Session("2026-12-24", 60, 36,
                "", Collections.emptyList(), Collections.singletonList(d),
                Collections.emptyList());
        List<String> eq = DJugendSessionEngine.equipment(s);
        // Only the always-on balls + water lines: Torwart/Training must
        // not trigger goals/rings equipment.
        assertEquals(2, eq.size());
    }
}
