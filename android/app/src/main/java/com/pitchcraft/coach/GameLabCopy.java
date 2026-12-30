package com.pitchcraft.coach;

import java.util.Locale;

/**
 * GameLab findings/scenario-engine copy, EN/DE (27 Dec 2026): the
 * trigger/action/role/opponent vocabulary, principle text, cover
 * note, every validate/critique/flag finding, weakest-phase line,
 * next challenge, status/summary/verdict wording, run-step labels,
 * grounded notes and the GameScenarioEngine outcome/contradiction/
 * simulate texts. Pure logic has no Context, so the german-flag
 * overloads in GameLabEngine/GameScenarioEngine resolve from these
 * tables (the AnalysisConfidence pattern) via GameLabFindings; the
 * scenario catalogue texts live in GameLabScenarioCopy. The same
 * copy lives in strings_game_lab.xml (values / values-en /
 * values-de) for resource consumers, and
 * GameLabGermanStringsTest asserts table == resources per index,
 * EN exact, DE != EN, so the two cannot drift. EN mirrors the
 * former literals exactly, templates reproducing the former
 * concatenation. CHECKED_PERSONAL_USE German, du-form
 * (Spielaufbau, Gegenpressing, Restverteidigung,
 * Standardsituationen, Sechser). Stored/compared values (phase,
 * trigger, action, role and opponent ids, severities, statuses,
 * scenario ids, counts, ordering) are never localised; only
 * display copy is. Phase display names reuse
 * PracticalPortfolioCopy (pp_phase_*).
 */
final class GameLabCopy {

