package com.pitchcraft.coach.learning;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Deterministic review order built only from stored attempt records. No dates are invented: a missing score is
 * treated as no evidence. Never-attempted concepts come first, then weakest recorded recall, then oldest attempt.
 */
public final class RetrievalQueue {
    private RetrievalQueue() {
    }

    public static final class Attempt {
        public final String conceptId;
        public final float score;
        public final long timestamp;

        public Attempt(String conceptId, float score, long timestamp) {
            this.conceptId = conceptId;
            this.score = score;
            this.timestamp = timestamp;
        }
    }

    public static final class Item {
        public final String conceptId;
        public final String reason;
        final float score;
        final long timestamp;
        final boolean attempted;

        Item(String conceptId, String reason, float score, long timestamp, boolean attempted) {
            this.conceptId = conceptId;
            this.reason = reason;
            this.score = score;
            this.timestamp = timestamp;
            this.attempted = attempted;
        }
    }

    public static List<Item> build(List<String> conceptIds, List<Attempt> attempts, int limit) {
        List<Item> out = new ArrayList<>();
        if (conceptIds == null || conceptIds.isEmpty()) return out;
        if (limit <= 0) limit = conceptIds.size();

        for (String id : conceptIds) {
            if (id == null || id.trim().isEmpty()) continue;
            Attempt best = null;
            if (attempts != null) {
                for (Attempt a : attempts) {
                    if (a == null || !id.equals(a.conceptId)) continue;
                    if (best == null || a.timestamp < best.timestamp || a.score < best.score) best = a;
                }
            }
            if (best == null) {
                out.add(new Item(id, "not attempted yet", 0f, 0L, false));
            } else if (best.score < 0f) {
                out.add(new Item(id, "no recorded score", 0f, best.timestamp, false));
            } else {
                out.add(new Item(id, "weakest recorded recall", best.score, best.timestamp, true));
            }
        }
        out.sort(Comparator.comparing((Item i) -> i.attempted)
                .thenComparingDouble(i -> i.score)
                .thenComparingLong(i -> i.timestamp));
        if (out.size() > limit) return new ArrayList<>(out.subList(0, limit));
        return out;
    }
}
