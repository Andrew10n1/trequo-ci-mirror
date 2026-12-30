package com.pitchcraft.coach;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DJugendSessionEngineTest {

    /** 2026-12-16 12:00 UTC: stable across time zones for the date string. */
    private static final long NOW = 1_797_422_400_000L;
    private static final String TODAY = "2026-12-16";

    private static List<DJugendDrillLibrary.Drill> library() {
        return DJugendDrillLibrary.load(DJugendTestData.json("djugend_drills_de.json"),
                DJugendTestData.json("djugend_drill_library.json"));
    }

    private static DJugendSessionEngine.Session plan(String focus, int total) {
        return DJugendSessionEngine.plan(library(), DJugendTestData.json("djugend_track.json"),
                DJugendTestData.json("djugend_scenario.json"), focus, total, NOW);
    }

    private static int sumDrillMinutes(DJugendSessionEngine.Session s) {
        int m = 0;
        for (DJugendDrillLibrary.Drill d : s.drills) m += d.estMinutes;
        return m;
    }

    @Test
    public void drillShareAndPlannerShareSplitTheSession() {
        DJugendSessionEngine.Session s = plan("", 60);
        assertEquals(60, s.totalMinutes);
        assertTrue("drill share is at least 36 min, the rest of the session", s.drillMinutes >= 36);
        assertEquals(TODAY, s.date);
    }

    @Test
    public void onlyPlannableDrillsEnterTheSession() {
        DJugendSessionEngine.Session s = plan("", 60);
        List<String> ids = new ArrayList<>();
        for (DJugendDrillLibrary.Drill d : s.drills) ids.add(d.id);
        assertTrue(ids.toString(), ids.size() >= 3);
        assertTrue(ids.contains("overlap"));
        for (String id : ids) assertFalse(id.startsWith("ycc") || id.startsWith("wein"));
        assertTrue("drill minutes within drill share", s.drills.size() > 0
                && sumDrillMinutes(s) <= s.drillMinutes);
    }

    @Test
    public void sessionFillsItsLengthWithoutPadding() {
        DJugendSessionEngine.Session s = plan("", 60);
        assertTrue("a full 60-minute session has no shortfall line",
                !s.whyLines.toString().contains("von 60 min belegt"));
        assertTrue("planned " + s.plannedMinutes(), s.plannedMinutes() >= 55);
    }

    @Test
    public void focusPutsMatchingDrillsFirstAndSaysWhy() {
        DJugendSessionEngine.Session s = plan("kognitiv", 60);
        assertTrue(s.drills.stream().anyMatch(d -> d.id.equals("overlap")));
        String firstDrillWhy = null;
        for (String w : s.whyLines) if (w.startsWith("Drill")) { firstDrillWhy = w; break; }
        assertTrue(firstDrillWhy, firstDrillWhy != null && firstDrillWhy.contains("kognitiv"));
    }

    @Test
    public void playersTonightFiltersAndPhasesOrderPitch() {
        DJugendSessionEngine.Session s = DJugendSessionEngine.plan(library(),
                DJugendTestData.json("djugend_track.json"), DJugendTestData.json("djugend_scenario.json"),
                "", 60, NOW, 8, false, Collections.singleton("overlap"));
        assertEquals(8, s.playersTonight);
        for (DJugendDrillLibrary.Drill d : s.drills) {
            assertTrue(d.id, d.playersMin == 0 || d.playersMin <= 8);
            assertFalse("Torwart".equals(d.category));
        }
        int last = -1;
        for (DJugendDrillLibrary.Drill d : s.drills) {
            int r = DJugendSessionEngine.phaseRank(d);
            assertTrue("phase order", r >= last); last = r;
        }
        assertTrue(DJugendSessionEngine.equipment(s).toString().contains("Größe 4"));
        assertEquals(4, DJugendSessionEngine.reflectionPrompts().size());
        assertTrue(DJugendSessionEngine.adaptation(s.drills.get(0), 8).contains("8 Kinder"));
    }

    @Test
    public void everyFocusGetsWarmUpAndGameFormBookends() {
        // Regression 2026-12-29: greedy focus fill gave mental sessions with no
        // warm-up and no game form, sozial none, koerperlich no game form.
        for (String focus : new String[]{"", "kognitiv", "technisch-koordinativ",
                "sozial", "koerperlich", "mental"}) {
            DJugendSessionEngine.Session s = plan(focus, 60);
            java.util.Set<Integer> ranks = new HashSet<>();
            for (DJugendDrillLibrary.Drill d : s.drills) ranks.add(DJugendSessionEngine.phaseRank(d));
            assertTrue(focus + " ranks " + ranks, ranks.contains(0) && ranks.contains(2));
            assertTrue(focus + " drill minutes", sumDrillMinutes(s) <= s.drillMinutes);
            int drillWhy = 0;
            for (String w : s.whyLines) {
                if (w.startsWith("Drill")) {
                    drillWhy++;
                    assertTrue(focus + " bilingual why: " + w, w.indexOf('\u00b7') > 0);
                }
            }
            assertEquals(focus + " one why per drill", s.drills.size(), drillWhy);
        }
    }

    @Test
    public void plannerItemsComeFromTheDJugendTrackOnly() {
        DJugendSessionEngine.Session s = plan("", 60);
        assertFalse(s.planItems.isEmpty());
        for (DailySession.Item item : s.planItems) {
            assertFalse("no adult tactics slot in a youth session", DailySession.KIND_TACTICS.equals(item.kind));
            assertFalse("no adult mission slot in a youth session", DailySession.KIND_MISSION.equals(item.kind));
            assertFalse("no adult tactics slot in a youth session", DailySession.KIND_TACTICS.equals(item.kind));
            if (DailySession.KIND_LESSON.equals(item.kind)) {
                assertTrue("lesson id from D-Jugend track: " + item.lessonId, item.lessonId.startsWith("dj-"));
            }
        }
    }

    @Test
    public void plannedMinutesStayNearTheSessionLength() {
        DJugendSessionEngine.Session s = plan("", 60);
        assertTrue("planned " + s.plannedMinutes(), s.plannedMinutes() <= 60 + 1e-9 + 10);
    }

    @Test
    public void evaluationCountsWhatRanAndNamesWhatDidNot() throws Exception {
        DJugendSessionEngine.Session s = plan("", 60);
        Set<String> delivered = new HashSet<>(Collections.singletonList("overlap"));
        List<JSONObject> players = new ArrayList<>();
        players.add(DJugendTestData.player("Mia"));
        players.add(DJugendTestData.player("Ben"));
        DJugendSessionEngine.Evaluation e = DJugendSessionEngine.evaluate(s, delivered, 20,
                players, TODAY);
        assertTrue(e.lines.get(1), e.lines.get(1).matches(".*\\b1\\b.*\\b" + s.drills.size() + "\\b.*"));
        assertTrue(e.lines.get(2).length() > 20);
        // Names what did not run: every planned drill except the
        // delivered one is named, the delivered one is not. (The old
        // pin named "Umschalten nach Ballgewinn", whose drill is no
        // longer plannable -- source not released -- so it cannot be
        // in the plan at all.)
        for (DJugendDrillLibrary.Drill d : s.drills) {
            if ("overlap".equals(d.id)) {
                assertFalse(e.lines.get(2), e.lines.get(2).contains(d.nameDe));
            } else {
                assertTrue(e.lines.get(2), e.lines.get(2).contains(d.nameDe));
            }
        }
        assertEquals(0, e.playersObserved);
        assertEquals(2, e.players);
        for (String line : e.lines) assertTrue(line, line.startsWith("["));
    }

    @Test
    public void noChildIsRatedFromOneObservation() throws Exception {
        JSONObject p = DJugendTestData.player("Ben");
        p = DJugendDevelopment.withObservations(p, Collections.singletonList(
                new DJugendDevelopment.Observation(TODAY, "kognitiv", "Sieht freie Räume",
                        DJugendDevelopment.STATE_NOT_YET, "s1")));
        List<String> lines = DJugendSessionEngine.playerFeedback(p, TODAY);
        for (String line : lines) {
            assertFalse(line, line.contains("Entwicklungsschwerpunkt zum Üben"));
        }
        assertTrue(lines.get(lines.size() - 1).startsWith("[thin]")
                || lines.get(lines.size() - 1).startsWith("[assumed]")
                || lines.get(lines.size() - 1).startsWith("[measured]"));
        assertTrue(lines.get(lines.size() - 1).split("\\s+").length >= 2);
    }

    @Test
    public void evaluationOfEmptyPlayerListDoesNotDivideByZero() {
        DJugendSessionEngine.Evaluation e = DJugendSessionEngine.evaluate(plan("", 60),
                Collections.<String>emptySet(), 0, Collections.<JSONObject>emptyList(), TODAY);
        assertEquals(0, e.players);
        assertEquals(0, e.playersObserved);
    }

    @Test
    public void exampleSessionWithFeedback() throws Exception {
        DJugendSessionEngine.Session s = plan("kognitiv", 60);
        StringBuilder out = new StringBuilder();
        out.append("EXAMPLE_SESSION date=").append(s.date).append(" total=").append(s.totalMinutes)
                .append(" drillMin=").append(s.drillMinutes).append(" focus=").append(s.focusArea).append('\n');
        for (DailySession.Item item : s.planItems) {
            out.append("PLAN ").append(item.kind).append(' ').append(item.title)
                    .append(" ~").append(item.estMinutes).append("min\n");
        }
        for (DJugendDrillLibrary.Drill d : s.drills) {
            out.append("DRILL ").append(d.nameDe).append(" ~").append(d.estMinutes).append("min aim: ")
                    .append(d.aim).append('\n');
        }
        for (String w : s.whyLines) out.append("WHY ").append(w).append('\n');
        List<JSONObject> players = new ArrayList<>();
        JSONObject mia = DJugendDevelopment.withObservations(DJugendTestData.player("Mia"),
                Arrays.asList(
                        new DJugendDevelopment.Observation("2026-12-02", "kognitiv", "Sieht freie Räume", DJugendDevelopment.STATE_NOT_YET, "a"),
                        new DJugendDevelopment.Observation("2026-12-09", "kognitiv", "Sieht freie Räume", DJugendDevelopment.STATE_PARTIAL, "b"),
                        new DJugendDevelopment.Observation("2026-12-12", "kognitiv", "Sieht freie Räume", DJugendDevelopment.STATE_OBSERVED, "c")));
        players.add(mia);
        players.add(DJugendTestData.player("Ben"));
        DJugendSessionEngine.Evaluation e = DJugendSessionEngine.evaluate(s,
                new HashSet<>(Collections.singletonList("overlap")), 30, players, TODAY);
        for (String line : e.lines) out.append("SESSION-FEEDBACK ").append(line).append('\n');
        for (JSONObject p : players) {
            out.append("PLAYER ").append(p.optString("alias")).append('\n');
            for (String line : DJugendSessionEngine.playerFeedback(p, TODAY)) {
                out.append("  ").append(line).append('\n');
            }
        }
        System.out.println(out);
    }
}
