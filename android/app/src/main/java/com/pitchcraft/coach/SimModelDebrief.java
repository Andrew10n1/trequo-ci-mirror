package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Stage 3 FEEDBACK for the simulator (Lane S1, 12 Dec 2026): model-vs-reality debrief.
 *
 * <p>The learner's finished match is read against the calibrated distributions
 * ({@link SimCalibration}): shots and illustrative xG per team vs the sample rates,
 * set-piece share, late goals, and how shot volume answered the game state. Each read
 * carries a transparent 0–10 process score (never a goals score — finishing is noise)
 * and Coach K closes with a challenge question the numbers raise. A seeded batch of
 * {@link CalibratedMatchEngine} matches supplies the "typical match" baseline, so the
 * comparison is distribution-vs-match, not one invented average.
 *
 * <p>Reads only the stretch log; records nothing itself. Decision evidence is recorded
 * by {@link SimLearningStages} during the match, and the existing debrief lane keeps
 * owning rubric/portfolio recording.
 *
 * <p>Pure Java, no Android imports.
 */
public final class SimModelDebrief {

    /** One scored read of the match against the calibrated distributions. */
    public static final class Read {
        public final String title;
        public final String evidence;
        /** Process score 0–10, formula stated in the evidence line. */
        public final double score;

        Read(String title, String evidence, double score) {
            this.title = title;
            this.evidence = evidence;
            this.score = Math.max(0.0, Math.min(10.0, score));
        }
    }

    public static final class Debrief {
        public final List<Read> reads;
        public final String coachKChallenge;
        public final String caption;
        /** Rolling illustrative-xG-difference momentum by minute (0..90), us positive. */
        public final double[] momentumByMinute;
        public final int shotsFor;
        public final int shotsAgainst;

        Debrief(List<Read> reads, String coachKChallenge, String caption,
                double[] momentumByMinute, int shotsFor, int shotsAgainst) {
            this.reads = reads;
            this.coachKChallenge = coachKChallenge;
            this.caption = caption;
            this.momentumByMinute = momentumByMinute;
            this.shotsFor = shotsFor;
            this.shotsAgainst = shotsAgainst;
        }

        public double averageScore() {
            if (reads.isEmpty()) return 0.0;
            double sum = 0.0;
            for (Read r : reads) sum += r.score;
            return sum / reads.size();
        }
    }

    private SimModelDebrief() {
    }

    public static Debrief build(MatchState finalState, List<SimStretch> log) {
        return build(finalState, log, false);
    }

