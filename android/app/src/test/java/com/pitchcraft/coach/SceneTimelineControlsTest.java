package com.pitchcraft.coach;

import static org.junit.Assert.*;

import android.content.Intent;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

/** Shared scene timeline: scrub, play/pause, replay, speed, system scale 0, presence only on moving scenes. JVM only. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SceneTimelineControlsTest {
    private static JSONObject scene(boolean moving) throws Exception {
        String path = moving ? "[[30,30],[70,30]]" : "[[30,30],[30,30]]";
        return new JSONObject("{\"cap\":\"test scene\",\"anim\":{\"duration\":5,\"entities\":[{\"id\":\"p1\",\"type\":\"player\",\"num\":9,\"team\":\"us\",\"path\":" + path + "}]}}");
    }

    private static void collect(View v, java.util.List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out); }
    }

    private static Button button(View root, String startsWith) {
        java.util.List<View> all = new java.util.ArrayList<>(); collect(root, all);
        for (View v : all) if (v instanceof Button && ((Button) v).getText().toString().startsWith(startsWith)) return (Button) v;
        throw new AssertionError("no button " + startsWith);
    }

    private static SeekBar seek(View root) {
        java.util.List<View> all = new java.util.ArrayList<>(); collect(root, all);
        for (View v : all) if (v instanceof SeekBar) return (SeekBar) v;
        throw new AssertionError("no seek bar");
    }

    private static void setScale(android.content.Context c, float s) {
        Settings.Global.putFloat(c.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, s);
    }

    private static AnimatedSceneView make(android.content.Context c, JSONObject s) {
        AnimatedSceneView v = new AnimatedSceneView(c);
        v.setScene(s);
        return v;
    }

    @Test public void onlyMovingScenesGetControls() throws Exception {
        android.content.Context c = Robolectric.buildActivity(MainActivity.class).create().get();
        ActivityLoadHelper.awaitCurriculum((MainActivity) c);
        LinearLayout parent = new LinearLayout(c);
        assertNull("static scene has no timeline", SceneTimelineControls.attach(parent, make(c, scene(false))));
        assertEquals(0, parent.getChildCount());
        assertNotNull(SceneTimelineControls.attach(parent, make(c, scene(true))));
        assertEquals(1, parent.getChildCount());
    }

    @Test public void scrubSetsProgressAndHolds() throws Exception {
        android.content.Context c = Robolectric.buildActivity(MainActivity.class).create().get();
        ActivityLoadHelper.awaitCurriculum((MainActivity) c);
        setScale(c, 1f);
        AnimatedSceneView v = make(c, scene(true));
        SceneTimelineControls controls = new SceneTimelineControls(c, v);
        SeekBar bar = seek(controls);
        Shadows.shadowOf(bar).getOnSeekBarChangeListener().onProgressChanged(bar, 500, true);
        assertEquals(0.5f, v.getProgress(), 0.01f);
        assertFalse("scrubbing pauses", v.isPlaying());
        Shadows.shadowOf(bar).getOnSeekBarChangeListener().onProgressChanged(bar, 1000, true);
        assertEquals(1f, v.getProgress(), 0.01f);
    }

    @Test public void playPauseReplayAndSpeed() throws Exception {
        android.content.Context c = Robolectric.buildActivity(MainActivity.class).create().get();
        ActivityLoadHelper.awaitCurriculum((MainActivity) c);
        setScale(c, 1f);
        AnimatedSceneView v = make(c, scene(true));
        SceneTimelineControls controls = new SceneTimelineControls(c, v);
        assertTrue("starts playing", v.isPlaying());
        button(controls, "Pause").performClick();
        assertFalse(v.isPlaying());
        button(controls, "Play").performClick();
        assertTrue(v.isPlaying());
        v.setProgress(0.8f);
        button(controls, "Replay").performClick();
        assertTrue("progress after replay " + v.getProgress(), v.getProgress() < 0.1f);
        assertTrue(v.isPlaying());
        assertEquals(1f, v.getSpeed(), 0f);
        button(controls, "Speed").performClick(); assertEquals(2f, v.getSpeed(), 0f);
        button(controls, "Speed").performClick(); assertEquals(0.5f, v.getSpeed(), 0f);
        button(controls, "Speed").performClick(); assertEquals(1f, v.getSpeed(), 0f);
        assertEquals("Speed 1x", button(controls, "Speed").getText().toString());
    }

    // Removed 16 Dec 2026: the system reduced-motion setting is ignored (owner decision); see ReducedMotionIgnoredTest.

    @Test public void startAndEndButtonsJumpToTheEnds() throws Exception {
        android.content.Context c = Robolectric.buildActivity(MainActivity.class).create().get();
        ActivityLoadHelper.awaitCurriculum((MainActivity) c);
        setScale(c, 1f);
        AnimatedSceneView v = make(c, scene(true));
        SceneTimelineControls controls = new SceneTimelineControls(c, v);
        button(controls, "End").performClick();
        assertEquals(1f, v.getProgress(), 0.01f);
        assertFalse(v.isPlaying());
        button(controls, "Start").performClick();
        assertEquals(0f, v.getProgress(), 0.01f);
        assertFalse(v.isPlaying());
    }

    @Test @Config(sdk = 34, fontScale = 2.0f)
    public void buttonsStackAtLargeFont() throws Exception {
        android.content.Context c = Robolectric.buildActivity(MainActivity.class).create().get();
        ActivityLoadHelper.awaitCurriculum((MainActivity) c);
        SceneTimelineControls controls = new SceneTimelineControls(c, make(c, scene(true)));
        assertEquals("five stacked buttons plus the scrub bar", 6, controls.getChildCount());
    }

    @Test public void storyModeShowsControls() {
        Intent i = new Intent(androidx.test.core.app.ApplicationProvider.getApplicationContext(), StoryModeActivity.class).putExtra(StoryModeActivity.EXTRA_LESSON, "l4-27");
        StoryModeActivity a = Robolectric.buildActivity(StoryModeActivity.class, i).create().start().resume().visible().get();
        View root = a.getWindow().getDecorView();
        button(root, "Replay");
        assertNotNull(seek(root));
    }

    @Test public void transportLabelsWholeEnDeAndTargets64() throws Exception {
        // Lesson21 exhibit transport: labels EN+DE, at most two
        // whole words each, six visible words in total (cap 25),
        // 64dp floor on every transport and rail target.
        for (String key : new String[] {"play", "pause", "replay",
                "start", "end", "showStart", "showEnd", "speed"}) {
            for (boolean german : new boolean[] {false, true}) {
                String label = SceneTimelineControls.labelFor(key, german);
                assertFalse(label.trim().isEmpty());
                assertTrue(key + " whole words: " + label,
                        label.trim().split("\\s+").length <= 2);
                assertFalse(SceneTimelineControls
                        .descriptionFor(key, german).trim().isEmpty());
            }
        }
        assertEquals("Speed", SceneTimelineControls.labelFor("speed", false));
        assertEquals("Tempo", SceneTimelineControls.labelFor("speed", true));
        assertEquals("Wiederholen",
                SceneTimelineControls.labelFor("replay", true));
        assertTrue(SceneTimelineControls.VISIBLE_WORDS <= 25);
        assertEquals(64, SceneTimelineControls.MIN_TARGET_DP);
        assertEquals(64, SceneRail.MIN_TARGET_DP);
        android.content.Context c = Robolectric.buildActivity(MainActivity.class).create().get();
        ActivityLoadHelper.awaitCurriculum((MainActivity) c);
        SceneTimelineControls controls = new SceneTimelineControls(c, make(c, scene(true)));
        java.util.List<View> all = new java.util.ArrayList<>(); collect(controls, all);
        int buttons = 0;
        for (View v : all) {
            if (v instanceof Button) {
                buttons++;
                assertTrue("64dp target",
                        v.getMinimumHeight() >= PremiumUi.dp(c, 64));
            }
            if (v instanceof SeekBar) {
                assertTrue("64dp scrub",
                        v.getLayoutParams().height >= PremiumUi.dp(c, 64));
            }
        }
        assertEquals(5, buttons);
    }
}
