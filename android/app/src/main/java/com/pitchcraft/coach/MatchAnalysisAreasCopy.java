package com.pitchcraft.coach;

import java.util.Locale;

/**
 * MatchAnalysisAreas copy, EN/DE (27 Dec 2026): the three honest
 * states, the seventeen area labels/hints, every mapping line,
 * counted-line label and template, and the five spec-10 questions
 * with their mappings. Pure logic has no Context, so the
 * german-flag overloads in MatchAnalysisAreas resolve from these
 * tables (the AnalysisConfidence pattern); the same copy lives in
 * strings_match_areas.xml (values / values-en / values-de) for
 * resource consumers, and MatchAnalysisAreasGermanStringsTest
 * asserts table == resources per index, EN exact, DE != EN, so
 * the two cannot drift. EN mirrors the former literals exactly,
 * templates reproducing the former concatenation (the player
 * line keeps its one/other forms as a plurals resource).
 * CHECKED_PERSONAL_USE German, du-form (Spielkontext,
 * Spielaufbau, Angriffsdrittel, Standardsituationen,
 * Schlüsselpässe, Linienbrüche, Pressing-Ballgewinne,
 * Spielnachbesprechung). Stored/compared values are never
 * localised: area/question ids, the canonical EN state constants
 * (Area.state; the display form is Area.stateLabel), event
 * team/type/zone strings and counts stay as they were; only
 * display copy is. Logged event type names inside the
 * final-third line render as stored.
 */
final class MatchAnalysisAreasCopy {

