package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Calibration constants for the match simulator (Lane S1, engine realism, 12 Dec 2026;
 * sample expanded 29 Dec 2026, validation lanes).
 *
 * <p><b>Source sample.</b> Every calibrated constant below was recomputed on
 * 29 Dec 2026 from 54 StatsBomb open-data event files: the original six famous
 * tournament matches (7576 Spain–Portugal, 7580 France–Argentina, 8658
 * France–Croatia 2018 final, 3788746 Netherlands–Ukraine, 3869151
 * Argentina–Australia, 3930160 Spain–Croatia) plus two pre-registered,
 * score-blind tranches — the first twelve matches by match id in each of World
 * Cup 2018, Euro 2020, World Cup 2022 and Euro 2024, excluding any already in
 * the original six (48 added). n = 54 matches, 1,274 shots (1,258 non-penalty),
 * 130 shot-goals + 12 own goals, 10,322 team-minutes of exposure, total provider
 * xG 132.45. StatsBomb Public Data User Agreement (free, non-commercial, with
 * attribution; NOT CC-BY 4.0). Method and counts:
 * {@code docs/sim-calibration-2026-12-29.md}. The recomputation was first
 * validated against the original six and the previous 30-match sample,
 * reproducing 134 / 689 shots, 1,145 / 5,728 team-minutes, pattern counts and
 * total xG 16.74 / 71.76 exactly.
 *
 * <p><b>Honest limits, stated plainly.</b> Fifty-four tournament matches is still
 * a tournament sample, not a league or youth average, and the original six
 * famous games remain inside it. The pooled sample scored 2.63 goals per match
 * against provider xG of 2.45 per match, so chance <i>creation</i> is still
 * calibrated on shots and xG, never on the goal count: a goal is scored with
 * probability equal to the shot's xG. Approximate uncertainty at this n: shots
 * per team per 90 is 11.1 with an approximate 95% interval of roughly
 * 10.5–11.7 (Poisson); set-piece shot share 0.37 (approx. 0.34–0.40, Wilson);
 * same-team-next-shot 0.630 (approx. 0.60–0.66, Wilson). Game-state and
 * minute-bucket ratios are shrunk roughly halfway back to 1.0 before use
 * (confounding remains: stronger teams lead more often); both numbers are
 * recorded. Constants the sample still cannot estimate well (red cards: 1
 * straight red and 1 second yellow in 54 matches; the effect of playing with
 * ten men) are named {@code ASSUMED_*} and labelled as modelling assumptions
 * in the in-product model notes — never dressed up as calibrated.
 *
 * <p><b>What the bigger sample changed.</b> The original six suggested
 * trailing teams shoot far more (13.9 per 90). On 54 matches with
 * exposure-integrated game state (exact goal times, own goals included) the
 * effect is small: trailing 11.7, level 11.1, leading 10.5 shots per 90
 * team-minutes, while leading teams' shots carry the higher xG (0.116 vs
 * 0.100 level). The constants below follow the 54-match sample, not the
 * six-match story. Note: the previous 30-match game-state split could not be
 * reproduced under this exact method and is superseded.
 *
 * <p>Pure Java, no Android imports. Deterministic given the caller's seeded {@link Random}.
 */
public final class SimCalibration {

    private SimCalibration() {
    }

    // ---- Sample identity (shown in-product so the learner can judge the numbers) ----

    public static final int SAMPLE_MATCHES = 54;
    public static final int SAMPLE_SHOTS = 1274;
    public static final int SAMPLE_NON_PENALTY_SHOTS = 1258;
    public static final String SAMPLE_LABEL =
            "54 StatsBomb tournament matches (1274 shots): World Cup 2018/2022 and "
                    + "Euro 2020/2024, first twelve by match id per tournament plus six "
                    + "famous games";
    /** German twin of {@link #SAMPLE_LABEL}: same sample, no silent English in DE notes. */
    public static final String SAMPLE_LABEL_DE =
            "54 StatsBomb-Turnierspielen (1274 Sch\u00fcssen): WM 2018/2022 und "
                    + "EM 2020/2024, je die ersten zw\u00f6lf Spiele nach Spiel-ID plus "
                    + "sechs ber\u00fchmte Spiele";

