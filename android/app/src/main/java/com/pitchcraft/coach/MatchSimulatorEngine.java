package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The match simulator engine (Lane 1, Engine, 2026-12-03).
 *
 * <p>A TRAINING MODEL, not a prediction. It never outputs win probabilities and never claims
 * to predict real results. Every number that looks like expected goals is an
 * <b>illustrative training number</b> — named {@code xgIllustrative*} in code and labelled
 * "illustrative" wherever it is shown. What the engine does is simpler and more honest:
 * it plays the coach's {@link GameLabEngine.Model} through a 90-minute script and shows,
 * stretch by stretch, which situations the model answers and which it leaves exposed.
 * The user's model decides, not dice: a principle present in the model answers the
 * matching situation; a missing principle exposes it.
 *
 * <p>The engine CHALLENGES. A model with no rest defence and a high press gets exposed.
 * A model with one build-up idea gets found out after the opponent's adjustment. The
 * opponent adapts: press high all game and they start going long over the top; sit deep
 * and they pin you in. Difficulty 1..5 scales how fast the opponent adapts and how sharp
 * the events are. Nothing here flatters the model.
 *
 * <p>Chance realism (Lane S1, 12 Dec 2026): shot xG is drawn from the empirical
 * distribution in {@link SimCalibration} (its SAMPLE_MATCHES / SAMPLE_SHOTS
 * StatsBomb tournament sample, stated in-product), a goal is
 * scored with probability equal to the shot's xG, and each stretch also carries
 * baseline chances at calibrated rates shaped by game state, minute/fatigue,
 * momentum, set-piece share and penalties. The model's own answers and exposures
 * remain training modifiers on top of those rates — labelled as such in the model
 * notes, never as measured effects.
 *
 * <p>Deterministic and seedable: the same {@link MatchSetup} seed and the same decisions
 * always produce the same stretches (one {@link Random} per stretch, seeded from the
 * setup seed, the minute and the chosen option).
 *
 * <p>Pure Java, no Android imports. Implemented, not compiled or run — no Java/Android
 * toolchain is available in this environment (see MANIFEST.md).
 */
public final class MatchSimulatorEngine {

    // ---- Option vocabulary (SimOption ids; the engine resolves decisions by these) ----

    /** Press high on the model's trigger. */
    public static final String OPTION_PRESS_HIGH = "press-high";
    /** Counter-press immediately after losing the ball. */
    public static final String OPTION_COUNTER_PRESS = "counter-press";
    /** Drop into a deep block. */
    public static final String OPTION_DROP_DEEP = "drop-deep";
    /** Keep the ball, lower the tempo. */
    public static final String OPTION_HOLD_POSSESSION = "hold-possession";
    /** Play through the lines from the back. */
    public static final String OPTION_PLAY_THROUGH = "play-through";
    /** Go long to a target, bypassing the press. */
    public static final String OPTION_GO_LONG = "go-long";
    /** Switch play / overload the far side. */
    public static final String OPTION_SWITCH_PLAY = "switch-play";
    /** Keep the current shape and approach. */
    public static final String OPTION_KEEP_SHAPE = "keep-shape";
    /** In-match instruction: add rest defence (does not rewrite the model). */
    public static final String OPTION_ADD_REST_DEFENCE = "add-rest-defence";
    /** Use a substitution for fresh legs (max 5 per match). */
    public static final String OPTION_SUB_FRESH_LEGS = "sub-fresh-legs";
    /** Red-card moment: pull the intensity back. */
    public static final String OPTION_PULL_BACK = "pull-back";
    /** Red-card moment: keep the intensity up (risks a card when tired). */
    public static final String OPTION_KEEP_INTENSITY = "keep-intensity";
    /** Final stretch, chasing: push for a goal. */
    public static final String OPTION_PUSH_FOR_GOAL = "push-for-goal";
    /** Final stretch, protecting: protect the lead. */
    public static final String OPTION_PROTECT_LEAD = "protect-lead";

    // ---- Moment ids ----

    public static final String MOMENT_KICK_OFF = "kick-off";
    public static final String MOMENT_ADJUSTMENT_15 = "adjustment-15";
    public static final String MOMENT_HALF_TIME = "half-time";
    public static final String MOMENT_RED_CARD_60 = "red-card-60";
    public static final String MOMENT_FINAL_75 = "final-75";

    /** Stretches: kick-off 0-15, adjustment 15-45, half-time 45-60, red card 60-75, final 75-90. */
    static int stretchEndMinute(int minute) {
        if (minute <= 0) return 15;
        if (minute <= 15) return 45;
        if (minute <= 45) return 60;
        if (minute <= 60) return 75;
        if (minute <= 75) return 90;
        return Math.min(90, minute + 15);
    }

    /** Stretches of pressing before the opponent adapts: difficulty 1 adapts after 3, 5 after 1. */
    static int adaptAfterStretches(int difficulty) {
        return Math.max(1, 4 - Math.max(1, Math.min(5, difficulty)));
    }

    // ---- Opponent provider (Lane 2 owns the data; this is the seam) ----

    /** Resolves an opponent id to a profile. Lane 2 registers the real provider. */
    public interface OpponentProvider {
        OpponentProfile forId(String opponentId);
    }

    private static volatile OpponentProvider provider = new DefaultOpponentProvider();

    /** Lane 2 calls this once with the real provider; until then the built-in fallback runs. */
    public static void setOpponentProvider(OpponentProvider p) {
        if (p != null) provider = p;
    }

    public static OpponentProvider getOpponentProvider() {
        return provider;
    }

