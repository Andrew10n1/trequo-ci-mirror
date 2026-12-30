package com.pitchcraft.coach;

/**
 * A Coach K challenge: one counter-argument against the learner's tactical conclusion, ending with
 * the question that settles it. Delivered as a compact card bound to the visual it disputes, never
 * as a chat screen or a conversation thread.
 *
 * <p>Lane B (Coach K challenges), feedback loop, 2026-12-03. Implemented, not compiled or run.
 *
 * <p>Anchor: the challenge carries the anchor the caller asked about, so the surface lane can dock
 * the card beside the visual it refers to (see CONTRACT.md for the anchor vocabulary and docking
 * table). The anchor is an opaque caller-supplied reference — this lane never interprets it, only
 * echoes it verbatim in the delivered {@link Challenge} and quotes it in the prompt so the model
 * argues against that specific claim, zone or rubric axis. An empty anchor means "the exercise as
 * a whole": dock the card beside the exercise.
 */
interface Challenger {

    /**
     * Asks Coach K (mode "challenger") to dispute the learner's conclusion.
     *
     * @param answer the learner's actual conclusion, verbatim; never truncated, never rewritten.
     * @param exerciseContext the problem / scenario id and label, plus the interpretation,
     *     the alternative and what would disprove it, where present; blank means not recorded.
     * @param dataLines the data summary lines (recorded facts only); may be null or empty.
     * @param cb receives exactly one callback: the challenge, or unavailable.
     */
    void request(String answer, String exerciseContext, java.util.List<String> dataLines, Callback cb);

    /**
     * Anchored form: the surface lane passes the anchor of the visual the challenge disputes
     * (for example "pitch-zone:left-half-space" or "rubric:evidence"). The delivered
     * {@link Challenge} echoes it verbatim so the card docks beside the right visual even when
     * several challenges are in flight. The four-argument form delegates here with an empty
     * anchor (dock beside the exercise as a whole).
     */
    void request(String answer, String anchor, String exerciseContext,
            java.util.List<String> dataLines, Callback cb);

    /** One challenge card: the reply text plus the anchor it is bound to. Immutable. */
    final class Challenge {
        /** The model's reply, verbatim as received (one counter-argument + settling question). */
        public final String text;
        /** The anchor passed to {@link Challenger#request}, echoed verbatim; "" means undocked. */
        public final String anchor;

        public Challenge(String text, String anchor) {
            this.text = text == null ? "" : text;
            this.anchor = anchor == null ? "" : anchor;
        }

        /** True when the card is bound to a specific visual (non-empty anchor). */
        public boolean isAnchored() {
            return !anchor.trim().isEmpty();
        }
    }

    interface Callback {
        /**
         * A real challenge from Coach K. Exactly one of onChallenge / onUnavailable fires per
         * request. The text is rendered as-is in a compact card beside the visual named by
         * {@link Challenge#anchor}; there is no follow-up, no chat thread and no local
         * synthesis — a reply that was never received is never presented as a challenge.
         */
        void onChallenge(Challenge challenge);

        /**
         * Coach K could not produce a challenge (not configured, unauthorised, rate-limited,
         * network failure, empty reply, or any proxy error). The reason is a plain display
         * string ("Coach K is unavailable right now"); the caller shows it in place of the
         * card and offers a retry of the same anchored request. Never a faked challenge.
         */
        void onUnavailable(String reason);
    }
}
