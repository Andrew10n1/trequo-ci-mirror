package com.pitchcraft.coach;

/**
 * Live state of a simulated match (Lane 1, Engine, 2026-12-03).
 *
 * <p>Mutable: the engine advances it stretch by stretch, and each {@link SimStretch}
 * carries the state the next stretch starts from ({@code nextState}). Callers treat a
 * state as a snapshot — copy it with {@link #copy()} before handing it to the engine if
 * the pre-decision state must be kept.
 *
 * <p>Ranges are enforced by {@link #clamp()}: momentum -5..5, fatigue 0..100,
 * difficulty 1..5. The adaptation counters ({@code highPressStretches},
 * {@code deepBlockStretches}) are engine bookkeeping: they are how the opponent learns
 * what the user keeps doing. They are not shown as a score.
 *
 * <p>Pure Java, no Android imports.
 */
public final class MatchState {

    /** Minute the next stretch starts from (0..90). */
    public int minute;
    public int goalsFor;
    public int goalsAgainst;
    /** Momentum -5 (opponent on top) .. 5 (we are on top). Shifts on goals and big chances. */
    public int momentum;
    /** Fatigue 0 (fresh) .. 100 (spent), for us and for them. */
    public int fatigueFor;
    public int fatigueAgainst;
    /** Subs used so far (max 5). */
    public int subsUsed;
    /** Current shape, e.g. "4-3-3". */
    public String shape;
    /** The model under test. Never null. */
    public final GameLabEngine.Model model;
    /** The opponent. Never null. */
    public final OpponentProfile opponent;
    /** Difficulty 1..5. */
    public int difficulty;
    /** Seed the stretch RNG is derived from. Same seed + same decisions = same match. */
    public final long seed;
    /** Stretches so far in which the user pressed high or counter-pressed. */
    public int highPressStretches;
    /** Stretches so far in which the user sat in a deep block. */
    public int deepBlockStretches;
    /** True once the opponent has started going long / over the top against the press. */
    public boolean opponentGoneLong;
    /** True once the opponent has started pinning us in against a deep block. */
    public boolean opponentPinning;
    /** True once we are down to ten men (red card in the simulation). */
    public boolean downToTen;
    /** How many times the user has used the "add rest defence" half-time adjustment. */
    public int restDefenceAdjustments;

    public MatchState(int minute, int goalsFor, int goalsAgainst, int momentum,
                      int fatigueFor, int fatigueAgainst, int subsUsed, String shape,
                      GameLabEngine.Model model, OpponentProfile opponent,
                      int difficulty, long seed) {
        if (model == null) throw new IllegalArgumentException("model must not be null");
        if (opponent == null) throw new IllegalArgumentException("opponent must not be null");
        this.minute = minute;
        this.goalsFor = goalsFor;
        this.goalsAgainst = goalsAgainst;
        this.momentum = momentum;
        this.fatigueFor = fatigueFor;
        this.fatigueAgainst = fatigueAgainst;
        this.subsUsed = subsUsed;
        this.shape = shape == null || shape.isEmpty() ? "4-3-3" : shape;
        this.model = model;
        this.opponent = opponent;
        this.difficulty = difficulty;
        this.seed = seed;
        clamp();
    }

    /** Kick-off state for a setup. */
    static MatchState kickOff(MatchSetup setup, OpponentProfile opponent) {
        int goalsFor = 0;
        int goalsAgainst = 0;
        if (MatchSetup.GAME_STATE_LEADING.equals(setup.gameState)) goalsFor = 1;
        if (MatchSetup.GAME_STATE_TRAILING.equals(setup.gameState)) goalsAgainst = 1;
        String shape = setup.model.formation.get("buildUp");
        return new MatchState(0, goalsFor, goalsAgainst, 0, 0, 0, 0, shape,
                setup.model, opponent, setup.difficulty, setup.seed);
    }

    /** Deep copy, including the adaptation counters. */
    public MatchState copy() {
        MatchState c = new MatchState(minute, goalsFor, goalsAgainst, momentum,
                fatigueFor, fatigueAgainst, subsUsed, shape, model, opponent, difficulty, seed);
        c.highPressStretches = highPressStretches;
        c.deepBlockStretches = deepBlockStretches;
        c.opponentGoneLong = opponentGoneLong;
        c.opponentPinning = opponentPinning;
        c.downToTen = downToTen;
        c.restDefenceAdjustments = restDefenceAdjustments;
        return c;
    }

    /** True when we are ahead on the scoreboard. */
    public boolean isLeading() {
        return goalsFor > goalsAgainst;
    }

    /** True when we are behind on the scoreboard. */
    public boolean isTrailing() {
        return goalsFor < goalsAgainst;
    }

    /** Clamp every ranged field. Called by the constructor and by the engine after each stretch. */
    public void clamp() {
        minute = Math.max(0, Math.min(90, minute));
        goalsFor = Math.max(0, goalsFor);
        goalsAgainst = Math.max(0, goalsAgainst);
        momentum = Math.max(-5, Math.min(5, momentum));
        fatigueFor = Math.max(0, Math.min(100, fatigueFor));
        fatigueAgainst = Math.max(0, Math.min(100, fatigueAgainst));
        subsUsed = Math.max(0, Math.min(5, subsUsed));
        difficulty = Math.max(1, Math.min(5, difficulty));
        highPressStretches = Math.max(0, highPressStretches);
        deepBlockStretches = Math.max(0, deepBlockStretches);
        restDefenceAdjustments = Math.max(0, restDefenceAdjustments);
    }
}
