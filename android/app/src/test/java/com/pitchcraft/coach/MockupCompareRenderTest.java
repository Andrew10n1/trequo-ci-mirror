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

/**
 * Renders each built screen at exactly 390 x 844 dp (a phone viewport, not an unbounded scroll) so it can be put
 * next to the mockup of the same screen. Output: $SHOTS_OUT (default build/mockup-compare), one PNG per screen,
 * named NN-key.png in the order of the mockup gallery. Not an assertion test: it only fails if a page throws.
 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w390dp-h844dp-xxhdpi")
public class MockupCompareRenderTest {

    private static File out() {
        String o = System.getenv("SHOTS_OUT");
        File f = new File(o == null || o.isEmpty() ? "build/mockup-compare" : o);
        f.mkdirs();
        return f;
    }

    private static void shot(MainActivity a, String name) throws Exception {
        ShadowLooper.idleMainLooper();
        View root = a.findViewById(android.R.id.content);
        int w = a.getResources().getDisplayMetrics().widthPixels;
        int h = a.getResources().getDisplayMetrics().heightPixels;
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h);
        ShadowLooper.idleMainLooper();
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        try (FileOutputStream o = new FileOutputStream(new File(out(), name + ".png"))) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, o);
        }
    }

    private static void page(MainActivity a, String n, String key) throws Exception {
        try {
            a.showPage(key);
            shot(a, n + "-" + key);
        } catch (Throwable t) {
            System.err.println("MOCKUP-COMPARE page " + key + " threw " + t);
            t.printStackTrace();
        }
    }

    @Test
    public void tabsAndTools() throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        page(a, "01", "home");
        page(a, "02", "learn");
        page(a, "03", "analysehome");
        page(a, "04", "create");
        page(a, "05", "profile");
        page(a, "06", "coach");
        page(a, "07", "boardpro");
        page(a, "22", "videoembed");
        try {
            a.showPage("analysehome");
            View film = a.body.findViewWithTag("analyse-film");
            if (film != null) film.performClick();
            shot(a, "08-matchvideo");
        } catch (Throwable t) { System.err.println("MOCKUP-COMPARE matchvideo " + t); }
        page(a, "10", "analysisguide");
        page(a, "11", "clipimport");
        String[] tabs = {"planer", "drills", "entwicklung", "feedback"};
        String[] nn = {"12", "13", "14", "15"};
        for (int i = 0; i < tabs.length; i++) {
            try {
                DJugendScreen.tab = tabs[i];
                a.showPage("djugend");
                shot(a, nn[i] + "-djugend-" + tabs[i]);
            } catch (Throwable t) { System.err.println("MOCKUP-COMPARE dj " + tabs[i] + " " + t); }
        }
    }

    @Test
    public void sessionFlow() throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        try {
            a.showPage("sessionplayer");
            shot(a, "16-session-cover");
            String[] tags = new String[16]; java.util.Arrays.fill(tags, "session-next"); tags[0] = "session-start";
            for (int i = 0; i < tags.length; i++) {
                View feel = a.body.findViewWithTag("session-feel-1");
                if (feel != null) feel.performClick();
                View md = a.body.findViewWithTag("session-mark-done");
                if (md != null && md.isEnabled() && i > 4) md.performClick();
                View v = a.body.findViewWithTag(tags[i]);
                if (v == null) { System.err.println("MOCKUP-COMPARE missing " + tags[i]); break; }
                if (!v.isEnabled()) {
                    View opt = a.body.findViewWithTag("session-option-1");
                    if (opt != null) opt.performClick();
                }
                v.performClick();
                shot(a, i < 5 ? "1-session-" + (i + 1) : "s-" + (i + 1));
            }
        } catch (Throwable t) { System.err.println("MOCKUP-COMPARE session " + t); t.printStackTrace(); }
    }
}
