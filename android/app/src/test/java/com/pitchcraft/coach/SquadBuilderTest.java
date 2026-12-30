package com.pitchcraft.coach;

import org.junit.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Lane S2 squad-building logic: role-fit costs, chemistry, budget enforcement,
 * fatigue/injury progression, youth growth, and the guided→own fade rule.
 * Pure logic only — no Android, no org.json — so it runs on a plain JVM and in CI.
 */
public class SquadBuilderTest {

    private static SquadBuilder.Player player(String id) {
        SquadBuilder.Player p = SquadBuilder.byId(id);
        assertNotNull("pool player " + id, p);
        return p;
    }

    // ---- Role fit: wrong profile visibly costs ----

    @Test
    public void naturalRoleFitsBetterThanWrongGroup() {
        SquadBuilder.Slot st = SquadBuilder.slotById("ST");
        SquadBuilder.Slot lcb = SquadBuilder.slotById("LCB");
        int ulfAtNine = SquadBuilder.fit(player("ulf"), st);
        int ulfAtCb = SquadBuilder.fit(player("ulf"), lcb);
        assertTrue("target nine at nine fits: " + ulfAtNine, ulfAtNine >= 75);
        assertTrue("same player at centre-back costs visibly: " + ulfAtCb, ulfAtCb < ulfAtNine - 15);
    }

    @Test
    public void keeperOutfieldSwapIsHeavilyPenalised() {
        int ardenAtNine = SquadBuilder.fit(player("arden"), SquadBuilder.slotById("ST"));
        assertTrue("keeper at nine: " + ardenAtNine, ardenAtNine < 55);
        assertTrue(SquadBuilder.fitReason(player("arden"), SquadBuilder.slotById("ST"))
                .contains("out of position group"));
    }

    @Test
    public void fitReasonNamesTheDemandGap() {
        String reason = SquadBuilder.fitReason(player("bex"), SquadBuilder.slotById("GK"));
        assertTrue(reason, reason.contains("Sweeper keeper asks most for"));
    }

    // ---- Chemistry: complementary helps, duplicated clashes ----

    @Test
    public void widthPlusInsideIsPositiveChemistry() {
        SquadBuilder.Link l = SquadBuilder.chemistry(
                SquadBuilder.slotById("LB"), player("corin"),
                SquadBuilder.slotById("LW"), player("quim"));
        assertTrue(l.text, l.delta > 0);
    }

    @Test
    public void twoWidthPlayersClash() {
        SquadBuilder.Link l = SquadBuilder.chemistry(
                SquadBuilder.slotById("LB"), player("corin"),
                SquadBuilder.slotById("LW"), player("soren"));
        assertTrue(l.text, l.delta < 0);
    }

    @Test
    public void creatorNeedsProtection() {
        SquadBuilder.Link protectedLink = SquadBuilder.chemistry(
                SquadBuilder.slotById("DM"), player("luca"),
                SquadBuilder.slotById("RCM"), player("noor"));
        SquadBuilder.Link exposed = SquadBuilder.chemistry(
                SquadBuilder.slotById("LCM"), player("noor"),
                SquadBuilder.slotById("RCM"), player("yara"));
        assertTrue(protectedLink.text, protectedLink.delta > 0);
        assertTrue(exposed.text, exposed.delta < 0);
    }

    // ---- Budget enforcement ----

    @Test
    public void workedExampleIsCompleteAndWithinBudget() {
        SquadBuilder.Analysis an = SquadBuilder.analyse(SquadBuilder.workedExampleXi());
        assertTrue("complete", an.complete);
        assertFalse("wages " + an.wageTotal, an.overWageCap);
        assertFalse("fees " + an.feeTotal, an.overFeeBudget);
        assertTrue(an.valid());
        assertTrue("youth pathway open", an.youthStarters >= 2);
    }

    @Test
    public void elevenStarsBlowTheBudget() {
        Map<String, String> xi = new LinkedHashMap<>();
        xi.put("GK", "arden"); xi.put("LB", "corin"); xi.put("LCB", "halle"); xi.put("RCB", "juno");
        xi.put("RB", "esme"); xi.put("DM", "kaito"); xi.put("LCM", "mira"); xi.put("RCM", "noor");
        xi.put("LW", "quim"); xi.put("ST", "vera"); xi.put("RW", "tara");
        SquadBuilder.Analysis an = SquadBuilder.analyse(xi);
        assertTrue(an.complete);
        assertTrue("over wage cap " + an.wageTotal, an.overWageCap);
        assertTrue("over fee budget " + an.feeTotal, an.overFeeBudget);
        assertFalse(an.valid());
        boolean budgetPrompt = false;
        for (String issue : an.issues) if (issue.contains("cap") || issue.contains("budget")) budgetPrompt = true;
        assertTrue("budget trade-off is prompted, not silent", budgetPrompt);
    }

