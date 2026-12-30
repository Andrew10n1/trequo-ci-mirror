package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Quiz debrief: what happens after an answer is committed (teach-back + quiz debrief lane,
 * 12 Dec 2026). Decide, commit, get answered — the correct reasoning is shown only after the
 * commit, never before.
 *
 * <p>On a wrong answer the debrief names why the chosen distractor tempted and the
 * misconception behind it. Authored misconception notes are used where they exist and are
 * labelled authored; the distractor-rewrite lane is adding them in parallel, so this reads
 * several authored shapes and degrades honestly when none is present: a generic line, labelled
 * generic, built only from the question's existing {@code why} explanation. A misconception is
 * never invented silently.
 *
 * <p>Authored shapes read (first match wins):
 * <ul>
 *   <li>{@code distractorNotes} / {@code optionWhy} / {@code misconceptions}: array parallel to
 *       {@code opts}; an entry is a string, or an object with {@code misconception} /
 *       {@code name} / {@code note} / {@code why}.</li>
 *   <li>{@code misconceptionId} (or a per-option {@code misconceptionIds} array): resolved
 *       through the authored bank via {@link MisconceptionBank} when a bank is passed in.</li>
 *   <li>{@code misconception}: a single authored string for the question.</li>
 * </ul>
 *
 * <p>Confidence uses the existing {@link ConfidenceCalibration} levels. A confident error
 * (certain, then wrong) is flagged as the highest-value learning in the debrief and summary.
 * One retrieval retry per missed question is scheduled through {@link RetrievalRetry}
 * (day-scale: tomorrow, so it counts as a fresh first attempt; same-day retry is practice).
 * Right answers get a one-line confirmation plus an optional "why the others fail".
 * No guilt mechanics: counts and next steps, never streaks or scolding.
 *
 * <p>Pure Java, no Android classes. JSON reads guard {@code isNull} before {@code optString}
 * (Android returns the literal "null" for JSON-null fields).
 */
final class QuizDebrief {

    static final String KEY = "quizdebrief.v1";
    static final int MAX_ENTRIES = 400;

    /** Where the misconception text came from. */
    static final String SOURCE_AUTHORED = "authored";
    static final String SOURCE_GENERIC = "generic";

    private QuizDebrief() {
    }

    static final class Debrief {
        final boolean correct;
        final int chosen;
        final int correctIndex;
        final int confidence; // 0 = not stated, else ConfidenceCalibration levels
        final boolean confidentError;
        final String misconception;
        final String misconceptionSource; // authored / generic / "" when correct
        final String headline;
        final List<String> lines = new ArrayList<>();
        final List<String> othersFail = new ArrayList<>();

        Debrief(boolean correct, int chosen, int correctIndex, int confidence,
                String misconception, String source, String headline) {
            this.correct = correct;
            this.chosen = chosen;
            this.correctIndex = correctIndex;
            this.confidence = confidence;
            this.confidentError = confidence > 0
                    && ConfidenceCalibration.overconfidentWrong(confidence, correct);
            this.misconception = misconception == null ? "" : misconception;
            this.misconceptionSource = source == null ? "" : source;
            this.headline = headline == null ? "" : headline;
        }
    }

    private static String safe(JSONObject o, String field) {
        return TeachBack.safe(o, field);
    }

    private static String optAt(JSONArray arr, int index) {
        if (arr == null || index < 0 || index >= arr.length() || arr.isNull(index)) return "";
        String v = arr.optString(index, "");
        return v == null || "null".equals(v.trim()) ? "" : v.trim();
    }

    /**
     * The authored misconception note for one option, or "" when none is authored.
     * {@code bank} may be null (no misconceptions.json loaded): id references then resolve to
     * nothing rather than a guessed name.
     */
    static String authoredMisconception(JSONObject question, int option, JSONObject bank) {
        return authoredMisconception(question, option, bank, false);
    }

