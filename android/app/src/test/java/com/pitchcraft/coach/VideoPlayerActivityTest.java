package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Intent;
import android.net.Uri;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import org.json.JSONArray;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

/** Layout and state logic of the video screen. This is JVM only: it does not play a clip. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class VideoPlayerActivityTest {
    private static VideoPlayerActivity open(Uri uri) {
        Intent i = new Intent(androidx.test.core.app.ApplicationProvider.getApplicationContext(), VideoPlayerActivity.class);
        if (uri != null) i.setData(uri);
        VideoPlayerActivity a = Robolectric.buildActivity(VideoPlayerActivity.class, i).setup().get();
        ShadowLooper.idleMainLooper();
        return a;
    }

    private static void drag(View v, float x0, float y0, float x1, float y1) {
        long t = SystemClock.uptimeMillis();
        v.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x0, y0, 0));
        v.dispatchTouchEvent(MotionEvent.obtain(t, t + 10, MotionEvent.ACTION_MOVE, (x0 + x1) / 2, (y0 + y1) / 2, 0));
        v.dispatchTouchEvent(MotionEvent.obtain(t, t + 20, MotionEvent.ACTION_UP, x1, y1, 0));
    }

    @Test public void withoutClipOffersChooser() {
        VideoPlayerActivity a = open(null);
        boolean found = false;
        for (View v : HubSmokeSupport.all(HubSmokeSupport.content(a))) if ("Choose a video".contentEquals(v.getContentDescription() == null ? "" : v.getContentDescription())) found = true;
        assertTrue(found);
    }

    @Test public void pausedClipShowsToolsAndSavesDrawingAndMark() {
        Uri uri = Uri.parse("content://test/clip1");
        VideoPlayerActivity a = open(uri);
        View root = HubSmokeSupport.content(a);
        View tools = root.findViewWithTag(VideoPlayerActivity.TAG_ANALYSIS);
        View canvas = root.findViewWithTag(VideoPlayerActivity.TAG_CANVAS);
        assertEquals(View.VISIBLE, tools.getVisibility());
        canvas.layout(0, 0, 400, 300);
        drag(canvas, 40, 30, 300, 200);
        String id = VideoPlayerActivity.clipIdFor(uri);
        PitchCraftStore store = new PitchCraftStore(a);
        assertEquals(1, VideoAnalysisModel.strokesAt(store.getArray(VideoAnalysisModel.drawKey(id)), 0).length());
        root.findViewWithTag(VideoPlayerActivity.TAG_MARK).performClick();
        assertEquals(1, store.getArray(VideoAnalysisModel.marksKey(id)).length());
        root.findViewWithTag(VideoPlayerActivity.TAG_UNDO).performClick();
        assertEquals(0, VideoAnalysisModel.strokesAt(store.getArray(VideoAnalysisModel.drawKey(id)), 0).length());
    }

    @Test public void controlsMeetTouchTargetSize() {
        VideoPlayerActivity a = open(Uri.parse("content://test/clip2"));
        float d = a.getResources().getDisplayMetrics().density;
        for (String tag : new String[] {VideoPlayerActivity.TAG_PLAY, VideoPlayerActivity.TAG_MARK, VideoPlayerActivity.TAG_UNDO, VideoPlayerActivity.TAG_PREV, VideoPlayerActivity.TAG_NEXT}) {
            View v = HubSmokeSupport.content(a).findViewWithTag(tag);
            assertTrue(tag, v.getMinimumHeight() >= 48 * d - 1);
            assertTrue(tag + " has no spoken label", v.getContentDescription() != null && v.getContentDescription().length() > 0);
        }
    }

    @Test public void noteToolAsksForLabelAndSavesItAndUndoRemovesIt() {
        Uri uri = Uri.parse("content://test/clip-note");
        VideoPlayerActivity a = open(uri);
        View root = HubSmokeSupport.content(a);
        View canvas = root.findViewWithTag(VideoPlayerActivity.TAG_CANVAS);
        canvas.layout(0, 0, 400, 300);
        root.findViewWithTag("video.kind.note").performClick();
        drag(canvas, 100, 100, 100, 100);
        android.app.Dialog dlg = HubSmokeSupport.latestSheet();
        assertTrue(dlg != null && dlg.isShowing());
        ((android.widget.EditText) dlg.getWindow().getDecorView().findViewWithTag("video.note.input")).setText("Gap in midfield");
        HubSmokeSupport.tapSheet("Add");
        ShadowLooper.idleMainLooper();
        String id = VideoPlayerActivity.clipIdFor(uri);
        PitchCraftStore store = new PitchCraftStore(a);
        org.json.JSONArray st = VideoAnalysisModel.strokesAt(store.getArray(VideoAnalysisModel.drawKey(id)), 0);
        assertEquals(store.getArray(VideoAnalysisModel.drawKey(id)).toString(), 1, st.length());
        assertEquals("Gap in midfield", st.optJSONObject(0).optString("x"));
        root.findViewWithTag(VideoPlayerActivity.TAG_UNDO).performClick();
        assertEquals(0, VideoAnalysisModel.strokesAt(store.getArray(VideoAnalysisModel.drawKey(id)), 0).length());
    }

    @Test public void clockIsAtLeast14spAndIconControlsHaveSpokenLabels() {
        VideoPlayerActivity a = open(Uri.parse("content://test/clip-size"));
        View root = HubSmokeSupport.content(a);
        root.findViewWithTag(VideoPlayerActivity.TAG_MARK).performClick();
        ShadowLooper.idleMainLooper();
        float sp = a.getResources().getDisplayMetrics().scaledDensity;
        boolean clockChecked = false;
        for (View v : HubSmokeSupport.all(root)) {
            if (v instanceof android.widget.TextView) {
                CharSequence t = ((android.widget.TextView) v).getText();
                if (t.toString().matches("\\d+:\\d\\d / \\d+:\\d\\d")) {
                    clockChecked = true;
                    float size = ((android.widget.TextView) v).getTextSize() / sp;
                    assertTrue("\"" + t + "\" is " + size + "sp", size >= 13.9f);
                }
            }
            if (v instanceof SessionIcons.IconView) {
                assertTrue("icon without a spoken label: " + v.getTag(),
                        v.getContentDescription() != null && v.getContentDescription().length() > 0);
            }
        }
        assertTrue(clockChecked);
    }

    private static VideoPlayerActivity openWithSession(Uri uri, String date, String lesson) {
        Intent i = new Intent(androidx.test.core.app.ApplicationProvider.getApplicationContext(), VideoPlayerActivity.class);
        if (uri != null) i.setData(uri);
        if (date != null) i.putExtra(VideoPlayerActivity.EXTRA_SESSION_DATE, date);
        if (lesson != null) i.putExtra(VideoPlayerActivity.EXTRA_SESSION_LESSON, lesson);
        VideoPlayerActivity a = Robolectric.buildActivity(VideoPlayerActivity.class, i).setup().get();
        ShadowLooper.idleMainLooper();
        return a;
    }

    /** One connected experience: opened from a session, the player knows its
     *  previous step (today's session) and its next step (the decision). */
    @Test public void journeyLinksPresentWhenOpenedFromSession() {
        VideoPlayerActivity a = openWithSession(Uri.parse("content://test/clip-journey"), "2026-12-03", "f-26");
        boolean back = false, next = false;
        for (View v : HubSmokeSupport.all(HubSmokeSupport.content(a))) {
            CharSequence d = v.getContentDescription();
            if (d == null) continue;
            if ("Back to today's session".contentEquals(d)) back = true;
            if ("Onward to the decision in the lesson".contentEquals(d)) next = true;
        }
        assertTrue(back);
        assertTrue(next);
    }

    @Test public void noJourneyLinksWhenOpenedWithoutSession() {
        VideoPlayerActivity a = open(Uri.parse("content://test/clip-nojourney"));
        for (View v : HubSmokeSupport.all(HubSmokeSupport.content(a))) {
            CharSequence d = v.getContentDescription();
            assertTrue(d == null || (!"Back to today's session".contentEquals(d)
                    && !"Onward to the decision in the lesson".contentEquals(d)));
        }
    }

    @Test public void boardToggleChangesItsSpokenLabel() {
        VideoPlayerActivity a = open(Uri.parse("content://test/clip-board"));
        View root = HubSmokeSupport.content(a);
        View board = root.findViewWithTag(VideoPlayerActivity.TAG_BOARD);
        assertEquals("Show the chalk pitch", String.valueOf(board.getContentDescription()));
        board.performClick();
        assertEquals("Hide the chalk pitch", String.valueOf(board.getContentDescription()));
    }

    @Test public void marksAppearOnTheTimelineCount() {
        Uri uri = Uri.parse("content://test/clip-marks");
        VideoPlayerActivity a = open(uri);
        View root = HubSmokeSupport.content(a);
        root.findViewWithTag(VideoPlayerActivity.TAG_MARK).performClick();
        // FLAGGED test bug (not a redesign decision): two marks at one instant collapse into one by design
        // (VideoAnalysisModel.addMark:38, c1a4aecb; VideoAnalysisModelTest:17-20). Nothing plays under
        // Robolectric (and the step buttons wait for a prepared clip), so seek the player before the second mark.
        for (View v : HubSmokeSupport.all(root)) if (v instanceof android.widget.VideoView) ((android.widget.VideoView) v).seekTo(2000);
        root.findViewWithTag(VideoPlayerActivity.TAG_MARK).performClick();
        ShadowLooper.idleMainLooper();
        View count = root.findViewWithTag("video.marks.count");
        String shown = String.valueOf(((android.widget.TextView) count).getText());
        assertTrue(shown, shown.contains("2 logged moments"));
    }

    /* P2 clip window (6 Dec 2026): the player carries in/out, frame-step and speed controls, and
       it says plainly which clip it is on. Robolectric has no decoder here, so this pins the
       controls and their labels, not playback. */
    @Test public void clipControlsOfferInOutFrameStepsAndSpeed() {
        VideoPlayerActivity a = open(Uri.parse("content://test/clip1"));
        View root = HubSmokeSupport.content(a);
        java.util.Set<String> labels = new java.util.HashSet<>();
        for (View v : HubSmokeSupport.all(root)) {
            CharSequence cd = v.getContentDescription();
            if (cd != null) labels.add(cd.toString());
        }
        assertTrue(labels.contains("Set clip in point at this frame"));
        assertTrue(labels.contains("Set clip out point at this frame"));
        assertTrue(labels.contains("Step forward one frame"));
        assertTrue(labels.contains("Step back one frame"));
        assertTrue(labels.contains("Playback speed"));
        assertEquals("no clip means no invented clip range",
                "", ((android.widget.TextView) root.findViewWithTag(VideoPlayerActivity.TAG_CLIP_INFO)).getText().toString());
    }

    /* P1 clip playlist (9 Dec 2026): a match id turns the player's strip into the stored
       playlist, one chip per moment, spoken for a screen reader. Robolectric has no decoder,
       so this pins the strip and its labels, not playback. */
    @Test public void matchClipStripListsTheStoredPlaylistAndSpeaksEachChip() throws Exception {
        android.content.Context ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext();
        StatsBombStore sb = new StatsBombStore(new StoreKeyValue(new PitchCraftStore(ctx)));
        StatsBombStore.Match match = sb.match(StatsBombStore.SAMPLE_MATCH_ID);
        if (match == null) {
            String json;
            try (java.io.InputStream in = ctx.getAssets().open(StatsBombStore.SAMPLE_ASSET)) {
                java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                json = out.toString("UTF-8");
            }
            match = sb.save(json);
        }
        assertNotNull(match);

        Intent i = new Intent(ctx, VideoPlayerActivity.class);
        i.setData(Uri.parse("content://test/clip7"));
        i.putExtra(VideoPlayerActivity.EXTRA_MATCH_ID, match.id);
        VideoPlayerActivity a = Robolectric.buildActivity(VideoPlayerActivity.class, i).setup().get();
        ShadowLooper.idleMainLooper();

        View root = HubSmokeSupport.content(a);
        int chips = 0;
        java.util.List<String> spoken = new java.util.ArrayList<>();
        for (View v : HubSmokeSupport.all(root)) {
            if (VideoPlayerActivity.TAG_CLIP_ITEM.equals(v.getTag())) {
                chips++;
                assertNotNull("every chip is spoken", v.getContentDescription());
                spoken.add(v.getContentDescription().toString());
            }
        }
        assertTrue("the stored playlist renders as chips", chips > 0);
        for (String s : spoken) assertTrue(s, s.startsWith("Clip: "));
        assertEquals("the same moments the playlist holds", clipsFor(a, match.id).size(), chips);
    }

    private static java.util.List<ClipPlaylist.Clip> clipsFor(VideoPlayerActivity a, long matchId) {
        return a.clipsForMatch(matchId);
    }
}
