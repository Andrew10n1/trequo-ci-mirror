package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.HashSet;
import java.util.Set;

/**
 * Lane 6 fix-all (2026-12-24): runtime B/A licence migration + vocabulary
 * depth overlay, following the CurriculumContentOverlay precedent — the
 * shipped curriculum.json cannot be re-pushed through the connector and
 * js/tracks.js is absent from the source tree, so the migration happens at
 * parse time in {@link CurriculumRepository} from two small bundled assets:
 *
 * <ul>
 *   <li>{@code licence_migration.json} — lesson ids to move into t10 (UEFA B,
 *       target 10+85=95) and t11 (UEFA A, target 55+85=140). The mapping
 *       source (docs/redesign/{b,a}-track-mapping.md / current js/tracks.js)
 *       was absent from the tree this lane worked in, so the shipped lists
 *       are empty and this overlay is a verified no-op until the integrator
 *       fills them from that source — ids are never invented here. Filling
 *       the asset needs no owner manual step and no code change.</li>
 *   <li>{@code vocabulary_inserts.json} — authored EN/DE depth inserts for
 *       Gegenpressing / Restverteidigung / Periodisierung / Trainingszyklus /
 *       Datenanalyse (each previously in 1/232 or 0/232 licence lessons),
 *       attached as {@code keyTerms} + {@code vocabularyNote}; authored lesson
 *       bodies are never rewritten.</li>
 * </ul>
 *
 * Idempotent and fail-safe: unknown ids are counted, not crashed on; a lesson
 * already in its target track is left alone; every lesson still appears in
 * exactly one track after a move (stub removed from its old track).
 */
final class LicenceMigrationOverlay {

    static final class Counts {
        int movedToB;
        int movedToA;
        int alreadyPlaced;
        int unknownIds;
        int vocabularyLessons;
    }

    private LicenceMigrationOverlay() {}

    static Counts apply(JSONObject root, JSONObject migration, JSONObject vocabulary) {
        Counts counts = new Counts();
        if (root == null) return counts;
        if (migration != null) {
            JSONObject moves = migration.optJSONObject("moves");
            if (moves != null) {
                // W5: one id, one destination. An id listed for both B
                // and A is a mapping error: first list wins, the second
                // occurrence is counted unknown, never moved twice.
                java.util.Set<String> claimed = new HashSet<>();
                counts.movedToB = moveAll(root, "t10", moves.optJSONArray("t10"), counts, claimed);
                counts.movedToA = moveAll(root, "t11", moves.optJSONArray("t11"), counts, claimed);
                repairSequentialPrerequisites(root);
            }
        }
        if (vocabulary != null) counts.vocabularyLessons = applyVocabulary(root, vocabulary);
        return counts;
    }

    private static int moveAll(JSONObject root, String targetTrackId, JSONArray ids, Counts counts,
                               java.util.Set<String> claimed) {
        if (ids == null) return 0;
        JSONArray tracks = root.optJSONArray("tracks");
        JSONObject lessons = root.optJSONObject("lessons");
        if (tracks == null || lessons == null) { counts.unknownIds += ids.length(); return 0; }
        JSONObject target = null;
        for (int i = 0; i < tracks.length(); i++) {
            JSONObject t = tracks.optJSONObject(i);
            if (t != null && targetTrackId.equals(t.optString("id"))) target = t;
        }
        if (target == null) { counts.unknownIds += ids.length(); return 0; }
        JSONArray targetLessons = target.optJSONArray("lessons");
        if (targetLessons == null) { targetLessons = new JSONArray(); put(target, "lessons", targetLessons); }
        Set<String> inTarget = stubIds(targetLessons);
        int moved = 0;
        for (int i = 0; i < ids.length(); i++) {
            String id = ids.optString(i, "");
            JSONObject lesson = lessons.optJSONObject(id);
            if (id.isEmpty() || lesson == null || !claimed.add(id)) { counts.unknownIds++; continue; }
            if (inTarget.contains(id)) { counts.alreadyPlaced++; continue; }
            // Remove the stub from whichever track currently lists it.
            // The stub object itself moves (below): recreating it as
            // {id, name} dropped its prerequisites/prerequisiteBasis, so
            // every moved lesson silently lost its explicit gate.
            String name = lesson.optString("title", id);
            JSONObject movedStub = null;
            for (int t = 0; t < tracks.length(); t++) {
                JSONObject track = tracks.optJSONObject(t);
                if (track == null || track == target) continue;
                JSONArray stubs = track.optJSONArray("lessons");
                if (stubs == null) continue;
                JSONArray kept = new JSONArray();
                for (int s = 0; s < stubs.length(); s++) {
                    JSONObject stub = stubs.optJSONObject(s);
                    if (stub != null && id.equals(stub.optString("id"))) {
                        if (stub.has("name")) name = stub.optString("name", name);
                        if (movedStub == null) movedStub = stub;
                    } else if (stub != null) kept.put(stub);
                }
                put(track, "lessons", kept);
                // W5: strip the moved id from the old track's chapters
                // too, so chapter counts/sources never cite a lesson
                // that now lives in t10/t11 (LearnHub skipped stale ids,
                // but the data must be exact, not merely tolerated).
                JSONArray chapters = track.optJSONArray("chapters");
                if (chapters != null) {
                    JSONArray keptChapters = new JSONArray();
                    for (int c = 0; c < chapters.length(); c++) {
                        JSONObject chapter = chapters.optJSONObject(c);
                        if (chapter == null) continue;
                        JSONArray chapterIds = chapter.optJSONArray("lessonIds");
                        if (chapterIds != null) {
                            JSONArray keptIds = new JSONArray();
                            for (int k = 0; k < chapterIds.length(); k++)
                                if (!id.equals(chapterIds.optString(k))) keptIds.put(chapterIds.optString(k));
                            put(chapter, "lessonIds", keptIds);
                            if (keptIds.length() == 0) continue;
                        }
                        keptChapters.put(chapter);
                    }
                    put(track, "chapters", keptChapters);
                }
            }
            JSONObject stub = movedStub != null ? movedStub : new JSONObject();
            put(stub, "id", id);
            put(stub, "name", name);
            targetLessons.put(stub);
            inTarget.add(id);
            put(lesson, "track", targetTrackId);
            put(lesson, "licenceMigration", "runtime-overlay lane6 2026-12-24");
            moved++;
        }
        return moved;
    }

