package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Event-based full-match simulation on {@link SimCalibration} rates
 * (Lane S1, engine realism, 12 Dec 2026).
 *
 * <p>Minute by minute, each team creates shots as a Poisson process whose rate carries
 * the calibrated effects: game state (trailing teams push, leading teams concede
 * territory and shoot worse shots), minute/fatigue shape (games open up late in each
 * half), momentum (the team that just shot is likelier to shoot next — 60% in the
 * sample), set-piece and penalty shares, fouls and yellows rising late, and red cards
 * at a small <i>assumed</i> rate (none occurred in the calibration sample; see
 * {@link SimCalibration#ASSUMED_RED_PER_YELLOW}). Shot xG is drawn from the empirical
 * distribution and a goal is scored with probability equal to that xG.
 *
 * <p>Team strength inputs are training modifiers (1.0 = sample-average team), not
 * measured ratings. This engine is the distribution fixture for the calibration tests
 * and the "what usually happens" baseline the debrief compares the learner's match
 * against; the decision-stretch simulator ({@link MatchSimulatorEngine}) draws its
 * chances from the same calibration.
 *
 * <p>Pure Java, deterministic for a given seed.
 */
public final class CalibratedMatchEngine {

    /** One simulated event. {@code team} is 0 (us / home) or 1 (them / away). */
    public static final class Event {
        public static final String SHOT = "shot";
        public static final String GOAL = "goal";
        public static final String PENALTY = "penalty";
        public static final String YELLOW = "yellow";
        public static final String RED = "red";

        public final int minute;
        public final int team;
        public final String type;
        public final String pattern;
        public final double xg;

        Event(int minute, int team, String type, String pattern, double xg) {
            this.minute = minute;
            this.team = team;
            this.type = type;
            this.pattern = pattern == null ? "" : pattern;
            this.xg = xg;
        }
    }

    /** A finished simulated match and its headline numbers. */
    public static final class Result {
        public final List<Event> events;
        public final int goalsFor;
        public final int goalsAgainst;
        public final int shotsFor;
        public final int shotsAgainst;
        public final double xgFor;
        public final double xgAgainst;
        public final int setPieceShots;
        public final int setPieceGoals;
        public final int penalties;
        public final int yellows;
        public final int reds;
        public final int lateGoals;
        /** Rolling xG-difference momentum per minute (index = minute 0..90), us positive. */
        public final double[] momentumByMinute;
        /** Mean territory x (0–120) per team while leading / level / trailing is in SimCalibration. */
        public final double territoryFor;
        public final double territoryAgainst;

        Result(List<Event> events, int goalsFor, int goalsAgainst, int shotsFor, int shotsAgainst,
               double xgFor, double xgAgainst, int setPieceShots, int setPieceGoals,
               int penalties, int yellows, int reds, int lateGoals,
               double[] momentumByMinute, double territoryFor, double territoryAgainst) {
            this.events = Collections.unmodifiableList(events);
            this.goalsFor = goalsFor;
            this.goalsAgainst = goalsAgainst;
            this.shotsFor = shotsFor;
            this.shotsAgainst = shotsAgainst;
            this.xgFor = xgFor;
            this.xgAgainst = xgAgainst;
            this.setPieceShots = setPieceShots;
            this.setPieceGoals = setPieceGoals;
            this.penalties = penalties;
            this.yellows = yellows;
            this.reds = reds;
            this.lateGoals = lateGoals;
            this.momentumByMinute = momentumByMinute;
            this.territoryFor = territoryFor;
            this.territoryAgainst = territoryAgainst;
        }

        public int totalGoals() {
            return goalsFor + goalsAgainst;
        }

        public int totalShots() {
            return shotsFor + shotsAgainst;
        }
    }

    /**
     * The momentum boost raises the total shot rate above the calibrated base (one team
     * is usually boosted), so the base rate is scaled down by this factor to keep the
     * simulated total on the calibrated 10.2 non-penalty shots per team per 90.
     * Verified by CalibratedMatchEngineTest over seeded batches.
     */
    static final double MOMENTUM_RATE_COMPENSATION = 0.90;

    private CalibratedMatchEngine() {
    }

    /** Even match between two sample-average teams on a dry pitch. */
    public static Result simulate(long seed) {
        return simulate(seed, 1.0, 1.0, 1.0, 1.0);
    }

    /**
     * One player's assumed contribution factors. 1.0 = the sample-average contribution
     * the team multipliers are calibrated against; factors are training assumptions,
     * not measured ratings.
     */
    public static final class PlayerFactor {
        public final String name;
        public final double attack;
        public final double defence;

        public PlayerFactor(String name, double attack, double defence) {
            this.name = name == null ? "" : name;
            this.attack = attack;
            this.defence = defence;
        }
    }

    /**
     * An eleven's per-player factors composed into the team-level multipliers the
     * engine already carries: the arithmetic mean of each factor, so an even squad
     * composes to 1.0 and the calibrated totals stay intact. Composition happens
     * once, before the minute loop, so per-player attributes shift the rates without
     * changing the calibrated shape.
     */
    public static final class Lineup {
        private final List<PlayerFactor> players;

        public Lineup(List<PlayerFactor> players) {
            this.players = players == null
                    ? new ArrayList<>() : new ArrayList<>(players);
        }

        public List<PlayerFactor> players() {
            return Collections.unmodifiableList(players);
        }

        public double attackMultiplier() {
            return mean(players.size(), i -> players.get(i).attack);
        }

        public double defenceMultiplier() {
            return mean(players.size(), i -> players.get(i).defence);
        }

        private static double mean(int n, java.util.function.IntToDoubleFunction f) {
            if (n == 0) return 1.0;
            double sum = 0.0;
            for (int i = 0; i < n; i++) sum += f.applyAsDouble(i);
            return sum / n;
        }
    }

    /**
     * Pitch and weather conditions. The multipliers are labelled assumptions, not
     * sample measurements: the calibration sample (StatsBomb event data) carries no
     * weather, so no condition can claim a measured rate. The assumptions follow the
     * one direction every coaching manual agrees on — a slower, wetter surface
     * produces fewer and slightly worse shots, more fouls, and scrappier games whose
     * shot-to-shot momentum fades faster.
     */
    public enum Conditions {
        /** The calibration default: every multiplier at 1.0. */
        DRY(1.0, 1.0, 1.0, 12.0),
        /** Wet surface: heavier ball, harder first touch. */
        WET(0.97, 0.95, 1.08, 9.0),
        /** Rain-soaked or cut-up pitch: the scrappiest end of the assumption. */
        HEAVY(0.94, 0.90, 1.15, 7.0);

        /** Shot-volume multiplier per team per minute. */
        public final double volume;
        /** Shot-quality multiplier on the pattern/minute/game-state quality chain. */
        public final double quality;
        /** Foul-volume multiplier. */
        public final double fouls;
        /** Momentum memory in minutes: rolling xG decays as exp(-1/this). */
        public final double momentumMemory;

        Conditions(double volume, double quality, double fouls, double momentumMemory) {
            this.volume = volume;
            this.quality = quality;
            this.fouls = fouls;
            this.momentumMemory = momentumMemory;
        }
    }

    /**
     * @param attackFor    our chance-creation multiplier (training modifier, 1.0 = average)
     * @param defenceFor   our chance-suppression multiplier on their rate (1.0 = average;
     *                     above 1 suppresses more)
     * @param attackAgainst their chance-creation multiplier
     * @param defenceAgainst their chance-suppression multiplier on our rate
     */
    public static Result simulate(long seed, double attackFor, double defenceFor,
                                  double attackAgainst, double defenceAgainst) {
        return simulate(seed, attackFor, defenceFor, attackAgainst, defenceAgainst,
                Conditions.DRY);
    }

    /** Same team multipliers under explicit pitch and weather conditions. */
    public static Result simulate(long seed, double attackFor, double defenceFor,
                                  double attackAgainst, double defenceAgainst,
                                  Conditions conditions) {
        Random rng = new Random(seed);
        List<Event> events = new ArrayList<>();
        int[] goals = {0, 0};
        int[] shots = {0, 0};
        double[] xg = {0.0, 0.0};
        int setPieceShots = 0;
        int setPieceGoals = 0;
        int penalties = 0;
        int yellows = 0;
        int reds = 0;
        int lateGoals = 0;
        boolean[] downToTen = {false, false};
        int lastShotTeam = -1;
        int lastShotMinute = -100;
        double momentum = 0.0;
        double[] momentumByMinute = new double[91];
        double territorySumFor = 0.0;
        double territorySumAgainst = 0.0;
        double[] attack = {attackFor, attackAgainst};
        double[] suppression = {defenceAgainst, defenceFor}; // applied to team t's rate

        for (int minute = 0; minute < 90; minute++) {
            momentum *= Math.exp(-1.0 / conditions.momentumMemory); // rolling xG-difference
            territorySumFor += SimCalibration.territoryX(goals[0] - goals[1]);
            territorySumAgainst += SimCalibration.territoryX(goals[1] - goals[0]);
            for (int team = 0; team < 2; team++) {
                int diff = goals[team] - goals[1 - team];
                double lambda = SimCalibration.LEVEL_NON_PENALTY_SHOTS_PER_TEAM_90 / 90.0
                        * MOMENTUM_RATE_COMPENSATION
                        * SimCalibration.minuteVolume(minute)
                        * SimCalibration.gameStateVolume(diff)
                        * attack[team] / Math.max(0.2, suppression[team])
                        * conditions.volume;
                if (lastShotTeam == team) {
                    lambda *= SimCalibration.momentumBoost(minute - lastShotMinute);
                }
                if (downToTen[team]) lambda *= SimCalibration.ASSUMED_TEN_MEN_VOLUME;
                if (downToTen[1 - team]) lambda *= SimCalibration.ASSUMED_VS_TEN_VOLUME;
                int n = SimCalibration.poisson(rng, lambda);
                for (int i = 0; i < n; i++) {
                    String pattern = SimCalibration.samplePattern(rng);
                    double quality = SimCalibration.patternQuality(pattern)
                            * SimCalibration.gameStateQuality(diff)
                            * SimCalibration.minuteQuality(minute)
                            * conditions.quality;
                    double shotXg = SimCalibration.sampleShotXg(rng, quality);
                    boolean goal = rng.nextDouble() < shotXg;
                    shots[team]++;
                    xg[team] += shotXg;
                    if (SimCalibration.isSetPiece(pattern)) {
                        setPieceShots++;
                        if (goal) setPieceGoals++;
                    }
                    if (goal) {
                        goals[team]++;
                        if (minute >= 75) lateGoals++;
                    }
                    momentum += (team == 0 ? 1 : -1) * shotXg;
                    events.add(new Event(minute + 1, team,
                            goal ? Event.GOAL : Event.SHOT, pattern, shotXg));
                    lastShotTeam = team;
                    lastShotMinute = minute;
                }
                // Penalty: calibrated rate, provider xG, scored with probability = xG.
                double penLambda = SimCalibration.PENALTIES_PER_TEAM_90 / 90.0
                        * SimCalibration.gameStateVolume(diff);
                if (SimCalibration.poisson(rng, penLambda) > 0) {
                    penalties++;
                    shots[team]++;
                    xg[team] += SimCalibration.PENALTY_XG;
                    boolean goal = rng.nextDouble() < SimCalibration.PENALTY_XG;
                    if (goal) {
                        goals[team]++;
                        if (minute >= 75) lateGoals++;
                    }
                    momentum += (team == 0 ? 1 : -1) * SimCalibration.PENALTY_XG;
                    events.add(new Event(minute + 1, team,
                            goal ? Event.GOAL : Event.PENALTY,
                            SimCalibration.PATTERN_PENALTY, SimCalibration.PENALTY_XG));
                    lastShotTeam = team;
                    lastShotMinute = minute;
                }
                // Fouls rise late in halves (sample bucket counts); yellows are a fixed
                // share of fouls; reds are the labelled assumption.
                double foulLambda = SimCalibration.FOULS_PER_TEAM_90 / 90.0
                        * SimCalibration.minuteVolume(minute)
                        * conditions.fouls;
                int fouls = SimCalibration.poisson(rng, foulLambda);
                for (int i = 0; i < fouls; i++) {
                    if (rng.nextDouble() < SimCalibration.YELLOW_PER_FOUL) {
                        yellows++;
                        events.add(new Event(minute + 1, team, Event.YELLOW, "", 0.0));
                        if (!downToTen[team]
                                && rng.nextDouble() < SimCalibration.ASSUMED_RED_PER_YELLOW) {
                            downToTen[team] = true;
                            reds++;
                            events.add(new Event(minute + 1, team, Event.RED, "", 0.0));
                        }
                    }
                }
            }
            momentumByMinute[minute + 1] = momentum;
        }
        return new Result(events, goals[0], goals[1], shots[0], shots[1], xg[0], xg[1],
                setPieceShots, setPieceGoals, penalties, yellows, reds, lateGoals,
                momentumByMinute, territorySumFor / 90.0, territorySumAgainst / 90.0);
    }

    /**
     * Composes two {@link Lineup}s into the team multipliers and simulates. An empty
     * or null lineup composes to 1.0, so this overload is equivalent to the plain
     * multiplier form when no per-player attributes are given.
     */
    public static Result simulate(long seed, Lineup lineupFor, Lineup lineupAgainst,
                                  Conditions conditions) {
        Lineup safeFor = lineupFor == null ? new Lineup(null) : lineupFor;
        Lineup safeAgainst = lineupAgainst == null ? new Lineup(null) : lineupAgainst;
        return simulate(seed, safeFor.attackMultiplier(), 2.0 - safeFor.defenceMultiplier(),
                safeAgainst.attackMultiplier(), 2.0 - safeAgainst.defenceMultiplier(),
                conditions);
    }
}
