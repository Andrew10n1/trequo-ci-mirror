package com.pitchcraft.coach.upgrade;

import java.util.ArrayList;
import java.util.List;

/**
 * Plan training: MD-4..MD+1 week builder (own-words design, 15 Dec 2026).
 * Load units are arbitrary session-RPE style units entered by the learner.
 * Progression caps are ASSUMED heuristics for learning, status UNREVIEWED:
 * they teach planning trade-offs, they are not medical or performance advice.
 */
public final class PeriodisationWeekBuilder {
    public enum DayCode { MD_MINUS_4, MD_MINUS_3, MD_MINUS_2, MD_MINUS_1, MATCH, MD_PLUS_1 }
    public enum Focus { RECOVERY, STRENGTH_DUEL, ENDURANCE_GAME, SPEED_TACTICAL, ACTIVATION, MATCH, RECOVERY_REVIEW }

    public record DayPlan(DayCode day, Focus focus, int loadUnits, int intensityCapPercent,
                          String cue, String commitQuestion) {}
    public record WeekPlan(List<DayPlan> days, int totalLoad, int previousWeekLoad,
                           double changePercent, double monotony, List<String> warnings,
                           String evidenceStatus, String modelLabel) {}

    public static final String EVIDENCE_STATUS = "UNREVIEWED";
    public static final String MODEL_LABEL = "ASSUMED heuristic - not medical/performance advice";
    public static final double MAX_WEEKLY_RISE_PERCENT = 10.0;

    private PeriodisationWeekBuilder() {}

    /**
     * @param previousWeekLoad last week's total load units (>0)
     * @param requestedRisePercent learner's committed rise; capped at +10%
     * @param congested true when another match follows within 4 days (extra taper)
     */
    public static WeekPlan build(int previousWeekLoad, double requestedRisePercent, boolean congested) {
        if (previousWeekLoad <= 0) throw new IllegalArgumentException("previousWeekLoad must be > 0");
        List<String> warnings = new ArrayList<>();
        double rise = requestedRisePercent;
        if (rise > MAX_WEEKLY_RISE_PERCENT) {
            warnings.add("Rise capped at +" + (int) MAX_WEEKLY_RISE_PERCENT
                    + "% (ASSUMED cap): you committed +" + requestedRisePercent + "%.");
            rise = MAX_WEEKLY_RISE_PERCENT;
        }
        if (rise < -30.0) { warnings.add("Deload deeper than -30%: check it is planned, not drift."); }
        int target = (int) Math.round(previousWeekLoad * (1.0 + rise / 100.0));
        // Shares of weekly load: heavy MD-4/MD-3, taper MD-2/MD-1, match is the peak
        // stimulus but not counted as training load, MD+1 recovery only.
        double[] share = congested
                ? new double[]{0.30, 0.34, 0.20, 0.08, 0.00, 0.08}
                : new double[]{0.32, 0.36, 0.18, 0.07, 0.00, 0.07};
        Focus[] focus = {Focus.STRENGTH_DUEL, Focus.ENDURANCE_GAME, Focus.SPEED_TACTICAL,
                Focus.ACTIVATION, Focus.MATCH, Focus.RECOVERY_REVIEW};
        int[] cap = {85, 90, 95, 60, 100, 50};
        String[] cue = {
            "MD-4: duels and strength, small spaces, full recoveries.",
            "MD-3: biggest game load - endurance through the team idea.",
            "MD-2: fast and sharp, short reps, match picture clear.",
            "MD-1: activation only - leave them hungry, not tired.",
            "Match: the week's real test; note what transferred.",
            "MD+1: recover, review one clip, plan the next week."};
        String[] commit = {
            "Commit: which duel quality must improve before match day?",
            "Commit: what team behaviour proves today's load worked?",
            "Commit: which match picture will you rehearse at speed?",
            "Commit: what will you cut if legs look heavy today?",
            "Commit before kick-off: predict our first scoring chance route.",
            "Commit: what one thing changes in next week's plan, and why?"};
        DayCode[] days = DayCode.values();
        List<DayPlan> plans = new ArrayList<>();
        int allocated = 0;
        for (int i = 0; i < days.length; i++) {
            int load = (i == 1) ? target - allocated - sumShares(target, share, 2)
                    : (int) Math.round(target * share[i]);
            if (i != 1) allocated += load; else allocated += load;
            plans.add(new DayPlan(days[i], focus[i], load, cap[i], cue[i], commit[i]));
        }
        int total = plans.stream().mapToInt(DayPlan::loadUnits).sum();
        // Monotony (mean/SD of training days): high monotony = same load daily.
        double[] loads = plans.stream().filter(d -> d.day() != DayCode.MATCH)
                .mapToDouble(DayPlan::loadUnits).toArray();
        double mean = java.util.Arrays.stream(loads).average().orElse(0);
        double var = java.util.Arrays.stream(loads).map(x -> (x - mean) * (x - mean)).average().orElse(0);
        double monotony = var == 0 ? 0 : mean / Math.sqrt(var);
        if (monotony > 2.0) warnings.add("High monotony (ASSUMED flag >2.0): vary hard and easy days more.");
        if (plans.get(3).loadUnits() > plans.get(2).loadUnits())
            warnings.add("MD-1 load above MD-2: taper broken.");
        double change = 100.0 * (total - previousWeekLoad) / previousWeekLoad;
        return new WeekPlan(List.copyOf(plans), total, previousWeekLoad, change,
                monotony, List.copyOf(warnings), EVIDENCE_STATUS, MODEL_LABEL);
    }

    private static int sumShares(int target, double[] share, int from) {
        int s = 0;
        for (int i = from; i < share.length; i++) s += (int) Math.round(target * share[i]);
        return s;
    }
}
