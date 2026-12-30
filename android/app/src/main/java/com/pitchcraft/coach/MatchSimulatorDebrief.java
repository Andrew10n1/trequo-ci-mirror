package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Full-time debrief for a simulated match (Lane 4, Match Simulator, 2026-12-03).
 *
 * <p>The feedback loop, not a score screen. It takes the finished match — the final
 * {@link MatchState} (the last stretch's {@code nextState}; {@code resolve()} never
 * mutates its input, so the caller chains stretches and hands over the end of the
 * chain), the stretch log and the coach's decisions — and:
 *
 * <ol>
 *   <li>checks each of the coach's principles against the log (did it hold?);
 *   <li>runs ONE {@link FeedbackLoop} with exercise id {@code match-sim-&lt;matchId&gt;}
 *       and domain {@code match-simulator}, over a {@link SimDataSource} built from the
 *       second-half events only (the half-time adjustment governs the second half, so
 *       that is what it is checked against);
 *   <li>records only through {@link RubricScorer} — never writes {@code portfolio.v1}
 *       or {@code practice.submissions} directly;
 *   <li>feeds {@link SessionDebrief} through the normal aggregation
 *       ({@link #closeStandaloneSession} delegates to
 *       {@code SessionDebrief.closeSessionFromStore}), with no separate path.
 * </ol>
 *
 * <p>What the loop scores, and why (the four loop texts):
 * <ul>
 *   <li><b>observation</b> — second-half facts from the log only (counts, a minute, a
 *       zone, both sides). No causal words: the rubric caps a causal observation at 4,
 *       and a debrief that claims causes is not reporting the log.
 *   <li><b>interpretation</b> — the coach's DEFENDED half-time adjustment, verbatim.
 *       That is the reading the loop checks: the coach's own claim, in their own words.
 *       When no note was defended, the interpretation is empty — the loop then records
 *       that no reading was stated, and Coach K has nothing to challenge (the
 *       challenger reports unavailable, never a faked challenge).
 *   <li><b>falsification</b> — the test the coach stated, quoted from the defended
 *       note when it names one; otherwise the plain line that no observable was named.
 *       This axis scores the coach's thinking, not the debrief's prose: a debrief that
 *       always wrote its own good test would grade its own homework.
 *   <li><b>principle</b> — the principle under test, quoted from the model (the
 *       exploited one first, else the first unheld one). When the model names no
 *       principle, that is stated without using the word "principle" (the rubric's
 *       keyword scorer would otherwise credit a principle that was never stated).
 * </ul>
 *
 * <p>The Coach K challenge (stage 2) disputes the defended note at anchor
 * {@code match-sim:half-time}. {@link FeedbackLoop} computes its own anchor from the
 * check and the rubric and offers no way to ask for another one, so the challenger
 * this debrief hands the loop is a thin decorator ({@link HalfTimeAnchorChallenger})
 * that replaces only the anchor — never the answer, never the context, never the
 * data lines — when a defended note exists. One challenge request, one stage-2
 * delivery, the loop's own {@code recordChallenge} persistence untouched. Known seam:
 * the loop result's {@code challengeAnchorRequested} field still carries the loop's
 * own computed anchor; the delivered {@link Challenger.Challenge#anchor} is
 * authoritative and is what the view docks by.
 *
 * <p>Difficulty (see CONTRACT.md §5): stored under {@code matchsim.difficulty.v1},
 * 1..5, default 3 (Lane 1's {@link MatchSetup} default). After a match, when the
 * rubric's interpretation and falsification each score &ge; 7, difficulty rises by 1
 * (max 5); when both are &le; 3, it falls by 1 (min 1); otherwise it holds. Lane 5
 * reads it with {@link #readDifficulty} and passes it to
 * {@code MatchSimulatorEngine.initial(setup, difficulty)}.
 *
 * <p>ONE scoring system for the whole app: this lane reuses {@link FeedbackLoop},
 * {@link RubricScorer}, {@link SessionDebrief} and {@link Challenger} only. It
 * invents no second rubric, score, grade or mastery number. The sim's verdicts are
 * rubric feedback, never a pass/fail on the coach.
 *
 * <p>Pure logic, no Android imports. Implemented, not compiled or run: no Java/Android
 * toolchain, device or CI is available in this environment.
 */
public final class MatchSimulatorDebrief {

    /** Domain every sim loop run is recorded under. */
    public static final String DOMAIN = "match-simulator";
    /** Store key for the adaptive difficulty (1..5). */
    public static final String KEY_DIFFICULTY = "matchsim.difficulty.v1";
    /** Difficulty range, per Lane 1. */
    public static final int DIFFICULTY_MIN = 1;
    public static final int DIFFICULTY_MAX = 5;
    /** Lane 1's MatchSetup default — the difficulty of a first match. */
    public static final int DIFFICULTY_DEFAULT = 3;
    /** Anchor the half-time challenge docks by. */
    public static final String ANCHOR_HALF_TIME = "match-sim:half-time";
    /** The half-time moment is at 45'; the loop's evidence is the second half (minute &ge; 45). */
    public static final int HALF_TIME_MINUTE = 45;

    /** Did a principle hold against the log, get exposed by it, or never get tested? */
    public enum FindingStatus {
        HELD, EXPOSED, NOT_TESTED
    }

    /** One principle checked against the match log. Immutable. */
    public static final class PrincipleFinding {
        /** GameLab phase, e.g. "defend". */
        public final String phase;
        /** Principle trigger id, e.g. "backPass". */
        public final String trigger;
        /** Principle action id, e.g. "press". */
        public final String action;
        /** The principle in words (GameLab text). */
        public final String text;
        public final FindingStatus status;
        /** One evidence line: recorded counts only, never a cause or a prescription. */
        public final String evidence;
        /** How many times the log exposed this principle (0 when held or untested). */
        public final int exposureCount;
        /** How many times the principle's action fired in the log. */
        public final int executedCount;
        /** True when GameLab's paper critique already flagged this weakness before the match. */
        public final boolean paperFlagged;

        PrincipleFinding(String phase, String trigger, String action, String text,
                         FindingStatus status, String evidence,
                         int exposureCount, int executedCount, boolean paperFlagged) {
            this.phase = phase == null ? "" : phase;
            this.trigger = trigger == null ? "" : trigger;
            this.action = action == null ? "" : action;
            this.text = text == null ? "" : text;
            this.status = status == null ? FindingStatus.NOT_TESTED : status;
            this.evidence = evidence == null ? "" : evidence;
            this.exposureCount = Math.max(0, exposureCount);
            this.executedCount = Math.max(0, executedCount);
            this.paperFlagged = paperFlagged;
        }
    }

    /** Everything the debrief knows about one finished match, stage 1 and (when it lands) stage 2. */
    public static final class Outcome {
        public final String matchId, exerciseId;
        /** The final state: the last stretch's nextState. */
        public final MatchState finalState;
        /** All sim events, in minute order. */
        public final List<SimEvent> allEvents;
        /** Second-half events (minute &ge; 45): the loop's evidence. */
        public final List<SimEvent> secondHalfEvents;
        public final List<PrincipleFinding> findings;
        /** The exposed principle the opponent exploited most, or null when none was exposed. */
        public final PrincipleFinding exploited;
        /** Opponent adaptations and match facts that are not one principle's verdict. */
        public final List<String> adaptations;
        /** True when the half-time stretch records a defended note (see below). */
        public final boolean defendedNotePresent;
        /** The defended half-time adjustment, verbatim; "" when none was defended. */
        public final String defendedNote;
        /** The four loop texts, as run. */
        public final String observation, interpretation, falsification, principle;
        /** Stage-1 loop result: data verdict + rubric + visuals. Null only before stage 1. */
        public final FeedbackLoop.Result loopResult;
        /** The Coach K challenge once it arrives; null while pending or when unavailable. */
        public final Challenger.Challenge challenge;
        /** Plain reason Coach K was unavailable; "" when not applicable. */
        public final String challengeUnavailable;
        /** Illustrative xG totals (training numbers, not a prediction). */
        public final double xgIllustrativeFor, xgIllustrativeAgainst;
        public final int difficultyBefore, difficultyAfter;
        /** The session debrief when this sim closed its own session; null otherwise. */
        public final SessionDebrief sessionDebrief;
        /** Counterfactual decision grades; empty when none supplied, never invented. */
        public final List<SimCounterfactual.Grade> counterfactuals;
        public final SimPhilosophyLab.Report philosophy; // null when lab not run
        public final List<SimSensitivity.Result> sensitivities;

        Outcome(String matchId, String exerciseId, MatchState finalState,
                List<SimEvent> allEvents, List<SimEvent> secondHalfEvents,
                List<PrincipleFinding> findings, PrincipleFinding exploited,
                List<String> adaptations, boolean defendedNotePresent, String defendedNote,
                String observation, String interpretation, String falsification, String principle,
                FeedbackLoop.Result loopResult, Challenger.Challenge challenge,
                String challengeUnavailable, double xgIllustrativeFor, double xgIllustrativeAgainst,
                int difficultyBefore, int difficultyAfter, SessionDebrief sessionDebrief,
                List<SimCounterfactual.Grade> counterfactuals, SimPhilosophyLab.Report philosophy,
                List<SimSensitivity.Result> sensitivities) {
            this.matchId = matchId == null ? "" : matchId;
            this.exerciseId = exerciseId == null ? "" : exerciseId;
            this.finalState = finalState;
            this.allEvents = allEvents == null ? Collections.<SimEvent>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(allEvents));
            this.secondHalfEvents = secondHalfEvents == null ? Collections.<SimEvent>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(secondHalfEvents));
            this.findings = findings == null ? Collections.<PrincipleFinding>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(findings));
            this.exploited = exploited;
            this.adaptations = adaptations == null ? Collections.<String>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(adaptations));
            this.defendedNotePresent = defendedNotePresent;
            this.defendedNote = defendedNote == null ? "" : defendedNote;
            this.observation = observation == null ? "" : observation;
            this.interpretation = interpretation == null ? "" : interpretation;
            this.falsification = falsification == null ? "" : falsification;
            this.principle = principle == null ? "" : principle;
            this.loopResult = loopResult;
            this.challenge = challenge;
            this.challengeUnavailable = challengeUnavailable == null ? "" : challengeUnavailable;
            this.xgIllustrativeFor = xgIllustrativeFor;
            this.xgIllustrativeAgainst = xgIllustrativeAgainst;
            this.difficultyBefore = difficultyBefore;
            this.difficultyAfter = difficultyAfter;
            this.sessionDebrief = sessionDebrief;
            this.counterfactuals = counterfactuals == null ? Collections.<SimCounterfactual.Grade>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(counterfactuals));
            this.philosophy = philosophy;
            this.sensitivities = sensitivities == null ? Collections.<SimSensitivity.Result>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(sensitivities));
        }

        /** Decision-quality summary over the counterfactual grades. EN or DE. */
        public String decisionQualityLine(boolean german) { return SimCounterfactual.summaryLine(counterfactuals, german); }

        public String sensitivityLine(boolean german) { return SimSensitivity.summaryLine(sensitivities, german); }

        public List<String> philosophyLines(boolean german) { return philosophy == null ? Collections.<String>emptyList() : philosophy.feedbackLines(german); }

        /** True once the challenge or the unavailable note has arrived (stage 2 complete). */
        public boolean isComplete() { return loopResult != null && !loopResult.challengePending; }

        /** Stage-2 copy carrying the arrived challenge (or the unavailable note). */
        Outcome withStage2(Challenger.Challenge c, String unavailableReason) {
            return new Outcome(matchId, exerciseId, finalState, allEvents, secondHalfEvents,
                    findings, exploited, adaptations, defendedNotePresent, defendedNote,
                    observation, interpretation, falsification, principle,
                    loopResult == null ? null : (c != null
                            ? loopResult.withChallenge(c)
                            : loopResult.withUnavailable(unavailableReason == null
                                    ? CoachKChallenge.UNAVAILABLE : unavailableReason)),
                    c, unavailableReason == null ? "" : unavailableReason,
                    xgIllustrativeFor, xgIllustrativeAgainst,
                    difficultyBefore, difficultyAfter, sessionDebrief, counterfactuals, philosophy, sensitivities);
        }

        /** "Full time 2-1 vs High-press team", or "" when the final state is unknown. */
        public String scoreLine() {
            return scoreLine(false);
        }

        /** German twin (german-principle): same score, same opponent name. */
        public String scoreLine(boolean german) {
            if (finalState == null) return "";
            String opp = finalState.opponent == null || finalState.opponent.name.isEmpty()
                    ? (german ? "Gegner" : "opponent") : finalState.opponent.name;
            return (german ? "Endstand " : "Full time ")
                    + finalState.goalsFor + "-" + finalState.goalsAgainst
                    + (german ? " gegen " : " vs ") + opp;
        }
    }

    /** Receives the debrief in stages, mirroring {@link FeedbackLoop.Listener}. */
    public interface Listener {
        /** Stage 1: principle audit + data verdict + rubric + visuals, difficulty adapted. */
        void onStage1(Outcome outcome);

        /** Stage 2 (final): the same outcome plus the Coach K challenge, or its absence. */
        void onStage2(Outcome outcome);
    }

    private final KeyValueStore store;
    private final Challenger challenger;
    private final RubricScorer scorer;
    /** Display/artefact language for the four loop texts (german-debrief):
     *  English unless the Settings choice is German. The defended note stays
     *  verbatim in whichever language the coach wrote it. */
    private final boolean german;

    /** Builds the scorer from the store ({@code new FeedbackRubric(store)}). */
    public MatchSimulatorDebrief(KeyValueStore store, Challenger challenger) {
        this(store, challenger, store == null ? null : new FeedbackRubric(store));
    }

    public MatchSimulatorDebrief(KeyValueStore store, Challenger challenger, RubricScorer scorer) {
        this(store, challenger, scorer, false);
    }

    /** As above, with the loop texts (observation / falsification frame /
     *  principle / exercise context) in German when {@code german}. */
    public MatchSimulatorDebrief(KeyValueStore store, Challenger challenger, boolean german) {
        this(store, challenger, store == null ? null : new FeedbackRubric(store), german);
    }

    public MatchSimulatorDebrief(KeyValueStore store, Challenger challenger, RubricScorer scorer,
                                 boolean german) {
        this.store = store;
        this.challenger = challenger;
        this.scorer = scorer;
        this.german = german;
    }

    /** Exercise id for one match: {@code match-sim-<matchId>}. */
    public static String exerciseIdFor(String matchId) {
        return "match-sim-" + (matchId == null ? "" : matchId.trim());
    }

    /**
     * Runs the full-time debrief for one finished match. Stage 1 (audit + data verdict +
     * rubric + difficulty adaptation) is delivered synchronously to {@code listener} and
     * returned; stage 2 arrives on the challenger's thread when Coach K answers.
     *
     * @param matchId stable id for this match (goes into the exercise id).
     * @param finalState the last stretch's {@code nextState} — the end of the chain.
     *     Never the kick-off state: {@code resolve()} never mutates its input, so the
     *     bookkeeping (high-press stretches, opponent adaptations, ten men) only exists
     *     on the final state.
     * @param stretches the stretch log, in minute order, parallel to {@code decisions}.
     * @param decisions the coach's decisions, in minute order; the half-time entry
     *     carries the defended note. The stretch that resolved the half-time decision
     *     is the record of whether a note was defended: when its
     *     {@code defendedNotePresent} is false, the note is recorded as absent, even
     *     if a decision object carries text — a missing note is never invented.
     * @param matchContext free text from the setup (e.g. "cup semi-final, away"); shown,
     *     never scored. May be "".
     * @param matchStartedAt epoch millis the match started; kept by the caller for the
     *     session close (see {@link #closeStandaloneSession}).
     * @param listener receives stage 1 synchronously and stage 2 when it lands; null
     *     is tolerated (the check and the rubric still run and are recorded).
     */
    public Outcome runDebrief(String matchId, MatchState finalState,
                              List<SimStretch> stretches, List<SimDecision> decisions,
                              String matchContext, long matchStartedAt, Listener listener) {
        return runDebrief(matchId, finalState, stretches, decisions, matchContext, matchStartedAt, listener, null, null, null);
    }

    /** As above, carrying counterfactual grades + philosophy-lab feedback; no rubric/record change. */
    public Outcome runDebrief(String matchId, MatchState finalState,
                              List<SimStretch> stretches, List<SimDecision> decisions,
                              String matchContext, long matchStartedAt, Listener listener,
                              List<SimCounterfactual.Grade> counterfactuals, SimPhilosophyLab.Report philosophy,
                              List<SimSensitivity.Result> sensitivities) {
        String id = matchId == null ? "" : matchId.trim();
        String exerciseId = exerciseIdFor(id);
        List<SimStretch> log = stretches == null
                ? Collections.<SimStretch>emptyList() : stretches;
        List<SimDecision> made = decisions == null
                ? Collections.<SimDecision>emptyList() : decisions;

        // The defended note: the half-time stretch is the record. Its index is the
        // half-time decision's index in the parallel decisions list.
        int halfTimeIndex = -1;
        for (int i = 0; i < made.size(); i++) {
            if (MatchSimulatorEngine.MOMENT_HALF_TIME.equals(made.get(i).momentId)) {
                halfTimeIndex = i;
                break;
            }
        }
        boolean notePresent = false;
        String note = "";
        if (halfTimeIndex >= 0 && halfTimeIndex < log.size()) {
            notePresent = log.get(halfTimeIndex).defendedNotePresent;
            if (notePresent) note = made.get(halfTimeIndex).defendedNote;
        }
        if (note == null) note = "";
        note = note.trim();
        if (!notePresent) note = "";

        // Flatten the log; the loop's evidence is the second half only.
        List<SimEvent> allEvents = new ArrayList<>();
        List<SimEvent> secondHalf = new ArrayList<>();
        double xgFor = 0, xgAgainst = 0;
        double xgForSecondHalf = 0, xgAgainstSecondHalf = 0;
        for (int i = 0; i < log.size(); i++) {
            SimStretch s = log.get(i);
            if (s == null) continue;
            xgFor += s.xgIllustrativeFor;
            xgAgainst += s.xgIllustrativeAgainst;
            // The half-time stretch (45-60) is the first second-half stretch; the
            // stretches from the half-time decision onward are the second half.
            if (halfTimeIndex >= 0 && i >= halfTimeIndex) {
                xgForSecondHalf += s.xgIllustrativeFor;
                xgAgainstSecondHalf += s.xgIllustrativeAgainst;
            }
            for (SimEvent e : s.events) {
                if (e == null) continue;
                allEvents.add(e);
                if (e.minute >= HALF_TIME_MINUTE) secondHalf.add(e);
            }
        }

        Audit audit = audit(finalState, log, made, allEvents, german);
        String observation = buildObservation(finalState, secondHalf,
                xgForSecondHalf, xgAgainstSecondHalf, german);
        String interpretation = note; // verbatim; "" when none was defended.
        String falsification = buildFalsification(note, german);
        String principle = buildPrinciple(audit, german);
        String context = buildExerciseContext(finalState, matchContext, german);

        SimDataSource source = new SimDataSource(secondHalf);
        Challenger anchored = new HalfTimeAnchorChallenger(challenger, notePresent);
        FeedbackLoop loop = null;
        if (scorer != null) {
            loop = new FeedbackLoop(new DataChecker.Adapter(), anchored, scorer,
                    source, source.events());
        }
        final String fNote = note;
        final Audit fAudit = audit;
        final List<SimEvent> fAll = allEvents;
        final List<SimEvent> fSecond = secondHalf;
        final double fXgFor = xgFor;
        final double fXgAgainst = xgAgainst;
        final String fObservation = observation;
        final String fInterpretation = interpretation;
        final String fFalsification = falsification;
        final String fPrinciple = principle;
        final boolean fNotePresent = notePresent;
        final Listener out = listener;
        final Outcome[] stage1 = new Outcome[1];

        if (loop == null) {
            // No scorer, no loop — the audit still stands, with no rubric and no record.
            Outcome o = new Outcome(id, exerciseId, finalState, fAll, fSecond,
                    fAudit.findings, fAudit.exploited, fAudit.adaptations,
                    fNotePresent, fNote, fObservation, fInterpretation, fFalsification, fPrinciple,
                    null, null, "", fXgFor, fXgAgainst,
                    readDifficulty(store), readDifficulty(store), null, counterfactuals, philosophy, sensitivities);
            if (out != null) out.onStage1(o);
            if (out != null) out.onStage2(o);
            return o;
        }

        loop.run(exerciseId, DOMAIN, observation, interpretation, falsification, principle,
                context, new FeedbackLoop.Listener() {
                    @Override
                    public void onDataAndRubric(FeedbackLoop.Result result) {
                        int before = readDifficulty(store);
                        int after = before;
                        if (result != null && result.rubric != null) {
                            after = adaptDifficulty(store,
                                    result.rubric.interpretation, result.rubric.falsification);
                        }
                        stage1[0] = new Outcome(id, exerciseId, finalState, fAll, fSecond,
                                fAudit.findings, fAudit.exploited, fAudit.adaptations,
                                fNotePresent, fNote, fObservation, fInterpretation,
                                fFalsification, fPrinciple, result, null, "",
                                fXgFor, fXgAgainst, before, after, null, counterfactuals, philosophy, sensitivities);
                        if (out != null) out.onStage1(stage1[0]);
                    }

                    @Override
                    public void onChallenge(FeedbackLoop.Result result) {
                        Outcome base = stage1[0];
                        if (base == null) return;
                        Outcome done = base.withStage2(
                                result == null ? null : result.challenge,
                                result == null ? null : result.challengeUnavailableReason);
                        if (out != null) out.onStage2(done);
                    }
                });
        return stage1[0];
    }

    // ---- Difficulty (KEY_DIFFICULTY, 1..5, default 3) ----

    /** Current difficulty: the stored value, or 3 when nothing (or nothing usable) is stored. */
    public static int readDifficulty(KeyValueStore store) {
        if (store == null) return DIFFICULTY_DEFAULT;
        try {
            int v = Integer.parseInt(store.get(KEY_DIFFICULTY, "").trim());
            return Math.max(DIFFICULTY_MIN, Math.min(DIFFICULTY_MAX, v));
        } catch (Exception e) {
            return DIFFICULTY_DEFAULT;
        }
    }

    /** Stores a difficulty, clamped to 1..5. A null store is a no-op. */
    public static void writeDifficulty(KeyValueStore store, int difficulty) {
        if (store == null) return;
        store.put(KEY_DIFFICULTY, String.valueOf(
                Math.max(DIFFICULTY_MIN, Math.min(DIFFICULTY_MAX, difficulty))));
    }

    /**
     * The adaptation rule: interpretation and falsification each &ge; 7 raises difficulty
     * by 1 (max 5); both &le; 3 lowers it by 1 (min 1); anything else holds. Writes the
     * new level when it changes and returns it. The scores are the stage-1 rubric's.
     */
    public static int adaptDifficulty(KeyValueStore store, int interpretation, int falsification) {
        int current = readDifficulty(store);
        int next = current;
        if (interpretation >= 7 && falsification >= 7) {
            next = Math.min(DIFFICULTY_MAX, current + 1);
        } else if (interpretation <= 3 && falsification <= 3) {
            next = Math.max(DIFFICULTY_MIN, current - 1);
        }
        if (next != current) writeDifficulty(store, next);
        return next;
    }

    // ---- SessionDebrief wiring (no separate path) ----

    /**
     * Closes this sim as its own one-exercise session debrief: collects the sim's rubric
     * record from storage, builds the debrief, records it in {@code portfolio.v1} and
     * stores its focus as the next session's focus — exactly
     * {@link SessionDebrief#closeSessionFromStore}. Call this OR include
     * {@link #exerciseIdFor} in the daily session's exercise list and let that session
     * close it — never both, or the sim is debriefed twice and the later close wins
     * the next-focus slot. A debrief built before stage 2 landed carries no challenge:
     * debriefs are snapshots (see SessionDebrief).
     */
    public static SessionDebrief closeStandaloneSession(KeyValueStore store, String sessionId,
                                                        String exerciseId, long sessionStartedAt,
                                                        long finishedAt) {
        List<String> ids = new ArrayList<>();
        if (exerciseId != null && !exerciseId.trim().isEmpty()) ids.add(exerciseId.trim());
        return SessionDebrief.closeSessionFromStore(store, sessionId, ids,
                sessionStartedAt, finishedAt);
    }

    /** The stored next-session focus, or null when no session has produced one yet. */
    public static SessionDebrief.NextSessionFocus nextFocus(KeyValueStore store) {
        return SessionDebrief.nextFocus(store);
    }

    // ---- The principle audit ----

    /** The audit's working totals, kept off the public Outcome. */
    static final class Audit {
        final List<PrincipleFinding> findings = new ArrayList<>();
        PrincipleFinding exploited;
        final List<String> adaptations = new ArrayList<>();
        int triggersFor;
        int triggersAgainst;
        int exposed;
        int setPiecesFor;
        int setPiecesAgainst;
    }

    static Audit audit(MatchState finalState, List<SimStretch> log, List<SimDecision> made,
                       List<SimEvent> allEvents) {
        return audit(finalState, log, made, allEvents, false);
    }

    /** As above; finding text/evidence and adaptations in German when
     *  {@code german} (german-principle). Statuses and counts never change
     *  with language, and the English wording is byte-identical. */
    static Audit audit(MatchState finalState, List<SimStretch> log, List<SimDecision> made,
                       List<SimEvent> allEvents, boolean german) {
        Audit a = new Audit();
        GameLabEngine.Model model = finalState == null ? null : finalState.model;
        for (SimStretch s : log) {
            if (s == null) continue;
            a.triggersFor += s.triggersFor;
            a.triggersAgainst += s.triggersAgainst;
            a.exposed += s.restDefenceExposed;
        }
        for (SimEvent e : allEvents) {
            if (e == null) continue;
            if (SimEvent.TYPE_SETPIECE.equals(e.type)) {
                if ("them".equals(e.team)) a.setPiecesAgainst++;
                else a.setPiecesFor++;
            }
        }
        boolean pressedHigh = finalState != null && finalState.highPressStretches > 0;
        boolean satDeep = finalState != null && finalState.deepBlockStretches > 0;
        for (SimDecision d : made) {
            if (d == null) continue;
            if (MatchSimulatorEngine.OPTION_PRESS_HIGH.equals(d.optionId)
                    || MatchSimulatorEngine.OPTION_COUNTER_PRESS.equals(d.optionId)) {
                pressedHigh = true;
            }
            if (MatchSimulatorEngine.OPTION_DROP_DEEP.equals(d.optionId)) satDeep = true;
        }

        // Opponent adaptations and match facts (bookkeeping on the final state).
        if (finalState != null) {
            if (finalState.opponentGoneLong) {
                a.adaptations.add(MatchSimulatorDebriefAuditText.adaptationGoneLong(
                        finalState.highPressStretches, german));
            }
            if (finalState.opponentPinning) {
                a.adaptations.add(MatchSimulatorDebriefAuditText.adaptationPinning(
                        finalState.deepBlockStretches, german));
            }
            if (finalState.downToTen) {
                a.adaptations.add(MatchSimulatorDebriefAuditText.adaptationDownToTen(german));
            }
            if (finalState.restDefenceAdjustments > 0) {
                a.adaptations.add(
                        MatchSimulatorDebriefAuditText.adaptationRestDefenceInstructions(
                                finalState.restDefenceAdjustments, german));
            }
        }

        if (model == null) return a;
        // Paper critiques, for the "flagged on paper, then exposed in the log" note.
        int oppIndex = -1;
        if (finalState != null && finalState.opponent != null) {
            oppIndex = GameLabEngine.indexOf(GameLabEngine.OPP_KEYS, finalState.opponent.style);
        }
        List<String[]> critiques = new ArrayList<>();
        try {
            critiques = GameLabEngine.critique(model, oppIndex);
        } catch (Exception ignored) {
            critiques = new ArrayList<>();
        }
        boolean paperCover = false;
        boolean paperCue = false;
        for (String[] c : critiques) {
            if (c == null || c.length < 2) continue;
            String title = c[1].toLowerCase(Locale.ROOT);
            if (title.contains("cover")) paperCover = true;
            if (title.contains("opponent cue")) paperCue = true;
        }

        boolean hasRestDefencePrinciple = false;
        for (String phase : GameLabEngine.PHASES) {
            List<GameLabEngine.Principle> principles = model.principles.get(phase);
            if (principles == null) continue;
            for (GameLabEngine.Principle p : principles) {
                if (p == null) continue;
                if ("press".equals(p.action) && "defend".equals(phase)) {
                    boolean hasCue = model.withTrigger("defend", "press");
                    FindingStatus status;
                    String evidence;
                    if (a.triggersFor > 0) {
                        status = FindingStatus.HELD;
                        evidence = MatchSimulatorDebriefAuditText.pressHeld(
                                p.trigger, a.triggersFor, german);
                    } else if (pressedHigh) {
                        status = FindingStatus.EXPOSED;
                        evidence = MatchSimulatorDebriefAuditText.pressExposed(
                                p.trigger, hasCue, german);
                    } else {
                        status = FindingStatus.NOT_TESTED;
                        evidence = MatchSimulatorDebriefAuditText.pressNotTested(german);
                    }
                    a.findings.add(new PrincipleFinding(phase, p.trigger, p.action,
                            principleText(p, german),
                            status, evidence, 0, a.triggersFor, paperCue && !hasCue));
                } else if ("restDefence".equals(p.action)) {
                    hasRestDefencePrinciple = true;
                    FindingStatus status;
                    String evidence;
                    if (a.exposed > 0) {
                        status = FindingStatus.EXPOSED;
                        evidence = MatchSimulatorDebriefAuditText.restDefenceExposed(
                                a.exposed,
                                finalState == null ? 0 : finalState.restDefenceAdjustments,
                                german);
                    } else if (a.triggersAgainst > 0) {
                        status = FindingStatus.HELD;
                        evidence = MatchSimulatorDebriefAuditText.restDefenceHeld(
                                a.triggersAgainst, german);
                    } else {
                        status = FindingStatus.NOT_TESTED;
                        evidence = MatchSimulatorDebriefAuditText.restDefenceNotTested(german);
                    }
                    a.findings.add(new PrincipleFinding(phase, p.trigger, p.action,
                            principleText(p, german),
                            status, evidence, a.exposed, 0, paperCover && a.exposed > 0));
                } else if ("counterPress".equals(p.action)) {
                    boolean cover = model.coverProvided();
                    FindingStatus status;
                    String evidence;
                    if (!cover && a.exposed > 0) {
                        status = FindingStatus.EXPOSED;
                        evidence = MatchSimulatorDebriefAuditText.counterPressNoCoverExposed(
                                a.exposed, german);
                    } else if (!cover) {
                        status = FindingStatus.NOT_TESTED;
                        evidence = MatchSimulatorDebriefAuditText
                                .counterPressNoCoverNotTested(german);
                    } else {
                        status = FindingStatus.HELD;
                        evidence = MatchSimulatorDebriefAuditText.counterPressCover(
                                a.exposed, german);
                    }
                    a.findings.add(new PrincipleFinding(phase, p.trigger, p.action,
                            principleText(p, german),
                            status, evidence, cover ? 0 : a.exposed, a.triggersFor,
                            paperCover && !cover));
                } else if ("dropBlock".equals(p.action) && "defend".equals(phase)) {
                    FindingStatus status;
                    String evidence;
                    if (satDeep && finalState != null && finalState.opponentPinning) {
                        status = FindingStatus.EXPOSED;
                        evidence = MatchSimulatorDebriefAuditText.dropBlockExposed(
                                finalState.deepBlockStretches, german);
                    } else if (satDeep) {
                        status = FindingStatus.HELD;
                        evidence = MatchSimulatorDebriefAuditText.dropBlockHeld(
                                finalState.deepBlockStretches, german);
                    } else {
                        status = FindingStatus.NOT_TESTED;
                        evidence = MatchSimulatorDebriefAuditText.dropBlockNotTested(german);
                    }
                    a.findings.add(new PrincipleFinding(phase, p.trigger, p.action,
                            principleText(p, german),
                            status, evidence, 0, 0, false));
                } else {
                    // Any other principle: the log has no direct test for it. Say so.
                    a.findings.add(new PrincipleFinding(phase, p.trigger, p.action,
                            principleText(p, german), FindingStatus.NOT_TESTED,
                            MatchSimulatorDebriefAuditText.otherNotTested(german),
                            0, 0, false));
                }
            }
        }
        // The missing cover: a model that presses or counter-presses with no cover
        // at all (no rest-defence principle and no cover role) has no principle to
        // judge — but the log still exposes it. GameLab's paper critique says the
        // same thing ("Pressing with no declared cover"); when the log agrees, the
        // absence itself is the exposed finding. Only when no rest-defence
        // principle exists, so a model that states one is judged on that principle.
        if (!hasRestDefencePrinciple
                && (model.has("defend", "press") || model.anyHas("counterPress"))) {
            boolean cover = model.coverProvided();
            FindingStatus status;
            String evidence;
            if (!cover && a.exposed > 0) {
                status = FindingStatus.EXPOSED;
                evidence = MatchSimulatorDebriefAuditText.missingCoverExposed(
                        a.exposed, german);
            } else if (!cover) {
                status = FindingStatus.NOT_TESTED;
                evidence = MatchSimulatorDebriefAuditText.missingCoverNotTested(german);
            } else if (a.exposed > 0) {
                status = FindingStatus.EXPOSED;
                evidence = MatchSimulatorDebriefAuditText.coverRoleExposed(
                        a.exposed, german);
            } else if (a.triggersAgainst > 0) {
                status = FindingStatus.HELD;
                evidence = MatchSimulatorDebriefAuditText.coverRoleHeld(
                        a.triggersAgainst, german);
            } else {
                status = FindingStatus.NOT_TESTED;
                evidence = MatchSimulatorDebriefAuditText.coverRoleNotTested(german);
            }
            a.findings.add(new PrincipleFinding("defend", "", "restDefence",
                    MatchSimulatorDebriefAuditText.missingCoverText(german),
                    status, evidence,
                    status == FindingStatus.EXPOSED ? a.exposed : 0, 0,
                    paperCover && a.exposed > 0));
        }
        // Set pieces: the model has no set-piece routine (Lane 1 weaves them in as
        // improvised events), so no principle is judged on them — only counted.
        if (a.setPiecesFor + a.setPiecesAgainst > 0) {
            a.findings.add(new PrincipleFinding("attack", "", "setpiece",
                    MatchSimulatorDebriefAuditText.setPiecesText(german),
                    FindingStatus.NOT_TESTED,
                    MatchSimulatorDebriefAuditText.setPiecesEvidence(
                            a.setPiecesFor, a.setPiecesAgainst, german),
                    0, 0, false));
        }
        // The opponent exploited the exposed principle with the most exposure.
        PrincipleFinding worst = null;
        for (PrincipleFinding f : a.findings) {
            if (f.status != FindingStatus.EXPOSED) continue;
            if (worst == null || f.exposureCount > worst.exposureCount) worst = f;
        }
        a.exploited = worst;
        return a;
    }

    /** The finding's principle sentence: {@code p.text()} in English
     *  (byte-identical), the GameLabCopy German twin in German mode. */
    private static String principleText(GameLabEngine.Principle p, boolean german) {
        return german ? GameLabCopy.principleText(p, true) : p.text();
    }

    // ---- The four loop texts (MatchSimulatorDebriefText) ----

    static String buildObservation(MatchState finalState, List<SimEvent> secondHalf,
                                   double xgFor, double xgAgainst) {
        return MatchSimulatorDebriefText.buildObservation(finalState, secondHalf, xgFor, xgAgainst);
    }

    static String buildObservation(MatchState finalState, List<SimEvent> secondHalf,
                                   double xgFor, double xgAgainst, boolean german) {
        return MatchSimulatorDebriefText.buildObservation(
                finalState, secondHalf, xgFor, xgAgainst, german);
    }

    static String buildFalsification(String defendedNote) {
        return MatchSimulatorDebriefText.buildFalsification(defendedNote);
    }

    static String buildFalsification(String defendedNote, boolean german) {
        return MatchSimulatorDebriefText.buildFalsification(defendedNote, german);
    }

    static String buildPrinciple(Audit audit) {
        return MatchSimulatorDebriefText.buildPrinciple(audit);
    }

    static String buildPrinciple(Audit audit, boolean german) {
        return MatchSimulatorDebriefText.buildPrinciple(audit, german);
    }

    static String buildExerciseContext(MatchState finalState, String matchContext) {
        return MatchSimulatorDebriefText.buildExerciseContext(finalState, matchContext);
    }

    static String buildExerciseContext(MatchState finalState, String matchContext,
                                       boolean german) {
        return MatchSimulatorDebriefText.buildExerciseContext(finalState, matchContext, german);
    }

    /**
     * The first third named in a text, mirroring {@code FeedbackDataCheck}'s zone words
     * (defensive third / defensive / own third; midfield / middle third / middle;
     * final third / attacking third / attacking / final), or -1 when none is named.
     * The view washes that third gold on the claimed-vs-actual pitch.
     */
    public static int claimedZone(String text) {
        String low = text == null ? "" : text.toLowerCase(Locale.ROOT);
        String[][] words = {
                {"defensive third", "defensive", "own third"},
                {"midfield", "middle third", "middle"},
                {"final third", "attacking third", "attacking", "final"},
        };
        int bestZone = -1, bestAt = Integer.MAX_VALUE;
        for (int zone = 0; zone < words.length; zone++) {
            for (String w : words[zone]) {
                int at = low.indexOf(w);
                if (at >= 0 && at < bestAt) {
                    bestAt = at;
                    bestZone = zone;
                }
            }
        }
        return bestZone;
    }

    // ---- What improved / what to work on (for the view) ----

    /** One short line per domain that improved by &ge; 1 point vs the previous debrief. */
    public static List<String> improvedLines(SessionDebrief debrief, SessionDebrief previous) {
        return improvedLines(debrief, previous, false);
    }

    /** German twin (german-principle): same domains, same deltas. */
    public static List<String> improvedLines(SessionDebrief debrief, SessionDebrief previous,
                                             boolean german) {
        List<String> out = new ArrayList<>();
        if (debrief == null) return out;
        double[] delta = debrief.deltaVs(previous);
        if (delta == null) return out;
        for (int i = 0; i < SessionDebrief.DOMAINS.length; i++) {
            if (delta[i] >= SessionDebrief.CHANGE_THRESHOLD) {
                out.add(SessionDebrief.labelFor(i, german) + " +"
                        + (int) Math.round(delta[i])
                        + (german ? " gegenüber der letzten Session"
                                : " vs last session"));
            }
        }
        return out;
    }

    /** One short line per focus domain: the weakest domains and their exercise types. */
    public static List<String> workOnLines(SessionDebrief debrief) {
        return workOnLines(debrief, false);
    }

    /** German twin (german-principle): the focus lines already carry a German
     *  form; the exercise-type names themselves stay as authored. */
    public static List<String> workOnLines(SessionDebrief debrief, boolean german) {
        List<String> out = new ArrayList<>();
        if (debrief == null || debrief.focus == null) return out;
        for (String line : debrief.focus.lines(debrief, german)) out.add(line);
        for (String type : debrief.focus.exerciseTypes) {
            out.add((german ? "Als Nächstes: " : "Next: ") + type);
        }
        return out;
    }

    // ---- Challenger decorator: the half-time anchor ----

    /**
     * The rubric's test markers (FeedbackRubric's list, kept here so the falsification
     * extractor and the scorer agree on what counts as a stated test).
     */
    static final class FeedbackRubricTestMarkers {
        static final String[] MARKERS = {
                "if ", "would", "unless", "wrong if", "check", "look for", "watch for", "count",
                "would show", "would expect", "test",
                // German twins, mirroring FeedbackRubric's TEST_MARKERS, so a
                // German defended note's stated test is quoted the same way.
                "wenn ", "würde", "falsch, wenn", "prüfe", "achte auf", "zähle", "widerleg"
        };
    }

    /**
     * Replaces only the anchor with {@link #ANCHOR_HALF_TIME} when a defended note
     * exists, and passes everything else through untouched — the answer verbatim, the
     * exercise context, the data lines, the callback. Without a defended note the
     * request passes through unchanged (the loop's own anchor, the empty answer Coach K
     * will report unavailable for). A null inner challenger reports unavailable.
     */
    static final class HalfTimeAnchorChallenger implements Challenger {
        private final Challenger inner;
        private final boolean defended;

        HalfTimeAnchorChallenger(Challenger inner, boolean defended) {
            this.inner = inner;
            this.defended = defended;
        }

        @Override
        public void request(String answer, String exerciseContext,
                            List<String> dataLines, Callback cb) {
            request(answer, "", exerciseContext, dataLines, cb);
        }

        @Override
        public void request(String answer, String anchor, String exerciseContext,
                            List<String> dataLines, Callback cb) {
            if (cb == null) return;
            if (inner == null) {
                cb.onUnavailable(CoachKChallenge.UNAVAILABLE);
                return;
            }
            inner.request(answer, defended ? ANCHOR_HALF_TIME : anchor,
                    exerciseContext, dataLines, cb);
        }
    }
}
