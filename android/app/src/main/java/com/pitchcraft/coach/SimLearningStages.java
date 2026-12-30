package com.pitchcraft.coach;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Three-stage learning scaffold for the match simulator (Lane S1, 12 Dec 2026):
 * 1 GUIDED (assistant-coach brief + predicted-impact hints), 2 TRY ON MY OWN
 * (hints off), 3 FEEDBACK (model-vs-reality debrief, see {@link SimModelDebrief}).
 *
 * <p>Fade rule, per decision type (the moment kind): fewer than 3 scored decisions
 * = GUIDED; 3–9 = FADING (hints on demand); 10 or more with a rubric average at or
 * above {@link #OWN_RUBRIC_THRESHOLD} = OWN. A new decision type therefore returns
 * to GUIDED for its first decisions even when other types are OWN. Ten or more
 * decisions below the threshold stays FADING — support returns without guilt, and
 * nothing is ever blocked.
 *
 * <p>Evidence storage: {@link SkillEvidenceStore} was inspected first. Its profiles
 * are keyed by principle tag and coaching-skill axis, built by syncing decision-trainer
 * and transfer records; it has no per-simulator-decision-type count or rubric average,
 * so this class keeps its own counts through the same {@link KeyValueStore} pattern
 * under {@link #KEY}. The debrief's existing rubric/portfolio recording is untouched.
 *
 * <p>The per-decision rubric here is a transparent training rubric (0–10), not a
 * measured grade: it scores whether the choice was defended in words, whether the
 * stretch answered the situation (triggers won vs rest defence exposed), and whether
 * the model was left exposed. Its job is only to fade scaffolding.
 *
 * <p>Pure Java, no Android or org.json imports (delimited encoding, defensively parsed),
 * so the fade rule is unit-testable on a plain JVM.
 */
public final class SimLearningStages {

    public enum Stage { GUIDED, FADING, OWN }

    public static final String KEY = "sim.learning.v1";
    /** Rubric average (0–10) at or above which 10+ scored decisions fade to OWN. */
    public static final double OWN_RUBRIC_THRESHOLD = 6.0;
    public static final int GUIDED_BELOW = 3;
    public static final int OWN_FROM = 10;

    /** Scored-decision evidence for one decision type. */
    public static final class Evidence {
        public int count;
        public double rubricSum;

        public double rubricAverage() {
            return count == 0 ? 0.0 : rubricSum / count;
        }
    }

    private SimLearningStages() {
    }

    /** The fade rule itself, pure and testable. */
    public static Stage stageFor(int scoredDecisions, double rubricAverage) {
        if (scoredDecisions < GUIDED_BELOW) return Stage.GUIDED;
        if (scoredDecisions < OWN_FROM) return Stage.FADING;
        return rubricAverage >= OWN_RUBRIC_THRESHOLD ? Stage.OWN : Stage.FADING;
    }

    public static Stage stageFor(KeyValueStore store, String decisionType) {
        Evidence e = evidence(store, decisionType);
        return stageFor(e.count, e.rubricAverage());
    }

    public static Evidence evidence(KeyValueStore store, String decisionType) {
        Evidence e = readAll(store).get(normalise(decisionType));
        return e == null ? new Evidence() : e;
    }

    /** Record one scored decision. Returns the stage the NEXT decision of this type gets. */
    public static Stage record(KeyValueStore store, String decisionType, double rubricScore) {
        if (store == null) return Stage.GUIDED;
        Map<String, Evidence> all = readAll(store);
        String type = normalise(decisionType);
        Evidence e = all.get(type);
        if (e == null) {
            e = new Evidence();
            all.put(type, e);
        }
        e.count++;
        e.rubricSum += Math.max(0.0, Math.min(10.0, rubricScore));
        store.put(KEY, encode(all));
        return stageFor(e.count, e.rubricAverage());
    }

    /**
     * Transparent 0–10 training rubric for one resolved stretch. Components, stated
     * so the learner can argue with them: defended in words (half-time) up to 3,
     * triggers won vs lost up to 3, rest defence not exposed up to 2, chance quality
     * balance (illustrative xG for vs against) up to 2. Outcome luck (goals) is
     * deliberately not scored — the process is.
     */
    public static double rubricScore(SimDecision decision, SimStretch stretch) {
        if (stretch == null) return 0.0;
        double score = 0.0;
        boolean halfTime = MatchSimulatorEngine.MOMENT_HALF_TIME.equals(
                decision == null ? "" : decision.momentId);
        if (!halfTime || stretch.defendedNotePresent) score += 3.0;
        int triggerDiff = stretch.triggersFor - stretch.triggersAgainst;
        score += Math.max(0.0, Math.min(3.0, 1.5 + triggerDiff));
        score += Math.max(0.0, 2.0 - stretch.restDefenceExposed);
        double xgDiff = stretch.xgIllustrativeFor - stretch.xgIllustrativeAgainst;
        score += Math.max(0.0, Math.min(2.0, 1.0 + xgDiff));
        return Math.max(0.0, Math.min(10.0, score));
    }

    // ---- Assistant-coach guidance (stage 1) ----

    /** Pre-match brief: what the engine models, in the assistant coach's voice. */
    public static String guidedBrief() {
        return guidedBrief(false);
    }

    /** German twin: same rates, same claims, du-form. */
    public static String guidedBrief(boolean german) {
        if (german) {
            return "Co-Trainer: Die Chancen in diesem Spiel folgen echten Raten — etwa "
                    + "10–11 Schüsse pro Team, die meisten davon schwach (Median-Schuss-xG "
                    + "0.07), rund 4 von 10 Schüssen aus Standard-Phasen. Liegen wir hinten, "
                    + "schießen wir deutlich mehr und sie geben Raum preis; führen wir, "
                    + "werden ihre Schüsse schlechter, nicht seltener. Spiele öffnen sich "
                    + "spät in jeder Halbzeit. Beurteile deine Entscheidungen nach den "
                    + "kreierten und zugelassenen Chancen, nicht danach, ob einer reinging.";
        }
        return "Assistant coach: chances in this match follow real rates — about 10–11 shots "
                + "per team, most of them poor (median shot xG 0.07), roughly 4 in 10 shots "
                + "from set-piece phases. If we trail, expect us to shoot far more and them "
                + "to concede territory; if we lead, expect their shots to get worse, not "
                + "rarer. Games open up late in each half. Judge your decisions by the "
                + "chances created and conceded, not by whether one went in.";
    }

    /**
     * Predicted-impact hint for an option, grounded in the calibration where it can be
     * and labelled a training modifier where it cannot. Shown in GUIDED, on demand in
     * FADING, never in OWN.
     */
    public static String predictedImpact(String optionId, MatchState state) {
        return predictedImpact(optionId, state, false);
    }

    /** German twin: identical claims and numbers, du-form. */
    public static String predictedImpact(String optionId, MatchState state, boolean german) {
        String base;
        if (MatchSimulatorEngine.OPTION_PRESS_HIGH.equals(optionId)
                || MatchSimulatorEngine.OPTION_COUNTER_PRESS.equals(optionId)
                || MatchSimulatorEngine.OPTION_KEEP_INTENSITY.equals(optionId)) {
            base = german
                    ? "Pressing gewinnt Pressing-Auslöser nur, wenn dein Modell ein Signal "
                            + "benennt; ohne Restverteidigung lädt jede Pressing-Phase zum "
                            + "Ball hinter die Kette ein. Fouls und Karten steigen, wenn die "
                            + "Beine spät in den Halbzeiten müde werden (kalibriert)."
                    : "Pressing wins triggers only if your model names a cue; without rest "
                            + "defence each press stretch invites a ball in behind. Fouls and "
                            + "cards rise as legs tire late in halves (calibrated).";
        } else if (MatchSimulatorEngine.OPTION_DROP_DEEP.equals(optionId)
                || MatchSimulatorEngine.OPTION_PROTECT_LEAD.equals(optionId)) {
            base = german
                    ? "Tief stehen gibt Raum preis: Führende Teams in der Stichprobe "
                            + "verteidigten tiefer und kassierten schlechtere Schüsse, aber "
                            + "das Schussvolumen gegen sie sank nicht. Wiederholte tiefe "
                            + "Phasen lassen sie dich einschnüren."
                    : "Sitting deep concedes territory: leading teams in the sample defended "
                            + "deeper and faced worse shots, but shot volume against did not "
                            + "fall. Repeated deep stretches let them pin you in.";
        } else if (MatchSimulatorEngine.OPTION_PUSH_FOR_GOAL.equals(optionId)) {
            base = german
                    ? "Nach vorne schieben passt zum Spielstand: Teams bei Rückstand "
                            + "schossen in der Stichprobe 13.9 pro 90 gegenüber 8.6 bei "
                            + "Gleichstand. Der Preis ist die offene Restverteidigung — "
                            + "prüfe sie, bevor du Spieler nach vorne schickst."
                    : "Pushing fits the game state: trailing teams shot at 13.9 per 90 in "
                            + "the sample vs 8.6 level. The cost is exposure behind you — "
                            + "check your rest defence before committing numbers.";
        } else if (MatchSimulatorEngine.OPTION_HOLD_POSSESSION.equals(optionId)) {
            base = german
                    ? "Den Ball zu halten senkt Tempo und Ermüdung; es schafft Kontrolle, "
                            + "keine Chancen. Nützlich, um eine Führung zu schützen, teuer "
                            + "beim Hinterherlaufen."
                    : "Keeping the ball lowers tempo and fatigue; it creates control, not "
                            + "chances. Useful protecting a lead, costly when chasing.";
        } else if (MatchSimulatorEngine.OPTION_SWITCH_PLAY.equals(optionId)) {
            base = german
                    ? "Verlagern zieht einen stehenden Block auseinander; gegen einen "
                            + "tiefen Block entstehen so in diesem Modell die Chancen. "
                            + "Standard-Phasen liefern trotzdem ~4 von 10 Schüssen."
                    : "Switching stretches a set block; against a low block it is how "
                            + "chances appear in this model. Set-piece phases still supply "
                            + "~4 in 10 shots.";
        } else if (MatchSimulatorEngine.OPTION_ADD_REST_DEFENCE.equals(optionId)) {
            base = german
                    ? "Restverteidigung ist die Versicherung: Sie senkt die Chancen nach "
                            + "Ballverlust, die in diesem Modell die Chancen mit der höchsten "
                            + "Chancenqualität gegen dich sind."
                    : "Rest defence is the insurance: it cuts exposure chances, which are "
                            + "the highest-quality chances against in this model.";
        } else if (MatchSimulatorEngine.OPTION_SUB_FRESH_LEGS.equals(optionId)) {
            base = german
                    ? "Frische Beine senken die Ermüdung, und bei Ermüdung steigen Fouls, "
                            + "Karten und späte Chancen gegen dich (kalibrierte Form)."
                    : "Fresh legs cut fatigue, and fatigue is when fouls, cards and late "
                            + "chances against rise (calibrated shape).";
        } else if (MatchSimulatorEngine.OPTION_GO_LONG.equals(optionId)
                || MatchSimulatorEngine.OPTION_PLAY_THROUGH.equals(optionId)) {
            base = german
                    ? "Der Ball aus dem Pressing heraus entscheidet, ob ihr Pressing seine "
                            + "Pressing-Auslöser gewinnt. Nur eine Aufbau-Idee, und sie "
                            + "stellen sich darauf ein."
                    : "The out-ball decides whether their press wins triggers. One build-up "
                            + "idea only, and they adapt to it.";
        } else if (MatchSimulatorEngine.OPTION_PULL_BACK.equals(optionId)) {
            base = german
                    ? "Zurückziehen tauscht Raum gegen Kartensicherheit bei müden Beinen."
                    : "Pulling back trades territory for card safety with tired legs.";
        } else {
            base = german
                    ? "Das Modell spielen, wie es geschrieben steht: Was es beantwortet, "
                            + "beantwortet es; was es offen lässt, bleibt offen."
                    : "Playing the model as written: what it answers, it answers; what it "
                            + "leaves exposed stays exposed.";
        }
        if (state != null && state.isTrailing()) {
            base += german
                    ? " Wir liegen hinten: Unser Schussvolumen steigt so oder so."
                    : " We are trailing: expect our shot volume to rise either way.";
        } else if (state != null && state.isLeading()) {
            base += german
                    ? " Wir führen: Ihr Raum wächst, ihre Chancenqualität sinkt."
                    : " We are leading: expect their territory to grow and their shot "
                            + "quality to drop.";
        }
        return base;
    }

    /** Stage label for the UI, honest about why hints are shown or hidden. */
    public static String stageLabel(Stage stage, Evidence evidence) {
        return stageLabel(stage, evidence, false);
    }

    /** German twin: same count, du-form. */
    public static String stageLabel(Stage stage, Evidence evidence, boolean german) {
        int n = evidence == null ? 0 : evidence.count;
        switch (stage) {
            case GUIDED:
                return german
                        ? "Geführt — Co-Trainer-Hinweise an (" + n
                                + " bewertete Entscheidungen dieser Art)"
                        : "Guided — assistant-coach hints on (" + n
                                + " scored decisions of this type)";
            case FADING:
                return german
                        ? "Hinweise auf Abruf (" + n + " bewertete Entscheidungen dieser Art)"
                        : "Hints on demand (" + n + " scored decisions of this type)";
            default:
                return german
                        ? "Auf dich gestellt — Hinweise aus (" + n
                                + " bewertete Entscheidungen dieser Art)"
                        : "On your own — hints off (" + n + " scored decisions of this type)";
        }
    }

    // ---- Storage encoding: type=count:rubricSum;type=... ----

    private static String normalise(String decisionType) {
        String t = decisionType == null ? "" : decisionType.trim();
        return t.isEmpty() ? "unknown" : t.replaceAll("[^A-Za-z0-9_-]", "-");
    }

    static Map<String, Evidence> readAll(KeyValueStore store) {
        Map<String, Evidence> out = new LinkedHashMap<>();
        if (store == null) return out;
        String raw;
        try {
            raw = store.get(KEY, "");
        } catch (Exception e) {
            return out;
        }
        if (raw == null || raw.isEmpty()) return out;
        for (String part : raw.split(";")) {
            int eq = part.indexOf('=');
            int colon = part.indexOf(':', eq + 1);
            if (eq <= 0 || colon <= eq) continue;
            try {
                Evidence e = new Evidence();
                e.count = Math.max(0, Integer.parseInt(part.substring(eq + 1, colon).trim()));
                e.rubricSum = Math.max(0.0,
                        Double.parseDouble(part.substring(colon + 1).trim()));
                out.put(part.substring(0, eq), e);
            } catch (NumberFormatException ignored) {
                // A malformed entry is skipped, never invented.
            }
        }
        return out;
    }

    static String encode(Map<String, Evidence> all) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Evidence> entry : all.entrySet()) {
            if (sb.length() > 0) sb.append(';');
            sb.append(entry.getKey()).append('=')
                    .append(entry.getValue().count).append(':')
                    .append(Math.round(entry.getValue().rubricSum * 100.0) / 100.0);
        }
        return sb.toString();
    }
}
