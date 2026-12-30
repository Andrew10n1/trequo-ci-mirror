package com.pitchcraft.coach;

/** Stored assessor-evidence state for a lesson, split out of LearnHub
 *  (code-gates C-13: LearnHub past its line ceiling). Keys and the
 *  >=7/current rule are exactly what LearnHub had; LearnHub keeps the
 *  screens and calls these qualified. */
final class AssessorState {
    private AssessorState() {
    }

    static String rubricState(PitchCraftStore store, String id) {
        return LearnHubText.bindingState(store.getInt("rubric." + id, -1), store.get("rubric.bind." + id, ""),
                store.get("answer." + id, ""));
    }

    static String transferState(PitchCraftStore store, String id) {
        return LearnHubText.bindingState(store.getInt("transfer.rubric." + id, -1), store.get("transfer.bind." + id, ""),
                store.get("transfer.answer." + id, ""));
    }

    /** Level 3 evidence: score >= 7 on exactly the current text. Legacy and stale estimates do not count towards a new award. */
    static boolean rubricQualifies(PitchCraftStore store, String id) {
        return store.getInt("rubric." + id, 0) >= 7 && "current".equals(rubricState(store, id));
    }

    static boolean transferQualifies(PitchCraftStore store, String id) {
        return store.getInt("transfer.rubric." + id, 0) >= 7 && "current".equals(transferState(store, id));
    }
}
