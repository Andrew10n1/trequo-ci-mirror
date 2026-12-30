package com.pitchcraft.coach;

import java.util.List;

/**
 * Shared types for the bulk-events adapters (bulk-events lane, 5 Dec 2026; integrated
 * 5 Dec 2026; see RECORD-2026-12-05.md §2.1/§3.5–§3.7 and docs/match-search/bulk-events-format.md).
 *
 * <p>Interface reconciliation (integration lane): this file ORIGINALLY defined
 * {@code EventDataSource} and {@code Coverage} exactly as RECORD §2.1 specifies,
 * because the core lane had not landed them when the bulk lane staged its code.
 * The core lane landed them under different names/shapes in
 * {@link MatchDataSources}. There is ONE interface now — {@link MatchDataSources}'s —
 * and the duplicates that lived here are DELETED, not kept in parallel. The adapters
 * in this directory implement {@link MatchDataSources.EventDataSource} and return
 * {@link MatchDataSources.Coverage}. What stays here is what is genuinely bulk-only:
 * IMPECT packing values, the detailed import (match + packing + xT), and the
 * cross-source match-id namespace.
 *
 * <p>Match-id namespace: {@link StatsBombStore.Match#id} is a long and
 * {@link StatsBombStore#save} replaces by id, so a source-native id (openplay 956886,
 * Wyscout 2499943, IMPECT 122838) could one day equal a StatsBomb id and silently
 * overwrite a stored match. Every bulk parse therefore namespaces the id on import:
 * {@code prefix × 10^12 + nativeId} (openplay 1, Wyscout 2, IMPECT 3). The global key
 * of an imported match is (source, sourceMatchId) in {@link ImportedMatches.Record};
 * the namespaced {@code Match.id} is the store key. Native ids are always &lt; 10^12
 * for these sources; anything else is refused, never truncated into the namespace.
 */
final class BulkEventSources {

    private BulkEventSources() {
    }

    /** Base of the per-source id namespace (10^12); native ids must be below it. */
    static final long NAMESPACE_BASE = 1_000_000_000_000L;

    /**
     * The store key for a bulk match: {@code prefix × 10^12 + nativeId}, with prefix 1
     * for openplay, 2 for Wyscout, 3 for IMPECT. Throws IllegalArgumentException for an
     * unknown source or a native id outside (0, 10^12) — callers that parse files turn
     * that into a refused (null) match, never a wrong id.
     */
    static long namespacedMatchId(String sourceId, long nativeId) {
        int prefix;
        if ("openplay".equals(sourceId)) prefix = 1;
        else if ("wyscout".equals(sourceId)) prefix = 2;
        else if ("impect".equals(sourceId)) prefix = 3;
        else throw new IllegalArgumentException("unknown bulk source for namespacing: " + sourceId);
        if (nativeId <= 0 || nativeId >= NAMESPACE_BASE) {
            throw new IllegalArgumentException("native match id out of namespace range: " + nativeId);
        }
        return prefix * NAMESPACE_BASE + nativeId;
    }

    /** One packing value (IMPECT bypassed opponents) attached to one stored event (RECORD §3.7). */
    static final class PackingValue {
        /** The stored event's id (the converter writes it as the event "id"). */
        String eventId = "";
        /** Bypassed opponents (IMPECT KPI 0, BYPASSED_OPPONENTS); fractional, e.g. 0.7. */
        double packing;

        PackingValue() {
        }

        PackingValue(String eventId, double packing) {
            this.eventId = eventId == null ? "" : eventId;
            this.packing = packing;
        }
    }

    /** The import result of a source that carries per-event values outside the StatsBomb model. */
    static final class DetailedImport {
        StatsBombStore.Match match;
        /** IMPECT packing (kpiId 0) per event; empty for sources without packing. */
        final List<PackingValue> packing = new java.util.ArrayList<>();
        /** IMPECT pxT.team per event id ("expected threat"); empty for other sources. */
        final java.util.Map<String, Double> xtByEventId = new java.util.HashMap<>();
    }
}
