package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Lane S5 — the decision portfolio: every major call of the season logged with
 * context, the learner's prediction, the outcome, and a rubric score. The
 * season review reads like a coaching dossier he can learn from and show.
 *
 * This is the FEEDBACK stage's memory. Predictions are frozen at decision
 * time (never edited after the outcome), so calibration — "when I say 70%,
 * how often am I right?" — is honest. Rubric scores come from the existing
 * debrief/rubric machinery where available; this class stores and aggregates
 * them, it does not invent scores.
 */
final class SeasonPortfolio {
    private SeasonPortfolio() {}

    enum DecisionType {
        SQUAD_BUILD,      // S2 surface, logged here
        SELECTION,        // team selection / rotation
        IN_MATCH,         // S4 surface, logged here
        BOARD_FACING,     // objectives, plans, ultimatum response
        CUP_FINAL,        // first final = new decision type (guidance returns)
        RELEGATION_FIGHT, // first relegation fight = new decision type
        BOARD_ULTIMATUM   // first ultimatum = new decision type
    }

    static final class Entry {
        final int id;
        final DecisionType type;
        final int matchweek;
        final String context;     // situation at decision time
        final String decision;    // what he chose, in his words or the option label
        final String prediction;  // frozen before the outcome; "" = none made
        final double predictedProbability; // 0..1, -1 = none
        String outcome = "";      // filled in after; never rewrites prediction
        Boolean predictionHeld;   // null until judged
        double rubricScore = -1;  // 0..10, -1 = not scored yet
        String coachKChallenge = ""; // the hard question, for the debrief
        Entry(int id, DecisionType type, int matchweek, String context, String decision,
              String prediction, double predictedProbability) {
            this.id = id; this.type = type; this.matchweek = matchweek;
            this.context = context; this.decision = decision;
            this.prediction = prediction;
            this.predictedProbability = predictedProbability;
        }
    }

    static final class Portfolio {
        final List<Entry> entries = new ArrayList<>();
        int nextId = 1;
        Entry log(DecisionType type, int matchweek, String context, String decision,
                  String prediction, double predictedProbability) {
            Entry e = new Entry(nextId++, type, matchweek, context, decision,
                    prediction, predictedProbability);
            entries.add(e);
            return e;
        }
        Entry entry(int id) {
            for (Entry e : entries) if (e.id == id) return e;
            return null;
        }
        int scoredCount(DecisionType type) {
            int n = 0;
            for (Entry e : entries) if (e.type == type && e.rubricScore >= 0) n++;
            return n;
        }
        /** Average rubric for a type, or -1 when nothing is scored yet. */
        double rubricAverage(DecisionType type) {
            double sum = 0; int n = 0;
            for (Entry e : entries) {
                if (e.type == type && e.rubricScore >= 0) { sum += e.rubricScore; n++; }
            }
            return n == 0 ? -1 : sum / n;
        }
        int countOf(DecisionType type) {
            int n = 0;
            for (Entry e : entries) if (e.type == type) n++;
            return n;
        }
    }

    /** Calibration: mean predicted probability vs how often predictions held. */
    static final class Calibration {
        int judged;
        double meanPredicted = -1;
        double heldRate = -1;
        String line = "No judged predictions yet — make a prediction before a big call "
                + "and the dossier will start measuring your calibration.";
    }

    static Calibration calibration(Portfolio p) {
        Calibration c = new Calibration();
        double predSum = 0; int held = 0;
        for (Entry e : p.entries) {
            if (e.predictionHeld != null && e.predictedProbability >= 0) {
                c.judged++;
                predSum += e.predictedProbability;
                if (e.predictionHeld) held++;
            }
        }
        if (c.judged > 0) {
            c.meanPredicted = predSum / c.judged;
            c.heldRate = (double) held / c.judged;
            double gap = c.meanPredicted - c.heldRate;
            c.line = String.format(Locale.US,
                    "Calibration over %d judged predictions: you predicted %.0f%% on average, "
                            + "and were right %.0f%% of the time. %s",
                    c.judged, c.meanPredicted * 100, c.heldRate * 100,
                    Math.abs(gap) <= 0.1 ? "Well calibrated — trust your reads, keep checking them."
                    : gap > 0 ? "Overconfident by that margin — widen your uncertainty before big calls."
                    : "Underconfident — your judgement is better than you price it. Back it more.");
        }
        return c;
    }