    static final int C_TRIGGER_BACK_PASS = 0;
    static final int C_TRIGGER_POOR_TOUCH = 1;
    static final int C_TRIGGER_WIDE_RECEIVER = 2;
    static final int C_TRIGGER_BALL_LOSS = 3;
    static final int C_TRIGGER_BALL_WON = 4;
    static final int C_TRIGGER_GOAL_KICK = 5;
    static final int C_TRIGGER_KEEPER_HOLDS = 6;
    static final int C_TRIGGER_OPPONENT_TURNS = 7;
    static final int C_TRIGGER_SET_PIECE_FOR = 8;
    static final int C_TRIGGER_SET_PIECE_AGAINST = 9;
    static final int C_TRIGGER_OPPONENT_OVERLOAD = 10;
    static final int C_ACTION_PRESS = 11;
    static final int C_ACTION_DROP_BLOCK = 12;
    static final int C_ACTION_OVERLOAD = 13;
    static final int C_ACTION_SWITCH_PLAY = 14;
    static final int C_ACTION_PLAY_THROUGH = 15;
    static final int C_ACTION_LONG_BALL = 16;
    static final int C_ACTION_COUNTER_PRESS = 17;
    static final int C_ACTION_REST_DEFENCE = 18;
    static final int C_ACTION_DIRECT_COUNTER = 19;
    static final int C_ACTION_HOLD_POSSESSION = 20;
    static final int C_ACTION_CROWD_BOX = 21;
    static final int C_ACTION_ZONAL_MARK = 22;
    static final int C_ACTION_MAN_MARK = 23;
    static final int C_ROLE_SWEEPER_KEEPER = 24;
    static final int C_ROLE_INVERTED_FB = 25;
    static final int C_ROLE_HOLDING_SIX = 26;
    static final int C_ROLE_BALL_WINNER = 27;
    static final int C_ROLE_FALSE_NINE = 28;
    static final int C_ROLE_WIDE_PLAYER = 29;
    static final int C_ROLE_PRESS_LEADER = 30;
    static final int C_ROLE_COVER_DEFENDER = 31;
    static final int C_ROLE_SET_PIECE_TAKER = 32;
    static final int C_ROLE_AERIAL_THREAT = 33;
    static final int C_OPP_HIGH_PRESS = 34;
    static final int C_OPP_LOW_BLOCK = 35;
    static final int C_OPP_COUNTER = 36;
    static final int C_OPP_POSSESSION = 37;
    static final int C_WEAKNESS_REST_DEFENCE = 38;
    static final int C_WEAKNESS_LONG_BALL = 39;
    static final int C_WEAKNESS_SWITCH_PLAY = 40;
    static final int C_WEAKNESS_DIRECT_COUNTER = 41;
    static final int C_PRESET_POSSESSION = 42;
    static final int C_PRESET_COUNTER = 43;
    static final int C_PRESET_PRESS = 44;
    static final int C_PRINCIPLE_TEXT = 45;
    static final int C_COVER_ROLE_DESC = 46;
    static final int C_COVER_NOTE_SUFFIX = 47;
    static final int C_FLAG_CONFLICT_TITLE = 48;
    static final int C_FLAG_CONFLICT_WHY = 49;
    static final int C_FLAG_CONFLICT_TRY = 50;
    static final int C_FLAG_SPOT_TITLE = 51;
    static final int C_FLAG_SPOT_WHY = 52;
    static final int C_FLAG_SPOT_TRY = 53;
    static final int C_FLAG_WRONG_PHASE_TITLE = 54;
    static final int C_FLAG_WRONG_PHASE_WHY = 55;
    static final int C_FLAG_WRONG_PHASE_TRY = 56;
    static final int C_FLAG_WRONG_PHASE_SUMMARY_ONE = 57;
    static final int C_FLAG_WRONG_PHASE_SUMMARY_MANY = 58;
    static final int C_FLAG_WRONG_PHASE_SUMMARY_WHY = 59;
    static final int C_FLAG_WRONG_PHASE_SUMMARY_TRY = 60;
    static final int C_FLAG_ROLE_TITLE = 61;
    static final int C_FLAG_ROLE_WHY_NOT_KEEPER = 62;
    static final int C_FLAG_ROLE_WHY_KEEPER = 63;
    static final int C_FLAG_ROLE_TRY_KEEPER = 64;
    static final int C_FLAG_ROLE_TRY_OUTFIELD = 65;
    static final int C_VALIDATE_EMPTY_TITLE = 66;
    static final int C_VALIDATE_EMPTY_WHY = 67;
    static final int C_VALIDATE_EMPTY_TRY = 68;
    static final int C_VALIDATE_NO_PRINCIPLES_TITLE = 69;
    static final int C_VALIDATE_NO_PRINCIPLES_WHY = 70;
    static final int C_VALIDATE_NO_PRINCIPLES_TRY = 71;
    static final int C_SET_PIECE_PLAN_TITLE = 72;
    static final int C_SET_PIECE_PLAN_WHY = 73;
    static final int C_SET_PIECE_PLAN_TRY = 74;
    static final int C_CRITIQUE_PRESS_DROP_TITLE = 75;
    static final int C_CRITIQUE_PRESS_DROP_WHY = 76;
    static final int C_CRITIQUE_PRESS_DROP_TRY = 77;
    static final int C_CRITIQUE_PRESS_COVER_TITLE = 78;
    static final int C_CRITIQUE_PRESS_COVER_WHY = 79;
    static final int C_CRITIQUE_PRESS_COVER_TRY = 80;
    static final int C_CRITIQUE_SINGLE_BUILDUP_TITLE = 81;
    static final int C_CRITIQUE_SINGLE_BUILDUP_WHY = 82;
    static final int C_CRITIQUE_SINGLE_BUILDUP_TRY = 83;
    static final int C_CRITIQUE_PRESS_CUE_TITLE = 84;
    static final int C_CRITIQUE_PRESS_CUE_WHY = 85;
    static final int C_CRITIQUE_PRESS_CUE_TRY = 86;
    static final int C_CRITIQUE_COVER_ADVANCED_TITLE = 87;
    static final int C_CRITIQUE_COVER_ADVANCED_TRY = 88;
    static final int C_CRITIQUE_EMPTY_CORE_TITLE = 89;
    static final int C_CRITIQUE_EMPTY_CORE_WHY = 90;
    static final int C_CRITIQUE_EMPTY_CORE_TRY = 91;
    static final int C_CRITIQUE_WEAKEST_TITLE = 92;
    static final int C_CRITIQUE_WEAKEST_TRY = 93;
    static final int C_CRITIQUE_NO_PASS_TITLE = 94;
    static final int C_CRITIQUE_NO_PASS_WHY_ONE = 95;
    static final int C_CRITIQUE_NO_PASS_WHY_MANY = 96;
    static final int C_CRITIQUE_NO_PASS_TRY = 97;
    static final int C_CRITIQUE_OPP_WEAKNESS_TITLE = 98;
    static final int C_CRITIQUE_OPP_WEAKNESS_WHY = 99;
    static final int C_CRITIQUE_OPP_WEAKNESS_TRY = 100;
    static final int C_WEAKEST_NONE = 101;
    static final int C_WEAKEST_LINE_ONE = 102;
    static final int C_WEAKEST_LINE_MANY = 103;
    static final int C_WEAKEST_SUFFIX_NONE = 104;
    static final int C_WEAKEST_SUFFIX_ONE = 105;
    static final int C_WEAKEST_SUFFIX_MANY = 106;
    static final int C_NEXT_CHALLENGE = 107;
    static final int C_STATUS_NA = 108;
    static final int C_STATUS_COVERED = 109;
    static final int C_STATUS_PARTIAL = 110;
    static final int C_STATUS_EXPOSED = 111;
    static final int C_SUMMARY_COVERED = 112;
    static final int C_SUMMARY_LINE = 113;
    static final int C_SUMMARY_BLOCKING_NONE = 114;
    static final int C_SUMMARY_BLOCKING_ONE = 115;
    static final int C_SUMMARY_BLOCKING_MANY = 116;
    static final int C_VERDICT_NA = 117;
    static final int C_VERDICT_PASSED = 118;
    static final int C_VERDICT_COVERED_BLOCKED_ONE = 119;
    static final int C_VERDICT_COVERED_BLOCKED_MANY = 120;
    static final int C_VERDICT_PARTIAL = 121;
    static final int C_VERDICT_EXPOSED = 122;
    static final int C_STEP_SITUATION = 123;
    static final int C_STEP_APPLIES = 124;
    static final int C_GROUNDED_NONE = 125;
    static final int C_GROUNDED_HT = 126;
    static final int C_IMMEDIATE_PRESS = 127;
    static final int C_IMMEDIATE_DROP_BLOCK = 128;
    static final int C_IMMEDIATE_OVERLOAD = 129;
    static final int C_IMMEDIATE_SWITCH_PLAY = 130;
    static final int C_IMMEDIATE_PLAY_THROUGH = 131;
    static final int C_IMMEDIATE_LONG_BALL = 132;
    static final int C_IMMEDIATE_COUNTER_PRESS = 133;
    static final int C_IMMEDIATE_REST_DEFENCE = 134;
    static final int C_IMMEDIATE_DIRECT_COUNTER = 135;
    static final int C_IMMEDIATE_HOLD_POSSESSION = 136;
    static final int C_IMMEDIATE_CROWD_BOX = 137;
    static final int C_IMMEDIATE_ZONAL_MARK = 138;
    static final int C_IMMEDIATE_MAN_MARK = 139;
    static final int C_REACTION_HIGH_PRESS_PRESS = 140;
    static final int C_REACTION_HIGH_PRESS_PATIENT = 141;
    static final int C_REACTION_HIGH_PRESS_DIRECT = 142;
    static final int C_REACTION_HIGH_PRESS_COMPACT = 143;
    static final int C_REACTION_LOW_BLOCK_PRESS = 144;
    static final int C_REACTION_LOW_BLOCK_PATIENT = 145;
    static final int C_REACTION_LOW_BLOCK_DIRECT = 146;
    static final int C_REACTION_LOW_BLOCK_COMPACT = 147;
    static final int C_REACTION_COUNTER_PRESS = 148;
    static final int C_REACTION_COUNTER_PATIENT = 149;
    static final int C_REACTION_COUNTER_DIRECT = 150;
    static final int C_REACTION_COUNTER_COMPACT = 151;
    static final int C_REACTION_POSSESSION_PRESS = 152;
    static final int C_REACTION_POSSESSION_PATIENT = 153;
    static final int C_REACTION_POSSESSION_DIRECT = 154;
    static final int C_REACTION_POSSESSION_COMPACT = 155;
    static final int C_OUTCOME_NOTE_ANSWERED = 156;
    static final int C_OUTCOME_NOTE_OTHER = 157;
    static final int C_OUTCOME_NOTE_NONE = 158;
    static final int C_OUTCOME_REACTION_EXPLOITS = 159;
    static final int C_CONTRADICTIONS_EMPTY_DETAIL = 160;
    static final int C_TENSION_TITLE = 161;
    static final int C_TENSION_DETAIL = 162;
    static final int C_SIMULATE_REFUSAL = 163;

