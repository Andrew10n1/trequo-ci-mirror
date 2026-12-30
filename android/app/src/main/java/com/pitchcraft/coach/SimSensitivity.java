package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Difficulty- and calibration-sensitivity grading for the match simulator
 * (calibration/sensitivity lane, 27 Dec 2026): does a counterfactual verdict
 * survive the uncertainty in its own inputs?
 *
 * <p>{@link SimCounterfactual} already refuses to separate options inside the
 * replication noise band. But that band only covers dice. Two larger honesty
 * gaps remained: the grade was computed at exactly one difficulty (the audit's
 * "difficulty-sensitivity grading (±1) not built"), and at exactly the point
 * estimates of the calibration sample in {@link SimCalibration}
 * ({@code SAMPLE_MATCHES} matches / {@code SAMPLE_SHOTS} shots), whose own
 * sampling error is not zero. A verdict that flips when difficulty moves one
 * step, or when the calibrated chance rate moves inside its sampling error,
 * is not a verdict the model can honestly hand the learner.
 *
 * <p>Method, stated so it can be argued with:
 * <ul>
 *   <li><b>Perturbations.</b> The same pre-decision state is re-graded under:
 *       difficulty −1 and +1 (clamped to 1..5; a clamped duplicate is skipped,
 *       never faked), calibrated chance volume ×0.85 / ×1.15, and sampled shot
 *       quality ×0.85 / ×1.15. Only calibrated quantities move — model-answer
 *       counts are training modifiers and are not perturbed (see the engine
 *       seam). Common random numbers are kept: every perturbation reuses the
 *       counterfactual replication seeds.</li>
 *   <li><b>Why ±15%.</b> The sample's approximate 95% sampling band on a shot
 *       rate is ±1.96/√SAMPLE_SHOTS ({@link #samplingBand95()}), computed from
 *       the live calibration constants, never hard-coded: it was ±17% on the
 *       original 134-shot sample and narrows as the sample grows. The ±15%
 *       perturbation is kept fixed as a stress test, so once the band narrows
 *       below 15% the feedback must say the stress goes BEYOND sampling
 *       uncertainty, not inside it — {@link #perturbationRelation(boolean)}
 *       states whichever is true for the shipped sample, with both numbers.
 *       The band is an approximate Poisson sampling band, not an exact
 *       confidence interval, and the feedback says so.</li>
 *   <li><b>Downgrade-only.</b> If the best option or the verdict flips under
 *       any perturbation, the effective verdict is
 *       {@link SimCounterfactual.Verdict#WITHIN_NOISE}: the model cannot
 *       honestly separate the calls once its own uncertainty is admitted.
 *       Sensitivity can never upgrade a grade, and the unperturbed grade stays
 *       visible beside the downgrade.</li>
 *   <li><b>Training model.</b> Illustrative xG throughout, goals never scored,
 *       no win probability, not a prediction.</li>
 * </ul>
 *
 * <p>Pure Java, no Android imports. Feedback lines in English and German from
 * this class, matching the {@code german}-boolean convention of
 * {@link SimCounterfactual}.
 */
public final class SimSensitivity {

    /** Replications per perturbation: 7 grades × ≤4 options stays debrief-fast. */
    public static final int DEFAULT_REPLICATIONS = 80;
    public static final int MIN_REPLICATIONS = 20;
    public static final int MAX_REPLICATIONS = 200;
    /**
     * Perturbation size: a fixed ±15% stress test. It sat inside the original
     * 134-shot sample's approx. 95% band (±17%); on any larger calibration
     * sample it exceeds the sampling band, and the copy says so (see
     * {@link #perturbationRelation(boolean)}).
     */
    public static final double PERTURBATION = 0.15;

    /**
     * Approx. 95% sampling band (relative) on a shot rate from the shipped
     * calibration sample: 1.96/√SAMPLE_SHOTS. Derived from
     * {@link SimCalibration} so it can never go stale when the sample grows.
     */
    public static double samplingBand95() {
        return 1.96 / Math.sqrt(SimCalibration.SAMPLE_SHOTS);
    }

    /**
     * Honest relation of the fixed ±15% stress to the sample's own sampling
     * uncertainty, EN or DE, with the live denominator and band. Example on a
     * 689-shot sample: "a ±15% stress beyond the calibration sample's approx.
     * ±7.5% sampling band (30 matches, 689 shots)".
     */
    public static String perturbationRelation(boolean german) {
        double bandPct = samplingBand95() * 100.0;
        boolean beyond = PERTURBATION > samplingBand95();
        if (german) {
            return String.format(Locale.GERMAN,
                    "±15 %%-Stresstest %s des ungefähren ±%.1f %%-"
                            + "Stichprobenbands der Kalibrierung (%d Spiele, "
                            + "%d Schüsse)",
                    beyond ? "jenseits" : "innerhalb", bandPct,
                    SimCalibration.SAMPLE_MATCHES, SimCalibration.SAMPLE_SHOTS);
        }
        return String.format(Locale.ROOT,
                "a ±15%% stress %s the calibration sample's approx. ±%.1f%% "
                        + "sampling band (%d matches, %d shots)",
                beyond ? "beyond" : "inside", bandPct,
                SimCalibration.SAMPLE_MATCHES, SimCalibration.SAMPLE_SHOTS);
    }

    /** One perturbed re-grade of the same decision. */
    public enum Perturbation {
        BASELINE, DIFFICULTY_DOWN, DIFFICULTY_UP,
        VOLUME_DOWN, VOLUME_UP, QUALITY_DOWN, QUALITY_UP;

        /** Short label for the debrief, EN or DE. */
        public String displayName(boolean german) {
            switch (this) {
                case DIFFICULTY_DOWN:
                    return german ? "Schwierigkeit −1" : "difficulty −1";
                case DIFFICULTY_UP:
                    return german ? "Schwierigkeit +1" : "difficulty +1";
                case VOLUME_DOWN:
                    return german ? "Chancenvolumen −15 %" : "chance volume −15%";
                case VOLUME_UP:
                    return german ? "Chancenvolumen +15 %" : "chance volume +15%";
                case QUALITY_DOWN:
                    return german ? "Chancenqualität −15 %" : "chance quality −15%";
                case QUALITY_UP:
                    return german ? "Chancenqualität +15 %" : "chance quality +15%";
                default:
                    return german ? "Ausgangslage" : "baseline";
            }
        }
    }

    /** How much of the baseline grade survives perturbation. */
    public enum Stability {
        /** Same best option and same verdict under every perturbation. */
        ROBUST,
        /** Best option holds, but the verdict class moves. */
        FRAGILE_VERDICT,
        /** A different option wins under at least one perturbation. */
        FRAGILE_BEST,
        /** Baseline itself was not graded; nothing to test. */
        NOT_GRADED
    }

    /** One perturbation's grade, beside the baseline it was compared with. */
    public static final class Outcome {
        public final Perturbation perturbation;
        public final SimCounterfactual.Grade grade;

        Outcome(Perturbation perturbation, SimCounterfactual.Grade grade) {
            this.perturbation = perturbation;
            this.grade = grade;
        }
    }

    /** The sensitivity artefact for one decision. */
    public static final class Result {
        /** Unperturbed grade at {@link #replications} replications. */
        public final SimCounterfactual.Grade baseline;
        /** Perturbed grades actually run (clamped difficulty duplicates skipped). */
        public final List<Outcome> outcomes;
        public final Stability stability;
        /** Perturbations whose best option differs from the baseline best. */
        public final int bestFlips;
        /** Perturbations whose verdict differs from the baseline verdict. */
        public final int verdictFlips;
        /** Largest regret seen across baseline + perturbations. */
        public final double worstRegret;
        /** Smallest regret seen across baseline + perturbations. */
        public final double bestRegret;
        public final int replications;

        Result(SimCounterfactual.Grade baseline, List<Outcome> outcomes,
               Stability stability, int bestFlips, int verdictFlips,
               double worstRegret, double bestRegret, int replications) {
            this.baseline = baseline;
            this.outcomes = outcomes == null
                    ? Collections.<Outcome>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(outcomes));
            this.stability = stability == null ? Stability.NOT_GRADED : stability;
            this.bestFlips = bestFlips;
            this.verdictFlips = verdictFlips;
            this.worstRegret = worstRegret;
            this.bestRegret = bestRegret;
            this.replications = replications;
        }

        /**
         * The verdict the learner should be handed: the baseline verdict when
         * robust, WITHIN_NOISE when any perturbation flips best or verdict.
         * Never an upgrade.
         */
        public SimCounterfactual.Verdict effectiveVerdict() {
            if (stability == Stability.NOT_GRADED) {
                return SimCounterfactual.Verdict.NOT_GRADED;
            }
            if (stability == Stability.ROBUST) return baseline.verdict;
            return SimCounterfactual.Verdict.WITHIN_NOISE;
        }

        /** Perturbation labels that flipped the grade, EN or DE; "" when robust. */
        public String flippingLabels(boolean german) {
            StringBuilder sb = new StringBuilder();
            for (Outcome o : outcomes) {
                boolean flips = !o.grade.bestOptionId.equals(baseline.bestOptionId)
                        || o.grade.verdict != baseline.verdict;
                if (!flips) continue;
                if (sb.length() > 0) sb.append(", ");
                sb.append(o.perturbation.displayName(german));
            }
            return sb.toString();
        }

        /** One feedback line: stability, flips, regret range. EN or DE. */
        public String line(boolean german) {
            if (stability == Stability.NOT_GRADED) {
                return german
                        ? "Empfindlichkeit: nicht geprüft — die Entscheidung selbst "
                                + "wurde nicht bewertet."
                        : "Sensitivity: not tested — the decision itself was not graded.";
            }
            int tested = outcomes.size();
            if (stability == Stability.ROBUST) {
                return german
                        ? String.format(Locale.GERMAN,
                                "%d': Empfindlichkeit robust — „%s“ bleibt unter %d "
                                        + "Störungen (Schwierigkeit ±1, kalibriertes "
                                        + "Chancenvolumen und -qualität, %s) "
                                        + "die stärkste Option, Urteil unverändert. "
                                        + "Reue %.2f–%.2f Prozesspunkte.",
                                baseline.minute,
                                SimCounterfactual.optionLabel(baseline.bestOptionId, true),
                                tested, perturbationRelation(true),
                                bestRegret, worstRegret)
                        : String.format(Locale.ROOT,
                                "%d': Sensitivity robust — \"%s\" stays the strongest "
                                        + "option and the verdict holds under %d "
                                        + "perturbations (difficulty ±1, calibrated "
                                        + "chance volume and quality, %s). Regret "
                                        + "%.2f–%.2f process points.",
                                baseline.minute,
                                SimCounterfactual.optionLabel(baseline.bestOptionId, false),
                                tested, perturbationRelation(false),
                                bestRegret, worstRegret);
            }
            return german
                    ? String.format(Locale.GERMAN,
                            "%d': Empfindlichkeit fragil — unter %s kippt %s. "
                                    + "Effektives Urteil: im Rauschband (WITHIN_NOISE); "
                                    + "das Modell kann die Optionen nicht ehrlich "
                                    + "trennen, sobald seine eigene Unsicherheit "
                                    + "(%s, Schwierigkeit ±1) zählt. "
                                    + "Reue %.2f–%.2f Prozesspunkte über alle Störungen.",
                            baseline.minute, flippingLabels(true),
                            stability == Stability.FRAGILE_BEST
                                    ? "die stärkste Option" : "die Urteilsklasse",
                            perturbationRelation(true), bestRegret, worstRegret)
                    : String.format(Locale.ROOT,
                            "%d': Sensitivity fragile — under %s, %s flips. "
                                    + "Effective verdict: WITHIN_NOISE; the model "
                                    + "cannot honestly separate the options once its "
                                    + "own uncertainty (%s, difficulty ±1) "
                                    + "counts. Regret %.2f–%.2f process points "
                                    + "across perturbations.",
                            baseline.minute, flippingLabels(false),
                            stability == Stability.FRAGILE_BEST
                                    ? "the strongest option" : "the verdict class",
                            perturbationRelation(false), bestRegret, worstRegret);
        }

        /** Concrete next step from the stability result. EN or DE. */
        public String nextStep(boolean german) {
            switch (stability) {
                case ROBUST:
                    return german
                            ? "Nächster Schritt: diese Entscheidung ist belastbar — "
                                    + "übertrage das Prinzip auf einen anderen Gegner "
                                    + "und prüfe, ob es dort ebenfalls hält."
                            : "Next step: this call is load-bearing — carry the "
                                    + "principle to a different opponent and check it "
                                    + "holds there too.";
                case FRAGILE_BEST:
                case FRAGILE_VERDICT:
                    return german
                            ? "Nächster Schritt: nicht auf das knappe Urteil bauen. "
                                    + "Wähle die Option, die dein Modell ausdrücklich "
                                    + "nennt, und verteidige sie — bei fragiler "
                                    + "Empfindlichkeit ist die Begründung die Fähigkeit."
                            : "Next step: do not build on the narrow verdict. Pick "
                                    + "the option your model actually names and defend "
                                    + "it — when sensitivity is fragile, the reasoning "
                                    + "is the skill.";
                default:
                    return german
                            ? "Nächster Schritt: eine vollständige Simulation mit "
                                    + "mindestens zwei Optionen pro Moment spielen."
                            : "Next step: play a full simulation with at least two "
                                    + "options per moment.";
            }
        }
    }

    private SimSensitivity() {
    }

    /**
     * Re-grades one decision under every perturbation and reports stability.
     * The pre-decision state is never mutated (difficulty copies are made).
     */
    public static Result analyse(MatchSimulatorEngine engine, MatchState preState,
                                 SimDecision chosen, List<String> offeredOptionIds,
                                 int replications) {
        int reps = Math.max(MIN_REPLICATIONS, Math.min(MAX_REPLICATIONS, replications));
        SimCounterfactual.Grade baseline = SimCounterfactual.grade(
                engine, preState, chosen, offeredOptionIds, reps);
        if (baseline.verdict == SimCounterfactual.Verdict.NOT_GRADED) {
            return new Result(baseline, null, Stability.NOT_GRADED, 0, 0, 0, 0, reps);
        }
        List<Outcome> outcomes = new ArrayList<>();
        double down = 1.0 - PERTURBATION;
        double up = 1.0 + PERTURBATION;
        int difficulty = preState.difficulty;
        if (difficulty > 1) {
            outcomes.add(new Outcome(Perturbation.DIFFICULTY_DOWN,
                    SimCounterfactual.grade(engine, atDifficulty(preState, difficulty - 1),
                            chosen, offeredOptionIds, reps)));
        }
        if (difficulty < 5) {
            outcomes.add(new Outcome(Perturbation.DIFFICULTY_UP,
                    SimCounterfactual.grade(engine, atDifficulty(preState, difficulty + 1),
                            chosen, offeredOptionIds, reps)));
        }
        outcomes.add(new Outcome(Perturbation.VOLUME_DOWN, SimCounterfactual.grade(
                engine, preState, chosen, offeredOptionIds, reps, down, 1.0)));
        outcomes.add(new Outcome(Perturbation.VOLUME_UP, SimCounterfactual.grade(
                engine, preState, chosen, offeredOptionIds, reps, up, 1.0)));
        outcomes.add(new Outcome(Perturbation.QUALITY_DOWN, SimCounterfactual.grade(
                engine, preState, chosen, offeredOptionIds, reps, 1.0, down)));
        outcomes.add(new Outcome(Perturbation.QUALITY_UP, SimCounterfactual.grade(
                engine, preState, chosen, offeredOptionIds, reps, 1.0, up)));

        int bestFlips = 0;
        int verdictFlips = 0;
        double worst = baseline.regretProcess;
        double best = baseline.regretProcess;
        for (Outcome o : outcomes) {
            if (!o.grade.bestOptionId.equals(baseline.bestOptionId)) bestFlips++;
            if (o.grade.verdict != baseline.verdict) verdictFlips++;
            worst = Math.max(worst, o.grade.regretProcess);
            best = Math.min(best, o.grade.regretProcess);
        }
        Stability stability = bestFlips > 0 ? Stability.FRAGILE_BEST
                : verdictFlips > 0 ? Stability.FRAGILE_VERDICT
                : Stability.ROBUST;
        return new Result(baseline, outcomes, stability, bestFlips, verdictFlips,
                worst, best, reps);
    }

    /**
     * Sensitivity for every decision of a finished match, chaining pre-states
     * exactly as {@link SimCounterfactual#gradeMatch} does. Decisions without a
     * matching moment or stretch are skipped, never invented.
     */
    public static List<Result> analyseMatch(MatchSimulatorEngine engine,
                                            MatchState initialState,
                                            List<SimMoment> moments,
                                            List<SimStretch> log,
                                            List<SimDecision> decisions,
                                            int replications) {
        List<Result> out = new ArrayList<>();
        if (engine == null || initialState == null || log == null || decisions == null) {
            return out;
        }
        Map<String, List<String>> offered = new LinkedHashMap<>();
        if (moments != null) {
            for (SimMoment m : moments) {
                if (m == null) continue;
                List<String> ids = new ArrayList<>();
                for (SimOption o : m.options) ids.add(o.id);
                offered.put(m.id, ids);
            }
        }
        MatchState pre = initialState;
        int n = Math.min(log.size(), decisions.size());
        for (int i = 0; i < n; i++) {
            SimDecision decision = decisions.get(i);
            SimStretch stretch = log.get(i);
            if (decision != null && stretch != null && offered.containsKey(decision.momentId)) {
                out.add(analyse(engine, pre, decision, offered.get(decision.momentId),
                        replications));
            }
            if (stretch != null && stretch.nextState != null) pre = stretch.nextState;
        }
        return out;
    }

    /** Match-level summary: robust count, fragile count, the fragilest moment. EN or DE. */
    public static String summaryLine(List<Result> results, boolean german) {
        List<Result> graded = new ArrayList<>();
        if (results != null) {
            for (Result r : results) {
                if (r != null && r.stability != Stability.NOT_GRADED) graded.add(r);
            }
        }
        if (graded.isEmpty()) {
            return german
                    ? "Empfindlichkeit: nicht geprüft — keine bewerteten Entscheidungen."
                    : "Sensitivity: not tested — no graded decisions.";
        }
        int robust = 0;
        Result fragilest = null;
        for (Result r : graded) {
            if (r.stability == Stability.ROBUST) robust++;
            else if (fragilest == null
                    || r.bestFlips + r.verdictFlips
                            > fragilest.bestFlips + fragilest.verdictFlips) {
                fragilest = r;
            }
        }
        int fragile = graded.size() - robust;
        if (german) {
            return String.format(Locale.GERMAN,
                    "Empfindlichkeit: %d von %d Entscheidungen robust unter "
                            + "Schwierigkeit ±1 und %s, "
                            + "%d fragil (effektiv im Rauschband).%s "
                            + "Trainingsmodell — illustratives xG, keine Vorhersage.",
                    robust, graded.size(), perturbationRelation(true), fragile,
                    fragilest == null ? ""
                            : String.format(Locale.GERMAN,
                                    " Fragilster Moment: %d' (%s).",
                                    fragilest.baseline.minute,
                                    fragilest.flippingLabels(true)));
        }
        return String.format(Locale.ROOT,
                "Sensitivity: %d of %d decisions robust under difficulty ±1 and "
                        + "%s, %d fragile (effective "
                        + "WITHIN_NOISE).%s Training model — illustrative xG, "
                        + "not a prediction.",
                robust, graded.size(), perturbationRelation(false), fragile,
                fragilest == null ? ""
                        : String.format(Locale.ROOT, " Fragilest moment: %d' (%s).",
                                fragilest.baseline.minute,
                                fragilest.flippingLabels(false)));
    }

    private static MatchState atDifficulty(MatchState state, int difficulty) {
        MatchState copy = state.copy();
        copy.difficulty = Math.max(1, Math.min(5, difficulty));
        return copy;
    }
}
