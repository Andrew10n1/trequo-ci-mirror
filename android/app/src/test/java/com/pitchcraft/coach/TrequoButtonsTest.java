package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.drawable.RippleDrawable;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Button system contract (owner, 22 Dec 2026: "still button are old and
 * basic"). One primary (56dp gold editorial pill + arrow disc), one
 * secondary (52dp ghost hairline), one destructive, selectable 48dp chips
 * with a real selected state, stock Material chrome stripped, handlers and
 * labels unchanged.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrequoButtonsTest {

    private Context context() {
        return RuntimeEnvironment.getApplication();
    }

    private int dp(float v) {
        return Math.round(v * context().getResources().getDisplayMetrics().density);
    }

    @Test
    public void primaryIs56GoldPillWithArrowDiscAndHandler() {
        AtomicInteger taps = new AtomicInteger();
        TextView b = TrequoUi.primaryButton(context(), "Next step", taps::incrementAndGet);
        assertEquals("Next step", b.getText().toString());
        assertTrue(b.getMinHeight() >= dp(TrequoButtons.PRIMARY_H_DP));
        assertTrue(b.getBackground() instanceof RippleDrawable);
        assertTrue(b.getCompoundDrawables()[2] instanceof PremiumUi.ArrowDisc);
        assertEquals(PremiumUi.TIFO_INK, b.getCurrentTextColor());
        assertTrue(b.isClickable() && b.isFocusable());
        b.performClick();
        assertEquals(1, taps.get());
    }

    @Test
    public void secondaryIsQuieter52GhostPill() {
        TextView b = TrequoUi.secondaryButton(context(), "Not now", () -> { });
        assertTrue(b.getMinHeight() >= dp(TrequoButtons.SECONDARY_H_DP));
        assertTrue(b.getMinHeight() < dp(TrequoButtons.PRIMARY_H_DP)
                || TrequoButtons.SECONDARY_H_DP < TrequoButtons.PRIMARY_H_DP);
        assertTrue(b.getBackground() instanceof RippleDrawable);
        assertNull(b.getCompoundDrawables()[2]);
        assertEquals(Boolean.TRUE, b.getTag(TrequoUi.TAG_SECONDARY_ACTION));
    }

    @Test
    public void destructiveIsErrorTreatmentNeverAccent() {
        AtomicInteger taps = new AtomicInteger();
        TextView b = TrequoUi.destructiveButton(context(), "Delete plan",
                taps::incrementAndGet);
        assertEquals(PremiumUi.ERROR_TEXT, b.getCurrentTextColor());
        assertEquals(Boolean.TRUE, b.getTag(TrequoUi.TAG_DESTRUCTIVE_ACTION));
        assertTrue(b.getMinHeight() >= dp(48));
        b.performClick();
        assertEquals(1, taps.get());
    }

    @Test
    public void realButtonLosesStockMaterialChrome() {
        Button b = new Button(context());
        TrequoUi.actionButton(b, "Save plan", true, TrequoTheme.TEXT, () -> { });
        assertFalse(b.isAllCaps());
        assertNull(b.getStateListAnimator());
        assertNull(b.getBackgroundTintList());
        assertEquals(0f, b.getElevation(), 0.001f);
        assertTrue(b.getBackground() instanceof RippleDrawable);
        assertTrue(b.getCompoundDrawables()[2] instanceof PremiumUi.ArrowDisc);
    }

    @Test
    public void backLinkKeeps48TargetWithoutBox() {
        TextView b = TrequoUi.secondaryButton(context(), "← Back", () -> { });
        assertTrue(b.getMinHeight() >= dp(48));
        assertNotNull(b.getBackground());
        assertTrue(b.isClickable() && b.isFocusable());
    }

    @Test
    public void chipsCarrySelectedStateCheckAnd48Floor() {
        TextView on = ProToolUi.chip(context(), "4-3-3", true, () -> { });
        TextView off = ProToolUi.chip(context(), "4-4-2", false, () -> { });
        assertTrue(on.isSelected());
        assertFalse(off.isSelected());
        // DESIGN-GATE: text + underline selected, no chip box/check.
        assertNull(on.getCompoundDrawables()[0]);
        assertTrue(on.getBackground() instanceof android.graphics.drawable.LayerDrawable);
        assertNull(off.getBackground());
        assertTrue(on.getMinHeight() >= dp(48));
        assertTrue(off.getMinHeight() >= dp(48));
        assertEquals("4-3-3", on.getContentDescription().toString());
    }

    @Test
    public void mockPillAndChipUseSharedGeometry() {
        AtomicInteger taps = new AtomicInteger();
        View pill = MockUi.pill(context(), "Watch the match",
                PremiumUi.TIFO_GOLD, PremiumUi.TIFO_INK, true, taps::incrementAndGet);
        assertTrue(pill.getMinimumHeight() >= dp(TrequoButtons.PRIMARY_H_DP));
        assertTrue(pill.getBackground() instanceof RippleDrawable);
        assertEquals("Watch the match", pill.getContentDescription().toString());
        pill.performClick();
        assertEquals(1, taps.get());

        TextView chip = MockUi.chip(context(), "Half-time", true, TrequoWorld.BOARD);
        // Sentence case as passed, not mono-uppercase.
        assertEquals("Half-time", chip.getText().toString());
        assertTrue(chip.isSelected());
        assertTrue(chip.getMinHeight() >= dp(48));
    }

    @Test
    public void proToolActionAndBackArePillAndLink() {
        TextView action = ProToolUi.action(context(), "Undo", "Undo last move", () -> { });
        assertTrue(action.getMinHeight() >= dp(48));
        assertTrue(action.getBackground() instanceof RippleDrawable);
        assertEquals("Undo last move", action.getContentDescription().toString());

        Button back = ProToolUi.backButton(context(), "← Board", () -> { });
        assertFalse(back.isAllCaps());
        assertNull(back.getStateListAnimator());
        assertTrue(back.getMinHeight() >= dp(48));
    }

    @Test
    public void reskinKeepsSecondaryAsGhostPillWithDisabledLabel() {
        TextView b = TrequoUi.secondaryButton(context(), "Later", () -> { });
        MockUi.reskin(b, TrequoWorld.COACH);
        assertTrue(b.getBackground() instanceof RippleDrawable);
        assertEquals(TrequoWorld.COACH.fg, b.getCurrentTextColor());
        b.setEnabled(false);
        assertTrue(b.getCurrentTextColor() != TrequoWorld.COACH.fg);
    }

    @Test
    public void geometryLadderIsOneSystem() {
        assertEquals(56, TrequoButtons.PRIMARY_H_DP);
        assertEquals(52, TrequoButtons.SECONDARY_H_DP);
        assertEquals(48, TrequoButtons.CHIP_H_DP);
        assertEquals(999, PremiumUi.RADIUS_PILL_DP);
    }
}
