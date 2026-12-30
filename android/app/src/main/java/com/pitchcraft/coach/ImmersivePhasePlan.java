package com.pitchcraft.coach;

import com.pitchcraft.coach.learning.CoachingDecisionFeedback;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Adaptive five-phase lesson plan. ENTER, SEE, DECIDE, APPLY, RETAIN are filled only from authored lesson
 * fields; the start phase and the reason are chosen only from stored evidence (saved quiz result, written
 * decision, recall log). Phases without authored material are skipped. No progress, score or weakness is invented.
 */
final class ImmersivePhasePlan {
    static final String PHASES = "ENTER,SEE,DECIDE,APPLY,RETAIN";
    private static final String[] NAMES = {"ENTER", "SEE", "DECIDE", "APPLY", "RETAIN"};
    private static final double WEAK_RESULT = 0.75;

    static final class Phase {
        final String name;
        final int number;
        final String title;
        final String body;
        final JSONObject scene;
        final JSONObject quizItem;
        final int quizIndex;
        final List<String> bullets;
        final String challenge;
        final String consequence;
        final String critique;

        Phase(String name, int number, String title, String body, JSONObject scene, JSONObject quizItem,
              int quizIndex, List<String> bullets, String challenge, String consequence, String critique) {
            this.name = name;
            this.number = number;
            this.title = title;
            this.body = body;
            this.scene = scene;
            this.quizItem = quizItem;
            this.quizIndex = quizIndex;
            this.bullets = bullets;
            this.challenge = challenge;
            this.consequence = consequence;
            this.critique = critique;
        }
    }

    static final class Plan {
        final List<Phase> phases = new ArrayList<>();
        final int start;
        final String reason;

        Plan(int start, String reason) {
            this.start = start;
            this.reason = reason;
        }

        Phase phase(String name) {
            for (Phase p : phases) if (name.equals(p.name)) return p;
            return null;
        }
    }

    private ImmersivePhasePlan() {
    }

    static Plan build(CurriculumRepository curriculum, KeyValueStore store, String lessonId) {
        JSONObject lesson = curriculum == null ? null : curriculum.lesson(lessonId);
        if (lesson == null) return new Plan(0, "This lesson is not available in the authored curriculum.");

        JSONArray scenes = lesson.optJSONArray("scenes");
        JSONObject firstScene = scenes == null || scenes.length() == 0 ? null : scenes.optJSONObject(0);
        JSONArray quiz = lesson.optJSONArray("quiz");
        JSONObject situation = lesson.optJSONObject("situationScene");
        JSONArray apply = lesson.optJSONArray("apply");
        String practical = lesson.optString("practicalTask", "").trim();
        String why = lesson.optJSONObject("whyItMatters") == null
                ? "" : lesson.optJSONObject("whyItMatters").optString("text", "").trim();
        JSONArray points = lesson.optJSONArray("teachingPoints");
        String principle = points == null || points.length() == 0 ? "" : points.optString(0, "").trim();

        int missed = missedQuizIndex(store, lessonId, quiz);
        int decideIndex = 0;
        int retainIndex = quiz == null ? -1 : (missed >= 0 ? missed : Math.min(1, quiz.length() - 1));
        if (quiz != null && quiz.length() > 1 && retainIndex == 0) decideIndex = 1;

        JSONArray critique = lesson.optJSONArray("critique");
        String critiqueText = critique == null || critique.length() == 0
                ? "" : critique.optJSONArray(0).optString(1, "").trim();
        String seeBody = principle.isEmpty() ? why : principle;
        if (firstScene != null && seeBody.equalsIgnoreCase(firstScene.optString("cap", "").trim())) {
            seeBody = why;
        }

        List<Phase> phases = new ArrayList<>();
        phases.add(new Phase("ENTER", 1, lesson.optString("title", "").trim(),
                firstScene == null ? lesson.optString("outcome", "").trim() : firstScene.optString("cap", "").trim(),
                null, quizItem(quiz, 0), 0, new ArrayList<String>(), "", "", ""));
        if (firstScene != null) {
            phases.add(new Phase("SEE", 2, "Observe the structure", seeBody, firstScene, null, -1,
                    new ArrayList<String>(), "", "", ""));
        }
        if (situation != null && quiz != null && quiz.length() > 0) {
            phases.add(new Phase("DECIDE", 3, "YOUR DECISION",
                    situation.optString("cap", "").trim(), situation, quizItem(quiz, decideIndex),
                    decideIndex, new ArrayList<String>(), "", explanation(quizItem(quiz, decideIndex)),
                    critiqueText));
        }
        List<String> applyLines = new ArrayList<>();
        for (int i = 0; apply != null && i < apply.length(); i++) {
            String line = apply.optString(i, "").trim();
            if (!line.isEmpty()) applyLines.add(line);
        }
        if (!practical.isEmpty() || !applyLines.isEmpty()) {
            phases.add(new Phase("APPLY", 4, "Take it onto the pitch", practical, null, null, -1,
                    applyLines, relatedChallenge(curriculum, store, lessonId), "", ""));
        }
        if (quiz != null && quiz.length() > 0) {
            phases.add(new Phase("RETAIN", 5, "Bring it back", "", null, quizItem(quiz, retainIndex),
                    retainIndex, new ArrayList<String>(), "", explanation(quizItem(quiz, retainIndex)), ""));
        }

        int[] score = LearnRetrieval.parseScore(store.get("quiz." + lessonId, ""));
        String answer = store.get("answer." + lessonId, "").trim();
        int start = 0;
        String reason;
        if (score != null && (double) score[0] / score[1] < WEAK_RESULT && planHas(phases, "RETAIN")) {
            start = indexOf(phases, "RETAIN");
            reason = "Your saved quiz result on this lesson is " + score[0] + " of " + score[1]
                    + " correct. Begin with retrieval.";
        } else if (!answer.isEmpty() && planHas(phases, "DECIDE") && needsThinking(answer, situation, principle)) {
            start = indexOf(phases, "DECIDE");
            reason = "Your saved written decision does not yet name both an observation and an action. Begin with the decision.";
        } else {
            reason = "No stored evidence yet. Begin at the authored entry point.";
        }
        Plan plan = new Plan(start, reason);
        plan.phases.addAll(phases);
        return plan;
    }