    @Test
    public void incompleteOrDuplicateXiIsNotValid() {
        Map<String, String> xi = SquadBuilder.workedExampleXi();
        xi.remove("ST");
        assertFalse(SquadBuilder.analyse(xi).complete);
        Map<String, String> dup = SquadBuilder.workedExampleXi();
        dup.put("RW", "quim"); // same player twice
        assertFalse(SquadBuilder.analyse(dup).complete);
    }

    @Test
    public void noWidthIsFlaggedAsAQuestion() {
        Map<String, String> xi = SquadBuilder.workedExampleXi();
        xi.put("LB", "juno"); // fast but no width trait — pace alone is not width
        xi.put("LW", "quim");  // inside forward
        SquadBuilder.Analysis an = SquadBuilder.analyse(xi);
        boolean flagged = false;
        for (String issue : an.issues) if (issue.contains("left side has no width")) flagged = true;
        assertTrue("width issue prompted: " + an.issues, flagged);
    }

    @Test
    public void xiSerialisationRoundTrips() {
        Map<String, String> xi = SquadBuilder.workedExampleXi();
        Map<String, String> back = SquadBuilder.parseXi(SquadBuilder.serializeXi(xi));
        assertEquals(xi, back);
        assertTrue(SquadBuilder.parseXi("nonsense;;GK=ghost").isEmpty());
    }

    // ---- Prediction vs evidence ----

    @Test
    public void predictionVerdictReadsEvidenceBack() {
        SquadBuilder.Prediction pred = new SquadBuilder.Prediction("left", "right");
        SquadBuilder.OutcomeEvidence ev = new SquadBuilder.OutcomeEvidence(6, 2, 1, 1, 2, 5);
        String verdict = SquadBuilder.predictionVerdict(pred, ev);
        assertTrue(verdict, verdict.contains("Both calls matched"));
        String missed = SquadBuilder.predictionVerdict(
                new SquadBuilder.Prediction("right", "left"), ev);
        assertTrue(missed, missed.contains("Neither call matched"));
        assertTrue(SquadBuilder.predictionVerdict(null, ev).contains("No prediction"));
    }

    // ---- Week-to-week: fatigue, injury, youth ----

    @Test
    public void fatigueAccumulatesAndRestRecovers() {
        SquadWeek.PlayerState s = new SquadWeek.PlayerState("mira");
        Random rng = new Random(7);
        for (int week = 0; week < 4; week++)
            SquadWeek.advanceWeek(s, 90, 1.0, 0.2, rng);
        assertTrue("fatigue after 4 full weeks: " + s.fatigue, s.fatigue >= 70);
        int before = s.fatigue;
        SquadWeek.advanceWeek(s, 0, 0, 0, rng);
        assertTrue("rest recovers", s.fatigue < before);
    }

    @Test
    public void exhaustedPlayerRisksInjuryDeterministically() {
        boolean injured = false;
        for (long seed = 0; seed < 40 && !injured; seed++) {
            SquadWeek.PlayerState s = new SquadWeek.PlayerState("pia");
            s.fatigue = 100;
            List<String> events = SquadWeek.advanceWeek(s, 90, 1.0, 0, new Random(seed * 7919 + 13));
            if (!s.available()) {
                injured = true;
                assertTrue(s.injuredWeeks >= 1 && s.injuredWeeks <= 4);
                assertFalse(events.isEmpty());
                // Weeks out tick down and restore availability.
                for (int i = 0; i < 5 && !s.available(); i++)
                    SquadWeek.advanceWeek(s, 0, 0, 0, new Random(seed * 7919 + 13));
                assertTrue(s.available());
            }
        }
        assertTrue("some seed injures a spent player", injured);
    }

    @Test
    public void youthGrowsWithMinutesAndStagnatesWhenBlocked() {
        SquadWeek.PlayerState playing = new SquadWeek.PlayerState("fen");
        Random rng = new Random(3);
        for (int week = 0; week < 8; week++)
            SquadWeek.advanceWeek(playing, 90, 0.7, 0.3, rng);
        assertTrue("minutes grow youth: bonus " + playing.attributeBonus, playing.attributeBonus >= 1);
        assertEquals(0, playing.blockedWeeks);

        SquadWeek.PlayerState blocked = new SquadWeek.PlayerState("wren");
        List<String> events = new ArrayList<>();
        for (int week = 0; week < 4; week++)
            events.addAll(SquadWeek.advanceWeek(blocked, 0, 0, 0, rng));
        assertEquals(4, blocked.blockedWeeks);
        assertEquals(0, blocked.attributeBonus);
        boolean pathwayFlagged = false;
        for (String e : events) if (e.contains("pathway is blocked")) pathwayFlagged = true;
        assertTrue("blocked pathway is named", pathwayFlagged);
    }

