package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Match Review logic (Nov 25 2026, Instinct). Port of web js/match-review-engine.js. Facts come only from logged
 * Match Study events ("match.events"); only missing structure — or a named problem the facts do not
 * support — blocks a review, everything else is a labelled note.
 * Session templates come from assets/match_review_templates.json (generated from the web data). Authored
 * heuristics, not validated analysis. Stores under the native key "matchreview.v1" (not interoperable with web).
 */
final class MatchReviewEngine {
    static final String KEY = "matchreview.v1";
    static final int MIN_EVENTS = 10;
    static final String[] TYPES = {"goal", "shot", "chance", "pass", "linebreak", "cross", "turnover", "tackle", "recovery", "press"};
    /** Android Match Study type labels mapped to the ids used by the web version. */
    private static final String[][] LABELS = {{"Shot", "shot"}, {"Goal", "goal"}, {"Chance", "chance"}, {"Key pass", "pass"},
            {"Line break", "linebreak"}, {"Cross", "cross"}, {"Turnover", "turnover"}, {"Tackle", "tackle"},
            {"Recovery", "recovery"}, {"Press won", "press"}};

    private final JSONArray problems;
    private final KeyValueStore store;
    private JSONArray reviews = new JSONArray();

    MatchReviewEngine(JSONArray problems, KeyValueStore store) {
        // K19 (2026-12-04): a templates file with no "problems" used to leave this null, and
        // problem() / paintNew() dereference it on header/tab taps outside any try — the
        // error card's recovery tap crashed. A missing array is an empty one.
        this.problems = problems != null ? problems : new JSONArray();
        this.store = store;
        try {
            JSONObject s = new JSONObject(store.get(KEY, "{}"));
            JSONArray a = s.optJSONArray("reviews");
            if (a != null) reviews = a;
        } catch (JSONException e) {
            reviews = new JSONArray();
        }
    }

    private static JSONObject obj(Object... kv) {
        return DecisionEngine.obj(kv);
    }

    private void save() {
        JSONArray keep = new JSONArray();
        for (int i = 0; i < Math.min(30, reviews.length()); i++) keep.put(reviews.optJSONObject(i));
        reviews = keep;
        store.put(KEY, obj("reviews", reviews).toString());
    }

    JSONArray problems() {
        return problems;
    }

    JSONArray reviews() {
        return reviews;
    }

    JSONObject problem(String id) {
        for (int i = 0; i < problems.length(); i++) {
            JSONObject p = problems.optJSONObject(i);
            if (p != null && id.equals(p.optString("id"))) return p;
        }
        return null;
    }