    static final String[] EN = {
            "opponent plays a back pass",
            "opponent has a poor touch",
            "ball goes to a wide player",
            "we lose the ball",
            "we win the ball",
            "goal kick",
            "keeper holds the ball",
            "opponent turns towards goal",
            "we win a set piece",
            "they win a set piece",
            "opponent overloads one side",
            "press the ball",
            "drop into a low block",
            "overload the ball side",
            "switch play",
            "play through the lines",
            "go long to a target",
            "counter-press",
            "keep rest defence",
            "counter directly",
            "keep the ball",
            "crowd the box",
            "defend zonally",
            "mark man to man",
            "Sweeper keeper",
            "Inverted full-back",
            "Holding six",
            "Ball-winning midfielder",
            "False nine",
            "Wide threat",
            "Press leader",
            "Cover defender",
            "Set-piece taker",
            "Aerial threat",
            "High-press team",
            "Low block",
            "Counter-attacking",
            "Possession team",
            "rest defence",
            "long balls",
            "switches of play",
            "direct counters",
            "Possession",
            "Counter-attack",
            "High press",
            "When %1$s: %2$s.",
            "Player %1$d has the %2$s role in %3$s",
            "%1$s but starts in an advanced position in this shape. The app does not know where the ball is, so it cannot count this as cover.",
            "One trigger, two different answers in %1$s",
            "When %1$s, your model says both %2$s. Players cannot follow two answers to the same cue.",
            "Keep one answer per trigger; give the other answer its own trigger.",
            "Players %1$s and %2$s start on the same spot in %3$s",
            "Two players cannot stand on the same spot; the shape is impossible as drawn.",
            "Drag one of them apart.",
            "A principle in the wrong phase",
            "When %1$s in %2$s: %3$s. That moment cannot happen in this phase — it belongs in %4$s.",
            "Move it to %1$s.",
            "%1$d principle in %2$s use a trigger that cannot happen there",
            "%1$d principles in %2$s use a trigger that cannot happen there",
            "A trigger about a moment from another phase sits in %1$s, so the principle never fires where it is written.",
            "Move each one to the phase its trigger belongs in — the Simulate tab lists them.",
            "Role on the wrong kind of player",
            "%1$s is set on player %2$s in %3$s, who is not the keeper.",
            "%1$s is set on player %2$s in %3$s, who is the keeper.",
            "Give this role to player 1, the keeper.",
            "Give this role to an outfield player.",
            "No model yet",
            "No principles in any phase and every phase still sits in the 4-3-3 default shape, so there is nothing to test or simulate.",
            "Add at least one principle with a trigger to build-up and defence.",
            "No principles in %1$s",
            "This phase has no written answer; players improvise when it arrives.",
            "Add one trigger and one action for this phase.",
            "No set-piece plan",
            "Set pieces decide tight games and your model says nothing about them, for or against.",
            "Add one principle to the Set pieces phase, for and against.",
            "Press and drop block both set in defence",
            "Players cannot follow two opposite triggers at once; the team splits into two lines.",
            "Pick one default and give the other a specific trigger, e.g. press only after a back pass.",
            "Pressing with no declared cover",
            "If the press is bypassed, few players remain behind the ball and counters become shots.",
            "Add a rest defence principle in the attack phase or give a player the holding six or cover defender role.",
            "Single build-up idea",
            "Against a strong press you have no second option.",
            "Add a bypass principle for when the press is high.",
            "Press has no opponent cue",
            "Your press is tied only to your own ball loss or win. Players then do not know which opponent moment to jump on.",
            "Tie the press to an opponent moment such as a back pass or a poor touch.",
            "Cover role on an advanced starting position",
            "Give the role to a player who starts deeper, or add a rest defence principle.",
            "Empty core phases",
            "Build-up and defence define identity; without them there is nothing to test.",
            "Add at least one principle with a trigger to each.",
            "Weakest phase: %1$s",
            "Test %1$s against its situations, then add one principle for the check that fails first.",
            "%1$s has principles but no assessed pass yet",
            "You have written %1$d principle in %2$s, but none of the %3$d checks in the situations that test it pass — the writing is untested.",
            "You have written %1$d principles in %2$s, but none of the %3$d checks in the situations that test it pass — the writing is untested.",
            "Run the %1$s situations and change one principle at a time until one passes.",
            "No plan for %1$s weakness",
            "This opponent is vulnerable to %1$s and your model never uses it.",
            "Add a principle using %1$s and re-run the stress test.",
            "No phase is weakest: every phase answers the situations that test it — the gap, if there is one, is in what the situations do not test.",
            "Weakest phase: %1$s — %2$d check unanswered across the situations that test it%3$s.",
            "Weakest phase: %1$s — %2$d checks unanswered across the situations that test it%3$s.",
            ", and no principles written there",
            ", with %1$d principle written",
            ", with %1$d principles written",
            "Your sparring flags are clear. Now defend this: %1$s",
            "Not tested: does not apply to your model",
            "Answered on paper",
            "Partly answered",
            "No answer in your model yet",
            "Covered",
            "%1$s · %2$d/%3$d checks%4$s",
            " · no blocking issues",
            " · %1$d blocking issue",
            " · %1$d blocking issues",
            "Not tested: this situation does not apply to the model.",
            "Passed: the model answers this situation and has no blocking issue.",
            "Answered on paper, but the model has %1$d blocking issue — fix those first.",
            "Answered on paper, but the model has %1$d blocking issues — fix those first.",
            "Partly answered: %1$d of %2$d checks have no answer yet.",
            "No answer in the model yet.",
            "Situation",
            "Does this apply to your model?",
            "Authored situation, not drawn from a real match.",
            "Grounded in France v Croatia, World Cup final 2018 (half-time 2-1) (StatsBomb open data).",
            "You win the ball high, but the players behind the presser are left exposed.",
            "You protect the space behind your line, but the opponent keeps the ball.",
            "Numbers on the ball side win the first pass, but the far side is thinner.",
            "The ball reaches the far side, where the defence has to shift.",
            "You break their first line when the pass is on; a bad pass gives the ball back in the middle.",
            "You skip the first line, but the duel is often a coin toss.",
            "You try to win the ball back in seconds, while cover may still be moving.",
            "Players stay back, so a lost ball is safer but slower to win back.",
            "You use the space before their shape sets, with fewer players forward.",
            "You keep the ball and wear them down, but you give them time to set up.",
            "More players in the box give more chances to shoot, but less cover on the counter.",
            "Defenders hold areas, so runners can be handed on, but gaps open between zones.",
            "Each attacker has a defender, so one run can pull a defender out of position.",
            "They press with you, so the next pass is forced into the same channel.",
            "They keep their press on and aim to cut out the next pass.",
            "They drop their line to win the second ball.",
            "They hold their high line and press the first pass.",
            "They sit deeper and let your press run into the block.",
            "They stay compact and wait for a loose pass in front of them.",
            "They win the header and keep the block shape.",
            "They stay in shape and offer no gaps to attack.",
            "They break through the gap you leave when pressing.",
            "They drop off and look for a fast break when you lose the ball.",
            "They take the chance to counter at pace.",
            "They keep a fast forward ready for the space behind you.",
            "They play around your press with short passes.",
            "They keep the ball and circulate until you move out of shape.",
            "They keep their line and wait for you to come back.",
            "They keep the ball and take their time in build-up.",
            "Your model gives this answer to this trigger.",
            "Your model says %1$s here instead.",
            "Your model has no answer to this trigger in this phase, so players improvise.",
            "This is a known weakness of the %1$s, so the action works against them.",
            "No principles in any phase, so there is nothing to check.",
            "Mixed philosophy across phases",
            "You keep the ball in attack but go direct the moment you win it. Players switch philosophy at the first turnover.",
            "Fix the blocking issues and add principles to build-up and defence first.",
    };

