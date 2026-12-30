package com.pitchcraft.coach;

/**
 * Designing a set-piece routine (audit fix #5 / real-skills gap #4, S9): a routine is a
 * design, not a quiz answer — a delivery, a target, and the logic for why it beats the
 * defence on the video. The coach rehearses the design logic by writing it down before
 * the outcome is shown, then judges the routine against what actually happened:
 * keep it, change it, or drop it. Only the verdict is recorded as portfolio evidence —
 * the design itself lives on the clip.
 *
 * Honest limits, stated on the screen as well as here: timing and execution cannot be
 * rehearsed solo — that needs a team on a pitch. And only one clip in the app has a real
 * outcome to judge against: the France–Croatia 2018 final free kick (StatsBomb match 8658,
 * event 677), verified from the event data. Every other clip's routine is designed, not
 * tested — the app says so instead of inventing a conversion rate or an outcome.
 */
final class SetPieceRoutine {

    /** Deliveries a routine can choose, in the order the screen offers them. */
    static final String[] DELIVERIES = {"near-post", "far-post", "edge-of-box", "short"};
    static final String[] DELIVERY_LABELS = {"Near post", "Far post", "Edge of the box", "Short"};
    static final String[] DELIVERY_LABELS_DE =
            {"Kurzer Pfosten", "Langer Pfosten", "Strafraumgrenze", "Kurz"};

    /** Verdicts on a routine once its outcome is known. */
    static final String VERDICT_KEEP = "keep";
    static final String VERDICT_CHANGE = "change";
    static final String VERDICT_DROP = "drop";

    /** The one real outcome the app can judge a routine against (see class Javadoc). */
    static final String FEATURED_EVENT = "statsbomb:8658:677";
    static final String FEATURED_OUTCOME =
            "Griezmann free kick to the near post; Mandžukić attacking the first ball headed "
            + "past Subašić — France 1-0, 18'.";
    /** German twin of {@link #FEATURED_OUTCOME} (german-engine3); same facts. */
    static final String FEATURED_OUTCOME_DE =
            "Griezmann-Freistoß an den kurzen Pfosten; Mandžukić, der den ersten Ball attackierte, "
            + "köpft an Subašić vorbei — Frankreich 1:0, 18. Minute.";

    private SetPieceRoutine() {
    }

    /** Display label for a delivery id, or "" when it is not one of the four. */
    static String deliveryLabel(String delivery) {
        return deliveryLabel(delivery, false);
    }

    /** German twin of {@link #deliveryLabel(String)} (german-engine2). */
    static String deliveryLabel(String delivery, boolean german) {
        for (int i = 0; i < DELIVERIES.length; i++) {
            if (DELIVERIES[i].equals(delivery)) {
                return german ? DELIVERY_LABELS_DE[i] : DELIVERY_LABELS[i];
            }
        }
        return "";
    }

    static boolean validDelivery(String delivery) {
        return !deliveryLabel(delivery).isEmpty();
    }

    static boolean validVerdict(String verdict) {
        return VERDICT_KEEP.equals(verdict) || VERDICT_CHANGE.equals(verdict) || VERDICT_DROP.equals(verdict);
    }

    /**
     * What is wrong with a routine design, or "" when it is complete enough to save: a
     * delivery from the four, a named target, and the logic in the coach's own words.
     * The logic is the rehearsal — a routine with no reason is a guess, not a design.
     */
    static String designCheck(String delivery, String target, String logic) {
        return designCheck(delivery, target, logic, false);
    }

    /** German twin of {@link #designCheck(String, String, String)} (german-engine3). */
    static String designCheck(String delivery, String target, String logic, boolean german) {
        if (!validDelivery(delivery)) {
            return german
                    ? "Wähle zuerst eine Ausführung — kurzer Pfosten, langer Pfosten, Strafraumgrenze oder kurz."
                    : "Pick a delivery first — near post, far post, edge of the box or short.";
        }
        if (target == null || target.trim().isEmpty()) {
            return german ? "Nenne das Ziel — wer attackiert den Ball."
                    : "Name the target — who attacks the ball.";
        }
        if (logic == null || logic.trim().isEmpty()) {
            return german
                    ? "Schreib auf, warum sie diese Verteidigung schlägt — eine Variante ohne Grund ist ein Ratespiel, kein Entwurf."
                    : "Write why it beats this defence — a routine with no reason is a guess, not a design.";
        }
        return "";
    }

    /**
     * The real outcome to judge this clip's routine against, or "" when the clip has none.
     * A clip earns an outcome only by carrying the verified event id — nothing is inferred
     * from a label, a minute or a guess.
     */
    static String outcomeFor(MatchClipStore.Clip clip) {
        return outcomeFor(clip, false);
    }

    /** German twin of {@link #outcomeFor(MatchClipStore.Clip)} (german-engine3). */
    static String outcomeFor(MatchClipStore.Clip clip, boolean german) {
        if (clip == null) return "";
        return FEATURED_EVENT.equals(clip.eventId)
                ? (german ? FEATURED_OUTCOME_DE : FEATURED_OUTCOME) : "";
    }

    /** "Keep", "Change" or "Drop" for a verdict id, or "" when it is not one of the three. */
    static String verdictLabel(String verdict) {
        return verdictLabel(verdict, false);
    }

    /** German twin of {@link #verdictLabel(String)} (german-engine3); ids unchanged. */
    static String verdictLabel(String verdict, boolean german) {
        if (VERDICT_KEEP.equals(verdict)) return german ? "Behalten" : "Keep";
        if (VERDICT_CHANGE.equals(verdict)) return german ? "Ändern" : "Change";
        if (VERDICT_DROP.equals(verdict)) return german ? "Verwerfen" : "Drop";
        return "";
    }

    /** Title for the recorded verdict: "Set-piece routine: Near post". */
    static String recordTitle(String delivery) {
        return recordTitle(delivery, false);
    }

    /** German twin of {@link #recordTitle(String)} (german-engine3). */
    static String recordTitle(String delivery, boolean german) {
        String label = deliveryLabel(delivery, german);
        if (german) return "Standardsituations-Variante: " + (label.isEmpty() ? "keine Ausführung" : label);
        return "Set-piece routine: " + (label.isEmpty() ? "no delivery" : label);
    }

    /**
     * Detail for the recorded verdict, e.g. "Keep — the near-post run beat the zonal line.
     * Outcome: Griezmann free kick … France 1-0, 18'." The outcome is quoted, never
     * summarised into a conversion claim.
     */
    static String recordDetail(String verdict, String reason, String outcome) {
        return recordDetail(verdict, reason, outcome, false);
    }

    /** German twin of {@link #recordDetail(String, String, String)} (german-engine3). */
    static String recordDetail(String verdict, String reason, String outcome, boolean german) {
        StringBuilder out = new StringBuilder();
        String label = verdictLabel(verdict, german);
        out.append(label.isEmpty() ? (german ? "Kein Urteil" : "No verdict") : label);
        if (reason != null && !reason.trim().isEmpty()) out.append(" — ").append(reason.trim());
        if (outcome != null && !outcome.isEmpty()) {
            out.append(german ? " Ergebnis: " : " Outcome: ").append(outcome);
        }
        return out.toString();
    }
}
