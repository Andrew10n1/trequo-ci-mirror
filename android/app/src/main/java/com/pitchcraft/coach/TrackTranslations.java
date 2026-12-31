package com.pitchcraft.coach;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Iterator;

/**
 * Two-way EN/DE track metadata, read from the {@code tracks} overlay in
 * translations/djugend.json (train80 merged t1-t6, 157/289 leaves; the
 * overlay shape is tracks{trackId:{primary,en,de}} with enBody/deBody
 * accepted as aliases, exactly as the german-track-meta1 fragment filed
 * it). Until this wiring landed the overlay shipped unread: the Learn
 * catalogue, journey, details, chapter headings and track panel all read
 * raw curriculum text, so a Deutsch reader got English track text under
 * German headings (t1-t8 English-primary) and an English reader German
 * track text (t9-t12 German-primary).
 *
 * <p>Rules mirror {@link LessonTranslations}: the view language's side
 * overlays the primary track text leaf by leaf; a missing or blank leaf,
 * a missing side, or a side whose translationStatus is "source"/"missing"
 * falls back to the primary text, so a track with no overlay yet
 * (t7-t12 today) renders exactly as before and the t7-t12 batch, when it
 * merges, needs no further wiring. String arrays overlay only when their
 * length matches the primary array, chapter names overlay by index with
 * lessonIds untouched, and the shared curriculum object is never mutated
 * (callers get a shallow copy; chapter objects are copied too).
 *
 * <p>Lesson stub titles overlay too: a track's {@code lessons[]} stubs
 * carry one name each (English on t1-t8, German on t9-t12), and the
 * catalogue rows, search tag, next-lesson line and journey stops all
 * read that stub, so a Deutsch reader got 338 English row titles and an
 * English reader 232 German ones even though both title sides ship in
 * this same asset (570/570). overlay() now replaces each stub name with
 * the view side's curated/reviewed title from {@code lessons{...}}
 * (LessonTranslations.curatedTitle), whether or not the track itself
 * has a metadata overlay entry; ids, prerequisites and every other
 * stub key stay primary, and the shared curriculum is never mutated.
 *
 * <p>{@code stage} is structural, not just copy: LearnModel.orderByStage
 * groups by the English stage names. The translated stage therefore
 * lands in {@code stageLabel} for display (catalogue stage head, cover
 * entry) while {@code stage} keeps the primary key, so grouping and
 * ordering can never move when the language changes.
 */
final class TrackTranslations {
    static final String FILE = "translations/djugend.json";

    private static final String[] TEXT_FIELDS = {"name", "phase", "purpose",
            "prerequisiteNote", "capstone", "revision", "evidenceBasis"};
    private static final String[] LIST_FIELDS = {"modules", "outcomes",
            "competencies", "masteryCriteria"};

    /** Parsed overlay root, loaded once per process; the asset is immutable per install. */
    private static volatile JSONObject cachedRoot;

    /** Test seam: a parsed translation root used instead of the asset file. Null in the app. */
    static JSONObject testRootOverride;

    private TrackTranslations() {
    }

    /** Track copy with the app language's metadata side overlaid. */
    static JSONObject forView(Context c, JSONObject track) {
        return overlay(track, root(c), viewOf(c));
    }

    /** Every track in the array overlaid for the app language, order unchanged. */
    static JSONArray forView(Context c, JSONArray tracks) {
        return overlayAll(tracks, root(c), viewOf(c));
    }

    private static String viewOf(Context c) {
        return c != null && AppLanguage.german(c)
                ? LessonTranslations.DE : LessonTranslations.EN;
    }

    private static JSONObject root(Context c) {
        JSONObject override = testRootOverride;
        if (override != null) return override;
        JSONObject cached = cachedRoot;
        if (cached != null) return cached;
        JSONObject loaded = TranslationAssets.load(c, FILE);
        // Cache only a root that actually carries the overlay; an empty
        // load (asset unreadable in a test shadow) must not pin the
        // primary text for the whole process.
        if (entries(loaded) != null) cachedRoot = loaded;
        return loaded;
    }

