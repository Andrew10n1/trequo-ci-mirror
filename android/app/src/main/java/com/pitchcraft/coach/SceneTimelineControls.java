package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

/**
 * Shared timeline control for an animated scene: Play or Pause, Replay, Start, End, a speed step (0.5x, 1x, 2x) and a scrub bar.
 * Only for scenes that really move (AnimatedSceneView.isAnimated). Buttons share a row up to font scale 1.15 and stack above it;
 * text is never shrunk. With the Android system animation scale at 0 nothing runs: Play switches between the first and final frame.
 *
 * Lesson21 whole-family Exhibit redesign (scene transport, with
 * SceneRail): the old rounded raised buttons are square hairline
 * exhibit rows on the deep-violet room ground, play in cream and
 * the rest muted, gold 0 here (gold once stays on the reader
 * way-on), every label EN+DE and at most two whole words (the
 * whole transport reads in six visible words, well under the
 * 25-word above-fold cap), DE compounds never break mid-word,
 * every target at the 64dp exhibit floor, entrance motion rises
 * and settles to the exact rest pose. Handlers, speeds, scrub
 * behaviour and destinations are unchanged.
 */
// Programmatic-only view (this app inflates no XML layouts); the required-data constructor is the
// only entry point, so a tools constructor would need invented data.
@android.annotation.SuppressLint("ViewConstructor")
final class SceneTimelineControls extends LinearLayout {
    private static final float[] SPEEDS = {0.5f, 1f, 2f};

    static final int MIN_TARGET_DP = 64;
    /** Visible transport words: play 1 + replay 1 + speed 2 +
        start 1 + end 1. Pure, pinned. */
    static final int VISIBLE_WORDS = 6;

    /** Transport label EN+DE, at most two whole words. Pure,
        pinned; full meaning stays in the content description. */
    static String labelFor(String key, boolean german) {
        switch (key) {
            case "play": return german ? "Abspielen" : "Play";
            case "pause": return german ? "Pause" : "Pause";
            case "replay": return german ? "Wiederholen" : "Replay";
            case "start": return german ? "Anfang" : "Start";
            case "end": return german ? "Ende" : "End";
            case "showStart": return german ? "Anfang zeigen" : "Show start";
            case "showEnd": return german ? "Ende zeigen" : "Show end";
            default: return german ? "Tempo" : "Speed";
        }
    }

    /** Transport content description EN+DE. Pure, pinned. */
    static String descriptionFor(String key, boolean german) {
        switch (key) {
            case "play": return german
                    ? "Szene anhalten oder abspielen"
                    : "Pause or play the scene";
            case "replay": return german
                    ? "Szene von Anfang an wiederholen"
                    : "Replay the scene from the start";
            case "start": return german
                    ? "Zum ersten Bild springen" : "Go to the first frame";
            case "end": return german
                    ? "Zum letzten Bild springen" : "Go to the last frame";
            default: return german
                    ? "Abspieltempo wechseln" : "Change playback speed";
        }
    }

    /** Whole-word wrapping only: no hyphenation, balanced lines,
        so DE compounds (Wiederholen) never break mid-word. */
    static void wholeWords(TextView view) {
        view.setHyphenationFrequency(
                android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        view.setBreakStrategy(
                android.graphics.text.LineBreaker.BREAK_STRATEGY_BALANCED);
        view.setIncludeFontPadding(true);
    }

    /** Entrance pose moves (rise + settle) and rests exact;
        reduced motion unchanged. */
    static void entrance(View view, long delayMs) {
        if (view == null || TrequoTheme.reduceMotion(view.getContext())) return;
        view.setAlpha(0f);
        view.setTranslationY(PremiumUi.dp(view.getContext(), 28));
        view.setScaleX(.985f);
        view.setScaleY(.985f);
        view.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
                .setStartDelay(Math.max(0, delayMs))
                .setDuration(TrequoTheme.MOTION_PAGE_MS)
                .start();
    }

    private final AnimatedSceneView scene;
    private final Button play, replay, speed, start, end;
    private final SeekBar scrub;
    private boolean fromScene;

    SceneTimelineControls(Context c, AnimatedSceneView scene) {
        super(c);
        this.scene = scene;
        setOrientation(VERTICAL);
        setTag("lesson-scene-transport");
        boolean german = AppLanguage.german(c);
        play = button("play", true, german,
                v -> { if (scene.isPlaying()) scene.pause(); else scene.play(); refresh(); });
        replay = button("replay", false, german,
                v -> { scene.replay(); refresh(); });
        speed = button("speed", false, german, v -> {
            float cur = scene.getSpeed(), next = SPEEDS[0];
            for (float s : SPEEDS) if (s > cur + 0.01f) { next = s; break; }
            scene.setSpeed(next);
            refresh();
        });
        start = button("start", false, german,
                v -> { scene.setProgress(0f); refresh(); });
        end = button("end", false, german,
                v -> { scene.setProgress(1f); refresh(); });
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
        scrub.setTag("lesson-scene-scrub");
        scrub.setContentDescription(scrub.getContext().getString(R.string.cd_position_in_scene));
        scrub.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int p, boolean user) { if (user && !fromScene) scene.setProgress(p / 1000f); }
            @Override public void onStartTrackingTouch(SeekBar bar) { }
            @Override public void onStopTrackingTouch(SeekBar bar) { }
        });
        addView(scrub, new LayoutParams(-1,
                PremiumUi.dp(c, MIN_TARGET_DP)));
        entrance(play, 0);
        entrance(replay, 40);
        entrance(speed, 80);
        entrance(start, 120);
        entrance(end, 160);
        entrance(scrub, 200);
        scene.setOnProgressListener(() -> post(this::refresh));
        refresh();
    }

    /** Square hairline exhibit row, never a rounded raised
        button: play is the cream row, the rest muted; gold 0. */
    private Button button(String key, boolean primary, boolean german,
            OnClickListener l) {
        Button b = new Button(getContext());
        b.setAllCaps(false);
        b.setTag("lesson-scene-" + key);
        b.setText(labelFor(key, german));
        b.setContentDescription(descriptionFor(key, german));
        b.setTextSize(16f);
        b.setTypeface(TrequoType.sans(getContext()));
        b.setTextColor(primary ? PremiumUi.CREAM : TrequoTheme.TEXT_MUTED);
        b.setMinHeight(PremiumUi.dp(getContext(), MIN_TARGET_DP));
        b.setMinimumHeight(PremiumUi.dp(getContext(), MIN_TARGET_DP));
        GradientDrawable g = new GradientDrawable();
        g.setColor(ExhibitRoom.GROUND);
        g.setStroke(Math.max(1, PremiumUi.dp(getContext(), 1)),
                primary ? PremiumUi.CREAM : PremiumUi.HAIRLINE);
        b.setBackground(g);
        wholeWords(b);
        b.setOnClickListener(l);
        return b;
    }

    private void refresh() {
        boolean german = AppLanguage.german(getContext());
        boolean reduced = TrequoTheme.reduceMotion(getContext());
        play.setText(labelFor(reduced
                ? (scene.getProgress() >= 1f ? "showStart" : "showEnd")
                : (scene.isPlaying() ? "pause" : "play"), german));
        replay.setText(labelFor("replay", german));
        start.setText(labelFor("start", german));
        end.setText(labelFor("end", german));
        speed.setText(labelFor("speed", german) + " "
                + (scene.getSpeed() == Math.rint(scene.getSpeed())
                        ? String.valueOf((int) scene.getSpeed())
                        : String.valueOf(scene.getSpeed())) + "x");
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
