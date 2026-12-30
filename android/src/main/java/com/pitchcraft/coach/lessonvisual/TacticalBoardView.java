package com.pitchcraft.coach.lessonvisual;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;

/**
 * Tactical board — Android View (lane D). Renders {@link TacticalBoardModel}
 * on the shared {@link PitchView}. Programmatic only, NOT wired.
 *
 * Reduced motion: detected from the system animator-duration scale (0 = off)
 * or forced by the caller. Playback then STEP-THROUGHs: play() never
 * auto-animates or fades; next()/previous() cut instantly between keyframes
 * and every instructional change is still shown (UiUxSpec, 16 Dec 2026).
 */
public class TacticalBoardView extends PitchView {
    public interface OnBoardChange {
        void onBoardChange(TacticalBoardModel.PlayState state, int keyframeIndex,
                           String caption, String changeDescription);
    }

    private static final long FRAME_MS = 16;

    private TacticalBoardModel.BoardAnimation animation;
    private TacticalBoardModel.Playback playback;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private OnBoardChange listener;
    private PitchModel.Frame lastAnnounced;

    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            if (playback == null) return;
            boolean stillPlaying = playback.tick(FRAME_MS);
            render();
            if (stillPlaying) handler.postDelayed(this, FRAME_MS);
            else announce();
        }
    };

    public TacticalBoardView(Context context) { super(context); }

    /** True when the system has animations disabled (animator duration scale 0). */
    public static boolean systemReducedMotion(Context context) {
        float scale = Settings.Global.getFloat(context.getContentResolver(),
            Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
        return scale == 0f;
    }

    public void setAnimation(TacticalBoardModel.BoardAnimation animation, boolean reducedMotion) {
        stopTicker();
        this.animation = animation;
        this.playback = new TacticalBoardModel.Playback(animation, reducedMotion);
        this.lastAnnounced = null;
        render();
        announce();
    }
    public void setOnBoardChange(OnBoardChange listener) { this.listener = listener; }
    public TacticalBoardModel.Playback playback() { return playback; }

    public void play() {
        if (playback == null) return;
        playback.play();
        render();
        if (!playback.reducedMotion()
                && playback.state() == TacticalBoardModel.PlayState.PLAYING) {
            stopTicker();
            handler.postDelayed(ticker, FRAME_MS);
        }
        announce();
    }
    public void pause() {
        if (playback == null) return;
        playback.pause();
        stopTicker();
        render();
        announce();
    }
    /** Instant cut to the next keyframe — the reduced-motion way to "play". */
    public void next() {
        if (playback == null) return;
        stopTicker();
        playback.next();
        render();
        announce();
    }
    public void previous() {
        if (playback == null) return;
        stopTicker();
        playback.previous();
        render();
        announce();
    }
    public void restart() {
        if (playback == null) return;
        stopTicker();
        playback.restart();
        render();
        announce();
    }

    private void render() {
        if (playback != null) setFrame(playback.currentFrame());
    }

    private void announce() {
        if (playback == null || listener == null) return;
        PitchModel.Frame now = playback.currentFrame();
        String change = lastAnnounced == null ? ""
            : TacticalBoardModel.diff(lastAnnounced, now).describe();
        lastAnnounced = now;
        listener.onBoardChange(playback.state(), playback.keyframeIndex(),
            now.caption() == null ? "" : now.caption(), change);
    }

    private void stopTicker() { handler.removeCallbacks(ticker); }

    @Override protected void onDetachedFromWindow() {
        stopTicker();
        super.onDetachedFromWindow();
    }
}
