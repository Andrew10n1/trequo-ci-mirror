package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Article Study Mission (upgrade lane 7, 12 Dec 2026): turns opening a feed story into
 * predict -> read -> extract -> apply, with the credit on the extraction/application,
 * never on "article mastered" (reading is not mastery and this class never says it is).
 *
 * <p>Three stages, fading as mission evidence grows ({@link #stageFor}):
 * 1 GUIDED — mission card + a worked extraction example + sentence starters;
 * 2 TRY OWN — predict/extract/apply unaided, starters gone;
 * 3 FEEDBACK — deterministic rubric on the learner's own words, a Coach K challenge
 * prompt they can send, evidence filed under the mapped competency, and a spaced
 * resurface prompt at +3d / +7d.
 *
 * <p>Copyright boundary: only the link, the feed's own RSS summary, the title/source,
 * and the learner's own words are stored. No article body is fetched, summarised, or
 * quoted. A paywalled/unreadable article can be skipped with no penalty and no record
 * against the learner ({@link #skip}).
 *
 * <p>Pure Java except org.json shapes; storage goes through {@link KeyValueStore} so it
 * unit-tests on a plain JVM. Every method is total — corrupt storage degrades to empty.
 */
final class ArticleMission {
    private ArticleMission() {}

    static final String KEY_PENDING = "feed.mission.pending.v1";   // one in-flight mission (JSON object)
    static final String KEY_EVIDENCE = "feed.mission.evidence.v1"; // filed evidence (JSON array, newest last)
    static final String KEY_STATE = "feed.article.state.v1";       // read/saved/skipped by canonical link
    static final int MAX_EVIDENCE = 100;
    static final long DAY_MS = 86400000L;
    static final long RESURFACE_FIRST_MS = 3 * DAY_MS;
    static final long RESURFACE_SECOND_MS = 7 * DAY_MS;

    static final int STAGE_GUIDED = 1, STAGE_TRY_OWN = 2, STAGE_FEEDBACK = 3;

    /** Stage from completed-mission count: 0 guided, 1-2 try-own, 3+ feedback-led.
        Templates fade; the rubric/evidence/resurface of stage 3 apply at every stage —
        what fades is the scaffolding, not the feedback. */
    static int stageFor(int completedMissions) {
        if (completedMissions <= 0) return STAGE_GUIDED;
        if (completedMissions < 3) return STAGE_TRY_OWN;
        return STAGE_FEEDBACK;
    }

    static String stageName(int stage) {
        switch (stage) {
            case STAGE_GUIDED: return "Guided mission";
            case STAGE_TRY_OWN: return "Try it your way";
            default: return "Feedback + evidence";
        }
    }

    /** Worked example shown only in the guided stage. Original text, about a generic
        pressing idea — it models the move, it does not summarise any real article. */
    static final String WORKED_EXAMPLE =
            "Worked example (not from this article):\n"
            + "Predict: \"This will argue pressing works when the first line curves its run.\"\n"
            + "Extract, in my words: \"The principle is to show the ball one way, then trap it "
            + "against the touchline — the winger is the extra defender.\"\n"
            + "Apply: \"In the match I studied, the striker ran straight and the centre-back "
            + "played round him. Next time I watch for the curved run before judging the press.\"";

    static final String[] STARTERS = {
            "The principle is…",
            "It works when… / it breaks when…",
            "In a match moment I know, this would mean…",
    };

    // ---- pending mission ---------------------------------------------------------------

    /** Starts (or replaces) the pending mission. Stores link + feed summary + the
        learner's prediction only. Returns false when the link is unusable. */
    static boolean start(KeyValueStore store, FeedCuration.Item item, String prediction, long nowMs) {
        if (store == null || item == null || item.link.isEmpty()) return false;
        try {
            JSONObject o = new JSONObject()
                    .put("link", item.link).put("title", item.title)
                    .put("source", item.source).put("summary", clip(item.summary, 500))
                    .put("competency", item.tags.isEmpty() ? "general" : item.tags.get(0))
                    .put("prediction", clip(nz(prediction).trim(), 500))
                    .put("startedMs", nowMs).put("awaitingExtraction", false);
            store.put(KEY_PENDING, o.toString());
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    static JSONObject pending(KeyValueStore store) {
        if (store == null) return null;
        try {
            String raw = store.get(KEY_PENDING, "");
            if (raw == null || raw.trim().isEmpty()) return null;
            JSONObject o = new JSONObject(raw);
            return str(o, "link").isEmpty() ? null : o;
        } catch (Exception e) {
            return null;
        }
    }

    /** Called when the learner returns from the article viewer: extraction is now due. */
    static void markReturned(KeyValueStore store, String link) {
        JSONObject o = pending(store);
        if (o == null || !FeedCuration.canonicalLink(str(o, "link"))
                .equals(FeedCuration.canonicalLink(nz(link)))) return;
        try {
            o.put("awaitingExtraction", true);
            store.put(KEY_PENDING, o.toString());
        } catch (Exception ignored) { /* pending stays; extraction still reachable */ }
    }

    /** Paywalled / unreadable / not worth it: clears the mission, records only a
        neutral "skipped" state. No penalty, no evidence, no streak damage — by design. */
    static void skip(KeyValueStore store, String link) {
        if (store == null) return;
        JSONObject o = pending(store);
        if (o != null && FeedCuration.canonicalLink(str(o, "link"))
                .equals(FeedCuration.canonicalLink(nz(link)))) {
            store.put(KEY_PENDING, "");
        }
        setState(store, link, "skipped", true);
    }

    // ---- rubric (deterministic, on the learner's own words) -----------------------------

    static final class Rubric {
        final int principle, condition, application; // 0..2 each
        final List<String> notes;
        Rubric(int p, int c, int a, List<String> notes) {
            principle = p; condition = c; application = a; this.notes = notes;
        }
        int total() { return principle + condition + application; }
        String line() {
            return "Extraction rubric " + total() + "/6 — principle " + principle
                    + "/2 · condition " + condition + "/2 · application " + application + "/2";
        }
    }

    /**
     * Scores the extraction/application text mechanically: a named principle (length +
     * causal/mechanism words), a condition or limit (when/if/because/unless…), and a
     * concrete application (match/scenario reference + action words). It judges the
     * shape of the learner's reasoning, never whether the article "was understood" —
     * the app did not read the article either.
     */
    static Rubric rubric(String extraction, String application) {
        String ex = nz(extraction).trim(), ap = nz(application).trim();
        List<String> notes = new ArrayList<>();
        int principle = 0;
        if (ex.length() >= 40) principle++;
        if (containsAny(ex, "because", "so that", "creates", "forces", "allows", "prevents",
                "principle", "means", "works by")) principle++;
        if (principle < 2) notes.add("Name the mechanism: what does it create, force, or prevent — and why?");
        int condition = 0;
        String both = ex + " " + ap;
        if (containsAny(both, "when", "if ", "unless", "only", "against", "depends")) condition++;
        if (containsAny(both, "breaks", "fails", "risk", "trade-off", "tradeoff", "but ", "however")) condition++;
        if (condition < 2) notes.add("Add the condition: when does it work, and when does it break?");
        int applicationScore = 0;
        if (ap.length() >= 40) applicationScore++;
        if (containsAny(ap, "match", "moment", "scenario", "minute", "opponent", "watch",
                "session", "training", "next time", "i would", "we would")) applicationScore++;
        if (applicationScore < 2) notes.add("Apply it to one concrete match moment or session decision.");
        return new Rubric(principle, condition, applicationScore, notes);
    }

    private static boolean containsAny(String text, String... needles) {
        String hay = nz(text).toLowerCase(Locale.ROOT);
        for (String n : needles) if (hay.contains(n)) return true;
        return false;
    }

    /** Coach K challenge prompt built from the learner's own words + feed metadata only.
        The article body is not included (the app never had it). */
    static String coachKPrompt(JSONObject mission, String extraction, String application) {
        String title = mission == null ? "" : str(mission, "title");
        String competency = mission == null ? "general" : str(mission, "competency");
        return "Challenge my article extraction. Article: \"" + title + "\" (competency: "
                + competency + "). I have not given you the article text — judge only my reasoning.\n"
                + "My prediction was: " + (mission == null ? "" : str(mission, "prediction")) + "\n"
                + "The principle in my words: " + nz(extraction).trim() + "\n"
                + "How I would apply it: " + nz(application).trim() + "\n"
                + "Ask me one hard question that tests whether I really understand the principle, "
                + "then tell me what evidence in a match would prove my application wrong.";
    }

    // ---- completing + evidence -----------------------------------------------------------

    /**
     * Files evidence under the mapped competency and clears the pending mission.
     * Credit line is explicit: extraction/application, not article mastery.
     * Returns the filed evidence object, or null when there is no pending mission or
     * the learner wrote nothing (empty extraction files nothing).
     */
    static JSONObject complete(KeyValueStore store, String extraction, String application, long nowMs) {
        JSONObject mission = pending(store);
        if (mission == null || nz(extraction).trim().isEmpty()) return null;
        Rubric rubric = rubric(extraction, application);
        try {
            JSONObject evidence = new JSONObject()
                    .put("link", str(mission, "link")).put("title", str(mission, "title"))
                    .put("source", str(mission, "source"))
                    .put("summary", str(mission, "summary"))
                    .put("competency", str(mission, "competency"))
                    .put("prediction", str(mission, "prediction"))
                    .put("extraction", clip(extraction.trim(), 1000))
                    .put("application", clip(nz(application).trim(), 1000))
                    .put("rubricTotal", rubric.total())
                    .put("credit", "Extraction + application — not article mastery")
                    .put("filedMs", nowMs)
                    .put("resurfaceMs", nowMs + RESURFACE_FIRST_MS)
                    .put("resurfaced", 0);
            JSONArray all = evidenceAll(store);
            all.put(evidence);
            while (all.length() > MAX_EVIDENCE) all.remove(0);
            store.put(KEY_EVIDENCE, all.toString());
            store.put(KEY_PENDING, "");
            setState(store, str(mission, "link"), "read", true);
            return evidence;
        } catch (Exception e) {
            return null;
        }
    }

    static JSONArray evidenceAll(KeyValueStore store) {
        if (store == null) return new JSONArray();
        try {
            String raw = store.get(KEY_EVIDENCE, "[]");
            return new JSONArray(raw == null || raw.trim().isEmpty() ? "[]" : raw);
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    static int completedCount(KeyValueStore store) { return evidenceAll(store).length(); }

    static List<JSONObject> evidenceForCompetency(KeyValueStore store, String competency) {
        List<JSONObject> out = new ArrayList<>();
        JSONArray all = evidenceAll(store);
        for (int i = 0; i < all.length(); i++) {
            JSONObject o = all.optJSONObject(i);
            if (o != null && nz(competency).equals(str(o, "competency"))) out.add(o);
        }
        return out;
    }

    // ---- spaced resurface ------------------------------------------------------------------

    /** Evidence whose resurface prompt is due (first at +3d, then +7d after that).
        Prompt only — answering is the learner re-stating the principle from memory. */
    static List<JSONObject> dueResurfaces(KeyValueStore store, long nowMs) {
        List<JSONObject> out = new ArrayList<>();
        JSONArray all = evidenceAll(store);
        for (int i = 0; i < all.length(); i++) {
            JSONObject o = all.optJSONObject(i);
            if (o == null) continue;
            long due = o.optLong("resurfaceMs", 0);
            if (due > 0 && due <= nowMs && o.optInt("resurfaced", 0) < 2) out.add(o);
        }
        return out;
    }

    /** Records a resurface answer: first answer schedules +7d, second closes the loop. */
    static boolean answerResurface(KeyValueStore store, String link, String recall, long nowMs) {
        if (store == null || nz(recall).trim().isEmpty()) return false;
        JSONArray all = evidenceAll(store);
        boolean changed = false;
        for (int i = 0; i < all.length(); i++) {
            JSONObject o = all.optJSONObject(i);
            if (o == null) continue;
            if (!FeedCuration.canonicalLink(str(o, "link"))
                    .equals(FeedCuration.canonicalLink(nz(link)))) continue;
            try {
                int n = o.optInt("resurfaced", 0) + 1;
                o.put("resurfaced", n)
                 .put("recall" + n, clip(recall.trim(), 500))
                 .put("resurfaceMs", n >= 2 ? 0 : nowMs + RESURFACE_SECOND_MS);
                changed = true;
            } catch (Exception ignored) { /* leave evidence untouched */ }
        }
        if (changed) store.put(KEY_EVIDENCE, all.toString());
        return changed;
    }

    // ---- read / saved state ------------------------------------------------------------------

    /** state: "read" | "saved" | "skipped". Saved is the reading room; read/skipped are
        history. Toggling saved off keeps read. */
    static void setState(KeyValueStore store, String link, String state, boolean on) {
        if (store == null || nz(link).isEmpty() || nz(state).isEmpty()) return;
        try {
            JSONObject all = stateAll(store);
            String key = FeedCuration.canonicalLink(link);
            JSONObject entry = all.optJSONObject(key);
            if (entry == null) entry = new JSONObject().put("link", link);
            entry.put(state, on).put("updatedMs", System.currentTimeMillis());
            all.put(key, entry);
            store.put(KEY_STATE, all.toString());
        } catch (Exception ignored) { /* state is a convenience, never a crash */ }
    }

    static boolean hasState(KeyValueStore store, String link, String state) {
        JSONObject entry = stateAll(store).optJSONObject(FeedCuration.canonicalLink(nz(link)));
        return entry != null && entry.optBoolean(state, false);
    }

    /** Saved links (reading room), most recently touched first. */
    static List<String> savedLinks(KeyValueStore store) {
        JSONObject all = stateAll(store);
        List<JSONObject> entries = new ArrayList<>();
        java.util.Iterator<String> keys = all.keys();
        while (keys.hasNext()) {
            JSONObject e = all.optJSONObject(keys.next());
            if (e != null && e.optBoolean("saved", false) && !str(e, "link").isEmpty()) entries.add(e);
        }
        Collections.sort(entries, (x, y) ->
                Long.compare(y.optLong("updatedMs", 0), x.optLong("updatedMs", 0)));
        List<String> out = new ArrayList<>();
        for (JSONObject e : entries) out.add(str(e, "link"));
        return out;
    }

    private static JSONObject stateAll(KeyValueStore store) {
        if (store == null) return new JSONObject();
        try {
            String raw = store.get(KEY_STATE, "{}");
            return new JSONObject(raw == null || raw.trim().isEmpty() ? "{}" : raw);
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    // ---- helpers ------------------------------------------------------------------------------

    private static String nz(String s) { return s == null ? "" : s; }

    private static String clip(String s, int max) {
        String v = nz(s);
        return v.length() <= max ? v : v.substring(0, max);
    }

    /** JSON-null-safe string read (optString returns literal "null" on Android). */
    static String str(JSONObject o, String key) {
        if (o == null || !o.has(key) || o.isNull(key)) return "";
        String v = o.optString(key, "");
        return v == null ? "" : v;
    }
}
