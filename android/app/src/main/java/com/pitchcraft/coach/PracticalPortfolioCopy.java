package com.pitchcraft.coach;

import java.util.Locale;

/**
 * PracticalPortfolio copy, EN/DE (26 Dec 2026): the progression line
 * with its GameLabEngine phase-name embed, qualification expiry /
 * attention / line wording and the portfolio disclaimer — the rest
 * of PracticalPortfolio after labLine/dateText went German in the
 * MatchLabReport lane. Pure logic has no Context, so the
 * german-flag overloads resolve from these tables (the
 * AnalysisConfidence pattern); the same copy lives in
 * strings_practical_portfolio.xml (values / values-en / values-de)
 * for resource consumers, and PracticalPortfolioGermanStringsTest
 * asserts table == resources per index and EN exact, so the two
 * cannot drift. EN mirrors the former literals exactly, templates
 * reproducing the former concatenation. CHECKED_PERSONAL_USE
 * German, du-form (Spielaufbau, Ballgewinn, Ballverlust,
 * Standardsituationen). Stored values (phase ids, qualification
 * name/body/reference, timestamps, counts) are never localised;
 * only display copy is. No entry is identical in EN and DE.
 */
final class PracticalPortfolioCopy {

    static final int C_PHASE_BUILD_UP = 0;
    static final int C_PHASE_ATTACK = 1;
    static final int C_PHASE_DEFEND = 2;
    static final int C_PHASE_WIN_BALL = 3;
    static final int C_PHASE_LOSE_BALL = 4;
    static final int C_PHASE_SET_PIECES = 5;
    static final int C_PROG_STREAK = 6;
    static final int C_PROG_NO_PASS = 7;
    static final int C_PROG_PASS_ONE = 8;
    static final int C_PROG_PASS_MANY = 9;
    static final int C_PROG_BEST = 10;
    static final int C_PROG_WEAKEST = 11;
    static final int C_EXPIRY_NONE = 12;
    static final int C_EXPIRY_EXPIRED = 13;
    static final int C_EXPIRY_TODAY = 14;
    static final int C_EXPIRY_TOMORROW = 15;
    static final int C_EXPIRY_IN_DAYS = 16;
    static final int C_ATTENTION_ONE = 17;
    static final int C_ATTENTION_MANY = 18;
    static final int C_QUAL_UNTITLED = 19;
    static final int C_QUAL_EARNED = 20;
    static final int C_DISCLAIMER = 21;

    static final String[] EN = {
            "Build-up",
            "Attack",
            "Defend",
            "Win the ball",
            "Lose the ball",
            "Set pieces",
            "Assessed streak: ",
            "no pass in a row right now",
            "%1$d pass in a row",
            "%1$d passes in a row",
            " (best %1$d)",
            " · Weakest assessed phase: %1$s — %2$d of %3$d passed",
            "No expiry recorded",
            "Expired",
            "Expires today",
            "Expires tomorrow",
            "Expires in %1$d days",
            "1 qualification needs attention",
            "%1$d qualifications need attention",
            "Untitled qualification",
            " · earned %1$s",
            "Your own record, held on this device. Trequo does not verify qualifications, does not replace supervised practice or safeguarding processes, and this portfolio is not an accredited qualification.",
    };

    static final String[] DE = {
            "Spielaufbau",
            "Angriff",
            "Verteidigen",
            "Ballgewinn",
            "Ballverlust",
            "Standardsituationen",
            "Bewertete Serie: ",
            "gerade kein bestandener Lauf in Folge",
            "%1$d bestandener Lauf in Folge",
            "%1$d bestandene Läufe in Folge",
            " (Bestwert %1$d)",
            " · Schwächste bewertete Phase: %1$s — %2$d von %3$d bestanden",
            "Kein Ablaufdatum erfasst",
            "Abgelaufen",
            "Läuft heute ab",
            "Läuft morgen ab",
            "Läuft in %1$d Tagen ab",
            "1 Qualifikation erfordert Aufmerksamkeit",
            "%1$d Qualifikationen erfordern Aufmerksamkeit",
            "Qualifikation ohne Titel",
            " · erworben %1$s",
            "Dein eigener Eintrag, auf diesem Gerät gespeichert. Trequo überprüft keine Qualifikationen, ersetzt weder betreute Praxis noch Schutzprozesse, und dieses Portfolio ist keine akkreditierte Qualifikation.",
    };

    static final int[] RES = {
            R.string.pp_phase_build_up,
            R.string.pp_phase_attack,
            R.string.pp_phase_defend,
            R.string.pp_phase_win_ball,
            R.string.pp_phase_lose_ball,
            R.string.pp_phase_set_pieces,
            R.string.pp_progression_streak,
            R.string.pp_progression_no_pass,
            R.string.pp_progression_pass_one,
            R.string.pp_progression_pass_many,
            R.string.pp_progression_best,
            R.string.pp_progression_weakest,
            R.string.pp_expiry_none,
            R.string.pp_expiry_expired,
            R.string.pp_expiry_today,
            R.string.pp_expiry_tomorrow,
            R.string.pp_expiry_in_days,
            R.string.pp_attention_one,
            R.string.pp_attention_many,
            R.string.pp_qualification_untitled,
            R.string.pp_qualification_earned,
            R.string.pp_disclaimer,
    };

    private PracticalPortfolioCopy() { }

    static String copy(boolean german, int index) {
        return german ? DE[index] : EN[index];
    }

    static String fmt(boolean german, int index, Object... args) {
        return String.format(Locale.ROOT, copy(german, index), args);
    }

    /**
     * Display name for a stored GameLabEngine phase id, EN/DE from
     * the pp_phase_* entries (EN mirrors GameLabEngine.PHASE_NAMES).
     * Unknown phase reads back raw; the stored id never changes.
     * Lives here, not as a GameLabEngine overload, because that
     * file is at its C-13 god-file ceiling (1191) and must not grow.
     */
    static String phaseName(String phase, boolean german) {
        int i = GameLabEngine.indexOf(GameLabEngine.PHASES, phase);
        return i < 0 ? phase : copy(german, C_PHASE_BUILD_UP + i);
    }

    /** Resource form of a copy entry, for Context-holding callers. */
    static String copy(android.content.Context context, int index, Object... args) {
        return context.getString(RES[index], args);
    }
}
