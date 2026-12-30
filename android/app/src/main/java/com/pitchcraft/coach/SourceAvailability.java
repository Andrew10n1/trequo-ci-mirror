package com.pitchcraft.coach;

import java.util.EnumSet;

/**
 * One source's answer for one match. Construction fails for any source
 * whose use does not fit the kind: events/scores need a DATA_OPEN or
 * DATA_PERSONAL (personal, on-device only) source, a link needs a
 * LINK_ONLY source. Personal rows must carry attribution + link back
 * and must never be redistributed (see {@link PersonalUsePolicy}).
 *
 * <p>Phase 2 (23 Dec 2026): each row also states its
 * {@link MatchCapability} claims for the per-match capability matrix.
 * Claims default from source + kind ({@link MatchCapability#defaultFor})
 * and can be stated explicitly when a row has been checked (e.g. a
 * StatsBomb match whose 360 file was fetched). A source with no
 * register entry (Metrica: no licence) still cannot be constructed —
 * user-import-only formats never become catalogue rows.
 */
final class SourceAvailability {

    // EVENTS/SCORES/LINK keep their names and order: persisted rows
    // (AnalyseSelection/AnalyseHomeScreen) store Kind by name.
    enum Kind { EVENTS, SCORES, LINK, TRACKING, FREEZE360, LINEUPS, VIDEO }

    final String sourceId;
    final Kind kind;
    final boolean available;
    /** The id inside the source (match id, wyId, koora page id), or "" when none. */
    final String ref;
    /** Page to open for this match, or "" when there is none. */
    final String url;
    /** Plain-words note for the user, e.g. "Not imported yet". */
    final String note;
    /** StatsBombStore id when the events are already on this device, else 0.
        D-08: without this an imported Wyscout/11footy pick carried only the
        source's own id and the board could not open it. */
    final long storeMatchId;
    /** Capability claims for the per-match matrix; never null. */
    final EnumSet<MatchCapability.Capability> capabilities;

    SourceAvailability(String sourceId, Kind kind, boolean available, String ref, String url, String note) {
        this(sourceId, kind, available, ref, url, note, 0);
    }

    SourceAvailability(String sourceId, Kind kind, boolean available, String ref,
                       String url, String note, long storeMatchId) {
        this(sourceId, kind, available, ref, url, note, storeMatchId, null);
    }

    /**
     * @param capabilities explicit checked claims, or null for the
     *                     source+kind defaults. Explicit claims are
     *                     copied; later mutation cannot rewrite a row.
     */
    SourceAvailability(String sourceId, Kind kind, boolean available, String ref,
                       String url, String note, long storeMatchId,
                       EnumSet<MatchCapability.Capability> capabilities) {
        MatchSourceRegister.Entry entry = MatchSourceRegister.require(sourceId);
        boolean isLink = kind == Kind.LINK || kind == Kind.VIDEO;
        if (kind == Kind.LINK && entry.use == MatchSourceRegister.Use.DATA_OPEN) {
            throw new IllegalArgumentException(sourceId + " is not link-only; it cannot be a link");
        }
        if (!isLink && entry.use == MatchSourceRegister.Use.LINK_ONLY) {
            throw new IllegalArgumentException(sourceId + " is link-only; it cannot supply " + kind);
        }
        this.sourceId = sourceId;
        this.kind = kind;
        this.available = available;
        this.ref = ref == null ? "" : ref;
        this.url = url == null ? "" : url;
        this.note = note == null ? "" : note;
        this.storeMatchId = Math.max(0, storeMatchId);
        this.capabilities = capabilities == null
                ? MatchCapability.defaultFor(sourceId, kind)
                : capabilities.isEmpty()
                        ? EnumSet.noneOf(MatchCapability.Capability.class)
                        : EnumSet.copyOf(capabilities);
    }

    /** True when the events themselves are on this device (not just importable). */
    boolean onDevice() {
        return available && kind == Kind.EVENTS && storeMatchId > 0;
    }
}
