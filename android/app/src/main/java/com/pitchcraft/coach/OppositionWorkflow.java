package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Opposition workflow (transform lane 7b, P3-6, 11 Dec 2026): structured scout, plan,
 * then a post-match audit against what actually happened. The StatsBomb event stream
 * is the ground truth — the audit never grades the coach, it reports what the data
 * shows for each checkable expectation in the plan.
 *
 * A plan's free-text focus lines are the coach's own words and are never auto-judged.
 * Only the five typed expectations are audited, each against a documented rule of
 * thumb over the event stream. A rule of thumb is not a finding: a verdict says
 * "seen in the data" / "not seen in the data" / "too few events to judge", never
 * "you were right/wrong".
 *
 * Storage: additive key "opposition.workflow.v1", device only. Corrupt blobs are
 * never overwritten (J11 class, same rule as MatchClipStore/MatchHistoryStore):
 * save() refuses and leaves the blob alone.
 */
final class OppositionWorkflow {
    static final String KEY = "opposition.workflow.v1";
    static final int MAX_PLANS = 50;
    static final int MAX_TEXT = 200;
    /** Below this many events, any spread is noise; the audit says so instead of judging. */
    static final int STEADY_LOG = MatchDataReport.STEADY_LOG;

    /** Checkable expectations. Stored by name; the audit rule for each is in {@link #audit}. */
    static final String EXP_PRESSURE_HIGH = "PRESSURE_HIGH";
    static final String EXP_LOW_BLOCK = "LOW_BLOCK";
    static final String EXP_COUNTER_THREAT = "COUNTER_THREAT";
    static final String EXP_SET_PIECE_THREAT = "SET_PIECE_THREAT";
    static final String EXP_POSSESSION_DOMINANT = "POSSESSION_DOMINANT";
    static final String[] EXPECTATIONS = {
            EXP_PRESSURE_HIGH, EXP_LOW_BLOCK, EXP_COUNTER_THREAT,
            EXP_SET_PIECE_THREAT, EXP_POSSESSION_DOMINANT};

    /** Human-readable label for an expectation id; "" for an unknown id. */
    static String expectationLabel(String id) {
        if (EXP_PRESSURE_HIGH.equals(id)) return "Presses high and often";
        if (EXP_LOW_BLOCK.equals(id)) return "Sits in a low block";
        if (EXP_COUNTER_THREAT.equals(id)) return "Dangerous on the counter";
        if (EXP_SET_PIECE_THREAT.equals(id)) return "Threat from set pieces";
        if (EXP_POSSESSION_DOMINANT.equals(id)) return "Dominates possession";
        return "";
    }

    static final class Plan {
        String id = "";
        String opponent = "";
        String shape = "";
        /** The coach's own focus lines, one per line. Never auto-judged. */
        String focus = "";
        final List<String> expectations = new ArrayList<>();
        /** Canonical StatsBomb match the plan was built against; 0 = none. */
        long matchId;
        long createdAt;
    }

    /** What the event stream actually shows for the planned opponent. */
    static final class Actuals {
        String opponentTeam = "";
        int events;
        int pressures;
        int counterSequences;
        int setPieceShots;
        int setPieceGoals;
        double setPieceXg;
        int shots;
        int goals;
        double xg;
        int passes;
        int passesTotal;
        /** Opponent share of all passes, 0..1; 0 when no passes were logged. */
        double passShare;
    }

    enum Verdict { CONFIRMED, CONTRADICTED, NO_EVIDENCE }

    static final class AuditLine {
        final String expectation;
        final String expected;
        final String actual;
        final Verdict verdict;

        AuditLine(String expectation, String expected, String actual, Verdict verdict) {
            this.expectation = expectation;
            this.expected = expected;
            this.actual = actual;
            this.verdict = verdict;
        }
    }

    static final class Audit {
        final Plan plan;
        final StatsBombStore.Match match;
        final Actuals actuals;
        final List<AuditLine> lines = new ArrayList<>();

