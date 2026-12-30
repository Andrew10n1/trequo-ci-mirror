package com.pitchcraft.coach;

import java.util.Locale;

/**
 * MatchLab clips library + clip detail copy, EN/DE (27 Dec 2026):
 * the library card (count, search, minute bands, phase collection,
 * sort, per-clip rows, event markers, share) and the detail card
 * (evidence ledger, name/minute forms, saved view, logged-near
 * list, section titles, delete). The tags/guided/set-piece/practice
 * section bodies are separate surfaces and stay as they are. The
 * screen resolves this copy through the same german flag as the
 * desk (MatchLabDeskCopy); the same copy lives in
 * strings_match_lab_clips.xml (values / values-en / values-de) for
 * resource consumers, and MatchLabClipsGermanStringsTest asserts
 * table == resources per index, EN exact, DE != EN, so the two
 * cannot drift. EN mirrors the former literals exactly, templates
 * reproducing the former concatenation. CHECKED_PERSONAL_USE
 * German, du-form; football terms checked pair by pair (Ballbesitz,
 * Umschalten, Standard, Spielminute, Protokoll). Stored values
 * (phase ids, event types/teams/zones, clip labels, guided answers,
 * routine verdicts, counts, ordering) are never localised; only
 * display copy is. The ledger phase line shows the stored phase id
 * in English exactly as before and the German phase name in German.
 */
final class MatchLabClipsCopy {

    static final int C_REMOVED = 0;
    static final int C_TITLE = 1;
    static final int C_COUNT_ONE = 2;
    static final int C_COUNT_MANY = 3;
    static final int C_SEARCH_HINT = 4;
    static final int C_ALL = 5;
    static final int C_NO_MINUTE = 6;
    static final int C_ALL_PHASES = 7;
    static final int C_PHASE_IN = 8;
    static final int C_PHASE_OUT = 9;
    static final int C_PHASE_ATT = 10;
    static final int C_PHASE_DEF = 11;
    static final int C_PHASE_SET = 12;
    static final int C_UNTAGGED = 13;
    static final int C_SORT_MINUTE = 14;
    static final int C_SORT_NEWEST = 15;
    static final int C_SHARE = 16;
    static final int C_SHARE_FAIL = 17;
    static final int C_SHARE_NOTE = 18;
    static final int C_EMPTY_NONE = 19;
    static final int C_EMPTY_SEARCH = 20;
    static final int C_OPEN_CD = 21;
    static final int C_REMOVE_CD = 22;
    static final int C_NEAR_NONE = 23;
    static final int C_NEAR_ONE = 24;
    static final int C_NEAR_MANY = 25;
    static final int C_DETAILS = 26;
    static final int C_ILLUSTRATES = 27;
    static final int C_JUMP = 28;
    static final int C_MORE_MOMENTS_ONE = 29;
    static final int C_MORE_MOMENTS_MANY = 30;
    static final int C_BACK = 31;
    static final int C_UNTITLED = 32;
    static final int C_OPEN_AT = 33;
    static final int C_LEDGER_KICKER = 34;
    static final int C_LEDGER_OBS = 35;
    static final int C_LEDGER_HYP = 36;
    static final int C_LEDGER_DEC = 37;
    static final int C_LEDGER_TEST = 38;
    static final int C_OBS_NONE = 39;
    static final int C_OBS_ONE = 40;
    static final int C_OBS_MANY = 41;
    static final int C_HYP_NONE = 42;
    static final int C_HYP_YOURS = 43;
    static final int C_DEC_NONE = 44;
    static final int C_DEC_TAGGED = 45;
    static final int C_TEST_ROUTINE = 46;
    static final int C_TEST_PRINCIPLE = 47;
    static final int C_TEST_NONE = 48;
    static final int C_NAME_LABEL = 49;
    static final int C_NAME_HINT = 50;
    static final int C_SAVE_NAME = 51;
    static final int C_NAME_SAVED = 52;
    static final int C_NAME_NOT_SAVED = 53;
    static final int C_MINUTE_LABEL = 54;
    static final int C_MINUTE_HINT = 55;
    static final int C_SAVE_MINUTE = 56;
    static final int C_ENTER_MINUTE = 57;
    static final int C_MINUTE_SAVED = 58;
    static final int C_MINUTE_NOT_SAVED = 59;
    static final int C_SAVED_REMOVE = 60;
    static final int C_SAVE_VIEW = 61;
    static final int C_SAVED_REMOVED = 62;
    static final int C_SAVED_DEVICE = 63;
    static final int C_LOGGED_NEAR = 64;
    static final int C_TAG_MINUTE = 65;
    static final int C_NO_EVENTS_WITHIN_ONE = 66;
    static final int C_NO_EVENTS_WITHIN_MANY = 67;
    static final int C_EVENT_FALLBACK = 68;
    static final int C_LOGGED_NOTE = 69;
    static final int C_SECTION_TAGS = 70;
    static final int C_SECTION_GUIDED = 71;
    static final int C_SECTION_SETPIECE = 72;
    static final int C_SECTION_PRACTICE = 73;
    static final int C_DELETE = 74;
    static final int C_DELETE_CONFIRM = 75;
    static final int C_EXPANDED = 76;
    static final int C_COLLAPSED = 77;

