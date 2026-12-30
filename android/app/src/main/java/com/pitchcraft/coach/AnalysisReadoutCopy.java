package com.pitchcraft.coach;

import java.util.Locale;

/**
 * AnalysisReadout copy, EN/DE (26 Dec 2026), split out so the model
 * stays small. Pure logic has no Context, so the german-flag overloads
 * in AnalysisReadout resolve from these tables (the AnalysisConfidence
 * pattern); the same copy lives in strings_analysis_readout.xml
 * (values / values-en / values-de) for resource consumers, and
 * AnalysisReadoutGermanStringsTest asserts table == resources per
 * index, EN exact, DE != EN, so the two cannot drift. EN mirrors the
 * former literals exactly. CHECKED_PERSONAL_USE German, du-form.
 * Stored values (team/period/zone/type strings in the event log, the
 * canonical THIRDS zone names) are never localised; only display copy
 * is, and logged type names render as stored except the synthetic
 * untyped bucket.
 */
final class AnalysisReadoutCopy {

    static final int C_TEAM_US = 0;
    static final int C_TEAM_OPPONENT = 1;
    static final int C_TEAM_UNKNOWN = 2;
    static final int C_PERIOD_FIRST = 3;
    static final int C_PERIOD_SECOND = 4;
    static final int C_PERIOD_UNKNOWN = 5;
    static final int C_THIRD_DEFENSIVE = 6;
    static final int C_THIRD_MIDDLE = 7;
    static final int C_THIRD_ATTACKING = 8;
    static final int C_UNTYPED = 9;
    static final int C_NOTE_UNKNOWN = 10;
    static final int C_NOTE_LOGGED_ONE = 11;
    static final int C_NOTE_LOGGED_MANY = 12;
    static final int C_NOTE_TURNOVERS = 13;
    static final int C_NOTE_SHOTS = 14;
    static final int C_NOTE_HALVES = 15;
    static final int C_SHARE_EVENTS = 16;
    static final int C_RELIABILITY_WHAT = 17;
    static final int C_COVERAGE_LABEL = 18;
    static final int C_SHARE_TURNOVERS = 19;
    static final int C_SHRINKAGE_LABEL = 20;
    static final int C_PRIOR_LABEL = 21;
    static final int C_SHARE_SHOTS = 22;
    static final int C_INTERP_MEANS = 23;
    static final int C_INTERP_NOT = 24;
    static final int C_INTERP_NEXT = 25;
    static final int C_WHAT_LOG_SHOWS = 26;
    static final int C_WHAT_LOG_SHOWS_CAPS = 27;
    static final int C_HOW_TO_READ = 28;
    static final int C_HOW_TO_READ_CAPS = 29;
    static final int C_UNPLACED_ONE = 30;
    static final int C_UNPLACED_MANY = 31;
    static final int C_US_OPP = 32;

    static final String[] EN = {
            "Us",
            "Opponent",
            "Unknown team",
            "1st half",
            "2nd half",
            "Unknown period",
            "Defensive third",
            "Middle third",
            "Attacking third",
            "Untyped",
            "Logged events with no recognised team: %1$d; with no recognised period: %2$d. They stay in the total but are never guessed into a team or half.",
            "This reads only the %1$d event you logged. A missing event means not logged, not that it did not happen. Each extra event moves these shares, so use them to decide what to watch back, not as a finding.",
            "This reads only the %1$d events you logged. A missing event means not logged, not that it did not happen. Each extra event moves these shares, so use them to decide what to watch back, not as a finding.",
            "%1$d of %2$d logged turnovers by us were in our defensive third. One reading to test on video: the ball is being lost where it is hardest to recover. The log cannot show why, or whether the opponent set a trap.",
            "Shots, chances and goals logged: %1$d for us, %2$d for the opponent. The log does not record shot quality, so equal counts do not mean an equal contest.",
            "%1$d events in the 1st half and %2$d in the 2nd. A gap can reflect when you were logging as much as what happened.",
            "Our share of logged events",
            "zone reads from this log",
            "zone recorded for",
            "Our logged turnovers in our defensive third",
            "Defensive-third turnover share",
            "an equal-thirds prior",
            "Our share of logged shots, chances and goals",
            "these counts describe what was logged, with the intervals showing how far a share could move on this sample size alone.",
            "why anything happened, what the opponent intended, or what the unlogged events would show.",
            "watch back the moments behind the biggest count, then log the same way next match and compare like with like.",
            "What the log shows",
            "WHAT THE LOG SHOWS",
            "How to read it",
            "HOW TO READ IT",
            "%1$d event without a recognised pitch zone",
            "%1$d events without a recognised pitch zone",
            "Us %1$d  ·  Opp %2$d",
    };

