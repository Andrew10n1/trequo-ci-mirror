package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Lane S5 — the three learning stages for season-scale decisions, implementing
 * the shared fade spec locally. Lane S4 owns the shared ScaffoldingPolicy;
 * on merge this class delegates to it and keeps only the season-specific
 * prompts. The rule must not drift: change it in S4, not here.
 *
 * Stages (owner directive, everywhere):
 *   1 GUIDED   — assistant-coach walkthroughs, predicted-impact hints,
 *                worked examples.
 *   2 OWN      — full control, scaffolding removed.
 *   3 FEEDBACK — consequence + debrief (board reviews, portfolio, dossier).
 * Feedback is always present after a decision; the fade governs guidance
 * BEFORE the decision.
 *
 * Fade rule (shared spec): fewer than 3 scored decisions of a type = GUIDED;
 * 3–9 = FADING (hints on request, no walkthrough); 10+ with rubric average
 * at/above {@link #OWN_RUBRIC_THRESHOLD} = OWN. A new decision type (first
 * cup final, first relegation fight, first board ultimatum) returns to GUIDED
 * for its first 2, however experienced the learner is elsewhere.
 */
final class SeasonScaffolding {
    private SeasonScaffolding() {}

    /** Stated threshold: rubric average (0..10) needed to run a type solo. */
    static final double OWN_RUBRIC_THRESHOLD = 6.0;
    static final int GUIDED_BELOW = 3;
    static final int OWN_FROM = 10;
    static final int NEW_TYPE_GUIDED_FIRST = 2;

    enum Stage { GUIDED, FADING, OWN }

    static boolean isNewType(SeasonPortfolio.DecisionType t) {
        return t == SeasonPortfolio.DecisionType.CUP_FINAL
                || t == SeasonPortfolio.DecisionType.RELEGATION_FIGHT
                || t == SeasonPortfolio.DecisionType.BOARD_ULTIMATUM;
    }

    static Stage stageFor(SeasonPortfolio.Portfolio portfolio,
                          SeasonPortfolio.DecisionType type) {
        int seen = portfolio.countOf(type);
        if (isNewType(type) && seen < NEW_TYPE_GUIDED_FIRST) return Stage.GUIDED;
        int scored = portfolio.scoredCount(type);
        if (scored < GUIDED_BELOW) return Stage.GUIDED;
        if (scored < OWN_FROM) return Stage.FADING;
        double avg = portfolio.rubricAverage(type);
        return avg >= OWN_RUBRIC_THRESHOLD ? Stage.OWN : Stage.FADING;
    }

    static String stageLine(Stage stage, SeasonPortfolio.DecisionType type) {
        switch (stage) {
            case GUIDED:
                return "Guided: your assistant coach walks this through with you first. "
                        + "You still make the call.";
            case FADING:
                return "Mostly yours: hints are one tap away, no walkthrough. "
                        + "Guidance returns automatically for a brand-new kind of decision.";
            default:
                return "On your own: " + SeasonPortfolio.label(type).toLowerCase(Locale.US)
                        + " is a proven strength in your portfolio. Debrief still follows every call.";
        }
    }

    // ------------------------------------------------------------- GUIDED copy

    /** Pre-season planning walkthrough (assistant coach voice). */
    static List<String> preSeasonWalkthrough(SeasonCampaign.Season season,
                                             SeasonBoard.Objectives objectives) {
        List<String> out = new ArrayList<>();
        SeasonCampaign.Club me = season.learnerClub();
        out.add("Assistant coach: before a ball is kicked, three decisions shape the season.");
        out.add("1. Read the board's objectives honestly. They ask for top "
                + objectives.targetPosition + ", " + objectives.cupTarget.toLowerCase(Locale.US)
                + ", and " + Math.round(objectives.youthMinutesShareTarget * 100)
                + "% of minutes for U21 players. Predicted impact: chasing the table by "
                + "benching youth trades next season's squad for this month's points — "
                + "the board scores both, separately.");
        out.add("2. Pick where development minutes live. Young players grow from minutes "
                + "in a fitting role; seniors decline. Decide now which weeks are "
                + "development weeks (cup early rounds, safe league weeks) so rotation "
                + "is a plan, not a panic.");
        out.add("3. Set your process line. Chance quality for/against is what you control; "
                + "the table is partly variance. If xG says you are out-creating teams, "
                + "hold your nerve in a bad month — the board review will show why.");
        if (me != null) {
            out.add("Your club (" + me.name + ", fictional) starts mid-strength by design: "
                    + "promotion and relegation are both reachable, so every race teaches.");
        }
        out.add("Worked example: a coach who finished 8th with the league's 3rd-best "
                + "chance quality and 24% youth minutes kept the board's trust and the "
                + "budget grew. A coach who finished 5th while being out-created every "
                + "week was warned. Process is protection.");
        return out;
    }