    /** German twin: identical scores and numbers, German reads. */
    public static Debrief build(MatchState finalState, List<SimStretch> log, boolean german) {
        List<SimEvent> events = new ArrayList<>();
        double xgFor = 0.0;
        double xgAgainst = 0.0;
        if (log != null) {
            for (SimStretch s : log) {
                if (s == null) continue;
                xgFor += s.xgIllustrativeFor;
                xgAgainst += s.xgIllustrativeAgainst;
                if (s.events != null) events.addAll(s.events);
            }
        }
        events.sort((a, b) -> Integer.compare(a.minute, b.minute));

        int shotsFor = 0;
        int shotsAgainst = 0;
        int setPieceShots = 0;
        int goals = 0;
        int lateGoals = 0;
        int shotsWhileTrailing = 0;
        int shotsWhileLeading = 0;
        int goalsFor = 0;
        int goalsAgainst = 0;
        double[] momentum = new double[91];
        double rolling = 0.0;
        int eventIndex = 0;
        for (int minute = 0; minute <= 90; minute++) {
            rolling *= Math.exp(-1.0 / 12.0);
            while (eventIndex < events.size() && events.get(eventIndex).minute <= minute) {
                SimEvent e = events.get(eventIndex++);
                if (!isShot(e)) continue;
                boolean us = "us".equals(e.team);
                int diff = us ? goalsFor - goalsAgainst : goalsAgainst - goalsFor;
                if (us) {
                    shotsFor++;
                    if (diff < 0) shotsWhileTrailing++;
                    if (diff > 0) shotsWhileLeading++;
                } else {
                    shotsAgainst++;
                }
                if (SimCalibration.isSetPiece(e.pattern)) setPieceShots++;
                double w = e.xg >= 0 ? e.xg : (SimEvent.TYPE_GOAL.equals(e.type) ? 0.30 : 0.10);
                rolling += us ? w : -w;
                if (SimEvent.TYPE_GOAL.equals(e.type)) {
                    goals++;
                    if (e.minute >= 75) lateGoals++;
                    if (us) goalsFor++; else goalsAgainst++;
                }
            }
            momentum[minute] = rolling;
        }
        int totalShots = shotsFor + shotsAgainst;

        // Typical-match baseline: seeded batch of calibrated even matches.
        double[] typical = typicalMatch(finalState == null ? 1L : finalState.seed);

        List<Read> reads = new ArrayList<>();
        reads.add(new Read(german ? "Chancenkreation gegen kalibrierte Raten"
                        : "Chance creation vs calibrated rates",
                String.format(Locale.ROOT,
                        german ? "Schüsse %d–%d (Stichprobenrate ~%.1f pro Team und 90; "
                                        + "typisches simuliertes Spiel %.1f gesamt). Illustratives "
                                        + "xG %.2f–%.2f (Stichprobe %.2f pro Team). Die Wertung "
                                        + "belohnt mehr und bessere Chancen als zugelassene."
                                : "Shots %d–%d (sample rate ~%.1f per team per 90; typical simulated "
                                + "match %.1f total). Illustrative xG %.2f–%.2f (sample %.2f per team). "
                                + "Score rewards creating more and better chances than conceded.",
                        shotsFor, shotsAgainst, SimCalibration.SHOTS_PER_TEAM_90, typical[0],
                        xgFor, xgAgainst, SimCalibration.XG_PER_TEAM_90),
                5.0 + 2.5 * clampUnit((xgFor - xgAgainst) / 1.5)
                        + 2.5 * clampUnit((shotsFor - shotsAgainst) / 8.0)));
        double spShare = totalShots == 0 ? 0.0 : (double) setPieceShots / totalShots;
        reads.add(new Read(german ? "Anteil der Standardsituationen" : "Set-piece share",
                String.format(Locale.ROOT,
                        german ? "%d von %d Schüssen aus Standard-Phasen (%.0f%%; Stichprobe "
                                        + "%.0f%% der Schüsse, %.0f%% der Schuss-Tore). Die Wertung "
                                        + "belohnt Nähe zum Stichproben-Anteil — Standards weder "
                                        + "ignorieren noch von ihnen leben."
                                : "%d of %d shots from set-piece phases (%.0f%%; sample %.0f%% of shots, "
                                + "%.0f%% of shot-goals). Score rewards staying near the sample "
                                + "share — neither ignoring set pieces nor living off them.",
                        setPieceShots, totalShots, spShare * 100,
                        SimCalibration.SET_PIECE_SHOT_SHARE * 100,
                        SimCalibration.SET_PIECE_GOAL_SHARE_SAMPLE * 100),
                10.0 - 12.0 * Math.abs(spShare - SimCalibration.SET_PIECE_SHOT_SHARE)));
        reads.add(new Read(german ? "Reaktion auf den Spielstand" : "Game-state response",
                String.format(Locale.ROOT,
                        german ? "Unsere Schüsse bei Rückstand: %d; bei Führung: %d. In der "
                                        + "Stichprobe schossen zurückliegende Teams 13.9 pro 90 "
                                        + "gegen 8.6 bei Gleichstand, und führende Teams gaben "
                                        + "Raum ab und ließen schlechtere Schüsse zu. Die Wertung "
                                        + "belohnt Antworten auf die Anzeigetafel statt ein Spiel "
                                        + "über die ganze Partie."
                                : "Our shots while trailing: %d; while leading: %d. In the sample, "
                                + "trailing teams shot at 13.9 per 90 vs 8.6 level, and leading "
                                + "teams conceded territory and faced worse shots. Score rewards "
                                + "answering the scoreboard instead of playing one game all match.",
                        shotsWhileTrailing, shotsWhileLeading),
                gameStateScore(finalState, shotsWhileTrailing, shotsWhileLeading, shotsFor)));
        reads.add(new Read(german ? "Späte Phase" : "Late game",
                String.format(Locale.ROOT,
                        german ? "%d von %d Toren ab der 75. Minute (später Anteil der "
                                        + "Stichprobe %.0f%%). Spiele öffnen sich spät in den "
                                        + "Halbzeiten und Fouls steigen mit der Ermüdung; die "
                                        + "Wertung belohnt ein Ende mit Kontrolle über die "
                                        + "Chancenqualität, nicht nur über die Uhr."
                                : "%d of %d goals from 75' on (sample late share %.0f%%). Games open up "
                                + "late in halves and fouls rise with fatigue; score rewards "
                                + "finishing with control of chance quality, not just the clock.",
                        lateGoals, goals, SimCalibration.LATE_GOAL_SHARE_SAMPLE * 100),
                5.0 + 5.0 * clampUnit((xgFor - xgAgainst) / 2.0)));

        String challenge;
        if (xgFor > xgAgainst && finalState != null
                && finalState.goalsFor <= finalState.goalsAgainst) {
            challenge = german
                    ? "Coach K: Du hast die Chancenqualität gewonnen, nicht das Spiel. "
                            + "Welcher Teil davon ist Abschluss-Zufall, und welche eine "
                            + "Entscheidung würdest du mit denselben Zahlen anders verteidigen?"
                    : "Coach K: you won the chance quality and not the match. Which part of "
                    + "that is finishing noise, and which one decision would you defend "
                    + "differently with the same numbers?";
        } else if (spShare > SimCalibration.SET_PIECE_SHOT_SHARE + 0.15) {
            challenge = german
                    ? "Coach K: Standard-Phasen lieferten weit mehr von diesem Spiel als "
                            + "der Stichproben-Anteil. War das ein Plan, oder hat das offene "
                            + "Spiel aufgehört zu kreieren?"
                    : "Coach K: set-piece phases supplied far more of this match than the "
                    + "sample share. Was that a plan, or did open play stop creating?";
        } else if (shotsAgainst > shotsFor + 4) {
            challenge = german
                    ? "Coach K: Sie haben dich klar übertroffen bei den Schüssen. Wohin ging "
                            + "der Raum — Spielstand, Restverteidigung oder ein Pressing ohne "
                            + "Auslöser?"
                    : "Coach K: they out-shot you clearly. Where did the territory go — "
                    + "game state, rest defence, or a press with no trigger?";
        } else {
            challenge = german
                    ? "Coach K: Wähle die Phase, in der das Momentum kippte. Was hat das "
                            + "Modell dort beantwortet, und was ließ es offen?"
                    : "Coach K: pick the stretch where momentum turned. What did the model "
                    + "answer there, and what did it leave exposed?";
        }
        return new Debrief(reads, challenge, SimCalibration.calibrationCaption(german),
                momentum, shotsFor, shotsAgainst);
    }

