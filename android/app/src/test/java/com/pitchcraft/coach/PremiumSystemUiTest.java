package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** R9 closure E pure rules: premium token parity, system copy budget, layout pads. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PremiumSystemUiTest {

    @Test
    public void premiumTokensMirrorPremiumUi() {
        assertEquals(PremiumUi.GOLD, TrequoTheme.PREMIUM_GOLD);
        assertEquals(PremiumUi.GROUND, TrequoTheme.PREMIUM_GROUND);
        assertEquals(PremiumUi.DEEP, TrequoTheme.PREMIUM_DEEP);
        assertEquals(PremiumUi.RAISED, TrequoTheme.PREMIUM_RAISED);
        assertEquals(PremiumUi.HAIRLINE, TrequoTheme.PREMIUM_HAIRLINE);
        assertEquals(PremiumUi.DISPLAY_SP, TrequoTheme.PREMIUM_DISPLAY_SP, 0f);
        assertEquals(PremiumUi.HEADLINE_SP, TrequoTheme.PREMIUM_HEADLINE_SP, 0f);
        assertEquals(PremiumUi.NUMERAL_SP, TrequoTheme.PREMIUM_NUMERAL_SP, 0f);
        assertEquals(PremiumUi.PAGE_PAD_DP, TrequoTheme.PREMIUM_PAGE_PAD_DP);
        assertEquals(PremiumUi.RADIUS_DP, TrequoTheme.PREMIUM_RADIUS_DP);
        assertEquals(PremiumUi.TOUCH_DP, TrequoTheme.PREMIUM_TOUCH_DP);
        assertEquals(PremiumUi.NAV_GLYPH_DP, TrequoTheme.PREMIUM_NAV_GLYPH_DP);
        // Radius ladder (docs/ui-rules.md section 13, 22 Dec 2026): 18dp plates,
        // 10dp small, 999 pill. CORNER_CARD_DP aliases PremiumUi.RADIUS_DP, which
        // aliases CraftGate.RADIUS_DP (18). The sharp 6/4dp radii in section 13
        // are the lesson instrument only, not the card/plate corner.
        assertEquals(18, TrequoTokens.CORNER_CARD_DP);
        assertEquals(10, TrequoTokens.CORNER_SOFT_DP);
        assertEquals(999, TrequoTokens.CORNER_PILL_DP);
        assertEquals(56, PremiumUi.TOUCH_DP);
    }

    @Test
    public void notificationCopyWithinBudgetAndHonest() {
        assertTrue(PremiumUi.withinTextBudget(PremiumShell.reminderNotificationTitle(), 4));
        assertTrue(PremiumUi.withinTextBudget(PremiumShell.reminderNotificationBody(), 12));
        assertTrue(PremiumShell.reminderNotificationBigText().contains("opt-in"));
        assertEquals("Revision reminders", PremiumShell.REMINDER_CHANNEL_NAME);
    }

    @Test
    public void pagePadAndContentWidthRules() {
        assertEquals(20, ScreenLayout.pagePadDpForSmallestWidthDp(411));
        assertEquals(32, ScreenLayout.pagePadDpForSmallestWidthDp(600));
        assertEquals(32, ScreenLayout.pagePadDpForSmallestWidthDp(800));
        assertEquals(411, ScreenLayout.contentWidthDp(411));
        assertEquals(720, ScreenLayout.contentWidthDp(1280));
        assertEquals(0, ScreenLayout.contentWidthDp(-5));
    }

    @Test
    public void radiusSnapIncludesPremiumPlate() {
        // Sweep 2026-12-28: radius ladder 10/18/999 killed, every
        // plate/pill clamps to the one 4dp radius (owner: no pills).
        assertEquals(4, TrequoTheme.snapRadiusDp(18));
        assertEquals(4, TrequoTheme.snapRadiusDp(17));
        assertEquals(4, TrequoTheme.snapRadiusDp(999));
        assertEquals(0, TrequoTheme.snapRadiusDp(0));
    }

    /**
     * A stat label never breaks mid-word: "CHAPTERS" wrapped to "CHAPTER" / "S"
     * in a one-third cell once the font scale was enlarged, and clipped to
     * "CHAPTER…" once held to one line without shrinking. Labels hold one line
     * and step their type down so the whole word stays visible.
     */
    @Test
    public void statRowLabelsStayOnOneLine() {
        android.content.Context c = org.robolectric.RuntimeEnvironment.getApplication();
        android.widget.LinearLayout row = PremiumUi.statRow(c, new String[][]{
                {"3", "CHAPTERS"}, {"65", "MINUTES"}, {"65", "ENDS AT"}});
        // A third of a narrow phone width: the widest label cannot fit at its
        // full label size, which is exactly where the word used to break.
        int widthPx = (int) (228 * c.getResources().getDisplayMetrics().density);
        row.measure(android.view.View.MeasureSpec.makeMeasureSpec(widthPx, android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(0, android.view.View.MeasureSpec.UNSPECIFIED));
        row.layout(0, 0, widthPx, row.getMeasuredHeight());
        int labels = 0;
        for (int i = 0; i < row.getChildCount(); i++) {
            android.view.View child = row.getChildAt(i);
            if (!(child instanceof android.widget.LinearLayout)) continue; // hairline divider
            android.widget.LinearLayout cell = (android.widget.LinearLayout) child;
            android.widget.TextView label = (android.widget.TextView) cell.getChildAt(1);
            String text = String.valueOf(label.getText());
            assertTrue("label must be single line: " + text, label.isSingleLine());
            assertEquals("label maxLines: " + text, 1, label.getMaxLines());
            assertEquals("label wraps: " + text, 1, label.getLayout().getLineCount());
            assertEquals("label clipped: " + text, 0, label.getLayout().getEllipsisCount(0));
            assertTrue("label must shrink to fit: " + text,
                    label.getLayout().getLineWidth(0) <= cell.getMeasuredWidth());
            labels++;
        }
        assertEquals(3, labels);
    }
}
