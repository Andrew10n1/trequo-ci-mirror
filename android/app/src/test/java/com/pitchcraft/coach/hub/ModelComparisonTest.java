package com.pitchcraft.coach.hub;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.util.List;
import org.junit.Test;

/** Known answers worked out by hand, using the same windows as TagDetectors (T1 10 s, T2 15 s) and TagRules2. */
public class ModelComparisonTest {

    private static final String M = "m|k";

    private static Tag user(double s, String kind) {
        return new Tag(M, s, kind, 0.5, 0.5, "", Tag.Origin.USER);
    }

    private static Tag data(double s, String kind) {
        return new Tag(M, s, kind, 0.5, 0.5, "", Tag.Origin.DATA);
    }

    private static ModelComparison.Expectation e(String phase, String ruleId) {
        return new ModelComparison.Expectation(phase, ruleId);
    }

    private static final List<ModelComparison.Expectation> MODEL = List.of(
            e("Build-up", "B1"), e("Press", "D1"), e("Press", "T2"), e("Shot", "S1"), e("Counter", "T1"));

    @Test
    public void seenNotSeenAndCountsForUserTags() {
        // pass 100 -> turnover 105: B1 seen once.
        // press 200 -> foul 205: D1 seen once. No turnover within 15 s of 200, so T2 seen once.
        // shot 300 with on-target 301: S1 not seen. Turnover 105 has no shot within 10 s: T1 not seen.
        List<ModelComparison.Result> out = ModelComparison.compare(List.of(
                user(100, "pass"), user(105, "turnover"),
                user(200, "press"), user(205, "foul"),
                user(300, "shot"), user(301, "shot-on-target")), MODEL);

        assertEquals(5, out.size());
        assertResult(out.get(0), "Build-up", "B1", ModelComparison.Verdict.SEEN, 1, EvidenceLabel.YOUR_TAGS);
        assertResult(out.get(1), "Press", "D1", ModelComparison.Verdict.SEEN, 1, EvidenceLabel.YOUR_TAGS);
        assertResult(out.get(2), "Press", "T2", ModelComparison.Verdict.SEEN, 1, EvidenceLabel.YOUR_TAGS);
        assertResult(out.get(3), "Shot", "S1", ModelComparison.Verdict.NOT_SEEN, 0, EvidenceLabel.YOUR_TAGS);
        assertResult(out.get(4), "Counter", "T1", ModelComparison.Verdict.NOT_SEEN, 0, EvidenceLabel.YOUR_TAGS);
    }

    @Test
    public void noTagsMeansEveryRuleCannotBeJudgedAndLabelIsAssumed() {
        List<ModelComparison.Result> out = ModelComparison.compare(List.of(), MODEL);
        for (ModelComparison.Result r : out) {
            assertEquals(ModelComparison.Verdict.CANNOT_JUDGE, r.verdict());
            assertEquals(0, r.count());
            assertEquals(EvidenceLabel.ASSUMED, r.label());
        }
    }

    @Test
    public void nullTagsAndNullModelAreSafe() {
        assertEquals(5, ModelComparison.compare(null, MODEL).size());
        assertEquals(List.of(), ModelComparison.compare(List.of(user(1, "pass")), null));
    }

    @Test
    public void passWithoutAnyTurnoverTagCannotBeJudged() {
        List<ModelComparison.Result> out = ModelComparison.compare(List.of(user(100, "pass")),
                List.of(e("Build-up", "B1")));
        assertResult(out.get(0), "Build-up", "B1", ModelComparison.Verdict.CANNOT_JUDGE, 0, EvidenceLabel.YOUR_TAGS);
    }

    @Test
    public void pressWithoutTurnoverTagsIsNotJudgedAsSeen() {
        // T2 alone would report every press as a finding when no turnover tags exist. That is a guess, so it
        // must come back as cannot be judged.
        List<ModelComparison.Result> out = ModelComparison.compare(List.of(user(200, "press")),
                List.of(e("Press", "T2")));
        assertResult(out.get(0), "Press", "T2", ModelComparison.Verdict.CANNOT_JUDGE, 0, EvidenceLabel.YOUR_TAGS);
    }

    @Test
    public void shotWithoutAnyShotOutcomeTagCannotBeJudged() {
        List<ModelComparison.Result> out = ModelComparison.compare(List.of(user(100, "shot")),
                List.of(e("Shot", "S1")));
        assertResult(out.get(0), "Shot", "S1", ModelComparison.Verdict.CANNOT_JUDGE, 0, EvidenceLabel.YOUR_TAGS);
    }

    @Test
    public void dataTagsGiveMeasuredLabel() {
        List<ModelComparison.Result> out = ModelComparison.compare(List.of(
                data(100, "pass"), data(105, "turnover")), List.of(e("Build-up", "B1")));
        assertResult(out.get(0), "Build-up", "B1", ModelComparison.Verdict.SEEN, 1, EvidenceLabel.MEASURED);
    }

    @Test
    public void emptyModelGivesNoResults() {
        assertEquals(List.of(), ModelComparison.compare(List.of(user(100, "pass")), List.of()));
    }

    @Test
    public void unknownRuleIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> e("Press", "Z9"));
    }

    @Test
    public void blankPhaseIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> e("  ", "B1"));
    }

    private static void assertResult(ModelComparison.Result r, String phase, String ruleId,
                                     ModelComparison.Verdict verdict, int count, EvidenceLabel label) {
        assertEquals(phase, r.phase());
        assertEquals(ruleId, r.ruleId());
        assertEquals(verdict, r.verdict());
        assertEquals(count, r.count());
        assertEquals(label, r.label());
    }
}
