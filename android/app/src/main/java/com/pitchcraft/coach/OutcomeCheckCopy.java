package com.pitchcraft.coach;

import java.util.Locale;

/**
 * OutcomeCheck copy, EN/DE (26 Dec 2026), split out so the model stays
 * small. Pure logic has no Context, so the german-flag overloads in
 * OutcomeCheck resolve from these tables (the AnalysisConfidence
 * pattern); the same copy lives in strings_outcome_check.xml
 * (values / values-en / values-de) for resource consumers, and
 * OutcomeCheckGermanStringsTest asserts table == resources per index,
 * EN exact, DE != EN, so the two cannot drift. EN mirrors the former
 * literals exactly. CHECKED_PERSONAL_USE German, du-form. Stored
 * values (metric/status names, team names, the canonical EN judge
 * note, thresholds) are never localised; only display copy is, and
 * the stored note is mapped to German at display time only.
 */
final class OutcomeCheckCopy {

    static final int C_METRIC_FINAL_THIRD_WINS = 0;
    static final int C_METRIC_PRESSING_TRIGGERS = 1;
    static final int C_METRIC_PROGRESSIVE_PASSES = 2;
    static final int C_METRIC_TEAM_XG = 3;
    static final int C_METRIC_SHOTS = 4;
    static final int C_METRIC_GOALS = 5;
    static final int C_METRIC_TEAM_XT = 6;
    static final int C_DEF_FINAL_THIRD_WINS = 7;
    static final int C_DEF_PRESSING_TRIGGERS = 8;
    static final int C_DEF_PROGRESSIVE_PASSES = 9;
    static final int C_DEF_TEAM_XG = 10;
    static final int C_DEF_SHOTS = 11;
    static final int C_DEF_GOALS = 12;
    static final int C_DEF_TEAM_XT = 13;
    static final int C_METRIC_LOWER_FINAL_THIRD_WINS = 14;
    static final int C_METRIC_LOWER_PRESSING_TRIGGERS = 15;
    static final int C_METRIC_LOWER_PROGRESSIVE_PASSES = 16;
    static final int C_METRIC_LOWER_TEAM_XG = 17;
    static final int C_METRIC_LOWER_SHOTS = 18;
    static final int C_METRIC_LOWER_GOALS = 19;
    static final int C_METRIC_LOWER_TEAM_XT = 20;
    static final int C_AT_LEAST = 21;
    static final int C_AT_MOST = 22;
    static final int C_LINE_HEAD = 23;
    static final int C_LINE_PENDING = 24;
    static final int C_LINE_CONFIRMED = 25;
    static final int C_LINE_REFUTED = 26;
    static final int C_LINE_UNCHECKABLE = 27;
    static final int C_NOTE_XT_UNFITTED = 28;
    static final int C_NOTE_UNCOMPUTABLE = 29;
    static final int C_FOLD_TITLE = 30;
    static final int C_FOLD_SUB = 31;
    static final int C_FOLD_INTRO = 32;
    static final int C_NONE_RECORDED = 33;
    static final int C_CHECK_NOW = 34;
    static final int C_TOAST_NONE_CHECKED = 35;
    static final int C_TOAST_ONE_CHECKED = 36;
    static final int C_TOAST_MANY_CHECKED = 37;
    static final int C_RECORD_LABEL = 38;
    static final int C_TITLE_HINT = 39;
    static final int C_TEAM_FRANCE = 40;
    static final int C_TEAM_CROATIA = 41;
    static final int C_AT_LEAST_CHIP = 42;
    static final int C_AT_MOST_CHIP = 43;
    static final int C_TARGET_HINT = 44;
    static final int C_SAVE_TEST = 45;
    static final int C_TOAST_NEED_NUMBER = 46;
    static final int C_TOAST_SAVE_FAILED = 47;
    static final int C_TOAST_SAVED = 48;

    static final String[] EN = {
            "Final-third ball wins",
            "Pressing triggers",
            "Progressive passes",
            "Team xG",
            "Shots",
            "Goals",
            "Team xT",
            "Ball Recovery + Interception, x ≥ 80",
            "Presses that met the ball within 3s and 10 yards",
            "Passes gaining ≥ 10 yards toward goal",
            "StatsBomb xG, summed over the team's shots",
            "Shots by the team",
            "Goals by the team",
            "Expected Threat created — needs a fittable xT grid",
            "final-third ball wins",
            "pressing triggers",
            "progressive passes",
            "team xg",
            "shots",
            "goals",
            "team xt",
            "at least",
            "at most",
            "“%1$s” — %2$s, %3$s %4$s %5$s. ",
            "Not tested yet — import the next match, then check.",
            "Confirmed: %1$s happened.",
            "Did not happen: %1$s.",
            "Could not be checked. %1$s",
            "xT could not be fitted on the imported pool — too few located actions / xG shots pooled across matches. Import more StatsBomb matches first.",
            "The metric could not be computed from this match.",
            "Tested next time",
            "Did the plan work? The next match decides.",
            "A prediction with a number, checked against the next imported match — never against this one. Import a full StatsBomb match, then check.",
            "No test recorded yet.",
            "Check now",
            "No test could be checked yet — import the next match first.",
            "%1$d test checked.",
            "%1$d tests checked.",
            "Record a test for the next match:",
            "What will happen? e.g. We win the ball high",
            "France",
            "Croatia",
            "At least",
            "At most",
            "How many / how much? e.g. 10",
            "Save test",
            "Give the test a number — how many, or how much.",
            "That test could not be saved — give it a title, a team and a number.",
            "Test saved — it will be checked against the next imported match.",
    };

