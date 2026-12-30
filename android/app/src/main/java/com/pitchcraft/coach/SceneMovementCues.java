package com.pitchcraft.coach;

import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Derived movement cues for the scene board (27 Dec 2026, all570 renderer
 * lane), split out of AnimatedSceneView under the C-13 god-file ceiling.
 * Direction comes from the authored paths themselves, so every scene reads
 * without new data.
 */
final class SceneMovementCues {
    private static final DashPathEffect DASH_RUN = new DashPathEffect(new float[]{9, 7}, 0);
    private static final DashPathEffect DASH_GHOST = new DashPathEffect(new float[]{8, 6}, 0);

    private SceneMovementCues() {}

/**
 * Derived movement cues (27 Dec 2026): direction comes from the authored
 * paths themselves, so every scene reads without new data. A player path
 * is a run — dashed lavender arrow to the destination, travelled part
 * solid and quiet, ghost token where the run started, destination ring
 * settling in on arrival. The ball path is the pass — solid gold (gold
 * once), travelled part full gold, still-to-come gold faint. Pressing is
 * never inferred; only authored arrow entities claim it. Cones stand
 * still and draw no trail. Under reduced motion the complete final frame
 * shows ghost, full arrows and destination rings static.
 */
static void draw(Canvas canvas, Paint paint, JSONArray entities, float sceneOx, float sceneOy,
        float sx, float sy, float symbolBase, float cur, boolean reduced) {
    float ghostA = SceneVocabulary.ghostAlpha(cur, reduced);
    float destA = SceneVocabulary.destinationAlpha(cur, reduced);
    float radius = symbolBase * .035f;
    for (int i = 0; i < entities.length(); i++) {
        JSONObject entity = entities.optJSONObject(i);
        JSONArray path = entity == null ? null : entity.optJSONArray("path");
        if (path == null || path.length() < 2) continue;
        String trailType = entity.optString("type");
        boolean ball = "ball".equals(trailType);
        boolean player = AnimatedSceneView.isMarkerType(trailType);
        if (!ball && !player) continue;
        if (SceneVocabulary.netMove(path) < SceneVocabulary.CUE_MIN_MOVE) continue;
        float curve = SceneVocabulary.curveAmount(entity);
        float[] start = AnimatedSceneView.interpolatePath(path, 0f, curve);
        float[] end = AnimatedSceneView.interpolatePath(path, 1f, curve);
        // Future path first (faint), travelled path over it (full).
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        if (ball) {
            paint.setPathEffect(null);
            paint.setStrokeWidth(Math.max(2.5f, symbolBase / 130f));
            paint.setColor(SceneTokens.SCENE_PASS_FAINT);
            canvas.drawPath(samplePath(sceneOx, sceneOy, path, curve, 0f, 1f, sx, sy), paint);
            if (cur > 0f) {
                paint.setColor(SceneTokens.SCENE_PASS);
                canvas.drawPath(samplePath(sceneOx, sceneOy, path, curve, 0f, cur, sx, sy), paint);
            }
        } else {
            paint.setStrokeWidth(Math.max(2f, symbolBase / 170f));
            paint.setColor(SceneTokens.SCENE_RUN_FAINT);
            paint.setPathEffect(DASH_RUN);
            canvas.drawPath(samplePath(sceneOx, sceneOy, path, curve, 0f, 1f, sx, sy), paint);
            if (cur > 0f) {
                paint.setColor(SceneTokens.SCENE_RUN);
                paint.setPathEffect(null);
                paint.setStrokeWidth(Math.max(1.5f, symbolBase / 240f));
                canvas.drawPath(samplePath(sceneOx, sceneOy, path, curve, 0f, cur, sx, sy), paint);
            }
            paint.setPathEffect(null);
        }
        // Arrow head at the destination, aimed along the final segment.
        float[] before = AnimatedSceneView.interpolatePath(path, 0.92f, curve);
        float[] head = SceneVocabulary.arrowHead(before, end, 1f, ball ? 3.4f : 2.8f);
        if (head != null && head[2] != head[0]) {
            Path tip = new Path();
            tip.moveTo(sceneOx + head[0] * sx, sceneOy + head[1] * sy);
            tip.lineTo(sceneOx + head[2] * sx, sceneOy + head[3] * sy);
            tip.lineTo(sceneOx + head[4] * sx, sceneOy + head[5] * sy);
            tip.close();
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(ball ? SceneTokens.SCENE_PASS : SceneTokens.SCENE_RUN);
            canvas.drawPath(tip, paint);
            paint.setStyle(Paint.Style.STROKE);
        }
        if (player) {
            float gx = sceneOx + start[0] * sx, gy = sceneOy + start[1] * sy;
            if (ghostA > 0f) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(1.5f, symbolBase / 300f));
                paint.setColor(SceneVocabulary.withAlpha(SceneTokens.SCENE_GHOST, ghostA));
                paint.setPathEffect(DASH_GHOST);
                canvas.drawCircle(gx, gy, radius, paint);
                paint.setPathEffect(null);
                String num = entity.optString("num", "");
                if (!num.isEmpty()) {
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(SceneVocabulary.withAlpha(SceneTokens.SCENE_GHOST, ghostA));
                    paint.setTextSize(radius * (num.length() > 2 ? .92f : 1.18f));
                    canvas.drawText(num, gx - paint.measureText(num) / 2f, gy + paint.getTextSize() * .35f, paint);
                }
            }
            if (destA > 0f) {
                float dx = sceneOx + end[0] * sx, dy = sceneOy + end[1] * sy;
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(1.5f, symbolBase / 300f));
                paint.setColor(SceneVocabulary.withAlpha(SceneTokens.SCENE_GHOST, destA * .8f));
                canvas.drawCircle(dx, dy, radius * 1.28f, paint);
            }
        }
    }
    paint.setPathEffect(null);
    paint.setStyle(Paint.Style.FILL);
}

/** Sampled sub-path between two progress fractions, in view pixels (curve-aware, so cue and motion agree). */
private static Path samplePath(float sceneOx, float sceneOy, JSONArray path, float curve, float from, float to, float sx, float sy) {
    Path out = new Path();
    int steps = 28;
    for (int step = 0; step <= steps; step++) {
        float t = from + (to - from) * step / (float) steps;
        float[] pos = AnimatedSceneView.interpolatePath(path, t, curve);
        float x = sceneOx + pos[0] * sx, y = sceneOy + pos[1] * sy;
        if (step == 0) out.moveTo(x, y); else out.lineTo(x, y);
    }
    return out;
}
}