        Audit(Plan plan, StatsBombStore.Match match, Actuals actuals) {
            this.plan = plan;
            this.match = match;
            this.actuals = actuals;
        }
    }

    private final KeyValueStore store;

    OppositionWorkflow(KeyValueStore store) {
        this.store = store;
    }

    List<Plan> all() {
        List<Plan> p = parseStrict(store.get(KEY, ""));
        return p == null ? new ArrayList<Plan>() : p;
    }

    Plan byId(String id) {
        if (id == null) return null;
        for (Plan p : all()) if (id.equals(p.id)) return p;
        return null;
    }

    /**
     * Saves a plan (new or updated by id). Returns the saved plan, or null when the
     * plan is empty or the stored blob is unreadable (left untouched).
     */
    Plan save(Plan plan) {
        if (plan == null || plan.opponent == null || plan.opponent.trim().isEmpty()) return null;
        List<Plan> list = parseStrict(store.get(KEY, ""));
        if (list == null) {
            android.util.Log.w("TrequoOpposition", "Plan not saved: stored plans are unreadable, keeping the blob untouched");
            return null;
        }
        plan.opponent = clean(plan.opponent);
        plan.shape = clean(plan.shape);
        plan.focus = cleanMultiline(plan.focus);
        if (plan.id == null || plan.id.isEmpty()) {
            plan.id = plan.createdAt + "-" + Math.abs(plan.opponent.toLowerCase(Locale.ROOT).hashCode());
        }
        if (plan.createdAt == 0) plan.createdAt = System.currentTimeMillis();
        boolean replaced = false;
        for (int i = 0; i < list.size(); i++) {
            if (plan.id.equals(list.get(i).id)) {
                list.set(i, plan);
                replaced = true;
            }
        }
        if (!replaced) {
            list.add(plan);
            while (list.size() > MAX_PLANS) list.remove(0);
        }
        return write(list) ? plan : null;
    }

    void delete(String id) {
        if (id == null) return;
        List<Plan> list = parseStrict(store.get(KEY, ""));
        if (list == null) return;
        for (int i = list.size() - 1; i >= 0; i--) {
            if (id.equals(list.get(i).id)) list.remove(i);
        }
        write(list);
    }

    /**
     * Audits a plan against a stored StatsBomb match. Null when the planned opponent
     * is not one of the match's teams — the audit refuses rather than judging the
     * wrong team. The plan's free-text focus is carried, never judged.
     */
    static Audit audit(Plan plan, StatsBombStore.Match match) {
        if (plan == null || match == null) return null;
        Actuals actuals = actualsFor(plan.opponent, match);
        if (actuals == null) return null;
        Audit out = new Audit(plan, match, actuals);
        boolean thin = actuals.events < STEADY_LOG;
        for (String exp : plan.expectations) {
            out.lines.add(lineFor(exp, actuals, thin));
        }
        return out;
    }

    /** The opponent's numbers from the event stream; null when the opponent is not in the match. */
    static Actuals actualsFor(String opponent, StatsBombStore.Match match) {
        if (opponent == null || match == null) return null;
        String needle = opponent.trim().toLowerCase(Locale.ROOT);
        if (needle.isEmpty()) return null;
        String team = null;
        if (match.homeTeam != null && match.homeTeam.trim().toLowerCase(Locale.ROOT).contains(needle)) team = match.homeTeam;
        else if (match.awayTeam != null && match.awayTeam.trim().toLowerCase(Locale.ROOT).contains(needle)) team = match.awayTeam;
        if (team == null) {
            // Also match the other way: the stored team name may be the shorter one.
            if (match.homeTeam != null && needle.contains(match.homeTeam.trim().toLowerCase(Locale.ROOT))) team = match.homeTeam;
            else if (match.awayTeam != null && needle.contains(match.awayTeam.trim().toLowerCase(Locale.ROOT))) team = match.awayTeam;
        }
        if (team == null) return null;
        Actuals a = new Actuals();
        a.opponentTeam = team;
        a.events = match.events.size();
        for (StatsBombStore.Event e : match.events) {
            if (e == null) continue;
            boolean opp = team.equals(e.team);
            if ("Pass".equals(e.type)) {
                a.passesTotal++;
                if (opp) a.passes++;
            }
            if (!opp) continue;
            if ("Pressure".equals(e.type)) a.pressures++;
            if ("From Counter".equals(e.playPattern)) a.counterSequences++;
            if ("Shot".equals(e.type)) {
                a.shots++;
                if (e.xg != null) a.xg += e.xg.doubleValue();
                if (StatsBombStore.isGoal(e)) a.goals++;
                if (isSetPiece(e)) {
                    a.setPieceShots++;
                    if (e.xg != null) a.setPieceXg += e.xg.doubleValue();
                    if (StatsBombStore.isGoal(e)) a.setPieceGoals++;
                }
            }
        }
        a.passShare = a.passesTotal == 0 ? 0 : (double) a.passes / a.passesTotal;
        return a;
    }

