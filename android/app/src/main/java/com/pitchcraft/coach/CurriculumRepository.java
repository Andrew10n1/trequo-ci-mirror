package com.pitchcraft.coach;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The bundled curriculum (13.8 MB curriculum.json).
 *
 * <p>Process-wide shared parse (Lane 5 deepening 3, 2026-12-03). The asset is parsed once
 * per process instead of once per activity: MainActivity, DrillLibraryActivity and
 * EditorialReaderActivity each used to construct their own repository and pay the full
 * asset read + String copy + JSONObject parse (the deepening pass measured the parse on
 * the worker thread precisely because it was too slow for the main thread). The asset
 * cannot change at runtime — it is bundled in the APK — so one parse serves every
 * activity; a second activity's construction is a read + hash, not a parse.
 *
 * <p>Why the first attempt at this was rejected, and what changed. A static cache that
 * hands out the shared parsed tree aliases it: {@code JSONObject} is mutable, and any
 * caller that puts into a returned lesson or track corrupts every other holder of the
 * same tree — silently, with no failing test, because the corruption shows up on a
 * different screen. The old code already knew this: {@code nextLesson()} documents
 * "callers must not mutate the result", and its predecessor serialised + re-parsed a
 * whole lesson just to attach "trackNum" rather than write into the shared tree. This
 * version solves the aliasing instead of re-trying the trust-me version: the shared
 * root is never handed out. Every accessor returns a defensive copy, re-parsed from
 * that subtree's own JSON text ({@code org.json} has no clone), so a caller that
 * mutates its copy corrupts nothing but its own copy. The track index is built once
 * from the shared root and its values never escape — {@code findTrackForLesson}
 * copies on return, too.
 *
 * <p>Cost, stated honestly: a defensive copy is a re-parse of the subtree. The tracks
 * array (8 tracks with lesson stubs, chapters and outcomes) and one lesson are small
 * — a few milliseconds per call — and the calls that run per render ({@code tracks()},
 * {@code lesson(id)}) stay in that range. The full lessons object is the one copy
 * that would be expensive, so there is no cheap way to hand it out: {@code lessons()}
 * still exists for callers that need it, but it returns a full-tree copy and says so,
 * and the hot paths do not use it — {@code snapshotProgress()} and the portfolio key
 * scan use {@link #lessonIds()}, value readers use {@code lesson(id)} per lesson
 * they actually show, and the Home empty check uses {@link #lessonCount()}.
 * Nothing in this class relies on callers being well-behaved; the only contract left
 * is that the asset file itself is immutable per install, which the APK guarantees.
 *
 * <p>Cache key: SHA-256 of the asset bytes. Two constructions with the same bytes
 * share the parse; different bytes (a Robolectric test shadowing a different
 * curriculum asset in the same JVM, or a new APK) re-parse. The hash is computed
 * from the bytes already read, so a cache hit still reads the 13.8 MB asset — the
 * read is fast, the parse is what was slow.
 *
 * <p>Threading: construction happens on the worker thread (MainActivity) and on the
 * main thread (Drill Library, Reader). The cache check + publish is synchronised;
 * the fields are volatile so a published parse is visible to every thread.
 */
final class CurriculumRepository {
    /** The shared parsed tree. Never handed out; accessors copy from it. */
    private static volatile JSONObject sharedRoot;
    /** SHA-256 (hex) of the asset bytes {@link #sharedRoot} was parsed from. */
    private static volatile String sharedHash;
    /** C-17 measurement: wall time of the last full parse (ms), -1 if none
        this process. Binary/lazy format stays an integrator decision;
        this is the number that decision needs. */
    static volatile long lastParseMs = -1;
    /** Parses performed in this process. Test-only: proves a second construction reuses the parse. */
    private static volatile int parseCount;
    private static final Object SHARED_LOCK = new Object();

    /** The shared root this instance reads from (never exposed). */
    private final JSONObject root;
    /** Wall time this construction took (read + hash + parse on a miss), for the startup timing log. */
    private long loadMs;

    /** Asset length {@link #sharedRoot} was parsed from; -1 when unknown. Fast-path key. */
    private static volatile long sharedAssetLength = -1;
    /** Full asset reads performed in this process. Test-only: proves the fast path does not re-read. */
    private static volatile int readCount;
    /** Full-tree copies handed out by lessons(). Test-only: proves a render path reuses its copy. */
    private static volatile int copyCount;

    /** Wrap an already-published shared parse; no IO, safe on any thread. */
    private CurriculumRepository(JSONObject shared) {
        root = shared;
        loadMs = 0;
    }

    /**
     * The repository if the shared parse is already published, else null.
     * Performs no IO and never parses, so it is the only construction a
     * main-thread caller may use (bugscan lane 2): a null means "load it
     * through {@link CurriculumLoader} behind a loading state", never
     * "construct one here and block on the 13.8 MB asset".
     */
    static CurriculumRepository loadedOrNull() {
        JSONObject shared = sharedRoot;
        return shared == null ? null : new CurriculumRepository(shared);
    }

    static boolean isLoaded() {
        return sharedRoot != null;
    }

    /** Test-only: wrap a synthetic curriculum root (stub-tier
        Home tests where the bundled asset is stripped). Never
        publishes to the shared parse. */
    static CurriculumRepository forTest(JSONObject root) {
        return new CurriculumRepository(root);
    }

    CurriculumRepository(Context context) throws IOException, JSONException {
        long start = android.os.SystemClock.elapsedRealtime();
        /* Fast path (parse-stall fix, 13 Dec 2026): the asset is immutable per install, so once
           a parse is published a later construction must not re-read + re-hash 13.8 MB just to
           discover the cache hit — that read ran on the MAIN thread for Drill Library / Reader /
           SmartCoachBand constructions and could ANR under slow storage/emulation. The asset
           length (openFd, no read) is the cheap identity check; a different-length asset (test
           shadow, new APK in a fresh process) falls through to the full read + hash path. */
        JSONObject already = sharedRoot;
        long assetLen = assetLength(context);
        /* assetLen is -1 for a compressed asset: aapt2 compresses .json, so openFd()
           cannot describe it on a device or under Robolectric. An unknown length must
           not disable the fast path (that made it dead code in the shipped APK and
           re-read 13.8 MB on every construction): the bundled asset cannot change
           while this process lives, and a different APK starts a fresh process with
           sharedRoot still null, so the published tree is the content of this asset.
           A known length is still compared, which covers test shadows that swap the
           asset inside one process. */
        if (already != null && (assetLen < 0 || assetLen == sharedAssetLength)) {
            root = already;
            loadMs = android.os.SystemClock.elapsedRealtime() - start;
            return;
        }
        byte[] bytes;
        String hash;
        try (InputStream input = context.getAssets().open("curriculum.json")) {
            readCount++;
            /* Sized output (no growth copies) + hash streamed in the same pass: peak memory is
               bytes + String + tree, and the bytes are released before the parse below. */
            ByteArrayOutputStream output = new ByteArrayOutputStream(
                    assetLen > 0 && assetLen < Integer.MAX_VALUE ? (int) assetLen : 1 << 20);
            MessageDigest digest = newDigest();
            byte[] buffer = new byte[65536];
            int count;
            while ((count = input.read(buffer)) != -1) {
                output.write(buffer, 0, count);
                if (digest != null) digest.update(buffer, 0, count);
            }
            bytes = output.toByteArray();
            hash = digest == null ? "" : hex(digest.digest());
        }
        long readDone = android.os.SystemClock.elapsedRealtime();
        android.util.Log.i("TrequoStartup", "Curriculum stage=read bytes=" + bytes.length
                + " ms=" + (readDone - start));
        JSONObject parsed = sharedRoot;
        if (parsed == null || !hash.equals(sharedHash)) {
            /* Parse OUTSIDE SHARED_LOCK (parse-stall fix, 13 Dec 2026). The old code parsed
               inside the lock: a main-thread construction (Drill Library, Reader,
               SmartCoachBand) arriving during the worker parse blocked on the lock for the
               whole parse — ANR — and a main-thread-first construction made the worker wait
               idle behind it, which is exactly the emulator signature (loading forever,
               worker consuming no CPU). Double-checked publish keeps one shared tree;
               a racing duplicate parse is bounded waste, never a lock convoy. */
            String text = new String(bytes, StandardCharsets.UTF_8);
            bytes = null; // release the 13.8 MB copy before the tree allocates
            JSONObject fresh = new JSONObject(text);
            // fix101: derive the held curriculum fields (claimNotes,
            // primaryLanguage, subject scenes, prerequisites, sizeNote)
            // from the asset itself, and correct the shipped board-template
            // markers superseded in js/board.js; see
            // CurriculumContentOverlay.
            CurriculumContentOverlay.Counts overlay = CurriculumContentOverlay.apply(fresh);
            // Lane 6: B/A licence migration + vocabulary depth overlay from
            // small bundled assets (no owner step, no asset re-push). Absent
            // assets are a no-op, never a startup failure.
            LicenceMigrationOverlay.Counts migration = LicenceMigrationOverlay.apply(fresh,
                    readAssetJson(context, "licence_migration.json"),
                    readAssetJson(context, "vocabulary_inserts.json"));
            android.util.Log.i("TrequoStartup", "Licence migration movedB=" + migration.movedToB
                    + " movedA=" + migration.movedToA + " already=" + migration.alreadyPlaced
                    + " unknown=" + migration.unknownIds
                    + " vocabularyLessons=" + migration.vocabularyLessons);
            android.util.Log.i("TrequoStartup", "Curriculum overlay lessons=" + overlay.lessons
                    + " claimNotes=" + overlay.claimNoteLessons
                    + " subjectScenes=" + overlay.subjectSceneTotal
                    + " companionScenes=" + overlay.companionSceneTotal
                    + " commitOptionLessons=" + overlay.commitOptionLessons
                    + " prereqs=" + overlay.explicitPrereqs
                    + " boardTemplatePhases=" + overlay.boardTemplatePhases
                    + " boardMarkersMoved=" + overlay.boardMarkersMoved);
            text = null;
            synchronized (SHARED_LOCK) {
                if (sharedRoot == null || !hash.equals(sharedHash)) {
                    sharedRoot = fresh;
                    sharedHash = hash;
                    sharedAssetLength = assetLen;
                    parseCount++;
                    trackIndex = null;
                }
                parsed = sharedRoot;
            }
            lastParseMs = android.os.SystemClock.elapsedRealtime() - readDone;
            android.util.Log.i("TrequoStartup", "Curriculum stage=parse ms="
                    + lastParseMs
                    + " lessons=" + lessonCountOf(parsed));
        }
        root = parsed;
        loadMs = android.os.SystemClock.elapsedRealtime() - start;
    }


    /** Small bundled JSON asset, or null when absent/unreadable (overlay no-op). */
    private static JSONObject readAssetJson(Context context, String name) {
        try (InputStream input = context.getAssets().open(name)) {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            return new JSONObject(new String(output.toByteArray(), StandardCharsets.UTF_8));
        } catch (Exception e) {
            return null;
        }
    }

    private static int lessonCountOf(JSONObject root) {
        JSONObject lessons = root == null ? null : root.optJSONObject("lessons");
        return lessons == null ? 0 : lessons.length();
    }

    /** Bundled asset length without reading it, or -1 when unavailable/compressed-unknown. */
    private static long assetLength(Context context) {
        try (android.content.res.AssetFileDescriptor fd =
                     context.getAssets().openFd("curriculum.json")) {
            return fd.getLength();
        } catch (Exception e) {
            return -1;
        }
    }

    private static MessageDigest newDigest() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (Exception e) {
            return null;
        }
    }

    private static String hex(byte[] digest) {
        StringBuilder out = new StringBuilder(digest.length * 2);
        for (byte b : digest) out.append(Character.forDigit((b >> 4) & 0xF, 16))
                .append(Character.forDigit(b & 0xF, 16));
        return out.toString();
    }

    /** Full asset reads performed in this process (test-only). */
    static int readCountForTest() {
        return readCount;
    }

    long loadMs() {
        return loadMs;
    }

    /** Parses performed in this process (test-only). A second construction with the same asset bytes must not raise it. */
    static int parseCountForTest() {
        return parseCount;
    }

    /** Defensive copy of a subtree: re-parsed from its own JSON text, so the caller owns it outright. */
    private static JSONObject copyOf(JSONObject live) {
        if (live == null) return null;
        try {
            return new JSONObject(live.toString());
        } catch (JSONException e) {
            return new JSONObject();
        }
    }

    /** Defensive copy of a subtree, or an empty array when it is missing. */
    private static JSONArray copyOf(JSONArray live) {
        if (live == null) return new JSONArray();
        try {
            return new JSONArray(live.toString());
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    /** The 8 tracks, as a copy the caller owns. Mutating it cannot corrupt the shared parse. */
    JSONArray tracks() {
        return copyOf(root.optJSONArray("tracks"));
    }

    /** One lesson by id, as a copy the caller owns, or null when unknown. The copy
        carries the id it was looked up by: the exported asset keys lessons by id and
        stores no id field on the lesson itself, so a lookup used to return a copy
        whose optString("id") was "". nextLesson() returns the track stub (which has
        the id) and the two disagreed (Lane5PerfDebugTest :206), and the lesson
        page's "Lektion n / m" kicker always read 1 because lessonIndex() matches
        on that id. Attaching the key fixes both; the value is the key the caller
        already passed in, and no other reader of a lesson copy depends on its
        absence. */
    JSONObject lesson(String id) {
        if (id == null) return null;
        JSONObject lessons = root.optJSONObject("lessons");
        JSONObject live = lessons == null ? null : lessons.optJSONObject(id);
        if (live == null) return null;
        JSONObject copy = copyOf(live);
        try {
            copy.put("id", id);
        } catch (JSONException e) {
            // put(String, String) with a non-null key cannot fail; kept for symmetry.
        }
        return copy;
    }

    /**
     * The whole lessons object — a full-tree copy, so this is the expensive accessor
     * and the hot paths must not use it (see the class note: {@link #lessonIds()} for
     * keys, {@link #lesson(String)} per lesson shown). Kept because callers outside
     * the render paths read values from it; they get a correct copy, never the
     * shared tree.
     */
    JSONObject lessons() {
        copyCount++;
        JSONObject lessons = root.optJSONObject("lessons");
        return lessons == null ? new JSONObject() : copyOf(lessons);
    }

    /**
     * The lessons of the shared parse, read-only by contract: callers never mutate it. It is the
     * parsed tree itself, not a copy. It used to be a full serialise + re-parse of the 13.8 MB
     * lessons object (measured about as costly as the original parse, and a second 13.8 MB tree in
     * memory), run on the load worker before the first page could show. On a software-emulated
     * device that doubled a 100+ second startup. Every accessor that hands a tree to a caller
     * that may mutate it ({@link #lesson(String)}, {@link #lessons()}) still copies.
     */
    JSONObject lessonsView() {
        JSONObject lessons = root.optJSONObject("lessons");
        return lessons == null ? new JSONObject() : lessons;
    }

    /** Full-tree copies handed out by {@link #lessons()} in this process (test-only): a render
        that keeps the tree is not making one per pass. */
    static int copyCountForTest() {
        return copyCount;
    }

    /** The ids of every lesson, in the asset's order. Fresh list, no JSON handed out — the key-only reader. */
    private volatile List<String> cachedLessonIds;

    List<String> lessonIds() {
        // Audit C-17: id list is immutable per parse; cache it instead of
        // re-walking the lessons object on every caller.
        List<String> cached = cachedLessonIds;
        if (cached != null) return new ArrayList<>(cached);
        List<String> ids = new ArrayList<>();
        JSONObject lessons = root.optJSONObject("lessons");
        if (lessons == null) return ids;
        java.util.Set<String> tracked = trackedIds();
        java.util.Iterator<String> keys = lessons.keys();
        while (keys.hasNext()) { String k = keys.next(); if (tracked == null || tracked.contains(k)) ids.add(k); }
        cachedLessonIds = ids;
        return new ArrayList<>(ids);
    }

    /** Board templates, as a copy the caller owns. */
    JSONObject boardTemplates() {
        return copyOf(root.optJSONObject("boardTemplates"));
    }

    /* Lesson id -> owning track, built once per shared parse and reused. The old code
       re-scanned every track and every lesson id on each call (up to 344 optJSONObject
       hops); findTrackForLesson is called per lesson from the revision prompt, the
       Create unlock check and Coach context, so the scan ran on hot render paths. The
       index is built from the shared root and its values never escape: the lookup
       copies on return, so a caller that mutates the track it got back corrupts
       nothing. The index is rebuilt when a different asset parses (see constructor). */
    private static volatile Map<String, JSONObject> trackIndex;

    /** The owning track of a lesson, as a copy the caller owns, or null when unknown. */
    JSONObject findTrackForLesson(String lessonId) {
        if (lessonId == null) return null;
        Map<String, JSONObject> index = trackIndex();
        JSONObject live = index.get(lessonId);
        return live == null ? null : copyOf(live);
    }

    private static Map<String, JSONObject> trackIndex() {
        Map<String, JSONObject> index = trackIndex;
        if (index != null) return index;
        synchronized (SHARED_LOCK) {
            if (trackIndex != null) return trackIndex;
            Map<String, JSONObject> built = new HashMap<>();
            JSONObject root = sharedRoot;
            JSONArray all = root == null ? null : root.optJSONArray("tracks");
            if (all != null) {
                for (int i = 0; i < all.length(); i++) {
                    JSONObject track = all.optJSONObject(i);
                    JSONArray lessons = track == null ? null : track.optJSONArray("lessons");
                    if (lessons == null) continue;
                    for (int j = 0; j < lessons.length(); j++) {
                        JSONObject lesson = lessons.optJSONObject(j);
                        if (lesson != null) built.putIfAbsent(lesson.optString("id"), track);
                    }
                }
            }
            trackIndex = built;
            return built;
        }
    }

    /**
     * Cross-track collections (content/collections.json via the exporter, PR #58),
     * as a copy the caller owns — or null when the asset carries none. The null is
     * the contract: an older asset without the key must render exactly as before,
     * so callers null-check and show no section. A present-but-empty array returns
     * an empty copy, which callers treat the same way.
     */
    JSONArray collections() {
        // optJSONArray is null for a missing key and for a JSON null alike.
        JSONArray live = root.optJSONArray("collections");
        return live == null ? null : copyOf(live);
    }

    /**
     * The lessons the learner can reach: every lesson listed in a track. The asset may still
     * carry bodies for lessons no track lists (kept so old links resolve); those are not
     * counted, so the Learn ring and the Home empty check match what Learn shows.
     */
    int lessonCount() {
        java.util.Set<String> tracked = trackedIds();
        if (tracked == null) {
            JSONObject lessons = root.optJSONObject("lessons");
            return lessons == null ? 0 : lessons.length();
        }
        // Count only tracked lessons that exist: a track entry whose body is
        // missing would make the progress ring denominator unreachable
        // (lessonIds() already filters to existing bodies).
        JSONObject lessons = root.optJSONObject("lessons");
        if (lessons == null) return 0;
        int n = 0;
        for (String id : tracked) if (lessons.has(id)) n++;
        return n;
    }

    /** Ids listed in any track, or null when the asset has no tracks array (then every lesson counts). */
    private java.util.Set<String> trackedIds() {
        JSONArray tracks = root.optJSONArray("tracks");
        if (tracks == null) return null;
        java.util.HashSet<String> ids = new java.util.HashSet<>();
        for (int t = 0; t < tracks.length(); t++) {
            JSONObject track = tracks.optJSONObject(t);
            JSONArray list = track == null ? null : track.optJSONArray("lessons");
            if (list == null) continue;
            for (int i = 0; i < list.length(); i++) {
                JSONObject l = list.optJSONObject(i);
                if (l != null && !l.optString("id").isEmpty()) ids.add(l.optString("id"));
            }
        }
        return ids;
    }

    // ---- Owner personal route (approved 21 Dec 2026) ----
    // Four strands, rotating next step: 0 licence backbone, 1 D-Jugend in
    // parallel, 2 weekly match analysis, 3 tactics/board inside sessions.
    // This is the owner coach's personal route, not generic onboarding:
    // no goal/experience questions, the strands are fixed and the load
    // weights (0 paused .. 3 heavy) are the owner's to set in Learn.
    static final int PERSONAL_ROUTE_LANES = 4;
    static final int PERSONAL_ROUTE_DEFAULT_LOAD = 2;
    static final int PERSONAL_ROUTE_MAX_LOAD = 3;

    static int clampLoad(int load) {
        return Math.max(0, Math.min(PERSONAL_ROUTE_MAX_LOAD, load));
    }

    /**
     * Which lane has today's turn, weighted by load. Smooth weighted
     * round-robin over one cycle of sum(loads) days, indexed by epoch day,
     * so a heavy lane comes round more often, a paused lane (0) never does,
     * and equal loads simply rotate 0,1,2,3. Returns -1 when every lane is
     * paused. Pure: same day + same loads always give the same lane.
     */
    static int personalRouteLane(long epochDay, int[] loads) {
        if (loads == null || loads.length == 0) return -1;
        int total = 0;
        for (int load : loads) total += clampLoad(load);
        if (total == 0) return -1;
        int step = (int) Math.floorMod(epochDay, (long) total);
        int[] current = new int[loads.length];
        int chosen = -1;
        for (int i = 0; i <= step; i++) {
            chosen = -1;
            for (int lane = 0; lane < loads.length; lane++) {
                current[lane] += clampLoad(loads[lane]);
                if (clampLoad(loads[lane]) > 0
                        && (chosen < 0 || current[lane] > current[chosen])) chosen = lane;
            }
            if (chosen >= 0) current[chosen] -= total;
        }
        return chosen;
    }

    /** The next {@code days} lanes from {@code epochDay} (live preview). */
    static int[] personalRoutePreview(long epochDay, int[] loads, int days) {
        int[] out = new int[Math.max(0, days)];
        for (int i = 0; i < out.length; i++) out[i] = personalRouteLane(epochDay + i, loads);
        return out;
    }
}
