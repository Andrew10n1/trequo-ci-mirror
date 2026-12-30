package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;

/**
 * Lane 6 (2026-12-22): concept mastery map fusing the three evidence kinds
 * the app actually collects — lesson-quiz retrieval ({@link ConceptMastery}),
 * predict-commit-reveal self-assessment ({@link QuizPredictStore}, self-report
 * only), and the graded artefact rubric ({@link GradedAssignment}, self-graded).
 *
 * <p>Honesty rules, enforced by construction:
 * <ul>
 *   <li>Every source keeps its own line with its own n. There is no blended
 *       percentage that hides which evidence it came from.</li>
 *   <li>A source below its minimum n shows "not enough evidence", never a
 *       score extrapolated from one answer.</li>
 *   <li>Self-reported sources are labelled self-reported wherever shown;
 *       predict "matched/partly/missed" is never auto-graded recall.</li>
 *   <li>The overall reading is a confidence tier (none / thin / solid) plus
 *       the weakest evidenced source as the next step — not fitted mastery,
 *       not coaching competence, no credential.</li>
 * </ul>
 * Pure logic, no Android classes.
 */
final class MasteryMap {
    private MasteryMap() {}

    static final String LABEL_EN =
            "Evidence map, not fitted mastery: quiz recall is scored, predict and "
            + "artefact grades are self-reported. No credential follows from this.";
    static final String LABEL_DE =
            "Belegkarte, keine gemessene Meisterschaft: Quiz-Abruf ist bewertet, "
            + "Vorhersage- und Artefaktbewertung sind Selbstauskunft. Kein Zertifikat folgt daraus.";

    enum Source { QUIZ, PREDICT, ARTEFACT }
    enum Confidence { NONE, THIN, SOLID }

    static final class Evidence {
        final Source source;
        /** Outcomes behind the score (answers, self-assessments, rubric criteria). */
        final int n;
        /** 0..1, or -1 when below the source minimum. */
        final double score;
        final boolean selfReported;

        Evidence(Source source, int n, double score, boolean selfReported) {
            this.source = source;
            this.n = Math.max(0, n);
            this.score = score;
            this.selfReported = selfReported;
        }

        boolean scored() {
            return score >= 0;
        }
    }

    /** Quiz evidence from retrieval outcomes ({conceptId, lessonId, "1"/"0"}). */
    static Evidence quiz(List<String[]> outcomes) {
        java.util.Map<String, ConceptMastery.Concept> concepts =
                ConceptMastery.aggregate(outcomes);
        int n = 0;
        double sum = 0;
        int scoredConcepts = 0;
        for (ConceptMastery.Concept c : concepts.values()) {
            n += c.outcomes;
            if (c.score() >= 0) {
                sum += c.score();
                scoredConcepts++;
            }
        }
        double score = scoredConcepts == 0 ? -1 : sum / scoredConcepts;
        return new Evidence(Source.QUIZ, n, score, false);
    }

    /**
     * Predict evidence from self-assessments ("matched"/"partly"/"missed").
     * Matched=1, partly=0.5, missed=0; unknown values are ignored, not guessed.
     * Minimum 3 self-assessments before any score is shown.
     */
    static Evidence predict(List<String> selfAssessments) {
        int n = 0;
        double sum = 0;
        if (selfAssessments != null) {
            for (String s : selfAssessments) {
                if (QuizPredictStore.SELF_MATCHED.equals(s)) { sum += 1.0; n++; }
                else if (QuizPredictStore.SELF_PARTLY.equals(s)) { sum += 0.5; n++; }
                else if (QuizPredictStore.SELF_MISSED.equals(s)) { n++; }
            }
        }
        return new Evidence(Source.PREDICT, n, n >= 3 ? sum / n : -1, true);
    }

    /** Artefact evidence from a graded submission; ungraded = no evidence. */
    static Evidence artefact(GradedAssignment.Submission sub) {
        if (sub == null || sub.percent() < 0) {
            return new Evidence(Source.ARTEFACT, 0, -1, true);
        }
        return new Evidence(Source.ARTEFACT, GradedAssignment.CRITERIA,
                sub.percent() / 100.0, true);
    }

