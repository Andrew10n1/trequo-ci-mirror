package com.pitchcraft.coach.hub;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Advanced tag rules (R12), added beside the T1 and T2 rules in {@link TagDetectors}. Each rule is a
 * fixed-window count over one match's tags, so every result can be checked by hand. A rule whose tags are
 * missing returns no finding, never a guess. Labels: user tags are "your tags"; data tags are "measured".
 * Counts only: no predictions, no percentages.
 */
public final class TagRules2 {

    public static final String RULE_SHOT_NOT_ON_TARGET = "S1";
    public static final String RULE_BUILD_UP_TURNOVER = "B1";
    public static final String RULE_PRESS_THEN_FOUL = "D1";

    /** S1 looks this far after a shot (inclusive) for a shot-on-target tag. */
    public static final double SHOT_ON_TARGET_WINDOW_S = 5.0;
    /** B1 looks this far after a pass (inclusive) for a turnover. */
    public static final double BUILD_UP_WINDOW_S = 8.0;
    /** D1 looks this far after a press (inclusive) for a foul. */
    public static final double PRESS_FOUL_WINDOW_S = 10.0;

    /** Shot-outcome tag used by S1. In TagKinds.ALL, so the tagger can record it. S1 fires only once a match has one. */
    public static final String KIND_SHOT_ON_TARGET = "shot-on-target";

    private TagRules2() {
    }

    /** Runs every rule in this class over one match's tags. Returns findings only for rules that matched. */
    public static List<Finding> run(List<Tag> tags) {
        List<Finding> out = new ArrayList<>();
        shotNotOnTarget(tags).ifPresent(out::add);
        buildUpTurnover(tags).ifPresent(out::add);
        pressThenFoul(tags).ifPresent(out::add);
        return List.copyOf(out);
    }

    /** S1: a shot with no shot-on-target tag from the shot up to 5 s later. No finding if no such tag exists. */
    public static Optional<Finding> shotNotOnTarget(List<Tag> tags) {
        List<Tag> all = safe(tags);
        List<Tag> onTarget = ofKind(all, KIND_SHOT_ON_TARGET);
        if (onTarget.isEmpty()) {
            return Optional.empty();
        }
        List<Double> hits = new ArrayList<>();
        for (Tag shot : ofKind(all, "shot")) {
            boolean covered = onTarget.stream().anyMatch(t ->
                    inWindow(shot.seconds(), t.seconds(), SHOT_ON_TARGET_WINDOW_S));
            if (!covered) {
                hits.add(shot.seconds());
            }
        }
        return finding(RULE_SHOT_NOT_ON_TARGET, "Shot with no on-target tag",
                "A shot had no shot-on-target tag within " + (int) SHOT_ON_TARGET_WINDOW_S + " seconds after it.",
                hits, all);
    }

    /** B1: a pass followed by a turnover within 8 s. */
    public static Optional<Finding> buildUpTurnover(List<Tag> tags) {
        List<Tag> all = safe(tags);
        List<Tag> turnovers = ofKind(all, "turnover");
        List<Double> hits = new ArrayList<>();
        for (Tag pass : ofKind(all, "pass")) {
            boolean lost = turnovers.stream().anyMatch(t ->
                    inWindow(pass.seconds(), t.seconds(), BUILD_UP_WINDOW_S));
            if (lost) {
                hits.add(pass.seconds());
            }
        }
        return finding(RULE_BUILD_UP_TURNOVER, "Pass then turnover",
                "A pass was followed by a turnover within " + (int) BUILD_UP_WINDOW_S + " seconds.",
                hits, all);
    }

    /** D1: a press (or pressing trigger) followed by a foul within 10 s. */
    public static Optional<Finding> pressThenFoul(List<Tag> tags) {
        List<Tag> all = safe(tags);
        List<Tag> fouls = ofKind(all, "foul");
        List<Double> hits = new ArrayList<>();
        for (Tag press : pressTags(all)) {
            boolean foulFollows = fouls.stream().anyMatch(f ->
                    inWindow(press.seconds(), f.seconds(), PRESS_FOUL_WINDOW_S));
            if (foulFollows) {
                hits.add(press.seconds());
            }
        }
        return finding(RULE_PRESS_THEN_FOUL, "Press then foul",
                "A press was followed by a foul within " + (int) PRESS_FOUL_WINDOW_S + " seconds.",
                hits, all);
    }

    /** Label for findings and comparisons: data tags make it measured, user tags make it your tags, none is assumed. */
    static EvidenceLabel labelOf(List<Tag> tags) {
        if (tags.isEmpty()) {
            return EvidenceLabel.ASSUMED;
        }
        boolean anyData = tags.stream().anyMatch(t -> t.origin() == Tag.Origin.DATA);
        return anyData ? EvidenceLabel.MEASURED : EvidenceLabel.YOUR_TAGS;
    }

    private static List<Tag> pressTags(List<Tag> tags) {
        List<Tag> out = new ArrayList<>(ofKind(tags, "press"));
        out.addAll(ofKind(tags, "pressing-trigger"));
        return out;
    }

    /** True when the later time falls from the earlier time up to the window, both ends included. */
    private static boolean inWindow(double from, double to, double window) {
        return to >= from && to - from <= window;
    }

    private static Optional<Finding> finding(String ruleId, String title, String detail, List<Double> hits,
                                             List<Tag> tags) {
        if (hits.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new Finding(ruleId, title, detail, hits.size(), hits, labelOf(tags)));
    }

    private static List<Tag> safe(List<Tag> tags) {
        return tags == null ? List.of() : tags;
    }

    private static List<Tag> ofKind(List<Tag> tags, String kind) {
        return tags.stream().filter(t -> kind.equals(t.kind())).collect(java.util.stream.Collectors.toList());
    }
}
