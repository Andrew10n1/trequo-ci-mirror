package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

/**
 * M1 field tilt + sequences (12 Dec 2026). Every expected number below is
 * hand-computed from the fixture events next to it — no number is copied from
 * the implementation's own output.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MatchLabSequencesTest {

    private static int nextIndex;

    private static StatsBombStore.Event ev(String type, String team, int minute, int second,
                                           double x, double y, Double endX, Double endY,
                                           String outcome) {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.index = nextIndex++;
        e.period = 1;
        e.minute = minute;
        e.second = second;
        e.type = type;
        e.team = team;
        e.player = "P";
        e.x = x;
        e.y = y;
        e.endX = endX;
        e.endY = endY;
        e.outcome = outcome == null ? "" : outcome;
        return e;
    }

    private static StatsBombStore.Event pass(String team, int minute, int second,
                                             double x, double endX) {
        return ev("Pass", team, minute, second, x, 40.0, endX, 40.0, "");
    }

    /**
     * Hand fixture, full stream. A sequence 1: recovery 20 → pass 25→35 → carry
     * 35→55 → pass 55→85 → shot 90 (0:00–0:18). B: one incomplete pass 30→20.
     * A sequence 2: pass 10→15, pass 15→18, clearance 18 (1:10–1:25).
     * A Pressure by B inside A sequence 1 must not break it.
     */
    private static List<StatsBombStore.Event> handFixture() {
        nextIndex = 0;
        List<StatsBombStore.Event> events = new ArrayList<>();
        events.add(ev("Ball Recovery", "A", 0, 0, 20, 40, null, null, ""));
        events.add(pass("A", 0, 5, 25, 35));
        events.add(ev("Pressure", "B", 0, 7, 40, 40, null, null, ""));
        events.add(ev("Carry", "A", 0, 10, 35, 40, 55.0, 40.0, ""));
        events.add(pass("A", 0, 15, 55, 85));
        events.add(ev("Shot", "A", 0, 18, 90, 40, null, null, "Saved"));
        events.add(ev("Pass", "B", 1, 0, 30, 40, 20.0, 40.0, "Incomplete"));
        events.add(pass("A", 1, 10, 10, 15));
        events.add(pass("A", 1, 20, 15, 18));
        events.add(ev("Clearance", "A", 1, 25, 18, 40, null, null, ""));
        return events;
    }

    @Test
    public void sequencesAreDerivedWithHandComputedShape() {
        MatchLabSequences.Report r = MatchLabSequences.build(
                handFixture(), "A", "B", "A", true);
        assertEquals(2, r.focusSequences.size());
        assertEquals(1, r.otherSequences.size());

        MatchLabSequences.Sequence s1 = r.focusSequences.get(0);
        assertEquals(2, s1.passes);
        assertEquals(5, s1.events);
        assertEquals(18.0, s1.durationSeconds, 0.001);
        assertEquals("defensive", s1.startZone);
        assertEquals("attacking", s1.endZone);
        assertTrue(s1.reachedFinalThird);
        assertTrue(s1.endedInShot);
        // (90 - 20) yards * 0.9144 / 18 s = 3.556 m/s.
        assertEquals(3.556, s1.directSpeed, 0.001);

        MatchLabSequences.Sequence s2 = r.focusSequences.get(1);
        assertEquals(2, s2.passes);
        assertEquals(15.0, s2.durationSeconds, 0.001);
        assertEquals("defensive → defensive", s2.zoneLine());
        assertFalse(s2.reachedFinalThird);
        // (18 - 10) * 0.9144 / 15 = 0.48768 m/s.
        assertEquals(0.48768, s2.directSpeed, 0.0001);

        // The incomplete B pass is its own one-pass sequence, speed undefined.
        assertEquals(1, r.otherSequences.get(0).passes);
        assertTrue(Double.isNaN(r.otherSequences.get(0).directSpeed));

        // Medians over A's two sequences: passes 2, duration (18+15)/2 = 16.5.
        assertEquals(2.0, r.medianPasses(), 0.001);
        assertEquals(16.5, r.medianDuration(), 0.001);
        assertEquals(0.5, r.reachedFinalThirdShare(), 0.001);
        assertEquals(0, r.speedExcluded());

        // Patterns: defensive→attacking once, defensive→defensive once.
        assertEquals(2, r.focusPatterns.size());
        assertEquals(1, r.focusPatterns.get(0).count);
    }

    @Test
    public void entriesAndProgressiveCountsComeFromStoredEvents() {
        MatchLabSequences.Report r = MatchLabSequences.build(
                handFixture(), "A", "B", "A", true);
        // Only the 55→85 pass crosses into the final third.
        assertEquals(1, r.focusEntries);
        assertEquals(0, r.otherEntries);
        // D-12: progressive starts outside defensive 40% (x>=48), so
        // 25->35 pass and 35->55 carry no longer count; 55->85 does.
        assertEquals(1, r.focusProgressivePasses);
        assertEquals(0, r.focusProgressiveCarries);
        assertEquals(0, r.otherProgressivePasses);
    }

    @Test
    public void tiltCountsFinalThirdTouchesOnlyAndStaysHonestWhenThin() {
        MatchLabSequences.Report r = MatchLabSequences.build(
                handFixture(), "A", "B", "A", true);
        // A final-third touches: the pass starting at 55 does not count (start
        // outside), the shot at 90 does. B: none. Base 1 < 20, so no share.
        assertEquals(1, r.focusFinalThirdTouches);
        assertEquals(0, r.otherFinalThirdTouches);
        assertFalse(r.tiltAvailable());
        assertTrue(Double.isNaN(r.focusTilt()));
        assertTrue(r.tiltReading().contains("Too thin"));
        assertTrue(r.tiltReading().contains("20 needed"));
    }

    @Test
    public void tiltShareAndMissionFromKnownTouchCounts() {
        nextIndex = 0;
        List<StatsBombStore.Event> events = new ArrayList<>();
        // 12 A touches and 8 B touches, all final third, all before minute 20.
        for (int i = 0; i < 12; i++) events.add(pass("A", 5, i, 90, 95));
        for (int i = 0; i < 8; i++) events.add(pass("B", 6, i, 88, 92));
        // Noise that must not count: a pressure and a midfield pass.
        events.add(ev("Pressure", "A", 7, 0, 95, 40, null, null, ""));
        events.add(pass("A", 7, 30, 50, 60));

        MatchLabSequences.Report r = MatchLabSequences.build(events, "A", "B", "A", true);
        assertEquals(20, r.tiltBase());
        assertTrue(r.tiltAvailable());
        assertEquals(0.6, r.focusTilt(), 0.001);
        assertEquals(0.6, r.focusEarlyTilt(), 0.001);
        assertTrue(r.tiltReading().contains("60% A"));
        assertTrue(r.tiltReading().contains("not pitch control"));

        MatchLabSequences.Mission m = MatchLabSequences.tiltMission(r);
        assertTrue(m.answerable());
        assertTrue(m.isCorrect("A tilted it"));
        assertFalse(m.isCorrect("B tilted it"));
        assertTrue(m.explain("B tilted it").contains("data disagrees"));
        assertTrue(m.explain("A tilted it").contains("matches the data"));
        assertTrue(MatchLabSequences.coachKChallenge(m, "A tilted it")
                .contains("Argue the other side"));
    }

    @Test
    public void trimmedSampleMakesSequencesUnavailableNeverReconstructed() {
        MatchLabSequences.Report r = MatchLabSequences.build(
                handFixture(), "A", "B", "A", false);
        assertTrue(r.focusSequences.isEmpty());
        assertFalse(r.sequencesAvailable());
        assertTrue(r.sequencesUnavailableReason().contains("trimmed sample"));
        // Counts of stored events still work on a sample.
        assertEquals(1, r.focusEntries);
        MatchLabSequences.Mission m = MatchLabSequences.profileMission(r);
        assertFalse(m.answerable());
        assertTrue(m.explain("A went direct").contains("cannot settle"));
    }

    @Test
    public void thinSequenceProfileIsUnavailableWithThresholdStated() {
        MatchLabSequences.Report r = MatchLabSequences.build(
                handFixture(), "A", "B", "A", true);
        assertFalse(r.sequencesAvailable());
        assertTrue(r.sequencesUnavailableReason().contains("Only 2 sequences"));
        assertTrue(r.sequencesUnavailableReason().contains("at least 10"));
    }

    /** 12 sequences of 6 passes + shot for A: build-up share 100%, median 6. */
    private static List<StatsBombStore.Event> buildUpFixture() {
        nextIndex = 0;
        List<StatsBombStore.Event> events = new ArrayList<>();
        for (int seq = 0; seq < 12; seq++) {
            for (int p = 0; p < 6; p++) {
                events.add(pass("A", seq * 2, p * 5, 10 + p * 10, 20 + p * 10));
            }
            events.add(ev("Shot", "A", seq * 2, 35, 85, 40, null, null, "Saved"));
        }
        return events;
    }

    @Test
    public void buildUpProfileMissionReadsPatient() {
        MatchLabSequences.Report r = MatchLabSequences.build(
                buildUpFixture(), "A", "B", "A", true);
        assertEquals(12, r.focusSequences.size());
        assertTrue(r.sequencesAvailable());
        assertEquals(6.0, r.medianPasses(), 0.001);
        assertEquals(1.0, r.buildUpShare(), 0.001);
        assertEquals(1.0, r.reachedFinalThirdShare(), 0.001);
        // Every sequence: defensive start (10) to attacking end (shot at 85).
        assertEquals(1, r.focusPatterns.size());
        assertEquals(12, r.focusPatterns.get(0).count);
        assertEquals("defensive", r.focusPatterns.get(0).startZone);
        assertEquals("attacking", r.focusPatterns.get(0).endZone);

        MatchLabSequences.Mission m = MatchLabSequences.profileMission(r);
        assertTrue(m.isCorrect("A built up patiently"));
        assertTrue(r.sequencesReading().contains("12 sequences"));
        assertEquals("A: 12 Sequenzen, Median 6 P\u00e4sse \u00fcber ",
                r.sequencesReading(true).substring(0, 37));
        assertTrue(!r.sequencesReading(true).contains("sequences, median"));
    }

    /** 12 sequences of 1 pass + shot for A: median 1, build-up share 0. */
    @Test
    public void directProfileMissionReadsDirect() {
        nextIndex = 0;
        List<StatsBombStore.Event> events = new ArrayList<>();
        for (int seq = 0; seq < 12; seq++) {
            events.add(pass("A", seq * 2, 0, 30, 70));
            events.add(ev("Shot", "A", seq * 2, 8, 75, 40, null, null, "Saved"));
        }
        MatchLabSequences.Report r = MatchLabSequences.build(events, "A", "B", "A", true);
        assertEquals(1.0, r.medianPasses(), 0.001);
        assertEquals(0.0, r.buildUpShare(), 0.001);
        MatchLabSequences.Mission m = MatchLabSequences.profileMission(r);
        assertTrue(m.isCorrect("A went direct"));
    }

    @Test
    public void nullAndEmptyInputsDegradeHonestly() {
        MatchLabSequences.Report r = MatchLabSequences.build(null, null, null, null, false);
        assertFalse(r.tiltAvailable());
        assertFalse(r.sequencesAvailable());
        assertTrue(r.tiltReading().contains("both teams"));
        assertTrue(Double.isNaN(MatchLabSequences.median(null)));
        assertEquals("—", MatchLabSequences.pct(Double.NaN));
    }

    @Test
    public void soloStageHasNoScaffoldingAndRubricScoresTheRead() {
        nextIndex = 0;
        java.util.List<StatsBombStore.Event> events = new ArrayList<>();
        for (int i = 0; i < 12; i++) events.add(pass("A", 30, i, 90, 95));
        for (int i = 0; i < 8; i++) events.add(pass("B", 31, i, 88, 92));
        MatchLabSequences.Report r = MatchLabSequences.build(events, "A", "B", "A", true);
        MatchLabSequences.Mission solo = MatchLabSequences.tiltSoloMission(r);
        assertEquals(MatchLabSequences.Mission.STAGE_SOLO, solo.stage);
        assertEquals("", solo.workedExample);
        assertTrue(solo.isCorrect("A tilted it"));
        assertTrue(solo.rubricLine("A tilted it").contains("read 1/1"));
        assertTrue(solo.rubricLine("B tilted it").contains("read 0/1"));
        assertTrue(solo.stageLabel().contains("Try on your own"));
    }

    @Test
    public void scaffoldingFadesWithRecordedEvidence() {
        assertFalse(MatchLabSequences.scaffoldingFaded(0));
        assertFalse(MatchLabSequences.scaffoldingFaded(1));
        assertTrue(MatchLabSequences.scaffoldingFaded(2));
        assertTrue(MatchLabSequences.scaffoldingFaded(9));
    }

    @Test
    public void soloProfileReadsOtherTeamUnaided() {
        // B: 12 direct sequences (1 pass + shot); A: none needed for the solo read.
        nextIndex = 0;
        java.util.List<StatsBombStore.Event> events = new ArrayList<>();
        for (int seq = 0; seq < 12; seq++) {
            events.add(pass("B", seq * 2, 0, 30, 70));
            events.add(ev("Shot", "B", seq * 2, 8, 75, 40, null, null, "Saved"));
        }
        MatchLabSequences.Report r = MatchLabSequences.build(events, "A", "B", "A", true);
        MatchLabSequences.Mission solo = MatchLabSequences.profileSoloMission(r);
        assertTrue(solo.answerable());
        assertTrue(solo.isCorrect("B went direct"));
        assertEquals("", solo.workedExample);
    }

    @Test
    public void directSpeedReadingStatesItsBaseAndGermanUsesCommasAndZones() {
        // buildUpFixture: 12 sequences, each 35 s, speed (85-10)*0.9144/35
        // = 1.959 m/s -> "2.0" EN, "2,0" DE; pattern defensive->attacking x12.
        MatchLabSequences.Report r = MatchLabSequences.build(
                buildUpFixture(), "A", "B", "A", true);
        assertEquals(12, r.speedDefined());
        assertTrue(r.sequencesReading().contains(
                "direct speed 2.0 m/s toward goal (median of 12 of 12 sequences"));
        String de = r.sequencesReading(true);
        assertTrue(de.indexOf("direkte Geschwindigkeit 2,0 m/s zum Tor (Median aus 12 von 12") >= 0);
        assertTrue(de.indexOf("2.0 m/s") < 0);
        assertTrue(de.indexOf("Abwehrzone \u2192 Angriffszone (12\u00d7)") >= 0);
        assertTrue(de.indexOf("defensive") < 0);
        assertTrue(de.indexOf("attacking") < 0);
    }

    @Test
    public void directSpeedWithheldWhenTooFewSequencesDefineIt() {
        nextIndex = 0;
        List<StatsBombStore.Event> events = new ArrayList<>();
        // 12 sequences for A, but only 2 last >= 3 s (pass->shot 10 s apart);
        // the other 10 end after 1 s, so their direct speed is undefined.
        // A median over those 2 must not be printed as a team profile.
        for (int seq = 0; seq < 12; seq++) {
            events.add(pass("A", seq, 0, 30, 60));
            events.add(ev("Shot", "A", seq, seq < 2 ? 10 : 1, 65, 40, null, null, "Saved"));
        }
        MatchLabSequences.Report r = MatchLabSequences.build(events, "A", "B", "A", true);
        assertEquals(12, r.focusSequences.size());
        assertEquals(2, r.speedDefined());
        assertEquals(10, r.speedExcluded());
        assertTrue(r.sequencesReading().contains(
                "direct speed withheld: only 2 of 12 sequences lasted at least 3s, "
                        + "5 are needed for a median"));
        assertTrue(r.sequencesReading().indexOf("m/s toward goal") < 0);
        assertTrue(r.sequencesReading(true).contains(
                "direkte Geschwindigkeit zur\u00fcckgehalten: nur 2 von 12 Sequenzen"));
        assertTrue(r.sequencesReading(true).indexOf("m/s zum Tor") < 0);
    }
}