    static final String[] EN = {
            "Clip removed",
            "%1$s Clips for this match",
            "%1$d clip for this match",
            "%1$d clips for this match",
            "Search clips by name…",
            "All",
            "No minute",
            "All phases",
            "In poss.",
            "Out of poss.",
            "Att. trans.",
            "Def. trans.",
            "Set piece",
            "Untagged",
            "Sort: by minute",
            "Sort: newest first",
            "Share lab report",
            "Nothing on this device can share text",
            "Text report — the web lab exports PDF; on Android this shares the same compiled text.",
            "No clips linked to this match yet. A clip opens where you tagged it, and stays linked to this log only — a new match starts with none.",
            "No clips match this search. Clear the search or pick another band.",
            "Open this clip",
            "Remove this clip",
            "No events logged near this minute.",
            "%1$d event logged near this minute.",
            "%1$d events logged near this minute.",
            "Details",
            "Illustrates: %1$s",
            "Jump to a logged moment in this clip:",
            "+%1$d more logged moment",
            "+%1$d more logged moments",
            "%1$s Clips",
            "Untitled clip",
            "Open at %1$s",
            "EVIDENCE LEDGER",
            "Observation",
            "Hypothesis",
            "Decision",
            "Test",
            "No events logged near this minute — the clip stands on its own.",
            "%1$d event logged near %2$s.",
            "%1$d events logged near %2$s.",
            "No prediction written yet.",
            "Your guided answer: %1$s",
            "No phase tagged yet.",
            "Tagged phase: %1$s.",
            "Routine verdict: %1$s — your recorded decision, not an outcome.",
            "A principle was written in the Game Model from practice — stored, not judged.",
            "Nothing recorded to test yet. Use practice below to file work.",
            "Name",
            "What happens in this clip?",
            "Save name",
            "Name saved",
            "That name was not saved",
            "Match minute",
            "Match minute this clip starts, e.g. 63",
            "Save minute",
            "Enter a minute, e.g. 63",
            "Minute saved",
            "That minute was not saved",
            "%1$s Saved view — remove",
            "%1$s Save this view",
            "Removed from saved views",
            "Saved on this device",
            "Logged near this clip",
            "Tag a minute above to see the events logged around it.",
            "No events logged within %1$d minute of %2$d'.",
            "No events logged within %1$d minutes of %2$d'.",
            "event",
            "These are the events you logged, not an analysis. The clip and the log stay linked to this match only.",
            "Tags",
            "Guided question",
            "Design a set-piece routine",
            "Practice from this clip",
            "Delete this clip",
            "Tap again to delete this clip",
            "%1$s, expanded",
            "%1$s, collapsed",
    };

