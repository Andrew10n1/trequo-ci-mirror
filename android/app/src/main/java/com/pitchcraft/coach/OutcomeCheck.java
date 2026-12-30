package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * "Tested next time" — the outcome-feedback loop for the coaching cycle
 * (audit item 3, 10 Dec 2026).
 *
 * <p>What was already there: the Game Model builder and the Decision Trainer
 * score a decision or a session plan against a rubric, and the feedback loop
 * ({@link FeedbackLoop}) steers the next challenge from the weakest axis. What
 * was missing was the other half of the cycle: nothing ever checked whether
 * the decision or plan <i>worked</i> when it was tried. This class closes it.
 * A coach records a testable prediction — "next time we press high, we win
 * the ball in the final third at least 10 times" — and the next imported
 * StatsBomb match is the judge: the metric is recomputed from that match's
 * real events and the check comes back CONFIRMED, REFUTED, or UNCHECKABLE
 * with the reason.
 *
 * <p>Rules, all in code:
 * <ul>
 *   <li>Real data only. Every metric is computed from imported StatsBomb
 *       events ({@link StatsBombStore}, {@link StatsBombAnalysis},
 *       {@link ExpectedThreat}). No metric is ever estimated, and no check
 *       is ever scored against the match it was made from: a check is only
 *       ever run against a <i>different</i> imported match (or the one the
 *       coach named). A check with no later match stays PENDING and says so.</li>
 *   <li>Metrics: final-third ball wins (Ball Recovery + Interception, x &ge;
 *       80 — the same rule the Match Study screen already uses), pressing
 *       triggers, progressive passes, team xG (StatsBomb's own xG), shots,
 *       goals, and team xT (see {@link ExpectedThreat}). xT needs a fittable
 *       grid; when the imported data is too thin the check is UNCHECKABLE,
 *       not scored on a made-up grid.</li>
 *   <li>A check is a prediction with a number: a threshold and a direction
 *       (at least / at most). "We will press better" is not testable and is
 *       not recordable — the record call requires a metric and a threshold.</li>
 *   <li>Checks are stored as JSON under {@link #KEY}. A corrupt store reads
 *       as no checks, never a crash; a single bad record is skipped, not
 *       allowed to hide the rest.</li>
 * </ul>
 *
 * <p>Source: StatsBomb Open Data (github.com/hudl/open-data), under the
 * StatsBomb Public Data User Agreement — not a CC licence. Pure Java except
 * for the JSON record; no Android classes.
 */
final class OutcomeCheck {

    /** Stored checks. */
    static final String KEY = "outcome.checks.v1";

    /** A metric that can be computed from imported StatsBomb events. */
    enum Metric {
        FINAL_THIRD_WINS("Final-third ball wins",
                "Ball Recovery + Interception, x \u2265 80"),
        PRESSING_TRIGGERS("Pressing triggers",
                "Presses that met the ball within 3s and 10 yards"),
        PROGRESSIVE_PASSES("Progressive passes", "Passes gaining \u2265 10 yards toward goal"),
        TEAM_XG("Team xG", "StatsBomb xG, summed over the team's shots"),
        SHOTS("Shots", "Shots by the team"),
        GOALS("Goals", "Goals by the team"),
        XT_TOTAL("Team xT", "Expected Threat created — needs a fittable xT grid");

        final String label;
        final String definition;

        Metric(String label, String definition) {
            this.label = label;
            this.definition = definition;
        }

        /** Display label in the requested language; {@link #label} stays the EN form. */
        String metricLabelFor(boolean german) {
            return OutcomeCheckCopy.outcomeCopy(german,
                    OutcomeCheckCopy.C_METRIC_FINAL_THIRD_WINS + ordinal());
        }

        /** Display definition in the requested language; {@link #definition} stays EN. */
        String metricDefinitionFor(boolean german) {
            return OutcomeCheckCopy.outcomeCopy(german,
                    OutcomeCheckCopy.C_DEF_FINAL_THIRD_WINS + ordinal());
        }

        /** Label form used inside the check line (EN lower-case, DE noun form). */
        String metricLineLabelFor(boolean german) {
            return OutcomeCheckCopy.outcomeCopy(german,
                    OutcomeCheckCopy.C_METRIC_LOWER_FINAL_THIRD_WINS + ordinal());
        }
    }

    enum Status {
        PENDING, CONFIRMED, REFUTED, UNCHECKABLE
    }

    /** One testable prediction, and its verdict once checked. */
    static final class Check {
        final String id;
        final long createdAtMs;
        /** Where it came from: "decision:<id>", "session:<key>" or "matchlab". */
        final String source;
        final String title;
        final String team;
        final Metric metric;
        /** At least this much (AT_LEAST) or at most this much (AT_MOST). */
        final double threshold;
        final boolean atLeast;
        /** 0 = any later imported match; otherwise the match to judge it on. */
        final long checkMatchId;
        /** The match the prediction was made from; never judged on this one. */
        final long sourceMatchId;
        final Status status;
        /** Observed value once checked; null while pending/uncheckable. */
        final Double observed;
        final long checkedMatchId;
        final long checkedAtMs;
        /** "" unless UNCHECKABLE, when it says why. */
        final String note;

        Check(String id, long createdAtMs, String source, String title, String team,
              Metric metric, double threshold, boolean atLeast, long checkMatchId,
              long sourceMatchId, Status status, Double observed, long checkedMatchId,
              long checkedAtMs, String note) {
            this.id = id == null ? "" : id;
            this.createdAtMs = createdAtMs;
            this.source = source == null ? "" : source;
            this.title = title == null ? "" : title;
            this.team = team == null ? "" : team;
            this.metric = metric == null ? Metric.FINAL_THIRD_WINS : metric;
            this.threshold = threshold;
            this.atLeast = atLeast;
            this.checkMatchId = checkMatchId;
            this.sourceMatchId = sourceMatchId;
            this.status = status == null ? Status.PENDING : status;
            this.observed = observed;
            this.checkedMatchId = checkedMatchId;
            this.checkedAtMs = checkedAtMs;
            this.note = note == null ? "" : note;
        }

        boolean isPending() {
            return status == Status.PENDING;
        }
    }

    private OutcomeCheck() {
    }

    /**
     * Records a testable prediction. Returns null when it is not testable:
     * no title, no team, or a non-finite threshold. The id is
     * {@code "oc-" + createdAtMs}; two records in the same millisecond keep
     * separate ids because the store appends rather than replacing by id.
     */
    static Check record(KeyValueStore store, long nowMs, String source, String title,
                        String team, Metric metric, double threshold, boolean atLeast,
                        long checkMatchId, long sourceMatchId) {
        if (store == null || title == null || title.trim().isEmpty()
                || team == null || team.trim().isEmpty()
                || !Double.isFinite(threshold)) return null;
        List<Check> all = all(store);
        String id = "oc-" + nowMs + "-" + all.size();
        Check c = new Check(id, nowMs, source, title.trim(), team.trim(), metric,
                threshold, atLeast, checkMatchId, sourceMatchId, Status.PENDING,
                null, 0, 0, "");
        all.add(c);
        return write(store, all) ? c : null;
    }

    static List<Check> all(KeyValueStore store) {
        List<Check> out = new ArrayList<>();
        if (store == null) return out;
        try {
            String raw = store.get(KEY, "");
            if (raw == null || raw.trim().isEmpty()) return out;
            JSONObject root = new JSONObject(raw);
            JSONArray arr = root.optJSONArray("checks");
            if (arr == null) return out;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Check c = parse(o);
                if (c != null) out.add(c);
            }
        } catch (JSONException e) {
            return out;
        }
        return out;
    }

    static List<Check> pending(KeyValueStore store) {
        List<Check> out = new ArrayList<>();
        for (Check c : all(store)) if (c.isPending()) out.add(c);
        return out;
    }

    /**
     * Checks every pending prediction against the imported matches. A check is
     * judged on the named match when one was set, otherwise on the earliest
     * imported match that is not the one it was made from (by date, then id).
     * A check with no such match stays PENDING. Returns the checks that
     * changed status. The store is written once, only when something changed.
     */
    static List<Check> checkAll(KeyValueStore store, List<StatsBombStore.Match> matches,
                                long nowMs) {
        List<Check> changed = new ArrayList<>();
        if (store == null) return changed;
        List<Check> all = all(store);
        boolean dirty = false;
        for (int i = 0; i < all.size(); i++) {
            Check c = all.get(i);
            if (!c.isPending()) continue;
            StatsBombStore.Match judge = judgeMatch(c, matches);
            if (judge == null) continue;
            Check judged = judge(c, judge, matches, nowMs);
            all.set(i, judged);
            changed.add(judged);
            dirty = true;
        }
        if (dirty) write(store, all);
        return changed;
    }

    /** The match that judges a check, or null when there is none yet. */
    static StatsBombStore.Match judgeMatch(Check c, List<StatsBombStore.Match> matches) {
        if (c == null || matches == null) return null;
        if (c.checkMatchId != 0) {
            for (StatsBombStore.Match m : matches) {
                if (m != null && m.id == c.checkMatchId && m.id != c.sourceMatchId) return m;
            }
            return null;
        }
        StatsBombStore.Match best = null;
        for (StatsBombStore.Match m : matches) {
            if (m == null || m.id == c.sourceMatchId) continue;
            if (best == null || compareMatchDate(m, best) < 0) best = m;
        }
        return best;
    }

    /** Earliest date first; undated matches sort after dated ones, then by id. */
    private static int compareMatchDate(StatsBombStore.Match a, StatsBombStore.Match b) {
        String da = a.date == null ? "" : a.date;
        String db = b.date == null ? "" : b.date;
        if (da.isEmpty() && !db.isEmpty()) return 1;
        if (!da.isEmpty() && db.isEmpty()) return -1;
        int byDate = da.compareTo(db);
        return byDate != 0 ? byDate : Long.compare(a.id, b.id);
    }

    /** Judges one check on one match's real events. Never invents a value. */
    static Check judge(Check c, StatsBombStore.Match match, long nowMs) {
        return judge(c, match, null, nowMs);
    }

    /** Pool-aware judge: XT_TOTAL fits on the imported pool, not one match. */
    static Check judge(Check c, StatsBombStore.Match match,
                       List<StatsBombStore.Match> pool, long nowMs) {
        if (c == null || match == null) return c;
        Double observed = observe(c.metric, match.events, c.team, pool);
        if (observed == null) {
            return new Check(c.id, c.createdAtMs, c.source, c.title, c.team, c.metric,
                    c.threshold, c.atLeast, c.checkMatchId, c.sourceMatchId,
                    Status.UNCHECKABLE, null, match.id, nowMs,
                    // Stored note stays canonical EN; lineFor maps it to
                    // German at display time, so stored values never change
                    // with the device language.
                    OutcomeCheckCopy.outcomeCopy(false, c.metric == Metric.XT_TOTAL
                            ? OutcomeCheckCopy.C_NOTE_XT_UNFITTED
                            : OutcomeCheckCopy.C_NOTE_UNCOMPUTABLE));
        }
        boolean passed = c.atLeast ? observed >= c.threshold : observed <= c.threshold;
        return new Check(c.id, c.createdAtMs, c.source, c.title, c.team, c.metric,
                c.threshold, c.atLeast, c.checkMatchId, c.sourceMatchId,
                passed ? Status.CONFIRMED : Status.REFUTED,
                observed, match.id, nowMs, "");
    }

    /**
     * The observed value of a metric on a match's real events, or null when it
     * cannot honestly be computed (xT without a fittable grid).
     */
    static Double observe(Metric metric, List<StatsBombStore.Event> events, String team) {
        return observe(metric, events, team, null);
    }

    /**
     * Pool-aware observe: XT_TOTAL uses the pooled grid over every
     * imported match (the judged match included in the pool fit, as in
     * DataDepth/Guided); without a pool it falls back to the single
     * match and refuses below the pooled floors.
     */
    static Double observe(Metric metric, List<StatsBombStore.Event> events,
                          String team, List<StatsBombStore.Match> pool) {
        if (metric == null || events == null || team == null) return null;
        switch (metric) {
            case FINAL_THIRD_WINS: {
                int n = 0;
                for (StatsBombStore.Event e : events) {
                    if (e == null || !team.equals(e.team) || !e.hasLocation()) continue;
                    if (("Ball Recovery".equals(e.type) || "Interception".equals(e.type))
                            && e.x >= 80.0) n++;
                }
                return (double) n;
            }
            case PRESSING_TRIGGERS:
                return (double) StatsBombAnalysis.pressingTriggers(events, team).size();
            case PROGRESSIVE_PASSES:
                return (double) StatsBombAnalysis.progressivePasses(events, team).size();
            case TEAM_XG: {
                double total = 0.0;
                for (StatsBombStore.MapPoint p : StatsBombStore.shotMap(events, team)) {
                    total += p.xg;
                }
                return total;
            }
            case SHOTS:
                return (double) StatsBombStore.shotMap(events, team).size();
            case GOALS: {
                int n = 0;
                for (StatsBombStore.Event e : events) {
                    if (e != null && team.equals(e.team) && StatsBombStore.isGoal(e)) n++;
                }
                return (double) n;
            }
            case XT_TOTAL: {
                ExpectedThreat.Fit fit = pool == null || pool.isEmpty()
                        ? ExpectedThreat.fit(events)
                        : ExpectedThreat.fitPooled(pool);
                if (!fit.available) return null;
                return ExpectedThreat.teamXt(fit, events, team);
            }
            default:
                return null;
        }
    }

    /** One line for a check: what was predicted, and what happened. */
    static String line(Check c) {
        return lineFor(c, "de".equals(Locale.getDefault().getLanguage()));
    }

    /** German-flag form of {@link #line}; EN output is byte-identical. */
    static String lineFor(Check c, boolean german) {
        if (c == null) return "";
        String head = OutcomeCheckCopy.outcomeFmt(german, OutcomeCheckCopy.C_LINE_HEAD,
                c.title, c.team,
                OutcomeCheckCopy.outcomeCopy(german, c.atLeast
                        ? OutcomeCheckCopy.C_AT_LEAST : OutcomeCheckCopy.C_AT_MOST),
                formatNumber(c.threshold), c.metric.metricLineLabelFor(german));
        switch (c.status) {
            case PENDING:
                return head + OutcomeCheckCopy.outcomeCopy(german,
                        OutcomeCheckCopy.C_LINE_PENDING);
            case CONFIRMED:
                return head + OutcomeCheckCopy.outcomeFmt(german,
                        OutcomeCheckCopy.C_LINE_CONFIRMED, formatNumber(c.observed));
            case REFUTED:
                return head + OutcomeCheckCopy.outcomeFmt(german,
                        OutcomeCheckCopy.C_LINE_REFUTED, formatNumber(c.observed));
            case UNCHECKABLE:
                return head + OutcomeCheckCopy.outcomeFmt(german,
                        OutcomeCheckCopy.C_LINE_UNCHECKABLE, noteForDisplay(c.note, german));
            default:
                return head;
        }
    }

    /**
     * The stored judge note is canonical EN; the two known notes render
     * in German for display, anything else (older or foreign text)
     * renders as stored.
     */
    static String noteForDisplay(String note, boolean german) {
        if (!german || note == null) return note == null ? "" : note;
        if (note.equals(OutcomeCheckCopy.outcomeCopy(false,
                OutcomeCheckCopy.C_NOTE_XT_UNFITTED))) {
            return OutcomeCheckCopy.outcomeCopy(true, OutcomeCheckCopy.C_NOTE_XT_UNFITTED);
        }
        if (note.equals(OutcomeCheckCopy.outcomeCopy(false,
                OutcomeCheckCopy.C_NOTE_UNCOMPUTABLE))) {
            return OutcomeCheckCopy.outcomeCopy(true, OutcomeCheckCopy.C_NOTE_UNCOMPUTABLE);
        }
        return note;
    }

    static String formatNumber(Double v) {
        if (v == null) return "?";
        return formatNumber(v.doubleValue());
    }

    static String formatNumber(double v) {
        if (v == Math.floor(v) && Math.abs(v) < 10000) return String.valueOf((long) v);
        return String.format(Locale.ROOT, "%.2f", v);
    }

    /** Metric labels in enum order, for the record form's chip row. */
    static String[] metricLabels() {
        return metricLabelsFor("de".equals(Locale.getDefault().getLanguage()));
    }

    /** German-flag form of {@link #metricLabels}; order is enum order either way. */
    static String[] metricLabelsFor(boolean german) {
        Metric[] values = Metric.values();
        String[] labels = new String[values.length];
        for (int i = 0; i < values.length; i++) labels[i] = values[i].metricLabelFor(german);
        return labels;
    }

    private static Check parse(JSONObject o) {
        try {
            String metricName = str(o, "metric");
            Metric metric = Metric.FINAL_THIRD_WINS;
            if (!metricName.isEmpty()) {
                try {
                    metric = Metric.valueOf(metricName);
                } catch (IllegalArgumentException ignored) {
                    return null;
                }
            }
            String statusName = str(o, "status");
            Status status = Status.PENDING;
            if (!statusName.isEmpty()) {
                try {
                    status = Status.valueOf(statusName);
                } catch (IllegalArgumentException ignored) {
                    return null;
                }
            }
            Double observed = o.isNull("observed") ? null : num(o.opt("observed"));
            return new Check(str(o, "id"), o.optLong("createdAtMs", 0), str(o, "source"),
                    str(o, "title"), str(o, "team"), metric, o.optDouble("threshold", 0),
                    o.optBoolean("atLeast", true), o.optLong("checkMatchId", 0),
                    o.optLong("sourceMatchId", 0), status, observed,
                    o.optLong("checkedMatchId", 0), o.optLong("checkedAtMs", 0),
                    str(o, "note"));
        } catch (Exception e) {
            return null;
        }
    }

    private static boolean write(KeyValueStore store, List<Check> all) {
        try {
            JSONObject root = new JSONObject();
            root.put("v", 1);
            JSONArray arr = new JSONArray();
            for (Check c : all) arr.put(toJson(c));
            root.put("checks", arr);
            store.put(KEY, root.toString());
            return true;
        } catch (JSONException e) {
            return false;
        }
    }

    private static JSONObject toJson(Check c) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", c.id);
        o.put("createdAtMs", c.createdAtMs);
        o.put("source", c.source);
        o.put("title", c.title);
        o.put("team", c.team);
        o.put("metric", c.metric.name());
        o.put("threshold", c.threshold);
        o.put("atLeast", c.atLeast);
        o.put("checkMatchId", c.checkMatchId);
        o.put("sourceMatchId", c.sourceMatchId);
        o.put("status", c.status.name());
        if (c.observed != null) o.put("observed", c.observed.doubleValue());
        o.put("checkedMatchId", c.checkedMatchId);
        o.put("checkedAtMs", c.checkedAtMs);
        o.put("note", c.note);
        return o;
    }

    /** Null-safe string read: a JSON null reads as "", never the literal "null". */
    private static String str(JSONObject o, String key) {
        if (o == null || o.isNull(key)) return "";
        Object v = o.opt(key);
        return v instanceof String ? (String) v : "";
    }

    private static Double num(Object v) {
        if (v instanceof Number) {
            double d = ((Number) v).doubleValue();
            return Double.isFinite(d) ? d : null;
        }
        return null;
    }
}