    /**
     * Built-in fallback: maps the four opponent keys already in {@link GameLabEngine} to
     * minimal profiles. The source is named on the profile — these are training opponents
     * from the user's own game model, not real teams, and no real-team data is invented.
     */
    static final class DefaultOpponentProvider implements OpponentProvider {
        @Override
        public OpponentProfile forId(String opponentId) {
            String id = opponentId == null ? "" : opponentId;
            int idx = GameLabEngine.indexOf(GameLabEngine.OPP_KEYS, id);
            if (idx < 0) idx = 0;
            return new OpponentProfile(
                    GameLabEngine.OPP_KEYS[idx],
                    GameLabEngine.OPP_NAMES[idx],
                    "4-4-2",
                    GameLabEngine.OPP_KEYS[idx],
                    "GameLabEngine OPP_* (training model)",
                    "Built-in training opponent from the Game Model model, not a real team. "
                            + "Lane 2 replaces this with sourced opponent profiles.",
                    GameLabEngine.OPP_LINE[idx],
                    GameLabEngine.OPP_WEAKNESS[idx],
                    new String[]{GameLabEngine.OPP_NAMES[idx]});
        }
    }

    /** The fallback profile for an id, for Lane 2 to compare against. */
    public static OpponentProfile defaultProfile(String opponentId) {
        return new DefaultOpponentProvider().forId(opponentId);
    }

    // ---- Moment script ----

    /**
     * The decision script for a match: kick-off shape, the opponent's first adjustment
     * (~15'), half-time (45', defended adjustment required), a red-card moment (~60',
     * only when the model relies on intensity or the game state is trailing) and the
     * final stretch (75', chasing a goal or protecting a lead). Set pieces are not
     * moments — they are woven in as events inside stretches.
     */
    public List<SimMoment> moments(MatchSetup setup) {
        if (setup == null) throw new IllegalArgumentException("setup must not be null");
        OpponentProfile opp = provider.forId(setup.opponentId);
        GameLabEngine.Model m = setup.model;
        List<SimMoment> out = new ArrayList<>();

        boolean pressWithTrigger = m.withTrigger("defend", "press");
        String pressDetail = pressWithTrigger
                ? "Your press has a trigger — the front line jumps on the cue your model names."
                : "Your model presses but names no opponent cue, so the press starts late or in pieces.";
        out.add(new SimMoment(MOMENT_KICK_OFF, 0, SimMoment.KIND_KICK_OFF,
                "Kick-off — how do we start?",
                "Against " + opp.name + " (" + opp.formation + "). Your shape is "
                        + m.formation.get("buildUp") + ". Pick the approach the first 15 minutes run on.",
                options(
                        new SimOption(OPTION_PRESS_HIGH, "Press high", pressDetail),
                        new SimOption(OPTION_KEEP_SHAPE, "Start in our shape", "Play the model as written, no extra instruction."),
                        new SimOption(OPTION_DROP_DEEP, "Sit deep", "Let them have the ball in front of us and stay compact."),
                        new SimOption(OPTION_HOLD_POSSESSION, "Keep the ball", "Slow the game down and make them chase it."))));

        String adjSituation = adjustmentSituation(opp, m);
        out.add(new SimMoment(MOMENT_ADJUSTMENT_15, 15, SimMoment.KIND_ADJUSTMENT,
                "Minute 15 — their first adjustment",
                adjSituation,
                adjustmentOptions(opp, m)));

        out.add(new SimMoment(MOMENT_HALF_TIME, 45, SimMoment.KIND_HALF_TIME,
                "Half-time — defend your adjustment",
                "Half-time. The score is whatever the first half made it. Change something and "
                        + "defend it in your own words — a change without a reason does not count.",
                options(
                        new SimOption(OPTION_ADD_REST_DEFENCE, "Add rest defence", "Keep players behind the ball when we attack — an in-match instruction, not a model change."),
                        new SimOption(OPTION_SUB_FRESH_LEGS, "Fresh legs", "Use a substitution to bring the intensity back."),
                        new SimOption(OPTION_SWITCH_PLAY, "Switch play more", "Move them side to side instead of through them."),
                        new SimOption(OPTION_KEEP_SHAPE, "Change nothing", "Trust the model as written for the second half."))));

        boolean redCardMoment = m.has("defend", "press") || m.anyHas("counterPress")
                || MatchSetup.GAME_STATE_TRAILING.equals(setup.gameState);
        if (redCardMoment) {
            out.add(new SimMoment(MOMENT_RED_CARD_60, 60, SimMoment.KIND_RED_CARD,
                    "Minute 60 — the intensity question",
                    "An hour in, the distances between your lines are growing and the tackles are "
                            + "getting later. The model asks for intensity your legs may not have left. "
                            + "Keep it up and a card is coming; pull back and you give them room.",
                    options(
                            new SimOption(OPTION_KEEP_INTENSITY, "Keep the intensity", "Press and counter-press as the model says, tired legs or not."),
                            new SimOption(OPTION_PULL_BACK, "Pull back", "Drop five metres, press only on the clear trigger."),
                            new SimOption(OPTION_SUB_FRESH_LEGS, "Fresh legs", "Use a substitution to keep the intensity honest."))));
        }

        boolean chasing = MatchSetup.GAME_STATE_TRAILING.equals(setup.gameState);
        boolean protecting = MatchSetup.GAME_STATE_LEADING.equals(setup.gameState);
        if (chasing) {
            out.add(new SimMoment(MOMENT_FINAL_75, 75, SimMoment.KIND_CHASE,
                    "Minute 75 — chasing a goal",
                    "Fifteen minutes left and we are behind. They are sitting in and waiting for "
                            + "the mistake. What does the model do now?",
                    options(
                            new SimOption(OPTION_PUSH_FOR_GOAL, "Push for the goal", "Commit players forward and take the risk behind us."),
                            new SimOption(OPTION_GO_LONG, "Go long", "Bypass their block and fight for the second ball."),
                            new SimOption(OPTION_SWITCH_PLAY, "Switch play", "Stretch their block side to side until a gap opens."),
                            new SimOption(OPTION_KEEP_SHAPE, "Stay patient", "Keep playing the model — no panic, no gamble."))));
        } else if (protecting) {
            out.add(new SimMoment(MOMENT_FINAL_75, 75, SimMoment.KIND_PROTECT,
                    "Minute 75 — protecting a lead",
                    "Fifteen minutes left and we are ahead. They are pushing players forward and "
                            + "chasing the equaliser. Does the model change with the game state?",
                    options(
                            new SimOption(OPTION_PROTECT_LEAD, "Protect the lead", "Drop deeper, keep the ball, take the risk out of it."),
                            new SimOption(OPTION_HOLD_POSSESSION, "Keep the ball", "Make them chase — the ball is the safest place."),
                            new SimOption(OPTION_DROP_DEEP, "Sit deep", "Two compact lines and no space in behind."),
                            new SimOption(OPTION_KEEP_SHAPE, "Play as before", "Same model at 1-0 as at 0-0."))));
        } else {
            out.add(new SimMoment(MOMENT_FINAL_75, 75, SimMoment.KIND_CHASE,
                    "Minute 75 — level, fifteen to play",
                    "Level with fifteen minutes left. They are pushing for a winner and so are we. "
                            + "What does the model do now?",
                    options(
                            new SimOption(OPTION_PUSH_FOR_GOAL, "Push for the winner", "Commit players forward and take the risk behind us."),
                            new SimOption(OPTION_SWITCH_PLAY, "Switch play", "Stretch them side to side until a gap opens."),
                            new SimOption(OPTION_HOLD_POSSESSION, "Control it", "Keep the ball and pick the moment."),
                            new SimOption(OPTION_KEEP_SHAPE, "Stay patient", "Keep playing the model — no panic, no gamble."))));
        }
        return out;
    }

