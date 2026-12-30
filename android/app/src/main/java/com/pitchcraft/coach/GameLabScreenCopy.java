package com.pitchcraft.coach;

import java.util.Locale;

import org.json.JSONObject;

/**
 * GameLab screen chrome copy, EN/DE (27 Dec 2026): every display
 * string GameLabScreen and the GameLabView text alternative own —
 * header, section tabs, shape/principles/test/sparring/simulate
 * chrome, result footnotes, toasts and the board description. The
 * findings, scenario catalogue and vocabulary already resolve from
 * GameLabCopy / GameLabScenarioCopy; this table closes the screen
 * around them, so a German device no longer reads German findings
 * inside English chrome. Phase, trigger, action and role names
 * reuse those tables. The same copy lives in
 * strings_game_lab_screen.xml (values / values-en / values-de),
 * asserted equal per index by GameLabScreenGermanStringsTest; EN
 * mirrors the former literals exactly, templates reproducing the
 * former concatenation. CHECKED_PERSONAL_USE German, du-form
 * (Spielmodell, Grundordnung, Prinzipien, Stresstest,
 * Sparringspartner, Standards). Stored/compared values (phase,
 * trigger, action, role and scenario ids, formations, statuses,
 * counts, portfolio titles/details, Coach K prompt text) are never
 * localised; only display copy is.
 */
final class GameLabScreenCopy {

