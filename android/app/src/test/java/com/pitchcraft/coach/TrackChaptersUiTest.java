package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.view.View;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Track screen: chapter headers, one chapter open at first, tap to open another, one format line, flat tracks keep the plain list. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrackChaptersUiTest {
    private static MainActivity learnWith(String trackId) {
        MainActivity a = HubSmokeSupport.boot();
        a.expandedTrackId = trackId;
        HubSmokeSupport.tapNav(a, "Learn");
        return a;
    }

    /** Visible, including every ancestor (a collapsed track hides its chapters). */
    private static boolean shown(View v) {
        for (android.view.ViewParent p = v.getParent(); v != null; v = p instanceof View ? (View) p : null, p = v == null ? null : v.getParent())
            if (v.getVisibility() != View.VISIBLE) return false;
        return true;
    }

    private static int openGroups(MainActivity a) {
        int n = 0;
        for (View v : HubSmokeSupport.all(a.body)) if ("chapter-lessons".equals(v.getTag()) && shown(v)) n++;
        return n;
    }

    private static int headers(MainActivity a) {
        int n = 0;
        for (View v : HubSmokeSupport.all(a.body)) if ("chapter-header".equals(v.getTag()) && shown(v)) n++;
        return n;
    }

    @Test public void chapteredTrackShowsHeadersAndOneOpenChapter() {
        MainActivity a = learnWith("t12");
        assertEquals(8, headers(a));
        assertEquals(1, openGroups(a));
        assertTrue(HubSmokeSupport.hasText(a.body, "Every lesson has a scene diagram, story mode, a quiz, a practical task and a critique."));
        View closed = null;
        for (View v : HubSmokeSupport.all(a.body)) if ("chapter-header".equals(v.getTag()) && shown(v) && HubSmokeSupport.desc(v).contains("Tap to expand")) { closed = v; break; }
        HubSmokeSupport.tap(closed);
        assertEquals(2, openGroups(a));
    }

    @Test public void flatTrackKeepsThePlainLessonList() {
        MainActivity a = learnWith("t9");
        assertEquals(0, headers(a));
        assertTrue(HubSmokeSupport.hasText(a.body, "Was ein Trainer wirklich tut"));
    }

    /** The row inside the track's details (the redesign also draws the current track's journey at the
     * top of Learn with the same stops, 19fec325 LearnHub.java:525). */
    private static View rowFor(MainActivity a, String namePrefix) {
        for (View v : HubSmokeSupport.all(a.body)) {
            if (!v.isClickable() || !HubSmokeSupport.desc(v).startsWith(namePrefix)) continue;
            for (View c = v; c != null; c = c.getParent() instanceof View ? (View) c.getParent() : null)
                if ("track-details".equals(String.valueOf(c.getTag()))) return v;
        }
        return null;
    }

    @Test public void lockedLessonNamesItsPrerequisiteAndJumpsToItsChapter() throws Exception {
        MainActivity a = learnWith("t12");
        org.json.JSONArray lessons = null;
        for (int i = 0; i < a.curriculum.tracks().length(); i++) if ("t12".equals(a.curriculum.tracks().getJSONObject(i).getString("id"))) lessons = a.curriculum.tracks().getJSONObject(i).getJSONArray("lessons");
        // A chapter-2 lesson (index 20-39) whose first listed prerequisite lives in chapter 1 (index 0-19).
        int lockedIdx = -1, prereqIdx = -1;
        for (int i = 20; i < 40 && lockedIdx < 0; i++) {
            java.util.List<String> pr = LessonGate.prerequisitesOf(lessons.getJSONObject(i));
            if (pr == null || pr.isEmpty()) continue;
            for (int k = 0; k < 20; k++) if (pr.get(0).equals(lessons.getJSONObject(k).getString("id"))) { lockedIdx = i; prereqIdx = k; }
        }
        assertTrue("fixture lesson found", lockedIdx >= 0);
        String lockedName = lessons.getJSONObject(lockedIdx).getString("name");
        String prereqName = lessons.getJSONObject(prereqIdx).getString("name");
        // Open chapter 2 and close chapter 1 so the prerequisite's chapter is collapsed.
        java.util.List<View> hs = new java.util.ArrayList<>();
        for (View v : HubSmokeSupport.all(a.body)) if ("chapter-header".equals(v.getTag()) && shown(v)) hs.add(v);
        HubSmokeSupport.tap(hs.get(1));
        HubSmokeSupport.tap(hs.get(0));
        View locked = rowFor(a, lockedName + ". Locked");
        assertTrue("locked row found", locked != null);
        // Updated to the redesign: lesson rows are LearnJourneyView stops (19fec325 LearnHub.java:649),
        // which carry no visible state words ("no state words (the disc says it)", LearnJourneyView);
        // the prerequisite is named in the row description as the hint "finish 20 <name> first".
        assertTrue(HubSmokeSupport.desc(locked), HubSmokeSupport.desc(locked).contains(String.format(java.util.Locale.ROOT, "finish %02d ", prereqIdx + 1) + prereqName + " first"));
        int before = openGroups(a);
        HubSmokeSupport.tap(locked);
        assertEquals("the prerequisite's chapter opened", before + 1, openGroups(a));
        assertEquals("still on the track screen", "learn", a.page);
    }

    @Test public void sourcesAreListedFromTheLessonsNotOneBook() throws Exception {
        MainActivity a = learnWith("t12");
        // The track line ranks every cited author across all its lessons and shows the top three.
        // Which authors reach the top three changes as lessons are added, so assert the ranking shape
        // (several counted sources), not one author's name.
        java.util.List<String> citedLines = new java.util.ArrayList<>();
        for (View v : HubSmokeSupport.all(a.body)) if (v instanceof android.widget.TextView) {
            String t = ((android.widget.TextView) v).getText().toString();
            if (t.startsWith("Cited in these lessons: ")) citedLines.add(t);
        }
        assertTrue("track and chapter source lines are shown", !citedLines.isEmpty());
        boolean multiple = false, wein = false;
        for (String line : citedLines) {
            int counts = 0;
            for (String part : line.substring("Cited in these lessons: ".length()).split(";"))
                if (part.trim().matches(".*\\(\\d+\\)")) counts++;
            if (counts >= 2) multiple = true;
            if (line.contains("UEFA (") || line.contains("DFB (") || line.contains("FA (")) wein = true;
        }
        assertTrue("more than one counted source", multiple);
        assertTrue("a lesson-cited author is named", wein);
        assertTrue(HubSmokeSupport.hasText(a.body, "Each lesson lists its own citations."));
        for (View v : HubSmokeSupport.all(a.body)) if (v instanceof android.widget.TextView)
            org.junit.Assert.assertFalse("no single-book Source line", ((android.widget.TextView) v).getText().toString().startsWith("Source \u00B7"));
    }
}
