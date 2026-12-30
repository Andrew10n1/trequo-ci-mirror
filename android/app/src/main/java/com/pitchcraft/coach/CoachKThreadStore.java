package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Coach K Socratic thread, first slice (12 Dec 2026). Pure logic over
 * {@link KeyValueStore}: no Android, no network.
 *
 * <p>What this fixes: Coach K was stateless — {@code CoachApi} sent exactly
 * [system, user] and the only persistence was one overwritten
 * {@code coach.last}, although {@code api/tutor.js} already accepts the last
 * 12 non-system messages. This store persists one thread per context
 * (messages with timestamps, the learner's attempt, the revision), files a
 * revision as competency evidence with a deterministic rubric, and holds the
 * visible, editable/deletable "what Coach K remembers" entries.
 *
 * <p>Honesty rules, enforced here rather than in copy alone:
 * <ul>
 *   <li>Memory entries are verbatim text the learner explicitly saved (or a
 *       filed revision they chose to remember). Nothing is silently inferred;
 *       weak axes are read only from filed evidence rows.</li>
 *   <li>Memory is folded into the sent context only by the caller under the
 *       existing share-notes consent ({@code coach.share.v3}); this class
 *       only formats it.</li>
 *   <li>The rubric is a deterministic presence check over the revision text
 *       (cue named, evidence cited, alternative considered, what-would-change
 *       stated), labelled an estimate — never an AI grade. The assessor call
 *       is not wired in this slice; the learner's self-rating is stored
 *       labelled as a self-rating.</li>
 *   <li>A challenger reply is shown with sections only when the four
 *       headings are really present; otherwise it stays a plain reply,
 *       labelled as such. Structure is never fabricated.</li>
 * </ul>
 *
 * <p>Scaffolding fade (three stages: 1 GUIDED worked example, 2 TRY OWN
 * attempt + revision unaided, 3 FEEDBACK challenge / rubric / evidence):
 * the worked example is full while fewer than 2 revisions are filed, short
 * (headings only) at 2–4 filed revisions, and a one-line reminder from 5.
 * The count is filed evidence, so the fade follows demonstrated work, not
 * time or opens.
 */
final class CoachKThreadStore {
    static final int MAX_HISTORY_MESSAGES = 12;
    static final int MAX_STORED_MESSAGES = 60;
    static final String EVIDENCE_KEY = "coachk.evidence.v1";
    static final String MEMORY_KEY = "coachk.memory.v1";
    private static final String THREAD_PREFIX = "coachk.thread.v1.";

    /** Modes api/tutor.js knows (MODES). Anything else must not be sent or shown. */
    private static final Set<String> KNOWN_MODES = new HashSet<>(Arrays.asList(
            "tutor", "coachk", "assessor", "practice-assessor", "cycle-assessor",
            "analyst", "challenger", "session-designer", "scout", "game-model",
            "performance-mentor", "reflective-coach"));

    private final KeyValueStore kv;

    CoachKThreadStore(KeyValueStore kv) {
        this.kv = kv;
    }

    /**
     * Mode-true label rule: the mode shown on screen and the mode sent are
     * the same value, produced here. Unknown/blank modes fall back to
     * "tutor" (the proxy rejects unknown modes with 400), never to a label
     * the request does not carry.
     */
    static String normalizeMode(String mode) {
        if (mode == null) return "tutor";
        String m = mode.trim().toLowerCase(Locale.ROOT);
        return KNOWN_MODES.contains(m) ? m : "tutor";
    }

    // ---- thread -------------------------------------------------------

    static final class Message {
        final String role; // "user" or "assistant"
        final String kind; // "question", "attempt", "challenge", "revision"
        final String text;
        final long atMillis;

        Message(String role, String kind, String text, long atMillis) {
            this.role = role;
            this.kind = kind;
            this.text = text == null ? "" : text;
            this.atMillis = atMillis;
        }
    }

    static final class Thread {
        final String contextKey;
        final List<Message> messages = new ArrayList<>();
        String attempt = "";
        long attemptAtMillis = 0;
        String revision = "";
        long revisionAtMillis = 0;
        int selfRating = 0; // 1..5, 0 = not rated; always labelled a self-rating
        /** True when a saved thread existed but could not be read (slice B):
         *  the screen says so instead of silently presenting an empty thread. */
        boolean unreadableSavedThread = false;

        Thread(String contextKey) {
            this.contextKey = contextKey == null ? "" : contextKey;
        }
    }

    private String threadKey(String contextKey) {
        // Context keys carry titles; hash so the store key stays bounded.
        return THREAD_PREFIX + Integer.toHexString((contextKey == null ? "" : contextKey).hashCode());
    }

    Thread load(String contextKey) {
        Thread thread = new Thread(contextKey);
        if (kv == null) return thread;
        String raw = kv.get(threadKey(contextKey), "{}");
        try {
            JSONObject root = new JSONObject(raw);
            thread.attempt = stringField(root, "attempt");
            thread.attemptAtMillis = root.optLong("attemptAt", 0);
            thread.revision = stringField(root, "revision");
            thread.revisionAtMillis = root.optLong("revisionAt", 0);
            // Only 0 (unrated) or 1..5 are real self-ratings; anything else
            // in a saved copy reads as unrated rather than showing e.g. 7/5.
            int savedRating = root.optInt("selfRating", 0);
            thread.selfRating = savedRating >= 1 && savedRating <= 5 ? savedRating : 0;
            JSONArray messages = root.optJSONArray("messages");
            for (int i = 0; messages != null && i < messages.length(); i++) {
                JSONObject m = messages.optJSONObject(i);
                if (m == null) continue;
                String role = stringField(m, "role");
                if (!"user".equals(role) && !"assistant".equals(role)) continue;
                thread.messages.add(new Message(role, stringField(m, "kind"),
                        stringField(m, "text"), m.optLong("at", 0)));
            }
        } catch (Exception ignored) {
            // A corrupt thread reads as empty; it never blocks the screen.
            // Flag it when something was actually saved, so the empty state
            // is honest and the next save replacing it is no surprise.
            thread.unreadableSavedThread = raw != null
                    && !raw.trim().isEmpty() && !"{}".equals(raw.trim());
        }
        return thread;
    }

    void save(Thread thread) {
        if (kv == null || thread == null) return;
        try {
            JSONArray messages = new JSONArray();
            int from = Math.max(0, thread.messages.size() - MAX_STORED_MESSAGES);
            for (int i = from; i < thread.messages.size(); i++) {
                Message m = thread.messages.get(i);
                messages.put(new JSONObject().put("role", m.role).put("kind", m.kind)
                        .put("text", m.text).put("at", m.atMillis));
            }
            JSONObject root = new JSONObject()
                    .put("contextKey", thread.contextKey)
                    .put("messages", messages)
                    .put("attempt", thread.attempt).put("attemptAt", thread.attemptAtMillis)
                    .put("revision", thread.revision).put("revisionAt", thread.revisionAtMillis)
                    .put("selfRating", thread.selfRating);
            kv.put(threadKey(thread.contextKey), root.toString());
        } catch (Exception ignored) {
            // Persistence failure must not crash the column; the in-memory
            // thread still shows for this visit.
        }
    }

    void append(Thread thread, String role, String kind, String text, long atMillis) {
        if (thread == null || text == null || text.trim().isEmpty()) return;
        // Idempotent save: the screen appends the question before asking and
        // invites a retry with the same text after a failure, and Save
        // attempt can be tapped again unchanged. A consecutive identical
        // role+kind+text is that retry/re-save, not a new turn — recording
        // it again would duplicate the thread on screen and waste the
        // capped history sent with the next request. The same text after
        // a different message, or under a different kind, is a real turn
        // and is kept.
        if (!thread.messages.isEmpty()) {
            Message last = thread.messages.get(thread.messages.size() - 1);
            if (last.role.equals(role) && last.kind.equals(kind)
                    && last.text.equals(text.trim())) return;
        }
        thread.messages.add(new Message(role, kind, text.trim(), atMillis));
        // Keep the in-memory thread at the stored cap: otherwise the count
        // on screen grows past what a reload keeps, and messages vanish
        // silently between visits.
        while (thread.messages.size() > MAX_STORED_MESSAGES) thread.messages.remove(0);
        save(thread);
    }

    /**
     * Next self-rating when the rating control is tapped: unrated (0)
     * steps up through 1..5, and tapping at 5 clears back to unrated (0)
     * instead of wrapping to 1 — a rating the learner set by accident, or
     * no longer wants, must be removable without filing a fake 1. An
     * out-of-range value (corrupt saved copy) also clears to unrated.
     */
    static int nextSelfRating(int current) {
        return current >= 0 && current < 5 ? current + 1 : 0;
    }

    /** One on-screen thread row: a message plus how many identical
     *  consecutive saved copies it stands for (1 = no duplicates). */
    static final class DisplayMessage {
        final Message message;
        final int repeats;

        DisplayMessage(Message message, int repeats) {
            this.message = message;
            this.repeats = repeats;
        }
    }

    /**
     * Thread rows for display, oldest first, with consecutive duplicates
     * (same role + kind + text, e.g. saved before {@link #append} became
     * idempotent) collapsed into one row carrying the copy count. Display
     * only: the thread and its saved copy are never rewritten, so no
     * saved turn is deleted by looking at the screen. The same text after
     * a different message, or under a different role/kind, is a real turn
     * and stays its own row.
     */
    static List<DisplayMessage> displayMessages(Thread thread) {
        List<DisplayMessage> out = new ArrayList<>();
        if (thread == null) return out;
        for (Message m : thread.messages) {
            if (!out.isEmpty()) {
                DisplayMessage last = out.get(out.size() - 1);
                if (last.message.role.equals(m.role) && last.message.kind.equals(m.kind)
                        && last.message.text.trim().equals(m.text.trim())) {
                    out.set(out.size() - 1, new DisplayMessage(last.message, last.repeats + 1));
                    continue;
                }
            }
            out.add(new DisplayMessage(m, 1));
        }
        return out;
    }

    /**
     * History for the next request as [role, text] pairs, oldest first,
     * capped so history + the new question stays within the proxy's
     * 12 non-system messages.
     */
    static List<String[]> historyForRequest(Thread thread) {
        List<String[]> out = new ArrayList<>();
        if (thread == null) return out;
        int cap = MAX_HISTORY_MESSAGES - 1;
        int from = Math.max(0, thread.messages.size() - cap);
        for (int i = from; i < thread.messages.size(); i++) {
            Message m = thread.messages.get(i);
            // Threads saved before append became idempotent can already
            // hold consecutive duplicates from a retried ask; do not send
            // the same turn twice or let it eat the history cap.
            if (!out.isEmpty()) {
                String[] prev = out.get(out.size() - 1);
                if (prev[0].equals(m.role) && prev[1].equals(m.text)) continue;
            }
            out.add(new String[]{m.role, m.text});
        }
        return out;
    }

    // ---- worked example + fade ----------------------------------------

    enum Scaffold { FULL, SHORT, REMINDER }

    Scaffold scaffold() {
        int filed = evidence().size();
        if (filed >= 5) return Scaffold.REMINDER;
        if (filed >= 2) return Scaffold.SHORT;
        return Scaffold.FULL;
    }

    /**
     * Stage 1 GUIDED: a worked example of the reasoning move (not of this
     * moment's answer), length set by {@link #scaffold()}. Deterministic,
     * authored here, labelled as an example — it makes no claim about the
     * learner's moment.
     */
    String workedExample() {
        switch (scaffold()) {
            case REMINDER:
                return "Reasoning move: cue → claim → rival explanation → what would change it.";
            case SHORT:
                return "Worked example (short form — it fades as your filed revisions grow):\n"
                        + "1. Cue: name what you actually saw.\n"
                        + "2. Claim: say what you think it means.\n"
                        + "3. Rival: give the strongest other explanation of the same cue.\n"
                        + "4. Settling evidence: name what would change your mind.";
            default:
                return "Worked example of the reasoning move (a made-up moment, not yours):\n"
                        + "Cue: \"Their far-side winger kept receiving with his back to our full-back.\"\n"
                        + "Claim: \"So our rest-defence was too narrow to cover the switch.\"\n"
                        + "Rival: \"Or their 10 was deliberately dragging our pivot away first — "
                        + "the width was created, not given.\"\n"
                        + "Settling evidence: \"If the receptions stop when our pivot stays home, "
                        + "the rival wins; if they continue, the narrow rest-defence is the cause.\"\n"
                        + "Your attempt below uses the same four moves on your moment. "
                        + "This example shortens as you file revisions.";
        }
    }

    // ---- deterministic rubric + evidence filing ------------------------

    static final class Rubric {
        final boolean cueNamed;
        final boolean evidenceCited;
        final boolean alternativeConsidered;
        final boolean settlingEvidenceStated;

        Rubric(boolean cue, boolean evidence, boolean alternative, boolean settling) {
            this.cueNamed = cue;
            this.evidenceCited = evidence;
            this.alternativeConsidered = alternative;
            this.settlingEvidenceStated = settling;
        }

        int score() {
            return (cueNamed ? 1 : 0) + (evidenceCited ? 1 : 0)
                    + (alternativeConsidered ? 1 : 0) + (settlingEvidenceStated ? 1 : 0);
        }

        String label() {
            return "Deterministic rubric (app rules, not an AI grade): " + score() + "/4 — "
                    + "cue " + mark(cueNamed) + ", evidence " + mark(evidenceCited)
                    + ", alternative " + mark(alternativeConsidered)
                    + ", what-would-change-it " + mark(settlingEvidenceStated)
                    + ". A presence check over your words; it cannot judge whether the reading is right.";
        }

        private static String mark(boolean present) {
            return present ? "named" : "missing";
        }
    }

    /** Presence heuristics over the revision text. Deliberately simple and labelled. */
    static Rubric rubricFor(String revision) {
        String t = revision == null ? "" : revision.toLowerCase(Locale.ROOT);
        boolean cue = containsAny(t, "cue", "saw", "noticed", "observed", "when ", "because");
        boolean evidence = containsAny(t, "evidence", "count", "times", "minute", "data",
                "recorded", "logged", "example", "sequence");
        boolean alternative = containsAny(t, "alternative", "rival", "or ", "instead",
                "other explanation", "could also", "rather than");
        boolean settling = containsAny(t, "would change", "change my mind", "if ", "unless",
                "settles", "disprove", "test");
        return new Rubric(cue, evidence, alternative, settling);
    }

    private static boolean containsAny(String text, String... needles) {
        for (String needle : needles) if (text.contains(needle)) return true;
        return false;
    }

    static final class Evidence {
        final String contextKey;
        final String revision;
        final int rubricScore;
        final int selfRating;
        final long atMillis;

        Evidence(String contextKey, String revision, int rubricScore, int selfRating, long atMillis) {
            this.contextKey = contextKey;
            this.revision = revision;
            this.rubricScore = rubricScore;
            this.selfRating = selfRating;
            this.atMillis = atMillis;
        }
    }

    List<Evidence> evidence() {
        List<Evidence> out = new ArrayList<>();
        if (kv == null) return out;
        try {
            JSONArray rows = new JSONArray(kv.get(EVIDENCE_KEY, "[]"));
            for (int i = 0; i < rows.length(); i++) {
                JSONObject r = rows.optJSONObject(i);
                if (r == null) continue;
                out.add(new Evidence(stringField(r, "contextKey"), stringField(r, "revision"),
                        r.optInt("rubric", 0), r.optInt("selfRating", 0), r.optLong("at", 0)));
            }
        } catch (Exception ignored) {
            // Corrupt evidence reads as none rather than crashing.
        }
        return out;
    }

    /**
     * Stage 3 FEEDBACK filing: the revision becomes a competency-evidence
     * row (revision verbatim + deterministic rubric + self-rating labelled
     * as such). No assessor call is wired in this slice, so no AI score is
     * stored or implied.
     */
    Evidence fileRevision(Thread thread, long atMillis) {
        if (thread == null || thread.revision.trim().isEmpty()) return null;
        Rubric rubric = rubricFor(thread.revision);
        Evidence row = new Evidence(thread.contextKey, thread.revision.trim(),
                rubric.score(), thread.selfRating, atMillis);
        if (kv != null) {
            try {
                JSONArray rows = new JSONArray(kv.get(EVIDENCE_KEY, "[]"));
                rows.put(new JSONObject().put("contextKey", row.contextKey)
                        .put("revision", row.revision).put("rubric", row.rubricScore)
                        .put("selfRating", row.selfRating).put("at", row.atMillis)
                        .put("source", "coachk-thread-revision")
                        .put("scoring", "deterministic-rubric+self-rating; no assessor call"));
                kv.put(EVIDENCE_KEY, rows.toString());
            } catch (Exception ignored) {
                // Filing failure returns the row for display; nothing is faked as stored.
            }
        }
        return row;
    }

    /**
     * Weak axes from stored evidence only: rubric dimensions most often
     * missing across filed revisions. Empty when nothing is filed — never
     * inferred from opens, time or unfiled text.
     */
    List<String> weakAxes() {
        List<Evidence> rows = evidence();
        if (rows.isEmpty()) return Collections.emptyList();
        int[] missing = new int[4];
        for (Evidence row : rows) {
            Rubric r = rubricFor(row.revision);
            if (!r.cueNamed) missing[0]++;
            if (!r.evidenceCited) missing[1]++;
            if (!r.alternativeConsidered) missing[2]++;
            if (!r.settlingEvidenceStated) missing[3]++;
        }
        String[] names = {"naming the cue", "citing evidence",
                "considering an alternative", "stating what would change it"};
        List<String> out = new ArrayList<>();
        for (int i = 0; i < names.length; i++) {
            if (missing[i] * 2 >= rows.size() && missing[i] > 0) {
                out.add(names[i] + " (missing in " + missing[i] + " of " + rows.size()
                        + " filed revisions)");
            }
        }
        return out;
    }

    // ---- visible memory ------------------------------------------------

    static final class MemoryEntry {
        final String id;
        final String text; // verbatim, learner-saved
        final String source;
        final long atMillis;

        MemoryEntry(String id, String text, String source, long atMillis) {
            this.id = id;
            this.text = text;
            this.source = source;
            this.atMillis = atMillis;
        }
    }

    List<MemoryEntry> memory() {
        List<MemoryEntry> out = new ArrayList<>();
        if (kv == null) return out;
        try {
            JSONArray rows = new JSONArray(kv.get(MEMORY_KEY, "[]"));
            for (int i = 0; i < rows.length(); i++) {
                JSONObject r = rows.optJSONObject(i);
                if (r == null) continue;
                out.add(new MemoryEntry(stringField(r, "id"), stringField(r, "text"),
                        stringField(r, "source"), r.optLong("at", 0)));
            }
        } catch (Exception ignored) {
            // Corrupt memory reads as none.
        }
        return out;
    }

    private void saveMemory(List<MemoryEntry> entries) {
        if (kv == null) return;
        try {
            JSONArray rows = new JSONArray();
            for (MemoryEntry e : entries) {
                rows.put(new JSONObject().put("id", e.id).put("text", e.text)
                        .put("source", e.source).put("at", e.atMillis));
            }
            kv.put(MEMORY_KEY, rows.toString());
        } catch (Exception e) {
                android.util.Log.w("TrequoCode", "Coach K memory entries not saved: "
                        + e.getClass().getSimpleName());
            }
    }

    /** Only an explicit learner action calls this; text is stored verbatim. */
    MemoryEntry remember(String text, String source, long atMillis) {
        if (text == null || text.trim().isEmpty()) return null;
        List<MemoryEntry> entries = memory();
        // Idempotent like append: remembering the same conclusion from the
        // same source again (the button is recreated after the repaint)
        // returns the existing entry instead of storing and later sending
        // the same memory twice. The same text saved from a different
        // source is a separate, labelled entry and is kept.
        String wantedSource = source == null ? "saved by you" : source;
        for (MemoryEntry existing : entries) {
            if (existing.text.equals(text.trim()) && existing.source.equals(wantedSource)) {
                return existing;
            }
        }
        MemoryEntry entry = new MemoryEntry("m" + atMillis + "-" + entries.size(),
                text.trim(), wantedSource, atMillis);
        entries.add(entry);
        saveMemory(entries);
        return entry;
    }

    boolean editMemory(String id, String newText) {
        if (newText == null || newText.trim().isEmpty()) return false;
        List<MemoryEntry> entries = memory();
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).id.equals(id)) {
                MemoryEntry old = entries.get(i);
                entries.set(i, new MemoryEntry(old.id, newText.trim(),
                        old.source + "; edited by you", old.atMillis));
                saveMemory(entries);
                return true;
            }
        }
        return false;
    }

    boolean deleteMemory(String id) {
        List<MemoryEntry> entries = memory();
        boolean removed = entries.removeIf(e -> e.id.equals(id));
        if (removed) saveMemory(entries);
        return removed;
    }

    /**
     * The memory block for the sent context. The caller appends this ONLY
     * under the existing share-notes consent; with consent off it must not
     * be sent. Verbatim entries plus weak axes from filed evidence, each
     * labelled with its source so the model cannot mistake them for facts
     * about a match.
     */
    String memoryContext() {
        List<MemoryEntry> entries = memory();
        List<String> weak = weakAxes();
        if (entries.isEmpty() && weak.isEmpty()) return "";
        StringBuilder out = new StringBuilder(
                "\nWhat Coach K remembers (saved by the learner, verbatim; "
                        + "weak axes counted from filed revisions only):\n");
        for (MemoryEntry e : entries) out.append("- \"").append(clip(e.text, 300)).append("\"\n");
        for (String axis : weak) out.append("- Often missing: ").append(axis).append("\n");
        return out.toString();
    }

    // ---- structured challenger reply -----------------------------------

    static final String[] SECTION_HEADINGS = {
            "Counter-argument", "Evidence that would change it", "Alternative", "Settling question"};

    static final class Sections {
        final boolean structured;
        final List<String[]> parts; // [heading, body] when structured
        final String plain; // original reply when not structured

        private Sections(boolean structured, List<String[]> parts, String plain) {
            this.structured = structured;
            this.parts = parts;
            this.plain = plain;
        }
    }

    /**
     * Parse the four challenger sections only when every heading is really
     * present, in order, with a non-empty body. Any miss returns the plain
     * reply so the screen can label it "plain reply — sections not
     * returned" instead of fabricating structure.
     */
    static Sections parseSections(String reply) {
        String text = reply == null ? "" : reply;
        int[] starts = new int[SECTION_HEADINGS.length];
        int searchFrom = 0;
        for (int i = 0; i < SECTION_HEADINGS.length; i++) {
            int at = indexOfHeading(text, SECTION_HEADINGS[i], searchFrom);
            if (at < 0) return new Sections(false, Collections.<String[]>emptyList(), text);
            starts[i] = at;
            searchFrom = at + SECTION_HEADINGS[i].length();
        }
        List<String[]> parts = new ArrayList<>();
        for (int i = 0; i < SECTION_HEADINGS.length; i++) {
            int bodyStart = starts[i] + SECTION_HEADINGS[i].length();
            // Skip a single heading separator (":", "-", "—") and whitespace.
            while (bodyStart < text.length()
                    && ":—- \t\r\n".indexOf(text.charAt(bodyStart)) >= 0) bodyStart++;
            int bodyEnd = i + 1 < SECTION_HEADINGS.length ? starts[i + 1] : text.length();
            String body = text.substring(bodyStart, bodyEnd).trim();
            if (body.isEmpty()) return new Sections(false, Collections.<String[]>emptyList(), text);
            parts.add(new String[]{SECTION_HEADINGS[i], body});
        }
        return new Sections(true, parts, text);
    }

    private static int indexOfHeading(String text, String heading, int from) {
        String lower = text.toLowerCase(Locale.ROOT);
        String needle = heading.toLowerCase(Locale.ROOT);
        int at = lower.indexOf(needle, from);
        while (at >= 0) {
            boolean lineStart = at == 0 || "\n#*-> \t".indexOf(text.charAt(at - 1)) >= 0;
            if (lineStart) return at;
            at = lower.indexOf(needle, at + 1);
        }
        return -1;
    }

    /** Instruction appended for challenger mode so sections can be parsed honestly. */
    static String challengerFormatInstruction() {
        return "Reply with exactly these four headed sections, in this order: "
                + "\"Counter-argument:\", \"Evidence that would change it:\", "
                + "\"Alternative:\", \"Settling question:\". ";
    }

    // ---- helpers --------------------------------------------------------

    /** optString returns "null" for JSON null on Android; never use it here. */
    private static String stringField(JSONObject object, String key) {
        Object value = object == null ? null : object.opt(key);
        return value instanceof String ? (String) value : "";
    }

    private static String clip(String value, int limit) {
        return value.length() <= limit ? value : value.substring(0, limit) + "…";
    }
}
