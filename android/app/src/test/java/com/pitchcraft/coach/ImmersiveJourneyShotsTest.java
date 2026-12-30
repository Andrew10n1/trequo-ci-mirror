package com.pitchcraft.coach;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.widget.ScrollView;
import java.io.File;
import java.io.FileOutputStream;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/**
 * Connected journey renders: lesson scene with its photographic opener and decision bridge, plus the final
 * story scene. Pixels are for human inspection; no appearance assertions and no device claim.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ImmersiveJourneyShotsTest {
    private static final int W = 1080, H = 2280;
    private static final String LESSON = "l4-28";

    private static void save(Bitmap b, String name) throws Exception {
        File dir = new File("build/shots"); dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) {
            b.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }

    private static void draw(View root, String name) throws Exception {
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        save(bmp, name + "-screen");
    }

    private static void fullPage(MainActivity a, String name) throws Exception {
        ScrollView sv = null;
        View v = a.body;
        while (v != null) {
            if (v.getParent() instanceof ScrollView) { sv = (ScrollView) v.getParent(); break; }
            v = v.getParent() instanceof View ? (View) v.getParent() : null;
        }
        if (sv == null) return;
        View content = sv.getChildAt(0);
        content.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int h = Math.min(content.getMeasuredHeight(), 9000);
        if (h <= H) return;
        content.layout(0, 0, W, h);
        Bitmap bmp = Bitmap.createBitmap(W, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp); c.drawColor(TrequoTheme.BG); content.draw(c);
        save(bmp, name + "-full");
    }

    private static void lesson(String name) throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        a.learn.openLesson(LESSON);
        ShadowLooper.idleMainLooper();
        draw(a.getWindow().getDecorView(), name);
        fullPage(a, name);
    }

    @Test public void renderLesson10() throws Exception { lesson("immersive-lesson-10"); }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void renderLesson13() throws Exception { lesson("immersive-lesson-13"); }

    private static void storyLast(String name) throws Exception {
        android.content.Intent i = new android.content.Intent(
                androidx.test.core.app.ApplicationProvider.getApplicationContext(),
                StoryModeActivity.class).putExtra(StoryModeActivity.EXTRA_LESSON, LESSON);
        StoryModeActivity a = org.robolectric.Robolectric.buildActivity(StoryModeActivity.class, i)
                .create().start().resume().visible().get();
        android.widget.Button next = HubSmokeSupport.button(a.getWindow().getDecorView(), "Next");
        for (int k = 0; k < a.pageCount() + 2; k++) next.performClick();
        ShadowLooper.idleMainLooper(8000);
        draw(a.getWindow().getDecorView(), name);

        ScrollView sv = null;
        for (View v : HubSmokeSupport.all(a.getWindow().getDecorView())) if (v instanceof ScrollView) sv = (ScrollView) v;
        if (sv != null && sv.getChildCount() > 0) {
            View content = sv.getChildAt(0);
            sv.layout(sv.getLeft(), sv.getTop(), sv.getWidth(), sv.getHeight());
            content.measure(View.MeasureSpec.makeMeasureSpec(sv.getWidth(), View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            content.layout(0, 0, sv.getWidth(), content.getMeasuredHeight());
            sv.scrollTo(0, Math.max(0, content.getHeight() - sv.getHeight()));
            draw(a.getWindow().getDecorView(), name + "-end");
        }
    }

    @Test public void renderStoryLast10() throws Exception { storyLast("immersive-story-last-10"); }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void renderStoryLast13() throws Exception { storyLast("immersive-story-last-13"); }
}
