package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

/** The session debrief: evidence-only claims, the >= 2 observation guard,
    and adjustments that re-plan without touching the evidence.
    Pure Java — no Android, no org.json — so this runs as plain JUnit. */
public class DebriefPlanTest {

    private static DebriefPlan.Observation obs(String kind, String topic, String label, boolean strong) {
        return new DebriefPlan.Observation(kind, topic, label, strong);
    }

    @Test
    public void emptySessionClaimsNothing() {
        DebriefPlan.Debrief d = DebriefPlan.build(new ArrayList<DebriefPlan.Observation>(), null);
        assertEquals(0, d.observationCount);
        assertFalse(d.hasWeakness());
        assertEquals("", d.tomorrowFocus);
        assertTrue(d.evidenceNote.contains("No observations"));
    }

    @Test
    public void nullObservationsBuildAnEmptyDebrief() {
        assertFalse(DebriefPlan.build(null, null).hasWeakness());
    }

    @Test
    public void singleWeakObservationIsAWatchNotAWeakness() {
        List<DebriefPlan.Observation> obs = Arrays.asList(
                obs("retrieval", "l2-14", "Pressing auslösen", false),
                obs("retrieval", "l3-1", "Spielnah trainieren", true));
        DebriefPlan.Debrief d = DebriefPlan.build(obs, null);
        assertFalse(d.hasWeakness());
        assertEquals("", d.tomorrowFocus);
        assertTrue(d.pattern.contains("not a pattern"));
        assertTrue(d.strength.contains("Spielnah trainieren"));
        assertEquals(2, d.observationCount);
        assertEquals(1, d.strongCount);
        assertEquals(1, d.weakCount);
    }

    @Test
    public void twoWeakObservationsOnOneTopicClaimAWeakness() {
        List<DebriefPlan.Observation> obs = Arrays.asList(
                obs("retrieval", "l2-14", "Pressing auslösen", false),
                obs("quiz", "l2-14", "Pressing auslösen", false),
                obs("decision", "s1", "Situation 1", true));
        DebriefPlan.Debrief d = DebriefPlan.build(obs, null);
        assertTrue(d.hasWeakness());
        assertEquals(Arrays.asList("l2-14"), d.weakTopics);
        assertEquals("Pressing auslösen", d.tomorrowFocus);
        assertEquals("l2-14", d.tomorrowFocusId);
        assertTrue(d.weakness.contains("2 weak observations"));
        assertTrue(d.changeNext.contains("Pressing auslösen"));
        assertFalse(d.nextSteps.isEmpty());
    }

    @Test
    public void recurringWeakTopicCountsFromOneObservation() {
        List<DebriefPlan.Observation> obs = Arrays.asList(
                obs("retrieval", "l2-14", "Pressing auslösen", false));
        DebriefPlan.Debrief d = DebriefPlan.build(obs, Arrays.asList("l2-14"));
        assertTrue(d.hasWeakness());
        assertTrue(d.pattern.contains("Recurring"));
    }

    @Test
    public void recurringListWithoutAWeakObservationClaimsNothing() {
        List<DebriefPlan.Observation> obs = Arrays.asList(
                obs("retrieval", "l2-14", "Pressing auslösen", true));
        DebriefPlan.Debrief d = DebriefPlan.build(obs, Arrays.asList("l2-14"));
        assertFalse(d.hasWeakness());
    }

    @Test
    public void strengthNamesTheMostStrongTopic() {
        List<DebriefPlan.Observation> obs = Arrays.asList(
                obs("quiz", "l3-1", "Spielnah trainieren", true),
                obs("retrieval", "l3-1", "Spielnah trainieren", true),
                obs("retrieval", "l2-14", "Pressing auslösen", true));
        DebriefPlan.Debrief d = DebriefPlan.build(obs, null);
        assertTrue(d.strength.contains("Spielnah trainieren"));
        assertTrue(d.strength.contains("2 of 2"));
    }

    @Test
    public void moreAddsAnExtraStepAndKeepsTheEvidence() {
        DebriefPlan.Debrief built = DebriefPlan.build(Arrays.asList(
                obs("retrieval", "l2-14", "Pressing auslösen", false),
                obs("quiz", "l2-14", "Pressing auslösen", false)), null);
        DebriefPlan.Debrief adjusted = DebriefPlan.applyResponse(built, "more");
        assertEquals("more", adjusted.adjustedBy);
        assertEquals(built.observationCount, adjusted.observationCount);
        assertEquals(built.weakTopics, adjusted.weakTopics);
        assertEquals(built.tomorrowFocus, adjusted.tomorrowFocus);
        assertTrue(adjusted.nextSteps.get(0).contains("Extra"));
        assertEquals(built.nextSteps.size() + 1, adjusted.nextSteps.size());
        // The original is untouched.
        assertEquals("", built.adjustedBy);
    }

