package com.pitchcraft.coach;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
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
import org.json.JSONArray;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** Create lead composition. JVM/Robolectric only; written without compiling. PNGs go to build/shots for the writer to inspect. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class CreateHubLeadTest {
    private static final String FOUR = "[{\"name\":\"Warm-up\",\"minutes\":15},{\"name\":\"Rondo\",\"minutes\":20},{\"name\":\"Game\",\"minutes\":30},{\"name\":\"Cool\",\"minutes\":5}]";
    /** Four blocks, the long and short ones inside the four visible rows, with one 1-minute block that is too narrow for a label. */
    private static final String LONG4 = "[{\"name\":\"Warm-up\",\"minutes\":30},{\"name\":\"Positional play with pressing triggers and a recovery run after every loss of the ball\",\"minutes\":40},{\"name\":\"Game\",\"minutes\":25},{\"name\":\"Cool\",\"minutes\":1}]";
    private static final String SIX = "[{\"name\":\"A\",\"minutes\":5},{\"name\":\"B\",\"minutes\":5},{\"name\":\"C\",\"minutes\":5},{\"name\":\"D\",\"minutes\":5},{\"name\":\"E\",\"minutes\":5},{\"name\":\"A long block name that has to wrap on a narrow screen at the larger text step\",\"minutes\":10}]";

    private static void collect(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) collect(((ViewGroup) v).getChildAt(i), out);
    }

    private static String allText(View root) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        StringBuilder sb = new StringBuilder();
        for (View v : all) if (v instanceof TextView) sb.append(((TextView) v).getText()).append('|');
        return sb.toString();
    }

    private static int rows(View root) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        int n = 0;
        for (View v : all) if (CreateHubArt.ROW_TAG.equals(v.getTag())) n++;
        return n;
    }

    private static CreateHubArt.Focal lead(String json, Runnable open) throws Exception {
        android.content.Context c = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum((MainActivity) c);
        return new CreateHubArt.Focal(c, new JSONArray(json), open);
    }

    @Test public void startsAreRunningTotals() throws Exception {
        assertArrayEquals(new int[]{0, 15, 35, 65}, CreateHubArt.starts(new JSONArray(FOUR)));
        assertEquals(0, CreateHubArt.starts(new JSONArray()).length);
        assertEquals(2, CreateHubArt.hiddenCount(new JSONArray(SIX)));
        assertEquals(0, CreateHubArt.hiddenCount(new JSONArray(FOUR)));
    }

    @Test public void emptyShowsHonestEmptyState() throws Exception {
        CreateHubArt.Focal f = lead("[]", null);
        String t = allText(f);
        assertTrue(t, t.contains("No session yet"));
        assertEquals(0, rows(f));
        assertTrue(t, !t.contains("min  \u00B7"));
    }

    @Test public void carriesRealTotalsAndRows() throws Exception {
        CreateHubArt.Focal f = lead(FOUR, null);
        String t = allText(f);
        assertTrue(t, t.contains("70"));
        assertTrue(t, t.contains("4 blocks"));
        assertTrue(t, t.contains("Warm-up"));
        assertTrue(t, t.contains("from 35'"));
        assertEquals(4, rows(f));
    }

    @Test public void listsEveryBlockNothingHidden() throws Exception {
        // Iteration 9: the lead index is the whole plan; no
        // four-row cap hiding blocks behind a count.
        CreateHubArt.Focal f = lead(SIX, null);
        assertEquals(6, rows(f));
        assertTrue(!allText(f).contains("more blocks"));
    }

    @Test public void narrowSegmentsShowNoLabel() {
        assertTrue(CreateHubArt.labelFits(20f, 60f, 1f));
        assertTrue(!CreateHubArt.labelFits(20f, 31f, 1f));
        assertTrue(!CreateHubArt.labelFits(14f, 10f, 2.75f));
    }

    @Test public void longNameInsideVisibleRowsStillCapsAndKeepsRows() throws Exception {
        CreateHubArt.Focal f = lead(LONG4, null);
        assertEquals(4, rows(f));
        assertTrue(allText(f).contains("Positional play with pressing"));
        assertTrue(allText(f).contains("from 30'"));
    }

    @Test public void emptyStripIsNotClickableOrFocusable() throws Exception {
        CreateHubArt.Focal f = lead("[]", null);
        List<View> all = new ArrayList<>();
        collect(f, all);
        for (View v : all) if (v instanceof CreateHubArt.Strip) { assertTrue(!v.isClickable()); assertTrue(!v.isFocusable()); }
    }

    @Test public void tapOpensSessionBuilder() throws Exception {
        boolean[] hit = {false};
        CreateHubArt.Focal f = lead(FOUR, () -> hit[0] = true);
        assertTrue(f.isClickable());
        // Updated to the redesign: 46273b42 (CreateHubArt.java:211) names the target "the session",
        // the redesign's word for the Session Builder page ("Opens the session.").
        assertTrue(String.valueOf(f.getContentDescription()).endsWith("Opens the session."));
        f.performClick();
        assertTrue(hit[0]);
    }

    private static void shoot(String json, String name) throws Exception {
        CreateHubArt.Focal f = lead(json, null);
        int w = 1080;
        f.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int h = f.getMeasuredHeight();
        assertTrue(h > 300);
        f.layout(0, 0, w, h);
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        c.drawColor(TrequoTheme.BG);
        f.draw(c);
        File dir = new File("build/shots");
        dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }

    @Test public void renderLeadFilled10() throws Exception { shoot(FOUR, "create-lead-filled-10"); }
    @Test public void renderLeadSix10() throws Exception { shoot(SIX, "create-lead-six-10"); }

    @Test public void renderLeadEmpty10() throws Exception { shoot("[]", "create-lead-empty-10"); }
    @Test public void renderLeadLong10() throws Exception { shoot(LONG4, "create-lead-long-10"); }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void renderLeadFilled13() throws Exception { shoot(FOUR, "create-lead-filled-13"); }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void renderLeadLong13() throws Exception { shoot(LONG4, "create-lead-long-13"); }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void renderLeadEmpty13() throws Exception { shoot("[]", "create-lead-empty-13"); }
}
