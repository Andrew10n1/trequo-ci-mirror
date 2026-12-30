package com.pitchcraft.coach;

/**
 * What a simulated match is played with (Lane 1, Engine, 2026-12-03).
 *
 * <p>Pure Java, no Android imports. Immutable except through the constructor: build one,
 * hand it to {@link MatchSimulatorEngine#moments(MatchSetup)} and
 * {@link MatchSimulatorEngine#initial(MatchSetup)}.
 */
public final class MatchSetup {

    /** Game state at kick-off: level, leading, or trailing. See the constants below. */
    public static final String GAME_STATE_LEVEL = "level";
    public static final String GAME_STATE_LEADING = "leading";
    public static final String GAME_STATE_TRAILING = "trailing";

    /** The coach's game model under test — the engine consumes it, never reinvents it. */
    public final GameLabEngine.Model model;
    /** Opponent id, resolved to an {@link OpponentProfile} by the engine's provider. */
    public final String opponentId;
    /** Free-text context for the match, e.g. "cup semi-final, away". Shown, never scored. */
    public final String context;
    /** Game state at kick-off: {@link #GAME_STATE_LEVEL}, {@link #GAME_STATE_LEADING} or
     * {@link #GAME_STATE_TRAILING}. Unknown values read as level. */
    public final String gameState;
    /** Seed for the deterministic RNG. Same seed + same decisions = same match. */
    public final long seed;
    /** Difficulty 1 (slow to adapt, blunt events) .. 5 (adapts fast, sharp events). Default 3. */
    public final int difficulty;

    public MatchSetup(GameLabEngine.Model model, String opponentId, String context,
                      String gameState, long seed) {
        this(model, opponentId, context, gameState, seed, 3);
    }

    public MatchSetup(GameLabEngine.Model model, String opponentId, String context,
                      String gameState, long seed, int difficulty) {
        if (model == null) throw new IllegalArgumentException("model must not be null");
        this.model = model;
        this.opponentId = opponentId == null ? "" : opponentId;
        this.context = context == null ? "" : context;
        this.gameState = normaliseGameState(gameState);
        this.seed = seed;
        this.difficulty = Math.max(1, Math.min(5, difficulty));
    }

    static String normaliseGameState(String gameState) {
        if (GAME_STATE_LEADING.equals(gameState)) return GAME_STATE_LEADING;
        if (GAME_STATE_TRAILING.equals(gameState)) return GAME_STATE_TRAILING;
        return GAME_STATE_LEVEL;
    }
}
