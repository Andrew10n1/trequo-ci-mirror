package com.pitchcraft.coach.upgrade;

/** The levers a coach actually pulls in-game. Learner commits one bundle;
 *  coherence between levers is scored, not just each lever alone. */
public final class Levers {
    private Levers() {}

    public enum Shape { KEEP, BACK_FIVE, BACK_THREE_ATTACK, EXTRA_MIDFIELDER }
    public enum Tempo { SLOW, CONTROLLED, RAISE }
    public enum Pressing { DROP, MID_BLOCK, HIGH }
    public enum Sub { NONE, FRESH_LEGS, ATTACKER, DEFENDER, CREATOR }
    public enum Risk { LOW, BALANCED, HIGH }

    /** delayMinutes = how long after the trigger before acting (timing is a skill). */
    public record Bundle(Shape shape, Tempo tempo, Pressing pressing, Sub sub,
                         Risk risk, int delayMinutes) {
        public Bundle {
            if (shape == null || tempo == null || pressing == null || sub == null || risk == null)
                throw new IllegalArgumentException("lever");
            if (delayMinutes < 0 || delayMinutes > 45) throw new IllegalArgumentException("delay");
        }
    }

    /** Contradictions inside a bundle, plain words for feedback. */
    public static java.util.List<String> contradictions(Bundle b) {
        java.util.List<String> out = new java.util.ArrayList<>();
        if (b.tempo() == Tempo.SLOW && b.pressing() == Pressing.HIGH)
            out.add("Slow tempo + high press pull opposite ways");
        if (b.shape() == Shape.BACK_FIVE && b.risk() == Risk.HIGH)
            out.add("Back five says protect, high risk says gamble");
        if (b.tempo() == Tempo.RAISE && b.pressing() == Pressing.DROP)
            out.add("Raising tempo while dropping off surrenders the ball back");
        if (b.sub() == Sub.DEFENDER && b.risk() == Risk.HIGH)
            out.add("Defender on + high risk: who is the gamble for?");
        if (b.sub() == Sub.ATTACKER && b.tempo() == Tempo.SLOW)
            out.add("Attacker on but tempo slowed: he will starve");
        return out;
    }
}
