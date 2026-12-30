package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Session efficiency instrumentation (lane C2, 12 Dec 2026) — pure logic,
 * no Android and no org.json, so it compiles and tests on a plain JVM.
 *
 * What this measures, honestly: a PROXY for learning gain per active
 * minute, not proven learning. The headline metric is first-attempt
 * correct answers per active minute. Retrieval-grade delta and
 * competency-evidence delta are recorded alongside when the caller can
 * supply them, and are reported separately — they are never blended
 * into the headline number with invented weights, because the three
 * quantities have different units and a weighted sum would be fake
 * precision.
 *
 * Active time: gaps between events count fully up to
 * {@link #IDLE_THRESHOLD_MS}; the part of a gap beyond the threshold
 * (idle, backgrounded, phone put down) is excluded and reported as
 * idleExcludedMs so the exclusion is auditable, never silent. Explicit
 * pause()/resume() (Activity background/foreground) excludes the whole
 * paused span regardless of length.
 *
 * Honesty rules enforced here, not left to the UI:
 *  - a session shorter than {@link #MIN_ACTIVE_MS} or with no attempted
 *    items has no metric (NaN), it is stored but excluded;
 *  - a trend is only produced with at least {@link #MIN_TREND_SESSIONS}
 *    eligible sessions OF THE SAME TYPE;
 *  - unlike session types are never pooled: {@link #trend} filters by
 *    type and {@link #comparisonLabel} names both types when a caller
 *    puts two types side by side.
 *
 * First-attempt semantics belong to the caller (the day-scale
 * first-attempt rule lives in the scoring lane): the tracker counts an
 * attempt as first-attempt only when the caller marks it so, and each
 * item id is counted once, so a re-tap or a retry inside the same
 * session cannot inflate the numerator.
 *
 * Storage: one versioned key in the existing KeyValueStore pattern
 * ({@code new StoreKeyValue(a.store)}, as used by HomeHub /
 * ImmersivePhaseSession / ProfileHub), local only, no PII — timestamps,
 * counts and deltas only, no lesson text, no answers. The codec is a
 * plain delimited string so this file needs no JSON library; malformed
 * lines are skipped on decode, never fatal.
 */
final class SessionEfficiency {

    /** Gap beyond this is treated as idle/background and excluded. */
    static final long IDLE_THRESHOLD_MS = 120_000L;
    /** Below this much active time a session has no metric. */
    static final long MIN_ACTIVE_MS = 30_000L;
    /** Eligible same-type sessions required before any trend is shown. */
    static final int MIN_TREND_SESSIONS = 5;
    /** History cap; oldest records drop first. */
    static final int MAX_HISTORY = 200;
    static final String STORE_KEY = "efficiency.sessions.v1";
    static final int SCHEMA_VERSION = 1;

    static final String HONESTY_CAPTION =
            "Proxy only: first-attempt correct per active minute. "
                    + "It is not proven learning, and easy items raise it.";

    private SessionEfficiency() {
    }

    /** Unlike types are never pooled or compared without a label. */
    enum Type {
        DAILY_SESSION("Daily session"),
        DECIDE("Decide"),
        STUDY("Study"),
        SIMULATOR("Simulator"),
        OTHER("Session");

        final String label;

        Type(String label) {
            this.label = label;
        }

        static Type fromName(String name) {
            for (Type t : values()) {
                if (t.name().equals(name)) return t;
            }
            return OTHER;
        }
    }

    /** One finished (or abandoned) session. Immutable. */
    static final class Record {
        final Type type;
        final long startedAtMs;
        final long activeMs;
        final long idleExcludedMs;
        final int itemsAttempted;
        final int firstAttemptCorrect;
        final int firstAttemptTotal;
        /** Null when the caller could not supply it — never faked as 0. */
        final Double retrievalGradeDelta;
        /** Null when the caller could not supply it — never faked as 0. */
        final Double competencyEvidenceDelta;
        final boolean completed;
        /** Per-phase active ms (ENTER/SEE/DECIDE/APPLY/RETAIN…), may be empty. */
        final Map<String, Long> phaseActiveMs;

        Record(Type type, long startedAtMs, long activeMs, long idleExcludedMs,
                int itemsAttempted, int firstAttemptCorrect, int firstAttemptTotal,
                Double retrievalGradeDelta, Double competencyEvidenceDelta,
                boolean completed, Map<String, Long> phaseActiveMs) {
            this.type = type == null ? Type.OTHER : type;
            this.startedAtMs = startedAtMs;
            this.activeMs = Math.max(0L, activeMs);
            this.idleExcludedMs = Math.max(0L, idleExcludedMs);
            this.itemsAttempted = Math.max(0, itemsAttempted);
            this.firstAttemptTotal = Math.max(0, firstAttemptTotal);
            this.firstAttemptCorrect = Math.max(0,
                    Math.min(firstAttemptCorrect, this.firstAttemptTotal));
            this.retrievalGradeDelta = retrievalGradeDelta;
            this.competencyEvidenceDelta = competencyEvidenceDelta;
            this.completed = completed;
            this.phaseActiveMs = phaseActiveMs == null
                    ? Collections.<String, Long>emptyMap()
                    : Collections.unmodifiableMap(new LinkedHashMap<>(phaseActiveMs));
        }

        double activeMinutes() {
            return activeMs / 60_000.0;
        }

        /** Eligible for metric/trend: completed, long enough, items attempted. */
        boolean eligible() {
            return completed && activeMs >= MIN_ACTIVE_MS && itemsAttempted > 0
                    && firstAttemptTotal > 0;
        }

        /**
         * Headline proxy: first-attempt correct per active minute.
         * NaN when ineligible — callers must render "—", not 0.
         */
        double gainPerMinute() {
            if (!eligible()) return Double.NaN;
            return firstAttemptCorrect / activeMinutes();
        }

        /** Separate, unblended: retrieval-grade delta per active minute, or NaN. */
        double retrievalDeltaPerMinute() {
            if (!eligible() || retrievalGradeDelta == null) return Double.NaN;
            return retrievalGradeDelta / activeMinutes();
        }

        /** Separate, unblended: competency-evidence delta per active minute, or NaN. */
        double evidenceDeltaPerMinute() {
            if (!eligible() || competencyEvidenceDelta == null) return Double.NaN;
            return competencyEvidenceDelta / activeMinutes();
        }
    }

    /**
     * Live tracker for one session. The caller passes timestamps
     * (System.currentTimeMillis() at the seam) so this stays pure and
     * testable. One tracker per session; not thread-safe, UI thread only.
     */
    static final class Tracker {
        private final Type type;
        private final long startedAtMs;
        private long lastEventMs;
        private long activeMs;
        private long idleExcludedMs;
        private boolean paused;
        private long pausedAtMs;
        private boolean finished;
        private String currentPhase;
        private final Map<String, Long> phaseActiveMs = new LinkedHashMap<>();
        private final Set<String> seenItemIds = new LinkedHashSet<>();
        private int itemsAttempted;
        private int firstAttemptCorrect;
        private int firstAttemptTotal;
        private Double retrievalGradeDelta;
        private Double competencyEvidenceDelta;

        Tracker(Type type, long nowMs) {
            this.type = type == null ? Type.OTHER : type;
            this.startedAtMs = nowMs;
            this.lastEventMs = nowMs;
        }

        /** Any user-visible progress: phase render, tap, scroll settle. */
        void event(long nowMs) {
            accrue(nowMs);
        }

        /** Phase boundary; the elapsed span is credited to the phase left. */
        void phase(String phaseName, long nowMs) {
            accrue(nowMs);
            currentPhase = phaseName;
        }

        /** App backgrounded: the whole span until resume() is excluded. */
        void pause(long nowMs) {
            if (paused || finished) return;
            accrue(nowMs);
            paused = true;
            pausedAtMs = nowMs;
        }

        void resume(long nowMs) {
            if (!paused || finished) return;
            paused = false;
            idleExcludedMs += Math.max(0L, nowMs - pausedAtMs);
            lastEventMs = nowMs;
        }

        /**
         * One judged item. {@code itemId} dedupes: a second call with the
         * same id (re-tap, same-session retry) changes nothing.
         * {@code firstAttempt} is the caller's day-scale judgement.
         */
        void itemAttempt(String itemId, boolean firstAttempt, boolean correct, long nowMs) {
            accrue(nowMs);
            String id = itemId == null ? "" : itemId;
            if (!id.isEmpty() && !seenItemIds.add(id)) return;
            itemsAttempted++;
            if (firstAttempt) {
                firstAttemptTotal++;
                if (correct) firstAttemptCorrect++;
            }
        }

        /** Optional deltas, supplied by the caller when a real source exists. */
        void setRetrievalGradeDelta(double delta) {
            retrievalGradeDelta = delta;
        }

        void setCompetencyEvidenceDelta(double delta) {
            competencyEvidenceDelta = delta;
        }

        Record finish(boolean completed, long nowMs) {
            if (!finished) {
                if (paused) {
                    idleExcludedMs += Math.max(0L, nowMs - pausedAtMs);
                    paused = false;
                } else {
                    accrue(nowMs);
                }
                finished = true;
            }
            return new Record(type, startedAtMs, activeMs, idleExcludedMs,
                    itemsAttempted, firstAttemptCorrect, firstAttemptTotal,
                    retrievalGradeDelta, competencyEvidenceDelta, completed,
                    phaseActiveMs);
        }

        private void accrue(long nowMs) {
            if (finished || paused) return;
            long gap = nowMs - lastEventMs;
            if (gap < 0) gap = 0; // clock moved backwards: credit nothing
            long counted = Math.min(gap, IDLE_THRESHOLD_MS);
            activeMs += counted;
            idleExcludedMs += gap - counted;
            if (currentPhase != null && counted > 0) {
                Long prev = phaseActiveMs.get(currentPhase);
                phaseActiveMs.put(currentPhase, (prev == null ? 0L : prev) + counted);
            }
            lastEventMs = nowMs;
        }
    }

    // ---- Trend ------------------------------------------------------------

    static final class Trend {
        final boolean shown;
        /** Eligible same-type sessions behind this result. */
        final int n;
        /** Median gain/min of the most recent sessions; NaN when not shown. */
        final double recentMedian;
        /** Median gain/min of the preceding sessions; NaN when not shown. */
        final double baselineMedian;
        /** Percent change recent vs baseline; NaN when not shown or baseline 0. */
        final double percentChange;
        final Type type;

        Trend(boolean shown, int n, double recentMedian, double baselineMedian,
                double percentChange, Type type) {
            this.shown = shown;
            this.n = n;
            this.recentMedian = recentMedian;
            this.baselineMedian = baselineMedian;
            this.percentChange = percentChange;
            this.type = type;
        }

        /** Label that always names the type and n — never a bare arrow. */
        String label() {
            if (!shown) {
                return "Trend after " + MIN_TREND_SESSIONS + " " + type.label
                        + " sessions · n=" + n;
            }
            if (Double.isNaN(percentChange)) {
                return type.label + " · n=" + n + " · baseline 0, no % shown";
            }
            return String.format(Locale.ROOT, "%s · n=%d · %+.0f%% vs earlier",
                    type.label, n, percentChange);
        }
    }

    /**
     * Same-type trend only. Records of other types are ignored, so a
     * pooled unlike-type trend cannot be produced through this API.
     * Recent = last up to 3 eligible; baseline = up to 4 before them.
     */
    static Trend trend(List<Record> history, Type type) {
        Type wanted = type == null ? Type.OTHER : type;
        List<Double> gains = new ArrayList<>();
        if (history != null) {
            List<Record> sorted = new ArrayList<>(history);
            Collections.sort(sorted, (x, y) -> Long.compare(x.startedAtMs, y.startedAtMs));
            for (Record r : sorted) {
                if (r != null && r.type == wanted && r.eligible()) {
                    gains.add(r.gainPerMinute());
                }
            }
        }
        int n = gains.size();
        if (n < MIN_TREND_SESSIONS) {
            return new Trend(false, n, Double.NaN, Double.NaN, Double.NaN, wanted);
        }
        int recentCount = Math.min(3, n - 2);
        List<Double> recent = gains.subList(n - recentCount, n);
        List<Double> baseline = gains.subList(Math.max(0, n - recentCount - 4), n - recentCount);
        double recentMedian = median(recent);
        double baselineMedian = median(baseline);
        double pct = baselineMedian > 0
                ? (recentMedian - baselineMedian) / baselineMedian * 100.0
                : Double.NaN;
        return new Trend(true, n, recentMedian, baselineMedian, pct, wanted);
    }

    /**
     * Mandatory label when two types are displayed side by side. Same
     * type needs no warning; unlike types are named, never silently
     * ranked against each other.
     */
    static String comparisonLabel(Type a, Type b) {
        Type x = a == null ? Type.OTHER : a;
        Type y = b == null ? Type.OTHER : b;
        if (x == y) return x.label + " only";
        return x.label + " vs " + y.label + " — unlike sessions, not directly comparable";
    }

    private static double median(List<Double> values) {
        List<Double> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        int mid = sorted.size() / 2;
        if (sorted.size() % 2 == 1) return sorted.get(mid);
        return (sorted.get(mid - 1) + sorted.get(mid)) / 2.0;
    }

    // ---- Codec + store ----------------------------------------------------
    // v1|TYPE|startedAtMs|activeMs|idleExcludedMs|items|faCorrect|faTotal|
    // retrievalDeltaOrEmpty|evidenceDeltaOrEmpty|completed0/1|phase:ms,phase:ms
    // One record per line. No free text is stored, so no escaping is needed;
    // phase names are sanitised to [A-Za-z0-9_-] on encode.

    static String encode(Record r) {
        StringBuilder sb = new StringBuilder();
        sb.append('v').append(SCHEMA_VERSION).append('|')
                .append(r.type.name()).append('|')
                .append(r.startedAtMs).append('|')
                .append(r.activeMs).append('|')
                .append(r.idleExcludedMs).append('|')
                .append(r.itemsAttempted).append('|')
                .append(r.firstAttemptCorrect).append('|')
                .append(r.firstAttemptTotal).append('|')
                .append(r.retrievalGradeDelta == null ? "" : r.retrievalGradeDelta.toString())
                .append('|')
                .append(r.competencyEvidenceDelta == null ? "" : r.competencyEvidenceDelta.toString())
                .append('|')
                .append(r.completed ? '1' : '0').append('|');
        boolean first = true;
        for (Map.Entry<String, Long> e : r.phaseActiveMs.entrySet()) {
            if (!first) sb.append(',');
            first = false;
            sb.append(sanitisePhase(e.getKey())).append(':').append(e.getValue());
        }
        return sb.toString();
    }

    /** Null on any malformed line; callers skip nulls. */
    static Record decode(String line) {
        if (line == null) return null;
        String[] p = line.trim().split("\\|", -1);
        if (p.length < 11 || !p[0].equals("v" + SCHEMA_VERSION)) return null;
        try {
            Map<String, Long> phases = new LinkedHashMap<>();
            if (p.length > 11 && !p[11].isEmpty()) {
                for (String pair : p[11].split(",")) {
                    int colon = pair.lastIndexOf(':');
                    if (colon > 0) {
                        phases.put(pair.substring(0, colon),
                                Long.parseLong(pair.substring(colon + 1)));
                    }
                }
            }
            return new Record(Type.fromName(p[1]),
                    Long.parseLong(p[2]), Long.parseLong(p[3]), Long.parseLong(p[4]),
                    Integer.parseInt(p[5]), Integer.parseInt(p[6]), Integer.parseInt(p[7]),
                    p[8].isEmpty() ? null : Double.valueOf(p[8]),
                    p[9].isEmpty() ? null : Double.valueOf(p[9]),
                    "1".equals(p[10]), phases);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String sanitisePhase(String name) {
        if (name == null) return "PHASE";
        String clean = name.replaceAll("[^A-Za-z0-9_-]", "_");
        return clean.isEmpty() ? "PHASE" : clean;
    }

    static List<Record> load(KeyValueStore kv) {
        List<Record> out = new ArrayList<>();
        if (kv == null) return out;
        String raw = kv.get(STORE_KEY, "");
        if (raw == null || raw.isEmpty()) return out;
        for (String line : raw.split("\n")) {
            Record r = decode(line);
            if (r != null) out.add(r);
        }
        return out;
    }

    /** Appends one record, caps history, returns the stored history. */
    static List<Record> append(KeyValueStore kv, Record record) {
        List<Record> history = load(kv);
        if (record != null) history.add(record);
        while (history.size() > MAX_HISTORY) history.remove(0);
        if (kv != null) {
            StringBuilder sb = new StringBuilder();
            for (Record r : history) {
                if (sb.length() > 0) sb.append('\n');
                sb.append(encode(r));
            }
            kv.put(STORE_KEY, sb.toString());
        }
        return history;
    }

    // ---- Current-session registry (background seam) -----------------------
    // MainActivity.onPause/onResume forward here so a backgrounded session
    // stops accruing active time even if the session view stays attached.

    private static Tracker current;

    static void registerCurrent(Tracker tracker) {
        current = tracker;
    }

    static void clearCurrent(Tracker tracker) {
        if (current == tracker) current = null;
    }

    static void pauseCurrent(long nowMs) {
        if (current != null) current.pause(nowMs);
    }

    static void resumeCurrent(long nowMs) {
        if (current != null) current.resume(nowMs);
    }
}
