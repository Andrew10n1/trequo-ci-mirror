package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Static helpers moved from LearnHub to LearnHubText (audit item 6, 10 Dec 2026); same
 * cases as the LearnHub rewrite (Lane B, ui-ux-transformation, 3 Dec 2026), now calling the
 * extracted class:
 * explanation trimming, visual provenance, assessor-answer binding, and the photo gate that
 * enforces the owner's real-photo rule (only track photos that read as learning).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LearnHubTextTest {

    @Test public void shortExplanationPassesThrough() {
        assertEquals("Short.", LearnHubText.visibleExplanation("Short."));
        assertEquals("", LearnHubText.visibleExplanation(""));
    }

    @Test public void longExplanationEndsOnASentence() {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < 10; i++) text.append("This is a full sentence about coaching. ");
        String cut = LearnHubText.visibleExplanation(text.toString());
        assertTrue(cut.length() <= 280);
        assertTrue(cut.endsWith("."));
    }

    @Test public void longExplanationWithoutSentencesEndsWithEllipsis() {
        StringBuilder text = new StringBuilder();
        // Fixture corrected (flagged in the Job 4 report): 40 x "word " trimmed is 199 chars, under
        // EXPLANATION_VISIBLE_CHARS (280), so it passed through untrimmed and this test (written, not
        // run, in 19fec325) could never see the ellipsis. 80 words (399 chars) exercise the cut.
        for (int i = 0; i < 80; i++) text.append("word ");
        String cut = LearnHubText.visibleExplanation(text.toString().trim());
        assertTrue(cut.endsWith("\u2026"));
        assertTrue(cut.length() <= 281);
    }

    @Test public void provenanceBookCarriesSourceAndLocator() throws Exception {
        JSONObject spec = new JSONObject("{\"basis\":\"book\",\"source\":\"Coaching Manual\",\"locator\":\"p. 42\"}");
        assertEquals("Source: Coaching Manual · p. 42", LearnHubText.visualProvenance(spec));
        assertEquals("Source: Coaching Manual · p. 42", LearnHubText.visualCitation(spec));
    }

    @Test public void provenanceRegistrySaysNotVerified() throws Exception {
        JSONObject spec = new JSONObject("{\"basis\":\"registry\",\"claimId\":\"C-1\",\"source\":\"Manual\"}");
        String text = LearnHubText.visualProvenance(spec);
        assertTrue(text.contains("not independently verified"));
        assertTrue(text.contains("C-1"));
        // Learners never see registry status: the citation stays empty.
        assertEquals("", LearnHubText.visualCitation(spec));
    }

    @Test public void provenanceAuthoredAndUnknown() throws Exception {
        assertEquals("Trequo coach material, not source-backed.",
                LearnHubText.visualProvenance(new JSONObject("{\"basis\":\"authored\"}")));
        assertEquals("Trequo coach material, not source-backed.",
                LearnHubText.visualProvenance(new JSONObject("{\"authored\":true}")));
        assertEquals("Source basis not stated for this visual; not presented as sourced.",
                LearnHubText.visualProvenance(new JSONObject("{\"source\":\"Somewhere\"}")));
        assertEquals("", LearnHubText.visualCitation(null));
        assertEquals("", LearnHubText.visualCitation(new JSONObject("{}")));
    }

    @Test public void assessIdentityIsStableVersionedAndEmptyForEmpty() {
        assertEquals("", LearnHubText.assessIdentity(""));
        assertEquals("", LearnHubText.assessIdentity("   "));
        assertEquals("", LearnHubText.assessIdentity(null));
        String first = LearnHubText.assessIdentity("My answer");
        assertTrue(first.startsWith("v1:"));
        assertEquals(first, LearnHubText.assessIdentity("My  answer"));
        assertNotEquals(first, LearnHubText.assessIdentity("A different answer"));
    }

    @Test public void bindingStates() {
        assertEquals("none", LearnHubText.bindingState(-1, "", "text"));
        assertEquals("legacy", LearnHubText.bindingState(7, "", "text"));
        assertEquals("legacy", LearnHubText.bindingState(7, null, "text"));
        String bind = LearnHubText.assessIdentity("current text");
        assertEquals("current", LearnHubText.bindingState(7, bind, "current text"));
        assertEquals("stale", LearnHubText.bindingState(7, bind, "changed text"));
        assertEquals("stale", LearnHubText.bindingState(7, bind, ""));
    }

    @Test public void trackPhotosOnlyWhereTheyReadAsLearning() {
        // PASS (audited 3 Dec 2026): coach teaching a drill, session in progress, coach
        // teaching with a board. Track 3 is the APK photo again (photo_track_t3.jpg) — the
        // Pexels action photo planned here was rejected by the owner (3 Dec 2026).
        assertTrue(LearnHubText.trackHeroRes(3) != 0);
        assertTrue(LearnHubText.trackHeroRes(4) != 0);
        assertTrue(LearnHubText.trackHeroRes(5) != 0);
        assertEquals(R.drawable.photo_track_t3, LearnHubText.trackHeroRes(3));
        assertEquals(R.drawable.photo_track_t4, LearnHubText.trackHeroRes(4));
        assertEquals(R.drawable.photo_track_t5, LearnHubText.trackHeroRes(5));
        // FLAGGED (do not use for a track): stadium shots, night aerial cage, boots, tunnel.
        assertEquals(0, LearnHubText.trackHeroRes(1));
        assertEquals(0, LearnHubText.trackHeroRes(2));
        assertEquals(0, LearnHubText.trackHeroRes(6));
        assertEquals(0, LearnHubText.trackHeroRes(7));
        assertEquals(0, LearnHubText.trackHeroRes(8));
        assertEquals(0, LearnHubText.trackHeroRes(0));
        // UEFA pathway tracks (Dec 2026, owner request for photos): 9 and 10 carry faceless photos (7 Dec), 11 and 12 (8 Dec).
        assertEquals(R.drawable.photo_track_t9, LearnHubText.trackHeroRes(9));
        assertEquals(R.drawable.photo_track_t10, LearnHubText.trackHeroRes(10));
        assertEquals(R.drawable.photo_track_t11, LearnHubText.trackHeroRes(11));
        assertEquals(R.drawable.photo_track_t12, LearnHubText.trackHeroRes(12));
    }

    @Test public void coachTeachingPhotoLeadsLargest() {
        assertEquals(200, LearnHubText.trackFeatureHeightDp(5));
        assertEquals(140, LearnHubText.trackFeatureHeightDp(3));
        assertEquals(140, LearnHubText.trackFeatureHeightDp(4));
        assertEquals(140, LearnHubText.trackFeatureHeightDp(1));
    }

    @Test public void heroCaptionNeverEndsMidClauseInEllipsis() {
        // Budget-cut outcome (run-838 Learn hero: "...space, time
        // and\u2026") falls back to the last complete clause.
        assertEquals("You will read the space around you",
                LearnHubText.completeClauseCaption(
                        "You will read the space around you, time your scan"
                                + " and numbers before you act\u2026"));
        // A complete caption is untouched.
        assertEquals("Scan before the ball arrives.",
                LearnHubText.completeClauseCaption(
                        "Scan before the ball arrives."));
        // No clause boundary far enough in: keep the budgeted cut
        // rather than dropping to a fragment.
        assertEquals("Short cut\u2026",
                LearnHubText.completeClauseCaption("Short cut\u2026"));
        assertEquals("", LearnHubText.completeClauseCaption(null));
        assertEquals("", LearnHubText.completeClauseCaption("  "));
        // Critique fix 6: display headline is <=4 topic words on
        // <=2 lines; the full title sits beneath it, unclipped.
        assertEquals("Understand Football",
                LearnHubText.heroDisplayTitle(
                        "How to Understand Football as a Tactical System"));
        assertEquals(2, LearnHubText.heroTitleLines(
                "Understand Football"));
        // Mid-list cut falls back to the first complete clause,
        // not the last comma inside the list (run-859 subtitle
        // ended "...relationships, space").
        assertEquals("Analyse a match moment by linking player"
                        + " relationships",
                LearnHubText.completeClauseCaption(
                        "Analyse a match moment by linking player"
                                + " relationships, space, time and\u2026"));
        // Four-word cap, trailing conjunction dropped, clauses
        // cut at the separator, short titles whole, no ellipsis.
        assertEquals("Dribbling Under Pressure",
                LearnHubText.heroDisplayTitle("Dribbling Under Pressure"
                        + " and Finishing Pairs: Steal the Ball"));
        assertEquals("Scanning before receiving",
                LearnHubText.heroDisplayTitle(
                        "Scanning before receiving under pressure"));
        assertEquals("Counter",
                LearnHubText.heroDisplayTitle("Counter, from the left"));
        assertEquals("Erholung als Trainingsinhalt",
                LearnHubText.heroDisplayTitle("Erholung als"
                        + " Trainingsinhalt: Regeneration planen,"
                        + " nicht hoffen"));
        assertEquals("Scanning",
                LearnHubText.heroDisplayTitle("Scanning"));
        assertEquals("", LearnHubText.heroDisplayTitle(null));
        assertEquals(1, LearnHubText.heroTitleLines("Scanning"));
        assertEquals(1, LearnHubText.heroTitleLines(null));
    }

    @Test public void readerFeaturePhotoAlwaysHasARealPhoto() {
        assertEquals(R.drawable.photo_track_t5, EditorialReaderActivity.featurePhotoRes(5));
        assertEquals(R.drawable.photo_track_t3, EditorialReaderActivity.featurePhotoRes(3));
        // Flagged tracks fall back to hero_lesson, never to nothing.
        assertEquals(R.drawable.hero_lesson, EditorialReaderActivity.featurePhotoRes(1));
        assertEquals(R.drawable.hero_lesson, EditorialReaderActivity.featurePhotoRes(6));
        assertEquals(R.drawable.hero_lesson, EditorialReaderActivity.featurePhotoRes(8));
        assertEquals(R.drawable.hero_lesson, EditorialReaderActivity.featurePhotoRes(0));
        assertEquals(R.drawable.hero_lesson, EditorialReaderActivity.featurePhotoRes(99));
    }
}