    static final int C_BACK_CREATE = 0;
    static final int C_ABOUT_LESS = 1;
    static final int C_ABOUT_MORE = 2;
    static final int C_KICKER = 3;
    static final int C_TITLE = 4;
    static final int C_INTRO_OPEN = 5;
    static final int C_INTRO_CLOSED = 6;
    static final int C_TAB_SHAPE = 7;
    static final int C_TAB_PRINCIPLES = 8;
    static final int C_TAB_PRINCIPLES_COUNT = 9;
    static final int C_TAB_TEST = 10;
    static final int C_TAB_SPARRING = 11;
    static final int C_TAB_SPARRING_COUNT = 12;
    static final int C_TAB_SIMULATE = 13;
    static final int C_TAB_SELECTED = 14;
    static final int C_SHAPE_HEADING = 15;
    static final int C_SHAPE_DRAG_HINT = 16;
    static final int C_SHAPE_OPPONENT = 17;
    static final int C_SHAPE_RESET = 18;
    static final int C_PLAYER_ROLE = 19;
    static final int C_ROLE_NONE = 20;
    static final int C_PLAYER_DONE = 21;
    static final int C_PLAYER_TAP_HINT = 22;
    static final int C_PRINCIPLES_HEADING = 23;
    static final int C_PRINCIPLES_EMPTY_TITLE = 24;
    static final int C_PRINCIPLES_EMPTY_BODY = 25;
    static final int C_REMOVE_TITLE = 26;
    static final int C_REMOVE_BODY = 27;
    static final int C_REMOVE_CONFIRM = 28;
    static final int C_REMOVE_KEEP = 29;
    static final int C_REMOVE_CD = 30;
    static final int C_TRIGGER_BELONGS = 31;
    static final int C_ADD_PRINCIPLE = 32;
    static final int C_TEST_HEADING = 33;
    static final int C_TEST_INTRO = 34;
    static final int C_TEST_GROUPS_ONE = 35;
    static final int C_TEST_GROUPS_OTHER = 36;
    static final int C_RUN_ONE = 37;
    static final int C_TEST_STORED = 38;
    static final int C_RUN_ALL = 39;
    static final int C_RECORD_ASSESSED = 40;
    static final int C_RECORDED_TIMES_ONE = 41;
    static final int C_RECORDED_TIMES_OTHER = 42;
    static final int C_SPARRING_HEADING = 43;
    static final int C_SPARRING_CAPTION = 44;
    static final int C_CLEARED = 45;
    static final int C_REASONING_NOT_CHECKED = 46;
    static final int C_REASONING_LINE = 47;
    static final int C_REASONING_MISSING = 48;
    static final int C_REASONING_STRONG = 49;
    static final int C_REASONING_PARTIAL = 50;
    static final int C_REASONING_THIN = 51;
    static final int C_REASONING_CHECK_CUE = 52;
    static final int C_REASONING_CHECK_COST = 53;
    static final int C_REASONING_CHECK_CHANGE = 54;
    static final int C_REASONING_CHECK_OPPONENT = 55;
    static final int C_COACH_THINKING = 56;
    static final int C_COACH_CHALLENGE = 57;
    static final int C_COACH_BYLINE = 58;
    static final int C_AI_LABEL = 59;
    static final int C_FOLLOWUP_WEAKEST = 60;
    static final int C_FOLLOWUP_SET_PIECE = 61;
    static final int C_FOLLOWUP_PHASE = 62;
    static final int C_COACH_ERROR_TITLE = 63;
    static final int C_TRY_AGAIN = 64;
    static final int C_NO_PROBLEMS_TITLE = 65;
    static final int C_NO_PROBLEMS_BODY = 66;
    static final int C_TRY_LINE = 67;
    static final int C_NEXT_LEVEL = 68;
    static final int C_COACH_CHALLENGE_ONLINE = 69;
    static final int C_COACH_BUSY_BANNER = 70;
    static final int C_COACH_UNAVAILABLE = 71;
    static final int C_SIMULATE_HEADING = 72;
    static final int C_SIMULATE_INTRO = 73;
    static final int C_READY = 74;
    static final int C_NOT_READY = 75;
    static final int C_BLOCKING_ISSUES_ONE = 76;
    static final int C_BLOCKING_ISSUES_OTHER = 77;
    static final int C_PRINCIPLES_PER_PHASE = 78;
    static final int C_PHASE_REPORT_ONE = 79;
    static final int C_PHASE_REPORT_OTHER = 80;
    static final int C_NOT_TESTED = 81;
    static final int C_RECORD_FULL_RUN = 82;
    static final int C_LAB_EVIDENCE_ONE = 83;
    static final int C_LAB_EVIDENCE_OTHER = 84;
    static final int C_OPEN_TRAINER = 85;
    static final int C_SIMULATOR_NOTE = 86;
    static final int C_ASSUMPTIONS = 87;
    static final int C_AUTHORED_NOTE = 88;
    static final int C_STUDY_NEXT = 89;
    static final int C_LOCKED_LESSON = 90;
    static final int C_QUALITATIVE_NOTE = 91;
    static final int C_TOAST_RECORDED = 92;
    static final int C_TOAST_NOT_SAVED = 93;
    static final int C_CHOOSE = 94;
    static final int C_BOARD_NO_PHASE = 95;
    static final int C_BOARD_PHASE = 96;
    static final int C_BOARD_SHAPE = 97;
    static final int C_BOARD_AGAINST = 98;
    static final int C_BOARD_NO_PRINCIPLES = 99;
    static final int C_BOARD_PRINCIPLES = 100;
    static final int C_BOARD_PLAYER_SELECTED = 101;
    static final int C_BOARD_TAP = 102;

