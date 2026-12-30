package com.pitchcraft.coach;

/**
 * Loads the user's real game model into the Match Simulator and, when there is none yet, builds
 * a minimal starter model with him (Lane 2 — model import + guided builder).
 *
 * The model lives in exactly one place: {@code gamelab.model} in {@link PitchCraftStore}, the same
 * key {@link GameLabScreen} reads and writes, so the simulator and the Game Model always agree.
 * This class never invents triggers, actions, roles or formations — every value it accepts must
 * already be in {@link GameLabEngine}'s constant lists, and {@link GameLabEngine.Model#add}
 * rejects anything else.
 */
final class GameModelAdapter {
    private GameModelAdapter() { }

    /** Legacy key, migrated into GameModelStore's canonical document. */
    static final String MODEL_KEY = GameModelStore.LEGACY_GAMELAB;

    /** The formation a fresh model starts in, per {@link GameLabEngine.Model}. */
    static final String DEFAULT_FORMATION = "4-3-3";

    /** Load the user's model. An empty or corrupt stored value parses to a fresh, empty model. */
    static GameLabEngine.Model load(PitchCraftStore store) {
        return GameLabEngine.Model.parse(GameModelStore.open(store).gameLabRaw());
    }

    /** Store the model back under {@code gamelab.model}. The simulator never keeps its own copy. */
    static void save(PitchCraftStore store, GameLabEngine.Model model) {
        GameModelStore.open(store).putGameLabRaw(model.serialize());
    }

    /**
     * True when the model has nothing to simulate with: no principles in any phase AND every
     * phase still sits in the 4-3-3 default shape. A model with principles but a default shape
     * is not empty; a model with only a changed shape is not empty either. Roles alone do not
     * count — a role without a principle is not a plan.
     */
    static boolean isEmpty(GameLabEngine.Model m) {
        if (m == null) return true;
        for (String ph : GameLabEngine.PHASES) {
            if (!m.principles.get(ph).isEmpty()) return false;
            if (!DEFAULT_FORMATION.equals(m.formation.get(ph))) return false;
        }
        return true;
    }

    static int principleCount(GameLabEngine.Model m, String phase) {
        if (m == null || !m.principles.containsKey(phase)) return 0;
        return m.principles.get(phase).size();
    }

    static int totalPrinciples(GameLabEngine.Model m) {
        if (m == null) return 0;
        int n = 0;
        for (String ph : GameLabEngine.PHASES) n += m.principles.get(ph).size();
        return n;
    }

    /** One line for the setup screen, e.g. "4-3-3 · 6 principles across 5 phases". */
    static String summaryLine(GameLabEngine.Model m) {
        if (isEmpty(m)) return "No model yet";
        int n = totalPrinciples(m);
        return m.formation.get("buildUp") + " · " + n + " principle" + (n == 1 ? "" : "s")
                + " across " + GameLabEngine.PHASES.length + " phases";
    }

    /** Counts per phase, in {@link GameLabEngine#PHASES} order, for the "your model" summary. */
    static int[] principlesPerPhase(GameLabEngine.Model m) {
        int[] out = new int[GameLabEngine.PHASES.length];
        for (int i = 0; i < GameLabEngine.PHASES.length; i++) out[i] = principleCount(m, GameLabEngine.PHASES[i]);
        return out;
    }

    /**
     * The guided builder's output: a valid starter model from 3 choices.
     * The formation applies to every phase (change per phase later in the Game Model).
     * The role goes to a sensible default slot: sweeper keeper on the keeper in build-up,
     * every other role on an outfield player in defence — see {@link #defaultSlotForRole}.
     * Throws IllegalArgumentException on any value outside the GameLabEngine lists.
     */
    static GameLabEngine.Model buildStarter(String formation,
            String buildUpTrigger, String buildUpAction,
            String defendTrigger, String defendAction,
            String role) {
        if (GameLabEngine.indexOf(GameLabEngine.FORMATIONS, formation) < 0)
            throw new IllegalArgumentException("unknown formation " + formation);
        if (GameLabEngine.indexOf(GameLabEngine.ROLES, role) < 0)
            throw new IllegalArgumentException("unknown role " + role);
        GameLabEngine.Model m = new GameLabEngine.Model();
        for (String ph : GameLabEngine.PHASES) m.formation.put(ph, formation);
        m.add("buildUp", buildUpTrigger, buildUpAction);
        m.add("defend", defendTrigger, defendAction);
        String rolePhase = "sweeperKeeper".equals(role) ? "buildUp" : "defend";
        m.roles.get(rolePhase).put(defaultSlotForRole(role), role);
        return m;
    }

    /**
     * Default slot for a role in the starter model (player numbers are 1-based in the UI;
     * slots here are 0-based). Sweeper keeper on the keeper; the rest on outfield players so
     * {@link GameLabEngine.Model#roleSlotOk} always holds. The coach can move roles in the
     * Game Model afterwards.
     */
    static int defaultSlotForRole(String role) {
        switch (role) {
            case "sweeperKeeper": return 0;
            case "invertedFB": return 1;
            case "coverDefender": return 3;
            case "holdingSix": return 5;
            case "ballWinner": return 6;
            case "pressLeader": return 8;
            case "widePlayer": return 8;
            case "falseNine": return 10;
            default: return 6;
        }
    }

    static String triggerText(String trigger) {
        int i = GameLabEngine.indexOf(GameLabEngine.TRIGGERS, trigger);
        return i < 0 ? trigger : GameLabEngine.TRIGGER_TEXT[i];
    }

    static String actionText(String action) {
        return actionText(action, false);
    }

    /** German twin of {@link #actionText(String)} (german-actiontext). */
    static String actionText(String action, boolean german) {
        return GameLabEngine.actionText(action, german);
    }

    static String roleText(String role) {
        int i = GameLabEngine.indexOf(GameLabEngine.ROLES, role);
        return i < 0 ? role : GameLabEngine.ROLE_TEXT[i];
    }
}
