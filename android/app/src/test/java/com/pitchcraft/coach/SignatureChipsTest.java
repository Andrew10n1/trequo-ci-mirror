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
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Audit signature loop view contract (14 Dec 2026): chip selection +
 * persistence + TalkBack state, one gold primary in the designer form,
 * minute-rail gap segment present. Activity launch is Robolectric-only;
 * emulator/render proof is the named render gate, not this test.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SignatureChipsTest {

    private Context context() {
        return RuntimeEnvironment.getApplication();
    }

    private static LinearLayout chipsOf(LinearLayout box) {
        for (int i = 0; i < box.getChildCount(); i++) {
            View child = box.getChildAt(i);
            if (child instanceof HorizontalScrollView) {
                return (LinearLayout) ((HorizontalScrollView) child).getChildAt(0);
            }
        }
        return null;
    }

    @Test
    public void chipSelectionMovesAndAnnounces() {
        AtomicInteger picked = new AtomicInteger(-1);
        LinearLayout row = SignatureChips.row(context(), "Minutes",
                Arrays.asList("60", "75", "90"),
                Arrays.asList("60 minutes", "75 minutes", "90 minutes"),
                1, picked::set);
        LinearLayout chips = chipsOf(row);
        assertNotNull(chips);
        assertEquals(1, SignatureChips.selectedIndex(row));
        assertTrue(chips.getChildAt(1).isSelected());
        assertTrue(String.valueOf(chips.getChildAt(1).getContentDescription())
                .contains("selected"));
        chips.getChildAt(2).performClick();
        assertEquals(2, picked.get());
        assertEquals(2, SignatureChips.selectedIndex(row));
        assertFalse(chips.getChildAt(1).isSelected());
        assertTrue(String.valueOf(chips.getChildAt(2).getContentDescription())
                .contains("90 minutes, selected"));
        // 48dp floor on every chip.
        float density = context().getResources().getDisplayMetrics().density;
        for (int i = 0; i < chips.getChildCount(); i++) {
            assertTrue("chip " + i + " below the 48dp touch floor",
                    chips.getChildAt(i).getMinimumHeight() >= Math.round(48 * density));
        }
    }

    @Test
    public void briefPersistsAsLastUse() {
        Context c = context();
        SignatureChips.remember(c, "u15", 90, 16);
        assertEquals("u15", SignatureChips.rememberedBand(c));
        assertEquals(90, SignatureChips.rememberedMinutes(c));
        assertEquals(16, SignatureChips.rememberedSquad(c));
        SignatureChips.remember(c, "bogus", 42, 99);
        assertEquals(SignatureLoop.DEFAULT_BAND, SignatureChips.rememberedBand(c));
        assertEquals(SignatureLoop.DEFAULT_MINUTES, SignatureChips.rememberedMinutes(c));
        assertEquals(SignatureLoop.DEFAULT_SQUAD, SignatureChips.rememberedSquad(c));
    }

    @Test
    public void railShowsGapSegmentAndTotalVsTarget() {
        LinearLayout rail = CreateStudiosUi.routeBar(context(),
                new int[]{15, 25, 35}, -1, 90, at -> { });
        assertNotNull(findByTag(rail, "rail-gap"));
        TextView caption = (TextView) findByTag(rail, "rail-caption");
        assertNotNull(caption);
        assertTrue(caption.getText().toString().contains("75 of 90 minutes"));
        LinearLayout over = CreateStudiosUi.routeBar(context(),
                new int[]{50, 50}, -1, 90, at -> { });
        assertNotNull(findByTag(over, "rail-over"));
    }

    @Test
    public void designerFormHasOnePrimaryAndPlatePickers() {
        // Reconciled 14 Dec 2026: the lane's chip brief and main's spinner
        // contract cannot both hold; the owner decision keeps main's newer
        // behaviour, so band/minutes/squad are labelled plate pickers again
        // and the mission card keeps the single gold primary.
        SessionDesignActivity activity = Robolectric
                .buildActivity(SessionDesignActivity.class).create().get();
        View root = activity.getWindow().getDecorView();
        assertEquals(1, countByTag(root, "signature-primary"));
        assertEquals(3, countClass(root, "com.pitchcraft.coach.ActivityStage$ChoiceField"));
        assertNotNull(findByText(root, "Design it first — then reveal the plan"));
        assertNotNull(findByText(root, "Just generate (fast tool — skip the mission)"));
    }

    @Test
    public void pitchModeEmptyPlanDegradesHonestly() {
        PitchModeActivity activity = Robolectric
                .buildActivity(PitchModeActivity.class).create().get();
        View root = activity.getWindow().getDecorView();
        assertNotNull(findByText(root, "No session to take to the pitch yet."));
    }

    private static View findByTag(View root, String tag) {
        if (tag.equals(root.getTag())) return root;
        if (root instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) root;
            for (int i = 0; i < g.getChildCount(); i++) {
                View found = findByTag(g.getChildAt(i), tag);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static int countByTag(View root, String tag) {
        int n = tag.equals(root.getTag()) ? 1 : 0;
        if (root instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) root;
            for (int i = 0; i < g.getChildCount(); i++) n += countByTag(g.getChildAt(i), tag);
        }
        return n;
    }

    private static int countClass(View root, String className) {
        int n = root.getClass().getName().equals(className) ? 1 : 0;
        if (root instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) root;
            for (int i = 0; i < g.getChildCount(); i++) n += countClass(g.getChildAt(i), className);
        }
        return n;
    }

    private static View findByText(View root, String text) {
        if (root instanceof TextView
                && text.equals(String.valueOf(((TextView) root).getText()))) return root;
        if (root instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) root;
            for (int i = 0; i < g.getChildCount(); i++) {
                View found = findByText(g.getChildAt(i), text);
                if (found != null) return found;
            }
        }
        return null;
    }
}