    static final String[] EN = {
            "\u2190 Create",
            "Less",
            "About",
            "CREATE \u00b7 GAME MODEL",
            "Game model",
            "Build your game model on the pitch, then stress test it against concrete opponent situations. Status comes from simple rules of thumb written by the app author, not from the books or from AI.",
            "Build a model, then stress test it. Rule-of-thumb checks, not predictions.",
            "Shape",
            "Principles",
            "Principles (%1$d)",
            "Test",
            "Sparring",
            "Sparring (%1$d)",
            "Simulate",
            "%1$s, selected",
            "Your shape",
            "Drag a player to change their starting position. Tap to select.",
            "Opponent shape (display only)",
            "Reset positions",
            "Player %1$d role in %2$s",
            "No special role",
            "Done with player %1$d",
            "Tap a player on the pitch to give them a role.",
            "Principles \u00b7 %1$s",
            "No principles yet",
            "Add a trigger and an action.",
            "Remove this principle?",
            "\u201c%1$s\u201d will be removed from your game model. This cannot be undone.",
            "Remove",
            "Keep principle",
            "Remove principle %1$d",
            "This trigger belongs in %1$s \u2014 it cannot happen in %2$s.",
            "+ Add principle",
            "Stress test",
            "The red players are the opponent. Pick a situation and see, step by step, whether your principles answer it. No scores: this checks your thinking, not the future.",
            "%1$d situation \u2014 Set-piece %2$d \u00b7 Red-card %3$d \u00b7 Game-state %4$d \u00b7 Transition %5$d \u00b7 Build-up %6$d \u00b7 Ungrouped %7$d.",
            "%1$d situations \u2014 Set-piece %2$d \u00b7 Red-card %3$d \u00b7 Game-state %4$d \u00b7 Transition %5$d \u00b7 Build-up %6$d \u00b7 Ungrouped %7$d.",
            "\u25b6 Run stress test",
            "Stored on this device: %1$d of %2$d scenarios covered \u00b7 %3$d partly answered \u00b7 %4$d exposed \u00b7 phases covered %5$d of %6$d.",
            "\u25b6 Run all stress tests",
            "Record as assessed practice",
            "Recorded %1$d time for this situation \u2014 the full record is in Profile \u2192 Portfolio.",
            "Recorded %1$d times for this situation \u2014 the full record is in Profile \u2192 Portfolio.",
            "Sparring partner (rule-based, offline)",
            "Rule-of-thumb flags, not AI and not source-verified.",
            "Cleared since last time: %1$s",
            "Reasoning: not checked.",
            "Reasoning: %1$s (%2$d of 4 checks)",
            " \u2014 missing: %1$s",
            "strong",
            "partial",
            "thin",
            "name a cue from the situation",
            "name the cost if this fails",
            "name what would change your decision",
            "name the opponent's response",
            "Coach K is thinking\u2026",
            "Ask Coach K to challenge it",
            "COACH K \u00b7 GAME-MODEL",
            "AI-generated and unverified. Not medical or safeguarding advice.",
            "Follow up: attack the weakest point (%1$s)",
            "Follow up: challenge the missing set-piece plan",
            "Follow up: attack the weakest phase (%1$s)",
            "Coach K could not reply",
            "Try again",
            "No structural problems found",
            "That does not mean the model works. Test it against every situation and change one thing at a time.",
            "Try: %1$s",
            "Next level",
            "Ask Coach K this challenge (online)",
            "Coach K is already answering \u2014 wait for the reply, then ask again.",
            "Coach K unavailable: %1$s",
            "Simulate",
            "Is this model ready for the Match Simulator \u2014 and what is still wrong with it? The simulator reads this exact model, so nothing here is a separate export.",
            "Ready for the Match Simulator",
            "Not ready yet",
            " \u00b7 %1$d blocking issue",
            " \u00b7 %1$d blocking issues",
            "Principles per phase: %1$s",
            "%1$s: %2$d principle \u00b7 %3$d/%4$d checks answered in its situations",
            "%1$s: %2$d principles \u00b7 %3$d/%4$d checks answered in its situations",
            "Not tested against your model:",
            "Record a full assessed run",
            "Lab evidence: %1$d assessed run recorded, %2$d passed. The full record is in Profile \u2192 Portfolio.",
            "Lab evidence: %1$d assessed runs recorded, %2$d passed. The full record is in Profile \u2192 Portfolio.",
            "Open the Decision Trainer \u2192",
            "The Match Simulator starts from Decide and reads this model directly (gamelab.model), so a finished model is already its input \u2014 there is nothing to export. Open Decide to run it.",
            "Assumptions: %1$s",
            "Authored situation, not drawn from a real match \u2014 the checks are rule-of-thumb, not a real outcome.",
            "Study next:",
            "Locked: %1$s",
            "Qualitative check of your written principles and starting shape. It does not know where the ball or the players are during play, and it does not say how likely you are to win. Real outcomes depend on player quality, fitness, game state and execution.",
            "Recorded in your portfolio",
            "Not saved on this device",
            "Choose",
            "Game model board. No phase loaded yet.",
            "Game model board, %1$s phase",
            ", our shape %1$s",
            ", against %1$s",
            " No principles drawn in this phase yet.",
            " Principles: %1$s",
            " Player %1$d selected",
            " Tap a player to select them.",
    };

