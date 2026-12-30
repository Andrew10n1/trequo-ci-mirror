package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Game Lab phase and section tabs: one scrolling strip each, readable targets, tap switches the selection. JVM only. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w320dp-h640dp-xhdpi", fontScale = 2.0f)
public class GameLabTabsTest {
    private static LinearLayout build(Context c) {
        LinearLayout root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        GameLabScreen s = new GameLabScreen(c, new PitchCraftStore(c), root, () -> { }, new GameLabScreen.Host() {
            @Override public void askCoach(String q, java.util.function.Consumer<String> ok, java.util.function.Consumer<String> err) { }
            @Override public String lessonTitle(String id) { return null; }
            @Override public boolean lessonUnlocked(String id) { return false; }
            @Override public void openLesson(String id) { }
            @Override public void showTracks() { }
        });
        s.render();
        int w = c.getResources().getDisplayMetrics().widthPixels;
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        root.layout(0, 0, w, root.getMeasuredHeight());
        return root;
    }

    @Test public void phaseAndSectionTabsAreScrollingStripsWithReadableTargets() {
        Context c = androidx.test.core.app.ApplicationProvider.getApplicationContext();
        LinearLayout root = build(c);
        float d = c.getResources().getDisplayMetrics().density;
        for (String prefix : new String[] {"gamelab.phase.", "gamelab.section."}) {
            View first = root.findViewWithTag(prefix + "0");
            assertNotNull(prefix + "0 missing", first);
            assertTrue(first.getParent().getParent() instanceof HorizontalScrollView);
            for (int i = 0; ; i++) {
                View t = root.findViewWithTag(prefix + i);
                if (t == null) { assertTrue(prefix + " has " + i + " tabs", i >= 4); break; }
                assertTrue(prefix + i + " height " + t.getHeight() / d + "dp", t.getHeight() >= 48 * d - 1);
                assertTrue(t.isClickable());
            }
        }
    }

    @Test public void tappingAPhaseTabMovesTheSelection() {
        Context c = androidx.test.core.app.ApplicationProvider.getApplicationContext();
        LinearLayout root = build(c);
        assertTrue(root.findViewWithTag("gamelab.phase.0").isSelected());
        root.findViewWithTag("gamelab.phase.2").performClick();
        assertFalse(root.findViewWithTag("gamelab.phase.0").isSelected());
        assertTrue(root.findViewWithTag("gamelab.phase.2").isSelected());
        assertEquals(1, countSelected(root, "gamelab.phase."));
    }

    @Test public void pickersAreBorderedAndAtLeast48dpTall() {
        Context c = androidx.test.core.app.ApplicationProvider.getApplicationContext();
        LinearLayout root = build(c);
        root.findViewWithTag("gamelab.section.1").performClick();
        View p = root.findViewWithTag("gamelab.picker");
        assertNotNull(p);
        assertTrue(p.getBackground() != null);
        assertTrue(p.getMinimumHeight() >= Math.round(48 * c.getResources().getDisplayMetrics().density));
    }

    private static View byText(View v, String t) {
        if (v instanceof android.widget.TextView && t.contentEquals(((android.widget.TextView) v).getText())) return v;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) { View r = byText(((ViewGroup) v).getChildAt(i), t); if (r != null) return r; }
        return null;
    }

    @Test public void stressTestResultIsRuledNumberedStepsUnderAStatusHeader() {
        Context c = androidx.test.core.app.ApplicationProvider.getApplicationContext();
        LinearLayout root = build(c);
        root.findViewWithTag("gamelab.section.2").performClick();
        View run = byText(root, "\u25b6 Run stress test");
        assertNotNull(run);
        run.performClick();
        assertNotNull("status header", root.findViewWithTag("gamelab.result.status"));
        int steps = 0;
        while (root.findViewWithTag("gamelab.result.step." + steps) != null) steps++;
        assertTrue("steps " + steps, steps >= 3);
        assertTrue("rule under each step", root.findViewWithTag("gamelab.result.step.0").getParent() instanceof LinearLayout);
    }

    private static int countSelected(View root, String prefix) {
        int n = 0;
        for (int i = 0; i < 8; i++) { View t = root.findViewWithTag(prefix + i); if (t != null && t.isSelected()) n++; }
        return n;
    }
}
