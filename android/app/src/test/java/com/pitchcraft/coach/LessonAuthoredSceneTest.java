package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Authored-scene model: parse, fail-closed, TalkBack description. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LessonAuthoredSceneTest {

    private static final String SCENE = "{"
            + "\"basis\":\"title+beats\","
            + "\"composition\":\"half-pitch\","
            + "\"focal\":{\"x\":0.5,\"y\":0.4,\"r\":0.16,"
            + "\"labelEn\":\"Free man\",\"labelDe\":\"Freier Mann\"},"
            + "\"nodes\":["
            + "{\"id\":\"n1\",\"kind\":\"player\",\"labelEn\":\"Keeper\","
            + "\"labelDe\":\"Torwart\",\"x\":0.2,\"y\":0.5,\"x2\":0.3,\"y2\":0.5,"
            + "\"role\":\"focal\"},"
            + "{\"id\":\"n2\",\"kind\":\"player\",\"labelEn\":\"Free man\","
            + "\"labelDe\":\"Freier Mann\",\"x\":0.6,\"y\":0.4,\"x2\":0.7,\"y2\":0.4,"
            + "\"role\":\"support\"},"
            + "{\"id\":\"n3\",\"kind\":\"opponent\",\"labelEn\":\"Presser\","
            + "\"labelDe\":\"Presser\",\"x\":0.45,\"y\":0.6,\"x2\":0.45,\"y2\":0.6,"
            + "\"role\":\"opponent\"}],"
            + "\"edges\":[{\"from\":\"n1\",\"to\":\"n2\",\"kind\":\"pass\",\"curve\":0.1},"
            + "{\"from\":\"n3\",\"to\":\"n1\",\"kind\":\"press\",\"curve\":0}],"
            + "\"zones\":[{\"x\":0.55,\"y\":0.25,\"w\":0.2,\"h\":0.3,"
            + "\"labelEn\":\"Space\",\"labelDe\":\"Raum\",\"role\":\"space\"}],"
            + "\"beats\":{\"situation\":{\"focus\":\"n1\",\"motion\":\"scan first\"},"
            + "\"attention\":{\"focus\":\"n2\",\"motion\":\"free man\"},"
            + "\"commit\":{\"focus\":\"n1\",\"motion\":\"choose pass\"},"
            + "\"reveal\":{\"focus\":\"n2\",\"motion\":\"play forward\"},"
            + "\"transfer\":{\"focus\":\"n3\",\"motion\":\"new press\"}}}";

    @Test public void parsesAuthoredScene() throws Exception {
        LessonAuthoredScene scene = LessonAuthoredScene.parse(new JSONObject(SCENE));
        assertNotNull(scene);
        assertEquals("half-pitch", scene.composition);
        assertEquals(3, scene.nodes.size());
        assertEquals(2, scene.edges.size());
        assertEquals("n2", scene.beat(LessonVisual.BeatKind.REVEAL).focusId);
        assertTrue(scene.describe(LessonVisual.Locale.EN).contains("Keeper"));
        assertTrue(scene.describe(LessonVisual.Locale.DE).contains("Torwart"));
    }

    /**
     * Label collision avoidance on the geometries that used to print over
     * each other in the sample contact sheet: b-02 keeper/goal, b-05
     * sweeper/penalty-box boundary, a-03 role-direction over the zone
     * label. Stage 360x259, 11sp labels, widths approximated per label.
     */
    @Test public void closeNodeLabelsDoNotOverlap() {
        // b-02: same-height neighbours 0.11 of the width apart.
        assertNoLabelOverlap(new float[][]{
                {0.18f, 0.5f, 105f}, {0.07f, 0.5f, 105f},
                {0.28f, 0.3f, 110f}, {0.48f, 0.62f, 130f}}, null);
        // b-05: sweeper keeper and penalty-box boundary on one line.
        assertNoLabelOverlap(new float[][]{
                {0.3f, 0.5f, 110f}, {0.18f, 0.5f, 120f},
                {0.48f, 0.3f, 115f}, {0.48f, 0.7f, 110f}}, null);
        // a-03: role-direction label must also clear the "Sprint lanes"
        // zone label reserved at (0.34, 0.34).
        float[] zone = {0.34f * 360f + 4f, 0.34f * 259f - 2f,
                0.34f * 360f + 70f, 0.34f * 259f + 16f};
        assertNoLabelOverlap(new float[][]{
                {0.5f, 0.16f, 125f}, {0.72f, 0.24f, 105f},
                {0.16f, 0.3f, 140f}, {0.42f, 0.52f, 120f}}, zone);
    }

    private static void assertNoLabelOverlap(float[][] nodes, float[] reserved) {
        java.util.List<float[]> placed = new java.util.ArrayList<>();
        if (reserved != null) placed.add(reserved);
        java.util.List<float[]> markers = new java.util.ArrayList<>();
        for (float[] node : nodes) {
            float cx = node[0] * 360f, cy = node[1] * 259f;
            markers.add(new float[]{cx - 16f, cy - 16f, cx + 16f, cy + 16f});
        }
        for (int i = 0; i < nodes.length; i++) {
            java.util.List<float[]> others = new java.util.ArrayList<>(markers);
            others.remove(i); // a label may sit against its own marker
            LessonAuthoredSceneView.placeLabel(nodes[i][0] * 360f, nodes[i][1] * 259f,
                    14f, nodes[i][2], 11f, 0f, 0f, 360f, 259f, placed, others);
        }
        for (int i = 0; i < placed.size(); i++) {
            for (int j = i + 1; j < placed.size(); j++) {
                float[] a = placed.get(i), b = placed.get(j);
                float w = Math.min(a[2], b[2]) - Math.max(a[0], b[0]);
                float h = Math.min(a[3], b[3]) - Math.max(a[1], b[1]);
                assertTrue("label rects " + i + "/" + j + " overlap",
                        w <= 0f || h <= 0f);
            }
        }
    }

    @Test public void malformedSceneFailsClosed() throws Exception {
        assertNull(LessonAuthoredScene.parse(null));
        assertNull(LessonAuthoredScene.parse(new JSONObject("{}")));
        assertNull(LessonAuthoredScene.parse(
                new JSONObject("{\"composition\":\"pitch\"}")));
    }
}
