package com.pitchcraft.coach;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.view.View;
import android.widget.TextView;
import java.io.File;
import java.io.FileOutputStream;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/**
 * Renders the replace-and-discard confirmation for visual inspection (JVM
 * native render, not a device) and pins its width: the sheet is full-bleed,
 * so an AT_MOST measure at 92% of the display must resolve near that width
 * at 320dp/XL and at normal size alike. Regression for dlg-board-320xl
 * (2026-12-26), where the plate had no width floor and shrink-wrapped to
 * 250px under AT_MOST, wrapping the caption ~2 chars per line.
 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class DiscardDialogShotsTest {
    private void shoot(String stage, String name) throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        a.analyse.startWorkflow(new JSONArray().put(new JSONObject().put("type", "Goal").put("minute", 12)),
                "Our press leaves space behind the midfield line.");
        a.analyse.saveWorkflowStage("board", new JSONObject().put("v", "b"));
        a.analyse.saveWorkflowStage("session", new JSONObject().put("v", "s"));
        a.analyse.saveWorkflowStage("gameModel", new JSONObject().put("v", "g"));
        a.analyse.confirmAndSaveWorkflowStage(stage, new JSONObject().put("v", "x"), () -> { });
        android.app.Dialog d = HubSmokeSupport.latestSheet();
        assertNotNull(d);
        View root = d.getWindow().getDecorView();
        int w = a.getResources().getDisplayMetrics().widthPixels;
        int h = a.getResources().getDisplayMetrics().heightPixels;
        int dw = (int) (w * 0.92f);
        root.measure(View.MeasureSpec.makeMeasureSpec(dw, View.MeasureSpec.AT_MOST), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.AT_MOST));
        root.layout(0, 0, root.getMeasuredWidth(), root.getMeasuredHeight());
        // Width pin (see class doc): never the stock 250px dialog column.
        assertTrue(name + " sheet measured " + root.getMeasuredWidth() + "px of " + w
                        + "px display; full-bleed sheet must take the offered width",
                root.getMeasuredWidth() >= (int) (w * 0.85f));
        assertTrue("sheet min width is the display width",
                TrequoUi.fullBleedMinWidthPx(a) == w);
        TextView caption = HubSmokeSupport.textContaining(root, "Saving again will discard");
        assertNotNull(name + " caption", caption);
        assertTrue(name + " caption width " + caption.getMeasuredWidth()
                        + "px wraps as a narrow column",
                caption.getMeasuredWidth() >= (int) (w * 0.7f));
        assertTrue(name + " caption lines " + caption.getLineCount()
                        + " (narrow-column wrap was ~30)",
                caption.getLineCount() > 0 && caption.getLineCount() <= 14);
        // Actions stay TalkBack-labelled, clickable and >=48dp tall.
        int minTarget = Math.round(48 * a.getResources().getDisplayMetrics().density);
        for (String label : new String[] {"Replace and discard", "Keep saved work"}) {
            TextView action = HubSmokeSupport.textExact(root, label);
            assertNotNull(name + " action " + label, action);
            assertTrue(name + " action " + label + " clickable", action.isClickable());
            assertTrue(name + " action " + label + " height " + action.getMeasuredHeight()
                            + "px below 48dp target " + minTarget + "px",
                    action.getMeasuredHeight() >= minTarget);
        }
        Bitmap bmp = Bitmap.createBitmap(w, root.getMeasuredHeight() + 80, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        c.drawColor(Color.parseColor("#0B0D10"));
        c.translate((w - root.getMeasuredWidth()) / 2f, 40);
        root.draw(c);
        File dir = new File("build/shots"); dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) { bmp.compress(Bitmap.CompressFormat.PNG, 100, out); }
    }

    @Test @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void boardNarrowLarge() throws Exception { shoot("board", "dlg-board-320xl"); }
    @Test @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void sessionNarrowLarge() throws Exception { shoot("session", "dlg-session-320xl"); }
    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
    public void boardNormal() throws Exception { shoot("board", "dlg-board-1x"); }
    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
    public void sessionNormal() throws Exception { shoot("session", "dlg-session-1x"); }
}
