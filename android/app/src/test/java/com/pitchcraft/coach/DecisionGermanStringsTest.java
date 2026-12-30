package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.Test;

/**
 * German parity for the decision-engine text (german-engine2, 27 Dec 2026):
 * DecisionForecast impact/talk/routine/prompt/worked-example text,
 * DecisionDebrief review text and the DecisionCommitGate line each have a
 * German twin carrying identical numbers and identical model judgements
 * (direction/size/uncertainty, rubric scores, canonical luck word), with
 * genuinely different text; the no-language defaults stay English (owner
 * decision). Behaviour assertions only, no exact-string pins.
 */
public class DecisionGermanStringsTest {

    private static List<String> numbers(String text) {
        List<String> out = new ArrayList<>();
        Matcher m = Pattern.compile("\\d+(?:\\.\\d+)?").matcher(text);
        while (m.find()) out.add(m.group());
        return out;
    }

    private static void assertTwin(Function<Boolean, String> text) {
        String en = text.apply(false);
        String de = text.apply(true);
        assertNotEquals(en, de);
        assertEquals(numbers(en), numbers(de));
        assertTrue(de.length() > 2);
    }

    private static GameLabEngine.Model model(boolean restDefence, boolean pressTrigger) {
        GameLabEngine.Model m = new GameLabEngine.Model();
        if (pressTrigger) m.add("defend", "backPass", "press");
        if (restDefence) m.add("attack", "ballWon", "restDefence");
        m.add("attack", "ballWon", "switchPlay");
        return m;
    }

    private static MatchState state(int minute, int gf, int ga, int momentum,
                                    int fatigue, int subs, GameLabEngine.Model m,
                                    String oppStyle) {
        OpponentProfile opp = new OpponentProfile(oppStyle, oppStyle + " team", "4-4-2",
                oppStyle, "authored", "training opponent", 0.5, "", new String[0]);
        return new MatchState(minute, gf, ga, momentum, fatigue, 40, subs, "4-3-3",
                m, opp, 3, 42L);
    }

    private static SimMoment moment(String kind, int minute) {
        List<SimOption> opts = new ArrayList<>();
        opts.add(new SimOption("keep-shape", "Keep shape", ""));
        return new SimMoment(kind + "-" + minute, minute, kind, "Moment", "Situation", opts);
    }

    private static SimStretch stretch(MatchState next, double xgFor, double xgAgainst) {
        return new SimStretch(new ArrayList<>(), xgFor, xgAgainst, 0, 0, 0,
                next.momentum, "summary", next, true);
    }

    private static void assertImpactTwin(MatchState s, SimMoment moment, String optionId) {
        SimOption option = new SimOption(optionId, "Option", "");
        DecisionForecast.Impact en = DecisionForecast.forOption(s, moment, option, false);
        DecisionForecast.Impact de = DecisionForecast.forOption(s, moment, option, true);
        assertEquals(en.direction, de.direction);
        assertEquals(en.size, de.size);
        assertEquals(en.uncertainty, de.uncertainty);
        assertNotEquals(en.line(), de.line());
        assertEquals(numbers(en.line()), numbers(de.line()));
    }