    // ---- Chance creation ----

    /** Non-penalty shots per team per 90: 1,258 shots / 10,322 team-min × 90 = 11.0. */
    public static final double NON_PENALTY_SHOTS_PER_TEAM_90 = 11.0;
    /**
     * Engine base rate (non-penalty shots per team per 90 at level score before
     * multipliers). The raw level-state rate is 630 non-penalty shots / 5,183
     * level team-min × 90 = 10.9; the base (9.0) is set below that because the
     * momentum boost lifts the realised total, so simulated matches land on the
     * sample's 11.0 non-penalty shots per team per 90 overall (verified in
     * SimCalibrationTest over 2,000 seeded matches).
     */
    public static final double LEVEL_NON_PENALTY_SHOTS_PER_TEAM_90 = 9.0;
    /** All shots per team per 90 including penalties: 1,274 / 10,322 × 90 = 11.1. */
    public static final double SHOTS_PER_TEAM_90 = 11.1;
    /** Provider xG per team per 90: 132.45 / 10,322 × 90 = 1.15 (non-penalty part 1.04). */
    public static final double XG_PER_TEAM_90 = 1.15;
    /** Mean non-penalty shot xG 0.095, median 0.055 (n = 1,258): most shots are poor. */
    public static final double MEAN_NON_PENALTY_XG = 0.095;

    /**
     * Empirical non-penalty shot-xG quantiles, every 5th percentile (n = 1,258,
     * linear interpolation; endpoints rounded).
     * Sampling from this table reproduces the real shape — a long tail of low-quality
     * shots and a few big chances — instead of the old uniform 0.06–0.30 draw, which
     * made every chance look the same and none of them big.
     */
    static final double[] XG_QUANTILES = {
            0.001, 0.009, 0.015, 0.021, 0.025, 0.029, 0.032, 0.037, 0.043, 0.050,
            0.055, 0.062, 0.068, 0.077, 0.088, 0.104, 0.124, 0.160, 0.224, 0.340, 0.991
    };

    /**
     * Sample one non-penalty shot xG from the empirical distribution, scaled by quality.
     * A non-finite or non-positive multiplier is a caller bug, not a chance: it used to
     * pass through as NaN xG (never a goal, NaN totals) or the 0.005 floor, inventing a
     * shot quality nobody measured. Fail fast instead of fabricating.
     */
    public static double sampleShotXg(Random rng, double qualityMultiplier) {
        if (!Double.isFinite(qualityMultiplier) || qualityMultiplier <= 0) {
            throw new IllegalArgumentException(
                    "qualityMultiplier must be finite and > 0, was " + qualityMultiplier);
        }
        double u = rng.nextDouble() * (XG_QUANTILES.length - 1);
        int lo = (int) Math.floor(u);
        int hi = Math.min(XG_QUANTILES.length - 1, lo + 1);
        double xg = XG_QUANTILES[lo] + (XG_QUANTILES[hi] - XG_QUANTILES[lo]) * (u - lo);
        return clampXg(xg * qualityMultiplier);
    }

    /**
     * Clamp a finite, non-negative xG to the disclosed [0.005, 0.92] band. NaN used to
     * survive both bounds (Math.min/max propagate it), infinity became a near-certain
     * 0.92 and a negative value became the 0.005 floor — three invented numbers.
     */
    public static double clampXg(double xg) {
        if (!Double.isFinite(xg) || xg < 0) {
            throw new IllegalArgumentException("xG must be finite and >= 0, was " + xg);
        }
        return Math.max(0.005, Math.min(0.92, xg));
    }

    // ---- Play patterns (StatsBomb play_pattern of the shot, non-penalty n = 1,258) ----

