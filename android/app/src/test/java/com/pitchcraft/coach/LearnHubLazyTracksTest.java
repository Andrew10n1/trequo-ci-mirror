package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.os.Looper;
import android.view.View;
import android.widget.EditText;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.Shadows;
import org.robolectric.shadows.ShadowLooper;

/**
 * Lane 5 deepening 3: the track library inflates lazily (2026-12-03). renderLearn used
 * to build all eight tracks' details — purpose, structure, resources, outcomes, sources,
 * formats and every lesson row — on every render, even with every track collapsed.
 * Now only the expanded track is built at render; the rest build on first open or
 * first search match, and search/expand/collapse behave exactly as before.
 * Robolectric/JVM only, no device. Written, not run: no Java/Android toolchain here.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w360dp-h800dp-xxhdpi")
public class LearnHubLazyTracksTest {

    private static MainActivity openLearn(String expandedTrackId) throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        a.expandedTrackId = expandedTrackId == null ? "" : expandedTrackId;
        Method show = MainActivity.class.getDeclaredMethod("showPage", String.class);
        show.setAccessible(true);
        show.invoke(a, "learn");
        ShadowLooper.idleMainLooper();
        return a;
    }

    /** Test updated to the redesign: lesson rows are LearnJourneyView stops since 19fec325
     * (LearnHub.java:649 addTrackLessonRow -> LearnJourneyView.addStop, tagged TAG_STOP); the redesign
     * made the same lookup change in its own LearnTrackArtTest (ff540fcb, LearnTrackArtTest.java:74).
     * The redesign also draws the current track's journey at the top of Learn with the same stops
     * (19fec325 LearnHub.java:525 addJourneyStops), outside the library. This test is about the
     * library's lazy track details, so only stops inside a "track-details" view count as its rows. */
    private static List<View> rows(MainActivity a) {
        List<View> out = new ArrayList<>();
        for (View v : HubSmokeSupport.all(a.body)) {
            if (LearnJourneyView.TAG_STOP.equals(v.getTag()) && insideTrackDetails(v)) out.add(v);
        }
        return out;
    }

    private static boolean insideTrackDetails(View v) {
        for (View c = v; c != null; c = c.getParent() instanceof View ? (View) c.getParent() : null) {
            if ("track-details".equals(c.getTag())) return true;
        }
        return false;
    }

    private static boolean shown(View v) {
        for (View c = v; c != null; c = c.getParent() instanceof View ? (View) c.getParent() : null) {
            if (c.getVisibility() != View.VISIBLE) return false;
        }
        return true;
    }

    private static int shownRows(MainActivity a) {
        int n = 0;
        for (View r : rows(a)) if (shown(r)) n++;
        return n;
    }

    /** Rows belonging to one track: their ancestor details view carries the track id. */
    private static int rowsForTrack(MainActivity a, String trackId) {
        int n = 0;
        for (View r : rows(a)) {
            for (View c = r; c != null; c = c.getParent() instanceof View ? (View) c.getParent() : null) {
                if (trackId.equals(String.valueOf(c.getContentDescription()))
                        && "track-details".equals(c.getTag())) {
                    n++;
                    break;
                }
            }
        }
        return n;
    }

    private static View headingFor(MainActivity a, JSONObject track) {
        String prefix = "Track " + track.optInt("num") + ", ";
        for (View v : HubSmokeSupport.all(a.body)) {
            CharSequence d = v.getContentDescription();
            if (v.isClickable() && d != null && d.toString().startsWith(prefix)) return v;
        }
        return null;
    }

    private static int headingCount(MainActivity a) {
        int n = 0;
        for (View v : HubSmokeSupport.all(a.body)) {
            CharSequence d = v.getContentDescription();
            if (v.isClickable() && d != null && d.toString().startsWith("Track ")) n++;
        }
        return n;
    }

    /** The Learn search filter is debounced 250 ms; run the posted sweep after a setText. */
    private static void flushSearchDebounce() {
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(250));
    }

    private static void showLibrary(MainActivity a) {
        for (View v : HubSmokeSupport.all(a.body)) {
            if ("learn.library-toggle".equals(v.getTag())) {
                v.performClick();
                ShadowLooper.idleMainLooper();
                return;
            }
        }
    }

    /** A lesson name from the given track that no other track's searchable text contains. */
    private static String uniqueLessonName(MainActivity a, int trackIndex) throws Exception {
        JSONArray tracks = a.curriculum.tracks();
        JSONObject track = tracks.optJSONObject(trackIndex);
        JSONArray items = track.optJSONArray("lessons");
        for (int j = 0; j < items.length(); j++) {
            String name = items.optJSONObject(j).optString("name");
            if (name.isEmpty()) continue;
            String needle = name.toLowerCase(Locale.ROOT);
            boolean unique = true;
            for (int i = 0; i < tracks.length(); i++) {
                if (i == trackIndex) continue;
                JSONObject other = tracks.optJSONObject(i);
                StringBuilder hay = new StringBuilder(other.optString("name")).append(' ')
                        .append(other.optString("purpose")).append(' ').append(other.optString("phase"));
                JSONArray otherItems = other.optJSONArray("lessons");
                if (otherItems != null) for (int k = 0; k < otherItems.length(); k++) {
                    hay.append(' ').append(otherItems.optJSONObject(k).optString("name"));
                }
                if (hay.toString().toLowerCase(Locale.ROOT).contains(needle)) {
                    unique = false;
                    break;
                }
            }
            if (unique) return name;
        }
        throw new AssertionError("no lesson name unique to track " + trackIndex);
    }

    @Test
    public void collapsedLearnBuildsNoLessonRows() throws Exception {
        MainActivity a = openLearn("");
        assertEquals("every track heading is still built on every render",
                a.curriculum.tracks().length(), headingCount(a));
        assertEquals("no lesson row is built while every track is collapsed",
                0, rows(a).size());
        assertEquals(0, shownRows(a));
    }

    @Test
    public void tappingHeadingBuildsOnlyThatTrack() throws Exception {
        MainActivity a = openLearn("");
        JSONObject track0 = a.curriculum.tracks().optJSONObject(0);
        JSONObject track1 = a.curriculum.tracks().optJSONObject(1);
        assertEquals(0, rows(a).size());
        View heading = headingFor(a, track0);
        assertTrue("track heading must exist and be tappable", heading != null);
        heading.performClick();
        ShadowLooper.idleMainLooper();
        assertTrue("tapping the heading must build that track's rows",
                rowsForTrack(a, track0.optString("id")) >= 2);
        assertEquals("the other tracks stay unbuilt",
                0, rowsForTrack(a, track1.optString("id")));
    }

    @Test
    public void expandedTrackBuildsAtRender() throws Exception {
        MainActivity a = openLearn("");
        JSONObject track0 = a.curriculum.tracks().optJSONObject(0);
        JSONObject track1 = a.curriculum.tracks().optJSONObject(1);
        MainActivity b = openLearn(track0.optString("id"));
        assertTrue("the expanded track is built at render, without a tap",
                rowsForTrack(b, track0.optString("id")) >= 2);
        assertEquals("the other tracks stay unbuilt",
                0, rowsForTrack(b, track1.optString("id")));
        assertEquals(rowsForTrack(b, track0.optString("id")), shownRows(b));
    }

    @Test
    public void searchBuildsOnlyTheMatchingTrack() throws Exception {
        MainActivity a = openLearn("");
        JSONObject track1 = a.curriculum.tracks().optJSONObject(1);
        JSONObject track0 = a.curriculum.tracks().optJSONObject(0);
        showLibrary(a);
        EditText search = HubSmokeSupport.editWithHint(a.body, "Search tracks");
        assertTrue("the search box must exist", search != null);
        search.setText(uniqueLessonName(a, 1));
        flushSearchDebounce();
        assertTrue("searching a lesson must build its track's rows",
                rowsForTrack(a, track1.optString("id")) >= 1);
        assertEquals("the other tracks stay unbuilt",
                0, rowsForTrack(a, track0.optString("id")));
        View empty = null;
        for (View v : HubSmokeSupport.all(a.body)) if ("empty-state".equals(v.getTag())) empty = v;
        assertTrue("a match hides the empty state", empty != null && empty.getVisibility() == View.GONE);
    }

    @Test
    public void searchWithNoMatchShowsEmptyStateAndBuildsNothing() throws Exception {
        MainActivity a = openLearn("");
        showLibrary(a);
        EditText search = HubSmokeSupport.editWithHint(a.body, "Search tracks");
        assertTrue(search != null);
        search.setText("zzz-no-such-lesson");
        flushSearchDebounce();
        assertEquals(0, rows(a).size());
        View empty = null;
        for (View v : HubSmokeSupport.all(a.body)) if ("empty-state".equals(v.getTag())) empty = v;
        assertTrue("no match shows the empty state", empty != null && empty.getVisibility() == View.VISIBLE);
    }

    @Test
    public void clearingSearchCollapsesBackToNoShownRows() throws Exception {
        MainActivity a = openLearn("");
        JSONObject track1 = a.curriculum.tracks().optJSONObject(1);
        showLibrary(a);
        EditText search = HubSmokeSupport.editWithHint(a.body, "Search tracks");
        assertTrue(search != null);
        search.setText(uniqueLessonName(a, 1));
        flushSearchDebounce();
        assertTrue(rowsForTrack(a, track1.optString("id")) >= 1);
        search.setText("");
        flushSearchDebounce();
        assertEquals("clearing the search collapses every track again",
                0, shownRows(a));
    }
}
