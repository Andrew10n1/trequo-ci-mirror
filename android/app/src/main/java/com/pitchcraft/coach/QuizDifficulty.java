package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Lane 6 fix-all (2026-12-24): quiz difficulty metadata (1-5) with derived
 * defaults and a filter predicate for quiz UI.
 *
 * <p>Honesty: no item-response calibration exists yet, so difficulty is a
 * labelled derived default — licence stage sets the band (C=1, B=2, A=3,
 * Pro=4), scenario-length options sit one band up, capped at 5. It exists
 * for ordering/filtering ("show me harder questions"), never as a measured
 * claim. An authored {@code difficulty} field on a question always wins over
 * the default, so per-item calibration can land item by item.
 */
final class QuizDifficulty {

    static final String LABEL = "Difficulty is a derived default (licence stage + question shape), "
            + "not measured from learner responses yet.";

    private QuizDifficulty() {}

    static int stageBand(String licenceStage) {
        if (licenceStage == null) return 2;
        switch (licenceStage.trim()) {
            case "C": return 1;
            case "B": return 2;
            case "A": return 3;
            case "Pro": return 4;
            default: return 2;
        }
    }

    /** Difficulty for one quiz question object ({q, opts, correct, why[, difficulty]}). */
    static int of(JSONObject question, String licenceStage) {
        if (question == null) return stageBand(licenceStage);
        int authored = question.optInt("difficulty", 0);
        if (authored >= 1 && authored <= 5) return authored;
        int band = stageBand(licenceStage);
        String stem = question.optString("q", question.optString("question", "")).trim();
        boolean longStem = !stem.isEmpty() && stem.split("\\s+").length >= 22;
        JSONArray opts = question.optJSONArray("opts");
        if (opts == null) opts = question.optJSONArray("options");
        if (opts != null && opts.length() > 0) {
            boolean scenario = true;
            for (int i = 0; i < opts.length(); i++) {
                String opt = opts.optString(i, "").trim();
                if (opt.isEmpty() || opt.split("\\s+").length < 8) scenario = false;
            }
            if (scenario && longStem) band++;
        }
        return Math.min(5, band);
    }

    /** Filter predicate for quiz UI chips: min/max inclusive, 0 = unbounded. */
    static boolean matches(JSONObject question, String licenceStage, int min, int max) {
        int d = of(question, licenceStage);
        return (min <= 0 || d >= min) && (max <= 0 || d <= max);
    }

    static String bandLabel(int difficulty) {
        switch (difficulty) {
            case 1: return "Foundation";
            case 2: return "Application";
            case 3: return "Analysis";
            case 4: return "Pro";
            case 5: return "Stretch";
            default: return "Unrated";
        }
    }
}