    static final String[] DE = {
            "\u2190 Erstellen",
            "Weniger",
            "Info",
            "ERSTELLEN \u00b7 SPIELMODELL",
            "Spielmodell",
            "Baue dein Spielmodell auf dem Platz und teste es dann gegen konkrete Gegnersituationen. Der Status kommt aus einfachen Faustregeln des App-Autors, nicht aus B\u00fcchern und nicht von einer KI.",
            "Baue ein Modell und teste es dann. Faustregel-Pr\u00fcfungen, keine Vorhersagen.",
            "Grundordnung",
            "Prinzipien",
            "Prinzipien (%1$d)",
            "Stresstest",
            "Sparringspartner",
            "Sparringspartner (%1$d)",
            "Simulation",
            "%1$s, ausgew\u00e4hlt",
            "Deine Grundordnung",
            "Ziehe einen Spieler, um seine Startposition zu \u00e4ndern. Tippe zum Ausw\u00e4hlen.",
            "Gegnerische Grundordnung (nur Anzeige)",
            "Positionen zur\u00fccksetzen",
            "Rolle von Spieler %1$d in %2$s",
            "Keine besondere Rolle",
            "Fertig mit Spieler %1$d",
            "Tippe auf einen Spieler auf dem Platz, um ihm eine Rolle zu geben.",
            "Prinzipien \u00b7 %1$s",
            "Noch keine Prinzipien",
            "F\u00fcge einen Ausl\u00f6ser und eine Aktion hinzu.",
            "Dieses Prinzip entfernen?",
            "\u201e%1$s\u201c wird aus deinem Spielmodell entfernt. Das l\u00e4sst sich nicht r\u00fcckg\u00e4ngig machen.",
            "Entfernen",
            "Prinzip behalten",
            "Prinzip %1$d entfernen",
            "Dieser Ausl\u00f6ser geh\u00f6rt in %1$s \u2014 in %2$s kann er nicht vorkommen.",
            "+ Prinzip hinzuf\u00fcgen",
            "Stresstest",
            "Die roten Spieler sind der Gegner. W\u00e4hle eine Situation und sieh Schritt f\u00fcr Schritt, ob deine Prinzipien darauf antworten. Keine Punkte: Das pr\u00fcft dein Denken, nicht die Zukunft.",
            "%1$d Situation \u2014 Standards %2$d \u00b7 Rote Karte %3$d \u00b7 Spielstand %4$d \u00b7 Umschalten %5$d \u00b7 Spielaufbau %6$d \u00b7 Ohne Gruppe %7$d.",
            "%1$d Situationen \u2014 Standards %2$d \u00b7 Rote Karte %3$d \u00b7 Spielstand %4$d \u00b7 Umschalten %5$d \u00b7 Spielaufbau %6$d \u00b7 Ohne Gruppe %7$d.",
            "\u25b6 Stresstest ausf\u00fchren",
            "Auf diesem Ger\u00e4t gespeichert: %1$d von %2$d Szenarien abgedeckt \u00b7 %3$d teilweise beantwortet \u00b7 %4$d offen \u00b7 abgedeckte Phasen %5$d von %6$d.",
            "\u25b6 Alle Stresstests ausf\u00fchren",
            "Als bewertete \u00dcbung eintragen",
            "F\u00fcr diese Situation %1$d Mal eingetragen \u2014 der vollst\u00e4ndige Eintrag steht in Profil \u2192 Portfolio.",
            "F\u00fcr diese Situation %1$d Mal eingetragen \u2014 der vollst\u00e4ndige Eintrag steht in Profil \u2192 Portfolio.",
            "Sparringspartner (regelbasiert, offline)",
            "Faustregel-Hinweise, keine KI und nicht quellengepr\u00fcft.",
            "Seit dem letzten Mal erledigt: %1$s",
            "Begr\u00fcndung: nicht gepr\u00fcft.",
            "Begr\u00fcndung: %1$s (%2$d von 4 Pr\u00fcfungen)",
            " \u2014 es fehlt: %1$s",
            "stark",
            "teilweise",
            "d\u00fcnn",
            "nenne ein Signal aus der Situation",
            "nenne den Preis, wenn das scheitert",
            "nenne, was deine Entscheidung \u00e4ndern w\u00fcrde",
            "nenne die Reaktion des Gegners",
            "Coach K denkt nach\u2026",
            "Coach K um eine Herausforderung bitten",
            "COACH K \u00b7 SPIELMODELL",
            "KI-generiert und ungepr\u00fcft. Keine medizinische Beratung und keine Beratung zum Kinderschutz.",
            "Nachhaken: den schw\u00e4chsten Punkt angreifen (%1$s)",
            "Nachhaken: den fehlenden Standardplan herausfordern",
            "Nachhaken: die schw\u00e4chste Phase angreifen (%1$s)",
            "Coach K konnte nicht antworten",
            "Erneut versuchen",
            "Keine strukturellen Probleme gefunden",
            "Das hei\u00dft nicht, dass das Modell funktioniert. Teste es gegen jede Situation und \u00e4ndere immer nur eine Sache.",
            "Versuche: %1$s",
            "N\u00e4chste Stufe",
            "Coach K diese Herausforderung stellen (online)",
            "Coach K antwortet bereits \u2014 warte auf die Antwort und frage dann erneut.",
            "Coach K nicht verf\u00fcgbar: %1$s",
            "Simulation",
            "Ist dieses Modell bereit f\u00fcr den Spielsimulator \u2014 und was stimmt noch nicht damit? Der Simulator liest genau dieses Modell, hier ist also nichts ein separater Export.",
            "Bereit f\u00fcr den Spielsimulator",
            "Noch nicht bereit",
            " \u00b7 %1$d blockierendes Problem",
            " \u00b7 %1$d blockierende Probleme",
            "Prinzipien pro Phase: %1$s",
            "%1$s: %2$d Prinzip \u00b7 %3$d/%4$d Pr\u00fcfungen in seinen Situationen beantwortet",
            "%1$s: %2$d Prinzipien \u00b7 %3$d/%4$d Pr\u00fcfungen in seinen Situationen beantwortet",
            "Nicht gegen dein Modell getestet:",
            "Vollst\u00e4ndigen bewerteten Durchlauf eintragen",
            "Labor-Nachweis: %1$d bewerteter Durchlauf eingetragen, %2$d bestanden. Der vollst\u00e4ndige Eintrag steht in Profil \u2192 Portfolio.",
            "Labor-Nachweis: %1$d bewertete Durchl\u00e4ufe eingetragen, %2$d bestanden. Der vollst\u00e4ndige Eintrag steht in Profil \u2192 Portfolio.",
            "Entscheidungstrainer \u00f6ffnen \u2192",
            "Der Spielsimulator startet in Entscheiden und liest dieses Modell direkt (gamelab.model); ein fertiges Modell ist also schon seine Eingabe \u2014 es gibt nichts zu exportieren. \u00d6ffne Entscheiden, um ihn zu starten.",
            "Annahmen: %1$s",
            "Ausgedachte Situation, nicht aus einem echten Spiel \u2014 die Pr\u00fcfungen sind Faustregeln, kein echtes Ergebnis.",
            "Als N\u00e4chstes lernen:",
            "Gesperrt: %1$s",
            "Qualitative Pr\u00fcfung deiner aufgeschriebenen Prinzipien und Startaufstellung. Sie wei\u00df nicht, wo Ball oder Spieler im Spiel sind, und sagt nicht, wie wahrscheinlich ein Sieg ist. Echte Ergebnisse h\u00e4ngen von Spielerqualit\u00e4t, Fitness, Spielstand und Ausf\u00fchrung ab.",
            "In deinem Portfolio eingetragen",
            "Auf diesem Ger\u00e4t nicht gespeichert",
            "Ausw\u00e4hlen",
            "Spielmodell-Tafel. Noch keine Phase geladen.",
            "Spielmodell-Tafel, Phase %1$s",
            ", unsere Grundordnung %1$s",
            ", gegen %1$s",
            " In dieser Phase sind noch keine Prinzipien eingezeichnet.",
            " Prinzipien: %1$s",
            " Spieler %1$d ausgew\u00e4hlt",
            " Tippe auf einen Spieler, um ihn auszuw\u00e4hlen.",
    };