    static final String[] DE = {
            "Wir",
            "Gegner",
            "Unbekanntes Team",
            "1. Halbzeit",
            "2. Halbzeit",
            "Unbekannter Abschnitt",
            "Abwehrdrittel",
            "Mitteldrittel",
            "Angriffsdrittel",
            "Ohne Typ",
            "Protokollierte Ereignisse ohne erkanntes Team: %1$d; ohne erkannten Abschnitt: %2$d. Sie bleiben in der Gesamtzahl, werden aber nie einem Team oder einer Halbzeit zugeordnet geraten.",
            "Dies liest nur das %1$d Ereignis, das du protokolliert hast. Ein fehlendes Ereignis heißt nicht protokolliert, nicht dass es nicht geschah. Jedes weitere Ereignis verschiebt diese Anteile, also nutze sie, um zu entscheiden, was du dir noch einmal ansiehst, nicht als Befund.",
            "Dies liest nur die %1$d Ereignisse, die du protokolliert hast. Ein fehlendes Ereignis heißt nicht protokolliert, nicht dass es nicht geschah. Jedes weitere Ereignis verschiebt diese Anteile, also nutze sie, um zu entscheiden, was du dir noch einmal ansiehst, nicht als Befund.",
            "%1$d von %2$d protokollierten Ballverlusten von uns waren in unserem Abwehrdrittel. Eine Lesart zum Prüfen im Video: Der Ball geht dort verloren, wo er am schwersten zurückzugewinnen ist. Das Protokoll kann nicht zeigen, warum, oder ob der Gegner eine Falle stellte.",
            "Protokollierte Schüsse, Chancen und Tore: %1$d für uns, %2$d für den Gegner. Das Protokoll erfasst keine Schussqualität, also bedeuten gleiche Zahlen keinen ausgeglichenen Wettstreit.",
            "%1$d Ereignisse in der 1. Halbzeit und %2$d in der 2. Eine Lücke kann widerspiegeln, wann du protokolliert hast, ebenso wie das, was geschah.",
            "Unser Anteil an den protokollierten Ereignissen",
            "Zonen-Lesarten aus diesem Protokoll",
            "Zone erfasst für",
            "Unsere protokollierten Ballverluste in unserem Abwehrdrittel",
            "Anteil der Ballverluste im Abwehrdrittel",
            "eine Gleichverteilung über die Drittel als Prior",
            "Unser Anteil an den protokollierten Schüssen, Chancen und Toren",
            "diese Zahlen beschreiben, was protokolliert wurde, und die Intervalle zeigen, wie weit ein Anteil allein durch diese Stichprobengröße wandern könnte.",
            "warum etwas geschah, was der Gegner beabsichtigte oder was die nicht protokollierten Ereignisse zeigen würden.",
            "sieh dir die Momente hinter der größten Zahl noch einmal an, protokolliere dann im nächsten Spiel auf dieselbe Weise und vergleiche Gleiches mit Gleichem.",
            "Was das Protokoll zeigt",
            "WAS DAS PROTOKOLL ZEIGT",
            "So liest du es",
            "SO LIEST DU ES",
            "%1$d Ereignis ohne erkannte Spielfeldzone",
            "%1$d Ereignisse ohne erkannte Spielfeldzone",
            "Wir %1$d  ·  Geg %2$d",
    };

    static final int[] RES = {
            R.string.ar_team_us,
            R.string.ar_team_opponent,
            R.string.ar_team_unknown,
            R.string.ar_period_first,
            R.string.ar_period_second,
            R.string.ar_period_unknown,
            R.string.ar_third_defensive,
            R.string.ar_third_middle,
            R.string.ar_third_attacking,
            R.string.ar_untyped,
            R.plurals.ar_note_unknown,
            R.plurals.ar_note_logged,
            R.plurals.ar_note_logged,
            R.plurals.ar_note_turnovers,
            R.plurals.ar_note_shots,
            R.plurals.ar_note_halves,
            R.string.ar_share_events,
            R.string.ar_reliability_what,
            R.string.ar_coverage_label,
            R.string.ar_share_turnovers,
            R.string.ar_shrinkage_label,
            R.string.ar_prior_label,
            R.string.ar_share_shots,
            R.string.ar_interp_means,
            R.string.ar_interp_not,
            R.string.ar_interp_next,
            R.string.ar_what_log_shows,
            R.string.ar_what_log_shows_caps,
            R.string.ar_how_to_read,
            R.string.ar_how_to_read_caps,
            R.plurals.ar_unplaced,
            R.plurals.ar_unplaced,
            R.string.ar_us_opp,
    };

    private AnalysisReadoutCopy() { }

    static String readoutCopy(boolean german, int index) {
        return german ? DE[index] : EN[index];
    }

    static String readoutFmt(boolean german, int index, Object... args) {
        return String.format(Locale.ROOT, readoutCopy(german, index), args);
    }

    /** Resource form of a copy entry, for Context-holding callers. */
    static String readoutCopy(android.content.Context context, int index, Object... args) {
        return CopyResources.get(context, RES[index], args);
    }
}
