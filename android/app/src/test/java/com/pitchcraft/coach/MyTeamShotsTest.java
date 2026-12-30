package com.pitchcraft.coach;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/**
 * My team is the page the clarity fold lands on, so it is rendered at the two narrow widths the app
 * must survive, each at the stock and the 2.0 text scale, and checked for overflow and for its four
 * doors. PNGs go to build/shots for human inspection.
 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class MyTeamShotsTest {

    private static MainActivity boot(float fontScale) {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        ActivityLoadHelper.awaitCurriculum(a);
        android.content.res.Configuration c = new android.content.res.Configuration(a.getResources().getConfiguration());
        c.fontScale = fontScale;
        a.getResources().updateConfiguration(c, a.getResources().getDisplayMetrics());
        a.showPage("players");
        ShadowLooper.idleMainLooper();
        return a;
    }

    private static boolean inHorizontalScroller(View v, View root) {
        View p = v;
        while (p != null && p != root) {
            if (p instanceof android.widget.HorizontalScrollView) return true;
            p = p.getParent() instanceof View ? (View) p.getParent() : null;
        }
        return false;
    }

    private static void save(Bitmap bitmap, String name) throws Exception {
        File dir = new File(System.getProperty("user.dir"), "build/shots");
        System.out.println("SHOT_DIR=" + dir.getAbsolutePath());
        dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }

    private static List<View> all(View root) {
        List<View> out = new ArrayList<>();
        collect(root, out);
        return out;
    }

    private static void collect(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    private static void shoot(int dp, float scale, String tag) throws Exception {
        MainActivity a = boot(scale);
        float density = a.getResources().getDisplayMetrics().density;
        int w = Math.round(dp * density);
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        root.layout(0, 0, w, root.getMeasuredHeight());
        ShadowLooper.idleMainLooper();

        for (View v : all(root)) {
            if (!(v instanceof TextView) || v.getVisibility() != View.VISIBLE) continue;
            if (inHorizontalScroller(v, root)) continue;
            TextView t = (TextView) v;
            if (t.getText().length() == 0) continue;
            assertTrue("text clipped at " + dp + "dp x" + scale + ": " + t.getText(),
                    t.getLayout() == null || t.getLayout().getEllipsisCount(Math.max(0, t.getLayout().getLineCount() - 1)) == 0);
            int[] xy = new int[2];
            t.getLocationInWindow(xy);
            assertTrue("text runs past the screen at " + dp + "dp x" + scale + ": " + t.getText(),
                    xy[0] >= 0 && xy[0] + t.getWidth() <= w + 1);
        }

        for (String door : new String[]{"Squad", "Tactics", "Season", "Decisions"}) {
            assertNotNull(door + " door missing on My team at " + dp + "dp x" + scale,
                    HubSmokeSupport.textContaining(root, door));
        }
        assertNotNull("My team title missing", HubSmokeSupport.textContaining(root, "My team"));

        Bitmap bmp = Bitmap.createBitmap(w, Math.max(1, root.getMeasuredHeight()), Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        save(bmp, "myteam-" + tag + "-" + (scale == 1.0f ? "x10" : "x20"));
    }

    @Test @Config(sdk = 34, qualifiers = "w320dp-h800dp-xxhdpi", fontScale = 1.0f)
    public void myTeamAt320Stock() throws Exception {
        shoot(320, 1.0f, "320dp");
    }

    @Test @Config(sdk = 34, qualifiers = "w320dp-h800dp-xxhdpi", fontScale = 2.0f)
    public void myTeamAt320LargeText() throws Exception {
        shoot(320, 2.0f, "320dp");
    }

    @Test @Config(sdk = 34, qualifiers = "w360dp-h800dp-xxhdpi", fontScale = 1.0f)
    public void myTeamAt360Stock() throws Exception {
        shoot(360, 1.0f, "360dp");
    }

    @Test @Config(sdk = 34, qualifiers = "w360dp-h800dp-xxhdpi", fontScale = 2.0f)
    public void myTeamAt360LargeText() throws Exception {
        shoot(360, 2.0f, "360dp");
    }
}