    static final int[] RES = {
            R.string.gls_back_create,
            R.string.gls_about_less,
            R.string.gls_about_more,
            R.string.gls_kicker,
            R.string.gls_title,
            R.string.gls_intro_open,
            R.string.gls_intro_closed,
            R.string.gls_tab_shape,
            R.string.gls_tab_principles,
            R.string.gls_tab_principles_count,
            R.string.gls_tab_test,
            R.string.gls_tab_sparring,
            R.string.gls_tab_sparring_count,
            R.string.gls_tab_simulate,
            R.string.gls_tab_selected,
            R.string.gls_shape_heading,
            R.string.gls_shape_drag_hint,
            R.string.gls_shape_opponent,
            R.string.gls_shape_reset,
            R.string.gls_player_role,
            R.string.gls_role_none,
            R.string.gls_player_done,
            R.string.gls_player_tap_hint,
            R.string.gls_principles_heading,
            R.string.gls_principles_empty_title,
            R.string.gls_principles_empty_body,
            R.string.gls_remove_title,
            R.string.gls_remove_body,
            R.string.gls_remove_confirm,
            R.string.gls_remove_keep,
            R.string.gls_remove_cd,
            R.string.gls_trigger_belongs,
            R.string.gls_add_principle,
            R.string.gls_test_heading,
            R.string.gls_test_intro,
            R.plurals.gls_test_groups,
            R.plurals.gls_test_groups,
            R.string.gls_run_one,
            R.string.gls_test_stored,
            R.string.gls_run_all,
            R.string.gls_record_assessed,
            R.plurals.gls_recorded_times,
            R.plurals.gls_recorded_times,
            R.string.gls_sparring_heading,
            R.string.gls_sparring_caption,
            R.string.gls_cleared,
            R.string.gls_reasoning_not_checked,
            R.string.gls_reasoning_line,
            R.string.gls_reasoning_missing,
            R.string.gls_reasoning_strong,
            R.string.gls_reasoning_partial,
            R.string.gls_reasoning_thin,
            R.string.gls_reasoning_check_cue,
            R.string.gls_reasoning_check_cost,
            R.string.gls_reasoning_check_change,
            R.string.gls_reasoning_check_opponent,
            R.string.gls_coach_thinking,
            R.string.gls_coach_challenge,
            R.string.gls_coach_byline,
            R.string.gls_ai_label,
            R.string.gls_followup_weakest,
            R.string.gls_followup_set_piece,
            R.string.gls_followup_phase,
            R.string.gls_coach_error_title,
            R.string.gls_try_again,
            R.string.gls_no_problems_title,
            R.string.gls_no_problems_body,
            R.string.gls_try_line,
            R.string.gls_next_level,
            R.string.gls_coach_challenge_online,
            R.string.gls_coach_busy_banner,
            R.string.gls_coach_unavailable,
            R.string.gls_simulate_heading,
            R.string.gls_simulate_intro,
            R.string.gls_ready,
            R.string.gls_not_ready,
            R.plurals.gls_blocking_issues,
            R.plurals.gls_blocking_issues,
            R.string.gls_principles_per_phase,
            R.plurals.gls_phase_report,
            R.plurals.gls_phase_report,
            R.string.gls_not_tested,
            R.string.gls_record_full_run,
            R.plurals.gls_lab_evidence,
            R.plurals.gls_lab_evidence,
            R.string.gls_open_trainer,
            R.string.gls_simulator_note,
            R.string.gls_assumptions,
            R.string.gls_authored_note,
            R.string.gls_study_next,
            R.string.gls_locked_lesson,
            R.string.gls_qualitative_note,
            R.string.gls_toast_recorded,
            R.string.gls_toast_not_saved,
            R.string.gls_choose,
            R.string.gls_board_no_phase,
            R.string.gls_board_phase,
            R.string.gls_board_shape,
            R.string.gls_board_against,
            R.string.gls_board_no_principles,
            R.string.gls_board_principles,
            R.string.gls_board_player_selected,
            R.string.gls_board_tap,
    };

