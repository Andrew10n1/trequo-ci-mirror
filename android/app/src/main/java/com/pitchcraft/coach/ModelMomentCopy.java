package com.pitchcraft.coach;

import java.util.Locale;

/**
 * ModelMoment copy, EN/DE (26 Dec 2026): the "Your game model on
 * this match" panel, the ModelMomentCheck findings, the trigger /
 * action / immediate-consequence texts they embed, and the
 * observed-text and evidence copy of the three moment builders
 * (tagged log, StatsBomb, tracking). Pure logic has no Context,
 * so the german-flag overloads resolve from these tables (the
 * AnalysisConfidence pattern); the same copy lives in
 * strings_model_moment.xml (values / values-en / values-de) for
 * resource consumers, and ModelMomentGermanStringsTest asserts
 * table == resources per index, EN exact, DE != EN, so the two
 * cannot drift. EN mirrors the former literals exactly, templates
 * reproducing the former concatenation. CHECKED_PERSONAL_USE
 * German, du-form. Stored values (trigger/action keys, logged
 * event types, team names, clocks) are never localised; only
 * display copy is.
 */
final class ModelMomentCopy {

    static final int C_PANEL_TITLE = 0;
    static final int C_NO_MODEL = 1;
    static final int C_NO_MODEL_BODY = 2;
    static final int C_OPEN_MODEL = 3;
    static final int C_OPEN_MODEL_CD = 4;
    static final int C_HONESTY = 5;
    static final int C_ASK_COACHK = 6;
    static final int C_ASK_COACHK_CD = 7;
    static final int C_MORE = 8;
    static final int C_LABEL_BROKE = 9;
    static final int C_LABEL_MATCHED = 10;
    static final int C_LABEL_NO_RULE = 11;
    static final int C_LABEL_UNREAD = 12;
    static final int C_SOURCE_STATSBOMB = 13;
    static final int C_SOURCE_TRACKING = 14;
    static final int C_SOURCE_TAGGED = 15;
    static final int C_YOUR_TEAM = 16;
    static final int C_TAGGED_SOURCE_LINE = 17;
    static final int C_TRACKING_TITLE = 18;
    static final int C_TRACKING_SOURCE_LINE = 19;
    static final int C_HEADLINE_NO_RULE = 20;
    static final int C_HEADLINE_UNREAD = 21;
    static final int C_HEADLINE_MATCHED = 22;
    static final int C_HEADLINE_BROKE = 23;
    static final int C_DETAIL_NO_RULE = 24;
    static final int C_DETAIL_UNREAD = 25;
    static final int C_DETAIL_MATCHED = 26;
    static final int C_DETAIL_BROKE = 27;
    static final int C_OBSERVED_UNREAD = 28;
    static final int C_SUMMARY_EMPTY = 29;
    static final int C_SUMMARY_LINE = 30;
    static final int C_COACH_TITLE = 31;
    static final int C_COACH_LABEL = 32;
    static final int C_COACH_BROKEN = 33;
    static final int C_COACH_DETAIL = 34;
    static final int C_COACH_READING = 35;
    static final int C_RISK_HIGH = 36;
    static final int C_RISK_LOW = 37;
    static final int C_RISK_MEDIUM = 38;
    static final int C_YES = 39;
    static final int C_NO = 40;
    static final int C_NONE = 41;
    static final int C_TRIGGER_BACK_PASS = 42;
    static final int C_TRIGGER_POOR_TOUCH = 43;
    static final int C_TRIGGER_WIDE_RECEIVER = 44;
    static final int C_TRIGGER_BALL_LOSS = 45;
    static final int C_TRIGGER_BALL_WON = 46;
    static final int C_TRIGGER_GOAL_KICK = 47;
    static final int C_TRIGGER_KEEPER_HOLDS = 48;
    static final int C_TRIGGER_OPPONENT_TURNS = 49;
    static final int C_TRIGGER_SET_PIECE_FOR = 50;
    static final int C_TRIGGER_SET_PIECE_AGAINST = 51;
    static final int C_TRIGGER_OPPONENT_OVERLOAD = 52;
    static final int C_ACTION_PRESS = 53;
    static final int C_ACTION_DROP_BLOCK = 54;
    static final int C_ACTION_OVERLOAD = 55;
    static final int C_ACTION_SWITCH_PLAY = 56;
    static final int C_ACTION_PLAY_THROUGH = 57;
    static final int C_ACTION_LONG_BALL = 58;
    static final int C_ACTION_COUNTER_PRESS = 59;
    static final int C_ACTION_REST_DEFENCE = 60;
    static final int C_ACTION_DIRECT_COUNTER = 61;
    static final int C_ACTION_HOLD_POSSESSION = 62;
    static final int C_ACTION_CROWD_BOX = 63;
    static final int C_ACTION_ZONAL_MARK = 64;
    static final int C_ACTION_MAN_MARK = 65;
    static final int C_IMMEDIATE_PRESS = 66;
    static final int C_IMMEDIATE_DROP_BLOCK = 67;
    static final int C_IMMEDIATE_OVERLOAD = 68;
    static final int C_IMMEDIATE_SWITCH_PLAY = 69;
    static final int C_IMMEDIATE_PLAY_THROUGH = 70;
    static final int C_IMMEDIATE_LONG_BALL = 71;
    static final int C_IMMEDIATE_COUNTER_PRESS = 72;
    static final int C_IMMEDIATE_REST_DEFENCE = 73;
    static final int C_IMMEDIATE_DIRECT_COUNTER = 74;
    static final int C_IMMEDIATE_HOLD_POSSESSION = 75;
    static final int C_IMMEDIATE_CROWD_BOX = 76;
    static final int C_IMMEDIATE_ZONAL_MARK = 77;
    static final int C_IMMEDIATE_MAN_MARK = 78;
    static final int C_LOG_LOST_AT = 79;
    static final int C_LOG_ALONG_PITCH = 80;
    static final int C_LOG_WON_BACK = 81;
    static final int C_LOG_SEC_LATER_TYPE = 82;
    static final int C_LOG_LOGGED_AFTER_LOSS = 83;
    static final int C_LOG_NOTHING_AFTER_LOSS = 84;
    static final int C_LOG_WON_BACK_IN = 85;
    static final int C_LOG_NO_WIN = 86;
    static final int C_LOG_WON_AT = 87;
    static final int C_LOG_NEXT_ATTACKING = 88;
    static final int C_LOG_SEC_LATER = 89;
    static final int C_LOG_LOGGED_AFTER_WIN = 90;
    static final int C_LOG_NO_ATTACKING = 91;
    static final int C_LOG_CLIP_CLOCK = 92;
    static final int C_TYPE_SHOT = 93;
    static final int C_TYPE_GOAL = 94;
    static final int C_TYPE_CHANCE = 95;
    static final int C_TYPE_KEY_PASS = 96;
    static final int C_TYPE_LINE_BREAK = 97;
    static final int C_TYPE_CROSS = 98;
    static final int C_TYPE_TURNOVER = 99;
    static final int C_TYPE_TACKLE = 100;
    static final int C_TYPE_RECOVERY = 101;
    static final int C_TYPE_PRESS_WON = 102;
    static final int C_TYPE_CORNER = 103;
    static final int C_TYPE_FREE_KICK = 104;
    static final int C_TYPE_THROW_IN = 105;
    static final int C_SB_PRESSURES_IN = 106;
    static final int C_SB_BALL_WON_BACK_IN = 107;
    static final int C_SB_PRESSURES_OBSERVED = 108;
    static final int C_SB_NO_COUNTERPRESS = 109;
    static final int C_SB_SHOT_WITHIN_LABEL = 110;
    static final int C_SB_SHOT_WITHIN = 111;
    static final int C_SB_NO_PASS_CARRY = 112;
    static final int C_SB_FIRST_GAIN_LABEL = 113;
    static final int C_SB_UNITS = 114;
    static final int C_SB_FIRST_GAINED = 115;
    static final int C_SB_GOAL_KICK_LENGTH = 116;
    static final int C_SB_GOAL_KICK_OF = 117;
    static final int C_SB_PRESSURE_NEAR_LABEL = 118;
    static final int C_SB_PRESSURE_WITHIN = 119;
    static final int C_SB_NO_PRESSURE_NEAR = 120;
    static final int C_SB_TYPE_PASS = 121;
    static final int C_SB_TYPE_CARRY = 122;
    static final int C_TR_SHAPE_LABEL = 123;
    static final int C_TR_SHAPE_VALUE = 124;
    static final int C_TR_PRESS_EPISODE = 125;
    static final int C_TR_PRESS_EPISODE_VALUE = 126;
    static final int C_TR_PLAYERS_CLOSED = 127;
    static final int C_TR_PRESS_EPISODE_WITHIN = 128;
    static final int C_TR_NO_TEAM_PRESS = 129;
    static final int C_TR_LANES_OPEN = 130;
    static final int C_TR_OF_COUNT = 131;
    static final int C_TR_NO_COMPLETED_PASS = 132;
    static final int C_TR_RECEIVER_NOT_OBSERVED = 133;
    static final int C_TR_FIRST_PASS_GAIN_LABEL = 134;
    static final int C_TR_FIRST_PASS_GAINED = 135;
    static final int C_TRIGGER_SUB_BACK_PASS = 136;
    static final int C_TRIGGER_SUB_POOR_TOUCH = 137;
    static final int C_TRIGGER_SUB_WIDE_RECEIVER = 138;
    static final int C_TRIGGER_SUB_BALL_LOSS = 139;
    static final int C_TRIGGER_SUB_BALL_WON = 140;
    static final int C_TRIGGER_SUB_GOAL_KICK = 141;
    static final int C_TRIGGER_SUB_KEEPER_HOLDS = 142;
    static final int C_TRIGGER_SUB_OPPONENT_TURNS = 143;
    static final int C_TRIGGER_SUB_SET_PIECE_FOR = 144;
    static final int C_TRIGGER_SUB_SET_PIECE_AGAINST = 145;
    static final int C_TRIGGER_SUB_OPPONENT_OVERLOAD = 146;