    public static final String PATTERN_REGULAR = "regular";
    public static final String PATTERN_FROM_CORNER = "from-corner";
    public static final String PATTERN_FROM_FREE_KICK = "from-free-kick";
    public static final String PATTERN_FROM_THROW_IN = "from-throw-in";
    public static final String PATTERN_FROM_COUNTER = "from-counter";
    public static final String PATTERN_OTHER = "other";
    public static final String PATTERN_PENALTY = "penalty";

    // Shares: regular 434/1258, from-throw-in 234/1258, from-free-kick 256/1258,
    // from-corner 209/1258, from-counter 43/1258, other (goal-kick/keeper/kick-off/other) 82/1258.
    // Note: "from free kick" includes second phases after the delivery, which is why the
    // set-piece share looks high; the model notes say so.
    private static final String[] PATTERNS = {
            PATTERN_REGULAR, PATTERN_FROM_FREE_KICK, PATTERN_FROM_CORNER,
            PATTERN_FROM_THROW_IN, PATTERN_FROM_COUNTER, PATTERN_OTHER
    };
    private static final double[] PATTERN_SHARES = {0.345, 0.204, 0.166, 0.186, 0.034, 0.065};

    /** Set-piece (corner + free-kick play pattern) share of non-penalty shots: 465/1258 = 0.37. */
    public static final double SET_PIECE_SHOT_SHARE = 0.37;
    /** Set-piece share of shot-goals in the sample: 37/130 = 0.28. */
    public static final double SET_PIECE_GOAL_SHARE_SAMPLE = 0.28;

    public static String samplePattern(Random rng) {
        double u = rng.nextDouble();
        double acc = 0.0;
        for (int i = 0; i < PATTERNS.length; i++) {
            acc += PATTERN_SHARES[i];
            if (u < acc) return PATTERNS[i];
        }
        return PATTERN_REGULAR;
    }

    public static boolean isSetPiece(String pattern) {
        return PATTERN_FROM_CORNER.equals(pattern) || PATTERN_FROM_FREE_KICK.equals(pattern);
    }

    /**
     * Shot-quality multiplier by pattern: pattern mean xG / overall mean (0.095),
     * shrunk toward 1 by n/(n+10). Raw means: regular 0.099 (n=434),
     * from-free-kick 0.091 (n=256), from-corner 0.085 (n=209),
     * from-throw-in 0.090 (n=234), from-counter 0.142 (n=43).
     */
    public static double patternQuality(String pattern) {
        if (PATTERN_FROM_FREE_KICK.equals(pattern)) return 0.96;
        if (PATTERN_FROM_COUNTER.equals(pattern)) return 1.40;
        if (PATTERN_FROM_CORNER.equals(pattern)) return 0.89;
        if (PATTERN_FROM_THROW_IN.equals(pattern)) return 0.94;
        if (PATTERN_REGULAR.equals(pattern)) return 1.04;
        // "other" (n=82, mixed restarts) and penalty (fixed xG, never sampled here)
        // carry no measured multiplier; 1.0 is the disclosed neutral, not a default
        // for patterns nobody recorded.
        if (PATTERN_OTHER.equals(pattern) || PATTERN_PENALTY.equals(pattern)) return 1.0;
        throw new IllegalArgumentException("unknown play pattern: " + pattern);
    }

    public static String patternLabel(String pattern) {
        return patternLabel(pattern, false);
    }

    /**
     * Label for display, EN or DE. Only a recorded regular-play pattern may read
     * "in open play"; null/unknown used to fall through to that label, inventing a
     * phase the data never stated. Unknown now says so in both languages.
     */
    public static String patternLabel(String pattern, boolean german) {
        if (PATTERN_FROM_CORNER.equals(pattern)) {
            return german ? "nach einer Ecke" : "from a corner";
        }
        if (PATTERN_FROM_FREE_KICK.equals(pattern)) {
            return german ? "nach einer Freisto\u00dfphase" : "from a free-kick phase";
        }
        if (PATTERN_FROM_THROW_IN.equals(pattern)) {
            return german ? "nach einer Einwurfphase" : "from a throw-in phase";
        }
        if (PATTERN_FROM_COUNTER.equals(pattern)) {
            return german ? "im Konter" : "on the counter";
        }
        if (PATTERN_PENALTY.equals(pattern)) {
            return german ? "vom Elfmeterpunkt" : "from the penalty spot";
        }
        if (PATTERN_OTHER.equals(pattern)) {
            return german ? "nach einer Standardsituation" : "from a restart phase";
        }
        if (PATTERN_REGULAR.equals(pattern)) {
            return german ? "aus dem Spiel heraus" : "in open play";
        }
        return german ? "Spielmuster nicht erfasst" : "play pattern not recorded";
    }