    /**
     * The season review dossier. Written to be read top to bottom and shown:
     * where the club finished, what the board said, how the squad developed,
     * the decisions that mattered (best and hardest, with evidence), and what
     * to carry into next season. Everything cited comes from stored state.
     */
    static List<String> seasonReview(SeasonCampaign.Season season,
                                     SeasonBoard.Objectives objectives,
                                     List<SeasonBoard.Review> reviews,
                                     List<SeasonDevelopment.PlayerState> squad,
                                     Portfolio portfolio) {
        List<String> out = new ArrayList<>();
        SeasonCampaign.Club me = season.learnerClub();
        SeasonCampaign.RaceStatus race = me == null ? null
                : SeasonCampaign.raceStatus(season, me.id);
        out.add("SEASON REVIEW — " + (me == null ? "your club" : me.name)
                + " (fictional club, modelled season)");
        if (race != null) {
            out.add(String.format(Locale.US,
                    "Finished %d of %d with %d points (board objective: top %d). %s",
                    race.position, season.clubs.size(), race.points,
                    objectives.targetPosition, race.headline));
        }
        double[] xg = SeasonCampaign.learnerXgTotals(season);
        if (xg[2] > 0) {
            out.add(String.format(Locale.US,
                    "Chance quality over %d tracked matches: %.2f xG for, %.2f against per match. "
                            + "This is the process line the board judged alongside the table.",
                    (int) xg[2], xg[0] / xg[2], xg[1] / xg[2]));
        }
        for (SeasonBoard.Review r : reviews) {
            out.add(String.format(Locale.US,
                    "Board review, matchweek %d: %s (results %.1f/10, process %.1f/10).",
                    r.matchweek, r.verdict.name().toLowerCase(Locale.US).replace('_', ' '),
                    r.resultsScore, r.processScore));
        }
        // Development: biggest riser + youth pathway.
        SeasonDevelopment.PlayerState riser = null;
        double bestGain = 0;
        for (SeasonDevelopment.PlayerState p : squad) {
            if (p.ratingHistory.isEmpty()) continue;
            double gain = p.rating - p.ratingHistory.get(0);
            if (gain > bestGain) { bestGain = gain; riser = p; }
        }
        if (riser != null && bestGain >= 0.5) {
            out.add(String.format(Locale.US,
                    "Development: %s (age %d) rose %.1f rating points to %.1f on %d minutes — "
                            + "minutes in a fitting role, made visible.",
                    riser.name, riser.age, bestGain, riser.rating, riser.minutesThisSeason));
        }
        double youth = SeasonDevelopment.youthMinutesShare(squad);
        if (youth >= 0) {
            out.add(String.format(Locale.US,
                    "Youth pathway: %.0f%% of minutes to U21 players (objective %.0f%%).",
                    youth * 100, objectives.youthMinutesShareTarget * 100));
        }
        // Decisions: counts, rubric by type, best + hardest with evidence.
        out.add("DECISION PORTFOLIO — " + portfolio.entries.size() + " major calls logged.");
        Map<DecisionType, Integer> counts = new LinkedHashMap<>();
        for (Entry e : portfolio.entries) counts.merge(e.type, 1, Integer::sum);
        for (Map.Entry<DecisionType, Integer> en : counts.entrySet()) {
            double avg = portfolio.rubricAverage(en.getKey());
            out.add("• " + label(en.getKey()) + ": " + en.getValue() + " calls"
                    + (avg >= 0 ? String.format(Locale.US, ", rubric average %.1f/10", avg)
                                : ", not scored yet"));
        }
        Entry best = null, hardest = null;
        for (Entry e : portfolio.entries) {
            if (e.rubricScore < 0) continue;
            if (best == null || e.rubricScore > best.rubricScore) best = e;
            if (hardest == null || e.rubricScore < hardest.rubricScore) hardest = e;
        }
        if (best != null) {
            out.add("Strongest call (matchweek " + best.matchweek + ", rubric "
                    + String.format(Locale.US, "%.1f", best.rubricScore) + "/10): " + best.decision
                    + " — context: " + best.context
                    + (best.outcome.isEmpty() ? "" : " Outcome: " + best.outcome));
        }
        if (hardest != null && hardest != best) {
            out.add("Hardest lesson (matchweek " + hardest.matchweek + ", rubric "
                    + String.format(Locale.US, "%.1f", hardest.rubricScore) + "/10): "
                    + hardest.decision + " — context: " + hardest.context
                    + (hardest.outcome.isEmpty() ? "" : " Outcome: " + hardest.outcome)
                    + (hardest.coachKChallenge.isEmpty() ? ""
                            : " Coach K asks: " + hardest.coachKChallenge));
        }
        out.add(calibration(portfolio).line);
        out.add("Carry into next season: one process to protect, one decision type to "
                + "practise guided, and the evidence above as your baseline. "
                + "Competency evidence from this dossier feeds your profile — "
                + "counts and rubric averages, never invented levels.");
        return out;
    }

    static String label(DecisionType t) {
        switch (t) {
            case SQUAD_BUILD: return "Squad building";
            case SELECTION: return "Selection & rotation";
            case IN_MATCH: return "In-match decisions";
            case BOARD_FACING: return "Board-facing calls";
            case CUP_FINAL: return "Cup final";
            case RELEGATION_FIGHT: return "Relegation fight";
            case BOARD_ULTIMATUM: return "Board ultimatum";
            default: return t.name();
        }
    }

    /** Evidence summary for the competency profile: n + rubric average per type. */
    static Map<String, double[]> competencyEvidence(Portfolio p) {
        Map<String, double[]> out = new LinkedHashMap<>();
        for (DecisionType t : DecisionType.values()) {
            int n = p.scoredCount(t);
            if (n > 0) out.put("season." + t.name().toLowerCase(Locale.US),
                    new double[]{n, p.rubricAverage(t)});
        }
        return out;
    }
}
