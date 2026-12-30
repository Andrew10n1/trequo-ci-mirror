package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Global search index — "Find &amp; prove" (upgrade lane 6, 12 Dec 2026).
 *
 * <p>Before this, search was four silos: Learn matched track name/purpose/phase and lesson
 * names only, inside the collapsed library; drills, match clips and the notebook each had
 * their own field, and reader notes were searched by nothing. This index is the one place
 * that knows every searchable thing: all lessons (title, outcome, teaching points), drills
 * (name, coaching points, concepts), notebook entries, reader notes, written lesson answers
 * and study matches.
 *
 * <p>Pure and Android-free (org.json only) so ranking, locking and prove-it selection are
 * unit-tested on the JVM. The screen ({@link GlobalSearchScreen}) assembles the inputs and
 * owns the lazy, process-cached build: nothing here runs at launch, the index is built on
 * first search open and cached, because walking 577 lessons is not launch work.
 *
 * <p>Honesty rules carried from the rest of the app:
 * <ul>
 *   <li>Locked lessons stay locked. The lock mirrors LearnHub's row rule exactly: a lesson
 *       is unlocked when it is first in its track or the previous lesson's mastery is
 *       proficient (&ge; 2, {@code MainActivity.isProficient}). A locked result names the
 *       lesson that unlocks it; search never becomes a way around the Elite Mastery lock.</li>
 *   <li>Prove-it checks are never invented. A check is a real quiz question from the
 *       lesson's own {@code quiz} array (q / opts / correct / why). When an entry has no
 *       check data, {@link #proveIt(Entry)} returns null and the screen says so and offers
 *       to open the thing instead.</li>
 *   <li>Mastery shown on a result is the stored mastery level, nothing inferred.</li>
 * </ul>
 */
final class GlobalSearchIndex {

    enum Kind { LESSON, DRILL, NOTE, READER_NOTE, ANSWER, MATCH }

    /** One existing quiz question, reused as the 60-second prove-it check. Never authored here. */
    static final class Check {
        final String lessonId;
        final String question;
        final List<String> options;
        final int correct;
        final String why;

        Check(String lessonId, String question, List<String> options, int correct, String why) {
            this.lessonId = lessonId;
            this.question = question;
            this.options = Collections.unmodifiableList(new ArrayList<>(options));
            this.correct = correct;
            this.why = why == null ? "" : why;
        }
    }

    static final class Entry {
        final Kind kind;
        /** Lesson id, drill id, match id, or a synthetic note id. */
        final String id;
        final String title;
        /** Track name, drill category, note tags, match competition — the editorial kicker. */
        final String subtitle;
        /** Searchable body text (outcome + teaching points, coaching points, note text…). */
        final String body;
        /** Owning lesson for reader notes / answers / lessons themselves; "" when none. */
        final String lessonId;
        /** Stored mastery 0-3 for lessons; -1 when mastery does not apply. Refreshed per open. */
        int mastery;
        /** Lessons only: locked by the previous-lesson rule. Refreshed per open. */
        boolean locked;
        /** The lesson that unlocks this one (id + title), "" when unlocked or not a lesson. */
        String unlockLessonId = "";
        String unlockTitle = "";
        /** Previous lesson id in the track ("" when first), kept so the lock can be refreshed. */
        String previousLessonId = "";
        /** This entry's own prove-it check, or null when no check data exists. */
        Check check;

        private final String titleNorm;
        private final String subtitleNorm;
        private final String bodyNorm;

        Entry(Kind kind, String id, String title, String subtitle, String body,
              String lessonId, int mastery) {
            this.kind = kind;
            this.id = id == null ? "" : id;
            this.title = title == null ? "" : title;
            this.subtitle = subtitle == null ? "" : subtitle;
            this.body = body == null ? "" : body;
            this.lessonId = lessonId == null ? "" : lessonId;
            this.mastery = mastery;
            this.titleNorm = normalize(this.title);
            this.subtitleNorm = normalize(this.subtitle);
            this.bodyNorm = normalize(this.body);
        }
    }

    /** A scored hit. Score is ranking only; it is never shown as a learning claim. */
    static final class Hit {
        final Entry entry;
        final int score;
        Hit(Entry entry, int score) { this.entry = entry; this.score = score; }
    }

    private final List<Entry> entries = new ArrayList<>();
    private final Map<String, Entry> lessonById = new HashMap<>();
    private final List<String> concepts = new ArrayList<>();

    int size() { return entries.size(); }

    List<Entry> entries() { return Collections.unmodifiableList(entries); }

    /** Guided-stage suggestions: drill concepts first, then track names, de-duplicated. */
    List<String> concepts() { return Collections.unmodifiableList(concepts); }

    Entry lesson(String lessonId) {
        return lessonId == null ? null : lessonById.get(lessonId);
    }

    /** Shallow copy sharing entries, so per-open notes can be merged without rebuilding lessons. */
    GlobalSearchIndex copy() {
        GlobalSearchIndex out = new GlobalSearchIndex();
        out.entries.addAll(entries);
        out.lessonById.putAll(lessonById);
        out.concepts.addAll(concepts);
        return out;
    }

    /* ---------------- assembly ---------------- */

    /**
     * Every lesson in every track. {@code lessons} is the curriculum's lessons object
     * (id -&gt; lesson); a lesson missing from it still indexes from its track stub
     * (name only) rather than vanishing. {@code masteryOf} reads stored mastery by id.
     */
    void addTracks(JSONArray tracks, JSONObject lessons, java.util.function.ToIntFunction<String> masteryOf) {
        if (tracks == null) return;
        for (int i = 0; i < tracks.length(); i++) {
            JSONObject track = tracks.optJSONObject(i);
            if (track == null) continue;
            String trackName = safe(track, "name");
            if (!trackName.isEmpty() && !concepts.contains(trackName)) concepts.add(trackName);
            JSONArray items = track.optJSONArray("lessons");
            if (items == null) continue;
            String previousId = "";
            String previousTitle = "";
            for (int j = 0; j < items.length(); j++) {
                JSONObject stub = items.optJSONObject(j);
                if (stub == null) continue;
                String id = safe(stub, "id");
                if (id.isEmpty()) continue;
                JSONObject full = lessons == null ? null : lessons.optJSONObject(id);
                String title = firstNonEmpty(safe(stub, "name"), safe(full, "title"), id);
                StringBuilder body = new StringBuilder();
                append(body, safe(stub, "outcome"));
                append(body, safe(full, "outcome"));
                append(body, safe(track, "purpose"));
                append(body, safe(track, "phase"));
                JSONArray points = full == null ? null : full.optJSONArray("teachingPoints");
                if (points != null) {
                    for (int k = 0; k < points.length(); k++) append(body, points.optString(k, ""));
                }
                int mastery = masteryOf == null ? 0 : masteryOf.applyAsInt(id);
                Entry entry = new Entry(Kind.LESSON, id, title, trackName, body.toString(), id, mastery);
                entry.previousLessonId = previousId;
                applyLock(entry, previousId, previousTitle, masteryOf);
                entry.check = firstCheck(id, full);
                entries.add(entry);
                lessonById.put(id, entry);
                previousId = id;
                previousTitle = title;
            }
        }
    }

    /** The LearnHub lock rule, in one place so search and the library can never disagree. */
    private static void applyLock(Entry entry, String previousId, String previousTitle,
                                  java.util.function.ToIntFunction<String> masteryOf) {
        if (previousId == null || previousId.isEmpty()) {
            entry.locked = false;
            entry.unlockLessonId = "";
            entry.unlockTitle = "";
            return;
        }
        int previousMastery = masteryOf == null ? 0 : masteryOf.applyAsInt(previousId);
        entry.locked = previousMastery < 2; // MainActivity.MASTERY_PROFICIENT
        entry.unlockLessonId = entry.locked ? previousId : "";
        entry.unlockTitle = entry.locked ? (previousTitle == null ? "" : previousTitle) : "";
    }

    /**
     * Refresh stored mastery + locks on the cached lesson entries. The cached index holds
     * titles and bodies (immutable per install); mastery changes as the learner works, so
     * it is re-read on every search open instead of freezing at first build.
     */
    void refreshMastery(java.util.function.ToIntFunction<String> masteryOf) {
        if (masteryOf == null) return;
        for (Entry entry : entries) {
            if (entry.kind != Kind.LESSON) continue;
            entry.mastery = masteryOf.applyAsInt(entry.id);
            Entry previous = lessonById.get(entry.previousLessonId);
            applyLock(entry, entry.previousLessonId,
                    previous == null ? entry.unlockTitle : previous.title, masteryOf);
        }
    }

    /** First usable quiz question of a lesson, or null. A question needs text, &ge;2 options
        and a correct index inside them; anything else is not check data and is skipped. */
    static Check firstCheck(String lessonId, JSONObject lesson) {
        if (lesson == null) return null;
        JSONArray quiz = lesson.optJSONArray("quiz");
        if (quiz == null) return null;
        for (int i = 0; i < quiz.length(); i++) {
            JSONObject q = quiz.optJSONObject(i);
            if (q == null) continue;
            String question = safe(q, "q");
            JSONArray opts = q.optJSONArray("opts");
            int correct = q.optInt("correct", -1);
            if (question.isEmpty() || opts == null || opts.length() < 2) continue;
            if (correct < 0 || correct >= opts.length()) continue;
            List<String> options = new ArrayList<>();
            boolean usable = true;
            for (int k = 0; k < opts.length(); k++) {
                String option = opts.optString(k, "");
                if (option.trim().isEmpty()) { usable = false; break; }
                options.add(option);
            }
            if (usable) return new Check(lessonId, question, options, correct, safe(q, "why"));
        }
        return null;
    }

    /** Drills by name, why, category, coaching points and the concepts that train them. */
    void addDrills(List<DrillLibraryData.Drill> drills, Map<String, String> conceptsByDrillId) {
        if (drills == null) return;
        for (DrillLibraryData.Drill drill : drills) {
            if (drill == null) continue;
            StringBuilder body = new StringBuilder();
            append(body, drill.why);
            append(body, drill.cat);
            append(body, DrillLibraryData.levelLabel(drill.level));
            for (String point : drill.points) append(body, point);
            String drillConcepts = conceptsByDrillId == null ? "" : conceptsByDrillId.get(drill.id);
            append(body, drillConcepts);
            entries.add(new Entry(Kind.DRILL, drill.id, drill.name,
                    drill.cat + " · " + DrillLibraryData.levelLabel(drill.level),
                    body.toString(), "", -1));
        }
    }

    /** Concept name -&gt; drills, reversed to drill id -&gt; concept names, from DrillLibraryData. */
    static Map<String, String> conceptsByDrillId() {
        Map<String, String> out = new LinkedHashMap<>();
        for (String concept : DrillLibraryData.conceptNames()) {
            for (DrillLibraryData.Match match : DrillLibraryData.forConcept(concept)) {
                String existing = out.get(match.drill.id);
                out.put(match.drill.id, existing == null ? concept : existing + " · " + concept);
            }
        }
        return out;
    }

    /** Guided suggestions lead with drill concepts (the teachable ideas), tracks after. */
    void addConceptSuggestions(List<String> names) {
        if (names == null) return;
        List<String> merged = new ArrayList<>();
        for (String name : names) {
            if (name != null && !name.trim().isEmpty() && !merged.contains(name)) merged.add(name);
        }
        for (String existing : concepts) if (!merged.contains(existing)) merged.add(existing);
        concepts.clear();
        concepts.addAll(merged);
    }

    /** Notebook entries (store key {@code notebook.entries}: [{text, tags, created}]). */
    void addNotebook(JSONArray notes) {
        if (notes == null) return;
        for (int i = 0; i < notes.length(); i++) {
            JSONObject note = notes.optJSONObject(i);
            if (note == null) continue;
            String text = safe(note, "text");
            if (text.isEmpty()) continue;
            String tags = safe(note, "tags");
            entries.add(new Entry(Kind.NOTE, "note-" + i,
                    tags.isEmpty() ? "Coaching note" : tags,
                    "Football Notebook", text + " " + tags, "", -1));
        }
    }

    /**
     * Reader notes for one lesson (store key {@code reader.notes.<lessonId>}: a JSON object
     * keyed by paragraph index). Values are note strings; an object value with a text field
     * is read defensively so a format change degrades to fewer hits, never a crash.
     */
    void addReaderNotes(String lessonId, String lessonTitle, JSONObject notesByParagraph) {
        if (notesByParagraph == null || lessonId == null || lessonId.isEmpty()) return;
        java.util.Iterator<String> keys = notesByParagraph.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            Object value = notesByParagraph.opt(key);
            String text = "";
            if (value instanceof String) text = (String) value;
            else if (value instanceof JSONObject) text = safe((JSONObject) value, "text");
            if (text == null || text.trim().isEmpty()) continue;
            entries.add(new Entry(Kind.READER_NOTE, "reader-" + lessonId + "-" + key,
                    lessonTitle == null || lessonTitle.isEmpty() ? "Reader note" : lessonTitle,
                    "Reader note", text, lessonId, -1));
        }
    }

    /** A written lesson answer (store key {@code answer.<lessonId>}). */
    void addAnswer(String lessonId, String lessonTitle, String answer) {
        if (lessonId == null || lessonId.isEmpty() || answer == null || answer.trim().isEmpty()) return;
        entries.add(new Entry(Kind.ANSWER, "answer-" + lessonId,
                lessonTitle == null || lessonTitle.isEmpty() ? "Lesson response" : lessonTitle,
                "Your lesson response", answer, lessonId, -1));
    }

    /** Study matches (bundled catalogue; titles, teams, competition, channel, note). */
    void addMatches(List<StudyMatches.Match> matches) {
        if (matches == null) return;
        for (StudyMatches.Match match : matches) {
            if (match == null) continue;
            StringBuilder body = new StringBuilder();
            append(body, match.home);
            append(body, match.away);
            append(body, match.competition);
            append(body, match.channel);
            append(body, match.note);
            append(body, match.kindLabel());
            entries.add(new Entry(Kind.MATCH, match.id, match.title(),
                    (match.competition.isEmpty() ? match.kindLabel()
                            : match.competition + " · " + match.kindLabel()),
                    body.toString(), "", -1));
        }
    }

    /* ---------------- search ---------------- */

    /**
     * Ranked hits for a query, grouped by the caller. Every query token must match
     * somewhere (title, subtitle or body) — a half-matching result is noise, and the
     * empty state has the nearest-concept path for near misses instead.
     */
    List<Hit> search(String query, int limit) {
        List<Hit> hits = new ArrayList<>();
        List<String> tokens = tokens(query);
        if (tokens.isEmpty()) return hits;
        String phrase = normalize(query == null ? "" : query.trim());
        for (Entry entry : entries) {
            int score = score(entry, tokens, phrase);
            if (score > 0) hits.add(new Hit(entry, score));
        }
        hits.sort(Comparator.comparingInt((Hit h) -> -h.score)
                .thenComparingInt(h -> h.entry.kind.ordinal())
                .thenComparing(h -> h.entry.title, String.CASE_INSENSITIVE_ORDER));
        if (limit > 0 && hits.size() > limit) return new ArrayList<>(hits.subList(0, limit));
        return hits;
    }

    private static int score(Entry entry, List<String> tokens, String phrase) {
        int score = 0;
        if (!phrase.isEmpty() && entry.titleNorm.contains(phrase)) score += 100;
        for (String token : tokens) {
            int best = 0;
            if (hasTokenPrefix(entry.titleNorm, token)) best = Math.max(best, 40);
            else if (entry.titleNorm.contains(token)) best = Math.max(best, 25);
            if (entry.subtitleNorm.contains(token)) best = Math.max(best, 15);
            if (entry.bodyNorm.contains(token)) best = Math.max(best, 8);
            if (best == 0) return 0; // AND semantics: every token must land somewhere
            score += best;
        }
        // Lessons are the curriculum spine; a tie goes to the lesson over its own notes.
        if (entry.kind == Kind.LESSON) score += 2;
        return score;
    }

    private static boolean hasTokenPrefix(String normalized, String token) {
        for (String word : normalized.split(" ")) {
            if (word.startsWith(token)) return true;
        }
        return false;
    }

    /**
     * The nearest thing to a query that found nothing: best token overlap against titles
     * and concepts, with a small edit-distance allowance for typos ("presing" -&gt; pressing).
     * Returns null when nothing is plausibly near — the empty state then says so plainly.
     */
    Entry nearest(String query) {
        List<String> tokens = tokens(query);
        if (tokens.isEmpty()) return null;
        Entry best = null;
        int bestScore = 0;
        for (Entry entry : entries) {
            int score = 0;
            for (String token : tokens) {
                if (entry.titleNorm.contains(token) || entry.subtitleNorm.contains(token)) score += 3;
                else if (entry.bodyNorm.contains(token)) score += 1;
                else if (nearToken(entry.titleNorm, token)) score += 2;
            }
            if (entry.kind == Kind.LESSON) score += 1; // prefer teaching the lesson
            if (score > bestScore) { bestScore = score; best = entry; }
        }
        return bestScore >= 2 ? best : null;
    }

    private static boolean nearToken(String normalizedTitle, String token) {
        if (token.length() < 4) return false;
        for (String word : normalizedTitle.split(" ")) {
            if (Math.abs(word.length() - token.length()) <= 2 && editDistance(word, token) <= 2) {
                return true;
            }
        }
        return false;
    }

    static int editDistance(String a, String b) {
        int[] previous = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) previous[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            int[] current = new int[b.length() + 1];
            current[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                current[j] = Math.min(Math.min(current[j - 1] + 1, previous[j] + 1), previous[j - 1] + cost);
            }
            previous = current;
        }
        return previous[b.length()];
    }

    /**
     * The prove-it check for a result: the entry's own lesson question, or its owning
     * lesson's question for reader notes and answers. Null means no check data exists —
     * the screen must say that, never invent a question.
     */
    Check proveIt(Entry entry) {
        if (entry == null || entry.locked) return null;
        if (entry.check != null) return entry.check;
        Entry owner = lessonById.get(entry.lessonId);
        return owner == null || owner.locked ? null : owner.check;
    }

    /* ---------------- history + fading guidance ---------------- */

    /** Record a query at the front of the history, de-duplicated, capped. Pure: caller persists. */
    static List<String> recordHistory(List<String> history, String query, int cap) {
        List<String> out = new ArrayList<>();
        String trimmed = query == null ? "" : query.trim();
        if (!trimmed.isEmpty()) out.add(trimmed);
        if (history != null) {
            for (String past : history) {
                if (past == null || past.trim().isEmpty()) continue;
                if (past.trim().equalsIgnoreCase(trimmed)) continue;
                out.add(past.trim());
                if (cap > 0 && out.size() >= cap) break;
            }
        }
        if (cap > 0 && out.size() > cap) return new ArrayList<>(out.subList(0, cap));
        return out;
    }

    static List<String> decodeHistory(String raw) {
        List<String> out = new ArrayList<>();
        if (raw == null || raw.trim().isEmpty()) return out;
        try {
            JSONArray array = new JSONArray(raw);
            for (int i = 0; i < array.length(); i++) {
                String value = array.optString(i, "");
                if (!value.trim().isEmpty()) out.add(value.trim());
            }
        } catch (Exception ignored) {
            // A corrupt history is an empty history, never a crash on the search screen.
        }
        return out;
    }

    static String encodeHistory(List<String> history) {
        JSONArray array = new JSONArray();
        if (history != null) for (String query : history) array.put(query);
        return array.toString();
    }

    /**
     * How many guided suggestions to show. Guidance fades as search mastery grows:
     * a new searcher gets the full guided row, a learner who has proved concepts from
     * search repeatedly gets none — the field is theirs. Prove-it completions count
     * double-weight against plain searches because proving is the mastery signal.
     */
    static int suggestionLimit(int searches, int proveIts) {
        int mastery = Math.max(0, searches) + 2 * Math.max(0, proveIts);
        if (mastery >= 30) return 0;
        if (mastery >= 15) return 3;
        if (mastery >= 6) return 5;
        return 8;
    }

    /* ---------------- text helpers ---------------- */

    /** Lowercase, diacritic-free, punctuation-collapsed form used for every match. */
    static String normalize(String value) {
        if (value == null) return "";
        String decomposed = Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "");
        return decomposed.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", " ")
                .trim()
                .replaceAll(" +", " ");
    }

    static List<String> tokens(String query) {
        String normalized = normalize(query == null ? "" : query);
        List<String> out = new ArrayList<>();
        if (normalized.isEmpty()) return out;
        for (String token : normalized.split(" ")) if (!token.isEmpty()) out.add(token);
        return out;
    }

    /** A short body excerpt around the first matching token, for the result row. */
    static String snippet(Entry entry, String query, int maxChars) {
        if (entry == null || entry.body.isEmpty()) return "";
        String body = entry.body.replaceAll("\\s+", " ").trim();
        if (body.length() <= maxChars) return body;
        String lower = body.toLowerCase(Locale.ROOT);
        int at = -1;
        for (String token : tokens(query)) {
            at = lower.indexOf(token);
            if (at >= 0) break;
        }
        if (at < 0) return body.substring(0, maxChars).trim() + "…";
        int start = Math.max(0, at - maxChars / 3);
        int end = Math.min(body.length(), start + maxChars);
        return (start > 0 ? "…" : "") + body.substring(start, end).trim()
                + (end < body.length() ? "…" : "");
    }

    /** optString that never returns the literal "null" for a JSON-null field (Android quirk). */
    private static String safe(JSONObject object, String key) {
        if (object == null || object.isNull(key)) return "";
        String value = object.optString(key, "");
        return value == null ? "" : value.trim();
    }

    private static String firstNonEmpty(String... values) {
        for (String value : values) if (value != null && !value.trim().isEmpty()) return value.trim();
        return "";
    }

    private static void append(StringBuilder body, String value) {
        if (value == null || value.trim().isEmpty()) return;
        if (body.length() > 0) body.append(' ');
        body.append(value.trim());
    }
}
