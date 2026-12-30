package com.pitchcraft.coach;

import android.os.Bundle;

import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * The single board identity for P4 (ROUTE-P4-P7-SPEC.md 1.2): one
 * {@link BoardState} (players, ball, draftId, committed choice) plus the
 * arrows, selection and cross-surface links that must survive
 * board -&gt; drill (drillnew) -&gt; session block -&gt; Game Model
 * (model/modelstudio) edit -&gt; save -&gt; reopen -&gt; Back bit-for-bit
 * in model terms. BoardState alone carries no arrows/selection, so this
 * wrapper is the identity; it never forks the players into a second copy
 * -- every edit returns a new BoardIdentity wrapping a new BoardState
 * with the same draftId.
 *
 * <p>Dirty tracking is explicit and visible: content edits bump
 * {@code revision}, {@link #markSaved()} records {@code savedRevision}
 * (idempotent -- saving twice records once), selection changes do not
 * dirty the board. Nothing here autosaves silently; the host shows the
 * saved/unsaved state and announces learner-caused outcomes only.
 *
 * <p>Persistence is a versioned string codec ({@link #encode()}/
 * {@link #decode(String)}) so save/reopen can be tested as pure logic,
 * plus a Bundle form for rotation/process death. Floats round-trip via
 * Float.toString/parseFloat exactly. Corrupt input decodes to null --
 * fail closed to an honest empty/start state, never an invented board.
 * Landing note: PitchBoardView keeps its own scenario/phases model
 * today; binding it to this identity (or adapting its scenario JSON
 * through encode/decode) is the wiring slice, not this prep.
 */
final class BoardIdentity {

    /** One drawn arrow, pitch-normalised like BoardState (x own goal -> attacking). */
    static final class Arrow {
        final String kind; // preserved verbatim from the drawing surface, never reclassified
        final float x1, y1, x2, y2;

        Arrow(String kind, float x1, float y1, float x2, float y2) {
            this.kind = kind == null || kind.isEmpty() ? "arrow" : kind;
            this.x1 = x1; this.y1 = y1; this.x2 = x2; this.y2 = y2;
        }

        @Override public boolean equals(Object o) {
            if (!(o instanceof Arrow)) return false;
            Arrow a = (Arrow) o;
            return kind.equals(a.kind)
                    && Float.compare(x1, a.x1) == 0 && Float.compare(y1, a.y1) == 0
                    && Float.compare(x2, a.x2) == 0 && Float.compare(y2, a.y2) == 0;
        }
        @Override public int hashCode() { return Objects.hash(kind, x1, y1, x2, y2); }
    }

    final BoardState board;
    final List<Arrow> arrows;
    final int selectedNumber;   // -1 = none; survives surfaces, does not dirty
    final long revision;        // content edits since creation
    final long savedRevision;   // revision at last explicit/autosave-visible save
    final String originRoute;   // where this board visit started (create/analyse/...)
    final String sessionBlockId; // "" when unlinked
    final String drillId;        // "" when unlinked (CustomDrillStore my-* id once saved)
    final String modelMomentId;  // "" when unlinked

    BoardIdentity(BoardState board, List<Arrow> arrows, int selectedNumber,
                  long revision, long savedRevision, String originRoute,
                  String sessionBlockId, String drillId, String modelMomentId) {
        if (board == null) throw new IllegalArgumentException("board");
        if (board.draftId == null || board.draftId.isEmpty()) {
            throw new IllegalArgumentException("draftId");
        }
        this.board = board;
        this.arrows = Collections.unmodifiableList(
                new ArrayList<>(arrows == null ? Collections.<Arrow>emptyList() : arrows));
        this.selectedNumber = selectedNumber;
        this.revision = revision;
        this.savedRevision = savedRevision;
        this.originRoute = originRoute == null ? "" : originRoute;
        this.sessionBlockId = sessionBlockId == null ? "" : sessionBlockId;
        this.drillId = drillId == null ? "" : drillId;
        this.modelMomentId = modelMomentId == null ? "" : modelMomentId;
    }

    static BoardIdentity of(BoardState board, String originRoute) {
        return new BoardIdentity(board, null, -1, 0, 0, originRoute, "", "", "");
    }

    String draftId() { return board.draftId; }
    boolean isDirty() { return revision != savedRevision; }
    boolean isEmpty() { return board.players.isEmpty() && arrows.isEmpty(); }

    private BoardIdentity edited(BoardState nextBoard, List<Arrow> nextArrows) {
        return new BoardIdentity(nextBoard, nextArrows, selectedNumber,
                revision + 1, savedRevision, originRoute,
                sessionBlockId, drillId, modelMomentId);
    }

    BoardIdentity withPlayerMoved(int number, float x, float y) {
        if (board.player(number) == null) return this;
        return edited(board.withPlayer(number, x, y), arrows);
    }

    BoardIdentity withBallMoved(float x, float y) {
        return edited(board.withBall(x, y), arrows);
    }

    BoardIdentity withArrowAdded(Arrow arrow) {
        if (arrow == null) return this;
        List<Arrow> next = new ArrayList<>(arrows);
        next.add(arrow);
        return edited(board, next);
    }

    /** Selection is restored state, not content: no revision bump, no dirty flag. */
    BoardIdentity withSelection(int number) {
        if (number == selectedNumber) return this;
        return new BoardIdentity(board, arrows, number, revision, savedRevision,
                originRoute, sessionBlockId, drillId, modelMomentId);
    }

    /** Link/unlink to session block, saved drill and Game Model moment; "" unlinks. */
    BoardIdentity withLinks(String sessionBlock, String drill, String modelMoment) {
        BoardIdentity next = new BoardIdentity(board, arrows, selectedNumber,
                revision, savedRevision, originRoute, sessionBlock, drill, modelMoment);
        return next.sameLinksAs(this) ? this
                : new BoardIdentity(board, arrows, selectedNumber, revision + 1,
                        savedRevision, originRoute, sessionBlock, drill, modelMoment);
    }

    /** Idempotent save marker: a second save with no edits records nothing new. */
    BoardIdentity markSaved() {
        if (!isDirty()) return this;
        return new BoardIdentity(board, arrows, selectedNumber, revision, revision,
                originRoute, sessionBlockId, drillId, modelMomentId);
    }

    /**
     * Cleared board, same draft identity. The caller retains the previous
     * identity for undo (confirm-or-undo rule); clearing is a content edit.
     */
    BoardIdentity cleared() {
        BoardState empty = new BoardState(new ArrayList<BoardState.Player>(),
                0.5f, 0.5f, board.draftId, null);
        return new BoardIdentity(empty, null, -1, revision + 1, savedRevision,
                originRoute, sessionBlockId, drillId, modelMomentId);
    }

    boolean sameLinksAs(BoardIdentity o) {
        return o != null && sessionBlockId.equals(o.sessionBlockId)
                && drillId.equals(o.drillId) && modelMomentId.equals(o.modelMomentId);
    }

    /** Same board content (draft, players, ball, choice, arrows), ignoring UI state. */
    boolean sameBoardAs(BoardIdentity o) {
        return o != null && board.equals(o.board) && arrows.equals(o.arrows);
    }

    /**
     * Identity assertion helper for edit-&gt;save-&gt;reopen-&gt;model-link
     * checks: names every field that differs, empty when bit-identical.
     */
    List<String> identityDiff(BoardIdentity o) {
        List<String> diff = new ArrayList<>();
        if (o == null) { diff.add("missing"); return diff; }
        if (!draftId().equals(o.draftId())) diff.add("draftId");
        if (!board.players.equals(o.board.players)) diff.add("players");
        if (Float.compare(board.ballX, o.board.ballX) != 0
                || Float.compare(board.ballY, o.board.ballY) != 0) diff.add("ball");
        if (!Objects.equals(board.choiceLaneId, o.board.choiceLaneId)) diff.add("choiceLaneId");
        if (!arrows.equals(o.arrows)) diff.add("arrows");
        if (selectedNumber != o.selectedNumber) diff.add("selection");
        if (!sameLinksAs(o)) diff.add("links");
        return diff;
    }

    // -- TalkBack / stepped equivalent: players in words, no dragging needed. --

    /**
     * "#7 wide right, high" -- flank from y (BoardState convention: y near
     * 1 is the right flank, as in BoardState.insideRun #7 wide right),
     * height from x (own goal -> attacking goal). Landing must confirm
     * left/right against the rendered board orientation on capture.
     */
    static String describePlayer(BoardState.Player p) {
        String flank = p.y <= 0.25f ? "wide left" : p.y >= 0.75f ? "wide right" : "central";
        String height = p.x >= 0.66f ? "high" : p.x <= 0.33f ? "deep" : "middle third";
        return "#" + p.number + " " + flank + ", " + height;
    }

    List<String> describeBoard() {
        List<String> lines = new ArrayList<>();
        for (BoardState.Player p : board.players) lines.add(describePlayer(p));
        return lines;
    }

    /**
     * Tap-to-pick: nearest player centre within maxDistance (pitch units),
     * ties resolve to the lowest number so overlapping tokens are
     * deterministic and announceable. -1 when nothing is in range.
     */
    int pickNearest(float x, float y, float maxDistance) {
        int best = -1;
        float bestDist = Float.MAX_VALUE;
        for (BoardState.Player p : board.players) {
            float d = (float) Math.hypot(p.x - x, p.y - y);
            if (d <= maxDistance && (d < bestDist - 1e-6f
                    || (Math.abs(d - bestDist) <= 1e-6f && (best < 0 || p.number < best)))) {
                best = p.number;
                bestDist = d;
            }
        }
        return best;
    }

    /** Tap-to-place alternative to dragging the selected player. */
    BoardIdentity placeSelectedAt(float x, float y) {
        if (selectedNumber < 0 || board.player(selectedNumber) == null) return this;
        return withPlayerMoved(selectedNumber,
                MotionTokens.clamp01(x), MotionTokens.clamp01(y));
    }

    // -- Versioned string codec: save -> reopen, pure and exactly round-tripping. --

    private static String enc(String s) {
        try { return URLEncoder.encode(s == null ? "" : s, "UTF-8"); }
        catch (UnsupportedEncodingException e) { return ""; }
    }

    private static String dec(String s) throws UnsupportedEncodingException {
        return URLDecoder.decode(s, "UTF-8");
    }

    String encode() {
        StringBuilder sb = new StringBuilder("v1");
        sb.append('|').append(enc(board.draftId));
        sb.append('|').append(enc(board.choiceLaneId));
        sb.append('|').append(board.ballX).append(',').append(board.ballY);
        sb.append('|').append(selectedNumber);
        sb.append('|').append(revision).append(',').append(savedRevision);
        sb.append('|').append(enc(originRoute));
        sb.append('|').append(enc(sessionBlockId));
        sb.append('|').append(enc(drillId));
        sb.append('|').append(enc(modelMomentId));
        sb.append('|');
        for (int i = 0; i < board.players.size(); i++) {
            BoardState.Player p = board.players.get(i);
            if (i > 0) sb.append(';');
            sb.append(p.number).append(',').append(p.x).append(',').append(p.y);
        }
        sb.append('|');
        for (int i = 0; i < arrows.size(); i++) {
            Arrow a = arrows.get(i);
            if (i > 0) sb.append(';');
            sb.append(enc(a.kind)).append(',').append(a.x1).append(',').append(a.y1)
                    .append(',').append(a.x2).append(',').append(a.y2);
        }
        return sb.toString();
    }

    /** Null on any corrupt/foreign input: fail closed, never invent a board. */
    static BoardIdentity decode(String raw) {
        if (raw == null || raw.isEmpty()) return null;
        try {
            String[] f = raw.split("\\|", -1);
            if (f.length != 12 || !"v1".equals(f[0])) return null;
            String draftId = dec(f[1]);
            if (draftId.isEmpty()) return null;
            String choice = dec(f[2]);
            String[] ball = f[3].split(",", -1);
            if (ball.length != 2) return null;
            float ballX = finite(ball[0]), ballY = finite(ball[1]);
            int selected = Integer.parseInt(f[4]);
            String[] rev = f[5].split(",", -1);
            if (rev.length != 2) return null;
            long revision = Long.parseLong(rev[0]);
            long savedRevision = Long.parseLong(rev[1]);
            List<BoardState.Player> players = new ArrayList<>();
            if (!f[10].isEmpty()) {
                for (String row : f[10].split(";", -1)) {
                    String[] c = row.split(",", -1);
                    if (c.length != 3) return null;
                    players.add(new BoardState.Player(
                            Integer.parseInt(c[0]), finite(c[1]), finite(c[2])));
                }
            }
            if (players.size() > 64) return null;
            List<Arrow> arrows = new ArrayList<>();
            if (!f[11].isEmpty()) {
                for (String row : f[11].split(";", -1)) {
                    String[] c = row.split(",", -1);
                    if (c.length != 5) return null;
                    arrows.add(new Arrow(dec(c[0]), finite(c[1]), finite(c[2]),
                            finite(c[3]), finite(c[4])));
                }
            }
            if (arrows.size() > 128) return null;
            BoardState state = new BoardState(players, ballX, ballY, draftId,
                    choice.isEmpty() ? null : choice);
            return new BoardIdentity(state, arrows, selected, revision, savedRevision,
                    dec(f[6]), dec(f[7]), dec(f[8]), dec(f[9]));
        } catch (Exception e) {
            return null;
        }
    }

    private static float finite(String s) {
        float v = Float.parseFloat(s);
        if (Float.isNaN(v) || Float.isInfinite(v)) throw new NumberFormatException(s);
        return v;
    }

    // -- Bundle form for rotation / background / process death (additive keys). --

    private static final String K_ENCODED = "boardIdentity.v1";

    Bundle toBundle() {
        Bundle b = new Bundle();
        b.putString(K_ENCODED, encode());
        return b;
    }

    static BoardIdentity fromBundle(Bundle b) {
        return b == null ? null : decode(b.getString(K_ENCODED));
    }

    @Override public boolean equals(Object o) {
        if (!(o instanceof BoardIdentity)) return false;
        BoardIdentity i = (BoardIdentity) o;
        return board.equals(i.board) && arrows.equals(i.arrows)
                && selectedNumber == i.selectedNumber
                && revision == i.revision && savedRevision == i.savedRevision
                && originRoute.equals(i.originRoute) && sameLinksAs(i);
    }
    @Override public int hashCode() {
        return Objects.hash(board, arrows, selectedNumber, revision, savedRevision,
                originRoute, sessionBlockId, drillId, modelMomentId);
    }
}
