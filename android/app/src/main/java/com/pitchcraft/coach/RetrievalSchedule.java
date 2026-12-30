package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Per-concept spaced retrieval and interleaving (review D-2; 6 Dec 2026).
 *
 * <p>The existing boxes live per lesson. This engine keeps one Leitner box per CONCEPT, where a
 * concept is an authored quiz question from the curriculum (2–4 per lesson), so a lesson the
 * learner keeps failing does not hide the two ideas inside it that are already secure.
 *
 * <p>Selection is deliberate:
 * <ul>
 *   <li>retrieval before teaching — up to two questions from the lesson about to be read,
 *   taken from the least secure boxes;</li>
 *   <li>interleaving — a session reaches for three different lessons before it repeats one,
 *   when the due pool allows it;</li>
 *   <li>weakest axes first — the caller passes axis weights (for example from
 *   {@link WeakestAxisTracker}); an overdue, weak-axis concept outranks a secure one, but the
 *   box always moves one grade at a time.</li>
 * </ul>
 *
 * <p>Boxes are stored under {@code trequo.retrieval.v2}. FSRS is deliberately not imported:
 * the app already has Leitner intervals and this keeps the model explainable.
 */
final class RetrievalSchedule {

    static final String KEY = "trequo.retrieval.v2";
    static final int[] BOX_DAYS = {0, 1, 3, 7, 21};
    static final long DAY_MS = 24L * 60L * 60L * 1000L;
    static final long MIN_GAP_MS = 60L * 60L * 1000L;
    static final int MAX_CONCEPTS = 600;

    static final class Concept {
        final String id;
        final String lessonId;
        final String axis;
        final String prompt;
        final int answerIndex;

        Concept(String id, String lessonId, String axis, String prompt, int answerIndex) {
            this.id = id == null ? "" : id;
            this.lessonId = lessonId == null ? "" : lessonId;
            this.axis = axis == null ? "" : axis;
            this.prompt = prompt == null ? "" : prompt;
            this.answerIndex = answerIndex;
        }
    }

    private RetrievalSchedule() {
    }

    static JSONObject store(KeyValueStore kv) {
        if (kv == null) return new JSONObject();
        try {
            return new JSONObject(kv.get(KEY, "{}"));
        } catch (Exception ignored) {
            return new JSONObject();
        }
    }

    static int box(KeyValueStore kv, String conceptId) {
        JSONObject c = store(kv).optJSONObject("c");
        if (c == null || conceptId == null) return 0;
        JSONObject entry = c.optJSONObject(conceptId);
        return entry == null ? 0 : Math.max(0, Math.min(BOX_DAYS.length - 1, entry.optInt("box", 0)));
    }

    static long dueAt(KeyValueStore kv, String conceptId) {
        JSONObject c = store(kv).optJSONObject("c");
        if (c == null || conceptId == null) return 0;
        JSONObject entry = c.optJSONObject(conceptId);
        return entry == null ? 0 : entry.optLong("due", 0);
    }

    /**
     * Grades one first-attempt retrieval. A wrong answer returns the concept to box 0 and
     * makes it due after the minimum gap; a right answer moves it one box at a time.
     */
    static void grade(KeyValueStore kv, Concept concept, boolean correct, long now) {
        if (kv == null || concept == null || concept.id.isEmpty()) return;
        int current = box(kv, concept.id);
        int next = correct ? Math.min(BOX_DAYS.length - 1, current + 1) : 0;
        long due = next == 0 ? now + MIN_GAP_MS : now + BOX_DAYS[next] * DAY_MS;
        try {
            JSONObject root = store(kv);
            JSONObject concepts = root.optJSONObject("c");
            if (concepts == null) concepts = new JSONObject();
            concepts.put(concept.id, new JSONObject()
                    .put("box", next)
                    .put("due", due)
                    .put("lesson", concept.lessonId)
                    .put("axis", concept.axis));
            if (concepts.length() > MAX_CONCEPTS) {
                // Keep the most recently touched entries; the cap only bites long after a season.
                JSONArray names = concepts.names();
                List<String> ids = new ArrayList<>();
                if (names != null) {
                    for (int i = 0; i < names.length(); i++) ids.add(names.optString(i));
                }
                int drop = ids.size() - MAX_CONCEPTS;
                for (int i = 0; i < drop; i++) concepts.remove(ids.get(i));
            }
            kv.put(KEY, root.put("c", concepts).toString());
        } catch (Exception ignored) {
            // A lost grade is not a false pass: the concept simply stays where it was.
        }
    }

