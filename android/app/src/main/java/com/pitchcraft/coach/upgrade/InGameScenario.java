package com.pitchcraft.coach.upgrade;

import java.util.List;
import java.util.Random;

/** In-game management scenarios for Decide (inside My team).
 *  Guided->commit->feedback: read the state, commit levers, get rubric feedback.
 *  Scenario states are ASSUMED teaching setups, not real match data. */
public final class InGameScenario {
    public static final String HONESTY = "ASSUMED - simulated scenario, not real match data";

    public enum Type { TEN_MAN, PROTECT_LEAD, CHASING_GAME, MOMENTUM_SWING }

    /** minute, scoreDiff (us−them), momentum −1..1 (negative = against us),
     *  teamFatigue 0..100, playersOnPitch. */
    public record Scenario(Type type, int minute, int scoreDiff, double momentum,
                           double teamFatigue, int players, String brief) {
        public Scenario {
            if (minute < 1 || minute > 90) throw new IllegalArgumentException("minute");
            if (momentum < -1 || momentum > 1) throw new IllegalArgumentException("momentum");
        }
        public int minutesLeft() { return 90 - minute; }
    }

    public static Scenario base(Type t) {
        return switch (t) {
            case TEN_MAN -> new Scenario(t, 55, 0, -0.3, 55, 10,
                    "Red card. Level, 35 minutes to survive with ten.");
            case PROTECT_LEAD -> new Scenario(t, 75, 1, -0.4, 70, 11,
                    "1-0 up, they're camped in your half.");
            case CHASING_GAME -> new Scenario(t, 70, -1, 0.2, 60, 11,
                    "0-1 down, 20 minutes left, crowd restless.");
            case MOMENTUM_SWING -> new Scenario(t, 60, 0, -0.8, 50, 11,
                    "Level, but they've had 6 shots in 10 minutes.");
        };
    }

    /** Deterministic variant: same seed -> same scenario, jittered state. */
    public static Scenario variant(Type t, long seed) {
        Random rng = new Random(seed);
        Scenario b = base(t);
        int minute = Math.max(30, Math.min(88, b.minute() + rng.nextInt(21) - 10));
        double momentum = Math.max(-1, Math.min(1, b.momentum() + (rng.nextDouble() - 0.5) * 0.4));
        double fatigue = Math.max(20, Math.min(95, b.teamFatigue() + rng.nextInt(21) - 10));
        return new Scenario(t, minute, b.scoreDiff(), momentum, fatigue, b.players(), b.brief());
    }

    public static List<Scenario> catalogue() {
        return List.of(base(Type.TEN_MAN), base(Type.PROTECT_LEAD),
                base(Type.CHASING_GAME), base(Type.MOMENTUM_SWING));
    }
}