    private static String adjustmentSituation(OpponentProfile opp, GameLabEngine.Model m) {
        switch (opp.style) {
            case "highPress":
                return "Their front three have pushed up and are marking your centre-backs and pivot. "
                        + "Your keeper has the ball and no free player in front of him. "
                        + (m.hasOn("buildUp", "playThrough", "goalKick", "keeperHolds")
                        || m.hasOn("buildUp", "longBall", "goalKick", "keeperHolds")
                        ? "Your build-up names a way out — use it."
                        : "Nothing in your build-up says how the ball leaves the first line. They know it.");
            case "lowBlock":
                return "They have dropped into two compact lines and left the wide areas open. "
                        + "You have the ball in their half and all the time in the world — and no space. "
                        + (m.has("attack", "switchPlay") || m.has("attack", "overload")
                        ? "Your attack names a way to move them — use it."
                        : "Nothing in your attack moves them sideways. They will not break shape on their own.");
            case "counter":
                return "They are letting you have the ball and waiting for the loss. Their fastest "
                        + "player is standing on your last defender's shoulder. "
                        + (m.coverProvided()
                        ? "Your model keeps cover behind the ball — that is what stops this becoming a goal."
                        : "Nothing in your model keeps players back. The first loss could be a break.");
            default:
                return "They are circulating the ball slowly and waiting for you to move out of shape. "
                        + "You do not have the ball most of the time. "
                        + (m.withTrigger("defend", "press") || m.has("defend", "dropBlock")
                        ? "Your defence names when to go and when to hold — use it."
                        : "Your press has no trigger, so it is random chasing that opens passing lanes.");
        }
    }

    private static List<SimOption> adjustmentOptions(OpponentProfile opp, GameLabEngine.Model m) {
        switch (opp.style) {
            case "highPress":
                return options(
                        new SimOption(OPTION_PLAY_THROUGH, "Play through", "Use the keeper and the pivot to beat the first line."),
                        new SimOption(OPTION_GO_LONG, "Go long", "Bypass the press and fight for the second ball."),
                        new SimOption(OPTION_KEEP_SHAPE, "Keep playing out", "No change — trust the build-up as written."));
            case "lowBlock":
                return options(
                        new SimOption(OPTION_SWITCH_PLAY, "Switch play", "Move the ball side to side and stretch their lines."),
                        new SimOption(OPTION_HOLD_POSSESSION, "Be patient", "Keep the ball and wait for the gap instead of forcing it."),
                        new SimOption(OPTION_KEEP_SHAPE, "Keep playing through", "No change — trust the attack as written."));
            case "counter":
                return options(
                        new SimOption(OPTION_ADD_REST_DEFENCE, "Add rest defence", "Keep players behind the ball when we attack."),
                        new SimOption(OPTION_COUNTER_PRESS, "Counter-press", "Win it back in five seconds or drop — no chasing."),
                        new SimOption(OPTION_KEEP_SHAPE, "Keep attacking", "No change — trust the attack as written."));
            default:
                return options(
                        new SimOption(OPTION_PRESS_HIGH, "Press on the trigger", "Jump only on the cue the model names."),
                        new SimOption(OPTION_DROP_DEEP, "Drop into a block", "Let them circulate in front of us and stay compact."),
                        new SimOption(OPTION_KEEP_SHAPE, "Keep pressing", "No change — trust the defence as written."));
        }
    }

    private static List<SimOption> options(SimOption... opts) {
        List<SimOption> out = new ArrayList<>();
        for (SimOption o : opts) out.add(o);
        return out;
    }

    // ---- Initial state ----

    /** Kick-off state for a setup. */
    public MatchState initial(MatchSetup setup) {
        if (setup == null) throw new IllegalArgumentException("setup must not be null");
        return MatchState.kickOff(setup, provider.forId(setup.opponentId));
    }

