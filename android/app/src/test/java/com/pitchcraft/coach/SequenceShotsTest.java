package com.pitchcraft.coach;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import java.io.File;
import java.io.FileOutputStream;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/** Render helper for the lesson "put it in order" card (pixels for human inspection; no assertions). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SequenceShotsTest {
    private void shoot(String name, boolean solve, boolean check) throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        a.learn.openLesson("l4-31");
        a.lessonStep = 2;
        a.learn.renderLesson();
        ShadowLooper.idleMainLooper();
        InteractiveSequenceView v = null;
        for (View x : HubSmokeSupport.all(a.body)) if (x instanceof InteractiveSequenceView) v = (InteractiveSequenceView) x;
        InteractiveSequenceModel m = v.model();
        if (solve) {
            String[] want = {"stance", "lunge", "retreat", "wait", "again"};
            for (int i = 0; i < want.length; i++)
                for (int j = i; j < want.length; j++)
                    if (m.order().get(j).id.equals(want[i])) { while (j > i) j = m.move(j, -1); break; }
        }
        if (check) HubSmokeSupport.tap(HubSmokeSupport.nonNull("check", HubSmokeSupport.button(v, "Check order")));
        ShadowLooper.idleMainLooper();
        int w = a.getResources().getDisplayMetrics().widthPixels;
        int pad = 24;
        v.measure(View.MeasureSpec.makeMeasureSpec(w - 2 * pad, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int h = v.getMeasuredHeight();
        v.layout(0, 0, w - 2 * pad, h);
        Bitmap bmp = Bitmap.createBitmap(w, h + 2 * pad, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        c.drawColor(TrequoTheme.BG);
        c.translate(pad, pad);
        v.draw(c);
        File dir = new File("build/shots");
        dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) { bmp.compress(Bitmap.CompressFormat.PNG, 100, out); }
    }

    @Test public void fresh() throws Exception { shoot("seq-fresh", false, false); }
    @Test public void firstMiss() throws Exception { shoot("seq-miss", false, true); }
    @Test @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void narrowLargeMiss() throws Exception { shoot("seq-320xl-miss", false, true); }
    @Test @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void narrowLargeDone() throws Exception { shoot("seq-320xl-done", true, true); }
    @Test public void completed() throws Exception { shoot("seq-done", true, true); }
}