    static final String[] EN = {
            "Your game model on this match",
            "No game model yet",
            "Write at least one principle in your Game Model and this match will be checked against it.",
            "Open Game Model  →",
            "Open Game Model",
            "Each call is a stated rule applied to the recorded data, not a verdict on intent. Moments whose action the data cannot tell are left unread, and triggers your model does not cover are shown as such, never counted as breaks.",
            "Ask Coach K to explain  →",
            "Ask Coach K to explain the broken moments",
            "… and %1$d more %2$s",
            "broke",
            "matched",
            "not in your model",
            "unread",
            "StatsBomb open data",
            "Tracking data",
            "Your tagged clip",
            "Your team",
            "%1$s · events logged with a clip time",
            "%1$s vs %2$s, tracked clip",
            "%1$s · turnovers, team press and passing lanes from this clip",
            "Not in your model",
            "Cannot tell from the data",
            "Matched your model",
            "Broke your model",
            "Your model has no answer to \"%1$s\". Here the team %2$s. Decide whether this trigger belongs in your model.",
            "Your model says %1$s when %2$s. %3$s",
            "Your model says %1$s when %2$s, and the team %3$s.",
            "Your model says %1$s when %2$s, but the team %3$s. %4$s Risk: %5$s.",
            "was not read",
            "No moments found for your model's triggers in this data.",
            "%1$d moments read · %2$d matched · %3$d broke · %4$d not in your model · %5$d unread",
            "Game model check",
            "Moments matched / broke",
            "Broken moment %1$s",
            "%1$s; model says %2$s; team %3$s%4$s",
            "Check the coach's Game Model against these moments. %1$s Explain where play broke the model and ask what the coach would change, the model or the play.",
            "high",
            "low",
            "medium",
            "yes",
            "no",
            "none",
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
            "Lost at",
            "%1$.0f%% along the pitch",
            "Won back in the log",
            "%1$.0f s later (%2$s)",
            "%1$s logged %2$.0f s after the loss",
            "nothing is logged after this loss",
            "Won back in %1$d s in the log",
            "no win logged within %1$d s",
            "Won at",
            "Next attacking event",
            "%1$s, %2$.0f s later",
            "%1$s logged %2$.0f s after the win",
            "no attacking event logged within %1$d s; a quiet log does not show what happened",
            "clip %1$d:%2$02d",
            "Shot",
            "Goal",
            "Chance",
            "Key pass",
            "Line break",
            "Cross",
            "Turnover",
            "Tackle",
            "Recovery",
            "Press won",
            "Corner",
            "Free kick",
            "Throw-in",
            "Our pressures in %1$d s",
            "Ball won back in %1$d s",
            "%1$d pressures, ball won back: %2$s",
            "no counter-press in %1$d s",
            "Shot within %1$d s",
            "shot within %1$d s",
            "no pass or carry followed within %1$d s",
            "First %1$s forward gain",
            "%1$.0f units",
            "first %1$s gained %2$.0f units forward",
            "Goal kick length",
            "goal kick of %1$.0f units",
            "Our pressure near the ball in %1$d s",
            "pressure within %1$d units of the ball",
            "no pressure near the ball in %1$d s",
            "pass",
            "carry",
            "Our shape when the ball was lost",
            "%1$.0f m deep, %2$.0f m wide",
            "Press episode",
            "%1$d pressing at once, %2$d closing, %3$.1f s over %4$d observed frames",
            "%1$d players closed on the ball, %2$.1f s",
            "Press episode within %1$d s",
            "no team press within %1$d s",
            "Passing lanes open when we won it",
            "%1$d of %2$d",
            "no completed pass of ours followed within %1$d s",
            "the receiver was not observed",
            "First pass gain towards goal",
            "first pass gained %1$.0f m towards goal",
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
    };

