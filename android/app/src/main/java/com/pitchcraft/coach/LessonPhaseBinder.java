package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Timeline phase keyframes for the pitch-true phase progression
 * (owner 2026-12-27), split from {@link LessonSceneAdapter} so the
 * adapter stays under its god-file ceiling. Geometry comes only from
 * the lesson's own scene anims; see {@link FreezeTimelinePitchModel}.
 */
final class LessonPhaseBinder {

    private LessonPhaseBinder() {}

/** Phase keyframes for the timeline pitch: labels + keyframed marks. */
static final class PhaseData {
    final List<String> labels;
    final List<LessonSurfaceModel.PlayerMark> players;
    final float[] ball; // one point per phase, or null when no ball authored
    PhaseData(List<String> labels,
              List<LessonSurfaceModel.PlayerMark> players, float[] ball) {
        this.labels = labels;
        this.players = players;
        this.ball = ball;
    }
}

/**
 * Timeline phase keyframes from the lesson's own scenes: each scene
 * with tracked players is one phase, labelled by its caption, and
 * every player (matched by team+shirt across scenes) carries one
 * authored start position per phase -- held at the last authored
 * position in phases where that shirt is not drawn, never invented
 * elsewhere. The ball likewise holds its nearest authored start.
 * Returns null with fewer than two player scenes or a missing
 * caption: the editable blocks then stand alone, honestly.
 */
static PhaseData phaseData(JSONObject lesson) {
    JSONArray scenes = LessonSceneAdapter.array(lesson, "scenes");
    List<String> labels = new ArrayList<>();
    List<java.util.Map<String, float[]>> frames = new ArrayList<>();
    List<float[]> ballFrames = new ArrayList<>();
    java.util.Map<String, int[]> identity = new java.util.LinkedHashMap<>();
    for (int i = 0; scenes != null && i < scenes.length(); i++) {
        JSONObject scene = scenes.optJSONObject(i);
        JSONObject anim = scene == null ? null : scene.optJSONObject("anim");
        JSONArray entities = anim == null ? null : anim.optJSONArray("entities");
        java.util.Map<String, float[]> frame = new java.util.LinkedHashMap<>();
        float[] ballAt = null;
        for (int j = 0; entities != null && j < entities.length(); j++) {
            JSONObject entity = entities.optJSONObject(j);
            if (entity == null) continue;
            float[] path = LessonSceneAdapter.entityPath(entity);
            if (path == null) continue;
            String type = entity.optString("type", "");
            if ("player".equals(type)) {
                boolean ours = !"them".equals(entity.optString("team", ""));
                int number = entity.optInt("num", frame.size() + 1);
                String key = (ours ? "us" : "them") + number;
                frame.put(key, new float[]{path[0], path[1]});
                identity.putIfAbsent(key,
                        new int[]{number, ours ? 1 : 0});
            } else if ("ball".equals(type) && ballAt == null) {
                ballAt = new float[]{path[0], path[1]};
            }
        }
        if (frame.isEmpty()) continue;
        String cap = LessonSceneAdapter.text(scene, "cap");
        if (cap.isEmpty()) return null;
        labels.add(cap);
        frames.add(frame);
        ballFrames.add(ballAt);
    }
    if (labels.size() < 2) return null;
    int phases = labels.size();
    List<LessonSurfaceModel.PlayerMark> players = new ArrayList<>();
    for (java.util.Map.Entry<String, int[]> e : identity.entrySet()) {
        float[] path = new float[phases * 2];
        float[] held = null;
        // Seed from the first phase that draws this shirt, then hold.
        for (int i = 0; i < phases; i++) {
            float[] at = frames.get(i).get(e.getKey());
            if (at != null) { held = at; break; }
        }
        for (int i = 0; i < phases; i++) {
            float[] at = frames.get(i).get(e.getKey());
            if (at != null) held = at;
            path[i * 2] = held[0];
            path[i * 2 + 1] = held[1];
        }
        players.add(new LessonSurfaceModel.PlayerMark(
                e.getValue()[0], e.getValue()[1] == 1, path));
    }
    float[] ball = null;
    float[] heldBall = null;
    for (float[] at : ballFrames) if (at != null) { heldBall = at; break; }
    if (heldBall != null) {
        ball = new float[phases * 2];
        for (int i = 0; i < phases; i++) {
            if (ballFrames.get(i) != null) heldBall = ballFrames.get(i);
            ball[i * 2] = heldBall[0];
            ball[i * 2 + 1] = heldBall[1];
        }
    }
    return new PhaseData(labels, players, ball);
}
/**
 * Authored timeline blocks from lesson.visualTimeline. Returns empty
 * for flagged/absent/malformed entries so the caller keeps the honest
 * apply[] + TIMELINE_LOAD_ABSENT fallback. A null value is the
 * learner-set draft start (neutral 0.5 by design, labelled as such in
 * the sidecar basis), never presented as lesson data.
 */
static List<LessonSurfaceModel.SubjectItem> timelineItems(
        JSONObject lesson, LessonVisual.Locale primary) {
    JSONObject timeline = LessonSceneAdapter.object(lesson, "visualTimeline");
    String mode = timeline == null ? "" : timeline.optString("mode", "");
    if (!"authored".equals(mode) && !"learner-set".equals(mode)
            && !"mixed".equals(mode)) {
        return new ArrayList<>();
    }
    JSONArray blocks = timeline.optJSONArray("items");
    List<LessonSurfaceModel.SubjectItem> items = new ArrayList<>();
    for (int i = 0; blocks != null && i < blocks.length(); i++) {
        JSONObject block = blocks.optJSONObject(i);
        String label = block == null ? "" : block.optString("label", "").trim();
        if (label.isEmpty()) return new ArrayList<>();
        float value = block.isNull("value")
                ? 0.5f : (float) block.optDouble("value", 0.5);
        items.add(LessonSceneAdapter.item("block-" + i, label, primary, value, null));
    }
    return items.size() >= 2 ? items : new ArrayList<>();
}
}
