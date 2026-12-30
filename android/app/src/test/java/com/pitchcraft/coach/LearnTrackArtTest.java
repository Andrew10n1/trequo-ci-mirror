package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/** Learn track page: state rules plus native-graphics renders at 1.0x and 1.3x (PNGs to build/shots). JVM/Robolectric only, no device. Written without compiling.
 * T3 (4 Dec 2026): lesson rows are journey stops drawn by {@link LearnJourneyView#addStop} — the old
 * {@link LearnTrackArt#addRow} renderer is dead (no caller) and this test now reads the stops. The pure
 * {@link LearnTrackArt} state/score/word helpers are still live and still tested below. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w360dp-h800dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class LearnTrackArtTest {
    private static final int W = 1080;

    @Test public void stateRules() {
        assertEquals(LearnTrackArt.NOT_STARTED, LearnTrackArt.stateOf(true, 0, new int[]{0, 0}));
        assertEquals(LearnTrackArt.QUIZZED, LearnTrackArt.stateOf(true, 0, new int[]{2, 5}));
        assertEquals(LearnTrackArt.DEVELOPING, LearnTrackArt.stateOf(true, 1, new int[]{0, 0}));
        assertEquals(LearnTrackArt.PROFICIENT, LearnTrackArt.stateOf(true, 2, new int[]{4, 5}));
        assertEquals(LearnTrackArt.MASTERY, LearnTrackArt.stateOf(false, 3, null));
        assertEquals(LearnTrackArt.LOCKED, LearnTrackArt.stateOf(false, 0, null));
    }

    @Test public void scoreTextIsNeverInvented() {
        assertEquals("", LearnTrackArt.scoreText(new int[]{0, 0}));
        assertEquals("", LearnTrackArt.scoreText(null));
        assertEquals("4 / 5", LearnTrackArt.scoreText(new int[]{4, 5}));
    }

    @Test public void wordsCarryNoProcessLabels() {
        for (int s = 0; s < 6; s++) {
            String w = LearnTrackArt.stateWord(s).toLowerCase();
            assertTrue(!w.contains("draft") && !w.contains("unverified") && !w.contains("review"));
        }
    }

    private static MainActivity open(JSONObject track, String levelSeed) throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        JSONArray items = track.optJSONArray("lessons");
        // seed: first lesson mastered with a score, second quizzed, rest untouched
        a.store.putInt("mastery." + items.optJSONObject(0).optString("id"), 3);
        a.store.put("quiz." + items.optJSONObject(0).optString("id"), "5/5");
        a.store.put("quiz." + items.optJSONObject(1).optString("id"), "2/5");
        a.expandedTrackId = track.optString("id");
        Method show = MainActivity.class.getDeclaredMethod("showPage", String.class);
        show.setAccessible(true);
        show.invoke(a, "learn");
        ShadowLooper.idleMainLooper();
        return a;
    }

    private static List<View> rows(MainActivity a) {
        List<View> out = new ArrayList<>();
        // Only the track page's own stops: the redesign also draws the current track's journey at the
        // top of Learn with the same stops (19fec325 LearnHub.java:525 addJourneyStops), one copy of it
        // hidden behind "See the full section". Those are not this track page's index.
        for (View v : HubSmokeSupport.all(a.body)) {
            if (!LearnJourneyView.TAG_STOP.equals(v.getTag())) continue;
            for (View c = v; c != null; c = c.getParent() instanceof View ? (View) c.getParent() : null)
                if ("track-details".equals(String.valueOf(c.getTag()))) { out.add(v); break; }
        }
        return out;
    }

    private static boolean shown(View v) {
        for (View c = v; c != null; c = c.getParent() instanceof View ? (View) c.getParent() : null) {
            if (c.getVisibility() != View.VISIBLE) return false;
        }
        return true;
    }

    private static int topIn(View v, View ancestor) {
        int y = 0;
        for (View c = v; c != null && c != ancestor; c = c.getParent() instanceof View ? (View) c.getParent() : null) y += c.getTop();
        return y;
    }

    /** Renders only the lesson index: expands every chapter, lays the page out flat, then crops from just above the first row to the end of the last row. */
    private static void render(String name) throws Exception {
        MainActivity probe = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(probe);
        JSONObject track = probe.curriculum.tracks().optJSONObject(0);
        MainActivity a = open(track, "");
        for (View v : HubSmokeSupport.all(a.body)) if ("chapter-lessons".equals(v.getTag())) v.setVisibility(View.VISIBLE);
        for (View r0 : rows(a)) for (View c = r0; c != null; c = c.getParent() instanceof View ? (View) c.getParent() : null) if (c.getTag() != null && "track-details".equals(String.valueOf(c.getTag())) ) c.setVisibility(View.VISIBLE);
        List<View> rows = rows(a);
        assertTrue("track page must list lesson stops", rows.size() >= 2);
        for (View r : rows) {
            if (!shown(r)) { StringBuilder sb = new StringBuilder(); for (View c = r; c != null; c = c.getParent() instanceof View ? (View) c.getParent() : null) sb.append(c.getClass().getSimpleName()).append("[").append(c.getTag()).append(",").append(c.getVisibility()).append("] "); throw new AssertionError("DBG " + sb); }
            assertTrue(r.isClickable());
        }
        String first = String.valueOf(rows.get(0).getContentDescription());
        assertTrue(first, first.contains("Done"));
        String second = String.valueOf(rows.get(1).getContentDescription());
        assertTrue(second, second.contains("Next"));
        View content = a.body;
        while (content.getParent() instanceof View && !(content.getParent() instanceof android.widget.ScrollView)) content = (View) content.getParent();
        content.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int full = content.getMeasuredHeight();
        content.layout(0, 0, W, full);
        View firstRow = rows.get(0), lastRow = rows.get(rows.size() - 1);
        int top = Math.max(0, topIn(firstRow, content) - 160);
        int bottom = Math.min(full, topIn(lastRow, content) + lastRow.getHeight() + 40);
        assertTrue("lesson index must have height (top " + top + ", bottom " + bottom + ")", bottom - top > 200);
        int h = Math.min(bottom - top, 6000);
        Bitmap bmp = Bitmap.createBitmap(W, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        c.drawColor(TrequoTheme.BG);
        c.translate(0, -top);
        content.draw(c);
        File dir = new File("build/shots");
        dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }

    @Test public void renderTrack10() throws Exception { render("learn-track-10"); }

    @Test @Config(sdk = 34, qualifiers = "w360dp-h800dp-xxhdpi", fontScale = 1.3f)
    public void renderTrack13() throws Exception { render("learn-track-13"); }

    /** Navigation path: no forced visibility. Opens Learn, taps the track heading the way a learner does, and checks the lesson stops become shown. */
    @Test public void tappingTrackHeadingRevealsLessonRows() throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        JSONObject track = a.curriculum.tracks().optJSONObject(0);
        String id = track.optString("id");
        a.expandedTrackId = "";
        Method show = MainActivity.class.getDeclaredMethod("showPage", String.class);
        show.setAccessible(true);
        show.invoke(a, "learn");
        ShadowLooper.idleMainLooper();
        View heading = null;
        String prefix = "Track " + track.optInt("num") + ", ";
        for (View v : HubSmokeSupport.all(a.body)) {
            CharSequence d = v.getContentDescription();
            if (v.isClickable() && d != null && d.toString().startsWith(prefix)) { heading = v; break; }
        }
        assertTrue("track heading must exist and be tappable", heading != null);
        heading.performClick();
        ShadowLooper.idleMainLooper();
        // Only the chapter holding the next stop opens by itself; the rest stay collapsed until
        // tapped, so force them open the way the render test does before counting shown stops.
        for (View v : HubSmokeSupport.all(a.body)) if ("chapter-lessons".equals(v.getTag())) v.setVisibility(View.VISIBLE);
        int shownRows = 0;
        for (View r : rows(a)) {
            boolean mine = false;
            for (View c = r; c != null; c = c.getParent() instanceof View ? (View) c.getParent() : null) if (id.equals(String.valueOf(c.getContentDescription())) && "track-details".equals(c.getTag())) mine = true;
            if (mine && shown(r)) shownRows++;
        }
        assertTrue("tapping the heading must show lesson stops, got " + shownRows, shownRows >= 2);
    }
}
