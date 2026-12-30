package com.pitchcraft.coach;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Idempotency/dedupe gate for one Coach K ask (bugscan lane 2, P1): the
 * 401 re-mint retry must never show the reply twice, and must fail closed
 * rather than duplicate.
 *
 * <p>Rules:
 * <ul>
 *   <li>One stable idempotency key per ask, reused verbatim on the retry
 *       (sent as {@code Idempotency-Key}; a proxy that dedupes sees one
 *       logical request, one that ignores it is unaffected).</li>
 *   <li>At most one retry, ever — {@link #tryBeginRetry()} succeeds once.</li>
 *   <li>A retry is refused once any streamed delta has been delivered to
 *       the UI: consumers append deltas, so re-streaming would duplicate
 *       text on screen. The original error surfaces instead (fail-closed);
 *       the learner can ask again explicitly. In the normal 401 path no
 *       delta was delivered (error-status deltas are suppressed in
 *       {@link CoachApi}), so the re-mint retry still proceeds.</li>
 *   <li>The final reply/error is delivered at most once.</li>
 * </ul>
 * Pure Java so the contract is JVM-testable without a network.
 */
final class CoachRetryGate {
    private final String idempotencyKey = UUID.randomUUID().toString();
    private final AtomicInteger deliveredDeltaChars = new AtomicInteger();
    private final AtomicBoolean retryUsed = new AtomicBoolean();
    private final AtomicBoolean finalDelivered = new AtomicBoolean();

    String idempotencyKey() {
        return idempotencyKey;
    }

    /** Record a delta about to be shown. Null/empty deltas do not count. */
    void noteDeltaDelivered(String delta) {
        if (delta != null && !delta.isEmpty()) {
            deliveredDeltaChars.addAndGet(delta.length());
        }
    }

    boolean anyDeltaDelivered() {
        return deliveredDeltaChars.get() > 0;
    }

    /**
     * Claim the single retry. False when a retry already ran or when
     * streamed text is already on screen (retrying would duplicate it).
     */
    boolean tryBeginRetry() {
        if (anyDeltaDelivered()) return false;
        return retryUsed.compareAndSet(false, true);
    }

    /** Claim the one final delivery (reply or error). */
    boolean tryDeliverFinal() {
        return finalDelivered.compareAndSet(false, true);
    }
}