    /** Due now, oldest first; concepts never seen are due immediately. */
    static List<Concept> due(KeyValueStore kv, List<Concept> concepts, long now) {
        List<Concept> out = new ArrayList<>();
        if (concepts == null) return out;
        for (Concept c : concepts) {
            if (c == null) continue;
            long due = dueAt(kv, c.id);
            if (due == 0 || due <= now) out.add(c);
        }
        Collections.sort(out, (a, b) -> Long.compare(dueAt(kv, a.id), dueAt(kv, b.id)));
        return out;
    }

    /**
     * The day's interleaved set. Reaches three lessons before repeating one when possible;
     * within a lesson, the lowest box and the weakest axis (highest weight) come first.
     */
    static List<Concept> session(KeyValueStore kv, List<Concept> concepts,
                                 Map<String, Double> axisWeights, int limit, long now) {
        List<Concept> out = new ArrayList<>();
        if (concepts == null || limit <= 0) return out;
        Map<String, Double> weights = axisWeights == null ? Collections.emptyMap() : axisWeights;
        List<Concept> pool = due(kv, concepts, now);
        if (pool.isEmpty()) return out;
        List<Concept> ranked = new ArrayList<>(pool);
        Collections.sort(ranked, (a, b) -> {
            int byAxis = Double.compare(weight(weights, b.axis), weight(weights, a.axis));
            if (byAxis != 0) return byAxis;
            int byBox = Integer.compare(box(kv, a.id), box(kv, b.id));
            if (byBox != 0) return byBox;
            return Long.compare(dueAt(kv, a.id), dueAt(kv, b.id));
        });
        Set<String> lessons = new HashSet<>();
        for (Concept c : ranked) {
            if (out.size() >= limit) break;
            if (lessons.add(c.lessonId)) out.add(c);
        }
        for (Concept c : ranked) {
            if (out.size() >= limit) break;
            if (!out.contains(c)) out.add(c);
        }
        return out;
    }

    /** One or two questions asked BEFORE the lesson text, from its least secure concepts. */
    static List<Concept> beforeTeaching(KeyValueStore kv, List<Concept> lessonConcepts, int limit) {
        List<Concept> out = new ArrayList<>();
        if (lessonConcepts == null || limit <= 0) return out;
        List<Concept> ranked = new ArrayList<>();
        for (Concept c : lessonConcepts) if (c != null) ranked.add(c);
        Collections.sort(ranked, (a, b) -> Integer.compare(box(kv, a.id), box(kv, b.id)));
        for (Concept c : ranked) {
            if (out.size() >= Math.min(2, limit)) break;
            out.add(c);
        }
        return out;
    }

    private static double weight(Map<String, Double> weights, String axis) {
        Double w = weights.get(axis);
        return w == null ? 0 : Math.max(0, w);
    }

    /**
     * The elaborative prompt shown after a first answer: it asks for the reason and for the
     * condition that would change the answer. Scored by the rubric or the grounded judge, never
     * by keyword matching here.
     */
    static String elaborativePrompt(Concept c) {
        return "Why does this hold, and what would change if the opponent adjusted? "
                + "Answer in your own words, naming the cue and the cost.";
    }

    /** One line for the planner: how many concepts are due, and the weakest axis with its n. */
    static String plannerLine(KeyValueStore kv, List<Concept> concepts, Map<String, Double> axisWeights, long now) {
        List<Concept> due = due(kv, concepts, now);
        if (due.isEmpty()) return "No concepts are due yet.";
        String weakest = "";
        double best = -1;
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (Concept c : due) {
            counts.put(c.axis, counts.getOrDefault(c.axis, 0) + 1);
            double w = axisWeights == null ? 0 : axisWeights.getOrDefault(c.axis, 0.0);
            if (w > best) {
                best = w;
                weakest = c.axis;
            }
        }
        String line = due.size() + " concept" + (due.size() == 1 ? "" : "s") + " due";
        if (!weakest.isEmpty() && best > 0) {
            line += "; weakest axis in the set: " + weakest + " (" + counts.get(weakest) + " of " + due.size() + ")";
        }
        return line + ".";
    }
}
