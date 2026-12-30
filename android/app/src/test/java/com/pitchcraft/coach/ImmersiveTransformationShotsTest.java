package com.pitchcraft.coach;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.widget.TextView;
import androidx.test.core.app.ApplicationProvider;
import java.io.File;
import java.io.FileOutputStream;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/** Transformed Learn landing and five-phase stage at 1.0 and 1.3. Pixels are for human inspection only. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ImmersiveTransformationShotsTest {
    private static final int W = 1080, H = 2280;

    private static void save(View root, String name) throws Exception {
        ShadowLooper.idleMainLooper();
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File dir = new File("build/shots"); dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }

    private static void clickText(View root, String label) {
        for (View v : HubSmokeSupport.all(root)) {
            if (v instanceof TextView && label.contentEquals(((TextView) v).getText())) {
                v.performClick();
                ShadowLooper.idleMainLooper();
                return;
            }
        }
        throw new AssertionError("no control " + label);
    }

    private static void landing(String name, boolean weak) throws Exception {
        if (weak) new PitchCraftStore(ApplicationProvider.getApplicationContext()).put("quiz.l4-28", "1/4");
        MainActivity a = HubSmokeSupport.boot();
        HubSmokeSupport.tapNav(a, "Learn");
        save(a.getWindow().getDecorView(), name);
    }

    @Test public void landing10() throws Exception { landing("immersive-transformed-learn-10", true); }
    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void landing13() throws Exception { landing("immersive-transformed-learn-13", true); }
    @Test public void landingEmptyEvidence10() throws Exception { landing("immersive-transformed-learn-empty-10", false); }

    private static void stage(String name) throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        HubSmokeSupport.tapNav(a, "Learn");
        clickText(a.body, "Enter the concept");
        View overlay = a.getWindow().getDecorView();
        save(overlay, name + "-enter");
        clickText(overlay, "Enter the situation");
        save(overlay, name + "-see");
        clickText(overlay, "Continue");
        save(overlay, name + "-decide");
    }

    @Test public void stage10() throws Exception { stage("immersive-transformed-stage-10"); }
    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void stage13() throws Exception { stage("immersive-transformed-stage-13"); }
}
