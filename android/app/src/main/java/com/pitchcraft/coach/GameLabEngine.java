package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * Game Model engine (Android port of js/gm-sim.js + js/gm-scenarios.js). Pure Java, no Android imports.
 * Qualitative and explainable: no scores and no win probabilities. Status says whether the written model
 * contains an answer to a situation, not whether a team would succeed in a match.
 *
 * <p>Scoring lane (4 Dec 2026): every scenario names the model phases it stress-tests
 * ({@link Scenario#phases}) and whether it is grounded in a real match ({@link Scenario#grounded}).
 * Six scenarios are authored, not grounded. One — ht-lead-21, France 2-1 up at half-time of the
 * 2018 World Cup final — is grounded in the StatsBomb Open Data sample the data lane ports from
 * PR #10 (78 events; the sample keeps every shot). No further scenario is labelled grounded
 * without a real dataset behind it; inventing a "real" match would be worse than labelling the gap.
 * Results are stored per scenario under {@link #RESULTS_KEY} (see GameLabScreen), so the
 * competency model can count covered/exposed scenarios and require cover per phase.
 */
final class GameLabEngine {
    /** Stored stress-test results: {scenarioId: {status, open, at}}. Written by GameLabScreen. */
    static final String RESULTS_KEY = "gamelab.results.v1";
    static final String[] PHASES = {"buildUp", "attack", "defend", "transAtt", "transDef", "setPiece"};
    static final String[] PHASE_NAMES = {"Build-up", "Attack", "Defend", "Win the ball", "Lose the ball", "Set pieces"};
    static final String[] FORMATIONS = {"4-3-3", "4-2-3-1", "3-5-2", "4-4-2", "5-3-2"};
    static final String[] TRIGGERS = {"backPass", "poorTouch", "wideReceiver", "ballLoss", "ballWon", "goalKick", "keeperHolds", "opponentTurns", "setPieceFor", "setPieceAgainst", "opponentOverload"};
    static final String[] TRIGGER_TEXT = {"opponent plays a back pass", "opponent has a poor touch", "ball goes to a wide player", "we lose the ball", "we win the ball", "goal kick", "keeper holds the ball", "opponent turns towards goal", "we win a set piece", "they win a set piece", "opponent overloads one side"};
    static final String[] ACTIONS = {"press", "dropBlock", "overload", "switchPlay", "playThrough", "longBall", "counterPress", "restDefence", "directCounter", "holdPossession", "crowdBox", "zonalMark", "manMark"};
    static final String[] ACTION_TEXT = {"press the ball", "drop into a low block", "overload the ball side", "switch play", "play through the lines", "go long to a target", "counter-press", "keep rest defence", "counter directly", "keep the ball", "crowd the box", "defend zonally", "mark man to man"};
    /** German twins of {@link #ACTION_TEXT} (german-actiontext), same order;
     *  wording matches the established GameLabCopy action table. */
    static final String[] ACTION_TEXT_DE = {"den Ball pressen", "in einen tiefen Block fallen", "die Ballseite überladen", "das Spiel verlagern", "durch die Linien spielen", "lang auf einen Zielspieler spielen", "Gegenpressing spielen", "Restverteidigung halten", "direkt kontern", "den Ball halten", "den Strafraum besetzen", "im Raum verteidigen", "Mann gegen Mann decken"};

    /** Display text for an action index; English unless {@code german}. */
    static String actionText(int index, boolean german) {
        return (german ? ACTION_TEXT_DE : ACTION_TEXT)[index];
    }

    /** Display text for an action id; unknown ids pass through unchanged. */
    static String actionText(String action, boolean german) {
        int i = indexOf(ACTIONS, action);
        return i < 0 ? action : actionText(i, german);
    }

    static final String[] ROLES = {"sweeperKeeper", "invertedFB", "holdingSix", "ballWinner", "falseNine", "widePlayer", "pressLeader", "coverDefender", "setPieceTaker", "aerialThreat"};
    static final String[] ROLE_TEXT = {"Sweeper keeper", "Inverted full-back", "Holding six", "Ball-winning midfielder", "False nine", "Wide threat", "Press leader", "Cover defender", "Set-piece taker", "Aerial threat"};
    static final int COVER_MAX_X = 40;

    /** Opponent: name, line height (0..1) */
    static final String[] OPP_KEYS = {"highPress", "lowBlock", "counter", "possession"};
    static final String[] OPP_NAMES = {"High-press team", "Low block", "Counter-attacking", "Possession team"};
    static final double[] OPP_LINE = {0.8, 0.25, 0.4, 0.6};
    static final String[] OPP_WEAKNESS = {"longBall", "switchPlay", "restDefence", "directCounter"};

    private static final Map<String, int[][]> POSITIONS = new LinkedHashMap<>();
    static {
        POSITIONS.put("4-3-3", new int[][]{{8,32},{20,10},{18,24},{18,40},{20,54},{34,22},{34,32},{34,42},{52,14},{56,32},{52,50}});
        POSITIONS.put("4-4-2", new int[][]{{8,32},{20,10},{18,24},{18,40},{20,54},{36,12},{36,26},{36,38},{36,52},{52,26},{52,38}});
        POSITIONS.put("3-5-2", new int[][]{{8,32},{18,18},{16,32},{18,46},{32,8},{34,22},{34,32},{34,42},{32,56},{54,28},{54,38}});
        POSITIONS.put("4-2-3-1", new int[][]{{8,32},{20,10},{18,24},{18,40},{20,54},{30,26},{30,38},{44,18},{44,32},{44,46},{56,32}});
        POSITIONS.put("5-3-2", new int[][]{{8,32},{18,8},{16,20},{15,32},{16,44},{18,56},{34,22},{34,32},{34,42},{54,28},{54,38}});
    }

    static int[][] positions(String formation) {
        int[][] p = POSITIONS.get(formation);
        return p != null ? p : POSITIONS.get("4-3-3");
    }

    /** Opponent shape for drawing: fixed 4-4-2 mirrored, deeper for a lower line. */
    static float[][] opponentPositions(int oppIndex) { return opponentPositions(oppIndex, "4-4-2"); }

    static float[][] opponentPositions(int oppIndex, String form) {
        double k = 0.55 + 0.45 * OPP_LINE[oppIndex];
        int[][] base = positions(form);
        float[][] out = new float[base.length][2];
        for (int i = 0; i < base.length; i++) {
            out[i][0] = (float) (100 - base[i][0] * k);
            out[i][1] = base[i][1];
        }
        return out;
    }

    static int indexOf(String[] arr, String v) {
        for (int i = 0; i < arr.length; i++) if (arr[i].equals(v)) return i;
        return -1;
    }

    /**
     * Expert-review state of every stress-test check (audit fix #9). Each check is the build's
     * authored judgment, not validated expert grading: no reviewer has signed any of them, so each
     * row records status "authored-not-validated" with no reviewer and no date, rather than
     * inventing a review. When a check is reviewed, its row is updated with the reviewer's name and
     * the date — the status string is the only thing a caller should ever read to decide whether a
     * check is validated.
     */
    static final String CHECKS_REVIEW_STATUS = "authored-not-validated";

    /** One row per check: {scenario id, check question, review status, reviewer, reviewed date}. */
    static List<String[]> checkReviews() {
        List<String[]> out = new ArrayList<>();
        for (Scenario sc : SCENARIOS) {
            for (Check c : sc.checks) out.add(new String[]{sc.id, c.question, CHECKS_REVIEW_STATUS, "", ""});
        }
        return out;
    }

    static final class Principle {
        final String trigger;
        final String action;
        Principle(String trigger, String action) { this.trigger = trigger; this.action = action; }
        /** Canonical English (embedded in English chrome and the Coach K summary);
         *  German display via GameLabCopy.principleText(this, true). */
        String text() { return GameLabCopy.principleText(this, false); }
    }

    static final class Model {
        final Map<String, String> formation = new LinkedHashMap<>();
        final Map<String, List<Principle>> principles = new LinkedHashMap<>();
        final Map<String, Map<Integer, String>> roles = new LinkedHashMap<>();
        /** Dragged starting positions per phase: player index to {x, y}. Missing means the formation slot. */
        final Map<String, Map<Integer, int[]>> pos = new LinkedHashMap<>();

        /** Opponent shape per phase (display context). Missing means 4-4-2. */
        final Map<String, String> opp = new LinkedHashMap<>();

        String oppShape(String phase) { String o = opp.get(phase); return o != null ? o : "4-4-2"; }

        Model() {
            for (String p : PHASES) {
                pos.put(p, new TreeMap<Integer, int[]>());
                formation.put(p, "4-3-3");
                principles.put(p, new ArrayList<Principle>());
                roles.put(p, new TreeMap<Integer, String>());
            }
        }

        void add(String phase, String trigger, String action) {
            if (!principles.containsKey(phase)) throw new IllegalArgumentException("unknown phase " + phase);
            if (indexOf(TRIGGERS, trigger) < 0) throw new IllegalArgumentException("unknown trigger " + trigger);
            if (indexOf(ACTIONS, action) < 0) throw new IllegalArgumentException("unknown action " + action);
            principles.get(phase).add(new Principle(trigger, action));
        }

        /** Where each player starts in a phase: the formation slot unless the coach dragged the player. */
        int[][] effective(String phase) {
            int[][] base = positions(formation.get(phase));
            int[][] out = new int[base.length][];
            for (int i = 0; i < base.length; i++) {
                int[] moved = pos.get(phase).get(i);
                out[i] = moved != null ? moved : base[i];
            }
            return out;
        }

        boolean has(String phase, String action) {
            for (Principle p : principles.get(phase)) if (p.action.equals(action)) return true;
            return false;
        }

        boolean anyHas(String action) {
            for (String ph : PHASES) if (has(ph, action)) return true;
            return false;
        }

        /** A role only counts on a slot where it makes sense: sweeper keeper on slot 0, every other role on an outfield slot. */
        static boolean roleSlotOk(String role, int slot) { return "sweeperKeeper".equals(role) ? slot == 0 : slot > 0; }

        boolean hasRole(String role) {
            for (String ph : PHASES) if (hasRole(role, ph)) return true;
            return false;
        }

        /** Roles are set per phase, so a scenario about one phase should only count a role set in that phase. */
        boolean hasRole(String role, String phase) {
            for (Map.Entry<Integer, String> e : roles.get(phase).entrySet()) if (role.equals(e.getValue()) && roleSlotOk(role, e.getKey())) return true;
            return false;
        }

        /** Roles on impossible slots, as {phase, player number, role}. */
        List<String[]> misplacedRoles() {
            List<String[]> out = new ArrayList<>();
            for (String ph : PHASES) for (Map.Entry<Integer, String> e : roles.get(ph).entrySet())
                if (!roleSlotOk(e.getValue(), e.getKey())) out.add(new String[]{ph, String.valueOf(e.getKey() + 1), e.getValue()});
            return out;
        }

        /** True when a principle with this action uses one of these triggers in the phase. */
        boolean hasOn(String phase, String action, String... triggers) {
            for (Principle p : principles.get(phase)) if (p.action.equals(action) && Arrays.asList(triggers).contains(p.trigger)) return true;
            return false;
        }

        static final String[] PRESS_TRIGGERS = {"backPass", "poorTouch", "wideReceiver", "opponentTurns", "keeperHolds", "goalKick"};

        /** A defensive press needs an opponent cue. Our own ball loss or win is not a pressing cue. */
        boolean withTrigger(String phase, String action) {
            if ("defend".equals(phase) && "press".equals(action)) return hasOn("defend", "press", PRESS_TRIGGERS);
            return has(phase, action);
        }

        /** Cover roles that count (start deep in the phase's shape) and ones that do not (advanced start). */
        void coverRoles(List<String> valid, List<String> invalid) {
            for (String ph : PHASES) {
                int[][] pts = effective(ph);
                for (Map.Entry<Integer, String> e : roles.get(ph).entrySet()) {
                    String r = e.getValue();
                    if (!r.equals("holdingSix") && !r.equals("coverDefender")) continue;
                    int i = e.getKey();
                    boolean ok = i > 0 && i < pts.length && pts[i][0] <= COVER_MAX_X;
                    String d = "Player " + (i + 1) + " has the " + ROLE_TEXT[indexOf(ROLES, r)].toLowerCase(java.util.Locale.ROOT) + " role in " + ph;
                    if (ok) valid.add(d); else invalid.add(d);
                }
            }
        }

        boolean coverDeclared() { return anyHas("restDefence"); }

        boolean coverProvided() {
            if (coverDeclared()) return true;
            List<String> v = new ArrayList<>(), inv = new ArrayList<>();
            coverRoles(v, inv);
            return !v.isEmpty();
        }

        String coverNote() { return coverNote(AnalysisConfidence.german()); }
        String coverNote(boolean german) { return GameLabFindings.coverNote(this, german); }

        /** Compact storage form: phase;formation;trigger:action,...;idx=role,... per line. */
        String serialize() {
            StringBuilder sb = new StringBuilder();
            for (String ph : PHASES) {
                sb.append(ph).append(';').append(formation.get(ph)).append(';');
                boolean first = true;
                for (Principle p : principles.get(ph)) { if (!first) sb.append(','); sb.append(p.trigger).append(':').append(p.action); first = false; }
                sb.append(';');
                first = true;
                for (Map.Entry<Integer, String> e : roles.get(ph).entrySet()) { if (!first) sb.append(','); sb.append(e.getKey()).append('=').append(e.getValue()); first = false; }
                sb.append(';');
                first = true;
                for (Map.Entry<Integer, int[]> e : pos.get(ph).entrySet()) { if (!first) sb.append(','); sb.append(e.getKey()).append('=').append(e.getValue()[0]).append('/').append(e.getValue()[1]); first = false; }
                sb.append(';').append(oppShape(ph));
                sb.append('\n');
            }
            return sb.toString();
        }

        static Model parse(String s) {
            Model m = new Model();
            if (s == null || s.isEmpty()) return m;
            for (String line : s.split("\n")) {
                String[] f = line.split(";", -1);
                if (f.length < 4 || !m.principles.containsKey(f[0])) continue;
                if (indexOf(FORMATIONS, f[1]) >= 0) m.formation.put(f[0], f[1]);
                if (!f[2].isEmpty()) for (String pr : f[2].split(",")) {
                    String[] t = pr.split(":");
                    if (t.length == 2 && indexOf(TRIGGERS, t[0]) >= 0 && indexOf(ACTIONS, t[1]) >= 0) m.principles.get(f[0]).add(new Principle(t[0], t[1]));
                }
                if (!f[3].isEmpty()) for (String r : f[3].split(",")) {
                    String[] t = r.split("=");
                    try { if (t.length == 2 && indexOf(ROLES, t[1]) >= 0) m.roles.get(f[0]).put(Integer.parseInt(t[0]), t[1]); } catch (NumberFormatException ignored) { /* Skip the corrupt role entry, keep parsing the rest of the model. */ }
                }
                if (f.length > 5 && indexOf(FORMATIONS, f[5]) >= 0) m.opp.put(f[0], f[5]);
                if (f.length > 4 && !f[4].isEmpty()) for (String r : f[4].split(",")) {
                    String[] t = r.split("=");
                    try {
                        if (t.length != 2) continue;
                        String[] xy = t[1].split("/");
                        int i = Integer.parseInt(t[0]), x = Integer.parseInt(xy[0]), y = Integer.parseInt(xy[1]);
                        if (i >= 0 && i < 11) m.pos.get(f[0]).put(i, new int[]{Math.max(3, Math.min(97, x)), Math.max(3, Math.min(61, y))});
                    } catch (RuntimeException ignored) { /* Skip the corrupt position entry, keep parsing the rest of the model. */ }
                }
            }
            return m;
        }
    }

    static String phaseName(String phase) {
        int i = indexOf(PHASES, phase);
        return i < 0 ? phase : PHASE_NAMES[i];
    }

    /**
     * The phases a trigger can describe. A trigger about a moment that cannot happen in a phase
     * does not belong there: a goal kick only happens while building up, losing the ball only
     * matters in the transition to defence, and a set piece only happens in the set-piece phase.
     * Two opponent moments also happen while attacking — the ball going to a wide player, and the
     * opponent overloading one side — so those two triggers fit the attack phase as well as
     * defence (a back pass or a poor touch still cannot happen while we have the ball).
     * Unknown triggers fit everywhere, so old saves never break on a new word.
     */
    static String[] fittingPhases(String trigger) {
        switch (trigger) {
            case "goalKick": case "keeperHolds": return new String[]{"buildUp"};
            case "ballLoss": return new String[]{"transDef"};
            case "ballWon": return new String[]{"transAtt"};
            case "setPieceFor": case "setPieceAgainst": return new String[]{"setPiece"};
            case "backPass": case "poorTouch": case "opponentTurns": return new String[]{"defend", "transDef", "setPiece"};
            case "wideReceiver": case "opponentOverload": return new String[]{"defend", "transDef", "setPiece", "attack"};
            default: return PHASES;
        }
    }

    static boolean triggerFitsPhase(String phase, String trigger) {
        for (String p : fittingPhases(trigger)) if (p.equals(phase)) return true;
        return false;
    }

    /** Display names of the phases a trigger fits, e.g. "Build-up" or "Defend, Lose the ball". */
    static String fittingPhaseNames(String trigger) {
        String[] phases = fittingPhases(trigger);
        StringBuilder sb = new StringBuilder();
        for (String p : phases) { if (sb.length() > 0) sb.append(", "); sb.append(phaseName(p)); }
        return sb.toString();
    }

    static String fittingPhaseNames(String trigger, boolean german) {
        return GameLabCopy.fittingPhaseNames(trigger, german);
    }

    /** One trigger answered two different ways in the same phase, as {phase, trigger, "action1, action2"}. */
    static List<String[]> triggerConflicts(Model m) { return triggerConflicts(m, false); }
    static List<String[]> triggerConflicts(Model m, boolean german) {
        return GameLabFindings.triggerConflicts(m, german);
    }

    /** Principles whose trigger cannot happen in the phase they sit in, as {phase, trigger, action}. */
    static List<String[]> wrongPhasePrinciples(Model m) {
        List<String[]> out = new ArrayList<>();
        for (String ph : PHASES) for (Principle p : m.principles.get(ph))
            if (!triggerFitsPhase(ph, p.trigger)) out.add(new String[]{ph, p.trigger, p.action});
        return out;
    }

    /** Two players dragged to the same spot in a phase, as {phase, playerA, playerB} (1-based numbers). Formation slots are always distinct, so only a drag can do this. */
    static List<String[]> duplicateSpots(Model m) {
        List<String[]> out = new ArrayList<>();
        for (String ph : PHASES) {
            int[][] pts = m.effective(ph);
            for (int i = 0; i < pts.length; i++) for (int j = i + 1; j < pts.length; j++)
                if (pts[i][0] == pts[j][0] && pts[i][1] == pts[j][1]) out.add(new String[]{ph, String.valueOf(i + 1), String.valueOf(j + 1)});
        }
        return out;
    }

    /** Finding builders live in GameLabFindings (EN/DE); no-flag forms follow device locale. */
    static List<String[]> triggerConflictFlags(Model m) { return triggerConflictFlags(m, AnalysisConfidence.german()); }
    static List<String[]> triggerConflictFlags(Model m, boolean german) {
        return GameLabFindings.triggerConflictFlags(m, german);
    }

    static List<String[]> duplicateSpotFlags(Model m) { return duplicateSpotFlags(m, AnalysisConfidence.german()); }
    static List<String[]> duplicateSpotFlags(Model m, boolean german) {
        return GameLabFindings.duplicateSpotFlags(m, german);
    }

    static List<String[]> wrongPhaseFlags(Model m) { return wrongPhaseFlags(m, AnalysisConfidence.german()); }
    static List<String[]> wrongPhaseFlags(Model m, boolean german) {
        return GameLabFindings.wrongPhaseFlags(m, german);
    }

    static List<String[]> wrongPhaseSummaryFlags(Model m) { return wrongPhaseSummaryFlags(m, AnalysisConfidence.german()); }
    static List<String[]> wrongPhaseSummaryFlags(Model m, boolean german) {
        return GameLabFindings.wrongPhaseSummaryFlags(m, german);
    }

    static List<String[]> misplacedRoleFlags(Model m) { return misplacedRoleFlags(m, AnalysisConfidence.german()); }
    static List<String[]> misplacedRoleFlags(Model m, boolean german) {
        return GameLabFindings.misplacedRoleFlags(m, german);
    }

    /**
     * Model validation: every structural problem in the model, worst first. Each entry is
     * {severity, title, why, tryIt} with severity "high", "med" or "low" — the same shape
     * {@link #critique} returns, so one renderer shows both. "high" blocks simulation:
     * {@link #readyForSimulation} is false while any high issue stands. An empty model reports
     * only its one high issue, not a list of empty phases on top of it.
     */
    static List<String[]> validate(Model m) { return validate(m, AnalysisConfidence.german()); }
    static List<String[]> validate(Model m, boolean german) {
        return GameLabFindings.validate(m, german);
    }

    /**
     * True when the Match Simulator can run on this model: no blocking ("high") issue, and at
     * least one principle in build-up and in defence. Other phases may be empty — the simulator
     * reads what is there. This is the same test the simulator's own setup applies to an empty
     * model (no principles anywhere, every phase still 4-3-3), plus the build-up and defence
     * minimum a simulation needs to answer its first situations.
     */
    static boolean readyForSimulation(Model m) {
        if (m == null) return false;
        for (String[] v : validate(m, false)) if ("high".equals(v[0])) return false;
        return !m.principles.get("buildUp").isEmpty() && !m.principles.get("defend").isEmpty();
    }

    /** Principle counts per phase, in {@link #PHASES} order. */
    static int[] principlesPerPhase(Model m) {
        int[] out = new int[PHASES.length];
        for (int i = 0; i < PHASES.length; i++) out[i] = m.principles.get(PHASES[i]).size();
        return out;
    }

    // ---- Stress tests ----
    static final class Check {
        final String question; final boolean key; final String ifPass; final String ifFail; final java.util.function.Predicate<Model> pass;
        Check(String q, boolean key, java.util.function.Predicate<Model> pass, String ifPass, String ifFail) { this.question = q; this.key = key; this.pass = pass; this.ifPass = ifPass; this.ifFail = ifFail; }
    }

    static final class Scenario {
        final String id, title, situation, oppKey; final String[] assumptions; final String[] lessons; final List<Check> checks = new ArrayList<>();
        Scenario(String id, String oppKey, String title, String situation, String[] assumptions, String[] lessons) { this.id = id; this.oppKey = oppKey; this.title = title; this.situation = situation; this.assumptions = assumptions; this.lessons = lessons; }
        Scenario check(Check c) { checks.add(c); return this; }
        /** Group this scenario belongs to for the assessed-practice view: "set-piece", "red-card", "game-state", "transition" or "build-up". Null when ungrouped. */
        String tag;
        Scenario tag(String t) { tag = t; return this; }
        /** The phase this scenario primarily tests, for the weakest-phase analysis. Every scenario has one. */
        String focus;
        Scenario focus(String f) { focus = f; if (phases.length == 0) phases = new String[]{f}; return this; }
        /** Model phases this scenario stress-tests. A phase counts as demonstrated only when at
         * least one scenario covering it returns "covered" (see coveredPhases). */
        String[] phases = {};
        Scenario phases(String... p) { this.phases = p == null ? new String[]{} : p; return this; }
        /** True when the situation is drawn from a real match (StatsBomb event sequence or
         * equivalent), with the source recorded in groundedNote. False for the authenticated
         * scenarios; true for ht-lead-21 (France v Croatia 2018, via the PR #10 sample). */
        boolean grounded = false;
        String groundedNote = "Authored situation, not drawn from a real match.";
        Scenario grounded(String source, String matchRef) {
            this.grounded = true;
            this.groundedNote = "Grounded in " + matchRef + " (" + source + ").";
            return this;
        }
        java.util.function.Predicate<Model> applies; String naText;
        /** The situation only makes sense when this holds for the model. Otherwise the result is "na" (not tested). */
        Scenario appliesWhen(java.util.function.Predicate<Model> p, String naText) { this.applies = p; this.naText = naText; return this; }
    }

    static Scenario byId(String id) {
        if (id == null) return null;
        for (Scenario s : SCENARIOS) if (s.id.equals(id)) return s;
        return null;
    }

    /** Stored results, parsed best-effort: an unreadable blob is no results, never a crash. */
    static JSONObject parseResults(String raw) {
        try {
            if (raw == null || raw.trim().isEmpty()) return new JSONObject();
            return new JSONObject(raw);
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    /** How many stored results have this status ("covered" / "partial" / "exposed" / "na"). */
    static int countStatus(JSONObject results, String status) {
        if (results == null) return 0;
        int n = 0;
        java.util.Iterator<String> keys = results.keys();
        while (keys.hasNext()) {
            JSONObject r = results.optJSONObject(keys.next());
            if (r != null && status.equals(r.optString("status"))) n++;
        }
        return n;
    }

    /** Model phases with at least one stored "covered" scenario. */
    static java.util.Set<String> coveredPhases(JSONObject results) {
        java.util.Set<String> out = new java.util.TreeSet<>();
        if (results == null) return out;
        java.util.Iterator<String> keys = results.keys();
        while (keys.hasNext()) {
            String id = keys.next();
            JSONObject r = results.optJSONObject(id);
            if (r == null || !"covered".equals(r.optString("status"))) continue;
            Scenario s = byId(id);
            if (s == null) continue;
            for (String p : s.phases) out.add(p);
        }
        return out;
    }

    /** Rubric v2 reasoning checks for the Decision Trainer (same contract as DecisionEngine.reasoningChecks:
     * cue, cost, change, opponent), scored through DecisionEngine so both screens share one strength scale. */
    static JSONObject reasoningChecks(Model m, int oppIndex) {
        JSONObject checks = new JSONObject();
        boolean cue = false, cost = false, change = false, opponent = false;
        try {
            if (m != null) {
                for (String ph : PHASES) {
                    for (Principle p : m.principles.get(ph)) {
                        if (Arrays.asList(Model.PRESS_TRIGGERS).contains(p.trigger)) { cue = true; break; }
                    }
                    if (cue) break;
                }
                cost = m.coverProvided();
                change = m.principles.get("buildUp").size() >= 2;
                if (oppIndex >= 0 && oppIndex < OPP_WEAKNESS.length) {
                    String w = OPP_WEAKNESS[oppIndex];
                    opponent = "restDefence".equals(w) ? m.coverProvided() : m.anyHas(w);
                }
            }
            checks.put("cue", cue);
            checks.put("cost", cost);
            checks.put("change", change);
            checks.put("opponent", opponent);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        int score = 0;
        for (String k : DecisionEngine.REASONING_CHECKS) if (checks.optBoolean(k)) score++;
        return DecisionEngine.obj("checks", checks, "score", score, "strength", DecisionEngine.reasoningStrength(score));
    }

    static final class Step { final String label; final String text; final Boolean ok; Step(String l, String t, Boolean ok) { label = l; text = t; this.ok = ok; } }

    static final class Result {
        final Scenario scenario; final String status; final List<Step> steps = new ArrayList<>(); final List<String> open = new ArrayList<>();
        /** Whether the scenario is grounded in a real match (see Scenario.grounded). */
        final boolean grounded;
        Result(Scenario s, String status) { this.scenario = s; this.status = status; this.grounded = s != null && s.grounded; }
        String statusLabel() { return statusLabel(AnalysisConfidence.german()); }
        String statusLabel(boolean german) { return GameLabFindings.statusLabel(status, german); }
    }

    static final List<Scenario> SCENARIOS = new ArrayList<>();
    static {
        SCENARIOS.add(new Scenario("hp-buildup", "highPress", "Goal kick against a high press",
                "Their front three push up and mark your centre-backs and pivot. Your keeper has the ball.",
                new String[]{"Their press is man-oriented on your first line.", "Your players are comfortable on the ball under pressure (not assessed here)."},
                new String[]{"l1-3", "l4-114"})
                .check(new Check("Do you have a planned way out of the press?", true, m -> m.hasOn("buildUp", "playThrough", "goalKick", "keeperHolds") || m.hasOn("buildUp", "longBall", "goalKick", "keeperHolds"),
                        "Your build-up names how the ball leaves the first line.", "Nothing in your build-up says how to beat the first line from a goal kick or when the keeper holds the ball, so players improvise and the keeper often has no safe option."))
                .check(new Check("Do you have a second option if the first is closed?", false, m -> m.hasOn("buildUp", "playThrough", "goalKick", "keeperHolds") && m.hasOn("buildUp", "longBall", "goalKick", "keeperHolds"),
                        "You can switch between playing through and bypassing the press.", "With one option only, an opponent who learns it can take it away."))
                .check(new Check("Is the keeper part of the plan?", false, m -> m.hasRole("sweeperKeeper", "buildUp") || m.hasOn("buildUp", "playThrough", "goalKick", "keeperHolds"),
                        "The keeper is used to create a free player.", "The keeper is not used, so you play with ten against their press.")).focus("buildUp"));
        SCENARIOS.add(new Scenario("lb-patience", "lowBlock", "Possession against a low block",
                "They sit deep in two compact lines and leave the wide areas open. You have the ball in their half.",
                new String[]{"They stay compact and wait for a mistake rather than pressing.", "You have a lot of the ball; the question is what you do with it."},
                new String[]{"l7-4"})
                .check(new Check("Do you move them sideways (switch or overload)?", true, m -> m.has("attack", "switchPlay") || m.has("attack", "overload"),
                        "Moving the ball side to side stretches their lines and opens gaps.", "Without a way to move them, you pass in front of the block and they never have to break shape."))
                .check(new Check("Do you have players who stay wide?", false, m -> m.hasRole("widePlayer", "attack") || widthOf(m.formation.get("attack")) >= 0.7,
                        "Width is provided by roles or by the shape.", "Nobody holds the width, so the block can stay narrow."))
                .check(new Check("Is the counter-attack against you covered while you attack?", false, Model::coverProvided,
                        "You keep players behind the ball for when it is lost.", "Nothing says who stays back, so if you lose the ball with many players forward, their first pass could reach open space.")).phases("attack", "defend").focus("attack"));
        SCENARIOS.add(new Scenario("ct-loss", "counter", "You lose the ball in their half against a counter-attacking team",
                "They want to win it and break at pace into the space behind your midfield.",
                new String[]{"They have at least one fast forward.", "You lose the ball high up the pitch."},
                new String[]{"l1-4", "l4-12"})
                .check(new Check("Do you have a rule for the first five seconds after losing it?", true,
                        m -> m.has("transDef", "counterPress") || m.has("transDef", "restDefence") || m.has("attack", "restDefence") || m.has("defend", "dropBlock"),
                        "Your team knows whether to press the ball or retreat.", "No rule for losing it: some players chase, some drop, and gaps appear between them."))
                .check(new Check("Does your model declare cover for when the ball is lost?", true, Model::coverProvided,
                        "On paper (declared in your principles or roles, not verified in play), players stay back if the press is beaten.",
                        "Nothing in your model keeps players back if the counter-press is beaten, so the break could meet your last line."))
                .check(new Check("Does the counter-press match the cover?", false, m -> !m.has("transDef", "counterPress") || m.coverProvided(),
                        "Pressing and covering work together.", "Counter-press without rest defence is a high-risk bet on winning the ball in seconds.")).phases("transDef", "attack", "defend").focus("transDef"));
        SCENARIOS.add(new Scenario("pos-press", "possession", "Defending against a patient possession team",
                "They circulate the ball slowly with short passes and wait for you to move out of shape.",
                new String[]{"They are comfortable on the ball and will not panic under pressure.", "You do not have the ball most of the time."},
                new String[]{"l1-2", "l4-12"})
                .check(new Check("Does your press have specific triggers?", true, m -> m.withTrigger("defend", "press") || m.has("defend", "dropBlock"),
                        "You press at chosen moments or hold a shape; both are clear.", "Without a trigger, pressing becomes random chasing that opens passing lanes."))
                .check(new Check("Is it clear who starts the press?", false, m -> m.hasRole("pressLeader", "defend") || m.has("defend", "dropBlock"),
                        "A first presser is named, so the others can follow.", "Nobody is named to go first, so the press starts late or in pieces."))
                .check(new Check("Is there a plan for when you win the ball?", false, m -> m.has("transAtt", "directCounter") || m.has("transAtt", "holdPossession"),
                        "You know whether to go direct or keep it.", "When you win it there is no plan, and you give it straight back.")).phases("defend", "transAtt").focus("defend"));
        SCENARIOS.add(new Scenario("late-game", "highPress", "Minute 75 of a high-intensity plan",
                "You press and counter-press all game. Players are tired and the distances between lines grow.",
                new String[]{"Fitness level is not known to the app. This checks only whether you planned for tiredness."},
                new String[]{"l1-2"})
                .appliesWhen(m -> m.has("defend", "press") || m.anyHas("counterPress"),
                        "Your model has no press or counter-press, so a high-intensity plan is not something it relies on. Add one to test how it holds up when tired.")
                .check(new Check("Do you have a lower-intensity version of the model?", true,
                        m -> !(m.has("defend", "press") && m.has("transDef", "counterPress")) || m.has("defend", "dropBlock") || m.has("attack", "holdPossession"),
                        "You do not depend on full intensity for 90 minutes, or you have a fallback.", "Pressing and counter-pressing with no fallback means the plan breaks down late in the game.")).phases("defend", "transDef", "attack").focus("defend"));
        SCENARIOS.add(new Scenario("lead-80", "possession", "Leading 1-0 in the 80th minute",
                "You are ahead. They push players forward and chase the equaliser; your players are tired.",
                new String[]{"The lead is one goal.", "The question is whether your model changes with the game state or plays the same way regardless."},
                new String[]{"l1-4"})
                .tag("game-state")
                .check(new Check("Does your model have a way to protect a lead?", true, m -> m.has("defend", "dropBlock") || m.has("attack", "holdPossession") || m.has("transAtt", "holdPossession"),
                        "You can lower risk by sitting deeper or keeping the ball.", "Your model plays the same way at 1-0 as at 0-0, so you take the same risks late on."))
                .check(new Check("Do you have a safe way to leave your own half?", false, m -> m.has("buildUp", "longBall") || m.has("transAtt", "directCounter") || m.has("buildUp", "playThrough"),
                        "You have a way to relieve pressure.", "No relief option, so they keep the ball in your half.")).phases("defend", "attack", "transAtt").focus("defend"));
        SCENARIOS.add(new Scenario("sp-for", "lowBlock", "Attacking set piece against a deep block",
                "You win a corner. They defend it with ten players in the box and leave nobody up front.",
                new String[]{"They stay deep and wait for a mistake rather than pressing.", "A set piece is your best chance to break them down."},
                new String[]{"l7-4"})
                .tag("set-piece")
                .check(new Check("Do you attack the box from your own set piece?", true, m -> m.hasOn("setPiece", "crowdBox", "setPieceFor"),
                        "Your set piece sends players to attack the ball.", "Nothing in your set-piece plan attacks the box, so the corner is crossed to nobody in particular."))
                .check(new Check("Is someone named to deliver it or attack it?", false, m -> m.hasRole("setPieceTaker", "setPiece") || m.hasRole("aerialThreat", "setPiece"),
                        "A taker or an aerial threat is named, so the routine has an owner.", "Nobody is named for the delivery or the first contact, so the routine depends on whoever happens to be there."))
                .check(new Check("If the set piece breaks down, is the counter covered?", false, Model::coverProvided,
                        "You keep players behind the ball for when it is cleared.", "Nothing says who stays back, so a cleared corner can become their break.")).focus("setPiece"));
        SCENARIOS.add(new Scenario("sp-against", "counter", "Defending a corner against a taller team",
                "They win a corner. Their centre-backs come up and you are second-best in the air.",
                new String[]{"They have at least one tall player who attacks the ball.", "You have to defend the box, not just the ball."},
                new String[]{"l1-2"})
                .tag("set-piece")
                .check(new Check("Do you have a marking plan for their set piece?", true, m -> m.hasOn("setPiece", "zonalMark", "setPieceAgainst") || m.hasOn("setPiece", "manMark", "setPieceAgainst"),
                        "You defend the box zonally or man to man — either is a plan.", "No marking plan for their set piece: players mark space and men at the same time, and nobody attacks the ball."))
                .check(new Check("Is someone named to guard the edge of the box?", false, m -> m.hasRole("coverDefender", "setPiece") || m.hasRole("holdingSix", "setPiece"),
                        "Someone guards the second ball.", "Nobody guards the edge, so a cleared corner falls to their player."))
                .check(new Check("Do you know what to do when you win the first ball?", false, m -> m.has("transAtt", "directCounter") || m.has("transAtt", "holdPossession"),
                        "You know whether to go direct or keep it.", "When you win it there is no plan, and you give it straight back.")).focus("setPiece"));
        SCENARIOS.add(new Scenario("red-card", "possession", "Down to ten men after a red card",
                "A player is sent off in the second half. You have ten players and the same game to play.",
                new String[]{"The sending-off is yours, not theirs.", "The question is whether your model changes when you are a player short."},
                new String[]{"l1-4"})
                .tag("red-card")
                .check(new Check("Do you have a lower-risk shape for ten men?", true, m -> m.has("defend", "dropBlock") || m.has("attack", "holdPossession"),
                        "You can sit deeper or keep the ball instead of chasing the game.", "Your model plays the same way with ten as with eleven, so the gaps you leave get bigger."))
                .check(new Check("Do you have a way to relieve pressure?", false, m -> m.has("buildUp", "longBall") || m.has("transAtt", "directCounter"),
                        "You have a way out of your own half.", "No relief option, so they keep the ball in your half."))
                .check(new Check("If you still press with ten, is cover declared?", false, m -> !m.has("defend", "press") || m.coverProvided(),
                        "Pressing with ten still leaves players behind the ball.", "Pressing with ten and no cover means the break meets your last line.")).focus("defend"));
        SCENARIOS.add(new Scenario("sp-short", "lowBlock", "Short corner against a deep block",
                "You win a corner. They defend the box with ten players, and their first line steps out to meet a short corner.",
                new String[]{"They stay deep and wait for a mistake rather than pressing.", "The first routine is covered the moment you try it."},
                new String[]{"l7-4"})
                .tag("set-piece")
                .check(new Check("Do you have a second routine when the first is covered?", true,
                        m -> m.hasOn("setPiece", "switchPlay", "setPieceFor") || m.hasOn("setPiece", "playThrough", "setPieceFor"),
                        "A short corner or a worked second routine gives you another way in.", "With one routine only, a team that reads it takes your best chance away."))
                .check(new Check("Is someone named to deliver it or attack it?", false, m -> m.hasRole("setPieceTaker", "setPiece") || m.hasRole("aerialThreat", "setPiece"),
                        "A taker or an aerial threat is named, so the routine has an owner.", "Nobody is named for the delivery or the first contact, so the routine depends on whoever happens to be there."))
                .check(new Check("If the short corner breaks down, is the counter covered?", false, Model::coverProvided,
                        "You keep players behind the ball for when it is cleared.", "Nothing says who stays back, so a cleared corner can become their break.")).focus("setPiece"));
        SCENARIOS.add(new Scenario("sp-flick", "counter", "Near-post flick-on from their corner",
                "They win a corner and work it to the near post, where a runner flicks it on to the far side.",
                new String[]{"They have a runner who attacks the near post.", "The danger is the flick, not the first ball."},
                new String[]{"l1-2"})
                .tag("set-piece")
                .check(new Check("Do you have a marking plan for their set piece?", true, m -> m.hasOn("setPiece", "zonalMark", "setPieceAgainst") || m.hasOn("setPiece", "manMark", "setPieceAgainst"),
                        "You defend the box zonally or man to man — either is a plan.", "No marking plan for their set piece: players mark space and men at the same time, and nobody attacks the ball."))
                .check(new Check("Is someone named to guard the second ball at the far post?", false, m -> m.hasRole("coverDefender", "setPiece") || m.hasRole("holdingSix", "setPiece"),
                        "Someone guards the far side for the flick-on.", "Nobody guards the far post, so a flicked corner falls to their player."))
                .check(new Check("Do you know what to do when you win the flicked ball?", false, m -> m.has("transAtt", "directCounter") || m.has("transAtt", "holdPossession"),
                        "You know whether to go direct or keep it.", "When you win it there is no plan, and you give it straight back.")).focus("setPiece"));
        SCENARIOS.add(new Scenario("red-attack", "lowBlock", "Down to ten while chasing a goal",
                "A player is sent off and you are losing. You have ten players, a goal to find, and a team sitting deep.",
                new String[]{"The sending-off is yours, not theirs.", "You still have to create chances with a player fewer."},
                new String[]{"l1-4"})
                .tag("red-card")
                .check(new Check("Can you still create with ten men?", true, m -> m.has("attack", "overload") || m.has("attack", "switchPlay"),
                        "You can still move a deep block sideways or overload one side.", "With ten men and no way to move them, you pass in front of the block and never create a chance."))
                .check(new Check("Do you have a way to relieve pressure?", false, m -> m.has("buildUp", "longBall") || m.has("transAtt", "directCounter"),
                        "You have a way out of your own half.", "No relief option, so they keep the ball in your half."))
                .check(new Check("If you still press with ten, is cover declared?", false, m -> !m.has("defend", "press") || m.coverProvided(),
                        "Pressing with ten still leaves players behind the ball.", "Pressing with ten and no cover means the break meets your last line.")).focus("attack"));
        SCENARIOS.add(new Scenario("red-defend", "possession", "Down to ten while protecting a lead",
                "A player is sent off and you are ahead. You have ten players, a lead to protect, and a team pushing for the equaliser.",
                new String[]{"The sending-off is yours, not theirs.", "The question is whether your model changes when you are a player short and ahead."},
                new String[]{"l1-4"})
                .tag("red-card")
                .check(new Check("Do you have a lower-risk shape for ten men?", true, m -> m.has("defend", "dropBlock") || m.has("attack", "holdPossession"),
                        "You can sit deeper or keep the ball instead of chasing the game.", "Your model plays the same way with ten as with eleven, so the gaps you leave get bigger."))
                .check(new Check("Do you have a way to relieve pressure?", false, m -> m.has("buildUp", "longBall") || m.has("transAtt", "directCounter"),
                        "You have a way out of your own half.", "No relief option, so they keep the ball in your half."))
                .check(new Check("Are their set pieces covered while they chase?", false, m -> m.hasOn("setPiece", "zonalMark", "setPieceAgainst") || m.hasOn("setPiece", "manMark", "setPieceAgainst"),
                        "You have a marking plan for the corners and free kicks they will win.", "No marking plan for their set pieces, so the equaliser can come from a dead ball.")).focus("defend"));
        SCENARIOS.add(new Scenario("chase-80", "lowBlock", "Chasing 0-1 in the 80th minute",
                "You are a goal down with ten minutes left. They sit deep in two compact lines and wait for the whistle.",
                new String[]{"The deficit is one goal.", "The question is whether your model has a chasing gear or plays the same way regardless."},
                new String[]{"l1-4"})
                .tag("game-state")
                .check(new Check("Do you have a way to break a deep block late on?", true, m -> m.has("attack", "overload") || m.has("attack", "switchPlay"),
                        "You can move them sideways or overload one side when time is short.", "Without a way to move them, you pass in front of the block until the whistle."))
                .check(new Check("Do you commit to winning it back high?", false, m -> m.has("defend", "press") || m.has("transDef", "counterPress"),
                        "You press or counter-press to keep the ball in their half.", "Without a press, they clear it and the clock runs down."))
                .check(new Check("Do you have a set-piece route back into the game?", false, m -> m.hasOn("setPiece", "crowdBox", "setPieceFor"),
                        "Your set piece sends players to attack the ball.", "Nothing in your set-piece plan attacks the box, so a late corner is crossed to nobody in particular.")).focus("attack"));
        SCENARIOS.add(new Scenario("protect-20", "counter", "Protecting a 2-0 lead, 20 minutes left",
                "You are two goals up. They push players forward, take risks, and will win set pieces chasing the game.",
                new String[]{"The lead is two goals.", "The question is whether your model lowers the risk or keeps playing the same way."},
                new String[]{"l1-4"})
                .tag("game-state")
                .check(new Check("Does your model have a way to protect a lead?", true, m -> m.has("defend", "dropBlock") || m.has("attack", "holdPossession"),
                        "You can lower risk by sitting deeper or keeping the ball.", "Your model plays the same way at 2-0 as at 0-0, so you take the same risks with nothing to gain."))
                .check(new Check("Do you have a safe way to leave your own half?", false, m -> m.has("buildUp", "longBall") || m.has("buildUp", "playThrough"),
                        "You have a way to relieve pressure.", "No relief option, so they keep the ball in your half."))
                .check(new Check("Are their set pieces covered while they chase?", false, m -> m.hasOn("setPiece", "zonalMark", "setPieceAgainst") || m.hasOn("setPiece", "manMark", "setPieceAgainst"),
                        "You have a marking plan for the corners and free kicks they will win.", "No marking plan for their set pieces, so a goal back can come from a dead ball.")).focus("defend"));
        // Deepening 4 (4 Dec 2026): two new groups — transition (winning and losing the ball,
        // and the loose ball in between) and build-up (getting out when the press changes shape).
        // Every check uses only the existing model vocabulary, so the simulator contract is untouched.
        SCENARIOS.add(new Scenario("tr-win", "counter", "You win the ball high in their half",
                "Their centre-back is caught on the ball and you win it 25 metres from their goal.",
                new String[]{"You win it high, with their shape stretched.", "The question is what you do in the first seconds — and what happens if the break fails."},
                new String[]{"l1-4"})
                .tag("transition")
                .check(new Check("Do you know whether to break or keep it?", true, m -> m.has("transAtt", "directCounter") || m.has("transAtt", "holdPossession"),
                        "You go direct or keep it — either is a plan for the first seconds.", "When you win it high there is no plan, and the moment dies while players look at each other."))
                .check(new Check("Is there width to stretch them while you break?", false, m -> m.hasRole("widePlayer", "transAtt") || widthOf(m.formation.get("transAtt")) >= 0.7,
                        "Width is provided by roles or by the shape.", "Nobody holds the width, so they recover narrow and the break runs into a wall."))
                .check(new Check("If the break fails, is the counter covered?", false, Model::coverProvided,
                        "You keep players behind the ball for when it is lost.", "Nothing says who stays back, so a failed break becomes their break.")).focus("transAtt"));
        SCENARIOS.add(new Scenario("tr-lose-deep", "counter", "You lose the ball in your own half",
                "Your centre-back is pressed on the ball and loses it 30 metres from your own goal.",
                new String[]{"They have runners ready to attack the space.", "You have seconds, not minutes, to organise."},
                new String[]{"l1-4"})
                .tag("transition")
                .check(new Check("Do you have a rule for losing it deep?", true, m -> m.has("transDef", "restDefence") || m.has("defend", "dropBlock") || m.has("transDef", "counterPress"),
                        "Your team knows whether to press, hold or retreat.", "No rule for losing it deep: some players chase, some drop, and the shot comes before the shape is set."))
                .check(new Check("Is cover declared for the break?", true, Model::coverProvided,
                        "On paper, players stay back if the press is beaten.", "Nothing in your model keeps players back, so the break meets your last line."))
                .check(new Check("Does the keeper sweep behind the line?", false, m -> m.hasRole("sweeperKeeper", "buildUp") || m.hasRole("sweeperKeeper", "defend"),
                        "The keeper is part of the plan when the line is beaten.", "The keeper is not used, so a ball over the top has no answer.")).focus("transDef"));
        SCENARIOS.add(new Scenario("tr-second", "highPress", "Second ball after a duel in midfield",
                "A long ball drops into midfield, your midfielder duels for it, and the ball breaks loose.",
                new String[]{"The duel is 50-50; the second ball decides the moment.", "Both teams have runners arriving."},
                new String[]{"l1-4"})
                .tag("transition")
                .check(new Check("Do you have a rule for the loose ball?", true, m -> m.has("transDef", "counterPress") || m.has("defend", "press") || m.has("transAtt", "directCounter"),
                        "Your team reacts to the loose ball instead of watching it.", "No rule for the second ball: players watch it and the opponent reacts first."))
                .check(new Check("Is there a ball-winner named for midfield duels?", false, m -> m.hasRole("ballWinner", "transDef") || m.hasRole("ballWinner", "defend"),
                        "A ball-winner is named, so the duel has an owner.", "Nobody is named to win the midfield duel, so it depends on whoever happens to be there."))
                .check(new Check("If you lose the second ball, is the counter covered?", false, Model::coverProvided,
                        "You keep players behind the ball for when it is lost.", "Nothing says who stays back, so a lost second ball becomes their break.")).focus("transDef"));
        SCENARIOS.add(new Scenario("bu-trap", "highPress", "Trapped wide in build-up",
                "Your full-back receives wide with the touchline behind him and their winger closing in.",
                new String[]{"The wide player is pressed the moment he receives.", "The question is whether the ball can leave that side."},
                new String[]{"l1-3"})
                .tag("build-up")
                .check(new Check("Do you have a way out of the wide trap?", true, m -> m.has("buildUp", "switchPlay") || m.has("buildUp", "playThrough"),
                        "You switch it or play through — either moves the ball away from the trap.", "Nothing in your build-up moves the ball out of the wide trap, so the full-back is forced long or loses it."))
                .check(new Check("Does the full-back have help inside?", false, m -> m.hasRole("invertedFB", "buildUp") || m.has("buildUp", "longBall"),
                        "An inverted full-back or a long option gives the trapped player a way out.", "The wide player is alone, so the press only has to beat one player."))
                .check(new Check("Can the keeper be the free player?", false, m -> m.hasOn("buildUp", "playThrough", "keeperHolds") || m.hasOn("buildUp", "longBall", "keeperHolds"),
                        "The keeper is used to create a free player.", "The keeper is not used, so you play with ten against their press.")).focus("buildUp"));
        SCENARIOS.add(new Scenario("bu-pivot", "highPress", "Their press goes man-to-man on your pivot",
                "Their striker drops onto your holding midfielder the moment the ball goes to a centre-back.",
                new String[]{"Your pivot is the player who connects defence to midfield.", "Taking him out is their whole plan."},
                new String[]{"l1-3"})
                .tag("build-up")
                .check(new Check("Do you have a bypass when the pivot is taken out?", true, m -> m.has("buildUp", "longBall"),
                        "You can bypass the press when the pivot is marked.", "With the pivot marked and no bypass, the ball has nowhere to go but back to the keeper."))
                .check(new Check("Is the pivot's role named?", false, m -> m.hasRole("holdingSix", "buildUp"),
                        "The pivot is named, so the team knows who the press is hunting.", "Nobody is named as the pivot, so the press hunts a player the team has not planned around."))
                .check(new Check("Can you move the press sideways instead?", false, m -> m.has("buildUp", "switchPlay"),
                        "You can switch the point of attack away from the pressed side.", "With no switch, the ball stays on the side they are pressing.")).focus("buildUp"));
        SCENARIOS.add(new Scenario("bu-invite", "lowBlock", "They let your centre-backs have it",
                "They drop off and invite your centre-backs onto the ball, waiting for the pass into midfield to spring.",
                new String[]{"They are not pressing; they are waiting for a mistake.", "The invitation is a trap, not a gift."},
                new String[]{"l1-3"})
                .tag("build-up")
                .check(new Check("Do you have a way to play through the invitation?", true, m -> m.has("buildUp", "playThrough") || m.has("buildUp", "longBall"),
                        "You play through or over the trap instead of into it.", "Nothing says how to use the invitation, so the ball goes into the midfield trap they set."))
                .check(new Check("Is the counter covered when your centre-backs step up?", false, Model::coverProvided,
                        "You keep players behind the ball for when it is lost.", "Nothing says who stays back, so a lost ball in midfield becomes their break."))
                .check(new Check("Can you switch the point of attack?", false, m -> m.has("buildUp", "switchPlay"),
                        "You can move them sideways and attack the space they leave.", "With no switch, you play in front of a set trap.")).focus("buildUp"));
        SCENARIOS.add(new Scenario("ht-lead-21", "possession", "Leading 2-1 at half-time against the team with the ball",
                "World Cup final 2018: you are France, 2-1 up on Croatia at half-time. They have had most of the ball and will chase the equaliser for 45 minutes. What does your model say for the second half?",
                new String[]{"The lead is one goal at half-time.", "Croatia have had most of the ball (52 of the 78 sampled events)."},
                new String[]{"l1-4"})
                .check(new Check("Does your model have a way to protect a lead?", true, m -> m.has("defend", "dropBlock") || m.has("attack", "holdPossession") || m.has("transAtt", "holdPossession"),
                        "You can lower risk by sitting deeper or keeping the ball.", "Your model plays the same way at 2-1 as at 0-0, so you take the same risks with a lead to protect."))
                .check(new Check("Do you have a safe way to leave your own half?", false, m -> m.has("buildUp", "longBall") || m.has("transAtt", "directCounter") || m.has("buildUp", "playThrough"),
                        "You have a way to relieve pressure.", "No relief option, so they keep the ball in your half."))
                .check(new Check("Is the counter-attack against you covered while you sit deeper?", false, Model::coverProvided,
                        "You keep players behind the ball for when it is lost.", "Nothing says who stays back, so if you lose the ball with many players forward, their first pass could reach open space."))
                .phases("defend", "attack", "transAtt")
                .grounded("StatsBomb open data", "France v Croatia, World Cup final 2018 (half-time 2-1)"));
    }

    static double widthOf(String formation) {
        switch (formation) { case "4-3-3": return 0.8; case "4-2-3-1": return 0.6; case "3-5-2": return 0.7; case "4-4-2": return 0.6; case "5-3-2": return 0.5; default: return 0.8; }
    }

    static Result run(Model m, Scenario sc) { return run(m, sc, AnalysisConfidence.german()); }
    static Result run(Model m, Scenario sc, boolean german) {
        return GameLabFindings.run(m, sc, german);
    }

    static List<Result> runAll(Model m) { return runAll(m, AnalysisConfidence.german()); }
    static List<Result> runAll(Model m, boolean german) {
        List<Result> out = new ArrayList<>();
        for (Scenario s : SCENARIOS) out.add(run(m, s, german));
        return out;
    }

    /** Scenarios in one group ("set-piece", "red-card", "game-state", "transition", "build-up"), in list order. */
    static List<Scenario> withTag(String tag) {
        List<Scenario> out = new ArrayList<>();
        for (Scenario s : SCENARIOS) if (tag != null && tag.equals(s.tag)) out.add(s);
        return out;
    }

    /** The scenario with this id, or null. Used to trace a portfolio entry back to the phase it tested. */
    static Scenario scenarioById(String id) {
        if (id == null) return null;
        for (Scenario s : SCENARIOS) if (id.equals(s.id)) return s;
        return null;
    }

    /** One phase's record across the situations that test it: how much is written, how much holds. */
    static final class PhaseReport {
        final String phase;
        final int principles;
        final int checksPassed;
        final int checksTotal;

        PhaseReport(String phase, int principles, int checksPassed, int checksTotal) {
            this.phase = phase;
            this.principles = principles;
            this.checksPassed = checksPassed;
            this.checksTotal = checksTotal;
        }

        int failed() { return checksTotal - checksPassed; }
    }

    /**
     * One report per phase, in {@link #PHASES} order: the principles written there, and the checks
     * passed out of the checks asked by the scenarios whose focus is that phase. A phase with no
     * focusing scenario reports 0/0 — that is a gap in the situations, not in the model.
     */
    static List<PhaseReport> phaseReports(Model m) {
        List<Result> all = runAll(m, false);
        List<PhaseReport> out = new ArrayList<>();
        for (String ph : PHASES) {
            int passed = 0, total = 0;
            for (Result r : all) {
                if (!ph.equals(r.scenario.focus)) continue;
                for (Step s : r.steps) {
                    if (s.ok == null) continue;
                    total++;
                    if (s.ok) passed++;
                }
            }
            out.add(new PhaseReport(ph, m.principles.get(ph).size(), passed, total));
        }
        return out;
    }

    /** The weakest phase: the most failed checks across the situations that test it, with an empty phase counting double — a phase with nothing written is weaker than one with a wrong answer. Ties go to the phase with the fewest principles, then to {@link #PHASES} order. */
    static String weakestPhase(Model m) {
        return weakestPhaseFrom(phaseReports(m));
    }

    static String weakestPhaseFrom(List<PhaseReport> reports) {
        String weakest = PHASES[0];
        int worst = Integer.MIN_VALUE;
        for (PhaseReport r : reports) {
            int score = r.failed() + (r.principles == 0 ? 2 : 0);
            if (score > worst || (score == worst && r.principles < reportFor(reports, weakest).principles)) {
                worst = score;
                weakest = r.phase;
            }
        }
        return weakest;
    }

    static PhaseReport reportFor(List<PhaseReport> reports, String phase) {
        for (PhaseReport r : reports) if (r.phase.equals(phase)) return r;
        return new PhaseReport(phase, 0, 0, 0);
    }

    /**
     * The weakest phase in plain words, for the sparring partner and Coach K. When every phase
     * answers the situations that test it, it says so instead of naming a weakest phase — the
     * gap is then in what the situations do not test, and inventing a weak phase would be dishonest.
     */
    static String weakestPhaseLine(Model m) { return weakestPhaseLine(m, AnalysisConfidence.german()); }
    static String weakestPhaseLine(Model m, boolean german) {
        return GameLabFindings.weakestPhaseLine(m, german);
    }

    /**
     * Assessed practice: one stress-test run turned into a verdict the coach can be judged
     * against — and that is recorded as portfolio evidence. The verdict is deliberately strict:
     * "passed" needs the situation answered on paper ("covered") AND no blocking ("high")
     * validation issue in the model, because a model that answers one situation while
     * contradicting itself elsewhere is not ready to trust. The rubric is the run itself, not a
     * score: checks passed out of checks asked, the status, and the blocking issues. "na" runs
     * are never passed and never failed — the situation does not apply to this model.
     */
    static final class AssessedRun {
        final Result result;
        final int highIssues;
        final int checksPassed;
        final int checksTotal;
        final boolean passed;

        AssessedRun(Result result, int highIssues) {
            this.result = result;
            this.highIssues = highIssues;
            int p = 0, t = 0;
            for (Step s : result.steps) {
                if (s.ok == null) continue;
                t++;
                if (s.ok) p++;
            }
            this.checksPassed = p;
            this.checksTotal = t;
            this.passed = "covered".equals(result.status) && highIssues == 0;
        }

        /** One honest line: "Covered · 3/3 checks · no blocking issues". */
        String summaryLine() { return summaryLine(AnalysisConfidence.german()); }
        String summaryLine(boolean german) { return GameLabFindings.summaryLine(this, german); }

        /** The verdict in plain words, for the portfolio record. */
        String verdict() { return verdict(AnalysisConfidence.german()); }
        String verdict(boolean german) { return GameLabFindings.verdict(this, german); }
    }

    static AssessedRun assess(Model m, Scenario sc) { return assess(m, sc, AnalysisConfidence.german()); }
    static AssessedRun assess(Model m, Scenario sc, boolean german) {
        int high = 0;
        for (String[] v : validate(m, false)) if ("high".equals(v[0])) high++;
        return new AssessedRun(run(m, sc, german), high);
    }

    /** One assessed run per scenario; the validation count is computed once, not per scenario. */
    static List<AssessedRun> assessAll(Model m) { return assessAll(m, AnalysisConfidence.german()); }
    static List<AssessedRun> assessAll(Model m, boolean german) {
        int high = 0;
        for (String[] v : validate(m, false)) if ("high".equals(v[0])) high++;
        List<AssessedRun> out = new ArrayList<>();
        for (Scenario s : SCENARIOS) out.add(new AssessedRun(run(m, s, german), high));
        return out;
    }

    /** How many assessed runs passed, out of the runs that applied to the model. */
    static int passedCount(List<AssessedRun> runs) {
        int n = 0;
        for (AssessedRun r : runs) if (r.passed) n++;
        return n;
    }

    /** How many assessed runs applied to the model (anything but "na"). */
    static int applicableCount(List<AssessedRun> runs) {
        int n = 0;
        for (AssessedRun r : runs) if (!"na".equals(r.result.status)) n++;
        return n;
    }

    /** Sparring partner flags (rule of thumb, offline). Returns {severity, title, why, tryIt}. */
    static List<String[]> critique(Model m, int oppIndex) {
        return critique(m, oppIndex, AnalysisConfidence.german());
    }
    static List<String[]> critique(Model m, int oppIndex, boolean german) {
        return GameLabFindings.critique(m, oppIndex, german);
    }

    /** Canonical English (embedded in English chrome); german form via GameLabCopy. */
    static String weaknessLabel(String a) { return GameLabCopy.weaknessLabel(a, false); }
    static String weaknessLabel(String a, boolean german) { return GameLabCopy.weaknessLabel(a, german); }

    /** Stateful sparring: previous flag titles in (null reads as none), what changed out. */
    static Sparring critique(Model m, int oppIndex, List<String> previousFlagTitles) {
        List<String[]> now = critique(m, oppIndex);
        List<String> prev = previousFlagTitles == null ? new ArrayList<String>() : previousFlagTitles;
        List<String> nowTitles = new ArrayList<>();
        for (String[] f : now) nowTitles.add(f[1]);
        String challenge = "";
        if (now.isEmpty()) challenge = nextChallenge(m);
        Sparring out = new Sparring(challenge);
        out.current.addAll(now);
        for (String t : prev) {
            if (t == null || t.isEmpty()) continue;
            if (nowTitles.contains(t)) out.persistent.add(t);
            else if (!out.cleared.contains(t)) out.cleared.add(t);
        }
        return out;
    }

    /**
     * The next-level challenge once the sparring flags are clear: the first open question
     * from the stress test, in scenario order — the thinking the checks still leave open.
     * "" when every scenario is covered (nothing is left to challenge on) or the model is
     * null. Never invents a question: it quotes a check the engine already asked.
     */
    static String nextChallenge(Model m) { return nextChallenge(m, AnalysisConfidence.german()); }
    static String nextChallenge(Model m, boolean german) {
        return GameLabFindings.nextChallenge(m, german);
    }

    static final class Sparring {
        /** Flags firing on this run, in {@link #critique} order ({severity, title, why, tryIt}). */
        final List<String[]> current = new ArrayList<>();
        /** Titles flagged last time and gone now. */
        final List<String> cleared = new ArrayList<>();
        /** Titles flagged last time and still firing. */
        final List<String> persistent = new ArrayList<>();
        /** The next-level challenge when nothing is open, or "" when flags remain. */
        final String challenge;
        Sparring(String challenge) { this.challenge = challenge == null ? "" : challenge; }
    }

    /** Plain-text summary for Coach K (same shape as the web summary). */
    static String summary(Model m, int oppIndex) {
        StringBuilder sb = new StringBuilder("My game model (sandbox):\n");
        for (int i = 0; i < PHASES.length; i++) {
            String ph = PHASES[i];
            sb.append(PHASE_NAMES[i]).append(" (").append(m.formation.get(ph)).append("): ");
            if (m.principles.get(ph).isEmpty()) sb.append("no principles yet");
            for (Principle p : m.principles.get(ph)) sb.append(p.text()).append(' ');
            if (!m.roles.get(ph).isEmpty()) {
                sb.append(" Roles:");
                for (Map.Entry<Integer, String> e : m.roles.get(ph).entrySet()) sb.append(" player ").append(e.getKey() + 1).append(": ").append(ROLE_TEXT[indexOf(ROLES, e.getValue())]).append(';');
            }
            sb.append('\n');
        }
        for (Result r : runAll(m, false)) sb.append("Stress test \"").append(r.scenario.title).append("\": ").append(r.status).append('\n');
        sb.append("The ").append(checkReviews().size()).append(" stress-test checks are authored, not validated by an expert.\n");
        sb.append("Challenge my thinking: what will an opponent do to exploit this? Ask me questions before advising.");
        return sb.toString();
    }

    /**
     * The Coach K prompt for the sparring tab: the plain summary, plus the validation issues and
     * the stress test's open questions, ending with an instruction to attack the weakest part
     * rather than praise the model. {@link #summary} is left unchanged — the Match Simulator's
     * setup and any other caller keep the short form.
     */
    static String summaryWithChallenge(Model m, int oppIndex) {
        String base = summary(m, oppIndex);
        int cut = base.lastIndexOf("Challenge my thinking:");
        if (cut >= 0) base = base.substring(0, cut);
        StringBuilder sb = new StringBuilder(base);
        List<String[]> issues = validate(m, false);
        if (!issues.isEmpty()) {
            sb.append("Validation issues:\n");
            for (String[] v : issues) sb.append("- [").append(v[0]).append("] ").append(v[1]).append(": ").append(v[2]).append('\n');
        }
        sb.append(weakestPhaseLine(m, false)).append('\n');
        boolean anyOpen = false;
        for (Result r : runAll(m, false)) {
            if (r.open.isEmpty()) continue;
            if (!anyOpen) { sb.append("Open questions from the stress test:\n"); anyOpen = true; }
            sb.append("- ").append(r.scenario.title).append(" (").append(r.status).append("): ");
            for (int i = 0; i < r.open.size(); i++) { if (i > 0) sb.append("; "); sb.append(r.open.get(i)); }
            sb.append('\n');
        }
        sb.append("Challenge my thinking: pick the single weakest part of this model and attack it with questions before you advise. Do not praise the model.");
        return sb.toString();
    }

    static String[] list(String... a) { return Arrays.copyOf(a, a.length); }
}
