package com.pitchcraft.coach;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;
import java.io.File;
import java.io.FileOutputStream;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/** Render helper: full lesson viewport (step 2 of l4-31) with the sequence card in context, top / card / end. Pixels for human inspection; JVM only, no assertions. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class LessonSequenceShotsTest {
    private static ScrollView scroll(View v) {
        if (v instanceof ScrollView) return (ScrollView) v;
        if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) { ScrollView s = scroll(g.getChildAt(i)); if (s != null) return s; } }
        return null;
    }

    private static int yIn(View v, View ancestor) {
        int y = 0;
        while (v != null && v != ancestor) { y += v.getTop(); v = v.getParent() instanceof View ? (View) v.getParent() : null; }
        return y;
    }

    private void shoot(View decor, int W, int H, String name) throws Exception {
        ShadowLooper.idleMainLooper();
        decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, W, H);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        decor.draw(new Canvas(bmp));
        File dir = new File("build/shots"); dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) { bmp.compress(Bitmap.CompressFormat.PNG, 100, out); }
        bmp.recycle();
    }

    private void run(String tag) throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        a.learn.openLesson("l4-31");
        a.lessonStep = 2;
        a.learn.renderLesson();
        ShadowLooper.idleMainLooper();
        int W = a.getResources().getDisplayMetrics().widthPixels, H = a.getResources().getDisplayMetrics().heightPixels;
        View decor = a.getWindow().getDecorView();
        decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, W, H);
        ScrollView sv = scroll(decor);
        View card = null;
        for (View x : HubSmokeSupport.all(a.body)) if (x instanceof InteractiveSequenceView) card = x;
        sv.scrollTo(0, 0); shoot(decor, W, H, "lseq-" + tag + "-top");
        int y = yIn(card, sv.getChildAt(0));
        sv.scrollTo(0, Math.max(0, y - 80)); shoot(decor, W, H, "lseq-" + tag + "-card");
        sv.scrollTo(0, Math.max(0, y - 80) + H * 3 / 4); shoot(decor, W, H, "lseq-" + tag + "-card2");
        sv.scrollTo(0, Math.max(0, y - 80) + H * 3 / 2); shoot(decor, W, H, "lseq-" + tag + "-card3");
        sv.scrollTo(0, 100000); shoot(decor, W, H, "lseq-" + tag + "-end");
    }

    @Test public void normal() throws Exception { run("1x"); }
    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void large() throws Exception { run("1.3x"); }
    @Test @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void narrowXl() throws Exception { run("320xl"); }
}
