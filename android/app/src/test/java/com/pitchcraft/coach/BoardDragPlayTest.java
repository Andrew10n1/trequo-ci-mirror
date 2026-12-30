package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * Defect 4 of the F-1 board patch: pressing Play while a drag is still in progress (finger down and moved, no ACTION_UP yet,
 * for example a second pointer, TalkBack or a hardware key starting playback) dropped the drag without an undo step.
 * Real touch sequence: DOWN on a placed player, two MOVE events, then play(). Before the fix the moved player is part of the
 * stored state but undo() reverts the earlier phase change instead of the move.
 * Authored statically; NOT compiled or run by the author.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class BoardDragPlayTest {
    private static final int W = 1000, H = 700;

    private static String state(PitchBoardView b) throws Exception {
        java.lang.reflect.Method m = PitchBoardView.class.getDeclaredMethod("stateString");
        m.setAccessible(true);
        return (String) m.invoke(b);
    }

    private static void touch(PitchBoardView b, int action, float x, float y) {
        long t = SystemClock.uptimeMillis();
        MotionEvent e = MotionEvent.obtain(t, t, action, x, y, 0);
        b.dispatchTouchEvent(e);
        e.recycle();
    }

    @Test public void playDuringAnUnfinishedDragKeepsTheMoveAsAnUndoStep() throws Exception {
        PitchBoardView b = new PitchBoardView(RuntimeEnvironment.getApplication());
        b.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        b.layout(0, 0, W, H);
        assertTrue(b.placeAtCentre());            // player at board (50,30) = the centre of the view
        b.addPhase();                             // playback needs two phases
        b.selectPhase(0);
        String before = state(b);

        touch(b, MotionEvent.ACTION_DOWN, W / 2f, H / 2f);
        touch(b, MotionEvent.ACTION_MOVE, W / 2f + 40f, H / 2f + 20f);
        touch(b, MotionEvent.ACTION_MOVE, W / 2f + 90f, H / 2f + 60f);
        assertNotEquals("the drag did not move the player", before, state(b));

        assertTrue(b.play());                     // no ACTION_UP was sent
        b.stopPlayback();
        assertFalse(b.isPlaying());

        assertTrue(b.undo());
        assertEquals("undo should revert exactly the drag", before, state(b));
    }
}