    private static boolean isShot(SimEvent e) {
        return SimEvent.TYPE_CHANCE.equals(e.type)
                || SimEvent.TYPE_GOAL.equals(e.type)
                || SimEvent.TYPE_EXPOSURE.equals(e.type)
                || (SimEvent.TYPE_SETPIECE.equals(e.type) && e.xg >= 0);
    }

    private static double gameStateScore(MatchState finalState, int whileTrailing,
                                         int whileLeading, int shotsFor) {
        if (finalState == null || shotsFor == 0) return 5.0;
        // Neutral 5 when the match never asked the question; credit for volume while
        // chasing, no penalty for protecting a lead with fewer, better shots.
        if (whileTrailing == 0 && whileLeading == 0) return 5.0;
        double chase = whileTrailing > 0 ? 7.5 : 5.0;
        return finalState.isTrailing() && whileTrailing == 0 ? 3.5 : chase;
    }

    private static double clampUnit(double v) {
        return Math.max(-1.0, Math.min(1.0, v));
    }

    /** Mean total shots / goals over 200 seeded even matches. Deterministic. */
    static double[] typicalMatch(long seed) {
        int n = 200;
        double shots = 0.0;
        double goals = 0.0;
        for (int i = 0; i < n; i++) {
            CalibratedMatchEngine.Result r = CalibratedMatchEngine.simulate(seed * 31L + i);
            shots += r.totalShots();
            goals += r.totalGoals();
        }
        return new double[]{shots / n, goals / n};
    }
}
