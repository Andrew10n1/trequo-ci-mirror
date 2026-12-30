package com.pitchcraft.coach;

import static org.junit.Assert.*;

import android.app.Activity;
import android.content.res.Configuration;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Lane 10 (12 Dec 2026) — accessibility + rotation + large text.
 * JVM/Robolectric only: this proves layout decisions, heading/group semantics and
 * manifest alignment in code. It does NOT prove TalkBack traversal, 2.0x font
 * rendering or rotation on a device/emulator — those are explicitly owed.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AccessibilityLane10Test {

    private static Activity activity() {
        return Robolectric.buildActivity(Activity.class).create().get();
    }

    // ---- large-text layout decisions (ScreenLayout) ----

    @Test public void effectiveWidthShrinksWithFontScale() {
        assertEquals(700, ScreenLayout.effectiveWidthDp(700, 1f));
        assertEquals(538, ScreenLayout.effectiveWidthDp(700, 1.3f));
        assertEquals(350, ScreenLayout.effectiveWidthDp(700, 2f));
        assertEquals("below 1x never inflates", 700, ScreenLayout.effectiveWidthDp(700, 0.85f));
        assertEquals("bad scale falls back", 700, ScreenLayout.effectiveWidthDp(700, 0f));
    }

    @Test public void twoColumnsDropToOneAtLargeText() {
        assertEquals(2, ScreenLayout.columnsForWidthDp(700, 1f));
        assertEquals(1, ScreenLayout.columnsForWidthDp(700, 1.3f));
        assertEquals(1, ScreenLayout.columnsForWidthDp(1200, 2f));
        assertEquals(2, ScreenLayout.columnsForWidthDp(1500, 2f));
        // legacy single-arg behaviour unchanged
        assertEquals(1, ScreenLayout.columnsForWidthDp(360));
        assertEquals(2, ScreenLayout.columnsForWidthDp(700));
    }

    // Nav label lines are no longer a pure rule: labels are single-line at every
    // scale and shrink inside their cell. PremiumShellNavInsetsTest pins the
    // measured bar at 320-480dp and 1.0-2.0x (one line, whole word, inside cell).


    @Test public void navBarGrowsAndGlyphYieldsAtLargeText() {
        assertEquals(56, ScreenLayout.navItemMinHeightDp(1f));
        assertEquals(64, ScreenLayout.navItemMinHeightDp(1.3f));
        assertEquals(72, ScreenLayout.navItemMinHeightDp(2f));
        assertEquals(24, ScreenLayout.navGlyphDp(1f));
        assertEquals(18, ScreenLayout.navGlyphDp(2f));
        assertTrue(ScreenLayout.isLargeText(1.3f));
        assertFalse(ScreenLayout.isLargeText(1.15f));
    }

    @Test public void videoStageGrowsInLandscape() {
        Configuration portrait = new Configuration();
        portrait.orientation = Configuration.ORIENTATION_PORTRAIT;
        Configuration landscape = new Configuration();
        landscape.orientation = Configuration.ORIENTATION_LANDSCAPE;
        assertEquals(240, VideoPlayerActivity.stageHeightDp(portrait));
        assertEquals(320, VideoPlayerActivity.stageHeightDp(landscape));
    }

    // ---- punctuation decisions ----

    @Test public void punctuationInsideBandAndOffWhenReduced() {
        long ms = TrequoA11y.punctuationMs(false);
        assertTrue("150-250ms band", ms >= 150 && ms <= 250);
        assertEquals(0, TrequoA11y.punctuationMs(true));
        assertTrue(TrequoA11y.shouldAnimate(false));
        assertFalse(TrequoA11y.shouldAnimate(true));
    }

    // Removed 16 Dec 2026: the system reduced-motion setting is ignored (owner decision); see ReducedMotionIgnoredTest.

    // ---- heading / group / decorative semantics ----

    @Test public void headingFlagIsSet() {
        Activity a = activity();
        TextView h = TrequoUi.headingText(a, "1. What do you notice?", 18, 0xFFFFFFFF);
        // Robolectric's ShadowView.onInitializeAccessibilityNodeInfo does not copy the heading or
        // screen-reader-focusable flags onto the node, so the assertion reads the View's own
        // semantics (the pair the platform copies into the node on a device).
        assertTrue(h.isAccessibilityHeading());
    }

    @Test public void editorialDisplayAndTileAreHeadings() {
        Activity a = activity();
        TextView d = EditorialUi.display(a, "Heute", EditorialUi.CREAM);
        assertTrue(d.isAccessibilityHeading());
        LinearLayout tile = EditorialUi.tile(a, "KICKER", "Title", "Detail");
        TextView tileHeading = (TextView) tile.getChildAt(1);
        assertTrue(tileHeading.isAccessibilityHeading());
    }

    @Test public void groupIsOneSpokenStop() {
        Activity a = activity();
        LinearLayout cell = EditorialUi.statCard(a, "7", "day streak");
        assertEquals("7 day streak", String.valueOf(cell.getContentDescription()));
        assertTrue(cell.isScreenReaderFocusable());
    }

    @Test public void stepBarAndRingCarrySpokenPosition() {
        Activity a = activity();
        LinearLayout bar = EditorialUi.stepBar(a, 1, 5);
        assertEquals("Step 2 of 5", String.valueOf(bar.getContentDescription()));
        View ring = EditorialUi.ring(a, 3, 5, "3", "of 5", EditorialUi.GOLD);
        assertEquals("3 of 5", String.valueOf(ring.getContentDescription()));
    }

    @Test public void decorativeViewsAreSkipped() {
        Activity a = activity();
        View rule = EditorialUi.hairline(a);
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO, rule.getImportantForAccessibility());
        assertNull(rule.getContentDescription());
    }

    @Test public void stateCardGroupsWithoutRetryAndKeepsRetryReachable() {
        Activity a = activity();
        LinearLayout plain = TrequoUi.stateCard(a, "empty", "Nothing yet", "Detail.", null, null);
        assertTrue(plain.isScreenReaderFocusable());
        assertEquals("Nothing yet. Detail.", String.valueOf(plain.getContentDescription()));
        LinearLayout withRetry = TrequoUi.stateCard(a, "error", "Failed", "Detail.", "Retry", () -> { });
        assertFalse("retry must stay separately reachable", withRetry.isScreenReaderFocusable());
    }

    @Test public void primaryButtonHasButtonRole() {
        Activity a = activity();
        TextView b = TrequoUi.primaryButton(a, "Design the session", () -> { });
        AccessibilityNodeInfo info = AccessibilityNodeInfo.obtain();
        b.onInitializeAccessibilityNodeInfo(info);
        assertEquals("android.widget.Button", String.valueOf(info.getClassName()));
    }

    // ---- manifest alignment ----

    @Test public void rotationActivitiesHandleConfigChanges() throws Exception {
        Activity a = activity();
        int mask = android.content.pm.ActivityInfo.CONFIG_ORIENTATION
                | android.content.pm.ActivityInfo.CONFIG_SCREEN_SIZE
                | android.content.pm.ActivityInfo.CONFIG_SMALLEST_SCREEN_SIZE
                | android.content.pm.ActivityInfo.CONFIG_SCREEN_LAYOUT
                | android.content.pm.ActivityInfo.CONFIG_KEYBOARD_HIDDEN;
        Class<?>[] activities = {
                SessionDesignActivity.class, VideoPlayerActivity.class,
                ArticleWebActivity.class, StoryModeActivity.class,
                EditorialReaderActivity.class, StudyVideoActivity.class,
                StudyMatchPickerActivity.class, MatchSearchActivity.class,
                StudyOverlayActivity.class, DrillLibraryActivity.class,
                MainActivity.class};
        for (Class<?> cls : activities) {
            android.content.pm.ActivityInfo info = a.getPackageManager()
                    .getActivityInfo(new android.content.ComponentName(a, cls), 0);
            assertEquals(cls.getSimpleName() + " configChanges",
                    mask, info.configChanges & mask);
            assertEquals(cls.getSimpleName() + " must recreate on font-size change",
                    0, info.configChanges
                            & android.content.pm.ActivityInfo.CONFIG_FONT_SCALE);
        }
    }
}
