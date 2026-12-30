package com.pitchcraft.coach;

import java.util.Locale;

/**
 * MatchLabReport copy, EN/DE (26 Dec 2026): the lab report headings,
 * counts, clip lines, guided/answer/self-mark and set-piece routine
 * lines, recorded-practice section and closing, plus its embeds —
 * MatchClipStore.line, PracticalPortfolio.labLine/dateText and the
 * ClipGuided guided prompts and challenges. Pure logic has no
 * Context, so the german-flag overloads resolve from these tables
 * (the AnalysisConfidence pattern); the same copy lives in
 * strings_match_lab_report.xml (values / values-en / values-de) for
 * resource consumers, and MatchLabReportGermanStringsTest asserts
 * table == resources per index and EN exact, so the two cannot
 * drift. EN mirrors the former literals exactly, templates
 * reproducing the former concatenation. CHECKED_PERSONAL_USE
 * German, du-form. Stored values (phase ids, event ids, routine
 * delivery/target/logic/verdict, clip labels, guided answers, lab
 * kinds/titles/details, challenge ids) are never localised; only
 * display copy is. Three entries are identical in EN and DE by
 * language, not by omission: the "Clips" and "Quiz: " loanwords and
 * the punctuation-only routine-reason template.
 */
final class MatchLabReportCopy {

    static final int C_TITLE = 0;
    static final int C_LIVE_DATA = 1;
    static final int C_LIVE_EMPTY = 2;
    static final int C_LIVE_COUNTS = 3;
    static final int C_CLIPS = 4;
    static final int C_CLIPS_EMPTY = 5;
    static final int C_CLIP_EVENT = 6;
    static final int C_CLIP_IN = 7;
    static final int C_CLIP_OUT = 8;
    static final int C_GUIDED = 9;
    static final int C_ANSWER = 10;
    static final int C_SELF_MARK = 11;
    static final int C_ROUTINE = 12;
    static final int C_ROUTINE_TARGET = 13;
    static final int C_ROUTINE_LOGIC = 14;
    static final int C_ROUTINE_VERDICT = 15;
    static final int C_ROUTINE_REASON = 16;
    static final int C_PRACTICE = 17;
    static final int C_PRACTICE_EMPTY = 18;
    static final int C_CLOSING = 19;
    static final int C_CLIP_START = 20;
    static final int C_CLIP_UNTITLED = 21;
    static final int C_KIND_DRILL = 22;
    static final int C_KIND_QUIZ = 23;
    static final int C_KIND_DECISION = 24;
    static final int C_KIND_ASSESSED = 25;
    static final int C_KIND_SELF_MARK = 26;
    static final int C_DATE_NOT_RECORDED = 27;
    static final int C_PROMPT_STRUCTURES_TITLE = 28;
    static final int C_PROMPT_STRUCTURES = 29;
    static final int C_PROMPT_OBJECTIVES_TITLE = 30;
    static final int C_PROMPT_OBJECTIVES = 31;
    static final int C_PROMPT_SPACE_TITLE = 32;
    static final int C_PROMPT_SPACE = 33;
    static final int C_PROMPT_KEY_TITLE = 34;
    static final int C_PROMPT_KEY = 35;
    static final int C_PROMPT_OPPONENT_TITLE = 36;
    static final int C_PROMPT_OPPONENT = 37;
    static final int C_PROMPT_SOLUTIONS_TITLE = 38;
    static final int C_PROMPT_SOLUTIONS = 39;
    static final int C_CH1_TITLE = 40;
    static final int C_CH1_SITUATION = 41;
    static final int C_CH1_EVAL1 = 42;
    static final int C_CH1_EVAL2 = 43;
    static final int C_CH1_EVAL3 = 44;
    static final int C_CH1_EVAL4 = 45;
    static final int C_CH2_TITLE = 46;
    static final int C_CH2_SITUATION = 47;
    static final int C_CH2_EVAL1 = 48;
    static final int C_CH2_EVAL2 = 49;
    static final int C_CH2_EVAL3 = 50;
    static final int C_CH2_EVAL4 = 51;
    static final int C_CH3_TITLE = 52;
    static final int C_CH3_SITUATION = 53;
    static final int C_CH3_EVAL1 = 54;
    static final int C_CH3_EVAL2 = 55;
    static final int C_CH3_EVAL3 = 56;
    static final int C_CH3_EVAL4 = 57;