    static final String[] DE = {
            "Gegner spielt einen Rückpass",
            "Gegner hat eine schlechte Ballannahme",
            "Ball geht zu einem Spieler außen",
            "wir verlieren den Ball",
            "wir gewinnen den Ball",
            "Abstoß",
            "Torwart hält den Ball",
            "Gegner dreht sich zum Tor",
            "wir gewinnen eine Standardsituation",
            "sie gewinnen eine Standardsituation",
            "Gegner überlädt eine Seite",
            "den Ball pressen",
            "in einen tiefen Block fallen",
            "die Ballseite überladen",
            "das Spiel verlagern",
            "durch die Linien spielen",
            "lang auf einen Zielspieler spielen",
            "Gegenpressing spielen",
            "Restverteidigung halten",
            "direkt kontern",
            "den Ball halten",
            "den Strafraum besetzen",
            "im Raum verteidigen",
            "Mann gegen Mann decken",
            "Mitspielender Torwart",
            "Einrückender Außenverteidiger",
            "Sechser",
            "Balleroberer im Mittelfeld",
            "Falsche Neun",
            "Flügelspieler",
            "Anführer des Pressings",
            "Absichernder Verteidiger",
            "Schütze für Standardsituationen",
            "Kopfballstarker Spieler",
            "Mannschaft mit hohem Pressing",
            "Tiefer Block",
            "Kontermannschaft",
            "Ballbesitzmannschaft",
            "Restverteidigung",
            "lange Bälle",
            "Seitenwechsel",
            "direkte Konter",
            "Ballbesitz",
            "Konter",
            "Hohes Pressing",
            "Wenn %1$s: %2$s.",
            "Spieler %1$d hat die Rolle %2$s in Phase %3$s",
            "%1$s, startet aber in dieser Formation auf einer vorgerückten Position. Die App weiß nicht, wo der Ball ist, also kann sie das nicht als Absicherung zählen.",
            "Phase %1$s: ein Auslöser, zwei verschiedene Antworten",
            "Wenn %1$s, sagt dein Modell beides: %2$s. Spieler können nicht zwei Antworten auf dasselbe Signal befolgen.",
            "Behalte eine Antwort pro Auslöser; gib der anderen Antwort einen eigenen Auslöser.",
            "Phase %3$s: Spieler %1$s und %2$s starten auf demselben Punkt",
            "Zwei Spieler können nicht auf demselben Punkt stehen; die Formation ist so gezeichnet unmöglich.",
            "Ziehe einen der beiden auseinander.",
            "Ein Prinzip in der falschen Phase",
            "Phase %2$s, wenn %1$s: %3$s. Dieser Moment kann in dieser Phase nicht vorkommen — er gehört in %4$s.",
            "Verschiebe es in die Phase %1$s.",
            "Phase %2$s: %1$d Prinzip nutzt einen Auslöser, der dort nicht vorkommen kann",
            "Phase %2$s: %1$d Prinzipien nutzen Auslöser, die dort nicht vorkommen können",
            "Ein Auslöser für einen Moment aus einer anderen Phase steht in Phase %1$s, also greift das Prinzip nie dort, wo es geschrieben steht.",
            "Verschiebe jedes in die Phase, zu der sein Auslöser gehört — der Reiter Simulate listet sie auf.",
            "Rolle beim falschen Spielertyp",
            "Phase %3$s: %1$s ist bei Spieler %2$s gesetzt, der nicht der Torwart ist.",
            "Phase %3$s: %1$s ist bei Spieler %2$s gesetzt, der der Torwart ist.",
            "Gib diese Rolle Spieler 1, dem Torwart.",
            "Gib diese Rolle einem Feldspieler.",
            "Noch kein Modell",
            "Keine Prinzipien in irgendeiner Phase und jede Phase steht noch in der Standardformation 4-3-3, also gibt es nichts zu testen oder zu simulieren.",
            "Füge Spielaufbau und Verteidigen jeweils mindestens ein Prinzip mit einem Auslöser hinzu.",
            "Phase %1$s: keine Prinzipien",
            "Diese Phase hat keine geschriebene Antwort; die Spieler improvisieren, wenn sie eintritt.",
            "Füge für diese Phase einen Auslöser und eine Aktion hinzu.",
            "Kein Plan für Standardsituationen",
            "Standardsituationen entscheiden enge Spiele und dein Modell sagt nichts dazu, weder dafür noch dagegen.",
            "Füge der Phase Standardsituationen ein Prinzip hinzu, dafür und dagegen.",
            "Pressen und tiefer Block sind beide für die Phase Verteidigen gesetzt",
            "Spieler können nicht zwei entgegengesetzten Auslösern gleichzeitig folgen; die Mannschaft zerfällt in zwei Ketten.",
            "Wähle eine Standardeinstellung und gib der anderen einen bestimmten Auslöser, z. B. nur nach einem Rückpass pressen.",
            "Pressen ohne erklärte Absicherung",
            "Wird das Pressing überspielt, bleiben wenige Spieler hinter dem Ball und Konter werden zu Schüssen.",
            "Füge ein Prinzip zur Restverteidigung in der Phase Angriff hinzu oder gib einem Spieler die Rolle Sechser oder absichernder Verteidiger.",
            "Nur eine Idee im Spielaufbau",
            "Gegen ein starkes Pressing hast du keine zweite Option.",
            "Füge ein Prinzip zum Überspielen hinzu, wenn das Pressing hoch steht.",
            "Pressing ohne Signal des Gegners",
            "Dein Pressing hängt nur an deinem eigenen Ballverlust oder Ballgewinn. Die Spieler wissen dann nicht, auf welchen Moment des Gegners sie anspringen sollen.",
            "Binde das Pressing an einen Moment des Gegners wie einen Rückpass oder eine schlechte Ballannahme.",
            "Absicherungsrolle auf einer vorgerückten Startposition",
            "Gib die Rolle einem Spieler, der tiefer startet, oder füge ein Prinzip zur Restverteidigung hinzu.",
            "Leere Kernphasen",
            "Spielaufbau und Verteidigen bestimmen die Identität; ohne sie gibt es nichts zu testen.",
            "Füge jeder Phase mindestens ein Prinzip mit einem Auslöser hinzu.",
            "Schwächste Phase: %1$s",
            "Teste Phase %1$s gegen ihre Situationen und füge dann ein Prinzip für die Prüfung hinzu, die zuerst scheitert.",
            "Phase %1$s hat Prinzipien, aber noch keine bestandene Prüfung",
            "Du hast %1$d Prinzip in Phase %2$s geschrieben, aber keine der %3$d Prüfungen in den Situationen, die sie testen, besteht — das Geschriebene ist ungetestet.",
            "Du hast %1$d Prinzipien in Phase %2$s geschrieben, aber keine der %3$d Prüfungen in den Situationen, die sie testen, besteht — das Geschriebene ist ungetestet.",
            "Führe die Situationen der Phase %1$s aus und ändere jeweils ein Prinzip, bis eines besteht.",
            "Kein Plan gegen die Schwäche (%1$s)",
            "Dieser Gegner hat eine Schwäche: %1$s. Dein Modell nutzt sie nie.",
            "Füge ein Prinzip hinzu (%1$s) und wiederhole den Belastungstest.",
            "Keine Phase ist die schwächste: Jede Phase beantwortet die Situationen, die sie testen — die Lücke liegt, wenn überhaupt, in dem, was die Situationen nicht testen.",
            "Schwächste Phase: %1$s — %2$d Prüfung unbeantwortet in den Situationen, die sie testen%3$s.",
            "Schwächste Phase: %1$s — %2$d Prüfungen unbeantwortet in den Situationen, die sie testen%3$s.",
            ", und dort sind keine Prinzipien geschrieben",
            ", mit %1$d geschriebenem Prinzip",
            ", mit %1$d geschriebenen Prinzipien",
            "Deine Sparring-Hinweise sind erledigt. Verteidige jetzt dies: %1$s",
            "Nicht getestet: trifft auf dein Modell nicht zu",
            "Auf dem Papier beantwortet",
            "Teilweise beantwortet",
            "Noch keine Antwort in deinem Modell",
            "Abgedeckt",
            "%1$s · %2$d/%3$d Prüfungen%4$s",
            " · keine blockierenden Probleme",
            " · %1$d blockierendes Problem",
            " · %1$d blockierende Probleme",
            "Nicht getestet: Diese Situation trifft auf das Modell nicht zu.",
            "Bestanden: Das Modell beantwortet diese Situation und hat kein blockierendes Problem.",
            "Auf dem Papier beantwortet, aber das Modell hat %1$d blockierendes Problem — behebe das zuerst.",
            "Auf dem Papier beantwortet, aber das Modell hat %1$d blockierende Probleme — behebe diese zuerst.",
            "Teilweise beantwortet: %1$d von %2$d Prüfungen haben noch keine Antwort.",
            "Noch keine Antwort im Modell.",
            "Die Situation",
            "Trifft das auf dein Modell zu?",
            "Verfasste Situation, nicht aus einem echten Spiel übernommen.",
            "Gestützt auf Frankreich gegen Kroatien, WM-Finale 2018 (Halbzeit 2-1) (StatsBomb open data).",
            "Du gewinnst den Ball hoch, aber die Spieler hinter dem Pressingspieler bleiben offen.",
            "Du schützt den Raum hinter deiner Kette, aber der Gegner behält den Ball.",
            "Die Überzahl auf der Ballseite gewinnt den ersten Pass, aber die andere Seite ist dünner besetzt.",
            "Der Ball erreicht die andere Seite, wo die Abwehr verschieben muss.",
            "Du brichst ihre erste Linie, wenn der Pass möglich ist; ein schlechter Pass gibt den Ball in der Mitte zurück.",
            "Du überspringst die erste Linie, aber der Zweikampf ist oft ein Münzwurf.",
            "Du versuchst, den Ball in Sekunden zurückzugewinnen, während die Absicherung noch in Bewegung sein kann.",
            "Spieler bleiben hinten, also ist ein Ballverlust sicherer, aber langsamer zurückzugewinnen.",
            "Du nutzt den Raum, bevor ihre Ordnung steht, mit weniger Spielern vorne.",
            "Du hältst den Ball und ermüdest sie, gibst ihnen aber Zeit, sich zu formieren.",
            "Mehr Spieler im Strafraum geben mehr Schusschancen, aber weniger Absicherung beim Konter.",
            "Verteidiger halten Räume, also können Läufer übergeben werden, aber zwischen den Zonen öffnen sich Lücken.",
            "Jeder Angreifer hat einen Verteidiger, also kann ein Lauf einen Verteidiger aus seiner Position ziehen.",
            "Sie pressen mit dir, also wird der nächste Pass in denselben Kanal gezwungen.",
            "Sie halten ihr Pressing aufrecht und wollen den nächsten Pass abfangen.",
            "Sie lassen ihre Kette fallen, um den zweiten Ball zu gewinnen.",
            "Sie halten ihre hohe Linie und pressen den ersten Pass.",
            "Sie stehen tiefer und lassen dein Pressing in den Block laufen.",
            "Sie bleiben kompakt und warten auf einen ungenauen Pass vor ihnen.",
            "Sie gewinnen das Kopfballduell und halten die Blockformation.",
            "Sie bleiben in ihrer Ordnung und bieten keine Lücken zum Angreifen.",
            "Sie brechen durch die Lücke, die du beim Pressen lässt.",
            "Sie fallen zurück und suchen den schnellen Konter, wenn du den Ball verlierst.",
            "Sie nutzen die Chance, mit Tempo zu kontern.",
            "Sie halten einen schnellen Stürmer für den Raum hinter dir bereit.",
            "Sie spielen mit kurzen Pässen um dein Pressing herum.",
            "Sie halten den Ball und lassen ihn laufen, bis du deine Ordnung verlässt.",
            "Sie halten ihre Linie und warten, bis du zurückkommst.",
            "Sie halten den Ball und lassen sich im Spielaufbau Zeit.",
            "Dein Modell gibt diese Antwort auf diesen Auslöser.",
            "Dein Modell sagt hier stattdessen: %1$s.",
            "Dein Modell hat keine Antwort auf diesen Auslöser in dieser Phase, also improvisieren die Spieler.",
            "Das ist eine bekannte Schwäche dieser Mannschaft (%1$s), also funktioniert die Aktion gegen sie.",
            "Keine Prinzipien in irgendeiner Phase, also gibt es nichts zu prüfen.",
            "Gemischte Philosophie über die Phasen hinweg",
            "Du hältst den Ball im Angriff, spielst aber direkt, sobald du ihn gewinnst. Die Spieler wechseln die Philosophie beim ersten Ballwechsel.",
            "Behebe zuerst die blockierenden Probleme und füge Prinzipien für Spielaufbau und Verteidigen hinzu.",
    };

