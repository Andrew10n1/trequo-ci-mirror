package com.pitchcraft.coach;

/* Study resources reader and learner log (Nov 26 2026, Instinct). IMPLEMENTED, NOT COMPILED OR RUN.
   Contract: docs/visual-content-schema.md section 5; file assets/study-resources.json (hand-copied from content/study-resources.json).
   A missing or invalid file is reported through state()/stateLine() so a caller can show an explicit line; the panel itself adds nothing unless asked. A resource with readStatus other than "page-read" is labelled "Link only, not reviewed by Trequo"
   and its whatItIs is never shown. Only https URLs are kept. Progress goes to study.resources.log.v1 (device only, never sent to Coach K). */

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

final class StudyResources {
    static final String ASSET_NAME = "study-resources.json";
    // 4 Dec 2026: this log used to share the key "study.log.v1" with StudyLogStore,
    // which writes a different shape under the same key (an object {"v":1,"entries":[...]},
    // where this log writes an array [{resourceId, step, at, text}]). Whichever log was
    // written last made the other side's J11 refuse-to-save fire, so the other log could
    // not save at all. The resource log now has its own key; a log written under the
    // old shared key is moved here by shape on first use (migrateLegacyLog).
    static final String LOG_KEY = "study.resources.log.v1";
    static final String LEGACY_LOG_KEY = "study.log.v1";
    static final String NOT_REVIEWED_LABEL = "Link only, not reviewed by Trequo";
    static final int LOG_LIMIT = 300;
    static final int NOTE_LIMIT = 600;

    static final class Step {
        final String kind;   // study, explain, session, coach, review
        final String prompt;
        Step(String kind, String prompt) { this.kind = kind; this.prompt = prompt; }
    }

    static final class Resource {
        String id = "", title = "", publisher = "", url = "", language = "", access = "unverified";
        boolean pageRead;
        String readOn = "", readNote = "", whatItIs = "";
        List<String> tracks = new ArrayList<>(), lessons = new ArrayList<>(), specAreas = new ArrayList<>();
        List<Step> loop = new ArrayList<>();

        /** The status line shown under the title. */
        String statusLine() {
            if (!pageRead) return NOT_REVIEWED_LABEL;
            return "Read by Trequo" + (readOn.isEmpty() ? "" : " on " + readOn) + (readNote.isEmpty() ? "" : ": " + readNote);
        }
    }

    /** A specific qualified item inside a resource (an episode, an article, one session PDF). */
    static final class Item {
        String id = "", parentId = "", title = "", url = "", language = "", readNote = "", kind = "";
        boolean pageRead;

        String statusLine() {
            return pageRead ? "Read by Trequo: " + readNote : NOT_REVIEWED_LABEL;
        }
    }

    /** A lesson-specific task tied to one item. pairing says it is extra reading, not a source of the lesson's claims. */
    static final class LessonLink {
        String lessonId = "", resourceId = "", item = "", pairing = "", task = "";
    }

    private static final java.util.Map<String, Item> ITEMS = new java.util.LinkedHashMap<>();
    private static final java.util.Map<String, List<LessonLink>> LESSON_LINKS = new java.util.LinkedHashMap<>();

    /** Why the list is what it is. Callers can show an explicit line instead of failing invisibly. */
    enum State { NOT_LOADED, MISSING_ASSET, INVALID_ASSET, EMPTY, READY }

    private static final List<Resource> ALL = new ArrayList<>();
    private static boolean assetsTried;
    private static State state = State.NOT_LOADED;

    static synchronized State state() {
        return state;
    }

    /** One line for an unexpected state, or "" when READY. */
    static synchronized String stateLine() {
        switch (state) {
            case MISSING_ASSET: return "Study resources are not bundled in this build.";
            case INVALID_ASSET: return "Study resources could not be read.";
            case EMPTY: return "No study resources are listed yet.";
            default: return "";
        }
    }

