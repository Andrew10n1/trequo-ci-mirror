package com.pitchcraft.coach;

import static org.junit.Assert.*;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.File;
import java.io.FileOutputStream;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/** Story mode: one scene per page, staged lines, position key, system animation scale 0. JVM only; renders to build/shots. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class StoryModeTest {
    private static final String LESSON = "l4-27";

    private static StoryModeActivity open() {
        Intent i = new Intent(androidx.test.core.app.ApplicationProvider.getApplicationContext(), StoryModeActivity.class).putExtra(StoryModeActivity.EXTRA_LESSON, LESSON);
        return Robolectric.buildActivity(StoryModeActivity.class, i).create().start().resume().visible().get();
    }

    private static void collect(View v, java.util.List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out); }
    }

    private static Button button(StoryModeActivity a, String label) {
        java.util.List<View> all = new java.util.ArrayList<>(); collect(a.getWindow().getDecorView(), all);
        for (View v : all) if (v instanceof Button && label.contentEquals(((Button) v).getText())) return (Button) v;
        throw new AssertionError("no button " + label);
    }

    private static void setScale(StoryModeActivity a, float s) {
        Settings.Global.putFloat(a.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, s);
    }

    private static void idle(long ms) { ShadowLooper.idleMainLooper(ms, java.util.concurrent.TimeUnit.MILLISECONDS); }

    private static void shoot(StoryModeActivity a, String name) throws Exception {
        ShadowLooper.idleMainLooper();
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(2280, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1080, 2280);
        Bitmap bmp = Bitmap.createBitmap(1080, 2280, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File dir = new File("build/shots"); dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) { bmp.compress(Bitmap.CompressFormat.PNG, 100, out); }
    }

    @Test public void pagesEqualScenesAndNextBackMove() {
        StoryModeActivity a = open();
        assertTrue("lesson has several scenes", a.pageCount() >= 2);
        assertEquals(0, a.currentPage());
        assertFalse("Back disabled on the first page", button(a, "Back").isEnabled());
        button(a, "Next").performClick();
        assertEquals(1, a.currentPage());
        button(a, "Back").performClick();
        assertEquals(0, a.currentPage());
        for (int i = 0; i < a.pageCount() + 2; i++) button(a, "Next").performClick();
        assertEquals(a.pageCount() - 1, a.currentPage());
        assertFalse("Next disabled on the last page", button(a, "Next").isEnabled());
    }

    @Test public void positionPersistsUnderNewKeyOnly() {
        StoryModeActivity a = open();
        button(a, "Next").performClick();
        button(a, "Next").performClick();
        assertEquals("2", new PitchCraftStore(a).get("story.pos." + LESSON, ""));
        StoryModeActivity b = open();
        assertEquals(2, b.currentPage());
    }

    @Test public void linesAppearOneByOneWithMotionOn() {
        StoryModeActivity a = open();
        setScale(a, 1f);
        button(a, "Next").performClick();
        button(a, "Back").performClick();
        assertTrue("scene has staged lines", a.totalLines() >= 2);
        assertTrue("not all lines visible straight away", a.shownLines() < a.totalLines());
        idle(5000 + 700L * a.totalLines());
        assertEquals(a.totalLines(), a.shownLines());
    }

    @Test public void tapRevealsRemainingLinesBeforeAdvancing() {
        StoryModeActivity a = open();
        setScale(a, 1f);
        button(a, "Next").performClick();
        button(a, "Back").performClick();
        ScrollView sv = null;
        java.util.List<View> all = new java.util.ArrayList<>(); collect(a.getWindow().getDecorView(), all);
        for (View v : all) if (v instanceof ScrollView) sv = (ScrollView) v;
        sv.layout(0, 0, 1000, 1800);
        long t = SystemClock.uptimeMillis();
        sv.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, 700, 900, 0));
        sv.dispatchTouchEvent(MotionEvent.obtain(t, t + 20, MotionEvent.ACTION_UP, 700, 900, 0));
        assertEquals("first tap reveals, does not advance", 0, a.currentPage());
        assertEquals(a.totalLines(), a.shownLines());
        t = SystemClock.uptimeMillis();
        sv.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, 700, 900, 0));
        sv.dispatchTouchEvent(MotionEvent.obtain(t, t + 20, MotionEvent.ACTION_UP, 700, 900, 0));
        assertEquals("second tap advances", 1, a.currentPage());
    }

    // Removed 16 Dec 2026: the system reduced-motion setting is ignored (owner decision); see ReducedMotionIgnoredTest.

    @Test public void pageReferencesStayInTheirSentence() {
        StoryModeActivity a = open();
        java.util.List<View> all = new java.util.ArrayList<>(); collect(a.getWindow().getDecorView(), all);
        for (View v : all) if (v instanceof TextView && !(v instanceof Button)) {
            String t = ((TextView) v).getText().toString();
            assertFalse("a line must not end on 'pp.' or 'p.': " + t, t.endsWith(" pp.") || t.endsWith(" p."));
        }
    }

    @Test public void closeFinishes() {
        StoryModeActivity a = open();
        button(a, "Close").performClick();
        assertTrue(a.isFinishing());
    }

    @Test public void rendersStage() throws Exception {
        StoryModeActivity a = open();
        a.findViewById(android.R.id.content);
        idle(8000);
        shoot(a, "story-1x-p1");
        button(a, "Next").performClick(); idle(8000);
        shoot(a, "story-1x-p2");
    }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void rendersAt13() throws Exception { StoryModeActivity a = open(); idle(8000); shoot(a, "story-13-p1"); }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 2.0f)
    public void rendersAt2() throws Exception {
        StoryModeActivity a = open(); idle(8000); shoot(a, "story-2-p1");
        assertLastLineClearsControls(a, "story-2-p1-end");
    }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void lastLineReachableAt13() throws Exception { StoryModeActivity a = open(); idle(8000); assertLastLineClearsControls(a, "story-13-p1-end"); }

    /** Scrolled to the end, the last line must sit fully inside the scroll viewport, which ends above the Back/Next row. */
    private static void assertLastLineClearsControls(StoryModeActivity a, String shot) throws Exception {
        shoot(a, shot + "-pre");
        java.util.List<View> all = new java.util.ArrayList<>(); collect(a.getWindow().getDecorView(), all);
        ScrollView sv = null; TextView last = null;
        for (View v : all) {
            if (v instanceof ScrollView) sv = (ScrollView) v;
        }
        ViewGroup content = (ViewGroup) sv.getChildAt(0);
        for (int i = content.getChildCount() - 1; i >= 0 && last == null; i--) if (content.getChildAt(i) instanceof TextView) last = (TextView) content.getChildAt(i);
        sv.scrollTo(0, Math.max(0, content.getHeight() - sv.getHeight()));
        shoot(a, shot);
        int[] svLoc = new int[2], lastLoc = new int[2], navLoc = new int[2];
        sv.getLocationInWindow(svLoc); last.getLocationInWindow(lastLoc); button(a, "Next").getLocationInWindow(navLoc);
        assertTrue("last line bottom " + (lastLoc[1] + last.getHeight()) + " within viewport bottom " + (svLoc[1] + sv.getHeight()), lastLoc[1] + last.getHeight() <= svLoc[1] + sv.getHeight() + 1);
        assertTrue("scroll viewport ends above the Back/Next row", svLoc[1] + sv.getHeight() <= navLoc[1] + 1);
    }
}