    /** A set piece is any play pattern but Regular Play (same rule as StatsBombAnalysis.setPieceGroups). */
    static boolean isSetPiece(StatsBombStore.Event e) {
        if (e == null) return false;
        String pattern = e.playPattern == null ? "" : e.playPattern;
        return !pattern.isEmpty() && !"Regular Play".equals(pattern);
    }

    /**
     * One audit line. Thresholds are rules of thumb over a full event stream, stated
     * in the line's actual text so the reader can see the bar. A thin log
     * (&lt; {@link #STEADY_LOG} events) never confirms or contradicts anything.
     */
    static AuditLine lineFor(String expectation, Actuals a, boolean thin) {
        String label = expectationLabel(expectation);
        if (label.isEmpty()) return new AuditLine(expectation, "", "", Verdict.NO_EVIDENCE);
        if (thin) {
            return new AuditLine(label, expectedText(expectation),
                    "Only " + a.events + " events in this match — too few to judge.",
                    Verdict.NO_EVIDENCE);
        }
        if (EXP_PRESSURE_HIGH.equals(expectation)) {
            return new AuditLine(label, expectedText(expectation),
                    a.pressures + " Pressure events.",
                    a.pressures >= 150 ? Verdict.CONFIRMED : a.pressures <= 80 ? Verdict.CONTRADICTED : Verdict.NO_EVIDENCE);
        }
        if (EXP_LOW_BLOCK.equals(expectation)) {
            return new AuditLine(label, expectedText(expectation),
                    Math.round(a.passShare * 100) + "% of passes, " + a.shots + " shots.",
                    a.passShare < 0.35 && a.shots <= 8 ? Verdict.CONFIRMED
                            : a.passShare >= 0.50 ? Verdict.CONTRADICTED : Verdict.NO_EVIDENCE);
        }
        if (EXP_COUNTER_THREAT.equals(expectation)) {
            return new AuditLine(label, expectedText(expectation),
                    a.counterSequences + " From Counter sequences.",
                    a.counterSequences >= 8 ? Verdict.CONFIRMED : a.counterSequences <= 2 ? Verdict.CONTRADICTED : Verdict.NO_EVIDENCE);
        }
        if (EXP_SET_PIECE_THREAT.equals(expectation)) {
            return new AuditLine(label, expectedText(expectation),
                    a.setPieceShots + " set-piece shots, " + a.setPieceGoals + " set-piece goals.",
                    a.setPieceGoals >= 1 || a.setPieceShots >= 3 ? Verdict.CONFIRMED
                            : a.setPieceShots == 0 ? Verdict.CONTRADICTED : Verdict.NO_EVIDENCE);
        }
        if (EXP_POSSESSION_DOMINANT.equals(expectation)) {
            return new AuditLine(label, expectedText(expectation),
                    Math.round(a.passShare * 100) + "% of passes.",
                    a.passShare >= 0.60 ? Verdict.CONFIRMED : a.passShare <= 0.45 ? Verdict.CONTRADICTED : Verdict.NO_EVIDENCE);
        }
        return new AuditLine(label, expectedText(expectation), "", Verdict.NO_EVIDENCE);
    }

