package com.pitchcraft.coach;

import android.os.Bundle;

import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.util.Objects;

/**
 * Per-route restore snapshot for P4 surfaces (ROUTE-P4-P7-SPEC.md 1.2):
 * scroll Y, selection, draft text + cursor, expanded section, settled
 * board camera fraction and the shared {@link BoardIdentity}, recorded
 * on exit and restored after render so Back returns the exact surface.
 * RouteStateStore remains the store; this is the typed value put in it
 * (one state key per board), instead of each screen inventing
 * Bundle keys. Rotation/background/process death re-render the settled
 * frame from this snapshot -- no entrance replay.
 *
 * <p>Values are clamped at construction (scroll &gt;= 0, cursor inside
 * the draft, camera 0..1) so a stale snapshot can never restore an
 * impossible state. The string codec is pure and exactly round-tripping
 * (draft text may contain any characters); corrupt input decodes to
 * null, fail closed. Bitmaps/URI grants are never serialised here.
 */
final class BoardRouteState {

    final String route;
    final int scrollY;
    final String selectionId;     // tool/block/drill/moment id, "" when none
    final String draftText;       // editor/note/planner draft, "" when none
    final int cursor;             // clamped to draftText length
    final String expandedSection; // "" when none
    final float cameraFraction;   // settled value only, 0 scene .. 1 board
    final String boardEncoded;    // BoardIdentity.encode(), "" when route has no board

    BoardRouteState(String route, int scrollY, String selectionId, String draftText,
                    int cursor, String expandedSection, float cameraFraction,
                    String boardEncoded) {
        this.route = route == null ? "" : route;
        this.scrollY = Math.max(0, scrollY);
        this.selectionId = selectionId == null ? "" : selectionId;
        this.draftText = draftText == null ? "" : draftText;
        this.cursor = Math.max(0, Math.min(this.draftText.length(), cursor));
        this.expandedSection = expandedSection == null ? "" : expandedSection;
        this.cameraFraction = MotionTokens.clamp01(cameraFraction);
        this.boardEncoded = boardEncoded == null ? "" : boardEncoded;
    }

    static BoardRouteState of(String route, int scrollY, String selectionId,
                              String draftText, int cursor, String expandedSection,
                              float cameraFraction, BoardIdentity identity) {
        return new BoardRouteState(route, scrollY, selectionId, draftText, cursor,
                expandedSection, cameraFraction,
                identity == null ? "" : identity.encode());
    }

    /** The restored board, or null when this route carried none / it is corrupt. */
    BoardIdentity boardIdentity() {
        return boardEncoded.isEmpty() ? null : BoardIdentity.decode(boardEncoded);
    }

    BoardRouteState withDraft(String text, int cursorPos) {
        return new BoardRouteState(route, scrollY, selectionId, text, cursorPos,
                expandedSection, cameraFraction, boardEncoded);
    }

    BoardRouteState withScrollSelection(int scroll, String selection) {
        return new BoardRouteState(route, scroll, selection, draftText, cursor,
                expandedSection, cameraFraction, boardEncoded);
    }

    // -- Pure codec (same fail-closed discipline as BoardIdentity). --

    private static String enc(String s) {
        try { return URLEncoder.encode(s, "UTF-8"); }
        catch (UnsupportedEncodingException e) { return ""; }
    }

    String encode() {
        return "v1|" + enc(route) + '|' + scrollY + '|' + enc(selectionId)
                + '|' + enc(draftText) + '|' + cursor + '|' + enc(expandedSection)
                + '|' + cameraFraction + '|' + enc(boardEncoded);
    }

    static BoardRouteState decode(String raw) {
        if (raw == null || raw.isEmpty()) return null;
        try {
            String[] f = raw.split("\\|", -1);
            if (f.length != 9 || !"v1".equals(f[0])) return null;
            float camera = Float.parseFloat(f[7]);
            if (Float.isNaN(camera) || Float.isInfinite(camera)) return null;
            return new BoardRouteState(URLDecoder.decode(f[1], "UTF-8"),
                    Integer.parseInt(f[2]), URLDecoder.decode(f[3], "UTF-8"),
                    URLDecoder.decode(f[4], "UTF-8"), Integer.parseInt(f[5]),
                    URLDecoder.decode(f[6], "UTF-8"), camera,
                    URLDecoder.decode(f[8], "UTF-8"));
        } catch (Exception e) {
            return null;
        }
    }

    // -- Bundle form for RouteStateStore / instance state (additive key). --

    private static final String K_ENCODED = "boardRouteState.v1";

    Bundle toBundle() {
        Bundle b = new Bundle();
        b.putString(K_ENCODED, encode());
        return b;
    }

    static BoardRouteState fromBundle(Bundle b) {
        return b == null ? null : decode(b.getString(K_ENCODED));
    }

    @Override public boolean equals(Object o) {
        if (!(o instanceof BoardRouteState)) return false;
        BoardRouteState s = (BoardRouteState) o;
        return route.equals(s.route) && scrollY == s.scrollY
                && selectionId.equals(s.selectionId) && draftText.equals(s.draftText)
                && cursor == s.cursor && expandedSection.equals(s.expandedSection)
                && Float.compare(cameraFraction, s.cameraFraction) == 0
                && boardEncoded.equals(s.boardEncoded);
    }
    @Override public int hashCode() {
        return Objects.hash(route, scrollY, selectionId, draftText, cursor,
                expandedSection, cameraFraction, boardEncoded);
    }
}
