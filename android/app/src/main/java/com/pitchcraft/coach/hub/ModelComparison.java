package com.pitchcraft.coach.hub;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Compares the owner's game model with one match's tags, rule by rule. The model is passed in, never hard-coded:
 * each expectation names a phase and the rule that describes the reaction the owner expects in that phase.
 * Per rule: SEEN when the rule finds at least one occurrence; NOT_SEEN when the tags it needs are present and it
 * finds none; CANNOT_JUDGE when a tag it needs is missing. No percentages, no win probabilities.
 */
public final class ModelComparison {

    /** Rules this class can compare: T1 and T2 from TagDetectors, S1, B1 and D1 from TagRules2. */
    private static final Set<String> KNOWN_RULES = Set.of(
            TagDetectors.RULE_TURNOVER_TO_SHOT, TagDetectors.RULE_PRESS_NO_RECOVERY,
            TagRules2.RULE_SHOT_NOT_ON_TARGET, TagRules2.RULE_BUILD_UP_TURNOVER, TagRules2.RULE_PRESS_THEN_FOUL);

    private ModelComparison() {
    }

    public enum Verdict { SEEN, NOT_SEEN, CANNOT_JUDGE }

    /** One line of the owner's model: in this phase the owner expects the reaction that ruleId describes. */
    public record Expectation(String phase, String ruleId) {

        public Expectation {
            Objects.requireNonNull(phase, "phase");
            Objects.requireNonNull(ruleId, "ruleId");
            if (phase.isBlank()) {
                throw new IllegalArgumentException("phase must not be blank");
            }
            if (!KNOWN_RULES.contains(ruleId)) {
                throw new IllegalArgumentException("unknown rule: " + ruleId);
            }
        }
    }

    /** The verdict for one expectation. count is occurrences found (0 unless SEEN). */
    public record Result(String phase, String ruleId, Verdict verdict, int count, EvidenceLabel label) {
    }

    /** Returns one result per expectation, in the order given. Nothing is filled in when tags are missing. */
    public static List<Result> compare(List<Tag> tags, List<Expectation> model) {
        List<Tag> all = tags == null ? List.of() : tags;
        List<Expectation> expectations = model == null ? List.of() : model;
        List<Finding> found = new ArrayList<>(TagDetectors.run(all));
        found.addAll(TagRules2.run(all));
        Map<String, Finding> byRule = found.stream().collect(Collectors.toMap(Finding::ruleId, Function.identity()));
        EvidenceLabel label = TagRules2.labelOf(all);

        List<Result> out = new ArrayList<>();
        for (Expectation e : expectations) {
            if (!canJudge(e.ruleId(), all)) {
                out.add(new Result(e.phase(), e.ruleId(), Verdict.CANNOT_JUDGE, 0, label));
            } else if (byRule.containsKey(e.ruleId())) {
                out.add(new Result(e.phase(), e.ruleId(), Verdict.SEEN, byRule.get(e.ruleId()).count(), label));
            } else {
                out.add(new Result(e.phase(), e.ruleId(), Verdict.NOT_SEEN, 0, label));
            }
        }
        return List.copyOf(out);
    }

    /** A rule can be judged only when every kind it needs has at least one tag in this match. */
    private static boolean canJudge(String ruleId, List<Tag> tags) {
        return switch (ruleId) {
            case TagDetectors.RULE_TURNOVER_TO_SHOT -> hasKind(tags, "turnover") && hasKind(tags, "shot");
            case TagDetectors.RULE_PRESS_NO_RECOVERY -> hasPress(tags) && hasKind(tags, "turnover");
            case TagRules2.RULE_SHOT_NOT_ON_TARGET ->
                    hasKind(tags, "shot") && hasKind(tags, TagRules2.KIND_SHOT_ON_TARGET);
            case TagRules2.RULE_BUILD_UP_TURNOVER -> hasKind(tags, "pass") && hasKind(tags, "turnover");
            case TagRules2.RULE_PRESS_THEN_FOUL -> hasPress(tags) && hasKind(tags, "foul");
            default -> false;
        };
    }

    private static boolean hasPress(List<Tag> tags) {
        return hasKind(tags, "press") || hasKind(tags, "pressing-trigger");
    }

    private static boolean hasKind(List<Tag> tags, String kind) {
        return tags.stream().anyMatch(t -> kind.equals(t.kind()));
    }
}