    static synchronized void ensureLoaded(android.content.Context context) {
        if (assetsTried) return;
        assetsTried = true;
        // L5: try-with-resources closes the stream on a read error too — the old
        // in.close() inside the try leaked it (K10 class).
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

    static synchronized void load(JSONObject file) {
        ALL.clear();
        ITEMS.clear();
        LESSON_LINKS.clear();
        if (file == null || file.optInt("schemaVersion", 0) != 1) { state = State.INVALID_ASSET; return; }
        JSONArray array = file.optJSONArray("resources");
        if (array == null) { state = State.INVALID_ASSET; return; }
        for (int i = 0; i < array.length(); i++) {
            JSONObject o = array.optJSONObject(i);
            if (o == null) continue;
            Resource r = new Resource();
            r.id = o.optString("id", "");
            r.title = o.optString("title", "");
            r.url = o.optString("url", "");
            if (r.id.isEmpty() || r.title.isEmpty() || !r.url.startsWith("https://")) continue;
            r.publisher = o.optString("publisher", "");
            r.language = o.optString("language", "");
            String access = o.optString("access", "unverified");
            r.access = access.isEmpty() ? "unverified" : access;
            r.pageRead = "page-read".equals(o.optString("readStatus", "not-read"));
            if (r.pageRead) {
                r.readOn = o.optString("readOn", "");
                r.readNote = o.optString("readNote", "");
                r.whatItIs = o.optString("whatItIs", "");
            }
            JSONObject maps = o.optJSONObject("mapsTo");
            if (maps != null) {
                strings(maps.optJSONArray("tracks"), r.tracks);
                strings(maps.optJSONArray("lessons"), r.lessons);
                strings(maps.optJSONArray("specAreas"), r.specAreas);
            }
            JSONArray loop = o.optJSONArray("loop");
            if (loop != null) {
                for (int j = 0; j < loop.length(); j++) {
                    JSONObject s = loop.optJSONObject(j);
                    if (s == null) continue;
                    String kind = s.optString("kind", "");
                    String prompt = s.optString("prompt", "");
                    if (prompt.isEmpty() || !isKind(kind)) continue;
                    r.loop.add(new Step(kind, prompt));
                }
            }
            ALL.add(r);
        }
        JSONArray items = file.optJSONArray("items");
        if (items != null) {
            for (int i = 0; i < items.length(); i++) {
                JSONObject o = items.optJSONObject(i);
                if (o == null) continue;
                Item it = new Item();
                it.id = o.optString("id", "");
                it.url = o.optString("url", "");
                it.title = o.optString("title", "");
                if (it.id.isEmpty() || it.title.isEmpty() || !it.url.startsWith("https://")) continue;
                it.parentId = o.optString("parentId", "");
                it.language = o.optString("language", "");
                it.kind = o.optString("kind", "");
                it.pageRead = "page-read".equals(o.optString("readStatus", "not-read"));
                it.readNote = it.pageRead ? o.optString("readNote", "") : "";
                ITEMS.put(it.id, it);
            }
        }
        JSONObject links = file.optJSONObject("lessonLinks");
        if (links != null) {
            java.util.Iterator<String> keys = links.keys();
            while (keys.hasNext()) {
                String lessonId = keys.next();
                JSONArray arr = links.optJSONArray(lessonId);
                if (arr == null) continue;
                List<LessonLink> list = new ArrayList<>();
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    LessonLink l = new LessonLink();
                    l.lessonId = lessonId;
                    l.resourceId = o.optString("resourceId", "");
                    l.item = o.optString("item", "");
                    l.pairing = o.optString("pairing", "");
                    l.task = o.optString("task", "");
                    if (l.task.isEmpty() || (!ITEMS.containsKey(l.resourceId) && !hasResource(l.resourceId))) continue;
                    list.add(l);
                }
                if (!list.isEmpty()) LESSON_LINKS.put(lessonId, list);
            }
        }
        state = ALL.isEmpty() ? State.EMPTY : State.READY;
    }

    private static boolean hasResource(String id) {
        for (Resource r : ALL) if (r.id.equals(id)) return true;
        return false;
    }