    /**
     * One collections leaf (title, workedMatchTitle) in the app
     * language from the collections overlay in the same asset, or the
     * primary text when no overlay entry exists yet. Collection
     * note/tools are editor provenance, not learner copy, and are
     * never read here.
     */
    static String collectionText(Context c, String collectionId, String field,
                                 String primaryText) {
        JSONObject root = root(c);
        JSONObject collections = root == null ? null : root.optJSONObject("collections");
        JSONObject entry = collections == null || collectionId == null
                ? null : collections.optJSONObject(collectionId);
        if (entry == null) return primaryText;
        JSONObject side = side(entry, viewOf(c));
        String text = side == null ? "" : side.optString(field, "");
        return text.trim().isEmpty() ? primaryText : text;
    }

    /** The tracks overlay map, or null when the root carries none. */
    static JSONObject entries(JSONObject root) {
        if (root == null) return null;
        JSONObject tracks = root.optJSONObject("tracks");
        if (tracks == null) tracks = root.optJSONObject("trackMeta");
        if (tracks == null) tracks = root.optJSONObject("trackTranslations");
        return tracks;
    }

    static JSONArray overlayAll(JSONArray tracks, JSONObject root, String view) {
        if (tracks == null) return null;
        JSONArray out = new JSONArray();
        for (int i = 0; i < tracks.length(); i++) {
            JSONObject track = tracks.optJSONObject(i);
            out.put(track == null ? tracks.opt(i) : overlay(track, root, view));
        }
        return out;
    }

    /**
     * One track with the view language's metadata overlaid. Returns the
     * track unchanged when it has no overlay entry or no usable side, so
     * unwired tracks (t7-t12 until their batch merges) are byte-identical
     * to today in both languages.
     */
    static JSONObject overlay(JSONObject track, JSONObject root, String view) {
        if (track == null) return null;
        String wanted = LessonTranslations.normalize(view);
        JSONObject all = entries(root);
        String trackId = track.optString("id", "");
        JSONObject entry = all == null || trackId.isEmpty()
                ? null : all.optJSONObject(trackId);
        JSONObject side = null;
        if (entry != null) {
            JSONObject statuses = entry.optJSONObject("translationStatus");
            String status = statuses == null ? ""
                    : statuses.optString(wanted.toLowerCase(java.util.Locale.ROOT), "").trim();
            if (!"source".equals(status) && !"missing".equals(status)) {
                side = side(entry, wanted);
            }
        }
        // Lesson stub titles overlay even when the track metadata does
        // not (no entry, or a source/missing side): the two residuals
        // are independent, and neither may block the other.
        JSONObject copy = overlayLessonTitles(track, root, wanted);
        if (side == null) return copy == null ? track : copy;
        if (copy == null) copy = shallowCopy(track);
        for (String field : TEXT_FIELDS) {
            String text = side.optString(field, "");
            if (!text.trim().isEmpty()) putQuiet(copy, field, text);
        }
        String stage = side.optString("stage", "");
        if (!stage.trim().isEmpty()) putQuiet(copy, "stageLabel", stage);
        for (String field : LIST_FIELDS) {
            JSONArray primary = track.optJSONArray(field);
            JSONArray translated = side.optJSONArray(field);
            if (translated == null) continue;
            if (primary != null && primary.length() != translated.length()) continue;
            JSONArray merged = new JSONArray();
            for (int i = 0; i < translated.length(); i++) {
                String text = translated.optString(i, "");
                merged.put(text.trim().isEmpty() && primary != null
                        ? primary.opt(i) : text);
            }
            putQuiet(copy, field, merged);
        }
        overlayChapters(track, copy, side);
        return copy;
    }

    /**
     * One lesson title in the app language, for surfaces holding only a
     * stub name or a raw lesson title (next-lesson button, personal
     * route, revision card). Falls back to the given text when the
     * view side carries no curated/reviewed title.
     */
    static String lessonTitle(Context c, String lessonId, String fallback) {
        JSONObject root = root(c);
        JSONObject lessons = root == null ? null : root.optJSONObject("lessons");
        return LessonTranslations.curatedTitle(lessons, lessonId, viewOf(c), fallback);
    }

