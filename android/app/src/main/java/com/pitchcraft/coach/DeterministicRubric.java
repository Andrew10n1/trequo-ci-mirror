package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Deterministic rubric for a written lesson response (scoring lane, 4 Dec 2026).
 *
 * <p>Machine-checkable rubric items, scored against the lesson's own material —
 * no endpoint, no LLM. Each item is a word-overlap check between the answer and
 * one part of the lesson: situation (does the answer refer to the situation it
 * was asked about?), principle (does it use the lesson's teaching points?),
 * protocol (does it follow a step of the lesson's decision protocol?), action
 * (does it name something from the practical task / application?). A missing
 * lesson part fails its check rather than passing vacuously. This is a floor
 * that catches empty, generic or off-topic answers; it is NOT a quality
 * judgement, and it is labelled as such wherever it is shown. It sits beside
 * SkillGate (which gates mastery) and beside the Coach K estimate (which
 * judges quality when an endpoint is set), so the three can be compared
 * instead of one silently standing in for the others.
 *
 * <p>Pure Java, no Android classes — LearnHub.finishQuiz stores the score and
 * LearnHub.renderQuizResult shows it.
 */
final class DeterministicRubric {

    static final String[] CHECKS = {"situation", "principle", "protocol", "action"};

    /** Coaching action verbs (German + English) used only when a lesson has no practical task / application text to check against. */
    static final String[] ACTION_WORDS = {"press", "pressen", "drop", "fallen", "switch", "wechseln", "overload",
            "überladen", "hold", "halten", "cover", "decken", "trigger", "auslösen", "win", "gewinnen", "keep",
            "behalten", "play", "spielen", "move", "bewegen", "defend", "verteidigen", "attack", "angreifen",
            "shift", "verschieben", "track", "verfolgen"};

    private static final java.util.Set<String> STOPWORDS = new java.util.HashSet<>(java.util.Arrays.asList(
            "der", "die", "das", "den", "dem", "ein", "eine", "einer", "einem", "einen", "und", "oder", "mit",
            "von", "vom", "zum", "zur", "für", "auf", "aus", "bei", "nach", "über", "unter", "durch", "sich",
            "ist", "sind", "war", "waren", "wird", "werden", "kann", "können", "soll", "sollte", "wenn", "dann",
            "auch", "noch", "aber", "nicht", "kein", "keine", "dies", "diese", "dieser", "jeder", "jede", "allen",
            "the", "and", "with", "from", "that", "this", "when", "then", "they", "them", "their", "your", "you",
            "have", "has", "will", "would", "should", "could", "there", "here", "what", "which", "about"));

    private DeterministicRubric() {
    }

    /** Content words of a text: lowercased, split on non-letters, stopwords and words under 4 letters dropped. */
    static java.util.Set<String> contentWords(String text) {
        java.util.Set<String> out = new java.util.HashSet<>();
        if (text == null) return out;
        for (String w : text.toLowerCase(java.util.Locale.ROOT).split("[^a-zäöüß]+")) {
            if (w.length() >= 4 && !STOPWORDS.contains(w)) out.add(w);
        }
        return out;
    }

    private static boolean sharesWord(String answer, String source) {
        java.util.Set<String> answerWords = contentWords(answer);
        if (answerWords.isEmpty()) return false;
        java.util.Set<String> sourceWords = contentWords(source);
        if (sourceWords.isEmpty()) return false;
        for (String w : answerWords) if (sourceWords.contains(w)) return true;
        return false;
    }

    private static String joinArray(JSONArray arr) {
        if (arr == null) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < arr.length(); i++) {
            Object v = arr.opt(i);
            if (v != null) sb.append(v.toString()).append(' ');
        }
        return sb.toString();
    }

    /** How many of the four deterministic rubric items the answer passes (0-4). A null lesson or empty answer scores 0. */
    static int score(JSONObject lesson, String answer) {
        if (lesson == null || answer == null || answer.trim().isEmpty()) return 0;
        int score = 0;
        JSONObject scene = lesson.optJSONObject("situationScene");
        if (sharesWord(answer, scene == null ? "" : scene.optString("read"))) score++;
        if (sharesWord(answer, joinArray(lesson.optJSONArray("teachingPoints")))) score++;
        JSONObject professional = lesson.optJSONObject("professional");
        if (sharesWord(answer, professional == null ? "" : joinArray(professional.optJSONArray("decisionProtocol")))) score++;
        String actionSource = lesson.optString("practicalTask") + " " + joinArray(lesson.optJSONArray("apply"));
        if (contentWords(actionSource).isEmpty()) {
            java.util.Set<String> answerWords = contentWords(answer);
            for (String verb : ACTION_WORDS) {
                if (answerWords.contains(verb)) { score++; break; }
            }
        } else if (sharesWord(answer, actionSource)) score++;
        return score;
    }
}