    static final String[] DE = {
            "Ballgewinne im letzten Drittel",
            "Pressing-Auslöser",
            "Progressive Pässe",
            "Team-xG",
            "Schüsse",
            "Tore",
            "Team-xT",
            "Balleroberung + abgefangener Pass, x ≥ 80",
            "Pressingaktionen, die den Ball innerhalb von 3 s und 10 Yards erreichten",
            "Pässe mit mindestens 10 Yards Raumgewinn Richtung Tor",
            "StatsBomb-xG, summiert über die Schüsse des Teams",
            "Schüsse des Teams",
            "Tore des Teams",
            "Erzeugte Expected Threat — braucht ein anpassbares xT-Raster",
            "Ballgewinne im letzten Drittel",
            "Pressing-Auslöser",
            "progressive Pässe",
            "Team-xG",
            "Schüsse",
            "Tore",
            "Team-xT",
            "mindestens",
            "höchstens",
            "„%1$s“ — %2$s, %3$s %4$s %5$s. ",
            "Noch nicht getestet — importiere das nächste Spiel und prüfe dann.",
            "Bestätigt: %1$s eingetreten.",
            "Nicht eingetreten: %1$s.",
            "Konnte nicht geprüft werden. %1$s",
            "xT konnte am importierten Pool nicht angepasst werden — zu wenige verortete Aktionen / xG-Schüsse über alle Spiele. Importiere zuerst mehr StatsBomb-Spiele.",
            "Die Kennzahl konnte aus diesem Spiel nicht berechnet werden.",
            "Nächstes Mal getestet",
            "Hat der Plan funktioniert? Das nächste Spiel entscheidet.",
            "Eine Vorhersage mit einer Zahl, geprüft am nächsten importierten Spiel — nie an diesem. Importiere ein vollständiges StatsBomb-Spiel und prüfe dann.",
            "Noch kein Test erfasst.",
            "Jetzt prüfen",
            "Noch konnte kein Test geprüft werden — importiere zuerst das nächste Spiel.",
            "%1$d Test geprüft.",
            "%1$d Tests geprüft.",
            "Erfasse einen Test für das nächste Spiel:",
            "Was wird geschehen? z. B. Wir gewinnen den Ball hoch",
            "Frankreich",
            "Kroatien",
            "Mindestens",
            "Höchstens",
            "Wie viele / wie viel? z. B. 10",
            "Test speichern",
            "Gib dem Test eine Zahl — wie viele oder wie viel.",
            "Dieser Test konnte nicht gespeichert werden — gib ihm einen Titel, ein Team und eine Zahl.",
            "Test gespeichert — er wird am nächsten importierten Spiel geprüft.",
    };

    static final int[] RES = {
            R.string.oc_metric_final_third_wins,
            R.string.oc_metric_pressing_triggers,
            R.string.oc_metric_progressive_passes,
            R.string.oc_metric_team_xg,
            R.string.oc_metric_shots,
            R.string.oc_metric_goals,
            R.string.oc_metric_team_xt,
            R.string.oc_def_final_third_wins,
            R.string.oc_def_pressing_triggers,
            R.string.oc_def_progressive_passes,
            R.string.oc_def_team_xg,
            R.string.oc_def_shots,
            R.string.oc_def_goals,
            R.string.oc_def_team_xt,
            R.string.oc_metric_lower_final_third_wins,
            R.string.oc_metric_lower_pressing_triggers,
            R.string.oc_metric_lower_progressive_passes,
            R.string.oc_metric_lower_team_xg,
            R.string.oc_metric_lower_shots,
            R.string.oc_metric_lower_goals,
            R.string.oc_metric_lower_team_xt,
            R.string.oc_at_least,
            R.string.oc_at_most,
            R.string.oc_line_head,
            R.string.oc_line_pending,
            R.string.oc_line_confirmed,
            R.string.oc_line_refuted,
            R.string.oc_line_uncheckable,
            R.string.oc_note_xt_unfitted,
            R.string.oc_note_uncomputable,
            R.string.oc_fold_title,
            R.string.oc_fold_sub,
            R.string.oc_fold_intro,
            R.string.oc_none_recorded,
            R.string.oc_check_now,
            R.string.oc_toast_none_checked,
            R.plurals.oc_toast_checked,
            R.plurals.oc_toast_checked,
            R.string.oc_record_label,
            R.string.oc_title_hint,
            R.string.oc_team_france,
            R.string.oc_team_croatia,
            R.string.oc_at_least_chip,
            R.string.oc_at_most_chip,
            R.string.oc_target_hint,
            R.string.oc_save_test,
            R.string.oc_toast_need_number,
            R.string.oc_toast_save_failed,
            R.string.oc_toast_saved,
    };

    private OutcomeCheckCopy() { }

    static String outcomeCopy(boolean german, int index) {
        return german ? DE[index] : EN[index];
    }

    static String outcomeFmt(boolean german, int index, Object... args) {
        return String.format(Locale.ROOT, outcomeCopy(german, index), args);
    }

    /** Resource form of a copy entry, for Context-holding callers. */
    static String outcomeCopy(android.content.Context context, int index, Object... args) {
        return CopyResources.get(context, RES[index], args);
    }
}
