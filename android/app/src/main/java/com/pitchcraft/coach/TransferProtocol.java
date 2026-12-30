package com.pitchcraft.coach;

/* Transfer protocol (top-5 item 2, 5 Dec 2026; spec ENHANCEMENTS-2026-12-05.md P0-2 /
   depth.md P0-3). A formal protocol, separate from practice: per principle, a bank of
   unseen items sharing the principle tag but a different match/formation/game state,
   drawn from matches OUTSIDE the canonical 12 (see CanonicalLibrary; an item whose match
   is canonical is refused at load). Rules, enforced here, not by convention:
   (a) first attempt only counts - no feedback before answering, no re-attempt of the same
   item; a later attempt on the same item is stored nowhere and changes nothing;
   (b) the learner answers the same 4 reasoning checks (cue / cost / what-would-change-it /
   opponent response); (c) the result is stored per principle, not per lesson; (d) a
   principle counts as TRANSFERRED only after 2 first-attempt passes on 2 different unseen
   items. The 6 principles are the tags on the 6 Decision Trainer scenarios (see
   decision_scenarios.json "principle"); the bank ships 2 items per principle.
   Scoring is deterministic for now: pass = strong option chosen AND all 4 reasoning checks
   answered with a keyword from the item's lists. That is the protocol-level score, not a
   validated judgement - the grounded judge (PR #17) refines it and plugs in through
   {@link Scorer}: set a judge scorer with {@link #setScorer(Scorer)} and the protocol
   stores the judge's verdicts the same way. The judge must never pass an item the
   deterministic checks failed; the default scorer is the floor. Storage is additive key
   "transfer.v1" and follows the DecisionEngine pattern (last 200 attempts kept). */

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class TransferProtocol {
    static final String ASSET_NAME = "transfer_bank.json";
    /** Principle tags, keyed by scenario / lesson / transfer-item id (assets/transfer_principle_tags.json).
     * The tags live in their own asset so decision_scenarios.json and the lesson files are never
     * edited to carry them; the values are copied verbatim from decision_scenarios.json
     * ("principle" fields and scenario "sources" lesson ids) and transfer_bank.json. */
    static final String TAGS_ASSET_NAME = "transfer_principle_tags.json";
    static final String KEY = "transfer.v1";
    /** First-attempt passes on distinct items needed for a principle to count as transferred. */
    static final int PASSES_TO_TRANSFER = 2;
    /** A reasoning answer shorter than this is not an answer (a word, not a reason). */
    static final int MIN_REASONING_CHARS = 3;

    static final class Option {
        String id = "";
        String text = "";
        String verdict = "";
        String why = "";
        String cost = "";
    }

    static final class FreezeEvent {
        String eventId = "";
        int minute;
        String type = "";
        String player = "";
        String team = "";
    }

    static final class GroundTruth {
        String eventId = "";
        int minute = -1;
        String type = "";
        String player = "";
        String team = "";
        String description = "";
    }

    static final class Item {
        String id = "";
        String principle = "";
        String siblingOf = "";
        long matchId;
        String matchLabel = "";
        int minute;
        String home = "", away = "";
        int homeScore = -1, awayScore = -1;
        String freezeText = "";
        final List<FreezeEvent> freezeEvents = new ArrayList<>();
        String question = "";
        final List<Option> options = new ArrayList<>();
        /** Keywords per reasoning check, matched case-insensitively as substrings. */
        final Map<String, List<String>> checks = new HashMap<>();
        GroundTruth groundTruth = new GroundTruth();
        String validation = "";
        String judgment = "";
    }

    /** One principle's standing, computed from first attempts only. */
    static final class PrincipleStatus {
        String principle = "";
        int firstAttempts;
        int passes;
        final List<String> passedItemIds = new ArrayList<>();
        boolean transferred;

        JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("principle", principle);
                o.put("firstAttempts", firstAttempts);
                o.put("passes", passes);
                JSONArray ids = new JSONArray();
                for (String id : passedItemIds) ids.put(id);
                o.put("passedItemIds", ids);
                o.put("transferred", transferred);
            } catch (JSONException e) {
                // Cannot happen: fresh in-memory object, plain values only.
                // Same wrap as DecisionEngine.obj — keep the checked
                // exception out of callers (android.jar's JSONException is
                // checked; the reference jar's is not, which is why this
                // only failed in CI).
                throw new IllegalStateException(e);
            }
            return o;
        }
    }

    /** The deterministic score for one attempt: option verdict + the 4 reasoning checks. */
    static final class Score {
        boolean passed;
        String optionVerdict = "";
        boolean cue, cost, change, response;
    }

    /** Judge plug-in point (PR #17 owns the judge). The default is the deterministic scorer
     * below; a judge scorer replaces it and its verdicts are stored the same way. A judge
     * scorer must never pass an item the deterministic checks failed. */
    interface Scorer {
        Score score(Item item, String optionId, String cue, String cost, String change, String response);
    }

    private static Scorer scorer = new DeterministicScorer();

    static synchronized void setScorer(Scorer s) {
        if (s != null) scorer = s;
    }

    static synchronized void resetScorerForTests() {
        scorer = new DeterministicScorer();
    }

    /** Deterministic scoring: strong option + all 4 checks keyword-matched. */
    static final class DeterministicScorer implements Scorer {
        @Override
        public Score score(Item item, String optionId, String cue, String cost,
                           String change, String response) {
            Score s = new Score();
            if (item == null) return s;
            for (Option o : item.options) {
                if (o.id.equals(optionId)) s.optionVerdict = o.verdict;
            }
            s.cue = checkMatches(item, "cue", cue);
            s.cost = checkMatches(item, "cost", cost);
            s.change = checkMatches(item, "change", change);
            s.response = checkMatches(item, "response", response);
            s.passed = "strong".equals(s.optionVerdict) && s.cue && s.cost && s.change && s.response;
            return s;
        }

        private static boolean checkMatches(Item item, String check, String answer) {
            if (answer == null || answer.trim().length() < MIN_REASONING_CHARS) return false;
            List<String> keywords = item.checks.get(check);
            if (keywords == null || keywords.isEmpty()) return false;
            String text = answer.toLowerCase(java.util.Locale.ROOT);
            for (String k : keywords) {
                if (k != null && !k.isEmpty() && text.contains(k.toLowerCase(java.util.Locale.ROOT))) return true;
            }
            return false;
        }
    }

    enum State { NOT_LOADED, MISSING_ASSET, INVALID_ASSET, EMPTY, READY }

    private static final List<Item> ALL = new ArrayList<>();
    private static boolean assetsTried;
    private static State state = State.NOT_LOADED;

    // ---- Principle tags (assets/transfer_principle_tags.json) ----
    private static final Map<String, String> SCENARIO_TAGS = new HashMap<>();
    private static final Map<String, List<String>> LESSON_TAGS = new HashMap<>();
    private static final Map<String, String> ITEM_TAGS = new HashMap<>();
    private static boolean tagsTried;
    private static State tagsState = State.NOT_LOADED;

    /** Read a string field, treating JSON null as "": Android's JSONObject.optString coerces
     * JSONObject.NULL to the literal string "null", while the reference org.json jar returns
     * the fallback — isNull agrees on both runtimes (same guard as LearnHubText.str). */
    private static String tagStr(JSONObject o, String key) {
        if (o == null || o.isNull(key)) return "";
        return o.optString(key, "");
    }

    /** The tags file's state: NOT_LOADED until ensureTagsLoaded/loadTags runs. */
    static synchronized State tagsState() {
        return tagsState;
    }

    /** Load the tags asset once per process, mirroring {@link #ensureLoaded}. A missing or
     * invalid tags file leaves the protocol usable (the bank still loads) but lesson and
     * scenario lookups answer empty — a lesson with no tagged principle simply offers no
     * protocol check, never a guessed one. */
    static synchronized void ensureTagsLoaded(android.content.Context context) {
        if (tagsTried) return;
        tagsTried = true;
        try (java.io.InputStream in = context.getAssets().open(TAGS_ASSET_NAME)) {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            loadTags(new JSONObject(out.toString("UTF-8")));
        } catch (java.io.FileNotFoundException e) {
            tagsState = State.MISSING_ASSET;
        } catch (Exception e) {
            SCENARIO_TAGS.clear();
            LESSON_TAGS.clear();
            ITEM_TAGS.clear();
            tagsState = State.INVALID_ASSET;
        }
    }

    /** Parse the tags file. A tag is kept only when both its key and its principle are
     * non-empty; a malformed entry is skipped, never repaired. Unknown JSON nulls read as "".
     * An empty file (schemaVersion != 1, or no usable tag at all) is INVALID_ASSET when the
     * file itself is malformed and EMPTY when it parses but tags nothing. */
    static synchronized void loadTags(JSONObject file) {
        SCENARIO_TAGS.clear();
        LESSON_TAGS.clear();
        ITEM_TAGS.clear();
        if (file == null || file.optInt("schemaVersion", 0) != 1) { tagsState = State.INVALID_ASSET; return; }
        JSONObject scenarios = file.optJSONObject("scenarios");
        if (scenarios != null) {
            java.util.Iterator<String> keys = scenarios.keys();
            while (keys.hasNext()) {
                String id = keys.next();
                String principle = tagStr(scenarios, id);
                if (!id.isEmpty() && !principle.isEmpty()) SCENARIO_TAGS.put(id, principle);
            }
        }
        JSONObject lessons = file.optJSONObject("lessons");
        if (lessons != null) {
            java.util.Iterator<String> keys = lessons.keys();
            while (keys.hasNext()) {
                String id = keys.next();
                JSONArray arr = lessons.optJSONArray(id);
                List<String> principles = new ArrayList<>();
                if (arr != null) {
                    for (int i = 0; i < arr.length(); i++) {
                        if (arr.isNull(i)) continue;
                        String p = arr.optString(i, "");
                        if (!p.isEmpty() && !principles.contains(p)) principles.add(p);
                    }
                }
                if (!id.isEmpty() && !principles.isEmpty()) LESSON_TAGS.put(id, principles);
            }
        }
        JSONObject items = file.optJSONObject("transferItems");
        if (items != null) {
            java.util.Iterator<String> keys = items.keys();
            while (keys.hasNext()) {
                String id = keys.next();
                String principle = tagStr(items, id);
                if (!id.isEmpty() && !principle.isEmpty()) ITEM_TAGS.put(id, principle);
            }
        }
        tagsState = (SCENARIO_TAGS.isEmpty() && LESSON_TAGS.isEmpty() && ITEM_TAGS.isEmpty())
                ? State.EMPTY : State.READY;
    }

    /** A scenario's principle from the tags file, or "" when the scenario is untagged. */
    static synchronized String principleForScenario(String scenarioId) {
        if (scenarioId == null) return "";
        String p = SCENARIO_TAGS.get(scenarioId);
        return p == null ? "" : p;
    }

    /** A lesson's tagged principles, in file order. Never null; empty when the lesson is
     * untagged (no protocol check is offered for it). */
    static synchronized List<String> principlesForLesson(String lessonId) {
        if (lessonId == null) return Collections.emptyList();
        List<String> p = LESSON_TAGS.get(lessonId);
        return p == null ? Collections.emptyList() : Collections.unmodifiableList(new ArrayList<>(p));
    }

    /** A lesson's first tagged principle, or "" when the lesson is untagged. */
    static synchronized String principleForLesson(String lessonId) {
        List<String> p = principlesForLesson(lessonId);
        return p.isEmpty() ? "" : p.get(0);
    }

    /** A transfer item's principle from the tags file, or the item's own bank principle when
     * the tags file has no entry for it (the bank is the authority; the tags file only
     * mirrors it). "" when neither knows the item. */
    static synchronized String principleForItem(String itemId) {
        if (itemId == null) return "";
        String p = ITEM_TAGS.get(itemId);
        if (p != null) return p;
        Item item = byId(itemId);
        return item == null ? "" : item.principle;
    }

    /** The next transfer item for a lesson: the first unattempted unseen item for the
     * lesson's first tagged principle, or null when the lesson is untagged or its bank is
     * exhausted. The item is always a different match from the lesson's training material
     * (the bank refuses canonical matches at load). */
    synchronized Item nextItemForLesson(String lessonId) {
        String principle = principleForLesson(lessonId);
        return principle.isEmpty() ? null : nextItem(principle);
    }

    /** A lesson's transfer standing: its first tagged principle's standing, or an empty
     * (never transferred) status when the lesson is untagged. Never null. */
    synchronized PrincipleStatus transferStatusForLesson(String lessonId) {
        return principleStatus(principleForLesson(lessonId));
    }

    /** Test-only reset: clears the loaded tags so a test can load a fixture afresh. */
    static synchronized void resetTagsForTests() {
        SCENARIO_TAGS.clear();
        LESSON_TAGS.clear();
        ITEM_TAGS.clear();
        tagsTried = false;
        tagsState = State.NOT_LOADED;
    }

    private final KeyValueStore store;
    private JSONArray attempts = new JSONArray();

    TransferProtocol(KeyValueStore store) {
        this.store = store;
        loadAttempts();
    }

    static synchronized State state() {
        return state;
    }

    static synchronized void ensureLoaded(android.content.Context context) {
        if (assetsTried) return;
        assetsTried = true;
        try (java.io.InputStream in = context.getAssets().open(ASSET_NAME)) {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            load(new JSONObject(out.toString("UTF-8")));
        } catch (java.io.FileNotFoundException e) {
            state = State.MISSING_ASSET;
        } catch (Exception e) {
            ALL.clear();
            state = State.INVALID_ASSET;
        }
    }

    /** Parse the bundled bank. An item is refused when it has no id, no principle, no
     * options, or its match is one of the canonical 12 (the training set must never be a
     * transfer test). Refused items are skipped, never repaired. */
    static synchronized void load(JSONObject file) {
        ALL.clear();
        if (file == null || file.optInt("schemaVersion", 0) != 1) { state = State.INVALID_ASSET; return; }
        JSONArray array = file.optJSONArray("items");
        if (array == null) { state = State.INVALID_ASSET; return; }
        for (int i = 0; i < array.length(); i++) {
            JSONObject o = array.optJSONObject(i);
            if (o == null) continue;
            Item item = new Item();
            item.id = o.optString("id", "");
            item.principle = o.optString("principle", "");
            if (item.id.isEmpty() || item.principle.isEmpty()) continue;
            item.matchId = o.optLong("matchId", 0);
            if (item.matchId != 0 && CanonicalLibrary.isCanonical(item.matchId)) continue;
            item.siblingOf = o.optString("siblingOf", "");
            item.matchLabel = o.optString("matchLabel", "");
            item.minute = o.optInt("minute", 0);
            item.home = o.optString("home", "");
            item.away = o.optString("away", "");
            item.homeScore = o.optInt("homeScore", -1);
            item.awayScore = o.optInt("awayScore", -1);
            item.freezeText = o.optString("freezeText", "");
            JSONObject freeze = o.optJSONObject("freeze");
            if (freeze != null) {
                if (item.freezeText.isEmpty()) item.freezeText = freeze.optString("text", "");
                JSONArray events = freeze.optJSONArray("events");
                if (events != null) {
                    for (int j = 0; j < events.length(); j++) {
                        JSONObject fe = events.optJSONObject(j);
                        if (fe == null) continue;
                        FreezeEvent f = new FreezeEvent();
                        f.eventId = fe.optString("eventId", "");
                        if (f.eventId.isEmpty()) continue;
                        f.minute = fe.optInt("minute", 0);
                        f.type = fe.optString("type", "");
                        f.player = fe.optString("player", "");
                        f.team = fe.optString("team", "");
                        item.freezeEvents.add(f);
                    }
                }
            }
            item.question = o.optString("question", "");
            JSONArray options = o.optJSONArray("options");
            if (options != null) {
                for (int j = 0; j < options.length(); j++) {
                    JSONObject oo = options.optJSONObject(j);
                    if (oo == null) continue;
                    Option opt = new Option();
                    opt.id = oo.optString("id", "");
                    if (opt.id.isEmpty()) continue;
                    opt.text = oo.optString("text", "");
                    opt.verdict = oo.optString("verdict", "");
                    opt.why = oo.optString("why", "");
                    opt.cost = oo.optString("cost", "");
                    item.options.add(opt);
                }
            }
            if (item.options.isEmpty()) continue;
            JSONObject checks = o.optJSONObject("checks");
            if (checks != null) {
                for (String key : new String[]{"cue", "cost", "change", "response"}) {
                    JSONArray arr = checks.optJSONArray(key);
                    List<String> list = new ArrayList<>();
                    if (arr != null) {
                        for (int j = 0; j < arr.length(); j++) {
                            String k = arr.optString(j, "");
                            if (!k.isEmpty()) list.add(k);
                        }
                    }
                    item.checks.put(key, list);
                }
            }
            JSONObject gt = o.optJSONObject("groundTruth");
            if (gt != null) {
                item.groundTruth.eventId = gt.optString("eventId", "");
                item.groundTruth.minute = gt.optInt("minute", -1);
                item.groundTruth.type = gt.optString("type", "");
                item.groundTruth.player = gt.optString("player", "");
                item.groundTruth.team = gt.optString("team", "");
                item.groundTruth.description = gt.optString("description", "");
            }
            item.validation = o.optString("validation", "");
            item.judgment = o.optString("judgment", "");
            ALL.add(item);
        }
        state = ALL.isEmpty() ? State.EMPTY : State.READY;
    }

    /** All items, in file order. Never null. */
    static synchronized List<Item> all() {
        return Collections.unmodifiableList(new ArrayList<>(ALL));
    }

    static synchronized Item byId(String id) {
        if (id == null) return null;
        for (Item item : ALL) if (item.id.equals(id)) return item;
        return null;
    }

    /** Unattempted items for a principle, in file order. Never null. */
    synchronized List<Item> unattemptedFor(String principle) {
        List<Item> out = new ArrayList<>();
        for (Item item : all()) {
            if (principle != null && principle.equals(item.principle) && last(item.id) == null) out.add(item);
        }
        return out;
    }

    /** The next transfer item for a principle: the first unattempted one, or null when the
     * principle's bank is exhausted (the learner has attempted every item). */
    synchronized Item nextItem(String principle) {
        List<Item> open = unattemptedFor(principle);
        return open.isEmpty() ? null : open.get(0);
    }

    /** The most recently attempted item for a principle, or null when none was attempted.
     * The review case: when the bank is exhausted there is no next item, but the learner
     * can still see what their first attempt on the last item was. */
    synchronized Item lastAttemptedFor(String principle) {
        for (int i = attempts.length() - 1; i >= 0; i--) {
            JSONObject a = attempts.optJSONObject(i);
            if (a == null || principle == null || !principle.equals(a.optString("principle"))) continue;
            Item item = byId(a.optString("itemId"));
            if (item != null) return item;
        }
        return null;
    }

    private void loadAttempts() {
        try {
            JSONObject s = new JSONObject(store.get(KEY, "{}"));
            JSONArray a = s.optJSONArray("attempts");
            attempts = a == null ? new JSONArray() : a;
        } catch (JSONException e) {
            attempts = new JSONArray();
        }
    }

    private void saveAttempts() {
        JSONArray keep = new JSONArray();
        int from = Math.max(0, attempts.length() - 200);
        for (int i = from; i < attempts.length(); i++) keep.put(attempts.optJSONObject(i));
        attempts = keep;
        store.put(KEY, DecisionEngine.obj("attempts", attempts).toString());
    }

    /** The stored first attempt for an item, or null when it was never attempted. */
    synchronized JSONObject last(String itemId) {
        for (int i = attempts.length() - 1; i >= 0; i--) {
            JSONObject a = attempts.optJSONObject(i);
            if (a != null && itemId.equals(a.optString("itemId"))) return a;
        }
        return null;
    }

    /** True when the item has never been attempted: this attempt would be the first. */
    synchronized boolean isFirstAttempt(String itemId) {
        return last(itemId) == null;
    }

    /**
     * Records a transfer attempt. First attempt only: when the item was already attempted,
     * the stored attempt is returned unchanged with counted=false and nothing is written -
     * a re-attempt can never overwrite the first attempt, and re-attempting after reading
     * feedback cannot raise the principle's standing. Returns {attempt, score, counted,
     * principleStatus}. Throws IllegalArgumentException for an unknown item or option.
     */
    synchronized JSONObject record(String itemId, String optionId, String cue, String cost,
                                   String change, String response, long now) {
        Item item = byId(itemId);
        if (item == null) throw new IllegalArgumentException("Unknown transfer item");
        boolean knownOption = false;
        for (Option o : item.options) if (o.id.equals(optionId)) knownOption = true;
        if (!knownOption) throw new IllegalArgumentException("Unknown option");
        JSONObject existing = last(itemId);
        if (existing != null) {
            return DecisionEngine.obj("attempt", existing, "score", scoreJson(existing),
                    "counted", false, "principleStatus", principleStatus(item.principle).toJson());
        }
        Score score;
        synchronized (TransferProtocol.class) {
            score = scorer.score(item, optionId, cue, cost, change, response);
        }
        JSONObject attempt = DecisionEngine.obj(
                "id", "tr-" + now, "itemId", itemId, "principle", item.principle,
                "optionId", optionId, "verdict", score.optionVerdict,
                "cue", score.cue, "cost", score.cost, "change", score.change,
                "response", score.response, "passed", score.passed,
                "first", true, "at", now);
        attempts.put(attempt);
        saveAttempts();
        return DecisionEngine.obj("attempt", attempt, "score", scoreJson(attempt),
                "counted", true, "principleStatus", principleStatus(item.principle).toJson());
    }

    private static JSONObject scoreJson(JSONObject attempt) {
        return DecisionEngine.obj("passed", attempt.optBoolean("passed"),
                "verdict", attempt.optString("verdict"),
                "cue", attempt.optBoolean("cue"), "cost", attempt.optBoolean("cost"),
                "change", attempt.optBoolean("change"), "response", attempt.optBoolean("response"));
    }

    /** A principle's standing from first attempts only. Never null. */
    synchronized PrincipleStatus principleStatus(String principle) {
        PrincipleStatus st = new PrincipleStatus();
        st.principle = principle == null ? "" : principle;
        Set<String> passedIds = new HashSet<>();
        for (int i = 0; i < attempts.length(); i++) {
            JSONObject a = attempts.optJSONObject(i);
            if (a == null || !st.principle.equals(a.optString("principle"))) continue;
            st.firstAttempts++;
            if (a.optBoolean("passed")) {
                st.passes++;
                passedIds.add(a.optString("itemId"));
            }
        }
        st.passedItemIds.addAll(passedIds);
        Collections.sort(st.passedItemIds);
        st.transferred = passedIds.size() >= PASSES_TO_TRANSFER;
        return st;
    }

    /** Principles that have transferred, sorted. Never null. */
    synchronized List<String> transferredPrinciples() {
        Set<String> principles = new HashSet<>();
        for (int i = 0; i < attempts.length(); i++) {
            JSONObject a = attempts.optJSONObject(i);
            if (a != null) principles.add(a.optString("principle"));
        }
        List<String> out = new ArrayList<>();
        for (String p : principles) {
            if (!p.isEmpty() && principleStatus(p).transferred) out.add(p);
        }
        Collections.sort(out);
        return out;
    }

    /** Test-only reset: clears the loaded bank so a test can load a fixture afresh. */
    static synchronized void resetForTests() {
        ALL.clear();
        assetsTried = false;
        state = State.NOT_LOADED;
    }
}