    // ---- Penalties ----

    /** Penalties per team per 90: 16 penalties / 54 matches / 2 teams = 0.15 (n = 16, still thin). */
    public static final double PENALTIES_PER_TEAM_90 = 0.15;
    /** Provider xG of the sample penalties: 0.7835 each; 10 of 16 scored. */
    public static final double PENALTY_XG = 0.78;

    // ---- Game state (score difference from the shooting team's view) ----
    // Raw sample rates per 90 team-minutes, exposure integrated over exact goal
    // times incl. own goals (exposure: level 5,183, leading 2,569, trailing 2,569):
    //   shots/90   level 11.1, leading 10.5, trailing 11.7
    //   xG/shot    level 0.100, leading 0.116, trailing 0.101
    //   territory  mean pass/carry x (0–120): level 58.6, leading 58.5, trailing 59.9
    // The honest read on 54 matches: trailing teams shoot a little more often,
    // leading teams' shots are better; both effects are small.
    // Multipliers below shrink the raw ratios roughly halfway to 1 (stronger
    // teams lead more often, which confounds the split).

    public static double gameStateVolume(int goalDifference) {
        if (goalDifference < 0) return 1.03; // raw 1.05 vs level
        if (goalDifference > 0) return 0.98; // raw 0.95 vs level
        return 1.0;
    }

    public static double gameStateQuality(int goalDifference) {
        if (goalDifference > 0) return 1.08; // raw 1.17 vs level
        if (goalDifference < 0) return 1.01; // raw 1.02 vs level
        return 1.0;
    }

    /** Mean territory x (StatsBomb 0–120) by game state, sample values, unshrunk. */
    public static double territoryX(int goalDifference) {
        if (goalDifference > 0) return 58.5;
        if (goalDifference < 0) return 59.9;
        return 58.6;
    }

    // ---- Minute / fatigue shape ----
    // Shots per 15-minute bucket (both teams, stoppage exposure included in the
    // 45–60 and 75–90+ buckets): 169, 185, 190, 259, 204, 267. Exposure-adjusted
    // rates per 15 min: 3.1, 3.4, 3.5, 4.2, 3.8, 3.6 — the post-half-time
    // bucket is genuinely the busiest, early buckets quietest.
    // Multipliers shrink the raw bucket ratios 50% toward 1. Shot xG per shot
    // by bucket: 0.100, 0.082, 0.103, 0.110, 0.123, 0.102 (overall 0.104);
    // quality multipliers are the same halfway shrink. Fouls by bucket:
    // 236, 216, 191, 272, 213, 343 (stoppage exposure included).

    private static final double[] MINUTE_VOLUME = {0.93, 0.97, 0.99, 1.07, 1.02, 1.00};
    private static final double[] MINUTE_QUALITY = {0.98, 0.90, 1.00, 1.03, 1.09, 0.99};

    private static int bucket(int minute) {
        return Math.max(0, Math.min(5, minute / 15));
    }

    public static double minuteVolume(int minute) {
        return MINUTE_VOLUME[bucket(minute)];
    }

    public static double minuteQuality(int minute) {
        return MINUTE_QUALITY[bucket(minute)];
    }

    /** Share of shot-goals scored from 75' on in the sample: 24/130 = 0.18 (incl. stoppage). */
    public static final double LATE_GOAL_SHARE_SAMPLE = 0.18;

    // ---- Momentum ----
    // The next shot in the sample came from the same team as the previous shot
    // 63.0% of the time (769/1220, approx. 95% interval 0.60–0.66), against 50%
    // if shots were independent. The weight below is tuned so the realised
    // simulated share lands on 0.630 (verified in tests); the decay half-life
    // is a simplification, labelled as such.

