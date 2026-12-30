package com.pitchcraft.coach;

import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Shared entry chrome for the 11 P7 Activities (staging prep;
 * ROUTE-P4-P7-SPEC.md section 5). Programmatic Views only: anchored
 * header (title/source from the verified Intent extras, supplied
 * by the Activity -- never invented here), micro-reveal content
 * slot via MaskRevealView, honest unavailable line with retry, and
 * stepped playback controls (&gt;=48dp, TalkBack-operable without
 * scrubbing) whose position/rate/playing restore from
 * RouteP5P7State. Unwired -- no Activity call site, no extras or
 * navigation semantics changed.
 *
 * <p>Entry grammar: expand from the originating object's exact
 * bounds only when it IS that object (Netflix, bounds model in
 * RouteP5P7Motion; shared-element wiring is landing work, reusing
 * the reader-expand host); otherwise settled entry with
 * micro-reveal. Deep-link/no-origin entry lands settled -- no fake
 * expand. ArticleWebActivity keeps its approved WebView exception:
 * this host is chrome around it, no motion inside the article,
 * Back = WebView history first (Activity-owned), summary readable
 * offline. Offline/embed-blocked = honest unavailable + data/text
 * path where it exists, never black-screen silence.
 *
 * <p>Announcements only for learner-caused outcomes (retry result,
 * step reached on explicit press is navigation -- silent). Reduced
 * motion stricter reading as CoachProfileHost. EN placeholders for
 * the existing language mechanism; DE/200%/dark untested here.
 */
final class ActivityEntryHost extends LinearLayout {

    interface Listener {
        void onBack();
        void onRetry();
        void onSeekStepped(long positionMs);
        void onStepStepped(int stepIndex);
    }

    private final TextView header;
    private final TextView status;
    private final MaskRevealView contentMask;
    private final LinearLayout controls;
    private Listener listener;
    private String activityKey = "";
    private long positionMs = -1;
    private long durationMs = -1;
    private float rate = 1f;
    private boolean playing;
    private int stepIndex;
    private int stepCount;