    static final String[] EN = {
            "Match lab report",
            "Live data",
            "No events are logged yet, so there is nothing to read.",
            "%1$d events · %2$d ours · %3$d theirs.",
            "Clips",
            "No clips recorded.",
            " · event %1$s",
            " · in %1$ds",
            ", out %1$ds",
            "  Guided — %1$s",
            "  Answer — %1$s",
            "  Self-mark — %1$d of 4 evaluate lines seen.",
            "  Set-piece routine — delivery: %1$s",
            ", target: %1$s",
            ", logic: %1$s",
            "  Routine verdict — %1$s",
            ": %1$s",
            "Recorded practice",
            "Nothing recorded yet. Practice from a clip is recorded in the portfolio only when you finish it.",
            "These are questions the log raises and work you recorded, not findings. The app does not infer causes or grade the performance.",
            "Start of the clip",
            "Untitled clip",
            "Drill: ",
            "Quiz: ",
            "Decision: ",
            "Assessed: ",
            "Self-mark: ",
            "date not recorded",
            "Structures",
            "Which shape are you in? What does each unit do when the ball moves?",
            "Objectives",
            "What are you trying to do in possession? How do you progress — through, around, or over?",
            "Space & time",
            "Where is the space? Who creates it, and who uses it first?",
            "Key moments",
            "Which moment decided this passage — a duel, a run, a decision? What changed after it?",
            "Opponent intention",
            "What is the opponent trying to do? What would you do to stop it?",
            "Solutions",
            "What are your options from here? Which one do you take, and why?",
            "The bypassed press",
            "Their press is beaten in one pass. What did the passer see that the pressers did not?",
            "Name the trigger — what invited the press.",
            "Name the passing lane the press left open.",
            "Name who received and what they did first.",
            "Name what the press should have done instead.",
            "Low block, no space",
            "Eleven behind the ball and no room between the lines. How do you open it?",
            "Name the space that is still open — wide, deep, or behind.",
            "Name the runner who can attack it.",
            "Name the pass that finds them.",
            "Name the risk if the pass fails.",
            "The counter-attack trade",
            "You win the ball high and the game opens up. When do you go, and when do you keep it?",
            "Name how many opponents are behind the ball.",
            "Name the first pass after the win — forward or safe.",
            "Name the runner the defence cannot track.",
            "Name what you do if the counter dies.",
    };

    static final String[] DE = {
            "Spiel-Laborbericht",
            "Live-Daten",
            "Noch sind keine Ereignisse erfasst, daher gibt es nichts zu lesen.",
            "%1$d Ereignisse · %2$d unsere · %3$d ihre.",
            "Clips",
            "Keine Clips aufgezeichnet.",
            " · Ereignis %1$s",
            " · Einstieg %1$ds",
            ", Ausstieg %1$ds",
            "  Geführt — %1$s",
            "  Antwort — %1$s",
            "  Selbstbewertung — %1$d von 4 Bewertungszeilen gesehen.",
            "  Standardsituation-Routine — Ausführung: %1$s",
            ", Ziel: %1$s",
            ", Logik: %1$s",
            "  Routine-Urteil — %1$s",
            ": %1$s",
            "Aufgezeichnete Praxis",
            "Noch nichts aufgezeichnet. Praxis aus einem Clip wird erst im Portfolio aufgezeichnet, wenn du sie abschließt.",
            "Das sind Fragen, die das Protokoll aufwirft, und Arbeit, die du aufgezeichnet hast, keine Befunde. Die App leitet keine Ursachen ab und bewertet die Leistung nicht.",
            "Anfang des Clips",
            "Clip ohne Titel",
            "Übung: ",
            "Quiz: ",
            "Entscheidung: ",
            "Bewertet: ",
            "Selbstbewertung: ",
            "Datum nicht erfasst",
            "Strukturen",
            "In welcher Form stehst du? Was tut jede Einheit, wenn sich der Ball bewegt?",
            "Ziele",
            "Was versuchst du in Ballbesitz? Wie kommst du voran — durch, um oder über?",
            "Raum & Zeit",
            "Wo ist der Raum? Wer schafft ihn, und wer nutzt ihn zuerst?",
            "Schlüsselmomente",
            "Welcher Moment entschied diese Passage — ein Zweikampf, ein Lauf, eine Entscheidung? Was änderte sich danach?",
            "Gegnerabsicht",
            "Was versucht der Gegner zu tun? Was würdest du tun, um es zu stoppen?",
            "Lösungen",
            "Welche Optionen hast du von hier? Welche nimmst du, und warum?",
            "Das überspielte Pressing",
            "Ihr Pressing wird mit einem Pass geschlagen. Was sah der Passgeber, das die Pressenden nicht sahen?",
            "Nenne den Auslöser — was lud zum Pressing ein.",
            "Nenne die Passlinie, die das Pressing offen ließ.",
            "Nenne, wer annahm und was er zuerst tat.",
            "Nenne, was das Pressing stattdessen hätte tun sollen.",
            "Tiefer Block, kein Raum",
            "Elf hinter dem Ball und kein Raum zwischen den Linien. Wie öffnest du ihn?",
            "Nenne den Raum, der noch offen ist — breit, tief oder dahinter.",
            "Nenne den Läufer, der ihn angreifen kann.",
            "Nenne den Pass, der ihn findet.",
            "Nenne das Risiko, wenn der Pass misslingt.",
            "Der Konter-Handel",
            "Du gewinnst den Ball hoch und das Spiel öffnet sich. Wann gehst du, und wann behältst du ihn?",
            "Nenne, wie viele Gegner hinter dem Ball sind.",
            "Nenne den ersten Pass nach dem Gewinn — vorwärts oder sicher.",
            "Nenne den Läufer, den die Abwehr nicht verfolgen kann.",
            "Nenne, was du tust, wenn der Konter stirbt.",
    };

