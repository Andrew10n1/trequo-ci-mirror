package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * App-side adapter for the computed action values shipped with a match
 * (analysis lane, 2026-12-05; staged, not merged).
 *
 * <p>The values are computed OFF the phone by the reference pipeline
 * ({@code trequo-match-search-import/staging/analysis-vaep/compute_vaep_xt.py}):
 * socceraction (MIT) converts StatsBomb events to SPADL and values every
 * on-ball action with xT (Karun Singh's pre-trained 12x8 grid) and VAEP
 * (two XGBoost classifiers trained on the full 2018 World Cup). The app
 * ships the computed values only, never the Python libraries.
 *
 * <p>File format {@code trequo-action-values.v1} (see the pipeline's
 * NOTES.md for the schema): one object per SPADL action, keyed by
 * {@code spadl_index}. {@code event_id} is the source StatsBomb event id
 * and is NULL for the synthetic dribbles socceraction inserts between
 * actions, and DUPLICATED for interception-passes (one event, two SPADL
 * actions) -- so {@code spadl_index} is the only unique key. Coordinates
 * are SPADL metres on a 105x68 pitch, origin bottom-left, attacking right
 * (the app's fixed-pitch views must flip the away team, exactly as they do
 * for raw StatsBomb coordinates).
 *
 * <p>What each number means, in one line each (the UI must show these, not
 * just the number):
 * <ul>
 *   <li>xG -- how often a shot like this goes in. Shots only.</li>
 *   <li>xT -- how much a successful ball movement raised the chance of
 *       scoring, from the ball's start zone to its end zone. Successful
 *       passes, carries, dribbles and crosses only; shots, failed actions
 *       and defensive actions have no xT by design.</li>
 *   <li>VAEP -- how much an action changed the chance of scoring in the
 *       next 10 actions, minus how much it changed the chance of conceding.
 *       Every on-ball action has one; it is the only value that also credits
 *       defensive actions (a tackle that wins the ball scores positive).</li>
 * </ul>
 *
 * <p>Honest limit, enforced by {@link #isSampleVaepApproximate()}: VAEP
 * game states are the previous 3 actions, but the bundled sample keeps
 * only a non-contiguous subset of the match, so sample VAEP values are a
 * pipeline demonstration, not match truth. The UI must label them
 * "approximate (trimmed sample)" or hide them; the full-match file's values
 * carry no such caveat. xT values are per-action and valid on the sample.
 *
 * <p>Pure Java except the {@link JSONObject} output; no Android classes.
 *
 * <p>Integration (5 Dec 2026): this adapter implements the framework's
 * {@link MatchDataSources.EventValueProvider} hook — {@link #valuesFor} returns
 * this file's per-event VAEP/xT values when the match key is this file's
 * match id, empty otherwise. Synthetic dribbles have no event id and are
 * skipped; an interception-pass pair contributes its first action only
 * (same rule as {@link #byEventId}). The registry entry for socceraction
 * is AVAILABLE on the strength of this file + the shipped values.
 */
final class ActionValues implements MatchDataSources.EventValueProvider {

    /** The only file format this adapter accepts. */
    static final String FORMAT = "trequo-action-values.v1";

    /** xT/VAEP are probability differences, so they live in [-1, 1]. */
    static final double MAX_ABS_VALUE = 1.0;

    /**
     * Judgement bands for the "judge this action" exercise. A model value
     * maps to a band by magnitude; the user picks a band before seeing the
     * model's value. The exercise grades on the VAEP value (the only model
     * that values every action); xT has a much smaller scale (|xT| p99 is
     * 0.030 vs |VAEP| p99 0.144), so these bands must NOT be used to grade
     * xT. Thresholds are grounded in the computed distribution for France
     * v Croatia 2018 (full match, 1,707 actions, run4 retrained models --
     * see NOTES.md): |VAEP| median 0.0017, 90th percentile 0.0190, 99th
     * percentile 0.1440. So 0.01 / 0.03 / 0.08 separate routine (83.0% of
     * actions are neutral) from good (10.3% slight, 4.6% strong) from
     * exceptional (2.2% above 0.08, mostly goals).
     */
    static final double BAND_SLIGHT = 0.01;
    static final double BAND_STRONG = 0.03;
    static final double BAND_EXCEPTIONAL = 0.08;

    /** One valued action. Null fields are the model's "not valued", not zero. */
    static final class Action {
        final String eventId; // null for synthetic dribbles
        final int spadlIndex;
        final int minute;
        final int second;
        final String team;
        final String player;
        final String type;
        final String result;
        final double startX;
        final double startY;
        final double endX;
        final double endY;
        final Double xg; // shots only
        final Double xt; // successful ball movements only
        final Double vaep; // every on-ball action
        final Double vaepOffensive;
        final Double vaepDefensive;

        Action(String eventId, int spadlIndex, int minute, int second,
               String team, String player, String type, String result,
               double startX, double startY, double endX, double endY,
               Double xg, Double xt, Double vaep,
               Double vaepOffensive, Double vaepDefensive) {
            this.eventId = eventId;
            this.spadlIndex = spadlIndex;
            this.minute = minute;
            this.second = second;
            this.team = team;
            this.player = player;
            this.type = type;
            this.result = result;
            this.startX = startX;
            this.startY = startY;
            this.endX = endX;
            this.endY = endY;
            this.xg = xg;
            this.xt = xt;
            this.vaep = vaep;
            this.vaepOffensive = vaepOffensive;
            this.vaepDefensive = vaepDefensive;
        }

        /** "37' Griezmann, pass" -- the label the exercise shows first. */
        String label() {
            String who = player == null || player.isEmpty() ? "?" : player;
            return minute + "' " + who + ", " + type;
        }
    }

    /** The five judgements the user can give before seeing the model. */
    enum Band {
        VERY_NEGATIVE(-2), NEGATIVE(-1), NEUTRAL(0), POSITIVE(1), VERY_POSITIVE(2);

        final int score;

        Band(int score) {
            this.score = score;
        }

        /** The band a model value falls in. Null (not valued) has no band. */
        static Band ofValue(double value) {
            if (!Double.isFinite(value)) return null;
            double a = Math.abs(value);
            int level = a < BAND_SLIGHT ? 0
                    : a < BAND_STRONG ? 1 : 2;
            if (level == 0) {
                return NEUTRAL;
            }
            return value > 0
                    ? (level == 1 ? POSITIVE : VERY_POSITIVE)
                    : (level == 1 ? NEGATIVE : VERY_NEGATIVE);
        }
    }

    private final JSONObject match;
    private final String caveat; // null unless the file warns its values are approximate
    private final List<Action> actions;
    private final Map<Integer, Action> byIndex = new HashMap<>();
    private final Map<String, Action> byEventId = new HashMap<>();

    private ActionValues(JSONObject match, String caveat, List<Action> actions) {
        this.match = match;
        this.caveat = caveat;
        this.actions = Collections.unmodifiableList(actions);
        for (Action a : actions) {
            byIndex.put(a.spadlIndex, a);
            // First action wins: interception-passes share one event id.
            if (a.eventId != null && !byEventId.containsKey(a.eventId)) {
                byEventId.put(a.eventId, a);
            }
        }
    }

    /**
     * Parses and validates a {@code trequo-action-values.v1} document.
     *
     * @throws IllegalArgumentException on a wrong format version, a missing
     *         required field, a duplicate {@code spadl_index}, or a value
     *         outside its legal range (xG outside [0, 1], xT/VAEP outside
     *         [-1, 1]). The message names the offending field so a bad
     *         generated file is diagnosable, not silently shown.
     */
    static ActionValues parse(String json) {
        try {
            JSONObject root = new JSONObject(json);
            if (!FORMAT.equals(root.optString("format", ""))) {
                throw new IllegalArgumentException(
                        "action values: unsupported format '" + root.optString("format", "")
                                + "', expected '" + FORMAT + "'");
            }
            JSONObject match = root.getJSONObject("match");
            String caveat = root.isNull("caveat") ? null : root.optString("caveat", null);
            JSONArray arr = root.getJSONArray("actions");
            List<Action> actions = new ArrayList<>(arr.length());
            java.util.Set<Integer> seenIndex = new java.util.HashSet<>();
            for (int i = 0; i < arr.length(); i++) {
                Action a = readAction(arr.getJSONObject(i));
                if (!seenIndex.add(a.spadlIndex)) {
                    throw new IllegalArgumentException(
                            "action values: duplicate spadl_index " + a.spadlIndex);
                }
                actions.add(a);
            }
            return new ActionValues(match, caveat, actions);
        } catch (JSONException e) {
            throw new IllegalArgumentException("action values: invalid JSON: " + e.getMessage(), e);
        }
    }

    private static Action readAction(JSONObject o) throws JSONException {
        int spadlIndex = o.getInt("spadl_index");
        JSONArray start = o.getJSONArray("start");
        JSONArray end = o.getJSONArray("end");
        Double xg = optDouble(o, "xg");
        Double xt = optDouble(o, "xt_value");
        Double vaep = optDouble(o, "vaep_value");
        Double off = optDouble(o, "vaep_offensive");
        Double def = optDouble(o, "vaep_defensive");
        checkRange("xg", xg, 0.0, 1.0);
        checkRange("xt_value", xt, -MAX_ABS_VALUE, MAX_ABS_VALUE);
        checkRange("vaep_value", vaep, -MAX_ABS_VALUE, MAX_ABS_VALUE);
        checkRange("vaep_offensive", off, -MAX_ABS_VALUE, MAX_ABS_VALUE);
        checkRange("vaep_defensive", def, -MAX_ABS_VALUE, MAX_ABS_VALUE);
        if ((vaep == null) != (off == null) || (vaep == null) != (def == null)) {
            throw new IllegalArgumentException(
                    "action values: spadl_index " + spadlIndex
                            + ": vaep_value, vaep_offensive and vaep_defensive "
                            + "must be present or absent together");
        }
        return new Action(
                o.isNull("event_id") ? null : o.optString("event_id", null),
                spadlIndex,
                o.getInt("minute"), o.getInt("second"),
                o.optString("team", ""), o.optString("player", ""),
                o.getString("type"), o.optString("result", ""),
                start.getDouble(0), start.getDouble(1),
                end.getDouble(0), end.getDouble(1),
                xg, xt, vaep, off, def);
    }

    private static Double optDouble(JSONObject o, String key) throws JSONException {
        return o.isNull(key) ? null : o.getDouble(key);
    }

    private static void checkRange(String key, Double v, double lo, double hi) {
        if (v != null && (v < lo || v > hi || Double.isNaN(v))) {
            throw new IllegalArgumentException(
                    "action values: " + key + "=" + v + " outside [" + lo + ", " + hi + "]");
        }
    }

    /** All actions in file order (match order). */
    List<Action> actions() {
        return actions;
    }

    /** The match object (id, teams, date, source) as shipped in the file. */
    JSONObject match() {
        return match;
    }

    /**
     * Framework hook ({@link MatchDataSources.EventValueProvider}): this file's
     * per-event values when {@code matchKey} is this file's match id
     * (as a string, e.g. "8658"), empty otherwise. Synthetic dribbles have
     * no event id and are skipped; an interception-pass pair contributes
     * its first action only.
     */
    @Override
    public List<MatchDataSources.EventValue> valuesFor(String matchKey) {
        if (matchKey == null) return Collections.emptyList();
        Object id = match.opt("id");
        if (id == null || !matchKey.equals(String.valueOf(id))) {
            return Collections.emptyList();
        }
        return toEventValues();
    }

    /** This file's actions as framework {@link MatchDataSources.EventValue}s. */
    List<MatchDataSources.EventValue> toEventValues() {
        List<MatchDataSources.EventValue> out = new ArrayList<>();
        Map<String, Boolean> seen = new HashMap<>();
        for (Action a : actions) {
            if (a.eventId == null || seen.containsKey(a.eventId)) continue;
            seen.put(a.eventId, Boolean.TRUE);
            MatchDataSources.EventValue v = new MatchDataSources.EventValue();
            v.eventId = a.eventId;
            v.vaep = a.vaep;
            v.xt = a.xt;
            out.add(v);
        }
        return out;
    }

    /** Lookup by the unique key. Null when the index is not in the file. */
    Action bySpadlIndex(int spadlIndex) {
        return byIndex.get(spadlIndex);
    }

    /**
     * Lookup by source event id. Null for unknown ids and for synthetic
     * dribbles (they have no event id). When one event produced two SPADL
     * actions (interception-pass), the first is returned.
     */
    Action byEventId(String eventId) {
        return eventId == null ? null : byEventId.get(eventId);
    }

    /** True when the file itself warns its VAEP values are approximate. */
    boolean isSampleVaepApproximate() {
        return caveat != null && !caveat.isEmpty();
    }

    /** The file's own caveat text, or null. Shown verbatim in the UI. */
    String caveat() {
        return caveat;
    }

    /** "xT +0.19" / "VAEP -0.04" / "xG 0.78" / "--" when the model did not value it. */
    static String formatValue(String label, Double value) {
        if (value == null || !Double.isFinite(value)) {
            return label + " --";
        }
        return label + " " + (value >= 0 ? "+" : "-")
                + String.format(Locale.US, "%.2f", Math.abs(value));
    }

    /**
     * Grades one "judge this action" answer against the model's value:
     * 2 points for the exact band, 1 for an adjacent band, 0 otherwise.
     * A null model value (the model did not value this action) cannot be
     * graded and returns -1, so the exercise never scores a guess against
     * nothing.
     */
    static int grade(Band userBand, Double modelValue) {
        if (modelValue == null || userBand == null
                || !Double.isFinite(modelValue)) {
            return -1;
        }
        int distance = Math.abs(userBand.score - Band.ofValue(modelValue).score);
        return distance == 0 ? 2 : distance == 1 ? 1 : 0;
    }

    /** Highest-VAEP actions first (the moments that most changed the game). */
    List<Action> topByVaep(int n) {
        return top(n, new Comparator<Action>() {
            @Override
            public int compare(Action a, Action b) {
                return Double.compare(
                        b.vaep == null ? Double.NEGATIVE_INFINITY : b.vaep,
                        a.vaep == null ? Double.NEGATIVE_INFINITY : a.vaep);
            }
        });
    }

    /** Highest-xT actions first (the best ball movements). */
    List<Action> topByXt(int n) {
        return top(n, new Comparator<Action>() {
            @Override
            public int compare(Action a, Action b) {
                return Double.compare(
                        b.xt == null ? Double.NEGATIVE_INFINITY : b.xt,
                        a.xt == null ? Double.NEGATIVE_INFINITY : a.xt);
            }
        });
    }

    private List<Action> top(int n, Comparator<Action> cmp) {
        List<Action> sorted = new ArrayList<>(actions);
        Collections.sort(sorted, cmp);
        return Collections.unmodifiableList(
                sorted.subList(0, Math.min(Math.max(n, 0), sorted.size())));
    }

    /** Total VAEP per team -- "which team created more value". */
    Map<String, Double> sumVaepByTeam() {
        return sumByTeam(new ValueOf() {
            @Override
            public Double get(Action a) {
                return a.vaep;
            }
        });
    }

    /** Total xT per team, over the actions xT values. */
    Map<String, Double> sumXtByTeam() {
        return sumByTeam(new ValueOf() {
            @Override
            public Double get(Action a) {
                return a.xt;
            }
        });
    }

    private interface ValueOf {
        Double get(Action a);
    }

    private Map<String, Double> sumByTeam(ValueOf valueOf) {
        Map<String, Double> sums = new HashMap<>();
        for (Action a : actions) {
            Double v = valueOf.get(a);
            if (v == null || a.team == null) {
                continue;
            }
            Double prev = sums.get(a.team);
            sums.put(a.team, (prev == null ? 0.0 : prev) + v);
        }
        return sums;
    }
}
