package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Audit signature loop pure logic (14 Dec 2026): rail gap maths, pitch
 * chapter advance, PDF report from the Plan, debrief answer stored.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SignatureLoopTest {

    private static SessionDesignEngine.Step step(String name, int minutes,
                                                 Integer players, String... points) {
        SessionDesignEngine.Step s = new SessionDesignEngine.Step();
        s.name = name;
        s.minutes = minutes;
        s.players = players;
        s.label = "Block";
        for (String p : points) s.points.add(p);
        return s;
    }

    private static SessionDesignEngine.Plan plan90() {
        SessionDesignEngine.Plan plan = new SessionDesignEngine.Plan();
        plan.steps.add(step("Rondo under pressure", 15, 16, "Scan before it arrives"));
        plan.steps.add(step("Wave game", 25, 16, "First pass forward"));
        plan.steps.add(step("Full game", 35, 16));
        return plan; // 75 of 90: 15 unallocated
    }

    @Test
    public void briefSanitisesStoredValues() {
        assertEquals("u15", SignatureLoop.saneBand("nope"));
        assertEquals("u11", SignatureLoop.saneBand("u11"));
        assertEquals(90, SignatureLoop.saneChoice(90, SignatureLoop.MINUTE_OPTIONS, 75));
        assertEquals(75, SignatureLoop.saneChoice(42, SignatureLoop.MINUTE_OPTIONS, 75));
        assertTrue(SignatureLoop.briefLine("u15", 16, 90).contains("16"));
        assertTrue(SignatureLoop.briefLine("u15", 16, 90).endsWith("90"));
    }

    @Test
    public void railGapIsAVisibleSegment() {
        java.util.List<SignatureLoop.Segment> segs =
                SignatureLoop.railSegments(plan90(), 90);
        assertEquals(4, segs.size());
        SignatureLoop.Segment gap = segs.get(3);
        assertTrue(gap.gap);
        assertFalse(gap.over);
        assertEquals(15, gap.minutes);
        int sum = 0;
        for (SignatureLoop.Segment s : segs) sum += s.minutes;
        assertEquals(90, sum);
        assertEquals(15, SignatureLoop.unallocated(plan90(), 90));
    }

    @Test
    public void railOverTargetIsItsOwnTail() {
        SessionDesignEngine.Plan plan = plan90();
        plan.steps.get(2).minutes = 60; // 100 of 90
        java.util.List<SignatureLoop.Segment> segs =
                SignatureLoop.railSegments(plan, 90);
        SignatureLoop.Segment tail = segs.get(segs.size() - 1);
        assertTrue(tail.over);
        assertEquals(10, tail.minutes);
        assertEquals(-10, SignatureLoop.unallocated(plan, 90));
    }

    @Test
    public void railExactAndNoTargetHaveNoGap() {
        assertEquals(3, SignatureLoop.railSegments(plan90(), 75).size());
        assertEquals(3, SignatureLoop.railSegments(plan90(), 0).size());
        float[] shares = SignatureLoop.segmentShares(
                SignatureLoop.railSegments(plan90(), 90));
        float sum = 0;
        for (float f : shares) sum += f;
        assertEquals(1f, sum, 0.01f);
    }

    @Test
    public void pitchChapterAdvanceClamps() {
        assertEquals(1, SignatureLoop.advance(0, 1, 3));
        assertEquals(2, SignatureLoop.advance(2, 1, 3));
        assertEquals(0, SignatureLoop.advance(0, -1, 3));
        assertTrue(SignatureLoop.isLastChapter(2, 3));
        assertFalse(SignatureLoop.isLastChapter(1, 3));
    }

    @Test
    public void cueAndSetupComeFromTheStep() {
        SessionDesignEngine.Step s = step("Rondo", 15, 16, "Scan first", "Open hips");
        s.coachExtra.put("area", "20 x 15");
        assertEquals("Scan first", SignatureLoop.cue(s));
        assertEquals("16 players \u00b7 20 x 15", SignatureLoop.setupLine(s));
        SessionDesignEngine.Step bare = step("Game", 20, null);
        bare.detail = "Keep the width\nthen play forward";
        assertEquals("Keep the width", SignatureLoop.cue(bare));
        assertEquals("", SignatureLoop.setupLine(bare));
    }

    @Test
    public void pdfReportIsBuiltFromThePlan() {
        SessionDesignEngine.Input in = new SessionDesignEngine.Input();
        in.problem = "We lose it under pressure";
        in.band = "u15";
        in.squad = 16;
        in.minutes = 90;
        String report = SignatureLoop.report(plan90(), in);
        assertTrue(report.contains("We lose it under pressure"));
        assertTrue(report.contains("Total: 75 min of 90 min target"));
        assertTrue(report.contains("1. Rondo under pressure \u2014 15 min (from 0')"));
        assertTrue(report.contains("Setup: 16 players"));
        assertTrue(report.contains("Cue: Scan before it arrives"));
        assertTrue(report.contains("Unallocated: 15 min"));
    }

    @Test
    public void debriefAnswerStoredAndReplacedNotStacked() {
        SessionDesignEngine.Plan plan = plan90();
        plan.coachReflection = "Width held late.";
        String next = SignatureLoop.applyDebriefAnswer(
                plan, "Partly", "We lose it under pressure");
        assertEquals("We lose it under pressure", next);
        assertEquals("Partly", SignatureLoop.debriefAnswer(plan));
        assertTrue(plan.coachReflection.contains("Width held late."));
        SignatureLoop.applyDebriefAnswer(plan, "Yes", "We lose it under pressure");
        assertEquals("Yes", SignatureLoop.debriefAnswer(plan));
        int occurrences = plan.coachReflection.split("Did it hold").length - 1;
        assertEquals(1, occurrences);
        assertEquals("", SignatureLoop.applyDebriefAnswer(plan, "Maybe", "x"));
        assertEquals("Yes", SignatureLoop.debriefAnswer(plan));
    }

    @Test
    public void timerLabelReadsAtGlance() {
        assertEquals("0:00 / 15:00", SignatureLoop.timerLabel(0, 15));
        assertEquals("7:05 / 15:00", SignatureLoop.timerLabel(425, 15));
        assertEquals("1:00", SignatureLoop.timerLabel(60, 0));
    }
}
