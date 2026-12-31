package com.pitchcraft.coach;

import java.util.HashMap;
import java.util.Map;

/**
 * Taught-before-used gate (engine only, unwired primitive): a metric family may be used in a
 * tool only after its AnalysisLearn module is done, or after Andrew
 * explicitly skips with the skip recorded. Passing networks and shot maps
 * were used with no module; they now map to named modules that must be
 * authored (gap named, gate closed until then — never silently open).
 */
final class TaughtBeforeUsed {
    private TaughtBeforeUsed() {}

    static final String SKIP_PREFIX = "trequo.taught.skip.";

    /** Metric family -> AnalysisLearn module id that teaches it. */
    private static final Map<String, String> MODULE_FOR = new HashMap<>();
    static {
        MODULE_FOR.put("xg", "read-xg");
        MODULE_FOR.put("chance-vs-finishing", "chance-vs-finishing");
        MODULE_FOR.put("ppda", "pressing-ppda");
        MODULE_FOR.put("pressing", "pressing-ppda");
        MODULE_FOR.put("field-tilt", "progression-tilt");
        MODULE_FOR.put("progression", "progression-tilt");
        MODULE_FOR.put("uncertainty", "sample-uncertainty");
        MODULE_FOR.put("percentile", "benchmark-percentile");
        MODULE_FOR.put("tracking", "reading-tracking");
        MODULE_FOR.put("pitch-control", "reading-tracking");
        MODULE_FOR.put("space", "reading-tracking");
        MODULE_FOR.put("xt", "action-value-xt-vaep");
        MODULE_FOR.put("vaep", "action-value-xt-vaep");
        MODULE_FOR.put("cohort", "cohort-pitfalls");
        MODULE_FOR.put("opponent-adjustment", "opponent-adjustment");
        MODULE_FOR.put("set-piece", "set-piece-value");
        MODULE_FOR.put("gk-post-shot", "gk-post-shot");
        // Gaps: no module exists yet. Gate stays closed, gap is named.
        MODULE_FOR.put("passing-network", "passing-networks"); // TO AUTHOR
        MODULE_FOR.put("shot-map", "shot-maps");               // TO AUTHOR
    }

    static String moduleFor(String family) {
        return family == null ? null : MODULE_FOR.get(family.trim().toLowerCase()
                .replace(" ", "-").replace("_", "-")
                .replace("pass-network", "passing-network")
                .replace("passing-networks", "passing-network")
                .replace("shot-maps", "shot-map"));
    }

    static boolean moduleExists(String moduleId) {
        if (moduleId == null) return false;
        for (AnalysisLearn.Module m : AnalysisLearn.modules())
            if (m.id.equals(moduleId)) return true;
        return false;
    }

    enum Verdict { ALLOWED_TAUGHT, ALLOWED_SKIPPED, TEACH_FIRST, MODULE_MISSING, UNKNOWN_FAMILY }

    static Verdict check(KeyValueStore kv, String family) {
        String module = moduleFor(family);
        if (module == null) return Verdict.UNKNOWN_FAMILY;
        if (!moduleExists(module)) return Verdict.MODULE_MISSING;
        if (kv != null && AnalysisLearn.isDone(kv, module) && AnalysisLearn.wasCorrect(kv, module))
            return Verdict.ALLOWED_TAUGHT;
        if (kv != null && "1".equals(kv.get(SKIP_PREFIX + module, "")))
            return Verdict.ALLOWED_SKIPPED;
        return Verdict.TEACH_FIRST;
    }

    /** Explicit skip, recorded; never implied by opening a tool. */
    static boolean recordSkip(KeyValueStore kv, String family) {
        String module = moduleFor(family);
        if (kv == null || module == null || !moduleExists(module)) return false;
        kv.put(SKIP_PREFIX + module, "1");
        return true;
    }
}
