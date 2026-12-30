package com.pitchcraft.coach;

import android.view.View;
import android.view.ViewGroup;
import android.text.Layout;
import android.widget.TextView;
import java.io.File;
import java.io.FileWriter;
import java.lang.reflect.Method;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/** Scans every TextView on the main pages for clipped or off-screen text at 1.0x and 1.3x font scale. Report only (JVM layout, not device). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class LargerTextScanTest {
    private static final int W = 1080, H = 2280;

    private static void collect(View v, java.util.List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out); }
    }

    private static int absLeft(View v, View root) { int x = 0; View c = v; while (c != null && c != root) { x += c.getLeft(); c = c.getParent() instanceof View ? (View) c.getParent() : null; } return x; }

    /** A view inside a horizontal scroller can sit past the screen edge on purpose: scrolling reveals it. */
    private static boolean inHorizontalScroller(View v, View root) {
        for (View c = v; c != null && c != root; ) {
            android.view.ViewParent p = c.getParent();
            if (p instanceof android.widget.HorizontalScrollView) return true;
            c = p instanceof View ? (View) p : null;
        }
        return false;
    }

    private static void scan(MainActivity a, String page, StringBuilder rep) {
        ShadowLooper.idleMainLooper();
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        java.util.List<View> all = new java.util.ArrayList<>(); collect(root, all);
        int n = 0, bad = 0;
        for (View v : all) {
            if (!(v instanceof TextView) || v.getVisibility() != View.VISIBLE || v.getWidth() == 0) continue;
            TextView t = (TextView) v; n++;
            Layout l = t.getLayout(); if (l == null || t.getText().length() == 0) continue;
            String why = null;
            int last = l.getLineCount() - 1;
            if (last >= 0 && l.getEllipsisCount(last) > 0) why = "ellipsized";
            else if (t.getMaxLines() < Integer.MAX_VALUE && l.getLineCount() >= t.getMaxLines() && l.getLineEnd(last) < t.getText().length()) why = "cut at maxLines";
            else if (t.getHeight() > 0 && l.getHeight() > t.getHeight() - t.getCompoundPaddingTop() - t.getCompoundPaddingBottom() + 2 && t.getLayoutParams() != null && t.getLayoutParams().height > 0) why = "taller than fixed height";
            else if (!inHorizontalScroller(t, root) && absLeft(t, root) + t.getWidth() > W + 2) why = "extends past screen right";
            if (why != null) { bad++; String s = t.getText().toString().replace('\n', ' '); rep.append("  ").append(page).append(" | ").append(why).append(" | ").append(s.length() > 60 ? s.substring(0, 60) : s).append('\n'); }
        }
        rep.append(page).append(": ").append(n).append(" text views, ").append(bad).append(" flagged\n");
    }

    private String run(float scale) throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        android.content.res.Configuration c = new android.content.res.Configuration(a.getResources().getConfiguration());
        c.fontScale = scale; a.getResources().updateConfiguration(c, a.getResources().getDisplayMetrics());
        Method show = MainActivity.class.getDeclaredMethod("showPage", String.class); show.setAccessible(true);
        StringBuilder rep = new StringBuilder("fontScale " + a.getResources().getConfiguration().fontScale + "\n");
        for (String p : new String[]{"home", "learn", "analyse", "create", "profile", "board", "session", "growth", "settings"}) { show.invoke(a, p); scan(a, p, rep); }
        a.learn.openLesson("l4-28"); ShadowLooper.idleMainLooper();
        for (int step = 0; step < 4; step++) { a.lessonStep = step; a.showPage("lesson"); scan(a, "lesson-l4-28-step" + step, rep); }
        return rep.toString();
    }

    /** Deliberate two-line previews in the visual-first Coach-intelligence card (ExperienceInsightPanel). */
    private static final String[] INTENTIONAL_PREVIEWS = {
            "Objective:",
            "Use How to Understand Football as a Tactical System to creat", // 60-char report prefix of the next-challenge preview
            "CONCEPTUAL: A finished quiz shows completion, not competency",
            "LIMIT: "
    };

    @Test public void scanAt1and13() throws Exception {
        File out = new File("build/larger-text-scan.txt");
        try (FileWriter w = new FileWriter(out)) { w.write(run(1.0f)); w.write("\n"); w.write(run(1.3f)); }
        String report = new String(java.nio.file.Files.readAllBytes(out.toPath()));
        int pages = 0, scanned = 0;
        for (String line : report.split("\n")) {
            if (line.contains("| ellipsized |")) {
                boolean allowed = false;
                for (String preview : INTENTIONAL_PREVIEWS) {
                    if (line.contains("| " + preview)) { allowed = true; break; }
                }
                if (!allowed) org.junit.Assert.fail("unexpected ellipsis outside the known intentional previews: " + line);
                continue;
            }
            // No text may be cut, clipped or pushed past the screen edge at either scale. The learn rail's cards
            // sit off-screen by design (a horizontal scroller reveals them) and the scan does not count them.
            if (line.contains("| cut at maxLines |") || line.contains("| taller than fixed height |")
                    || line.contains("| extends past screen right |")) {
                org.junit.Assert.fail("clipped or overflowing text at 1.0x/1.3x: " + line);
            }
            int at = line.indexOf(" text views, ");
            if (at > 0) { pages++; scanned += Integer.parseInt(line.substring(line.lastIndexOf(':', at) + 1, at).trim()); }
        }
        // The report must cover every page at both scales, so an empty or broken scan cannot pass silently.
        org.junit.Assert.assertEquals("every page scanned at both font scales", 26, pages);
        org.junit.Assert.assertTrue("text actually scanned: " + scanned, scanned >= 900);
    }

    private void shoot(float scale, String tag) throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        android.content.res.Configuration c = new android.content.res.Configuration(a.getResources().getConfiguration());
        c.fontScale = scale; a.getResources().updateConfiguration(c, a.getResources().getDisplayMetrics());
        a.learn.openLesson("l4-28"); ShadowLooper.idleMainLooper();
        for (int step : new int[]{0, 3}) {
            a.lessonStep = step; a.showPage("lesson"); ShadowLooper.idleMainLooper();
            View root = a.getWindow().getDecorView();
            root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, W, H);
            java.util.List<View> al = new java.util.ArrayList<>(); collect(root, al);
            for (View v : al) if (v instanceof TextView && ((TextView) v).getText().toString().startsWith(step == 3 ? "The 2v2" : "LESSON")) { TextView t = (TextView) v; System.out.println("EYEBROW step" + step + " scale" + scale + " abs=" + absLeft(t, root) + " w=" + t.getWidth() + " h=" + t.getHeight() + " top=" + t.getTop() + " vis=" + t.getVisibility() + " alpha=" + t.getAlpha() + " color=" + Integer.toHexString(t.getCurrentTextColor()) + " size=" + t.getTextSize() + " lines=" + t.getLayout().getLineCount() + " parentW=" + ((View) t.getParent()).getWidth()); }
            android.graphics.Bitmap bmp = android.graphics.Bitmap.createBitmap(W, 700, android.graphics.Bitmap.Config.ARGB_8888);
            root.draw(new android.graphics.Canvas(bmp));
            new File("build/shots").mkdirs();
            try (java.io.FileOutputStream o = new java.io.FileOutputStream("build/shots/lt-" + tag + "-" + (scale == 1.0f ? "x10" : "x13") + "-step" + step + ".png")) { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, o); }
        }
    }

    @Test public void shotsLesson() throws Exception {
        String tag = System.getProperty("shots.tag", "before");
        shoot(1.0f, tag);
    }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void shotsLessonLarge() throws Exception {
        shoot(1.3f, System.getProperty("shots.tag", "before"));
    }
}
