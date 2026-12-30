package com.pitchcraft.coach;

import java.util.Locale;

/**
 * VAEP validation surface — pure data/reading layer (partial #6,
 * 23 Dec 2026). No Android classes; {@link VaepValidationView} renders it.
 *
 * <p>Every number here is transcribed once, with its source, from the
 * calibration records that already ship in the repo — nothing is computed
 * from data this screen does not have, and nothing is invented:
 * <ul>
 *   <li>Corpus: pooled refit 23 Dec 2026, 422 matches / 7 groups /
 *       956,489 converted actions, leave-one-group-out grouped holdout
 *       (docs/vaep-transfer-validation-2026-12-23.md). The shipped
 *       coefficients are that pooled vector (verified against the
 *       record's quoted values, fix-all lane 1).</li>
 *   <li>Holdout shelf: the earlier WC 2018 adoption check (64 matches,
 *       every-3rd split, 21 held out; docs/vaep-xt-calibration-
 *       2026-12-22.md). Those numbers describe the previous vector and
 *       the fitting procedure, NOT the shipped pooled coefficients, and
 *       the surface labels them as history.</li>
 *   <li>Transfer-harness floors and refit floors are NOT transcribed:
 *       the view reads {@link VaepValidation#MIN_GROUP_MATCHES} etc. and
 *       {@link VaepFitting#MIN_MATCHES} etc. directly, so they cannot
 *       drift from the gates that actually run.</li>
 * </ul>
 *
 * <p>Cross-provider numbers below were measured 29 Dec 2026 by running
 * the shipped WyscoutAdapter + VaepModel conversion + VaepValidation
 * harness unchanged on the full Wyscout public-dataset files for
 * WC 2018 (64 matches) and Euro 2016 (51 matches), 183,734 converted
 * actions, and on all five big-5 league files 2017/18 (1,826 matches,
 * 3,003,622 converted actions; docs/vaep-cross-provider-2026-12-29.md).
 * Coefficient intervals remain absent.
 */
final class VaepValidationScreen {

    private VaepValidationScreen() {}

    // ---- Corpus: pooled refit (transfer-validation doc, 23 Dec) -----
    static final int CORPUS_MATCHES = 422;
    static final int CORPUS_GROUPS = 7;
    static final int CORPUS_ACTIONS = 956489;
    /** Historical WC 2018 corpus (first fitted vector, 22 Dec). */
    static final int WC2018_MATCHES = 64;
    static final int WC2018_ACTIONS = 140116;
    /** Split A (WC 2018 adoption check): every 3rd match held out. */
    static final int TRAIN_MATCHES = 43;
    static final int HOLDOUT_MATCHES = 21;
    static final int TRAIN_ACTIONS = 93466;
    static final int HOLDOUT_ACTIONS = 46650;

    // ---- Split A headline, both heads per action (VaepModel doc) -------
    static final double HOLDOUT_LOG_LOSS_FITTED = 0.0592;
    static final double HOLDOUT_LOG_LOSS_ASSUMED = 0.0670;
    static final double HOLDOUT_BRIER_FITTED = 0.01109;
    static final double HOLDOUT_BRIER_ASSUMED = 0.01139;

    // ---- Split A per head, fitted (calibration doc table) --------------
    static final double SCORE_LOG_LOSS = 0.04368;
    static final double SCORE_BRIER = 0.008308;
    static final double SCORE_AUC = 0.818;
    static final double SCORE_ECE10 = 0.00177;
    static final double SCORE_MEAN_PRED = 0.00979;
    static final double SCORE_LABEL_RATE = 0.01005;
    static final double CONCEDE_LOG_LOSS = 0.01549;
    static final double CONCEDE_BRIER = 0.002777;
    static final double CONCEDE_AUC = 0.878;
    static final double CONCEDE_ECE10 = 0.00085;
    static final double CONCEDE_MEAN_PRED = 0.00291;
    static final double CONCEDE_LABEL_RATE = 0.00294;

    // ---- Split B, first 48 / last 16 (calibration doc) -----------------
    static final int SPLIT_B_TRAIN_MATCHES = 48;
    static final int SPLIT_B_HOLDOUT_MATCHES = 16;
    static final double SPLIT_B_SCORE_AUC = 0.841;
    static final double SPLIT_B_CONCEDE_AUC = 0.852;

