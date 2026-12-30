package com.pitchcraft.coach;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Concept-level mastery model (audit C-09, 2026-12-22). A concept is one quiz
 * question ({@code lessonId#index}, the LearnRetrieval concept id). Mastery is
 * reported per concept from retrieval outcomes, and a lesson rollup is the
 * mean of its concept scores — labelled lesson-quiz based, never a fitted
 * BKT/IRT estimate and never "mastery" of the coaching skill itself.
 * Pure logic, no Android classes.
 */
final class ConceptMastery {

    /** Honest label for every surface that shows these numbers. */
    static final String LABEL =
            "Lesson-quiz based concept recall — not fitted mastery, not coaching competence.";

    /** Minimum outcomes before a concept score is shown at all. */
    static final int MIN_OUTCOMES = 2;

    static final class Concept {
        final String conceptId;
        final String lessonId;
        int outcomes;
        int correct;

        Concept(String conceptId, String lessonId) {
            this.conceptId = conceptId;
            this.lessonId = lessonId;
        }

        /** Correct ratio, or -1 below MIN_OUTCOMES (no claim from one answer). */
        double score() {
            return outcomes >= MIN_OUTCOMES ? (double) correct / outcomes : -1.0;
        }
    }

    private ConceptMastery() {}

    /** Concept id for one quiz question of a lesson. */
    static String conceptId(String lessonId, int questionIndex) {
        return lessonId + "#" + questionIndex;
    }

    /**
     * Aggregate retrieval outcomes. Each entry is {conceptId, lessonId, correct}
     * as strings ("1"/"0" for correct); malformed entries are skipped, never guessed.
     */
    static Map<String, Concept> aggregate(List<String[]> outcomes) {
        Map<String, Concept> byConcept = new LinkedHashMap<>();
        if (outcomes == null) return byConcept;
        for (String[] e : outcomes) {
            if (e == null || e.length < 3 || e[0] == null || e[0].isEmpty()) continue;
            // A malformed correctness flag is skipped, never read as "wrong".
            if (!"1".equals(e[2]) && !"0".equals(e[2])
                    && !"true".equalsIgnoreCase(e[2])
                    && !"false".equalsIgnoreCase(e[2])) continue;
            Concept c = byConcept.get(e[0]);
            if (c == null) {
                c = new Concept(e[0], e[1] == null ? "" : e[1]);
                byConcept.put(e[0], c);
            }
            c.outcomes++;
            if ("1".equals(e[2]) || "true".equalsIgnoreCase(e[2])) c.correct++;
        }
        return byConcept;
    }

    /** Mean concept score for a lesson, or -1 when no concept has enough outcomes. */
    static double lessonScore(Map<String, Concept> concepts, String lessonId) {
        if (concepts == null || lessonId == null) return -1.0;
        double sum = 0;
        int n = 0;
        for (Concept c : concepts.values()) {
            if (lessonId.equals(c.lessonId) && c.score() >= 0) {
                sum += c.score();
                n++;
            }
        }
        return n == 0 ? -1.0 : sum / n;
    }

    /** Weakest scored concept id for a lesson, or "" when none is scored. */
    static String weakestConcept(Map<String, Concept> concepts, String lessonId) {
        String weakest = "";
        double worst = Double.MAX_VALUE;
        if (concepts == null) return weakest;
        for (Concept c : concepts.values()) {
            if (lessonId != null && lessonId.equals(c.lessonId)
                    && c.score() >= 0 && c.score() < worst) {
                worst = c.score();
                weakest = c.conceptId;
            }
        }
        return weakest;
    }
}