    static final int C_STATE_LOGGED = 0;
    static final int C_STATE_NOT_RECORDED = 1;
    static final int C_STATE_JUDGEMENT = 2;
    static final int C_CONTEXT_LABEL = 3;
    static final int C_CONTEXT_HINT = 4;
    static final int C_STRUCTURES_LABEL = 5;
    static final int C_STRUCTURES_HINT = 6;
    static final int C_INPOSSESSION_LABEL = 7;
    static final int C_INPOSSESSION_HINT = 8;
    static final int C_BUILDUP_LABEL = 9;
    static final int C_BUILDUP_HINT = 10;
    static final int C_PROGRESSION_LABEL = 11;
    static final int C_PROGRESSION_HINT = 12;
    static final int C_CHANCES_LABEL = 13;
    static final int C_CHANCES_HINT = 14;
    static final int C_FINALTHIRD_LABEL = 15;
    static final int C_FINALTHIRD_HINT = 16;
    static final int C_OUTOFPOSSESSION_LABEL = 17;
    static final int C_OUTOFPOSSESSION_HINT = 18;
    static final int C_PRESSING_LABEL = 19;
    static final int C_PRESSING_HINT = 20;
    static final int C_BLOCK_LABEL = 21;
    static final int C_BLOCK_HINT = 22;
    static final int C_TRANSITIONS_LABEL = 23;
    static final int C_TRANSITIONS_HINT = 24;
    static final int C_SETPIECES_LABEL = 25;
    static final int C_SETPIECES_HINT = 26;
    static final int C_INDIVIDUAL_LABEL = 27;
    static final int C_INDIVIDUAL_HINT = 28;
    static final int C_PATTERNS_LABEL = 29;
    static final int C_PATTERNS_HINT = 30;
    static final int C_WEAKNESSES_LABEL = 31;
    static final int C_WEAKNESSES_HINT = 32;
    static final int C_OPPORTUNITIES_LABEL = 33;
    static final int C_OPPORTUNITIES_HINT = 34;
    static final int C_RECOMMENDATIONS_LABEL = 35;
    static final int C_RECOMMENDATIONS_HINT = 36;
    static final int C_CONTEXT_MAPPING = 37;
    static final int C_CONTEXT_EVENTS_ONE = 38;
    static final int C_CONTEXT_EVENTS_OTHER = 39;
    static final int C_CONTEXT_SPLIT = 40;
    static final int C_NO_EVENTS = 41;
    static final int C_STRUCTURES_NOT = 42;
    static final int C_OUTOFPOSSESSION_NOT = 43;
    static final int C_SETPIECES_NOT = 44;
    static final int C_NOT_RECORDED_LINE = 45;
    static final int C_INPOSSESSION_MAPPING = 46;
    static final int C_KEY_PASSES = 47;
    static final int C_LINE_BREAKS = 48;
    static final int C_CROSSES = 49;
    static final int C_BUILDUP_MAPPING = 50;
    static final int C_LINE_BREAKS_DEFENSIVE = 51;
    static final int C_LINE_BREAKS_MIDDLE = 52;
    static final int C_TURNOVERS_DEFENSIVE = 53;
    static final int C_PROGRESSION_MAPPING = 54;
    static final int C_PROGRESSION_LINE_BREAKS = 55;
    static final int C_PROGRESSION_KEY_PASSES = 56;
    static final int C_ZERO_MEANS = 57;
    static final int C_CHANCES_MAPPING = 58;
    static final int C_SHOTS = 59;
    static final int C_CHANCES_COUNT = 60;
    static final int C_GOALS = 61;
    static final int C_CHANCES_EXTRA = 62;
    static final int C_FINALTHIRD_MAPPING = 63;
    static final int C_FINALTHIRD_NONE = 64;
    static final int C_FINALTHIRD_LINE = 65;
    static final int C_PRESSING_MAPPING = 66;
    static final int C_PRESSING_LINE = 67;
    static final int C_BLOCK_MAPPING = 68;
    static final int C_OUR_TACKLES = 69;
    static final int C_OUR_RECOVERIES = 70;
    static final int C_OPPONENT_CROSSES = 71;
    static final int C_BLOCK_EXTRA = 72;
    static final int C_TRANSITIONS_MAPPING = 73;
    static final int C_TRANSITIONS_COUNTS = 74;
    static final int C_TRANSITIONS_FOLLOWED = 75;
    static final int C_INDIVIDUAL_MAPPING = 76;
    static final int C_INDIVIDUAL_NO_NUMBERS = 77;
    static final int C_PLAYER_EVENTS_ONE = 78;
    static final int C_PLAYER_EVENTS_OTHER = 79;
    static final int C_MORE_NUMBERS_ONE = 80;
    static final int C_MORE_NUMBERS_OTHER = 81;
    static final int C_PATTERNS_MAPPING = 82;
    static final int C_WEAKNESSES_LINE = 83;
    static final int C_OPPORTUNITIES_LINE = 84;
    static final int C_RECOMMENDATIONS_LINE = 85;
    static final int C_NOTHING_MAPS = 86;
    static final int C_Q_HAPPENED_LABEL = 87;
    static final int C_Q_HAPPENED_HINT = 88;
    static final int C_Q_WHY_LABEL = 89;
    static final int C_Q_WHY_HINT = 90;
    static final int C_Q_PATTERN_LABEL = 91;
    static final int C_Q_PATTERN_HINT = 92;
    static final int C_Q_TACTICAL_LABEL = 93;
    static final int C_Q_TACTICAL_HINT = 94;
    static final int C_Q_NEXT_LABEL = 95;
    static final int C_Q_NEXT_HINT = 96;
    static final int C_Q_HAPPENED_MAPPING = 97;
    static final int C_Q_EVENTS_ONE = 98;
    static final int C_Q_EVENTS_OTHER = 99;
    static final int C_Q_MOST_LOGGED = 100;
    static final int C_Q_WHY_MAPPING = 101;
    static final int C_Q_PATTERN_MAPPING = 102;
    static final int C_Q_TACTICAL_MAPPING = 103;
    static final int C_Q_NEXT_MISSING = 104;
    static final int C_Q_NEXT_MAPPING = 105;