    private static String expectedText(String expectation) {
        if (EXP_PRESSURE_HIGH.equals(expectation)) return "Expected: 150+ Pressure events.";
        if (EXP_LOW_BLOCK.equals(expectation)) return "Expected: under 35% of passes, 8 shots or fewer.";
        if (EXP_COUNTER_THREAT.equals(expectation)) return "Expected: 8+ From Counter sequences.";
        if (EXP_SET_PIECE_THREAT.equals(expectation)) return "Expected: a set-piece goal, or 3+ set-piece shots.";
        if (EXP_POSSESSION_DOMINANT.equals(expectation)) return "Expected: 60%+ of passes.";
        return "";
    }

    private boolean write(List<Plan> list) {
        try {
            JSONArray out = new JSONArray();
            for (Plan p : list) out.put(toJson(p));
            JSONObject root = new JSONObject();
            root.put("v", 1);
            root.put("plans", out);
            store.put(KEY, root.toString());
            return true;
        } catch (JSONException e) {
            android.util.Log.w("TrequoOpposition", "Opposition plans not saved");
            return false;
        }
    }

    private static JSONObject toJson(Plan p) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", p.id);
        o.put("opponent", p.opponent);
        o.put("shape", p.shape);
        o.put("focus", p.focus);
        JSONArray exps = new JSONArray();
        for (String e : p.expectations) exps.put(e);
        o.put("expectations", exps);
        o.put("matchId", p.matchId);
        o.put("createdAt", p.createdAt);
        return o;
    }

    /** Lenient read: anything unreadable is an empty list. Writers use parseStrict. */
    static List<Plan> parse(String raw) {
        List<Plan> p = parseStrict(raw);
        return p == null ? new ArrayList<Plan>() : p;
    }

    /** Strict parse (J11 class): null when the stored blob is present but unreadable. */
    static List<Plan> parseStrict(String raw) {
        List<Plan> out = new ArrayList<>();
        if (raw == null || raw.trim().isEmpty()) return out;
        try {
            JSONObject root = new JSONObject(raw);
            JSONArray arr = root.optJSONArray("plans");
            for (int i = 0; arr != null && i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Plan p = new Plan();
                p.id = str(o, "id");
                p.opponent = str(o, "opponent");
                p.shape = str(o, "shape");
                p.focus = str(o, "focus");
                JSONArray exps = o.optJSONArray("expectations");
                if (exps != null) {
                    for (int j = 0; j < exps.length(); j++) {
                        String e = exps.optString(j, "");
                        if (!e.isEmpty() && !p.expectations.contains(e)) p.expectations.add(e);
                    }
                }
                p.matchId = o.optLong("matchId", 0);
                p.createdAt = o.optLong("createdAt", 0);
                if (!p.opponent.isEmpty()) out.add(p);
            }
        } catch (Exception e) {
            return null;
        }
        return out;
    }

    /**
     * Read a string field, treating JSON null as "": Android's JSONObject.optString
     * coerces JSONObject.NULL to the literal string "null", while the reference
     * org.json jar returns the fallback — so a bare optString is runtime-dependent
     * for any field the file leaves null. isNull agrees on both runtimes, so guard
     * on it (same rule as CanonicalLibrary).
     */
    static String str(JSONObject o, String key) {
        return o.isNull(key) ? "" : o.optString(key, "");
    }

    private static String clean(String value) {
        if (value == null) return "";
        String trimmed = value.trim();
        return trimmed.length() > MAX_TEXT ? trimmed.substring(0, MAX_TEXT) : trimmed;
    }

    private static String cleanMultiline(String value) {
        if (value == null) return "";
        String trimmed = value.trim();
        int max = MAX_TEXT * 3;
        return trimmed.length() > max ? trimmed.substring(0, max) : trimmed;
    }
}