    /** Predicted-impact hints shown before a board-facing decision (GUIDED). */
    static List<String> boardObjectiveHints(SeasonBoard.Objectives objectives,
                                            SeasonBoard.Indicators now) {
        List<String> out = new ArrayList<>();
        out.add("Predicted impact: accepting a higher target raises budget headroom now, "
                + "but every review judges you against it. Accept only what your process "
                + "numbers can defend.");
        if (now.xgForPerMatch >= 0) {
            out.add(String.format(Locale.US,
                    "Your chance quality is %.2f for vs %.2f against per match. %s",
                    now.xgForPerMatch, now.xgAgainstPerMatch,
                    now.xgForPerMatch >= now.xgAgainstPerMatch
                            ? "That process supports an ambitious objective."
                            : "That process argues for a patient objective until creation improves."));
        }
        out.add("Youth objective is " + Math.round(objectives.youthMinutesShareTarget * 100)
                + "% of minutes. Predicted impact: meeting it grows sellable, improving "
                + "players; missing it is scored even in a winning season.");
        return out;
    }

    /** First-time walkthroughs for new decision types (guidance returns). */
    static List<String> newTypeWalkthrough(SeasonPortfolio.DecisionType type) {
        List<String> out = new ArrayList<>();
        switch (type) {
            case CUP_FINAL:
                out.add("Assistant coach: a final is one match with no table to hide in. "
                        + "Decide your risk posture before kickoff: level at 75 minutes — "
                        + "chase it, or play for extra time and penalties? Both are plans; "
                        + "drifting is not.");
                out.add("Predicted impact: your strongest XI maximises today and spends "
                        + "freshness for the league week after. Name that trade-off in your "
                        + "prediction so the debrief can judge the decision, not just the trophy.");
                break;
            case RELEGATION_FIGHT:
                out.add("Assistant coach: relegation fights are arithmetic plus nerve. "
                        + "Count the points to safety, circle the fixtures against direct "
                        + "rivals (six-pointers), and decide where a draw is a good result.");
                out.add("Predicted impact: ultra-defensive setups protect a point and "
                        + "starve your chance quality. The board still reads process — "
                        + "survival with a plan beats survival by luck in the review.");
                break;
            case BOARD_ULTIMATUM:
                out.add("Assistant coach: an ultimatum is judged on the plan as much as "
                        + "the points. Write what changes, what stays, and what evidence "
                        + "will show it worked — before the next match, not after.");
                out.add("Predicted impact: blaming variance when process is also poor "
                        + "reads as evasion. Owning the process numbers buys credibility "
                        + "even in a bad month.");
                break;
            default:
                out.add("Assistant coach: new kind of decision — we walk it through together first.");
        }
        return out;
    }

    /** Worked-example season review, shown in GUIDED before his first real one. */
    static List<String> workedExampleReview() {
        List<String> out = new ArrayList<>();
        out.add("WORKED EXAMPLE (fictional, for learning the shape of a review):");
        out.add("Finished 6th of 12 with 38 points (objective: top 5). Results 5.4/10, "
                + "process 7.1/10 — judged separately, on purpose.");
        out.add("Chance quality 1.62 for vs 1.18 against: the process was top-four level; "
                + "finishing variance cost the objective. Board verdict: on track, budget "
                + "headroom increased.");
        out.add("Strongest call: rotating in the cup to give two U21 players 90 minutes "
                + "each (rubric 8.5/10). Hardest lesson: chasing a title-race match with "
                + "three forwards at 1-1 and losing the midfield (rubric 4.0/10). "
                + "Coach K asks: what was your rest-defence when you made that change?");
        out.add("Your review will cite your stored decisions the same way — context, "
                + "prediction, outcome, rubric. Nothing is invented.");
        return out;
    }

    /** FEEDBACK stage prompt after any major call. */
    static String debriefPrompt(SeasonPortfolio.Entry entry) {
        return "Debrief: you decided \"" + entry.decision + "\""
                + (entry.prediction.isEmpty() ? " with no recorded prediction. "
                        + "Next time, price your confidence before the outcome — calibration is a skill."
                        : " predicting \"" + entry.prediction + "\". Did the outcome judge "
                        + "the decision, or just the variance? Answer before you see the rubric.");
    }
}
