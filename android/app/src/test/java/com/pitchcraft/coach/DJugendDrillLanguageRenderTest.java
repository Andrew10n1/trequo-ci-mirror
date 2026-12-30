package com.pitchcraft.coach;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.io.File;
import java.io.FileOutputStream;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/* D-Jugend drill detail with the opt-in English icon: closed, then opened. Rendered at 390 dp. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w390dp-h844dp-xxhdpi")
public class DJugendDrillLanguageRenderTest {

    private static final String ROOT = "{\"drills\":{\"items\":{\"wein-2v2-four-goals\":{"
            + "\"en\":{\"name\":\"2 v 2 to four goals\",\"explanation\":\"Two pairs, four goals.\","
            + "\"setup\":\"Pitch about 15 x 15 m, four goals.\",\"coachingPoints\":[\"Change direction quickly.\"]},"
            + "\"translationStatus\":\"curated\"}}}}";

    @After
    public void reset() {
        DJugendLanguage.testRootOverride = null;
        DJugendDrillsView.openDrill = "";
    }

    private static File out() {
        String o = System.getenv("SHOTS_OUT");
        File f = new File(o == null || o.isEmpty() ? "build/djugend-drill-language" : o);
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

    private static View find(View v, String contentDescriptionStart) {
        if (v.getContentDescription() != null && v.getContentDescription().toString().startsWith(contentDescriptionStart)) return v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View hit = find(g.getChildAt(i), contentDescriptionStart);
                if (hit != null) return hit;
            }
        }
        return null;
    }

    private static boolean showsText(View v, String text) {
        if (v instanceof TextView && text.equals(((TextView) v).getText().toString())) return true;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) if (showsText(g.getChildAt(i), text)) return true;
        }
        return false;
    }

    @Test
    public void drillDetailClosedThenOpenedShowsEnglishOnTap() throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        DJugendLanguage.testRootOverride = new JSONObject(ROOT);
        DJugendDrillsView.openDrill = "wein-2v2-four-goals";
        a.body.removeAllViews();
        new DJugendDrillsView(a, new DJugendData(a), () -> { }).render();
        ShadowLooper.idleMainLooper();

        View icon = find(a.body, "Show this lesson in English");
        assertNotNull("language icon present under the drill title", icon);
        View sheet = icon.getParent() instanceof ViewGroup ? ((ViewGroup) icon.getParent()) : null;
        assertNotNull(sheet);
        shot(a, "djugend-drill-01-closed");
        assertTrue("English text is not shown before the tap", !showsText(a.body, "2 v 2 to four goals"));

        icon.performClick();
        ShadowLooper.idleMainLooper();
        assertTrue("English text appears after the tap", showsText(a.body, "2 v 2 to four goals"));
        assertTrue("English setup appears after the tap", showsText(a.body, "Pitch about 15 x 15 m, four goals."));
        assertTrue("English coaching point appears after the tap", showsText(a.body, "\u2022 Change direction quickly."));
        shot(a, "djugend-drill-02-opened");
        assertEquals("German title stays on the page", "2 gegen 2 auf vier Tore",
                ((TextView) findText(a.body, "2 gegen 2 auf vier Tore")).getText().toString());
    }

    private static View findText(View v, String text) {
        if (v instanceof TextView && text.equals(((TextView) v).getText().toString())) return v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View hit = findText(g.getChildAt(i), text);
                if (hit != null) return hit;
            }
        }
        return null;
    }
}
