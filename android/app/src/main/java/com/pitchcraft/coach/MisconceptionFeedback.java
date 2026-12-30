package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * misconceptionId activation in feedback (gap lane A1, 12 Dec 2026).
 *
 * <p>The gap this closes: {@link QuizDebrief} could already resolve a
 * question's {@code misconceptionId} through {@link MisconceptionBank},
 * but every call site passed {@code bank=null} (teach-back lane record:
 * "misconceptionId resolution activates once misconceptions.json is loaded
 * and passed in — follow-up"), so a wrong answer never reached the bank.
 * Call sites now load the asset ({@code MisconceptionBank.ensureLoaded})
 * and pass {@code MisconceptionBank.bank()}; this class turns a resolved
 * id into the feedback the learner sees and the follow-up that is queued.
 *
 * <p><b>Feedback on a wrong answer with a misconceptionId:</b> the named
 * misconception, the correct causal account, the counterexample <em>with
 * its verification status honoured</em>, and one targeted follow-up item
 * (the bank's transfer item, with its retrieval set named).
 *
 * <p><b>Counterexample honesty (W3 verification, 12 Dec 2026).</b> Every
 * bank entry carries {@code counterexampleStatus}: "verified" (9/20,
 * recomputed from StatsBomb event data), "illustrative" (8/20, metrics
 * checked, causal claim not provable from events) or "unverified" (3/20,
 * not verifiable from event data). Only verified entries are ever labelled
 * verified here. Illustrative counterexamples are shown labelled as
 * illustrations, never as proof. Unverified counterexamples are
 * <em>withheld</em> — the learner gets the correct account and the
 * follow-up, and is told plainly that no verified counterexample exists
 * yet. An entry with no status field is treated as unverified (the safe
 * direction: {@link MisconceptionBank#counterexampleVerified} is the only
 * route to the word "verified").
 *
 * <p><b>Follow-up queue.</b> A triggered misconception queues one targeted
 * follow-up ({@link #KEY}): the transfer item, due after the day-scale gap
 * so attempting it counts as a fresh first attempt, not same-day practice.
 * One pending follow-up per misconception id; re-triggering refreshes it.
 * Completing it clears it. The queue never blocks anything.
 *
 * <p>Pure Java over KeyValueStore + org.json, no Android classes (the
 * asset load stays at the call site). JSON reads guard {@code isNull}
 * before {@code optString} (Android returns the literal "null").
 */
final class MisconceptionFeedback {

    static final String KEY = "misconception.followup.v1";
    static final int MAX_PENDING = 20;
    /** Day-scale gap: tomorrow, so the follow-up is a fresh first attempt. */
    static final long FOLLOW_UP_GAP_MS = 24L * 60 * 60 * 1000;

    static final String STATUS_VERIFIED = "verified";
    static final String STATUS_ILLUSTRATIVE = "illustrative";
    static final String STATUS_UNVERIFIED = "unverified";

    private MisconceptionFeedback() {
    }

    /** Resolved feedback for one triggered misconception. */
    static final class Feedback {
        final String misconceptionId;
        final String name;
        final String correctAccount;
        /** verified / illustrative / unverified — never upgraded. */
        final String counterexampleStatus;
        /** Counterexample text; "" when withheld (unverified). */
        final String counterexample;
        /** Targeted follow-up item (bank transfer item). */
        final String followUpItem;
        final List<String> retrievalSet = new ArrayList<>();
        final List<String> lines = new ArrayList<>();

        Feedback(String id, String name, String correctAccount, String status,
                 String counterexample, String followUpItem) {
            this.misconceptionId = id;
            this.name = name;
            this.correctAccount = correctAccount;
            this.counterexampleStatus = status;
            this.counterexample = counterexample;
            this.followUpItem = followUpItem;
        }

        boolean counterexampleVerified() {
            return STATUS_VERIFIED.equals(counterexampleStatus);
        }
    }

    private static String safe(JSONObject o, String field) {
        if (o == null || o.isNull(field)) return "";
        String v = o.optString(field, "");
        return v == null || "null".equals(v.trim()) ? "" : v.trim();
    }

    /**
     * The misconceptionId authored for one chosen option, or "". Reads the
     * same shapes QuizDebrief reads: per-option objects in
     * distractorNotes/optionWhy/misconceptions, a misconceptionIds array,
     * then a single misconceptionId on the question.
     */
    static String misconceptionIdFor(JSONObject question, int option) {
        if (question == null || option < 0) return "";
        for (String field : new String[]{"distractorNotes", "optionWhy", "misconceptions"}) {
            if (question.isNull(field)) continue;
            JSONArray arr = question.optJSONArray(field);
            if (arr == null || option >= arr.length() || arr.isNull(option)) continue;
            JSONObject entry = arr.optJSONObject(option);
            if (entry != null) {
                String id = safe(entry, "misconceptionId");
                if (!id.isEmpty()) return id;
            }
        }
        if (!question.isNull("misconceptionIds")) {
            JSONArray ids = question.optJSONArray("misconceptionIds");
            if (ids != null && option < ids.length() && !ids.isNull(option)) {
                String id = ids.optString(option, "");
                if (id != null && !id.trim().isEmpty() && !"null".equals(id.trim())) {
                    return id.trim();
                }
            }
        }
        return safe(question, "misconceptionId");
    }

    /** Status word for an entry; absent/unknown status is unverified, never verified. */
    static String statusOf(JSONObject entry) {
        if (entry == null) return STATUS_UNVERIFIED;
        String status = safe(entry, "counterexampleStatus");
        if (STATUS_VERIFIED.equals(status) && MisconceptionBank.counterexampleVerified(entry)) {
            return STATUS_VERIFIED;
        }
        return STATUS_ILLUSTRATIVE.equals(status) ? STATUS_ILLUSTRATIVE : STATUS_UNVERIFIED;
    }

    /** German copy lives in the entry's {@code de} object (gap 6, 26 Dec 2026);
     *  a missing German field falls back to the English source, never blank. */
    private static String localized(JSONObject entry, String field, boolean german) {
        if (german && entry != null && !entry.isNull("de")) {
            String de = safe(entry.optJSONObject("de"), field);
            if (!de.isEmpty()) return de;
        }
        return safe(entry, field);
    }

    private static JSONArray localizedArray(JSONObject entry, String field, boolean german) {
        if (german && entry != null && !entry.isNull("de")) {
            JSONObject de = entry.optJSONObject("de");
            if (de != null && !de.isNull(field)) {
                JSONArray arr = de.optJSONArray(field);
                if (arr != null && arr.length() > 0) return arr;
            }
        }
        return entry == null || entry.isNull(field) ? null : entry.optJSONArray(field);
    }

    /**
     * Feedback for a bank id, or null when the bank/id does not resolve —
     * an unresolved id produces no invented feedback.
     */
    static Feedback feedbackFor(JSONObject bank, String misconceptionId) {
        return feedbackFor(bank, misconceptionId, false);
    }

    /** As above; {@code german} reads the entry's {@code de} copy and German labels. */
    static Feedback feedbackFor(JSONObject bank, String misconceptionId, boolean german) {
        JSONObject entry = MisconceptionBank.get(bank, misconceptionId);
        if (entry == null) return null;
        String name = localized(entry, "misconception", german);
        if (name.isEmpty()) return null;
        String status = statusOf(entry);
        String counterexample = STATUS_UNVERIFIED.equals(status)
                ? "" : localized(entry, "counterexample", german);
        Feedback f = new Feedback(misconceptionId.trim(), name,
                localized(entry, "correctAccount", german), status, counterexample,
                localized(entry, "transferItem", german));
        JSONArray retrieval = localizedArray(entry, "retrievalSet", german);
        if (retrieval != null) {
            for (int i = 0; i < retrieval.length(); i++) {
                if (retrieval.isNull(i)) continue;
                String item = retrieval.optString(i, "");
                if (item != null && !item.trim().isEmpty() && !"null".equals(item.trim())) {
                    f.retrievalSet.add(item.trim());
                }
            }
        }
        f.lines.add((german ? "Benannter Irrtum: " : "Named misconception: ") + f.name + ".");
        if (!f.correctAccount.isEmpty()) {
            f.lines.add((german ? "Die richtige Erklärung: " : "The correct account: ")
                    + f.correctAccount);
        }
        if (STATUS_VERIFIED.equals(status) && !counterexample.isEmpty()) {
            f.lines.add(german
                    ? "Gegenbeispiel (gegen Spieldaten geprüft, Prüfung 12. Dez. 2026): "
                            + counterexample
                    : "Counterexample (verified against match data, 12 Dec 2026 check): "
                            + counterexample);
        } else if (STATUS_ILLUSTRATIVE.equals(status) && !counterexample.isEmpty()) {
            f.lines.add(german
                    ? "Illustration, kein Beweis — die Zahlen wurden geprüft, die ursächliche "
                            + "Behauptung wurde nicht geprüft: " + counterexample
                    : "Illustration, not proof — the numbers were checked, the causal "
                            + "claim was not verified: " + counterexample);
        } else {
            f.lines.add(german
                    ? "Für diesen gibt es noch kein geprüftes Gegenbeispiel, also wird keines "
                            + "als Beleg gezeigt — die Erklärung oben ist die zu prüfende Begründung."
                    : "No verified counterexample for this one yet, so none is shown "
                            + "as evidence — the account above is the reasoning to test.");
        }
        if (!f.followUpItem.isEmpty()) {
            f.lines.add(german
                    ? "Gezielte Folgeaufgabe für morgen, damit sie als frischer "
                            + "Erstversuch zählt: " + f.followUpItem
                    : "Targeted follow-up for tomorrow, so it counts as a fresh "
                            + "first attempt: " + f.followUpItem);
        }
        if (!f.retrievalSet.isEmpty()) {
            f.lines.add((german ? "Abrufset: " : "Retrieval set: ") + join(f.retrievalSet) + ".");
        }
        return f;
    }

    /** Feedback for one wrong answer, or null when no id resolves. */
    static Feedback forWrongAnswer(JSONObject question, int chosen, JSONObject bank) {
        return forWrongAnswer(question, chosen, bank, false);
    }

    /** As above, in German when {@code german} is set. */
    static Feedback forWrongAnswer(JSONObject question, int chosen, JSONObject bank,
                                   boolean german) {
        if (bank == null) return null;
        String id = misconceptionIdFor(question, chosen);
        return id.isEmpty() ? null : feedbackFor(bank, id, german);
    }

    /**
     * Conservative diagnostic → bank mapping: only where the diagnostic
     * option's named misconception is the bank entry's misconception in
     * substance. Unmapped diagnostic misconceptions keep their authored
     * name and feedback; no bank entry is forced onto them.
     */
    static String diagnosticBankId(String diagnosticItemId, String misconceptionName) {
        if (diagnosticItemId == null || misconceptionName == null) return "";
        switch (diagnosticItemId + "|" + misconceptionName) {
            case "diag-xg-read|xG as a deservedness verdict":
                return "m2"; // xG equals performance
            case "diag-overload|Shapes match shapes":
                return "m10"; // The formation decides the match
            case "diag-xt-read|Completion as quality":
                return "m1"; // Possession equals dominance
            case "diag-press-trigger|Pressing = running at the ball":
                return "m13"; // Pressing high all game is the way to play (illustrative)
            case "diag-progression|Unopposed success = mastery":
            case "diag-regression|Regression = remove the game":
                return "m8"; // A drill that looks good is a drill that teaches (unverified)
            default:
                return "";
        }
    }

    // ------------------------------------------------------------ follow-up queue

    /** One pending targeted follow-up. */
    static final class FollowUp {
        final String misconceptionId;
        final String name;
        final String item;
        final long dueAtMs;
        final long queuedAtMs;

        FollowUp(String id, String name, String item, long dueAtMs, long queuedAtMs) {
            this.misconceptionId = id;
            this.name = name;
            this.item = item;
            this.dueAtMs = dueAtMs;
            this.queuedAtMs = queuedAtMs;
        }

        String line(long nowMs) {
            return "Follow-up on \"" + name + "\""
                    + (nowMs >= dueAtMs ? " — due now: " : " — due tomorrow: ") + item;
        }
    }

    private static JSONArray queue(KeyValueStore store) {
        if (store == null) return new JSONArray();
        try {
            JSONArray parsed = new JSONArray(store.get(KEY, "[]"));
            return parsed;
        } catch (Exception e) {
            return new JSONArray(); // corrupt queue = empty, never a crash
        }
    }

    /**
     * Queues (or refreshes) the targeted follow-up for a triggered
     * misconception. Returns the follow-up, or null when there is nothing
     * to queue (no feedback / no transfer item / no store).
     */
    static FollowUp queueFollowUp(KeyValueStore store, Feedback feedback, long nowMs) {
        if (store == null || feedback == null || feedback.followUpItem.isEmpty()) return null;
        FollowUp followUp = new FollowUp(feedback.misconceptionId, feedback.name,
                feedback.followUpItem, nowMs + FOLLOW_UP_GAP_MS, nowMs);
        JSONArray kept = new JSONArray();
        JSONArray old = queue(store);
        for (int i = 0; i < old.length(); i++) {
            JSONObject e = old.optJSONObject(i);
            if (e == null || feedback.misconceptionId.equals(safe(e, "id"))) continue;
            kept.put(e);
        }
        try {
            kept.put(new JSONObject()
                    .put("id", followUp.misconceptionId)
                    .put("name", followUp.name)
                    .put("item", followUp.item)
                    .put("dueAt", followUp.dueAtMs)
                    .put("queuedAt", followUp.queuedAtMs));
            JSONArray capped = new JSONArray();
            for (int i = Math.max(0, kept.length() - MAX_PENDING); i < kept.length(); i++) {
                capped.put(kept.get(i));
            }
            store.put(KEY, capped.toString());
        } catch (Exception e) {
            return null;
        }
        return followUp;
    }

    /** All pending follow-ups, oldest due first. */
    static List<FollowUp> pending(KeyValueStore store) {
        List<FollowUp> out = new ArrayList<>();
        JSONArray all = queue(store);
        for (int i = 0; i < all.length(); i++) {
            JSONObject e = all.optJSONObject(i);
            if (e == null || safe(e, "id").isEmpty()) continue;
            out.add(new FollowUp(safe(e, "id"), safe(e, "name"), safe(e, "item"),
                    e.optLong("dueAt", 0), e.optLong("queuedAt", 0)));
        }
        out.sort((x, y) -> Long.compare(x.dueAtMs, y.dueAtMs));
        return out;
    }

    /** The next due follow-up at {@code nowMs}, or null when none is due. */
    static FollowUp nextDue(KeyValueStore store, long nowMs) {
        for (FollowUp f : pending(store)) {
            if (nowMs >= f.dueAtMs) return f;
        }
        return null;
    }

    /** Clears a completed follow-up. True when one was pending. */
    static boolean completeFollowUp(KeyValueStore store, String misconceptionId) {
        if (store == null || misconceptionId == null) return false;
        JSONArray kept = new JSONArray();
        boolean removed = false;
        JSONArray old = queue(store);
        for (int i = 0; i < old.length(); i++) {
            JSONObject e = old.optJSONObject(i);
            if (e != null && misconceptionId.equals(safe(e, "id"))) {
                removed = true;
                continue;
            }
            if (e != null) kept.put(e);
        }
        if (removed) store.put(KEY, kept.toString());
        return removed;
    }

    private static String join(List<String> parts) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) sb.append("; ");
            sb.append(parts.get(i));
        }
        return sb.toString();
    }
}
