package com.pitchcraft.coach;

import static org.junit.Assert.*;

import android.app.Activity;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.TextView;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Disclosure toggles announce live expanded state + expand/collapse actions. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ExpandableA11yTest {

    @Test public void expandedStateAndActionsFollowLiveSupplier() {
        Activity a = Robolectric.buildActivity(Activity.class).create().get();
        TextView toggle = new TextView(a);
        toggle.setClickable(true);
        AtomicBoolean open = new AtomicBoolean(false);
        AtomicBoolean clicked = new AtomicBoolean(false);
        toggle.setOnClickListener(v -> { open.set(!open.get()); clicked.set(true); });
        TrequoA11y.expandableRole(toggle, open::get);

        AccessibilityNodeInfo collapsed = toggle.createAccessibilityNodeInfo();
        assertEquals("android.widget.Button", collapsed.getClassName().toString());
        // sdk 34: expanded state rides stateDescription (API 30);
        // setExpandedState/getExpandedState are API 36+.
        assertEquals("collapsed", String.valueOf(collapsed.getStateDescription()));
        assertTrue(collapsed.getActionList().contains(
                AccessibilityNodeInfo.AccessibilityAction.ACTION_EXPAND));

        assertTrue(toggle.performAccessibilityAction(
                AccessibilityNodeInfo.ACTION_EXPAND, null));
        assertTrue(clicked.get());
        assertTrue(open.get());

        AccessibilityNodeInfo expanded = toggle.createAccessibilityNodeInfo();
        assertEquals("expanded", String.valueOf(expanded.getStateDescription()));
        assertTrue(expanded.getActionList().contains(
                AccessibilityNodeInfo.AccessibilityAction.ACTION_COLLAPSE));
    }

    @Test public void disabledToggleDoesNotClaimButton() {
        Activity a = Robolectric.buildActivity(Activity.class).create().get();
        TextView toggle = new TextView(a);
        toggle.setClickable(false);
        TrequoA11y.expandableRole(toggle, () -> true);
        AccessibilityNodeInfo info = toggle.createAccessibilityNodeInfo();
        assertFalse(info.isFocusable());
        assertEquals("null", String.valueOf(info.getStateDescription()));
    }
}
