package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.SeekBar;

/**
 * Shared timeline control for an animated scene: Play or Pause, Replay, Start, End, a speed step (0.5x, 1x, 2x) and a scrub bar.
 * Only for scenes that really move (AnimatedSceneView.isAnimated). Buttons share a row up to font scale 1.15 and stack above it;
 * text is never shrunk. With the Android system animation scale at 0 nothing runs: Play switches between the first and final frame.
 */
// Programmatic-only view (this app inflates no XML layouts); the required-data constructor is the
// only entry point, so a tools constructor would need invented data.
@android.annotation.SuppressLint("ViewConstructor")
final class SceneTimelineControls extends LinearLayout {
    private static final float[] SPEEDS = {0.5f, 1f, 2f};
    private final AnimatedSceneView scene;
    private final Button play, replay, speed, start, end;
    private final SeekBar scrub;
    private boolean fromScene;

    SceneTimelineControls(Context c, AnimatedSceneView scene) {
        super(c);
        this.scene = scene;
        setOrientation(VERTICAL);
        play = button("Pause", "Pause or play the scene", v -> { if (scene.isPlaying()) scene.pause(); else scene.play(); refresh(); });
        replay = button("Replay", "Replay the scene from the start", v -> { scene.replay(); refresh(); });
        speed = button("Speed 1x", "Change playback speed", v -> {
            float cur = scene.getSpeed(), next = SPEEDS[0];
            for (float s : SPEEDS) if (s > cur + 0.01f) { next = s; break; }
            scene.setSpeed(next);
            refresh();
        });
        start = button("Start", "Go to the first frame", v -> { scene.setProgress(0f); refresh(); });
        end = button("End", "Go to the last frame", v -> { scene.setProgress(1f); refresh(); });
        Button[] all = {play, replay, speed};
        if (c.getResources().getConfiguration().fontScale > 1.15f) {
            for (Button b : all) addView(b, new LayoutParams(-1, -2));
        } else {
            LinearLayout row = new LinearLayout(c);
            for (Button b : all) row.addView(b, new LayoutParams(0, -2, 1f));
            addView(row, new LayoutParams(-1, -2));
        }
        // Start and End: a second row up to font scale 1.15, stacked above it.
        if (c.getResources().getConfiguration().fontScale > 1.15f) {
            addView(start, new LayoutParams(-1, -2));
            addView(end, new LayoutParams(-1, -2));
        } else {
            LinearLayout ends = new LinearLayout(c);
            ends.addView(start, new LayoutParams(0, -2, 1f));
            ends.addView(end, new LayoutParams(0, -2, 1f));
            addView(ends, new LayoutParams(-1, -2));
        }
        scrub = ActivityStage.scrub(c);
        scrub.setMax(1000);
        scrub.setContentDescription(scrub.getContext().getString(R.string.cd_position_in_scene));
        scrub.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int p, boolean user) { if (user && !fromScene) scene.setProgress(p / 1000f); }
            @Override public void onStartTrackingTouch(SeekBar bar) { }
            @Override public void onStopTrackingTouch(SeekBar bar) { }
        });
        addView(scrub, new LayoutParams(-1, Math.round(48 * c.getResources().getDisplayMetrics().density)));
        scene.setOnProgressListener(() -> post(this::refresh));
        refresh();
    }

    private Button button(String label, String description, OnClickListener l) {
        Button b = new Button(getContext());
        b.setAllCaps(false);
        b.setText(label);
        b.setContentDescription(description);
        b.setTextColor(TrequoTheme.TEXT);
        b.setMinHeight(Math.round(48 * getResources().getDisplayMetrics().density));
        GradientDrawable g = new GradientDrawable();
        g.setColor(TrequoTheme.SURFACE_RAISED);
        g.setStroke(Math.round(getResources().getDisplayMetrics().density), TrequoTheme.BORDER);
        g.setCornerRadius(12 * getResources().getDisplayMetrics().density);
        b.setBackground(g);
        b.setOnClickListener(l);
        return b;
    }

    private void refresh() {
        boolean reduced = TrequoTheme.reduceMotion(getContext());
        play.setText(getContext().getString(reduced
                ? (scene.getProgress() >= 1f ? R.string.lint_b_show_start : R.string.lint_b_show_end)
                : (scene.isPlaying() ? R.string.lint_b_pause : R.string.lint_b_play)));
        speed.setText(getContext().getString(R.string.lint_b_speed_labelled,
                scene.getSpeed() == Math.rint(scene.getSpeed())
                        ? String.valueOf((int) scene.getSpeed()) : String.valueOf(scene.getSpeed())));
        fromScene = true;
        scrub.setProgress(Math.round(scene.getProgress() * 1000f));
        fromScene = false;
    }

    /** Adds the controls under the scene only if it really moves. Returns the controls or null. */
    static SceneTimelineControls attach(LinearLayout parent, AnimatedSceneView scene) {
        if (!scene.isAnimated()) return null;
        SceneTimelineControls controls = new SceneTimelineControls(parent.getContext(), scene);
        LayoutParams lp = new LayoutParams(-1, -2);
        lp.bottomMargin = Math.round(8 * parent.getResources().getDisplayMetrics().density);
        parent.addView(controls, lp);
        return controls;
    }
}
