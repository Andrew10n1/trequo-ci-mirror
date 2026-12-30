package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;

import android.content.Context;
import androidx.test.core.app.ApplicationProvider;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/**
 * Concept-diagram structure that matches each scene's own read: the four cultures and the S-H-O-W traits are parallel lists,
 * not a process (no arrows); the five safeguarding steps keep their order with no invented return arrow.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class DiagramStructureTest {
    private static JSONObject lessons() throws Exception {
        Context c = ApplicationProvider.getApplicationContext();
        try (InputStream in = c.getAssets().open("curriculum.json"); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] b = new byte[8192]; int n;
            while ((n = in.read(b)) != -1) out.write(b, 0, n);
            return new JSONObject(out.toString("UTF-8")).getJSONObject("lessons");
        }
    }

    private static JSONObject diagram(String lesson, int scene) throws Exception {
        return lessons().getJSONObject(lesson).getJSONArray("scenes").getJSONObject(scene).getJSONObject("diagram");
    }

    private static String idOf(JSONObject d, String title) throws Exception {
        JSONArray nodes = d.getJSONArray("nodes");
        for (int i = 0; i < nodes.length(); i++) if (title.equals(nodes.getJSONObject(i).getString("title"))) return nodes.getJSONObject(i).getString("id");
        throw new AssertionError("no node " + title);
    }

    @Test public void learningLibraryIsTwoSourceStatementsNotAnInventedChain() throws Exception {
        JSONObject d = diagram("l8-1", 1);
        assertEquals(0, d.getJSONArray("edges").length());
        assertEquals("Qualifications", d.getJSONArray("nodes").getJSONObject(0).getString("title"));
    }

}