    private GameLabScreenCopy() { }

    static String copy(boolean german, int index) {
        return german ? DE[index] : EN[index];
    }

    static String fmt(boolean german, int index, Object... args) {
        return String.format(Locale.ROOT, copy(german, index), args);
    }

    /** Phase tab names EN/DE (pp_phase_* via GameLabCopy). */
    static String[] phaseNames(boolean german) {
        String[] out = new String[GameLabEngine.PHASES.length];
        for (int i = 0; i < out.length; i++) {
            out[i] = GameLabCopy.phaseName(GameLabEngine.PHASES[i], german);
        }
        return out;
    }

    /** Trigger picker labels EN/DE, in GameLabEngine.TRIGGERS order. */
    static String[] triggerTexts(boolean german) {
        String[] out = new String[GameLabEngine.TRIGGERS.length];
        for (int i = 0; i < out.length; i++) {
            out[i] = GameLabCopy.triggerText(GameLabEngine.TRIGGERS[i], german);
        }
        return out;
    }

    /** Action picker labels EN/DE, in GameLabEngine.ACTIONS order. */
    static String[] actionTexts(boolean german) {
        String[] out = new String[GameLabEngine.ACTIONS.length];
        for (int i = 0; i < out.length; i++) {
            out[i] = GameLabCopy.actionText(GameLabEngine.ACTIONS[i], german);
        }
        return out;
    }

