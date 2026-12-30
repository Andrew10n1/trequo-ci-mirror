package com.pitchcraft.coach;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** R6 Create studios route/drawer pure helpers: graphics never lie by overflow. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CreateStudiosUiTest {

    @Test
    public void sharesAreProportionalAndFloored() {
        float[] shares = CreateStudiosUi.shares(new int[]{10, 30, 60});
        assertEquals(0.10f, shares[0], 0.001f);
        assertEquals(0.30f, shares[1], 0.001f);
        assertEquals(0.60f, shares[2], 0.001f);
        // A tiny block still renders a visible segment.
        assertTrue(CreateStudiosUi.shares(new int[]{1, 119})[0] >= 0.04f);
    }

    @Test
    public void sharesDegradeEvenly() {
        assertEquals(0, CreateStudiosUi.shares(new int[0]).length);
        assertEquals(0, CreateStudiosUi.shares(null).length);
        float[] even = CreateStudiosUi.shares(new int[]{0, 0});
        assertEquals(0.5f, even[0], 0.001f);
        assertEquals(0.5f, even[1], 0.001f);
    }

    @Test
    public void startsAreCumulative() {
        assertArrayEquals(new int[]{0, 10, 40}, CreateStudiosUi.starts(new int[]{10, 30, 20}));
        assertEquals(60, CreateStudiosUi.totalMinutes(new int[]{10, 30, 20}));
        assertEquals(0, CreateStudiosUi.totalMinutes(null));
    }

    @Test
    public void captionsStayWithinTextBudget() {
        assertEquals("No chapters yet", CreateStudiosUi.routeCaption(0, 0));
        assertEquals("1 chapter \u00b7 75 minutes", CreateStudiosUi.routeCaption(1, 75));
        assertTrue(PremiumUi.withinTextBudget(CreateStudiosUi.routeCaption(6, 90), 6));
    }

    @Test
    public void drawerLabelNamesHiddenProse() {
        assertEquals("Show Worked example · 4 lines",
                CreateStudiosUi.drawerLabel(false, "Worked example", 4));
        assertEquals("Hide Worked example · 1 line",
                CreateStudiosUi.drawerLabel(true, "Worked example", 1));
        assertEquals("Show Honesty", CreateStudiosUi.drawerLabel(false, "Honesty", 0));
    }

    @Test
    public void plaquePlateIsUnboxedHairlineColumn() {
        // Whole-family redesign: no poster-gradient box in Create.
        // Plate = hairline rule first child on the room ground,
        // raised spends the one gold hairline.
        android.content.Context c = org.robolectric.RuntimeEnvironment.getApplication();
        android.widget.LinearLayout plate = CreateStudiosUi.plate(c, false);
        assertEquals("create-plaque-surface", plate.getTag());
        assertTrue("plate has box background: " + plate.getBackground(),
                !(plate.getBackground()
                        instanceof android.graphics.drawable.GradientDrawable));
        android.view.View rule = plate.getChildAt(0);
        assertTrue(rule.getBackground()
                instanceof android.graphics.drawable.ColorDrawable);
        assertEquals(PremiumUi.HAIRLINE,
                ((android.graphics.drawable.ColorDrawable)
                        rule.getBackground()).getColor());
        android.widget.LinearLayout raised = CreateStudiosUi.plate(c, true);
        // Gold once per room (iteration 10, unit-512 R4 pin):
        // raised is said by a full-ink lavender rule, not gold
        // on every raised plate down the scroll.
        assertEquals(TrequoTheme.TEXT,
                ((android.graphics.drawable.ColorDrawable)
                        raised.getChildAt(0).getBackground()).getColor());
        // Choice row is a plaque index row, not a boxed chip.
        android.widget.TextView chip = CreateStudiosUi.chip(c, "Press",
                true, "Press choice", () -> { });
        assertTrue(!(chip.getBackground()
                instanceof android.graphics.drawable.GradientDrawable));
        assertTrue(chip.getMinHeight() > 0);
        assertEquals("create-choice-row", chip.getTag());
        assertEquals(-1, chip.getLayoutParams().width);
    }

    @Test
    public void drillCardIsTypographicPosterWithOwnMetaAndWhy() {
        android.content.Context c = org.robolectric.RuntimeEnvironment.getApplication();
        android.widget.LinearLayout card = CreateStudiosUi.drillCard(c, 1, "Defending",
                "Pressing Zones 6v6", "Intermediate \u00b7 14 min \u00b7 12 players",
                "It trains the team to press together and pick the trigger.",
                "Zones make the trigger visible.");
        StringBuilder texts = new StringBuilder();
        for (int i = 0; i < card.getChildCount(); i++) {
            android.view.View v = card.getChildAt(i);
            if (v instanceof android.widget.TextView)
                texts.append(((android.widget.TextView) v).getText()).append('|');
            if (v instanceof android.view.ViewGroup) {
                android.view.ViewGroup g = (android.view.ViewGroup) v;
                for (int j = 0; j < g.getChildCount(); j++)
                    if (g.getChildAt(j) instanceof android.widget.TextView)
                        texts.append(((android.widget.TextView) g.getChildAt(j)).getText()).append('|');
            }
        }
        assertTrue(texts.toString(), texts.toString().contains("02"));
        assertTrue(texts.toString(), texts.toString().contains("Defending"));
        assertTrue(texts.toString(), texts.toString().contains("Pressing Zones 6v6"));
        assertTrue(texts.toString(), texts.toString().contains("14 min"));
        assertTrue(texts.toString(), texts.toString().contains("Zones make the trigger visible."));
        // One TalkBack description for the whole card; informational, so
        // no click target and no button role is faked.
        assertTrue(String.valueOf(card.getContentDescription()).contains("Pressing Zones 6v6"));
        assertTrue(String.valueOf(card.getContentDescription()).contains("12 players"));
        assertFalse(card.isClickable());
        assertFalse(card.isFocusable());
        assertTrue(card.getMinimumHeight() > 0);
    }

    @Test
    public void oneLineCollapsesAndEllipsises() {
        assertEquals("a b c", CreateStudiosUi.oneLine("  a\n b   c ", 72));
        String cut = CreateStudiosUi.oneLine("1234567890", 6);
        assertTrue(cut.length() <= 6 && cut.endsWith("…"));
        assertEquals("", CreateStudiosUi.oneLine(null, 72));
        assertEquals("01", CreateStudiosUi.numeral(0));
        assertEquals("12", CreateStudiosUi.numeral(11));
    }
}
