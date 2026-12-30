package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Daily session plan (Dec 2026, engine-optimization lane).
 *
 * What it fixes (proven by simulation, 8 weeks x 5 profiles x 10/15/20 min):
 * the app had no daily-session generator at all — Heute showed one next lesson
 * (MainActivity.nextLesson: first lesson in authored order with mastery < 2),
 * so a 10-minute and a 20-minute session were identical, due work was hidden
 * behind that pointer, and the Data-poor tracks were never reached (the current
 * engine reaches 1.0 lessons in 8 weeks without a configured Coach K endpoint
 * and never reaches Track 7; even with the endpoint it finishes 2.2 lessons
 * and still loses skill). The optimized plan is time-budgeted and ordered by
 * expected skill gain per minute; it is the ONLY variant in the simulation
 * with positive skill gain at 15/20 min (+0.049/+0.075 skill-index points vs
 * -0.082/-0.076 for the current engine) and the best retention (0.934).
 *
 * Minute estimates are STATED ESTIMATES (the app stores no duration metadata —
 * see engine-map-session-mastery §7): read 4 min, 1 min per quiz item, due
 * recall 2 min, retrieval question 1 min, decision scenario 6 min. Value
 * densities are derived from the simulation's learner model (see the record at
 * ~/workspace/trequo-merge-pipeline/branch-engine-optimization.md):
 * retrieval 0.016/min, weakest-track lesson 0.009/min (its own gain plus the
 * retrieval/due practice it unlocks), next lesson 0.007/min, due recall
 * 0.006/min, decision scenario 0.004/min.
 *
 * Planning is a pure read: it never writes to the store, so calling plan()
 * twice returns the same plan. The one invariant: every plan contains a lesson
 * item when one is available (progression guard) — a session of only recall
 * and decisions never moves the curriculum forward.
 */
final class DailySession {
    static final String KIND_DUE = "due";
    static final String KIND_RETRIEVAL = "retrieval";
    static final String KIND_DECISION = "decision";
    static final String KIND_LESSON = "lesson";
    /** Daily-session mission slot (W6): one assignable mission surface task. */
    static final String KIND_MISSION = "mission";
    /** Tactics slot (16 Dec 2026): one link from the plan to the game model, game lab or Tactical Board. */
    static final String KIND_TACTICS = "tactics";

    static final double MIN_READ_LESSON = 4.0;
    static final double MIN_PER_QUIZ_ITEM = 1.0;
    static final double MIN_DUE_RECALL = 2.0;
    static final double MIN_RETRIEVAL_Q = 1.0;
    static final double MIN_DECISION = 6.0;

    static final double VALUE_RETRIEVAL = 0.016;
    static final double VALUE_WEAKEST_LESSON = 0.009;
    static final double VALUE_NEXT_LESSON = 0.007;
    static final double VALUE_DUE = 0.006;
    static final double VALUE_DECISION = 0.004;

    /** Default session length in minutes; overridable per learner via the stored key. */
    static final int DEFAULT_BUDGET_MIN = 15;
    static final String KEY_BUDGET = "dailySession.budgetMin.v1";

    static final class Item {
        String kind = "";
        String lessonId = "";
        String scenarioId = "";
        String title = "";
        double estMinutes;
        /** True when the item exceeds the remaining budget but is kept as the progression guarantee. */
        boolean stretch;
        /** Mission slot only (KIND_MISSION): surface type, route, stage line. */
        String missionType = "";
        String missionRoute = "";
        String missionStageLine = "";
        /** Tactics slot only (KIND_TACTICS): the page it opens — "model", "gamelab" or "board". */
        String route = "";
    }

    private DailySession() {
    }

    static int budgetMin(KeyValueStore store) {
        if (store == null) return DEFAULT_BUDGET_MIN;
        int minutes = store.getInt(KEY_BUDGET, DEFAULT_BUDGET_MIN);
        return Math.max(5, Math.min(120, minutes));
    }

    /** First lesson item of the plan, resolved to its lesson JSON (as nextLesson does). */
    static JSONObject firstLessonJson(List<Item> plan, JSONArray tracks, JSONObject lessons) {
        if (plan == null) return null;
        for (Item item : plan) {
            if (KIND_LESSON.equals(item.kind)) return lessonJson(tracks, lessons, item.lessonId);
        }
        return null;
    }

    /** One-line plan summary for the Heute card, e.g. "~14 min · 1 lesson · 2 recall checks · 1 decision". */
    static String summaryLine(List<Item> plan) {
        if (plan == null || plan.isEmpty()) return "";
        int lessons = 0, due = 0, retrieval = 0, decisions = 0, missions = 0;
        double minutes = 0;
        for (Item item : plan) {
            minutes += item.estMinutes;
            if (KIND_LESSON.equals(item.kind)) lessons++;
            else if (KIND_DUE.equals(item.kind)) due++;
            else if (KIND_RETRIEVAL.equals(item.kind)) retrieval++;
            else if (KIND_DECISION.equals(item.kind)) decisions++;
            else if (KIND_MISSION.equals(item.kind)) missions++;
        }
        StringBuilder sb = new StringBuilder("~").append((int) Math.round(minutes)).append(" min");
        if (lessons > 0) sb.append(" · ").append(lessons).append(lessons == 1 ? " lesson" : " lessons");
        if (due > 0) sb.append(" · ").append(due).append(due == 1 ? " recall check" : " recall checks");
        if (retrieval > 0) sb.append(" · ").append(retrieval).append(retrieval == 1 ? " retrieval question" : " retrieval questions");
        if (decisions > 0) sb.append(" · ").append(decisions).append(decisions == 1 ? " decision" : " decisions");
        if (missions > 0) sb.append(" · ").append(missions).append(missions == 1 ? " mission" : " missions");
        return sb.toString();
    }

