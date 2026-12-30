package com.pitchcraft.coach;

import android.os.Bundle;

import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.util.Objects;

/**
 * Typed route snapshot for P5-P7 (ROUTE-P4-P7-SPEC.md 1.2): the
 * RouteStateStore value for coach/viva/profile/settings/notebook/
 * players/sync and the saved-state mirror for the 11 Activities, so
 * Back, rotation, background and process death restore the exact
 * surface -- scroll, draft text + cursor, context chip, pending
 * question, expanded section, search query, selection, playback
 * position/rate/playing -- with no entrance replay.
 *
 * <p>Honesty by construction: there is deliberately NO field for a
 * Coach K/sync token, endpoint credential, uncommitted viva feedback,
 * answer text, sync timestamp or bitmap/URI grant. Secrets stay in
 * the existing encrypted store, viva feedback stays absent until
 * commit (spec 3), sync times come only from CloudSyncSafety records,
 * and answers live in CoachKThreadStore -- this snapshot can restore
 * where the learner was, never invent what they were told.
 *
 * <p>Pure string codec (versioned, corrupt -&gt; null, fail closed to
 * a settled surface) plus a Bundle form. Values clamped at
 * construction. Mirrors BoardRouteState; unwired in this slice.
 */
final class RouteP5P7State {

    final String routeKey;
    final int scrollY;
    final String draftText;      // coach question / viva defence / note / player draft
    final int cursor;            // clamped into draftText
    final String contextKind;    // Coach K chip kind label, "" when none
    final String contextTitle;   // Coach K chip title, "" when none
    final String contextMode;    // normalised mode, "" when none
    final String pendingQuestionId; // idempotent-send id, "" when none pending
    final String expandedSection;   // profile/settings section key, "" = index
    final String searchQuery;       // notebook / drill library / match search
    final String selectedId;        // note/player/drill/session/lesson id
    final long playbackPositionMs;  // -1 = no playback on this route
    final float playbackRate;       // clamped 0.25..4, 1 = normal
    final boolean playbackPlaying;
    final int stepIndex;            // viva turn / pitch block / story beat / reader step

    RouteP5P7State(String routeKey, int scrollY, String draftText, int cursor,
                   String contextKind, String contextTitle, String contextMode,
                   String pendingQuestionId, String expandedSection,
                   String searchQuery, String selectedId,
                   long playbackPositionMs, float playbackRate,
                   boolean playbackPlaying, int stepIndex) {
        this.routeKey = routeKey == null ? "" : routeKey;
        this.scrollY = Math.max(0, scrollY);
        this.draftText = draftText == null ? "" : draftText;
        this.cursor = Math.max(0, Math.min(cursor, this.draftText.length()));
        this.contextKind = contextKind == null ? "" : contextKind;
        this.contextTitle = contextTitle == null ? "" : contextTitle;
        this.contextMode = contextMode == null ? "" : contextMode;
        this.pendingQuestionId = pendingQuestionId == null ? "" : pendingQuestionId;
        this.expandedSection = expandedSection == null ? "" : expandedSection;
        this.searchQuery = searchQuery == null ? "" : searchQuery;
        this.selectedId = selectedId == null ? "" : selectedId;
        this.playbackPositionMs = playbackPositionMs < 0 ? -1 : playbackPositionMs;
        this.playbackRate = Float.isNaN(playbackRate) || playbackRate <= 0
                ? 1f : Math.max(0.25f, Math.min(4f, playbackRate));
        this.playbackPlaying = playbackPlaying && this.playbackPositionMs >= 0;
        this.stepIndex = Math.max(0, stepIndex);
    }

    static RouteP5P7State empty(String routeKey) {
        return new RouteP5P7State(routeKey, 0, "", 0, "", "", "", "",
                "", "", "", -1, 1f, false, 0);
    }

    boolean hasPendingQuestion() { return !pendingQuestionId.isEmpty(); }
    boolean hasContextChip() { return !contextTitle.isEmpty(); }
    boolean hasPlayback() { return playbackPositionMs >= 0; }

    // -- Versioned string codec. Fields URL-encoded; corrupt -> null. --

    String encode() {
        StringBuilder b = new StringBuilder("p5p7state.v1");
        b.append('|').append(enc(routeKey));
        b.append('|').append(scrollY);
        b.append('|').append(enc(draftText));
        b.append('|').append(cursor);
        b.append('|').append(enc(contextKind));
        b.append('|').append(enc(contextTitle));
        b.append('|').append(enc(contextMode));
        b.append('|').append(enc(pendingQuestionId));
        b.append('|').append(enc(expandedSection));
        b.append('|').append(enc(searchQuery));
        b.append('|').append(enc(selectedId));
        b.append('|').append(playbackPositionMs);
        b.append('|').append(Float.toString(playbackRate));
        b.append('|').append(playbackPlaying ? '1' : '0');
        b.append('|').append(stepIndex);
        return b.toString();
    }

    static RouteP5P7State decode(String raw) {
        if (raw == null) return null;
        try {
            String[] p = raw.split("\\|", -1);
            if (p.length != 16 || !"p5p7state.v1".equals(p[0])) return null;
            return new RouteP5P7State(
                    dec(p[1]), Integer.parseInt(p[2]), dec(p[3]),
                    Integer.parseInt(p[4]), dec(p[5]), dec(p[6]), dec(p[7]),
                    dec(p[8]), dec(p[9]), dec(p[10]), dec(p[11]),
                    Long.parseLong(p[12]), Float.parseFloat(p[13]),
                    "1".equals(p[14]), Integer.parseInt(p[15]));
        } catch (RuntimeException e) {
            return null; // fail closed: settled surface, never invented state
        }
    }

    private static String enc(String s) {
        try { return URLEncoder.encode(s, "UTF-8"); }
        catch (UnsupportedEncodingException e) { return ""; }
    }

    private static String dec(String s) {
        try { return URLDecoder.decode(s, "UTF-8"); }
        catch (UnsupportedEncodingException | IllegalArgumentException e) {
            throw new IllegalArgumentException("corrupt field", e);
        }
    }

    // -- Bundle form for RouteStateStore / onSaveInstanceState. --

    private static final String K = "routeP5P7.state";

    void writeTo(Bundle out) { if (out != null) out.putString(K, encode()); }

    static RouteP5P7State readFrom(Bundle in) {
        return in == null ? null : decode(in.getString(K));
    }

    @Override public boolean equals(Object o) {
        if (!(o instanceof RouteP5P7State)) return false;
        RouteP5P7State s = (RouteP5P7State) o;
        return scrollY == s.scrollY && cursor == s.cursor
                && playbackPositionMs == s.playbackPositionMs
                && Float.compare(playbackRate, s.playbackRate) == 0
                && playbackPlaying == s.playbackPlaying
                && stepIndex == s.stepIndex
                && routeKey.equals(s.routeKey) && draftText.equals(s.draftText)
                && contextKind.equals(s.contextKind)
                && contextTitle.equals(s.contextTitle)
                && contextMode.equals(s.contextMode)
                && pendingQuestionId.equals(s.pendingQuestionId)
                && expandedSection.equals(s.expandedSection)
                && searchQuery.equals(s.searchQuery)
                && selectedId.equals(s.selectedId);
    }

    @Override public int hashCode() {
        return Objects.hash(routeKey, scrollY, draftText, cursor, contextKind,
                contextTitle, contextMode, pendingQuestionId, expandedSection,
                searchQuery, selectedId, playbackPositionMs, playbackRate,
                playbackPlaying, stepIndex);
    }
}
