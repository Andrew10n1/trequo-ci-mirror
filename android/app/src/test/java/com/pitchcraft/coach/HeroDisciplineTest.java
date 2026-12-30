package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * Audit finding 3 (14 Dec 2026): task-hero discipline. Hero capped at
 * ~32% of viewport, metadata chips single-line ellipsized (never a
 * wrapping oval), Back a compact 48dp text button (never a giant
 * full-width pill). Android-touching: Robolectric + sdk 34.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h800dp")
public class HeroDisciplineTest {

    @Test public void heroCapMathIs32Percent() {
        assertEquals(224, BroadcastUi.HeroDiscipline.capDp(700));
        assertEquals(256, BroadcastUi.HeroDiscipline.capDp(800));
        assertEquals(0, BroadcastUi.HeroDiscipline.capDp(0));
        // Desired 380dp photo hero caps to the viewport share...
        assertEquals(224, BroadcastUi.HeroDiscipline.heightDp(380, 700));
        // ...a hero already under the cap keeps its height...
        assertEquals(180, BroadcastUi.HeroDiscipline.heightDp(180, 700));
        // ...and ScreenLayout is the same authority, not a second rule.
        assertEquals(ScreenLayout.heroTaskHeightDp(380, 700),
                BroadcastUi.HeroDiscipline.heightDp(380, 700));
        assertEquals(0, BroadcastUi.HeroDiscipline.heightDp(0, 700));
        assertEquals(380, BroadcastUi.HeroDiscipline.heightDp(380, 0));
    }

    @Test public void fixedHeroAppliesCappedHeight() {
        Context c = RuntimeEnvironment.getApplication();
        View cover = new View(c);
        BroadcastUi.HeroDiscipline.applyFixedHero(cover, 380);
        int viewportDp = c.getResources().getConfiguration().screenHeightDp;
        int expectedPx = PremiumUi.dp(c,
                BroadcastUi.HeroDiscipline.heightDp(380, viewportDp));
        assertEquals(expectedPx, cover.getLayoutParams().height);
        assertTrue(cover.getLayoutParams().height
                <= PremiumUi.dp(c, BroadcastUi.HeroDiscipline.capDp(viewportDp)));
    }

    @Test public void chipIsSingleLineEllipsized() {
        Context c = RuntimeEnvironment.getApplication();
        TextView chip = BroadcastUi.chip(c, "Session · Dec 13, 2026");
        assertEquals(1, chip.getMaxLines());
        assertEquals(TextUtils.TruncateAt.END, chip.getEllipsize());
        // Full text survives for TalkBack even when visually ellipsized.
        assertEquals("Session · Dec 13, 2026", chip.getContentDescription());
    }

    @Test public void heroChipsShareOneRowAndHeadlineIsCapped() {
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout hero = BroadcastUi.hero(c, "Pressing", "Win it back high.",
                "Read the board. Make the call.",
                "Real match", "3/12 tried", "Session · Dec 13, 2026");
        // Chips flow over rows by a character budget so none is squeezed into an ellipsis: every
        // label survives whole, on a single line, and the three chips never share one row.
        int chips = 0;
        for (int r = 0; r < hero.getChildCount(); r++) {
            if (!(hero.getChildAt(r) instanceof LinearLayout)) continue;
            LinearLayout chipRow = (LinearLayout) hero.getChildAt(r);
            for (int i = 0; i < chipRow.getChildCount(); i++) {
                TextView chip = (TextView) chipRow.getChildAt(i);
                chips++;
                assertEquals(1, chip.getMaxLines());
                assertEquals(TextUtils.TruncateAt.END, chip.getEllipsize());
                assertEquals(ViewGroup.LayoutParams.WRAP_CONTENT, chip.getLayoutParams().width);
            }
        }
        assertEquals(3, chips);
        float density = c.getResources().getDisplayMetrics().density;
        float fontScale = c.getResources().getConfiguration().fontScale;
        float capPx = BroadcastUi.HeroDiscipline.HEADLINE_SP * density * fontScale;
        boolean sawHeadline = false;
        for (int i = 0; i < hero.getChildCount(); i++) {
            View v = hero.getChildAt(i);
            if (v instanceof TextView && ((TextView) v).getTextSize() > 20 * density) {
                sawHeadline = true;
                assertTrue(((TextView) v).getTextSize() <= capPx + 0.5f);
                assertEquals(BroadcastUi.HeroDiscipline.HEADLINE_MAX_LINES,
                        ((TextView) v).getMaxLines());
            }
        }
        assertTrue(sawHeadline);
        assertEquals(0f, hero.getElevation(), 0.01f); // no glow/shadow tell
    }

    @Test public void backIsCompactTextButtonWith48dpTarget() {
        Context c = RuntimeEnvironment.getApplication();
        boolean[] clicked = {false};
        TextView back = BroadcastUi.HeroDiscipline.backButton(c, "Back", () -> clicked[0] = true);
        assertEquals(LinearLayout.LayoutParams.WRAP_CONTENT, back.getLayoutParams().width);
        assertNull(back.getBackground()); // no pill
        assertTrue(back.getMinHeight() >= PremiumUi.dp(c, 48));
        assertTrue(back.getMinWidth() >= PremiumUi.dp(c, 48));
        assertTrue(back.isClickable());
        back.performClick();
        assertTrue(clicked[0]);
        assertNotNull(back.getContentDescription());
    }

    @Test public void compactHeaderHasBackAndOneKicker() {
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout row = BroadcastUi.HeroDiscipline.compactHeader(
                c, "Coach K · The column", "Back", () -> { });
        assertEquals(2, row.getChildCount());
        TextView kicker = (TextView) row.getChildAt(1);
        assertEquals(1, kicker.getMaxLines());
        assertEquals(TextUtils.TruncateAt.END, kicker.getEllipsize());
    }
}
