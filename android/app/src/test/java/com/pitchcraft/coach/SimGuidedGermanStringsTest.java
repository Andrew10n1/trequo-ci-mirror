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
 * German parity for the guided-decision and half-time chrome
 * (german-engine1, 27 Dec 2026): every chrome string has a German twin
 * carrying identical numbers with genuinely different text; the
 * no-language defaults stay English (owner decision). Behaviour
 * assertions only, no exact-string pins.
 */
public class SimGuidedGermanStringsTest {

    private static List<String> numbers(String text) {
        List<String> out = new ArrayList<>();
        Matcher m = Pattern.compile("\\d+(?:\\.\\d+)?").matcher(text);
        while (m.find()) out.add(m.group());
        return out;
    }

    private static void assertTwin(Function<Boolean, String> chrome) {
        String en = chrome.apply(false);
        String de = chrome.apply(true);
        assertNotEquals(en, de);
        assertEquals(numbers(en), numbers(de));
        assertTrue(de.length() > 2);
    }

    @Test public void guidedChromeGermanTwinsKeepNumbers() {
        assertTwin(g -> SimGuidedChrome.predictedImpactHead("Press high", g));
        assertTwin(SimGuidedChrome::pickOptionHint);
        assertTwin(SimGuidedChrome::askHint);
        assertTwin(SimGuidedChrome::ownCall);
        assertTwin(SimGuidedChrome::workedExampleHead);
        assertTwin(SimGuidedChrome::talkHead);
        assertTwin(SimGuidedChrome::routineHead);
        assertTwin(SimGuidedChrome::selectedSuffix);
        assertTwin(SimGuidedChrome::debriefHead);
        assertTwin(SimGuidedChrome::debriefEmpty);
        assertTwin(SimGuidedChrome::coachKChallenges);
        assertTwin(SimGuidedChrome::coachKButton);
        assertTwin(SimGuidedChrome::timelineHead);
        assertTwin(SimGuidedChrome::timelineEmpty);
        assertTwin(SimGuidedChrome::momentumSummaryEmpty);
        assertTwin(SimGuidedChrome::momentumSummaryHead);
        assertTwin(SimGuidedChrome::momentumWord);
        assertTwin(SimGuidedChrome::ourLine);
        assertTwin(g -> SimGuidedChrome.pitchStripDescription(
                SimGuidedChrome.lineWord(0.72f, g), "4-3-3", g));
        assertTwin(g -> SimGuidedChrome.pitchStripDescription(
                SimGuidedChrome.lineWord(0.26f, g), "", g));
        for (float height : new float[] {0.72f, 0.55f, 0.48f, 0.38f, 0.26f}) {
            assertTwin(g -> SimGuidedChrome.lineWord(height, g));
        }
    }

    @Test public void halfTimeChromeGermanTwinsKeepNumbers() {
        assertTwin(SimGuidedChrome::halfTimeKicker);
        assertTwin(SimGuidedChrome::halfTimeTitle);
        assertTwin(SimGuidedChrome::halfTimeSub);
        assertTwin(SimGuidedChrome::dataHead);
        assertTwin(SimGuidedChrome::triggersRow);
        assertTwin(SimGuidedChrome::playedThroughRow);
        assertTwin(SimGuidedChrome::restDefenceRow);
        assertTwin(SimGuidedChrome::restDefenceSuffix);
        assertTwin(SimGuidedChrome::xgRow);
        assertTwin(SimGuidedChrome::fatigueRow);
        assertTwin(SimGuidedChrome::scoreRow);
        assertTwin(SimGuidedChrome::xgNote);
        assertTwin(SimGuidedChrome::failingHead);
        assertTwin(SimGuidedChrome::failingEmpty);
        assertTwin(SimGuidedChrome::adjustHead);
        assertTwin(SimGuidedChrome::adjustFallback);
        assertTwin(SimGuidedChrome::defendHead);
        assertTwin(SimGuidedChrome::noteHint);
        assertTwin(SimGuidedChrome::noteRequired);
        assertTwin(SimGuidedChrome::continueButton);
        assertTwin(SimGuidedChrome::selectedCommaSuffix);
        assertTwin(SimGuidedChrome::toastPickFirst);
        assertTwin(SimGuidedChrome::toastDefendFirst);
    }

    @Test public void scaffoldingLabelsGermanTwinsAndEnglishDefaults() {
        String[] types = {
                ScaffoldingPolicy.TYPE_HALF_TIME_TALK,
                ScaffoldingPolicy.TYPE_SUBSTITUTION,
                ScaffoldingPolicy.TYPE_TACTICAL_SWITCH,
                ScaffoldingPolicy.TYPE_SET_PIECE,
                ScaffoldingPolicy.TYPE_CRISIS,
                ScaffoldingPolicy.TYPE_GAME_STATE,
                ScaffoldingPolicy.TYPE_KICK_OFF,
                null, "",
        };
        for (String type : types) {
            assertTwin(g -> ScaffoldingPolicy.typeLabel(type, g));
            assertEquals(ScaffoldingPolicy.typeLabel(type, false),
                    ScaffoldingPolicy.typeLabel(type));
        }
        for (ScaffoldingPolicy.Stage stage : ScaffoldingPolicy.Stage.values()) {
            assertTwin(g -> ScaffoldingPolicy.stageWord(stage, g));
            assertEquals(ScaffoldingPolicy.stageWord(stage, false),
                    ScaffoldingPolicy.stageWord(stage));
        }
        // Unknown ids stay humanised identically in both languages.
        assertEquals(ScaffoldingPolicy.typeLabel("custom-thing", false),
                ScaffoldingPolicy.typeLabel("custom-thing", true));
    }

    @Test public void pitchStripLineWordDefaultStaysEnglish() {
        assertEquals(GuidedDecisionView.PitchStripView.lineWord(
                        MatchSimulatorEngine.OPTION_PRESS_HIGH, false),
                GuidedDecisionView.PitchStripView.lineWord(
                        MatchSimulatorEngine.OPTION_PRESS_HIGH));
        assertNotEquals(GuidedDecisionView.PitchStripView.lineWord(
                        MatchSimulatorEngine.OPTION_PRESS_HIGH, false),
                GuidedDecisionView.PitchStripView.lineWord(
                        MatchSimulatorEngine.OPTION_PRESS_HIGH, true));
    }
}