    private static boolean needsThinking(String answer, JSONObject situation, String principle) {
        String[] cues = principle.isEmpty() ? new String[0] : new String[]{principle};
        String cap = situation == null ? "" : situation.optString("cap", "");
        return "needs-thinking".equals(CoachingDecisionFeedback.build(answer, cap, cues).state);
    }

    private static boolean planHas(List<Phase> phases, String name) {
        return indexOf(phases, name) >= 0;
    }

    private static int indexOf(List<Phase> phases, String name) {
        for (int i = 0; i < phases.size(); i++) if (name.equals(phases.get(i).name)) return i;
        return -1;
    }

    private static JSONObject quizItem(JSONArray quiz, int index) {
        return quiz == null || index < 0 || index >= quiz.length() ? null : quiz.optJSONObject(index);
    }

    private static String explanation(JSONObject item) {
        return item == null ? "" : item.optString("why", "").trim();
    }

    /** Index of a question the coach actually missed in a stored recall check; never guessed. */
    private static int missedQuizIndex(KeyValueStore store, String lessonId, JSONArray quiz) {
        if (quiz == null) return -1;
        try {
            JSONArray log = new JSONArray(store.get(LearnRetrieval.LOG_KEY, "[]"));
            for (int i = log.length() - 1; i >= 0; i--) {
                JSONObject row = log.optJSONObject(i);
                if (row == null || !lessonId.equals(row.optString("lessonId"))) continue;
                if (row.optBoolean("correct", true)) continue;
                int q = row.optInt("q", -1);
                if (q >= 0 && q < quiz.length()) return q;
            }
        } catch (Exception ignored) {
            // an unreadable log is treated as no evidence
        }
        return -1;
    }

    /**
     * One authored situation from a different lesson with a saved weak result, with the real result as its reason.
     * Returns empty when no such lesson exists; never substitutes an invented scenario.
     */
    static String relatedChallenge(CurriculumRepository curriculum, KeyValueStore store, String lessonId) {
        if (curriculum == null) return "";
        JSONArray tracks = curriculum.tracks();
        String bestTitle = "", bestCap = "", bestPrompt = "", bestReason = "";
        double worst = WEAK_RESULT;
        for (int t = 0; t < tracks.length(); t++) {
            JSONObject track = tracks.optJSONObject(t);
            JSONArray items = track == null ? null : track.optJSONArray("lessons");
            for (int i = 0; items != null && i < items.length(); i++) {
                JSONObject ref = items.optJSONObject(i);
                if (ref == null) continue;
                String id = ref.optString("id");
                if (id.equals(lessonId)) continue;
                JSONObject other = curriculum.lesson(id);
                JSONObject situation = other == null ? null : other.optJSONObject("situationScene");
                if (situation == null) continue;
                int[] score = LearnRetrieval.parseScore(store.get("quiz." + id, ""));
                if (score == null) continue;
                double ratio = (double) score[0] / score[1];
                if (ratio >= worst) continue;
                JSONArray critique = other.optJSONArray("critique");
                String prompt = critique == null || critique.length() == 0
                        ? "" : critique.optJSONArray(0).optString(0, "").trim();
                if (prompt.isEmpty()) continue;
                worst = ratio;
                bestTitle = other.optString("title", "");
                bestCap = situation.optString("cap", "").trim();
                bestPrompt = prompt;
                bestReason = "Saved quiz result on " + bestTitle + ": " + score[0] + " of " + score[1] + " correct.";
                bestTitle = other.optString("title", "");
            }
        }
        if (bestCap.isEmpty()) return "";
        String head = String.format(Locale.ROOT, "RELATED SCENARIO · %s", bestTitle);
        return head + "\n" + bestReason + "\n" + bestCap + "\n" + bestPrompt;
    }
}
