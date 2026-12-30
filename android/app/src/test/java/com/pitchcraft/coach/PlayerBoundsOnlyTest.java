package com.pitchcraft.coach;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.FileWriter;
import java.nio.file.Files;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

/**
 * BOUNDS ONLY: checks that player and ball circles stay inside the visible view at dense frames for the R1/R2 and A/B (l4-45..49, l4-81..88) lessons
 * (l4-27..34, l4-50..57) at the two measured view sizes (1x: 984x712, font 1.3: 984x618). It says nothing about scene
 * order, player counts or book geometry. Scenes in INTENDED_CLOSE_UP may clip by design. Writes build/player-bounds.txt.
 */
@RunWith(RobolectricTestRunner.class)
public class PlayerBoundsOnlyTest {
    /**
     * Scenes where cutting a player by the frame is intended. Add a scene here only with a reason.
     * Both have an authored `anim.zoom` close-up window; markers outside that crop are out of focus,
     * not layout defects. Renders checked at 984x712 and 984x618 (build/shots/bounds-*.png):
     * - l4-46 situation: keeper volley close-up crops the penalty area; player 5 and the early ball path sit below the crop.
     * l4-33 s3 left this list 2026-12-28: the all570 flat-board renderer dropped
     * its zoom window and its entities now sit well inside the frame
     * (x 25.8-61.6, y 23.7-47.0 of 100x60), so it must pass bounds unaided --
     * removing the allowance makes this guard stricter, not weaker.
     * l4-46 s2 left this list 2026-12-28 for the same reason: its authored
     * zoom window is gone and its entities sit well inside the frame
     * (x 44.2-61.2, y 12.9-47.1 of 100x60), so it must pass bounds unaided.
     */
    private static final String[] INTENDED_CLOSE_UP = {"l4-46 situation"};

    static boolean circleInside(float x, float y, float r, float w, float h) {
        return x - r >= 0f && x + r <= w && y - r >= 0f && y + r <= h;
    }

    @Test public void circleInsideBoundsOnlyPassAndFailCases() {
        assertTrue(circleInside(50f, 50f, 10f, 100f, 100f));
        assertFalse(circleInside(95f, 50f, 10f, 100f, 100f));
        assertFalse(circleInside(50f, 3f, 10f, 100f, 100f));
    }

    @Test public void playersAndBallsInsideViewBoundsOnly() throws Exception {
        JSONObject lessons = new JSONObject(new String(Files.readAllBytes(new File("src/main/assets/curriculum.json").toPath()), "UTF-8")).getJSONObject("lessons");
        float[][] views = {{984f, 712f}, {984f, 618f}};
        StringBuilder out = new StringBuilder();
        int flagged = 0;
        java.util.Set<String> seenIntended = new java.util.HashSet<>();
        // Every shipped lesson body (the 232 listed lessons and the legacy bodies other features still use).
        java.util.List<String> ids = new java.util.ArrayList<>();
        for (java.util.Iterator<String> it = lessons.keys(); it.hasNext(); ) ids.add(it.next());
        java.util.Collections.sort(ids);
        assertTrue("shipped lessons are checked", ids.size() >= 232);
        for (float[] v : views) {
            float W = v[0], H = v[1];
            out.append(String.format("view %.0fx%.0f%n", W, H));
            for (String id : ids) {
                JSONObject les = lessons.getJSONObject(id);
                int n = les.getJSONArray("scenes").length();
                for (int si = -1; si < n; si++) {
                    JSONObject sc = si < 0 ? les.optJSONObject("situationScene") : les.getJSONArray("scenes").getJSONObject(si);
                    if (sc == null || sc.optJSONObject("anim") == null) continue;
                    String name = id + (si < 0 ? " situation" : " s" + si);
                    JSONObject anim = sc.getJSONObject("anim");
                    JSONObject zoom = anim.optJSONObject("zoom");
                    float s, ox, oy;
                    if (zoom != null) {
                        s = Math.min(W / (float) zoom.optDouble("w"), H / (float) zoom.optDouble("h"));
                        ox = W / 2f - ((float) zoom.optDouble("x") + (float) zoom.optDouble("w") / 2f) * s;
                        oy = H / 2f - ((float) zoom.optDouble("y") + (float) zoom.optDouble("h") / 2f) * s;
                    } else {
                        float[] fit = TacticalPitch.fit(0, 0, W, H);
                        s = fit[2] / 100f; ox = fit[0]; oy = fit[1] + (fit[3] - 60f * s) / 2f;
                    }
                    float r = H * .035f, ballR = H * .022f;
                    JSONArray ents = anim.getJSONArray("entities");
                    StringBuilder bad = new StringBuilder();
                    for (int i = 0; i < ents.length(); i++) {
                        JSONObject e = ents.getJSONObject(i);
                        String ty = e.optString("type", "player");
                        if (!"player".equals(ty) && !"ball".equals(ty)) continue;
                        JSONArray p = e.optJSONArray("path");
                        if (p == null || p.length() == 0) continue;
                        int frames = 0;
                        for (int f = 0; f < 241; f++) {
                            float[] q = AnimatedSceneView.interpolatePath(p, f / 240f);
                            if (!circleInside(ox + q[0] * s, oy + q[1] * s, "ball".equals(ty) ? ballR : r, W, H)) frames++;
                        }
                        if (frames > 0) bad.append(ty).append(e.has("num") ? " #" + e.optInt("num") : "").append(" frames=").append(frames).append("; ");
                    }
                    boolean intended = java.util.Arrays.asList(INTENDED_CLOSE_UP).contains(name);
                    out.append(String.format("%-16s zoom=%s %s%s%n", name, zoom != null ? "y" : "n", bad.length() == 0 ? "PASS" : (intended ? "INTENDED " : "FLAG ") + bad, ""));
                    if (bad.length() > 0 && !intended) flagged++;
                    if (intended) {
                        // The allowance is only valid while the authored close-up really crops a marker/ball.
                        assertTrue("close-up " + name + " must still have an authored zoom window", zoom != null);
                        if (bad.length() > 0) seenIntended.add(name);
                    }
                }
            }
        }
        try (FileWriter w = new FileWriter("build/player-bounds.txt")) { w.write(out.toString()); }
        System.out.println("PLAYERBOUNDS flagged=" + flagged + "\n" + out);
        for (String intended : INTENDED_CLOSE_UP)
            if (lessons.has(intended.split(" ")[0])) assertTrue("INTENDED_CLOSE_UP entry not observed clipping: " + intended, seenIntended.contains(intended));
        org.junit.Assert.assertEquals("players/balls outside view bounds, see build/player-bounds.txt:\n" + out, 0, flagged);
    }
}
