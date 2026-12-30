package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * fix101 lane-content: the runtime overlay that lands the held curriculum
 * transforms (claimNotes, primaryLanguage, subject scenes, prerequisites,
 * sizeNote, unverifiedSource, locator labels) without re-pushing the 13.8 MB
 * asset. Synthetic fixtures only; shipped-asset counts are asserted by the
 * lane validation script against the real asset shape, not here.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CurriculumContentOverlayTest {

    private static JSONObject lesson(String title, String outcome, String coverageClass,
                                     String mechanic) throws Exception {
        JSONObject lesson = new JSONObject();
        lesson.put("title", title);
        lesson.put("outcome", outcome);
        lesson.put("teachingPoints", new JSONArray()
                .put("First own teaching point").put("Second own teaching point")
                .put("Third own teaching point"));
        JSONObject coverage = new JSONObject();
        coverage.put("class", coverageClass);
        coverage.put("mechanic", mechanic);
        coverage.put("subjectScene", false);
        lesson.put("visualCoverage", coverage);
        return lesson;
    }

    private static JSONObject root() throws Exception {
        JSONObject lessons = new JSONObject();
        JSONObject de = lesson("Was ein Trainer wirklich tut",
                "Du planst die Einheit und führst deine Spieler", "subject-items", "STEP_DIAGRAM");
        de.put("sourceReferences", new JSONArray()
                .put(new JSONObject().put("claimType", "pitchcraft-synthesis"))
                .put(new JSONObject().put("claimType", "numeric-prescription").put("locator", "p. 4")));
        lessons.put("f-01", de);
        JSONObject full = lesson("Build-up against a high press",
                "Select and justify a build-up option with your team",
                "tactical-tracked", "TACTICAL_PITCH");
        full.put("sourceReferences", new JSONArray()
                .put(new JSONObject().put("claimType", "sourced").put("locator", "section 2")));
        lessons.put("l1-3", full);
        JSONObject tree = lesson("Decision tree lesson", "Choose with the ball and your support",
                "subject-items", "DECISION_TREE");
        lessons.put("l2-1", tree);

        JSONArray trackLessons = new JSONArray()
                .put(new JSONObject().put("id", "l1-3"))
                .put(new JSONObject().put("id", "l2-1"));
        JSONObject track = new JSONObject().put("id", "t1").put("lessons", trackLessons);
        JSONObject licenceTrack = new JSONObject().put("id", "t9").put("lessons", new JSONArray()
                .put(new JSONObject().put("id", "f-01").put("prerequisites", new JSONArray())));
        JSONObject root = new JSONObject();
        root.put("lessons", lessons);
        root.put("tracks", new JSONArray().put(track).put(licenceTrack));
        return root;
    }

    @Test
    public void derivesHeldFieldsAndIsIdempotent() throws Exception {
        JSONObject root = root();
        CurriculumContentOverlay.Counts first = CurriculumContentOverlay.apply(root);
        assertEquals(3, first.lessons);
        assertEquals(3, first.primaryLanguage);
        assertEquals(1, first.claimNoteLessons);
        // f-01 has a numeric (external) reference; l2-1 has none at all.
        assertEquals(1, first.unverifiedTrue);
        assertEquals(1, first.locatorLabelled);
        // Subject scenes only on eligible classes: f-01 + l2-1, never the full visual.
        assertEquals(2, first.subjectScenesAdded);
        assertEquals(2, first.subjectSceneTotal);
        // C-04: the full-visual lesson gets a companion scene, not a subject scene.
        assertEquals(1, first.companionScenesAdded);
        assertEquals(1, first.companionSceneTotal);
        assertEquals(0, first.commitOptionLessons);
        assertEquals(2, first.trackSizeNotes);
        assertEquals(2, first.explicitPrereqs);

        JSONObject lessons = root.getJSONObject("lessons");
        assertEquals("DE", lessons.getJSONObject("f-01").getString("primaryLanguage"));
        assertEquals("EN", lessons.getJSONObject("l1-3").getString("primaryLanguage"));
        assertTrue(lessons.getJSONObject("f-01").getString("primaryLanguageBasis")
                .contains("native review 0"));
        assertEquals(2, lessons.getJSONObject("f-01").getJSONArray("claimNotes").length());
        assertNull(lessons.getJSONObject("l1-3").optJSONObject("visualSubjectScene"));
        JSONObject scene = lessons.getJSONObject("f-01").getJSONObject("visualSubjectScene");
        assertFalse(scene.getString("basis").isEmpty());
        assertEquals("steps", scene.getString("dimension"));
        assertEquals("subject-scene-authored",
                lessons.getJSONObject("f-01").getJSONObject("visualCoverage").getString("class"));
        JSONObject treeScene = lessons.getJSONObject("l2-1").getJSONObject("visualSubjectScene");
        assertEquals("tree", treeScene.getString("dimension"));
        assertEquals(0, treeScene.getJSONArray("items").getJSONObject(1).getInt("parent"));
        assertTrue(lessons.getJSONObject("l2-1").getBoolean("unverifiedSource"));
        assertFalse(lessons.getJSONObject("l1-3").getBoolean("unverifiedSource"));
        assertNotNull(root.optJSONObject("contentOverlay"));

        JSONArray tracks = root.getJSONArray("tracks");
        assertTrue(tracks.getJSONObject(0).getString("sizeNote").contains("Short track: 2"));
        JSONArray entries = tracks.getJSONObject(0).getJSONArray("lessons");
        assertEquals(0, entries.getJSONObject(0).getJSONArray("prerequisites").length());
        assertEquals("l1-3", entries.getJSONObject(1).getJSONArray("prerequisites").getString(0));
        // Licence entry untouched (no basis stamped over authored prerequisites).
        assertFalse(tracks.getJSONObject(1).getJSONArray("lessons").getJSONObject(0)
                .has("prerequisiteBasis"));

        String before = root.toString();
        CurriculumContentOverlay.Counts second = CurriculumContentOverlay.apply(root);
        assertEquals(0, second.primaryLanguage);
        assertEquals(0, second.subjectScenesAdded);
        assertEquals(0, second.companionScenesAdded);
        assertEquals(0, second.explicitPrereqs);
        assertEquals(before, root.toString());
    }

    private static JSONObject marker(int num, double x, double y) throws Exception {
        return new JSONObject().put("x", x).put("y", y).put("num", num);
    }

    private static JSONObject markerByNum(JSONArray team, int num) {
        for (int i = 0; i < team.length(); i++) {
            JSONObject marker = team.optJSONObject(i);
            if (marker != null && String.valueOf(marker.opt("num")).equals(Integer.toString(num))) {
                return marker;
            }
        }
        return null;
    }

    /** Smallest centre-to-centre distance between any two markers in a phase. */
    private static double minPairwiseDistance(JSONObject phase) {
        java.util.List<double[]> points = new java.util.ArrayList<>();
        for (String team : new String[]{"us", "them"}) {
            JSONArray list = phase.optJSONArray(team);
            for (int i = 0; list != null && i < list.length(); i++) {
                JSONObject marker = list.optJSONObject(i);
                points.add(new double[]{marker.optDouble("x"), marker.optDouble("y")});
            }
        }
        double min = Double.MAX_VALUE;
        for (int i = 0; i < points.size(); i++) {
            for (int j = i + 1; j < points.size(); j++) {
                min = Math.min(min, Math.hypot(points.get(i)[0] - points.get(j)[0],
                        points.get(i)[1] - points.get(j)[1]));
            }
        }
        return min;
    }

    /**
     * The shipped asset still carries the pre-2026-12-23 board-template
     * coordinates (our 11 two units from opponent 5 in Build-up); the
     * overlay must land the js/board.js source fix at parse time and
     * guarantee the board's minimum separation in every phase.
     */
    @Test
    public void staleBoardTemplateMarkersAreCorrectedAndSeparated() throws Exception {
        JSONObject buildUp = new JSONObject()
                .put("name", "Starting shape")
                .put("us", new JSONArray().put(marker(9, 50, 30)).put(marker(11, 80, 52)))
                .put("them", new JSONArray().put(marker(1, 92, 30)).put(marker(5, 80, 54)))
                .put("arrows", new JSONArray());
        JSONObject highPress = new JSONObject()
                .put("name", "Press trigger")
                .put("us", new JSONArray().put(marker(9, 40, 32)).put(marker(10, 62, 32)))
                .put("them", new JSONArray().put(marker(6, 70, 14)))
                .put("arrows", new JSONArray().put(new JSONObject().put("type", "run")
                        .put("from", new JSONArray().put(62).put(32))
                        .put("to", new JSONArray().put(76).put(32))));
        JSONObject lowBlock = new JSONObject()
                .put("name", "Compact")
                .put("us", new JSONArray().put(marker(7, 36, 30)).put(marker(8, 36, 34)))
                .put("them", new JSONArray().put(marker(10, 60, 32)))
                .put("arrows", new JSONArray().put(new JSONObject().put("type", "pass")
                        .put("from", new JSONArray().put(36).put(30))
                        .put("to", new JSONArray().put(50).put(28))));
        // No exact patch row: the separation guarantee alone must fix it.
        JSONObject generic = new JSONObject()
                .put("name", "Overlap")
                .put("us", new JSONArray().put(marker(1, 50, 30)))
                .put("them", new JSONArray().put(marker(1, 52, 30)))
                .put("arrows", new JSONArray());
        JSONObject templates = new JSONObject()
                .put("Build-up vs mid block (2 phases)", new JSONArray().put(buildUp))
                .put("High press & win (2 phases)", new JSONArray().put(highPress))
                .put("Low block & counter (2 phases)", new JSONArray().put(lowBlock))
                .put("Generic", new JSONArray().put(generic));
        JSONObject root = new JSONObject().put("lessons", new JSONObject())
                .put("tracks", new JSONArray()).put("boardTemplates", templates);

        CurriculumContentOverlay.Counts first = CurriculumContentOverlay.apply(root);
        assertEquals(4, first.boardTemplatePhases);
        // 1 build-up + 1 high-press + 2 low-block exact patches + 2 separated.
        assertEquals(6, first.boardMarkersMoved);

        JSONObject eleven = markerByNum(buildUp.getJSONArray("us"), 11);
        assertEquals(73.0, eleven.getDouble("x"), 0.001);
        assertEquals(45.0, eleven.getDouble("y"), 0.001);
        JSONObject striker = markerByNum(highPress.getJSONArray("us"), 10);
        assertEquals(60.0, striker.getDouble("x"), 0.001);
        assertEquals(27.0, striker.getDouble("y"), 0.001);
        // The authored run arrow stays attached to the moved striker.
        JSONArray runFrom = highPress.getJSONArray("arrows").getJSONObject(0).getJSONArray("from");
        assertEquals(60.0, runFrom.getDouble(0), 0.001);
        assertEquals(27.0, runFrom.getDouble(1), 0.001);
        JSONObject pivot = markerByNum(lowBlock.getJSONArray("us"), 7);
        assertEquals(35.0, pivot.getDouble("x"), 0.001);
        assertEquals(27.0, pivot.getDouble("y"), 0.001);
        JSONArray passFrom = lowBlock.getJSONArray("arrows").getJSONObject(0).getJSONArray("from");
        assertEquals(35.0, passFrom.getDouble(0), 0.001);
        assertEquals(27.0, passFrom.getDouble(1), 0.001);

        for (JSONObject phase : new JSONObject[]{buildUp, highPress, lowBlock, generic}) {
            assertTrue("min pairwise " + minPairwiseDistance(phase),
                    minPairwiseDistance(phase) >= BoardFormations.MIN_SEPARATION - 0.01);
        }

        String before = root.toString();
        CurriculumContentOverlay.Counts second = CurriculumContentOverlay.apply(root);
        assertEquals(0, second.boardMarkersMoved);
        assertEquals(before, root.toString());
    }

    /**
     * Shipped-asset path: whatever coordinates the bundled curriculum.json
     * carries, the templates the board actually receives (repository copy,
     * overlay applied at parse) have no overlapping markers.
     */
    @Test
    public void shippedBoardTemplatesHaveNoOverlappingMarkers() throws Exception {
        JSONObject templates = new CurriculumRepository(
                RuntimeEnvironment.getApplication()).boardTemplates();
        assertNotNull(templates);
        assertEquals("the authored asset has three templates", 3, templates.length());
        java.util.Iterator<String> names = templates.keys();
        while (names.hasNext()) {
            String name = names.next();
            JSONArray phases = templates.getJSONArray(name);
            assertTrue(name, phases.length() >= 2);
            for (int i = 0; i < phases.length(); i++) {
                JSONObject phase = phases.getJSONObject(i);
                assertEquals(name + " us", 11, phase.getJSONArray("us").length());
                assertEquals(name + " them", 11, phase.getJSONArray("them").length());
                double min = minPairwiseDistance(phase);
                assertTrue(name + " phase " + i + " min pairwise distance " + min
                                + " must clear the marker diameter",
                        min >= BoardFormations.MIN_SEPARATION - 0.01);
            }
        }
        // The named overlap: Build-up our 11 vs opponent 5.
        JSONObject buildUp = templates.getJSONArray("Build-up vs mid block (2 phases)")
                .getJSONObject(0);
        JSONObject eleven = markerByNum(buildUp.getJSONArray("us"), 11);
        JSONObject five = markerByNum(buildUp.getJSONArray("them"), 5);
        assertNotNull(eleven);
        assertNotNull(five);
        double gap = Math.hypot(eleven.getDouble("x") - five.getDouble("x"),
                eleven.getDouble("y") - five.getDouble("y"));
        assertTrue("11-vs-5 gap " + gap, gap >= BoardFormations.MIN_SEPARATION - 0.01);
        assertFalse("stale shipped coordinate must not survive the overlay",
                eleven.getDouble("x") == 80.0 && eleven.getDouble("y") == 52.0);
    }

    @Test
    public void comparisonSceneIsExactlyTwoSides() throws Exception {
        JSONObject lessons = new JSONObject();
        lessons.put("c-1", lesson("Compare two shapes", "Weigh your options with the team",
                "subject-items", "COMPARISON_MASK"));
        JSONObject root = new JSONObject().put("lessons", lessons).put("tracks", new JSONArray());
        CurriculumContentOverlay.apply(root);
        JSONObject scene = lessons.getJSONObject("c-1").getJSONObject("visualSubjectScene");
        assertEquals(2, scene.getJSONArray("items").length());
        assertEquals("comparison", scene.getString("dimension"));
    }
}
