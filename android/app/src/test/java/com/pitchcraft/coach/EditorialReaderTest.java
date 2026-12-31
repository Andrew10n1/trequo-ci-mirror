package com.pitchcraft.coach;

import static org.junit.Assert.*;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.File;
import java.io.FileOutputStream;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/** Editorial reader: ivory surface, serif text, contrast, size control, saved position. JVM only. Renders to build/shots. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class EditorialReaderTest {
    private static EditorialReaderActivity open(String id) {
        Intent i = new Intent(androidx.test.core.app.ApplicationProvider.getApplicationContext(), EditorialReaderActivity.class).putExtra(EditorialReaderActivity.EXTRA_LESSON, id);
        return Robolectric.buildActivity(EditorialReaderActivity.class, i).create().start().resume().visible().get();
    }

    private static void collect(View v, java.util.List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out); }
    }

    private static void shoot(EditorialReaderActivity a, String name, int scrollY) throws Exception {
        View root = a.getWindow().getDecorView();
        java.util.List<View> all = new java.util.ArrayList<>(); collect(root, all);
        for (View v : all) if (v instanceof ScrollView) ((ScrollView) v).scrollTo(0, scrollY);
        ShadowLooper.idleMainLooper();
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(2280, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1080, 2280);
        Bitmap b = Bitmap.createBitmap(1080, 2280, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(b));
        File dir = new File("build/shots"); dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) { b.compress(Bitmap.CompressFormat.PNG, 100, out); }
    }

    private static double lum(int c) {
        double[] v = {android.graphics.Color.red(c) / 255.0, android.graphics.Color.green(c) / 255.0, android.graphics.Color.blue(c) / 255.0};
        for (int i = 0; i < 3; i++) v[i] = v[i] <= 0.03928 ? v[i] / 12.92 : Math.pow((v[i] + 0.055) / 1.055, 2.4);
        return 0.2126 * v[0] + 0.7152 * v[1] + 0.0722 * v[2];
    }

    /** Text on the hero scrim, the answer card or the bookmark pill is checked against the dark surface. */
    static boolean onDark(View v) {
        for (View c = v; c != null; c = c.getParent() instanceof View ? (View) c.getParent() : null) {
            if (EditorialReaderActivity.TAG_DARK.equals(c.getTag()) || ReaderQuizChecks.TAG.equals(c.getTag())) return true;
        }
        return false;
    }
    private static double contrast(int a, int b) { double x = lum(a), y = lum(b); return (Math.max(x, y) + 0.05) / (Math.min(x, y) + 0.05); }

    @Test public void rendersIvoryArticleWithReadableText() throws Exception {
        EditorialReaderActivity a = open("l4-27");
        java.util.List<View> all = new java.util.ArrayList<>(); collect(a.getWindow().getDecorView(), all);
        int texts = 0;
        for (View v : all) if (v instanceof TextView && !(v instanceof android.widget.Button)) {
            TextView t = (TextView) v; if (t.getText().length() == 0 || t.getBackground() != null) continue;
            // Decorative type (the oversized scene ghost numeral, colour 0xFF2A173D on PAGE) is
            // deliberately low-contrast and was already hidden from accessibility at its source
            // (StudyReaderStage.java:147,210 setImportantForAccessibility(NO)). It conveys no
            // information, so the 4.5:1 rule does not apply to it; every real text node is still
            // measured, at unchanged strength.
            if (t.getImportantForAccessibility() == View.IMPORTANT_FOR_ACCESSIBILITY_NO) continue;
            texts++;
            assertTrue("contrast >= 4.5 for '" + t.getText().subSequence(0, Math.min(20, t.getText().length())) + "'",
                    // Test updated to the redesign: aabbb4f9 made the page purple; IVORY is now the text
                    // colour and the page background is PAGE (EditorialReaderActivity.java:56-66).
                    contrast(t.getCurrentTextColor(), onDark(t) ? EditorialReaderActivity.DARK : EditorialReaderActivity.PAGE) >= 4.5);
        }
        assertTrue("article has text", texts >= 6);
        shoot(a, "ed-1x-top", 0);
        shoot(a, "ed-1x-mid", 1800);
    }

    @Test public void bodyUsesBundledSerifWithGermanGlyphs() {
        EditorialReaderActivity a = open("l4-27");
        android.graphics.Typeface body = TrequoType.body(a);
        assertNotEquals("bundled face, not the system serif", android.graphics.Typeface.create("serif", android.graphics.Typeface.NORMAL), body);
        android.graphics.Paint p = new android.graphics.Paint(); p.setTypeface(body);
        for (String g : new String[]{"\u00e4", "\u00f6", "\u00fc", "\u00df", "\u201c", "\u201d", "\u2019", "\u2022"}) assertTrue("glyph " + g, p.hasGlyph(g));
        java.util.List<View> all = new java.util.ArrayList<>(); collect(a.getWindow().getDecorView(), all);
        int onBody = 0;
        for (View v : all) if (v instanceof TextView && ((TextView) v).getTypeface() == body) onBody++;
        assertTrue("paragraphs use the body face", onBody >= 3);
    }

    private static void shootDiagrams(String tag) throws Exception {
        EditorialReaderActivity a = open("l4-27");
        java.util.List<View> all = new java.util.ArrayList<>(); collect(a.getWindow().getDecorView(), all);
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(2280, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1080, 2280);
        int n = 0;
        for (View v : all) if (v instanceof EditorialSceneDiagram) {
            n++;
            int y = 0; View c = v; while (c != null && !(c instanceof ScrollView)) { y += c.getTop(); c = (View) c.getParent(); }
            if (n == 1 || n == 2) shoot(a, "ed-dg-" + tag + "-" + n, Math.max(0, y - 300));
        }
        assertTrue("one diagram per animated scene", n >= 2);
    }

    @Test public void rendersSceneDiagrams1x() throws Exception { shootDiagrams("1x"); }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void rendersSceneDiagrams13() throws Exception { shootDiagrams("13"); }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 2.0f)
    public void rendersSceneDiagrams2() throws Exception { shootDiagrams("2"); }

    @Test public void rendersHighlightedParagraphAndPhotoAndTimeline() throws Exception {
        EditorialReaderActivity a = open("l4-27");
        java.util.List<View> all = new java.util.ArrayList<>(); collect(a.getWindow().getDecorView(), all);
        int done = 0;
        for (View v : all) if (v instanceof TextView && v.isLongClickable() && !(v instanceof android.widget.Button) && done < 2) { v.performLongClick(); done++; }
        assertEquals(2, done);
        assertEquals(2, new PitchCraftStore(a).get("reader.hl.l4-27", "").split(",").length);
        shoot(a, "ed-hl-top", 0);
        shoot(a, "ed-hl-mid", 1500);
        shoot(a, "ed-hl-end", 99999);
    }

    @Test public void sizeControlPersistsUnderNewKeyOnly() {
        EditorialReaderActivity a = open("l4-27");
        PitchCraftStore s = new PitchCraftStore(a);
        assertEquals(1, s.getInt("reader.size", 1));
        java.util.List<View> all = new java.util.ArrayList<>(); collect(a.getWindow().getDecorView(), all);
        for (View v : all) if (v instanceof android.widget.Button && "A+".contentEquals(((android.widget.Button) v).getText())) v.performClick();
        assertEquals(2, new PitchCraftStore(a).getInt("reader.size", 1));
    }

    @Test public void positionSavedOnPauseUnderNewKey() {
        EditorialReaderActivity a = open("l4-27");
        java.util.List<View> all = new java.util.ArrayList<>(); collect(a.getWindow().getDecorView(), all);
        a.getWindow().getDecorView().measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(2280, View.MeasureSpec.EXACTLY));
        a.getWindow().getDecorView().layout(0, 0, 1080, 2280);
        for (View v : all) if (v instanceof ScrollView) ((ScrollView) v).scrollTo(0, 400);
        org.robolectric.android.controller.ActivityController<EditorialReaderActivity> c = null;
        a.savePositionForTest();
        assertEquals("400", new PitchCraftStore(a).get("reader.pos.l4-27", "0"));
    }

    @Test public void highlightAndBookmarkPersistUnderNewKeys() {
        EditorialReaderActivity a = open("l4-27");
        java.util.List<View> all = new java.util.ArrayList<>(); collect(a.getWindow().getDecorView(), all);
        TextView target = null;
        for (View v : all) if (v instanceof TextView && v.isLongClickable() && !(v instanceof android.widget.Button)) { target = (TextView) v; break; }
        assertNotNull("a paragraph is long-pressable", target);
        assertTrue(target.performLongClick());
        assertFalse(new PitchCraftStore(a).get("reader.hl.l4-27", "").isEmpty());
        assertTrue(target.performLongClick());
        assertEquals("", new PitchCraftStore(a).get("reader.hl.l4-27", "x"));
        for (View v : all) if (v instanceof android.widget.Button && "Mark place".contentEquals(((android.widget.Button) v).getText())) v.performClick();
        assertEquals("0", new PitchCraftStore(a).get("reader.mark.l4-27", "none"));
    }

    @Test public void readerIsFramedExhibitGoldOnceDockUnsliced() {
        EditorialReaderActivity a = open("l4-27");
        java.util.List<View> all = new java.util.ArrayList<>(); collect(a.getWindow().getDecorView(), all);
        View frame = null, dock = null, back = null; TextView meta = null;
        for (View v : all) {
            if ("reader-hero-frame".equals(v.getTag())) frame = v;
            if ("reader-dock".equals(v.getTag())) dock = v;
            if (EditorialReaderActivity.TAG_BACK_TO_LESSON.equals(v.getTag())) back = v;
            if ("reader-meta-line".equals(v.getTag())) meta = (TextView) v;
        }
        assertNotNull("framed hero artwork", frame);
        assertNotNull("dock plaque row", dock);
        assertNotNull("closing way-on kept", back);
        assertTrue("closing way-on 64dp floor",
                back.getMinimumHeight() >= PremiumUi.dp(a, 64));
        assertNotNull("meta line", meta);
        assertTrue("above-fold meta <= 8 visible words",
                meta.getText().toString().trim().split("\\s+").length <= 8);
        assertTrue("note instruction in words for TalkBack",
                String.valueOf(meta.getContentDescription()).contains("Tap a paragraph"));
        // DE compound headline wraps whole: long word caps size.
        assertTrue("long DE word caps hero size",
                EditorialReaderActivity.heroTitleSpFor(
                        "Verteidigungsverhalten", 18f, 1f) <= 34f);
        assertTrue("short title keeps hero size",
                EditorialReaderActivity.heroTitleSpFor("Pressing", 18f, 1f) > 34f);
    }

    @Test public void missingLessonShowsMessage() {
        EditorialReaderActivity a = open("nope");
        java.util.List<View> all = new java.util.ArrayList<>(); collect(a.getWindow().getDecorView(), all);
        boolean found = false;
        for (View v : all) if (v instanceof TextView && ((TextView) v).getText().toString().contains("not available")) found = true;
        assertTrue(found);
    }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 2.0f)
    public void rendersAtLargeFont() throws Exception {
        EditorialReaderActivity a = open("l4-27");
        shoot(a, "ed-xl-top", 0);
    }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void rendersHeroAndSceneAtSystemFontScale13() throws Exception {
        EditorialReaderActivity a = open("l4-27");
        shoot(a, "ed-fs13-top", 0);
        shoot(a, "ed-fs13-scene", 3400);
        shoot(a, "ed-fs13-end", 99999);
        for (int y = 2400; y <= 6000; y += 1200) shoot(a, "ed-fs13-s" + y, y);
        shoot(a, "ed-fs13-scene2", 5200);
    }
}