    @Test public void forecastOptionTwinsKeepJudgementAndNumbers() {
        String[] options = {
                MatchSimulatorEngine.OPTION_PRESS_HIGH,
                MatchSimulatorEngine.OPTION_COUNTER_PRESS,
                MatchSimulatorEngine.OPTION_DROP_DEEP,
                MatchSimulatorEngine.OPTION_HOLD_POSSESSION,
                MatchSimulatorEngine.OPTION_PLAY_THROUGH,
                MatchSimulatorEngine.OPTION_GO_LONG,
                MatchSimulatorEngine.OPTION_SWITCH_PLAY,
                MatchSimulatorEngine.OPTION_KEEP_SHAPE,
                MatchSimulatorEngine.OPTION_ADD_REST_DEFENCE,
                MatchSimulatorEngine.OPTION_SUB_FRESH_LEGS,
                MatchSimulatorEngine.OPTION_PULL_BACK,
                MatchSimulatorEngine.OPTION_KEEP_INTENSITY,
                MatchSimulatorEngine.OPTION_PUSH_FOR_GOAL,
                MatchSimulatorEngine.OPTION_PROTECT_LEAD,
                "unknown-option",
        };
        MatchState[] states = {
                state(60, 0, 0, 0, 70, 1, model(false, true), "counter"),
                state(80, 1, 0, 2, 40, 2, model(true, true), "lowBlock"),
                state(75, 0, 1, -3, 80, 5, model(false, false), "possession"),
                state(30, 0, 0, 0, 20, 0, model(true, false), "highPress"),
        };
        states[2].opponentPinning = true;
        states[2].opponentGoneLong = true;
        states[2].downToTen = true;
        for (MatchState s : states) {
            for (String option : options) {
                assertImpactTwin(s, moment(SimMoment.KIND_ADJUSTMENT, s.minute), option);
            }
            assertTwin(g -> DecisionForecast.basis(s, g));
        }
        assertTwin(g -> DecisionForecast.forOption(null, null, null, g).line());
        for (DecisionForecast.Size size : DecisionForecast.Size.values()) {
            assertTwin(g -> DecisionForecast.sizeWord(size, g));
        }
        for (DecisionForecast.Direction dir : DecisionForecast.Direction.values()) {
            assertTwin(g -> DecisionForecast.directionWord(dir, g));
        }
        for (DecisionForecast.Uncertainty u : DecisionForecast.Uncertainty.values()) {
            assertTwin(g -> DecisionForecast.uncertaintyWord(u, g));
        }
    }

    @Test public void substitutionTalkRoutineTwins() {
        MatchState tired = state(70, 1, 0, 0, 80, 2, model(true, true), "possession");
        MatchState early = state(30, 0, 0, 0, 20, 0, model(true, true), "possession");
        MatchState noneLeft = state(70, 1, 0, 0, 80, 5, model(true, true), "possession");
        assertTwin(g -> DecisionForecast.forSubstitution(tired, 70, g).line());
        assertTwin(g -> DecisionForecast.forSubstitution(early, 30, g).line());
        assertTwin(g -> DecisionForecast.forSubstitution(noneLeft, 70, g).line());
        assertTwin(g -> DecisionForecast.forSubstitution(null, 70, g).line());

        MatchState rattled = state(45, 0, 1, -3, 70, 0, model(true, true), "highPress");
        MatchState leading = state(45, 1, 0, 2, 40, 0, model(true, true), "highPress");
        List<DecisionForecast.TalkChoice> enTalks = DecisionForecast.talkChoices(false);
        List<DecisionForecast.TalkChoice> deTalks = DecisionForecast.talkChoices(true);
        assertEquals(enTalks.size(), deTalks.size());
        for (int i = 0; i < enTalks.size(); i++) {
            assertEquals(enTalks.get(i).id, deTalks.get(i).id);
            assertNotEquals(enTalks.get(i).label(), deTalks.get(i).label());
            assertNotEquals(enTalks.get(i).detail, deTalks.get(i).detail);
            final int idx = i;
            assertTwin(g -> DecisionForecast.forTalk(rattled,
                    DecisionForecast.talkChoices(g).get(idx), g).line());
            assertTwin(g -> DecisionForecast.forTalk(leading,
                    DecisionForecast.talkChoices(g).get(idx), g).line());
        }
        assertTwin(g -> DecisionForecast.forTalk(null, null, g).line());

        List<DecisionForecast.RoutineChoice> enRoutines =
                DecisionForecast.routineChoices(false);
        List<DecisionForecast.RoutineChoice> deRoutines =
                DecisionForecast.routineChoices(true);
        assertEquals(enRoutines.size(), deRoutines.size());
        for (int i = 0; i < enRoutines.size(); i++) {
            assertEquals(enRoutines.get(i).delivery, deRoutines.get(i).delivery);
            assertNotEquals(enRoutines.get(i).label(), deRoutines.get(i).label());
            assertNotEquals(enRoutines.get(i).logic, deRoutines.get(i).logic);
            final int idx = i;
            assertTwin(g -> DecisionForecast.forRoutine(tired,
                    DecisionForecast.routineChoices(g).get(idx), g).line());
            assertTwin(g -> DecisionForecast.forRoutine(early,
                    DecisionForecast.routineChoices(g).get(idx), g).line());
        }
        assertTwin(g -> DecisionForecast.forRoutine(null, null, g).line());
        for (String delivery : SetPieceRoutine.DELIVERIES) {
            assertTwin(g -> SetPieceRoutine.deliveryLabel(delivery, g));
        }
        assertEquals("", SetPieceRoutine.deliveryLabel("nope", true));
    }