    /** Lesson-specific tasks for one lesson, in file order. Never null. */
    static synchronized List<LessonLink> linksForLesson(String lessonId) {
        List<LessonLink> l = LESSON_LINKS.get(lessonId);
        return l == null ? new ArrayList<LessonLink>() : new ArrayList<>(l);
    }

    /** Title, url and status of the item or resource a link points to, as {title, url, status}; null when unknown. */
    static synchronized String[] target(String resourceId) {
        Item it = ITEMS.get(resourceId);
        if (it != null) return new String[]{it.title, it.url, it.statusLine()};
        for (Resource r : ALL) if (r.id.equals(resourceId)) return new String[]{r.title, r.url, r.statusLine()};
        return null;
    }

    static boolean isKind(String k) {
        return "study".equals(k) || "explain".equals(k) || "session".equals(k) || "coach".equals(k) || "review".equals(k);
    }

    private static void strings(JSONArray a, List<String> out) {
        if (a == null) return;
        for (int i = 0; i < a.length(); i++) {
            String s = a.optString(i, "");
            if (!s.isEmpty()) out.add(s);
        }
    }

    static synchronized List<Resource> all() {
        return Collections.unmodifiableList(new ArrayList<>(ALL));
    }

    /** Resources mapped to a track id (t1..t8). Resources with no mapping are not returned here. */
    static synchronized List<Resource> forTrack(String trackId) {
        List<Resource> out = new ArrayList<>();
        for (Resource r : ALL) if (r.tracks.contains(trackId)) out.add(r);
        return out;
    }

    /** Resources mapped to a lesson id. */
    static synchronized List<Resource> forLesson(String lessonId) {
        List<Resource> out = new ArrayList<>();
        for (Resource r : ALL) if (r.lessons.contains(lessonId)) out.add(r);
        return out;
    }

    /** Resources whose specAreas contain the given text, e.g. "13 Session Builder". */
    static synchronized List<Resource> forSpecArea(String area) {
        List<Resource> out = new ArrayList<>();
        for (Resource r : ALL) if (r.specAreas.contains(area)) out.add(r);
        return out;
    }

    // ---- learner log (device only) ----

    static final class LogEntry {
        String resourceId = "";
        int step;
        long at;
        String text = "";
    }

    static List<LogEntry> readLog(KeyValueStore store) {
        migrateLegacyLog(store);
        List<LogEntry> parsed = parseResourceArray(store.get(LOG_KEY, "[]"));
        // Unreadable log reads as empty and is never overwritten: logStep refuses
        // to save onto a corrupt value (J11), so the stored log stays recoverable.
        return parsed == null ? new ArrayList<LogEntry>() : parsed;
    }

