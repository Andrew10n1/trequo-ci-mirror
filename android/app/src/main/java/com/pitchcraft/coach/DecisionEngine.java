package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Decision Trainer logic (Nov 25 2026, Instinct). Port of web js/decision-engine.js; scenarios come from
 * assets/decision_scenarios.json, generated from the web data. Verdicts are the build's coaching judgment,
 * not validated expert grading; sources back concepts only. Stores under the native key "decision.v1"
 * (own format, NOT interoperable with web localStorage "pitchcraft.decision.v1").
 *
 * <p>Scoring lane (4 Dec 2026): {@link #review} now also returns the four reasoning checks
 * (names a cue / names the cost / names what would change the decision / names the opponent's
 * response), scored against the per-scenario {@code reasoningKeywords} authored in the JSON, and
 * the scenario's {@code validated} flag, so a verdict can say whether it is expert-validated.
 * Attempts carry a {@code first} flag (first try at a scenario, before any feedback) and
 * {@link #transferCheck} serves an unseen scenario sharing the first's {@code principle} tag.
 *
 * <p>Reasoning rubric v2 (5 Dec 2026, item 3): the four checks now carry a strength verdict —
 * 4/4 strong, 2–3 partial, 0–1 thin — and a thin verdict gates the attempt: a correct option
 * choice with thin reasoning does not climb the revisit ladder and does not earn the transfer
 * test, so it never counts toward the theme's strength. Two depth moves sit beside the four
 * checks: the counterfactual ("what single change flips your decision?") and the second-order
 * effect ("what does your decision give the opponent in the next 2 minutes?"), each with a
 * per-scenario authored question ({@code depthPrompts}) and keyword set ({@code depthKeywords})
 * in the JSON. The depth checks are reported, never folded into the 0–4 score: they are
 * prompts to go deeper, not a second grade.
 *
 * <p>Scenario families (12 Dec 2026): each theme is a family of rungs — 1 worked example
 * (reasoning shown, never recorded as an attempt, so it can never become first-attempt
 * evidence), 2 cue-guided, 3 cold (options closer together). The learner's current rung
 * per theme is stored beside the attempts ({@code rungs} in {@code decision.v1}): reading
 * the worked example unlocks guided, a strong guided attempt unlocks cold, a weak cold
 * attempt re-scaffolds to guided. {@link #queue} gates scenarios above the current rung
 * and, within a rank, puts the weakest theme first once a theme has &gt;= 2 attempted
 * scenarios — the same evidence bar {@link #themeVerdicts} uses, now reachable because
 * every theme carries at least three family scenarios. Scenarios without a rung (the
 * StatsBomb supplements merged by the screen) are ungated. All family verdicts remain
 * {@code validated:false} coaching judgment; hypothetical situations say so.
 */
final class DecisionEngine {
    static final String KEY = "decision.v1";
    static final int[] BOX_DAYS = {0, 1, 3, 7, 21};
    /** A full sentence, not a fragment: the old 15-character floor let "but I press" pass. */
    static final int MIN_REASONING_CHARS = 60;
    /** Reasoning checks, in the order the feedback names them. */
    static final String[] REASONING_CHECKS = {"cue", "cost", "change", "opponent"};
    /** Depth moves, in the order the feedback names them: counterfactual, then second-order effect. */
    static final String[] DEPTH_CHECKS = {"counterfactual", "secondOrder"};
    /** Human names for the four reasoning checks, in REASONING_CHECKS order. */
    static final String[] REASONING_CHECK_NAMES = {"name a cue from the situation", "name the cost if this fails",
            "name what would change your decision", "name the opponent's response"};
    /** Human names for the two depth moves, in DEPTH_CHECKS order. */
    static final String[] DEPTH_CHECK_NAMES = {"name the single change that flips your decision",
            "name what your decision gives the opponent in the next 2 minutes"};
    /** Reasoning check -> WeakestAxisTracker axis (observation / interpretation / falsification / principle). */
    private static final String[] CHECK_AXES = {"observation", "interpretation", "falsification", "principle"};
    private static final long DAY = 86400000L;
    private static final long SAME_SITTING_MS = 30L * 60 * 1000;
    /** Family ladder: the worked example, the cue-guided rung, the cold rung. */
    private static final int RUNG_WORKED = 1;
    private static final int RUNG_GUIDED = 2;
    private static final int RUNG_COLD = 3;

    private final JSONArray scenarios;
    private final KeyValueStore store;
    private JSONArray attempts = new JSONArray();
    /** Current family rung per theme (1 worked, 2 guided, 3 cold); absent = derive. */
    private JSONObject rungs = new JSONObject();

    /** Reasoning strength from a 0–4 check count: 4 strong, 2–3 partial, 0–1 thin. Shared by
     * every surface that reports the four checks (Decision Trainer, Match Review, Game Model), so
     * the same count always means the same word. */
    static String reasoningStrength(int score) {
        if (score >= 4) return "strong";
        if (score >= 2) return "partial";
        return "thin";
    }

    /** One human line for a feedback card: strength, count, and the missing checks named.
     * The line is a hint, never a diagnosis — it says what the reasoning did not yet do. */
    static String reasoningSummary(JSONObject checks) {
        if (checks == null) return "Reasoning: not checked.";
        int score = 0;
        StringBuilder missing = new StringBuilder();
        for (int i = 0; i < REASONING_CHECKS.length; i++) {
            if (checks.optBoolean(REASONING_CHECKS[i])) score++;
            else missing.append(missing.length() == 0 ? "" : "; ").append(REASONING_CHECK_NAMES[i]);
        }
        String line = "Reasoning: " + reasoningStrength(score) + " (" + score + " of 4 checks)";
        if (missing.length() > 0) line += " — missing: " + missing;
        return line + ".";
    }

    DecisionEngine(JSONArray scenarios, KeyValueStore store) {
        // K18 (2026-12-04): a scenarios file with no "scenarios" array is an empty trainer, not a crash.
        this.scenarios = scenarios != null ? scenarios : new JSONArray();
        this.store = store;
        load();
    }

    static JSONObject obj(Object... kv) {
        JSONObject o = new JSONObject();
        try {
            for (int i = 0; i + 1 < kv.length; i += 2) o.put((String) kv[i], kv[i + 1]);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        return o;
    }

    static JSONArray fromList(List<JSONObject> items) {
        JSONArray a = new JSONArray();
        for (JSONObject o : items) a.put(o);
        return a;
    }

    private void load() {
        try {
            JSONObject s = new JSONObject(store.get(KEY, "{}"));
            JSONArray a = s.optJSONArray("attempts");
            attempts = a == null ? new JSONArray() : a;
            JSONObject r = s.optJSONObject("rungs");
            rungs = r == null ? new JSONObject() : r;
        } catch (JSONException e) {
            attempts = new JSONArray();
            rungs = new JSONObject();
        }
    }

    private void save() {
        JSONArray keep = new JSONArray();
        int from = Math.max(0, attempts.length() - 200);
        for (int i = from; i < attempts.length(); i++) keep.put(attempts.optJSONObject(i));
        attempts = keep;
        store.put(KEY, obj("attempts", attempts, "rungs", rungs).toString());
    }

    JSONArray scenarios() {
        return scenarios;
    }

    JSONObject get(String id) {
        for (int i = 0; i < scenarios.length(); i++) {
            JSONObject s = scenarios.optJSONObject(i);
            if (s != null && id.equals(s.optString("id"))) return s;
        }
        return null;
    }

    /** Rung of a scenario: 1 worked, 2 guided, 3 cold, 0/absent = ungated supplement. */
    static int rungOfScenario(JSONObject sc) {
        return sc == null ? 0 : sc.optInt("rung", 0);
    }

    /**
     * The learner's current rung in a theme. Stored rungs win; otherwise derive from
     * attempts so learners who predate families are not sent back to the worked example:
     * any non-worked attempt in the theme means at least guided, a strong non-thin
     * attempt means cold is unlocked.
     */
    int rungOf(String theme) {
        if (theme == null || theme.isEmpty()) return 1;
        int stored = rungs.optInt(theme, 0);
        if (stored >= 1 && stored <= 3) return stored;
        int rung = 1;
        for (int i = 0; i < attempts.length(); i++) {
            JSONObject a = attempts.optJSONObject(i);
            if (a == null || a.optBoolean("worked")) continue;
            JSONObject sc = get(a.optString("scenarioId"));
            if (sc == null || !theme.equals(sc.optString("theme"))) continue;
            if (rungOfScenario(sc) == 1) continue;
            rung = Math.max(rung, 2);
            if ("strong".equals(a.optString("verdict")) && !"thin".equals(a.optString("cueReading"))) rung = 3;
        }
        return rung;
    }

    private void setRung(String theme, int rung) {
        if (theme == null || theme.isEmpty()) return;
        try {
            rungs.put(theme, Math.max(1, Math.min(3, rung)));
        } catch (JSONException ignored) {
            // A rung that cannot be stored only costs the scaffold position, never the attempt.
        }
    }

    /**
     * Reading the worked example advances its theme to guided. Records NO attempt:
     * the reasoning was shown, so a worked example is never first-attempt evidence.
     * Returns the theme's rung after the call.
     */
    int markWorkedExampleSeen(String scenarioId) {
        JSONObject sc = get(scenarioId);
        if (sc == null || rungOfScenario(sc) != 1) return sc == null ? 1 : rungOf(sc.optString("theme"));
        String theme = sc.optString("theme");
        if (rungOf(theme) < RUNG_GUIDED) {
            setRung(theme, RUNG_GUIDED);
            save();
        }
        return rungOf(theme);
    }

    /** The next rung's first scenario in the same family (worked -> guided -> cold), or null. */
    JSONObject nextInFamily(String scenarioId) {
        JSONObject sc = get(scenarioId);
        if (sc == null) return null;
        String family = sc.optString("family");
        int rung = rungOfScenario(sc);
        if (family.isEmpty() || rung < 1 || rung >= 3) return null;
        for (int i = 0; i < scenarios.length(); i++) {
            JSONObject s = scenarios.optJSONObject(i);
            if (s == null) continue;
            if (family.equals(s.optString("family")) && rungOfScenario(s) == rung + 1) return s;
        }
        return null;
    }

    private static JSONObject find(JSONArray a, String id) {
        // K18: a scenario without the array passes null here; that is "not found", not a crash.
        if (a == null) return null;
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null && id.equals(o.optString("id"))) return o;
        }
        return null;
    }

    static String verdictLabel(String v) {
        if ("strong".equals(v)) return "Strong fit";
        if ("defensible".equals(v)) return "Defensible";
        return "Risky here";
    }

    /** Feedback without a numeric grade. Throws IllegalArgumentException if reasoning is under 60 characters
     * (a full sentence). Also returns the four reasoning checks, the scenario's validated flag, and a prompt
     * naming any check the reasoning missed. */
    JSONObject review(String scenarioId, String optionId, List<String> cueIds, String reasoning) {
        JSONObject s = get(scenarioId);
        if (s == null) throw new IllegalArgumentException("Unknown scenario");
        // K18 (2026-12-04): a scenario may omit cues/options/sources entirely. A missing
        // array is an empty one — the feedback still renders, with no cues/sources.
        JSONArray options = s.optJSONArray("options");
        if (options == null) options = new JSONArray();
        JSONObject opt = find(options, optionId);
        if (opt == null) throw new IllegalArgumentException("Unknown option");
        String text = reasoning == null ? "" : reasoning.trim();
        if (text.length() < MIN_REASONING_CHARS) throw new IllegalArgumentException("Write your reasoning as a full sentence (at least " + MIN_REASONING_CHARS + " characters) before the feedback.");
        JSONArray noticed = new JSONArray(), missed = new JSONArray(), distractors = new JSONArray();
        int totalKey = 0;
        JSONArray cues = s.optJSONArray("cues");
        if (cues == null) cues = new JSONArray();
        for (int i = 0; i < cues.length(); i++) {
            JSONObject c = cues.optJSONObject(i);
            if (c == null) continue; // a non-object cue element is skipped, not dereferenced
            boolean key = c.optBoolean("key");
            boolean picked = cueIds != null && cueIds.contains(c.optString("id"));
            if (key) {
                totalKey++;
                if (picked) noticed.put(c); else missed.put(c);
            } else if (picked) {
                distractors.put(c);
            }
        }
        String reading = noticed.length() == totalKey ? "complete"
                : noticed.length() >= (totalKey + 1) / 2 ? "partial" : "thin";
        String verdict = opt.optString("v");
        // Four reasoning checks against the per-scenario keyword sets authored in the JSON
        // (cue / cost / change / opponent). A check passes when the reasoning names one of its
        // keywords as a whole word; the sets are heuristics, not a semantic read, and the
        // feedback says so by naming exactly which checks were missed.
        JSONObject checks = reasoningChecks(s, text);
        int reasoningScore = 0;
        for (String k : REASONING_CHECKS) if (checks.optBoolean(k)) reasoningScore++;
        String reasoningStrength = reasoningStrength(reasoningScore);
        // Depth moves (rubric v2): counterfactual + second-order effect, checked against the
        // scenario's authored depthKeywords. Reported beside the four checks, never folded
        // into the 0–4 score — a missed depth move is a prompt to go deeper, not a failed grade.
        JSONObject depthChecks = depthChecks(s, text);
        JSONObject depthPrompts = s.optJSONObject("depthPrompts");
        if (depthPrompts == null) depthPrompts = new JSONObject();
        boolean validated = s.optBoolean("validated", false);
        boolean grounded = s.optBoolean("grounded", false);
        String groundedNote = s.optString("groundedNote", "");
        String limits;
        if (validated) {
            limits = "This verdict is expert-validated for the situation as drawn; the sources below back concepts, not the verdict.";
        } else if (grounded && !groundedNote.isEmpty()) {
            limits = "Grounded in real match events — " + groundedNote
                    + " The verdict is still the build's coaching judgment, not validated expert grading.";
        } else if (!s.optString("internalValidation", "").isEmpty()) {
            // C-13: internally checked (consistency protocol 2026-12-22),
            // explicitly not expert-validated; validated stays false.
            limits = "Verdicts are the build's coaching judgment for the situation as drawn, "
                    + "internally checked for consistency (not expert-validated), "
                    + "and the sources below back concepts, not the verdicts.";
        } else {
            limits = "Verdicts are the build's coaching judgment for the situation as drawn, not validated expert grading, and the sources below back concepts, not the verdicts.";
        }
        JSONArray prompts = new JSONArray();
        boolean mentionsRisk = checks.optBoolean("cost");
        if (!mentionsRisk) prompts.put("Your reasoning does not mention what could go wrong. What is the cost if this fails?");
        if (missed.length() > 0) prompts.put("You did not pick: " + join(missed, "t", "; ") + ". Does that change your choice?");
        if (distractors.length() > 0) prompts.put("You picked cues that do not affect this decision: " + join(distractors, "t", "; ") + ".");
        if (!"strong".equals(verdict)) {
            JSONArray strong = new JSONArray();
            for (int i = 0; i < options.length(); i++) {
                JSONObject so = options.optJSONObject(i);
                if (so != null && "strong".equals(so.optString("v"))) strong.put(so);
            }
            prompts.put("A stronger fit was: " + join(strong, "t", " / ") + ". Argue why you still prefer yours, or what would have to change for yours to be best.");
        }
        if (reasoningScore < REASONING_CHECKS.length) {
            StringBuilder missedChecks = new StringBuilder("Your reasoning does not yet");
            boolean first = true;
            for (int i = 0; i < REASONING_CHECKS.length; i++) {
                if (checks.optBoolean(REASONING_CHECKS[i])) continue;
                missedChecks.append(first ? ": " : "; ").append(REASONING_CHECK_NAMES[i]);
                first = false;
            }
            missedChecks.append(".");
            prompts.put(missedChecks.toString());
        }
        // Depth prompts: the scenario's own counterfactual / second-order question, asked
        // only when the reasoning did not already answer it.
        for (int i = 0; i < DEPTH_CHECKS.length; i++) {
            if (depthChecks.optBoolean(DEPTH_CHECKS[i])) continue;
            String q = depthPrompts.optString(DEPTH_CHECKS[i]);
            if (!q.isEmpty()) prompts.put("Go deeper — " + q);
        }
        JSONArray alternatives = new JSONArray();
        for (int i = 0; i < options.length(); i++) {
            JSONObject o = options.optJSONObject(i);
            if (o == null) continue; // a non-object option element is skipped, not dereferenced
            if (optionId.equals(o.optString("id"))) continue;
            alternatives.put(obj("id", o.optString("id"), "t", o.optString("t"), "v", o.optString("v"),
                    "label", verdictLabel(o.optString("v")), "why", o.optString("why"), "cost", o.optString("cost")));
        }
        JSONArray sources = s.optJSONArray("sources");
        if (sources == null) sources = new JSONArray();
        return obj("scenarioId", scenarioId, "optionId", optionId, "verdict", verdict, "verdictLabel", verdictLabel(verdict),
                "why", opt.optString("why"), "cost", opt.optString("cost"), "cueReading", reading,
                "noticed", noticed, "missed", missed, "distractors", distractors,
                "sources", sources, "judgment", s.optString("judgment"),
                "match", s.optJSONObject("match"), "actualOutcome", s.optJSONObject("actualOutcome"),
                "reviewStatus", s.optJSONObject("review") == null ? "authored-not-validated"
                        : s.optJSONObject("review").optString("status", "authored-not-validated"),
                "alternatives", alternatives, "prompts", prompts,
                "reasoningChecks", checks, "reasoningScore", reasoningScore,
                "reasoningStrength", reasoningStrength,
                "depthChecks", depthChecks, "depthPrompts", depthPrompts,
                "validated", validated,
                "rung", rungOfScenario(s), "rungLabel", s.optString("rungLabel"),
                "family", s.optString("family"), "hypothetical", s.optBoolean("hypothetical", false),
                "grounded", grounded,
                "limits", limits);
    }

    /** The reasoning rubric v2, as one shared judge (transform lane 1,
     * FEAT-13): the four booleans (cue / cost / what-would-change-it /
     * opponent response) plus the counterfactual and second-order moves.
     * Every surface that judges a decision — Decision Trainer, Match
     * Review, Game Model — calls this one judge, so the same reasoning
     * always earns the same verdict. The checks are whole-word matches
     * against the per-scenario keyword sets authored in
     * decision_scenarios.json; a scenario without a set for a check fails
     * that check — the set is the contract, and a missing set must not
     * silently pass. The depth moves are reported, never folded into the
     * 0–4 score: they are prompts to go deeper, not a second grade. */
    static final class ReasoningRubric {
        private ReasoningRubric() {
        }

        /** The four reasoning checks for one scenario. */
        static JSONObject check(JSONObject scenario, String reasoning) {
            JSONObject out = new JSONObject();
            String text = reasoning == null ? "" : reasoning;
            JSONObject sets = scenario == null ? null : scenario.optJSONObject("reasoningKeywords");
            for (String key : REASONING_CHECKS) {
                boolean hit = false;
                JSONArray words = sets == null ? null : sets.optJSONArray(key);
                java.util.List<String> all = new java.util.ArrayList<>();
                if (words != null) for (int i = 0; i < words.length(); i++) all.add(words.optString(i, ""));
                // The cost check also accepts the generic risk words the old regex used, so a
                // learner who writes "the risk is…" is not failed for missing a scenario keyword.
                if ("cost".equals(key)) for (String g : new String[]{"risk", "cost", "downside", "fail", "wrong"}) all.add(g);
                for (String raw : all) {
                    if (mentions(text, raw)) { hit = true; break; }
                }
                try { out.put(key, hit); } catch (JSONException e) { throw new IllegalStateException(e); }
            }
            return out;
        }

        /** The two depth moves for one scenario: counterfactual + second-order effect. */
        static JSONObject depth(JSONObject scenario, String reasoning) {
            JSONObject out = new JSONObject();
            String text = reasoning == null ? "" : reasoning;
            JSONObject sets = scenario == null ? null : scenario.optJSONObject("depthKeywords");
            for (String key : DEPTH_CHECKS) {
                boolean hit = false;
                JSONArray words = sets == null ? null : sets.optJSONArray(key);
                if (words != null) {
                    for (int i = 0; i < words.length() && !hit; i++) {
                        if (mentions(text, words.optString(i, ""))) hit = true;
                    }
                }
                try { out.put(key, hit); } catch (JSONException e) { throw new IllegalStateException(e); }
            }
            return out;
        }

        /** The full judgement: the four checks, the two depth moves, the
         * 0–4 score and its strength word (strong 4, partial 2–3, thin 0–1). */
        static JSONObject judge(JSONObject scenario, String reasoning) {
            JSONObject checks = check(scenario, reasoning);
            JSONObject depthChecks = depth(scenario, reasoning);
            int score = 0;
            for (String k : REASONING_CHECKS) if (checks.optBoolean(k)) score++;
            try {
                return new JSONObject().put("checks", checks).put("depthChecks", depthChecks)
                        .put("score", score).put("strength", reasoningStrength(score));
            } catch (JSONException e) {
                throw new IllegalStateException(e);
            }
        }

        /** Whole-word match, case-insensitive. An empty word never matches. */
        static boolean mentions(String text, String word) {
            String w = word == null ? "" : word.trim();
            if (w.isEmpty() || text == null) return false;
            return java.util.regex.Pattern.compile("\\b" + java.util.regex.Pattern.quote(w.toLowerCase(java.util.Locale.ROOT)) + "\\b",
                    java.util.regex.Pattern.CASE_INSENSITIVE).matcher(text).find();
        }
    }

    /** Delegates to {@link DecisionReasoningChecks} (C-13 split, solve-partials 2026-12-22). */
    static JSONObject reasoningChecks(JSONObject scenario, String reasoning) {
        return DecisionReasoningChecks.reasoningChecks(scenario, reasoning);
    }

    static JSONObject depthChecks(JSONObject scenario, String reasoning) {
        return DecisionReasoningChecks.depthChecks(scenario, reasoning);
    }

    static JSONObject proLensCheck(JSONObject scenario, String reasoning) {
        return DecisionReasoningChecks.proLensCheck(scenario, reasoning);
    }

    private static String join(JSONArray a, String field, String sep) {
        return DecisionReasoningChecks.join(a, field, sep);
    }

    /** True when an attempt starts a new Leitner cycle: no previous attempt, or its revisit was due.
        A re-try minutes after the feedback is a repeat, not a first attempt (I-2, 5 Dec 2026). */
    static boolean isFirstAttempt(JSONObject prevAttempt, long now) {
        return prevAttempt == null || now >= prevAttempt.optLong("due", 0);
    }

    /** Persists an attempt and schedules the revisit. Returns {attempt, feedback}. */
    /** Persists an attempt and schedules the revisit. Returns {attempt, feedback}.
     * The attempt carries a {@code first} flag (no prior attempt for this scenario, so the
     * verdict is a genuine first decision, not a post-feedback retry) and the four reasoning
     * checks. A failed reasoning check also feeds the shared {@link WeakestAxisTracker} under
     * track "decision", so the weakest axis is visible across surfaces.
     * Rubric v2 gate: a correct option choice with thin reasoning (0–1 of 4 checks) does NOT
     * climb the revisit ladder — the attempt is stored with its verdict, but it never counts
     * toward the theme's strength. The reasoning score moves no mastery on its own; it only
     * gates whether a correct choice counts as strong. */
    JSONObject record(String scenarioId, String optionId, List<String> cueIds, String reasoning, long now) {
        return record(scenarioId, optionId, cueIds, reasoning, now, 0);
    }

    /**
     * Same as {@link #record(String, String, List, String, long)} plus the pre-verdict certainty
     * tap (see {@link ConfidenceCalibration}). A tap of 0 records no certainty. An overconfident
     * wrong answer — certain, then a risky verdict — counts double toward the weak-axis diagnosis
     * and is pulled forward in the revisit queue when the schedule would otherwise keep it back.
     */
    JSONObject record(String scenarioId, String optionId, List<String> cueIds, String reasoning, long now, int confidenceLevel) {
        JSONObject scenario = get(scenarioId);
        if (scenario != null && rungOfScenario(scenario) == 1) {
            // Worked example: the reasoning was shown, so this must never persist as an
            // attempt — it would poison the first-attempt rule and themeVerdicts with
            // evidence the learner never produced. Advance to guided, return feedback
            // only, with an explicitly non-first, worked attempt marker for callers.
            markWorkedExampleSeen(scenarioId);
            JSONObject fbWorked = review(scenarioId, optionId, cueIds, reasoning);
            return obj("attempt", obj("scenarioId", scenarioId, "worked", true, "first", false,
                    "verdict", fbWorked.optString("verdict"), "at", now),
                    "feedback", fbWorked, "workedExample", true);
        }
        JSONObject fb = review(scenarioId, optionId, cueIds, reasoning);
        int prev = boxOf(scenarioId);
        boolean good = "strong".equals(fb.optString("verdict")) && !"thin".equals(fb.optString("cueReading"))
                && fb.optInt("reasoningScore", 0) >= 2;
        JSONObject lastTry = last(scenarioId);
        boolean sameSitting = lastTry != null && now - lastTry.optLong("at") < SAME_SITTING_MS;
        // First attempt (item 17): a retry counts only once more than 24 hours have passed since the
        // previous attempt, or once the item's scheduled review time has arrived. Same-day retries are
        // practice, not first attempts, so they feed the Leitner schedule but not the skill metric.
        boolean aDayLater = lastTry != null && now - lastTry.optLong("at") > DAY;
        // A box-0 attempt (weak, or thin reasoning) is stored due at the moment it was made; that is the
        // "practise straight away" case, not a scheduled review, so it needs the 24-hour gap as well.
        boolean dueReached = lastTry != null && lastTry.optLong("due", 0) > lastTry.optLong("at")
                && now >= lastTry.optLong("due", 0);
        boolean first = lastTry == null || aDayLater || dueReached;
        // A retry minutes after the feedback proves little, so it cannot climb the revisit ladder.
        int box = !good ? 0 : sameSitting ? Math.max(prev, 1) : Math.min(BOX_DAYS.length - 1, prev + 1);
        long baseDue = now + BOX_DAYS[box] * DAY;
        // Confidence tap (P2, 6 Dec 2026): a confident wrong answer is the one worth interrupting,
        // so it counts twice toward the axis diagnosis and comes back before the ladder says.
        int level = ConfidenceCalibration.clampLevel(confidenceLevel);
        boolean tapped = confidenceLevel > 0;
        // Wrong means risky or weak: only "strong" and "defensible" are answers worth trusting.
        String verdict = fb.optString("verdict");
        boolean correct = "strong".equals(verdict) || "defensible".equals(verdict);
        int weight = tapped ? ConfidenceCalibration.diagnosisWeight(level, correct) : 1;
        long due = tapped ? Math.min(baseDue, ConfidenceCalibration.requeueDueAt(level, correct, baseDue, now))
                : baseDue;
        JSONArray ids = new JSONArray();
        if (cueIds != null) for (String c : cueIds) ids.put(c);
        JSONObject attempt = obj("id", "dt-" + now, "scenarioId", scenarioId, "optionId", optionId, "cueIds", ids,
                "reasoning", reasoning.trim().length() > 1200 ? reasoning.trim().substring(0, 1200) : reasoning.trim(),
                "verdict", fb.optString("verdict"), "cueReading", fb.optString("cueReading"),
                "reasoningChecks", fb.optJSONObject("reasoningChecks"), "reasoningScore", fb.optInt("reasoningScore"),
                "reasoningStrength", fb.optString("reasoningStrength"),
                "depthChecks", fb.optJSONObject("depthChecks"),
                "first", first,
                "at", now, "box", box, "due", due);
        if (tapped) {
            try {
                attempt.put("confidence", level);
                attempt.put("confidenceWeight", weight);
            } catch (JSONException ignored) {
                // The attempt is already stored; a missing certainty label never loses the answer.
            }
        }
        attempts.put(attempt);
        save();
        // Weakest reasoning axis of this run, first failed check in cue/cost/change/opponent
        // order, mapped onto the tracker's axes (see CHECK_AXES). A clean run records nothing.
        // An overconfident wrong answer records it `weight` times, so the axis the learner is
        // confidently missing leads the next diagnosis.
        JSONObject checks = fb.optJSONObject("reasoningChecks");
        if (checks != null) {
            for (int i = 0; i < REASONING_CHECKS.length; i++) {
                if (!checks.optBoolean(REASONING_CHECKS[i])) {
                    for (int w = 0; w < weight; w++) {
                        WeakestAxisTracker.record(store, CHECK_AXES[i]);
                        WeakestAxisTracker.recordForTrack(store, "decision", CHECK_AXES[i]);
                    }
                    break;
                }
            }
        }
        // Scaffold fade, one step at a time: above the worked example and below cold a
        // strong attempt unlocks the next rung, and a weak attempt at the top of the
        // ladder re-scaffolds one step. Below cold a weak attempt changes nothing — the
        // worked example stays available in the picker, it is not forced again.
        if (scenario != null) {
            int rung = rungOfScenario(scenario);
            String theme = scenario.optString("theme");
            boolean fadeable = rung > RUNG_WORKED && rung < RUNG_COLD;
            if (fadeable && good) setRung(theme, rung + 1);
            else if (rung == RUNG_COLD && !good) setRung(theme, rung - 1);
            if (rung > RUNG_WORKED) save();
        }
        return obj("attempt", attempt, "feedback", fb);
    }

    /** True when no attempt for the scenario exists yet: the next record() is a first attempt.
     * Top-5 item 2 (5 Dec 2026): the transfer protocol and the diagnosis loop read first-attempt
     * accuracy from the stored "first" flag, not from counting attempts. */
    boolean isFirstAttempt(String scenarioId) {
        return last(scenarioId) == null;
    }

    /** Earliest stored attempt for a scenario (the genuine first decision), or null. */
    JSONObject firstAttempt(String scenarioId) {
        JSONObject first = null;
        for (int i = 0; i < attempts.length(); i++) {
            JSONObject a = attempts.optJSONObject(i);
            if (a == null || !scenarioId.equals(a.optString("scenarioId"))) continue;
            if (first == null || a.optLong("at", 0) < first.optLong("at", 0)) first = a;
        }
        return first;
    }

    /** First-attempt verdict for a scenario ("strong"/"defensible"/"risky", "" when untried). */
    String firstVerdict(String scenarioId) {
        JSONObject first = firstAttempt(scenarioId);
        return first == null ? "" : first.optString("verdict");
    }

    /**
     * An unseen situation testing the first scenario's {@code principle} tag — the transfer
     * check: can the learner decide in a new situation testing the same principle? First an
     * unseen authored scenario sharing the tag; when none does, an unseen item from the
     * transfer bank under the same principle, carrying its own {@code title} and
     * {@code instruction} and marked {@code "source": "transfer-bank"} so the caller renders
     * it differently from a scenario it can open.
     *
     * <p>Since the scenario families (12 Dec 2026) each principle is shared by its family's
     * rungs, so an unseen sibling — ideally the cold rung — is the first route; a worked
     * example is never a transfer target (its reasoning is shown). The bank is the second
     * route for principles with no unseen sibling. {@code bank} may be null, which asks
     * for the authored-scenario check only.
     */
    JSONObject transferCheck(String scenarioId, TransferProtocol bank) {
        JSONObject first = get(scenarioId);
        if (first == null) return null;
        String principle = first.optString("principle");
        if (principle.isEmpty()) return null;
        for (int i = 0; i < scenarios.length(); i++) {
            JSONObject s = scenarios.optJSONObject(i);
            if (s == null || scenarioId.equals(s.optString("id"))) continue;
            if (!principle.equals(s.optString("principle"))) continue;
            if (rungOfScenario(s) == 1) continue; // worked example: reasoning shown, not a check
            if (last(s.optString("id")) != null) continue; // already seen: not a transfer check
            return s;
        }
        if (bank == null) return null;
        TransferProtocol.Item item = bank.nextItem(principle);
        if (item == null) return null; // no unseen bank item: principle untested here
        return obj("id", item.id, "source", "transfer-bank", "principle", principle,
                "title", transferTitle(item), "instruction", item.question);
    }

    /** Where the bank item sits, as the transfer card's title: match label and minute. */
    private static String transferTitle(TransferProtocol.Item item) {
        String minute = item.minute > 0 ? item.minute + "'" : "";
        if (item.matchLabel.isEmpty()) return minute.isEmpty() ? "Transfer situation" : minute;
        return minute.isEmpty() ? item.matchLabel : item.matchLabel + ", " + minute;
    }

    /** Stores the Coach K challenge reply on the scenario's latest attempt, so the challenge
     * is part of the attempt record instead of living only on the screen. Best-effort: a
     * missing attempt or a store failure leaves the reply on the screen only. */
    void storeCoachReply(String scenarioId, String reply) {
        JSONObject a = last(scenarioId);
        if (a == null || reply == null) return;
        try {
            a.put("coachReply", reply.length() > 2000 ? reply.substring(0, 2000) : reply);
            save();
        } catch (JSONException ignored) {
            // The reply stays on the screen; the attempt is unchanged.
        }
    }

    /** Attempts recorded at or after {@code sinceMs}, oldest first. Read-only: the
        stored list is never rewritten. The daily debrief reads today's attempts
        through this (audit P0 #2). */
    List<JSONObject> attemptsSince(long sinceMs) {
        List<JSONObject> out = new ArrayList<>();
        for (int i = 0; i < attempts.length(); i++) {
            JSONObject a = attempts.optJSONObject(i);
            if (a != null && a.optLong("at", 0) >= sinceMs) out.add(a);
        }
        return out;
    }

    JSONObject last(String scenarioId) {
        for (int i = attempts.length() - 1; i >= 0; i--) {
            JSONObject a = attempts.optJSONObject(i);
            if (a != null && scenarioId.equals(a.optString("scenarioId"))) return a;
        }
        return null;
    }

    int boxOf(String scenarioId) {
        JSONObject a = last(scenarioId);
        if (a == null) return 0;
        // A stored box from an older or hand-edited payload must stay inside the ladder; otherwise
        // Math.max(prev, 1) below hands BOX_DAYS an index it does not have.
        return Math.max(0, Math.min(BOX_DAYS.length - 1, a.optInt("box")));
    }

    boolean isDue(String scenarioId, long now) {
        JSONObject a = last(scenarioId);
        return a == null || now >= a.optLong("due", 0);
    }

    /**
     * Scenarios with a saved last attempt whose revisit time has arrived (Nov 26 2026, Instinct; implemented, not compiled or run).
     * Untried scenarios are not counted. Uses the stored "due" field exactly as isDue() and queue() do, so scheduling is unchanged.
     * Note: a missed scenario is stored with box 0, so its due time equals its attempt time and it counts as due straight away.
     */
    int dueReviewCount(long now) {
        int n = 0;
        for (int i = 0; i < scenarios.length(); i++) {
            JSONObject sc = scenarios.optJSONObject(i);
            if (sc == null) continue;
            JSONObject a = last(sc.optString("id"));
            if (a != null && now >= a.optLong("due", 0)) n++;
        }
        return n;
    }

    /** True once any scenario has a saved attempt. Lets Home tell "nothing due yet" from "never started". */
    boolean hasAttempts() {
        return triedCount() > 0;
    }

    /**
     * Untried first, then due attempts that were not strong, then due strong ones;
     * not-yet-due are hidden. Within a rank the weakest theme comes first once a
     * theme has &gt;= 2 attempted scenarios (the themeVerdicts evidence bar); themes
     * below the bar keep authored order, so a single weak attempt never reorders the
     * queue on its own. Family gating: an untried scenario above the theme's current
     * rung waits (worked before guided before cold), and a worked example leaves the
     * queue once its theme reaches guided (it stays in the picker). A due retry is
     * never gated away, and ungated supplements (rung 0/absent) always queue.
     */
    List<String> queue(long now) {
        // Per-theme weak rate over attempted, non-worked scenarios.
        Map<String, int[]> themeStats = new LinkedHashMap<>(); // theme -> {attempted, weak}
        for (int i = 0; i < scenarios.length(); i++) {
            JSONObject sc = scenarios.optJSONObject(i);
            if (sc == null || rungOfScenario(sc) == 1) continue;
            JSONObject a = last(sc.optString("id"));
            if (a == null || a.optBoolean("worked")) continue;
            int[] c = themeStats.computeIfAbsent(sc.optString("theme"), k -> new int[2]);
            c[0]++;
            if (!"strong".equals(a.optString("verdict")) || "thin".equals(a.optString("cueReading"))) c[1]++;
        }
        List<JSONObject> queued = new ArrayList<>();
        Map<String, Integer> rankOf = new LinkedHashMap<>();
        Map<String, Integer> orderOf = new LinkedHashMap<>();
        for (int i = 0; i < scenarios.length(); i++) {
            JSONObject sc = scenarios.optJSONObject(i);
            if (sc == null) continue; // a non-object element is not a scenario
            String id = sc.optString("id");
            JSONObject a = last(id);
            boolean attempted = a != null && !a.optBoolean("worked");
            if (attempted && now < a.optLong("due", 0)) continue; // scheduled for a later day
            int r;
            if (!attempted) r = 0;
            else r = "strong".equals(a.optString("verdict")) ? 2 : 1;
            int rung = rungOfScenario(sc);
            int themeRung = rungOf(sc.optString("theme"));
            if (rung == 1 && themeRung >= 2) continue; // worked example already read
            if (rung >= 2 && a == null && rung > themeRung) continue; // scaffold not reached yet
            queued.add(sc);
            rankOf.put(id, r);
            orderOf.put(id, i);
        }
        queued.sort((x, y) -> {
            int byRank = Integer.compare(rankOf.get(x.optString("id")), rankOf.get(y.optString("id")));
            if (byRank != 0) return byRank;
            double rx = weakRate(themeStats, x.optString("theme"));
            double ry = weakRate(themeStats, y.optString("theme"));
            int byWeakness = Double.compare(ry, rx); // weakest theme first
            if (byWeakness != 0) return byWeakness;
            return Integer.compare(orderOf.get(x.optString("id")), orderOf.get(y.optString("id")));
        });
        List<String> ids = new ArrayList<>();
        for (JSONObject sc : queued) ids.add(sc.optString("id"));
        return ids;
    }

    /** Weak rate for queue ordering; -1 below the >= 2 attempted evidence bar. */
    private static double weakRate(Map<String, int[]> themeStats, String theme) {
        int[] c = themeStats.get(theme);
        if (c == null || c[0] < 2) return -1;
        return (double) c[1] / c[0];
    }

    /** Ids of scenarios whose last attempt was not strong or had thin cue reading. */
    List<String> struggles() {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < scenarios.length(); i++) {
            JSONObject sc = scenarios.optJSONObject(i);
            if (sc == null) continue; // a non-object element is not a scenario
            String id = sc.optString("id");
            if (rungOfScenario(sc) == 1) continue; // a worked example is never a struggle
            JSONObject a = last(id);
            if (a != null && !a.optBoolean("worked")
                    && (!"strong".equals(a.optString("verdict")) || "thin".equals(a.optString("cueReading")))) out.add(id);
        }
        return out;
    }

    int triedCount() {
        int n = 0;
        for (int i = 0; i < scenarios.length(); i++) {
            JSONObject sc = scenarios.optJSONObject(i);
            if (sc == null) continue; // a non-object element is not a scenario
            if (last(sc.optString("id")) != null) n++;
        }
        return n;
    }

    /**
     * First-attempt skill read: across stored attempts, how many were first attempts in a Leitner cycle
     * and how many of those were strong. Repeat attempts feed the schedule, not this metric.
     * Returns {total, strong}. A scenario with no attempts contributes nothing.
     */
    static JSONObject firstAttemptStats(JSONArray attempts) {
        int total = 0, strong = 0;
        for (int i = 0; i < attempts.length(); i++) {
            JSONObject a = attempts.optJSONObject(i);
            if (a == null || !a.optBoolean("first") || a.optBoolean("worked")) continue;
            total++;
            if ("strong".equals(a.optString("verdict"))) strong++;
        }
        return obj("total", total, "strong", strong);
    }

    /**
     * Group last-attempt verdicts by scenario theme. Per theme: attempted scenarios and weak attempts
     * (last verdict not strong, or thin cue reading), first-attempt strong counts (the skill read —
     * repeats feed the schedule, never this count), and the theme's "Practise this next" pointer
     * (the weakest scenario's authored pointer, or the first authored pointer in the theme).
     * The theme with the highest weak rate is the candidate weakest theme; a firm diagnosis needs
     * >= 2 observations per theme (I-5 triangulation) and is deliberately not assumed here.
     * Transform lane 1 (FEAT-3): every theme entry carries its nextPractice, so Heute and the
     * debrief can point at the exact work instead of the theme in general.
     */
    JSONObject themeVerdicts(JSONArray scenarios) {
        Map<String, int[]> map = new LinkedHashMap<>(); // theme -> {attempted, weak}
        Map<String, int[]> firsts = new LinkedHashMap<>(); // theme -> {first attempts, first strong}
        Map<String, String> themeOfScenario = new LinkedHashMap<>();
        for (int i = 0; i < scenarios.length(); i++) {
            JSONObject sc = scenarios.optJSONObject(i);
            if (sc == null) continue;
            String theme = sc.optString("theme");
            if (theme == null || theme.isEmpty()) continue;
            if (rungOfScenario(sc) == 1) continue; // worked example: shown reasoning, not evidence
            JSONObject a = last(sc.optString("id"));
            if (a == null || a.optBoolean("worked")) continue; // not attempted yet
            themeOfScenario.put(sc.optString("id"), theme);
            int[] c = map.computeIfAbsent(theme, k -> new int[2]);
            c[0]++;
            boolean weak = !"strong".equals(a.optString("verdict")) || "thin".equals(a.optString("cueReading"));
            if (weak) c[1]++;
        }
        // First-attempt counts, from the stored attempts (flag "first" — a retry
        // inside the same sitting, after reading the feedback, is practice).
        for (int i = 0; i < attempts.length(); i++) {
            JSONObject a = attempts.optJSONObject(i);
            if (a == null || !a.optBoolean("first") || a.optBoolean("worked")) continue;
            String theme = themeOfScenario.get(a.optString("scenarioId"));
            if (theme == null) continue;
            int[] f = firsts.computeIfAbsent(theme, k -> new int[2]);
            f[0]++;
            if ("strong".equals(a.optString("verdict"))) f[1]++;
        }
        JSONArray themes = new JSONArray();
        String weakest = "";
        double weakestRate = -1;
        for (Map.Entry<String, int[]> e : map.entrySet()) {
            int[] c = e.getValue();
            double rate = c[0] > 0 ? (double) c[1] / c[0] : 0;
            int[] f = firsts.get(e.getKey());
            JSONObject entry = obj("theme", e.getKey(), "attempted", c[0], "weak", c[1], "weakRate", rate,
                    "firstN", f == null ? 0 : f[0], "firstStrong", f == null ? 0 : f[1]);
            DiagnosisLoop.NextPractice np = nextPracticeForTheme(e.getKey(), scenarios);
            if (np != null) {
                try {
                    entry.put("nextPractice", obj("kind", np.kind, "id", np.id, "label", np.label));
                } catch (JSONException ignored) {
                    // the theme entry stands without its pointer rather than failing the whole verdict
                }
            }
            themes.put(entry);
            if (c[0] >= 2 && rate > weakestRate) { weakestRate = rate; weakest = e.getKey(); }
        }
        // Descending by weak rate so the weakest theme renders first.
        List<JSONObject> sorted = new ArrayList<>();
        for (int i = 0; i < themes.length(); i++) sorted.add(themes.optJSONObject(i));
        sorted.sort((x, y) -> Double.compare(y.optDouble("weakRate"), x.optDouble("weakRate")));
        JSONArray ordered = new JSONArray();
        for (JSONObject o : sorted) ordered.put(o);
        return obj("themes", ordered, "weakestTheme", weakest);
    }

    /** The theme's "Practise this next" pointer: the weakest scenario's
        authored pointer (last attempt not strong, or thin cue reading), or
        the first authored pointer in the theme when nothing is weak yet.
        Null when no scenario in the theme carries a pointer — a null
        pointer is honest, the verdict says so instead of pointing at
        invented practice. */
    DiagnosisLoop.NextPractice nextPracticeForTheme(String theme, JSONArray scenarios) {
        if (theme == null || theme.isEmpty() || scenarios == null) return null;
        DiagnosisLoop.NextPractice fallback = null;
        for (int i = 0; i < scenarios.length(); i++) {
            JSONObject sc = scenarios.optJSONObject(i);
            if (sc == null || !theme.equals(sc.optString("theme"))) continue;
            DiagnosisLoop.NextPractice np = DiagnosisLoop.nextPracticeFor(sc);
            if (np == null) continue;
            if (fallback == null) fallback = np;
            JSONObject a = last(sc.optString("id"));
            boolean weak = a != null && (!"strong".equals(a.optString("verdict"))
                    || "thin".equals(a.optString("cueReading")));
            if (weak) return np;
        }
        return fallback;
    }

    /** The "Practise this next" pointer for one scenario: its own authored
        pointer when it has one, else its theme's pointer, else null. */
    DiagnosisLoop.NextPractice nextPracticeForScenario(String scenarioId) {
        JSONObject sc = get(scenarioId);
        if (sc == null) return null;
        DiagnosisLoop.NextPractice own = DiagnosisLoop.nextPracticeFor(sc);
        if (own != null) return own;
        return nextPracticeForTheme(sc.optString("theme"), scenarios);
    }

    /** The theme-level weakest-axis line for Heute, e.g. "Pressing — 2 of
        your last 5 first attempts were strong. Practise next: …". Built
        from first attempts only (the skill read): the last five first
        attempts of the weakest theme (highest weak rate, at least 2
        attempted scenarios). Empty when no theme has that much evidence —
        a single first attempt never triggers a line. */
    String weakestAxisLine(JSONArray scenarios) {
        if (scenarios == null) return "";
        JSONObject verdicts = themeVerdicts(scenarios);
        JSONArray themes = verdicts.optJSONArray("themes");
        if (themes == null) return "";
        for (int i = 0; i < themes.length(); i++) {
            JSONObject theme = themes.optJSONObject(i);
            if (theme == null) continue;
            int attempted = theme.optInt("attempted", 0);
            if (attempted < 2) continue;
            String name = theme.optString("theme");
            if (name.isEmpty()) continue;
            // Last five first attempts of this theme, newest first.
            int strong = 0, n = 0;
            for (int j = attempts.length() - 1; j >= 0 && n < 5; j--) {
                JSONObject a = attempts.optJSONObject(j);
                if (a == null || !a.optBoolean("first")) continue;
                JSONObject sc = get(a.optString("scenarioId"));
                if (sc == null || !name.equals(sc.optString("theme"))) continue;
                n++;
                if ("strong".equals(a.optString("verdict"))) strong++;
            }
            if (n < 2) continue;
            String line = name + " — " + strong + " of your last " + n
                    + (n == 1 ? " first attempt was" : " first attempts were") + " strong";
            JSONObject np = theme.optJSONObject("nextPractice");
            if (np != null && !np.optString("label").isEmpty()) {
                line += ". Practise next: " + np.optString("label") + ".";
            }
            return line;
        }
        return "";
    }

    /** Compact summary for Coach K ("challenger" mode). */
    String coachSummary(String scenarioId) {
        JSONObject s = get(scenarioId), a = last(scenarioId);
        if (s == null || a == null) return "";
        JSONObject o = find(s.optJSONArray("options"), a.optString("optionId"));
        // The stored attempt's option may no longer exist in the scenario (edited
        // content): say so instead of crashing on the missing option.
        String chosen = o == null ? "(option no longer in this scenario)" : o.optString("t");
        return "Decision trainer scenario \"" + s.optString("title") + "\". Situation: " + s.optString("setup")
                + " Learner chose: " + chosen + ". Learner reasoning: " + a.optString("reasoning")
                + ". Fit verdict (authored heuristic, not validated): " + a.optString("verdict")
                + ". Reasoning strength (deterministic 0–4 checks): " + a.optString("reasoningStrength")
                + ". Challenge the reasoning and ask what would change the decision."
                + depthQuestionsForCoach(s);
    }

    /** The scenario's two depth questions, for Coach K's challenge: the counterfactual and the
     * second-order effect. Coach K scores text quality as a second opinion only — the
     * deterministic checks above remain the primary verdict. */
    static String depthQuestionsForCoach(JSONObject scenario) {
        if (scenario == null) return "";
        JSONObject p = scenario.optJSONObject("depthPrompts");
        if (p == null) return "";
        StringBuilder b = new StringBuilder();
        String cf = p.optString("counterfactual"), so = p.optString("secondOrder");
        if (!cf.isEmpty()) b.append(" Also ask the counterfactual: ").append(cf);
        if (!so.isEmpty()) b.append(" Also ask the second-order effect: ").append(so);
        return b.toString();
    }
}
