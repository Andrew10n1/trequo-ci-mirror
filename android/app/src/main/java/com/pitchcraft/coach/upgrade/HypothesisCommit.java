package com.pitchcraft.coach.upgrade;

import java.util.Objects;

/**
 * Guided hypothesis commit-before-reveal for Analyse match.
 * The learner commits a hypothesis (choice + confidence) BEFORE the numbers
 * are shown; the commit is immutable, the reveal is gated on it, and scoring
 * rewards calibrated confidence (Brier), not just being right.
 * Plain home: Analyse match, Numbers inside. No licence labels on surface.
 */
public final class HypothesisCommit {
    private HypothesisCommit() {}

    public enum Topic { POSSESSION_VALUE, PRESSING_TRAP, BUILD_UP_ROUTE,
                        KEEPER_POST_SHOT, CHANCE_VS_FINISHING }

    public record Question(Topic topic, String prompt, java.util.List<String> options,
                           int correctIndex, String revealLine) {
        public Question {
            Objects.requireNonNull(topic); Objects.requireNonNull(prompt);
            if (options.size() < 2) throw new IllegalArgumentException("need 2+ options");
            if (correctIndex < 0 || correctIndex >= options.size())
                throw new IllegalArgumentException("correctIndex out of range");
            options = java.util.List.copyOf(options);
        }
    }

    public static final class Session {
        private final Question q;
        private Integer chosen; private double confidence; private boolean revealed;

        public Session(Question q) { this.q = Objects.requireNonNull(q); }

        /** Commit once. Confidence = stated probability the choice is right, 0.5..0.99. */
        public void commit(int optionIndex, double confidence) {
            if (chosen != null) throw new IllegalStateException("already committed - commits are immutable");
            if (optionIndex < 0 || optionIndex >= q.options().size())
                throw new IllegalArgumentException("option out of range");
            if (confidence < 0.5 || confidence > 0.99)
                throw new IllegalArgumentException("confidence 0.5..0.99");
            this.chosen = optionIndex; this.confidence = confidence;
        }

        public boolean committed() { return chosen != null; }

        public record Feedback(boolean correct, double brier, double points,
                               String verdict, String revealLine) {}

        /** Reveal is impossible before commit - that ordering is the lesson. */
        public Feedback reveal() {
            if (chosen == null) throw new IllegalStateException("commit a hypothesis before the reveal");
            if (revealed) throw new IllegalStateException("already revealed");
            revealed = true;
            boolean correct = chosen == q.correctIndex();
            double outcome = correct ? 1.0 : 0.0;
            double brier = Math.pow(confidence - outcome, 2);       // lower is better
            double points = Math.max(0, 1 - brier);                  // 0..1, calibration-aware
            String verdict = correct && confidence >= 0.8 ? "Right, and you knew it."
                    : correct ? "Right - trust that read more next time."
                    : confidence >= 0.8 ? "Wrong and certain: that is the expensive kind. Study the reveal."
                    : "Wrong, but hedged: cheap lesson, keep the uncertainty honest.";
            return new Feedback(correct, brier, points, verdict, q.revealLine());
        }
    }

    /** Calibration across sessions: mean Brier + overconfidence gap. Refuses small n. */
    public record Calibration(int n, boolean refused, double meanBrier,
                              double meanConfidence, double accuracy, String plainLine) {}
    public static final int MIN_FOR_CALIBRATION = 10;

    public static Calibration calibration(java.util.List<Session.Feedback> history,
                                          java.util.List<Double> confidences) {
        int n = history.size();
        if (n != confidences.size()) throw new IllegalArgumentException("history/confidences mismatch");
        if (n < MIN_FOR_CALIBRATION)
            return new Calibration(n, true, Double.NaN, Double.NaN, Double.NaN,
                    "Calibration refused: n=" + n + " commits (need " + MIN_FOR_CALIBRATION + "+).");
        double brier = history.stream().mapToDouble(Session.Feedback::brier).average().orElse(Double.NaN);
        double conf = confidences.stream().mapToDouble(Double::doubleValue).average().orElse(Double.NaN);
        double acc = history.stream().filter(Session.Feedback::correct).count() / (double) n;
        String line = conf - acc > 0.15 ? "Overconfident: confidence runs ahead of accuracy."
                    : acc - conf > 0.15 ? "Underconfident: your reads are better than you claim."
                    : "Confidence roughly matches accuracy - well calibrated.";
        return new Calibration(n, false, brier, conf, acc, line + " [n=" + n + "]");
    }
}