    /**
     * The resource-log array shape [{resourceId, step, at, text}], or null when the
     * value is not a resource log at all: a study-log object, a corrupt value, or an
     * array holding anything that is not a resource-log entry. A blank value is a
     * genuinely empty log, not corruption. Callers treat null as "not ours" and
     * leave the stored value alone (J11).
     */
    static List<LogEntry> parseResourceArray(String raw) {
        if (raw == null || raw.trim().isEmpty()) return new ArrayList<>();
        try {
            JSONArray a = new JSONArray(raw);
            List<LogEntry> out = new ArrayList<>();
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                // Every real entry carries resourceId and step; anything else in the
                // array means this is not a resource log.
                if (o == null || (!o.has("resourceId") && !o.has("step"))) return null;
                LogEntry e = new LogEntry();
                e.resourceId = o.optString("resourceId", "");
                e.step = o.optInt("step", 0);
                e.at = o.optLong("at", 0L);
                e.text = o.optString("text", "");
                out.add(e);
            }
            return out;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * One-time move of a resource log written under the pre-split shared key
     * {@link #LEGACY_LOG_KEY} ("study.log.v1", also StudyLogStore.KEY) to {@link #LOG_KEY}.
     * Decided purely by shape, so neither log can lose data to the other:
     * <ul>
     *   <li>a JSON array of resource-log entries moves here (merged ahead of any
     *       entries already under the new key, newest LOG_LIMIT kept) and the old
     *       key is then cleared, freeing it for the study log;</li>
     *   <li>a study-log object ({"v":1,"entries":[...]}) is left untouched — it
     *       belongs to StudyLogStore, which keeps the old key;</li>
     *   <li>a corrupt value is left untouched (J11: never overwrite a blob that
     *       cannot be parsed), as is a corrupt value already under the new key.</li>
     * </ul>
     * Idempotent: once moved, the old key is blank and later calls do nothing.
     * Runs at the top of readLog/logStep and from StudyLogStore, so whichever log
     * the user touches first frees the shared key for the other.
     */
    static void migrateLegacyLog(KeyValueStore store) {
        try {
            String raw = store.get(LEGACY_LOG_KEY, "");
            if (raw == null || raw.trim().isEmpty()) return;
            List<LogEntry> legacy = parseResourceArray(raw);
            if (legacy == null) return; // study-log shape or corrupt: not ours
            String currentRaw = store.get(LOG_KEY, "");
            List<LogEntry> merged = new ArrayList<>(legacy);
            if (currentRaw != null && !currentRaw.trim().isEmpty()) {
                List<LogEntry> current = parseResourceArray(currentRaw);
                if (current == null) return; // new key corrupt: refuse, leave both alone
                merged.addAll(current);
            }
            if (merged.size() > LOG_LIMIT) {
                merged = new ArrayList<>(merged.subList(merged.size() - LOG_LIMIT, merged.size()));
            }
            store.put(LOG_KEY, toJson(merged));
            store.put(LEGACY_LOG_KEY, "");
        } catch (Exception ignored) {
            // Migration never breaks the log call that triggered it.
        }
    }

    private static String toJson(List<LogEntry> entries) throws org.json.JSONException {
        JSONArray a = new JSONArray();
        for (LogEntry e : entries) {
            JSONObject o = new JSONObject();
            o.put("resourceId", e.resourceId);
            o.put("step", e.step);
            o.put("at", e.at);
            o.put("text", e.text);
            a.put(o);
        }
        return a.toString();
    }

    /** Records a step as done with an optional note (clipped). Keeps the newest LOG_LIMIT entries. */
    static void logStep(KeyValueStore store, String resourceId, int step, String text, long now) {
        try {
            // A resource log stranded under the pre-split shared key moves to the
            // new key first, so this step appends to it instead of refusing (J11)
            // on a value that is a valid resource log in the wrong place.
            migrateLegacyLog(store);
            // J11: a stored value that was written but cannot be parsed is corrupt, not
            // empty — refuse the save and leave the blob untouched instead of wiping
            // the whole resource log with just this step (the F6 wipe class). A blank
            // value is a genuinely empty log and appends normally.
            String raw = store.get(LOG_KEY, "[]");
            JSONArray old;
            if (raw == null || raw.trim().isEmpty()) {
                old = new JSONArray();
            } else {
                try {
                    old = new JSONArray(raw);
                } catch (Exception e) {
                    android.util.Log.w("TrequoStudy", "Resource log step not saved: stored log is corrupt, keeping the blob untouched");
                    return;
                }
            }
            JSONObject o = new JSONObject();
            o.put("resourceId", resourceId);
            o.put("step", step);
            o.put("at", now);
            String t = text == null ? "" : text.trim();
            o.put("text", t.length() > NOTE_LIMIT ? t.substring(0, NOTE_LIMIT) : t);
            old.put(o);
            JSONArray kept = new JSONArray();
            int from = Math.max(0, old.length() - LOG_LIMIT);
            for (int i = from; i < old.length(); i++) kept.put(old.get(i));
            store.put(LOG_KEY, kept.toString());
        } catch (Exception ignored) {
            // nothing saved
        }
    }

    static boolean isDone(List<LogEntry> log, String resourceId, int step) {
        for (LogEntry e : log) if (e.step == step && e.resourceId.equals(resourceId)) return true;
        return false;
    }
}