    /**
     * As above; {@code german} resolves bank ids to the German misconception copy
     * (EN fallback via {@link MisconceptionBank#name}). Authored per-option notes are
     * question content and pass through in their authored language.
     */
    static String authoredMisconception(JSONObject question, int option, JSONObject bank,
                                        boolean german) {
        if (question == null || option < 0) return "";
        for (String field : new String[]{"distractorNotes", "optionWhy", "misconceptions"}) {
            if (question.isNull(field)) continue;
            JSONArray arr = question.optJSONArray(field);
            if (arr == null || option >= arr.length() || arr.isNull(option)) continue;
            JSONObject entry = arr.optJSONObject(option);
            if (entry != null) {
                for (String inner : new String[]{"misconception", "name", "note", "why"}) {
                    String v = safe(entry, inner);
                    if (!v.isEmpty()) return v;
                }
                String id = safe(entry, "misconceptionId");
                if (!id.isEmpty() && bank != null) {
                    String named = MisconceptionBank.name(bank, id, german);
                    if (named != null && !named.trim().isEmpty()) return named.trim();
                }
            } else {
                String v = optAt(arr, option);
                if (!v.isEmpty()) return v;
            }
        }
        if (!question.isNull("misconceptionIds")) {
            String id = optAt(question.optJSONArray("misconceptionIds"), option);
            if (!id.isEmpty() && bank != null) {
                String named = MisconceptionBank.name(bank, id, german);
                if (named != null && !named.trim().isEmpty()) return named.trim();
            }
        }
        String singleId = safe(question, "misconceptionId");
        if (!singleId.isEmpty() && bank != null) {
            String named = MisconceptionBank.name(bank, singleId, german);
            if (named != null && !named.trim().isEmpty()) return named.trim();
        }
        return safe(question, "misconception");
    }

    /**
     * Builds the debrief for one committed answer. {@code confidence} 0 means not stated.
     * Returns null when the question itself is unusable (no options / no correct index).
     */
    static Debrief debrief(JSONObject question, int chosen, int confidence, JSONObject bank) {
        return debrief(question, chosen, confidence, bank, false);
    }

    /**
     * As above, with German chrome when {@code german} is set (same chrome-language
     * route as MasterclassScreen/ProveItScreen). Question content (options, {@code why},
     * authored notes) passes through as authored; every template around it is German.
     */
    static Debrief debrief(JSONObject question, int chosen, int confidence, JSONObject bank,
                           boolean german) {
        if (question == null) return null;
        JSONArray opts = question.isNull("opts") ? null : question.optJSONArray("opts");
        int correctIndex = question.optInt("correct", -1);
        if (opts == null || opts.length() < 2 || correctIndex < 0 || correctIndex >= opts.length()) {
            return null;
        }
        boolean known = chosen >= 0 && chosen < opts.length();
        boolean correct = known && chosen == correctIndex;
        String why = safe(question, "why");
        String correctText = optAt(opts, correctIndex);
        int level = confidence <= 0 ? 0 : ConfidenceCalibration.clampLevel(confidence);

        if (correct) {
            Debrief d = new Debrief(true, chosen, correctIndex, level, "", "",
                    (german ? "✓ Richtig" : "✓ Correct")
                            + (why.isEmpty() ? "." : " — " + why));
            if (level > 0 && ConfidenceCalibration.underconfidentRight(level, true)) {
                d.lines.add(german
                        ? "Du hast geraten und lagst richtig: Das kann Wiedererkennen statt "
                                + "Abruf sein. Der Wiederholungsplan prüft es aus dem Gedächtnis."
                        : "You said guessing and were right: that can be recognition rather "
                                + "than recall. The retry schedule will test it from memory.");
            }
            for (int i = 0; i < opts.length(); i++) {
                if (i == correctIndex) continue;
                String note = authoredMisconception(question, i, bank, german);
                d.othersFail.add("\"" + optAt(opts, i) + (german ? "\" trägt nicht" : "\" fails")
                        + (note.isEmpty()
                                ? (german
                                        ? " — noch keine verfasste Notiz zu dieser Option "
                                                + "(allgemein: Es ist nicht die Antwort, die die "
                                                + "Erklärung stützt)."
                                        : " — no authored note for this option yet (generic: it is not "
                                                + "the answer the explanation supports).")
                                : (german ? " — verfasster Irrtum: " : " — authored misconception: ")
                                        + note));
            }
            return d;
        }

        String authored = known ? authoredMisconception(question, chosen, bank, german) : "";
        String misconception;
        String source;
        if (!authored.isEmpty()) {
            misconception = authored;
            source = SOURCE_AUTHORED;
        } else {
            misconception = german
                    ? "Zu dieser Option gibt es noch keine verfasste Irrtumsnotiz, also wird "
                            + "hier keine erfunden. Allgemeine Prüfung: Vergleiche deine Wahl "
                            + "mit der richtigen Begründung unten und benenne, was deine Wahl "
                            + "angenommen hat."
                    : "No authored misconception note for this option yet, so none is "
                            + "invented here. Generic check: compare your pick against the correct "
                            + "reasoning below and name what your pick assumed.";
            source = SOURCE_GENERIC;
        }
        Debrief d = new Debrief(false, chosen, correctIndex, level, misconception, source,
                german ? "× Nicht diese. Richtig: " + correctText + "."
                        : "× Not this one. Correct: " + correctText + ".");
        if (known) {
            d.lines.add((german ? "Warum \"" : "Why \"") + optAt(opts, chosen)
                    + (german ? "\" verlockt hat: " : "\" tempted: ")
                    + (SOURCE_AUTHORED.equals(source)
                            ? (german ? "verfasster Irrtum — " : "authored misconception — ")
                                    + misconception
                            : misconception));
        }
        if (!why.isEmpty()) {
            d.lines.add((german ? "Richtige Begründung: " : "Correct reasoning: ") + why);
        }
        if (d.confidentError) {
            d.lines.add(german
                    ? "Sicherer Fehler — du hast sicher gesagt. Das ist das wertvollste "
                            + "Lernen in diesem Quiz: eine Überzeugung zum Aktualisieren, keine "
                            + "fehlende Tatsache. Er kommt in der Wiederholungswarteschlange zuerst."
                    : "Confident error — you said certain. This is the highest-value "
                            + "learning in this quiz: a belief to update, not a fact you lacked. "
                            + "It comes back first in the retry queue.");
        } else if (level > 0) {
            d.lines.add(german
                    ? "Sicherheit vermerkt: " + confidenceLabelDe(level)
                            + ". Die Lücke ist Wissen, und die Wiederholung unten schließt sie."
                    : "Confidence noted: "
                            + ConfidenceCalibration.label(level, false).toLowerCase(java.util.Locale.ROOT)
                            + ". The gap is knowledge, and the retry below is how it closes.");
        }
        return d;
    }

