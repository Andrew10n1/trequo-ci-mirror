package com.pitchcraft.coach.hub;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.Test;

/** Known answers worked out by hand. Times are seconds; windows are S1 5 s, B1 8 s, D1 10 s, all inclusive. */
public class TagRules2Test {

    private static final String M = "m|k";

    private static Tag user(double s, String kind) {
        return new Tag(M, s, kind, 0.5, 0.5, "", Tag.Origin.USER);
    }

    private static Tag data(double s, String kind) {
        return new Tag(M, s, kind, 0.5, 0.5, "", Tag.Origin.DATA);
    }

    // S1: shot with no shot-on-target within 5 s after it

    @Test
    public void s1ShotWithOnTargetTagWithinWindowIsNotCounted() {
        Optional<Finding> f = TagRules2.shotNotOnTarget(List.of(user(100, "shot"), user(103, "shot-on-target")));
        assertTrue(f.isEmpty());
    }

    @Test
    public void s1ShotWithNoOnTargetTagWithinWindowIsCounted() {
        // shot at 100, on-target tag at 106 is 6 s later, outside the 5 s window
        Finding f = TagRules2.shotNotOnTarget(List.of(user(100, "shot"), user(106, "shot-on-target"))).orElseThrow();
        assertEquals("S1", f.ruleId());
        assertEquals(1, f.count());
        assertEquals(List.of(100.0), f.seconds());
        assertEquals(EvidenceLabel.YOUR_TAGS, f.label());
    }

    @Test
    public void s1OnTargetExactlyFiveSecondsLaterCounts() {
        assertTrue(TagRules2.shotNotOnTarget(List.of(user(100, "shot"), user(105, "shot-on-target"))).isEmpty());
    }

    @Test
    public void s1OnTargetBeforeTheShotDoesNotCover() {
        Finding f = TagRules2.shotNotOnTarget(List.of(user(100, "shot"), user(98, "shot-on-target"))).orElseThrow();
        assertEquals(List.of(100.0), f.seconds());
    }

    @Test
    public void s1OnlyTheUncoveredShotIsCounted() {
        Finding f = TagRules2.shotNotOnTarget(List.of(
                user(100, "shot"), user(102, "shot-on-target"),
                user(200, "shot"))).orElseThrow();
        assertEquals(1, f.count());
        assertEquals(List.of(200.0), f.seconds());
    }

    @Test
    public void s1NoFindingWhenNoShotOutcomeTagExists() {
        // shots exist but nothing says on or off target, so the rule must not guess
        assertTrue(TagRules2.shotNotOnTarget(List.of(user(100, "shot"), user(200, "shot"))).isEmpty());
    }

    // B1: pass followed by a turnover within 8 s

    @Test
    public void b1TurnoverExactlyEightSecondsAfterPassIsCounted() {
        Finding f = TagRules2.buildUpTurnover(List.of(user(100, "pass"), user(108, "turnover"))).orElseThrow();
        assertEquals("B1", f.ruleId());
        assertEquals(1, f.count());
        assertEquals(List.of(100.0), f.seconds());
    }

    @Test
    public void b1TurnoverNineSecondsAfterPassIsNotCounted() {
        assertTrue(TagRules2.buildUpTurnover(List.of(user(100, "pass"), user(109, "turnover"))).isEmpty());
    }

    @Test
    public void b1TurnoverBeforePassIsNotCounted() {
        assertTrue(TagRules2.buildUpTurnover(List.of(user(100, "pass"), user(95, "turnover"))).isEmpty());
    }

    @Test
    public void b1OnlyPassesWithFollowingTurnoverAreCounted() {
        // passes at 100 and 200; turnovers at 105 and 230. Only the pass at 100 is followed within 8 s.
        Finding f = TagRules2.buildUpTurnover(List.of(
                user(100, "pass"), user(200, "pass"),
                user(105, "turnover"), user(230, "turnover"))).orElseThrow();
        assertEquals(1, f.count());
        assertEquals(List.of(100.0), f.seconds());
    }

    @Test
    public void b1NoFindingWithoutTurnoverTags() {
        assertTrue(TagRules2.buildUpTurnover(List.of(user(100, "pass"), user(200, "pass"))).isEmpty());
    }

    @Test
    public void b1DataTagGivesMeasuredLabel() {
        Finding f = TagRules2.buildUpTurnover(List.of(data(100, "pass"), data(104, "turnover"))).orElseThrow();
        assertEquals(EvidenceLabel.MEASURED, f.label());
    }

    // D1: press followed by a foul within 10 s

    @Test
    public void d1FoulSameSecondAsPressIsCounted() {
        Finding f = TagRules2.pressThenFoul(List.of(user(100, "press"), user(100, "foul"))).orElseThrow();
        assertEquals("D1", f.ruleId());
        assertEquals(1, f.count());
        assertEquals(List.of(100.0), f.seconds());
    }

    @Test
    public void d1PressingTriggerCountsAsPress() {
        Finding f = TagRules2.pressThenFoul(List.of(user(50, "pressing-trigger"), user(60, "foul"))).orElseThrow();
        assertEquals(List.of(50.0), f.seconds());
    }

    @Test
    public void d1FoulElevenSecondsAfterPressIsNotCounted() {
        assertTrue(TagRules2.pressThenFoul(List.of(user(50, "pressing-trigger"), user(61, "foul"))).isEmpty());
    }

    @Test
    public void d1FoulBeforePressIsNotCounted() {
        assertTrue(TagRules2.pressThenFoul(List.of(user(100, "press"), user(90, "foul"))).isEmpty());
    }

    @Test
    public void d1NoFindingWithoutFouls() {
        assertTrue(TagRules2.pressThenFoul(List.of(user(100, "press"))).isEmpty());
    }

    // run(), missing tags, sample size

    @Test
    public void runReturnsEveryRuleThatFiredInOrder() {
        List<Finding> out = TagRules2.run(List.of(
                user(100, "pass"), user(105, "turnover"),
                user(200, "press"), user(205, "foul"),
                user(300, "shot"), user(301, "shot-on-target")));
        // S1 covered (no finding); B1 at 100; D1 at 200
        assertEquals(List.of("B1", "D1"), out.stream().map(Finding::ruleId).toList());
    }

    @Test
    public void nullOrEmptyTagsGiveNoFindings() {
        assertTrue(TagRules2.run(null).isEmpty());
        assertTrue(TagRules2.run(List.of()).isEmpty());
        assertTrue(TagRules2.shotNotOnTarget(null).isEmpty());
        assertTrue(TagRules2.buildUpTurnover(null).isEmpty());
        assertTrue(TagRules2.pressThenFoul(null).isEmpty());
    }

    @Test
    public void fiveOccurrencesGiveEnoughSampleSize() {
        List<Tag> tags = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            tags.add(user(100 + i * 60, "press"));
            tags.add(user(101 + i * 60, "foul"));
        }
        Finding f = TagRules2.pressThenFoul(tags).orElseThrow();
        assertEquals(5, f.count());
        assertEquals(Finding.SampleSize.ENOUGH, f.sampleSize());
    }

    @Test
    public void twoOccurrencesGiveThinSampleSize() {
        Finding f = TagRules2.buildUpTurnover(List.of(
                user(100, "pass"), user(102, "turnover"),
                user(200, "pass"), user(203, "turnover"))).orElseThrow();
        assertEquals(2, f.count());
        assertEquals(Finding.SampleSize.THIN, f.sampleSize());
    }
}