    ActivityEntryHost(Context context) {
        super(context);
        setOrientation(VERTICAL);
        header = row(context, "");
        TrequoA11y.heading(header);
        addView(header, new LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        status = TrequoA11y.liveRegion(row(context, ""));
        addView(status, new LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        contentMask = new MaskRevealView(context);
        contentMask.setDirection(MaskRevealView.Direction.LEFT_TO_RIGHT);
        contentMask.setFraction(1f);
        addView(contentMask, new LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        controls = new LinearLayout(context);
        controls.setOrientation(HORIZONTAL);
        addView(controls, new LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
    }

    private TextView row(Context context, String text) {
        TextView t = new TextView(context);
        t.setText(text);
        t.setTextSize(PremiumUi.BODY_SP); // sp: 200% reflows, header/CTA never clipped
        t.setMinHeight(PremiumUi.dp(context, 48));
        int pad = PremiumUi.dp(context, 8);
        t.setPadding(pad, pad, pad, pad);
        return t;
    }

    void setListener(Listener l) { listener = l; }
    void setActivityKey(String key) { activityKey = key == null ? "" : key; }
    long positionMs() { return positionMs; }
    boolean playing() { return playing; }
    int stepIndex() { return stepIndex; }
    float contentMaskFraction() { return contentMask.fraction(); }

    boolean motionEnabled() {
        return MotionTokens.animationsEnabled(getContext())
                && !TrequoTheme.reduceMotion(getContext());
    }

    /** Anchored header from extras; blank parts omitted, never invented. */
    void showHeader(String title, String source) {
        String t = title == null ? "" : title.trim();
        String s = source == null ? "" : source.trim();
        header.setText(s.isEmpty() ? t : (t.isEmpty() ? s : t + " - " + s));
    }

    void showStatus(String line) { status.setText(line == null ? "" : line); }

    /**
     * Content slot. animateReveal only for a genuine same-object
     * entry from a known origin; deep-link/no-origin settles.
     */
    void showContent(View content, boolean animateReveal) {
        contentMask.removeAllViews();
        if (content != null) {
            contentMask.addView(content, new LayoutParams(
                    LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        }
        if (animateReveal && motionEnabled() && content != null) {
            contentMask.setFraction(0f);
            contentMask.reveal(MotionTokens.REVEAL_MS, null);
        } else {
            contentMask.cancel();
            contentMask.setFraction(1f);
        }
    }

    /** Honest unavailable (offline/embed-blocked/error) + retry; data path stays. */
    void showUnavailable(String line) {
        showStatus(line);
        controls.removeAllViews();
        TextView retry = control("Retry", () -> {
            if (listener != null) listener.onRetry();
        });
        controls.addView(retry, new LayoutParams(
                LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
    }

    /**
     * Stepped playback controls: -10s / play-pause state / +10s,
     * each &gt;=48dp. Seek follows the model clamp; the Activity
     * applies it to the real player and reports back position.
     */
    void showPlaybackControls(long position, long duration,
                              float playbackRate, boolean isPlaying) {
        positionMs = position < 0 ? -1 : position;
        durationMs = duration;
        rate = playbackRate <= 0 ? 1f : playbackRate;
        playing = isPlaying && positionMs >= 0;
        controls.removeAllViews();
        controls.addView(control("Back 10 seconds", () -> seekStepped(-10_000L)),
                new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        TextView state = row(getContext(), playing ? "Playing" : "Paused");
        state.setContentDescription(state.getText());
        controls.addView(state, new LayoutParams(
                LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        controls.addView(control("Forward 10 seconds", () -> seekStepped(10_000L)),
                new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
    }

    void seekStepped(long deltaMs) {
        if (positionMs < 0) return;
        positionMs = RouteP5P7Motion.steppedSeekMs(positionMs, deltaMs, durationMs);
        if (listener != null) listener.onSeekStepped(positionMs);
    }

    /** Stepped scene/beat controls (reader/story/pitch steps), input-only advance. */
    void showStepControls(int index, int count) {
        stepCount = Math.max(0, count);
        stepIndex = RouteP5P7Motion.steppedIndex(index, 0, stepCount);
        controls.removeAllViews();
        controls.addView(control("Previous step", () -> stepStepped(-1)),
                new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        TextView state = row(getContext(), stepCount == 0 ? ""
                : "Step " + (stepIndex + 1) + " of " + stepCount);
        state.setContentDescription(state.getText());
        controls.addView(state, new LayoutParams(
                LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        controls.addView(control("Next step", () -> stepStepped(1)),
                new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
    }

    void stepStepped(int delta) {
        stepIndex = RouteP5P7Motion.steppedIndex(stepIndex, delta, stepCount);
        if (listener != null) listener.onStepStepped(stepIndex);
    }

    private TextView control(String label, Runnable action) {
        TextView t = row(getContext(), label);
        t.setMinWidth(PremiumUi.dp(getContext(), 48));
        t.setContentDescription(label);
        TrequoA11y.buttonRole(t);
        t.setOnClickListener(v -> action.run());
        return t;
    }

    /** Cancel/rotation/background: settled content, position kept, no replay. */
    void settle() {
        contentMask.cancel();
        contentMask.setFraction(1f);
    }

    RouteP5P7State snapshot(int scrollY, String selectedId) {
        return new RouteP5P7State(activityKey, scrollY, "", 0, "", "", "",
                "", "", "", selectedId, positionMs, rate, playing, stepIndex);
    }

    void saveTo(Bundle out, RouteP5P7State state) {
        if (out != null && state != null) state.writeTo(out);
    }

    /**
     * Process-death restore from saved state (extras re-read by the
     * Activity): position/rate/playing/step restored settled, never
     * a blank restart. Null absent/corrupt -- fail closed.
     */
    RouteP5P7State restoreFrom(Bundle in) {
        RouteP5P7State state = RouteP5P7State.readFrom(in);
        if (state == null) return null;
        activityKey = state.routeKey;
        positionMs = state.playbackPositionMs;
        rate = state.playbackRate;
        playing = state.playbackPlaying;
        stepIndex = state.stepIndex;
        settle();
        return state;
    }

    @Override protected void onDetachedFromWindow() {
        settle();
        super.onDetachedFromWindow();
    }
}
