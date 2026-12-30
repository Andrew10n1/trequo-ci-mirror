package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Counterfactual decision grading for the match simulator (premium20 lane A,
 * 27 Dec 2026): the expensive-tool move the simulator was missing.
 *
 * <p>Before this, a decision was graded only on the one stretch that happened
 * ({@link SimLearningStages#rubricScore}) — one dice roll. A good call could
 * score badly and a poor call could be flattered, and the learner never saw
 * what the other options on the card would have done from the same state.
 * This class replays the exact pre-decision state under <b>every option that
 * was offered</b>, many times, and grades the chosen option against the best
 * alternative: regret, the mechanism that drives it, and an honest noise band.
 *
 * <p>Method, stated so it can be argued with:
 * <ul>
 *   <li><b>Common random numbers.</b> Replication k uses the same RNG seed for
 *       every option (via the engine's package-private seed seam), so options
 *       face the same shuffled minutes and the same baseline draws as far as
 *       their branches consume them alike. Differences are paired by
 *       replication; the reported standard error is the paired SE, not the
 *       much larger unpaired one.</li>
 *   <li><b>Process, not goals.</b> The headline score is the existing process
 *       rubric (triggers, exposure, illustrative xG balance, defended note)
 *       averaged over replications. Goals are reported as a rate and never
 *       scored — finishing is noise at this sample size.</li>
 *   <li><b>Noise honesty.</b> If the chosen option's regret is inside
 *       1.96 paired SE of the best alternative, the verdict is
 *       {@link Verdict#WITHIN_NOISE}: the model cannot separate the calls and
 *       the feedback says so instead of inventing a ranking. The same test
 *       guards a {@link Verdict#BEST} verdict against the runner-up: a nominal
 *       winner inside the noise band is labelled not honestly separable, never
 *       "strongest" unqualified. A split-half check (best option on even vs
 *       odd replications) is shown in the feedback line too. The regret range
 *       shown is the nominal paired 95% range; because the best branch is
 *       picked after seeing all branches (selection), that range is a floor
 *       on the uncertainty, not calibrated coverage.</li>
 *   <li><b>Fair note handling.</b> At half-time every branch carries the same
 *       defended note the coach actually wrote, so the note component cancels
 *       and only the option is graded. A missing note is never invented.</li>
 *   <li><b>Training model.</b> Every number is illustrative, from the same
 *       calibrated-but-labelled engine; nothing here predicts a real match
 *       and no win probability is produced.</li>
 * </ul>
 *
 * <p>Pure Java, no Android imports. Feedback lines are provided in English and
 * German from this class (no string resources), matching the
 * {@code german}-boolean convention of {@link GameLabCopy}.
 */
public final class SimCounterfactual {

    /** Default replications per option: paired SE small enough to separate real gaps. */
    public static final int DEFAULT_REPLICATIONS = 160;
    /** Below this the noise band swallows everything; above it the debrief stalls. */
    public static final int MIN_REPLICATIONS = 20;
    public static final int MAX_REPLICATIONS = 400;
    /** Regret (process points) at or above this, outside noise, is a costly call. */
    public static final double COSTLY_REGRET = 0.75;

    public enum Verdict {
        /** The chosen option is the best branch in the model. */
        BEST,
        /** A nominally better branch exists but the paired noise band covers the gap. */
        WITHIN_NOISE,
        /** A better branch exists, outside noise, by at least {@link #COSTLY_REGRET}. */
        COSTLY,
        /** Better outside noise but by less than {@link #COSTLY_REGRET}: a small leak. */
        SMALL_LEAK,
        /** Fewer than two options, or no state: nothing honest to grade. */
        NOT_GRADED
    }

    /** One option's branched distribution from the same pre-decision state. */
    public static final class Branch {
        public final String optionId;
        public final int replications;
        /** Mean process rubric (0..10) over replications. */
        public final double meanProcess;
        /** Mean illustrative xG difference (for − against) per stretch. */
        public final double meanXgDiff;
        public final double meanTriggersFor;
        public final double meanTriggersAgainst;
        /** Mean rest-defence exposures per stretch. */
        public final double meanExposure;
        /** Share of replications with at least one exposure, 0..1. */
        public final double exposureRate;
        /** Mean goal difference per stretch. Reported, never scored. */
        public final double meanGoalDiff;
        /** Mean fatigue (ours) at the end of the stretch. */
        public final double meanFatigueFor;
        /** Share of replications ending down to ten men, 0..1. */
        public final double downToTenRate;
        /** Share of replications where the opponent's adaptation switched on. */
        public final double adaptationRate;

        Branch(String optionId, int replications, double meanProcess, double meanXgDiff,
               double meanTriggersFor, double meanTriggersAgainst, double meanExposure,
               double exposureRate, double meanGoalDiff, double meanFatigueFor,
               double downToTenRate, double adaptationRate) {
            this.optionId = optionId;
            this.replications = replications;
            this.meanProcess = meanProcess;
            this.meanXgDiff = meanXgDiff;
            this.meanTriggersFor = meanTriggersFor;
            this.meanTriggersAgainst = meanTriggersAgainst;
            this.meanExposure = meanExposure;
            this.exposureRate = exposureRate;
            this.meanGoalDiff = meanGoalDiff;
            this.meanFatigueFor = meanFatigueFor;
            this.downToTenRate = downToTenRate;
            this.adaptationRate = adaptationRate;
        }
    }

    /** The graded artefact for one decision: branches, regret, drivers, next step. */
    public static final class Grade {
        public final String momentId;
        public final int minute;
        public final String chosenOptionId;
        /** Best branch by mean process score; equals chosen when verdict is BEST. */
        public final String bestOptionId;
        public final Verdict verdict;
        /** All branches, best first. Empty when NOT_GRADED. */
        public final List<Branch> branches;
        /** Best mean process − chosen mean process (>= 0 when graded). */
        public final double regretProcess;
        /** Best mean illustrative xG diff − chosen mean xG diff. */
        public final double regretXgDiff;
        /** Paired standard error of the process regret. */
        public final double regretStandardError;
        /** True when the same option wins on even and odd replications. */
        public final boolean splitHalfStable;
        // Driver decomposition, best − chosen (positive = best branch better on it,
        // except exposure/fatigue/down-to-ten where positive = best branch lower).
        /** Second-best branch by mean process; empty when fewer than two branches. */
        public final String runnerUpOptionId;
        /** Best mean process - runner-up mean process (>= 0; NaN if no runner-up). */
        public final double runnerUpGapProcess;
        /** Paired SE of the best-vs-runner-up process gap. */
        public final double runnerUpStandardError;
        public final double driverExposure;
        public final double driverTriggers;
        public final double driverXgDiff;
        public final double driverFatigue;

        Grade(String momentId, int minute, String chosenOptionId, String bestOptionId,
              Verdict verdict, List<Branch> branches, double regretProcess, double regretXgDiff,
              double regretStandardError, boolean splitHalfStable,
              double driverExposure, double driverTriggers, double driverXgDiff,
              double driverFatigue) {
            this(momentId, minute, chosenOptionId, bestOptionId, verdict, branches,
                    regretProcess, regretXgDiff, regretStandardError, splitHalfStable,
                    driverExposure, driverTriggers, driverXgDiff, driverFatigue,
                    "", Double.NaN, 0);
        }

        Grade(String momentId, int minute, String chosenOptionId, String bestOptionId,
              Verdict verdict, List<Branch> branches, double regretProcess, double regretXgDiff,
              double regretStandardError, boolean splitHalfStable,
              double driverExposure, double driverTriggers, double driverXgDiff,
              double driverFatigue, String runnerUpOptionId, double runnerUpGapProcess,
              double runnerUpStandardError) {
            this.momentId = momentId == null ? "" : momentId;
            this.minute = minute;
            this.chosenOptionId = chosenOptionId == null ? "" : chosenOptionId;
            this.bestOptionId = bestOptionId == null ? "" : bestOptionId;
            this.verdict = verdict == null ? Verdict.NOT_GRADED : verdict;
            this.branches = branches == null
                    ? Collections.<Branch>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(branches));
            this.regretProcess = regretProcess;
            this.regretXgDiff = regretXgDiff;
            this.regretStandardError = regretStandardError;
            this.splitHalfStable = splitHalfStable;
            this.driverExposure = driverExposure;
            this.driverTriggers = driverTriggers;
            this.driverXgDiff = driverXgDiff;
            this.driverFatigue = driverFatigue;
            this.runnerUpOptionId = runnerUpOptionId == null ? "" : runnerUpOptionId;
            this.runnerUpGapProcess = runnerUpGapProcess;
            this.runnerUpStandardError = runnerUpStandardError;
        }

        /** True only when the best branch clears the runner-up outside 1.96 paired SE. */
        public boolean bestSeparableFromRunnerUp() {
            return !runnerUpOptionId.isEmpty() && !Double.isNaN(runnerUpGapProcess)
                    && runnerUpGapProcess > 1.96 * runnerUpStandardError;
        }

        /** Low end of the nominal paired 95% regret range, clamped at zero. */
        public double regretRangeLow() {
            return Math.max(0.0, regretProcess - 1.96 * regretStandardError);
        }

        /** High end of the nominal paired 95% regret range. */
        public double regretRangeHigh() {
            return regretProcess + 1.96 * regretStandardError;
        }

        public Branch chosenBranch() {
            for (Branch b : branches) if (b.optionId.equals(chosenOptionId)) return b;
            return null;
        }

        public Branch bestBranch() {
            return branches.isEmpty() ? null : branches.get(0);
        }

        /** The mechanism that most separates best from chosen, in plain words. */
        public String mainDriver(boolean german) {
            double exposure = Math.abs(driverExposure) * 2.0;
            double triggers = Math.abs(driverTriggers);
            double xg = Math.abs(driverXgDiff) * 2.0;
            double fatigue = Math.abs(driverFatigue) / 10.0;
            if (exposure >= triggers && exposure >= xg && exposure >= fatigue
                    && exposure > 0.05) {
                return german
                        ? "der Schutz hinter dem Ball (Restverteidigung)"
                        : "cover behind the ball (rest defence)";
            }
            if (triggers >= xg && triggers >= fatigue && triggers > 0.05) {
                return german
                        ? "Ballgewinne am Pressing-Auslöser"
                        : "winning the ball on the press trigger";
            }
            if (fatigue > xg && fatigue > 0.05) {
                return german ? "die Beine (Ermüdung)" : "legs (fatigue)";
            }
            return german
                    ? "die Chancenqualität (illustratives xG)"
                    : "chance quality (illustrative xG)";
        }

        /** One feedback line: verdict, numbers, noise band. EN or DE. */
        public String line(boolean german) {
            if (verdict == Verdict.NOT_GRADED) {
                return german
                        ? "Nicht bewertet — weniger als zwei Optionen oder kein Zustand."
                        : "Not graded — fewer than two options or no state to replay.";
            }
            Branch chosen = chosenBranch();
            Branch best = bestBranch();
            String chosenLabel = optionLabel(chosenOptionId, german);
            String bestLabel = optionLabel(bestOptionId, german);
            int reps = chosen == null ? 0 : chosen.replications;
            if (verdict == Verdict.BEST) {
                boolean separable = bestSeparableFromRunnerUp();
                String runnerUpLabel = optionLabel(runnerUpOptionId, german);
                if (german) {
                    return String.format(Locale.GERMAN,
                            "%d': „%s“ war %s im Modell "
                                    + "(Prozess %.1f/10 über %d Wiederholungen desselben "
                                    + "Zustands; illustratives xG %+,.2f pro Abschnitt). "
                                    + "Unsicherheit: Abstand zur zweitbesten Option „%s“ "
                                    + "%.2f Prozesspunkte, nominaler 95%%-Bereich %.2f bis %.2f "
                                    + "(gepaarter Standardfehler %.2f; beste Option erst nach "
                                    + "allen Zweigen gewählt, also Untergrenze der "
                                    + "Unsicherheit, keine kalibrierte Abdeckung). %s. %s.",
                            minute, chosenLabel,
                            separable ? "die stärkste Option" : "nominal die stärkste, aber nicht ehrlich trennbare Option",
                            chosen.meanProcess, reps, chosen.meanXgDiff, runnerUpLabel,
                            runnerUpGapProcess,
                            Math.max(0.0, runnerUpGapProcess - 1.96 * runnerUpStandardError),
                            runnerUpGapProcess + 1.96 * runnerUpStandardError,
                            runnerUpStandardError,
                            separable ? "Der Abstand liegt außerhalb des Rauschbands"
                                    : "Der Abstand liegt im Rauschband — keine ehrliche Rangfolge",
                            splitHalfStable ? "Split-Half stabil"
                                    : "Split-Half instabil — Sieger wechselt zwischen Hälften");
                }
                return String.format(Locale.ROOT,
                        "%d': \"%s\" was %s in the model "
                                + "(process %.1f/10 over %d replays of the same state; "
                                + "illustrative xG %+.2f per stretch). "
                                + "Uncertainty: gap to runner-up \"%s\" %.2f process points, "
                                + "nominal 95%% range %.2f to %.2f (paired SE %.2f; best picked "
                                + "after seeing all branches, so this is a floor on uncertainty, "
                                + "not calibrated coverage). %s. %s.",
                        minute, chosenLabel,
                        separable ? "the strongest option" : "nominally the strongest option, but not honestly separable",
                        chosen.meanProcess, reps, chosen.meanXgDiff, runnerUpLabel,
                        runnerUpGapProcess,
                        Math.max(0.0, runnerUpGapProcess - 1.96 * runnerUpStandardError),
                        runnerUpGapProcess + 1.96 * runnerUpStandardError,
                        runnerUpStandardError,
                        separable ? "The gap sits outside the noise band"
                                : "The gap sits inside the noise band — no honest ranking",
                        splitHalfStable ? "Split-half stable"
                                : "Split-half unstable — the winner flips between halves");
            }
            String verdictText;
            if (verdict == Verdict.WITHIN_NOISE) {
                verdictText = german
                        ? "der Abstand liegt im Rauschband — das Modell kann die Optionen "
                                + "nicht ehrlich trennen"
                        : "the gap sits inside the noise band — the model cannot honestly "
                                + "separate the options";
            } else if (verdict == Verdict.COSTLY) {
                verdictText = german ? "eine teure Entscheidung" : "a costly call";
            } else {
                verdictText = german ? "ein kleines Leck" : "a small leak";
            }
            return german
                    ? String.format(Locale.GERMAN,
                            "%d': „%s“ statt „%s“ — %s. Prozess %.1f gegen %.1f/10 "
                                    + "(Reue %.2f, nominaler 95%%-Bereich %.2f bis %.2f, "
                                    + "gepaarter Standardfehler %.2f, %d Wiederholungen, "
                                    + "gleiche Zufallszahlen; beste Option erst nach allen "
                                    + "Zweigen gewählt, also Untergrenze der Unsicherheit, "
                                    + "keine kalibrierte Abdeckung). %s. Haupttreiber: %s. "
                                    + "Tore werden nicht bewertet — Abschluss ist Rauschen.",
                            minute, chosenLabel, bestLabel, verdictText,
                            chosen.meanProcess, best.meanProcess, regretProcess,
                            regretRangeLow(), regretRangeHigh(),
                            regretStandardError, reps,
                            splitHalfStable ? "Split-Half stabil"
                                    : "Split-Half instabil — Sieger wechselt zwischen Hälften",
                            mainDriver(true))
                    : String.format(Locale.ROOT,
                            "%d': \"%s\" over \"%s\" — %s. Process %.1f vs %.1f/10 "
                                    + "(regret %.2f, nominal 95%% range %.2f to %.2f, paired "
                                    + "SE %.2f, %d replays, common random numbers; best picked "
                                    + "after seeing all branches, so this is a floor on "
                                    + "uncertainty, not calibrated coverage). %s. Main driver: %s. "
                                    + "Goals are not scored — finishing is noise.",
                            minute, chosenLabel, bestLabel, verdictText,
                            chosen.meanProcess, best.meanProcess, regretProcess,
                            regretRangeLow(), regretRangeHigh(),
                            regretStandardError, reps,
                            splitHalfStable ? "Split-half stable"
                                    : "Split-half unstable — the winner flips between halves",
                            mainDriver(false));
        }

        /** Concrete next step: what to change in the model or the call. EN or DE. */
        public String nextStep(boolean german) {
            switch (verdict) {
                case BEST:
                    if (!bestSeparableFromRunnerUp()) {
                        return german
                                ? "Nächster Schritt: nicht als bewiesen behandeln. Die "
                                        + "zweitbeste Option liegt im Rauschband — wähle die "
                                        + "Option, die dein Modell ausdrücklich nennt, und "
                                        + "begründe sie; die Begründung ist hier die Fähigkeit."
                                : "Next step: do not treat it as proven. The runner-up sits "
                                        + "inside the noise band — pick the option your model "
                                        + "actually names and defend it; the reasoning is the "
                                        + "skill being trained here.";
                    }
                    return german
                            ? "Nächster Schritt: dieselbe Entscheidung eine Schwierigkeitsstufe "
                                    + "höher verteidigen — hält sie, wenn der Gegner schneller "
                                    + "anpasst?"
                            : "Next step: defend the same call one difficulty level higher — "
                                    + "does it hold when the opponent adapts faster?";
                case WITHIN_NOISE:
                    return german
                            ? "Nächster Schritt: nicht überlesen. Wähle beim nächsten Mal die "
                                    + "Option, die dein Modell ausdrücklich nennt, und begründe "
                                    + "sie — die Begründung ist hier die Fähigkeit."
                            : "Next step: do not over-read it. Next time pick the option your "
                                    + "model actually names and defend it — the reasoning is "
                                    + "the skill being trained here.";
                case COSTLY:
                case SMALL_LEAK:
                    return german
                            ? String.format(Locale.GERMAN,
                                    "Nächster Schritt: „%s“ in dieser Lage einüben und im Modell "
                                            + "prüfen, was %s trägt — fehlt das Prinzip, gehört "
                                            + "es ins Modell, nicht nur in die Halbzeitansprache.",
                                    optionLabel(bestOptionId, true), mainDriver(true))
                            : String.format(Locale.ROOT,
                                    "Next step: rehearse \"%s\" in this situation and check what "
                                            + "in the model carries %s — if the principle is "
                                            + "missing, it belongs in the model, not only in the "
                                            + "half-time talk.",
                                    optionLabel(bestOptionId, false), mainDriver(false));
                default:
                    return german
                            ? "Nächster Schritt: eine vollständige Simulation mit mindestens "
                                    + "zwei Optionen pro Moment spielen."
                            : "Next step: play a full simulation with at least two options "
                                    + "per moment.";
            }
        }
    }

    private SimCounterfactual() {
    }

    /** Human label for an option id, EN or DE. Unknown ids pass through unchanged. */
    public static String optionLabel(String optionId, boolean german) {
        String id = optionId == null ? "" : optionId;
        switch (id) {
            case MatchSimulatorEngine.OPTION_PRESS_HIGH:
                return german ? "Hoch pressen" : "Press high";
            case MatchSimulatorEngine.OPTION_COUNTER_PRESS:
                return german ? "Gegenpressen" : "Counter-press";
            case MatchSimulatorEngine.OPTION_DROP_DEEP:
                return german ? "Tief stehen" : "Sit deep";
            case MatchSimulatorEngine.OPTION_HOLD_POSSESSION:
                return german ? "Ball halten" : "Keep the ball";
            case MatchSimulatorEngine.OPTION_PLAY_THROUGH:
                return german ? "Durchspielen" : "Play through";
            case MatchSimulatorEngine.OPTION_GO_LONG:
                return german ? "Lang spielen" : "Go long";
            case MatchSimulatorEngine.OPTION_SWITCH_PLAY:
                return german ? "Seite verlagern" : "Switch play";
            case MatchSimulatorEngine.OPTION_KEEP_SHAPE:
                return german ? "Form halten" : "Keep shape";
            case MatchSimulatorEngine.OPTION_ADD_REST_DEFENCE:
                return german ? "Restverteidigung ergänzen" : "Add rest defence";
            case MatchSimulatorEngine.OPTION_SUB_FRESH_LEGS:
                return german ? "Frische Beine" : "Fresh legs";
            case MatchSimulatorEngine.OPTION_PULL_BACK:
                return german ? "Zurückziehen" : "Pull back";
            case MatchSimulatorEngine.OPTION_KEEP_INTENSITY:
                return german ? "Intensität halten" : "Keep the intensity";
            case MatchSimulatorEngine.OPTION_PUSH_FOR_GOAL:
                return german ? "Auf das Tor drücken" : "Push for the goal";
            case MatchSimulatorEngine.OPTION_PROTECT_LEAD:
                return german ? "Führung schützen" : "Protect the lead";
            default:
                return id;
        }
    }

    /**
     * Grades one decision by branched replay from {@code preState}.
     *
     * @param offeredOptionIds every option that was on the card; the chosen option
     *                         is added if missing, duplicates are ignored
     * @param replications     paired replays per option, clamped to
     *                         [{@link #MIN_REPLICATIONS}, {@link #MAX_REPLICATIONS}]
     */
    public static Grade grade(MatchSimulatorEngine engine, MatchState preState,
                              SimDecision chosen, List<String> offeredOptionIds,
                              int replications) {
        return grade(engine, preState, chosen, offeredOptionIds, replications, 1.0, 1.0);
    }

    /**
     * As {@link #grade}, with the calibrated chance rate / shot quality scaled
     * (see {@link MatchSimulatorEngine#resolve(MatchState, SimDecision, long,
     * double, double)}). Package-private: only {@link SimSensitivity} grades
     * perturbed; the learner-facing grade is always the unperturbed one, and
     * sensitivity may only downgrade it to WITHIN_NOISE, never upgrade it.
     */
    static Grade grade(MatchSimulatorEngine engine, MatchState preState,
                       SimDecision chosen, List<String> offeredOptionIds,
                       int replications, double volumeScale, double qualityScale) {
        if (engine == null || preState == null || chosen == null) {
            return new Grade(chosen == null ? "" : chosen.momentId,
                    preState == null ? 0 : preState.minute,
                    chosen == null ? "" : chosen.optionId, "",
                    Verdict.NOT_GRADED, null, 0, 0, 0, false, 0, 0, 0, 0);
        }
        Map<String, Boolean> options = new LinkedHashMap<>();
        if (offeredOptionIds != null) {
            for (String id : offeredOptionIds) {
                if (id != null && !id.isEmpty()) options.put(id, Boolean.TRUE);
            }
        }
        options.put(chosen.optionId, Boolean.TRUE);
        if (options.size() < 2) {
            return new Grade(chosen.momentId, preState.minute, chosen.optionId,
                    chosen.optionId, Verdict.NOT_GRADED, null, 0, 0, 0, false, 0, 0, 0, 0);
        }
        int reps = Math.max(MIN_REPLICATIONS, Math.min(MAX_REPLICATIONS, replications));

        // Per-option replication series, kept for paired differences and split-half.
        Map<String, double[]> process = new LinkedHashMap<>();
        Map<String, double[]> sums = new LinkedHashMap<>(); // xg, trigF, trigA, expo, expoHit, goals, fatigue, ten, adapt
        for (String id : options.keySet()) {
            process.put(id, new double[reps]);
            sums.put(id, new double[9]);
        }
        for (int k = 0; k < reps; k++) {
            long seed = replicationSeed(preState, k);
            for (String id : options.keySet()) {
                SimDecision branch = new SimDecision(chosen.momentId, id, chosen.defendedNote);
                SimStretch s = engine.resolve(preState, branch, seed, volumeScale, qualityScale);
                process.get(id)[k] = SimLearningStages.rubricScore(branch, s);
                double[] sum = sums.get(id);
                sum[0] += s.xgIllustrativeFor - s.xgIllustrativeAgainst;
                sum[1] += s.triggersFor;
                sum[2] += s.triggersAgainst;
                sum[3] += s.restDefenceExposed;
                sum[4] += s.restDefenceExposed > 0 ? 1 : 0;
                sum[5] += (s.nextState.goalsFor - preState.goalsFor)
                        - (s.nextState.goalsAgainst - preState.goalsAgainst);
                sum[6] += s.nextState.fatigueFor;
                sum[7] += s.nextState.downToTen ? 1 : 0;
                sum[8] += (s.nextState.opponentGoneLong && !preState.opponentGoneLong)
                        || (s.nextState.opponentPinning && !preState.opponentPinning) ? 1 : 0;
            }
        }

        List<Branch> branches = new ArrayList<>();
        for (String id : options.keySet()) {
            double[] sum = sums.get(id);
            branches.add(new Branch(id, reps, mean(process.get(id)),
                    sum[0] / reps, sum[1] / reps, sum[2] / reps, sum[3] / reps,
                    sum[4] / reps, sum[5] / reps, sum[6] / reps, sum[7] / reps,
                    sum[8] / reps));
        }
        branches.sort((a, b) -> Double.compare(b.meanProcess, a.meanProcess));
        Branch best = branches.get(0);
        Branch chosenBranch = null;
        for (Branch b : branches) if (b.optionId.equals(chosen.optionId)) chosenBranch = b;

        double regret = best.meanProcess - chosenBranch.meanProcess;
        double se = pairedStandardError(process.get(best.optionId),
                process.get(chosen.optionId));
        Verdict verdict;
        if (best.optionId.equals(chosen.optionId)) verdict = Verdict.BEST;
        else if (regret <= 1.96 * se) verdict = Verdict.WITHIN_NOISE;
        else if (regret >= COSTLY_REGRET) verdict = Verdict.COSTLY;
        else verdict = Verdict.SMALL_LEAK;

        Branch runnerUp = branches.size() > 1 ? branches.get(1) : null;
        double runnerUpGap = runnerUp == null ? Double.NaN
                : best.meanProcess - runnerUp.meanProcess;
        double runnerUpSe = runnerUp == null ? 0
                : pairedStandardError(process.get(best.optionId),
                        process.get(runnerUp.optionId));
        return new Grade(chosen.momentId, preState.minute, chosen.optionId, best.optionId,
                verdict, branches, regret, best.meanXgDiff - chosenBranch.meanXgDiff, se,
                splitHalfStable(process, best.optionId),
                chosenBranch.meanExposure - best.meanExposure,
                (best.meanTriggersFor - best.meanTriggersAgainst)
                        - (chosenBranch.meanTriggersFor - chosenBranch.meanTriggersAgainst),
                best.meanXgDiff - chosenBranch.meanXgDiff,
                chosenBranch.meanFatigueFor - best.meanFatigueFor,
                runnerUp == null ? "" : runnerUp.optionId, runnerUpGap, runnerUpSe);
    }

    /**
     * Grades every decision of a finished match. Pre-states are chained from
     * {@code initialState} through each stretch's {@code nextState}; offered
     * options come from the moments the screen actually showed. Decisions
     * without a matching moment or stretch are skipped, never invented.
     */
    public static List<Grade> gradeMatch(MatchSimulatorEngine engine, MatchState initialState,
                                         List<SimMoment> moments, List<SimStretch> log,
                                         List<SimDecision> decisions, int replications) {
        List<Grade> out = new ArrayList<>();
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
                out.add(grade(engine, pre, decision, offered.get(decision.momentId),
                        replications));
            }
            if (stretch != null && stretch.nextState != null) pre = stretch.nextState;
        }
        return out;
    }

    /** Match-level summary: mean regret, costly count, the costliest moment. EN or DE. */
    public static String summaryLine(List<Grade> grades, boolean german) {
        List<Grade> graded = new ArrayList<>();
        if (grades != null) {
            for (Grade g : grades) {
                if (g != null && g.verdict != Verdict.NOT_GRADED) graded.add(g);
            }
        }
        if (graded.isEmpty()) {
            return german
                    ? "Entscheidungsqualität: nicht bewertet — keine verzweigten "
                            + "Wiederholungen verfügbar."
                    : "Decision quality: not graded — no branched replays available.";
        }
        double regretSum = 0;
        int costly = 0;
        int withinNoise = 0;
        Grade worst = graded.get(0);
        for (Grade g : graded) {
            regretSum += g.regretProcess;
            if (g.verdict == Verdict.COSTLY) costly++;
            if (g.verdict == Verdict.WITHIN_NOISE
                    || (g.verdict == Verdict.BEST && !g.bestSeparableFromRunnerUp())) {
                withinNoise++;
            }
            if (g.regretProcess > worst.regretProcess) worst = g;
        }
        double meanRegret = regretSum / graded.size();
        if (german) {
            return String.format(Locale.GERMAN,
                    "Entscheidungsqualität: %d Entscheidungen verzweigt wiederholt, "
                            + "mittlere Reue %.2f Prozesspunkte, %d teure, %d im Rauschband "
                            + "nicht ehrlich trennbar (Unsicherheit). Teuerster Moment: "
                            + "%d' („%s“ statt „%s“). Trainingsmodell — illustratives xG, "
                            + "keine Vorhersage, Tore nicht bewertet.",
                    graded.size(), meanRegret, costly, withinNoise, worst.minute,
                    optionLabel(worst.chosenOptionId, true),
                    optionLabel(worst.bestOptionId, true));
        }
        return String.format(Locale.ROOT,
                "Decision quality: %d decisions replayed branched, mean regret %.2f process "
                        + "points, %d costly, %d inside the noise band and not honestly "
                        + "separable (uncertainty). Costliest moment: %d' (\"%s\" over \"%s\"). "
                        + "Training model — illustrative xG, not a prediction, goals not scored.",
                graded.size(), meanRegret, costly, withinNoise, worst.minute,
                optionLabel(worst.chosenOptionId, false),
                optionLabel(worst.bestOptionId, false));
    }

    /** Deterministic per-replication seed, identical across options (CRN). */
    static long replicationSeed(MatchState preState, int replication) {
        long h = preState.seed * 1000003L + preState.minute * 7919L;
        h ^= (replication + 1L) * 0x9E3779B97F4A7C15L;
        h ^= h >>> 33;
        h *= 0xff51afd7ed558ccdL;
        h ^= h >>> 33;
        return h;
    }

    private static double mean(double[] v) {
        double sum = 0;
        for (double x : v) sum += x;
        return v.length == 0 ? 0 : sum / v.length;
    }

    /** Paired SE of mean(a − b) over matched replications. */
    static double pairedStandardError(double[] a, double[] b) {
        int n = Math.min(a.length, b.length);
        if (n < 2) return 0;
        double meanDiff = 0;
        for (int i = 0; i < n; i++) meanDiff += a[i] - b[i];
        meanDiff /= n;
        double var = 0;
        for (int i = 0; i < n; i++) {
            double d = (a[i] - b[i]) - meanDiff;
            var += d * d;
        }
        var /= (n - 1);
        return Math.sqrt(var / n);
    }

    /** True when {@code bestId} also wins each half of the replications. */
    private static boolean splitHalfStable(Map<String, double[]> process, String bestId) {
        for (int half = 0; half < 2; half++) {
            String winner = null;
            double winnerMean = Double.NEGATIVE_INFINITY;
            for (Map.Entry<String, double[]> e : process.entrySet()) {
                double[] v = e.getValue();
                double sum = 0;
                int count = 0;
                for (int i = half; i < v.length; i += 2) {
                    sum += v[i];
                    count++;
                }
                double m = count == 0 ? 0 : sum / count;
                if (m > winnerMean) {
                    winnerMean = m;
                    winner = e.getKey();
                }
            }
            if (!bestId.equals(winner)) return false;
        }
        return true;
    }
}
