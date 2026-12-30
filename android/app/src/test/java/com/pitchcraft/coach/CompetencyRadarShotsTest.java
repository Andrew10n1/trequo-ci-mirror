package com.pitchcraft.coach;

import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Method;

/** Profile evidence radar: fail-first presence check plus full-screen renders at 1.0 and 1.3. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class CompetencyRadarShotsTest {
    private static final int W = 1080, H = 2280;

    private static boolean hasRadar(View v) {
        if (v instanceof CompetencyRadarView) return true;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) if (hasRadar(g.getChildAt(i))) return true;
        }
        return false;
    }

    private static void profile(String name) throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        a.store.put("quiz.l1-1", "4/5");
        a.store.put("mastery.l1-1", "3");
        a.store.put("quiz.l1-2", "3/5");
        a.store.put("workflow.cycles", "[{\"id\":\"c1\",\"reflection\":\"What I would check next time\"}]");
        Method show = MainActivity.class.getDeclaredMethod("showPage", String.class);
        show.setAccessible(true);
        show.invoke(a, "profile");
        ShadowLooper.idleMainLooper();
        View root = a.getWindow().getDecorView();
        assertTrue("the competency radar must be on the Profile page", hasRadar(root));
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File dir = new File("build/shots");
        dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }

    @Test public void renderCompetencyRadar10() throws Exception { profile("competency-radar-10"); }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void renderCompetencyRadar13() throws Exception { profile("competency-radar-13"); }
}
