package com.pitchcraft.coach;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import java.io.File;
import java.io.FileOutputStream;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** Renders the flat Drill Library list for visual review (JVM render only, not device proof). */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w360dp-h800dp-xxhdpi")
public class DrillShotTest {
    @Test public void drillListShot() throws Exception {
        DrillLibraryActivity a = Robolectric.buildActivity(DrillLibraryActivity.class).setup().get();
        java.lang.reflect.Field f = DrillLibraryActivity.class.getDeclaredField("openId"); f.setAccessible(true);
        f.set(a, DrillLibraryData.all().get(0).id);
        java.lang.reflect.Method r = DrillLibraryActivity.class.getDeclaredMethod("render"); r.setAccessible(true); r.invoke(a);
        org.robolectric.shadows.ShadowLooper.idleMainLooper();
        View v = a.getWindow().getDecorView();
        v.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, 1080, 2400);
        Bitmap b = Bitmap.createBitmap(1080, 2400, Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(b));
        File dir = new File("build/shots"); dir.mkdirs();
        try (FileOutputStream o = new FileOutputStream(new File(dir, "rd-drill-detail.png"))) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
    }
}