    static final String[] EN = {
            "Logged evidence",
            "Not recorded",
            "Your judgement only",
            "Match context",
            "Opposition, score, conditions, game state",
            "Team structures",
            "The shape you saw, in and out of possession",
            "In-possession behaviour",
            "What your team did with the ball",
            "Build-up",
            "How you got out from the back",
            "Progression",
            "How the ball moved up the pitch",
            "Chance creation",
            "How the chances came about",
            "Final-third behaviour",
            "Movement, crossing, shots and decisions near goal",
            "Out-of-possession structures",
            "Your shape without the ball",
            "Pressing",
            "Triggers, where it started, who jumped",
            "Defensive block",
            "Depth, compactness, who was exposed",
            "Transitions",
            "The moments after winning and losing the ball",
            "Set pieces",
            "Corners, free kicks, throw-ins, for and against",
            "Individual performances",
            "What individual players did, in your own words",
            "Patterns",
            "What repeated, and when",
            "Weaknesses",
            "What the opponent exposed in you",
            "Opportunities",
            "What you could exploit next time",
            "Recommendations",
            "What to do next, in your own words",
            "The app records no opposition, score, conditions or game state. Write those yourself.",
            "%1$d event logged, minute %2$d to %3$d.",
            "%1$d events logged, minute %2$d to %3$d.",
            "Us %1$d, opponent %2$d. 1st half %3$d, 2nd half %4$d.",
            "No events logged yet.",
            "The log has no formation or shape input.",
            "The log has no input for your shape without the ball.",
            "The log has no corner, free-kick or throw-in event types.",
            "Not recorded. Write what you saw below.",
            "Our logged Key passes, Line breaks and Crosses. No pass sequences or possession data exist, so this is a pointer.",
            "Key passes",
            "Line breaks",
            "Crosses",
            "Our logged Line breaks and Turnovers by pitch third. No pass sequences exist, so this is not a build-up analysis.",
            "Line breaks, defensive third",
            "Line breaks, middle third",
            "Turnovers, defensive third",
            "Our logged Line breaks and Key passes by pitch third.",
            "Line breaks by third (defensive, middle, attacking): %1$d, %2$d, %3$d.",
            "Key passes by third: %1$d, %2$d, %3$d.",
            "A count of zero means none logged, not that none happened.",
            "Our logged Shots, Chances, Goals and Key passes. Shot quality is not recorded, so equal counts do not mean an equal contest.",
            "Shots",
            "Chances",
            "Goals",
            "Key passes: %1$d. Opponent shots, chances and goals: %2$d.",
            "Our logged events in the attacking third, by type.",
            "No events of ours logged in the attacking third.",
            "In the attacking third: %1$s",
            "Our logged Press won events by pitch third. Triggers and pressing shape are not recorded.",
            "Press won by third (defensive, middle, attacking): %1$d, %2$d, %3$d.",
            "Our logged Tackles and Recoveries, and the opponent's logged Shots, Chances, Goals and Crosses. Depth and compactness are not recorded.",
            "Our tackles",
            "Our recoveries",
            "Opponent crosses",
            "Opponent shots, chances and goals: %1$d.",
            "Our logged Turnovers and Recoveries, and opponent shots, chances or goals in the same or next minute after a turnover of ours. Minutes only, not seconds: a pointer to check on video.",
            "Our turnovers %1$d, our recoveries %2$d.",
            "%1$d of %2$d of our turnovers were followed by an opponent shot, chance or goal in the same or next minute.",
            "Logged events by the player number you typed. This is a count of what you logged, not a performance rating.",
            "No player numbers were entered on the logged events.",
            "#%1$s: %2$d logged event by us",
            "#%1$s: %2$d logged events by us",
            "%1$d more number not shown.",
            "%1$d more numbers not shown.",
            "The notes below come from the log and are hypotheses to check on video. What repeated is your call.",
            "Only you can say what the opponent exposed. The log cannot show it.",
            "Only you can say what to exploit next time.",
            "Training actions come from Match Review. This note is your own.",
            "Nothing in the log maps to this area.",
            "What happened",
            "In your words, what happened in this match",
            "Why it happened",
            "Your explanation, and a rival explanation",
            "What pattern exists",
            "What repeated, and when",
            "What it means tactically",
            "What this says about your plan or the opponent's",
            "What to investigate next",
            "What you will watch back or test next",
            "Counts of what you logged, not the whole match.",
            "%1$d event logged. Us %2$d, opponent %3$d.",
            "%1$d events logged. Us %2$d, opponent %3$d.",
            "Most logged: %1$s.",
            "The log cannot show why. A cause is your hypothesis: write it, then test it against a rival explanation in Match Review.",
            "These are pointers from the log to check on video, not findings.",
            "What it means tactically is your judgement. The app does not infer it.",
            "Not recorded in the app, so only your notes can cover: %1$s.",
            "Take the question into Match Review to turn it into a training action with a rival explanation and a way to be wrong.",
    };

