package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Practice from a clip (3 Dec 2026): drills derived from the logged events near a clip, the
 * what-happens-next quiz, and the decision to defend — all pure logic over the coach's own log.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ClipPracticeTest {

    private MatchDataReport.Event event(String type, String team, String zone, int minute) {
        return new MatchDataReport.Event(type, team, zone, minute);
    }

    private List<MatchDataReport.Event> near() {
        List<MatchDataReport.Event> out = new ArrayList<>();
        out.add(event("shot", "them", "final third", 61));
        out.add(event("shot", "them", "final third", 63));
        out.add(event("pass", "them", "middle", 65));
        return out;
    }

    @Test
    public void dominantEventNamesTheDrill() {
        ClipPractice.Drill drill = ClipPractice.deriveDrill(near(), 63);
        assertTrue(drill.title.contains("shot"));
        assertTrue(drill.source.contains("2"));
        assertFalse(drill.checkableOutcome.isEmpty());
        assertFalse(drill.setup.isEmpty());
        assertFalse(drill.reps.isEmpty());
    }

    @Test
    public void ourShotIsAFinishingDrillNotADefendingDrill() {
        List<MatchDataReport.Event> ours = new ArrayList<>();
        ours.add(event("shot", "us", "final third", 63));
        ours.add(event("shot", "us", "final third", 65));
        ClipPractice.Drill drill = ClipPractice.deriveDrill(ours, 63);
        assertTrue(drill.title.contains("Finish"));
    }

    @Test
    public void turnoverNearTheClipIsATransitionDrill() {
        List<MatchDataReport.Event> turnovers = new ArrayList<>();
        turnovers.add(event("turnover", "us", "middle", 60));
        turnovers.add(event("turnover", "us", "middle", 62));
        ClipPractice.Drill drill = ClipPractice.deriveDrill(turnovers, 63);
        assertTrue(drill.title.contains("five seconds"));
    }

    @Test
    public void noUsableEventsStillProducesADrill() {
        ClipPractice.Drill empty = ClipPractice.deriveDrill(new ArrayList<MatchDataReport.Event>(), 63);
        assertEquals("Recreate the moment", empty.title);
        assertTrue(empty.checkableOutcome.contains("3 times out of 5"));
        ClipPractice.Drill none = ClipPractice.deriveDrill(null, 0);
        assertEquals("Recreate the moment", none.title);
    }

    @Test
    public void unknownEventTypeFallsBackToRecreatingIt() {
        // "throw-in" is NOT an unknown type — the throw branch covers it ("Quick throw, keep
        // it"), so it cannot exercise the fallback. A dummy run matches no branch.
        List<MatchDataReport.Event> odd = new ArrayList<>();
        odd.add(event("dummy-run", "us", "middle", 63));
        ClipPractice.Drill drill = ClipPractice.deriveDrill(odd, 63);
        assertTrue(drill.title.contains("dummy-run"));
        assertTrue(drill.checkableOutcome.contains("3 times out of 5"));
    }

    @Test
    public void nextEventIsTheFirstLoggedAfterTheClip() throws Exception {
        JSONArray log = new JSONArray();
        for (int m : new int[]{60, 63, 70, 71}) {
            JSONObject o = new JSONObject();
            o.put("type", m == 70 ? "shot" : "pass");
            o.put("team", "them");
            o.put("zone", "middle");
            o.put("minute", m);
            log.put(o);
        }
        List<MatchDataReport.Event> all = ClipPractice.allEvents(log);
        assertEquals(70, ClipPractice.nextEvent(all, 63).minute);
        assertEquals("shot", ClipPractice.nextEvent(all, 63).type);
        assertNull(ClipPractice.nextEvent(all, 71));
        assertNull(ClipPractice.nextEvent(all, 0));
        assertNull(ClipPractice.nextEvent(null, 63));
    }

    @Test
    public void quizOptionsComeFromTheLogWithTheAnswerFirst() throws Exception {
        JSONArray log = new JSONArray();
        String[] types = {"pass", "shot", "pass", "turnover", "shot"};
        int[] minutes = {60, 63, 65, 70, 71};
        for (int i = 0; i < types.length; i++) {
            JSONObject o = new JSONObject();
            o.put("type", types[i]);
            o.put("team", "us");
            o.put("zone", "middle");
            o.put("minute", minutes[i]);
            log.put(o);
        }
        List<MatchDataReport.Event> all = ClipPractice.allEvents(log);
        ClipPractice.Quiz quiz = ClipPractice.quiz(all, 65);
        assertNotNull(quiz);
        assertEquals(70, quiz.answer.minute);
        assertEquals("turnover", quiz.answer.type);
        assertEquals("turnover", quiz.options.get(0));
        assertEquals(3, quiz.options.size());
        assertTrue(ClipPractice.isCorrect("turnover", quiz.answer));
        assertTrue(ClipPractice.isCorrect("Turnover", quiz.answer));
        assertFalse(ClipPractice.isCorrect("shot", quiz.answer));
        assertNull(ClipPractice.quiz(all, 71));
    }

    @Test
    public void quizWithOneKindOfEventHasNothingToChooseBetween() throws Exception {
        JSONArray log = new JSONArray();
        for (int m : new int[]{60, 63, 70}) {
            JSONObject o = new JSONObject();
            o.put("type", "pass");
            o.put("team", "us");
            o.put("zone", "middle");
            o.put("minute", m);
            log.put(o);
        }
        ClipPractice.Quiz quiz = ClipPractice.quiz(ClipPractice.allEvents(log), 63);
        assertNotNull(quiz);
        assertEquals(1, quiz.options.size());
    }

    @Test
    public void theirAttackIsADefensiveDecision() {
        ClipPractice.Decision d = ClipPractice.decision(near(), 63, "Their second goal");
        assertTrue(d.question.contains("coming at you"));
        assertEquals(3, d.options.size());
        assertEquals("press", d.options.get(0).action);
        assertEquals("defend", d.options.get(0).phase);
        assertTrue(d.situation.contains("63'"));
    }

    @Test
    public void ourMomentIsAnAttackingDecision() {
        List<MatchDataReport.Event> ours = new ArrayList<>();
        ours.add(event("pass", "us", "final third", 63));
        ours.add(event("pass", "us", "final third", 65));
        ClipPractice.Decision d = ClipPractice.decision(ours, 63, "Our break");
        assertTrue(d.question.contains("do with it"));
        assertEquals("overload", d.options.get(0).action);
        assertEquals("attack", d.options.get(0).phase);
    }

    @Test
    public void noEventsIsStillADecision() {
        ClipPractice.Decision d = ClipPractice.decision(new ArrayList<MatchDataReport.Event>(), 0, "");
        assertEquals(3, d.options.size());
        assertTrue(d.situation.contains("Nothing is logged"));
    }

    @Test
    public void modelCheckQuotesThePrincipleOrSaysNothing() {
        GameLabEngine.Model empty = new GameLabEngine.Model();
        assertTrue(ClipPractice.modelSays(empty, "defend", "press").contains("says nothing"));
        GameLabEngine.Model m = new GameLabEngine.Model();
        m.add("defend", "backPass", "press");
        String says = ClipPractice.modelSays(m, "defend", "press");
        assertTrue(says.contains("Your model says:"));
        assertTrue(says.contains("press the ball"));
        assertTrue(ClipPractice.modelSays(null, "defend", "press").contains("No game model"));
    }

    @Test
    public void eventLineReadsOneLine() {
        assertEquals("63' · shot · them · final third",
                ClipPractice.eventLine(event("shot", "them", "final third", 63)));
        assertEquals("63' · event · us", ClipPractice.eventLine(event("", "us", "", 63)));
    }

    // Deepening 4 (4 Dec 2026): more drill variants, the three-event quiz chain, decisions
    // that write into the game model.

    private List<MatchDataReport.Event> one(String type, String team, int minute) {
        List<MatchDataReport.Event> out = new ArrayList<>();
        out.add(event(type, team, "middle", minute));
        out.add(event(type, team, "middle", minute + 2));
        return out;
    }

    @Test
    public void throughBallIsABeatTheLineDrill() {
        ClipPractice.Drill drill = ClipPractice.deriveDrill(one("through ball", "us", 61), 63);
        assertTrue(drill.title.contains("Beat the line"));
        assertFalse(drill.checkableOutcome.isEmpty());
    }

    @Test
    public void theirThroughBallIsAHoldTheLineDrill() {
        ClipPractice.Drill drill = ClipPractice.deriveDrill(one("through ball", "them", 61), 63);
        assertTrue(drill.title.contains("Hold the line"));
    }

    @Test
    public void goalKickBuildsOutInsteadOfShooting() {
        ClipPractice.Drill drill = ClipPractice.deriveDrill(one("goal kick", "us", 61), 63);
        assertTrue(drill.title.contains("Build out"));
    }

    @Test
    public void theirGoalKickIsPressed() {
        ClipPractice.Drill drill = ClipPractice.deriveDrill(one("goal kick", "them", 61), 63);
        assertTrue(drill.title.contains("Press the goal kick"));
    }

    @Test
    public void counterIsATransitionDrill() {
        ClipPractice.Drill drill = ClipPractice.deriveDrill(one("counter attack", "us", 61), 63);
        assertTrue(drill.title.contains("three passes"));
    }

    @Test
    public void throwInKeepsTheBall() {
        ClipPractice.Drill drill = ClipPractice.deriveDrill(one("throw-in", "us", 61), 63);
        assertTrue(drill.title.contains("Quick throw"));
    }

    @Test
    public void clearanceIsASecondBallDrill() {
        ClipPractice.Drill drill = ClipPractice.deriveDrill(one("clearance", "them", 61), 63);
        assertTrue(drill.title.contains("second ball"));
    }

    @Test
    public void headerIsAFirstContactDrill() {
        ClipPractice.Drill drill = ClipPractice.deriveDrill(one("header", "them", 61), 63);
        assertTrue(drill.title.contains("first header"));
    }

    @Test
    public void pressIsAnEscapeDrill() {
        ClipPractice.Drill drill = ClipPractice.deriveDrill(one("press", "them", 61), 63);
        assertTrue(drill.title.contains("pressing trap"));
        ClipPractice.Drill ours = ClipPractice.deriveDrill(one("press", "us", 61), 63);
        assertTrue(ours.title.contains("Escape the press"));
    }

    @Test
    public void drillVariantsListEachMomentInTheClip() {
        List<ClipPractice.Drill> variants = ClipPractice.drillVariants(near(), 63);
        assertEquals(2, variants.size());
        assertTrue(variants.get(0).title.contains("shot"));
        assertTrue(variants.get(1).title.contains("Press the trigger pass")
                || variants.get(1).title.contains("Play through"));
    }

    @Test
    public void drillVariantsCapAtThree() {
        List<MatchDataReport.Event> mixed = new ArrayList<>();
        mixed.add(event("shot", "them", "final third", 61));
        mixed.add(event("pass", "us", "middle", 62));
        mixed.add(event("cross", "them", "final third", 63));
        mixed.add(event("tackle", "us", "middle", 64));
        assertEquals(3, ClipPractice.drillVariants(mixed, 63).size());
        assertEquals(0, ClipPractice.drillVariants(new ArrayList<MatchDataReport.Event>(), 63).size());
    }

    private List<MatchDataReport.Event> chainLog() {
        List<MatchDataReport.Event> out = new ArrayList<>();
        out.add(event("shot", "them", "final third", 61));
        out.add(event("shot", "them", "final third", 64));
        out.add(event("pass", "us", "middle", 66));
        out.add(event("cross", "them", "final third", 70));
        out.add(event("save", "us", "final third", 72));
        return out;
    }

    @Test
    public void quizChainFollowsThreeEventsInOrder() {
        ClipPractice.QuizChain chain = ClipPractice.quizChain(chainLog(), 63);
        assertNotNull(chain);
        assertEquals(3, chain.length());
        assertEquals(64, chain.steps.get(0).minute);
        assertEquals(66, chain.steps.get(1).minute);
        assertEquals(70, chain.steps.get(2).minute);
        assertEquals("shot", chain.options.get(0).get(0));
        assertEquals("pass", chain.options.get(1).get(0));
        assertEquals("cross", chain.options.get(2).get(0));
        // Distractors are real moments from this log, not invented ones.
        for (List<String> opts : chain.options) {
            assertTrue(opts.size() >= 2 && opts.size() <= 4);
            for (String o : opts) assertTrue(o.equals("shot") || o.equals("pass") || o.equals("cross") || o.equals("save"));
        }
    }

    @Test
    public void quizChainScoresPredictions() {
        ClipPractice.QuizChain chain = ClipPractice.quizChain(chainLog(), 63);
        List<String> allRight = new ArrayList<>();
        allRight.add("shot"); allRight.add("pass"); allRight.add("cross");
        assertEquals(3, ClipPractice.chainScore(allRight, chain));
        List<String> oneWrong = new ArrayList<>();
        oneWrong.add("shot"); oneWrong.add("save"); oneWrong.add("cross");
        assertEquals(2, ClipPractice.chainScore(oneWrong, chain));
        assertEquals(0, ClipPractice.chainScore(null, chain));
        assertEquals(0, ClipPractice.chainScore(allRight, null));
    }

    @Test
    public void quizChainIsNullWhenNothingFollows() {
        assertNull(ClipPractice.quizChain(chainLog(), 72));
        assertNull(ClipPractice.quizChain(chainLog(), 0));
    }

    @Test
    public void decisionOptionsCarryTriggersThatFitTheirPhase() {
        ClipPractice.Decision theirs = ClipPractice.decision(near(), 63, "Their second goal");
        ClipPractice.Decision ours = ClipPractice.decision(one("pass", "us", 61), 63, "Our break");
        ClipPractice.Decision generic = ClipPractice.decision(new ArrayList<MatchDataReport.Event>(), 0, "");
        for (ClipPractice.Decision d : new ClipPractice.Decision[]{theirs, ours, generic}) {
            for (ClipPractice.DecisionOption o : d.options) {
                assertFalse(o.trigger == null || o.trigger.isEmpty());
                assertTrue("trigger " + o.trigger + " must fit " + o.phase,
                        GameLabEngine.triggerFitsPhase(o.phase, o.trigger));
            }
        }
    }

    @Test
    public void applyDecisionWritesIntoTheModelAndDoesNotDuplicate() {
        GameLabEngine.Model m = new GameLabEngine.Model();
        ClipPractice.Decision d = ClipPractice.decision(near(), 63, "Their second goal");
        ClipPractice.DecisionOption press = d.options.get(0);
        String added = ClipPractice.applyDecision(m, press);
        assertTrue(added.startsWith("Added to"));
        assertTrue(added.contains("Defend"));
        assertTrue(m.hasOn("defend", "press", "backPass"));
        GameLabEngine.Model reloaded = GameLabEngine.Model.parse(m.serialize());
        assertTrue(reloaded.hasOn("defend", "press", "backPass"));
        String again = ClipPractice.applyDecision(m, press);
        assertTrue(again.contains("Already in your model"));
        assertEquals(1, m.principles.get("defend").size());
    }

    @Test
    public void applyDecisionPracticeTaskIsACountableJob() {
        ClipPractice.Decision d = ClipPractice.decision(near(), 63, "Their second goal");
        for (ClipPractice.DecisionOption o : d.options) {
            String task = ClipPractice.practiceTaskFor(o);
            assertFalse(task.isEmpty());
            assertTrue(task.contains("count"));
        }
        assertTrue(ClipPractice.applyDecision(null, d.options.get(0)).contains("No game model"));
    }
}