    @Test
    public void shorterSetsTheFifteenMinuteHint() {
        DebriefPlan.Debrief built = DebriefPlan.build(Arrays.asList(
                obs("retrieval", "l2-14", "Pressing auslösen", true)), null);
        DebriefPlan.Debrief adjusted = DebriefPlan.applyResponse(built, "shorter");
        assertEquals(15, adjusted.targetMinutesHint);
        assertEquals("shorter", adjusted.adjustedBy);
        assertEquals(built.observationCount, adjusted.observationCount);
    }

    @Test
    public void harderLiftsTheFocusButKeepsTheWeaknessRecorded() {
        DebriefPlan.Debrief built = DebriefPlan.build(Arrays.asList(
                obs("retrieval", "l2-14", "Pressing auslösen", false),
                obs("quiz", "l2-14", "Pressing auslösen", false)), null);
        assertTrue(built.hasWeakness());
        DebriefPlan.Debrief adjusted = DebriefPlan.applyResponse(built, "harder");
        assertEquals("", adjusted.tomorrowFocus);
        assertEquals("", adjusted.tomorrowFocusId);
        assertEquals(Arrays.asList("l2-14"), adjusted.weakTopics); // evidence untouched
        assertEquals(built.weakCount, adjusted.weakCount);
        assertTrue(adjusted.changeNext.contains("Harder"));
    }

    @Test
    public void disagreeContestsTheWeaknessInsteadOfDeletingIt() {
        DebriefPlan.Debrief built = DebriefPlan.build(Arrays.asList(
                obs("retrieval", "l2-14", "Pressing auslösen", false),
                obs("quiz", "l2-14", "Pressing auslösen", false)), null);
        DebriefPlan.Debrief adjusted = DebriefPlan.applyResponse(built, "disagree");
        assertEquals("disagree", adjusted.adjustedBy);
        assertTrue(adjusted.weakTopics.isEmpty());
        assertEquals(Arrays.asList("l2-14"), adjusted.contestedTopics);
        assertEquals("", adjusted.tomorrowFocus);
        assertTrue(adjusted.weakness.contains("Disputed"));
        assertTrue(adjusted.weakness.contains("not retrievable"));
        assertEquals(2, adjusted.weakCount); // the observations are still counted
        assertEquals(2, adjusted.observationCount);
    }

    @Test
    public void disagreeWithNoWeaknessChangesNothing() {
        DebriefPlan.Debrief built = DebriefPlan.build(Arrays.asList(
                obs("retrieval", "l2-14", "Pressing auslösen", true)), null);
        DebriefPlan.Debrief adjusted = DebriefPlan.applyResponse(built, "disagree");
        assertEquals("disagree", adjusted.adjustedBy);
        assertTrue(adjusted.contestedTopics.isEmpty());
    }

    @Test
    public void acceptAndUnknownRepliesLeaveThePlan() {
        DebriefPlan.Debrief built = DebriefPlan.build(Arrays.asList(
                obs("retrieval", "l2-14", "Pressing auslösen", false),
                obs("quiz", "l2-14", "Pressing auslösen", false)), null);
        assertEquals(built.nextSteps, DebriefPlan.applyResponse(built, "accept").nextSteps);
        assertEquals("", DebriefPlan.applyResponse(built, "nonsense").adjustedBy);
        assertEquals(built.nextSteps, DebriefPlan.applyResponse(built, "nonsense").nextSteps);
        assertNull(DebriefPlan.applyResponse(null, "more"));
    }

    @Test
    public void customChangeNeedsTenCharacters() {
        DebriefPlan.Debrief built = DebriefPlan.build(Arrays.asList(
                obs("retrieval", "l2-14", "Pressing auslösen", true)), null);
        DebriefPlan.Debrief shortText = DebriefPlan.applyCustomChange(built, "mehr");
        assertEquals("", shortText.adjustedBy);
        assertEquals(built.changeNext, shortText.changeNext);
        DebriefPlan.Debrief written = DebriefPlan.applyCustomChange(built,
                "Morgen erst die Pressing-Trigger auf dem Board skizzieren.");
        assertEquals("custom", written.adjustedBy);
        assertEquals("Morgen erst die Pressing-Trigger auf dem Board skizzieren.", written.changeNext);
        assertEquals(built.observationCount, written.observationCount);
        assertNull(DebriefPlan.applyCustomChange(null, "Morgen erst die Pressing-Trigger."));
    }

