package com.pitchcraft.coach.tracking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 90-second Pitch Replay narrative: capability label first, withheld on
 * unreliable sync, observed-only numbers with sample counts, grades only
 * for named identity + enough observed samples. Synthetic ground truth;
 * no provider data, no fabricated tracking or identities.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ReplayNarrativeTest {

    private static void assertContains(String haystack, String needle) {
        assertTrue("expected <" + needle + "> in <" + haystack + ">",
                haystack != null && haystack.contains(needle));
    }

    /**
     * 30 frames at 10 fps. Carrier h0 at the origin with the ball; nearest
     * defender a0 at {@code defenderX} metres. Unknown track x1 and
     * short-sample named h9 ride along for the grade gates. One
     * extrapolated h1 position per frame must never count.
     */
    private static PitchReplayClip.Clip clip(double defenderX) {
        return clip(defenderX, 30);
    }

    private static PitchReplayClip.Clip clip(double defenderX,
                                             int opponentFrames) {
        return clip(defenderX, opponentFrames, 0);
    }

    private static PitchReplayClip.Clip clip(double defenderX,
                                             int opponentFrames,
                                             int extraDefenders) {
        return clip(defenderX, opponentFrames, extraDefenders, 0);
    }

    /**
     * {@code beforeOnlyDefenders} extra defenders observed only in the
     * first 10 frames (the before frame, not the key frame), so the two
     * compactness frames rest on different observed counts.
     */
    private static PitchReplayClip.Clip clip(double defenderX,
                                             int opponentFrames,
                                             int extraDefenders,
                                             int beforeOnlyDefenders) {
        List<TrackedPlayer> players = new ArrayList<>();
        players.add(new TrackedPlayer("h0", TeamSide.HOME, "home", 9,
                "Home Nine", "ST", true));
        players.add(new TrackedPlayer("h1", TeamSide.HOME, "home", 8,
                "Home Eight", "CM", true));
        players.add(new TrackedPlayer("h9", TeamSide.HOME, "home", 7,
                "Home Seven", "RW", false));
        players.add(new TrackedPlayer("a0", TeamSide.AWAY, "away", 4,
                "Away Four", "CB", true));
        players.add(new TrackedPlayer("a1", TeamSide.AWAY, "away", 5,
                "Away Five", "CB", true));
        for (int i = 0; i < extraDefenders + beforeOnlyDefenders; i++) {
            players.add(new TrackedPlayer("a" + (2 + i), TeamSide.AWAY,
                    "away", 6 + i, "Away Extra " + i, "FB", true));
        }
        TrackedMatch match = new TrackedMatch(TrackingSource.PITCH_REPLAY,
                "synthetic", "Home", "Away", "home", "away", "", null, null,
                Pitch.STANDARD, players, 10.0, AttackDirection.PLUS_X, null);
        List<TrackingFrame> frames = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            Map<String, TrackedObject> objects = new LinkedHashMap<>();
            objects.put("h0", new TrackedObject(new PitchPoint(0, 0)));
            // Extrapolated: drawn, never counted in any number.
            objects.put("h1", new TrackedObject(new PitchPoint(1, 0), false, null));
            if (i < 5) {
                objects.put("h9", new TrackedObject(new PitchPoint(-3, 6)));
            }
            if (i < opponentFrames) {
                objects.put("a0",
                        new TrackedObject(new PitchPoint(defenderX, 0)));
                objects.put("a1", new TrackedObject(new PitchPoint(20, 10)));
                for (int e = 0; e < extraDefenders; e++) {
                    objects.put("a" + (2 + e), new TrackedObject(
                            new PitchPoint(25 + e, -12 + e)));
                }
                if (i < 10) {
                    for (int e = 0; e < beforeOnlyDefenders; e++) {
                        objects.put("a" + (2 + extraDefenders + e),
                                new TrackedObject(new PitchPoint(
                                        35 + e, 15 + e)));
                    }
                }
            }
            objects.put("x1", new TrackedObject(new PitchPoint(-10, -10)));
            frames.add(new TrackingFrame(i, i / 10.0, 1, objects,
                    new TrackedObject(new PitchPoint(0, 0)), null, null));
        }
        TrackingProvenance.Info provenance = new TrackingProvenance.Info(
                TrackingProvenance.Kind.DEMO_SYNTHETIC, "synthetic fixture",
                null, true, false, false, TrackingProvenance.Quality.unknown());
        return new PitchReplayClip.Clip(PitchReplayClip.CONTRACT,
                PitchReplayClip.FROM_CONTRACT, PitchReplayClip.FORMAT_VERSION,
                10.0, 30, Pitch.STANDARD, "right", "synthetic fixture", "",
                new PitchReplayClip.Team("Home", "#112233"),
                new PitchReplayClip.Team("Away", "#445566"),
                List.of(new PitchReplayClip.Segment(0, 29, true, null)),
                frames, match, List.of(), provenance);
    }

    private static ReplaySync sync(PitchReplayClip.Clip clip,
                                   TrackingEvent event) {
        return new ReplaySync(clip.usableFrames(), List.of(event), 0.0);
    }

    private static TrackingEvent passEvent() {
        return new TrackingEvent("e1", 1, 2.5, "Pass", "", TeamSide.HOME,
                "h0", "Home Nine", new PitchPoint(0, 0),
                new PitchPoint(12, 4), 25L, 25L);
    }

    @Test
    public void fullStoryIsNinetySecondsWithCapabilityFirst() {
        PitchReplayClip.Clip clip = clip(8.0);
        ReplayNarrative.Story story =
                ReplayNarrative.build(clip, sync(clip, passEvent()));
        assertFalse(story.withheld);
        assertEquals(6, story.beats.size());
        assertEquals(90.0, story.totalSeconds, 1e-9);
        assertTrue(story.totalSeconds <= ReplayNarrative.MAX_TOTAL_SECONDS);
        double cursor = 0.0;
        for (ReplayNarrative.Beat beat : story.beats) {
            assertEquals(cursor, beat.startSeconds, 1e-9);
            assertTrue(beat.endSeconds > beat.startSeconds);
            assertFalse(beat.captionEn.isEmpty());
            assertFalse(beat.captionDe.isEmpty());
            cursor = beat.endSeconds;
        }
        // Capability/provenance label leads; demo data never reads measured.
        assertContains(story.beats.get(0).captionEn, "Demo data");
        assertContains(story.beats.get(0).captionDe, "Demodaten");
        assertContains(story.capabilityEn, "1 of 1 events synchronised");
        assertEquals(25L, story.keyFrameIndex);
    }

    @Test
    public void defensiveErrorNamedOnlyBeyondThreshold() {
        // Five observed defenders (the floor): the error may be named,
        // qualified as the nearest *observed* defender, EN and DE.
        PitchReplayClip.Clip far = clip(8.0, 30, 3);
        ReplayNarrative.Story error =
                ReplayNarrative.build(far, sync(far, passEvent()));
        assertTrue(error.defensiveErrorFound);
        assertFalse(error.defensiveErrorWithheld);
        assertEquals(5, error.defendersSeen);
        assertEquals(8.0, error.nearestDefenderM, 1e-9);
        assertContains(error.beats.get(2).captionEn, "Defensive error");
        assertContains(error.beats.get(2).captionEn,
                "nearest observed defender 8.0 m");
        assertContains(error.beats.get(2).captionEn,
                "5 defenders observed");
        assertContains(error.beats.get(2).captionDe, "Verteidigungsfehler");
        assertContains(error.beats.get(2).captionDe,
                "Nächster beobachteter Verteidiger 8,0 m");

        // Same distance, only two defenders observed: an unobserved
        // defender could have been close, so the verdict is withheld
        // with its base and floor, and the next step must not train an
        // error from this clip. EN and DE.
        PitchReplayClip.Clip thin = clip(8.0);
        ReplayNarrative.Story withheld =
                ReplayNarrative.build(thin, sync(thin, passEvent()));
        assertFalse(withheld.defensiveErrorFound);
        assertTrue(withheld.defensiveErrorWithheld);
        assertEquals(2, withheld.defendersSeen);
        assertEquals(8.0, withheld.nearestDefenderM, 1e-9);
        assertContains(withheld.beats.get(2).captionEn,
                "Defensive error withheld");
        assertContains(withheld.beats.get(2).captionEn,
                "only 2 defenders observed (floor 5)");
        assertContains(withheld.beats.get(2).captionDe,
                "Verteidigungsfehler zurückgehalten");
        assertContains(withheld.beats.get(2).captionDe,
                "nur 2 Verteidiger beobachtet");
        assertContains(withheld.beats.get(5).captionEn,
                "do not train a defensive error from this clip");
        assertContains(withheld.beats.get(5).captionDe,
                "keinen Verteidigungsfehler trainieren");

        // Inside the threshold needs no floor: the true nearest is no
        // farther than the nearest observed, even with two seen.
        PitchReplayClip.Clip close = clip(2.0);
        ReplayNarrative.Story none =
                ReplayNarrative.build(close, sync(close, passEvent()));
        assertFalse(none.defensiveErrorFound);
        assertFalse(none.defensiveErrorWithheld);
        assertContains(none.beats.get(2).captionEn,
                "No clear defensive error");
        assertContains(none.beats.get(2).captionDe,
                "Kein klarer Verteidigungsfehler");
    }

    @Test
    public void compactnessNeedsObservedFloorAndNamesItsBase() {
        // Two observed defenders: their box is not the team's shape, so
        // the figure is withheld with both counts and the floor, EN+DE,
        // instead of printing as defending compactness.
        PitchReplayClip.Clip thin = clip(8.0);
        ReplayNarrative.Story withheld =
                ReplayNarrative.build(thin, sync(thin, passEvent()));
        assertFalse(withheld.compactnessShown);
        assertEquals(2, withheld.compactDefendersBefore);
        assertEquals(2, withheld.compactDefendersAt);
        assertContains(withheld.beats.get(2).captionEn,
                "Compactness withheld: only 2 observed defenders before "
                        + "and 2 at the moment (floor 8 in both frames)");
        assertContains(withheld.beats.get(2).captionEn,
                "pick a wider clip or frame");
        assertContains(withheld.beats.get(2).captionDe,
                "Kompaktheit zurückgehalten: nur 2 beobachtete "
                        + "Verteidiger vorher und 2 im Moment");
        assertFalse(withheld.beats.get(2).captionEn.contains(
                "Observed defending compactness"));

        // Eight observed defenders in both frames (a0 at x=8, a1 at
        // (20,10), extras to (30,-7)): box 22.0 x 22.0 m, shown as an
        // observed lower bound with its base, EN+DE.
        PitchReplayClip.Clip wide = clip(8.0, 30, 6);
        ReplayNarrative.Story shown =
                ReplayNarrative.build(wide, sync(wide, passEvent()));
        assertTrue(shown.compactnessShown);
        assertEquals(8, shown.compactDefendersBefore);
        assertEquals(8, shown.compactDefendersAt);
        assertContains(shown.beats.get(2).captionEn,
                "Observed defending compactness (length x width, a "
                        + "lower bound");
        assertContains(shown.beats.get(2).captionEn,
                "22.0 x 22.0 m before (8 observed defenders) to "
                        + "22.0 x 22.0 m at the moment "
                        + "(8 observed defenders)");
        assertContains(shown.beats.get(2).captionDe,
                "Beobachtete verteidigende Kompaktheit");
        assertContains(shown.beats.get(2).captionDe,
                "22,0 x 22,0 m vorher (8 beobachtete Verteidiger)");
        assertFalse(shown.beats.get(2).captionEn.contains(
                "counts differ"));

        // Ten observed before, eight at the moment: both meet the floor,
        // but the change may be who was observed, and the caption must
        // say so instead of reading as a shape change, EN+DE.
        PitchReplayClip.Clip uneven = clip(8.0, 30, 6, 2);
        ReplayNarrative.Story differing =
                ReplayNarrative.build(uneven, sync(uneven, passEvent()));
        assertTrue(differing.compactnessShown);
        assertEquals(10, differing.compactDefendersBefore);
        assertEquals(8, differing.compactDefendersAt);
        assertContains(differing.beats.get(2).captionEn,
                "The counts differ, so the change may reflect who was "
                        + "observed, not a shape change");
        assertContains(differing.beats.get(2).captionDe,
                "Die Anzahlen unterscheiden sich");
    }

    @Test
    public void observedOnlyCountingExcludesExtrapolated() {
        PitchReplayClip.Clip clip = clip(8.0);
        ReplayNarrative.Story story =
                ReplayNarrative.build(clip, sync(clip, passEvent()));
        // Per frame observed: h0, a0, a1, x1 (+h9 in 5 frames); h1 never.
        assertEquals(30 * 4 + 5, story.observedPositions);
        assertEquals(30, story.extrapolatedPositions);
        assertContains(story.beats.get(1).captionEn, "125 observed positions");
        assertContains(story.beats.get(1).captionEn,
                "30 extrapolated positions excluded");
        assertContains(story.beats.get(1).captionDe, "beobachtete");
    }

    @Test
    public void gradesOnlyForNamedIdentityWithEnoughSamples() {
        PitchReplayClip.Clip clip = clip(8.0);
        ReplayNarrative.Story story =
                ReplayNarrative.build(clip, sync(clip, passEvent()));
        ReplayNarrative.Grade carrier = null;
        ReplayNarrative.Grade unknown = null;
        ReplayNarrative.Grade shortSample = null;
        ReplayNarrative.Grade extrapolatedOnly = null;
        for (ReplayNarrative.Grade grade : story.grades) {
            if (grade.playerId.equals("h0")) carrier = grade;
            if (grade.playerId.equals("x1")) unknown = grade;
            if (grade.playerId.equals("h9")) shortSample = grade;
            if (grade.playerId.equals("h1")) extrapolatedOnly = grade;
        }
        assertTrue(carrier != null && carrier.graded);
        assertEquals(30, carrier.observedSamples);
        assertEquals(30, carrier.ballSamples);
        assertTrue(carrier.score >= 0.0 && carrier.score <= 10.0);
        assertContains(carrier.line(false), "Home Nine");
        assertEquals(30, carrier.spaceSamples);
        // Each printed number names its own base, EN and DE.
        assertContains(carrier.line(false),
                "from 30 frames with an observed opponent");
        assertContains(carrier.line(false),
                "of 30 ball-observed frames");
        assertContains(carrier.line(true),
                "aus 30 Frames mit beobachtetem Gegner");
        assertContains(carrier.line(true),
                "von 30 Frames mit beobachtetem Ball");

        assertTrue(unknown != null && !unknown.graded);
        assertContains(unknown.line(false), "identity unknown");
        assertContains(unknown.line(true), "Identität unbekannt");
        assertTrue(Double.isNaN(unknown.score));

        assertTrue(shortSample != null && !shortSample.graded);
        assertContains(shortSample.line(false), "only 5 observed frames");

        // Extrapolated-only player earns no samples and no grade row claim.
        assertTrue(extrapolatedOnly == null
                || extrapolatedOnly.observedSamples == 0);
        assertContains(story.beats.get(4).captionEn, "Formula:");
        assertContains(story.beats.get(4).captionDe, "Formel:");
    }

    @Test
    public void gradeWithheldWhenSpaceBaseTooThin() {
        // Carrier observed 30 frames with the ball in all 30, but an
        // opponent is observed in only 3: the mean-space half of the
        // grade would rest on 3 frames, so no grade is shown.
        PitchReplayClip.Clip clip = clip(8.0, 3);
        ReplayNarrative.Story story =
                ReplayNarrative.build(clip, sync(clip, passEvent()));
        ReplayNarrative.Grade carrier = null;
        for (ReplayNarrative.Grade grade : story.grades) {
            if (grade.playerId.equals("h0")) carrier = grade;
        }
        assertTrue(carrier != null && !carrier.graded);
        assertEquals(30, carrier.observedSamples);
        assertEquals(30, carrier.ballSamples);
        assertEquals(3, carrier.spaceSamples);
        assertTrue(Double.isNaN(carrier.score));
        assertContains(carrier.line(false),
                "opponent space measurable in only 3 of 30 frames");
        assertContains(carrier.line(true),
                "Gegnerraum nur in 3 von 30 Frames messbar");
    }

    @Test
    public void unreliableSyncWithholdsWholeStory() {
        PitchReplayClip.Clip clip = clip(8.0);
        TrackingEvent outside = new TrackingEvent("e9", 1, 99.0, "Pass", "",
                TeamSide.HOME, "h0", "Home Nine", new PitchPoint(0, 0),
                new PitchPoint(12, 4), null, null);
        ReplayNarrative.Story story =
                ReplayNarrative.build(clip, sync(clip, outside));
        assertTrue(story.withheld);
        assertEquals(1, story.beats.size());
        assertTrue(story.totalSeconds <= ReplayNarrative.MAX_TOTAL_SECONDS);
        assertContains(story.withheldEn, "withheld");
        assertContains(story.withheldDe, "zurückgehalten");
        assertTrue(story.grades.isEmpty());
        assertEquals(-1L, story.keyFrameIndex);
    }

    @Test
    public void missingSyncAndEmptyClipWithholdWithCounts() {
        PitchReplayClip.Clip clip = clip(8.0);
        ReplayNarrative.Story noSync = ReplayNarrative.build(clip, null);
        assertTrue(noSync.withheld);
        assertContains(noSync.withheldEn, "No event sync");
        assertContains(noSync.withheldDe, "Keine Ereignis-Synchronisation");

        ReplayNarrative.Story noClip = ReplayNarrative.build(null, null);
        assertTrue(noClip.withheld);
        assertContains(noClip.withheldEn, "No clip loaded");
        assertContains(noClip.withheldDe, "Kein Clip geladen");
    }

    @Test
    public void positioningBeatMeasuresLaneFromObservedOpponents() {
        PitchReplayClip.Clip clip = clip(8.0);
        ReplayNarrative.Story story =
                ReplayNarrative.build(clip, sync(clip, passEvent()));
        assertContains(story.beats.get(3).captionEn,
                "Space for the carrier: 8.0 m");
        // Space is to the nearest *observed* defender, base printed:
        // an unobserved defender could be closer, EN and DE.
        assertContains(story.beats.get(3).captionEn,
                "nearest observed defender (2 defenders observed");
        assertContains(story.beats.get(3).captionDe,
                "nächsten beobachteten Verteidiger "
                        + "(2 Verteidiger beobachtet");
        assertContains(story.beats.get(3).captionEn, "passing lane");
        assertContains(story.beats.get(3).captionDe, "Passlinie");
        assertContains(story.beats.get(5).captionEn, "Next step:");
        assertContains(story.beats.get(5).captionDe, "Nächster Schritt:");
    }

    @Test
    public void storyRebuildsWhenSyncOffsetChanges() {
        // The screen rebuilds the beats on every offset correction; the
        // story must follow the offset in force, never the initial one.
        PitchReplayClip.Clip clip = clip(8.0);
        // Clock-only event (no frame anchor): an anchored event ignores
        // the offset by design, so it cannot prove the rebuild.
        TrackingEvent clockEvent = new TrackingEvent("e1", 1, 2.5, "Pass",
                "", TeamSide.HOME, "h0", "Home Nine", new PitchPoint(0, 0),
                new PitchPoint(12, 4), null, null);
        ReplaySync base = sync(clip, clockEvent);
        ReplayNarrative.Story atZero = ReplayNarrative.build(clip, base);
        assertFalse(atZero.withheld);
        assertEquals(25L, atZero.keyFrameIndex);

        // A small nudge moves the key moment with the event.
        ReplayNarrative.Story nudged =
                ReplayNarrative.build(clip, base.nudged(0.1));
        assertFalse(nudged.withheld);
        assertEquals(26L, nudged.keyFrameIndex);

        // A correction that pushes the only event outside the usable
        // window withholds the whole story (no stale beats, no grades),
        // in both languages, with the counts still stated.
        ReplaySync pushedOut = base.nudged(5.0);
        assertFalse(pushedOut.reliability().combinedAllowed);
        ReplayNarrative.Story withheld =
                ReplayNarrative.build(clip, pushedOut);
        assertTrue(withheld.withheld);
        assertEquals(1, withheld.beats.size());
        assertEquals(-1L, withheld.keyFrameIndex);
        assertFalse(withheld.withheldEn.isEmpty());
        assertFalse(withheld.withheldDe.isEmpty());

        // Correcting back restores the full 90-second story.
        ReplayNarrative.Story restored =
                ReplayNarrative.build(clip, pushedOut.nudged(-5.0));
        assertFalse(restored.withheld);
        assertEquals(6, restored.beats.size());
        assertEquals(90.0, restored.totalSeconds, 1e-9);
        assertEquals(25L, restored.keyFrameIndex);
    }

    @Test
    public void eventListMarkersFollowSyncOffset() {
        // The event list (ReplayEventListView) is rebuilt from the sync
        // in force on every offset correction; the markers it renders
        // must move and withhold with that sync, never stay at the
        // initial placement. Clock-only event, as above.
        PitchReplayClip.Clip clip = clip(8.0);
        TrackingEvent clockEvent = new TrackingEvent("e1", 1, 2.5, "Pass",
                "", TeamSide.HOME, "h0", "Home Nine", new PitchPoint(0, 0),
                new PitchPoint(12, 4), null, null);
        ReplaySync base = sync(clip, clockEvent);
        assertEquals(1, base.markers().size());
        assertTrue(base.markers().get(0).reliable);
        assertEquals(25, base.markers().get(0).position);
        assertEquals(1, base.reliability().placed);
        assertEquals(0, base.reliability().withheld());

        // Nudge: the jump target moves with the event.
        ReplaySync nudged = base.nudged(0.1);
        assertTrue(nudged.markers().get(0).reliable);
        assertEquals(26, nudged.markers().get(0).position);

        // Pushed outside the window: no longer a reliable jump target,
        // counted withheld, reason stated in both languages — the list
        // must show the withhold line, not the stale button.
        ReplaySync pushedOut = base.nudged(5.0);
        assertFalse(pushedOut.markers().get(0).reliable);
        assertEquals(0, pushedOut.reliability().placed);
        assertEquals(1, pushedOut.reliability().withheld());
        assertContains(pushedOut.markers().get(0).withholdNote(false),
                "outside the loaded window");
        assertContains(pushedOut.markers().get(0).withholdNote(true),
                "außerhalb des geladenen Fensters");

        // Correcting back restores the reliable marker at 25.
        ReplaySync restored = pushedOut.nudged(-5.0);
        assertTrue(restored.markers().get(0).reliable);
        assertEquals(25, restored.markers().get(0).position);
    }
}
