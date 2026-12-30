package com.pitchcraft.coach;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * Renders of the pitch-true freeze/timeline mechanics (owner
 * 2026-12-27) through the real bind path (catalog + adapter +
 * LessonSurfaceView) at 411dp and 320dp: frozen frame with dashed
 * options, reveal ghosts, timeline phase pitch mid-scrub.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h800dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class FreezeTimelineRendersTest {

    private JSONObject lessons() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        try (InputStream in = context.getAssets().open("curriculum.json")) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return new JSONObject(
                    out.toString(StandardCharsets.UTF_8.name()))
                    .getJSONObject("lessons");
        }
    }

    private LessonSurfaceView surface(String lessonId) throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        JSONObject lesson = lessons().getJSONObject(lessonId);
        LessonVisual visual = LessonVisualCatalog.byId(lessonId);
        assertNotNull(lessonId + " visual", visual);
        LessonSceneAdapter.Bound bound = LessonSceneAdapter.bind(
                visual, lesson, null, "EN", false,
                LessonSceneAdapter.CommitPolicy.NEUTRAL);
        assertNotNull(lessonId + " bound", bound);
        return new LessonSurfaceView(context, bound.visual, bound.scene,
                bound.revealProvider, LessonVisual.Locale.EN, true);
    }

    private void shoot(View view, int widthDp, String name) throws Exception {
        view.measure(View.MeasureSpec.makeMeasureSpec(widthDp,
                        View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        view.layout(0, 0, widthDp, view.getMeasuredHeight());
        assertTrue(name + " height", view.getMeasuredHeight() > 200);
        Bitmap bitmap = Bitmap.createBitmap(widthDp,
                Math.min(view.getMeasuredHeight(), 1600),
                Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawColor(TrequoTheme.BG);
        view.draw(canvas);
        File dir = new File("build/shots");
        assertTrue(dir.isDirectory() || dir.mkdirs());
        try (FileOutputStream out = new FileOutputStream(
                new File(dir, name + ".png"))) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }

    @Test
    public void freezeAndTimelineRenders411() throws Exception {
        shoot(surface("l6-16"), 411, "freeze-l6-16-411");
        LessonSurfaceView reveal = surface("l6-16");
        reveal.tierView().setRevealed(true);
        reveal.tierView().setFraction(0.7f);
        shoot(reveal, 411, "freeze-l6-16-reveal-411");
        LessonSurfaceView timeline = surface("l7-1");
        timeline.tierView().setFraction(0.5f);
        shoot(timeline, 411, "timeline-l7-1-411");
        LessonSurfaceView authored = surface("p-30");
        authored.tierView().setFraction(0.35f);
        shoot(authored, 411, "timeline-p-30-411");
    }

    @Test
    @Config(qualifiers = "w320dp-h800dp-mdpi")
    public void freezeAndTimelineRenders320() throws Exception {
        shoot(surface("l6-50"), 320, "freeze-l6-50-320");
        LessonSurfaceView timeline = surface("l7-1");
        timeline.tierView().setFraction(0.5f);
        shoot(timeline, 320, "timeline-l7-1-320");
    }
}