    /** Kick-off state for a setup at an explicit difficulty (1..5, clamped). */
    public MatchState initial(MatchSetup setup, int difficulty) {
        MatchState s = initial(setup);
        s.difficulty = Math.max(1, Math.min(5, difficulty));
        return s;
    }

    // ---- Resolution ----

    /**
     * Plays one stretch from {@code state} under {@code decision} and returns it.
     *
     * <p>The model decides, not dice: every event in the stretch is traced to a principle
     * the model has (or does not have). The seeded {@link Random} only places events and
     * varies their sharpness — it never invents an answer the model lacks, and it never
     * saves a model that has none.
     *
     * @param state the state the stretch starts from; never mutated, the result carries the next state
     * @param decision the coach's decision at the moment that opens this stretch
     */
    public SimStretch resolve(MatchState state, SimDecision decision) {
        if (state == null) throw new IllegalArgumentException("state must not be null");
        if (decision == null) throw new IllegalArgumentException("decision must not be null");
        return resolve(state, decision, seedFor(state, decision.optionId));
    }

    /** The live-match RNG seed for a stretch: setup seed, minute and chosen option. */
    static long seedFor(MatchState state, String optionId) {
        return state.seed * 31L + state.minute * 7919L
                + (optionId == null ? 0 : optionId.hashCode());
    }

    /**
     * Counterfactual seam (premium20 lane A, 27 Dec 2026): resolve with an explicit
     * RNG seed so {@link SimCounterfactual} can replay every offered option from the
     * same pre-decision state under common random numbers. Package-private on
     * purpose — the live match always goes through {@link #resolve(MatchState,
     * SimDecision)} and its seed above, unchanged.
     */
    SimStretch resolve(MatchState state, SimDecision decision, long rngSeed) {
        return resolve(state, decision, rngSeed, 1.0, 1.0);
    }

