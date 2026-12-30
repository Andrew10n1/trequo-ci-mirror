package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Lane S5 — daily-session integration hook.
 *
 * DailySessionPlanner is a hot file owned by the daily-session lane, so this
 * lane does NOT edit it. Instead this hook produces plain task descriptors in
 * the planner's shape (stable id, title, minutes, difficulty 1..5, reason);
 * the merge queue maps them into planner tasks in one small, reviewed edit.
 * Merge-order note: land after transform-daily-session; if the planner's task
 * shape changed there, only {@link Task} field mapping changes.
 *
 * Difficulty follows the scaffolding stage and the football: a guided task is
 * shorter and supported, an OWN task against a stronger club is the hardest.
 * At most one season task per day is suggested — the season is a thread in
 * the daily session, not a second job. No streaks, no guilt: skipping a day
 * changes nothing except the fixture still being there tomorrow.
 */
final class SeasonDailyHook {
    private SeasonDailyHook() {}

    static final class Task {
        final String id;         // stable, e.g. "season.fixture-prep"
        final String title;
        final int minutes;
        final int difficulty;    // 1..5
        final String reason;     // why today, in learner language
        final SeasonScaffolding.Stage stage;
        Task(String id, String title, int minutes, int difficulty, String reason,
             SeasonScaffolding.Stage stage) {
            this.id = id; this.title = title; this.minutes = minutes;
            this.difficulty = difficulty; this.reason = reason; this.stage = stage;
        }
    }

    /**
     * Suggest today's season task, or null when the season has nothing honest
     * to ask (season complete and dossier already reviewed). Priority:
     * board-review reflection > next fixture prep > decision replay.
     */
    static Task suggest(SeasonCodec.State st) {
        if (st == null || st.season == null) return null;
        SeasonCampaign.Season s = st.season;
        int matchweek = SeasonCampaign.currentMatchweek(s);
        int total = SeasonCampaign.leagueRoundsTotal(s);

        // 1. Board review due → reflection task (FEEDBACK stage).
        if (SeasonBoard.reviewDue(matchweek, total, st.lastReviewMatchweek)
                && !st.reviews.isEmpty()) {
            SeasonBoard.Review last = st.reviews.get(st.reviews.size() - 1);
            SeasonScaffolding.Stage stage = SeasonScaffolding.stageFor(
                    st.portfolio, SeasonPortfolio.DecisionType.BOARD_FACING);
            return new Task("season.board-reflection",
                    "Board review reflection: write your plan",
                    stage == SeasonScaffolding.Stage.GUIDED ? 12 : 8,
                    stage == SeasonScaffolding.Stage.OWN ? 4 : 3,
                    "The board judged results " + fmt(last.resultsScore) + "/10 and process "
                            + fmt(last.processScore) + "/10. What changes, what stays, "
                            + "and what evidence will show it worked?",
                    stage);
        }

        // 2. Next fixture → preparation task at the right difficulty.
        SeasonCampaign.Fixture next = SeasonCampaign.nextLearnerFixture(s);
        if (next != null) {
            SeasonCampaign.Club me = s.learnerClub();
            String oppId = next.homeId.equals(me.id) ? next.awayId : next.homeId;
            SeasonCampaign.Club opp = s.club(oppId);
            boolean cup = next.competition == SeasonCampaign.Competition.CUP;
            SeasonPortfolio.DecisionType type = cup && isCupFinal(s, next)
                    ? SeasonPortfolio.DecisionType.CUP_FINAL
                    : SeasonPortfolio.DecisionType.SELECTION;
            SeasonScaffolding.Stage stage = SeasonScaffolding.stageFor(st.portfolio, type);
            double strengthGap = opp == null ? 0 : opp.strength - me.strength;
            int difficulty = 2
                    + (strengthGap >= 6 ? 2 : strengthGap >= 2 ? 1 : 0)
                    + (stage == SeasonScaffolding.Stage.OWN ? 1 : 0)
                    + (cup ? 1 : 0);
            difficulty = Math.max(1, Math.min(5, difficulty));
            String fixtureName = cup
                    ? SeasonCampaign.cupRoundName(next.round, clubsInCupRound(s, next.round))
                    : "Matchweek " + next.round;
            return new Task("season.fixture-prep",
                    "Prepare: " + fixtureName + " vs " + (opp == null ? "opponents" : opp.name),
                    stage == SeasonScaffolding.Stage.GUIDED ? 15 : 10,
                    difficulty,
                    (cup ? "One-off cup pressure: no table to hide in. "
                         : "League week " + next.round + " of " + total + ". ")
                            + SeasonScaffolding.stageLine(stage, type),
                    stage);
        }

        // 3. No fixture left → replay the hardest scored decision (FEEDBACK).
        SeasonPortfolio.Entry hardest = null;
        for (SeasonPortfolio.Entry e : st.portfolio.entries) {
            if (e.rubricScore >= 0 && (hardest == null || e.rubricScore < hardest.rubricScore)) {
                hardest = e;
            }
        }
        if (hardest != null) {
            return new Task("season.decision-replay",
                    "Decision replay: matchweek " + hardest.matchweek,
                    8, 3,
                    "Revisit \"" + hardest.decision + "\" (rubric " + fmt(hardest.rubricScore)
                            + "/10) with the outcome known. What would you price differently now?",
                    SeasonScaffolding.stageFor(st.portfolio, hardest.type));
        }
        return null;
    }

    /** All candidate tasks (for planner variants that want a choice). */
    static List<Task> candidates(SeasonCodec.State st) {
        List<Task> out = new ArrayList<>();
        Task t = suggest(st);
        if (t != null) out.add(t);
        return out;
    }

    private static boolean isCupFinal(SeasonCampaign.Season s, SeasonCampaign.Fixture f) {
        return f.competition == SeasonCampaign.Competition.CUP
                && clubsInCupRound(s, f.round) <= 2;
    }

    private static int clubsInCupRound(SeasonCampaign.Season s, int round) {
        int fixtures = 0;
        for (SeasonCampaign.Fixture f : s.fixtures) {
            if (f.competition == SeasonCampaign.Competition.CUP && f.round == round) fixtures++;
        }
        return fixtures * 2;
    }

    private static String fmt(double v) {
        return String.format(Locale.US, "%.1f", v);
    }
}
