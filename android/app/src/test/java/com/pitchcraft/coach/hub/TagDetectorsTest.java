package com.pitchcraft.coach.hub;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.List;
import org.junit.Test;

public class TagDetectorsTest {

    private static final String M = "m|k";

    private static Tag tag(double s, String kind) {
        return new Tag(M, s, kind, 0.5, 0.5, "", Tag.Origin.USER);
    }

    private static Finding find(List<Finding> all, String ruleId) {
        return all.stream().filter(f -> f.ruleId().equals(ruleId)).findFirst().orElse(null);
    }

    @Test
    public void turnoverFollowedByShotWithinWindowIsCounted() {
        List<Finding> out = TagDetectors.run(List.of(tag(100, "turnover"), tag(105, "shot")));
        Finding f = find(out, TagDetectors.RULE_TURNOVER_TO_SHOT);
        assertEquals(1, f.count());
        assertEquals(List.of(100.0), f.seconds());
        assertEquals(EvidenceLabel.YOUR_TAGS, f.label());
    }

    @Test
    public void shotOutsideWindowIsNotCounted() {
        List<Finding> out = TagDetectors.run(List.of(tag(100, "turnover"), tag(120, "shot")));
        assertNull(find(out, TagDetectors.RULE_TURNOVER_TO_SHOT));
    }

    @Test
    public void shotBeforeTheTurnoverIsNotCounted() {
        List<Finding> out = TagDetectors.run(List.of(tag(100, "shot"), tag(105, "turnover")));
        assertNull(find(out, TagDetectors.RULE_TURNOVER_TO_SHOT));
    }

    @Test
    public void pressWithNoTurnoverWithinWindowIsCounted() {
        List<Finding> out = TagDetectors.run(List.of(tag(50, "press"), tag(60, "turnover")));
        assertNull(find(out, TagDetectors.RULE_PRESS_NO_RECOVERY));

        List<Finding> none = TagDetectors.run(List.of(tag(50, "press"), tag(90, "turnover")));
        Finding f = find(none, TagDetectors.RULE_PRESS_NO_RECOVERY);
        assertEquals(1, f.count());
        assertEquals(List.of(50.0), f.seconds());
    }

    @Test
    public void pressingTriggerCountsAsAPress() {
        List<Finding> out = TagDetectors.run(List.of(tag(30, "pressing-trigger")));
        assertEquals(1, find(out, TagDetectors.RULE_PRESS_NO_RECOVERY).count());
    }

    @Test
    public void unsortedTagsGiveTheSameResult() {
        List<Finding> a = TagDetectors.run(List.of(tag(105, "shot"), tag(100, "turnover")));
        List<Finding> b = TagDetectors.run(List.of(tag(100, "turnover"), tag(105, "shot")));
        assertEquals(a, b);
    }

    @Test
    public void noTagsGiveNoFindings() {
        assertTrue(TagDetectors.run(List.of()).isEmpty());
        assertTrue(TagDetectors.run(null).isEmpty());
    }

    @Test
    public void dataTagsAreLabelledMeasured() {
        Tag data = new Tag(M, 100, "turnover", 0.5, 0.5, "", Tag.Origin.DATA);
        Tag shot = new Tag(M, 103, "shot", 0.5, 0.5, "", Tag.Origin.DATA);
        Finding f = find(TagDetectors.run(List.of(data, shot)), TagDetectors.RULE_TURNOVER_TO_SHOT);
        assertEquals(EvidenceLabel.MEASURED, f.label());
    }
}
