package com.pitchcraft.coach.hub;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Rule-based checks on tags. Each rule is a plain counting rule with a fixed window, so the result
 * can be checked by hand. Labels: tags from the user are "your tags"; tags from a data source are
 * "measured". A rule that finds nothing returns no finding, never a guess.
 */
public final class TagDetectors {

    /** A turnover followed by a shot within this many seconds is counted. */
    public static final double TURNOVER_TO_SHOT_WINDOW_S = 10.0;
    /** A press with no turnover within this many seconds is counted. */
    public static final double PRESS_RECOVERY_WINDOW_S = 15.0;

    public static final String RULE_TURNOVER_TO_SHOT = "T1";
    public static final String RULE_PRESS_NO_RECOVERY = "T2";

    private TagDetectors() {
    }

    /** Runs every rule over one match's tags. Returns findings only for rules that matched. */
    public static List<Finding> run(List<Tag> tags) {
        List<Tag> sorted = new ArrayList<>(tags == null ? List.of() : tags);
        sorted.sort(Comparator.comparingDouble(Tag::seconds));
        List<Finding> out = new ArrayList<>();
        addIfAny(out, turnoverToShot(sorted));
        addIfAny(out, pressWithoutRecovery(sorted));
        return List.copyOf(out);
    }

    private static Finding turnoverToShot(List<Tag> tags) {
        List<Double> hits = new ArrayList<>();
        for (Tag turnover : ofKind(tags, "turnover")) {
            boolean shotFollows = ofKind(tags, "shot").stream().anyMatch(shot ->
                    shot.seconds() >= turnover.seconds()
                            && shot.seconds() - turnover.seconds() <= TURNOVER_TO_SHOT_WINDOW_S);
            if (shotFollows) {
                hits.add(turnover.seconds());
            }
        }
        return finding(RULE_TURNOVER_TO_SHOT, "Turnover then shot",
                "A turnover was followed by a shot within " + (int) TURNOVER_TO_SHOT_WINDOW_S + " seconds.",
                hits, tags);
    }

    private static Finding pressWithoutRecovery(List<Tag> tags) {
        List<Double> hits = new ArrayList<>();
        List<Tag> turnovers = ofKind(tags, "turnover");
        for (Tag press : tags) {
            if (!("press".equals(press.kind()) || "pressing-trigger".equals(press.kind()))) {
                continue;
            }
            boolean recovered = turnovers.stream().anyMatch(t ->
                    t.seconds() >= press.seconds()
                            && t.seconds() - press.seconds() <= PRESS_RECOVERY_WINDOW_S);
            if (!recovered) {
                hits.add(press.seconds());
            }
        }
        return finding(RULE_PRESS_NO_RECOVERY, "Press without a turnover",
                "A press was not followed by a turnover within " + (int) PRESS_RECOVERY_WINDOW_S + " seconds.",
                hits, tags);
    }

    private static Finding finding(String ruleId, String title, String detail, List<Double> hits,
                                   List<Tag> tags) {
        if (hits.isEmpty()) {
            return null;
        }
        return new Finding(ruleId, title, detail, hits.size(), hits, labelOf(tags));
    }

    private static void addIfAny(List<Finding> out, Finding finding) {
        if (finding != null) {
            out.add(finding);
        }
    }

    private static List<Tag> ofKind(List<Tag> tags, String kind) {
        return tags.stream().filter(t -> kind.equals(t.kind())).collect(java.util.stream.Collectors.toList());
    }

    private static EvidenceLabel labelOf(List<Tag> tags) {
        boolean anyData = tags.stream().anyMatch(t -> t.origin() == Tag.Origin.DATA);
        return anyData ? EvidenceLabel.MEASURED : EvidenceLabel.YOUR_TAGS;
    }
}
