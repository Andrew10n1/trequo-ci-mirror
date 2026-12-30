package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * The formats a lesson really offers, from usable data only (not from a field merely being present):
 * Diagram: at least one scene with a drawn entity (player, ball or cone with a finite point, or a zone with a 4-number rect). Arc, ring and label entities alone do not count.
 * Quiz: at least one question with text, at least 2 non-empty options and a correct index that points at one of them (the quiz screen scores on it).
 * Practical task and Critique: non-empty text the lesson screens actually show (practicalTask; critique pairs with a title and a body).
 * Diagram also counts box-and-arrow (nodes) and week scenes. Story: a scene with read text or any drawn scene, since Story mode shows read text one line at a time.
 * Order is fixed so rows look the same across lessons.
 */
final class LessonFormats {
    static final String DIAGRAM = "Diagram", STORY = "Story", QUIZ = "Quiz", TASK = "Practical task", CRITIQUE = "Critique";

    private LessonFormats() { }

    static List<String> of(JSONObject lesson) {
        List<String> out = new ArrayList<>();
        if (lesson == null) return out;
        boolean diagram = hasDrawnScene(lesson.optJSONArray("scenes"));
        if (diagram) out.add(DIAGRAM);
        if (hasStory(lesson.optJSONArray("scenes"))) out.add(STORY);
        if (hasUsableQuiz(lesson.optJSONArray("quiz"))) out.add(QUIZ);
        if (!lesson.optString("practicalTask", "").trim().isEmpty()) out.add(TASK);
        if (hasCritique(lesson.optJSONArray("critique"))) out.add(CRITIQUE);
        return out;
    }

    /** One honest line for a set of lessons: what every lesson has, plus any format only some have. */
    static String describe(java.util.List<JSONObject> lessons) {
        String[] names = {DIAGRAM, STORY, QUIZ, TASK, CRITIQUE};
        String[] words = {"a scene diagram", "story mode", "a quiz", "a practical task", "a critique"};
        int n = lessons.size();
        if (n == 0) return "";
        int[] counts = new int[names.length];
        for (JSONObject lesson : lessons) {
            List<String> f = of(lesson);
            for (int i = 0; i < names.length; i++) if (f.contains(names[i])) counts[i]++;
        }
        List<String> all = new ArrayList<>(), some = new ArrayList<>();
        for (int i = 0; i < names.length; i++) {
            if (counts[i] == n) all.add(words[i]);
            else if (counts[i] > 0) some.add(words[i] + " in " + counts[i] + " of " + n);
        }
        StringBuilder out = new StringBuilder();
        if (!all.isEmpty()) {
            out.append(n == 1 ? "This lesson has " : n == 2 ? "Both lessons have " : "Every lesson has ");
            for (int i = 0; i < all.size(); i++) out.append(i == 0 ? "" : i == all.size() - 1 ? " and " : ", ").append(all.get(i));
            out.append('.');
        }
        if (!some.isEmpty()) out.append(out.length() > 0 ? " Also " : "Formats: ").append(String.join(", ", some)).append('.');
        return out.toString();
    }

    static boolean hasDrawnScene(JSONArray scenes) {
        for (int i = 0; scenes != null && i < scenes.length(); i++) {
            JSONObject scene = scenes.optJSONObject(i);
            JSONObject anim = scene == null ? null : scene.optJSONObject("anim");
            if (flowDrawn(scene == null ? null : scene.optJSONObject("diagram")) || (scene != null && scene.optJSONObject("week") != null)) return true;
            JSONArray entities = anim == null ? null : anim.optJSONArray("entities");
            for (int k = 0; entities != null && k < entities.length(); k++) if (drawn(entities.optJSONObject(k))) return true;
        }
        return false;
    }

    /** Story mode opens for any lesson with a scene, and shows each scene's caption and read text; text alone is a valid story. */
    static boolean hasStory(JSONArray scenes) {
        for (int i = 0; scenes != null && i < scenes.length(); i++) {
            JSONObject scene = scenes.optJSONObject(i);
            if (scene != null && !scene.optString("read", "").trim().isEmpty()) return true;
        }
        return hasDrawnScene(scenes);
    }

    /** Box-and-arrow scenes (drawn by AnimatedSceneView.drawDiagram): need a node with a position and size. */
    private static boolean flowDrawn(JSONObject d) {
        JSONArray nodes = d == null ? null : d.optJSONArray("nodes");
        for (int i = 0; nodes != null && i < nodes.length(); i++) {
            JSONObject n = nodes.optJSONObject(i);
            if (n != null && !Double.isNaN(n.optDouble("x")) && !Double.isNaN(n.optDouble("y"))
                    && n.optDouble("w", 0) > 0 && n.optDouble("h", 0) > 0) return true;
        }
        return false;
    }

    private static boolean drawn(JSONObject e) {
        if (e == null) return false;
        String type = e.optString("type", "player");
        if ("zone".equals(type)) return finiteCount(e.optJSONArray("rect")) >= 4;
        if ("player".equals(type) || "ball".equals(type) || "cone".equals(type)) {
            JSONArray path = e.optJSONArray("path");
            JSONArray first = path == null ? null : path.optJSONArray(0);
            return finiteCount(first) >= 2;
        }
        return false;
    }

    private static int finiteCount(JSONArray a) {
        int n = 0;
        for (int i = 0; a != null && i < a.length(); i++) {
            double v = a.optDouble(i, Double.NaN);
            if (!Double.isNaN(v) && !Double.isInfinite(v)) n++;
        }
        return n;
    }

    static boolean hasUsableQuiz(JSONArray quiz) {
        for (int i = 0; quiz != null && i < quiz.length(); i++) {
            JSONObject q = quiz.optJSONObject(i);
            if (q == null || q.optString("q", "").trim().isEmpty()) continue;
            JSONArray opts = q.optJSONArray("opts");
            if (opts == null || opts.length() < 2) continue;
            int correct = q.optInt("correct", -1);
            if (correct < 0 || correct >= opts.length()) continue;
            boolean allText = true;
            for (int k = 0; k < opts.length(); k++) if (opts.optString(k, "").trim().isEmpty()) allText = false;
            if (allText) return true;
        }
        return false;
    }

    private static boolean hasCritique(JSONArray critique) {
        for (int i = 0; critique != null && i < critique.length(); i++) {
            JSONArray item = critique.optJSONArray(i);
            if (item != null && !item.optString(0, "").trim().isEmpty() && !item.optString(1, "").trim().isEmpty()) return true;
        }
        return false;
    }
}