    @Test public void promptWorkedExampleAndGateTwins() {
        String[] kinds = {
                SimMoment.KIND_KICK_OFF, SimMoment.KIND_ADJUSTMENT,
                SimMoment.KIND_HALF_TIME, SimMoment.KIND_RED_CARD,
                SimMoment.KIND_CHASE, SimMoment.KIND_PROTECT, "other",
        };
        for (String kind : kinds) {
            assertTwin(g -> DecisionForecast.assistantPrompt(null, moment(kind, 45), g));
        }
        assertTwin(g -> DecisionForecast.assistantPrompt(null, null, g));
        assertTwin(DecisionForecast::workedExampleHalfTime);

        DecisionCommitGate gate = new DecisionCommitGate("m1");
        assertTwin(gate::line);
        assertTrue(gate.commit(new SimDecision("m1", "press-high", ""), 1000L));
        assertTwin(gate::line);
        MatchState next = state(65, 0, 0, 0, 70, 1, model(false, true), "counter");
        assertTrue(gate.reveal(stretch(next, 0.4, 0.2)));
        assertTwin(gate::line);
        assertTrue(gate.debriefed());
        assertTwin(gate::line);
    }

    @Test public void debriefReviewTwinsKeepScoresAndCanonicalLuck() {
        MatchState before = state(60, 0, 0, 0, 70, 1, model(false, true), "counter");
        SimMoment moment = moment(SimMoment.KIND_ADJUSTMENT, 60);
        SimOption option = new SimOption(MatchSimulatorEngine.OPTION_PRESS_HIGH,
                "Press high", "");
        String note = "Space behind us is the price, tired legs, they reply long, "
                + "but the risk is worth it because the trigger is named.";
        SimDecision decision = new SimDecision(moment.id, option.id, note);
        MatchState next = state(70, 1, 0, 2, 75, 1, model(false, true), "counter");
        SimStretch stretch = stretch(next, 0.8, 0.2);

        DecisionDebrief.Review en = DecisionDebrief.review(before, moment, option,
                decision, DecisionForecast.forOption(before, moment, option, false),
                stretch, DecisionForecast.talkById(DecisionForecast.TALK_CALM_FIX, false),
                DecisionForecast.routineChoices(false).get(0), false);
        DecisionDebrief.Review de = DecisionDebrief.review(before, moment, option,
                decision, DecisionForecast.forOption(before, moment, option, true),
                stretch, DecisionForecast.talkById(DecisionForecast.TALK_CALM_FIX, true),
                DecisionForecast.routineChoices(true).get(0), true);
        assertEquals(en.overall, de.overall, 0.0);
        assertEquals(en.readScore, de.readScore, 0.0);
        assertEquals(en.fitScore, de.fitScore, 0.0);
        assertEquals(en.costScore, de.costScore, 0.0);
        assertEquals(en.clarityScore, de.clarityScore, 0.0);
        // Stored luck word stays canonical in both languages; display differs.
        assertEquals(en.luckWord, de.luckWord);
        assertNotEquals(en.luckDisplay(), de.luckDisplay());
        assertNotEquals(en.text(), de.text());
        assertEquals(numbers(en.text()), numbers(de.text()));
        assertEquals(en.axisLines.size(), de.axisLines.size());

        // Outcome line twins, incl. the no-consequence case.
        assertTwin(g -> DecisionDebrief.outcomeLine(before, stretch, g));
        assertTwin(g -> DecisionDebrief.outcomeLine(before, null, g));

        // Every luck display has a German twin; canonical word unchanged.
        String[] lucks = {
                DecisionDebrief.LUCK_GOOD_REWARDED, DecisionDebrief.LUCK_GOOD_CRUEL,
                DecisionDebrief.LUCK_SHAKY_KIND, DecisionDebrief.LUCK_SHAKY_PUNISHED,
                DecisionDebrief.LUCK_FAIR,
        };
        for (String luck : lucks) {
            DecisionDebrief.Review r = new DecisionDebrief.Review("t", 60, "M", "O",
                    5, 5, 5, 5, luck, "", new ArrayList<>(), "", true);
            assertEquals(luck, r.luckWord);
            assertNotEquals(luck, r.luckDisplay());
            assertNotEquals(r.headline(), new DecisionDebrief.Review("t", 60, "M", "O",
                    5, 5, 5, 5, luck, "", new ArrayList<>(), "").headline());
        }
    }

