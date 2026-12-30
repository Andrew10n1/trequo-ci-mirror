package com.pitchcraft.coach;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;
import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Method;
import org.junit.Test;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/** Analyse hub render check: renders real screens with Robolectric native graphics and writes PNGs to build/shots. Pixels are for human inspection; no assertions on appearance. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ProfileHubShotsTest {
    private static final int W = 1080, H = 2280;

    private static ScrollView findScroll(View v) {
        if (v instanceof ScrollView) return (ScrollView) v;
        if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) { ScrollView s = findScroll(g.getChildAt(i)); if (s != null) return s; } }
        return null;
    }

    private static void save(Bitmap b, String name) throws Exception {
        File dir = new File("build/shots"); dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) { b.compress(Bitmap.CompressFormat.PNG, 100, out); }
    }

    private static void shoot(MainActivity a, String name) throws Exception {
        ShadowLooper.idleMainLooper();
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        save(bmp, name + "-screen");
        ScrollView s = findScroll(root);
        if (s != null && s.getChildCount() > 0) {
            View c = s.getChildAt(0);
            c.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            int h = Math.min(c.getMeasuredHeight(), 9000);
            if (h > H) {
                c.layout(0, 0, W, h);
                Bitmap full = Bitmap.createBitmap(W, h, Bitmap.Config.ARGB_8888);
                Canvas fc = new Canvas(full); fc.drawColor(TrequoTheme.BG); c.draw(fc);
                save(full, name + "-full");
            }
        }
    }

    private static View findTag(View v, String tag) {
        if (tag.equals(v.getTag())) return v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View f = findTag(g.getChildAt(i), tag);
                if (f != null) return f;
            }
        }
        return null;
    }

    /** Render assertions (profile2, 2026-12-30): the framed work
     *  is a portrait piece filling the room, not the 349eeb4e
     *  landscape strip over a void. Measured on the laid-out
     *  real screen, same harness that writes the shot. */
    private static void assertExhibitRoom(MainActivity a) {
        ShadowLooper.idleMainLooper();
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        View room = findTag(root, "profile-room");
        View art = findTag(root, "profile-artwork");
        View title = findTag(root, "profile-title-block");
        assertNotNull("profile room", room);
        assertNotNull("profile artwork", art);
        assertNotNull("profile title block", title);
        float density = a.getResources().getDisplayMetrics().density;
        int roomH = room.getHeight();
        assertTrue("room height " + roomH, roomH > 0);
        // Artwork (frame minus mat) at least 36% of room height:
        // strip was ~19%, portrait work is ~50% at 411.
        assertTrue("artwork share " + art.getHeight() + "/" + roomH,
                art.getHeight() >= roomH * 0.36f);
        // Void between artwork bottom and plate/headline block
        // is the bounded floor zone, never empty wall, and the
        // title block never overlaps the artwork.
        int gap = title.getTop() - art.getBottom();
        assertTrue("void gap dp " + gap / density, gap >= 0);
        assertTrue("void gap dp " + gap / density,
                gap <= roomH * 0.24f);
        assertTrue("title inside room", title.getBottom() <= roomH + 1);
        // Profile4: labelled index peek enters the first
        // viewport (first record row starts at the room floor,
        // whole above the dock band), plaque whole inside the
        // room, artwork decorative, index row one spoken stop.
        View peek = findTag(root, "profile-index-peek");
        View plaque = findTag(root, "profile-next-step");
        assertNotNull("index peek row", peek);
        assertNotNull("plaque next step", plaque);
        assertTrue("peek at room floor " + peek.getTop()
                        + "/" + room.getBottom(),
                Math.abs(peek.getTop() - room.getBottom())
                        <= density * 2);
        assertTrue("plaque inside room",
                title.getTop() + plaque.getBottom() <= roomH + 1);
        assertTrue("artwork decorative",
                art.getImportantForAccessibility()
                        == View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        assertNotNull("index row spoken label",
                peek.getContentDescription());
        assertTrue("index row spoken label",
                peek.getContentDescription().toString().startsWith("01."));
    }

    private static void page(MainActivity a, String p) throws Exception {
        Method show = MainActivity.class.getDeclaredMethod("showPage", String.class); show.setAccessible(true);
        show.invoke(a, p); ShadowLooper.idleMainLooper();
    }

    private static void profile(String name, boolean seeded) throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        if (seeded) {
            for (int i = 1; i <= 6; i++) { a.store.put("quiz.l1-" + i, "4/5"); a.store.put("mastery.l1-" + i, i <= 3 ? "2" : "1"); }
            for (int i = 1; i <= 9; i++) a.store.put("quiz.l4-" + i, "2/5");
        }
        page(a, "profile"); assertExhibitRoom(a); shoot(a, name);
        // the primary action is part of the page in every state; also capture the unseeded state (action reads "Start your first lesson")
    }

    @Test public void renderProfile10() throws Exception { profile("profile-art-10", true); }

    @Test @org.robolectric.annotation.Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void renderProfile13() throws Exception { profile("profile-art-13", true); }

    @Test public void renderProfileEmpty10() throws Exception { profile("profile-empty-10", false); }

    @Test @org.robolectric.annotation.Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void renderProfileEmpty13() throws Exception { profile("profile-empty-13", false); }
}
