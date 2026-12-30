package com.pitchcraft.coach;

import java.util.Locale;

/**
 * MatchLab your-match desk copy, EN/DE (27 Dec 2026): the desk
 * chrome (header, empty state, session/journey strips, stage,
 * layer chips and board captions), the figures, the reads chrome
 * and the work-from-the-read card including its practice tasks
 * and the archive form. The structured reads, caution and
 * vs-last-match line already resolve DE via MatchDataReportCopy;
 * this table closes the English chrome around them. The screen
 * holds one german flag refreshed in render() from
 * AnalysisConfidence.german() (device locale de); the same copy
 * lives in strings_match_lab_desk.xml (values / values-en /
 * values-de) for resource consumers, and
 * MatchLabDeskGermanStringsTest asserts table == resources per
 * index, EN exact, DE != EN, so the two cannot drift. EN mirrors
 * the former literals exactly, templates reproducing the former
 * concatenation. CHECKED_PERSONAL_USE German, du-form. Stored
 * values (event types, teams, read keys, lab kinds, counts,
 * ordering, stored portfolio title/check, opponent and scout
 * note) are never localised; only display copy is.
 */
final class MatchLabDeskCopy {

    static final int C_DESK_KICKER = 0;
    static final int C_DESK_TITLE = 1;
    static final int C_EMPTY_TITLE = 2;
    static final int C_EMPTY_BODY = 3;
    static final int C_EMPTY_ACTION = 4;
    static final int C_PRO_MATCH_BUTTON = 5;
    static final int C_TRACKING_BUTTON = 6;
    static final int C_SESSION_BACK = 7;
    static final int C_JOURNEY_LESSON = 8;
    static final int C_JOURNEY_STUDY = 9;
    static final int C_JOURNEY_DECISION = 10;
    static final int C_JOURNEY_REVIEW = 11;
    static final int C_JOURNEY_CURRENT = 12;
    static final int C_STAGE_NO_CLIP = 13;
    static final int C_STAGE_ADD_CLIP = 14;
    static final int C_STAGE_OPEN_CLIP = 15;
    static final int C_STAGE_ADD_CLIP_PLAIN = 16;
    static final int C_LAYER_SHOTS = 17;
    static final int C_LAYER_HEAT = 18;
    static final int C_LAYER_MOMENTS = 19;
    static final int C_CAPTION_HEAT = 20;
    static final int C_CAPTION_EVENTS = 21;
    static final int C_FIG_EVENTS = 22;
    static final int C_FIG_OURS = 23;
    static final int C_FIG_THEIRS = 24;
    static final int C_FIG_OUR_XG = 25;
    static final int C_FIG_THEIR_XG = 26;
    static final int C_THIRD_DEFENCE = 27;
    static final int C_THIRD_MIDDLE = 28;
    static final int C_THIRD_ATTACK = 29;
    static final int C_THIRD_BAR = 30;
    static final int C_READS_TITLE = 31;
    static final int C_READS_SUB = 32;
    static final int C_PLAYERS_TITLE = 33;
    static final int C_PLAYERS_NONE = 34;
    static final int C_PLAYERS_NAMED_ONE = 35;
    static final int C_PLAYERS_NAMED_MANY = 36;
    static final int C_PASS_LINKS_OURS = 37;
    static final int C_PASS_LINKS_THEIRS = 38;
    static final int C_WORK_TITLE = 39;
    static final int C_WORK_DONE = 40;
    static final int C_WORK_CHECK = 41;
    static final int C_WORK_MARK_DONE = 42;
    static final int C_WORK_TAKE_ON = 43;
    static final int C_WORK_QUESTIONS = 44;
    static final int C_ARCHIVE_TITLE = 45;
    static final int C_ARCHIVE_OPPONENT = 46;
    static final int C_ARCHIVE_NOTE = 47;
    static final int C_ARCHIVE_NOTHING = 48;
    static final int C_ARCHIVE_DONE = 49;
    static final int C_TASK_BAND_TITLE = 50;
    static final int C_TASK_BAND_INSTRUCTION_ONE = 51;
    static final int C_TASK_BAND_INSTRUCTION_MANY = 52;
    static final int C_TASK_BAND_CHECK = 53;
    static final int C_TASK_BAND_FALLBACK = 54;
    static final int C_TASK_NO_MINUTE_TITLE = 55;
    static final int C_TASK_NO_MINUTE_ONE = 56;
    static final int C_TASK_NO_MINUTE_MANY = 57;
    static final int C_TASK_NO_MINUTE_CHECK = 58;
    static final int C_TASK_ASYMMETRY_TITLE = 59;
    static final int C_TASK_ASYMMETRY_INSTRUCTION = 60;
    static final int C_TASK_ASYMMETRY_CHECK = 61;
    static final int C_TASK_CLUSTER_TITLE = 62;
    static final int C_TASK_CLUSTER_INSTRUCTION = 63;
    static final int C_TASK_CLUSTER_CHECK = 64;
    static final int C_TASK_THIN_TITLE_ONE = 65;
    static final int C_TASK_THIN_TITLE_MANY = 66;
    static final int C_TASK_THIN_INSTRUCTION_ONE = 67;
    static final int C_TASK_THIN_INSTRUCTION_MANY = 68;
    static final int C_TASK_THIN_CHECK_ONE = 69;
    static final int C_TASK_THIN_CHECK_MANY = 70;