    @Test public void germanDefenceNoteScoresLikeEnglish() {
        MatchState before = state(60, 0, 0, 0, 70, 1, model(false, true), "counter");
        SimMoment moment = moment(SimMoment.KIND_ADJUSTMENT, 60);
        SimOption option = new SimOption(MatchSimulatorEngine.OPTION_PRESS_HIGH,
                "Press high", "");
        MatchState next = state(70, 0, 0, 0, 75, 1, model(false, true), "counter");
        SimStretch stretch = stretch(next, 0.4, 0.4);
        String enNote = "Space behind us, tired legs, they reply long, but the risk "
                + "and price are worth it because the trigger is clear today.";
        String deNote = "Raum hinter uns, müde Beine, sie antworten lang, aber Risiko "
                + "und Preis lohnen sich, weil der Auslöser heute klar ist.";
        DecisionDebrief.Review en = DecisionDebrief.review(before, moment, option,
                new SimDecision(moment.id, option.id, enNote), null, stretch, false);
        DecisionDebrief.Review de = DecisionDebrief.review(before, moment, option,
                new SimDecision(moment.id, option.id, deNote), null, stretch, true);
        assertEquals(en.costScore, de.costScore, 0.0);
        assertEquals(en.clarityScore, de.clarityScore, 0.0);
        assertTrue(de.costScore > 6.0);
    }

    @Test public void englishDefaultsUnchanged() {
        MatchState s = state(60, 0, 0, 0, 70, 1, model(false, true), "counter");
        SimMoment moment = moment(SimMoment.KIND_ADJUSTMENT, 60);
        SimOption option = new SimOption(MatchSimulatorEngine.OPTION_PRESS_HIGH,
                "Press high", "");
        assertEquals(DecisionForecast.forOption(s, moment, option, false).line(),
                DecisionForecast.forOption(s, moment, option).line());
        assertEquals(DecisionForecast.assistantPrompt(s, moment, false),
                DecisionForecast.assistantPrompt(s, moment));
        assertEquals(DecisionForecast.workedExampleHalfTime(false),
                DecisionForecast.workedExampleHalfTime());
        assertEquals(DecisionForecast.basis(s, false), DecisionForecast.basis(s));
        assertEquals(DecisionForecast.talkChoices(false).get(0).label(),
                DecisionForecast.talkChoices().get(0).label());
        assertEquals(DecisionForecast.routineChoices(false).get(0).label(),
                DecisionForecast.routineChoices().get(0).label());
        assertEquals(SetPieceRoutine.deliveryLabel("near-post", false),
                SetPieceRoutine.deliveryLabel("near-post"));
        DecisionCommitGate gate = new DecisionCommitGate("m1");
        assertEquals(gate.line(false), gate.line());
        MatchState next = state(70, 1, 0, 2, 75, 1, model(false, true), "counter");
        SimStretch stretch = stretch(next, 0.8, 0.2);
        SimDecision decision = new SimDecision(moment.id, option.id, "note");
        assertEquals(DecisionDebrief.review(s, moment, option, decision, null, stretch,
                        false).text(),
                DecisionDebrief.review(s, moment, option, decision, null, stretch).text());
        assertEquals(DecisionDebrief.outcomeLine(s, stretch, false),
                DecisionDebrief.outcomeLine(s, stretch));
    }
}