    static final class Map {
        final List<Evidence> evidence;

        Map(List<Evidence> evidence) {
            this.evidence = evidence;
        }

        int scoredSources() {
            int n = 0;
            for (Evidence e : evidence) if (e.scored()) n++;
            return n;
        }

        int totalOutcomes() {
            int n = 0;
            for (Evidence e : evidence) n += e.n;
            return n;
        }

        /**
         * NONE: nothing scored. THIN: one scored source or fewer than 10
         * outcomes behind the scored sources. SOLID: at least two scored
         * sources and at least 10 outcomes. Starting thresholds, labelled
         * as such — not fitted constants.
         */
        Confidence confidence() {
            if (scoredSources() == 0) return Confidence.NONE;
            int scoredOutcomes = 0;
            for (Evidence e : evidence) if (e.scored()) scoredOutcomes += e.n;
            return scoredSources() >= 2 && scoredOutcomes >= 10
                    ? Confidence.SOLID : Confidence.THIN;
        }

        /** Weakest scored source, or null when nothing is scored. */
        Evidence weakest() {
            Evidence worst = null;
            for (Evidence e : evidence) {
                if (e.scored() && (worst == null || e.score < worst.score)) worst = e;
            }
            return worst;
        }

        /** First source with no score yet — the cheapest next evidence. */
        Evidence firstGap() {
            for (Evidence e : evidence) if (!e.scored()) return e;
            return null;
        }

        List<String> lines(boolean german) {
            List<String> out = new ArrayList<>();
            for (Evidence e : evidence) out.add(line(e, german));
            out.add(confidenceLine(german));
            out.add(german ? LABEL_DE : LABEL_EN);
            return out;
        }

        String confidenceLine(boolean german) {
            switch (confidence()) {
                case SOLID:
                    return german
                            ? "Beleglage: solide (" + scoredSources() + " Quellen, "
                                    + totalOutcomes() + " Belege). Nächster Schritt: schwächste Quelle stärken."
                            : "Evidence: solid (" + scoredSources() + " sources, "
                                    + totalOutcomes() + " outcomes). Next step: strengthen the weakest source.";
                case THIN:
                    return german
                            ? "Beleglage: dünn (" + scoredSources() + " von " + evidence.size()
                                    + " Quellen bewertet). Mehr Belege sammeln, bevor du dich darauf verlässt."
                            : "Evidence: thin (" + scoredSources() + " of " + evidence.size()
                                    + " sources scored). Gather more evidence before relying on it.";
                default:
                    return german
                            ? "Noch keine Belege: Quiz spielen, Vorhersage committen oder das Artefakt bewerten."
                            : "No evidence yet: take a quiz, commit a prediction, or grade the artefact.";
            }
        }
    }

    static Map of(Evidence quiz, Evidence predict, Evidence artefact) {
        List<Evidence> list = new ArrayList<>();
        if (quiz != null) list.add(quiz);
        if (predict != null) list.add(predict);
        if (artefact != null) list.add(artefact);
        return new Map(list);
    }

    static String sourceName(Source source, boolean german) {
        switch (source) {
            case QUIZ: return german ? "Quiz-Abruf" : "Quiz recall";
            case PREDICT: return german ? "Vorhersage (Selbstauskunft)" : "Predict (self-reported)";
            default: return german ? "Artefakt-Rubrik (Selbstbewertung)" : "Artefact rubric (self-graded)";
        }
    }

    static String line(Evidence e, boolean german) {
        String name = sourceName(e.source, german);
        if (!e.scored()) {
            return name + ": " + (german
                    ? "nicht genug Belege (n=" + e.n + ")"
                    : "not enough evidence (n=" + e.n + ")");
        }
        return name + ": " + Math.round(e.score * 100) + "% (n=" + e.n + ")"
                + (e.selfReported
                        ? (german ? " — Selbstauskunft" : " — self-reported") : "");
    }
}
