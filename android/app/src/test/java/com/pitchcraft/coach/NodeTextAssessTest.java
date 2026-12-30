package com.pitchcraft.coach;

import android.graphics.Paint;
import android.graphics.Typeface;
import java.io.File;
import java.io.FileWriter;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** Read-only assessment: fitted diagram node text size in dp (estimate: 984 px scene width = 328 dp, Paint from the test font). Not a regression test. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w360dp-h800dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class NodeTextAssessTest {
    @Test public void assess() throws Exception {
        String json = new String(java.nio.file.Files.readAllBytes(new File("src/main/assets/curriculum.json").toPath()), "UTF-8");
        JSONObject lessons = new JSONObject(json).getJSONObject("lessons");
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float W = 984f, H = 618f, sx = W / 100f, sy = H / 64f, dpPerPx = 328f / 984f;
        java.util.List<Float> titles = new java.util.ArrayList<>(), subs = new java.util.ArrayList<>();
        java.util.List<String> small = new java.util.ArrayList<>();
        int scenes = 0;
        java.util.Iterator<String> it = lessons.keys();
        while (it.hasNext()) {
            String lid = it.next();
            JSONArray sc = lessons.getJSONObject(lid).optJSONArray("scenes");
            if (sc == null) continue;
            for (int i = 0; i < sc.length(); i++) {
                JSONObject dg = sc.getJSONObject(i).optJSONObject("diagram");
                if (dg == null || dg.optJSONArray("nodes") == null || dg.getJSONArray("nodes").length() == 0) continue;
                scenes++;
                JSONArray ns = dg.getJSONArray("nodes");
                float minSub = 1e9f;
                for (int k = 0; k < ns.length(); k++) {
                    JSONObject n = ns.getJSONObject(k);
                    float nw = (float) n.optDouble("w") * sx, nh = (float) n.optDouble("h") * sy;
                    String sub = n.optString("sub", ""), title = n.optString("title", "");
                    p.setTypeface(Typeface.DEFAULT_BOLD);
                    float ts = nh * (sub.isEmpty() ? .30f : .24f);
                    p.setTextSize(ts); float w = p.measureText(title); if (w > nw * .86f && w > 0) ts = ts * nw * .86f / w;
                    titles.add(ts * dpPerPx);
                    if (!sub.isEmpty()) {
                        p.setTypeface(Typeface.DEFAULT);
                        float ss = nh * .18f; p.setTextSize(ss); float w2 = p.measureText(sub); if (w2 > nw * .92f && w2 > 0) ss = ss * nw * .92f / w2;
                        subs.add(ss * dpPerPx); minSub = Math.min(minSub, ss * dpPerPx);
                    }
                }
                if (minSub < 8f) small.add(lid + " s" + i + " minSub=" + String.format("%.1f", minSub));
            }
        }
        java.util.Collections.sort(titles); java.util.Collections.sort(subs);
        StringBuilder sb = new StringBuilder("diagram scenes with nodes: " + scenes + "\n");
        sb.append(String.format("title dp: min %.1f p10 %.1f median %.1f (n=%d)\n", titles.get(0), titles.get(titles.size() / 10), titles.get(titles.size() / 2), titles.size()));
        sb.append(String.format("sub dp: min %.1f p10 %.1f median %.1f (n=%d)\n", subs.get(0), subs.get(subs.size() / 10), subs.get(subs.size() / 2), subs.size()));
        int under9 = 0; for (float f : subs) if (f < 9f) under9++;
        sb.append("sub under 9 dp: " + under9 + "\nscenes with a sub under 8 dp: " + small.size() + "\n");
        for (int i = 0; i < Math.min(15, small.size()); i++) sb.append(small.get(i)).append('\n');
        try (FileWriter fw = new FileWriter("build/node-text-assess.txt")) { fw.write(sb.toString()); }
    }
}
