package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The one daily plan (point 5): {@link DailySessionPlanner} fed with today's evidence. Home renders it and
 * Learn's session card opens its first lesson, so both read the same answer. Moved out of HomeHub so Learn
 * can call it without a HomeHub instance. Its side effects are unchanged: reconciling mission completions,
 * and marking a debrief policy as re-offered once the planner has offered it.
 */
final class TodayPlan {
    private TodayPlan() {}

    /** The planned session for one day, and the mission the planner selected for it (null when none). */
    static final class Result {
        final DailySessionPlanner.Plan plan;
        final MissionScheduler.Mission mission;

        Result(DailySessionPlanner.Plan plan, MissionScheduler.Mission mission) {
            this.plan = plan;
            this.mission = mission;
        }
    }

    static Result compute(MainActivity a, long now) {
        JSONArray scenarios = loadScenarios(a);
        String planDay = DailySessionStore.dateString(now);
        DebriefPolicy.Policy policy = a.dailyStore == null ? null : a.dailyStore.latestPolicy(planDay);
        DailySessionStore.Focus focus = a.dailyStore == null ? null : a.dailyStore.yesterdayFocus(planDay);
        CoachFeedbackPolicy feedbackPolicy = CoachFeedbackPolicy.fromPolicy(policy,
                focus == null ? "" : focus.text, focus == null ? "" : focus.lessonId);
        List<DiagnosisLoop.ThemeVerdict> verdicts = diagnosisVerdicts(a, scenarios);
        List<String> weakThemes = weakThemeNames(verdicts);
        // Diagnostic seed (12 Dec 2026): the first-run mission's weakest themes focus
        // the planner only while DiagnosisLoop has no training evidence yet; real
        // evidence outranks the 12-answer starting estimate (mergeWeakThemes).
        List<String> focusedThemes = DiagnosticMission.mergeWeakThemes(weakThemes,
                DiagnosticMission.loadProfile(new StoreKeyValue(a.store),
                        DiagnosticMission.LATEST_KEY));
        // Mission slot (W6): reconcile completions from the surfaces' own
        // evidence stores, then select today's mission (weakest theme
        // first, spaced, tier-budgeted). No surface in the build, or every
        // type spaced out, selects null and the plan is exactly Lane 1's.
        StoreKeyValue missionStore = new StoreKeyValue(a.store);
        MissionScheduler.reconcile(missionStore, now, null);
        MissionScheduler.Mission mission = MissionScheduler.select(missionStore,
                focusedThemes, DailySession.budgetMin(missionStore), now, null);
        DailySessionPlanner.Inputs inputs = new DailySessionPlanner.Inputs()
                .mission(mission)
                .weakThemes(focusedThemes)
                .weakThemeEvidence(weakThemeEvidence(verdicts))
                .weeklyFocusIds(DailySessionPlanner.weeklyFocusIds(
                        a.curriculum.tracks(), scenarios, weakThemes,
                        focus == null ? "" : focus.lessonId))
                .interestIds(InterestStore.interestIds(new StoreKeyValue(a.store),
                        a.curriculum.tracks(), scenarios));
        DailySessionPlanner.Plan sessionPlan = DailySessionPlanner.plan(new StoreKeyValue(a.store),
                a.curriculum.tracks(), DJugendLessons.withoutDJugend(a, a.lessonsView()), scenarios, now, feedbackPolicy, inputs);
        // Learner authority (pin/skip) wins over the planner's order for this day.
        if (a.dailyStore != null) {
            DailySessionControls.apply(sessionPlan, a.dailyStore.partControls(planDay));
        }
        if (policy != null && policy.reofferedIn(sessionPlan.items, planDay) && a.dailyStore != null) {
            a.dailyStore.markPolicyReoffered(policy.date);
        }
        return new Result(sessionPlan, mission);
    }

    /**
     * The lesson today's plan opens first: the first item that names a lesson, whether a new lesson, a due recall
     * or a retrieval check (a weak result comes back as a recall, so it must still lead Learn's session card).
     * Decisions and missions name no lesson and are skipped. Null when the plan names none.
     */
    static JSONObject firstLesson(List<DailySession.Item> items, JSONArray tracks, JSONObject lessons) {
        if (items == null) return null;
        for (DailySession.Item item : items) {
            boolean names = DailySession.KIND_LESSON.equals(item.kind) || DailySession.KIND_DUE.equals(item.kind)
                    || DailySession.KIND_RETRIEVAL.equals(item.kind);
            if (names && !item.lessonId.isEmpty()) return DailySession.lessonJson(tracks, lessons, item.lessonId);
        }
        return null;
    }

    /** Decision scenarios for the session plan; null when the asset cannot be read. */
    static JSONArray loadScenarios(MainActivity a) {
        try {
            return new JSONObject(DecisionTrainerScreen.readAsset(a, "decision_scenarios.json")).optJSONArray("scenarios");
        } catch (Exception ignored) {
            return null;
        }
    }

    /** The triangulated theme verdicts (DiagnosisLoop) for today's evidence, or empty when the
        scenarios or templates cannot be read. */
    static List<DiagnosisLoop.ThemeVerdict> diagnosisVerdicts(MainActivity a, JSONArray scenarios) {
        try {
            JSONArray problems = new JSONObject(DecisionTrainerScreen.readAsset(a, "match_review_templates.json")).optJSONArray("problems");
            return DiagnosisLoop.themeVerdicts(
                    scenarios, a.curriculum.tracks(), problems, new StoreKeyValue(a.store));
        } catch (Exception ignored) {
            return new ArrayList<>();
        }
    }

    static List<String> weakThemeNames(List<DiagnosisLoop.ThemeVerdict> verdicts) {
        List<String> out = new ArrayList<>();
        if (verdicts == null) return out;
        DiagnosisLoop.ThemeVerdict weakest = DiagnosisLoop.weakest(verdicts);
        if (weakest != null && !weakest.theme.isEmpty()) out.add(weakest.theme);
        for (DiagnosisLoop.ThemeVerdict v : verdicts) {
            if (v == null || v.theme.isEmpty() || out.contains(v.theme)) continue;
            if (v.status == DiagnosisLoop.Status.DIAGNOSIS || v.status == DiagnosisLoop.Status.HINT) {
                out.add(v.theme);
            }
        }
        return out;
    }

    static Map<String, Integer> weakThemeEvidence(List<DiagnosisLoop.ThemeVerdict> verdicts) {
        Map<String, Integer> out = new LinkedHashMap<>();
        if (verdicts == null) return out;
        for (DiagnosisLoop.ThemeVerdict v : verdicts) {
            if (v == null || v.theme.isEmpty()) continue;
            if (v.status == DiagnosisLoop.Status.DIAGNOSIS) {
                out.put(v.theme, DailySessionPlanner.EVIDENCE_DIAGNOSIS);
            } else if (v.status == DiagnosisLoop.Status.HINT) {
                out.put(v.theme, DailySessionPlanner.EVIDENCE_HINT);
            }
        }
        return out;
    }
}