    static final String[] EN = {
            "STUDY · YOUR MATCH",
            "Your match",
            "No match events yet",
            "Log events on the touchline first. The data read and the clip list both work from that log, so there is nothing honest to show before it exists.",
            "Log match events",
            "Study a pro match — video + data",
            "Tracking clip — positions from a converted clip",
            "%1$s Session",
            "Lesson",
            "Study",
            "Decision",
            "Review",
            "%1$s, current",
            "No clip yet — add one and it opens where you tagged it.",
            "%1$s Add a clip from this device",
            "Open this clip",
            "Add a clip from this device",
            "%1$s Shots",
            "%1$s Heat",
            "%1$s Moments",
            "%1$s where your log lived — darker is more of the match.",
            "%1$s your events · %2$s your moments · placed by third, not exact spot.",
            "Events",
            "%1$s Ours",
            "%1$s Theirs",
            "OUR xG (LOGGED)",
            "THEIR xG (LOGGED)",
            "Defence",
            "Middle",
            "Attack",
            "%1$s · OURS %2$d · THEIRS %3$d",
            "What the log raises",
            "Questions, not findings.",
            "Per player",
            "No players recorded.",
            "%1$d named.",
            "%1$d named.",
            "LOGGED PASS LINKS · OURS",
            "LOGGED PASS LINKS · THEIRS",
            "Work from the read",
            "Done — recorded in your portfolio.",
            "Check it worked: %1$s",
            "Mark done",
            "Take this on",
            "These are questions the log raises, not findings. The app does not infer causes or grade the performance.",
            "Archive this match",
            "Opponent",
            "Scout note — one line, reused next time you play them",
            "Nothing to archive yet",
            "Match archived",
            "Log the quiet spell",
            "Next match, log every event in the %1$s band — the band your log went quiet in (%2$d event). Note the minute on each one, so the band can be read at all.",
            "Next match, log every event in the %1$s band — the band your log went quiet in (%2$d events). Note the minute on each one, so the band can be read at all.",
            "The %1$s band holds at least as many events as the busiest band did.",
            "that band",
            "Put minutes on the log",
            "%1$d event has no minute, so they sit outside the band spread. Go back through the log and add the minute to each one — even an approximate minute is better than none.",
            "%1$d events have no minute, so they sit outside the band spread. Go back through the log and add the minute to each one — even an approximate minute is better than none.",
            "No event in the log is missing a minute.",
            "Defend the asymmetry",
            "Most of your events are one type and most of theirs another. Decide: is that how the game was played, or how you logged it? Write the answer down, then name the one type you will log deliberately next match to test it.",
            "You can say, from the log, whether the asymmetry is the game or the logging.",
            "Defend the cluster",
            "Your events cluster in one third. Decide: is that where the game was played, or where you tend to watch? Name the third you will watch deliberately next match, and what you expect to find there.",
            "You can say, from the log, whether the cluster is the game or your watching.",
            "Log to %1$d event",
            "Log to %1$d events",
            "Only %1$d event is logged — about %2$d would give a steadier picture. Next match, keep logging until the count reaches %2$d, minutes included.",
            "Only %1$d events are logged — about %2$d would give a steadier picture. Next match, keep logging until the count reaches %2$d, minutes included.",
            "The log holds %1$d event with minutes.",
            "The log holds %1$d events with minutes.",
    };