    public static final double MOMENTUM_WEIGHT = 2.1;
    public static final double ASSUMED_MOMENTUM_HALF_LIFE_MIN = 8.0;

    public static double momentumBoost(int minutesSinceOwnShot) {
        if (minutesSinceOwnShot < 0) return 1.0;
        double decay = Math.pow(0.5, minutesSinceOwnShot / ASSUMED_MOMENTUM_HALF_LIFE_MIN);
        return 1.0 + (MOMENTUM_WEIGHT - 1.0) * decay;
    }

    // ---- Fouls and cards ----
    // Fouls 1,471 in 54 matches (27.2/match, 12.8 per team per 90 after exposure);
    // yellows 173 (3.2/match), i.e. 11.8% of fouls. Reds: 1 straight red and
    // 1 second yellow in 54 matches.

    public static final double FOULS_PER_TEAM_90 = 12.8;
    public static final double YELLOW_PER_FOUL = 0.118;
    /**
     * ASSUMED, not calibrated (1 straight red, 1 second yellow in sample):
     * share of yellows that become a red, set so simulated reds stay near the
     * sample's 2 per 54 matches instead of the old six-match assumption.
     */
    public static final double ASSUMED_RED_PER_YELLOW = 0.012;
    /** ASSUMED, not calibrated: shot-volume multiplier for a team down to ten men. */
    public static final double ASSUMED_TEN_MEN_VOLUME = 0.65;
    /** ASSUMED, not calibrated: shot-volume multiplier for the team with eleven vs ten. */
    public static final double ASSUMED_VS_TEN_VOLUME = 1.25;

    // ---- Sampling helpers ----

    /**
     * Largest rate {@link #poisson} will draw. Every caller rate is a per-minute or
     * per-stretch fraction (well under 2); 30 is a disclosed ceiling far above use,
     * not a silent truncation point.
     */
    public static final double MAX_POISSON_LAMBDA = 30.0;

    /**
     * Poisson draw (Knuth), fine for the small rates used here. Deterministic via rng.
     * Invalid rates fail fast: NaN used to read as 0 events, and infinity or any
     * lambda above ~40 hit an undisclosed loop cap and returned exactly 39 — a
     * fabricated count dressed as a draw. The cap is gone; the ceiling is named.
     */
    public static int poisson(Random rng, double lambda) {
        if (!Double.isFinite(lambda) || lambda < 0 || lambda > MAX_POISSON_LAMBDA) {
            throw new IllegalArgumentException(
                    "lambda must be finite, >= 0 and <= " + MAX_POISSON_LAMBDA
                            + ", was " + lambda);
        }
        if (lambda == 0) return 0;
        double limit = Math.exp(-lambda);
        int k = 0;
        double p = 1.0;
        do {
            k++;
            p *= rng.nextDouble();
        } while (p > limit);
        return k - 1;
    }

    // ---- In-product honesty surface ----

    /** Model notes: what is modelled, what is simplified, in plain words for the learner. */
    public static List<String> modelNotes() { return modelNotes(false); }

