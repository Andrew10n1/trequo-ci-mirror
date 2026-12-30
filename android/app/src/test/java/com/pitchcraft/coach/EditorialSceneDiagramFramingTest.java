package com.pitchcraft.coach;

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

/**
 * Native-graphics render of four scene kinds: l4-28 (authored "view", cluster), an entity box with no authored frame,
 * a wide spread and an empty scene. Writes PNGs to build/shots for human inspection; asserts the ink pixel share so a
 * blank or unframed render fails. JVM/Robolectric only, not a device check.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class EditorialSceneDiagramFramingTest {
    private static JSONObject scene(String anim) throws Exception {
        return new JSONObject("{\"cap\":\"test\",\"anim\":" + anim + "}");
    }

    private static final String CLUSTER_VIEW = "{\"duration\":6,\"view\":{\"x\":24,\"y\":26,\"w\":28,\"h\":22},\"entities\":["
            + "{\"type\":\"cone\",\"path\":[[30,34]]},{\"type\":\"cone\",\"path\":[[42,34]]},{\"type\":\"zone\",\"rect\":[28,34,16,2]},"
            + "{\"id\":\"a\",\"type\":\"player\",\"num\":9,\"team\":\"us\",\"path\":[[31,29.5],[31,29.5]]},"
            + "{\"id\":\"b\",\"type\":\"player\",\"num\":7,\"team\":\"us\",\"path\":[[35,37.5],[37,33.8]]},"
            + "{\"id\":\"c\",\"type\":\"player\",\"num\":4,\"team\":\"them\",\"path\":[[41,37.5],[40.8,36.2]]},"
            + "{\"id\":\"d\",\"type\":\"ball\",\"path\":[[30,29.5],[34.4,32.6]]}]}";
    private static final String CLUSTER_NO_FRAME = CLUSTER_VIEW.replace("\"view\":{\"x\":24,\"y\":26,\"w\":28,\"h\":22},", "");
    private static final String WIDE = "{\"duration\":5,\"entities\":[{\"type\":\"player\",\"num\":2,\"team\":\"us\",\"path\":[[8,30]]},"
            + "{\"type\":\"player\",\"num\":9,\"team\":\"them\",\"path\":[[92,30]]},{\"type\":\"ball\",\"path\":[[8,30],[90,30]]}]}";
    private static final String EMPTY = "{\"duration\":3,\"entities\":[]}";

    private static int ink(String anim, float fontScale, String name) throws Exception {
        EditorialSceneDiagram v = new EditorialSceneDiagram(ApplicationProvider.getApplicationContext());
        v.setScene(scene(anim));
        int w = 1000;
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        v.layout(0, 0, v.getMeasuredWidth(), v.getMeasuredHeight());
        Bitmap bmp = Bitmap.createBitmap(v.getMeasuredWidth(), v.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(bmp));
        int dark = 0;
        for (int y = 0; y < bmp.getHeight(); y += 2) for (int x = 0; x < bmp.getWidth(); x += 2) if ((bmp.getPixel(x, y) & 0xFF) < 0x60) dark++;
        File dir = new File("build/shots");
        dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, "scene-" + name + ".png"))) { bmp.compress(Bitmap.CompressFormat.PNG, 100, out); }
        return dark;
    }

    @Test public void authoredViewScene() throws Exception { assertTrue(ink(CLUSTER_VIEW, 1f, "cluster-view") > 300); }

    @Test public void sameClusterWithoutAuthoredFrameIsStillFramed() throws Exception { assertTrue(ink(CLUSTER_NO_FRAME, 1f, "cluster-auto") > 300); }

    @Test public void wideSpreadScene() throws Exception { assertTrue(ink(WIDE, 1f, "wide") > 300); }

    @Test public void emptySceneDoesNotThrow() throws Exception { assertTrue(ink(EMPTY, 1f, "empty") >= 0); }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void clusterAtLargeFont() throws Exception { assertTrue(ink(CLUSTER_VIEW, 1.3f, "cluster-view-13") > 300); }
}
