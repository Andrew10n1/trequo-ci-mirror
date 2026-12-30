package com.pitchcraft.coach.upgrade;

import java.util.List;
import java.util.Objects;

/**
 * Commit -> feedback scoring for advanced techniques.
 * Learner picks the routine/shape/principle for a shown pitch scene BEFORE
 * the answer; scoring is a rubric (choice, timing, risk read), not just
 * right/wrong, and the feedback names the counter they missed.
 * Guided first (principle card shown), then commit, then feedback.
 */
public final class TechniqueCommitScoring {
    private TechniqueCommitScoring() {}

    public enum Domain { SET_PIECE, REST_DEFENCE, OVERLOAD }

    /** Rubric weights are ASSUMED teaching weights, labelled on feedback. */
    public record Rubric(double choiceWeight, double timingWeight, double riskWeight) {
        public Rubric {
            if (Math.abs(choiceWeight + timingWeight + riskWeight - 1.0) > 1e-9)
                throw new IllegalArgumentException("rubric weights must sum to 1");
        }
        public static Rubric standard() { return new Rubric(0.5, 0.25, 0.25); }
    }

    public record Challenge(Domain domain, String scenePrompt, List<String> options,
                            int bestIndex, int acceptableIndex,
                            String counterToName, String feedbackLine) {
        public Challenge {
            Objects.requireNonNull(domain); Objects.requireNonNull(scenePrompt);
            if (options.size() < 2) throw new IllegalArgumentException("need 2+ options");
            if (bestIndex < 0 || bestIndex >= options.size()) throw new IllegalArgumentException("bestIndex");
            if (acceptableIndex < -1 || acceptableIndex >= options.size())
                throw new IllegalArgumentException("acceptableIndex");
            options = List.copyOf(options);
        }
    }

    public static final class Attempt {
        private final Challenge c; private final Rubric rubric;
        private Integer chosen; private boolean namedCounter; private double decisionSeconds;
        private boolean scored;

        public Attempt(Challenge c) { this(c, Rubric.standard()); }
        public Attempt(Challenge c, Rubric rubric) {
            this.c = Objects.requireNonNull(c); this.rubric = Objects.requireNonNull(rubric);
        }

        /** Commit once: choice + whether they named the counter + decision time. */
        public void commit(int optionIndex, boolean namedTheCounter, double decisionSeconds) {
            if (chosen != null) throw new IllegalStateException("already committed - commits are immutable");
            if (optionIndex < 0 || optionIndex >= c.options().size())
                throw new IllegalArgumentException("option out of range");
            if (decisionSeconds < 0) throw new IllegalArgumentException("decisionSeconds >= 0");
            this.chosen = optionIndex; this.namedCounter = namedTheCounter;
            this.decisionSeconds = decisionSeconds;
        }

        public record Feedback(double score, double choicePart, double timingPart,
                               double riskPart, String verdict, String feedbackLine) {}

        /** ASSUMED timing curve: full marks <=6s, fading to 0 at 30s. */
        static double timingScore(double seconds) {
            if (seconds <= 6) return 1.0;
            if (seconds >= 30) return 0.0;
            return 1.0 - (seconds - 6) / 24.0;
        }

        public Feedback score() {
            if (chosen == null) throw new IllegalStateException("commit before feedback");
            if (scored) throw new IllegalStateException("already scored");
            scored = true;
            double choice = chosen == c.bestIndex() ? 1.0
                    : chosen == c.acceptableIndex() ? 0.6 : 0.0;
            double timing = timingScore(decisionSeconds);
            double risk = namedCounter ? 1.0 : 0.0;
            double total = rubric.choiceWeight() * choice
                    + rubric.timingWeight() * timing
                    + rubric.riskWeight() * risk;
            String verdict = total >= 0.85 ? "Coach's read: right call, fast, counter named."
                    : choice == 1.0 && !namedCounter ? "Right call, blind to the counter: " + c.counterToName()
                    : choice == 0.6 ? "Workable, not best - see why the best option wins."
                    : choice == 0.0 ? "Wrong call for this picture. Re-read the scene, then retry."
                    : "Close - tighten the decision time.";
            return new Feedback(total, choice, timing, risk, verdict,
                    c.feedbackLine() + " [assumed rubric weights]");
        }
    }

    /** Session summary across attempts. Refuses a verdict on small n. */
    public record Summary(int n, boolean refused, double meanScore, String plainLine) {}
    public static final int MIN_ATTEMPTS = 8;
    public static Summary summarise(List<Attempt.Feedback> history) {
        int n = history.size();
        if (n < MIN_ATTEMPTS)
            return new Summary(n, true, Double.NaN,
                    "Refused: n=" + n + " attempts (need " + MIN_ATTEMPTS + "+) before a technique verdict.");
        double mean = history.stream().mapToDouble(Attempt.Feedback::score).average().orElse(Double.NaN);
        String line = mean >= 0.8 ? "Technique reads are landing - raise scene difficulty."
                : mean >= 0.55 ? "Solid base: the gap is speed or counter-reading, not choice."
                : "Revisit the principle cards guided, then commit again.";
        return new Summary(n, false, mean, line + " [n=" + n + "]");
    }
}
