package com.pitchcraft.coach.upgrade;

import java.util.ArrayList;
import java.util.List;

/**
 * Plan training / Drills shelf: constraint-led drill designer (own words).
 * Levers: SPACE (pitch size), NUMBERS (players/neutrals), RULES (touches,
 * scoring, direction). Predicted effects are an ASSUMED teaching model,
 * status UNREVIEWED - the learner commits a prediction, runs the drill in
 * the simulator/session, then compares. Never presented as measured fact.
 */
public final class ConstraintDrillDesigner {
    public enum Rule { FREE_PLAY, TWO_TOUCH, ONE_TOUCH, SCORE_THROUGH_GATES, MUST_SWITCH_BEFORE_SCORE }

    public record DrillSpec(int lengthM, int widthM, int attackers, int defenders,
                            int neutrals, Rule rule, String targetBehaviour) {}
    public record Prediction(double areaPerPlayerM2, int decisionPressure0to100,
                             int touchOpportunity0to100, int widthIncentive0to100,
                             int transitionLoad0to100, List<String> predictedEffects,
                             String commitQuestion, String evidenceStatus, String modelLabel) {}

    public static final String EVIDENCE_STATUS = "UNREVIEWED";
    public static final String MODEL_LABEL = "ASSUMED model - commit, test, compare; not measured";

    private ConstraintDrillDesigner() {}

    public static Prediction predict(DrillSpec s) { return predict(s, false); }

    /** Prediction copy in the UI language (N-03): DE UI never reads
     *  the EN engine literals. Numbers identical either way. */
    public static Prediction predict(DrillSpec s, boolean german) {
        if (s.lengthM() < 5 || s.widthM() < 5) throw new IllegalArgumentException("space too small");
        if (s.attackers() < 1 || s.defenders() < 1 || s.neutrals() < 0)
            throw new IllegalArgumentException("need attackers and defenders >= 1, neutrals >= 0");
        if (s.targetBehaviour() == null || s.targetBehaviour().isBlank())
            throw new IllegalArgumentException("name the target behaviour first (guided step)");
        int players = s.attackers() + s.defenders() + s.neutrals();
        double areaPerPlayer = (double) s.lengthM() * s.widthM() / players;
        // Density drives pressure: ~25 m2/player = very tight, ~150 = spacious.
        int pressure = clamp((int) Math.round(115 - areaPerPlayer * 0.55));
        int overload = s.attackers() + s.neutrals() - s.defenders();
        int touch = clamp(45 + overload * 9 + (areaPerPlayer > 80 ? 10 : 0)
                + (s.rule() == Rule.ONE_TOUCH ? -12 : s.rule() == Rule.TWO_TOUCH ? -5 : 8));
        int width = clamp((int) Math.round(s.widthM() * 1.1)
                + (s.rule() == Rule.MUST_SWITCH_BEFORE_SCORE ? 25 : 0)
                + (s.rule() == Rule.SCORE_THROUGH_GATES ? 12 : 0));
        int transition = clamp(30 + (s.lengthM() >= 40 ? 25 : s.lengthM() >= 25 ? 12 : 0)
                + (s.rule() == Rule.FREE_PLAY ? 10 : 0) - Math.max(0, overload) * 4);
        List<String> fx = new ArrayList<>();
        if (german) {
            fx.add(areaPerPlayer < 40 ? "Enger Raum: gehetzte erste Kontakte erwarten - Scannen muss früh passieren."
                    : areaPerPlayer > 110 ? "Großer Raum: Zeit am Ball erwarten - Vorwärtsdrang fordern, nicht Komfort."
                    : "Ausgewogener Raum: Druck kommt, aber ein guter erster Kontakt kauft Zeit.");
            fx.add(overload > 0 ? "Überzahl +" + overload + ": freier Spieler vorhanden - schnelles Finden belohnen."
                    : overload < 0 ? "Unterzahl " + overload + ": Ballverluste erwarten - Reaktion nach Verlust trainieren."
                    : "Gleiche Zahl: kein freier Spieler - Bewegung muss einen schaffen.");
            fx.add(switch (s.rule()) {
                case ONE_TOUCH -> "Ein Kontakt: Balltempo hoch, Kontrollfehler hoch - Körperstellung vor der Annahme beobachten.";
                case TWO_TOUCH -> "Zwei Kontakte: erster Kontakt stellt, zweiter spielt - Kontakte in den Druck bestrafen.";
                case SCORE_THROUGH_GATES -> "Tore: Spiel durch Linien belohnen, nicht um den Block herum.";
                case MUST_SWITCH_BEFORE_SCORE -> "Verlagern Pflicht: schwache Seite wird Punkteseite - Geduld, dann Tempo.";
                case FREE_PLAY -> "Freies Spiel: am nächsten am Spiel - Transfer prüfen, nicht das Muster lehren.";
            });
        } else {
            fx.add(areaPerPlayer < 40 ? "Tight space: expect rushed first touches - scanning must happen early."
                    : areaPerPlayer > 110 ? "Big space: expect time on the ball - demand forward intent, not comfort."
                    : "Balanced space: pressure arrives, but a good first touch buys time.");
            fx.add(overload > 0 ? "Overload +" + overload + ": free player exists - reward finding them fast."
                    : overload < 0 ? "Underload " + overload + ": expect turnovers - train the reaction after loss."
                    : "Even numbers: no free player - movement must create one.");
            fx.add(switch (s.rule()) {
                case ONE_TOUCH -> "One touch: ball speed up, control errors up - watch body shape before receiving.";
                case TWO_TOUCH -> "Two touch: first touch sets, second plays - punish touches into pressure.";
                case SCORE_THROUGH_GATES -> "Gates: reward playing through lines, not around the block.";
                case MUST_SWITCH_BEFORE_SCORE -> "Must switch: weak side becomes the scoring side - patience, then speed.";
                case FREE_PLAY -> "Free play: closest to match - use it to check transfer, not to teach the pattern.";
            });
        }
        String commit = german
                ? "Vor dem Lauf festlegen: erscheint '" + s.targetBehaviour()
                        + "' öfter oder seltener als im freien Spiel - und was zählst du als Beweis?"
                : "Commit before you run it: will '" + s.targetBehaviour()
                        + "' appear more or less than in free play - and what will you count to prove it?";
        return new Prediction(areaPerPlayer, pressure, touch, width, transition,
                List.copyOf(fx), commit, EVIDENCE_STATUS,
                german ? "ANGENOMMENES Modell - festlegen, testen, vergleichen; nicht gemessen"
                        : MODEL_LABEL);
    }

    /** Compare committed prediction direction with an observed count (feedback step). */
    public static String compare(boolean predictedMore, int observedCount, int baselineCount) {
        if (observedCount < 0 || baselineCount < 0) throw new IllegalArgumentException("counts >= 0");
        boolean actuallyMore = observedCount > baselineCount;
        if (observedCount == baselineCount) return "No change (" + observedCount + " vs " + baselineCount
                + "): your lever did nothing - change one lever only and retest.";
        return predictedMore == actuallyMore
                ? "Prediction held (" + observedCount + " vs " + baselineCount + "): name the lever that did it."
                : "Prediction missed (" + observedCount + " vs " + baselineCount
                + "): which lever surprised you - space, numbers, or rules?";
    }

    private static int clamp(int v) { return Math.max(0, Math.min(100, v)); }
}
