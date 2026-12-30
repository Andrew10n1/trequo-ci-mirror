package com.pitchcraft.coach;

import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.FileWriter;
import java.nio.file.Files;
import java.util.ArrayList;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

/** Runs the real ball-offset planner over every animated scene of the shipped curriculum and writes metrics to build/ball-offset-metrics.txt. */
@RunWith(RobolectricTestRunner.class)
public class BallOffsetCorpusTest {
    private static int carrierOf(float[][][] m, float[][] ball, float s) {
        for (int j = 0; j < m[0].length; j++) if (Math.hypot(m[0][j][0] - ball[0][0], m[0][j][1] - ball[0][1]) < .5f * s) return j;
        return -1;
    }

    @Test public void corpus() throws Exception {
        JSONObject root = new JSONObject(new String(Files.readAllBytes(new File("src/main/assets/curriculum.json").toPath()), "UTF-8"));
        JSONObject lessons = root.getJSONObject("lessons");
        float[][] classes = {{382f, 276f}, {300f, 217f}, {540f, 390f}};
        StringBuilder all = new StringBuilder();
        int T = 96, DENSE = 1201;
        for (float[] vc : classes) {
            float W = vc[0], H = vc[1];
            int zeroMoved = 0, outsideFrames = 0, scenes = 0, moved = 0, coverScenes = 0, ringBefore = 0, ringAfter = 0, ringScenesAfter = 0, ringScenesBefore = 0, carrierScenes = 0, farCarrier = 0, wrongCarrier = 0, jumpScenes = 0;
            int multiScenes = 0, bbViolations = 0, bbAuthoredClose = 0; double bbWorstDeficit = 0; StringBuilder bbEx = new StringBuilder();
            long coverBefore = 0, coverAfter = 0; double maxShift = 0, maxCarrier = 0, maxStep = 0; long planNs = 0, worstNs = 0; ArrayList<Double> carrierDist = new ArrayList<>();
            StringBuilder ex = new StringBuilder();
            java.util.Iterator<String> it = lessons.keys();
            while (it.hasNext()) {
                String lid = it.next();
                JSONArray sc = lessons.getJSONObject(lid).optJSONArray("scenes");
                if (sc == null) continue;
                for (int si = 0; si < sc.length(); si++) {
                    JSONObject anim = sc.getJSONObject(si).optJSONObject("anim");
                    if (anim == null) continue;
                    JSONArray ents = anim.getJSONArray("entities");
                    JSONObject zoom = anim.optJSONObject("zoom");
                    float s = zoom != null ? Math.min(W / (float) zoom.optDouble("w"), H / (float) zoom.optDouble("h")) : W / 100f;
                    float ballR = H * .022f, r = H * .035f, need = r * .4f + ballR; float[] bb0 = AnimatedSceneView.ballBounds(0f, 0f, s, ballR);
                    ArrayList<JSONArray> mp = new ArrayList<>(); ArrayList<JSONArray> balls = new ArrayList<>(); ArrayList<Integer> ballEntIdx = new ArrayList<>();
                    for (int i = 0; i < ents.length(); i++) {
                        JSONObject e = ents.getJSONObject(i);
                        String ty = e.optString("type", "player"); JSONArray p = e.optJSONArray("path");
                        if (p == null || p.length() == 0) continue;
                        if ("ball".equals(ty)) { if (!e.optBoolean("exact", false)) { balls.add(p); ballEntIdx.add(i); } }
                        else if (AnimatedSceneView.isMarkerType(ty)) mp.add(p);
                    }
                    if (balls.isEmpty() || mp.isEmpty()) continue;
                    scenes++;
                    boolean mv = false, cov = false, ringS = false, ringB = false, farC = false, wrongC = false, jp = false, carrierSeen = false;
                    ArrayList<float[][]> oList = new ArrayList<>();
                    for (JSONArray bp : balls) {
                        float[][] ball = new float[T + 1][]; float[][][] m = new float[T + 1][mp.size()][];
                        for (int f = 0; f <= T; f++) {
                            float t = f / (float) T; float[] q = AnimatedSceneView.interpolatePath(bp, t);
                            ball[f] = new float[]{q[0] * s, q[1] * s};
                            for (int j = 0; j < mp.size(); j++) { float[] z = AnimatedSceneView.interpolatePath(mp.get(j), t); m[f][j] = new float[]{z[0] * s, z[1] * s}; }
                        }
                        long t0 = System.nanoTime();
                        float[][] o = AnimatedSceneView.planBallOffsets(ball, m, need, bb0[0], bb0[1], bb0[2], bb0[3], carrierOf(m, ball, s));
                        if (AnimatedSceneView.ballTouchesAnotherBall(ents, ballEntIdx.get(oList.size()), s, 2 * ballR)) o = new float[T + 1][2];
                        oList.add(o);
                        long dt = System.nanoTime() - t0; planNs += dt; worstNs = Math.max(worstNs, dt);
                        // identifiable carrier: a marker whose start position equals the ball's start position
                        int carrier = -1; double bestStart = .5 * s;
                        for (int j = 0; j < mp.size(); j++) { double d = Math.hypot(m[0][j][0] - ball[0][0], m[0][j][1] - ball[0][1]); if (d < bestStart) { bestStart = d; carrier = j; } }
                        float[] prev = null;
                        for (int f = 0; f < DENSE; f++) {
                            float t = f / (float) (DENSE - 1);
                            float[] q = AnimatedSceneView.interpolatePath(bp, t);
                            float bx = q[0] * s, by = q[1] * s;
                            float x = t * T; int i0 = Math.min(T - 1, (int) x); float fr = x - i0;
                            float ox = o[i0][0] + (o[i0 + 1][0] - o[i0][0]) * fr, oy = o[i0][1] + (o[i0 + 1][1] - o[i0][1]) * fr;
                            float[] dr = AnimatedSceneView.drawnBall(bx, by, ox, oy, bb0[0], bb0[1], bb0[2], bb0[3]); float dx = dr[0], dy = dr[1];
                            if (ox == 0f && oy == 0f && (dx != bx || dy != by)) zeroMoved++;
                            if (bx < bb0[0] || bx > bb0[2] || by < bb0[1] || by > bb0[3]) outsideFrames++;
                            double shift = Math.hypot(dx - bx, dy - by); if (shift > 1e-3) mv = true; maxShift = Math.max(maxShift, shift / s);
                            double nearAfter = 1e9, nearBefore = 1e9; int nearIdx = -1; double carrierAuth = 1e9, carrierDrawn = 1e9;
                            for (int j = 0; j < mp.size(); j++) {
                                float[] z = AnimatedSceneView.interpolatePath(mp.get(j), t); float zx = z[0] * s, zy = z[1] * s;
                                double da = Math.hypot(dx - zx, dy - zy), db = Math.hypot(bx - zx, by - zy);
                                if (da < nearAfter) { nearAfter = da; nearIdx = j; }
                                nearBefore = Math.min(nearBefore, db);
                                if (j == carrier) { carrierAuth = db; carrierDrawn = da; }
                                else {
                                    if (db < ballR + r) ringBefore++;
                                    if (da < ballR + r) { ringAfter++; ringS = true; }
                                    if (db < ballR + r) ringB = true;
                                }
                            }
                            if (nearBefore < ballR + .15 * r) coverBefore++;
                            if (nearAfter < ballR + .15 * r) { coverAfter++; cov = true; }
                            if (carrier >= 0 && carrierAuth < need) {
                                carrierSeen = true; carrierDist.add(carrierDrawn / r); maxCarrier = Math.max(maxCarrier, carrierDrawn / r);
                                if (carrierDrawn > 1.6 * r) farC = true;
                                if (nearIdx != carrier && nearAfter < carrierDrawn - 1e-3) wrongC = true;
                            }
                            if (prev != null) { double st = Math.hypot(ox - prev[0], oy - prev[1]) / s; maxStep = Math.max(maxStep, st); if (st > 1.0 * need / s) jp = true; }
                            prev = new float[]{ox, oy};
                        }
                    }
                    if (balls.size() >= 2) {
                        multiScenes++; double minB = 1e9, minA = 1e9; double dia = 2 * ballR;
                        for (int f = 0; f < DENSE; f++) {
                            float t = f / (float) (DENSE - 1); float x = t * T; int i0 = Math.min(T - 1, (int) x); float fr = x - i0;
                            float[][] auth = new float[balls.size()][], drw = new float[balls.size()][];
                            for (int k = 0; k < balls.size(); k++) {
                                float[] q = AnimatedSceneView.interpolatePath(balls.get(k), t); float bx = q[0] * s, by = q[1] * s; float[][] o = oList.get(k);
                                float ox = o[i0][0] + (o[i0 + 1][0] - o[i0][0]) * fr, oy = o[i0][1] + (o[i0 + 1][1] - o[i0][1]) * fr;
                                auth[k] = new float[]{bx, by}; drw[k] = AnimatedSceneView.drawnBall(bx, by, ox, oy, bb0[0], bb0[1], bb0[2], bb0[3]);
                            }
                            for (int a = 0; a < balls.size(); a++) for (int b = a + 1; b < balls.size(); b++) {
                                minB = Math.min(minB, Math.hypot(auth[a][0] - auth[b][0], auth[a][1] - auth[b][1]));
                                minA = Math.min(minA, Math.hypot(drw[a][0] - drw[b][0], drw[a][1] - drw[b][1]));
                            }
                        }
                        if (minB < dia) bbAuthoredClose++;
                        double allowed = Math.min(minB, dia); double deficit = (allowed - minA) / dia;
                        if (deficit > 1e-3) { bbViolations++; bbWorstDeficit = Math.max(bbWorstDeficit, deficit); }
                        if (minB < dia || deficit > 1e-3) bbEx.append(String.format("%s s%d before=%.2f after=%.2f; ", lid, si, minB / dia, minA / dia));
                    }
                    if (mv) moved++; if (cov) { coverScenes++; if (ex.length() < 200) ex.append(lid).append(" s").append(si).append("; "); }
                    if (ringS) ringScenesAfter++; if (ringB) ringScenesBefore++; if (carrierSeen) carrierScenes++; if (farC) farCarrier++; if (wrongC) wrongCarrier++; if (jp) jumpScenes++;
                }
            }
            java.util.Collections.sort(carrierDist);
            double p95 = carrierDist.isEmpty() ? 0 : carrierDist.get((int) (carrierDist.size() * .95));
            all.append(String.format("view=%.0fx%.0f scenes=%d moved=%d denseFrames/scene=%d coverFramesBefore=%d coverFramesAfter=%d coverScenesAfter=%d maxShift_units=%.2f maxDenseStep_units=%.2f stepAbove1.0need_scenes=%d "
                    + "carrierScenes=%d carrierDrawnDist_max_r=%.2f p95_r=%.2f scenesAbove1.6r=%d wrongCarrierScenes=%d nonCarrierRingTouch_scenesBefore=%d after=%d framesBefore=%d after=%d planMs_total=%d planMs_worstScene=%.2f zeroOffsetButMovedFrames=%d authoredOutsideBoundsFrames=%d examples=%s%n"
                    + "  ballBall: multiBallScenes=%d authoredCloserThan1diam=%d violations(after<min(before,1diam))=%d worstDeficit_diam=%.3f detail(minDense distance in diameters)=%s%n",
                    W, H, scenes, moved, DENSE, coverBefore, coverAfter, coverScenes, maxShift, maxStep, jumpScenes, carrierScenes, maxCarrier, p95, farCarrier, wrongCarrier,
                    ringScenesBefore, ringScenesAfter, ringBefore, ringAfter, planNs / 1000000, worstNs / 1e6, zeroMoved, outsideFrames, ex, multiScenes, bbAuthoredClose, bbViolations, bbWorstDeficit, bbEx));
        }
        try (FileWriter w = new FileWriter("build/ball-offset-metrics.txt")) { w.write(all.toString()); }
        System.out.println("BALLMETRICS\n" + all);
        assertTrue(all.length() > 0);
    }
}