    // ---- Cross-provider: Wyscout, shipped coefficients (29 Dec) -----
    // WC 2018 is the same tournament as part of the fitting base but a
    // different provider's tagging; Euro 2016 is outside the base.
    // Both groups readable, both heads beat the constant-rate baseline
    // (worst skill 0.121), AUCs below the StatsBomb pooled transfer
    // (score 0.824 / concede 0.863): transfer is real but weaker, and
    // the concede head under-predicts on Wyscout action density.
    static final int XP_WC_MATCHES = 64;
    static final int XP_WC_ACTIONS = 103497;
    static final double XP_WC_SCORE_LOG_LOSS = 0.0480;
    static final double XP_WC_SCORE_AUC = 0.795;
    static final double XP_WC_SCORE_SKILL = 0.184;
    static final double XP_WC_CONCEDE_LOG_LOSS = 0.0309;
    static final double XP_WC_CONCEDE_AUC = 0.810;
    static final double XP_WC_CONCEDE_SKILL = 0.121;
    static final int XP_EURO_MATCHES = 51;
    static final int XP_EURO_ACTIONS = 80237;
    static final double XP_EURO_SCORE_LOG_LOSS = 0.0434;
    static final double XP_EURO_SCORE_AUC = 0.783;
    static final double XP_EURO_SCORE_SKILL = 0.173;
    static final double XP_EURO_CONCEDE_LOG_LOSS = 0.0235;
    static final double XP_EURO_CONCEDE_AUC = 0.828;
    static final double XP_EURO_CONCEDE_SKILL = 0.139;

    // ---- Cross-provider league transfer: Wyscout big-5 2017/18 -------
    // Every match in the five league files (England/Spain/Italy/France
    // 380 each, Germany 306), same shipped path, no sampling, no refit.
    // All 5/5 groups readable, both heads beat the constant rate in
    // every league (worst skill 0.107, Spain concede); score AUC
    // 0.793-0.805, concede AUC 0.798-0.822 — league transfer measured,
    // still weaker than StatsBomb pooled transfer, and the concede
    // head still under-predicts at Wyscout action density (mean pred
    // 0.00386-0.00398 vs label rate 0.00501-0.00545). Youth, women's
    // and other-provider transfer remain unvalidated.
    static final int XP_LEAGUE_GROUPS = 5;
    static final int XP_LEAGUE_MATCHES = 1826;
    static final int XP_LEAGUE_ACTIONS = 3003622;
    static final double XP_LEAGUE_WORST_SKILL = 0.107;
    static final double XP_LEAGUE_SCORE_AUC_MIN = 0.793;
    static final double XP_LEAGUE_SCORE_AUC_MAX = 0.805;
    static final double XP_LEAGUE_CONCEDE_AUC_MIN = 0.798;
    static final double XP_LEAGUE_CONCEDE_AUC_MAX = 0.822;