    static double totalMinutes(List<Item> plan) {
        double total = 0;
        if (plan != null) for (Item item : plan) total += item.estMinutes;
        return total;
    }


    /** Lesson ids in authored track/lesson order. */
    static List<String> lessonIdsInOrder(JSONArray tracks) {
        List<String> ids = new ArrayList<>();
        if (tracks == null) return ids;
        for (int i = 0; i < tracks.length(); i++) {
            JSONObject track = tracks.optJSONObject(i);
            JSONArray items = track == null ? null : track.optJSONArray("lessons");
            if (items == null) continue;
            for (int j = 0; j < items.length(); j++) {
                JSONObject lesson = items.optJSONObject(j);
                if (lesson == null) continue;
                String id = lesson.optString("id");
                if (!id.isEmpty()) ids.add(id);
            }
        }
        return ids;
    }

    /** The old rule, as a candidate: first lesson in authored order with mastery < 2. */
    static String nextLessonId(KeyValueStore store, JSONArray tracks, Set<String> exclude) {
        for (String id : lessonIdsInOrder(tracks)) {
            if (exclude != null && exclude.contains(id)) continue;
            if (store.getInt("mastery." + id, 0) < 2) return id;
        }
        return null;
    }

    /** First lesson with mastery < 2 in the track with the lowest mean stored mastery. */
    static String weakestTrackLesson(KeyValueStore store, JSONArray tracks, Set<String> exclude) {
        if (tracks == null) return null;
        int worstTrack = -1;
        double worstMean = Double.MAX_VALUE;
        for (int i = 0; i < tracks.length(); i++) {
            JSONObject track = tracks.optJSONObject(i);
            JSONArray items = track == null ? null : track.optJSONArray("lessons");
            if (items == null || items.length() == 0) continue;
            double sum = 0;
            int count = 0;
            for (int j = 0; j < items.length(); j++) {
                JSONObject lesson = items.optJSONObject(j);
                if (lesson == null) continue;
                String id = lesson.optString("id");
                if (id.isEmpty()) continue;
                sum += store.getInt("mastery." + id, 0);
                count++;
            }
            if (count == 0) continue;
            double mean = sum / count;
            if (mean < worstMean) {
                worstMean = mean;
                worstTrack = i;
            }
        }
        if (worstTrack < 0) return null;
        JSONObject track = tracks.optJSONObject(worstTrack);
        JSONArray items = track == null ? null : track.optJSONArray("lessons");
        if (items == null) return null;
        for (int j = 0; j < items.length(); j++) {
            JSONObject lesson = items.optJSONObject(j);
            if (lesson == null) continue;
            String id = lesson.optString("id");
            if (id.isEmpty()) continue;
            if (exclude != null && exclude.contains(id)) continue;
            if (store.getInt("mastery." + id, 0) < 2) return id;
        }
        return null;
    }

    static double baseLessonCost(JSONArray tracks, JSONObject lessons, String lessonId) {
        JSONObject lesson = lessonJson(tracks, lessons, lessonId);
        int quizCount = 0;
        if (lesson != null) {
            JSONArray quiz = lesson.optJSONArray("quiz");
            quizCount = quiz == null ? 0 : quiz.length();
        }
        return MIN_READ_LESSON + quizCount * MIN_PER_QUIZ_ITEM;
    }

    static String lessonTitle(JSONArray tracks, JSONObject lessons, String lessonId) {
        JSONObject lesson = lessonJson(tracks, lessons, lessonId);
        if (lesson == null) return lessonId;
        String name = lesson.optString("name", "").trim();
        if (!name.isEmpty()) return name;
        String title = lesson.optString("title", "").trim();
        return title.isEmpty() ? lessonId : title;
    }


    /** Lesson JSON as MainActivity.nextLesson returns it: a copy with trackNum. */
    static JSONObject lessonJson(JSONArray tracks, JSONObject lessons, String lessonId) {
        if (tracks != null) {
            for (int i = 0; i < tracks.length(); i++) {
                JSONObject track = tracks.optJSONObject(i);
                JSONArray items = track == null ? null : track.optJSONArray("lessons");
                if (items == null) continue;
                for (int j = 0; j < items.length(); j++) {
                    JSONObject lesson = items.optJSONObject(j);
                    if (lesson == null) continue;
                    if (lessonId.equals(lesson.optString("id"))) {
                        try {
                            JSONObject copy = new JSONObject(lesson.toString());
                            copy.put("trackNum", track.optInt("num"));
                            return copy;
                        } catch (Exception ignored) {
                            return lesson;
                        }
                    }
                }
            }
        }
        if (lessons != null) return lessons.optJSONObject(lessonId);
        return null;
    }
}