    /**
     * Sensitivity seam (calibration/sensitivity lane, 27 Dec 2026): resolve with
     * the calibrated chance-creation rate scaled by {@code volumeScale} and every
     * sampled shot quality scaled by {@code qualityScale}, so
     * {@link SimSensitivity} can ask whether a counterfactual grade survives the
     * calibration sample's own uncertainty. Only the calibrated parts move: the
     * baseline chance rate, the penalty rate and shot xG. Model-answer counts
     * (triggers, exposures, model chances) are training modifiers and are not
     * scaled — perturbing them would test an invented number, not the sample.
     * Scales of 1.0 reproduce the live resolve exactly (pinned by test).
     * Package-private: the live match never runs perturbed.
     */
    SimStretch resolve(MatchState state, SimDecision decision, long rngSeed,
                       double volumeScale, double qualityScale) {
        if (state == null) throw new IllegalArgumentException("state must not be null");
        if (decision == null) throw new IllegalArgumentException("decision must not be null");
        double volume = clampScale(volumeScale);
        double quality = clampScale(qualityScale);
        MatchState next = state.copy();
        String optionId = decision.optionId;
        int startMinute = state.minute;
        int endMinute = stretchEndMinute(startMinute);
        Random rng = new Random(rngSeed);
        GameLabEngine.Model m = state.model;

        boolean halfTime = MOMENT_HALF_TIME.equals(decision.momentId);
        boolean defendedNotePresent = decision.hasDefendedNote();
        boolean isPress = OPTION_PRESS_HIGH.equals(optionId) || OPTION_COUNTER_PRESS.equals(optionId);
        boolean isCounterPress = OPTION_COUNTER_PRESS.equals(optionId);
        boolean isDeep = OPTION_DROP_DEEP.equals(optionId) || OPTION_PROTECT_LEAD.equals(optionId);
        boolean isHold = OPTION_HOLD_POSSESSION.equals(optionId);
        boolean isSub = OPTION_SUB_FRESH_LEGS.equals(optionId);
        boolean isRestDefenceAdjustment = OPTION_ADD_REST_DEFENCE.equals(optionId);
        boolean isPush = OPTION_PUSH_FOR_GOAL.equals(optionId);

        // --- Opponent adaptation: they learn what we keep doing. ---
        if (isPress) next.highPressStretches++;
        if (isDeep) next.deepBlockStretches++;
        int adaptAfter = adaptAfterStretches(next.difficulty);
        if (next.highPressStretches >= adaptAfter) next.opponentGoneLong = true;
        if (next.deepBlockStretches >= adaptAfter) next.opponentPinning = true;
        if (isRestDefenceAdjustment) next.restDefenceAdjustments++;

        // --- What the model answers. ---
        boolean restCovered = m.coverProvided();
        boolean pressWithTrigger = m.withTrigger("defend", "press");
        boolean hasCounterPress = m.has("transDef", "counterPress");
        boolean buildUpThrough = m.hasOn("buildUp", "playThrough", "goalKick", "keeperHolds");
        boolean buildUpLong = m.hasOn("buildUp", "longBall", "goalKick", "keeperHolds");
        boolean buildUpAnswered = buildUpThrough || buildUpLong;
        boolean singleBuildUp = m.principles.get("buildUp").size() == 1 && buildUpAnswered;
        boolean hasSwitch = m.has("attack", "switchPlay") || m.has("attack", "overload");
        boolean hasHold = m.has("attack", "holdPossession") || m.has("transAtt", "holdPossession");
        boolean hasDirectCounter = m.has("transAtt", "directCounter");
        boolean wideAttack = m.hasRole("widePlayer", "attack")
                || GameLabEngine.widthOf(m.formation.get("attack")) >= 0.7;
        boolean lowBlockOpp = "lowBlock".equals(next.opponent.style);
        boolean counterOpp = "counter".equals(next.opponent.style);
        boolean highPressOpp = "highPress".equals(next.opponent.style);

        // --- Substitution: fresh legs lower fatigue, if any subs are left. ---
        boolean subUsed = false;
        List<SimEvent> events = new ArrayList<>();
        if (isSub) {
            if (next.subsUsed < 5) {
                next.subsUsed++;
                next.fatigueFor = Math.max(0, next.fatigueFor - 15);
                subUsed = true;
                events.add(new SimEvent(halfTime ? 46 : startMinute + 1, SimEvent.TYPE_SUB, "us",
                        "Substitution — fresh legs on, tired legs off.", 55, 30));
            }
        }

        // --- Red card: intensity with tired legs at the 60' moment. ---
        boolean redCard = false;
        if (MOMENT_RED_CARD_60.equals(decision.momentId)
                && OPTION_KEEP_INTENSITY.equals(optionId)
                && next.fatigueFor >= 60 && !next.downToTen) {
            next.downToTen = true;
            redCard = true;
            events.add(new SimEvent(63, SimEvent.TYPE_CARD, "us",
                    "Second yellow — a late tackle from tired legs. Down to ten men.", 40, 30));
        }
        if (MOMENT_RED_CARD_60.equals(decision.momentId)
                && OPTION_PULL_BACK.equals(optionId)) {
            events.add(new SimEvent(62, SimEvent.TYPE_TRIGGER, "us",
                    "Pulled back five metres — the press now waits for the clear trigger.", 45, 30));
        }

        // --- Triggers won: only a press with a cue wins the ball; chasing without one does not. ---
        int triggersFor = 0;
        int triggersAgainst = 0;
        if (isPress && pressWithTrigger) triggersFor = 2 + rng.nextInt(2);
        else if (isPress) triggersFor = rng.nextInt(2); // 0 or 1: chasing without a cue
        if (isCounterPress && hasCounterPress) triggersFor += 1 + rng.nextInt(2);
        if (isCounterPress && !hasCounterPress) triggersFor += 0; // no principle, no counter-press
        if (highPressOpp && !buildUpAnswered) triggersAgainst = 1 + rng.nextInt(2);
        if (counterOpp && isPush) triggersAgainst += 1;

        // --- Exposure: the opponent gets in behind our cover. ---
        int exposure = 0;
        if (next.opponentGoneLong && !restCovered) {
            // They keep going long, and the more we keep pressing, the more space opens
            // behind us: exposure grows with every further press stretch, capped at 4.
            int longBallExposure = 1 + Math.min(3, next.highPressStretches - adaptAfter + 1);
            exposure += longBallExposure;
            if (next.difficulty >= 4) exposure += 1;
        }
        if (counterOpp && !restCovered && (isPush || OPTION_PLAY_THROUGH.equals(optionId)
                || OPTION_SWITCH_PLAY.equals(optionId))) exposure += 1;
        if (isPress && !restCovered) exposure += 1;
        if (isCounterPress && hasCounterPress && !restCovered) exposure += 1;
        if (next.downToTen) exposure += 1;
        if (isRestDefenceAdjustment) exposure = Math.max(0, exposure - 1); // in-match instruction helps once
        int restDefenceExposed = exposure;

        // --- Chances. A chance for us exists when the model answers the situation. ---
        int chancesFor = 0;
        int chancesAgainst = 0;
        if (lowBlockOpp && hasSwitch && wideAttack) chancesFor += 2;
        else if (lowBlockOpp && hasSwitch) chancesFor += 1;
        if (highPressOpp && buildUpAnswered) chancesFor += 2;
        if (triggersFor >= 2) chancesFor += 1;
        if (hasDirectCounter && triggersFor >= 1) chancesFor += 1;
        if (isPush) chancesFor += 1;
        if (isHold && hasHold) chancesFor += 0; // keeping the ball creates control, not chances
        if (next.downToTen) chancesFor = Math.max(0, chancesFor - 1);
        if (next.opponentPinning) chancesAgainst += 1 + rng.nextInt(2);
        chancesAgainst += exposure; // every exposure is a chance against
        if (counterOpp && !restCovered && isPush) chancesAgainst += 1;
        if (next.downToTen) chancesAgainst += 1;

        // --- Baseline chances at calibrated rates (Lane S1). The model-driven chances
        // above are part of the match total, so the baseline carries only the remaining
        // share of the calibrated level-state rate; game state, minute shape and
        // momentum then move it the way the sample moves. ---
        int stretchLength = Math.max(1, endMinute - startMinute);
        int midMinute = (startMinute + endMinute) / 2;
        double baseLambda = SimCalibration.LEVEL_NON_PENALTY_SHOTS_PER_TEAM_90
                * stretchLength / 90.0 * SimCalibration.minuteVolume(midMinute)
                * BASELINE_SHARE * volume;
        int diffFor = state.goalsFor - state.goalsAgainst;
        int baselineFor = SimCalibration.poisson(rng, baseLambda
                * SimCalibration.gameStateVolume(diffFor)
                * (1.0 + 0.03 * next.momentum)
                * (next.downToTen ? SimCalibration.ASSUMED_TEN_MEN_VOLUME : 1.0));
        int baselineAgainst = SimCalibration.poisson(rng, baseLambda
                * SimCalibration.gameStateVolume(-diffFor)
                * (1.0 - 0.03 * next.momentum)
                * (next.downToTen ? SimCalibration.ASSUMED_VS_TEN_VOLUME : 1.0));
        // Chance-quality training modifiers: a model that answers creates better
        // chances; tired legs concede better ones; difficulty sharpens theirs.
        double qualityFor = (buildUpAnswered || hasSwitch ? 1.10 : 1.0)
                * fatigueQuality(next.fatigueAgainst) * quality;
        double qualityAgainst = (1.0 + 0.03 * (next.difficulty - 3))
                * fatigueQuality(next.fatigueFor) * quality;

        // --- Place the events across the stretch, in minute order. ---
        double xgFor = 0.0;
        double xgAgainst = 0.0;
        int goalsFor = 0;
        int goalsAgainst = 0;
        int momentumDelta = 0;
        List<Integer> minutes = stretchMinutes(startMinute, endMinute, rng);
        int slot = 0;
        // F5: the counted totals above can demand more events than the stretch's
        // minute slots hold (a 15-minute stretch has 15 slots), and the loops below
        // silently drop the excess once the slots run out. So the numbers reported
        // below are counted here, from the events actually placed — never from the
        // pre-placement totals. Every exposure is also a chance against
        // (chancesAgainst = exposure + the extra chances placed after it).
        int placedTriggersFor = 0;
        int placedTriggersAgainst = 0;
        int placedExposure = 0;
        int placedChancesFor = 0;
        int placedChancesAgainst = 0;

        for (int i = 0; i < triggersFor && slot < minutes.size(); i++) {
            int minute = minutes.get(slot++);
            events.add(new SimEvent(minute, SimEvent.TYPE_TRIGGER, "us",
                    triggerText(m), 62 + rng.nextInt(20), 12 + rng.nextInt(36)));
            placedTriggersFor++;
        }
        for (int i = 0; i < triggersAgainst && slot < minutes.size(); i++) {
            int minute = minutes.get(slot++);
            events.add(new SimEvent(minute, SimEvent.TYPE_TRIGGER, "them",
                    "Their press wins it — " + (buildUpAnswered
                            ? "but the out-ball your model names is still on."
                            : "no out-ball in your build-up, so the keeper has no safe option."),
                    30 + rng.nextInt(20), 12 + rng.nextInt(36)));
            placedTriggersAgainst++;
        }
        for (int i = 0; i < exposure && slot < minutes.size(); i++) {
            int minute = minutes.get(slot++);
            String pattern = counterOpp ? SimCalibration.PATTERN_FROM_COUNTER
                    : SimCalibration.PATTERN_REGULAR;
            double xg = SimCalibration.sampleShotXg(rng, 1.35 * qualityAgainst
                    * SimCalibration.minuteQuality(minute)
                    * SimCalibration.gameStateQuality(-diffFor));
            xgAgainst += xg;
            boolean goal = rng.nextDouble() < xg;
            if (goal) {
                goalsAgainst++;
                momentumDelta -= 2;
                events.add(new SimEvent(minute, SimEvent.TYPE_GOAL, "them",
                        "Goal against — long ball over the press, in behind the rest defence. "
                                + "Nothing in the model kept players back." + xgSuffix(xg),
                        88 + rng.nextInt(10), 20 + rng.nextInt(20), xg, pattern));
            } else {
                if (xg >= 0.20) momentumDelta -= 1;
                events.add(new SimEvent(minute, SimEvent.TYPE_EXPOSURE, "them",
                        "Exposure — their ball over the top finds space behind our last line. "
                                + (restCovered ? "Cover was there, but late." : "No rest defence in the model.")
                                + xgSuffix(xg),
                        78 + rng.nextInt(18), 15 + rng.nextInt(30), xg, pattern));
            }
            placedExposure++;
            placedChancesAgainst++;
        }
        for (int i = 0; i < chancesFor && slot < minutes.size(); i++) {
            int minute = minutes.get(slot++);
            String pattern = SimCalibration.samplePattern(rng);
            double xg = SimCalibration.sampleShotXg(rng, 1.15 * qualityFor
                    * SimCalibration.patternQuality(pattern)
                    * SimCalibration.minuteQuality(minute)
                    * SimCalibration.gameStateQuality(diffFor));
            xgFor += xg;
            boolean goal = rng.nextDouble() < xg;
            if (goal) {
                goalsFor++;
                momentumDelta += 2;
                events.add(new SimEvent(minute, SimEvent.TYPE_GOAL, "us",
                        "Goal — the model answered the situation: "
                                + (lowBlockOpp ? "switched play and stretched their block."
                                : highPressOpp ? "played through their press."
                                : "won it on the trigger and went direct.")
                                + patternSuffix(pattern) + xgSuffix(xg),
                        88 + rng.nextInt(10), 20 + rng.nextInt(20), xg, pattern));
            } else {
                if (xg >= 0.20) momentumDelta += 1;
                events.add(new SimEvent(minute, SimEvent.TYPE_CHANCE, "us",
                        "Chance — " + (lowBlockOpp ? "switch of play opens their block."
                                : highPressOpp ? "played through the first line."
                                : "won on the trigger, in their half.")
                                + patternSuffix(pattern) + xgSuffix(xg),
                        80 + rng.nextInt(16), 15 + rng.nextInt(30), xg, pattern));
            }
            placedChancesFor++;
        }
        for (int i = 0; i < chancesAgainst - exposure && slot < minutes.size(); i++) {
            // Chances against that are not exposures: they pin us in, they shoot from range.
            int minute = minutes.get(slot++);
            String pattern = SimCalibration.samplePattern(rng);
            double xg = SimCalibration.sampleShotXg(rng, 0.85 * qualityAgainst
                    * SimCalibration.patternQuality(pattern)
                    * SimCalibration.minuteQuality(minute)
                    * SimCalibration.gameStateQuality(-diffFor));
            xgAgainst += xg;
            boolean goal = rng.nextDouble() < xg;
            if (goal) {
                goalsAgainst++;
                momentumDelta -= 2;
                events.add(new SimEvent(minute, SimEvent.TYPE_GOAL, "them",
                        "Goal against — pinned in our own half, the pressure tells."
                                + patternSuffix(pattern) + xgSuffix(xg),
                        88 + rng.nextInt(10), 20 + rng.nextInt(20), xg, pattern));
            } else {
                events.add(new SimEvent(minute, SimEvent.TYPE_CHANCE, "them",
                        "Chance against — they keep the ball in our half and find a shot."
                                + patternSuffix(pattern) + xgSuffix(xg),
                        82 + rng.nextInt(14), 15 + rng.nextInt(30), xg, pattern));
            }
            placedChancesAgainst++;
        }

        // --- Baseline chances: the calibrated background of the match, set-piece
        // phases included at their sample share. Placed after the model-driven
        // events so the model's story is never crowded out of the stretch. ---
        for (int team = 0; team < 2; team++) {
            boolean ours = team == 0;
            int baseline = ours ? baselineFor : baselineAgainst;
            for (int i = 0; i < baseline && slot < minutes.size(); i++) {
                int minute = minutes.get(slot++);
                String pattern = SimCalibration.samplePattern(rng);
                double xg = SimCalibration.sampleShotXg(rng,
                        (ours ? qualityFor : qualityAgainst)
                                * SimCalibration.patternQuality(pattern)
                                * SimCalibration.minuteQuality(minute)
                                * SimCalibration.gameStateQuality(ours ? diffFor : -diffFor));
                boolean goal = rng.nextDouble() < xg;
                if (ours) {
                    xgFor += xg;
                    placedChancesFor++;
                } else {
                    xgAgainst += xg;
                    placedChancesAgainst++;
                }
                if (goal) {
                    if (ours) goalsFor++; else goalsAgainst++;
                    momentumDelta += ours ? 2 : -2;
                } else if (xg >= 0.20) {
                    momentumDelta += ours ? 1 : -1;
                }
                String label = SimCalibration.patternLabel(pattern);
                events.add(new SimEvent(minute,
                        goal ? SimEvent.TYPE_GOAL
                                : SimCalibration.isSetPiece(pattern)
                                        ? SimEvent.TYPE_SETPIECE : SimEvent.TYPE_CHANCE,
                        ours ? "us" : "them",
                        (goal ? "Goal" : "Chance") + (ours ? " — shot " : " against — shot ")
                                + label + "." + xgSuffix(xg),
                        ours ? 80 + rng.nextInt(16) : 82 + rng.nextInt(14),
                        15 + rng.nextInt(30), xg, pattern));
            }
        }

        // --- Penalty at the calibrated rate (0.33 per team per 90, xG 0.78). ---
        double penaltyChance = SimCalibration.PENALTIES_PER_TEAM_90 * 2.0
                * stretchLength / 90.0 * volume;
        if (rng.nextDouble() < penaltyChance && slot < minutes.size()) {
            int minute = minutes.get(slot++);
            boolean ours = rng.nextDouble()
                    < Math.max(0.2, Math.min(0.8, 0.5 + 0.04 * next.momentum));
            double xg = SimCalibration.PENALTY_XG;
            boolean goal = rng.nextDouble() < xg;
            if (ours) {
                xgFor += xg;
                placedChancesFor++;
                if (goal) goalsFor++;
                momentumDelta += goal ? 2 : 0;
            } else {
                xgAgainst += xg;
                placedChancesAgainst++;
                if (goal) goalsAgainst++;
                momentumDelta -= goal ? 2 : 0;
            }
            events.add(new SimEvent(minute,
                    goal ? SimEvent.TYPE_GOAL : SimEvent.TYPE_SETPIECE,
                    ours ? "us" : "them",
                    (goal ? "Goal — penalty scored." : "Penalty — not scored.")
                            + xgSuffix(xg),
                    ours ? 88 : 12, 30, xg, SimCalibration.PATTERN_PENALTY));
        }

        // --- Yellow card: fouls and cards rise with pressing and tired legs
        // (calibrated foul/yellow rates; the intensity factors are training modifiers). ---
        double expectedYellows = SimCalibration.FOULS_PER_TEAM_90 * 2.0
                * stretchLength / 90.0 * SimCalibration.YELLOW_PER_FOUL
                * (isPress || isCounterPress ? 1.3 : 1.0)
                * (next.fatigueFor >= 60 ? 1.3 : 1.0);
        if (!redCard && rng.nextDouble() < Math.min(0.85, expectedYellows)
                && slot < minutes.size()) {
            int minute = minutes.get(slot++);
            boolean ours = isPress || next.fatigueFor >= next.fatigueAgainst;
            events.add(new SimEvent(minute, SimEvent.TYPE_CARD, ours ? "us" : "them",
                    ours ? "Yellow card — a late challenge as the legs tire."
                            : "Yellow card against them — a tactical foul stops the break.",
                    ours ? 40 : 60, 15 + rng.nextInt(30)));
        }

        // F5: cap the reported counts to the events actually placed. A 15-minute
        // stretch has 15 minute slots, so when the counted totals demand more events
        // than that, the loops above drop the excess — but the summary and the
        // returned stretch must never claim more events than the timeline contains.
        // The scoreline needs no capping: goals and xG are only counted inside the
        // placed-event branches above, so they already match the timeline.
        triggersFor = placedTriggersFor;
        triggersAgainst = placedTriggersAgainst;
        exposure = placedExposure;
        restDefenceExposed = placedExposure;
        chancesFor = placedChancesFor;
        chancesAgainst = placedChancesAgainst;

        events.sort((a, b) -> Integer.compare(a.minute, b.minute));

        // --- Fatigue: intensity costs legs; subs and keeping the ball save them. ---
        int fatigueDeltaFor = 3;
        if (isPress) fatigueDeltaFor += 7;
        if (isCounterPress) fatigueDeltaFor += 3;
        if (isHold) fatigueDeltaFor -= 2;
        if (isDeep) fatigueDeltaFor -= 2;
        if (next.downToTen) fatigueDeltaFor += 3;
        next.fatigueFor += fatigueDeltaFor;
        int fatigueDeltaAgainst = 3;
        if (highPressOpp) fatigueDeltaAgainst += 4;
        if (next.opponentGoneLong) fatigueDeltaAgainst += 1;
        if (next.opponentPinning) fatigueDeltaAgainst += 1;
        next.fatigueAgainst += fatigueDeltaAgainst;

        // --- Score and momentum. ---
        next.goalsFor += goalsFor;
        next.goalsAgainst += goalsAgainst;
        next.momentum += momentumDelta;
        next.minute = endMinute;
        next.clamp();

        // --- Summary: what the model answered, what it did not, and the honest numbers. ---
        String summary = buildSummary(state, next, halfTime, defendedNotePresent,
                restCovered, buildUpAnswered, singleBuildUp, triggersFor, triggersAgainst,
                restDefenceExposed, goalsFor, goalsAgainst, xgFor, xgAgainst,
                subUsed, redCard, isSub);
        return new SimStretch(events, round2(xgFor), round2(xgAgainst),
                triggersFor, triggersAgainst, restDefenceExposed, next.momentum,
                summary, next, defendedNotePresent);
    }

