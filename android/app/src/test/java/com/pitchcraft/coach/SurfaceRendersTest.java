package com.pitchcraft.coach;

import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.widget.LinearLayout;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

/**
 * Whole-screen renders of the four surfaces the upgrade lanes mount on.
 *
 * Deliberately references no upgrade class, so the identical file runs on the base tree (before)
 * and the merged tree (after) and the two picture sets are directly comparable.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w360dp-h640dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SurfaceRendersTest {

    @Test
    @Config(qualifiers = "w320dp-h640dp-mdpi")
    public void renders320() {
        shots("320x1.0");
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-mdpi")
    public void renders360() {
        shots("360x1.0");
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-mdpi", fontScale = 2.0f)
    public void renders320LargeText() {
        shots("320x2.0");
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-mdpi", fontScale = 2.0f)
    public void renders360LargeText() {
        shots("360x2.0");
    }

    private void shots(String tag) {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().get();
        assertTrue("curriculum did not load for the render", a.awaitCurriculumLoaded(60_000));
        org.robolectric.shadows.ShadowLooper.idleMainLooper();
        String[][] pages = {{"home", "heute"}, {"analyse", "analyse"}, {"players", "myteam"},
                {"create", "plan"}, {"coach", "coachk"}};
        for (String[] page : pages) {
            a.showPage(page[0]);
            LinearLayout body = a.body;
            assertTrue(page[1] + ": page did not build", body != null && body.getChildCount() > 0);
            int w = a.getResources().getDisplayMetrics().widthPixels;
            body.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            body.layout(0, 0, w, body.getMeasuredHeight());
            shoot(body, "surface-" + page[1] + "-" + tag);
        }
    }

    private static void shoot(View v, String name) {
        try {
            Bitmap b = Bitmap.createBitmap(Math.max(1, v.getWidth()), Math.max(1, v.getHeight()), Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(b);
            canvas.drawColor(TrequoTheme.BG);
            v.draw(canvas);
            File dir = new File("build/shots");
            assertTrue(dir.isDirectory() || dir.mkdirs());
            FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"));
            b.compress(Bitmap.CompressFormat.PNG, 100, out);
            out.close();
        } catch (Exception e) {
            throw new AssertionError("could not write render " + name, e);
        }
    }
}