    /** German twin of {@link #modelNotes()}: same claims, same numbers. */
    public static List<String> modelNotes(boolean german) {
        if (german) return modelNotesDe();
        List<String> out = new ArrayList<>();
        out.add("Calibrated on " + SAMPLE_LABEL + ". Tournament football, not a "
                + "league or youth average — treat the rates as a tournament sample.");
        out.add("Modelled from that sample: shots per team (~11.1 per 90), the shape of shot "
                + "quality (median shot xG 0.05 — most shots are poor), set-piece share of "
                + "shots (~37%, counting second phases after corners and free kicks), "
                + "penalties (~0.15 per team per 90, xG 0.78), game-state effects (trailing "
                + "teams shoot a little more often; leading teams' shots carry higher xG), "
                + "the busiest spell just after half-time, fouls and yellows rising late, "
                + "and momentum (the next shot comes from the same team ~63% of the time).");
        out.add("A goal is scored with probability equal to the shot's xG. The sample itself "
                + "scored 2.63 goals per match on 2.45 xG — finishing ran ahead of chance "
                + "quality. The simulator will usually score less than that, and that gap "
                + "is the lesson: "
                + "chance quality is the process, goals are the noisy outcome.");
        out.add("Simplified, and labelled as such: red cards (2 in the 54-match sample — a "
                + "small assumed rate), the cost of playing with ten men (assumed), how fast momentum "
                + "fades (assumed), and every effect of your game model and difficulty, which are "
                + "training modifiers, not measured effects. No player-level finishing, no "
                + "goalkeeper model, no tracking data.");
        out.add("Checked on matches it never fitted: 24 unseen StatsBomb "
                + "tournament matches (608 shots). Six of seven rates landed "
                + "inside the approximate 95% band — for example 25.3 shots "
                + "per match against 23.6 expected, set-piece share 35.8% "
                + "against 37.0%. Momentum did not: the next shot came from "
                + "the same team 58.7% of the time, not the sample's 63.0%, "
                + "so treat simulated momentum as stronger than unseen "
                + "tournament football shows. Nothing was retuned to those "
                + "matches. League football was checked the same way on 30 "
                + "unseen StatsBomb league matches (756 shots, top-5 leagues "
                + "2015/16): five of seven rates inside the band and momentum "
                + "back inside it (61.0%), but fouls (30.6 per match against "
                + "27.2 expected) and yellows (4.3 against 3.2) ran above the "
                + "tournament expectation — expect league games to foul and "
                + "be carded more than the simulator shows. Women's "
                + "football was checked on all 64 Women's World Cup 2023 "
                + "matches (1,678 shots): only one of seven rates landed "
                + "inside the band — more shots (26.2 vs 23.6 per match) "
                + "and momentum (66.9% vs 63.0%), fewer fouls (22.2 vs "
                + "27.2) and yellows (1.7 vs 3.2) than this men's "
                + "tournament calibration expects, so do not read the "
                + "simulator as calibrated for the women's game. Youth "
                + "football is still unvalidated.");
        out.add("Try it: run the same setup twice. If the scoreline changes but total "
                + "xG barely moves, that gap is noise, not your model failing — judge "
                + "the process (shots and xG) over several runs, never one result. "
                + "Next, change one thing only (for example your pressing height) and "
                + "compare the xG totals again.");
        out.add("Training model — not a prediction. xG numbers are illustrative.");
        return out;
    }

    /** One-line calibration caption for headers and debriefs. */
    public static String calibrationCaption() { return calibrationCaption(false); }

    public static String calibrationCaption(boolean german) {
        return german
                ? "Chancenraten kalibriert an 54 StatsBomb-Spielen (1274 Schüsse); "
                        + "die Effekte deines Modells sind Trainings-Modifikatoren. "
                        + "Keine Prognose."
                : "Chance rates calibrated on 54 StatsBomb matches (1274 shots); "
                        + "your model's effects are training modifiers. Not a prediction.";
    }