    // ---------------------------------------------------------------- recording

    static JSONArray entries(KeyValueStore store) {
        if (store == null) return new JSONArray();
        JSONArray parsed = RetrievalRetry.parseStrict(store.get(KEY, "[]"));
        return parsed == null ? new JSONArray() : parsed;
    }

    /** The latest recorded debrief entry for one question, or null. */
    static JSONObject entryFor(KeyValueStore store, String lessonId, int questionIndex) {
        JSONArray all = entries(store);
        JSONObject found = null;
        for (int i = 0; i < all.length(); i++) {
            JSONObject e = all.optJSONObject(i);
            if (e != null && lessonId != null && lessonId.trim().equals(safe(e, "lesson"))
                    && e.optInt("q", -1) == questionIndex) {
                found = e;
            }
        }
        return found;
    }

    /**
     * Records one committed answer's debrief (latest per question wins), records the
     * confidence tap into the existing calibration log when stated, and schedules or clears
     * the one retrieval retry. Returns the retry due time for a miss, 0 when no retry was
     * scheduled (right answer, or storage refused — the caller must not claim one then).
     */
    static long record(KeyValueStore store, String lessonId, int questionIndex,
                       JSONObject question, int chosen, int confidence, JSONObject bank, long now) {
        if (store == null || lessonId == null || lessonId.trim().isEmpty()) return 0L;
        Debrief d = debrief(question, chosen, confidence, bank);
        if (d == null) return 0L;
        String itemId = lessonId.trim() + "#q" + questionIndex;
        JSONObject previous = entryFor(store, lessonId, questionIndex);
        long lastMissAt = previous == null ? 0L : previous.optLong("at", 0L);
        RetrievalRetry.AttemptKind kind = RetrievalRetry.classify(
                previous != null && !previous.optBoolean("correct") ? lastMissAt : 0L,
                RetrievalRetry.dueAt(store, itemId), now);
        JSONArray old = RetrievalRetry.parseStrict(store.get(KEY, "[]"));
        if (old == null) return 0L; // corrupt blob kept untouched
        try {
            JSONArray kept = new JSONArray();
            for (int i = 0; i < old.length(); i++) {
                JSONObject e = old.optJSONObject(i);
                if (e == null) continue;
                if (lessonId.trim().equals(safe(e, "lesson")) && e.optInt("q", -1) == questionIndex) {
                    continue; // latest attempt per question replaces the old debrief
                }
                kept.put(e);
            }
            kept.put(new JSONObject()
                    .put("lesson", lessonId.trim())
                    .put("q", questionIndex)
                    .put("at", now)
                    .put("correct", d.correct)
                    .put("chosen", d.chosen)
                    .put("confidence", d.confidence)
                    .put("confidentError", d.confidentError)
                    .put("misconception", d.misconception)
                    .put("source", d.misconceptionSource)
                    .put("attempt", kind.name()));
            JSONArray capped = new JSONArray();
            for (int i = Math.max(0, kept.length() - MAX_ENTRIES); i < kept.length(); i++) {
                capped.put(kept.get(i));
            }
            store.put(KEY, capped.toString());
        } catch (Exception e) {
            return 0L;
        }
        if (d.confidence > 0) {
            ConfidenceCalibration.record(store, itemId, safe(question, "track"),
                    d.confidence, d.correct, kind != RetrievalRetry.AttemptKind.PRACTICE, now);
        }
        if (d.correct) {
            if (kind == RetrievalRetry.AttemptKind.FRESH_FIRST
                    || kind == RetrievalRetry.AttemptKind.FIRST) {
                RetrievalRetry.clear(store, itemId);
            }
            return 0L;
        }
        long due = RetrievalRetry.schedule(store, itemId, lessonId,
                RetrievalRetry.KIND_QUIZ, now);
        return due <= 0 ? 0L : due;
    }

