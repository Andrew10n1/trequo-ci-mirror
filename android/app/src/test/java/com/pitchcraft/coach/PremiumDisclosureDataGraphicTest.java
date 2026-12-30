package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * Refactor slice 3 wave 1 (13 Dec 2026): one disclosure, one data-graphic,
 * ported CompactUi/ChalkUi/BroadcastUi pieces. Geometry values are the exact
 * legacy tokens; these tests pin behaviour, renders pin the look.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PremiumDisclosureDataGraphicTest {

    private Context ctx() {
        return RuntimeEnvironment.getApplication();
    }

    @Test
    public void disclosureTogglesEveryStyle() {
        for (PremiumUi.DisclosureStyle style : PremiumUi.DisclosureStyle.values()) {
            TextView body = new TextView(ctx());
            body.setText("detail");
            LinearLayout box = PremiumUi.disclosure(ctx(), style, "Title", "Summary",
                    body, false, null, null);
            assertEquals(style.name(), View.GONE, body.getVisibility());
            box.getChildAt(0).performClick();
            assertEquals(style.name(), View.VISIBLE, body.getVisibility());
            box.getChildAt(0).performClick();
            assertEquals(style.name(), View.GONE, body.getVisibility());
        }
    }

    @Test
    public void disclosureStartsExpandedWhenAsked() {
        TextView body = new TextView(ctx());
        PremiumUi.disclosure(ctx(), PremiumUi.DisclosureStyle.DETAIL, "Head", "KICK",
                body, true, null, null);
        assertEquals(View.VISIBLE, body.getVisibility());
    }

    @Test
    public void dataGraphicAndTileBuild() {
        LinearLayout row = PremiumUi.dataGraphic(ctx(),
                new String[][]{{"12", "shots"}, {"3", "goals"}});
        assertEquals(3, row.getChildCount());
        LinearLayout tile = PremiumUi.dataTile(ctx(), "xG", "1.84", "from 12 shots",
                PremiumUi.GOLD);
        assertEquals(3, tile.getChildCount());
        String spokenValue = "1.84";
        assertTrue(String.valueOf(tile.getContentDescription()).contains(spokenValue));
    }

    @Test
    public void portedPureHelpersKeepExactValues() {
        assertEquals(0.5, PremiumUi.barFraction(5, 10), 0.0001);
        assertEquals(0.0, PremiumUi.barFraction(Double.NaN, 10), 0.0001);
        assertEquals(595, PremiumUi.fitSceneHeightPx(1080, 2400, 3f, 250));
        assertEquals(PremiumUi.chalkJitter(7, 3, 2f), PremiumUi.chalkJitter(7, 3, 2f), 0f);
        assertEquals("Short.", PremiumUi.shortCaption("Short."));
        assertEquals(56, PremiumUi.TOUCH_DP);
    }

    @Test
    public void actionGridIsTwoColumns() {
        java.util.List<View> actions = new java.util.ArrayList<>();
        for (int i = 0; i < 3; i++) actions.add(new TextView(ctx()));
        LinearLayout grid = PremiumUi.actionGrid(ctx(), actions);
        assertEquals(2, grid.getChildCount());
    }

    private static final String[][] PLAN_STATS =
            {{"0", "CHAPTERS"}, {"0", "MINUTES"}, {"0", "SCENARIOS"}};

    /**
     * 320dp at a 2.0x font scale drew "CHAPTEI" and "SCENARI" — each label was cut mid-word. A
     * third of a narrow page cannot hold these labels even at the smallest size, so the row stacks
     * and every label keeps its whole text.
     */
    @Test
    @Config(qualifiers = "w320dp-h640dp-mdpi", fontScale = 2.0f)
    public void statRowStacksRatherThanCuttingLabelsAtLargeText() {
        LinearLayout row = PremiumUi.dataGraphic(ctx(), PLAN_STATS);
        // 320dp page less its 16dp side inset: the width the render actually gave the row.
        row.measure(View.MeasureSpec.makeMeasureSpec(288, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        assertEquals(LinearLayout.VERTICAL, row.getOrientation());
        assertEquals(5, row.getChildCount());
        for (View cell : children(row)) {
            if (!(cell instanceof android.view.ViewGroup)) continue;
            for (View t : children((android.view.ViewGroup) cell)) {
                if (!(t instanceof TextView)) continue;
                TextView label = (TextView) t;
                assertTrue(label.getText() + " is cut",
                        label.getLayout().getLineWidth(0) <= label.getMeasuredWidth() + 0.5f);
            }
        }
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-mdpi", fontScale = 1.0f)
    public void statRowStaysARowAtNormalText() {
        LinearLayout row = PremiumUi.dataGraphic(ctx(), PLAN_STATS);
        row.measure(View.MeasureSpec.makeMeasureSpec(360, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        assertEquals(LinearLayout.HORIZONTAL, row.getOrientation());
        assertEquals(5, row.getChildCount());
    }

    private static java.util.List<View> children(android.view.ViewGroup g) {
        java.util.List<View> out = new java.util.ArrayList<>();
        for (int i = 0; i < g.getChildCount(); i++) out.add(g.getChildAt(i));
        return out;
    }

    /** Width the text needs at its own size, tracking included. */
    private static float textWidth(TextView t) {
        android.text.TextPaint p = new android.text.TextPaint(t.getPaint());
        p.setTextSize(t.getTextSize());
        float spacing = t.getLetterSpacing() * t.getTextSize() * Math.max(0, t.getText().length() - 1);
        return p.measureText(t.getText().toString()) + spacing;
    }
}
