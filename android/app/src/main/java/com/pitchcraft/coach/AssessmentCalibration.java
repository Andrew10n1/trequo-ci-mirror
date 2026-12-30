package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Assessment calibration loop (Wave 3, lane W5.3, 12 Dec 2026) — the
 * learner-facing half of calibration: before a graded task he predicts his
 * score, the prediction is committed and locked, and afterwards predicted
 * vs measured is tracked per task type and per theme until the pattern
 * ("overconfident on pressing reads, n=14, predicted 78% vs measured 54%")
 * is earned by sample size — never before.
 *
 * <p>How this composes with the neighbouring machinery (no double-counting):
 * <ul>
 *   <li>{@link ConfidenceCalibration} / PR #60 own the per-answer confidence
 *   tap: certain-accuracy (minimum-n=10, rolling) tightens review target
 *   retrievability, and a confident error carries the diagnosis weight
 *   (fitted by G1's EngineCalibration). That channel is about <em>when to
 *   check again</em>.</li>
 *   <li>This class owns the pre-task <em>predicted score</em> (a percentage,
 *   committed before the task starts). The planner signal below is computed
 *   from the predicted-vs-measured gap only; the confidence tap stored here
 *   is display/evidence and is deliberately ignored by
 *   {@link #plannerBonus}, so one overconfident moment cannot move both
 *   the review schedule and the session plan through two doors.</li>
 *   <li>G1's EngineCalibration owns engine-parameter fitting and its own
 *   outcome log/bands. This lane does not re-fit anything. When G1 is on
 *   main, one line wires {@link #setOutcomeSink} so a settled prediction
 *   also lands in G1's log (merge order noted in the PR body); until then
 *   the sink is a no-op and nothing here depends on G1 existing.</li>
 *   <li>The older {@link Calibration} store (match/transfer, 25-point
 *   steps) keeps its existing screens. Its settled entries are read-merged
 *   into the bands/patterns here (labelled legacy in counts) so history is
 *   not stranded; this class never writes that key.</li>
 * </ul>
 *
 * <p>Honesty rules, enforced in code: a prediction is committed before the
 * task and cannot be edited or re-committed for the same task instance;
 * settling requires a prior commit (no post-hoc "I knew it"); bands with
 * n &lt; {@value #BAND_MIN_N} are labelled too thin to read; the curve as a
 * whole makes no claim until n &ge; {@value #CURVE_MIN_N}; patterns are
 * named only at n &ge; {@value #PATTERN_MIN_N} (aligned with PR #60's
 * confidence minimum-n) with the gap shrunk toward no-claim
 * (gap &times; n/(n+{@value #SHRINK_K})); Brier is labelled derived.
 * A corrupt stored blob is refused, never overwritten.
 *
 * <p>Learning model: guided reading of a labelled synthetic curve first,
 * then a prompted reading of his own data, then unaided — feedback grades
 * the reading against the computed verdict, scaffolding fades after
 * {@value #SOLO_AFTER_PASSES} correct readings.
 */
final class AssessmentCalibration {

    static final String KEY = "assessment.calibration.v1";
    static final String LESSON_KEY = "assessment.calibration.lesson.v1";
    static final int MAX_SETTLED = 400;

    // Task types (graded tasks the loop covers).
    static final String TASK_DECISION = "decision";
    static final String TASK_ANALYSIS = "analysis";
    static final String TASK_TEACH_BACK = "teach-back";
    static final String TASK_VIVA = "viva";
    static final String TASK_SIMULATOR = "simulator-debrief";
    static final String TASK_TRANSFER = "transfer";
    static final String TASK_MATCH = "match";
    static final String TASK_LESSON_QUIZ = "lesson-quiz";

    static final int BAND_MIN_N = 5;      // below: band labelled too thin
    static final int CURVE_MIN_N = 20;    // below: curve makes no claim
    static final int PATTERN_MIN_N = 10;  // PR #60 confidence minimum-n
    static final double SHRINK_K = 10.0;  // pseudo-obs of "no gap" prior
    static final int PATTERN_GAP_PTS = 12;      // raw mean gap to name it
    static final int PATTERN_SHRUNK_PTS = 8;    // and shrunk gap must clear
    static final int STRETCH_MEASURED_MIN = 65; // underconfident AND strong
    static final int SOLO_AFTER_PASSES = 2;

    /** Planner bonus caps (value-density units, cf. DailySession VALUE_*). */
    static final double BONUS_CHECK_SOONER = 0.002;
    static final double BONUS_STRETCH = 0.001;
    /** Combined cap with any other planner bonus (debrief policy etc.). */
    static final double BONUS_COMBINED_CAP = 0.004;

    static final String VERDICT_NOT_ENOUGH = "not-enough-data";
    static final String VERDICT_OVER = "overconfident";
    static final String VERDICT_WELL = "well-calibrated";
    static final String VERDICT_UNDER = "underconfident";

    private AssessmentCalibration() {
    }

    /** Seam for G1: notified once per settle. Default no-op. */
    interface OutcomeSink {
        void onSettled(String taskType, String taskId, String theme,
                       int predictedPct, int measuredPct, long at);
    }

    private static OutcomeSink sink;

    static void setOutcomeSink(OutcomeSink s) {
        sink = s;
    }

    static final class Entry {
        String taskType = "";
        String taskId = "";
        String theme = "";       // canonical (ThemeTags) or ""
        int predicted = -1;      // percent 0..100, committed pre-task
        int confidence;          // 0 = not tapped, else 1..3 (display only)
        int measured = -1;       // percent 0..100, -1 until settled
        long committedAt;
        long settledAt;
        boolean legacy;          // read-merged from Calibration store

        boolean settled() {
            return predicted >= 0 && measured >= 0;
        }

        int gap() {
            return settled() ? predicted - measured : 0;
        }
    }

    // ---------------------------------------------------------------- store

    /**
     * Commits a pre-task prediction. Returns false (and changes nothing)
     * when: no store, blank task id, predicted outside 0..100, the store is
     * corrupt, or a prediction for this task instance already exists —
     * committed means locked; there is no edit path by design.
     */
    static boolean commit(KeyValueStore store, String taskType, String taskId,
                          String theme, int predictedPct, int confidence, long now) {
        if (store == null || taskId == null || taskId.trim().isEmpty()) return false;
        if (predictedPct < 0 || predictedPct > 100) return false;
        List<Entry> list = parseStrict(store.get(KEY, ""));
        if (list == null) return false; // corrupt: refuse, keep the blob
        String id = taskId.trim();
        for (Entry e : list) if (e.taskId.equals(id)) return false; // locked
        Entry e = new Entry();
        e.taskType = taskType == null ? "" : taskType.trim();
        e.taskId = id;
        e.theme = ThemeTags.canonical(theme);
        e.predicted = predictedPct;
        e.confidence = Math.max(0, Math.min(3, confidence));
        e.committedAt = now;
        list.add(e);
        return write(store, list);
    }

    /**
     * Settles a committed prediction with the measured score. Returns the
     * entry, or null when there is no prior commit for this task (post-hoc
     * predictions are refused), it is already settled, the score is out of
     * range, or the store is corrupt.
     */
    static Entry settle(KeyValueStore store, String taskId, int measuredPct, long now) {
        if (store == null || taskId == null || measuredPct < 0 || measuredPct > 100) return null;
        List<Entry> list = parseStrict(store.get(KEY, ""));
        if (list == null) return null;
        for (Entry e : list) {
            if (!e.taskId.equals(taskId.trim())) continue;
            if (e.settled()) return null; // measured once, like predicted once
            e.measured = measuredPct;
            e.settledAt = now;
            if (!write(store, list)) return null;
            if (sink != null) {
                try {
                    sink.onSettled(e.taskType, e.taskId, e.theme, e.predicted, e.measured, now);
                } catch (Exception ignored) {
                    // Mirror failure never un-settles or breaks the host task.
                }
            }
            return e;
        }
        return null;
    }

    /** Drops an unsettled prediction (abandoned/unmeasurable attempt, A2).
     * Settled entries are evidence and can never be discarded. */
    static boolean discardPending(KeyValueStore store, String taskId) {
        if (store == null || taskId == null) return false;
        List<Entry> list = parseStrict(store.get(KEY, ""));
        if (list == null) return false;
        boolean removed = list.removeIf(e -> e.taskId.equals(taskId.trim()) && !e.settled());
        return removed && write(store, list);
    }

    /** The open (committed, unsettled) prediction for a task, or null. */
    static Entry pending(KeyValueStore store, String taskId) {
        if (store == null || taskId == null) return null;
        List<Entry> list = parseStrict(store.get(KEY, ""));
        if (list == null) return null;
        for (Entry e : list) {
            if (e.taskId.equals(taskId.trim()) && !e.settled()) return e;
        }
        return null;
    }

    /** All entries incl. legacy read-merge, oldest first. Corrupt reads empty. */
    static List<Entry> entries(KeyValueStore store) {
        List<Entry> out = new ArrayList<>();
        if (store == null) return out;
        List<Entry> own = parseStrict(store.get(KEY, ""));
        if (own != null) out.addAll(own);
        out.addAll(legacyEntries(store));
        return out;
    }

    static List<Entry> settled(KeyValueStore store) {
        List<Entry> out = new ArrayList<>();
        for (Entry e : entries(store)) if (e.settled()) out.add(e);
        return out;
    }

    /** Settled entries from the older Calibration store, read-only. */
    private static List<Entry> legacyEntries(KeyValueStore store) {
        List<Entry> out = new ArrayList<>();
        try {
            String raw = store.get(Calibration.KEY, "");
            if (raw == null || raw.trim().isEmpty()) return out;
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null || o.isNull("kind")) continue;
                int p = o.has("predicted") && !o.isNull("predicted") ? o.optInt("predicted", -1) : -1;
                int m = o.has("actual") && !o.isNull("actual") ? o.optInt("actual", -1) : -1;
                if (p < 0 || m < 0) continue;
                Entry e = new Entry();
                e.taskType = o.optString("kind", "");
                e.taskId = "legacy:" + i;
                e.predicted = p;
                e.measured = m;
                e.legacy = true;
                out.add(e);
            }
        } catch (Exception ignored) {
            // Unreadable legacy history is absent, never invented.
        }
        return out;
    }

    private static List<Entry> parseStrict(String raw) {
        if (raw == null || raw.trim().isEmpty()) return new ArrayList<>();
        try {
            JSONObject root = new JSONObject(raw);
            JSONArray items = root.optJSONArray("items");
            if (items == null) return null;
            List<Entry> out = new ArrayList<>();
            for (int i = 0; i < items.length(); i++) {
                JSONObject o = items.optJSONObject(i);
                if (o == null || o.isNull("id") || o.isNull("p")) return null;
                Entry e = new Entry();
                e.taskType = o.isNull("type") ? "" : o.optString("type", "");
                e.taskId = o.optString("id", "");
                e.theme = o.isNull("theme") ? "" : o.optString("theme", "");
                e.predicted = o.optInt("p", -1);
                e.confidence = o.optInt("c", 0);
                e.measured = o.has("m") && !o.isNull("m") ? o.optInt("m", -1) : -1;
                e.committedAt = o.optLong("ct", 0);
                e.settledAt = o.optLong("st", 0);
                if (e.taskId.isEmpty() || e.predicted < 0 || e.predicted > 100) return null;
                out.add(e);
            }
            return out;
        } catch (Exception ex) {
            return null;
        }
    }

    private static boolean write(KeyValueStore store, List<Entry> list) {
        // Cap settled history; open predictions are never dropped.
        int settledCount = 0;
        for (Entry e : list) if (e.settled()) settledCount++;
        int drop = settledCount - MAX_SETTLED;
        try {
            JSONArray items = new JSONArray();
            for (Entry e : list) {
                if (drop > 0 && e.settled()) {
                    drop--;
                    continue;
                }
                JSONObject o = new JSONObject()
                        .put("type", e.taskType).put("id", e.taskId)
                        .put("theme", e.theme).put("p", e.predicted)
                        .put("c", e.confidence).put("ct", e.committedAt);
                if (e.settled()) o.put("m", e.measured).put("st", e.settledAt);
                items.put(o);
            }
            store.put(KEY, new JSONObject().put("items", items).toString());
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    // ---------------------------------------------------------------- bands

    static final class Band {
        String label = "";
        int n;
        double meanPredicted;
        double meanMeasured;

        boolean readable() {
            return n >= BAND_MIN_N;
        }

        String line() {
            if (n == 0) return label + ": no predictions yet (n=0).";
            if (!readable()) {
                return label + ": n=" + n + " — too thin to read (needs n≥"
                        + BAND_MIN_N + "); predicted " + pct(meanPredicted)
                        + " vs measured " + pct(meanMeasured) + " is a hint, not a finding.";
            }
            return label + ": predicted " + pct(meanPredicted) + " vs measured "
                    + pct(meanMeasured) + " (n=" + n + ").";
        }
    }

    private static final int[][] BAND_EDGES = {{0, 49}, {50, 59}, {60, 69}, {70, 79}, {80, 89}, {90, 100}};

    static int bandIndex(int predictedPct) {
        for (int i = 0; i < BAND_EDGES.length; i++) {
            if (predictedPct <= BAND_EDGES[i][1]) return i;
        }
        return BAND_EDGES.length - 1;
    }

    /** Calibration curve: mean measured per predicted band, with n each. */
    static List<Band> bands(List<Entry> settled) {
        List<Band> out = new ArrayList<>();
        double[][] sums = new double[BAND_EDGES.length][2];
        int[] counts = new int[BAND_EDGES.length];
        for (Entry e : settled) {
            if (!e.settled()) continue;
            int b = bandIndex(e.predicted);
            counts[b]++;
            sums[b][0] += e.predicted;
            sums[b][1] += e.measured;
        }
        for (int i = 0; i < BAND_EDGES.length; i++) {
            Band band = new Band();
            band.label = "Predicted " + BAND_EDGES[i][0] + "–" + BAND_EDGES[i][1] + "%";
            band.n = counts[i];
            if (counts[i] > 0) {
                band.meanPredicted = sums[i][0] / counts[i];
                band.meanMeasured = sums[i][1] / counts[i];
            }
            out.add(band);
        }
        return out;
    }

    /** True only when the curve may be claimed: enough n, enough readable bands. */
    static boolean curveClaimable(List<Entry> settled) {
        int total = 0;
        for (Entry e : settled) if (e.settled()) total++;
        if (total < CURVE_MIN_N) return false;
        int readable = 0;
        for (Band b : bands(settled)) if (b.readable()) readable++;
        return readable >= 2;
    }

    /** Brier-style score, derived: mean squared predicted-vs-measured error. -1 at n=0. */
    static double brier(List<Entry> settled) {
        double sum = 0;
        int n = 0;
        for (Entry e : settled) {
            if (!e.settled()) continue;
            double d = (e.predicted - e.measured) / 100.0;
            sum += d * d;
            n++;
        }
        return n == 0 ? -1 : sum / n;
    }

    static String brierLine(List<Entry> settled) {
        int n = 0;
        for (Entry e : settled) if (e.settled()) n++;
        double b = brier(settled);
        if (b < 0) return "";
        return "Prediction error (Brier-style, derived from your predictions): "
                + String.format(Locale.ROOT, "%.3f", b) + " over n=" + n
                + " — 0 is perfect foresight; it rewards honest numbers, not high ones.";
    }

    // ------------------------------------------------------------- patterns

    static final class Pattern {
        String scope = "";      // "theme" or "task"
        String name = "";
        int n;
        double meanPredicted;
        double meanMeasured;
        double shrunkGap;       // gap shrunk toward no-claim
        String direction = "";  // VERDICT_OVER / VERDICT_UNDER

        String line() {
            String word = VERDICT_OVER.equals(direction) ? "Overconfident" : "Underconfident";
            String where = "theme".equals(scope)
                    ? "on " + name.toLowerCase(Locale.ROOT) + " reads"
                    : "on " + name + " tasks";
            return word + " " + where + ", n=" + n + ", predicted "
                    + pct(meanPredicted) + " vs measured " + pct(meanMeasured)
                    + " (shrunk gap " + signed(Math.round(shrunkGap)) + " pts).";
        }
    }

    /** Gap shrunk toward 0 (no-claim): thin evidence moves the claim little. */
    static double shrunkGap(double meanGap, int n) {
        if (n <= 0) return 0;
        return meanGap * n / (n + SHRINK_K);
    }

    /** Named patterns only where n and both gap bars earn the name. */
    static List<Pattern> patterns(List<Entry> settled) {
        List<Pattern> out = new ArrayList<>();
        out.addAll(patternsFor(settled, true));
        out.addAll(patternsFor(settled, false));
        return out;
    }

    private static List<Pattern> patternsFor(List<Entry> settled, boolean byTheme) {
        Map<String, double[]> agg = new LinkedHashMap<>(); // name -> {n, sumP, sumM}
        for (Entry e : settled) {
            if (!e.settled()) continue;
            String name = byTheme ? e.theme : e.taskType;
            if (name == null || name.isEmpty()) continue;
            double[] a = agg.computeIfAbsent(name, k -> new double[3]);
            a[0]++;
            a[1] += e.predicted;
            a[2] += e.measured;
        }
        List<Pattern> out = new ArrayList<>();
        for (Map.Entry<String, double[]> en : agg.entrySet()) {
            int n = (int) en.getValue()[0];
            if (n < PATTERN_MIN_N) continue;
            double meanP = en.getValue()[1] / n;
            double meanM = en.getValue()[2] / n;
            double gap = meanP - meanM;
            double shrunk = shrunkGap(gap, n);
            if (Math.abs(gap) < PATTERN_GAP_PTS || Math.abs(shrunk) < PATTERN_SHRUNK_PTS) continue;
            Pattern p = new Pattern();
            p.scope = byTheme ? "theme" : "task";
            p.name = en.getKey();
            p.n = n;
            p.meanPredicted = meanP;
            p.meanMeasured = meanM;
            p.shrunkGap = shrunk;
            p.direction = gap > 0 ? VERDICT_OVER : VERDICT_UNDER;
            out.add(p);
        }
        return out;
    }

    // -------------------------------------------------------- planner signal

    /**
     * Planner feed for one theme. Overconfident theme → check sooner
     * (bonus {@value #BONUS_CHECK_SOONER}); underconfident-but-strong theme
     * (measured ≥ {@value #STRETCH_MEASURED_MIN}%) → stretch (bonus
     * {@value #BONUS_STRETCH}, a harder read sooner). Anything else,
     * including thin data, is exactly 0 — the planner never acts on a hint.
     * Computed from the predicted-score gap only; the confidence tap is
     * ignored here on purpose (PR #60 / G1 own that channel).
     */
    static double plannerBonus(KeyValueStore store, String theme) {
        String canonical = ThemeTags.canonical(theme);
        if (canonical.isEmpty()) return 0;
        for (Pattern p : patternsFor(settled(store), true)) {
            if (!p.name.equals(canonical)) continue;
            if (VERDICT_OVER.equals(p.direction)) return BONUS_CHECK_SOONER;
            if (p.meanMeasured >= STRETCH_MEASURED_MIN) return BONUS_STRETCH;
            return 0; // underconfident and not yet strong: no stretch
        }
        return 0;
    }

    /**
     * Composition with other planner bonuses (debrief policy, G1 fitted
     * kind multipliers act on base value, not here): bonuses add, then the
     * total positive bonus is capped at {@value #BONUS_COMBINED_CAP} so
     * stacked signals shift the plan at the margin and never swamp it.
     * Negative existing bonuses (suppression-adjacent) pass through uncapped
     * below; calibration never subtracts.
     */
    static double composeBonus(double existingBonus, double calibrationBonus) {
        double total = existingBonus + Math.max(0, calibrationBonus);
        return Math.min(BONUS_COMBINED_CAP, total);
    }

    static String plannerWhy(KeyValueStore store, String theme) {
        double bonus = plannerBonus(store, theme);
        if (bonus == BONUS_CHECK_SOONER) {
            return "Checked sooner: your predictions run ahead of your measured scores here.";
        }
        if (bonus == BONUS_STRETCH) {
            return "Stretched: you measure stronger here than you predict.";
        }
        return "";
    }

    // ------------------------------------------------------ reading lesson

    /** Overall verdict his reading is graded against. Thin data is a verdict. */
    static String verdict(List<Entry> settled) {
        int n = 0;
        double sumGap = 0;
        for (Entry e : settled) {
            if (!e.settled()) continue;
            n++;
            sumGap += e.gap();
        }
        if (n < PATTERN_MIN_N) return VERDICT_NOT_ENOUGH;
        double shrunk = shrunkGap(sumGap / n, n);
        if (shrunk >= PATTERN_SHRUNK_PTS) return VERDICT_OVER;
        if (shrunk <= -PATTERN_SHRUNK_PTS) return VERDICT_UNDER;
        return VERDICT_WELL;
    }

    static boolean guidedStage(KeyValueStore store) {
        return lessonCounts(store)[1] < SOLO_AFTER_PASSES;
    }

    /** {attempts, correct} for the reading exercise. */
    static int[] lessonCounts(KeyValueStore store) {
        int[] counts = {0, 0};
        if (store == null) return counts;
        try {
            String raw = store.get(LESSON_KEY, "");
            if (raw == null || raw.trim().isEmpty()) return counts;
            JSONObject root = new JSONObject(raw);
            counts[0] = root.optInt("attempts", 0);
            counts[1] = root.optInt("correct", 0);
        } catch (Exception ignored) {
            // unreadable lesson state restarts guided — safe direction
        }
        return counts;
    }

    static final class Reading {
        boolean correct;
        String feedback = "";
    }

    /** Commits his reading of his own curve; feedback grades it with counts. */
    static Reading recordReading(KeyValueStore store, String claimed, long now) {
        Reading r = new Reading();
        List<Entry> settled = settled(store);
        String actual = verdict(settled);
        int n = 0;
        double sumP = 0, sumM = 0;
        for (Entry e : settled) {
            if (!e.settled()) continue;
            n++;
            sumP += e.predicted;
            sumM += e.measured;
        }
        r.correct = actual.equals(claimed);
        String evidence = n == 0
                ? "No settled predictions yet (n=0)."
                : "Across n=" + n + " settled predictions you predicted "
                + pct(sumP / n) + " on average and measured " + pct(sumM / n) + ".";
        if (VERDICT_NOT_ENOUGH.equals(actual)) {
            r.feedback = (r.correct ? "Right. " : "Not yet. ") + evidence
                    + " Under n=" + PATTERN_MIN_N + " the honest reading is "
                    + "\"not enough data\" — claiming a pattern here is the error this trains against.";
        } else if (r.correct) {
            r.feedback = "Right. " + evidence + " That reading matches the shrunk gap; "
                    + "the planner already acts on the named patterns below.";
        } else {
            r.feedback = "The data says \"" + actual + "\". " + evidence
                    + " Compare predicted vs measured per band before naming a direction.";
        }
        if (store != null) {
            int[] counts = lessonCounts(store);
            try {
                store.put(LESSON_KEY, new JSONObject()
                        .put("attempts", counts[0] + 1)
                        .put("correct", counts[1] + (r.correct ? 1 : 0))
                        .put("lastAt", now).toString());
            } catch (Exception ignored) {
                // feedback still shown; only the rung fails to persist
            }
        }
        return r;
    }

    /** Worked synthetic example lines — labelled invented, method only. */
    static String[] syntheticExample() {
        return new String[]{
                "Worked example (invented numbers, for the method only): a learner "
                        + "predicts 80–89% on pressing reads and measures 54% (n=14). "
                        + "Predicted sits far above measured, the band has enough n to "
                        + "read, so the pattern earns its name: overconfident on pressing.",
                "Same learner, set pieces: predicted 62%, measured 71% (n=4). The gap "
                        + "looks like underconfidence, but n=4 is too thin — the honest "
                        + "reading is \"not enough data\", and the planner does nothing.",
                "Rule of thumb: read the n before the gap. A big gap on thin data is "
                        + "a hint to collect more predictions, not a finding about you."
        };
    }

    static String coachPrompt(KeyValueStore store) {
        List<Entry> settled = settled(store);
        StringBuilder sb = new StringBuilder(
                "Challenge my reading of my assessment calibration. ");
        int n = 0;
        for (Entry e : settled) if (e.settled()) n++;
        sb.append("Settled predictions n=").append(n).append(". ");
        for (Pattern p : patterns(settled)) sb.append(p.line()).append(' ');
        sb.append("Ask me what I predicted, what I measured, and what I will "
                + "predict differently next time — do not praise or scold.");
        return sb.toString();
    }

    static String pct(double v) {
        return Math.round(v) + "%";
    }

    private static String signed(long v) {
        return v > 0 ? "+" + v : String.valueOf(v);
    }
}