    /** Sensitivity scales are clamped so a caller cannot invent a different sport. */
    static double clampScale(double scale) {
        if (Double.isNaN(scale) || scale <= 0) return 1.0;
        return Math.max(0.5, Math.min(2.0, scale));
    }

    /**
     * Share of the calibrated level-state shot rate carried by baseline chances; the
     * rest of the match total comes from the model-driven chances and exposures above.
     * Tuned so full simulated matches land near the calibrated ~10.5 shots per team
     * (verified in SimCalibrationTest's stretch-engine batch).
     */
    static final double BASELINE_SHARE = 0.45;

    /** Tired legs concede better chances: quality modifier from the conceding team's fatigue. */
    private static double fatigueQuality(int fatigue) {
        if (fatigue <= 50) return 1.0;
        return Math.min(1.10, 1.0 + 0.002 * (fatigue - 50));
    }

    private static String xgSuffix(double xg) {
        return " (illustrative xG "
                + String.format(java.util.Locale.ROOT, "%.2f", xg) + ")";
    }

    private static String patternSuffix(String pattern) {
        return SimCalibration.PATTERN_REGULAR.equals(pattern)
                ? "" : " Shot " + SimCalibration.patternLabel(pattern) + ".";
    }

    private static String triggerText(GameLabEngine.Model m) {
        if (m.withTrigger("defend", "press")) {
            return "Trigger won — the press jumps on the cue your model names and wins it high.";
        }
        return "Ball won high — but the press had no cue in the model, so this one was luck, not a plan.";
    }

