package com.pitchcraft.coach;

import android.os.Bundle;

/**
 * Inside Run pilot state machine. The selected thing becomes the thing used
 * next: LIBRARY cover -> SCENE -> PULL_WIDE -> CAMERA_TO_BOARD -> COMMIT ->
 * REVEAL -> DRILL -> SAVE_REOPEN -> GAME_MODEL_LINK, same crop/players/ball/
 * draft throughout. Back reverses one step at a time (exact reverse motion,
 * restoring card/scroll/draft) and only falls through to page history at
 * LIBRARY. State is independent of animation; rapid taps during a transition
 * cancel/reverse from the current fraction instead of queueing.
 */
final class PilotFlowController {
    enum Step { LIBRARY, SCENE_HOLD, PULL_WIDE, CAMERA_TO_BOARD, COMMIT, REVEAL, DRILL, SAVE_REOPEN, GAME_MODEL_LINK }

    private Step step = Step.LIBRARY;
    private BoardState board;
    private int coverIndex = -1;
    private int coverScrollPx = 0;
    private boolean transitioning = false;
    private float transitionFraction = 1f;

    Step step() { return step; }
    BoardState board() { return board; }
    int coverIndex() { return coverIndex; }
    int coverScrollPx() { return coverScrollPx; }
    boolean transitioning() { return transitioning; }
    float transitionFraction() { return transitionFraction; }

    void selectCover(int index, int scrollPx, BoardState initial) {
        coverIndex = index; coverScrollPx = scrollPx;
        if (initial != null) board = initial;
    }

    /** Advance one step. Returns false if a transition is already running (rapid tap). */
    boolean advance(BoardState next) {
        if (transitioning) return false;
        Step[] v = Step.values();
        if (step.ordinal() >= v.length - 1) return false;
        // Commit gate: REVEAL is unreachable without a committed choice.
        if (v[step.ordinal() + 1] == Step.REVEAL) {
            BoardState effective = next != null ? next : board;
            if (effective == null || effective.choiceLaneId == null) return false;
        }
        step = v[step.ordinal() + 1];
        if (next != null) board = next;
        return true;
    }

    /** Reverse one step; returns false at LIBRARY so navigation history takes over. */
    boolean back() {
        if (step == Step.LIBRARY) return false;
        step = Step.values()[step.ordinal() - 1];
        transitioning = false;
        transitionFraction = 1f;
        return true;
    }

    void beginTransition() { transitioning = true; transitionFraction = 0f; }
    void updateTransition(float fraction) { transitionFraction = MotionTokens.clamp01(fraction); }
    void endTransition() { transitioning = false; transitionFraction = 1f; }
    /** Cancel/reverse from wherever the motion currently is; never snap. */
    float cancelTransition() {
        float at = transitionFraction;
        transitioning = false;
        return at;
    }

    private static final String K_STEP = "pilot.step";
    private static final String K_BOARD = "pilot.board";
    private static final String K_COVER = "pilot.coverIndex";
    private static final String K_SCROLL = "pilot.coverScrollPx";

    Bundle save() {
        Bundle b = new Bundle();
        b.putString(K_STEP, step.name());
        if (board != null) b.putBundle(K_BOARD, board.toBundle());
        b.putInt(K_COVER, coverIndex);
        b.putInt(K_SCROLL, coverScrollPx);
        return b;
    }

    void restore(Bundle b) {
        if (b == null) return;
        String name = b.getString(K_STEP);
        if (name != null) {
            try { step = Step.valueOf(name); } catch (IllegalArgumentException ignored) { step = Step.LIBRARY; }
        }
        BoardState restored = BoardState.fromBundle(b.getBundle(K_BOARD));
        if (restored != null) board = restored;
        coverIndex = b.getInt(K_COVER, -1);
        coverScrollPx = b.getInt(K_SCROLL, 0);
        transitioning = false;
        transitionFraction = 1f;
    }
}