    @Test
    public void reviewChangeNextCarriesWhenNoWeakness() {
        DebriefPlan.Debrief built = DebriefPlan.build(Arrays.asList(
                obs("retrieval", "l2-14", "Pressing auslösen", true)), null);
        assertFalse(built.hasWeakness());
        DebriefPlan.Debrief carried = DebriefPlan.withReviewChangeNext(built,
                "Nächstes Mal zuerst die Trigger auf dem Board festhalten.");
        assertTrue(carried.changeNext.contains("Aus deinem Session-Review:"));
        assertTrue(carried.changeNext.contains("Trigger auf dem Board"));
        assertEquals(built.observationCount, carried.observationCount);
        assertEquals(built.strength, carried.strength);
        // The built debrief is untouched: withReviewChangeNext returns a copy.
        assertFalse(built.changeNext.contains("Session-Review"));
    }

    @Test
    public void reviewChangeNextNeverOverridesAWeakness() {
        DebriefPlan.Debrief built = DebriefPlan.build(Arrays.asList(
                obs("retrieval", "l2-14", "Pressing auslösen", false),
                obs("quiz", "l2-14", "Pressing auslösen", false)), null);
        assertTrue(built.hasWeakness());
        DebriefPlan.Debrief kept = DebriefPlan.withReviewChangeNext(built,
                "Nächstes Mal zuerst die Trigger auf dem Board festhalten.");
        assertEquals(built.changeNext, kept.changeNext);
    }

    @Test
    public void reviewChangeNextIgnoresEmptyText() {
        DebriefPlan.Debrief built = DebriefPlan.build(new ArrayList<DebriefPlan.Observation>(), null);
        assertEquals(built.changeNext, DebriefPlan.withReviewChangeNext(built, "").changeNext);
        assertEquals(built.changeNext, DebriefPlan.withReviewChangeNext(built, null).changeNext);
        assertNull(DebriefPlan.withReviewChangeNext(null, "Nächstes Mal anders."));
    }

    // --- P0-7 guard 2: a pattern needs two days or two surfaces -----------------

    @Test
    public void twoWeakObservationsThroughTheSameSurfaceAreAWeaknessNotAPattern() {
        DebriefPlan.Debrief d = DebriefPlan.build(Arrays.asList(
                obs("retrieval", "l2-14", "Pressing auslösen", false),
                obs("retrieval", "l2-14", "Pressing auslösen", false)), null);
        assertTrue("guard 1 still holds: two observations are a weakness", d.hasWeakness());
        assertEquals(Arrays.asList("l2-14"), d.weakTopics);
        assertFalse("one surface twice is not a pattern", d.pattern.contains("not chance"));
        assertTrue(d.pattern.contains("not a pattern"));
        assertTrue("the debrief says which door the evidence came through",
                d.pattern.contains("Abruf"));
        assertFalse("the planner is not told to change the plan on a single surface",
                d.pattern.contains("Wiederholt am selben Tag"));
    }

    @Test
    public void twoWeakObservationsOnTwoSurfacesClaimAPatternOnOneDay() {
        DebriefPlan.Debrief d = DebriefPlan.build(Arrays.asList(
                obs("retrieval", "l2-14", "Pressing auslösen", false),
                obs("decision", "l2-14", "Pressing auslösen", false)), null);
        assertTrue(d.pattern.contains("Wiederholt am selben Tag"));
        assertTrue(d.pattern.contains("mehreren Wegen"));
        assertTrue(d.pattern.contains("Abruf"));
        assertTrue(d.pattern.contains("Entscheidung"));
        assertTrue(d.pattern.contains("not chance"));
    }

    @Test
    public void aSecondDayClaimsAPatternFromASingleWeakObservation() {
        DebriefPlan.Debrief d = DebriefPlan.build(Arrays.asList(
                obs("retrieval", "l2-14", "Pressing auslösen", false)), Arrays.asList("l2-14"));
        assertTrue(d.hasWeakness());
        assertTrue(d.pattern.contains("Recurring"));
        assertTrue(d.pattern.contains("several days"));
    }

    @Test
    public void threeWeakObservationsOnOneSurfaceAreStillNotAPattern() {
        DebriefPlan.Debrief d = DebriefPlan.build(Arrays.asList(
                obs("quiz", "l2-14", "Pressing auslösen", false),
                obs("quiz", "l2-14", "Pressing auslösen", false),
                obs("quiz", "l2-14", "Pressing auslösen", false)), null);
        assertTrue(d.hasWeakness());
        assertFalse("three looks through one door are still one surface",
                d.pattern.contains("not chance"));
    }
}
