package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Board formations, custom drills, the sketch rule and the Coach K surface contexts. org.json needs Robolectric. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ProToolsPlainLogicTest {
    private final Map<String, String> map = new HashMap<>();
    private final KeyValueStore kv = new KeyValueStore() {
        @Override public String get(String key, String fallback) { return map.containsKey(key) ? map.get(key) : fallback; }
        @Override public void put(String key, String value) { map.put(key, value); }
    };

    @After public void cleanLibrary() {
        for (String id : new ArrayList<>(DrillLibraryData.DRILLS.keySet())) if (id.startsWith(CustomDrillStore.ID_PREFIX)) DrillLibraryData.DRILLS.remove(id);
    }

    // ---- formations

    @Test public void everyFormationHasElevenNumberedPlayers() throws Exception {
        for (String f : BoardFormations.NAMES) {
            JSONObject phase = BoardFormations.templatePhases(f, true, f).getJSONObject(0);
            assertEquals(f, 11, phase.getJSONArray("us").length());
            assertEquals(f, 11, phase.getJSONArray("them").length());
            assertEquals("1", phase.getJSONArray("us").getJSONObject(0).getString("num"));
        }
    }

    @Test public void withoutOpponentThereAreNoOpponentMarkers() throws Exception {
        assertEquals(0, BoardFormations.templatePhases("4-3-3", false, null).getJSONObject(0).getJSONArray("them").length());
    }

    @Test public void unknownFormationFallsBackToTheFirst() throws Exception {
        assertEquals(BoardFormations.templatePhases("4-3-3", false, "x").getJSONObject(0).getJSONArray("us").toString(),
                BoardFormations.templatePhases("9-9-9", false, "x").getJSONObject(0).getJSONArray("us").toString());
    }

    @Test public void storedPreviewKeepsTeamsApart() throws Exception {
        JSONArray phases = BoardFormations.templatePhasesAsStored("4-4-2", true);
        JSONArray objects = phases.getJSONObject(0).getJSONArray("objects");
        int us = 0, them = 0;
        for (int i = 0; i < objects.length(); i++) {
            if ("them".equals(objects.getJSONObject(i).getString("team"))) them++; else us++;
        }
        assertEquals(11, us);
        assertEquals(11, them);
    }

    @Test public void defaultMarkersStayInBoundsAndNeverOverlap() throws Exception {
        // Ugly-fix lane C: mirrored opponent markers used to land on top of
        // ours (4-4-2 strikers 4 units apart, less than one marker disc) and
        // wide markers crossed the board edge. Every formation, with and
        // without the opponent, must keep all discs inside the pitch and at
        // least MIN_SEPARATION apart.
        for (String f : BoardFormations.NAMES) {
            for (boolean opponent : new boolean[]{true, false}) {
                JSONObject phase = BoardFormations.templatePhases(f, opponent, f).getJSONObject(0);
                java.util.List<double[]> markers = new ArrayList<>();
                for (String team : new String[]{"us", "them"}) {
                    JSONArray list = phase.getJSONArray(team);
                    for (int i = 0; i < list.length(); i++) {
                        JSONObject m = list.getJSONObject(i);
                        double x = m.getDouble("x"), y = m.getDouble("y");
                        assertTrue(f + " " + team + " x in bounds: " + x,
                                x >= BoardFormations.EDGE_MARGIN
                                        && x <= 100 - BoardFormations.EDGE_MARGIN);
                        assertTrue(f + " " + team + " y in bounds: " + y,
                                y >= BoardFormations.EDGE_MARGIN
                                        && y <= 60 - BoardFormations.EDGE_MARGIN);
                        markers.add(new double[]{x, y});
                    }
                }
                assertEquals(f, opponent ? 22 : 11, markers.size());
                for (int i = 0; i < markers.size(); i++) {
                    for (int j = i + 1; j < markers.size(); j++) {
                        double dist = Math.hypot(markers.get(i)[0] - markers.get(j)[0],
                                markers.get(i)[1] - markers.get(j)[1]);
                        assertTrue(f + " markers " + i + "/" + j + " overlap: " + dist,
                                dist >= BoardFormations.MIN_SEPARATION - 0.001);
                    }
                }
            }
        }
    }

    @Test public void metresScaleTheGridToTheRealPitch() {
        float[] m = BoardFormations.metres(100, 60);
        assertEquals(105f, m[0], 0.01f);
        assertEquals(68f, m[1], 0.01f);
    }

    // ---- custom drills

    private CustomDrillStore.Draft valid() {
        CustomDrillStore.Draft d = new CustomDrillStore.Draft();
        d.name = "Gate dribble";
        d.why = "Close control in tight spaces.";
        d.points.add("Head up between touches");
        d.entities.add("cone|||30,30|");
        d.entities.add("player|us|1|40.0,32.0|");
        return d;
    }

    @Test public void aValidDrillSavesLoadsAndJoinsTheLibrary() {
        String[] problem = new String[1];
        String id = CustomDrillStore.save(kv, valid(), problem);
        assertNotNull(problem[0], id);
        assertTrue(id.startsWith("my-"));
        assertNotNull(DrillLibraryData.get(id));
        assertEquals(1, CustomDrillStore.load(kv).size());
        assertEquals("Gate dribble", CustomDrillStore.load(kv).get(0).name);
        assertEquals(CustomDrillStore.SOURCE, DrillLibraryData.get(id).source);
    }

    @Test public void savingWithAnIdReplacesInsteadOfDuplicating() {
        String id = CustomDrillStore.save(kv, valid(), new String[1]);
        CustomDrillStore.Draft d = CustomDrillStore.Draft.from(DrillLibraryData.get(id));
        d.name = "Gate dribble v2";
        assertEquals(id, CustomDrillStore.save(kv, d, new String[1]));
        assertEquals(1, CustomDrillStore.load(kv).size());
        assertEquals("Gate dribble v2", DrillLibraryData.get(id).name);
    }

    @Test public void invalidDraftsSayWhatToFix() {
        CustomDrillStore.Draft d = valid();
        d.name = " ";
        String[] problem = new String[1];
        assertNull(CustomDrillStore.save(kv, d, problem));
        assertEquals("Give the drill a name.", problem[0]);
        d = valid(); d.points.clear();
        assertEquals("Add at least one coaching point.", CustomDrillStore.problem(d));
        d = valid(); d.minutes = 0;
        assertTrue(CustomDrillStore.problem(d).contains("minutes"));
        d = valid(); d.cat = "All";
        assertEquals("Choose a category.", CustomDrillStore.problem(d));
        d = valid(); d.entities.add("player|us|1|500,2|");
        assertEquals("A diagram marker is not valid.", CustomDrillStore.problem(d));
        assertEquals("[]", map.getOrDefault(CustomDrillStore.KEY, "[]"));
    }

    @Test public void deleteRemovesFromStoreAndLibrary() {
        String id = CustomDrillStore.save(kv, valid(), new String[1]);
        assertTrue(CustomDrillStore.delete(kv, id));
        assertNull(DrillLibraryData.get(id));
        assertEquals(0, CustomDrillStore.load(kv).size());
        assertFalse(CustomDrillStore.delete(kv, id));
    }

    @Test public void registerAllRestoresDrillsAfterRestart() {
        String id = CustomDrillStore.save(kv, valid(), new String[1]);
        DrillLibraryData.DRILLS.remove(id);
        CustomDrillStore.registerAll(kv);
        assertNotNull(DrillLibraryData.get(id));
    }

    @Test public void corruptStoreIsEmptyNotACrash() {
        map.put(CustomDrillStore.KEY, "{nope");
        assertEquals(0, CustomDrillStore.load(kv).size());
    }

    @Test public void sketchNumbersPlayersPerTeam() {
        List<String> existing = new ArrayList<>();
        existing.add(DrillSketchView.entityFor("us", 20, 20, existing));
        existing.add(DrillSketchView.entityFor("us", 30, 20, existing));
        existing.add(DrillSketchView.entityFor("them", 50, 20, existing));
        assertTrue(existing.get(1).startsWith("player|us|2|"));
        assertTrue(existing.get(2).startsWith("player|them|1|"));
        for (String e : existing) assertTrue(CustomDrillStore.validEntity(e));
        assertTrue(CustomDrillStore.validEntity(DrillSketchView.entityFor("ball", -5, 900, existing)));
    }

    // ---- Coach K surfaces

    private JSONObject boardSnapshot() throws Exception {
        JSONArray objects = new JSONArray()
                .put(new JSONObject().put("type", "player").put("team", "us").put("label", "9").put("x", 50).put("y", 30))
                .put(new JSONObject().put("type", "player").put("team", "them").put("label", "4").put("x", 60).put("y", 30))
                .put(new JSONObject().put("type", "ball").put("x", 55).put("y", 30));
        JSONArray arrows = new JSONArray().put(new JSONObject().put("type", "press")
                .put("from", new JSONArray().put(50).put(30)).put("to", new JSONArray().put(60).put(30)));
        JSONObject phase = new JSONObject().put("name", "Mia's press").put("objects", objects).put("arrows", arrows).put("zones", new JSONArray());
        return new JSONObject().put("phase", 0).put("phases", new JSONArray().put(phase));
    }

    @Test public void boardContextSendsCountsNotNames() throws Exception {
        CoachKContext c = CoachKSurfaceEntry.boardContext(boardSnapshot());
        String all = String.join("\n", c.contextLines);
        assertTrue(all, all.contains(CoachKEvidenceLabels.FACT_TAG + ": Own markers: 1"));
        assertTrue(all, all.contains("Arrows: 1 press"));
        assertFalse("phase names can hold a child's name", all.contains("Mia"));
        assertFalse(all.contains("Mia"));
        assertEquals(CoachKContext.Kind.SURFACE, c.kind);
        assertEquals("challenger", c.mode);
        assertTrue(c.contextText().length() <= CoachKContext.MAX_CONTEXT_CHARS);
        assertFalse(c.guidedSteps.isEmpty());
    }

    @Test public void emptyBoardCannotBeTaught() throws Exception {
        JSONObject empty = new JSONObject().put("phase", 0).put("phases", new JSONArray().put(new JSONObject()
                .put("name", "x").put("objects", new JSONArray()).put("arrows", new JSONArray()).put("zones", new JSONArray())));
        CoachKContext c = CoachKSurfaceEntry.boardContext(empty);
        assertEquals(1, c.guidedSteps.size());
        assertTrue(c.guidedSteps.get(0).title.startsWith("Not enough"));
    }

    @Test public void theSameMomentAlwaysGetsTheSameQuestion() throws Exception {
        CoachKContext a = CoachKSurfaceEntry.boardContext(boardSnapshot());
        CoachKContext b = CoachKSurfaceEntry.boardContext(boardSnapshot());
        assertEquals(a.suggestedQuestion, b.suggestedQuestion);
        boolean hasQuestion = false;
        for (CoachKGuidedMoment.Step s : a.guidedSteps) if (s.body.equals(a.suggestedQuestion)) hasQuestion = true;
        assertTrue(hasQuestion);
    }

    @Test public void sessionContextCountsBlocksAndSendsNoTitles() throws Exception {
        JSONArray blocks = new JSONArray()
                .put(new JSONObject().put("name", "Luca's rondo").put("minutes", 20).put("drillId", "rondo"))
                .put(new JSONObject().put("name", "Game").put("minutes", 30));
        CoachKContext c = CoachKSurfaceEntry.sessionContext(blocks);
        String all = String.join("\n", c.contextLines);
        assertTrue(all, all.contains("Blocks planned: 2"));
        assertTrue(all, all.contains("Minutes planned: 50"));
        assertFalse(all.contains("Luca"));
        assertEquals("session-designer", c.mode);
    }

    @Test public void matchContextWithoutEvidenceFailsClosed() {
        CoachKContext c = CoachKSurfaceEntry.matchContext("Turnover", "m1", new ArrayList<CoachKGuidedMoment.Evidence>(), "");
        assertEquals(1, c.guidedSteps.size());
        assertTrue(c.guidedSteps.get(0).title.startsWith("Not enough"));
    }

    @Test public void matchContextKeepsFactAndReadingApart() {
        List<CoachKGuidedMoment.Evidence> ev = new ArrayList<>();
        ev.add(new CoachKGuidedMoment.Evidence("Tracked", "Distance to ball", "4.2 m"));
        CoachKContext c = CoachKSurfaceEntry.matchContext("Turnover, left side", "m2", ev, "The press was split.");
        String all = String.join("\n", c.contextLines);
        assertTrue(all.contains(CoachKEvidenceLabels.FACT_TAG + ": Distance to ball (Tracked): 4.2 m"));
        assertTrue(all.contains(CoachKEvidenceLabels.INTERPRETATION_TAG));
        assertTrue(all.indexOf(CoachKEvidenceLabels.FACT_TAG) < all.indexOf(CoachKEvidenceLabels.INTERPRETATION_TAG));
    }

    @Test public void dJugendContextIsTeamLevelOnly() throws Exception {
        CoachKContext c = CoachKSurfaceEntry.dJugendContext(new JSONArray().put(new JSONObject()));
        String all = String.join("\n", c.contextLines);
        assertTrue(all.contains("Age group: D-Jugend"));
        assertEquals("tutor", c.mode);
    }

    // ---- Game Model studio data

    @Test public void comparisonAlwaysIncludesThePresetsAndYoursOnlyWhenItExists() {
        assertEquals(3, GameModelStudioScreen.comparisonSet(new GameLabEngine.Model()).size());
        GameLabEngine.Model own = GameScenarioEngine.preset("press");
        Map<String, GameLabEngine.Model> set = GameModelStudioScreen.comparisonSet(own);
        assertEquals(4, set.size());
        assertEquals("Your model", set.keySet().iterator().next());
        assertEquals(4, GameScenarioEngine.compare(set, -1).size());
    }

    @Test public void wordsForRiskAndLevels() {
        assertEquals("High risk", GameModelStudioScreen.riskLabel("high"));
        assertEquals("Low risk", GameModelStudioScreen.riskLabel("low"));
        for (String level : GameScenarioEngine.LEVELS) assertFalse(GameModelStudioScreen.levelName(level).isEmpty());
        assertEquals("Press the ball", GameModelStudioScreen.capitalise("press the ball"));
    }
}