    private static JSONObject blank() {
        JSONObject o = new JSONObject();
        try {
            for (String t : TYPES) o.put(t, 0);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        return o;
    }

    private static void inc(JSONObject o, String key) {
        try {
            o.put(key, o.optInt(key) + 1);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    static String typeId(String label) {
        for (String[] l : LABELS) if (l[0].equalsIgnoreCase(label)) return l[1];
        return null;
    }

    static String zoneId(String label) {
        String z = label == null ? "" : label.toLowerCase(java.util.Locale.ROOT);
        if (z.startsWith("defensive")) return "defensive";
        if (z.startsWith("attacking")) return "attacking";
        return "middle";
    }

    /** Observed counts from Android Match Study events. Never infers causes. */
    JSONObject facts(JSONArray events) {
        JSONObject us = blank(), them = blank();
        JSONObject h1 = obj("us", 0, "them", 0), h2 = obj("us", 0, "them", 0);
        JSONObject zu = obj("defensive", 0, "middle", 0, "attacking", 0), zt = obj("defensive", 0, "middle", 0, "attacking", 0);
        int n = events == null ? 0 : events.length();
        for (int i = 0; i < n; i++) {
            JSONObject e = events.optJSONObject(i);
            if (e == null) continue;
            boolean isThem = "them".equals(e.optString("team"));
            String t = typeId(e.optString("type"));
            JSONObject side = isThem ? them : us;
            if (t != null) inc(side, t);
            inc(e.optInt("period", 1) == 2 ? h2 : h1, isThem ? "them" : "us");
            inc(isThem ? zt : zu, zoneId(e.optString("zone")));
        }
        // Log identity: each event carries its creation time ("time" natively). Hash of time+type+team+minute, so a later
        // log that still holds these events is the same match log. Events without a time have no identity.
        JSONArray ids = new JSONArray();
        for (int i = 0; i < n; i++) {
            JSONObject e = events.optJSONObject(i);
            if (e == null) continue;
            long ts = e.optLong("time", e.optLong("t", 0));
            if (ts > 0) ids.put(eventId(ts, e));
        }
        boolean enough = n >= MIN_EVENTS;
        String caution = enough ? "" : "Only " + n + " events are logged (about " + MIN_EVENTS + " would give a steadier picture). Treat any pattern as a question to check, not a finding.";
        return obj("n", n, "us", us, "them", them, "half", obj("1", h1, "2", h2), "zones", obj("us", zu, "them", zt),
                "enough", enough, "caution", caution, "ids", ids);
    }

    /** Problem ids the log is consistent with. A prompt, not a finding.
     * No events, no suggestion: the low-block rule (shots+chances <= 2 with attacking >= middle)
     * is vacuously true on all-zero counts and used to suggest a problem for a match with nothing
     * logged (bugfix-k, 2026-12-04). The scoring lane widens the guard to the documented
     * minimum: below MIN_EVENTS the log cannot support any problem (facts() says so itself).
     * L2 follow-up: a null facts object, or one missing us/them/zones, suggests
     * nothing instead of NPEing — facts() always builds all three, but a
     * foreign facts object need not. */
    List<String> suggest(JSONObject f) {
        List<String> out = new ArrayList<>();
        if (f == null) return out;
        if (f.optInt("n", 0) < MIN_EVENTS) return out;
        JSONObject us = f.optJSONObject("us"), them = f.optJSONObject("them");
        JSONObject zones = f.optJSONObject("zones");
        JSONObject zu = zones == null ? null : zones.optJSONObject("us");
        if (us == null || them == null || zu == null) return out;
        // No events, no suggestion: the low-block rule (shots+chances <= 2 with
        // attacking >= middle) is vacuously true on all-zero counts and used to
        // suggest a problem for a match with nothing logged (2026-12-04).
        if (f.optInt("n", 0) == 0) return out;
        if (us.optInt("turnover") >= 3) out.add("turnovers");
        if (them.optInt("chance") + them.optInt("shot") >= 3 && us.optInt("turnover") >= 2) out.add("rest-defence");
        if (us.optInt("press") <= 1 && them.optInt("linebreak") >= 2) out.add("press-no-win");
        if (us.optInt("shot") + us.optInt("chance") <= 2 && zu.optInt("attacking") >= zu.optInt("middle")) out.add("low-block");
        return out;
    }

    /** The coach's own Game Model lines related to a problem (reads "model.<phase>"). */
    List<String> principles(String problemId) {
        JSONObject p = problem(problemId);
        String hint = p == null ? "" : p.optString("principleHint");
        String[] keys;
        if ("transition".equals(hint)) keys = new String[]{"transitions"};
        else if ("defence".equals(hint)) keys = new String[]{"defence"};
        else if ("attack".equals(hint)) keys = new String[]{"attack"};
        else keys = new String[]{"identity", "build"};
        List<String> out = new ArrayList<>();
        for (String k : keys) {
            String v = GameModelStore.peek(store).areaText(k).trim();
            if (!v.isEmpty()) out.add(v.length() > 600 ? v.substring(0, 600) : v);
        }
        return out;
    }

    /** Blocking flags only for missing structure; everything else is a note. Input keys: interpretation, alternative, disprove, principle, facts, problemId.
     * Scoring lane (4 Dec 2026): the named problem must be consistent with the facts object — a
     * "turnovers" problem needs the turnovers in the log, using the same thresholds suggest()
     * uses. A mismatch is a blocking flag, not a warning: the review would otherwise train a
     * problem the match did not show. The test only runs on a log of at least MIN_EVENTS; on a
     * smaller log the counts cannot adjudicate anything, and the "small" warning already says so. */
    JSONObject check(JSONObject in) {
        JSONArray flags = new JSONArray(), warnings = new JSONArray();
        String interp = in.optString("interpretation").trim(), alt = in.optString("alternative").trim(), dis = in.optString("disprove").trim();
        JSONObject f = in.optJSONObject("facts");
        boolean enough = f != null && f.optBoolean("enough");
        if (interp.length() < 10) flags.put(obj("id", "interp", "msg", "Write what you think is happening."));
        if (alt.length() < 10) flags.put(obj("id", "alt", "msg", "Write one rival explanation for the same events."));
        if (dis.length() < 10) flags.put(obj("id", "disprove", "msg", "Write what you would see if your interpretation were wrong."));
        String problemId = in.optString("problemId", "").trim();
        // A facts object without us/them/zones cannot be adjudicated (foreign or legacy
        // input) — it is not blocked, it is just not checked. Only a full facts object
        // from facts() can contradict the named problem.
        if (!problemId.isEmpty() && f != null && f.optInt("n", 0) >= MIN_EVENTS
                && f.optJSONObject("us") != null && f.optJSONObject("them") != null && f.optJSONObject("zones") != null
                && !claimSupported(problemId, f)) {
            JSONObject p = problem(problemId);
            flags.put(obj("id", "claim-mismatch", "msg", "Your log does not show "
                    + (p == null ? problemId : p.optString("label")) + ": " + claimEvidence(problemId)
                    + ". Pick the problem the log supports, or log more events."));
        }
        // Copy-pasting the interpretation into the rival field passes the length gate but leaves no rival.
        if (alt.length() >= 10 && interp.length() >= 10 && norm(alt).equals(norm(interp))) flags.put(obj("id", "alt-same", "msg", "The rival explanation repeats your interpretation. Write a different explanation for the same events."));
        if (dis.length() >= 10 && interp.length() >= 10 && (norm(dis).equals(norm(interp)) || norm(dis).equals(norm(alt)))) flags.put(obj("id", "disprove-same", "msg", "What would show you are wrong repeats another field. Describe what you would observe instead."));
        if (Pattern.compile("\\b(because|caused|due to|the reason)\\b", Pattern.CASE_INSENSITIVE).matcher(interp).find()) {
            warnings.put(obj("id", "cause", "msg", enough
                    ? "Your wording claims a cause. Event counts alone cannot show cause, so treat it as a hypothesis to test."
                    : "Your wording claims a cause and the log is small, so it is a hypothesis to test."));
        }
        if (Pattern.compile("\\b(always|never|every time)\\b", Pattern.CASE_INSENSITIVE).matcher(interp).find()) {
            warnings.put(obj("id", "absolute", "msg", "You used an absolute word. Check it against the full log or video before relying on it."));
        }
        if (in.optString("principle").trim().isEmpty()) {
            warnings.put(obj("id", "principle", "msg", "No intended principle written, so a review cannot separate a model problem from an execution problem."));
        }
        if (!enough) warnings.put(obj("id", "small", "msg", f != null && !f.optString("caution").isEmpty() ? f.optString("caution") : "Small log."));
        JSONObject prob0 = problem(in.optString("problemId", "").trim());
        return obj("ok", flags.length() == 0, "flags", flags, "warnings", warnings,
                "reasoning", reasoningChecks(in, prob0 == null ? "" : prob0.optString("label")));
    }

    /** The same four reasoning checks as the Decision Trainer, read off the review's own fields
     * (rubric v2, item 3) — no per-review lexicon exists, so these are structural checks on what
     * the review actually wrote, and the note says so:
     * cue — the interpretation names the problem it claims (shares a content word with the
     * problem label); cost — the interpretation names what goes wrong (the same generic risk
     * words the Decision Trainer's cost check accepts); change — the disprove field is
     * substantive and different from the interpretation (what would show you are wrong);
     * opponent — the alternative is substantive, different from the interpretation, and names
     * the other side. A review has no authored keyword set, so a missed check here is a prompt
     * to write the missing move, never a grade — and the score never blocks the review. */
    static JSONObject reasoningChecks(JSONObject in, String problemLabel) {
        String interp = in == null ? "" : in.optString("interpretation").trim();
        String alt = in == null ? "" : in.optString("alternative").trim();
        String dis = in == null ? "" : in.optString("disprove").trim();
        JSONObject checks = new JSONObject();
        boolean cue = false, cost = false, change = false, opponent = false;
        try {
            if (problemLabel != null && !problemLabel.isEmpty()) {
                java.util.Set<String> interpWords = DeterministicRubric.contentWords(interp);
                java.util.Set<String> labelWords = DeterministicRubric.contentWords(problemLabel);
                for (String w : interpWords) if (labelWords.contains(w)) { cue = true; break; }
            }
            for (String g : new String[]{"risk", "cost", "downside", "fail", "wrong"}) {
                if (Pattern.compile("\\b" + Pattern.quote(g) + "\\b", Pattern.CASE_INSENSITIVE).matcher(interp).find()) { cost = true; break; }
            }
            change = dis.length() >= 10 && !norm(dis).equals(norm(interp)) && !norm(dis).equals(norm(alt));
            if (alt.length() >= 10 && !norm(alt).equals(norm(interp))) {
                for (String g : new String[]{"opponent", "they", "their", "them", "rival"}) {
                    if (Pattern.compile("\\b" + Pattern.quote(g) + "\\b", Pattern.CASE_INSENSITIVE).matcher(alt).find()) { opponent = true; break; }
                }
            }
            checks.put("cue", cue);
            checks.put("cost", cost);
            checks.put("change", change);
            checks.put("opponent", opponent);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        int score = 0;
        for (String k : DecisionEngine.REASONING_CHECKS) if (checks.optBoolean(k)) score++;
        return obj("checks", checks, "score", score, "strength", DecisionEngine.reasoningStrength(score),
                "note", "Structural checks on the review's own fields — they catch a missing move, not quality.");
    }

    /** True when the logged facts support the named problem, using the same thresholds
     * suggest() uses. "unclear" is always supported: it is the problem for a log that shows
     * nothing yet. A problem id the templates do not know is not supported — it cannot be
     * checked against anything. */
    static boolean claimSupported(String problemId, JSONObject f) {
        if ("unclear".equals(problemId)) return true;
        if (f == null) return false;
        JSONObject us = f.optJSONObject("us"), them = f.optJSONObject("them");
        JSONObject zones = f.optJSONObject("zones");
        JSONObject zu = zones == null ? null : zones.optJSONObject("us");
        if (us == null || them == null || zu == null) return false;
        if ("turnovers".equals(problemId)) return us.optInt("turnover") >= 3;
        if ("rest-defence".equals(problemId)) return them.optInt("chance") + them.optInt("shot") >= 3 && us.optInt("turnover") >= 2;
        if ("press-no-win".equals(problemId)) return us.optInt("press") <= 1 && them.optInt("linebreak") >= 2;
        if ("low-block".equals(problemId)) return us.optInt("shot") + us.optInt("chance") <= 2 && zu.optInt("attacking") >= zu.optInt("middle");
        return false;
    }

    /** The evidence a problem needs, in plain words, for the claim-mismatch flag. */
    static String claimEvidence(String problemId) {
        if ("turnovers".equals(problemId)) return "it needs at least 3 turnovers by us";
        if ("rest-defence".equals(problemId)) return "it needs at least 3 opponent shots or chances and at least 2 turnovers by us";
        if ("press-no-win".equals(problemId)) return "it needs at most 1 press won by us and at least 2 opponent line-breaks";
        if ("low-block".equals(problemId)) return "it needs at most 2 shots and chances by us with more attacking-third than middle-third entries";
        if ("unclear".equals(problemId)) return "no log evidence is needed for this problem";
        return "the problem is not in the templates";
    }

    /** The expert-guide self-mark for a problem (ExpertGuides), or null when no guide fits it. */
    static ExpertGuides.Guide selfMarkGuide(String problemId) {
        return ExpertGuides.forProblem(problemId);
    }

    /** Stores the learner's self-mark against the expert guide on a saved review: which guide
     * points their analysis met. {@code checked} is one boolean per guide item, in order.
     * Throws IllegalArgumentException when the review is unknown, no guide fits its problem,
     * or the mark does not cover every guide item. The mark is a self-mark, labelled as such
     * wherever it is shown — never an expert grade. Returns the updated review. */
    JSONObject selfMark(String reviewId, JSONArray checked, long now) {
        for (int i = 0; i < reviews.length(); i++) {
            JSONObject r = reviews.optJSONObject(i);
            if (r == null || !reviewId.equals(r.optString("id"))) continue;
            ExpertGuides.Guide guide = selfMarkGuide(r.optString("problemId"));
            if (guide == null) throw new IllegalArgumentException("No expert guide fits this review's problem, so there is nothing to mark against.");
            if (checked == null || checked.length() != guide.items.length) {
                throw new IllegalArgumentException("Mark every guide point (" + guide.items.length + " points) before saving.");
            }
            int met = 0;
            for (int k = 0; k < checked.length(); k++) if (checked.optBoolean(k)) met++;
            try {
                r.put("selfMark", obj("guideId", guide.id, "checked", met, "total", guide.items.length, "at", now));
            } catch (JSONException e) {
                throw new IllegalStateException(e);
            }
            save();
            return r;
        }
        throw new IllegalArgumentException("Review not found");
    }

    /** Defaults from the template, overridden by whole numbers 1-60.
     * J5: a null problem, a missing session or a non-object params element is
     * treated as absent (empty defaults), never dereferenced. */
    JSONObject resolveParams(JSONObject problem, JSONObject given) {
        JSONObject out = new JSONObject();
        if (problem == null) return out;
        JSONObject session = problem.optJSONObject("session");
        JSONArray defs = session == null ? null : session.optJSONArray("params");
        try {
            for (int i = 0; defs != null && i < defs.length(); i++) {
                JSONObject d = defs.optJSONObject(i);
                if (d == null) continue;
                String id = d.optString("id");
                double v = given == null ? Double.NaN : given.optDouble(id, Double.NaN);
                boolean ok = !Double.isNaN(v) && v == Math.floor(v) && v >= 1 && v <= 60;
                out.put(id, ok ? (int) v : d.optInt("value"));
            }
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        return out;
    }

    static String fill(String text, JSONObject params) {
        Matcher m = Pattern.compile("\\{(\\w+)\\}").matcher(text);
        StringBuffer b = new StringBuffer();
        while (m.find()) {
            String k = m.group(1);
            m.appendReplacement(b, Matcher.quoteReplacement(params.has(k) ? params.optString(k) : m.group(0)));
        }
        m.appendTail(b);
        return b.toString();
    }

    private static String endDot(String s) {
        return s.endsWith(".") ? s : s + ".";
    }

    /** Steps, exercise rule and comparison note for a problem with chosen practice settings.
     * J5: a null problem, a missing session, missing steps or a non-object step
     * element renders as an empty session, never dereferenced. */
    JSONObject render(JSONObject problem, JSONObject params) {
        if (problem == null) return obj("title", "", "steps", new JSONArray(), "constraint", "", "matched", new JSONArray(), "template", "");
        if (params == null) params = new JSONObject();
        JSONObject session = problem.optJSONObject("session");
        boolean unclear = "unclear".equals(problem.optString("id"));
        String compare = unclear ? "" : " Optional comparison: run the block twice, once with the condition your interpretation names and once with the rival's. Keep players, area, rules and duration the same so the blocks are comparable. Two short blocks are an observation to discuss, not a controlled test.";
        JSONArray steps = new JSONArray();
        JSONArray src = session == null ? null : session.optJSONArray("steps");
        for (int i = 0; src != null && i < src.length(); i++) {
            JSONObject st = src.optJSONObject(i);
            if (st == null) continue;
            String form = endDot(fill(st.optString("form"), params)) + ("Opposed".equals(st.optString("stage")) ? compare : "");
            steps.put(obj("stage", st.optString("stage"), "form", form, "mins", st.optInt("mins"), "points", st.optJSONArray("points")));
        }
        JSONArray matched = new JSONArray();
        if (!unclear) {
            matched.put("same players");
            matched.put("same area and numbers");
            matched.put("same rules and duration");
            matched.put("same coaching prompts");
        }
        return obj("title", session == null ? "" : session.optString("title"), "steps", steps,
                "constraint", session == null ? "" : fill(session.optString("constraint"), params), "matched", matched,
                "template", "Authored template for the problem type. The linked notes come from your own text; the numbers are editable practice settings, not rules of the game. Adapt to age, level and numbers.");
    }

    private static String clip(String v, int n) {
        String t = v == null ? "" : v.trim();
        return t.length() > n ? t.substring(0, n) : t;
    }

    /** Builds and stores a review. Throws IllegalArgumentException with the missing-structure message. */
    JSONObject build(JSONObject in, long now) {
        JSONObject c = check(in);
        if (!c.optBoolean("ok")) {
            StringBuilder b = new StringBuilder();
            JSONArray fl = c.optJSONArray("flags");
            for (int i = 0; i < fl.length(); i++) b.append(i > 0 ? " " : "").append(fl.optJSONObject(i).optString("msg"));
            throw new IllegalArgumentException(b.toString());
        }
        JSONObject p = problem(in.optString("problemId"));
        if (p == null) throw new IllegalArgumentException("Choose the coaching problem first.");
        JSONObject f = in.optJSONObject("facts");
        // L2: a review with no facts object builds on zero counts (baseline "0 logged
        // events", empty observed), never dereferenced — check() already treats
        // missing facts as a small log, not a block (same fix as feedback-loop b3b5294d).
        if (f == null) f = new JSONObject();
        String interp = clip(in.optString("interpretation"), 800), alt = clip(in.optString("alternative"), 600);
        String dis = clip(in.optString("disprove"), 600), prin = clip(in.optString("principle"), 600);
        JSONObject params = resolveParams(p, in.optJSONObject("params"));
        String baseline = f.optInt("n") + " logged events";
        String id = p.optString("id");
        // low-block counts shots plus chances, the same measure the suggestion and the planned measure use
        String[] k = "turnovers".equals(id) ? new String[]{"us", "turnover", "turnovers"}
                : "rest-defence".equals(id) ? new String[]{"them", "shot", "opponent shots"}
                : "press-no-win".equals(id) ? new String[]{"us", "press", "presses won"}
                : "low-block".equals(id) ? new String[]{"us", "shot+chance", "shots and chances"} : null;
        if (k != null) baseline = countOf(f, k[0], k[1]) + " " + k[2] + " in " + f.optInt("n") + " logged events";
        JSONObject action = render(p, params);
        try {
            action.put("measure", p.optString("measure"));
            action.put("linked", obj("principle", prin.isEmpty() ? "(none written)" : prin,
                    "testA", "Look for this if your interpretation is right: " + interp,
                    "testB", "Look for this if the rival is right: " + alt,
                    "against", "Count against your interpretation if: " + dis,
                    "baseline", "Baseline from the log: " + baseline));
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        JSONObject r = obj("id", "mr-" + now, "at", now, "status", "open", "problemId", id, "problem", p.optString("label"),
                "observed", f, "principle", prin, "interpretation", interp, "alternative", alt, "disprove", dis,
                "warnings", c.optJSONArray("warnings"), "reasoning", c.optJSONObject("reasoning"),
                "params", params, "action", action);
        JSONArray next = new JSONArray();
        next.put(r);
        for (int i = 0; i < reviews.length(); i++) next.put(reviews.optJSONObject(i));
        reviews = next;
        save();
        return r;
    }

    /** Re-renders a saved review's session with new practice settings.
     * J5: a review whose problem is no longer in the templates fails with the
     * same "no longer available" shape build() uses, instead of NPEing. */
    JSONObject setParams(String reviewId, JSONObject given) {
        for (int i = 0; i < reviews.length(); i++) {
            JSONObject r = reviews.optJSONObject(i);
            if (r == null || !reviewId.equals(r.optString("id"))) continue;
            JSONObject p = problem(r.optString("problemId"));
            if (p == null) throw new IllegalArgumentException("problem no longer available");
            JSONObject params = resolveParams(p, given);
            JSONObject fresh = render(p, params);
            // A stored review without "action" fails here (J5): its training plan
            // is no longer available — delete the stale review instead (J4).
            JSONObject action = r.optJSONObject("action");
            if (action == null) throw new IllegalArgumentException("This review's training plan is no longer available.");
            try {
                r.put("params", params);
                for (String key : new String[]{"title", "steps", "constraint", "matched", "template"}) action.put(key, fresh.opt(key));
            } catch (JSONException e) {
                throw new IllegalStateException(e);
            }
            save();
            return r;
        }
        throw new IllegalArgumentException("Review not found");
    }

    /** Deletes a saved review (J4: the only way to clear a review whose
     * problem template is gone, since its card can no longer render its
     * settings). Throws IllegalArgumentException when the id is unknown. */
    void deleteReview(String reviewId) {
        for (int i = 0; i < reviews.length(); i++) {
            JSONObject r = reviews.optJSONObject(i);
            if (r != null && reviewId.equals(r.optString("id"))) {
                reviews.remove(i);
                save();
                return;
            }
        }
        throw new IllegalArgumentException("Review not found");
    }

    static String eventId(long ts, JSONObject e) {
        String s = ts + "|" + e.optString("type") + "|" + e.optString("team") + "|" + e.optString("minute");
        int h = 0x811c9dc5;
        for (int i = 0; i < s.length(); i++) { h ^= s.charAt(i); h *= 0x01000193; }
        return Integer.toHexString(h);
    }

    private static String norm(String t) {
        return t.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9\u00e4\u00f6\u00fc\u00df ]+", " ").replaceAll("\\s+", " ").trim();
    }

    /** Count of one event type for a side, or the sum of shots and chances for "shot+chance". */
    private static int countOf(JSONObject facts, String side, String type) {
        JSONObject s = facts.optJSONObject(side);
        if (s == null) return 0;
        if ("shot+chance".equals(type)) return s.optInt("shot") + s.optInt("chance");
        return s.optInt(type);
    }

    /** Compares the same count with the current log; never claims the training caused a change.
     * L2 follow-up: a non-object element in the stored reviews array is skipped
     * (setParams/deleteReview already do), a review without an observed object
     * compares on zero counts, and a null new log compares as an empty one —
     * never dereferenced. */
    JSONObject followUp(String reviewId, JSONObject newFacts, String note, long now) {
        if (newFacts == null) newFacts = new JSONObject();
        for (int i = 0; i < reviews.length(); i++) {
            JSONObject r = reviews.optJSONObject(i);
            if (r == null || !reviewId.equals(r.optString("id"))) continue;
            String id = r.optString("problemId");
            String[] k = "turnovers".equals(id) ? new String[]{"us", "turnover"} : "rest-defence".equals(id) ? new String[]{"them", "shot"}
                    : "press-no-win".equals(id) ? new String[]{"us", "press"} : "low-block".equals(id) ? new String[]{"us", "shot+chance"} : null;
            String line = "No automatic comparison for this problem. Compare using the planned measure.";
            // K2: a stored review without "observed" has no baseline and no identity;
            // compare against an empty log with the no-identity caveat instead of NPEing.
            JSONObject old = r.optJSONObject("observed");
            if (old == null) old = new JSONObject();
            // Identity, not counts: different matches can have identical counts. Refuse only when the current log still holds
            // events the review was built from. Reviews without stored identity are compared with a caveat.
            JSONArray oldIds = old.optJSONArray("ids");
            boolean hasIdentity = oldIds != null && oldIds.length() > 0;
            if (hasIdentity) {
                java.util.Set<String> current = new java.util.HashSet<>();
                JSONArray nowIds = newFacts.optJSONArray("ids");
                for (int q = 0; nowIds != null && q < nowIds.length(); q++) current.add(nowIds.optString(q));
                for (int q = 0; q < oldIds.length(); q++) {
                    if (current.contains(oldIds.optString(q))) {
                        throw new IllegalArgumentException("The current Match Study log still contains events this review was built from, so it is the same match log. Clear it or log the next match, then compare.");
                    }
                }
            }
            String identityNote = hasIdentity ? "" : " This review has no stored log identity, so the app cannot tell whether the log is a new match. Check that it is before you read the difference.";
            if (k != null) {
                int before = countOf(old, k[0], k[1]), after = countOf(newFacts, k[0], k[1]);
                boolean small = !(old.optInt("n") >= MIN_EVENTS && newFacts.optInt("n") >= MIN_EVENTS);
                line = ("us".equals(k[0]) ? "Our " : "Opponent ") + ("shot+chance".equals(k[1]) ? "shots and chances" : k[1]) + " count: " + before + " before, " + after + " now. "
                        + (small ? "At least one log is small, so this difference is not reliable evidence of change."
                        : "Compare also opponent, game state and who played; a different count does not prove the training worked.");
            }
            try {
                r.put("followUp", obj("at", now, "comparison", line + identityNote, "note", clip(note, 600), "n", newFacts.optInt("n")));
                r.put("status", "followed-up");
            } catch (JSONException e) {
                throw new IllegalStateException(e);
            }
            save();
            return r;
        }
        throw new IllegalArgumentException("Review not found");
    }

    /** Session Designer draft, version 1. Steps are text-only (no drillId). Throws if problem or principle are too short.
     * L2 follow-up: a review without an action, or with a missing/foreign steps array, fails with the
     * same IllegalArgumentException shape instead of NPEing. */
    /**
     * A drill draft from a clip (audit fix #5): the drill the lab derived from a clip, as a
     * Session Designer import draft on the same contract as {@link #toSessionDraft} — version 1,
     * problem 12+ characters, principle 8+ characters, approach "ladder", three steps honestly
     * subdivided from the drill's own setup, reps and check (10 + 20 + 15 = 45 minutes, each
     * inside the importer's 3-60 clamp). Nothing is invented beyond the drill: the problem is
     * the clip and the drill's title, the principle is the drill's title, the measure is the
     * drill's own checkable outcome, and the interpretation names where the drill came from.
     * The rival reading and the disconfirming check are empty — a clip drill has no rival
     * interpretation yet, and the draft does not pretend it has one.
     */
    static JSONObject clipDrillDraft(MatchClipStore.Clip clip, ClipPractice.Drill drill) {
        if (clip == null || drill == null) throw new IllegalArgumentException("A clip and a drill are needed for a drill draft.");
        String label = clip.label == null || clip.label.trim().isEmpty() ? "Untitled clip" : clip.label.trim();
        String problem = "Clip — " + label + ": " + drill.title;
        if (problem.length() < 12) problem += " — practise the moment until it is repeatable";
        String principle = drill.title == null ? "" : drill.title.trim();
        if (principle.length() < 8) principle += " drill";
        JSONArray steps = new JSONArray();
        steps.put(obj("name", "Set up", "minutes", 10, "detail", drill.setup));
        steps.put(obj("name", "Run it", "minutes", 20, "detail", drill.reps));
        steps.put(obj("name", "Check it", "minutes", 15, "detail", drill.checkableOutcome));
        return obj("version", 1, "source", "clip-drill:" + clip.id, "problem", problem, "principle", principle,
                "interpretation", drill.source, "rival", "", "disconfirming", "",
                "measure", clip(drill.checkableOutcome, 300), "approach", "ladder", "minutes", 45, "steps", steps);
    }

    static JSONObject toSessionDraft(JSONObject r, String band, int squad) {
        if (r == null) throw new IllegalArgumentException("No review to send.");
        String problem = r.optString("problem").trim(), principle = r.optString("principle").trim();
        if (problem.length() < 12) throw new IllegalArgumentException("The problem needs at least 12 characters.");
        if (principle.length() < 8) throw new IllegalArgumentException("Write the intended principle (at least 8 characters) before sending this to the Session Designer.");
        JSONObject action = r.optJSONObject("action");
        if (action == null) throw new IllegalArgumentException("This review's training plan is no longer available.");
        JSONArray steps = new JSONArray();
        int total = 0;
        JSONArray src = action.optJSONArray("steps");
        for (int i = 0; src != null && i < src.length(); i++) {
            JSONObject st = src.optJSONObject(i);
            if (st == null) continue;
            StringBuilder d = new StringBuilder(st.optString("form"));
            JSONArray pts = st.optJSONArray("points");
            if (pts != null && pts.length() > 0) {
                d.append(" Coaching points: ");
                for (int j = 0; j < pts.length(); j++) d.append(j > 0 ? "; " : "").append(pts.optString(j));
                d.append(".");
            }
            if ("Opposed".equals(st.optString("stage"))) d.append(" ").append(action.optString("constraint"));
            steps.put(obj("name", st.optString("stage"), "minutes", st.optInt("mins"), "detail", d.toString()));
            total += st.optInt("mins");
        }
        JSONObject draft = obj("version", 1, "source", "match-review:" + r.optString("id"), "problem", problem, "principle", principle,
                "interpretation", r.optString("interpretation"), "rival", clip(r.optString("alternative"), 600),
                "disconfirming", clip(r.optString("disprove"), 600), "measure", clip(action.optString("measure"), 300),
                "approach", "ladder", "minutes", total, "steps", steps);
        try {
            if (band != null && !band.trim().isEmpty()) draft.put("band", clip(band, 40));
            if (squad >= 1) draft.put("squad", Math.min(60, squad));
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        return draft;
    }

    static String coachSummary(JSONObject r) {
        // K2: a null review, or one without "observed"/"action", used to NPE on the
        // Coach K tap. Missing parts read as absent, not as a crash.
        if (r == null) return "Match review unavailable.";
        JSONObject o = r.optJSONObject("observed");
        if (o == null) o = new JSONObject();
        JSONObject action = r.optJSONObject("action");
        if (action == null) action = new JSONObject();
        return "Match review. Problem: " + r.optString("problem") + ". Observed (logged only, " + o.optInt("n") + " events): us "
                + o.optJSONObject("us") + ", them " + o.optJSONObject("them") + ". Intended principle: " + r.optString("principle")
                + ". Coach interpretation: " + r.optString("interpretation") + ". Alternative: " + r.optString("alternative")
                + ". Would disprove: " + r.optString("disprove") + ". Planned training: " + action.optString("title")
                + ". Challenge the interpretation and say what you would log next.";
    }

}
