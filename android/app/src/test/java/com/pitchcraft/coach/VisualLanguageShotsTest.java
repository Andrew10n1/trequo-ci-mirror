package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;

import java.util.Arrays;

/**
 * Robolectric renders of the three new visual components at 1.0x and 1.3x. All scene data below is EXAMPLE DATA
 * supplied to the components; it is not a claim about a match, a player or a source. JVM/Robolectric only, not a device check.
 */
@RunWith(RobolectricTestRunner.class)
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
public class VisualLanguageShotsTest {

    private static Activity act(float scale) {
        Activity a = Robolectric.buildActivity(Activity.class).setup().get();
        a.getResources().getConfiguration().fontScale = scale;
        a.getResources().getDisplayMetrics().scaledDensity = a.getResources().getDisplayMetrics().density * scale;
        return a;
    }

    private static void shoot(View v, float scale, String name) throws Exception {
        int w = v.getMeasuredWidth(), h = v.getMeasuredHeight();
        assertTrue("zero width render", w > 0);
        assertTrue("zero height render", h > 0);
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        bmp.eraseColor(TrequoTheme.BG);
        v.draw(new Canvas(bmp));
        int lit = 0;
        for (int y = 0; y < h; y += 3) for (int x = 0; x < w; x += 3) if (bmp.getPixel(x, y) != TrequoTheme.BG) lit++;
        assertTrue("render drew no pixels: " + name, lit > 500);
        java.io.File dir = new java.io.File("build/shots");
        dir.mkdirs();
        try (java.io.FileOutputStream out = new java.io.FileOutputStream(new java.io.File(dir, name + "-" + scale + ".png"))) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }

    private static java.util.List<SceneTeachingCanvas.Marker> markers() {
        return Arrays.asList(
                new SceneTeachingCanvas.Marker(0.18f, 0.34f, TrequoTheme.TEAM_HOME, "4"),
                new SceneTeachingCanvas.Marker(0.32f, 0.58f, TrequoTheme.TEAM_HOME, "7"),
                new SceneTeachingCanvas.Marker(0.62f, 0.42f, TrequoTheme.TEAM_OPPONENT, "3"),
                new SceneTeachingCanvas.Marker(0.76f, 0.66f, TrequoTheme.TEAM_OPPONENT, "5"));
    }

    private static java.util.List<SceneTeachingCanvas.Path> paths() {
        return Arrays.asList(
                new SceneTeachingCanvas.Path(0.18f, 0.34f, 0.44f, 0.48f, TrequoTheme.PASS, true),
                new SceneTeachingCanvas.Path(0.32f, 0.58f, 0.52f, 0.52f, TrequoTheme.RUN, false));
    }

    private static SceneTeachingCanvas scene(Activity a) {
        return new SceneTeachingCanvas(a, markers(), paths(), 0.44f, 0.48f, 0.52f, 0.52f,
                "EXAMPLE: carrier has two forward options",
                "Which pass keeps play forward?",
                "EXAMPLE: the supported pass advances play");
    }

    private static DecisionComparison comparison(Activity a) {
        DecisionComparison.Side before = new DecisionComparison.Side("EXAMPLE: pass covered", markers(), paths(), 0.44f, 0.48f);
        DecisionComparison.Side after = new DecisionComparison.Side("EXAMPLE: support shifts", markers(),
                Arrays.asList(new SceneTeachingCanvas.Path(0.32f, 0.58f, 0.62f, 0.30f, TrequoTheme.RUN, false)), 0.62f, 0.30f);
        return new DecisionComparison(a, before, after, "EXAMPLE: shift support first");
    }

    private void renderAll(float scale, int widthDp) throws Exception {
        Activity a = act(scale);
        int w = Math.round(widthDp * a.getResources().getDisplayMetrics().density);

        FrameLayout opener = LessonOpener.create(a, R.drawable.photo_pitch_night,
                "EXAMPLE LESSON  / 01", "See the problem before the answer",
                "Where is the space the ball carrier should use?", "Show me the scene", () -> { });
        opener.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        opener.layout(0, 0, opener.getMeasuredWidth(), opener.getMeasuredHeight());
        assertNotNull("opener has an accessible summary", opener.getContentDescription());
        shoot(opener, scale, "lesson-opener");

        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        SceneTeachingCanvas s = scene(a);
        col.addView(s, new LinearLayout.LayoutParams(-1, -2));
        DecisionComparison cmp = comparison(a);
        col.addView(cmp, new LinearLayout.LayoutParams(-1, -2));
        col.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        col.layout(0, 0, col.getMeasuredWidth(), col.getMeasuredHeight());
        assertTrue("scene keeps an accessible summary", s.getContentDescription().toString().contains("Which pass"));
        assertTrue("comparison keeps an accessible summary", cmp.getContentDescription().toString().contains("After"));
        shoot(col, scale, "teaching-scene-and-comparison");
    }

    @Test public void rendersAllAt1x() throws Exception { renderAll(1.0f, 360); }

    @Test public void rendersAllAt13x() throws Exception { renderAll(1.3f, 360); }

    @Test public void rendersNarrowAt1x() throws Exception { renderAll(1.0f, 320); }

    @Test public void openerHasExactlyOnePrimaryAction() {
        Activity a = act(1.0f);
        FrameLayout opener = LessonOpener.create(a, R.drawable.photo_pitch_night, "K", "T", "Q", "Go", () -> { });
        int clicks = 0;
        java.util.List<View> all = new java.util.ArrayList<>();
        collect(opener, all);
        for (View v : all) if (v.hasOnClickListeners()) clicks++;
        assertEquals("one action, not a dashboard of competing buttons", 1, clicks);
    }

    private static void collect(View v, java.util.List<View> out) {
        out.add(v);
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }
}
