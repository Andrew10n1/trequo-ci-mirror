package com.pitchcraft.coach;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;

/**
 * Study clips: pro matches from official channels, pre-tagged, entering the same
 * {@link MatchClipStore} path as a clip the coach records themselves (audit fix #16).
 * The library is the bundled study-match list ({@link StudyMatches}, verified 2026-12-04)
 * with the explainers left out — a Tifo breakdown teaches, but it is not a match to study.
 *
 * One moment is pre-tagged, because it is grounded in real event data: the 2018 World Cup
 * final, France v Croatia, 18th minute — Griezmann's free kick to the near post, headed in
 * by Mandzukic for 1-0 (StatsBomb Open Data, match 8658, events 673-679). Every other
 * entry opens at the start with no tag: the app does not invent a moment it has not checked.
 * A study clip saved into the coach's own clips keeps its tag, so the guided question,
 * the practice and the self-mark all work on it exactly as on a recorded clip.
 *
 * Honest limits, stated on the screen as well as here: the list is the bundled file, not a
 * live check — a video YouTube has since removed still lists here and fails when opened,
 * and only YouTube can say whether it plays. Opening a clip needs a connection; nothing
 * here downloads or keeps the video.
 */
final class StudyClipLibrary {

    /** One study clip: what it is, where it plays, and the tag it carries into the store. */
    static final class Entry {
        /** "study:" + the study-match id, so a saved copy can always be traced back. */
        final String id;
        final String label;
        /** Canonical YouTube watch URL; opened through ArticleWebActivity, never downloaded. */
        final String uri;
        final String matchId;
        /** Phase tag ("" when untagged) and event tag ("" when untagged). */
        final String phase;
        final String eventId;
        /** The channel the video comes from, e.g. "FIFA". */
        final String source;
        /** Minute the clip opens at; 0 means the start. */
        final int minute;

        Entry(String id, String label, String uri, String matchId, String phase, String eventId,
              String source, int minute) {
            this.id = id;
            this.label = label;
            this.uri = uri;
            this.matchId = matchId;
            this.phase = phase;
            this.eventId = eventId;
            this.source = source;
            this.minute = minute;
        }
    }

    /** The one pre-tagged moment, and what it is tagged with. */
    static final String FEATURED_ID = "fra-cro-2018-final";
    static final int FEATURED_MINUTE = 18;
    static final String FEATURED_PHASE = ClipGuided.PHASE_SET_PIECE;
    /** StatsBomb event 677 of match 8658: the own goal itself. */
    static final String FEATURED_EVENT = "statsbomb:8658:677";
    static final String FEATURED_LABEL = "Griezmann free kick, Mandzukic own goal — France 1-0, 18'";

    private StudyClipLibrary() {
    }

    /**
     * The library: full matches and highlights from the bundled study list, in file order,
     * breakdowns excluded. Never null; empty when the bundled list cannot be read.
     */
    static List<Entry> entries(Context context) {
        List<Entry> out = new ArrayList<>();
        if (context == null) return out;
        StudyMatches.ensureLoaded(context);
        for (StudyMatches.Match m : StudyMatches.all()) {
            if (StudyMatches.KIND_BREAKDOWN.equals(m.kind)) continue;
            String url = YouTubeUrl.watchUrl(m.youtubeId);
            if (url == null) continue;
            boolean featured = FEATURED_ID.equals(m.id);
            out.add(new Entry("study:" + m.id,
                    featured ? m.title() + " — " + FEATURED_LABEL : m.title() + " — " + m.kindLabel(),
                    url, m.id, featured ? FEATURED_PHASE : "", featured ? FEATURED_EVENT : "",
                    m.channel, featured ? FEATURED_MINUTE : 0));
        }
        return out;
    }

    /** The featured entry, or null when the bundled list does not carry it. */
    static Entry featured(Context context) {
        for (Entry e : entries(context)) if (("study:" + FEATURED_ID).equals(e.id)) return e;
        return null;
    }
}
