package com.pitchcraft.coach;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import java.io.File;
import java.io.FileOutputStream;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** Render helper for the Editorial reader body text (pixels for human inspection; no assertions on appearance). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ReaderTypographyShotsTest {
    private void shoot(String name, float fontScale) throws Exception {
        RuntimeEnvironment.setFontScale(fontScale);
        Intent intent = new Intent(RuntimeEnvironment.getApplication(), EditorialReaderActivity.class);
        intent.putExtra(EditorialReaderActivity.EXTRA_LESSON, "l4-28");
        EditorialReaderActivity a = Robolectric.buildActivity(EditorialReaderActivity.class, intent).setup().get();
        View root = a.getWindow().getDecorView();
        int w = a.getResources().getDisplayMetrics().widthPixels, h = (int) (w * 2.1f);
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h);
        for (View v : HubSmokeSupport.all(root)) if (v instanceof android.widget.ScrollView) { ((android.widget.ScrollView) v).scrollTo(0, (int) (w * 1.15f)); }
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h);
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(b));
        File dir = new File("build/shots"); dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) { b.compress(Bitmap.CompressFormat.PNG, 100, out); }
    }

    @Test public void reader10() throws Exception { shoot("rt-10", 1.0f); }
    @Test public void reader13() throws Exception { shoot("rt-13", 1.3f); }
}
