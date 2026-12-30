package com.pitchcraft.coach;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.widget.ScrollView;
import androidx.test.core.app.ApplicationProvider;
import java.io.File;
import java.io.FileOutputStream;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/** Learn hub with the embedded Coach K intelligence surface. Pixels are for human inspection; no device claim. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class LearnCoachIntelligenceShotsTest {
    private static final int W = 1080, H = 2280;

    private static void save(Bitmap bmp, String name) throws Exception {
        File dir = new File("build/shots"); dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }

    private static void shoot(String name) throws Exception {
        new PitchCraftStore(ApplicationProvider.getApplicationContext()).put("quiz.l4-28", "1/4");
        MainActivity a = HubSmokeSupport.boot();
        HubSmokeSupport.tapNav(a, "Learn");
        ShadowLooper.idleMainLooper();
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        save(bmp, name + "-screen");

        View scrollContent = null;
        for (View v : HubSmokeSupport.all(root)) {
            if (v instanceof ScrollView && ((ScrollView) v).getChildCount() > 0) {
                scrollContent = ((ScrollView) v).getChildAt(0);
                break;
            }
        }
        if (scrollContent != null) {
            scrollContent.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            int h = Math.min(scrollContent.getMeasuredHeight(), 9000);
            if (h > H) {
                scrollContent.layout(0, 0, W, h);
                Bitmap full = Bitmap.createBitmap(W, h, Bitmap.Config.ARGB_8888);
                Canvas c = new Canvas(full); c.drawColor(TrequoTheme.BG); scrollContent.draw(c);
                save(full, name + "-full");
            }
        }
    }

    @Test public void renderLearnIntelligence10() throws Exception { shoot("learn-coach-intelligence-10"); }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void renderLearnIntelligence13() throws Exception { shoot("learn-coach-intelligence-13"); }
}