    /**
     * Track copy with every lessons[] stub name replaced by the view
     * side's curated/reviewed title, or null when no stub name changes
     * (so an unchanged track keeps its identity, as before). Stub
     * objects are copied only when their name actually changes.
     */
    private static JSONObject overlayLessonTitles(JSONObject track, JSONObject root,
                                                  String view) {
        JSONArray items = track.optJSONArray("lessons");
        JSONObject lessons = root == null ? null : root.optJSONObject("lessons");
        if (items == null || lessons == null) return null;
        JSONArray merged = null;
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item == null) continue;
            String name = item.optString("name", "");
            String title = LessonTranslations.curatedTitle(
                    lessons, item.optString("id", ""), view, name);
            if (title.equals(name)) continue;
            if (merged == null) {
                merged = new JSONArray();
                for (int j = 0; j < items.length(); j++) merged.put(items.opt(j));
            }
            JSONObject stubCopy = shallowCopy(item);
            putQuiet(stubCopy, "name", title);
            try { merged.put(i, stubCopy); }
            catch (Exception e) {
                android.util.Log.w("TrackTranslations", "overlay stub " + i, e);
            }
        }
        if (merged == null) return null;
        JSONObject copy = shallowCopy(track);
        putQuiet(copy, "lessons", merged);
        return copy;
    }

    /** Chapter names by index; lessonIds and every other chapter key stay primary. */
    private static void overlayChapters(JSONObject track, JSONObject copy, JSONObject side) {
        JSONArray chapters = track.optJSONArray("chapters");
        JSONArray names = side.optJSONArray("chapters");
        if (chapters == null || names == null || chapters.length() != names.length()) return;
        JSONArray merged = new JSONArray();
        for (int i = 0; i < chapters.length(); i++) {
            JSONObject chapter = chapters.optJSONObject(i);
            if (chapter == null) {
                merged.put(chapters.opt(i));
                continue;
            }
            JSONObject chapterCopy = shallowCopy(chapter);
            // The fragment files chapter names as plain strings; an
            // object side ({name}) is accepted too.
            JSONObject nameObject = names.optJSONObject(i);
            String name = nameObject != null
                    ? nameObject.optString("name", "") : names.optString(i, "");
            if (!name.trim().isEmpty()) putQuiet(chapterCopy, "name", name);
            merged.put(chapterCopy);
        }
        putQuiet(copy, "chapters", merged);
    }

    private static JSONObject side(JSONObject entry, String wanted) {
        boolean german = LessonTranslations.DE.equals(wanted);
        JSONObject side = entry.optJSONObject(german ? "de" : "en");
        if (side == null) side = entry.optJSONObject(german ? "deBody" : "enBody");
        return side;
    }

    /**
     * Leaves carrying both an EN and a DE text in the shipped overlay:
     * the wired count's numerator, counted from the asset shape itself
     * (157/289 after train80; 289/289 when t7-t12 merge). A leaf counts
     * only when both sides hold a non-blank string at the same path, so
     * a one-sided or blank entry can never inflate the number.
     */
    static int countPairedLeaves(JSONObject root) {
        JSONObject all = entries(root);
        if (all == null) return 0;
        int total = 0;
        Iterator<String> ids = all.keys();
        while (ids.hasNext()) {
            JSONObject entry = all.optJSONObject(ids.next());
            if (entry == null) continue;
            JSONObject en = side(entry, LessonTranslations.EN);
            JSONObject de = side(entry, LessonTranslations.DE);
            if (en != null && de != null) total += pairedLeaves(en, de);
        }
        return total;
    }

    private static int pairedLeaves(Object en, Object de) {
        if (en instanceof String && de instanceof String) {
            return ((String) en).trim().isEmpty() || ((String) de).trim().isEmpty() ? 0 : 1;
        }
        if (en instanceof JSONArray && de instanceof JSONArray) {
            JSONArray enArray = (JSONArray) en;
            JSONArray deArray = (JSONArray) de;
            int total = 0;
            for (int i = 0; i < Math.min(enArray.length(), deArray.length()); i++) {
                total += pairedLeaves(enArray.opt(i), deArray.opt(i));
            }
            return total;
        }
        if (en instanceof JSONObject && de instanceof JSONObject) {
            int total = 0;
            Iterator<String> keys = ((JSONObject) en).keys();
            while (keys.hasNext()) {
                String key = keys.next();
                total += pairedLeaves(((JSONObject) en).opt(key),
                        ((JSONObject) de).opt(key));
            }
            return total;
        }
        return 0;
    }

    private static JSONObject shallowCopy(JSONObject source) {
        JSONObject copy = new JSONObject();
        Iterator<String> keys = source.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            putQuiet(copy, key, source.opt(key));
        }
        return copy;
    }

    private static void putQuiet(JSONObject target, String key, Object value) {
        try { target.put(key, value); }
        catch (Exception e) { android.util.Log.w("TrackTranslations", "overlay put " + key, e); }
    }
}
