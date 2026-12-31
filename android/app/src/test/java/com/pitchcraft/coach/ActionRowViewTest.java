package com.pitchcraft.coach;

import static org.junit.Assert.*;

import android.content.Context;
import android.view.View;

import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/** Shared action row: no fill, 25sp words, 1.5dp gold line, 52dp glass mark, row >= 52dp. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class ActionRowViewTest {

    @Test public void specConstants() {
        assertEquals(25f, ActionRowView.TEXT_SP, 0f);
        assertEquals(1.5f, ActionRowView.LINE_DP, 0f);
        assertEquals(52, ActionRowView.MARK_DP);
        assertTrue(ActionRowView.MIN_ROW_DP >= 52);
        assertEquals(0xFFF0C56A, ActionRowView.GOLD);
    }

    @Test public void noFillWholeRowTouchTalkBackLabel() {
        Context c = RuntimeEnvironment.getApplication();
        AtomicBoolean ran = new AtomicBoolean(false);
        ActionRowView row = ActionRowView.create(c, "Kick off",
                ActionRowView.Mark.BALL, () -> ran.set(true));
        assertNull("no filled background anywhere", row.getBackground());
        assertTrue(row.isClickable());
        assertTrue(row.isFocusable());
        assertEquals("Kick off", String.valueOf(row.getContentDescription()));
        float d = c.getResources().getDisplayMetrics().density;
        assertTrue("row at least 52dp", row.getMinimumHeight() >= Math.round(52 * d));
        row.measure(View.MeasureSpec.makeMeasureSpec(Math.round(384 * d), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        assertTrue(row.getMeasuredHeight() >= Math.round(52 * d));
        assertTrue(row.performClick());
        assertTrue(ran.get());
    }

    @Test public void marksAndQuietVariant() {
        Context c = RuntimeEnvironment.getApplication();
        assertEquals(ActionRowView.Mark.ARROW,
                ActionRowView.create(c, "Go on", ActionRowView.Mark.ARROW, () -> {}).mark());
        assertEquals(ActionRowView.Mark.VOICE,
                ActionRowView.create(c, "Speak", ActionRowView.Mark.VOICE, () -> {}).mark());
        ActionRowView quiet = ActionRowView.quiet(c, "Not now", () -> {});
        assertTrue(quiet.isQuiet());
        assertNull(quiet.getBackground());
        assertEquals("Not now", quiet.label());
    }
}