    @Test
    public void playerStateSerialisationRoundTrips() {
        SquadWeek.PlayerState s = new SquadWeek.PlayerState("otto");
        s.form = 1.25; s.fatigue = 55; s.injuredWeeks = 2; s.minutesSeason = 720;
        s.growthPoints = 3; s.blockedWeeks = 1; s.attributeBonus = 2;
        SquadWeek.PlayerState back = SquadWeek.PlayerState.parse(s.serialize());
        assertNotNull(back);
        assertEquals("otto", back.playerId);
        assertEquals(55, back.fatigue);
        assertEquals(2, back.injuredWeeks);
        assertEquals(720, back.minutesSeason);
        assertEquals(2, back.attributeBonus);
        assertTrue(SquadWeek.PlayerState.parse("ghost,0,0,0,0,0,0,0") == null);
    }

    @Test
    public void injuryCrisisIsDetected() {
        List<SquadWeek.PlayerState> states = new ArrayList<>();
        for (String id : new String[]{"arden", "corin", "halle"}) {
            SquadWeek.PlayerState s = new SquadWeek.PlayerState(id);
            s.injuredWeeks = 2;
            states.add(s);
        }
        assertTrue(SquadWeek.injuryCrisis(states));
        assertFalse(SquadWeek.squadWarnings(states).isEmpty());
    }

    // ---- Three stages: fade rule + debrief ----

    private static KeyValueStore mapStore() {
        final Map<String, String> map = new HashMap<>();
        return new KeyValueStore() {
            public String get(String key, String fallback) {
                String v = map.get(key);
                return v == null ? fallback : v;
            }
            public void put(String key, String value) { map.put(key, value); }
        };
    }

    @Test
    public void fadeRuleGuidedThenFadingThenOwn() {
        KeyValueStore store = mapStore();
        // New decision type starts GUIDED (first transfer window / injury crisis rule).
        assertEquals(SquadLearning.Stage.GUIDED,
                SquadLearning.stageFor(SquadLearning.loadEvidence(store).get(SquadLearning.TRANSFER)));
        for (int i = 0; i < 3; i++)
            SquadLearning.recordDecision(store, SquadLearning.BUILD_XI, 4.0);
        assertEquals(SquadLearning.Stage.FADING,
                SquadLearning.stageFor(SquadLearning.loadEvidence(store).get(SquadLearning.BUILD_XI)));
        for (int i = 0; i < 7; i++)
            SquadLearning.recordDecision(store, SquadLearning.BUILD_XI, 4.0);
        assertEquals(SquadLearning.Stage.OWN,
                SquadLearning.stageFor(SquadLearning.loadEvidence(store).get(SquadLearning.BUILD_XI)));
        // Other types still guided — guidance returns for the new decision type.
        assertEquals(SquadLearning.Stage.GUIDED,
                SquadLearning.stageFor(SquadLearning.loadEvidence(store).get(SquadLearning.INJURY_CRISIS)));
    }

    @Test
    public void ownRequiresRubricThresholdNotJustCount() {
        KeyValueStore store = mapStore();
        for (int i = 0; i < 12; i++)
            SquadLearning.recordDecision(store, SquadLearning.ROTATION, 2.0);
        assertEquals("12 scored but weak rubric stays FADING",
                SquadLearning.Stage.FADING,
                SquadLearning.stageFor(SquadLearning.loadEvidence(store).get(SquadLearning.ROTATION)));
    }

    @Test
    public void debriefScoresBuildAndChallengesWeakest() {
        SquadLearning.Debrief d = SquadLearning.debrief(
                SquadBuilder.workedExampleXi(),
                new SquadBuilder.Prediction("left", "centre"), null, "12 Dec 2026");
        assertEquals(5, d.rubricLines.size());
        assertTrue("rubric average sane: " + d.rubricAverage,
                d.rubricAverage > 2.5 && d.rubricAverage <= 5);
        assertTrue(d.coachKChallenge, d.coachKChallenge.startsWith("Coach K:"));
        assertTrue(d.portfolioEntry, d.portfolioEntry.contains("predicted strength left"));
    }

    @Test
    public void guidedPromptsAndWorkedExampleExist() {
        List<String> prompts = SquadLearning.guidedPrompts(
                SquadBuilder.analyse(SquadBuilder.workedExampleXi()));
        assertFalse(prompts.isEmpty());
        assertTrue(prompts.size() <= 3);
        assertTrue(SquadLearning.workedExample().size() >= 5);
        String impact = SquadLearning.predictedImpact(
                SquadBuilder.workedExampleXi(), "ST", "vera");
        assertTrue(impact, impact.contains("fit"));
    }

    @Test
    public void portfolioAppendsAndCaps() {
        KeyValueStore store = mapStore();
        for (int i = 0; i < 55; i++) SquadLearning.appendPortfolio(store, "entry " + i);
        List<String> portfolio = SquadLearning.portfolio(store);
        assertEquals(50, portfolio.size());
        assertEquals("entry 54", portfolio.get(portfolio.size() - 1));
    }
}
