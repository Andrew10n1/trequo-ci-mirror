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

/** Full-screen Profile renders with real stored evidence at 1.0 and 1.3. Integration check, not a device check. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class DashboardProfileShotsTest {
    private static final int W = 1080, H = 2280;

    private static boolean hasRail(View v) {
        if (v instanceof DashboardEvidenceRail) return true;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) if (hasRail(g.getChildAt(i))) return true;
        }
        return false;
    }

    private static void profile(float scale, String name) throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        a.store.put("quiz.l1-1", "4/5");
        a.store.put("mastery.l1-1", "3");
        a.store.put("practice.l1-1", "2");
        a.store.put("quiz.l1-2", "3/5");
        a.store.put("mastery.l1-2", "2");
        a.store.put("workflow.cycles", "[{\"id\":\"c1\",\"reflection\":\"What I would check next time\"}]");
        Method show = MainActivity.class.getDeclaredMethod("showPage", String.class);
        show.setAccessible(true);
        show.invoke(a, "profile");
        ShadowLooper.idleMainLooper();
        View root = a.getWindow().getDecorView();
        assertTrue("the evidence rail must be on the Profile page", hasRail(root));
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

    @Test public void renderProfileWithEvidence10() throws Exception { profile(1.0f, "dashboard-profile-10"); }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void renderProfileWithEvidence13() throws Exception { profile(1.3f, "dashboard-profile-13"); }
}