    static final String[] DE = {
            "SPIELSTUDIE · DEIN SPIEL",
            "Dein Spiel",
            "Noch keine Spielereignisse",
            "Erfasse zuerst Ereignisse an der Seitenlinie. Die Datenlesart und die Clipliste arbeiten beide aus diesem Protokoll, daher gibt es vorher nichts Ehrliches zu zeigen.",
            "Spielereignisse erfassen",
            "Profispiel studieren — Video + Daten",
            "Tracking-Clip — Positionen aus einem umgewandelten Clip",
            "%1$s Sitzung",
            "Lektion",
            "Spielstudie",
            "Entscheidung",
            "Rückblick",
            "%1$s, aktuell",
            "Noch kein Clip — füge einen hinzu, und er öffnet sich dort, wo du ihn markiert hast.",
            "%1$s Clip von diesem Gerät hinzufügen",
            "Diesen Clip öffnen",
            "Clip von diesem Gerät hinzufügen",
            "%1$s Schüsse",
            "%1$s Wärmekarte",
            "%1$s Momente",
            "%1$s wo dein Protokoll lebte — dunkler heißt mehr vom Spiel.",
            "%1$s deine Ereignisse · %2$s deine Momente · nach Drittel platziert, nicht am genauen Ort.",
            "Ereignisse",
            "%1$s Unsere",
            "%1$s Ihre",
            "UNSER xG (ERFASST)",
            "IHR xG (ERFASST)",
            "Abwehr",
            "Mitte",
            "Angriff",
            "%1$s · UNSERE %2$d · IHRE %3$d",
            "Was das Protokoll aufwirft",
            "Fragen, keine Befunde.",
            "Pro Spieler",
            "Keine Spieler erfasst.",
            "%1$d benannt.",
            "%1$d benannt.",
            "ERFASSTE PASSVERBINDUNGEN · UNSERE",
            "ERFASSTE PASSVERBINDUNGEN · IHRE",
            "Arbeite aus der Lesart",
            "Erledigt — in deinem Portfolio festgehalten.",
            "Prüfe, ob es gewirkt hat: %1$s",
            "Als erledigt markieren",
            "Nimm das an",
            "Das sind Fragen, die das Protokoll aufwirft, keine Befunde. Die App leitet keine Ursachen ab und bewertet die Leistung nicht.",
            "Dieses Spiel archivieren",
            "Gegner",
            "Scout-Notiz — eine Zeile, beim nächsten Spiel gegen sie wiederverwendet",
            "Noch nichts zu archivieren",
            "Spiel archiviert",
            "Erfasse die ruhige Phase",
            "Nächstes Spiel: Erfasse jedes Ereignis im Zeitfenster %1$s — dem Zeitfenster, in dem dein Protokoll ruhig wurde (%2$d Ereignis). Notiere bei jedem die Minute, damit das Zeitfenster überhaupt gelesen werden kann.",
            "Nächstes Spiel: Erfasse jedes Ereignis im Zeitfenster %1$s — dem Zeitfenster, in dem dein Protokoll ruhig wurde (%2$d Ereignisse). Notiere bei jedem die Minute, damit das Zeitfenster überhaupt gelesen werden kann.",
            "Das Zeitfenster %1$s enthält mindestens so viele Ereignisse wie das vollste Zeitfenster.",
            "ohne Angabe",
            "Setze Minuten ins Protokoll",
            "%1$d Ereignis hat keine Minute und liegt daher außerhalb der Abschnittsverteilung. Geh das Protokoll durch und ergänze bei jedem die Minute — selbst eine ungefähre Minute ist besser als keine.",
            "%1$d Ereignisse haben keine Minute und liegen daher außerhalb der Abschnittsverteilung. Geh das Protokoll durch und ergänze bei jedem die Minute — selbst eine ungefähre Minute ist besser als keine.",
            "Keinem Ereignis im Protokoll fehlt eine Minute.",
            "Verteidige die Asymmetrie",
            "Die meisten deiner Ereignisse sind ein Typ und die meisten ihrer ein anderer. Entscheide: Wurde so das Spiel gespielt, oder hast du so erfasst? Schreib die Antwort auf und nenne dann den einen Typ, den du nächstes Spiel bewusst erfassen wirst, um sie zu prüfen.",
            "Du kannst aus dem Protokoll sagen, ob die Asymmetrie das Spiel oder das Erfassen ist.",
            "Verteidige die Häufung",
            "Deine Ereignisse häufen sich in einem Drittel. Entscheide: Wurde dort das Spiel gespielt, oder schaust du dort eher hin? Nenne das Drittel, das du nächstes Spiel bewusst beobachten wirst, und was du dort zu finden erwartest.",
            "Du kannst aus dem Protokoll sagen, ob die Häufung das Spiel oder dein Hinschauen ist.",
            "Erfasse %1$d Ereignis",
            "Erfasse %1$d Ereignisse",
            "Nur %1$d Ereignis ist erfasst — etwa %2$d würden ein stabileres Bild geben. Erfasse nächstes Spiel weiter, bis die Zahl %2$d erreicht, Minuten inklusive.",
            "Nur %1$d Ereignisse sind erfasst — etwa %2$d würden ein stabileres Bild geben. Erfasse nächstes Spiel weiter, bis die Zahl %2$d erreicht, Minuten inklusive.",
            "Das Protokoll enthält %1$d Ereignis mit Minuten.",
            "Das Protokoll enthält %1$d Ereignisse mit Minuten.",
    };