    static final String[] DE = {
            "Dein Spielmodell in diesem Spiel",
            "Noch kein Spielmodell",
            "Schreibe mindestens ein Prinzip in dein Spielmodell, und dieses Spiel wird dagegen geprüft.",
            "Spielmodell öffnen  →",
            "Spielmodell öffnen",
            "Jede Einschätzung ist eine genannte Regel auf den aufgezeichneten Daten, kein Urteil über Absicht. Momente, deren Handlung die Daten nicht zeigen, bleiben ungelesen, und Auslöser, die dein Modell nicht abdeckt, werden als solche gezeigt, nie als Brüche gezählt.",
            "Coach K erklären lassen  →",
            "Coach K die gebrochenen Momente erklären lassen",
            "… und %1$d weitere: %2$s",
            "gebrochen",
            "passend",
            "nicht in deinem Modell",
            "nicht gelesen",
            "StatsBomb Open Data",
            "Tracking-Daten",
            "Dein markierter Clip",
            "Dein Team",
            "%1$s · Ereignisse mit Clip-Zeit protokolliert",
            "%1$s gegen %2$s, getrackter Clip",
            "%1$s · Ballverluste, Teampressing und Passwege aus diesem Clip",
            "Nicht in deinem Modell",
            "Aus den Daten nicht erkennbar",
            "Passte zu deinem Modell",
            "Brach dein Modell",
            "Dein Modell hat keine Antwort auf „%1$s“. Hier das Team: %2$s. Entscheide, ob dieser Auslöser in dein Modell gehört.",
            "Dein Modell sagt: %1$s, wenn %2$s. %3$s",
            "Dein Modell sagt: %1$s, wenn %2$s, und das Team: %3$s.",
            "Dein Modell sagt: %1$s, wenn %2$s, aber das Team: %3$s. %4$s Risiko: %5$s.",
            "wurde nicht gelesen",
            "Keine Momente für die Auslöser deines Modells in diesen Daten gefunden.",
            "%1$d Momente gelesen · %2$d passend · %3$d gebrochen · %4$d nicht in deinem Modell · %5$d nicht gelesen",
            "Spielmodell-Prüfung",
            "Momente passend / gebrochen",
            "Gebrochener Moment %1$s",
            "%1$s; Modell sagt: %2$s; Team: %3$s%4$s",
            "Prüfe das Spielmodell des Trainers gegen diese Momente. %1$s Erkläre, wo das Spiel das Modell gebrochen hat, und frage, was der Trainer ändern würde: das Modell oder das Spiel.",
            "hoch",
            "niedrig",
            "mittel",
            "ja",
            "nein",
            "keine",
            "der Gegner spielt einen Rückpass",
            "der Gegner hat eine schlechte Ballannahme",
            "der Ball geht zu einem Außenspieler",
            "wir verlieren den Ball",
            "wir gewinnen den Ball",
            "Abstoß",
            "der Torwart hält den Ball",
            "der Gegner dreht sich zum Tor",
            "wir gewinnen einen Standard",
            "sie gewinnen einen Standard",
            "der Gegner überlädt eine Seite",
            "den Ball pressen",
            "in einen tiefen Block fallen",
            "die Ballseite überladen",
            "das Spiel verlagern",
            "durch die Linien spielen",
            "lang auf einen Zielspieler spielen",
            "gegenpressen",
            "die Restverteidigung halten",
            "direkt kontern",
            "den Ball halten",
            "den Strafraum verdichten",
            "zonal verteidigen",
            "Mann gegen Mann decken",
            "Du gewinnst den Ball hoch, aber die Spieler hinter dem Pressenden bleiben offen.",
            "Du schützt den Raum hinter deiner Linie, aber der Gegner behält den Ball.",
            "Überzahl auf der Ballseite gewinnt den ersten Pass, aber die ferne Seite ist dünner besetzt.",
            "Der Ball erreicht die ferne Seite, wo die Abwehr verschieben muss.",
            "Du brichst ihre erste Linie, wenn der Pass möglich ist; ein schlechter Pass gibt den Ball in der Mitte zurück.",
            "Du überspringst die erste Linie, aber das Duell ist oft ein Münzwurf.",
            "Du versuchst, den Ball in Sekunden zurückzugewinnen, während die Absicherung noch in Bewegung sein kann.",
            "Spieler bleiben zurück, also ist ein verlorener Ball sicherer, aber langsamer zurückzugewinnen.",
            "Du nutzt den Raum, bevor ihre Form steht, mit weniger Spielern vorn.",
            "Du hältst den Ball und ermüdest sie, gibst ihnen aber Zeit, sich zu formieren.",
            "Mehr Spieler im Strafraum geben mehr Schussmöglichkeiten, aber weniger Absicherung gegen den Konter.",
            "Verteidiger halten Räume, also können Läufer übergeben werden, aber zwischen den Zonen öffnen sich Lücken.",
            "Jeder Angreifer hat einen Verteidiger, also kann ein Lauf einen Verteidiger aus der Position ziehen.",
            "Verloren bei",
            "%1$.0f %% entlang des Spielfelds",
            "Im Protokoll zurückgewonnen",
            "%1$.0f s später (%2$s)",
            "%1$s %2$.0f s nach dem Verlust protokolliert",
            "Nach diesem Verlust ist nichts protokolliert.",
            "Innerhalb von %1$d s im Protokoll zurückgewonnen",
            "Kein Ballgewinn innerhalb von %1$d s protokolliert.",
            "Gewonnen bei",
            "Nächstes Angriffsereignis",
            "%1$s, %2$.0f s später",
            "%1$s %2$.0f s nach dem Gewinn protokolliert",
            "Kein Angriffsereignis innerhalb von %1$d s protokolliert; ein ruhiges Protokoll zeigt nicht, was geschah.",
            "Clip %1$d:%2$02d",
            "Schuss",
            "Tor",
            "Torchance",
            "Schlüsselpass",
            "linienbrechender Pass",
            "Flanke",
            "Ballverlust",
            "Zweikampf",
            "Balleroberung",
            "Pressing gewonnen",
            "Ecke",
            "Freistoß",
            "Einwurf",
            "Unsere Pressingaktionen in %1$d s",
            "Ball innerhalb von %1$d s zurückgewonnen",
            "%1$d Pressingaktionen, Ball zurückgewonnen: %2$s",
            "Kein Gegenpressing innerhalb von %1$d s.",
            "Schuss innerhalb von %1$d s",
            "Schuss innerhalb von %1$d s.",
            "Kein Pass und keine Ballführung innerhalb von %1$d s danach.",
            "Raumgewinn vorwärts (%1$s)",
            "%1$.0f Einheiten",
            "%1$s gewann %2$.0f Einheiten nach vorn.",
            "Abstoßlänge",
            "Abstoß über %1$.0f Einheiten.",
            "Unser Druck nahe am Ball innerhalb von %1$d s",
            "Druck innerhalb von %1$d Einheiten um den Ball.",
            "Kein Druck nahe am Ball innerhalb von %1$d s.",
            "Pass",
            "Ballführung",
            "Unsere Form beim Ballverlust",
            "%1$.0f m tief, %2$.0f m breit",
            "Pressingepisode",
            "%1$d gleichzeitig pressend, %2$d schließend, %3$.1f s in %4$d beobachteten Frames",
            "%1$d Spieler rückten an den Ball heran, %2$.1f s.",
            "Pressingepisode innerhalb von %1$d s",
            "Kein Teampressing innerhalb von %1$d s.",
            "Offene Passwege beim Ballgewinn",
            "%1$d von %2$d",
            "Kein abgeschlossener Pass von uns innerhalb von %1$d s danach.",
            "Der Empfänger wurde nicht beobachtet.",
            "Raumgewinn des ersten Passes zum Tor",
            "Der erste Pass gewann %1$.0f m zum Tor.",
            "der Gegner einen Rückpass spielt",
            "der Gegner eine schlechte Ballannahme hat",
            "der Ball zu einem Außenspieler geht",
            "wir den Ball verlieren",
            "wir den Ball gewinnen",
            "es Abstoß gibt",
            "der Torwart den Ball hält",
            "der Gegner sich zum Tor dreht",
            "wir einen Standard gewinnen",
            "sie einen Standard gewinnen",
            "der Gegner eine Seite überlädt",
    };

