package com.pitchcraft.coach;

import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;

/** Native-graphics render of the ruled evidence pieces at 1.0x and 1.3x. JVM/Robolectric only, not a device check. */
@RunWith(RobolectricTestRunner.class)
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
public class AnalyseEvidenceArtTest {
    private void renderAt(float scale) throws Exception {
        Activity act = Robolectric.buildActivity(Activity.class).setup().get();
        act.getResources().getConfiguration().fontScale = scale;
        act.getResources().getDisplayMetrics().scaledDensity = act.getResources().getDisplayMetrics().density * scale;
        LinearLayout col = new LinearLayout(act);
        col.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(18 * act.getResources().getDisplayMetrics().density);
        col.setPadding(pad, 0, pad, 0);
        col.addView(AnalyseHubArt.groupHeader(act, "What the log shows"));
        col.addView(AnalyseEvidenceArt.thirdRow(act, "Defensive third", 1, 3));
        col.addView(AnalyseHubArt.rule(act));
        col.addView(AnalyseEvidenceArt.thirdRow(act, "Middle third", 0, 0));
        col.addView(AnalyseHubArt.rule(act));
        col.addView(AnalyseEvidenceArt.thirdRow(act, "Attacking third", 4, 1));
        col.addView(AnalyseEvidenceArt.line(act, "2 events without a recognised pitch zone", TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED));
        col.addView(AnalyseHubArt.groupHeader(act, "Latest events"));
        TextView l = TrequoUi.text(act, "63' \u00b7 Us \u00b7 Goal \u00b7 Attacking third \u00b7 #9 with a long extra description to wrap", TrequoTheme.TEXT_BODY, TrequoTheme.TEXT, false);
        TextView remove = TrequoUi.text(act, "Remove", TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_SECONDARY, false);
        remove.setMinHeight(Math.round(48 * act.getResources().getDisplayMetrics().density));
        col.addView(AnalyseEvidenceArt.eventRow(act, l, remove));
        int w = Math.round(360 * act.getResources().getDisplayMetrics().density);
        col.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        col.layout(0, 0, col.getMeasuredWidth(), col.getMeasuredHeight());
        Bitmap bmp = Bitmap.createBitmap(col.getMeasuredWidth(), col.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        bmp.eraseColor(TrequoTheme.BG);
        col.draw(new Canvas(bmp));
        int lime = 0, lit = 0;
        for (int y = 0; y < bmp.getHeight(); y += 2) for (int x = 0; x < bmp.getWidth(); x += 2) {
            int px = bmp.getPixel(x, y);
            if (px != TrequoTheme.BG) lit++;
            if (px == TrequoTheme.TEAM_HOME) lime++;
        }
        assertTrue("render drew no pixels", lit > 500);
        assertTrue("split bars must draw", lime > 0);
        java.io.File dir = new java.io.File("build/shots");
        dir.mkdirs();
        try (java.io.FileOutputStream out = new java.io.FileOutputStream(new java.io.File(dir, "analyse-evidence-" + scale + ".png"))) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }

    @Test public void renders1x() throws Exception { renderAt(1.0f); }
    @Test public void renders13x() throws Exception { renderAt(1.3f); }
}