    static final int[] RES = {
            R.string.gl_trigger_back_pass,
            R.string.gl_trigger_poor_touch,
            R.string.gl_trigger_wide_receiver,
            R.string.gl_trigger_ball_loss,
            R.string.gl_trigger_ball_won,
            R.string.gl_trigger_goal_kick,
            R.string.gl_trigger_keeper_holds,
            R.string.gl_trigger_opponent_turns,
            R.string.gl_trigger_set_piece_for,
            R.string.gl_trigger_set_piece_against,
            R.string.gl_trigger_opponent_overload,
            R.string.gl_action_press,
            R.string.gl_action_drop_block,
            R.string.gl_action_overload,
            R.string.gl_action_switch_play,
            R.string.gl_action_play_through,
            R.string.gl_action_long_ball,
            R.string.gl_action_counter_press,
            R.string.gl_action_rest_defence,
            R.string.gl_action_direct_counter,
            R.string.gl_action_hold_possession,
            R.string.gl_action_crowd_box,
            R.string.gl_action_zonal_mark,
            R.string.gl_action_man_mark,
            R.string.gl_role_sweeper_keeper,
            R.string.gl_role_inverted_fb,
            R.string.gl_role_holding_six,
            R.string.gl_role_ball_winner,
            R.string.gl_role_false_nine,
            R.string.gl_role_wide_player,
            R.string.gl_role_press_leader,
            R.string.gl_role_cover_defender,
            R.string.gl_role_set_piece_taker,
            R.string.gl_role_aerial_threat,
            R.string.gl_opp_high_press,
            R.string.gl_opp_low_block,
            R.string.gl_opp_counter,
            R.string.gl_opp_possession,
            R.string.gl_weakness_rest_defence,
            R.string.gl_weakness_long_ball,
            R.string.gl_weakness_switch_play,
            R.string.gl_weakness_direct_counter,
            R.string.gl_preset_possession,
            R.string.gl_preset_counter,
            R.string.gl_preset_press,
            R.string.gl_principle_text,
            R.string.gl_cover_role_desc,
            R.string.gl_cover_note_suffix,
            R.string.gl_flag_conflict_title,
            R.string.gl_flag_conflict_why,
            R.string.gl_flag_conflict_try,
            R.string.gl_flag_spot_title,
            R.string.gl_flag_spot_why,
            R.string.gl_flag_spot_try,
            R.string.gl_flag_wrong_phase_title,
            R.string.gl_flag_wrong_phase_why,
            R.string.gl_flag_wrong_phase_try,
            R.string.gl_flag_wrong_phase_summary_one,
            R.string.gl_flag_wrong_phase_summary_many,
            R.string.gl_flag_wrong_phase_summary_why,
            R.string.gl_flag_wrong_phase_summary_try,
            R.string.gl_flag_role_title,
            R.string.gl_flag_role_why_not_keeper,
            R.string.gl_flag_role_why_keeper,
            R.string.gl_flag_role_try_keeper,
            R.string.gl_flag_role_try_outfield,
            R.string.gl_validate_empty_title,
            R.string.gl_validate_empty_why,
            R.string.gl_validate_empty_try,
            R.string.gl_validate_no_principles_title,
            R.string.gl_validate_no_principles_why,
            R.string.gl_validate_no_principles_try,
            R.string.gl_set_piece_plan_title,
            R.string.gl_set_piece_plan_why,
            R.string.gl_set_piece_plan_try,
            R.string.gl_critique_press_drop_title,
            R.string.gl_critique_press_drop_why,
            R.string.gl_critique_press_drop_try,
            R.string.gl_critique_press_cover_title,
            R.string.gl_critique_press_cover_why,
            R.string.gl_critique_press_cover_try,
            R.string.gl_critique_single_buildup_title,
            R.string.gl_critique_single_buildup_why,
            R.string.gl_critique_single_buildup_try,
            R.string.gl_critique_press_cue_title,
            R.string.gl_critique_press_cue_why,
            R.string.gl_critique_press_cue_try,
            R.string.gl_critique_cover_advanced_title,
            R.string.gl_critique_cover_advanced_try,
            R.string.gl_critique_empty_core_title,
            R.string.gl_critique_empty_core_why,
            R.string.gl_critique_empty_core_try,
            R.string.gl_critique_weakest_title,
            R.string.gl_critique_weakest_try,
            R.string.gl_critique_no_pass_title,
            R.string.gl_critique_no_pass_why_one,
            R.string.gl_critique_no_pass_why_many,
            R.string.gl_critique_no_pass_try,
            R.string.gl_critique_opp_weakness_title,
            R.string.gl_critique_opp_weakness_why,
            R.string.gl_critique_opp_weakness_try,
            R.string.gl_weakest_none,
            R.string.gl_weakest_line_one,
            R.string.gl_weakest_line_many,
            R.string.gl_weakest_suffix_none,
            R.string.gl_weakest_suffix_one,
            R.string.gl_weakest_suffix_many,
            R.string.gl_next_challenge,
            R.string.gl_status_na,
            R.string.gl_status_covered,
            R.string.gl_status_partial,
            R.string.gl_status_exposed,
            R.string.gl_summary_covered,
            R.string.gl_summary_line,
            R.string.gl_summary_blocking_none,
            R.string.gl_summary_blocking_one,
            R.string.gl_summary_blocking_many,
            R.string.gl_verdict_na,
            R.string.gl_verdict_passed,
            R.string.gl_verdict_covered_blocked_one,
            R.string.gl_verdict_covered_blocked_many,
            R.string.gl_verdict_partial,
            R.string.gl_verdict_exposed,
            R.string.gl_step_situation,
            R.string.gl_step_applies,
            R.string.gl_grounded_none,
            R.string.gl_grounded_ht,
            R.string.gl_immediate_press,
            R.string.gl_immediate_drop_block,
            R.string.gl_immediate_overload,
            R.string.gl_immediate_switch_play,
            R.string.gl_immediate_play_through,
            R.string.gl_immediate_long_ball,
            R.string.gl_immediate_counter_press,
            R.string.gl_immediate_rest_defence,
            R.string.gl_immediate_direct_counter,
            R.string.gl_immediate_hold_possession,
            R.string.gl_immediate_crowd_box,
            R.string.gl_immediate_zonal_mark,
            R.string.gl_immediate_man_mark,
            R.string.gl_reaction_high_press_press,
            R.string.gl_reaction_high_press_patient,
            R.string.gl_reaction_high_press_direct,
            R.string.gl_reaction_high_press_compact,
            R.string.gl_reaction_low_block_press,
            R.string.gl_reaction_low_block_patient,
            R.string.gl_reaction_low_block_direct,
            R.string.gl_reaction_low_block_compact,
            R.string.gl_reaction_counter_press,
            R.string.gl_reaction_counter_patient,
            R.string.gl_reaction_counter_direct,
            R.string.gl_reaction_counter_compact,
            R.string.gl_reaction_possession_press,
            R.string.gl_reaction_possession_patient,
            R.string.gl_reaction_possession_direct,
            R.string.gl_reaction_possession_compact,
            R.string.gl_outcome_note_answered,
            R.string.gl_outcome_note_other,
            R.string.gl_outcome_note_none,
            R.string.gl_outcome_reaction_exploits,
            R.string.gl_contradictions_empty_detail,
            R.string.gl_tension_title,
            R.string.gl_tension_detail,
            R.string.gl_simulate_refusal,
    };

