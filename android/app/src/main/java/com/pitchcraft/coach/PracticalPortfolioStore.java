package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Persistence for the practical portfolio. Additive key "portfolio.v1"; an unreadable entry is an
 * empty portfolio, never an exception at launch. The portfolio stays out of the general backup,
 * the same deliberate exclusion the player-development data uses, because it can name a coach and
 * their awarding body. Lab-work evidence (drills, quizzes, defended decisions, assessed Game Model
 * runs) is stored alongside under "lab": an additive array, so portfolios written before it
 * still parse, and a missing or unreadable array reads as no lab entries.
 *
 * Scored feedback-loop exercises (FeedbackRubric) are stored alongside under "rubric": an
 * additive array, so portfolios written before it still parse, and a missing or unreadable
 * array reads as no scored exercises.
 *
 * Validate before overwriting (J11 item 3, same pattern as the F6 StatsBombStore fix): a
 * {@link #load()} that cannot parse the stored blob reads as an empty portfolio, but a
 * {@link #save(PracticalPortfolio)} must never write that empty portfolio back over the
 * corrupt blob — the next save after corruption used to wipe every qualification, the
 * self-audit and every lab entry. {@link #save(PracticalPortfolio)} therefore re-reads the
 * stored value and refuses the write (returning false, blob untouched) when the stored
 * value is non-blank but unparseable. The lock is static because the key is global to the
 * store, not per instance — two stores over the same {@link KeyValueStore} share it.
 */
final class PracticalPortfolioStore {
    static final String KEY = "portfolio.v1";
    private static final int MAX_QUALIFICATIONS = 40;
    private static final int MAX_TEXT = 120;
    /** Lab-work evidence kept in portfolio.v1; oldest are dropped past this. */
    static final int MAX_LAB_ENTRIES = 100;

    /** Guards the read-modify-write in {@link #save(PracticalPortfolio)} (see class Javadoc). */
    private static final Object LOCK = new Object();
    /** Scored feedback-loop exercises kept in portfolio.v1; oldest are dropped past this. */
    static final int MAX_RUBRIC_EXERCISES = 100;
    /** Data-verdict lines kept per rubric exercise; the check returns only a handful. */
    static final int MAX_VERDICT_LINES = 4;
    /** Chars kept per verdict line (a data line with shares is ~150 chars). */
    static final int MAX_VERDICT_LINE_CHARS = 300;
    /** Chars kept for a Coach K challenge text (the prompt asks for under 120 words). */
    static final int MAX_CHALLENGE_CHARS = 1000;

    private final KeyValueStore store;

    PracticalPortfolioStore(KeyValueStore store) {
        this.store = store;
    }

    PracticalPortfolio load() {
        synchronized (LOCK) {
            return parse(store.get(KEY, ""));
        }
    }

    boolean save(PracticalPortfolio portfolio) {
        synchronized (LOCK) {
        // J11: never save over a corrupt blob. load() reads an unreadable blob as an
        // empty portfolio, so saving that empty portfolio back would wipe the stored
        // qualifications, exercises and debriefs. When the stored blob is present but
        // unreadable, refuse and leave it untouched for repair instead.
            if (parseStrict(store.get(KEY, "")) == null) {
                android.util.Log.w("TrequoPortfolio",
                        "Portfolio not saved: stored portfolio is corrupt, keeping the blob untouched");
                return false;
            }
            try {
                store.put(KEY, toJson(portfolio).toString());
                return true;
            } catch (JSONException e) {
                android.util.Log.w("TrequoPortfolio", "Portfolio not saved");
                return false;
            }
        }
    }

    static JSONObject toJson(PracticalPortfolio p) throws JSONException {
        JSONObject root = new JSONObject();
        root.put("v", 1);
        root.put("title", clean(p.title));
        JSONArray quals = new JSONArray();
        for (PracticalPortfolio.Qualification q : p.qualifications) {
            JSONObject o = new JSONObject();
            o.put("name", clean(q.name));
            o.put("body", clean(q.awardingBody));
            o.put("ref", clean(q.reference));
            o.put("earned", Math.max(0L, q.earnedAt));
            o.put("expires", Math.max(0L, q.expiresAt));
            quals.put(o);
        }
        root.put("qualifications", quals);
        JSONObject audit = new JSONObject();
        for (int i = 0; i < PracticalPortfolio.SelfAudit.AREAS.length; i++) {
            audit.put(PracticalPortfolio.SelfAudit.AREAS[i], clampRating(p.selfAudit.ratings[i]));
        }
        root.put("audit", audit);
        root.put("auditNote", clean(p.selfAudit.note));
        JSONArray lab = new JSONArray();
        List<PracticalPortfolio.LabEntry> entries = p.labEntries;
        for (int i = Math.max(0, entries.size() - MAX_LAB_ENTRIES); i < entries.size(); i++) {
            PracticalPortfolio.LabEntry e = entries.get(i);
            JSONObject o = new JSONObject();
            o.put("kind", clean(e.kind));
            o.put("title", clean(e.title));
            o.put("detail", clean(e.detail));
            o.put("at", Math.max(0L, e.at));
            o.put("passed", e.passed);
            o.put("source", clean(e.sourceId));
            lab.put(o);
        }
        root.put("lab", lab);
        JSONArray rubric = new JSONArray();
        List<PracticalPortfolio.RubricExercise> exercises = p.rubricExercises;
        for (int i = Math.max(0, exercises.size() - MAX_RUBRIC_EXERCISES); i < exercises.size(); i++) {
            PracticalPortfolio.RubricExercise e = exercises.get(i);
            JSONObject o = new JSONObject();
            o.put("id", clean(e.exerciseId));
            o.put("domain", clean(e.domain));
            o.put("at", Math.max(0L, e.at));
            o.put("observation", clampScore(e.observation));
            o.put("interpretation", clampScore(e.interpretation));
            o.put("falsification", clampScore(e.falsification));
            o.put("principle", clampScore(e.principle));
            o.put("passed", e.passed);
            // Data verdict + Coach K challenge (feedback-loop stored-debrief fix, 3 Dec 2026).
            // Written at production time (stage 1 / stage 2); the stored payload stays small:
            // one verdict word, at most 4 short data lines, one challenge text + anchor, or
            // the plain unavailable reason. Old records have none of these keys and parse to
            // empty, which reads back as unavailable — never faked.
            if (e.dataVerdict != null && !e.dataVerdict.trim().isEmpty()) {
                o.put("verdict", clean(e.dataVerdict));
            }
            if (e.verdictLines != null && !e.verdictLines.isEmpty()) {
                JSONArray lines = new JSONArray();
                for (int j = 0; j < e.verdictLines.size() && j < MAX_VERDICT_LINES; j++) {
                    String line = e.verdictLines.get(j);
                    if (line != null && !line.trim().isEmpty()) {
                        lines.put(cleanLong(line, MAX_VERDICT_LINE_CHARS));
                    }
                }
                if (lines.length() > 0) o.put("verdictLines", lines);
            }
            if (e.challengeText != null && !e.challengeText.trim().isEmpty()) {
                JSONObject challenge = new JSONObject();
                challenge.put("text", cleanLong(e.challengeText, MAX_CHALLENGE_CHARS));
                challenge.put("anchor", clean(e.challengeAnchor == null ? "" : e.challengeAnchor));
                o.put("challenge", challenge);
            }
            if (e.challengeUnavailable != null && !e.challengeUnavailable.trim().isEmpty()) {
                o.put("challengeUnavailable", clean(e.challengeUnavailable));
            }
            rubric.put(o);
        }
        root.put("rubric", rubric);
        // Session debriefs (feedback loop, Lane E, 3 Dec 2026). Additive: older files have
        // neither key and parse to an empty debrief list with no next focus.
        JSONArray debriefs = new JSONArray();
        for (SessionDebrief d : p.debriefs) {
            if (d == null) continue;
            debriefs.put(d.toJson());
        }
        root.put("debriefs", debriefs);
        if (p.nextFocus != null && !p.nextFocus.isEmpty()) root.put("nextFocus", p.nextFocus.toJson());
        return root;
    }

    /** Never throws: anything unreadable is an empty portfolio. */
    static PracticalPortfolio parse(String raw) {
        PracticalPortfolio parsed = parseStrict(raw);
        return parsed == null ? new PracticalPortfolio() : parsed;
    }

    /**
     * Strict read for writers: the parsed portfolio, or null when {@code raw} is non-blank but
     * cannot be parsed at all, or is valid JSON in the wrong shape (a present-but-not-an-array
     * {@code qualifications}/{@code lab}, or a present-but-not-an-object {@code audit}). Blank
     * input is a genuinely empty store, not corruption. {@link #save(PracticalPortfolio)}
     * refuses to write on null instead of writing back only the portfolio it was handed — the
     * old fail-soft parse returned an empty portfolio for a corrupt blob, so a save wrote back
     * just the new entry and silently dropped every qualification, the self-audit and every lab
     * entry (J11 item 3). The corrupt value is left in place, so nothing is destroyed and a
     * repaired value can still be recovered.
     */
    static PracticalPortfolio parseStrict(String raw) {
        PracticalPortfolio p = new PracticalPortfolio();
        if (raw == null || raw.trim().isEmpty()) return p;
        try {
            JSONObject root = new JSONObject(raw);
            if (root.has("qualifications") && root.optJSONArray("qualifications") == null) return null;
            if (root.has("lab") && root.optJSONArray("lab") == null) return null;
            if (root.has("audit") && root.optJSONObject("audit") == null) return null;
            p.title = clean(root.optString("title", ""));
            JSONArray quals = root.optJSONArray("qualifications");
            for (int i = 0; quals != null && i < quals.length() && p.qualifications.size() < MAX_QUALIFICATIONS; i++) {
                JSONObject o = quals.optJSONObject(i);
                if (o == null) continue;
                PracticalPortfolio.Qualification q = new PracticalPortfolio.Qualification();
                q.name = clean(o.optString("name", ""));
                q.awardingBody = clean(o.optString("body", ""));
                q.reference = clean(o.optString("ref", ""));
                q.earnedAt = Math.max(0L, o.optLong("earned", 0L));
                q.expiresAt = Math.max(0L, o.optLong("expires", 0L));
                if (q.name.isEmpty() && q.awardingBody.isEmpty()) continue;
                p.qualifications.add(q);
            }
            JSONObject audit = root.optJSONObject("audit");
            for (int i = 0; i < PracticalPortfolio.SelfAudit.AREAS.length; i++) {
                p.selfAudit.ratings[i] = clampRating(audit == null ? 0 : audit.optInt(PracticalPortfolio.SelfAudit.AREAS[i], 0));
            }
            p.selfAudit.note = clean(root.optString("auditNote", ""));
            JSONArray lab = root.optJSONArray("lab");
            for (int i = 0; lab != null && i < lab.length()
                    && p.labEntries.size() < MAX_LAB_ENTRIES; i++) {
                JSONObject o = lab.optJSONObject(i);
                if (o == null) continue;
                PracticalPortfolio.LabEntry e = new PracticalPortfolio.LabEntry();
                e.kind = clean(o.optString("kind", ""));
                e.title = clean(o.optString("title", ""));
                e.detail = clean(o.optString("detail", ""));
                e.at = Math.max(0L, o.optLong("at", 0L));
                e.passed = o.optBoolean("passed", false);
                e.sourceId = clean(o.optString("source", ""));
                if (e.kind.isEmpty() || e.title.isEmpty()) continue;
                p.labEntries.add(e);
            }
            JSONArray rubric = root.optJSONArray("rubric");
            for (int i = 0; rubric != null && i < rubric.length()
                    && p.rubricExercises.size() < MAX_RUBRIC_EXERCISES; i++) {
                JSONObject o = rubric.optJSONObject(i);
                if (o == null) continue;
                PracticalPortfolio.RubricExercise e = new PracticalPortfolio.RubricExercise();
                e.exerciseId = clean(o.optString("id", ""));
                e.domain = clean(o.optString("domain", ""));
                e.at = Math.max(0L, o.optLong("at", 0L));
                e.observation = clampScore(o.optInt("observation", 0));
                e.interpretation = clampScore(o.optInt("interpretation", 0));
                e.falsification = clampScore(o.optInt("falsification", 0));
                e.principle = clampScore(o.optInt("principle", 0));
                e.passed = o.optBoolean("passed", false);
                e.dataVerdict = clean(o.optString("verdict", ""));
                JSONArray verdictLines = o.optJSONArray("verdictLines");
                for (int j = 0; verdictLines != null && j < verdictLines.length()
                        && j < MAX_VERDICT_LINES; j++) {
                    String line = verdictLines.optString(j, "").trim();
                    if (!line.isEmpty()) e.verdictLines.add(cleanLong(line, MAX_VERDICT_LINE_CHARS));
                }
                JSONObject challenge = o.optJSONObject("challenge");
                if (challenge != null) {
                    e.challengeText = cleanLong(challenge.optString("text", ""), MAX_CHALLENGE_CHARS);
                    e.challengeAnchor = clean(challenge.optString("anchor", ""));
                }
                e.challengeUnavailable = clean(o.optString("challengeUnavailable", ""));
                if (e.exerciseId.isEmpty()) continue;
                p.rubricExercises.add(e);
            }
            // Session debriefs (feedback loop, Lane E, 3 Dec 2026). Malformed entries are
            // skipped, never fatal; the list is capped so one bad file cannot grow unbounded.
            JSONArray debriefs = root.optJSONArray("debriefs");
            for (int i = 0; debriefs != null && i < debriefs.length()
                    && p.debriefs.size() < SessionDebrief.MAX_DEBRIEFS; i++) {
                SessionDebrief d = SessionDebrief.fromJson(debriefs.optJSONObject(i));
                if (d != null) p.debriefs.add(d);
            }
            p.nextFocus = SessionDebrief.NextSessionFocus.fromJson(root.optJSONObject("nextFocus"));
        } catch (Exception e) {
            return null;
        }
        return p;
    }

    private static int clampRating(int rating) {
        return Math.max(0, Math.min(5, rating));
    }

    private static int clampScore(int score) {
        return Math.max(0, Math.min(10, score));
    }

    private static String clean(String value) {
        if (value == null) return "";
        String trimmed = value.trim();
        return trimmed.length() > MAX_TEXT ? trimmed.substring(0, MAX_TEXT) : trimmed;
    }

    /** Like clean() with a caller-supplied cap, for the longer stored fields (verdict lines, challenge text). */
    private static String cleanLong(String value, int cap) {
        if (value == null) return "";
        String trimmed = value.trim();
        return trimmed.length() > cap ? trimmed.substring(0, cap) : trimmed;
    }

    /** Counts of evidence that actually exists on this device, judged evidence first. */
    static PracticalPortfolio.Evidence evidence(KeyValueStore store, List<String> lessonIds,
                                                int sessionPlans, int matchClips, int matchReviews) {
        PracticalPortfolio.Evidence ev = new PracticalPortfolio.Evidence();
        List<String> ids = lessonIds == null ? new ArrayList<String>() : lessonIds;
        for (AssessmentHistory.Entry entry : AssessmentHistory.collect(ids, store, Integer.MAX_VALUE)) {
            ev.assessedAttempts++;
            if (entry.passed) ev.passedAttempts++;
        }
        ev.sessionPlans = Math.max(0, sessionPlans);
        ev.matchClips = Math.max(0, matchClips);
        ev.matchReviews = Math.max(0, matchReviews);
        ev.improvingDecisions = improvingDecisions(store);
        ev.strongFirstAttempts = SkillGainMetrics.firstAttemptStrongRate(store)[0];
        JSONObject labResults = GameLabEngine.parseResults(store.get(GameLabEngine.RESULTS_KEY, "{}"));
        ev.coveredScenarios = GameLabEngine.countStatus(labResults, "covered");
        ev.exposedScenarios = GameLabEngine.countStatus(labResults, "exposed");
        ev.selfMarkedReviews = selfMarkedReviews(store);
        ev.teachBacks = TeachBack.count(store);
        return ev;
    }

    private static int rank(String verdict) {
        return "strong".equals(verdict) ? 2 : "defensible".equals(verdict) ? 1 : 0;
    }

    /** Decisions whose last verdict ranks above their first — the decision improved with practice. */
    private static int improvingDecisions(KeyValueStore store) {
        int n = 0;
        try {
            JSONArray attempts = new JSONObject(store.get(DecisionEngine.KEY, "{}")).optJSONArray("attempts");
            if (attempts == null) return 0;
            java.util.Map<String, JSONObject> first = new java.util.LinkedHashMap<>();
            java.util.Map<String, JSONObject> last = new java.util.LinkedHashMap<>();
            for (int i = 0; i < attempts.length(); i++) {
                JSONObject a = attempts.optJSONObject(i);
                if (a == null) continue;
                String id = a.optString("scenarioId");
                if (id.isEmpty()) continue;
                JSONObject prevFirst = first.get(id);
                JSONObject prevLast = last.get(id);
                if (prevFirst == null || a.optLong("at", 0) < prevFirst.optLong("at", 0)) first.put(id, a);
                if (prevLast == null || a.optLong("at", 0) >= prevLast.optLong("at", 0)) last.put(id, a);
            }
            for (String id : first.keySet()) {
                if (rank(last.get(id).optString("verdict")) > rank(first.get(id).optString("verdict"))) n++;
            }
        } catch (Exception ignored) {
            return 0;
        }
        return n;
    }

    /** Match reviews marked against an expert guide (a stored selfMark on the review). */
    private static int selfMarkedReviews(KeyValueStore store) {
        int n = 0;
        try {
            JSONObject s = new JSONObject(store.get(MatchReviewEngine.KEY, "{}"));
            JSONArray reviews = s.optJSONArray("reviews");
            if (reviews == null) return 0;
            for (int i = 0; i < reviews.length(); i++) {
                JSONObject r = reviews.optJSONObject(i);
                if (r != null && r.optJSONObject("selfMark") != null) n++;
            }
        } catch (Exception ignored) {
            return 0;
        }
        return n;
    }
}
