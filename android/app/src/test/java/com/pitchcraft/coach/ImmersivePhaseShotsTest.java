package com.pitchcraft.coach;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import androidx.test.core.app.ApplicationProvider;
import java.io.File;
import java.io.FileOutputStream;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/** Immersive phase renders at 1.0 and 1.3 font scale. Pixels are for human inspection; no device claim. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ImmersivePhaseShotsTest {
    private static final int W = 1080, H = 2280;
    private static final String LESSON = "l4-28";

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

    private static void enter(MainActivity a) {
        clickText(a.body, "Enter the learning environment");
    }

    private static String selected(MainActivity a) {
        return ImmersiveJourney.sessionLessonId(a);
    }

    @Test public void renderEnterAndDecision10() throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        HubSmokeSupport.tapNav(a, "Learn");
        String id = selected(a);
        enter(a);
        View overlay = a.getWindow().getDecorView();
        save(overlay, "immersive-phase-enter-10");
        clickText(overlay, "Enter the situation");
        save(overlay, "immersive-phase-see-10");
        clickText(overlay, "Continue");
        save(overlay, "immersive-phase-decide-10");
        JSONObject item = ImmersivePhasePlan.build(a.curriculum, new StoreKeyValue(a.store), id)
                .phase("DECIDE").quizItem;
        String firstOption = item.optJSONArray("opts").optString(0);
        Button option = HubSmokeSupport.buttonByDesc(overlay, firstOption);
        if (option == null) throw new AssertionError("DECIDE renders its first option: " + firstOption);
        option.performClick();
        ShadowLooper.idleMainLooper();
        save(overlay, "immersive-phase-consequence-10");
    }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void renderEnterAndDecision13() throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        HubSmokeSupport.tapNav(a, "Learn");
        enter(a);
        View overlay = a.getWindow().getDecorView();
        save(overlay, "immersive-phase-enter-13");
        clickText(overlay, "Enter the situation");
        save(overlay, "immersive-phase-see-13");
        clickText(overlay, "Continue");
        save(overlay, "immersive-phase-decide-13");
    }

    private static void weakSession(String name) throws Exception {
        new PitchCraftStore(ApplicationProvider.getApplicationContext()).put("quiz." + LESSON, "1/4");
        MainActivity a = HubSmokeSupport.boot();
        HubSmokeSupport.tapNav(a, "Learn");
        enter(a);
        save(a.getWindow().getDecorView(), name);
    }

    @Test public void renderRetain10() throws Exception { weakSession("immersive-phase-retain-10"); }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void renderRetain13() throws Exception { weakSession("immersive-phase-retain-13"); }
}
