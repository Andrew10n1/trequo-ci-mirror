package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Calibration validation harness (calibration/sensitivity lane, 27 Dec 2026):
 * the simulator's rates checked against data the calibration did <b>not</b>
 * fit, plus a simulated-vs-sample report that can be shown, not just tested.
 *
 * <p>Why this exists. {@link SimCalibration} fits 54 StatsBomb tournament
 * matches (1,274 shots; expanded 29 Dec 2026, see
 * {@code docs/sim-calibration-2026-12-29.md}). Every other StatsBomb asset in this repo is match 8658
 * (France–Croatia 2018), which is already inside that sample — re-checking
 * against it would be circular, and this harness says so instead of dressing
 * it up as validation. The one repo-held match outside the sample is the
 * Wyscout public-dataset match already bundled for Pitch Replay
 * ({@code assets/wyscout/match-2499943.json}, Liverpool–Manchester City,
 * 14 Jan 2018, CC BY 4.0, Pappalardo et al. 2019). It has no provider xG, so
 * it can hold out shot volume, fouls, yellows, momentum, late-shot share and
 * the trailing/leading shot ratio — never chance quality. One match is a
 * weak hold-out: the bands are wide and the summary line says so. Weak and
 * honest beats circular and confident.
 *
 * <p>Hold-out constants below were computed from that asset by
 * {@code scripts/sim_holdout_check.py} (rerun it to reproduce every number;
 * it reads only the bundled asset). Expected values are derived from
 * {@link SimCalibration} constants at runtime, not re-typed. Deviations are
 * approximate z-scores (Poisson for counts, binomial for shares, log-ratio
 * for the game-state ratio); |z| ≤ 1.96 counts as inside the band. These are
 * approximations on n = 1 match, labelled as such wherever shown.
 *
 * <p>Second hold-out (29 Dec 2026): 24 StatsBomb tournament matches the
 * calibration never fitted — the next six matches by match id in each of
 * the same four tournaments after the 12 per tournament already used
 * (positions 13–18 excluding the original six; ids in
 * {@code docs/sim-calibration-2026-12-29.md}). No constant was retuned to
 * these matches; that would contaminate the hold-out. Count expectations
 * use calibration-sample totals per match (not per-90 rates), because both
 * samples carry the same stoppage-time exposure; share expectations use
 * sample shares for the same reason. Result: 6 of 7 checks inside the
 * approximate band; momentum (same-team-next-shot 343/584 = 58.7% vs the
 * sample's 63.0%) sits outside it — the fitted momentum is stronger than
 * unseen tournament football shows, and the summary says so.
 *
 * <p>Third hold-out (29 Dec 2026): 30 StatsBomb league matches — the first
 * six matches by match id in each top-5 league's 2015/16 open-data season
 * (Premier League, La Liga, 1. Bundesliga, Ligue 1, Serie A; ids in
 * {@code docs/sim-calibration-2026-12-29.md}). The Bundesliga 2015/16
 * open-data subset is only 34 matches, all involving Bayer Leverkusen, so
 * its six are Leverkusen matches — labelled, not hidden. No constant was
 * retuned to these matches. Result: 5 of 7 checks inside the approximate
 * band; fouls (30.6 per match vs 27.2 expected) and yellows (4.3 vs 3.2)
 * sit outside it — league football in this sample fouls and is carded
 * more than the tournament calibration expects, and the summary says so.
 * Momentum, the unseen-tournament miss, lands inside here (61.0%).
 *
 * <p>Fourth hold-out (29 Dec 2026): all 64 Women's World Cup 2023 matches
 * (StatsBomb open data), never fitted — the calibration sample and both
 * earlier multi-match hold-outs are men's football, so women's transfer was
 * untested. Aggregation first reproduced the unseen-tournament aggregates
 * exactly. Result: only 1 of 7 checks inside the approximate band
 * (set-piece share); shots (26.2 vs 23.6 per match), momentum (66.9% vs
 * 63.0%) and late share (29.4% vs 21.0%) run above the men's tournament
 * expectation, fouls (22.2 vs 27.2) and yellows (1.7 vs 3.2) below it, and
 * the trailing/leading shot ratio reverses (0.64 vs 1.05 expected —
 * leading teams kept shooting, consistent with one-sided group matches).
 * Provider xG was 3.12 per match against the sample's 2.45. Nothing was
 * retuned: the honest read is that this simulator is calibrated on men's
 * tournament football and does not transfer unchanged to the women's game;
 * a women's rate set needs its own calibration and validation.
 *
 * <p>The simulated-vs-sample half runs {@link CalibratedMatchEngine} over a
 * seeded batch and compares aggregates with the calibration sample targets
 * and the tolerance bands already pinned in {@code SimCalibrationTest} — the
 * same numbers, now as a reportable artefact instead of only a test.
 *
 * <p>Pure Java, no Android imports. EN + DE lines, {@code german}-boolean
 * convention. Training model — not a prediction; illustrative xG only.
 */
public final class SimCalibrationHarness {

    /** Hold-out identity, shown wherever its numbers are shown. */
    public static final String HOLD_OUT_LABEL =
            "Liverpool–Manchester City, 14 Jan 2018 (Wyscout public dataset, "
                    + "CC BY 4.0) — 1 match, not in the calibration sample, no xG";
    public static final String HOLD_OUT_LABEL_DE =
            "Liverpool–Manchester City, 14. Jan. 2018 (Wyscout Public Dataset, "
                    + "CC BY 4.0) — 1 Spiel, nicht in der Kalibrierungsstichprobe, kein xG";

    // Hold-out observed values, computed from assets/wyscout/match-2499943.json
    // by scripts/sim_holdout_check.py. Shots 27 (16 home / 11 away), shot-goals
    // 7, fouls 18, yellows 5 (lineup card fields), same-team-next-shot 13/26,
    // shots from 75' 6/27, shots by game state level 11 / leading 8 /
    // trailing 8 with equal leading/trailing exposure (68.9 team-min each).
    static final int HOLD_OUT_SHOTS = 27;
    static final int HOLD_OUT_FOULS = 18;
    static final int HOLD_OUT_YELLOWS = 5;
    static final int HOLD_OUT_SAME_NEXT = 13;
    static final int HOLD_OUT_SEQUENCES = 26;
    static final int HOLD_OUT_LATE_SHOTS = 6;
    static final int HOLD_OUT_LEADING_SHOTS = 8;
    static final int HOLD_OUT_TRAILING_SHOTS = 8;
    /** Calibration sample same-team-next-shot share: 769/1220 (SimCalibration). */
    static final double SAMPLE_SAME_NEXT_SHARE = 0.630;

    /** Unseen-tournament hold-out identity, shown wherever its numbers are shown. */
    public static final String UNSEEN_LABEL =
            "24 unseen StatsBomb tournament matches (WC 2018/2022, Euro 2020/2024; "
                    + "not in the calibration sample)";
    public static final String UNSEEN_LABEL_DE =
            "24 ungesehene StatsBomb-Turnierspiele (WM 2018/2022, EM 2020/2024; "
                    + "nicht in der Kalibrierungsstichprobe)";

    // Unseen hold-out observed values, computed 29 Dec 2026 from StatsBomb
    // open-data event files for match ids 7540-7545, 3788754-3788759,
    // 3857266-3857271, 3930171-3930176 (next six by id per tournament after
    // the calibration's twelve; see docs/sim-calibration-2026-12-29.md).
    // Shots 608 (10 penalties), provider xG 64.11, shot-goals 51 + 3 own
    // goals, fouls 672, yellows 75, same-team-next-shot 343/584, shots from
    // 75' 131/608, set-piece shots 214/598 non-penalty, shots by game state
    // level 276 / leading 154 / trailing 178.
    static final int UNSEEN_MATCHES = 24;
    static final int UNSEEN_SHOTS = 608;
    static final int UNSEEN_FOULS = 672;
    static final int UNSEEN_YELLOWS = 75;
    static final int UNSEEN_SAME_NEXT = 343;
    static final int UNSEEN_SEQUENCES = 584;
    static final int UNSEEN_LATE_SHOTS = 131;
    static final int UNSEEN_SET_PIECE_SHOTS = 214;
    static final int UNSEEN_NON_PENALTY_SHOTS = 598;
    static final int UNSEEN_LEADING_SHOTS = 154;
    static final int UNSEEN_TRAILING_SHOTS = 178;
    /** League hold-out identity, shown wherever its numbers are shown. */
    public static final String LEAGUE_LABEL =
            "30 unseen StatsBomb league matches (top-5 leagues 2015/16, first "
                    + "six by match id per league; Bundesliga subset is "
                    + "Leverkusen-centred; not in the calibration sample)";
    public static final String LEAGUE_LABEL_DE =
            "30 ungesehene StatsBomb-Ligaspiele (Top-5-Ligen 2015/16, erste "
                    + "sechs pro Liga nach Spiel-ID; Bundesliga-Teilmenge ist "
                    + "Leverkusen-zentriert; nicht in der "
                    + "Kalibrierungsstichprobe)";

    // League hold-out observed values, computed 29 Dec 2026 from StatsBomb
    // open-data event files (ids in docs/sim-calibration-2026-12-29.md) with
    // the same definitions as the calibration; the aggregation first
    // reproduced the unseen-tournament aggregates above exactly. Shots 756
    // (14 penalties), provider xG 79.78, shot-goals 77 + 2 own goals, fouls
    // 918, yellows 128, same-team-next-shot 443/726, shots from 75' 170/756,
    // set-piece shots 279/742 non-penalty, shots by game state level 361 /
    // leading 186 / trailing 209.
    static final int LEAGUE_MATCHES = 30;
    static final int LEAGUE_SHOTS = 756;
    static final int LEAGUE_FOULS = 918;
    static final int LEAGUE_YELLOWS = 128;
    static final int LEAGUE_SAME_NEXT = 443;
    static final int LEAGUE_SEQUENCES = 726;
    static final int LEAGUE_LATE_SHOTS = 170;
    static final int LEAGUE_SET_PIECE_SHOTS = 279;
    static final int LEAGUE_NON_PENALTY_SHOTS = 742;
    static final int LEAGUE_LEADING_SHOTS = 186;
    static final int LEAGUE_TRAILING_SHOTS = 209;

    /** Women's hold-out identity, shown wherever its numbers are shown. */
    public static final String WOMEN_LABEL =
            "64 Women's World Cup 2023 matches (all of them, StatsBomb open "
                    + "data; not in the calibration sample)";
    public static final String WOMEN_LABEL_DE =
            "64 Spiele der Frauen-WM 2023 (alle, StatsBomb Open Data; "
                    + "nicht in der Kalibrierungsstichprobe)";

    // Women's hold-out observed values, computed 29 Dec 2026 from every
    // Women's World Cup 2023 StatsBomb event file (competition 72, season
    // 107) with the calibration's definitions; the aggregation first
    // reproduced the unseen-tournament aggregates exactly. Shots 1,678
    // (70 penalties), provider xG 199.77, shot-goals 184 + 8 own goals,
    // fouls 1,419, yellows 111, same-team-next-shot 1,079/1,614, shots
    // from 75' 494/1,678, set-piece shots 570/1,608 non-penalty, shots by
    // game state level 751 / leading 565 / trailing 362.
    static final int WOMEN_MATCHES = 64;
    static final int WOMEN_SHOTS = 1678;
    static final int WOMEN_FOULS = 1419;
    static final int WOMEN_YELLOWS = 111;
    static final int WOMEN_SAME_NEXT = 1079;
    static final int WOMEN_SEQUENCES = 1614;
    static final int WOMEN_LATE_SHOTS = 494;
    static final int WOMEN_SET_PIECE_SHOTS = 570;
    static final int WOMEN_NON_PENALTY_SHOTS = 1608;
    static final int WOMEN_LEADING_SHOTS = 565;
    static final int WOMEN_TRAILING_SHOTS = 362;

    // Calibration-sample totals behind the per-match/share expectations:
    // fouls 1,471 and yellows 173 in 54 matches, late shots 267/1,274,
    // set-piece shots 465/1,258 non-penalty (SimCalibration / calibration doc).
    static final int SAMPLE_FOULS = 1471;
    static final int SAMPLE_YELLOWS = 173;
    static final int SAMPLE_LATE_SHOTS = 267;
    static final int SAMPLE_SET_PIECE_SHOTS = 465;

    /** |z| at or below this counts as inside the approximate 95% band. */
    public static final double Z_BAND = 1.96;

    /** One validation check: observed vs expected, with its deviation. */
    public static final class Check {
        public final String id;
        public final double observed;
        public final double expected;
        /** Approximate z (hold-out) or band units (simulated); see class doc. */
        public final double z;
        public final boolean withinBand;

        Check(String id, double observed, double expected, double z) {
            this.id = id;
            this.observed = observed;
            this.expected = expected;
            this.z = z;
            this.withinBand = Math.abs(z) <= Z_BAND;
        }

        /** Plain-words label for this check, EN or DE. */
        public String displayName(boolean german) {
            switch (id) {
                case "shots":
                    return german ? "Schüsse pro Spiel" : "shots per match";
                case "fouls":
                    return german ? "Fouls pro Spiel" : "fouls per match";
                case "yellows":
                    return german ? "Gelbe Karten pro Spiel" : "yellows per match";
                case "same-next":
                    return german ? "nächster Schuss, gleiches Team"
                            : "next shot, same team";
                case "late-share":
                    return german ? "Schussanteil ab 75'" : "shot share from 75'";
                case "set-piece-share":
                    return german ? "Standardschuss-Anteil" : "set-piece shot share";
                case "trailing-leading":
                    return german ? "Schussverhältnis Rückstand/Führung"
                            : "trailing/leading shot ratio";
                case "sim-shots":
                    return german ? "simulierte Schüsse pro Spiel"
                            : "simulated shots per match";
                case "sim-xg":
                    return german ? "simuliertes illustratives xG pro Spiel"
                            : "simulated illustrative xG per match";
                case "sim-goals":
                    return german ? "simulierte Tore pro Spiel"
                            : "simulated goals per match";
                case "sim-set-piece-share":
                    return german ? "simulierter Standardschuss-Anteil"
                            : "simulated set-piece shot share";
                case "sim-penalties":
                    return german ? "simulierte Elfmeter pro Spiel"
                            : "simulated penalties per match";
                case "sim-yellows":
                    return german ? "simulierte gelbe Karten pro Spiel"
                            : "simulated yellows per match";
                case "sim-same-next":
                    return german ? "simuliert: nächster Schuss, gleiches Team"
                            : "simulated next shot, same team";
                default:
                    return id;
            }
        }

        /** One line: observed, expected, deviation, band verdict. EN or DE. */
        public String line(boolean german) {
            if (german) {
                return String.format(Locale.GERMAN,
                        "%s: beobachtet %.3f, erwartet %.3f, Abweichung %+.2f (%s)",
                        displayName(true), observed, expected, z,
                        withinBand ? "innerhalb des Bandes" : "AUSSERHALB des Bandes");
            }
            return String.format(Locale.ROOT,
                    "%s: observed %.3f, expected %.3f, deviation %+.2f (%s)",
                    displayName(false), observed, expected, z,
                    withinBand ? "within band" : "OUTSIDE band");
        }
    }

    /** A set of checks with its pass count and honest summary. */
    public static final class Report {
        public final List<Check> checks;
        /** True for the Wyscout hold-out, false for simulated-vs-sample. */
        public final boolean holdOut;
        /** Simulated matches behind the report; 1 for the hold-out. */
        public final int matches;
        /** True only for the 24-match unseen-tournament hold-out. */
        public final boolean unseenTournament;
        /** True only for the 30-match league hold-out. */
        public final boolean leagueHoldOut;
        /** True only for the 64-match Women's World Cup 2023 hold-out. */
        public final boolean womenHoldOut;

        Report(List<Check> checks, boolean holdOut, int matches) {
            this(checks, holdOut, matches, false, false);
        }

        Report(List<Check> checks, boolean holdOut, int matches,
                boolean unseenTournament) {
            this(checks, holdOut, matches, unseenTournament, false);
        }

        Report(List<Check> checks, boolean holdOut, int matches,
                boolean unseenTournament, boolean leagueHoldOut) {
            this(checks, holdOut, matches, unseenTournament, leagueHoldOut,
                    false);
        }

        Report(List<Check> checks, boolean holdOut, int matches,
                boolean unseenTournament, boolean leagueHoldOut,
                boolean womenHoldOut) {
            this.checks = checks == null
                    ? Collections.<Check>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(checks));
            this.holdOut = holdOut;
            this.matches = matches;
            this.unseenTournament = unseenTournament;
            this.leagueHoldOut = leagueHoldOut;
            this.womenHoldOut = womenHoldOut;
        }

        public int withinBandCount() {
            int n = 0;
            for (Check c : checks) if (c.withinBand) n++;
            return n;
        }

        public double maxAbsZ() {
            double m = 0;
            for (Check c : checks) m = Math.max(m, Math.abs(c.z));
            return m;
        }

        /** Summary with the sample-size honesty attached. EN or DE. */
        public String summaryLine(boolean german) {
            if (womenHoldOut) {
                return german
                        ? String.format(Locale.GERMAN,
                                "Hold-out-Prüfung (%s): nur %d von %d Werten "
                                        + "innerhalb des ungefähren "
                                        + "95-%%-Bandes, größte Abweichung "
                                        + "%.2f. Mehr Schüsse (26,2 statt 23,6 "
                                        + "pro Spiel) und Momentum (66,9 %% "
                                        + "statt 63,0 %%), weniger Fouls (22,2 "
                                        + "statt 27,2) und Gelbe Karten (1,7 "
                                        + "statt 3,2) als die "
                                        + "Männer-Turnier-Erwartung — die "
                                        + "Kalibrierung überträgt sich nicht "
                                        + "unverändert auf den Frauenfußball, "
                                        + "und nichts wurde an diese Spiele "
                                        + "angepasst. Jugendfußball bleibt "
                                        + "ungeprüft.",
                                WOMEN_LABEL_DE, withinBandCount(),
                                checks.size(), maxAbsZ())
                        : String.format(Locale.ROOT,
                                "Hold-out check (%s): only %d of %d values "
                                        + "within the approximate 95%% band, "
                                        + "largest deviation %.2f. More shots "
                                        + "(26.2 vs 23.6 per match) and momentum "
                                        + "(66.9%% vs 63.0%%), fewer fouls "
                                        + "(22.2 vs 27.2) and yellows (1.7 vs "
                                        + "3.2) than the men's tournament "
                                        + "expectation — the calibration does "
                                        + "not transfer unchanged to women's "
                                        + "football, and nothing was retuned "
                                        + "to these matches. Youth football "
                                        + "remains unvalidated.",
                                WOMEN_LABEL, withinBandCount(), checks.size(),
                                maxAbsZ());
            }
            if (leagueHoldOut) {
                return german
                        ? String.format(Locale.GERMAN,
                                "Hold-out-Prüfung (%s): %d von %d Werten innerhalb "
                                        + "des ungefähren 95-%%-Bandes, größte "
                                        + "Abweichung %.2f. Fouls (30,6 statt "
                                        + "27,2 pro Spiel) und Gelbe Karten (4,3 "
                                        + "statt 3,2) lagen über der "
                                        + "Turnier-Erwartung — nichts wurde an "
                                        + "diese Spiele angepasst. "
                                        + "Jugendfußball bleibt ungeprüft.",
                                LEAGUE_LABEL_DE, withinBandCount(), checks.size(),
                                maxAbsZ())
                        : String.format(Locale.ROOT,
                                "Hold-out check (%s): %d of %d values within the "
                                        + "approximate 95%% band, largest deviation "
                                        + "%.2f. Fouls (30.6 vs 27.2 per match) and "
                                        + "yellows (4.3 vs 3.2) ran above the "
                                        + "tournament expectation — nothing was "
                                        + "retuned to these matches. Youth football "
                                        + "remains unvalidated.",
                                LEAGUE_LABEL, withinBandCount(), checks.size(),
                                maxAbsZ());
            }
            if (unseenTournament) {
                return german
                        ? String.format(Locale.GERMAN,
                                "Hold-out-Prüfung (%s): %d von %d Werten innerhalb "
                                        + "des ungefähren 95-%%-Bandes, größte "
                                        + "Abweichung %.2f. Momentum lag in den "
                                        + "ungesehenen Spielen schwächer als in der "
                                        + "Stichprobe (58,7 %% statt 63,0 %% gleiches "
                                        + "Team beim nächsten Schuss) — nichts wurde "
                                        + "an diese Spiele angepasst. Jugendfußball bleibt ungeprüft.",
                                UNSEEN_LABEL_DE, withinBandCount(), checks.size(),
                                maxAbsZ())
                        : String.format(Locale.ROOT,
                                "Hold-out check (%s): %d of %d values within the "
                                        + "approximate 95%% band, largest deviation "
                                        + "%.2f. Momentum ran weaker in the unseen "
                                        + "matches than in the sample (58.7%% vs "
                                        + "63.0%% same team on the next shot) — "
                                        + "nothing was retuned to these matches. "
                                        + "Youth football remains unvalidated.",
                                UNSEEN_LABEL, withinBandCount(), checks.size(),
                                maxAbsZ());
            }
            if (holdOut) {
                return german
                        ? String.format(Locale.GERMAN,
                                "Hold-out-Prüfung (%s): %d von %d Werten innerhalb "
                                        + "des ungefähren 95-%%-Bandes, größte "
                                        + "Abweichung %.2f. Ein einziges Spiel — "
                                        + "schwache, ehrliche Prüfung, keine "
                                        + "Bestätigung der Chancenqualität (kein xG).",
                                HOLD_OUT_LABEL_DE, withinBandCount(), checks.size(),
                                maxAbsZ())
                        : String.format(Locale.ROOT,
                                "Hold-out check (%s): %d of %d values within the "
                                        + "approximate 95%% band, largest deviation "
                                        + "%.2f. One match only — a weak, honest "
                                        + "check, no validation of chance quality "
                                        + "(no xG).",
                                HOLD_OUT_LABEL, withinBandCount(), checks.size(),
                                maxAbsZ());
            }
            return german
                    ? String.format(Locale.GERMAN,
                            "Simuliert gegen Stichprobe (%d Spiele, kalibriert auf "
                                    + "%s): %d von %d Werten innerhalb der "
                                    + "Toleranzbänder. Trainingsmodell — "
                                    + "illustratives xG, keine Vorhersage.",
                            matches, SimCalibration.SAMPLE_LABEL,
                            withinBandCount(), checks.size())
                    : String.format(Locale.ROOT,
                            "Simulated vs sample (%d matches, calibrated on %s): "
                                    + "%d of %d values within tolerance bands. "
                                    + "Training model — illustrative xG, not a "
                                    + "prediction.",
                            matches, SimCalibration.SAMPLE_LABEL,
                            withinBandCount(), checks.size());
        }
    }

    private SimCalibrationHarness() {
    }

    /**
     * Hold-out checks: the one repo-held match outside the calibration sample
     * against expectations derived from {@link SimCalibration}. Deterministic;
     * no simulation run.
     */
    public static Report holdOut() {
        List<Check> checks = new ArrayList<>();
        checks.add(poisson("shots", HOLD_OUT_SHOTS,
                SimCalibration.SHOTS_PER_TEAM_90 * 2.0));
        checks.add(poisson("fouls", HOLD_OUT_FOULS,
                SimCalibration.FOULS_PER_TEAM_90 * 2.0));
        checks.add(poisson("yellows", HOLD_OUT_YELLOWS,
                SimCalibration.FOULS_PER_TEAM_90 * 2.0 * SimCalibration.YELLOW_PER_FOUL));
        checks.add(binomial("same-next", HOLD_OUT_SAME_NEXT, HOLD_OUT_SEQUENCES,
                SAMPLE_SAME_NEXT_SHARE));
        double minuteTotal = 0;
        for (int bucket = 0; bucket < 6; bucket++) {
            minuteTotal += SimCalibration.minuteVolume(bucket * 15);
        }
        double lateShare = SimCalibration.minuteVolume(75) / minuteTotal;
        checks.add(binomial("late-share", HOLD_OUT_LATE_SHOTS, HOLD_OUT_SHOTS, lateShare));
        double observedRatio = HOLD_OUT_TRAILING_SHOTS / (double) HOLD_OUT_LEADING_SHOTS;
        double expectedRatio = SimCalibration.gameStateVolume(-1)
                / SimCalibration.gameStateVolume(1);
        double logSe = Math.sqrt(1.0 / HOLD_OUT_TRAILING_SHOTS
                + 1.0 / HOLD_OUT_LEADING_SHOTS);
        checks.add(new Check("trailing-leading", observedRatio, expectedRatio,
                Math.log(observedRatio / expectedRatio) / logSe));
        return new Report(checks, true, 1);
    }

    /**
     * Unseen-tournament hold-out: 24 StatsBomb matches the calibration never
     * fitted, against expectations from the 54-match sample. Deterministic;
     * no simulation run, no retuning to these matches.
     */
    public static Report unseenTournamentHoldOut() {
        return new Report(holdOutChecks(UNSEEN_MATCHES, UNSEEN_SHOTS, UNSEEN_FOULS,
                UNSEEN_YELLOWS, UNSEEN_SAME_NEXT, UNSEEN_SEQUENCES,
                UNSEEN_LATE_SHOTS, UNSEEN_SET_PIECE_SHOTS,
                UNSEEN_NON_PENALTY_SHOTS, UNSEEN_LEADING_SHOTS,
                UNSEEN_TRAILING_SHOTS), true, UNSEEN_MATCHES, true);
    }

    /**
     * League hold-out: 30 StatsBomb league matches (top-5 leagues 2015/16)
     * the calibration never fitted, against expectations from the 54-match
     * tournament sample. Deterministic; no simulation run, no retuning to
     * these matches. Fouls and yellows are the honest misses.
     */
    public static Report leagueHoldOut() {
        return new Report(holdOutChecks(LEAGUE_MATCHES, LEAGUE_SHOTS, LEAGUE_FOULS,
                LEAGUE_YELLOWS, LEAGUE_SAME_NEXT, LEAGUE_SEQUENCES,
                LEAGUE_LATE_SHOTS, LEAGUE_SET_PIECE_SHOTS,
                LEAGUE_NON_PENALTY_SHOTS, LEAGUE_LEADING_SHOTS,
                LEAGUE_TRAILING_SHOTS), true, LEAGUE_MATCHES, false, true);
    }

    /**
     * Women's hold-out: all 64 Women's World Cup 2023 matches against the
     * men's tournament calibration. Deterministic; no simulation run, no
     * retuning. Only the set-piece share lands inside the band — the honest
     * misses are the point, and the summary says so.
     */
    public static Report womenHoldOut() {
        return new Report(holdOutChecks(WOMEN_MATCHES, WOMEN_SHOTS,
                WOMEN_FOULS, WOMEN_YELLOWS, WOMEN_SAME_NEXT, WOMEN_SEQUENCES,
                WOMEN_LATE_SHOTS, WOMEN_SET_PIECE_SHOTS,
                WOMEN_NON_PENALTY_SHOTS, WOMEN_LEADING_SHOTS,
                WOMEN_TRAILING_SHOTS), true, WOMEN_MATCHES, false, false,
                true);
    }

    /** The seven hold-out checks shared by the unseen and league reports. */
    private static List<Check> holdOutChecks(int matches, int shots, int fouls,
            int yellows, int sameNext, int sequences, int lateShots,
            int setPieceShots, int nonPenaltyShots, int leadingShots,
            int trailingShots) {
        List<Check> checks = new ArrayList<>();
        checks.add(poissonPerMatch("shots", shots, matches,
                SimCalibration.SAMPLE_SHOTS / (double) SimCalibration.SAMPLE_MATCHES));
        checks.add(poissonPerMatch("fouls", fouls, matches,
                SAMPLE_FOULS / (double) SimCalibration.SAMPLE_MATCHES));
        checks.add(poissonPerMatch("yellows", yellows, matches,
                SAMPLE_YELLOWS / (double) SimCalibration.SAMPLE_MATCHES));
        checks.add(binomial("same-next", sameNext, sequences,
                SAMPLE_SAME_NEXT_SHARE));
        checks.add(binomial("late-share", lateShots, shots,
                SAMPLE_LATE_SHOTS / (double) SimCalibration.SAMPLE_SHOTS));
        checks.add(binomial("set-piece-share", setPieceShots, nonPenaltyShots,
                SAMPLE_SET_PIECE_SHOTS
                        / (double) SimCalibration.SAMPLE_NON_PENALTY_SHOTS));
        double observedRatio = trailingShots / (double) leadingShots;
        double expectedRatio = SimCalibration.gameStateVolume(-1)
                / SimCalibration.gameStateVolume(1);
        double logSe = Math.sqrt(1.0 / trailingShots + 1.0 / leadingShots);
        checks.add(new Check("trailing-leading", observedRatio, expectedRatio,
                Math.log(observedRatio / expectedRatio) / logSe));
        return checks;
    }

    /**
     * Simulated-vs-sample checks over a seeded batch of
     * {@link CalibratedMatchEngine} matches. Bands are the tolerance
     * half-widths pinned in {@code SimCalibrationTest}; z here is deviation in
     * band units × 1.96, so |z| ≤ 1.96 means inside the pinned band.
     */
    public static Report simulated(int matches, long seedBase) {
        int n = Math.max(1, Math.min(5000, matches));
        long shots = 0, goals = 0, spShots = 0, pens = 0, yellows = 0;
        long sameNext = 0, sequences = 0;
        double xg = 0.0;
        for (int i = 0; i < n; i++) {
            CalibratedMatchEngine.Result r = CalibratedMatchEngine.simulate(seedBase + i);
            shots += r.totalShots();
            goals += r.totalGoals();
            xg += r.xgFor + r.xgAgainst;
            spShots += r.setPieceShots;
            pens += r.penalties;
            yellows += r.yellows;
            int lastTeam = -1;
            for (CalibratedMatchEngine.Event e : r.events) {
                if (!CalibratedMatchEngine.Event.SHOT.equals(e.type)
                        && !CalibratedMatchEngine.Event.GOAL.equals(e.type)
                        && !CalibratedMatchEngine.Event.PENALTY.equals(e.type)) {
                    continue;
                }
                if (lastTeam >= 0) {
                    sequences++;
                    if (lastTeam == e.team) sameNext++;
                }
                lastTeam = e.team;
            }
        }
        List<Check> checks = new ArrayList<>();
        checks.add(band("sim-shots", shots / (double) n, 22.2, 2.0));
        checks.add(band("sim-xg", xg / n, 2.31, 0.45));
        // Goals follow sample xG per 90 (2.31), never the sample's 2.63 goals/match.
        checks.add(band("sim-goals", goals / (double) n, 2.31, 0.5));
        checks.add(band("sim-set-piece-share",
                shots == 0 ? 0 : spShots / (double) shots, 465.0 / 1274.0, 0.06));
        checks.add(band("sim-penalties", pens / (double) n, 0.30, 0.25));
        checks.add(band("sim-yellows", yellows / (double) n, 3.2, 0.6));
        checks.add(band("sim-same-next",
                sequences == 0 ? 0 : sameNext / (double) sequences,
                SAMPLE_SAME_NEXT_SHARE, 0.07));
        return new Report(checks, false, n);
    }

    /** Per-match display values; z from the pooled total (Poisson approx.). */
    private static Check poissonPerMatch(String id, int observedTotal,
            int matches, double expectedPerMatch) {
        double expectedTotal = expectedPerMatch * matches;
        return new Check(id, observedTotal / (double) matches, expectedPerMatch,
                (observedTotal - expectedTotal) / Math.sqrt(expectedTotal));
    }

    private static Check poisson(String id, int observed, double expected) {
        return new Check(id, observed, expected,
                (observed - expected) / Math.sqrt(expected));
    }

    private static Check binomial(String id, int hits, int trials, double expectedShare) {
        double observed = trials == 0 ? 0 : hits / (double) trials;
        double se = Math.sqrt(expectedShare * (1.0 - expectedShare) / Math.max(1, trials));
        return new Check(id, observed, expectedShare, (observed - expectedShare) / se);
    }

    private static Check band(String id, double observed, double target, double halfWidth) {
        return new Check(id, observed, target,
                (observed - target) / halfWidth * Z_BAND);
    }
}
