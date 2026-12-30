package com.pitchcraft.coach;

import android.os.Bundle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Immutable board state for the redesign pilot: players, ball, committed
 * choice and draft identity. Animation renders this state; it never owns it,
 * so rotation, background/return, rapid taps and process death all re-render
 * the same settled or stepped frame. Coordinates are pitch-normalised
 * (x: 0 own goal -> 1 attacking goal, y: 0 top touchline -> 1 bottom).
 */
final class BoardState {
    static final class Player {
        final int number;
        final float x, y;
        Player(int number, float x, float y) {
            this.number = number;
            this.x = clamp01(x); this.y = clamp01(y);
        }
        private static float clamp01(float v) {
            if (Float.isNaN(v)) return 0.5f;
            return Math.max(0f, Math.min(1f, v));
        }
        @Override public boolean equals(Object o) {
            if (!(o instanceof Player)) return false;
            Player p = (Player) o;
            return number == p.number && Float.compare(x, p.x) == 0 && Float.compare(y, p.y) == 0;
        }
        @Override public int hashCode() { return Objects.hash(number, x, y); }
    }

    final List<Player> players;
    final float ballX, ballY;
    final String draftId;
    final String choiceLaneId; // null until the learner commits; reveal is gated on this

    BoardState(List<Player> players, float ballX, float ballY, String draftId, String choiceLaneId) {
        this.players = Collections.unmodifiableList(new ArrayList<>(players == null ? Collections.emptyList() : players));
        this.ballX = Player.clamp01(ballX); this.ballY = Player.clamp01(ballY);
        this.draftId = draftId; this.choiceLaneId = choiceLaneId;
    }

    Player player(int number) {
        for (Player p : players) if (p.number == number) return p;
        return null;
    }

    BoardState withChoice(String laneId) {
        return new BoardState(players, ballX, ballY, draftId, laneId);
    }

    BoardState withPlayer(int number, float x, float y) {
        List<Player> next = new ArrayList<>(players.size());
        for (Player p : players) next.add(p.number == number ? new Player(number, x, y) : p);
        return new BoardState(next, ballX, ballY, draftId, choiceLaneId);
    }

    BoardState withBall(float x, float y) {
        return new BoardState(players, x, y, draftId, choiceLaneId);
    }

    /**
     * The Inside Run teaching example (labelled recreation, not match data):
     * #7 wide right pulls the opposing fullback out, #8 holds the inside lane,
     * ball with #7. Landmarks (#7, #8, ball) stay identifiable through the
     * scene -> board camera handoff.
     */
    static BoardState insideRun(String draftId) {
        List<Player> p = new ArrayList<>();
        p.add(new Player(7, 0.72f, 0.82f));   // winger, wide right
        p.add(new Player(8, 0.62f, 0.58f));   // inside runner
        p.add(new Player(2, 0.78f, 0.80f));   // opposing fullback, pulled wide
        p.add(new Player(5, 0.80f, 0.55f));   // opposing centre-back
        p.add(new Player(10, 0.55f, 0.45f));  // support
        return new BoardState(p, 0.72f, 0.82f, draftId, null);
    }

    private static final String K_PLAYERS = "board.players";
    private static final String K_BALL = "board.ball";
    private static final String K_DRAFT = "board.draftId";
    private static final String K_CHOICE = "board.choiceLaneId";

    Bundle toBundle() {
        Bundle b = new Bundle();
        float[] flat = new float[players.size() * 3];
        for (int i = 0; i < players.size(); i++) {
            Player p = players.get(i);
            flat[i * 3] = p.number; flat[i * 3 + 1] = p.x; flat[i * 3 + 2] = p.y;
        }
        b.putFloatArray(K_PLAYERS, flat);
        b.putFloatArray(K_BALL, new float[]{ballX, ballY});
        b.putString(K_DRAFT, draftId);
        b.putString(K_CHOICE, choiceLaneId);
        return b;
    }

    static BoardState fromBundle(Bundle b) {
        if (b == null) return null;
        float[] flat = b.getFloatArray(K_PLAYERS);
        float[] ball = b.getFloatArray(K_BALL);
        if (flat == null || ball == null || ball.length < 2) return null;
        List<Player> p = new ArrayList<>();
        for (int i = 0; i + 2 < flat.length; i += 3) {
            p.add(new Player(Math.round(flat[i]), flat[i + 1], flat[i + 2]));
        }
        return new BoardState(p, ball[0], ball[1], b.getString(K_DRAFT), b.getString(K_CHOICE));
    }

    @Override public boolean equals(Object o) {
        if (!(o instanceof BoardState)) return false;
        BoardState s = (BoardState) o;
        return players.equals(s.players)
                && Float.compare(ballX, s.ballX) == 0 && Float.compare(ballY, s.ballY) == 0
                && Objects.equals(draftId, s.draftId) && Objects.equals(choiceLaneId, s.choiceLaneId);
    }
    @Override public int hashCode() { return Objects.hash(players, ballX, ballY, draftId, choiceLaneId); }
}