    static final String[] DE = {
            "Clip entfernt",
            "%1$s Clips zu diesem Spiel",
            "%1$d Clip zu diesem Spiel",
            "%1$d Clips zu diesem Spiel",
            "Clips nach Namen suchen…",
            "Alle",
            "Ohne Minute",
            "Alle Phasen",
            "In Ballbesitz",
            "Ohne Ballbesitz",
            "Off. Umschalten",
            "Def. Umschalten",
            "Standard",
            "Ohne Phase",
            "Sortierung: nach Minute",
            "Sortierung: neueste zuerst",
            "Laborbericht teilen",
            "Auf diesem Gerät kann nichts Text teilen",
            "Textbericht — das Web-Labor exportiert PDF; auf Android wird derselbe zusammengestellte Text geteilt.",
            "Noch keine Clips mit diesem Spiel verknüpft. Ein Clip öffnet dort, wo du ihn markiert hast, und bleibt nur mit diesem Protokoll verknüpft — ein neues Spiel beginnt ohne.",
            "Keine Clips passen zu dieser Suche. Lösche die Suche oder wähle ein anderes Zeitfenster.",
            "Diesen Clip öffnen",
            "Diesen Clip entfernen",
            "Keine Ereignisse nahe dieser Minute erfasst.",
            "%1$d Ereignis nahe dieser Minute erfasst.",
            "%1$d Ereignisse nahe dieser Minute erfasst.",
            "Details ansehen",
            "Veranschaulicht: %1$s",
            "Spring zu einem erfassten Moment in diesem Clip:",
            "+%1$d weiterer erfasster Moment",
            "+%1$d weitere erfasste Momente",
            "%1$s Zurück zu den Clips",
            "Clip ohne Titel",
            "Öffnen bei %1$s",
            "BELEGPROTOKOLL",
            "Beobachtung",
            "Hypothese",
            "Entscheidung",
            "Prüfung",
            "Keine Ereignisse nahe dieser Minute erfasst — der Clip steht für sich.",
            "%1$d Ereignis nahe %2$s erfasst.",
            "%1$d Ereignisse nahe %2$s erfasst.",
            "Noch keine Vorhersage geschrieben.",
            "Deine geführte Antwort: %1$s",
            "Noch keine Phase markiert.",
            "Markierte Phase: %1$s.",
            "Urteil zur Routine: %1$s — deine festgehaltene Entscheidung, kein Ergebnis.",
            "Aus der Übung wurde ein Prinzip ins Spielmodell geschrieben — gespeichert, nicht bewertet.",
            "Noch nichts zum Prüfen festgehalten. Nutze die Übung unten, um Arbeit abzulegen.",
            "Bezeichnung",
            "Was passiert in diesem Clip?",
            "Namen speichern",
            "Name gespeichert",
            "Dieser Name wurde nicht gespeichert",
            "Spielminute",
            "Spielminute, in der dieser Clip beginnt, z. B. 63",
            "Minute speichern",
            "Gib eine Minute ein, z. B. 63",
            "Minute gespeichert",
            "Diese Minute wurde nicht gespeichert",
            "%1$s Gespeicherte Ansicht — entfernen",
            "%1$s Diese Ansicht speichern",
            "Aus gespeicherten Ansichten entfernt",
            "Auf diesem Gerät gespeichert",
            "Nahe diesem Clip erfasst",
            "Markiere oben eine Minute, um die Ereignisse rundherum zu sehen.",
            "Keine Ereignisse innerhalb von %1$d Minute um %2$d' erfasst.",
            "Keine Ereignisse innerhalb von %1$d Minuten um %2$d' erfasst.",
            "Ereignis",
            "Das sind die Ereignisse, die du erfasst hast, keine Analyse. Clip und Protokoll bleiben nur mit diesem Spiel verknüpft.",
            "Markierungen",
            "Geführte Frage",
            "Standardroutine entwerfen",
            "Übung aus diesem Clip",
            "Diesen Clip löschen",
            "Nochmal tippen, um diesen Clip zu löschen",
            "%1$s, ausgeklappt",
            "%1$s, eingeklappt",
    };