    // ---------------------------------------------------------------- summary

    /**
     * Per-quiz debrief summary from the recorded entries: misconceptions found (authored vs
     * generic counted separately), confident errors, retries scheduled. Empty when nothing
     * was recorded for the lesson.
     */
    static List<String> summary(KeyValueStore store, String lessonId, long now) {
        return summary(store, lessonId, now, false);
    }

    /** German confidence tap names, mirroring {@link ConfidenceCalibration#label}. */
    private static String confidenceLabelDe(int level) {
        switch (ConfidenceCalibration.clampLevel(level)) {
            case ConfidenceCalibration.GUESSING:
                return "geraten";
            case ConfidenceCalibration.CERTAIN:
                return "sicher";
            default:
                return "ziemlich sicher";
        }
    }

    /** As above, with German chrome when {@code german} is set. */
    static List<String> summary(KeyValueStore store, String lessonId, long now, boolean german) {
        List<String> out = new ArrayList<>();
        if (store == null || lessonId == null) return out;
        JSONArray all = entries(store);
        int answered = 0;
        int wrong = 0;
        int confidentErrors = 0;
        List<String> authored = new ArrayList<>();
        int generic = 0;
        for (int i = 0; i < all.length(); i++) {
            JSONObject e = all.optJSONObject(i);
            if (e == null || !lessonId.trim().equals(safe(e, "lesson"))) continue;
            answered++;
            if (e.optBoolean("correct")) continue;
            wrong++;
            if (e.optBoolean("confidentError")) confidentErrors++;
            if (SOURCE_AUTHORED.equals(safe(e, "source"))) {
                String m = safe(e, "misconception");
                if (!m.isEmpty() && !authored.contains(m)) authored.add(m);
            } else {
                generic++;
            }
        }
        if (answered == 0) return out;
        out.add(german
                ? "Nachbesprechung: " + (answered - wrong) + " von " + answered + " richtig."
                : "Debrief: " + (answered - wrong) + " of " + answered + " right.");
        if (wrong == 0) {
            out.add(german ? "In diesem Durchlauf keine Irrtümer gefunden."
                    : "No misconceptions found in this run.");
            return out;
        }
        for (String m : authored) {
            out.add((german ? "Irrtum gefunden (verfasst): " : "Misconception found (authored): ") + m);
        }
        if (generic > 0) {
            out.add(german
                    ? generic + (generic == 1 ? " verfehlte Frage" : " verfehlte Fragen")
                            + " ohne verfasste Irrtumsnotiz — in der Nachbesprechung als "
                            + "allgemein gekennzeichnet, nie erfunden."
                    : generic + " missed question" + (generic == 1 ? "" : "s")
                            + " without an authored misconception note yet — labelled generic in the "
                            + "debrief, never invented.");
        }
        if (confidentErrors > 0) {
            out.add(german
                    ? confidentErrors + (confidentErrors == 1 ? " sicherer Fehler" : " sichere Fehler")
                            + " — das wertvollste Lernen hier; diese Wiederholungen kommen zuerst."
                    : confidentErrors + " confident error" + (confidentErrors == 1 ? "" : "s")
                            + " — the highest-value learning here; those retries come first.");
        }
        int retries = 0;
        JSONArray queue = RetrievalRetry.entries(store);
        for (int i = 0; i < queue.length(); i++) {
            JSONObject e = queue.optJSONObject(i);
            if (e != null && lessonId.trim().equals(safe(e, "lesson"))
                    && RetrievalRetry.KIND_QUIZ.equals(safe(e, "kind"))) {
                retries++;
            }
        }
        if (retries > 0) {
            out.add(german
                    ? retries + (retries == 1 ? " Abrufwiederholung" : " Abrufwiederholungen")
                            + " für morgen geplant (mehr als 24 Stunden, sodass jede als frischer "
                            + "Erstversuch zählt). Heute zu wiederholen ist nur Übung."
                    : retries + " retrieval " + (retries == 1 ? "retry" : "retries")
                            + " scheduled for tomorrow (more than 24 hours, so each counts as a fresh "
                            + "first attempt). Retrying today is practice only.");
        }
        return out;
    }
}
