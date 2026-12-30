package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** P0-7 item 2: every debrief weakness carries one cause and the rival that was
    considered and rejected, both derived from the session's own scored
    observations. Reads org.json for the stored block, so it runs under the
    Robolectric runner like the other store tests. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DebriefAttributionTest {

    private static DebriefPlan.Observation obs(String kind, String topic, boolean strong) {
        return new DebriefPlan.Observation(kind, topic, "Thema " + topic, strong);
    }

    @Test
    public void strongQuizBesideAWeakRetrievalBlamesTheRetrievalNotTheKnowledge() {
        List<DebriefPlan.Observation> o = Arrays.asList(
                obs("quiz", "l1-1", true),
                obs("retrieval", "l1-1", false),
                obs("retrieval", "l1-1", false));
        DebriefAttribution.Attribution a =
                DebriefAttribution.propose("2026-12-06", "l1-1", "Abwehr kompakt", o);
        assertTrue(a.present());
        assertEquals(DebriefAttribution.CAUSE_RETRIEVAL, a.cause.id);
        assertEquals("Abwehr kompakt", a.topicLabel);
        assertNotNull("a rival explanation is always named", a.rival);
        assertNotEquals(a.cause.id, a.rival.id);
        assertFalse("the rival carries the line that set it aside", a.rejectedWhy.isEmpty());
        assertTrue(a.describe().contains("Verworfen:"));
    }

    @Test
    public void weakDecisionsWithoutQuizEvidenceBlameTimePressure() {
        List<DebriefPlan.Observation> o = Arrays.asList(
                obs("decision", "s1", false),
                obs("decision", "s1", false));
        DebriefAttribution.Attribution a =
                DebriefAttribution.propose("2026-12-06", "s1", "Gegenpressen", o);
        assertEquals(DebriefAttribution.CAUSE_PRESSURE, a.cause.id);
        assertEquals(DebriefAttribution.CAUSE_CHANCE, a.rival.id);
    }

    @Test
    public void aSingleObservationCannotClaimMoreThanTooFewContacts() {
        List<DebriefPlan.Observation> o = Arrays.asList(obs("retrieval", "l1-1", false));
        DebriefAttribution.Attribution a =
                DebriefAttribution.propose("2026-12-06", "l1-1", "Aufbau", o);
        assertEquals(DebriefAttribution.CAUSE_TOO_FEW, a.cause.id);
        assertNotNull(a.rival);
    }

    @Test
    public void aRepeatedWeaknessRejectsChance() {
        List<DebriefPlan.Observation> o = Arrays.asList(
                obs("retrieval", "l1-1", false),
                obs("decision", "l1-1", false));
        List<DebriefAttribution.Cause> causes = DebriefAttribution.candidates(o, "l1-1");
        DebriefAttribution.Cause chance = null;
        for (DebriefAttribution.Cause c : causes) {
            if (DebriefAttribution.CAUSE_CHANCE.equals(c.id)) chance = c;
        }
        assertNotNull(chance);
        assertTrue("two weak observations are not dismissed as chance",
                chance.refute.contains("several"));
        assertNotEquals(DebriefAttribution.CAUSE_CHANCE, causes.get(0).id);
    }

    @Test
    public void choosingAnotherCauseSwapsItAndKeepsTheStrongestRival() {
        List<DebriefPlan.Observation> o = Arrays.asList(
                obs("quiz", "l1-1", true),
                obs("retrieval", "l1-1", true),
                obs("decision", "l1-1", false));
        DebriefAttribution.Attribution a =
                DebriefAttribution.propose("2026-12-06", "l1-1", "Umschalten", o);
        List<DebriefAttribution.Cause> causes = DebriefAttribution.candidates(o, "l1-1");
        DebriefAttribution.Attribution changed =
                DebriefAttribution.choose(a, DebriefAttribution.CAUSE_PRESSURE, causes);
        assertEquals(DebriefAttribution.CAUSE_PRESSURE, changed.cause.id);
        assertNotNull(changed.rival);
        assertNotEquals(changed.cause.id, changed.rival.id);
        // The proposal itself is untouched — the learner's change is a copy.
        assertNotEquals(a.cause.id, changed.cause.id);
        // An unknown cause changes nothing.
        assertSame(changed, DebriefAttribution.choose(changed, "nonsense", causes));
    }

    @Test
    public void noObservationsOrNoTopicMeansNoCauseIsClaimed() {
        DebriefAttribution.Attribution a = DebriefAttribution.propose("2026-12-06",
                "l1-1", "Aufbau", new ArrayList<DebriefPlan.Observation>());
        assertFalse("no evidence, no cause", a.present());
        assertFalse(DebriefAttribution.propose("2026-12-06", "", "", null).present());
    }

    @Test
    public void attributionSurvivesJsonAndRejectsIncompleteBlocks() {
        List<DebriefPlan.Observation> o = Arrays.asList(
                obs("quiz", "l1-1", true),
                obs("retrieval", "l1-1", false));
        DebriefAttribution.Attribution a =
                DebriefAttribution.propose("2026-12-06", "l1-1", "Abwehr", o);
        JSONObject json = a.toJson();
        DebriefAttribution.Attribution back = DebriefAttribution.fromJson(json);
        assertNotNull(back);
        assertEquals(a.cause.id, back.cause.id);
        assertEquals(a.cause.label, back.cause.label);
        assertEquals(a.rival.id, back.rival.id);
        assertEquals(a.rejectedWhy, back.rejectedWhy);

        assertNull(DebriefAttribution.fromJson(new JSONObject()));
        assertNull(DebriefAttribution.fromJson(null));
    }
}
