package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The diagnosis loop (I-1, I-2, I-5; 5 Dec 2026). Pure logic over the stores the app already
 * keeps — no Android imports, so it compiles on a plain JVM and is covered by DiagnosisLoopTest.
 *
 * <p>Five evidence surfaces, each with its own minimum evidence before it may speak:
 * <ul>
 *   <li>Decision Trainer first attempts (DecisionEngine, key {@code decision.v1}): an attempt is
 *       a FIRST attempt when it starts a new Leitner cycle — no earlier attempt for that scenario,
 *       or the previous attempt's revisit was due. Repeats (re-tries inside the same sitting, after
 *       reading the feedback) feed only the repeat pass rate, never the skill read.</li>
 *   <li>Quiz misses per lesson topic ({@code quiz.&lt;lessonId&gt;} = "right/total"). A lesson's
 *       theme is its track's name, canonicalised by ThemeTags. The surface signals on the miss
 *       RATE with a minimum denominator (12 Dec 2026, audit Area 3): at least
 *       {@value #MIN_MISS_RATE} of at least {@value #MIN_MISS_N} questions missed — 2 misses of
 *       100 no longer reads like 2 of 2. The stored score carries no timestamp, so no recency
 *       filter is possible on this surface; it is the latest stored score per lesson.</li>
 *   <li>Retrieval misses ({@code retrieval.log.v1}, logged by LearnRetrieval). Same
 *       lesson-to-theme mapping and the same miss-rate/minimum-n gate as the quiz surface, plus
 *       recency: entries whose {@code at} timestamp is older than 90 days no longer signal
 *       (entries without a timestamp cannot be aged and are kept).</li>
 *   <li>GameLab exposed principles: read from {@code gamelab.evidence.v1} (see
 *       {@link #GAMELAB_RESULTS_KEY} for the contract). When the store is absent or empty this
 *       surface contributes nothing; it is never faked from the in-memory model.</li>
 *   <li>Match Review self-marks ({@code matchreview.v1}): a saved review names a problem, and the
 *       problem's authored hint names the theme. Naming a problem is the learner marking their own
 *       weakness, so it counts as evidence for that theme.</li>
 * </ul>
 *
 * <p>A theme is a DIAGNOSIS only when &ge;2 independent surfaces signal it, each with n&ge;2. One
 * signalling surface is a HINT: shown with its n, never built into the day. A single first
 * attempt never triggers anything — every surface needs n&ge;2. First-attempt rates are always
 * shown with their n, never as a bare grade. A diagnosis clears when the learner passes the
 * theme's nextPractice target: the next verdict recomputation simply no longer signals it.
 */
final class DiagnosisLoop {
    /** GameLab result store — the read contract for the GameLab-persistence lane (audit P1 #8). */
    static final String GAMELAB_RESULTS_KEY = "gamelab.evidence.v1";
    /** Retrieval log key (LearnRetrieval.LOG_KEY); the log exists, this aggregation is new. */
    static final String RETRIEVAL_LOG_KEY = "retrieval.log.v1";
    /** Match Review store key (MatchReviewEngine.KEY). */
    static final String REVIEW_KEY = "matchreview.v1";

    /** Minimum observations for any one surface to signal a theme (I-1's &ge;2 rule). */
    static final int MIN_OBSERVATIONS = 2;
    /** Surfaces that must agree for a diagnosis (I-5). */
    static final int MIN_SURFACES_FOR_DIAGNOSIS = 2;
    /** Decision surface fires when the first-attempt "strong" rate is below this. */
    static final double WEAK_FIRST_STRONG_BELOW = 0.5;
    /** Quiz surface uses the same revisit line as ProfileEvidence (0.6). */
    static final double QUIZ_REVISIT_BELOW = 0.6;
    /** Quiz/retrieval surfaces: minimum questions/attempts before a miss rate may signal. */
    static final int MIN_MISS_N = 5;
    /** Quiz/retrieval surfaces: miss rate at or above this signals (denominator-aware). */
    static final double MIN_MISS_RATE = 0.40;
    /** Retrieval entries older than this (by their {@code at} timestamp) no longer signal. */
    static final long RECENCY_MS = 90L * 24 * 60 * 60 * 1000;

    static final String SURFACE_DECISION = "Decision Trainer";
    static final String SURFACE_QUIZ = "Quiz";
    static final String SURFACE_RETRIEVAL = "Retrieval";
    static final String SURFACE_GAMELAB = "GameLab";
    static final String SURFACE_REVIEW = "Match Review";

    enum Status { NONE, HINT, DIAGNOSIS }

    static final class Surface {
        final String name;
        /** Evidence trail, always with its n — e.g. "quiz 2 of 5 missed (2 lessons)". */
        final String detail;
        final int n;

        Surface(String name, String detail, int n) {
            this.name = name;
            this.detail = detail;
            this.n = n;
        }
    }

    static final class NextPractice {
        /** "gamelab" | "lesson" | "drill" | "scenario" — the target the app can open. */
        final String kind;
        final String id;
        final String label;

        NextPractice(String kind, String id, String label) {
            this.kind = kind;
            this.id = id;
            this.label = label;
        }
    }

    static final class ThemeVerdict {
        final String theme;
        Status status = Status.NONE;
        int firstStrong;
        int firstN;
        int repeatStrong;
        int repeatN;
        final List<Surface> surfaces = new ArrayList<>();
        /** Worst quiz/retrieval miss rate seen for this theme, or -1 when neither surface spoke.
            Lets weakest() rank a diagnosis with no decision first attempts on real evidence. */
        double worstMissRate = -1;
        /** Resolved from the theme's weakest scenario; null when no pointer is authored. */
        NextPractice nextPractice;
        String weakestScenarioId = "";

        ThemeVerdict(String theme) {
            this.theme = theme;
        }

        /** First-attempt "strong" rate, or -1 when there are no first attempts yet. */
        double firstStrongRate() {
            return firstN == 0 ? -1 : (double) firstStrong / firstN;
        }

        double repeatStrongRate() {
            return repeatN == 0 ? -1 : (double) repeatStrong / repeatN;
        }

        /** The signalling surfaces — the ones that make this a hint or a diagnosis. */
        List<Surface> signals() {
            List<Surface> out = new ArrayList<>();
            for (Surface s : surfaces) if (s.n >= MIN_OBSERVATIONS) out.add(s);
            return out;
        }
    }

    private DiagnosisLoop() {
    }

    /**
     * The "Practise this next" pointer authored on a scenario ({@code nextPractice} in
     * decision_scenarios.json: {"kind", "id", "label"}), or null when the scenario carries no
     * usable pointer. A null pointer is honest — the verdict card says so instead of pointing at
     * invented practice.
     */
    static NextPractice nextPracticeFor(JSONObject scenario) {
        if (scenario == null) return null;
        JSONObject np = scenario.optJSONObject("nextPractice");
        if (np == null) return null;
        String kind = np.optString("kind", "").trim();
        String id = np.optString("id", "").trim();
        String label = np.optString("label", "").trim();
        if (kind.isEmpty() || id.isEmpty() || label.isEmpty()) return null;
        return new NextPractice(kind, id, label);
    }

    /** True when an attempt starts a new Leitner cycle: no previous attempt, or its revisit was due. */
    static boolean isFirstAttempt(JSONObject prevAttempt, long now) {
        return prevAttempt == null || now >= prevAttempt.optLong("due", 0);
    }

    /**
     * First-attempt flags for one scenario's attempts, in stored order. Prefers the stored
     * {@code first} flag (written by DecisionEngine.record since 5 Dec 2026); attempts stored
     * before that flag existed are classified from the sequence by the same rule.
     */
    static List<Boolean> firstFlags(JSONArray attemptsForScenario) {
        List<Boolean> out = new ArrayList<>();
        JSONObject prev = null;
        if (attemptsForScenario != null) {
            for (int i = 0; i < attemptsForScenario.length(); i++) {
                JSONObject a = attemptsForScenario.optJSONObject(i);
                if (a == null) continue;
                boolean first = a.has("first") ? a.optBoolean("first")
                        : DecisionEngine.isFirstAttempt(prev, a.optLong("at", 0));
                out.add(first);
                prev = a;
            }
        }
        return out;
    }

    /** Totals across all scenarios: {firstStrong, firstN, repeatStrong, repeatN}. */
    static int[] decisionTotals(JSONArray scenarios, KeyValueStore store) {
        int[] totals = new int[4];
        for (ThemeVerdict v : themeVerdicts(scenarios, null, null, store)) {
            totals[0] += v.firstStrong;
            totals[1] += v.firstN;
            totals[2] += v.repeatStrong;
            totals[3] += v.repeatN;
        }
        return totals;
    }

    /**
     * One verdict per theme that has any evidence. {@code tracks} is the curriculum tracks array
     * (lesson ids resolve to track names); {@code reviewProblems} is the problems array from
     * match_review_templates.json (review problem ids resolve to hints). Either may be null — the
     * surfaces that need it then contribute nothing, and the verdict says so by their absence.
     */
    static List<ThemeVerdict> themeVerdicts(JSONArray scenarios, JSONArray tracks,
                                            JSONArray reviewProblems, KeyValueStore store) {
        return themeVerdicts(scenarios, tracks, reviewProblems, store, System.currentTimeMillis());
    }

    /** As above, with {@code now} explicit so the retrieval recency window is testable. */
    static List<ThemeVerdict> themeVerdicts(JSONArray scenarios, JSONArray tracks,
                                            JSONArray reviewProblems, KeyValueStore store, long now) {
        Map<String, ThemeVerdict> byTheme = new LinkedHashMap<>();
        Map<String, String> scenarioTheme = new LinkedHashMap<>();
        if (scenarios != null) {
            for (int i = 0; i < scenarios.length(); i++) {
                JSONObject s = scenarios.optJSONObject(i);
                if (s == null) continue;
                String theme = ThemeTags.canonical(s.optString("theme"));
                if (!theme.isEmpty()) scenarioTheme.put(s.optString("id"), theme);
            }
        }
        JSONArray attempts = attempts(store);
        // Decision surface: first-attempt "strong" rate per theme + repeat pass rate.
        Map<String, List<JSONObject>> byScenario = new LinkedHashMap<>();
        for (int i = 0; i < attempts.length(); i++) {
            JSONObject a = attempts.optJSONObject(i);
            if (a == null) continue;
            String id = a.optString("scenarioId");
            if (!scenarioTheme.containsKey(id)) continue;
            List<JSONObject> list = byScenario.get(id);
            if (list == null) { list = new ArrayList<>(); byScenario.put(id, list); }
            list.add(a);
        }
        for (Map.Entry<String, List<JSONObject>> e : byScenario.entrySet()) {
            String theme = scenarioTheme.get(e.getKey());
            ThemeVerdict v = verdictFor(byTheme, theme);
            if (v.weakestScenarioId.isEmpty()) v.weakestScenarioId = e.getKey();
            List<Boolean> flags = firstFlags(fromList(e.getValue()));
            List<JSONObject> list = e.getValue();
            for (int i = 0; i < list.size(); i++) {
                JSONObject a = list.get(i);
                boolean strong = "strong".equals(a.optString("verdict"))
                        && !"thin".equals(a.optString("cueReading"));
                if (flags.get(i)) {
                    v.firstN++;
                    if (strong) v.firstStrong++;
                } else {
                    v.repeatN++;
                    if (strong) v.repeatStrong++;
                }
            }
        }
        for (ThemeVerdict v : byTheme.values()) {
            if (v.firstN >= MIN_OBSERVATIONS && v.firstStrongRate() < WEAK_FIRST_STRONG_BELOW) {
                v.surfaces.add(new Surface(SURFACE_DECISION,
                        "first attempts " + v.firstStrong + " of " + v.firstN + " strong", v.firstN));
            }
        }
        addQuizSurface(byTheme, tracks, store);
        addRetrievalSurface(byTheme, tracks, store, now);
        addGameLabSurface(byTheme, store);
        addReviewSurface(byTheme, reviewProblems, store);
        // Status + nextPractice, resolved from the theme's weakest scenario.
        for (ThemeVerdict v : byTheme.values()) {
            int signals = v.signals().size();
            v.status = signals >= MIN_SURFACES_FOR_DIAGNOSIS ? Status.DIAGNOSIS
                    : signals == 1 ? Status.HINT : Status.NONE;
            v.nextPractice = nextPracticeForTheme(v, scenarios);
        }
        return new ArrayList<>(byTheme.values());
    }

    private static NextPractice nextPracticeForTheme(ThemeVerdict v, JSONArray scenarios) {
        if (scenarios == null) return null;
        JSONObject weakest = null;
        if (!v.weakestScenarioId.isEmpty()) {
            for (int i = 0; i < scenarios.length(); i++) {
                JSONObject s = scenarios.optJSONObject(i);
                if (s != null && v.weakestScenarioId.equals(s.optString("id"))) { weakest = s; break; }
            }
        }
        if (weakest == null) {
            for (int i = 0; i < scenarios.length(); i++) {
                JSONObject s = scenarios.optJSONObject(i);
                if (s != null && v.theme.equals(ThemeTags.canonical(s.optString("theme")))) { weakest = s; break; }
            }
        }
        return nextPracticeFor(weakest);
    }

    /** Quiz surface: per-theme missed questions across finished lesson quizzes. */
    private static void addQuizSurface(Map<String, ThemeVerdict> byTheme, JSONArray tracks, KeyValueStore store) {
        if (tracks == null || store == null) return;
        Map<String, int[]> missed = new LinkedHashMap<>(); // theme -> {missed, total, lessons}
        Map<String, String> lessonTheme = lessonThemes(tracks);
        for (Map.Entry<String, String> e : lessonTheme.entrySet()) {
            int[] score = parseScore(store.get("quiz." + e.getKey(), ""));
            if (score == null) continue;
            int miss = score[1] - score[0];
            int[] acc = missed.get(e.getValue());
            if (acc == null) { acc = new int[3]; missed.put(e.getValue(), acc); }
            acc[0] += miss;
            acc[1] += score[1];
            acc[2] += 1;
        }
        for (Map.Entry<String, int[]> e : missed.entrySet()) {
            int miss = e.getValue()[0], total = e.getValue()[1];
            if (total < MIN_MISS_N) continue;
            double missRate = (double) miss / total;
            if (missRate < MIN_MISS_RATE) continue;
            ThemeVerdict v = verdictFor(byTheme, e.getKey());
            v.worstMissRate = Math.max(v.worstMissRate, missRate);
            v.surfaces.add(new Surface(SURFACE_QUIZ, "quiz " + miss + " of " + total
                    + " missed (" + Math.round(missRate * 100) + "% missed, " + e.getValue()[2]
                    + (e.getValue()[2] == 1 ? " lesson)" : " lessons)"),
                    total));
        }
    }

    /**
     * Retrieval surface: misses per theme from retrieval.log.v1, miss-rate/minimum-n gated like
     * the quiz surface. Entries timestamped ({@code at}) more than {@link #RECENCY_MS} before
     * {@code now} are dropped — a weakness from last season is not today's diagnosis. Entries
     * with no usable timestamp cannot be aged and are kept.
     */
    private static void addRetrievalSurface(Map<String, ThemeVerdict> byTheme, JSONArray tracks,
                                            KeyValueStore store, long now) {
        if (tracks == null || store == null) return;
        Map<String, String> lessonTheme = lessonThemes(tracks);
        JSONArray log = parseArray(store.get(RETRIEVAL_LOG_KEY, "[]"));
        Map<String, int[]> perTheme = new LinkedHashMap<>(); // theme -> {missed, attempts}
        for (int i = 0; i < log.length(); i++) {
            JSONObject entry = log.optJSONObject(i);
            if (entry == null) continue;
            String theme = lessonTheme.get(entry.optString("lessonId"));
            if (theme == null) continue;
            long at = entry.optLong("at", 0);
            if (at > 0 && now - at > RECENCY_MS) continue; // stale evidence no longer signals
            int[] acc = perTheme.get(theme);
            if (acc == null) { acc = new int[2]; perTheme.put(theme, acc); }
            acc[1]++;
            if (!entry.optBoolean("correct", false)) acc[0]++;
        }
        for (Map.Entry<String, int[]> e : perTheme.entrySet()) {
            int miss = e.getValue()[0], total = e.getValue()[1];
            if (total < MIN_MISS_N) continue;
            double missRate = (double) miss / total;
            if (missRate < MIN_MISS_RATE) continue;
            ThemeVerdict v = verdictFor(byTheme, e.getKey());
            v.worstMissRate = Math.max(v.worstMissRate, missRate);
            v.surfaces.add(new Surface(SURFACE_RETRIEVAL, "retrieval " + (total - miss)
                    + " of " + total + " recalled (" + miss + " missed, "
                    + Math.round(missRate * 100) + "% missed)",
                    total));
        }
    }

    /**
     * GameLab surface: reads {@code gamelab.evidence.v1} —
     * {"results": [{"scenarioId", "status": "exposed"|"partial"|"covered", "at"}]} (a bare
     * array is accepted too). "exposed" is the weak signal; "partial"/"covered" are not weakness.
     * When the store is absent or empty there is no GameLab evidence at all — never inferred
     * from the in-memory model.
     */
    private static void addGameLabSurface(Map<String, ThemeVerdict> byTheme, KeyValueStore store) {
        if (store == null) return;
        String raw = store.get(GAMELAB_RESULTS_KEY, "");
        if (raw == null || raw.trim().isEmpty()) return;
        JSONArray results = null;
        try {
            JSONObject root = new JSONObject(raw);
            results = root.optJSONArray("results");
        } catch (Exception e) {
            try { results = new JSONArray(raw); } catch (Exception ignored) { return; }
        }
        if (results == null) return;
        Map<String, Integer> exposed = new LinkedHashMap<>();
        for (int i = 0; i < results.length(); i++) {
            JSONObject r = results.optJSONObject(i);
            if (r == null || !"exposed".equals(r.optString("status"))) continue;
            String theme = ThemeTags.gameLabScenarioTheme(r.optString("scenarioId"));
            if (theme.isEmpty()) continue;
            exposed.put(theme, exposed.containsKey(theme) ? exposed.get(theme) + 1 : 1);
        }
        for (Map.Entry<String, Integer> e : exposed.entrySet()) {
            if (e.getValue() < MIN_OBSERVATIONS) continue;
            ThemeVerdict v = verdictFor(byTheme, e.getKey());
            v.surfaces.add(new Surface(SURFACE_GAMELAB, "GameLab " + e.getValue()
                    + " stress-test scenarios exposed", e.getValue()));
        }
    }

    /** Match Review surface: each saved review names one problem; the problem's hint names the theme. */
    private static void addReviewSurface(Map<String, ThemeVerdict> byTheme, JSONArray reviewProblems,
                                         KeyValueStore store) {
        if (reviewProblems == null || store == null) return;
        Map<String, String> hintByProblem = new LinkedHashMap<>();
        for (int i = 0; i < reviewProblems.length(); i++) {
            JSONObject p = reviewProblems.optJSONObject(i);
            if (p != null) hintByProblem.put(p.optString("id"), p.optString("principleHint"));
        }
        JSONArray reviews = null;
        try {
            reviews = new JSONObject(store.get(REVIEW_KEY, "{}")).optJSONArray("reviews");
        } catch (Exception ignored) {
            return;
        }
        if (reviews == null) return;
        Map<String, Integer> perTheme = new LinkedHashMap<>();
        for (int i = 0; i < reviews.length(); i++) {
            JSONObject r = reviews.optJSONObject(i);
            if (r == null) continue;
            String hint = hintByProblem.get(r.optString("problemId"));
            if (hint == null || hint.trim().isEmpty()) continue;
            String theme = ThemeTags.reviewHintTheme(hint);
            if (theme.isEmpty()) continue;
            perTheme.put(theme, perTheme.containsKey(theme) ? perTheme.get(theme) + 1 : 1);
        }
        for (Map.Entry<String, Integer> e : perTheme.entrySet()) {
            if (e.getValue() < MIN_OBSERVATIONS) continue;
            ThemeVerdict v = verdictFor(byTheme, e.getKey());
            v.surfaces.add(new Surface(SURFACE_REVIEW, "Match Review named it the problem in "
                    + e.getValue() + (e.getValue() == 1 ? " review" : " reviews"), e.getValue()));
        }
    }

    /** lessonId -> canonical theme of the track that contains it. Lessons in no track are skipped. */
    private static Map<String, String> lessonThemes(JSONArray tracks) {
        Map<String, String> out = new LinkedHashMap<>();
        for (int i = 0; i < tracks.length(); i++) {
            JSONObject track = tracks.optJSONObject(i);
            if (track == null) continue;
            String theme = ThemeTags.canonical(track.optString("name"));
            if (theme.isEmpty()) continue;
            JSONArray lessons = track.optJSONArray("lessons");
            if (lessons == null) continue;
            for (int j = 0; j < lessons.length(); j++) {
                JSONObject lesson = lessons.optJSONObject(j);
                if (lesson != null && !lesson.optString("id").isEmpty()) out.put(lesson.optString("id"), theme);
            }
        }
        return out;
    }

    /** The weakest theme: the diagnosis with the lowest ranking rate (see rankingRate), else the weakest hint. */
    static ThemeVerdict weakest(List<ThemeVerdict> verdicts) {
        ThemeVerdict best = null;
        for (ThemeVerdict v : verdicts) {
            if (v.status != Status.DIAGNOSIS) continue;
            if (best == null || rateBelow(v, best)) best = v;
        }
        if (best != null) return best;
        for (ThemeVerdict v : verdicts) {
            if (v.status != Status.HINT) continue;
            if (best == null || rateBelow(v, best)) best = v;
        }
        return best;
    }

    /**
     * Ranking rate for weakest(): the first-attempt "strong" rate when decision evidence
     * exists; otherwise the complement of the worst quiz/retrieval miss rate, so a diagnosis
     * built from those surfaces still ranks on evidence instead of never winning (12 Dec 2026,
     * audit Area 3). -1 when neither kind of rate exists (GameLab/review-only verdicts).
     */
    private static double rankingRate(ThemeVerdict v) {
        if (v.firstN > 0) return v.firstStrongRate();
        return v.worstMissRate >= 0 ? 1.0 - v.worstMissRate : -1;
    }

    private static int signalN(ThemeVerdict v) {
        int n = 0;
        for (Surface s : v.signals()) n += s.n;
        return n;
    }

    private static boolean rateBelow(ThemeVerdict v, ThemeVerdict best) {
        double rv = rankingRate(v), rb = rankingRate(best);
        if (rv >= 0 && rb >= 0 && rv != rb) return rv < rb;
        if ((rv >= 0) != (rb >= 0)) return rv >= 0; // an evidence rate outranks no rate
        if (v.signals().size() != best.signals().size()) {
            return v.signals().size() > best.signals().size();
        }
        return signalN(v) > signalN(best);
    }

    /**
     * The one weakest-theme line for Heute. A diagnosis carries its evidence trail and its
     * nextPractice pointer; a hint is labelled as one surface only, with its n, and is never
     * built into the day. Empty when there is no hint or diagnosis at all.
     */
    static String weakestThemeLine(List<ThemeVerdict> verdicts) {
        ThemeVerdict w = weakest(verdicts);
        if (w == null) return "";
        StringBuilder trail = new StringBuilder();
        for (Surface s : w.signals()) {
            if (trail.length() > 0) trail.append(" + ");
            trail.append(s.detail);
        }
        String rate = w.firstN > 0 ? w.firstStrong + " of " + w.firstN + " first attempts strong" : "no first attempts yet";
        if (w.status == Status.DIAGNOSIS) {
            String line = "Weakest theme: " + w.theme + " — " + rate + " (" + trail + ").";
            if (w.nextPractice != null) line += " Practise next: " + w.nextPractice.label + ".";
            return line;
        }
        return "Possible weak spot: " + w.theme + " — " + rate + " (" + trail + "). One surface only, not a diagnosis yet.";
    }

    private static ThemeVerdict verdictFor(Map<String, ThemeVerdict> byTheme, String theme) {
        ThemeVerdict v = byTheme.get(theme);
        if (v == null) { v = new ThemeVerdict(theme); byTheme.put(theme, v); }
        return v;
    }

    private static JSONArray attempts(KeyValueStore store) {
        if (store == null) return new JSONArray();
        try {
            JSONArray a = new JSONObject(store.get(DecisionEngine.KEY, "{}")).optJSONArray("attempts");
            return a == null ? new JSONArray() : a;
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    private static JSONArray fromList(List<JSONObject> items) {
        JSONArray a = new JSONArray();
        for (JSONObject o : items) a.put(o);
        return a;
    }

    private static JSONArray parseArray(String value) {
        try {
            return new JSONArray(value == null || value.isEmpty() ? "[]" : value);
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    /** Parses "right/total"; null when unreadable or total is 0 (same rule as LearnRetrieval.parseScore). */
    static int[] parseScore(String stored) {
        if (stored == null) return null;
        String[] p = stored.split("/");
        if (p.length != 2) return null;
        try {
            int right = Integer.parseInt(p[0].trim());
            int total = Integer.parseInt(p[1].trim());
            return total > 0 && right >= 0 && right <= total ? new int[]{right, total} : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
