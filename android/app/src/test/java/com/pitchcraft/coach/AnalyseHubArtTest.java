package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.widget.LinearLayout;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;

/** JVM/Robolectric checks for the Analyse hub art. Not a device check. */
@RunWith(RobolectricTestRunner.class)
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
public class AnalyseHubArtTest {
    private static JSONArray sample() throws Exception {
        JSONArray a = new JSONArray();
        String[][] rows = {{"us", "Goal", "Attacking third"}, {"us", "Shot", "Attacking third"}, {"them", "Chance", "Defensive third"},
                {"us", "Tackle", "Middle third"}, {"them", "Turnover", "Middle third"}, {"us", "Cross", "Unknown zone"}};
        for (String[] r : rows) a.put(new JSONObject().put("team", r[0]).put("type", r[1]).put("zone", r[2]));
        return a;
    }

    @Test public void tallyCountsThirdsTeamsGoalsAndUnplaced() throws Exception {
        int[][] t = AnalyseHubArt.tally(sample());
        assertEquals(2, t[2][0]);
        assertEquals(1, t[2][2]);
        assertEquals(1, t[0][1]);
        assertEquals(1, t[1][0]);
        assertEquals(1, t[1][1]);
        assertEquals(1, t[3][0]);
    }

    @Test public void coverageKinds() {
        assertEquals(2, AnalyseHubArt.CoverageStrip.kind("Logged evidence"));
        assertEquals(1, AnalyseHubArt.CoverageStrip.kind("Your judgement only"));
        assertEquals(0, AnalyseHubArt.CoverageStrip.kind("Not recorded"));
    }

    private void renderAt(float fontScale, JSONArray events, int widthDp) {
        Activity act = Robolectric.buildActivity(Activity.class).setup().get();
        act.getResources().getConfiguration().fontScale = fontScale;
        act.getResources().getDisplayMetrics().scaledDensity = act.getResources().getDisplayMetrics().density * fontScale;
        LinearLayout col = new LinearLayout(act);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(AnalyseHubArt.header(act, "ANALYSE \u00b7 6 MATCH EVENTS", "Match Lab", "What you logged and what to do next."));
        String[] l = new String[17], s = new String[17];
        for (int i = 0; i < 17; i++) { l[i] = "Area " + (i + 1); s[i] = i % 3 == 0 ? "Logged evidence" : i % 3 == 1 ? "Your judgement only" : "Not recorded"; }
        col.addView(new AnalyseHubArt.CoverageStrip(act, l, s, () -> { }), new LinearLayout.LayoutParams(-1, -2));
        col.addView(AnalyseHubArt.group(act, "Read",
                new AnalyseHubArt.Item("2", "Match analysis", "Seventeen areas, honest about what is not recorded", () -> { }),
                new AnalyseHubArt.Item("3", "Match Review", "Facts, interpretation, next training", () -> { })));
        int w = Math.round(widthDp * act.getResources().getDisplayMetrics().density);
        col.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        col.layout(0, 0, col.getMeasuredWidth(), col.getMeasuredHeight());
        Bitmap bmp = Bitmap.createBitmap(col.getMeasuredWidth(), col.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        bmp.eraseColor(TrequoTheme.BG);
        col.draw(new Canvas(bmp));
        assertTrue(col.getMeasuredHeight() > 0);
        try (java.io.FileOutputStream out = new java.io.FileOutputStream("build/analyse-hub-" + fontScale + ".png")) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
    }

    @Test public void rendersAtDefaultFontScale() throws Exception { renderAt(1.0f, sample(), 360); }

    @Test public void rendersAtLargeFontScale() throws Exception { renderAt(1.3f, sample(), 360); }

}
