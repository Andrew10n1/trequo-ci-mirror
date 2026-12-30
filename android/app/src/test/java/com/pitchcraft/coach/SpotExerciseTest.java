package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.test.core.app.ApplicationProvider;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.util.ArrayList;
import java.util.List;

/** "Find it on the pitch": geometry, hit rule, validation, the tap flow on the stage and the card under it. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SpotExerciseTest {

    private static final int W = 1000, H = 600;

    private static JSONObject lessons() throws Exception {
        return new JSONObject(new String(java.nio.file.Files.readAllBytes(
                new java.io.File("src/main/assets/curriculum.json").toPath()), "UTF-8")).getJSONObject("lessons");
    }

    private static AnimatedSceneView sized(JSONObject scene) {
        Context c = ApplicationProvider.getApplicationContext();
        AnimatedSceneView v = new AnimatedSceneView(c);
        v.setScene(scene);
        v.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, W, H);
        return v;
    }

    private static float[] toView(AnimatedSceneView v, JSONObject scene, float x, float y) {
        JSONObject z = scene.optJSONObject("anim").optJSONObject("zoom");
        float[] zoom = z == null ? null : new float[]{(float) z.optDouble("x"), (float) z.optDouble("y"), (float) z.optDouble("w"), (float) z.optDouble("h")};
        float[] f = AnimatedSceneView.sceneFrame(v.getWidth(), v.getHeight(), zoom);
        return new float[]{f[0] + x * f[2], f[1] + y * f[2]};
    }

    @Test public void sceneFrameFitsThePitchAndCentresTheZoomWindow() {
        float[] full = AnimatedSceneView.sceneFrame(W, H, null);
        float[] fit = TacticalPitch.fit(0, 0, W, H);
        assertEquals(fit[0], full[0], 0.01f);
        assertEquals(fit[2] / 100f, full[2], 0.0001f);
        assertEquals("frame centred vertically in the pitch", fit[1] + fit[3] / 2f, full[1] + 30f * full[2], 0.01f);
        float[] z = AnimatedSceneView.sceneFrame(W, H, new float[]{10, 20, 50, 30});
        assertEquals(W / 2f, z[0] + 35f * z[2], 0.01f);
        assertEquals(H / 2f, z[1] + 35f * z[2], 0.01f);
        assertEquals(20f, z[2], 0.01f);
    }

    @Test public void hitRuleCountsTheRadiusAndAFingerSizedTapUnlessAnotherPlayerIsNearer() {
        float[][] target = {{50, 30}};
        assertTrue(AnimatedSceneView.spotHit(53, 30, target, 4, 0, new float[0][]));
        assertFalse(AnimatedSceneView.spotHit(56, 30, target, 4, 0, new float[0][]));
        assertTrue("finger tap, nobody nearer", AnimatedSceneView.spotHit(56, 30, target, 4, 7, new float[0][]));
        assertFalse("finger tap, but another player is nearer the tap", AnimatedSceneView.spotHit(56, 30, target, 4, 7, new float[][]{{58, 30}}));
        assertTrue("any of several targets", AnimatedSceneView.spotHit(80, 10, new float[][]{{50, 30}, {80, 11}}, 3, 0, new float[0][]));
    }

    @Test public void invalidSpotsAreIgnored() throws Exception {
        JSONObject ok = new JSONObject("{\"ask\":\"Wo?\",\"why\":\"Darum.\",\"t\":1,\"r\":5,\"targets\":[[50,30]]}");
        assertNotNull(AnimatedSceneView.Spot.from(ok));
        assertNull(AnimatedSceneView.Spot.from(null));
        assertNull(AnimatedSceneView.Spot.from(new JSONObject(ok.toString()).put("ask", " ")));
        assertNull(AnimatedSceneView.Spot.from(new JSONObject(ok.toString()).put("r", 0)));
        assertNull(AnimatedSceneView.Spot.from(new JSONObject(ok.toString()).put("t", 2)));
        assertNull(AnimatedSceneView.Spot.from(new JSONObject(ok.toString()).put("targets", new JSONArray())));
        assertNull(AnimatedSceneView.Spot.from(new JSONObject(ok.toString()).put("targets", new JSONArray("[[500,30]]"))));
        assertNull(AnimatedSceneView.Spot.from(new JSONObject(ok.toString()).put("targets", new JSONArray("[[1,1],[2,2],[3,3],[4,4],[5,5]]"))));
    }

    @Test public void everyAuthoredSpotLoadsAndItsTargetsAnswerIt() throws Exception {
        JSONObject lessons = lessons();
        int count = 0;
        for (java.util.Iterator<String> it = lessons.keys(); it.hasNext(); ) {
            String id = it.next();
            JSONArray scenes = lessons.getJSONObject(id).getJSONArray("scenes");
            for (int i = 0; i < scenes.length(); i++) {
                JSONObject scene = scenes.getJSONObject(i);
                if (!scene.has("spot")) continue;
                count++;
                AnimatedSceneView v = sized(scene);
                AnimatedSceneView.Spot spot = v.spot();
                assertNotNull(id + "[" + i + "] spot does not load", spot);
                JSONArray first = scene.getJSONObject("spot").getJSONArray("targets").getJSONArray(0);
                v.startSpot(null);
                assertEquals(id + "[" + i + "] shows the question frame", spot.t, v.getProgress(), 0.001f);
                float[] p = toView(v, scene, (float) first.getDouble(0), (float) first.getDouble(1));
                assertTrue(id + "[" + i + "] target inside the stage", p[0] >= 0 && p[0] <= W && p[1] >= 0 && p[1] <= H);
                v.answerSpotTap(p[0], p[1]);
                assertEquals(id + "[" + i + "] tapping the target answers it", AnimatedSceneView.SPOT_SOLVED, v.spotState());
            }
        }
        assertEquals(49, count);
    }

    @Test public void twoMissesRevealTheAnswerAndTapsThenNoLongerScore() throws Exception {
        JSONObject scene = lessons().getJSONObject("f-14").getJSONArray("scenes").getJSONObject(0);
        AnimatedSceneView v = sized(scene);
        List<Integer> states = new ArrayList<>();
        v.startSpot(states::add);
        float[] far = toView(v, scene, 10, 55);
        v.answerSpotTap(far[0], far[1]);
        assertEquals(AnimatedSceneView.SPOT_MISSED, v.spotState());
        v.answerSpotTap(far[0], far[1]);
        assertEquals(AnimatedSceneView.SPOT_REVEALED, v.spotState());
        float[] t = toView(v, scene, 64, 33);
        v.answerSpotTap(t[0], t[1]);
        assertEquals("answered: further taps are ignored", AnimatedSceneView.SPOT_REVEALED, v.spotState());
        assertEquals(java.util.Arrays.asList(AnimatedSceneView.SPOT_ASKING, AnimatedSceneView.SPOT_MISSED, AnimatedSceneView.SPOT_REVEALED), states);
        v.onDetachedFromWindow();
    }

    @Test public void aSceneWithoutASpotHasNoExerciseAndTapsStillControlPlayback() throws Exception {
        JSONObject scene = lessons().getJSONObject("p-57").getJSONArray("scenes").getJSONObject(0);
        AnimatedSceneView v = sized(scene);
        assertNull(v.spot());
        v.startSpot(null);
        assertEquals(AnimatedSceneView.SPOT_IDLE, v.spotState());
        v.onDetachedFromWindow();
    }

    private static void all(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) all(g.getChildAt(i), out); }
    }

    private static View tagged(View root, String tag) {
        List<View> l = new ArrayList<>();
        all(root, l);
        for (View v : l) if (tag.equals(v.getTag())) return v;
        return null;
    }

    @Test public void theLessonShowsTheCardAndShowMeRevealsTheAnswer() {
        MainActivity a = HubSmokeSupport.boot();
        Settings.Global.putFloat(a.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
        a.learn.openLesson("f-14");
        ShadowLooper.idleMainLooper();
        assertNotNull("find-it card under the stage", tagged(a.body, ScenePlayerView.TAG_SPOT));
        assertEquals("Wer sichert den Druck ab?", ((TextView) tagged(a.body, "scene.spot.ask")).getText().toString());
        assertEquals(View.GONE, tagged(a.body, "scene.spot.why").getVisibility());
        tagged(a.body, "scene.spot.reveal").performClick();
        assertEquals(View.VISIBLE, tagged(a.body, "scene.spot.why").getVisibility());
        assertEquals(View.GONE, tagged(a.body, "scene.spot.reveal").getVisibility());
        assertTrue(((TextView) tagged(a.body, "scene.spot.start")).getText().toString().contains("Watch it happen"));
    }

    @Test public void lessonsWithoutSpotsShowNoCard() {
        MainActivity a = HubSmokeSupport.boot();
        a.learn.openLesson("l4-28");
        ShadowLooper.idleMainLooper();
        assertNull(tagged(a.body, ScenePlayerView.TAG_SPOT));
    }

    // ---- drag mode: the learner drags the named player to the answer ----

    private static JSONObject dragScene() throws Exception {
        return lessons().getJSONObject("b-04").getJSONArray("scenes").getJSONObject(0); // keeper starts at (2,30), answer (4,35)
    }

    private static void touch(AnimatedSceneView v, int action, float x, float y, long t) {
        v.dispatchTouchEvent(android.view.MotionEvent.obtain(t, t, action, x, y, 0));
    }

    private static void drag(AnimatedSceneView v, float[] from, float[] to) {
        touch(v, android.view.MotionEvent.ACTION_DOWN, from[0], from[1], 0);
        touch(v, android.view.MotionEvent.ACTION_MOVE, (from[0] + to[0]) / 2, (from[1] + to[1]) / 2, 20);
        touch(v, android.view.MotionEvent.ACTION_MOVE, to[0], to[1], 40);
        touch(v, android.view.MotionEvent.ACTION_UP, to[0], to[1], 60);
    }

    @Test public void dropOnTheAnswerSolvesADragExercise() throws Exception {
        JSONObject scene = dragScene();
        AnimatedSceneView v = sized(scene);
        assertTrue(v.spot().isDrag());
        assertEquals("us1", v.spot().move);
        v.startSpot(null);
        drag(v, toView(v, scene, 2, 30), toView(v, scene, 4, 35));
        assertEquals(AnimatedSceneView.SPOT_SOLVED, v.spotState());
        v.onDetachedFromWindow();
    }

    @Test public void twoWrongDropsRevealTheAnswerOfADragExercise() throws Exception {
        JSONObject scene = dragScene();
        AnimatedSceneView v = sized(scene);
        v.startSpot(null);
        drag(v, toView(v, scene, 2, 30), toView(v, scene, 30, 55));
        assertEquals(AnimatedSceneView.SPOT_MISSED, v.spotState());
        drag(v, toView(v, scene, 2, 30), toView(v, scene, 30, 55));
        assertEquals(AnimatedSceneView.SPOT_REVEALED, v.spotState());
        v.onDetachedFromWindow();
    }

    @Test public void touchingDownAwayFromThePlayerStartsNoDrag() throws Exception {
        JSONObject scene = dragScene();
        AnimatedSceneView v = sized(scene);
        v.startSpot(null);
        drag(v, toView(v, scene, 30, 55), toView(v, scene, 4, 35)); // grabs empty pitch, drops on the answer
        assertEquals("no drag, no answer", AnimatedSceneView.SPOT_ASKING, v.spotState());
        v.onDetachedFromWindow();
    }

    @Test public void aTouchOnThePlayerThatNeverMovesIsNotAnAnswer() throws Exception {
        JSONObject scene = dragScene();
        AnimatedSceneView v = sized(scene);
        v.startSpot(null);
        float[] p = toView(v, scene, 2, 30);
        touch(v, android.view.MotionEvent.ACTION_DOWN, p[0], p[1], 0);
        touch(v, android.view.MotionEvent.ACTION_UP, p[0], p[1], 50);
        assertEquals("no tries spent", AnimatedSceneView.SPOT_ASKING, v.spotState());
        v.onDetachedFromWindow();
    }

    @Test public void aDragExerciseNamingAnUnknownPlayerIsRejected() throws Exception {
        JSONObject scene = new JSONObject(dragScene().toString());
        scene.getJSONObject("spot").put("move", "us99");
        assertNull(sized(scene).spot());
        scene.getJSONObject("spot").put("move", "");
        assertNull(sized(scene).spot());
    }

    @Test public void theCardSaysDragForADragExercise() {
        MainActivity a = HubSmokeSupport.boot();
        Settings.Global.putFloat(a.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
        a.learn.openLesson("b-04");
        ShadowLooper.idleMainLooper();
        assertTrue(((TextView) tagged(a.body, "scene.spot.start")).getText().toString().contains("Drag"));
    }
}