    private GameLabCopy() { }

    static String copy(boolean german, int index) {
        return german ? DE[index] : EN[index];
    }

    static String fmt(boolean german, int index, Object... args) {
        return String.format(Locale.ROOT, copy(german, index), args);
    }

    /** Phase display name EN/DE (pp_phase_* via PracticalPortfolioCopy). */
    static String phaseName(String phase, boolean german) {
        return PracticalPortfolioCopy.phaseName(phase, german);
    }

    static String triggerText(String trigger, boolean german) {
        int i = GameLabEngine.indexOf(GameLabEngine.TRIGGERS, trigger);
        return i < 0 ? trigger : copy(german, C_TRIGGER_BACK_PASS + i);
    }

    static String actionText(String action, boolean german) {
        int i = GameLabEngine.indexOf(GameLabEngine.ACTIONS, action);
        return i < 0 ? action : copy(german, C_ACTION_PRESS + i);
    }

    static String roleText(String role, boolean german) {
        int i = GameLabEngine.indexOf(GameLabEngine.ROLES, role);
        return i < 0 ? role : copy(german, C_ROLE_SWEEPER_KEEPER + i);
    }

    static String oppName(int oppIndex, boolean german) {
        return copy(german, C_OPP_HIGH_PRESS + oppIndex);
    }

    static String weaknessLabel(String action, boolean german) {
        switch (action) {
            case "restDefence": return copy(german, C_WEAKNESS_REST_DEFENCE);
            case "longBall": return copy(german, C_WEAKNESS_LONG_BALL);
            case "switchPlay": return copy(german, C_WEAKNESS_SWITCH_PLAY);
            case "directCounter": return copy(german, C_WEAKNESS_DIRECT_COUNTER);
            default: return action;
        }
    }

    static String presetName(int index, boolean german) {
        return copy(german, C_PRESET_POSSESSION + index);
    }

    static String principleText(GameLabEngine.Principle p, boolean german) {
        return fmt(german, C_PRINCIPLE_TEXT, triggerText(p.trigger, german), actionText(p.action, german));
    }

    /** Display names of the phases a trigger fits, EN/DE. */
    static String fittingPhaseNames(String trigger, boolean german) {
        StringBuilder sb = new StringBuilder();
        for (String p : GameLabEngine.fittingPhases(trigger)) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(phaseName(p, german));
        }
        return sb.toString();
    }

    /** Resource form of a copy entry, for Context-holding callers. */
    static String copy(android.content.Context context, int index, Object... args) {
        return context.getString(RES[index], args);
    }
}
