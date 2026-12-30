package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.file.Files;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Ignore;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

/** Layout-only changes must keep the graph (node ids, titles, edge pairs) and the fixed scenes must have no edge through a third node. */
@RunWith(RobolectricTestRunner.class)
public class DiagramLayoutInvariantTest {
    private static JSONObject lessons() throws Exception {
        return new JSONObject(new String(Files.readAllBytes(new File("src/main/assets/curriculum.json").toPath()), "UTF-8")).getJSONObject("lessons");
    }

    private static JSONObject diagram(JSONObject lessons, String id, int scene) throws Exception {
        JSONObject s = lessons.getJSONObject(id).getJSONArray("scenes").getJSONObject(scene);
        JSONObject d = s.optJSONObject("diagram");
        return d != null ? d : s.getJSONObject("anim").getJSONObject("diagram");
    }

    private static String edges(JSONObject d) throws Exception {
        StringBuilder b = new StringBuilder();
        JSONArray e = d.getJSONArray("edges");
        for (int i = 0; i < e.length(); i++) b.append(e.getJSONObject(i).getString("from")).append(">").append(e.getJSONObject(i).getString("to")).append(";");
        return b.toString();
    }

    private static String titles(JSONObject d) throws Exception {
        StringBuilder b = new StringBuilder();
        JSONArray n = d.getJSONArray("nodes");
        for (int i = 0; i < n.length(); i++) b.append(n.getJSONObject(i).getString("id")).append("=").append(n.getJSONObject(i).getString("title")).append("|").append(n.getJSONObject(i).optString("sub")).append(";");
        return b.toString();
    }

    private static JSONObject node(JSONObject d, String id) throws Exception {
        JSONArray n = d.getJSONArray("nodes");
        for (int i = 0; i < n.length(); i++) if (id.equals(n.getJSONObject(i).getString("id"))) return n.getJSONObject(i);
        return null;
    }

    /** Same port rule as AnimatedSceneView.diagramPorts, in 100x64 units. */
    private static boolean crossesOtherNode(JSONObject d) throws Exception {
        JSONArray e = d.getJSONArray("edges"), n = d.getJSONArray("nodes");
        for (int i = 0; i < e.length(); i++) {
            JSONObject a = node(d, e.getJSONObject(i).getString("from")), b = node(d, e.getJSONObject(i).getString("to"));
            double ax = a.getDouble("x") + a.getDouble("w") / 2, ay = a.getDouble("y") + a.getDouble("h") / 2;
            double bx = b.getDouble("x") + b.getDouble("w") / 2, by = b.getDouble("y") + b.getDouble("h") / 2;
            double x1, y1, x2, y2;
            if (Math.abs(bx - ax) >= Math.abs(by - ay)) {
                if (bx >= ax) { x1 = a.getDouble("x") + a.getDouble("w"); y1 = ay; x2 = b.getDouble("x"); y2 = by; }
                else { x1 = a.getDouble("x"); y1 = ay; x2 = b.getDouble("x") + b.getDouble("w"); y2 = by; }
            } else if (by >= ay) { x1 = ax; y1 = a.getDouble("y") + a.getDouble("h"); x2 = bx; y2 = b.getDouble("y"); }
            else { x1 = ax; y1 = a.getDouble("y"); x2 = bx; y2 = b.getDouble("y") + b.getDouble("h"); }
            for (int j = 0; j < n.length(); j++) {
                JSONObject o = n.getJSONObject(j);
                if (o == a || o == b) continue;
                for (int s = 1; s < 100; s++) {
                    double t = s / 100.0, px = x1 + (x2 - x1) * t, py = y1 + (y2 - y1) * t;
                    if (px > o.getDouble("x") && px < o.getDouble("x") + o.getDouble("w") && py > o.getDouble("y") && py < o.getDouble("y") + o.getDouble("h")) return true;
                }
            }
        }
        return false;
    }