    static final int[] RES = {
            R.string.mlcl_removed,
            R.string.mlcl_title,
            R.plurals.mlcl_count,
            R.plurals.mlcl_count,
            R.string.mlcl_search_hint,
            R.string.mlcl_all,
            R.string.mlcl_no_minute,
            R.string.mlcl_all_phases,
            R.string.mlcl_phase_in,
            R.string.mlcl_phase_out,
            R.string.mlcl_phase_att,
            R.string.mlcl_phase_def,
            R.string.mlcl_phase_set,
            R.string.mlcl_untagged,
            R.string.mlcl_sort_minute,
            R.string.mlcl_sort_newest,
            R.string.mlcl_share,
            R.string.mlcl_share_fail,
            R.string.mlcl_share_note,
            R.string.mlcl_empty_none,
            R.string.mlcl_empty_search,
            R.string.mlcl_open_cd,
            R.string.mlcl_remove_cd,
            R.string.mlcl_near_none,
            R.plurals.mlcl_near,
            R.plurals.mlcl_near,
            R.string.mlcl_details,
            R.string.mlcl_illustrates,
            R.string.mlcl_jump,
            R.plurals.mlcl_more_moments,
            R.plurals.mlcl_more_moments,
            R.string.mlcl_back,
            R.string.mlcl_untitled,
            R.string.mlcl_open_at,
            R.string.mlcl_ledger_kicker,
            R.string.mlcl_ledger_obs,
            R.string.mlcl_ledger_hyp,
            R.string.mlcl_ledger_dec,
            R.string.mlcl_ledger_test,
            R.string.mlcl_obs_none,
            R.plurals.mlcl_obs,
            R.plurals.mlcl_obs,
            R.string.mlcl_hyp_none,
            R.string.mlcl_hyp_yours,
            R.string.mlcl_dec_none,
            R.string.mlcl_dec_tagged,
            R.string.mlcl_test_routine,
            R.string.mlcl_test_principle,
            R.string.mlcl_test_none,
            R.string.mlcl_name_label,
            R.string.mlcl_name_hint,
            R.string.mlcl_save_name,
            R.string.mlcl_name_saved,
            R.string.mlcl_name_not_saved,
            R.string.mlcl_minute_label,
            R.string.mlcl_minute_hint,
            R.string.mlcl_save_minute,
            R.string.mlcl_enter_minute,
            R.string.mlcl_minute_saved,
            R.string.mlcl_minute_not_saved,
            R.string.mlcl_saved_remove,
            R.string.mlcl_save_view,
            R.string.mlcl_saved_removed,
            R.string.mlcl_saved_device,
            R.string.mlcl_logged_near,
            R.string.mlcl_tag_minute,
            R.plurals.mlcl_no_events_within,
            R.plurals.mlcl_no_events_within,
            R.string.mlcl_event_fallback,
            R.string.mlcl_logged_note,
            R.string.mlcl_section_tags,
            R.string.mlcl_section_guided,
            R.string.mlcl_section_setpiece,
            R.string.mlcl_section_practice,
            R.string.mlcl_delete,
            R.string.mlcl_delete_confirm,
            R.string.mlcl_expanded,
            R.string.mlcl_collapsed,
    };

    private MatchLabClipsCopy() { }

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

    /** Ledger phase display: stored id in English (as before),
     *  German phase name in German. Unknown ids pass through. */
    static String phaseDisplay(boolean german, String phase) {
        if (!german) return phase;
        switch (phase) {
            case "in-possession": return DE[C_PHASE_IN];
            case "out-of-possession": return DE[C_PHASE_OUT];
            case "attacking-transition": return DE[C_PHASE_ATT];
            case "defensive-transition": return DE[C_PHASE_DEF];
            case "set-piece": return DE[C_PHASE_SET];
            default: return phase;
        }
    }
}
