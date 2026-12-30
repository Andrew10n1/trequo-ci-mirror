package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Lane S5 — board expectations and periodic board reviews.
 *
 * Design rule (owner directive): a board that only reads the table teaches the
 * wrong lesson. Every review therefore judges PROCESS and RESULTS separately:
 * chance quality for/against (xG per match when the simulator recorded it),
 * youth minutes share, and budget health sit next to league position. A team
 * losing narrowly while creating better chances is told so; a team winning
 * while being out-created is warned, not flattered.
 *
 * Consequences are career-realistic but never guilt mechanics: no streaks, no
 * shaming, no punishment loops. The board can revise objectives, adjust the
 * budget, or set an ultimatum as a narrative learning event (a new decision
 * type that reintroduces guidance — see SeasonScaffolding). Losing the job is
 * modelled as a season outcome with a debrief, not a fail state that blocks
 * learning.
 *
 * Honest modelling: budget health and objective bands are simplifications,
 * labelled as such in every narrative string that uses them.
 */
final class SeasonBoard {
    private SeasonBoard() {}

    /** Review cadence: every 6 matchweeks, plus a season-end review. */
    static final int REVIEW_EVERY_MATCHWEEKS = 6;

    enum Verdict { EXCEEDING, ON_TRACK, CONCERN, ULTIMATUM }

    static final class Objectives {
        int targetPosition;        // finish at or above this
        String cupTarget;          // e.g. "Reach the cup quarter-final"
        double youthMinutesShareTarget; // 0..1 of total minutes to U21 players
        double budgetHealthFloor;  // 0..100 modelled index; stay at/above
        Objectives(int targetPosition, String cupTarget, double youthTarget, double budgetFloor) {
            this.targetPosition = targetPosition; this.cupTarget = cupTarget;
            this.youthMinutesShareTarget = youthTarget; this.budgetHealthFloor = budgetFloor;
        }
    }

    /** Inputs a review reads. All values come from real season state, never invented. */
    static final class Indicators {
        int position;
        int clubsInLeague;
        int matchweek;
        int matchweeksTotal;
        double xgForPerMatch = -1;     // -1 = not recorded yet
        double xgAgainstPerMatch = -1;
        double youthMinutesShare = -1; // -1 = not recorded yet
        double budgetHealth = -1;      // modelled 0..100, -1 = not set
        int points;
        double pointsPerMatch;
    }

    static final class Review {
        int matchweek;
        Verdict verdict;
        double resultsScore;  // 0..10, position vs objective + points pace
        double processScore;  // 0..10, chance quality + youth + budget
        final List<String> lines = new ArrayList<>();      // honest narrative
        final List<String> consequences = new ArrayList<>(); // career-realistic, no guilt
        boolean newDecisionType; // first ultimatum etc. → guidance returns
    }

    /**
     * Objectives scaled to the learner club's modelled strength rank, so the
     * board asks for a stretch that is hard but reachable — and says why.
     * Predicted-impact hint text for the GUIDED stage lives in SeasonScaffolding.
     */
    static Objectives objectivesFor(SeasonCampaign.Season s) {
        SeasonCampaign.Club me = s.learnerClub();
        int stronger = 0;
        if (me != null) {
            for (SeasonCampaign.Club c : s.clubs) if (c.strength > me.strength) stronger++;
        }
        int expected = stronger + 1;                 // strength-rank finish
        int target = Math.max(1, expected - 1);      // board asks one place better
        return new Objectives(target, "Reach the cup quarter-final", 0.18, 45);
    }

    static boolean reviewDue(int matchweek, int matchweeksTotal, int lastReviewMatchweek) {
        if (matchweek >= matchweeksTotal) return lastReviewMatchweek < matchweeksTotal;
        return matchweek >= REVIEW_EVERY_MATCHWEEKS
                && matchweek - lastReviewMatchweek >= REVIEW_EVERY_MATCHWEEKS;
    }

    static Indicators indicatorsFrom(SeasonCampaign.Season s, double youthMinutesShare,
                                     double budgetHealth) {
        Indicators in = new Indicators();
        SeasonCampaign.Club me = s.learnerClub();
        in.clubsInLeague = s.clubs.size();
        in.matchweeksTotal = SeasonCampaign.leagueRoundsTotal(s);
        in.matchweek = SeasonCampaign.currentMatchweek(s);
        if (me != null) {
            in.position = SeasonCampaign.positionOf(s, me.id);
            for (SeasonCampaign.TableRow row : SeasonCampaign.table(s)) {
                if (row.club.id.equals(me.id)) {
                    in.points = row.points;
                    in.pointsPerMatch = row.played == 0 ? 0 : (double) row.points / row.played;
                }
            }
        }
        double[] xg = SeasonCampaign.learnerXgTotals(s);
        if (xg[2] > 0) {
            in.xgForPerMatch = xg[0] / xg[2];
            in.xgAgainstPerMatch = xg[1] / xg[2];
        }
        in.youthMinutesShare = youthMinutesShare;
        in.budgetHealth = budgetHealth;
        return in;
    }