    /** Measured cross-provider reading, EN+DE, denominators included. */
    static String crossProviderReading(boolean german) {
        if (german) {
            return String.format(Locale.ROOT,
                    "Anbieterübergreifend gemessen (29. Dez. 2026, ausgelieferte "
                    + "Koeffizienten, kein Refit): Wyscout WM 2018 (n=%d Spiele, "
                    + "%s Aktionen) Tor-Kopf Log-Loss %s, AUC %s, Skill %s; "
                    + "Gegentor-Kopf Log-Loss %s, AUC %s, Skill %s. Wyscout "
                    + "Euro 2016 (n=%d, %s Aktionen) Tor %s / AUC %s / Skill %s; "
                    + "Gegentor %s / AUC %s / Skill %s. Beide Gruppen schlagen "
                    + "die konstante Rate auf beiden Köpfen, aber schwächer als "
                    + "der StatsBomb-Transfer (AUC 0,824 / 0,863), und der "
                    + "Gegentor-Kopf sagt auf Wyscout-Aktionsdichte zu wenig "
                    + "voraus — Transfer ja, gleiche Kalibrierung nein. Liga-"
                    + "Transfer ebenfalls gemessen: alle %d Big-5-Ligen 2017/18 "
                    + "(n=%s Spiele, %s Aktionen) schlagen die konstante Rate "
                    + "auf beiden Köpfen (schlechtester Skill %s), Tor-AUC "
                    + "%s–%s, Gegentor-AUC %s–%s; Jugend-, Frauen- und "
                    + "andere Anbieter bleiben ungeprüft.",
                    XP_WC_MATCHES, grouped(XP_WC_ACTIONS),
                    fmt4(XP_WC_SCORE_LOG_LOSS), fmt3(XP_WC_SCORE_AUC),
                    fmt3(XP_WC_SCORE_SKILL), fmt4(XP_WC_CONCEDE_LOG_LOSS),
                    fmt3(XP_WC_CONCEDE_AUC), fmt3(XP_WC_CONCEDE_SKILL),
                    XP_EURO_MATCHES, grouped(XP_EURO_ACTIONS),
                    fmt4(XP_EURO_SCORE_LOG_LOSS), fmt3(XP_EURO_SCORE_AUC),
                    fmt3(XP_EURO_SCORE_SKILL), fmt4(XP_EURO_CONCEDE_LOG_LOSS),
                    fmt3(XP_EURO_CONCEDE_AUC), fmt3(XP_EURO_CONCEDE_SKILL),
                    XP_LEAGUE_GROUPS, grouped(XP_LEAGUE_MATCHES),
                    grouped(XP_LEAGUE_ACTIONS), fmt3(XP_LEAGUE_WORST_SKILL),
                    fmt3(XP_LEAGUE_SCORE_AUC_MIN), fmt3(XP_LEAGUE_SCORE_AUC_MAX),
                    fmt3(XP_LEAGUE_CONCEDE_AUC_MIN),
                    fmt3(XP_LEAGUE_CONCEDE_AUC_MAX));
        }
        return String.format(Locale.ROOT,
                "Cross-provider measured (29 Dec 2026, shipped coefficients, "
                + "no refit): Wyscout WC 2018 (n=%d matches, %s actions) "
                + "score head log-loss %s, AUC %s, skill %s; concede head "
                + "log-loss %s, AUC %s, skill %s. Wyscout Euro 2016 (n=%d, "
                + "%s actions) score %s / AUC %s / skill %s; concede %s / "
                + "AUC %s / skill %s. Both groups beat the constant rate on "
                + "both heads, but weaker than StatsBomb transfer (AUC "
                + "0.824 / 0.863), and the concede head under-predicts at "
                + "Wyscout action density — transfer yes, same calibration no. "
                + "League transfer measured too: all %d big-5 leagues 2017/18 "
                + "(n=%s matches, %s actions) beat the constant rate on both "
                + "heads (worst skill %s), score AUC %s-%s, concede AUC "
                + "%s-%s; youth, women's and other providers remain "
                + "unvalidated.",
                XP_WC_MATCHES, grouped(XP_WC_ACTIONS),
                fmt4(XP_WC_SCORE_LOG_LOSS), fmt3(XP_WC_SCORE_AUC),
                fmt3(XP_WC_SCORE_SKILL), fmt4(XP_WC_CONCEDE_LOG_LOSS),
                fmt3(XP_WC_CONCEDE_AUC), fmt3(XP_WC_CONCEDE_SKILL),
                XP_EURO_MATCHES, grouped(XP_EURO_ACTIONS),
                fmt4(XP_EURO_SCORE_LOG_LOSS), fmt3(XP_EURO_SCORE_AUC),
                fmt3(XP_EURO_SCORE_SKILL), fmt4(XP_EURO_CONCEDE_LOG_LOSS),
                fmt3(XP_EURO_CONCEDE_AUC), fmt3(XP_EURO_CONCEDE_SKILL),
                XP_LEAGUE_GROUPS, grouped(XP_LEAGUE_MATCHES),
                grouped(XP_LEAGUE_ACTIONS), fmt3(XP_LEAGUE_WORST_SKILL),
                fmt3(XP_LEAGUE_SCORE_AUC_MIN), fmt3(XP_LEAGUE_SCORE_AUC_MAX),
                fmt3(XP_LEAGUE_CONCEDE_AUC_MIN),
                fmt3(XP_LEAGUE_CONCEDE_AUC_MAX));
    }

    /** One label inside the fitting base for the transfer harness. */
    static final String FITTING_GROUP_LABEL = "StatsBomb WC 2018";

    /** Relative log-loss gain of fitted over assumed, split A (derived
     *  arithmetic on the two transcribed constants, nothing else). */
    static double logLossGainShare() {
        return (HOLDOUT_LOG_LOSS_ASSUMED - HOLDOUT_LOG_LOSS_FITTED)
                / HOLDOUT_LOG_LOSS_ASSUMED;
    }

    static String fmt4(double v) {
        return String.format(Locale.ROOT, "%.4f", v);
    }

    static String fmt3(double v) {
        return String.format(Locale.ROOT, "%.3f", v);
    }

    static String fmt5(double v) {
        return String.format(Locale.ROOT, "%.5f", v);
    }

    /** Grouped thousands, locale-independent so EN/DE read the same n. */
    static String grouped(int v) {
        return String.format(Locale.ROOT, "%,d", v);
    }

    /**
     * The live transfer-harness reading for whatever report the caller
     * supplies (null = no imported groups yet, the honest default).
     * Delegates to {@link VaepValidation.Report#reading(boolean)} so the
     * surface can never state a stronger claim than the harness itself.
     */
    static String transferReading(VaepValidation.Report report, boolean german) {
        VaepValidation.Report r = report != null ? report
                : VaepValidation.evaluate(null, FITTING_GROUP_LABEL);
        return r.reading(german);
    }

    /** True only when the harness itself supports a transfer claim:
     *  readable groups alone are not enough — every readable outside
     *  group must beat its constant-rate baseline on both heads. */
    static boolean transferClaimable(VaepValidation.Report report) {
        return report != null && report.transferSupported;
    }
}
