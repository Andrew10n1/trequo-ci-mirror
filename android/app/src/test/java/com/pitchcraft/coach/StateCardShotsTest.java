package com.pitchcraft.coach;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.widget.LinearLayout;
import java.io.File;
import java.io.FileOutputStream;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** Renders the shared error, loading and empty state cards on their own. Pixels are for human inspection; this is the component, not each screen it appears in. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class StateCardShotsTest {
    private static void shot(String name) throws Exception {
        Activity a = Robolectric.buildActivity(Activity.class).setup().get();
        TrequoTheme.applyAccentTheme(a);
        LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(TrequoTheme.BG);
        int p = TrequoTheme.space(a, 4);
        root.setPadding(p, p, p, p);
        String[][] cards = {
            {"error", "Academy content unavailable", "The lesson data did not load. Check that the app is up to date, then try again.", "Try again"},
            {"loading", "Asking Coach K", "Waiting for a reply.", null},
            {"empty", "No match", "No tracks or lessons match that search.", null},
            {"error", "Coach K did not answer", "Coach K could not finish a usable answer. Try again.", "Try again"}};
        for (String[] c : cards) {
            View v = TrequoUi.stateCard(a, c[0], c[1], c[2], c[3], c[3] == null ? null : () -> { });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = p;
            root.addView(v, lp);
        }
        int W = 1080, H = 4000;
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.AT_MOST));
        root.layout(0, 0, W, Math.max(root.getMeasuredHeight(), 200));
        Bitmap bmp = Bitmap.createBitmap(W, root.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File dir = new File("build/shots"); dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) { bmp.compress(Bitmap.CompressFormat.PNG, 100, out); }
    }

    @Test public void states10() throws Exception { shot("states-10"); }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void states13() throws Exception { shot("states-13"); }
}
