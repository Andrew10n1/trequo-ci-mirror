package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Game model scenario engine, with no Views and no Android types.
 *
 * <ul>
 * <li>G1 consequences: for one trigger in one phase, what each possible action does right away,
 *     how much risk it carries, and how the chosen opponent tends to react.</li>
 * <li>G2 hierarchy and contradiction checker: findings grouped by level (phase, tension,
 *     principle, formation, role), worst first.</li>
 * <li>G3 simulate and compare: play a fixed sequence of triggers through a model, and line up
 *     several models side by side.</li>
 * </ul>
 *
 * Every consequence, reaction and preset is an authored illustration of how a principle tends to
 * play out. None is drawn from match data, and none is validated by an expert: results carry
 * {@link GameLabEngine#CHECKS_REVIEW_STATUS}.
 */
final class GameScenarioEngine {
    static final String REVIEW_STATUS = GameLabEngine.CHECKS_REVIEW_STATUS;

    // ---------------------------------------------------------------- G1 consequences

    private static final Map<String, String> RISK = new LinkedHashMap<>();
    private static final String[] OPP_GROUP_NAMES = {"press", "patient", "direct", "compact"};

    static {
        RISK.put("press", "high");
        RISK.put("dropBlock", "low");
        RISK.put("overload", "medium");
        RISK.put("switchPlay", "medium");
        RISK.put("playThrough", "high");
        RISK.put("longBall", "medium");
        RISK.put("counterPress", "high");
        RISK.put("restDefence", "low");
        RISK.put("directCounter", "medium");
        RISK.put("holdPossession", "low");
        RISK.put("crowdBox", "medium");
        RISK.put("zonalMark", "medium");
        RISK.put("manMark", "medium");
    }

    /** Which reaction group an action belongs to: press, patient, direct or compact. */
    static String actionGroup(String action) {
        switch (action) {
            case "press": case "counterPress": case "overload": case "manMark": return "press";
            case "playThrough": case "holdPossession": case "switchPlay": return "patient";
            case "longBall": case "directCounter": return "direct";
            case "dropBlock": case "restDefence": case "crowdBox": case "zonalMark": return "compact";
            default: throw new IllegalArgumentException("unknown action " + action);
        }
    }

    /** One possible answer to a trigger, with its consequences. */
    static final class Outcome {
        final String phase, trigger, action;
        /** "answered" when the model gives this action for this trigger, "other" when it gives a different one, "none" when it has no answer. */
        final String modelStance;
        final String immediate, risk, reaction, note;
        /** True when the chosen opponent's known weakness is this action. */
        final boolean exploits;

        Outcome(String phase, String trigger, String action, String modelStance, String immediate, String risk,
                String reaction, String note, boolean exploits) {
            this.phase = phase; this.trigger = trigger; this.action = action; this.modelStance = modelStance;
            this.immediate = immediate; this.risk = risk; this.reaction = reaction; this.note = note; this.exploits = exploits;
        }
    }

    /** The action the model gives for this trigger in this phase, or null when it has none. */
    static String answerFor(GameLabEngine.Model m, String phase, String trigger) {
        if (m == null) return null;
        List<GameLabEngine.Principle> ps = m.principles.get(phase);
        if (ps == null) return null;
        for (GameLabEngine.Principle p : ps) if (p.trigger.equals(trigger)) return p.action;
        return null;
    }

    /**
     * Consequences of answering one trigger with one action. {@code oppIndex} is an index into
     * {@link GameLabEngine#OPP_KEYS}, or -1 for no opponent (then no reaction is given).
     */
    static Outcome outcome(GameLabEngine.Model m, String phase, String trigger, String action, int oppIndex) {
        return outcome(m, phase, trigger, action, oppIndex, AnalysisConfidence.german());
    }

    static Outcome outcome(GameLabEngine.Model m, String phase, String trigger, String action, int oppIndex,
                           boolean german) {
        requireKnown(phase, trigger, action);
        if (oppIndex < -1 || oppIndex >= GameLabEngine.OPP_KEYS.length) throw new IllegalArgumentException("unknown opponent " + oppIndex);
        String own = answerFor(m, phase, trigger);
        String stance = own == null ? "none" : own.equals(action) ? "answered" : "other";
        String note;
        if ("answered".equals(stance)) note = GameLabCopy.copy(german, GameLabCopy.C_OUTCOME_NOTE_ANSWERED);
        else if ("other".equals(stance)) note = GameLabCopy.fmt(german, GameLabCopy.C_OUTCOME_NOTE_OTHER,
                GameLabCopy.actionText(own, german));
        else note = GameLabCopy.copy(german, GameLabCopy.C_OUTCOME_NOTE_NONE);

        boolean exploits = oppIndex >= 0 && action.equals(GameLabEngine.OPP_WEAKNESS[oppIndex]);
        String reaction;
        if (oppIndex < 0) reaction = "";
        else if (exploits) reaction = GameLabCopy.fmt(german, GameLabCopy.C_OUTCOME_REACTION_EXPLOITS,
                GameLabCopy.oppName(oppIndex, german));
        else reaction = GameLabCopy.copy(german, GameLabCopy.C_REACTION_HIGH_PRESS_PRESS
                + oppIndex * OPP_GROUP_NAMES.length
                + Arrays.asList(OPP_GROUP_NAMES).indexOf(actionGroup(action)));
        String immediate = GameLabCopy.copy(german, GameLabCopy.C_IMMEDIATE_PRESS
                + GameLabEngine.indexOf(GameLabEngine.ACTIONS, action));
        return new Outcome(phase, trigger, action, stance, immediate, RISK.get(action), reaction, note, exploits);
    }

    /**
     * Every possible answer to one trigger, the model's own answer first, then lower risk first,
     * then list order. The Decision Trainer shows these as its options.
     */
    static List<Outcome> outcomesFor(GameLabEngine.Model m, String phase, String trigger, int oppIndex) {
        return outcomesFor(m, phase, trigger, oppIndex, AnalysisConfidence.german());
    }

    static List<Outcome> outcomesFor(GameLabEngine.Model m, String phase, String trigger, int oppIndex,
                                     boolean german) {
        List<Outcome> out = new ArrayList<>();
        for (String a : GameLabEngine.ACTIONS) out.add(outcome(m, phase, trigger, a, oppIndex, german));
        final List<String> riskOrder = Arrays.asList("low", "medium", "high");
        Collections.sort(out, new Comparator<Outcome>() {
            @Override public int compare(Outcome x, Outcome y) {
                int a = "answered".equals(x.modelStance) ? 0 : 1;
                int b = "answered".equals(y.modelStance) ? 0 : 1;
                if (a != b) return a - b;
                return riskOrder.indexOf(x.risk) - riskOrder.indexOf(y.risk);
            }
        });
        return out;
    }

    private static void requireKnown(String phase, String trigger, String action) {
        if (GameLabEngine.indexOf(GameLabEngine.PHASES, phase) < 0) throw new IllegalArgumentException("unknown phase " + phase);
        if (GameLabEngine.indexOf(GameLabEngine.TRIGGERS, trigger) < 0) throw new IllegalArgumentException("unknown trigger " + trigger);
        if (GameLabEngine.indexOf(GameLabEngine.ACTIONS, action) < 0) throw new IllegalArgumentException("unknown action " + action);
    }

    // ---------------------------------------------------------------- G2 hierarchy and contradictions

    /** Hierarchy levels, highest first: a phase decides which principles can apply, principles decide which formation and roles matter. */
    static final String[] LEVELS = {"phase", "tension", "principle", "formation", "role"};

    /** One problem, placed at a level of the hierarchy. {@code severity} is "high", "med" or "low". */
    static final class Finding {
        final String level, severity, title, detail;
        Finding(String level, String severity, String title, String detail) {
            this.level = level; this.severity = severity; this.title = title; this.detail = detail;
        }
    }

    /** Authored cross-phase tensions: {phaseA, actionA, phaseB, actionB}. Not contradictions, so they are "low".
     *  Title/detail copy: GameLabCopy C_TENSION_*. */
    private static final String[][] TENSIONS = {
            {"attack", "holdPossession", "transAtt", "directCounter"}
    };

    /**
     * Every structural problem, grouped by level in hierarchy order, then worst first. Reuses the
     * engine's own trigger-conflict, wrong-phase, spot and role checks, and adds the phase-level
     * gaps and cross-phase tensions.
     */
    static List<Finding> contradictions(GameLabEngine.Model m) {
        return contradictions(m, AnalysisConfidence.german());
    }

    static List<Finding> contradictions(GameLabEngine.Model m, boolean german) {
        List<Finding> out = new ArrayList<>();
        boolean empty = true;
        for (String ph : GameLabEngine.PHASES) {
            if (!m.principles.get(ph).isEmpty() || !"4-3-3".equals(m.formation.get(ph))) empty = false;
        }
        if (empty) {
            out.add(new Finding("phase", "high",
                    GameLabCopy.copy(german, GameLabCopy.C_VALIDATE_EMPTY_TITLE),
                    GameLabCopy.copy(german, GameLabCopy.C_CONTRADICTIONS_EMPTY_DETAIL)));
            return out;
        }
        addAll(out, "principle", GameLabEngine.triggerConflictFlags(m, german));
        addAll(out, "principle", GameLabEngine.wrongPhaseFlags(m, german));
        addAll(out, "formation", GameLabEngine.duplicateSpotFlags(m, german));
        addAll(out, "role", GameLabEngine.misplacedRoleFlags(m, german));
        for (String ph : GameLabEngine.PHASES) {
            if (m.principles.get(ph).isEmpty() && !"setPiece".equals(ph)) {
                out.add(new Finding("phase", "low",
                        GameLabCopy.fmt(german, GameLabCopy.C_VALIDATE_NO_PRINCIPLES_TITLE,
                                GameLabCopy.phaseName(ph, german)),
                        GameLabCopy.copy(german, GameLabCopy.C_VALIDATE_NO_PRINCIPLES_WHY)));
            }
        }
        for (String[] t : TENSIONS) {
            if (m.has(t[0], t[1]) && m.has(t[2], t[3])) {
                out.add(new Finding("tension", "low",
                        GameLabCopy.copy(german, GameLabCopy.C_TENSION_TITLE),
                        GameLabCopy.copy(german, GameLabCopy.C_TENSION_DETAIL)));
            }
        }
        Collections.sort(out, new Comparator<Finding>() {
            @Override public int compare(Finding x, Finding y) {
                int lx = Arrays.asList(LEVELS).indexOf(x.level), ly = Arrays.asList(LEVELS).indexOf(y.level);
                if (lx != ly) return lx - ly;
                return severityRank(x.severity) - severityRank(y.severity);
            }
        });
        return out;
    }

    private static int severityRank(String s) {
        return "high".equals(s) ? 0 : "med".equals(s) ? 1 : 2;
    }

    private static void addAll(List<Finding> out, String level, List<String[]> flags) {
        for (String[] f : flags) out.add(new Finding(level, f[0], f[1], f[2]));
    }

    // ---------------------------------------------------------------- G3 simulate and compare

    /** The fixed sequence used to simulate and compare models: {phase, trigger}. Each trigger fits its phase. */
    static final String[][] SAMPLE_SEQUENCE = {
            {"buildUp", "goalKick"},
            {"defend", "backPass"},
            {"transDef", "ballLoss"},
            {"transAtt", "ballWon"},
            {"setPiece", "setPieceAgainst"}
    };

    /** One played trigger. {@code outcome} is null when the model has no answer (a gap). */
    static final class Step {
        final String phase, trigger;
        final Outcome outcome;
        Step(String phase, String trigger, Outcome outcome) { this.phase = phase; this.trigger = trigger; this.outcome = outcome; }
    }

    /** A simulated run. When {@code ready} is false, no steps were played: {@code refusal} says why. */
    static final class Run {
        final boolean ready;
        final String refusal;
        final List<Step> steps = new ArrayList<>();
        int answered;
        int gaps;
        Run(boolean ready, String refusal) { this.ready = ready; this.refusal = refusal; }
    }

    /** Plays each {phase, trigger} in order through the model. Refuses a model with a blocking issue. */
    static Run simulate(GameLabEngine.Model m, int oppIndex, String[][] events) {
        return simulate(m, oppIndex, events, AnalysisConfidence.german());
    }

    static Run simulate(GameLabEngine.Model m, int oppIndex, String[][] events, boolean german) {
        if (!GameLabEngine.readyForSimulation(m)) {
            return new Run(false, GameLabCopy.copy(german, GameLabCopy.C_SIMULATE_REFUSAL));
        }
        Run run = new Run(true, "");
        for (String[] e : events) {
            String action = answerFor(m, e[0], e[1]);
            if (action == null) {
                run.steps.add(new Step(e[0], e[1], null));
                run.gaps++;
            } else {
                run.steps.add(new Step(e[0], e[1], outcome(m, e[0], e[1], action, oppIndex, german)));
                run.answered++;
            }
        }
        return run;
    }

    /** One model's line in a comparison. */
    static final class Row {
        final String name, weakest;
        final boolean ready;
        final int covered, partial, exposed, na, highIssues, contradictions, answered, gaps;
        Row(String name, boolean ready, int covered, int partial, int exposed, int na, String weakest,
                int highIssues, int contradictions, int answered, int gaps) {
            this.name = name; this.ready = ready; this.covered = covered; this.partial = partial; this.exposed = exposed;
            this.na = na; this.weakest = weakest; this.highIssues = highIssues; this.contradictions = contradictions;
            this.answered = answered; this.gaps = gaps;
        }
    }

    /** Several models side by side, in map order, on the same stress tests and the same sample sequence. */
    static List<Row> compare(Map<String, GameLabEngine.Model> models, int oppIndex) {
        return compare(models, oppIndex, AnalysisConfidence.german());
    }

    static List<Row> compare(Map<String, GameLabEngine.Model> models, int oppIndex, boolean german) {
        List<Row> rows = new ArrayList<>();
        for (Map.Entry<String, GameLabEngine.Model> e : models.entrySet()) {
            GameLabEngine.Model m = e.getValue();
            int covered = 0, partial = 0, exposed = 0, na = 0;
            for (GameLabEngine.Result r : GameLabEngine.runAll(m, false)) {
                if ("covered".equals(r.status)) covered++;
                else if ("partial".equals(r.status)) partial++;
                else if ("exposed".equals(r.status)) exposed++;
                else na++;
            }
            int high = 0;
            for (String[] v : GameLabEngine.validate(m, false)) if ("high".equals(v[0])) high++;
            Run run = simulate(m, oppIndex, SAMPLE_SEQUENCE, german);
            rows.add(new Row(e.getKey(), run.ready, covered, partial, exposed, na, GameLabEngine.weakestPhase(m),
                    high, contradictions(m, german).size(), run.answered, run.ready ? run.gaps : SAMPLE_SEQUENCE.length));
        }
        return rows;
    }

    // ---------------------------------------------------------------- authored presets for comparison

    static final String[] PRESET_KEYS = {"possession", "counter", "press"};
    /** Canonical English preset names; display via presetName(index, german). */
    static final String[] PRESET_NAMES = {"Possession", "Counter-attack", "High press"};

    static String presetName(int index, boolean german) {
        return GameLabCopy.presetName(index, german);
    }

    /**
     * Illustrative, authored models for the three philosophies, for side-by-side comparison.
     * They are starting points for a coach to test, not recommendations.
     */
    static GameLabEngine.Model preset(String key) {
        GameLabEngine.Model m = new GameLabEngine.Model();
        if ("possession".equals(key)) {
            m.add("buildUp", "goalKick", "playThrough");
            m.add("buildUp", "keeperHolds", "longBall");
            m.add("defend", "opponentTurns", "press");
            m.add("defend", "poorTouch", "dropBlock");
            m.add("transDef", "ballLoss", "counterPress");
            m.add("transAtt", "ballWon", "holdPossession");
            m.add("attack", "opponentOverload", "overload");
            m.roles.get("transDef").put(6, "holdingSix");
        } else if ("counter".equals(key)) {
            m.formation.put("attack", "4-2-3-1");
            m.add("buildUp", "goalKick", "longBall");
            m.add("defend", "poorTouch", "dropBlock");
            m.add("transDef", "ballLoss", "restDefence");
            m.add("transAtt", "ballWon", "directCounter");
            m.add("attack", "opponentOverload", "directCounter");
            m.roles.get("transDef").put(6, "holdingSix");
        } else if ("press".equals(key)) {
            m.add("buildUp", "goalKick", "playThrough");
            m.add("buildUp", "keeperHolds", "longBall");
            m.add("defend", "opponentTurns", "press");
            m.add("defend", "backPass", "press");
            m.add("transDef", "ballLoss", "counterPress");
            m.add("attack", "opponentOverload", "overload");
            m.roles.get("transDef").put(6, "holdingSix");
        } else {
            throw new IllegalArgumentException("unknown preset " + key);
        }
        return m;
    }
}