    static final int[] RES = {
            R.string.mlr_title,
            R.string.mlr_live_data,
            R.string.mlr_live_empty,
            R.plurals.mlr_live_counts,
            R.string.mlr_clips,
            R.string.mlr_clips_empty,
            R.string.mlr_clip_event,
            R.string.mlr_clip_in,
            R.string.mlr_clip_out,
            R.string.mlr_guided,
            R.string.mlr_answer,
            R.string.mlr_self_mark,
            R.string.mlr_routine,
            R.string.mlr_routine_target,
            R.string.mlr_routine_logic,
            R.string.mlr_routine_verdict,
            R.string.mlr_routine_reason,
            R.string.mlr_practice,
            R.string.mlr_practice_empty,
            R.string.mlr_closing,
            R.string.mlr_clip_start,
            R.string.mlr_clip_untitled,
            R.string.mlr_kind_drill,
            R.string.mlr_kind_quiz,
            R.string.mlr_kind_decision,
            R.string.mlr_kind_assessed,
            R.string.mlr_kind_self_mark,
            R.string.mlr_date_not_recorded,
            R.string.mlr_prompt_structures_title,
            R.string.mlr_prompt_structures,
            R.string.mlr_prompt_objectives_title,
            R.string.mlr_prompt_objectives,
            R.string.mlr_prompt_space_title,
            R.string.mlr_prompt_space,
            R.string.mlr_prompt_key_title,
            R.string.mlr_prompt_key,
            R.string.mlr_prompt_opponent_title,
            R.string.mlr_prompt_opponent,
            R.string.mlr_prompt_solutions_title,
            R.string.mlr_prompt_solutions,
            R.string.mlr_ch1_title,
            R.string.mlr_ch1_situation,
            R.string.mlr_ch1_eval1,
            R.string.mlr_ch1_eval2,
            R.string.mlr_ch1_eval3,
            R.string.mlr_ch1_eval4,
            R.string.mlr_ch2_title,
            R.string.mlr_ch2_situation,
            R.string.mlr_ch2_eval1,
            R.string.mlr_ch2_eval2,
            R.string.mlr_ch2_eval3,
            R.string.mlr_ch2_eval4,
            R.string.mlr_ch3_title,
            R.string.mlr_ch3_situation,
            R.string.mlr_ch3_eval1,
            R.string.mlr_ch3_eval2,
            R.string.mlr_ch3_eval3,
            R.string.mlr_ch3_eval4,
    };

    private MatchLabReportCopy() { }

    static String copy(boolean german, int index) {
        return german ? DE[index] : EN[index];
    }

    static String fmt(boolean german, int index, Object... args) {
        return String.format(Locale.ROOT, copy(german, index), args);
    }

    /** Resource form of a copy entry, for Context-holding callers. */
    static String copy(android.content.Context context, int index, Object... args) {
        return CopyResources.get(context, RES[index], args);
    }
}