    static final String[] DE = {
            "Protokollierte Belege",
            "Nicht erfasst",
            "Nur dein Urteil",
            "Spielkontext",
            "Gegner, Spielstand, Bedingungen, Spielphase",
            "Teamstrukturen",
            "Die Formation, die du gesehen hast, mit und ohne Ball",
            "Verhalten in Ballbesitz",
            "Was dein Team mit dem Ball gemacht hat",
            "Spielaufbau",
            "Wie ihr von hinten herausgekommen seid",
            "Raumgewinn",
            "Wie der Ball nach vorne gekommen ist",
            "Chancenerarbeitung",
            "Wie die Chancen entstanden sind",
            "Verhalten im Angriffsdrittel",
            "Laufwege, Flanken, Abschlüsse und Entscheidungen vor dem Tor",
            "Strukturen ohne Ball",
            "Eure Formation ohne Ball",
            "Pressingverhalten",
            "Auslöser, wo es begann, wer herausgerückt ist",
            "Defensivblock",
            "Tiefe, Kompaktheit, wer ungeschützt war",
            "Umschaltmomente",
            "Die Momente nach Ballgewinn und Ballverlust",
            "Standardsituationen",
            "Ecken, Freistöße, Einwürfe, für und gegen euch",
            "Einzelleistungen",
            "Was einzelne Spieler gemacht haben, in deinen eigenen Worten",
            "Muster",
            "Was sich wiederholt hat, und wann",
            "Schwachstellen",
            "Was der Gegner bei euch offengelegt hat",
            "Chancen für euch",
            "Was du beim nächsten Mal ausnutzen könntest",
            "Empfehlungen",
            "Was als Nächstes zu tun ist, in deinen eigenen Worten",
            "Die App erfasst weder Gegner noch Spielstand, Bedingungen oder Spielphase. Schreib das selbst auf.",
            "%1$d Ereignis protokolliert, Minute %2$d bis %3$d.",
            "%1$d Ereignisse protokolliert, Minute %2$d bis %3$d.",
            "Wir %1$d, Gegner %2$d. 1. Halbzeit %3$d, 2. Halbzeit %4$d.",
            "Noch keine Ereignisse protokolliert.",
            "Das Protokoll hat keine Eingabe für Formation oder Grundordnung.",
            "Das Protokoll hat keine Eingabe für eure Formation ohne Ball.",
            "Das Protokoll hat keine Ereignistypen für Ecken, Freistöße oder Einwürfe.",
            "Nicht erfasst. Schreib unten auf, was du gesehen hast.",
            "Unsere protokollierten Schlüsselpässe, Linienbrüche und Flanken. Es gibt keine Passfolgen oder Ballbesitzdaten, das ist also nur ein Hinweis.",
            "Schlüsselpässe",
            "Linienbrüche",
            "Flanken",
            "Unsere protokollierten Linienbrüche und Ballverluste nach Spielfelddrittel. Es gibt keine Passfolgen, das ist also keine Spielaufbau-Analyse.",
            "Linienbrüche, defensives Drittel",
            "Linienbrüche, mittleres Drittel",
            "Ballverluste, defensives Drittel",
            "Unsere protokollierten Linienbrüche und Schlüsselpässe nach Spielfelddrittel.",
            "Linienbrüche nach Drittel (defensiv, Mitte, Angriff): %1$d, %2$d, %3$d.",
            "Schlüsselpässe nach Drittel: %1$d, %2$d, %3$d.",
            "Eine Zahl von null heißt: nichts protokolliert, nicht: nichts passiert.",
            "Unsere protokollierten Abschlüsse, Chancen, Tore und Schlüsselpässe. Die Abschlussqualität wird nicht erfasst, gleiche Zahlen heißen also kein ausgeglichenes Spiel.",
            "Abschlüsse",
            "Chancen",
            "Tore",
            "Schlüsselpässe: %1$d. Abschlüsse, Chancen und Tore des Gegners: %2$d.",
            "Unsere protokollierten Ereignisse im Angriffsdrittel, nach Typ.",
            "Keine Ereignisse von uns im Angriffsdrittel protokolliert.",
            "Im Angriffsdrittel: %1$s",
            "Unsere protokollierten Pressing-Ballgewinne nach Spielfelddrittel. Auslöser und Pressingformation werden nicht erfasst.",
            "Pressing-Ballgewinne nach Drittel (defensiv, Mitte, Angriff): %1$d, %2$d, %3$d.",
            "Unsere protokollierten Zweikämpfe und Balleroberungen sowie die protokollierten Abschlüsse, Chancen, Tore und Flanken des Gegners. Tiefe und Kompaktheit werden nicht erfasst.",
            "Unsere Zweikämpfe",
            "Unsere Balleroberungen",
            "Flanken des Gegners",
            "Abschlüsse, Chancen und Tore des Gegners: %1$d.",
            "Unsere protokollierten Ballverluste und Balleroberungen sowie Abschlüsse, Chancen oder Tore des Gegners in derselben oder der nächsten Minute nach einem Ballverlust von uns. Nur Minuten, keine Sekunden: ein Hinweis, den du im Video prüfen solltest.",
            "Unsere Ballverluste %1$d, unsere Balleroberungen %2$d.",
            "Auf %1$d von %2$d Ballverlusten von uns folgte in derselben oder der nächsten Minute ein Abschluss, eine Chance oder ein Tor des Gegners.",
            "Protokollierte Ereignisse nach der Spielernummer, die du eingegeben hast. Das ist eine Zählung deiner Einträge, keine Leistungsbewertung.",
            "Bei den protokollierten Ereignissen wurden keine Spielernummern eingetragen.",
            "#%1$s: %2$d protokolliertes Ereignis von uns",
            "#%1$s: %2$d protokollierte Ereignisse von uns",
            "%1$d weitere Nummer wird nicht gezeigt.",
            "%1$d weitere Nummern werden nicht gezeigt.",
            "Die Hinweise unten kommen aus dem Protokoll und sind Hypothesen, die du im Video prüfen solltest. Was sich wiederholt hat, entscheidest du.",
            "Nur du kannst sagen, was der Gegner offengelegt hat. Das Protokoll kann das nicht zeigen.",
            "Nur du kannst sagen, was du beim nächsten Mal ausnutzen kannst.",
            "Trainingsmaßnahmen kommen aus der Spielnachbesprechung. Diese Notiz ist deine eigene.",
            "Nichts im Protokoll passt zu diesem Bereich.",
            "Was passiert ist",
            "In deinen Worten: Was in diesem Spiel passiert ist",
            "Warum es passiert ist",
            "Deine Erklärung, und eine Gegenerklärung",
            "Welches Muster es gibt",
            "Was sich wiederholt hat, und wann",
            "Was es taktisch bedeutet",
            "Was das über deinen Plan oder den des Gegners sagt",
            "Was du als Nächstes untersuchen solltest",
            "Was du dir noch einmal ansehen oder als Nächstes testen wirst",
            "Zählungen deiner Einträge, nicht das ganze Spiel.",
            "%1$d Ereignis protokolliert. Wir %2$d, Gegner %3$d.",
            "%1$d Ereignisse protokolliert. Wir %2$d, Gegner %3$d.",
            "Am häufigsten protokolliert: %1$s.",
            "Das Protokoll kann das Warum nicht zeigen. Eine Ursache ist deine Hypothese: Schreib sie auf und prüfe sie dann in der Spielnachbesprechung gegen eine Gegenerklärung.",
            "Das sind Hinweise aus dem Protokoll, die du im Video prüfen solltest, keine Befunde.",
            "Was es taktisch bedeutet, ist dein Urteil. Die App leitet das nicht ab.",
            "In der App nicht erfasst, nur deine Notizen können das abdecken: %1$s.",
            "Nimm die Frage mit in die Spielnachbesprechung und mach daraus eine Trainingsmaßnahme mit Gegenerklärung und einer Möglichkeit, falsch zu liegen.",
    };