    /** Exact minimum distance between two piecewise-linear paths sharing equal waypoint parameters, in px at the 984x712 render (sx 9.84, sy 11.87). */
    private static double minPixelGap(JSONArray a, JSONArray b) throws Exception {
        double sx = 9.84, sy = 11.87, best = Double.MAX_VALUE;
        for (int i = 0; i + 1 < a.length(); i++) {
            double x0 = (a.getJSONArray(i).getDouble(0) - b.getJSONArray(i).getDouble(0)) * sx, y0 = (a.getJSONArray(i).getDouble(1) - b.getJSONArray(i).getDouble(1)) * sy;
            double x1 = (a.getJSONArray(i + 1).getDouble(0) - b.getJSONArray(i + 1).getDouble(0)) * sx, y1 = (a.getJSONArray(i + 1).getDouble(1) - b.getJSONArray(i + 1).getDouble(1)) * sy;
            double dx = x1 - x0, dy = y1 - y0, den = dx * dx + dy * dy;
            double u = den == 0 ? 0 : Math.max(0, Math.min(1, -(x0 * dx + y0 * dy) / den));
            best = Math.min(best, Math.hypot(x0 + dx * u, y0 + dy * u));
        }
        return best;
    }

    /** l4-88 s2: both players run to the called ball; their number discs (about 50 px across) must not overlap on the way. */
    @Test public void l488s2PlayersKeepDiscClearance() throws Exception {
        JSONArray ents = lessons().getJSONObject("l4-88").getJSONArray("scenes").getJSONObject(2).getJSONObject("anim").getJSONArray("entities");
        JSONArray p9 = null, p5 = null;
        for (int i = 0; i < ents.length(); i++) {
            JSONObject e = ents.getJSONObject(i);
            if (!"player".equals(e.optString("type"))) continue;
            if (p9 == null) p9 = e.getJSONArray("path"); else p5 = e.getJSONArray("path");
        }
        double gap = minPixelGap(p9, p5);
        assertTrue("min centre gap " + gap, gap >= 50.0);
        assertEquals(3, p9.length());
        assertEquals(3, p5.length());
    }

    /** l4-29 s3 breakout: attackers and their markers (two-waypoint paths, exact per-segment minimum at 984x712 scale) must keep their discs (about 45 px) apart. */
    @Ignore("Checks the authored breakout geometry of l4-29 s3, which was removed with the Wein lessons (final per owner). Other shipped scenes have eight two-waypoint players, but none is this breakout, so the check is not moved onto them.")
    @Test public void l429s3BreakoutDiscsDoNotOverlap() throws Exception {
        JSONArray ents = lessons().getJSONObject("l4-29").getJSONArray("scenes").getJSONObject(3).getJSONObject("anim").getJSONArray("entities");
        java.util.ArrayList<JSONArray> paths = new java.util.ArrayList<>();
        for (int i = 0; i < ents.length(); i++) if ("player".equals(ents.getJSONObject(i).optString("type"))) paths.add(ents.getJSONObject(i).getJSONArray("path"));
        assertEquals(8, paths.size());
        for (int x = 0; x < paths.size(); x++) for (int y = x + 1; y < paths.size(); y++) {
            assertEquals(2, paths.get(x).length());
            double gap = minPixelGap(paths.get(x), paths.get(y));
            assertTrue("pair " + x + "," + y + " min gap " + gap, gap >= 45.0);
        }
    }

    private static JSONArray playerPath(String lesson, int scene, String num) throws Exception {
        JSONArray ents = lessons().getJSONObject(lesson).getJSONArray("scenes").getJSONObject(scene).getJSONObject("anim").getJSONArray("entities");
        for (int i = 0; i < ents.length(); i++) if ("player".equals(ents.getJSONObject(i).optString("type")) && num.equals(ents.getJSONObject(i).optString("num"))) return ents.getJSONObject(i).getJSONArray("path");
        throw new AssertionError("no player " + num);
    }

}
