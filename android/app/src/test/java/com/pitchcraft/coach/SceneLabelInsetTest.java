package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import androidx.test.core.app.ApplicationProvider;
import java.io.File;
import java.io.FileOutputStream;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** Orientation inset and label offset. Marker and cone positions are never changed; only the number text moves. JVM/Robolectric, not a device check. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SceneLabelInsetTest {
    @Test public void labelStaysInsideWhenNothingOverlaps() {
        float[][] o = {{100, 100, 20}, {300, 100, 20}};
        assertNull(SceneFrame.labelSpot(o, 0, 10, 14, 2, 400, 300));
    }

    @Test public void labelMovesOffACone() {
        float[][] o = {{100, 100, 20}, {110, 105, 18}};
        float[] spot = SceneFrame.labelSpot(o, 0, 10, 14, 2, 400, 300);
        assertNotNull(spot);
        assertFalse(Float.isNaN(spot[0]));
        assertFalse(SceneFrame.circleHitsRect(110, 105, 18, spot[0] - 5, spot[1] - 7, spot[0] + 5, spot[1] + 7));
        assertEquals(100f, o[0][0], 0f); // geometry untouched
        assertEquals(100f, o[0][1], 0f);
    }

    @Test public void labelStaysPutWhenEverySideIsTaken() {
        float[][] o = {{100, 100, 20}, {100, 75, 14}, {100, 125, 14}, {125, 100, 14}, {75, 100, 14}};
        float[] spot = SceneFrame.labelSpot(o, 0, 10, 14, 2, 400, 300);
        assertNotNull(spot);
        assertTrue(Float.isNaN(spot[0]));
    }

    @Test public void cropDetection() {
        assertTrue(SceneFrame.isCrop(new float[]{24, 26, 28, 22}));
        assertFalse(SceneFrame.isCrop(new float[]{0, 0, 100, 60}));
        assertFalse(SceneFrame.isCrop(null));
        float[] d = SceneFrame.detailInScene(new float[]{90, 50, 28, 22});
        assertEquals(100f, d[2], 0f);
        assertEquals(60f, d[3], 0f);
    }

    private static final String CROP = "{\"duration\":6,\"view\":{\"x\":24,\"y\":26,\"w\":28,\"h\":22},\"entities\":["
            + "{\"type\":\"cone\",\"path\":[[36,34]]},"
            + "{\"id\":\"c\",\"type\":\"player\",\"num\":4,\"team\":\"them\",\"path\":[[36.6,34.6]]},"
            + "{\"id\":\"a\",\"type\":\"player\",\"num\":9,\"team\":\"us\",\"path\":[[31,29.5]]}]}";
    private static final String FULL = "{\"duration\":5,\"entities\":[{\"type\":\"player\",\"num\":2,\"team\":\"us\",\"path\":[[8,30]]},"
            + "{\"type\":\"player\",\"num\":9,\"team\":\"them\",\"path\":[[92,30]]}]}";
    private static final String EMPTY = "{\"duration\":3,\"entities\":[]}";

    /** Renders at the given font scale; returns dark-pixel count in the top-right inset box region (right 30% x top 25%). */
    private static int insetInk(String anim, String name) throws Exception {
        EditorialSceneDiagram v = new EditorialSceneDiagram(ApplicationProvider.getApplicationContext());
        v.setScene(new JSONObject("{\"cap\":\"test\",\"anim\":" + anim + "}"));
        v.measure(View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        v.layout(0, 0, v.getMeasuredWidth(), v.getMeasuredHeight());
        Bitmap bmp = Bitmap.createBitmap(v.getMeasuredWidth(), v.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(bmp));
        File dir = new File("build/shots");
        dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, "inset-" + name + ".png"))) { bmp.compress(Bitmap.CompressFormat.PNG, 100, out); }
        int dark = 0;
        for (int y = 0; y < bmp.getHeight() / 4; y++) for (int x = bmp.getWidth() * 7 / 10; x < bmp.getWidth(); x++) if ((bmp.getPixel(x, y) & 0xFF) < 0x60) dark++;
        return dark;
    }

    @Test public void cropDrawsInsetAndFullPitchDoesNot() throws Exception {
        int crop = insetInk(CROP, "crop-10");
        int full = insetInk(FULL, "full-10");
        assertTrue("crop render should carry an inset", crop > 150);
        assertTrue(crop > full);
    }

    @Test public void emptySceneRenders() throws Exception { insetInk(EMPTY, "empty-10"); }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void cropAtLargeFont() throws Exception { assertTrue(insetInk(CROP, "crop-13") > 150); }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void fullAndEmptyAtLargeFont() throws Exception { insetInk(FULL, "full-13"); insetInk(EMPTY, "empty-13"); }
}
