package com.pitchcraft.coach;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;
import java.io.File;
import java.io.FileOutputStream;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/** Render helper for the coaching cycle session stage with related drills (pixels for human inspection; no assertions). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class CycleDrillShotsTest {
    private static ScrollView scroll(View v) {
        if (v instanceof ScrollView) return (ScrollView) v;
        if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) { ScrollView s = scroll(g.getChildAt(i)); if (s != null) return s; } }
        return null;
    }

    private void shoot(String name, String problem) throws Exception { shoot(name, problem, false); }

    private void shoot(String name, String problem, boolean end) throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        a.analyse.startWorkflow(new JSONArray().put(new JSONObject().put("type", "Goal").put("minute", 12)), problem);
        a.analyse.saveWorkflowStage("board", new JSONObject().put("v", "b"));
        a.showPage("session");
        ShadowLooper.idleMainLooper();
        if (!problem.startsWith("Zzz")) for (View v : HubSmokeSupport.all(a.body)) if (v instanceof ActivityStage.ChoiceField
                && v.getContentDescription() != null && v.getContentDescription().toString().startsWith("Coaching idea")) {
            v.performClick();
            ShadowLooper.idleMainLooper();
            HubSmokeSupport.tapSheet(DrillLibraryData.conceptNames().get(0));
            ShadowLooper.idleMainLooper();
            break;
        }
        View root = a.getWindow().getDecorView();
        int w = a.getResources().getDisplayMetrics().widthPixels, h = (int) (w * 2.1f);
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h);
        ScrollView sv = scroll(root);
        View target = null;
        for (View v : HubSmokeSupport.all(a.body)) if (v.getTag() != null && v.getTag().toString().startsWith("related-drill:")) { target = v; break; }
        if (end || target == null) { sv.scrollTo(0, Math.max(0, sv.getChildAt(0).getHeight() - sv.getHeight())); }
        else {
            int y = 0; View p = target;
            while (p != null && p != sv.getChildAt(0)) { y += p.getTop(); p = (View) p.getParent(); }
            sv.scrollTo(0, Math.max(0, y - sv.getHeight() / 4));
        }
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File dir = new File("build/shots"); dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) { bmp.compress(Bitmap.CompressFormat.PNG, 100, out); }
    }

    private static final String PRESS = "Our pressing triggers are late and the opponent plays through our press.";

    @Test public void normal() throws Exception { shoot("cd-1x", PRESS); }
    @Test public void noMatch() throws Exception { shoot("cd-nomatch-1x", "Zzzqx qqqwv xxyzz wwvuu kkjjh nnmmb."); }
    @Test @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void narrowLargeEnd() throws Exception { shoot("cd-320xl-end", PRESS, true); }
    @Test @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void narrowLarge() throws Exception { shoot("cd-320xl", PRESS); }
}
