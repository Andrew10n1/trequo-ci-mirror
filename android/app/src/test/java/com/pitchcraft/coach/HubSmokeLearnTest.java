package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.widget.EditText;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Smoke test for the Learn hub: academy header, track expand and collapse, search empty state, lesson open, shortcuts. Needs the real curriculum assets. Authored, not run. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class HubSmokeLearnTest {
    private static MainActivity learn() {
        MainActivity a = HubSmokeSupport.boot();
        HubSmokeSupport.tapNav(a, "Learn");
        assertEquals("learn", a.page);
        return a;
    }

    private static View firstTrackHeading(MainActivity a) {
        for (View v : HubSmokeSupport.all(a.body)) {
            String d = HubSmokeSupport.desc(v);
            if (d.startsWith("Track ") && d.endsWith("Tap to expand or collapse.")) return v;
        }
        throw new AssertionError("No track heading on the Learn page");
    }

    @Test public void scenePeekReserveKeepsWordWholeAboveDock() {
        // Video check 22 Dec: the 84dp reserve ended at the
        // scene word's baseline and the dock sliced the stage.
        // 128 = 14 margin + 78 word strip + 24 pitch + 12 air.
        assertEquals(88, LearnHub.SCENE_PEEK_DP);
        assertTrue(LearnHub.SCENE_PEEK_DP >= 14 + 48 + 14);
        // Normal text keeps the proven reserve exactly; XL type
        // grows the word strip and track row so the labelled peek
        // and track line stay whole above the dock instead of
        // sliding behind it. Hero shrinks by the difference.
        assertEquals(88, LearnHub.scenePeekDp(1f));
        assertEquals(52, LearnHub.trackRowReserveDp(1f));
        assertEquals(56 + 12 + 52 + 10 + 88, LearnHub.belowHeroReserveDp(1f));
        // 320 width: track line wraps 3 lines, reserve grows 28.
        assertEquals(LearnHub.belowHeroReserveDp(1f) + 28,
                LearnHub.belowHeroReserveDp(1f, 320));
        assertEquals(88 + 11, LearnHub.scenePeekDp(1.3f));
        assertEquals(52 + 12, LearnHub.trackRowReserveDp(1.3f));
        assertTrue(LearnHub.belowHeroReserveDp(1.3f)
                > LearnHub.belowHeroReserveDp(1f));
        // Clamped: smaller-than-normal text never shrinks the
        // proven reserve, huge scales stay bounded.
        assertEquals(LearnHub.belowHeroReserveDp(1f),
                LearnHub.belowHeroReserveDp(0.85f));
        assertEquals(LearnHub.belowHeroReserveDp(2f),
                LearnHub.belowHeroReserveDp(3f));
    }

    @Test public void heroBallPhotoIsDuotoneGraded() {
        MainActivity a = learn();
        View hero = null;
        for (View v : HubSmokeSupport.all(a.body)) {
            if ("learn-hero".equals(v.getTag())) hero = v;
        }
        org.junit.Assert.assertNotNull("photo hero present", hero);
        android.widget.ImageView photo = null;
        for (View v : HubSmokeSupport.all((android.view.ViewGroup) hero)) {
            if (v instanceof android.widget.ImageView) {
                photo = (android.widget.ImageView) v;
                break;
            }
        }
        org.junit.Assert.assertNotNull("hero photograph present", photo);
        // Violet-to-gold duotone on the photograph itself, so the
        // ball-on-grass cover never sits raw green in the violet
        // world; type and scrim above it stay ungraded.
        assertTrue(photo.getColorFilter() != null);
        assertEquals("photo-duotone", photo.getTag());
    }

    @Test public void showsAcademyHeaderAndLessonCount() {
        MainActivity a = learn();
        assertTrue(HubSmokeSupport.hasText(a.body, "Trequo Academy"));
        assertTrue(HubSmokeSupport.hasText(a.body, "What will you learn next?"));
        // Updated to the redesign: the academy header has no catalogue line (19fec325 LearnHub
        // addAcademyHeader, "No catalogue line ('8 Spuren · N Lektionen')"); R2's icon-first hero
        // carries the count on the issue rail instead, as its accessibility description
        // (StudyReaderStage.studyCover: "N tracks, N lessons, N mastered").
        assertTrue(HubSmokeSupport.hasDescWith(a.body, a.curriculum.lessonCount() + " lessons"));
        HubSmokeSupport.nonNull("search box", HubSmokeSupport.editWithHint(a.body, "Search tracks and lessons"));
    }

    @Test public void trackHeadingExpandsAndCollapses() {
        MainActivity a = learn();
        assertEquals(0, HubSmokeSupport.visibleCount(a.body, "track-details"));
        assertTrue(HubSmokeSupport.tap(firstTrackHeading(a)));
        assertEquals(1, HubSmokeSupport.visibleCount(a.body, "track-details"));
        assertNotEquals("", a.expandedTrackId);
        assertTrue(HubSmokeSupport.tap(firstTrackHeading(a)));
        assertEquals(0, HubSmokeSupport.visibleCount(a.body, "track-details"));
        assertEquals("", a.expandedTrackId);
    }

    @Test public void searchWithNoMatchShowsEmptyStateAndClearingHidesIt() {
        MainActivity a = learn();
        EditText search = HubSmokeSupport.editWithHint(a.body, "Search tracks and lessons");
        search.setText("zzzqqqxxx");
        flushSearchDebounce();
        assertEquals(1, HubSmokeSupport.visibleCount(a.body, "empty-state"));
        search.setText("");
        flushSearchDebounce();
        assertEquals(0, HubSmokeSupport.visibleCount(a.body, "empty-state"));
    }

    /** The Learn search filter is debounced 250 ms; run the posted sweep after a setText. */
    private static void flushSearchDebounce() {
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper())
                .idleFor(java.time.Duration.ofMillis(250));
    }

    @Test public void firstLessonOpensLessonPage() throws Exception {
        MainActivity a = learn();
        HubSmokeSupport.tap(firstTrackHeading(a));
        String trackId = a.expandedTrackId;
        assertNotEquals("", trackId);
        // first lesson of the expanded track, from the curriculum itself (a track's first lesson is always unlocked)
        org.json.JSONObject track = null;
        for (int i = 0; i < a.curriculum.tracks().length(); i++) {
            org.json.JSONObject t = a.curriculum.tracks().getJSONObject(i);
            if (trackId.equals(t.optString("id"))) track = t;
        }
        org.junit.Assert.assertNotNull("expanded track in curriculum", track);
        org.json.JSONObject lesson = track.getJSONArray("lessons").getJSONObject(0);
        View details = null;
        for (View v : HubSmokeSupport.all(a.body)) {
            if ("track-details".equals(v.getTag()) && v.getVisibility() == View.VISIBLE) details = v;
        }
        HubSmokeSupport.nonNull("expanded details", details);
        View row = null;
        for (View v : HubSmokeSupport.all(details)) {
            // addLessonRow describes the row "<lesson name>. <status>"
            if (v.isClickable() && HubSmokeSupport.desc(v).startsWith(lesson.getString("name") + ". ")) { row = v; break; }
        }
        HubSmokeSupport.nonNull("row for " + lesson.getString("name"), row);
        assertTrue(!HubSmokeSupport.desc(row).contains("Locked"));
        row.performClick();
        org.robolectric.shadows.ShadowLooper.idleMainLooper();
        assertEquals("lesson", a.page);
        assertEquals(lesson.getString("id"), a.lessonId);
    }

    @Test public void lessonDecisionStepHeadlineIsNotDuplicatedAsEyebrow() {
        // Run-867 capture-reader-settled measured the section head saying the
        // same words twice: caps eyebrow "YOUR COACHING DECISION" directly
        // over the serif headline "Your coaching decision" (addSectionTitle
        // kicker repeated its headline). The headline stands alone now.
        MainActivity a = learn();
        a.learn.openLesson("l1-2");
        a.lessonStep = 1;
        a.showPage("lesson");
        org.robolectric.shadows.ShadowLooper.idleMainLooper();
        int headline = 0;
        int eyebrow = 0;
        for (View v : HubSmokeSupport.all(a.body)) {
            if (!(v instanceof android.widget.TextView)) continue;
            String text = String.valueOf(((android.widget.TextView) v).getText());
            if ("Your coaching decision".equals(text)) headline++;
            if ("YOUR COACHING DECISION".equals(text)) eyebrow++;
        }
        assertEquals("serif headline once", 1, headline);
        assertEquals("no caps eyebrow repeating it", 0, eyebrow);
        assertTrue("section headline tagged",
                HubSmokeSupport.visibleCount(a.body, "section-title") >= 1);
    }

    @Test public void pageTitleHeadlineIsNotDuplicatedAsKicker() {
        // NEXT-GAPS 2026-12-21: addTitle rendered a caps kicker repeating
        // its headline verbatim beside the feature icon ("MATCH ANALYSIS"
        // over "Match analysis") on every page using it, the same defect
        // fixed for section heads above. Icon + hairline + one headline now.
        MainActivity a = HubSmokeSupport.boot();
        a.body.removeAllViews();
        a.addTitle("Match analysis");
        int headline = 0;
        int kicker = 0;
        for (View v : HubSmokeSupport.all(a.body)) {
            if (!(v instanceof android.widget.TextView)) continue;
            String text = String.valueOf(((android.widget.TextView) v).getText());
            if ("Match analysis".equals(text)) headline++;
            if ("MATCH ANALYSIS".equals(text)) kicker++;
        }
        assertEquals("serif headline once", 1, headline);
        assertEquals("no caps kicker repeating it", 0, kicker);
        assertEquals("page headline tagged", 1,
                HubSmokeSupport.visibleCount(a.body, "page-title"));
    }

    @Test public void shortcutsOpenFeedAndDecisionTrainer() {
        MainActivity a = learn();
        assertTrue(HubSmokeSupport.tap(HubSmokeSupport.nonNull("feed shortcut", HubSmokeSupport.descStarting(a.body, "Coach's touchline. "))));
        assertEquals("feed", a.page);
        // Updated to the redesign: 839d71fa removed Learn's Decision Trainer line because the bottom
        // nav already carries it (NAV_TABS "Entscheiden" -> page "decide", which renders the trainer).
        HubSmokeSupport.tapNav(a, "Decide");
        assertEquals("decide", a.page);
    }
}
