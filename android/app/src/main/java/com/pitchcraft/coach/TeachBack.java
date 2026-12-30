package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Reader teach-back: after a lesson, the learner teaches the concept back in his own words
 * (teach-back + quiz debrief lane, 12 Dec 2026). Typed only — there is no voice path in the
 * reader today, and this class does not claim one.
 *
 * <p>Learning model: 1 GUIDED (first teach-backs: a worked example plus sentence starters) →
 * 2 TRY ON MY OWN (starters only, then unaided) → 3 FEEDBACK. Scaffolding fades by the number
 * of teach-backs already committed on this device ({@link #scaffoldFor(int)}), never by a
 * score, so a weak attempt does not trap the learner in guided mode.
 *
 * <p>Grading is a DETERMINISTIC rubric, labelled as such wherever shown: key-idea coverage
 * against the lesson's own {@code teachingPoints}, possible-misconception flags (word match
 * against the lesson's authored {@code failureModes}, plus absolute-claim words), whether an
 * example is given, and whether a coaching application is stated. It is a machine check that
 * the teach-back refers to the lesson's ideas — not a judgement of quality. The Coach K
 * challenge is a separate, labelled AI handoff ({@link #coachKPrompt}); with no endpoint the
 * prompt is shown for the learner to take to Coach K, and no reply is ever invented here.
 *
 * <p>Feedback cites the learner's own words (the sentence that carried each covered idea),
 * names the gaps, and ends with one concrete next step. Every committed teach-back is recorded
 * as portfolio evidence ({@link #KEY}); a weak one schedules one retrieval retry through
 * {@link RetrievalRetry} (day-scale: tomorrow, so it counts as a fresh first attempt).
 *
 * <p>Pure Java, no Android classes. JSON reads guard {@code isNull} before {@code optString}:
 * on Android {@code optString} of a JSON-null field returns the literal string "null".
 */
final class TeachBack {

    static final String KEY = "teachback.evidence.v1";
    static final int MAX_ENTRIES = 200;
    static final int MAX_TEXT = 4000;

    /** Scaffolding levels, fading with committed teach-backs. */
    static final int GUIDED = 0;
    static final int STARTERS = 1;
    static final int UNAIDED = 2;

    /** Below this key-idea coverage (or with no example and no application) a teach-back is weak. */
    static final double WEAK_COVERAGE = 0.5;

    private static final String[] EXAMPLE_MARKERS = {
            "for example", "e.g", "example:", "in a match", "in the match", "last match",
            "when we played", "when the opponent", "im spiel", "beispiel", "zum beispiel"};
    private static final String[] APPLICATION_MARKERS = {
            "i would", "in training", "training session", "session plan", "drill", "exercise",
            "coach my", "tell my", "tell the", "ask my", "ask the players", "im training",
            "trainingseinheit", "übung"};
    private static final String[] ABSOLUTE_WORDS = {
            "always", "never", "every time", "guaranteed", "immer", "nie", "niemals"};

    private TeachBack() {
    }

    // ---------------------------------------------------------------- scaffolding

    /** GUIDED for the first two teach-backs, STARTERS for the next three, then UNAIDED. */
    static int scaffoldFor(int committedCount) {
        if (committedCount < 2) return GUIDED;
        if (committedCount < 5) return STARTERS;
        return UNAIDED;
    }

    static String scaffoldLabel(int scaffold) {
        if (scaffold == GUIDED) return "Guided — worked example and sentence starters";
        if (scaffold == STARTERS) return "Sentence starters only";
        return "Unaided — your own words, no starters";
    }

    /**
     * The worked example shown while GUIDED. It teaches a generic idea (labelled hypothetical,
     * not this lesson's answer) so the learner sees the shape without copying content. Wade's
     * wording is exact where it appears: "Depth in attack", "Control and restraint".
     */
    static String workedExample() {
        return "Worked example (hypothetical — a different topic, so you can see the shape):\n"
                + "\"Depth in attack means we always keep a player beyond the ball, so the "
                + "opponent cannot squeeze up. For example, when our winger cuts inside, the "
                + "full-back holds the far side high. In training I would freeze the picture and "
                + "ask the far-side player what he is giving the team. The trade-off is Control "
                + "and restraint: depth without cover behind the ball leaves us open.\"\n"
                + "Notice: the idea in his own words, one match example, one coaching action, "
                + "and the cost named.";
    }

    static List<String> sentenceStarters() {
        List<String> out = new ArrayList<>();
        out.add("The main idea is…");
        out.add("It works because…");
        out.add("For example, in a match…");
        out.add("The cost / trade-off is…");
        out.add("In training, I would…");
        return out;
    }

    // ---------------------------------------------------------------- lesson reading

    /** Null-safe string field: JSON-null reads as "", never the literal "null". */
    static String safe(JSONObject o, String field) {
        if (o == null || o.isNull(field)) return "";
        String v = o.optString(field, "");
        return v == null ? "" : v.trim();
    }

    /** Null-safe string array: JSON-null entries are skipped, never read as "null". */
    static List<String> safeList(JSONObject o, String field) {
        List<String> out = new ArrayList<>();
        if (o == null || o.isNull(field)) return out;
        JSONArray arr = o.optJSONArray(field);
        if (arr == null) return out;
        for (int i = 0; i < arr.length(); i++) {
            if (arr.isNull(i)) continue;
            String v = arr.optString(i, "");
            if (v != null && !v.trim().isEmpty() && !"null".equals(v.trim())) out.add(v.trim());
        }
        return out;
    }

    /** The lesson's key points: its authored teachingPoints. Empty when none are authored. */
    static List<String> keyPoints(JSONObject lesson) {
        return safeList(lesson, "teachingPoints");
    }

    // ---------------------------------------------------------------- rubric

    static final class Result {
        final String lessonId;
        final int scaffold;
        final List<String> covered = new ArrayList<>();
        final List<String> missed = new ArrayList<>();
        /** The learner's own sentence that carried each covered idea, parallel to covered. */
        final List<String> citations = new ArrayList<>();
        final List<String> misconceptionFlags = new ArrayList<>();
        boolean exampleGiven;
        boolean applicationStated;
        boolean weak;
        String nextStep = "";

        Result(String lessonId, int scaffold) {
            this.lessonId = lessonId == null ? "" : lessonId;
            this.scaffold = scaffold;
        }

        double coverage() {
            int total = covered.size() + missed.size();
            return total == 0 ? 0 : (double) covered.size() / total;
        }

        /** The deterministic feedback, citing his words and naming gaps. No guilt mechanics. */
        String feedback() {
            StringBuilder sb = new StringBuilder();
            sb.append("Deterministic rubric (machine check against this lesson's teaching "
                    + "points — not a judgement of quality):\n");
            int total = covered.size() + missed.size();
            if (total == 0) {
                sb.append("This lesson has no authored teaching points to check against, so "
                        + "coverage cannot be measured. Your teach-back is still recorded.\n");
            } else {
                sb.append("Key ideas covered: ").append(covered.size()).append(" of ")
                        .append(total).append(".\n");
                for (int i = 0; i < covered.size(); i++) {
                    sb.append("• Covered: ").append(covered.get(i));
                    if (i < citations.size() && !citations.get(i).isEmpty()) {
                        sb.append("\n  Your words: \"").append(citations.get(i)).append('"');
                    }
                    sb.append('\n');
                }
                for (String gap : missed) sb.append("• Not yet in your words: ").append(gap).append('\n');
            }
            sb.append(exampleGiven ? "Example: given.\n" : "Example: none found.\n");
            sb.append(applicationStated
                    ? "Coaching application: stated.\n"
                    : "Coaching application: none found.\n");
            for (String flag : misconceptionFlags) {
                sb.append("Possible misconception flag (deterministic word match — check it "
                        + "yourself): ").append(flag).append('\n');
            }
            sb.append("Next step: ").append(nextStep);
            return sb.toString();
        }
    }

    private static boolean containsAny(String lowerText, String[] markers) {
        for (String m : markers) if (lowerText.contains(m)) return true;
        return false;
    }

    /** The learner's sentence containing a matched word, trimmed for citation. */
    private static String sentenceWith(String text, Set<String> matched) {
        for (String sentence : text.split("(?<=[.!?])\\s+")) {
            Set<String> words = DeterministicRubric.contentWords(sentence);
            for (String w : matched) {
                if (words.contains(w)) {
                    String s = sentence.trim();
                    return s.length() > 240 ? s.substring(0, 240) + "…" : s;
                }
            }
        }
        return "";
    }

    /**
     * Grades one committed teach-back against the lesson. A key point counts as covered when
     * the teach-back shares at least two of its content words (one when the point is very
     * short) — the same word-overlap floor as {@link DeterministicRubric}, per point so gaps
     * can be named. Empty text grades weak with every point missed; it is still the learner's
     * commit, and the caller decides whether to record it.
     */
    static Result grade(JSONObject lesson, String lessonId, String text, int scaffold) {
        Result r = new Result(lessonId, scaffold);
        String body = text == null ? "" : text.trim();
        String lower = body.toLowerCase(Locale.ROOT);
        Set<String> answerWords = DeterministicRubric.contentWords(body);
        for (String point : keyPoints(lesson)) {
            Set<String> pointWords = DeterministicRubric.contentWords(point);
            java.util.Set<String> matched = new java.util.HashSet<>(answerWords);
            matched.retainAll(pointWords);
            int needed = pointWords.size() <= 3 ? 1 : 2;
            if (!pointWords.isEmpty() && matched.size() >= needed) {
                r.covered.add(point);
                r.citations.add(sentenceWith(body, matched));
            } else {
                r.missed.add(point);
            }
        }
        r.exampleGiven = containsAny(lower, EXAMPLE_MARKERS);
        boolean actionVerb = false;
        for (String verb : DeterministicRubric.ACTION_WORDS) {
            if (answerWords.contains(verb)) { actionVerb = true; break; }
        }
        r.applicationStated = containsAny(lower, APPLICATION_MARKERS) || actionVerb;
        // Possible misconceptions: authored failure modes the teach-back echoes, plus absolutes.
        for (String failure : safeList(lesson, "failureModes")) {
            Set<String> failureWords = DeterministicRubric.contentWords(failure);
            java.util.Set<String> matched = new java.util.HashSet<>(answerWords);
            matched.retainAll(failureWords);
            if (matched.size() >= 3) {
                r.misconceptionFlags.add("your words echo this lesson's authored failure mode: \""
                        + failure + "\" — if you meant it as a warning, say so explicitly.");
            }
        }
        for (String absolute : ABSOLUTE_WORDS) {
            if (lower.contains(absolute)) {
                r.misconceptionFlags.add("absolute claim (\"" + absolute + "\") — name the "
                        + "condition under which it stops holding.");
                break;
            }
        }
        int total = r.covered.size() + r.missed.size();
        r.weak = total > 0 && (r.coverage() < WEAK_COVERAGE || (!r.exampleGiven && !r.applicationStated));
        if (!r.missed.isEmpty()) {
            r.nextStep = "Re-read the section behind \"" + r.missed.get(0)
                    + "\", then teach it back again tomorrow from memory.";
        } else if (!r.exampleGiven) {
            r.nextStep = "Add one match example of the idea working — or failing.";
        } else if (!r.applicationStated) {
            r.nextStep = "State one coaching action: what you would set up in training to teach this.";
        } else {
            r.nextStep = "Take the Coach K challenge below, or teach the next lesson back unaided.";
        }
        return r;
    }

    /**
     * The separate Coach K handoff. Labelled AI judgement; this only builds the prompt — any
     * reply must come from the real Coach K endpoint, never from here.
     */
    static String coachKPrompt(JSONObject lesson, String text, Result result) {
        String title = safe(lesson, "title");
        StringBuilder sb = new StringBuilder();
        sb.append("Coach K challenge (AI judgement — separate from the deterministic rubric above). ")
                .append("I just taught back the lesson");
        if (!title.isEmpty()) sb.append(" \"").append(title).append('"');
        sb.append(" in my own words:\n\"").append(text == null ? "" : text.trim()).append("\"\n");
        if (result != null && !result.missed.isEmpty()) {
            sb.append("The deterministic check found these key ideas missing: ")
                    .append(String.join("; ", result.missed)).append(".\n");
        }
        sb.append("Challenge my teach-back: where is my causal account wrong or thin, what "
                + "counterexample should I be able to answer, and what would change if the "
                + "opponent adjusted?");
        return sb.toString();
    }

    // ---------------------------------------------------------------- evidence store

    static JSONArray entries(KeyValueStore store) {
        if (store == null) return new JSONArray();
        JSONArray parsed = RetrievalRetry.parseStrict(store.get(KEY, "[]"));
        return parsed == null ? new JSONArray() : parsed;
    }

    static int count(KeyValueStore store) {
        return entries(store).length();
    }

    static int countForLesson(KeyValueStore store, String lessonId) {
        int n = 0;
        JSONArray all = entries(store);
        for (int i = 0; i < all.length(); i++) {
            JSONObject e = all.optJSONObject(i);
            if (e != null && lessonId != null && lessonId.trim().equals(safe(e, "lesson"))) n++;
        }
        return n;
    }

    /**
     * Records one committed teach-back as portfolio/competency evidence and, when weak,
     * schedules the one retrieval retry. Returns the retry due time, 0 when no retry was
     * needed, or -1 when the evidence could not be stored (corrupt blob is kept untouched).
     */
    static long record(KeyValueStore store, String text, Result result, long now) {
        if (store == null || result == null || result.lessonId.trim().isEmpty()) return -1L;
        JSONArray old = RetrievalRetry.parseStrict(store.get(KEY, "[]"));
        if (old == null) return -1L;
        try {
            String body = text == null ? "" : text.trim();
            if (body.length() > MAX_TEXT) body = body.substring(0, MAX_TEXT);
            old.put(new JSONObject()
                    .put("lesson", result.lessonId.trim())
                    .put("at", now)
                    .put("scaffold", result.scaffold)
                    .put("covered", result.covered.size())
                    .put("missed", result.missed.size())
                    .put("example", result.exampleGiven)
                    .put("application", result.applicationStated)
                    .put("flags", result.misconceptionFlags.size())
                    .put("weak", result.weak)
                    .put("text", body));
            JSONArray kept = new JSONArray();
            for (int i = Math.max(0, old.length() - MAX_ENTRIES); i < old.length(); i++) {
                kept.put(old.get(i));
            }
            store.put(KEY, kept.toString());
        } catch (Exception e) {
            return -1L;
        }
        if (!result.weak) {
            RetrievalRetry.clear(store, result.lessonId.trim() + "#teachback");
            return 0L;
        }
        long due = RetrievalRetry.schedule(store, result.lessonId.trim() + "#teachback",
                result.lessonId, RetrievalRetry.KIND_TEACHBACK, now);
        return due <= 0 ? 0L : due;
    }
}