    private static List<String> modelNotesDe() {
        List<String> out = new ArrayList<>();
        out.add("Kalibriert an " + SAMPLE_LABEL_DE + ". Turnierfußball, kein Liga- oder "
                + "Jugend-Durchschnitt — nimm die Raten als Turnier-Stichprobe.");
        out.add("Aus dieser Stichprobe modelliert: Schüsse pro Team (~11.1 pro 90), die Form "
                + "der Schussqualität (Median-Schuss-xG 0.05 — die meisten Schüsse sind "
                + "schwach), der Anteil der Standardsituationen an den Schüssen (~37%, "
                + "zweite Phasen nach Ecken und Freistößen mitgezählt), Elfmeter (~0.15 pro "
                + "Team und 90, xG 0.78), Spielstand-Effekte (zurückliegende Teams "
                + "schießen etwas häufiger; Schüsse führender Teams haben höheres xG), "
                + "die aktivste Phase kurz nach der Halbzeit, Fouls und Gelbe Karten, die "
                + "spät steigen, und Momentum (der nächste Schuss kommt ~63% der Zeit vom "
                + "selben Team).");
        out.add("Ein Tor fällt mit einer Wahrscheinlichkeit in Höhe des Schuss-xG. Die "
                + "Stichprobe selbst erzielte 2.63 Tore pro Spiel bei 2.45 xG — der "
                + "Abschluss lag vor der Chancenqualität. Der Simulator trifft meist "
                + "weniger, und diese Lücke ist die Lektion: Chancenqualität ist der "
                + "Prozess, Tore sind das verrauschte Ergebnis.");
        out.add("Vereinfacht und als solches gekennzeichnet: Rote Karten (2 in der "
                + "54-Spiele-Stichprobe — eine kleine angenommene Rate), die Kosten des Spiels zu "
                + "zehnt (angenommen), wie schnell Momentum verblasst (angenommen) und "
                + "jeder Effekt deines Spielmodells und der Schwierigkeit — das sind "
                + "Trainings-Modifikatoren, keine gemessenen Effekte. Kein "
                + "Abschluss-Modell pro Spieler, kein Torwart-Modell, keine Tracking-Daten.");
        out.add("Geprüft an Spielen, an die es nie angepasst wurde: 24 "
                + "ungesehene StatsBomb-Turnierspiele (608 Schüsse). Sechs von "
                + "sieben Raten lagen innerhalb des ungefähren 95-%-Bandes — "
                + "zum Beispiel 25,3 Schüsse pro Spiel gegenüber 23,6 "
                + "erwarteten, Standardschuss-Anteil 35,8 % gegenüber "
                + "37,0 %. Momentum nicht: Der nächste Schuss kam in 58,7 % "
                + "der Fälle vom selben Team, nicht in den 63,0 % der "
                + "Stichprobe — simuliertes Momentum ist also stärker, als "
                + "ungesehener Turnierfußball es zeigt. Nichts wurde an diese "
                + "Spiele angepasst. Ligafußball wurde genauso an 30 "
                + "ungesehenen StatsBomb-Ligaspielen geprüft (756 Schüsse, "
                + "Top-5-Ligen 2015/16): fünf von sieben Raten innerhalb des "
                + "Bandes und Momentum wieder darin (61,0 %), aber Fouls "
                + "(30,6 pro Spiel gegenüber 27,2 erwarteten) und Gelbe "
                + "Karten (4,3 gegenüber 3,2) lagen über der "
                + "Turnier-Erwartung — erwarte in Ligaspielen mehr Fouls "
                + "und Karten, als der Simulator zeigt. Frauenfußball "
                + "wurde an allen 64 Spielen der Frauen-WM 2023 geprüft "
                + "(1.678 Schüsse): nur eine von sieben Raten lag "
                + "innerhalb des Bandes — mehr Schüsse (26,2 statt 23,6 "
                + "pro Spiel) und Momentum (66,9 % statt 63,0 %), "
                + "weniger Fouls (22,2 statt 27,2) und Gelbe Karten "
                + "(1,7 statt 3,2), als diese "
                + "Männer-Turnier-Kalibrierung erwartet — lies den "
                + "Simulator also nicht als für den Frauenfußball "
                + "kalibriert. Jugendfußball ist noch ungeprüft.");
        out.add("Probier es aus: Lass dieselbe Aufstellung zweimal laufen. \u00c4ndert "
                + "sich das Ergebnis, aber das Gesamt-xG kaum, ist diese L\u00fccke "
                + "Rauschen, kein Versagen deines Modells — beurteile den Prozess "
                + "(Sch\u00fcsse und xG) \u00fcber mehrere L\u00e4ufe, nie ein einzelnes "
                + "Ergebnis. \u00c4ndere als N\u00e4chstes nur eine Sache (zum Beispiel "
                + "deine Pressingh\u00f6he) und vergleiche die xG-Summen erneut.");
        out.add("Trainingsmodell — keine Prognose. xG-Zahlen sind illustrativ.");
        return out;
    }
}