    /**
     * Sequential prerequisites are defined by current in-track order, so
     * moving 170 legacy lessons into t10/t11 invalidates the ones
     * CurriculumContentOverlay derived pre-migration: a lesson that stayed
     * (l2-5) still pointed at a predecessor that moved to a later track
     * (l2-4 in t10 — not "earlier" in global order, and the first lesson
     * of t2/t3/t6/t7/t8 was gated by a lesson in another track, leaving
     * only 4 lessons open at zero progress), and moved stubs recreated
     * without the key lost their explicit gate entirely. Recompute the
     * sequential rule on the post-migration order for every legacy entry
     * whose gate is sequential (labelled basis, or no key after a move);
     * authored licence prerequisites (f-/b-/a-/p-, no sequential basis)
     * are never touched. Idempotent: already-placed/exporter-migrated
     * data recomputes to the same values.
     */
    private static void repairSequentialPrerequisites(JSONObject root) {
        JSONArray tracks = root.optJSONArray("tracks");
        if (tracks == null) return;
        for (int t = 0; t < tracks.length(); t++) {
            JSONObject track = tracks.optJSONObject(t);
            JSONArray items = track == null ? null : track.optJSONArray("lessons");
            if (items == null) continue;
            String prev = null;
            for (int i = 0; i < items.length(); i++) {
                JSONObject entry = items.optJSONObject(i);
                if (entry == null) continue;
                String id = entry.optString("id", "");
                boolean sequential = entry.optJSONArray("prerequisites") == null
                        || entry.optString("prerequisiteBasis", "")
                                .startsWith("sequential-in-track");
                if (sequential && id.matches("l\\d+(-\\d+)?")) {
                    JSONArray prereqs = new JSONArray();
                    if (prev != null && !prev.isEmpty()) prereqs.put(prev);
                    put(entry, "prerequisites", prereqs);
                    put(entry, "prerequisiteBasis",
                            "sequential-in-track (explicit 2026-12-22; was LessonGate fallback)");
                }
                if (!id.isEmpty()) prev = id;
            }
        }
    }

    private static int applyVocabulary(JSONObject root, JSONObject vocabulary) {
        JSONObject lessons = root.optJSONObject("lessons");
        JSONArray inserts = vocabulary.optJSONArray("inserts");
        if (lessons == null || inserts == null) return 0;
        Set<String> touched = new HashSet<>();
        for (int i = 0; i < inserts.length(); i++) {
            JSONObject insert = inserts.optJSONObject(i);
            if (insert == null) continue;
            JSONArray targets = insert.optJSONArray("lessons");
            if (targets == null) continue;
            for (int j = 0; j < targets.length(); j++) {
                JSONObject lesson = lessons.optJSONObject(targets.optString(j, ""));
                if (lesson == null) continue;
                JSONArray keyTerms = lesson.optJSONArray("keyTerms");
                if (keyTerms == null) { keyTerms = new JSONArray(); put(lesson, "keyTerms", keyTerms); }
                boolean present = false;
                for (int k = 0; k < keyTerms.length(); k++)
                    if (insert.optString("term").equals(keyTerms.optString(k))) present = true;
                if (!present) keyTerms.put(insert.optString("term"));
                JSONArray notes = lesson.optJSONArray("vocabularyNotes");
                if (notes == null) { notes = new JSONArray(); put(lesson, "vocabularyNotes", notes); }
                boolean noted = false;
                for (int k = 0; k < notes.length(); k++) {
                    JSONObject n = notes.optJSONObject(k);
                    if (n != null && insert.optString("term").equals(n.optString("term"))) noted = true;
                }
                if (!noted) {
                    JSONObject note = new JSONObject();
                    put(note, "term", insert.optString("term"));
                    put(note, "en", insert.optString("en"));
                    put(note, "de", insert.optString("de"));
                    put(note, "enText", insert.optString("enText"));
                    put(note, "source", "Trequo-authored lane6 2026-12-24; native review 0");
                    notes.put(note);
                }
                touched.add(targets.optString(j, ""));
            }
        }
        return touched.size();
    }

    private static Set<String> stubIds(JSONArray stubs) {
        Set<String> out = new HashSet<>();
        for (int i = 0; i < stubs.length(); i++) {
            JSONObject stub = stubs.optJSONObject(i);
            if (stub != null) out.add(stub.optString("id"));
        }
        return out;
    }

    private static void put(JSONObject o, String key, Object value) {
        try { o.put(key, value); } catch (Exception e) { android.util.Log.w("Trequo", "licence migration put skipped: " + key, e); }
    }
}
