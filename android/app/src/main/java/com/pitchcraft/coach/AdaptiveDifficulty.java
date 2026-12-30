package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Adaptive difficulty with hysteresis (state-of-the-art review, I-1; 6 Dec 2026).
 *
 * <p>Difficulty moves on the first-attempt rate only (P0-1), and it moves reluctantly: a step up
 * needs {@value #PROMOTE_STREAK} consecutive strong first attempts, a step down needs
 * {@value #DEMOTE_STREAK} consecutive weak ones, and a change of level is allowed at most once per
 * session. Without that damping a single lucky or tired answer would swing the whole ladder, which
 * is the classic failure of a per-answer adaptive system.
 *
 * <p>The learner can pin the level themselves ({@link #OVERRIDE_KEY}). A pin wins over the engine
 * completely — it is not a hint or a weighting — until the learner clears it, and the readout says
 * so rather than pretending the level was earned.
 */
final class AdaptiveDifficulty {

    static final int MIN_LEVEL = 1;
    static final int MAX_LEVEL = 5;
    static final int START_LEVEL = 2;
    static final int PROMOTE_STREAK = 3;
    static final int DEMOTE_STREAK = 2;
    /** Attempts read for a readout line; the ladder itself only needs the trailing streaks. */
    static final int WINDOW = 8;

    static final String LEVEL_KEY = "adaptive.level.v1";
    static final String OVERRIDE_KEY = "adaptive.override.v1";

    private AdaptiveDifficulty() {
    }

    /** The level in force now: the learner's pin when set, otherwise the stored level. */
    static int level(KeyValueStore store) {
        int pin = pin(store);
        if (pin > 0) return clamp(pin);
        int stored = store == null ? START_LEVEL : store.getInt(LEVEL_KEY, START_LEVEL);
        return stored <= 0 ? START_LEVEL : clamp(stored);
    }

    /** The learner's pinned level, or 0 when the ladder is allowed to adapt. */
    static int pin(KeyValueStore store) {
        if (store == null) return 0;
        int p = store.getInt(OVERRIDE_KEY, 0);
        return p >= MIN_LEVEL && p <= MAX_LEVEL ? p : 0;
    }

    /** Pins the level; 0 clears the pin so the ladder adapts again. */
    static void setPin(KeyValueStore store, int pin) {
        if (store == null) return;
        store.putInt(OVERRIDE_KEY, pin >= MIN_LEVEL && pin <= MAX_LEVEL ? pin : 0);
    }

    /** True when a promoted/demoted level may still be shown, because the pin is cleared. */
    static boolean adapting(KeyValueStore store) {
        return pin(store) == 0;
    }

    /**
     * Applies one session's evidence. Returns the same shape as {@link #evaluate} so a caller can
     * render it either way; with a pin set the stored ladder is left untouched.
     *
     * @param attempts newest last; only entries with {@code first == true} count
     * @param now      one session per {@link #SESSION_GAP_MS}
     */
    static JSONObject advance(KeyValueStore store, JSONArray attempts, long now) {
        int current = level(store);
        JSONObject result;
        if (!adapting(store)) {
            result = evaluate(attempts, current, true);
            put(result, "level", current);
            put(result, "pinned", current);
            return result;
        }
        JSONObject last = store == null ? null : read(store.get(LAST_KEY, ""));
        if (last != null && now - last.optLong("at", 0) < SESSION_GAP_MS) {
            // Same session: the level stands, even if the streaks now say otherwise.
            result = evaluate(attempts, current, false);
            put(result, "heldBySession", true);
            return result;
        }
        // Lane G1: streak thresholds fitted to the learner's decision
        // outcomes (priors 3/2 until n>=10 decisions say otherwise).
        EngineCalibration.Params fitted = EngineCalibration.fitted(store);
        result = evaluate(attempts, current, true, fitted.promoteStreak, fitted.demoteStreak);
        int next = result.optInt("level", current);
        if (store != null) {
            store.putInt(LEVEL_KEY, next);
            store.put(LAST_KEY, "{\"at\":" + now + ",\"level\":" + next + "}");
        }
        return result;
    }

    /**
     * Wiring entry point (12 Dec 2026, state-of-the-art audit Area 3): called by the Decision
     * Trainer right after {@code DecisionEngine.record} persists an attempt, so the ladder is
     * fed by real first attempts instead of sitting frozen at {@link #START_LEVEL}. Reads the
     * stored attempts ({@code decision.v1}, newest last) and applies {@link #advance}, whose
     * session gap still allows at most one level change per session. A missing or malformed
     * attempt store reads as no attempts: the level stands, nothing is invented.
     */
    static JSONObject advanceFromStore(KeyValueStore store, long now) {
        JSONArray attempts = new JSONArray();
        if (store != null) {
            try {
                JSONArray stored = new JSONObject(store.get(DecisionEngine.KEY, "{}"))
                        .optJSONArray("attempts");
                if (stored != null) attempts = stored;
            } catch (Exception ignored) {
                // Malformed store: no usable attempts, the level stands.
            }
        }
        return advance(store, attempts, now);
    }

    /** Level without writing anything: what the streaks would produce from {@code current}. */
    static JSONObject evaluate(JSONArray attempts, int current, boolean mayMove) {
        return evaluate(attempts, current, mayMove, PROMOTE_STREAK, DEMOTE_STREAK);
    }

    static JSONObject evaluate(JSONArray attempts, int current, boolean mayMove,
                               int promoteStreak, int demoteStreak) {
        int strong = 0, weak = 0;
        int firsts = 0;
        if (attempts != null) {
            for (int i = attempts.length() - 1; i >= 0; i--) {
                JSONObject a = attempts.optJSONObject(i);
                if (a == null || !a.optBoolean("first", false)) continue;
                String verdict = a.optString("verdict", "");
                boolean good = "strong".equals(verdict);
                boolean bad = "risky".equals(verdict) || "weak".equals(verdict);
                if (!good && !bad) break; // a defensible answer breaks both streaks
                if (good) { strong++; if (weak > 0) break; }
                else { weak++; if (strong > 0) break; }
                firsts++;
                if (firsts >= WINDOW) break;
            }
        }
        int level = clamp(current);
        String direction = "hold";
        if (mayMove && strong >= promoteStreak && level < MAX_LEVEL) {
            level++; direction = "up";
        } else if (mayMove && weak >= demoteStreak && level > MIN_LEVEL) {
            level--; direction = "down";
        }
        JSONObject out = new JSONObject();
        put(out, "level", level);
        put(out, "from", current);
        put(out, "direction", direction);
        put(out, "strongStreak", strong);
        put(out, "weakStreak", weak);
        put(out, "pinned", 0);
        put(out, "line", line(direction, current, level, strong, weak));
        return out;
    }

    /** The readout: the level, why it moved, and what it would take to move again. */
    static String line(String direction, int from, int to, int strong, int weak) {
        if ("up".equals(direction)) {
            return "Level " + from + " \u2192 " + to + ": " + strong + " strong first attempts in a row.";
        }
        if ("down".equals(direction)) {
            return "Level " + from + " \u2192 " + to + ": " + weak + " weak first attempts in a row.";
        }
        if (strong > 0) {
            return "Level " + to + ". " + strong + " of " + PROMOTE_STREAK + " strong first attempts to step up.";
        }
        if (weak > 0) {
            return "Level " + to + ". " + weak + " of " + DEMOTE_STREAK + " weak first attempts before it steps down.";
        }
        return "Level " + to + ". No first attempts yet, so the level stands.";
    }

    /** One level change per session; a second change waits for the next one. */
    static final long SESSION_GAP_MS = 20L * 60 * 1000;
    static final String LAST_KEY = "adaptive.last.v1";

    private static JSONObject read(String raw) {
        try {
            return raw == null || raw.isEmpty() ? null : new JSONObject(raw);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static void put(JSONObject o, String key, Object value) {
        try {
            o.put(key, value);
        } catch (Exception ignored) {
            // Primitives cannot fail to store; a JVM without them returns the empty readout.
        }
    }

    private static int clamp(int v) {
        return Math.max(MIN_LEVEL, Math.min(MAX_LEVEL, v));
    }
}