    static final int[] RES = {
            R.string.mm_panel_title,
            R.string.mm_no_model,
            R.string.mm_no_model_body,
            R.string.mm_open_model,
            R.string.mm_open_model_cd,
            R.string.mm_honesty,
            R.string.mm_ask_coachk,
            R.string.mm_ask_coachk_cd,
            R.plurals.mm_more,
            R.string.mm_label_broke,
            R.string.mm_label_matched,
            R.string.mm_label_no_rule,
            R.string.mm_label_unread,
            R.string.mm_source_statsbomb,
            R.string.mm_source_tracking,
            R.string.mm_source_tagged,
            R.string.mm_your_team,
            R.string.mm_tagged_source_line,
            R.string.mm_tracking_title,
            R.string.mm_tracking_source_line,
            R.string.mm_headline_no_rule,
            R.string.mm_headline_unread,
            R.string.mm_headline_matched,
            R.string.mm_headline_broke,
            R.string.mm_detail_no_rule,
            R.string.mm_detail_unread,
            R.string.mm_detail_matched,
            R.string.mm_detail_broke,
            R.string.mm_observed_unread,
            R.string.mm_summary_empty,
            R.plurals.mm_summary_line,
            R.string.mm_coach_title,
            R.string.mm_coach_label,
            R.string.mm_coach_broken,
            R.string.mm_coach_detail,
            R.string.mm_coach_reading,
            R.string.mm_risk_high,
            R.string.mm_risk_low,
            R.string.mm_risk_medium,
            R.string.mm_yes,
            R.string.mm_no,
            R.string.mm_none,
            R.string.mm_trigger_back_pass,
            R.string.mm_trigger_poor_touch,
            R.string.mm_trigger_wide_receiver,
            R.string.mm_trigger_ball_loss,
            R.string.mm_trigger_ball_won,
            R.string.mm_trigger_goal_kick,
            R.string.mm_trigger_keeper_holds,
            R.string.mm_trigger_opponent_turns,
            R.string.mm_trigger_set_piece_for,
            R.string.mm_trigger_set_piece_against,
            R.string.mm_trigger_opponent_overload,
            R.string.mm_action_press,
            R.string.mm_action_drop_block,
            R.string.mm_action_overload,
            R.string.mm_action_switch_play,
            R.string.mm_action_play_through,
            R.string.mm_action_long_ball,
            R.string.mm_action_counter_press,
            R.string.mm_action_rest_defence,
            R.string.mm_action_direct_counter,
            R.string.mm_action_hold_possession,
            R.string.mm_action_crowd_box,
            R.string.mm_action_zonal_mark,
            R.string.mm_action_man_mark,
            R.string.mm_immediate_press,
            R.string.mm_immediate_drop_block,
            R.string.mm_immediate_overload,
            R.string.mm_immediate_switch_play,
            R.string.mm_immediate_play_through,
            R.string.mm_immediate_long_ball,
            R.string.mm_immediate_counter_press,
            R.string.mm_immediate_rest_defence,
            R.string.mm_immediate_direct_counter,
            R.string.mm_immediate_hold_possession,
            R.string.mm_immediate_crowd_box,
            R.string.mm_immediate_zonal_mark,
            R.string.mm_immediate_man_mark,
            R.string.mm_log_lost_at,
            R.string.mm_log_along_pitch,
            R.string.mm_log_won_back,
            R.string.mm_log_sec_later_type,
            R.string.mm_log_logged_after_loss,
            R.string.mm_log_nothing_after_loss,
            R.string.mm_log_won_back_in,
            R.string.mm_log_no_win,
            R.string.mm_log_won_at,
            R.string.mm_log_next_attacking,
            R.string.mm_log_sec_later,
            R.string.mm_log_logged_after_win,
            R.string.mm_log_no_attacking,
            R.string.mm_log_clip_clock,
            R.string.mm_type_shot,
            R.string.mm_type_goal,
            R.string.mm_type_chance,
            R.string.mm_type_key_pass,
            R.string.mm_type_line_break,
            R.string.mm_type_cross,
            R.string.mm_type_turnover,
            R.string.mm_type_tackle,
            R.string.mm_type_recovery,
            R.string.mm_type_press_won,
            R.string.mm_type_corner,
            R.string.mm_type_free_kick,
            R.string.mm_type_throw_in,
            R.string.mm_sb_pressures_in,
            R.string.mm_sb_ball_won_back_in,
            R.plurals.mm_sb_pressures_observed,
            R.string.mm_sb_no_counterpress,
            R.string.mm_sb_shot_within_label,
            R.string.mm_sb_shot_within,
            R.string.mm_sb_no_pass_carry,
            R.string.mm_sb_first_gain_label,
            R.string.mm_sb_units,
            R.string.mm_sb_first_gained,
            R.string.mm_sb_goal_kick_length,
            R.string.mm_sb_goal_kick_of,
            R.string.mm_sb_pressure_near_label,
            R.plurals.mm_sb_pressure_within,
            R.string.mm_sb_no_pressure_near,
            R.string.mm_sb_type_pass,
            R.string.mm_sb_type_carry,
            R.string.mm_tr_shape_label,
            R.string.mm_tr_shape_value,
            R.string.mm_tr_press_episode,
            R.plurals.mm_tr_press_episode_value,
            R.plurals.mm_tr_players_closed,
            R.string.mm_tr_press_episode_within,
            R.string.mm_tr_no_team_press,
            R.string.mm_tr_lanes_open,
            R.string.mm_tr_of_count,
            R.string.mm_tr_no_completed_pass,
            R.string.mm_tr_receiver_not_observed,
            R.string.mm_tr_first_pass_gain_label,
            R.string.mm_tr_first_pass_gained,
            R.string.mm_trigger_sub_back_pass,
            R.string.mm_trigger_sub_poor_touch,
            R.string.mm_trigger_sub_wide_receiver,
            R.string.mm_trigger_sub_ball_loss,
            R.string.mm_trigger_sub_ball_won,
            R.string.mm_trigger_sub_goal_kick,
            R.string.mm_trigger_sub_keeper_holds,
            R.string.mm_trigger_sub_opponent_turns,
            R.string.mm_trigger_sub_set_piece_for,
            R.string.mm_trigger_sub_set_piece_against,
            R.string.mm_trigger_sub_opponent_overload,
    };