    /** Distinct minutes inside (startMinute, endMinute], shuffled deterministically. */
    private static List<Integer> stretchMinutes(int start, int end, Random rng) {
        List<Integer> out = new ArrayList<>();
        for (int minute = start + 1; minute <= end; minute++) out.add(minute);
        for (int i = out.size() - 1; i > 0; i--) {
            int j = rng.nextInt(i + 1);
            int tmp = out.get(i);
            out.set(i, out.get(j));
            out.set(j, tmp);
        }
        return out;
    }

    private static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    private String buildSummary(MatchState before, MatchState next,
                                boolean halfTime, boolean defendedNotePresent,
                                boolean restCovered, boolean buildUpAnswered, boolean singleBuildUp,
                                int triggersFor, int triggersAgainst, int restDefenceExposed,
                                int goalsFor, int goalsAgainst,
                                double xgFor, double xgAgainst,
                                boolean subUsed, boolean redCard, boolean subAttempted) {
        StringBuilder sb = new StringBuilder();
        sb.append(next.minute).append("'. ");
        sb.append(next.goalsFor).append("-").append(next.goalsAgainst).append(". ");
        if (goalsFor > 0 || goalsAgainst > 0) {
            sb.append(goalsFor > 0 ? "We scored. " : "");
            sb.append(goalsAgainst > 0 ? "They scored. " : "");
        }
        if (restCovered) {
            sb.append("Rest defence held — the model keeps players behind the ball. ");
        } else if (restDefenceExposed > 0) {
            sb.append("Rest defence exposed ").append(restDefenceExposed)
                    .append(restDefenceExposed == 1 ? " time" : " times")
                    .append(" — nothing in the model keeps players back. ");
        }
        if (triggersFor > 0) sb.append("Won the ball on the trigger ").append(triggersFor)
                .append(triggersFor == 1 ? " time. " : " times. ");
        if (triggersAgainst > 0) sb.append("Their press won it ").append(triggersAgainst)
                .append(triggersAgainst == 1 ? " time" : " times")
                .append(buildUpAnswered ? " — the out-ball held. " : " — no out-ball in the build-up. ");
        if (singleBuildUp) sb.append("One build-up idea only — they have now seen it twice. ");
        if (next.opponentGoneLong && before.highPressStretches < adaptAfterStretches(next.difficulty)) {
            sb.append("They have adapted: pressing high all game, so they go long over the top now. ");
        }
        if (next.opponentPinning && before.deepBlockStretches < adaptAfterStretches(next.difficulty)) {
            sb.append("They have adapted: sitting deep, so they pin us in now. ");
        }
        if (subAttempted && !subUsed) sb.append("No substitutions left. ");
        if (subUsed) sb.append("Fresh legs on — fatigue down. ");
        if (redCard) sb.append("Down to ten men — intensity with tired legs. ");
        if (halfTime) {
            sb.append(defendedNotePresent
                    ? "Half-time adjustment defended in your own words. "
                    : "Half-time adjustment NOT defended — no reason was given. ");
        }
        sb.append("Illustrative xG (calibrated training numbers, not a prediction): ")
                .append(round2(xgFor)).append(" - ").append(round2(xgAgainst)).append(".");
        return sb.toString();
    }
}
