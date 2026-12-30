package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** JVM/Robolectric checks for the Drill Library art. Render only, not a device check. Authored statically; NOT compiled or run by the author. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34)
public class DrillLibraryArtTest {
    @Test public void numberIsTwoDigit() {
        assertEquals("01", DrillLibraryArt.number(1));
        assertEquals("22", DrillLibraryArt.number(22));
    }

    @Test public void metaKeepsTheSameFactsAsBefore() {
        DrillLibraryData.Drill d = DrillLibraryData.all().get(0);
        String m = DrillLibraryArt.meta(d);
        assertTrue(m.contains(d.cat));
        assertTrue(m.contains(d.dur + " min"));
        assertTrue(m.contains(d.players + " players"));
    }

    private static void collect(View v, List<DrillDiagramView> out) {
        if (v instanceof DrillDiagramView) out.add((DrillDiagramView) v);
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) collect(((ViewGroup) v).getChildAt(i), out);
    }

    private static void render(float fontScale) throws Exception {
        DrillLibraryActivity a = Robolectric.buildActivity(DrillLibraryActivity.class).setup().get();
        ViewGroup scroll = (ViewGroup) ((ViewGroup) a.findViewById(android.R.id.content)).getChildAt(0);
        View col = scroll.getChildAt(0);
        int w = Math.round(360 * a.getResources().getDisplayMetrics().density);
        col.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        col.layout(0, 0, col.getMeasuredWidth(), col.getMeasuredHeight());
        List<DrillDiagramView> diagrams = new ArrayList<>();
        collect(col, diagrams);
        int drills = DrillLibraryData.all().size();
        assertEquals("one diagram per drill row plus the featured one", drills + 1, diagrams.size());
        float minRow = 56 * a.getResources().getDisplayMetrics().density;
        for (DrillDiagramView dv : diagrams) assertTrue("diagram not laid out", dv.getMeasuredHeight() > 0);
        assertTrue("list should be taller than one screen", col.getMeasuredHeight() > minRow * drills);
        Bitmap bmp = Bitmap.createBitmap(col.getMeasuredWidth(), col.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        bmp.eraseColor(TrequoTheme.BG);
        col.draw(new Canvas(bmp));
        int pitch = 0;
        for (int y = 0; y < bmp.getHeight(); y += 4) for (int x = 0; x < bmp.getWidth(); x += 4) {
            int p = bmp.getPixel(x, y);
            if (p == TrequoTheme.PITCH_A || p == TrequoTheme.PITCH_B || p == TrequoTheme.PITCH_C) pitch++;
        }
        assertTrue("diagram pitch must be drawn", pitch > 0);
        try (java.io.FileOutputStream out = new java.io.FileOutputStream("build/drill-library-" + fontScale + ".png")) {
            assertNotNull(out);
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }

    @Test public void rendersAtDefaultFontScale() throws Exception { render(1.0f); }

    @Test @Config(sdk = 34, fontScale = 1.3f)
    public void rendersAtLargeFontScale() throws Exception { render(1.3f); }
}