    static final int[] RES = {
            R.string.maa_state_logged,
            R.string.maa_state_not_recorded,
            R.string.maa_state_judgement,
            R.string.maa_context_label,
            R.string.maa_context_hint,
            R.string.maa_structures_label,
            R.string.maa_structures_hint,
            R.string.maa_inpossession_label,
            R.string.maa_inpossession_hint,
            R.string.maa_buildup_label,
            R.string.maa_buildup_hint,
            R.string.maa_progression_label,
            R.string.maa_progression_hint,
            R.string.maa_chances_label,
            R.string.maa_chances_hint,
            R.string.maa_finalthird_label,
            R.string.maa_finalthird_hint,
            R.string.maa_outofpossession_label,
            R.string.maa_outofpossession_hint,
            R.string.maa_pressing_label,
            R.string.maa_pressing_hint,
            R.string.maa_block_label,
            R.string.maa_block_hint,
            R.string.maa_transitions_label,
            R.string.maa_transitions_hint,
            R.string.maa_setpieces_label,
            R.string.maa_setpieces_hint,
            R.string.maa_individual_label,
            R.string.maa_individual_hint,
            R.string.maa_patterns_label,
            R.string.maa_patterns_hint,
            R.string.maa_weaknesses_label,
            R.string.maa_weaknesses_hint,
            R.string.maa_opportunities_label,
            R.string.maa_opportunities_hint,
            R.string.maa_recommendations_label,
            R.string.maa_recommendations_hint,
            R.string.maa_context_mapping,
            R.plurals.maa_context_events,
            R.plurals.maa_context_events,
            R.string.maa_context_split,
            R.string.maa_no_events,
            R.string.maa_structures_not,
            R.string.maa_outofpossession_not,
            R.string.maa_setpieces_not,
            R.string.maa_not_recorded_line,
            R.string.maa_inpossession_mapping,
            R.string.maa_key_passes,
            R.string.maa_line_breaks,
            R.string.maa_crosses,
            R.string.maa_buildup_mapping,
            R.string.maa_line_breaks_defensive,
            R.string.maa_line_breaks_middle,
            R.string.maa_turnovers_defensive,
            R.string.maa_progression_mapping,
            R.string.maa_progression_line_breaks,
            R.string.maa_progression_key_passes,
            R.string.maa_zero_means,
            R.string.maa_chances_mapping,
            R.string.maa_shots,
            R.string.maa_chances_count,
            R.string.maa_goals,
            R.string.maa_chances_extra,
            R.string.maa_finalthird_mapping,
            R.string.maa_finalthird_none,
            R.string.maa_finalthird_line,
            R.string.maa_pressing_mapping,
            R.string.maa_pressing_line,
            R.string.maa_block_mapping,
            R.string.maa_our_tackles,
            R.string.maa_our_recoveries,
            R.string.maa_opponent_crosses,
            R.string.maa_block_extra,
            R.string.maa_transitions_mapping,
            R.string.maa_transitions_counts,
            R.string.maa_transitions_followed,
            R.string.maa_individual_mapping,
            R.string.maa_individual_no_numbers,
            R.plurals.maa_player_events,
            R.plurals.maa_player_events,
            R.plurals.maa_more_numbers,
            R.plurals.maa_more_numbers,
            R.string.maa_patterns_mapping,
            R.string.maa_weaknesses_line,
            R.string.maa_opportunities_line,
            R.string.maa_recommendations_line,
            R.string.maa_nothing_maps,
            R.string.maa_q_happened_label,
            R.string.maa_q_happened_hint,
            R.string.maa_q_why_label,
            R.string.maa_q_why_hint,
            R.string.maa_q_pattern_label,
            R.string.maa_q_pattern_hint,
            R.string.maa_q_tactical_label,
            R.string.maa_q_tactical_hint,
            R.string.maa_q_next_label,
            R.string.maa_q_next_hint,
            R.string.maa_q_happened_mapping,
            R.plurals.maa_q_events,
            R.plurals.maa_q_events,
            R.string.maa_q_most_logged,
            R.string.maa_q_why_mapping,
            R.string.maa_q_pattern_mapping,
            R.string.maa_q_tactical_mapping,
            R.string.maa_q_next_missing,
            R.string.maa_q_next_mapping,
    };

    private MatchAnalysisAreasCopy() { }

    static String copy(boolean german, int index) {
        return german ? DE[index] : EN[index];
    }

    static String fmt(boolean german, int index, Object... args) {
        return String.format(Locale.ROOT, copy(german, index), args);
    }
}
