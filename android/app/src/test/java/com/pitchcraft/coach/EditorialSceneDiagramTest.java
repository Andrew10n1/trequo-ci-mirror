package com.pitchcraft.coach;

import static org.junit.Assert.*;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.view.View;
import androidx.test.core.app.ApplicationProvider;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class EditorialSceneDiagramTest {
    private static final String SAMPLE =
            "{\"anim\":{\"duration\":5,\"entities\":["
            + "{\"type\":\"cone\",\"path\":[[28,20]]},"
            + "{\"type\":\"cone\",\"path\":[[28,44]]},"
            + "{\"type\":\"cone\",\"path\":[[72,20]]},"
            + "{\"type\":\"cone\",\"path\":[[72,44]]},"
            + "{\"id\":\"g4usqoe\",\"type\":\"player\",\"num\":4,\"team\":\"us\",\"path\":[[36,32],[36,32]]},"
            + "{\"id\":\"g6uscpw\",\"type\":\"player\",\"num\":6,\"team\":\"us\",\"path\":[[46,26],[46,26]]},"
            + "{\"id\":\"g8us75e\",\"type\":\"player\",\"num\":8,\"team\":\"us\",\"path\":[[46,38],[46,38]]},"
            + "{\"id\":\"m10us0tt\",\"type\":\"player\",\"num\":10,\"team\":\"us\",\"path\":[[56,32],[56,32],[56,32]]},"
            + "{\"id\":\"g2uspwh\",\"type\":\"player\",\"num\":2,\"team\":\"us\",\"path\":[[20,32],[20,32]]},"
            + "{\"id\":\"g5themj64\",\"type\":\"player\",\"num\":5,\"team\":\"them\",\"path\":[[42,36],[42,36]]},"
            + "{\"id\":\"g7them9g9\",\"type\":\"player\",\"num\":7,\"team\":\"them\",\"path\":[[52,28],[52,28]]},"
            + "{\"id\":\"bb2f7\",\"type\":\"ball\",\"path\":[[36,32],[22,31],[30,27],[55,32]]}"
            + "]}}";

    /** A real authored scene from the shipped curriculum. No fallback: if the lesson or its animation is missing, the test fails. */
    private static JSONObject sampleScene() throws Exception {
        // l4-33 scene 3: the removed l4-28 scene 0 was landscape (28x22 view); every l4-27 scene is portrait or square, and the pitch-aspect checks need landscape.
        JSONObject lesson = new CurriculumRepository(ApplicationProvider.getApplicationContext()).lesson("l4-33");
        assertNotNull("lesson l4-33 missing from curriculum", lesson);
        JSONObject scene = lesson.getJSONArray("scenes").getJSONObject(3);
        assertTrue("scene 3 has animated entities", scene.getJSONObject("anim").getJSONArray("entities").length() > 0);
        return new JSONObject(scene.toString());
    }

    @Test public void everyShippedSceneDrawsWithoutThrowing() throws Exception {
        JSONArray tracks = new CurriculumRepository(ApplicationProvider.getApplicationContext()).tracks();
        int drawn = 0;
        for (int t = 0; t < tracks.length(); t++) {
            JSONArray lessons = tracks.getJSONObject(t).getJSONArray("lessons");
            for (int l = 0; l < lessons.length(); l++) {
                JSONObject lesson = new CurriculumRepository(ApplicationProvider.getApplicationContext()).lesson(lessons.getJSONObject(l).getString("id"));
                JSONArray scenes = lesson == null ? null : lesson.optJSONArray("scenes");
                for (int i = 0; scenes != null && i < scenes.length(); i++) {
                    JSONObject sc = scenes.getJSONObject(i);
                    if (sc.optJSONObject("anim") == null) continue;
                    EditorialSceneDiagram v = view(sc);
                    v.measure(View.MeasureSpec.makeMeasureSpec(420, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
                    v.layout(0, 0, v.getMeasuredWidth(), v.getMeasuredHeight());
                    v.draw(new Canvas(Bitmap.createBitmap(Math.max(1, v.getMeasuredWidth()), Math.max(1, v.getMeasuredHeight()), Bitmap.Config.ARGB_8888)));
                    drawn++;
                }
            }
        }
        assertTrue("drew many real scenes: " + drawn, drawn > 500);
    }

    private static EditorialSceneDiagram view(JSONObject scene) {
        EditorialSceneDiagram v = new EditorialSceneDiagram(ApplicationProvider.getApplicationContext());
        v.setScene(scene);
        return v;
    }

    private static boolean nearIvory(int c) {
        return Math.abs(Color.red(c) - 0xF4) <= 16
                && Math.abs(Color.green(c) - 0xEF) <= 16
                && Math.abs(Color.blue(c) - 0xE3) <= 16;
    }

    @Test public void emptyAndNullScenesDrawWithoutThrowing() {
        for (JSONObject scene : new JSONObject[]{new JSONObject(), null}) {
            EditorialSceneDiagram v = view(scene);
            v.measure(View.MeasureSpec.makeMeasureSpec(1050, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(680, View.MeasureSpec.EXACTLY));
            v.layout(0, 0, 1050, 680);
            Bitmap bitmap = Bitmap.createBitmap(1050, 680, Bitmap.Config.ARGB_8888);
            v.draw(new Canvas(bitmap));
            assertEquals(1050, bitmap.getWidth());
        }
    }

}