    static final int[] RES = {
            R.string.mld_desk_kicker,
            R.string.mld_desk_title,
            R.string.mld_empty_title,
            R.string.mld_empty_body,
            R.string.mld_empty_action,
            R.string.mld_pro_match_button,
            R.string.mld_tracking_button,
            R.string.mld_session_back,
            R.string.mld_journey_lesson,
            R.string.mld_journey_study,
            R.string.mld_journey_decision,
            R.string.mld_journey_review,
            R.string.mld_journey_current,
            R.string.mld_stage_no_clip,
            R.string.mld_stage_add_clip,
            R.string.mld_stage_open_clip,
            R.string.mld_stage_add_clip_plain,
            R.string.mld_layer_shots,
            R.string.mld_layer_heat,
            R.string.mld_layer_moments,
            R.string.mld_caption_heat,
            R.string.mld_caption_events,
            R.string.mld_fig_events,
            R.string.mld_fig_ours,
            R.string.mld_fig_theirs,
            R.string.mld_fig_our_xg,
            R.string.mld_fig_their_xg,
            R.string.mld_third_defence,
            R.string.mld_third_middle,
            R.string.mld_third_attack,
            R.string.mld_third_bar,
            R.string.mld_reads_title,
            R.string.mld_reads_sub,
            R.string.mld_players_title,
            R.string.mld_players_none,
            R.plurals.mld_players_named,
            R.plurals.mld_players_named,
            R.string.mld_pass_links_ours,
            R.string.mld_pass_links_theirs,
            R.string.mld_work_title,
            R.string.mld_work_done,
            R.string.mld_work_check,
            R.string.mld_work_mark_done,
            R.string.mld_work_take_on,
            R.string.mld_work_questions,
            R.string.mld_archive_title,
            R.string.mld_archive_opponent,
            R.string.mld_archive_note,
            R.string.mld_archive_nothing,
            R.string.mld_archive_done,
            R.string.mld_task_band_title,
            R.plurals.mld_task_band_instruction,
            R.plurals.mld_task_band_instruction,
            R.string.mld_task_band_check,
            R.string.mld_task_band_fallback,
            R.string.mld_task_no_minute_title,
            R.plurals.mld_task_no_minute_instruction,
            R.plurals.mld_task_no_minute_instruction,
            R.string.mld_task_no_minute_check,
            R.string.mld_task_asymmetry_title,
            R.string.mld_task_asymmetry_instruction,
            R.string.mld_task_asymmetry_check,
            R.string.mld_task_cluster_title,
            R.string.mld_task_cluster_instruction,
            R.string.mld_task_cluster_check,
            R.plurals.mld_task_thin_title,
            R.plurals.mld_task_thin_title,
            R.plurals.mld_task_thin_instruction,
            R.plurals.mld_task_thin_instruction,
            R.plurals.mld_task_thin_check,
            R.plurals.mld_task_thin_check,
    };

    private MatchLabDeskCopy() { }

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