    private ModelMomentCopy() { }

    static String momentCopy(boolean german, int index) {
        return german ? DE[index] : EN[index];
    }

    static String momentFmt(boolean german, int index, Object... args) {
        return String.format(Locale.ROOT, momentCopy(german, index), args);
    }

    /** Trigger display text; unknown keys render as stored. */
    static String momentTriggerText(String trigger, boolean german) {
        int i = GameLabEngine.indexOf(GameLabEngine.TRIGGERS, trigger);
        return i < 0 ? trigger : momentCopy(german, C_TRIGGER_BACK_PASS + i);
    }

    /**
     * Trigger text for a subordinate clause ("when ..."): German puts the
     * verb last there, English keeps the main-clause form. Unknown keys
     * render as stored.
     */
    static String momentTriggerSubordinateText(String trigger, boolean german) {
        int i = GameLabEngine.indexOf(GameLabEngine.TRIGGERS, trigger);
        return i < 0 ? trigger : momentCopy(german, C_TRIGGER_SUB_BACK_PASS + i);
    }

    /** Action display text; unknown keys render as stored. */
    static String momentActionText(String action, boolean german) {
        int i = GameLabEngine.indexOf(GameLabEngine.ACTIONS, action);
        return i < 0 ? action : momentCopy(german, C_ACTION_PRESS + i);
    }