    /** Role picker labels EN/DE, in GameLabEngine.ROLES order. */
    static String[] roleTexts(boolean german) {
        String[] out = new String[GameLabEngine.ROLES.length];
        for (int i = 0; i < out.length; i++) {
            out[i] = GameLabCopy.roleText(GameLabEngine.ROLES[i], german);
        }
        return out;
    }

    /**
     * The sparring reasoning line EN/DE: same scoring and wording as
     * DecisionEngine.reasoningSummary (EN byte-identical), German
     * strength and missing-check names from this table. The check
     * ids stay canonical.
     */
    static String reasoningSummary(JSONObject checks, boolean german) {
        if (checks == null) return copy(german, C_REASONING_NOT_CHECKED);
        int score = 0;
        StringBuilder missing = new StringBuilder();
        for (int i = 0; i < DecisionEngine.REASONING_CHECKS.length; i++) {
            if (checks.optBoolean(DecisionEngine.REASONING_CHECKS[i])) score++;
            else {
                if (missing.length() > 0) missing.append("; ");
                missing.append(copy(german, C_REASONING_CHECK_CUE + i));
            }
        }
        int strength = score >= 4 ? C_REASONING_STRONG
                : score >= 2 ? C_REASONING_PARTIAL : C_REASONING_THIN;
        String line = fmt(german, C_REASONING_LINE, copy(german, strength), score);
        if (missing.length() > 0) line += fmt(german, C_REASONING_MISSING, missing.toString());
        return line + ".";
    }
}
