package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PlaybackStepControlsTest {
    private static MainActivity openBoard() {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("board"); // F-05: redirects to boardpro
        assertEquals("boardpro", a.page);
        return a;
    }

    private static PitchBoardView board(MainActivity a) {
        for (View v : HubSmokeSupport.all(a.body)) if (v instanceof PitchBoardView) return (PitchBoardView) v;
        throw new AssertionError("No PitchBoardView on the board page");
    }

    private static void addPhasesUntil(PitchBoardView b, int targetCount) {
        while (b.phaseCount() < targetCount) b.addPhase();
        assertEquals(targetCount, b.phaseCount());
    }

    private static View button(MainActivity a, String text) {
        View v = HubSmokeSupport.textButton(a.body, text);
        if (v == null) v = HubSmokeSupport.descButton(a.body, text);
        if (v == null && "Play".equals(text)) v = HubSmokeSupport.descButton(a.body, "Play the phases in order");
        if (v == null) throw new AssertionError("No button labelled " + text);
        return v;
    }

    private static android.widget.TextView buttonStarting(MainActivity a, String prefix) {
        for (View v : HubSmokeSupport.all(a.body)) {
            if (v instanceof android.widget.TextView && v.isClickable()) {
                CharSequence label = ((android.widget.TextView) v).getText();
                if (label != null && label.toString().startsWith(prefix)) return (android.widget.TextView) v;
            }
        }
        throw new AssertionError("No button starting with " + prefix);
    }

    @Test public void stepButtonsMoveWholePhasesAndClampAtEnds() {
        MainActivity a = openBoard();
        PitchBoardView b = board(a);
        View next = button(a, "Next phase");
        View previous = button(a, "Previous phase");
        assertFalse(next.isEnabled());
        assertFalse(previous.isEnabled());

        addPhasesUntil(b, 3);
        b.selectPhase(0);
        b.seekPlayback(0f);
        ShadowLooper.idleMainLooper();
        assertTrue(next.isEnabled());
        // Board18 boundary truth: Previous at the first
        // phase reads dead and speaks why; the clamp tap
        // below remains as handler safety, not the state.
        assertFalse(previous.isEnabled());
        assertTrue(String.valueOf(
                previous.getContentDescription())
                .endsWith(", first phase"));

        // Board19: a step glides through the pose blend --
        // destination is the active phase at once, the pose
        // on screen is between phases until it lands.
        HubSmokeSupport.tap(next);
        assertFalse(b.isPlaying());
        assertTrue("step glides, no jump cut", b.isGliding());
        assertEquals(1, b.activePhase());
        assertTrue(b.playbackPosition() < 1f);
        b.finishPhaseGlide();
        assertEquals(1f, b.playbackPosition(), 0.0001f);
        HubSmokeSupport.tap(next);
        b.finishPhaseGlide();
        assertEquals(2f, b.playbackPosition(), 0.0001f);
        assertFalse(next.isEnabled());
        assertTrue(String.valueOf(next.getContentDescription())
                .endsWith(", last phase"));
        HubSmokeSupport.tap(next);
        assertEquals(2f, b.playbackPosition(), 0.0001f);

        HubSmokeSupport.tap(previous);
        b.finishPhaseGlide();
        assertEquals(1f, b.playbackPosition(), 0.0001f);
        HubSmokeSupport.tap(previous);
        b.finishPhaseGlide();
        assertEquals(0f, b.playbackPosition(), 0.0001f);
        assertFalse(previous.isEnabled());
        HubSmokeSupport.tap(previous);
        assertEquals(0f, b.playbackPosition(), 0.0001f);

        b.seekPlayback(1.6f);
        HubSmokeSupport.tap(next);
        assertTrue("glide from fractional blend", b.isGliding());
        b.finishPhaseGlide();
        assertEquals(2f, b.playbackPosition(), 0.0001f);
        HubSmokeSupport.tap(previous);
        b.finishPhaseGlide();
        assertEquals(1f, b.playbackPosition(), 0.0001f);
        assertFalse(b.isPlaying());
    }

    @Test public void restartSeeksToZeroAndPauses() {
        MainActivity a = openBoard();
        PitchBoardView b = board(a);
        View restart = button(a, "Restart");
        assertFalse(restart.isEnabled());

        addPhasesUntil(b, 3);
        b.selectPhase(1);
        b.seekPlayback(1f);
        ShadowLooper.idleMainLooper();
        assertTrue(restart.isEnabled());

        assertTrue(b.play());
        assertTrue(b.isPlaying());
        HubSmokeSupport.tap(restart);
        assertFalse(b.isPlaying());
        assertTrue("restart glides home", b.isGliding());
        assertEquals(0, b.activePhase());
        b.finishPhaseGlide();
        assertEquals(0f, b.playbackPosition(), 0.0001f);
    }

    @Test public void speedCycleIncludesQuarterSpeed() {
        MainActivity a = openBoard();
        PitchBoardView b = board(a);
        android.widget.TextView speed = buttonStarting(a, "Speed ");
        assertEquals("Speed 1x", speed.getText().toString());

        HubSmokeSupport.tap(speed);
        assertEquals(2f, b.playbackSpeed(), 0.0001f);
        HubSmokeSupport.tap(speed);
        assertEquals(0.25f, b.playbackSpeed(), 0.0001f);
        assertEquals("Speed 0.25x", speed.getText().toString());
        HubSmokeSupport.tap(speed);
        assertEquals(0.5f, b.playbackSpeed(), 0.0001f);
        HubSmokeSupport.tap(speed);
        assertEquals(1f, b.playbackSpeed(), 0.0001f);
    }

    // Removed 16 Dec 2026: the system reduced-motion setting is ignored (owner decision); see ReducedMotionIgnoredTest.

    @Test public void playRunsWhenMotionIsOn() {
        MainActivity a = openBoard();
        PitchBoardView b = board(a);
        Settings.Global.putFloat(a.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
        addPhasesUntil(b, 3);
        b.selectPhase(0);
        b.seekPlayback(0f);
        ShadowLooper.idleMainLooper();
        b.setPlaybackSpeed(0.25f);
        HubSmokeSupport.tap(button(a, "Play"));
        assertTrue("Play starts the animation when system motion is on", b.isPlaying() || b.playbackPosition() > 1.0001f || b.isPlaybackPoseShown());
    }
}