    /** Immediate consequence of an action, by ACTIONS order. */
    static String momentImmediateText(String action, boolean german) {
        int i = GameLabEngine.indexOf(GameLabEngine.ACTIONS, action);
        return i < 0 ? "" : momentCopy(german, C_IMMEDIATE_PRESS + i);
    }

    /** Risk word ("high"/"low"/"medium") in the display language. */
    static String momentRiskText(String risk, boolean german) {
        if ("high".equals(risk)) return momentCopy(german, C_RISK_HIGH);
        if ("low".equals(risk)) return momentCopy(german, C_RISK_LOW);
        if ("medium".equals(risk)) return momentCopy(german, C_RISK_MEDIUM);
        return risk;
    }

    /** Logged event type display name; stored type stays canonical. */
    static String momentTypeText(String type, boolean german) {
        if (!german || type == null) return type;
        switch (type) {
            case "Shot": return momentCopy(true, C_TYPE_SHOT);
            case "Goal": return momentCopy(true, C_TYPE_GOAL);
            case "Chance": return momentCopy(true, C_TYPE_CHANCE);
            case "Key pass": return momentCopy(true, C_TYPE_KEY_PASS);
            case "Line break": return momentCopy(true, C_TYPE_LINE_BREAK);
            case "Cross": return momentCopy(true, C_TYPE_CROSS);
            case "Turnover": return momentCopy(true, C_TYPE_TURNOVER);
            case "Tackle": return momentCopy(true, C_TYPE_TACKLE);
            case "Recovery": return momentCopy(true, C_TYPE_RECOVERY);
            case "Press won": return momentCopy(true, C_TYPE_PRESS_WON);
            case "Corner": return momentCopy(true, C_TYPE_CORNER);
            case "Free kick": return momentCopy(true, C_TYPE_FREE_KICK);
            case "Throw-in": return momentCopy(true, C_TYPE_THROW_IN);
            default: return type;
        }
    }

    /** StatsBomb Pass/Carry display word for the first-gain lines. */
    static String momentSbTypeText(String type, boolean german) {
        if ("Pass".equals(type)) return momentCopy(german, C_SB_TYPE_PASS);
        if ("Carry".equals(type)) return momentCopy(german, C_SB_TYPE_CARRY);
        return german ? type : type.toLowerCase(Locale.ROOT);
    }
}