    /**
     * The review itself. Scores are transparent arithmetic, shown to the
     * learner with the inputs, so the board is a teacher with a rubric — not
     * a random mood. priorUltimatums lets the first ultimatum be flagged as a
     * new decision type (guidance returns briefly).
     */
    static Review review(Objectives obj, Indicators in, int priorUltimatums) {
        Review r = new Review();
        r.matchweek = in.matchweek;

        // --- Results: position vs target, softened early in the season.
        double seasonProgress = in.matchweeksTotal == 0 ? 1
                : Math.min(1.0, (double) in.matchweek / in.matchweeksTotal);
        int placesOff = in.position - obj.targetPosition; // + = below target
        double results = 6.0 - placesOff * 0.9;
        // Points pace sanity: 2.0/match is title pace, 1.0 is relegation pace.
        results += (in.pointsPerMatch - 1.4) * 1.2;
        // Early-season table noise counts for less.
        results = 6.0 + (results - 6.0) * (0.45 + 0.55 * seasonProgress);
        r.resultsScore = clamp10(results);

        // --- Process: chance quality, youth pathway, budget health.
        double process = 5.0;
        int processInputs = 0;
        if (in.xgForPerMatch >= 0 && in.xgAgainstPerMatch >= 0) {
            double diff = in.xgForPerMatch - in.xgAgainstPerMatch;
            process += clamp(diff * 2.2, -2.6, 2.6);
            processInputs++;
            r.lines.add(String.format(Locale.US,
                    "Chance quality: %.2f xG created vs %.2f conceded per match (%s). %s",
                    in.xgForPerMatch, in.xgAgainstPerMatch,
                    diff >= 0 ? "you are out-creating opponents" : "opponents are out-creating you",
                    diff >= 0 && placesOff > 0
                            ? "The process is ahead of the table — keep the structure, results usually follow."
                            : diff < 0 && placesOff <= 0
                            ? "Results are ahead of the process — enjoy them, but this pace is fragile."
                            : "Process and table agree; no hidden story either way."));
        } else {
            r.lines.add("Chance quality: not recorded yet — play simulator matches with xG "
                    + "tracking and the board will judge process, not just scorelines.");
        }
        if (in.youthMinutesShare >= 0) {
            double gap = in.youthMinutesShare - obj.youthMinutesShareTarget;
            process += clamp(gap * 8.0, -1.6, 1.2);
            processInputs++;
            r.lines.add(String.format(Locale.US,
                    "Youth pathway: %.0f%% of minutes to U21 players (objective %.0f%%). %s",
                    in.youthMinutesShare * 100, obj.youthMinutesShareTarget * 100,
                    gap >= 0 ? "The pathway is real, not a brochure."
                             : "Young players need minutes to develop — find them in the right weeks."));
        }
        if (in.budgetHealth >= 0) {
            double gap = in.budgetHealth - obj.budgetHealthFloor;
            process += clamp(gap * 0.03, -1.5, 1.0);
            processInputs++;
            r.lines.add(String.format(Locale.US,
                    "Budget health (modelled index): %.0f/100, floor %.0f. %s",
                    in.budgetHealth, obj.budgetHealthFloor,
                    gap >= 0 ? "Sustainable." : "Spending is outrunning the club — the next window gets smaller."));
        }
        r.processScore = processInputs == 0 ? 5.0 : clamp10(process);

        r.lines.add(0, String.format(Locale.US,
                "League position %d of %d (objective: top %d) after matchweek %d of %d. "
                        + "Results %.1f/10, process %.1f/10 — judged separately, on purpose.",
                in.position, in.clubsInLeague, obj.targetPosition,
                in.matchweek, in.matchweeksTotal, r.resultsScore, r.processScore));

        double combined = 0.5 * r.resultsScore + 0.5 * r.processScore;
        // An ultimatum needs BOTH poor results and poor process, sustained past
        // the early season. Bad luck alone never triggers it; neither does one
        // bad month with a healthy process underneath.
        if (r.resultsScore < 3.2 && r.processScore < 4.0 && seasonProgress >= 0.4) {
            r.verdict = Verdict.ULTIMATUM;
            r.newDecisionType = priorUltimatums == 0;
            r.consequences.add("The board sets a clear ultimatum: show a credible plan and "
                    + "improved performances over the next block of matches. This is a career "
                    + "moment to learn from — your assistant coach will walk through it with you.");
            r.consequences.add("Transfer budget frozen until the next review (modelled).");
        } else if (combined >= 7.2) {
            r.verdict = Verdict.EXCEEDING;
            r.consequences.add("The board raises its trust: budget health headroom increases "
                    + "and objectives stay as agreed — no moving goalposts mid-season.");
        } else if (combined >= 4.8) {
            r.verdict = Verdict.ON_TRACK;
            r.consequences.add("Objectives unchanged. The board's message: keep building.");
        } else {
            r.verdict = Verdict.CONCERN;
            r.consequences.add("The board asks for a written plan before the next review: "
                    + "what changes, what stays, and what evidence will show it worked. "
                    + "That reflection is assigned in your daily session.");
        }
        if (r.processScore >= 6.5 && r.resultsScore < 4.5 && r.verdict != Verdict.ULTIMATUM) {
            r.lines.add("Board note: we can see the work. Variance is not a verdict — "
                    + "the process score is protecting you, and it should.");
        }
        return r;
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }
    private static double clamp10(double v) { return clamp(v, 0, 10); }
}
