package com.pitchcraft.coach.upgrade;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Process rubric for in-game decisions: scored from scenario+levers only,
 *  before/independent of the simulated outcome. A right call can still
 *  concede; the rubric says so instead of teaching outcome bias. */
public final class InGameRubric {
    private InGameRubric() {}

    public record Rubric(int gameStateReading, int riskCalibration, int leverCoherence,
                         int timing, int personnelUse, List<String> notes) {
        public int total() {
            return gameStateReading + riskCalibration + leverCoherence + timing + personnelUse;
        }
        public String weakest() {
            String[] names = {"reading the game state", "risk calibration", "lever coherence",
                    "timing", "personnel use"};
            int[] v = {gameStateReading, riskCalibration, leverCoherence, timing, personnelUse};
            int m = 0; for (int i = 1; i < v.length; i++) if (v[i] < v[m]) m = i;
            return names[m];
        }
    }

    public record Feedback(Rubric rubric, String simulatedOutcome, String nextFocus, String honesty) {}

    private static int clamp5(int v) { return Math.max(1, Math.min(5, v)); }

    public static Rubric evaluate(InGameScenario.Scenario s, Levers.Bundle b) {
        List<String> notes = new ArrayList<>();
        int reading = 3, risk = 3, personnel = 3;
        switch (s.type()) {
            case TEN_MAN -> {
                reading += (b.shape() == Levers.Shape.EXTRA_MIDFIELDER || b.shape() == Levers.Shape.BACK_FIVE) ? 2
                        : b.shape() == Levers.Shape.BACK_THREE_ATTACK ? -2 : 0;
                reading += b.tempo() == Levers.Tempo.SLOW ? 1 : b.tempo() == Levers.Tempo.RAISE ? -1 : 0;
                risk = b.risk() == Levers.Risk.LOW ? 5 : b.risk() == Levers.Risk.BALANCED ? 3 : 1;
                if (b.pressing() == Levers.Pressing.HIGH) { risk -= 2; notes.add("Ten men cannot press high for long"); }
                personnel = b.sub() == Levers.Sub.FRESH_LEGS || b.sub() == Levers.Sub.DEFENDER ? 5
                        : b.sub() == Levers.Sub.NONE ? 2 : 3;
            }
            case PROTECT_LEAD -> {
                reading += b.shape() == Levers.Shape.BACK_FIVE || b.shape() == Levers.Shape.EXTRA_MIDFIELDER ? 2
                        : b.shape() == Levers.Shape.BACK_THREE_ATTACK ? -2 : 0;
                reading += b.tempo() == Levers.Tempo.SLOW ? 1 : 0;
                // Protecting too early invites siege; late, low risk is right.
                risk = s.minute() >= 70
                        ? (b.risk() == Levers.Risk.LOW ? 5 : b.risk() == Levers.Risk.BALANCED ? 3 : 1)
                        : (b.risk() == Levers.Risk.BALANCED ? 5 : b.risk() == Levers.Risk.LOW ? 2 : 2);
                if (b.pressing() == Levers.Pressing.DROP && s.minute() < 80)
                    notes.add("Dropping to your box this early invites the siege");
                personnel = b.sub() == Levers.Sub.DEFENDER || b.sub() == Levers.Sub.FRESH_LEGS ? 5
                        : b.sub() == Levers.Sub.ATTACKER ? 3 : 2; // outlet striker has merit
            }
            case CHASING_GAME -> {
                reading += b.shape() == Levers.Shape.BACK_THREE_ATTACK ? 2
                        : b.shape() == Levers.Shape.BACK_FIVE ? -2 : 0;
                reading += b.tempo() == Levers.Tempo.RAISE ? 1 : b.tempo() == Levers.Tempo.SLOW ? -2 : 0;
                // Panic early is waste; late, gambling is correct.
                risk = s.minutesLeft() <= 15
                        ? (b.risk() == Levers.Risk.HIGH ? 5 : b.risk() == Levers.Risk.BALANCED ? 3 : 1)
                        : (b.risk() == Levers.Risk.BALANCED ? 5 : b.risk() == Levers.Risk.HIGH ? 3 : 2);
                personnel = b.sub() == Levers.Sub.ATTACKER || b.sub() == Levers.Sub.CREATOR ? 5
                        : b.sub() == Levers.Sub.NONE ? 1 : 3;
            }
            case MOMENTUM_SWING -> {
                reading += b.shape() == Levers.Shape.EXTRA_MIDFIELDER ? 2
                        : b.shape() == Levers.Shape.BACK_THREE_ATTACK ? -1 : 0;
                reading += b.tempo() == Levers.Tempo.SLOW || b.tempo() == Levers.Tempo.CONTROLLED ? 1
                        : -1; // raising tempo feeds their momentum
                risk = b.risk() == Levers.Risk.BALANCED ? 5 : b.risk() == Levers.Risk.LOW ? 3 : 2;
                personnel = b.sub() == Levers.Sub.FRESH_LEGS || b.sub() == Levers.Sub.CREATOR ? 5
                        : b.sub() == Levers.Sub.NONE ? 2 : 3;
                notes.add("First job: kill their momentum, then play");
            }
        }
        if (s.teamFatigue() >= 75 && b.pressing() == Levers.Pressing.HIGH) {
            reading -= 1; notes.add("Cooked legs cannot sustain a high press");
        }
        var contra = Levers.contradictions(b);
        int coherence = clamp5(5 - contra.size() * 2);
        notes.addAll(contra);
        int timing = b.delayMinutes() <= 3 ? 5 : b.delayMinutes() <= 7 ? 4
                : b.delayMinutes() <= 12 ? 3 : b.delayMinutes() <= 20 ? 2 : 1;
        if (s.type() == InGameScenario.Type.CHASING_GAME && s.minutesLeft() <= 15 && b.delayMinutes() > 5) {
            timing = Math.min(timing, 2); notes.add("Chasing late: every minute waited is gone");
        }
        return new Rubric(clamp5(reading), clamp5(risk), coherence, timing,
                clamp5(personnel), List.copyOf(notes));
    }

    /** Commit: rubric first, then a seeded outcome that cannot change the score. */
    public static Feedback commit(InGameScenario.Scenario s, Levers.Bundle b, long seed) {
        Rubric r = evaluate(s, b);
        Random rng = new Random(seed);
        double goodCallP = 0.35 + r.total() / 25.0 * 0.45; // better process, better odds - never certain
        boolean worked = rng.nextDouble() < goodCallP;
        String outcome = worked ? "Simulated: the change worked this time"
                : "Simulated: it didn't come off - process score stands";
        return new Feedback(r, outcome, "Next focus: " + r.weakest(), InGameScenario.HONESTY);
    }
}
