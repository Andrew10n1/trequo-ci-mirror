package com.pitchcraft.coach;

import java.util.Locale;

/**
 * Guided-match model copy, EN/DE (26 Dec 2026), split out of
 * GuidedMatchAnalysis so the model stays under its god-file ceiling.
 * Pure logic has no Context, so the german-flag overloads in
 * GuidedMatchAnalysis resolve from these tables (the AnalyseJourney
 * pattern); the same copy lives in strings_guided_match_model.xml
 * (values / values-en / values-de) for resource consumers, and
 * GuidedMatchModelGermanStringsTest asserts table == resources per
 * index, EN exact, DE != EN, so the two cannot drift. EN mirrors the
 * former literals exactly. CHECKED_PERSONAL_USE German, du-form,
 * Lesart/Rubrik/Eventdaten/Musterbeispiel as in existing DE strings.
 * Stored/compared values (ids, keys, choices, decisions, verdicts,
 * routes, ordering) are never localised; only display copy is.
 */
final class GuidedMatchModelCopy {

    static final int C_FOCUS_FULL_MATCH = 0;
    static final int C_FOCUS_BUILD_UP = 1;
    static final int C_FOCUS_PRESSING = 2;
    static final int C_FOCUS_TRANSITIONS = 3;
    static final int C_FOCUS_FINAL_THIRD = 4;
    static final int C_FOCUS_SET_PIECES = 5;
    static final int C_FOCUS_OPPOSITION = 6;
    static final int C_DATA_LABEL_EVENT = 7;
    static final int C_DATA_LABEL_VIDEO = 8;
    static final int C_SOURCE_IMPORTED = 9;
    static final int C_SOURCE_STORED = 10;
    static final int C_SOURCE_STUDY = 11;
    static final int C_SOURCE_STUDY_EVENT = 12;
    static final int C_SOURCE_CANONICAL = 13;
    static final int C_SOURCE_MANUAL = 14;
    static final int C_SOURCE_CATALOGUE = 15;
    static final int C_REPORT_DATA = 16;
    static final int C_REPORT_SOURCE = 17;
    static final int C_REPORT_PHASE_READS = 18;
    static final int C_REPORT_HEADING = 19;
    static final int C_REPORT_OBSERVATION = 20;
    static final int C_REPORT_INTERPRETATION = 21;
    static final int C_REPORT_FALSIFICATION = 22;
    static final int C_REPORT_FEEDBACK = 23;
    static final int C_REPORT_METHODS = 24;
    static final int C_OPP_SHAPE_TITLE = 25;
    static final int C_OPP_SHAPE_WATCH = 26;
    static final int C_OPP_SHAPE_DECIDE = 27;
    static final int C_OPP_SHAPE_HINT = 28;
    static final int C_OPP_SHAPE_EXAMPLE = 29;
    static final int C_OPP_BUILDUP_TITLE = 30;
    static final int C_OPP_BUILDUP_WATCH = 31;
    static final int C_OPP_BUILDUP_DECIDE = 32;
    static final int C_OPP_BUILDUP_HINT = 33;
    static final int C_OPP_BUILDUP_EXAMPLE = 34;
    static final int C_OPP_PRESS_TITLE = 35;
    static final int C_OPP_PRESS_WATCH = 36;
    static final int C_OPP_PRESS_DECIDE = 37;
    static final int C_OPP_PRESS_HINT = 38;
    static final int C_OPP_PRESS_EXAMPLE = 39;
    static final int C_OPP_CHANCES_TITLE = 40;
    static final int C_OPP_CHANCES_WATCH = 41;
    static final int C_OPP_CHANCES_DECIDE = 42;
    static final int C_OPP_CHANCES_HINT = 43;
    static final int C_OPP_CHANCES_EXAMPLE = 44;
    static final int C_OPP_SETPIECES_TITLE = 45;
    static final int C_OPP_SETPIECES_WATCH = 46;
    static final int C_OPP_SETPIECES_DECIDE = 47;
    static final int C_OPP_SETPIECES_HINT = 48;
    static final int C_OPP_SETPIECES_EXAMPLE = 49;
    static final int C_OPP_GAMEPLAN_TITLE = 50;
    static final int C_OPP_GAMEPLAN_WATCH = 51;
    static final int C_OPP_GAMEPLAN_DECIDE = 52;
    static final int C_OPP_GAMEPLAN_HINT = 53;
    static final int C_OPP_GAMEPLAN_EXAMPLE = 54;
    static final int C_MAIN_BUILDUP_TITLE = 55;
    static final int C_MAIN_BUILDUP_WATCH = 56;
    static final int C_MAIN_BUILDUP_DECIDE = 57;
    static final int C_MAIN_BUILDUP_HINT = 58;
    static final int C_MAIN_BUILDUP_EXAMPLE = 59;
    static final int C_MAIN_PRESSING_TITLE = 60;
    static final int C_MAIN_PRESSING_WATCH = 61;
    static final int C_MAIN_PRESSING_DECIDE = 62;
    static final int C_MAIN_PRESSING_HINT = 63;
    static final int C_MAIN_PRESSING_EXAMPLE = 64;
    static final int C_MAIN_TRANSITIONS_TITLE = 65;
    static final int C_MAIN_TRANSITIONS_WATCH = 66;
    static final int C_MAIN_TRANSITIONS_DECIDE = 67;
    static final int C_MAIN_TRANSITIONS_HINT = 68;
    static final int C_MAIN_TRANSITIONS_EXAMPLE = 69;
    static final int C_MAIN_FINALTHIRD_TITLE = 70;
    static final int C_MAIN_FINALTHIRD_WATCH = 71;
    static final int C_MAIN_FINALTHIRD_DECIDE = 72;
    static final int C_MAIN_FINALTHIRD_HINT = 73;
    static final int C_MAIN_FINALTHIRD_EXAMPLE = 74;
    static final int C_MAIN_SETPIECES_TITLE = 75;
    static final int C_MAIN_SETPIECES_WATCH = 76;
    static final int C_MAIN_SETPIECES_DECIDE = 77;
    static final int C_MAIN_SETPIECES_HINT = 78;
    static final int C_MAIN_SETPIECES_EXAMPLE = 79;
    static final int C_MAIN_GAMESTATE_TITLE = 80;
    static final int C_MAIN_GAMESTATE_WATCH = 81;
    static final int C_MAIN_GAMESTATE_DECIDE = 82;
    static final int C_MAIN_GAMESTATE_HINT = 83;
    static final int C_MAIN_GAMESTATE_EXAMPLE = 84;
    static final int C_PRED_HOME = 85;
    static final int C_PRED_AWAY = 86;
    static final int C_PRED_FORMAT = 87;
    static final int C_PRED_TERRITORY = 88;
    static final int C_PRED_CHANCES = 89;
    static final int C_PRED_SETPIECES = 90;
    static final int C_PRED_PRESSING = 91;
    static final int C_BRIEF_SHAPES = 92;
    static final int C_BRIEF_KEY_TERRITORY = 93;
    static final int C_BRIEF_KEY_CHANCES = 94;
    static final int C_BRIEF_SETPIECE_LENS = 95;
    static final int C_BRIEF_OPPOSITION_LENS = 96;
    static final int C_BRIEF_PRESSING_LENS = 97;
    static final int C_BRIEF_COMMIT = 98;
    static final int C_WORKED_CANONICAL = 99;
    static final int C_WORKED_TEACHES = 100;
    static final int C_WORKED_PHASE = 101;
    static final int C_PROG_FIRST = 102;
    static final int C_PROG_THIN = 103;
    static final int C_PROG_SOLO = 104;
    static final int C_PROG_FADE = 105;
    static final int C_ASSIGN_CONTINUE = 106;
    static final int C_ASSIGN_TODAY = 107;
    static final int C_ASSIGN_NEXT = 108;
    static final int C_ASSIGN_LINE = 109;
    static final int C_STAGE_GUIDED_FULL = 110;
    static final int C_STAGE_GUIDED_FADING = 111;
    static final int C_STAGE_SOLO = 112;
    static final int C_STAGE_FEEDBACK = 113;
    static final int C_SESSION_TITLE = 114;
    static final int C_EVIDENCE_TITLE = 115;
    static final int C_FB_NO_DATA_PRED = 116;
    static final int C_FB_VIDEO_READ = 117;
    static final int C_FB_NO_DATA_1 = 118;
    static final int C_FB_NO_DATA_2 = 119;
    static final int C_FB_RECHECK = 120;
    static final int C_JUDGE_TERRITORY = 121;
    static final int C_JUDGE_SHARE_LABEL = 122;
    static final int C_JUDGE_CHANCES = 123;
    static final int C_JUDGE_SETPIECES = 124;
    static final int C_JUDGE_PRESSING = 125;
    static final int C_JUDGE_NONE = 126;
    static final int C_JUDGE_STORED_SOURCE = 127;
    static final int C_EV_PROGRESSIVE = 128;
    static final int C_EV_TRANSITIONS = 129;
    static final int C_EV_BEST_CHANCE = 130;
    static final int C_EV_GOALS = 131;
    static final int C_FB_EVENT_DATA = 132;
    static final int C_FB_TRIMMED = 133;
    static final int C_FB_THIS_FILE = 134;
    static final int C_FB_STORED_SHARE = 135;
    static final int C_FB_TERRITORY = 136;
    static final int C_FB_SEQUENCES = 137;
    static final int C_FB_CLAIM = 138;
    static final int C_INTERP_BUILDUP_MEANS = 139;
    static final int C_INTERP_BUILDUP_NOT = 140;
    static final int C_INTERP_BUILDUP_NEXT = 141;
    static final int C_INTERP_PRESSING_MEANS = 142;
    static final int C_INTERP_PRESSING_NOT = 143;
    static final int C_INTERP_PRESSING_NEXT = 144;
    static final int C_INTERP_TRANSITIONS_MEANS = 145;
    static final int C_INTERP_TRANSITIONS_NOT = 146;
    static final int C_INTERP_TRANSITIONS_NEXT = 147;
    static final int C_INTERP_FINALTHIRD_MEANS = 148;
    static final int C_INTERP_FINALTHIRD_NOT = 149;
    static final int C_INTERP_FINALTHIRD_NEXT = 150;
    static final int C_INTERP_SETPIECES_MEANS = 151;
    static final int C_INTERP_SETPIECES_NOT = 152;
    static final int C_INTERP_SETPIECES_NEXT = 153;
    static final int C_INTERP_GAMESTATE_MEANS = 154;
    static final int C_INTERP_GAMESTATE_NOT = 155;
    static final int C_INTERP_GAMESTATE_NEXT = 156;
    static final int C_INTERP_DEFAULT_MEANS = 157;
    static final int C_INTERP_DEFAULT_NOT = 158;
    static final int C_INTERP_DEFAULT_NEXT = 159;
    static final int C_COACH_MATCH = 160;
    static final int C_COACH_STAGE = 161;
    static final int C_COACH_LIMITS = 162;
    static final int C_COACH_PREDICTION = 163;
    static final int C_COACH_BECAUSE = 164;
    static final int C_COACH_READ = 165;
    static final int C_COACH_ADJUSTMENT = 166;
    static final int C_COACH_REPORT_OBS = 167;
    static final int C_COACH_REPORT_INTERP = 168;
    static final int C_COACH_REPORT_FALS = 169;
    static final int C_COACH_REPORT_PRINCIPLE = 170;
    static final int C_COACH_RUBRIC = 171;
    static final int C_COACH_TITLE = 172;
    static final int C_TIMELINE_GOAL = 173;
    static final int C_SHAPE_UNKNOWN = 174;
    static final String[] EN = {
            "Full match",
            "Build-up",
            "Pressing",
            "Transitions",
            "Final third",
            "Set pieces",
            "Opposition report",
            "EVENT DATA · StatsBomb Open Data (Public Data User Agreement)",
            "VIDEO ONLY · No event data for this match yet — video analysis",
            "Imported · %1$s%2$s",
            "StatsBomb catalogue · imported event data",
            "Study match · official channel",
            " · event data imported",
            "Canonical worked-example library",
            "New match · official video verified",
            "Catalogue pick · scores/link only, no event data yet",
            "Data: %1$s",
            "Source: %1$s",
            "## Phase reads",
            "## Report",
            "Observation: %1$s",
            "Interpretation: %1$s",
            "Falsification: %1$s",
            "## Feedback",
            "Methods: event data is not tracking; video-only reads are the coach's observations, not measured values. Personal use only.",
            "Shape",
            "Freeze the first settled defensive and attacking shapes. Count lines, not shirts.",
            "What is their base shape in and out of possession, and where is the spare player?",
            "Name the line heights and the free player before you name the formation.",
            "Worked example: “Out of possession they are 4–4–2 with the far winger tucked in; the spare player is their left centre-back, so our first press should curve to show play right.”",
            "Build-up routes",
            "Track the first pass from the goalkeeper and the next two passes. Which side do they trust?",
            "Where does their build-up go, and which pass can we jump?",
            "Follow the receiver's body shape: a closed receiver is a pressing invitation.",
            "Worked example: “They build left through the full-back; when he receives facing his own goal, our winger jumps and the striker screens the return.”",
            "Pressing behaviour",
            "Watch what triggers their press: back pass, loose touch, touchline, or nothing at all?",
            "When do they press, how high, and what space does the press leave behind?",
            "A press with no cover shadow is a sprint, not a trap.",
            "Worked example: “The trigger is the pass into midfield with back to goal; both eights jump, so the space behind them is where our ten should stand.”",
            "Chance creation",
            "Log how each attack reaches the final third: through, around, over, or from a mistake.",
            "What is their repeatable chance route, and what must we protect first?",
            "Separate the route they choose from the route the score forces on them.",
            "Worked example: “Their chances come from cutbacks after the right winger isolates the full-back; protect the penalty spot before the near post.”",
            "Set-piece threat",
            "Note delivery type, first-contact zone and who attacks the second ball.",
            "What is the set-piece threat, and what is our marking + outlet plan?",
            "First contact is only half the routine; the second ball decides the shot.",
            "Worked example: “Inswinging corners to the near-post zone, two blockers, edge player for second balls; we keep one outlet high to stop the reload.”",
            "Game plan",
            "Turn the reads into three priorities: with ball, without ball, transition.",
            "What are the three game-plan priorities you would give the team?",
            "A plan that needs five priorities has none. Rank them.",
            "Worked example: “1) Press their left build-up. 2) Protect cutbacks. 3) Attack the space behind their jumping eights within two passes.”",
            "Build-up",
            "Watch the first phase: goalkeeper, centre-backs, pivots. Who is free, who is screened?",
            "Who builds cleaner, and which pass would you press or protect?",
            "Count the players behind the first line of pressure before judging bravery.",
            "Worked example: “Their pivot is screened, so build-up goes wide early; pressing the full-back's first touch traps them against the line.”",
            "Pressing",
            "Find the trigger. What exact pass, touch or body shape starts the jump?",
            "Whose press is working, and what is the escape pass?",
            "Judge the press by the next pass it forces, not by sprinting.",
            "Worked example: “The press works when the receiver is closed; the escape is the switch, so the far winger must stay wide.”",
            "Transitions",
            "Pause at every regain and loss. First look forward, first run, rest defence behind the ball.",
            "Who wins the five seconds after possession changes, and why?",
            "Rest defence is decided before the attack, not after the loss.",
            "Worked example: “They counter with three runners but leave two behind the ball; one secure pass kills the counter and exposes the far side.”",
            "Final third",
            "Log how attacks end: cutback, cross, shot from distance, turnover. Where is the spare player?",
            "Where do the best chances come from, and what would you change?",
            "Chance quality beats shot count. Ask where the shot was taken from.",
            "Worked example: “Most shots are rushed from wide; the spare player is at the edge, so recycle once instead of crossing first time.”",
            "Set pieces",
            "Delivery, blockers, first contact, second ball. Note the routine, not only the outcome.",
            "Who threatens from set pieces, and what is the defensive fix?",
            "A routine is repeatable; a scramble is not. Separate them.",
            "Worked example: “Near-post flick-on creates the second contact; put the best header on the flick zone, not only on the tallest attacker.”",
            "Game state",
            "After each goal and around minute 60: line height, tempo, substitutions, risk.",
            "How did the game state change the plan, and was the response right?",
            "Leading and chasing are different sports. Name what changed.",
            "Worked example: “At 1–0 they dropped five metres and stopped pressing the pivot; the right response was earlier width, not another striker.”",
            "Home",
            "Away",
            "%1$s (%2$s / %3$s / even)",
            "Who will control territory (final-third presence)?",
            "Who will create the better chances (xG if data arrives)?",
            "Who will threaten more from set pieces?",
            "Whose press will force more mistakes?",
            "Shapes: guess %1$s and %2$s in and out of possession before you watch. Where is each spare player?",
            "Key question: which pass, zone or duel decides territory?",
            "Key question: where will the best chances come from — through, around, over, transition, or set piece?",
            "Set-piece lens: delivery type, first-contact zone, second-ball owner.",
            "Opposition lens: what would you tell your team in three priorities?",
            "Pressing lens: name the trigger and the escape pass before kick-off.",
            "Commit the predictions below before any reveal. Being wrong is useful only if the prediction was written down first.",
            "Canonical worked example — %1$s: %2$s",
            " Teaches: %1$s",
            "Worked example (%1$s): %2$s Notice the shape: observation first, meaning second, adjustment third.",
            "First %1$s analysis: guided, with worked example and hints.",
            "Rubric evidence is still thin (average %1$s/10), so full scaffolding stays.",
            "Evidence says you can do this type unaided: try on your own, full report committed before any reveal.",
            "Scaffolding fades: prompts stay, hints only when you ask, worked example after you commit.",
            "Continue: %1$s",
            "Today's analysis: %1$s",
            "Next analysis: %1$s",
            "%1$s Choose any match — new matches welcome; video-only reads are stored and re-checked if data arrives.",
            "Stage 1 · Guided (worked example + hints)",
            "Stage 1 · Guided, scaffolding fading (hints on request)",
            "Stage 2 · Try on my own (no reveal before the full report)",
            "Stage 3 · Feedback",
            "Guided match analysis",
            "Guided match analysis · %1$s",
            "No event data for this match yet — stored for re-check.",
            "Video-only read — stored for re-check if StatsBomb publishes this match.",
            "No event data for this match yet — video analysis. Feedback below judges reasoning quality only; no match data was invented.",
            "Your committed reads stay stored. If StatsBomb publishes this match and you import it, they are re-checked against the data.",
            "Data re-check: StatsBomb event data for this match was imported after your video analysis. Your original committed reads were checked unchanged against it.",
            "Final-third located actions: %1$s %2$s, %3$s %4$s (event-location share, not tracking field tilt). %5$s %6$s",
            "%1$s final-third share of located actions",
            "Chance quality: %1$s %2$s\n%3$s\n%4$s\n%5$s\n%6$s",
            "Set-piece xG: %1$s %2$s, %3$s %4$s from play-pattern events in the file.",
            "Pressing evidence (triggers + final-third wins): %1$s %2$s, %3$s %4$s.",
            "This prediction has no data check.",
            "stored event data",
            "Progressive passes: %1$s %2$d, %3$s %4$d. %5$s",
            "Shots within 15 seconds of a recovery/interception (event-sequence proxy): %1$s %2$d, %3$s %4$d. Forced turnovers: %5$s %6$d, %7$s %8$d.",
            " Best chance context: %1$s (shot context from event location; freeze-frame player positions are not retained in the current normalized model).",
            "Goals in file: %1$s %2$d, %3$s %4$d. %5$s %6$s",
            "Event-data feedback from %1$d stored events%2$s. StatsBomb Open Data, Public Data User Agreement.",
            " (trimmed sample — counts are sample counts, not full-match totals)",
            "this event file",
            "stored events as a share of the full file",
            "Territory: final-third located actions %1$s %2$s, %3$s %4$s (event-location share; no tracking data, so no pitch-control claim).",
            "Sequences: %1$s %2$s Consecutive-event proxy — the normalized file has no possession id.",
            "Your claim vs the data: %1$s",
            "progressive-pass counts and lane shares describe where located passes went in this event file, with the forward share's interval showing its sample size.",
            "build-up structure or spare-player use; event data has no off-ball positions, so shape between passes is not in this file.",
            "watch two build-up sequences against the lane the numbers favour and name the free player the data cannot see.",
            "derived triggers count presses that met the ball within 3 seconds and 10 yards, and the forced-error share carries its interval.",
            "that the press was well organised or caused the errors; triggers are a derived rule over events, not recorded pressing structure.",
            "watch the forced errors and one played-through press, and check the trigger and cover shadow the events cannot show.",
            "transition shots are an event-sequence proxy: shots within 15 seconds of a recovery or interception in the stored order.",
            "counter-attack quality or speed; without tracking there is no running line, spacing or defensive recovery shape in this file.",
            "watch each transition shot's preceding recovery and check whether the defence was actually unset.",
            "provider xG sums the chances in the file, and the approx. goal-count range shows how far goals can sit from xG on finishing variance alone.",
            "that either team finished well or badly in a lasting sense, or that the provider xG model is right about these shots.",
            "watch the biggest chance for each team and compare xG with goals over more matches before judging finishing.",
            "set-piece groups read play_pattern only, and each group's xG carries a reliability grade from its shot count.",
            "routine quality from a handful of deliveries; one match rarely contains enough set pieces to separate design from variance.",
            "watch every delivery in the biggest group and compare the same routine across more matches.",
            "goals in file and tempo blocks describe when recorded events fell, with n stated.",
            "game-plan success or team shape; tempo on a trimmed sample describes the sample, and event data carries no formation between events.",
            "check the quietest block on video: was it control, a lull, or missing events?",
            "these numbers describe the stored events, with n and intervals where a share is read.",
            "cause, intent or what happens next. %1$s",
            "watch the moments behind the biggest number and compare like with like over more matches.",
            "Match: %1$s · focus %2$s · %3$s",
            "Stage: %1$s",
            "Evidence limits: %1$s %2$s Intervals, n and reliability grades in the evidence lines are part of the reading; challenge any claim that outruns them.",
            "Prediction %1$s: chose %2$s%3$s · verdict %4$s%5$s",
            " because %1$s",
            "Read %1$s %2$s%3$s · decision %4$s%5$s · verdict %6$s",
            " · adjustment %1$s",
            "Report observation: %1$s",
            "Report interpretation: %1$s",
            "Report falsification: %1$s",
            "Report principle: %1$s",
            "Rubric (reasoning quality, not match truth): observation %1$d, interpretation %2$d, falsification %3$d, principle %4$d /10.",
            "Guided analysis · %1$s",
            "%1$d' · GOAL · %2$s%3$s",
            "Unknown",
    };
    static final String[] DE = {
            "Gesamtes Spiel",
            "Spielaufbau",
            "Pressingverhalten",
            "Umschaltmomente",
            "Letztes Drittel",
            "Standardsituationen",
            "Gegnerbericht",
            "EVENTDATEN · StatsBomb Open Data (Public Data User Agreement)",
            "NUR VIDEO · Noch keine Eventdaten für dieses Spiel — Videoanalyse",
            "Importiert · %1$s%2$s",
            "StatsBomb-Katalog · importierte Eventdaten",
            "Studienspiel · offizieller Kanal",
            " · Eventdaten importiert",
            "Kanonische Musterbeispiel-Bibliothek",
            "Neues Spiel · offizielles Video geprüft",
            "Katalogauswahl · nur Ergebnis/Link, noch keine Eventdaten",
            "Daten: %1$s",
            "Quelle: %1$s",
            "## Phasen-Lesarten",
            "## Bericht",
            "Beobachtung: %1$s",
            "Deutung: %1$s",
            "Widerlegung: %1$s",
            "## Rückmeldung",
            "Methoden: Eventdaten sind kein Tracking; Nur-Video-Lesarten sind die Beobachtungen des Trainers, keine Messwerte. Nur für den persönlichen Gebrauch.",
            "Grundordnung",
            "Halte die erste geordnete Defensiv- und Angriffsordnung fest. Zähle Linien, nicht Trikots.",
            "Was ist ihre Grundordnung mit und gegen den Ball, und wo ist der freie Spieler?",
            "Benenne die Linienhöhen und den freien Spieler, bevor du die Formation benennst.",
            "Musterbeispiel: „Gegen den Ball stehen sie im 4–4–2 mit eingerücktem ballfernem Flügel; der freie Spieler ist ihr linker Innenverteidiger, also sollte unser erstes Anlaufen im Bogen nach rechts lenken.“",
            "Aufbauwege",
            "Verfolge den ersten Pass vom Torwart und die nächsten zwei Pässe. Welcher Seite vertrauen sie?",
            "Wohin läuft ihr Spielaufbau, und auf welchen Pass können wir springen?",
            "Achte auf die Körperstellung des Empfängers: Ein geschlossener Empfänger ist eine Einladung zum Anlaufen.",
            "Musterbeispiel: „Sie bauen links über den Außenverteidiger auf; empfängt er mit Blick zum eigenen Tor, springt unser Flügel und der Stürmer schirmt den Rückpass ab.“",
            "Pressingverhalten",
            "Beobachte, was ihr Pressing auslöst: Rückpass, unsauberer Kontakt, Seitenlinie oder gar nichts?",
            "Wann laufen sie an, wie hoch, und welchen Raum lässt das Pressing dahinter?",
            "Ein Pressing ohne Deckungsschatten ist ein Sprint, keine Falle.",
            "Musterbeispiel: „Der Auslöser ist der Pass ins Mittelfeld mit Rücken zum Tor; beide Achter springen, also gehört unsere Zehn in den Raum dahinter.“",
            "Chancenerarbeitung",
            "Notiere, wie jeder Angriff ins letzte Drittel kommt: durch, außen herum, darüber oder aus einem Fehler.",
            "Was ist ihr wiederholbarer Chancenweg, und was müssen wir zuerst schützen?",
            "Trenne den Weg, den sie wählen, von dem Weg, den der Spielstand ihnen aufzwingt.",
            "Musterbeispiel: „Ihre Chancen entstehen aus Rückpässen, nachdem der rechte Flügel den Außenverteidiger isoliert; schütze den Elfmeterpunkt vor dem kurzen Pfosten.“",
            "Standardgefahr",
            "Notiere Hereingabeart, Zone des ersten Kontakts und wer den zweiten Ball angreift.",
            "Was ist die Standardgefahr, und was ist unser Plan für Zuordnung und Entlastung?",
            "Der erste Kontakt ist nur die halbe Routine; der zweite Ball entscheidet den Schuss.",
            "Musterbeispiel: „Ecken mit Effet zum Tor in die Zone am kurzen Pfosten, zwei Blocker, ein Spieler am Strafraumrand für zweite Bälle; wir lassen eine Entlastung hoch stehen, um das Nachladen zu stoppen.“",
            "Spielplan",
            "Mache aus den Lesarten drei Prioritäten: mit Ball, gegen den Ball, Umschalten.",
            "Welche drei Spielplan-Prioritäten würdest du der Mannschaft geben?",
            "Ein Plan, der fünf Prioritäten braucht, hat keine. Ordne sie nach Rang.",
            "Musterbeispiel: „1) Ihren linken Aufbau anlaufen. 2) Rückpässe schützen. 3) Den Raum hinter ihren springenden Achtern innerhalb von zwei Pässen angreifen.“",
            "Spielaufbau",
            "Beobachte die erste Phase: Torwart, Innenverteidiger, Sechser. Wer ist frei, wer ist abgeschirmt?",
            "Wer baut sauberer auf, und welchen Pass würdest du anlaufen oder schützen?",
            "Zähle die Spieler hinter der ersten Pressinglinie, bevor du Mut beurteilst.",
            "Musterbeispiel: „Ihr Sechser ist abgeschirmt, also geht der Aufbau früh nach außen; das Anlaufen des ersten Kontakts des Außenverteidigers stellt sie an der Linie in die Falle.“",
            "Anlaufen",
            "Finde den Auslöser. Welcher genaue Pass, Kontakt oder welche Körperstellung startet den Sprung?",
            "Wessen Pressing wirkt, und was ist der Auswegpass?",
            "Beurteile das Pressing am nächsten Pass, den es erzwingt, nicht am Sprinten.",
            "Musterbeispiel: „Das Pressing wirkt, wenn der Empfänger geschlossen ist; der Ausweg ist die Verlagerung, also muss der ballferne Flügel breit bleiben.“",
            "Umschaltmomente",
            "Halte bei jedem Ballgewinn und -verlust an. Erster Blick nach vorn, erster Lauf, Restverteidigung hinter dem Ball.",
            "Wer gewinnt die fünf Sekunden nach dem Ballwechsel, und warum?",
            "Die Restverteidigung wird vor dem Angriff entschieden, nicht nach dem Verlust.",
            "Musterbeispiel: „Sie kontern mit drei Läufern, lassen aber zwei hinter dem Ball; ein sicherer Pass tötet den Konter und legt die ballferne Seite offen.“",
            "Letztes Drittel",
            "Notiere, wie Angriffe enden: Rückpass, Flanke, Distanzschuss, Ballverlust. Wo ist der freie Spieler?",
            "Woher kommen die besten Chancen, und was würdest du ändern?",
            "Chancenqualität schlägt Schussanzahl. Frage, von wo geschossen wurde.",
            "Musterbeispiel: „Die meisten Schüsse sind überhastet von außen; der freie Spieler steht am Strafraumrand, also einmal zurückspielen statt direkt flanken.“",
            "Standardsituationen",
            "Hereingabe, Blocker, erster Kontakt, zweiter Ball. Notiere die Routine, nicht nur das Ergebnis.",
            "Wer droht bei Standardsituationen, und was ist die defensive Korrektur?",
            "Eine Routine ist wiederholbar; ein Gewühl ist es nicht. Trenne beides.",
            "Musterbeispiel: „Die Verlängerung am kurzen Pfosten erzeugt den zweiten Kontakt; stelle den besten Kopfballspieler in die Verlängerungszone, nicht nur zum größten Angreifer.“",
            "Spielstand",
            "Nach jedem Tor und um Minute 60: Linienhöhe, Tempo, Wechsel, Risiko.",
            "Wie hat der Spielstand den Plan verändert, und war die Reaktion richtig?",
            "Führen und Hinterherlaufen sind verschiedene Sportarten. Benenne, was sich geändert hat.",
            "Musterbeispiel: „Beim 1:0 fielen sie fünf Meter und liefen den Sechser nicht mehr an; die richtige Antwort war frühere Breite, nicht ein weiterer Stürmer.“",
            "Heim",
            "Auswärts",
            "%1$s (%2$s / %3$s / ausgeglichen)",
            "Wer kontrolliert das Territorium (Präsenz im letzten Drittel)?",
            "Wer erarbeitet die besseren Chancen (xG, falls Daten eintreffen)?",
            "Wer droht mehr bei Standardsituationen?",
            "Wessen Pressing erzwingt mehr Fehler?",
            "Ordnungen: Rate %1$s und %2$s mit und gegen den Ball, bevor du schaust. Wo ist jeweils der freie Spieler?",
            "Schlüsselfrage: Welcher Pass, welche Zone oder welches Duell entscheidet das Territorium?",
            "Schlüsselfrage: Woher kommen die besten Chancen — durch, außen herum, darüber, Umschalten oder Standardsituation?",
            "Standard-Linse: Hereingabeart, Zone des ersten Kontakts, Besitzer des zweiten Balls.",
            "Gegner-Linse: Was würdest du deiner Mannschaft in drei Prioritäten sagen?",
            "Pressing-Linse: Benenne Auslöser und Auswegpass vor dem Anstoß.",
            "Lege die Vorhersagen unten vor jeder Aufdeckung fest. Falsch zu liegen hilft nur, wenn die Vorhersage vorher aufgeschrieben war.",
            "Kanonisches Musterbeispiel — %1$s: %2$s",
            " Lehrt: %1$s",
            "Musterbeispiel (%1$s): %2$s Achte auf die Form: erst Beobachtung, dann Bedeutung, dann Anpassung.",
            "Erste Analyse (%1$s): geführt, mit Musterbeispiel und Hinweisen.",
            "Die Rubrik-Evidenz ist noch dünn (Schnitt %1$s/10), also bleibt die volle Führung.",
            "Die Evidenz sagt, du kannst diesen Typ allein: Versuche es selbstständig, vollständiger Bericht festgelegt vor jeder Aufdeckung.",
            "Die Führung blendet aus: Impulse bleiben, Hinweise nur auf Anfrage, Musterbeispiel nach deiner Festlegung.",
            "Weiter: %1$s",
            "Heutige Analyse: %1$s",
            "Nächste Analyse: %1$s",
            "%1$s Wähle irgendein Spiel — neue Spiele sind willkommen; Nur-Video-Lesarten werden gespeichert und erneut geprüft, wenn Daten eintreffen.",
            "Stufe 1 · Geführt (Musterbeispiel + Hinweise)",
            "Stufe 1 · Geführt, Führung blendet aus (Hinweise auf Anfrage)",
            "Stufe 2 · Selbstständig (keine Aufdeckung vor dem vollständigen Bericht)",
            "Stufe 3 · Rückmeldung",
            "Geführte Spielanalyse",
            "Geführte Spielanalyse · %1$s",
            "Noch keine Eventdaten für dieses Spiel — für erneute Prüfung gespeichert.",
            "Nur-Video-Lesart — für erneute Prüfung gespeichert, falls StatsBomb dieses Spiel veröffentlicht.",
            "Noch keine Eventdaten für dieses Spiel — Videoanalyse. Die Rückmeldung unten beurteilt nur die Begründungsqualität; keine Spieldaten wurden erfunden.",
            "Deine festgelegten Lesarten bleiben gespeichert. Veröffentlicht StatsBomb dieses Spiel und importierst du es, werden sie gegen die Daten erneut geprüft.",
            "Daten-Neuprüfung: StatsBomb-Eventdaten für dieses Spiel wurden nach deiner Videoanalyse importiert. Deine ursprünglichen festgelegten Lesarten wurden unverändert dagegen geprüft.",
            "Verortete Aktionen im letzten Drittel: %1$s %2$s, %3$s %4$s (Anteil der Eventorte, kein Tracking-Field-Tilt). %5$s %6$s",
            "Anteil verorteter Aktionen im letzten Drittel von %1$s",
            "Chancenqualität: %1$s %2$s\n%3$s\n%4$s\n%5$s\n%6$s",
            "Standard-xG: %1$s %2$s, %3$s %4$s aus Play-Pattern-Events in der Datei.",
            "Pressing-Evidenz (Auslöser + Ballgewinne im letzten Drittel): %1$s %2$s, %3$s %4$s.",
            "Für diese Vorhersage gibt es keine Datenprüfung.",
            "gespeicherte Eventdaten",
            "Progressive Pässe: %1$s %2$d, %3$s %4$d. %5$s",
            "Schüsse innerhalb von 15 Sekunden nach Ballgewinn/Abfangen (Eventsequenz-Proxy): %1$s %2$d, %3$s %4$d. Erzwungene Ballverluste: %5$s %6$d, %7$s %8$d.",
            " Kontext der besten Chance: %1$s (Schusskontext aus dem Eventort; Spielerpositionen aus dem Freeze-Frame werden im aktuellen normalisierten Modell nicht aufbewahrt).",
            "Tore in der Datei: %1$s %2$d, %3$s %4$d. %5$s %6$s",
            "Eventdaten-Rückmeldung aus %1$d gespeicherten Events%2$s. StatsBomb Open Data, Public Data User Agreement.",
            " (gekürzte Stichprobe — Zahlen sind Stichprobenzahlen, keine Gesamtwerte des Spiels)",
            "diese Eventdatei",
            "gespeicherte Events als Anteil der vollständigen Datei",
            "Territorium: verortete Aktionen im letzten Drittel %1$s %2$s, %3$s %4$s (Anteil der Eventorte; keine Trackingdaten, also keine Pitch-Control-Behauptung).",
            "Sequenzen: %1$s %2$s Proxy aufeinanderfolgender Events — die normalisierte Datei hat keine Ballbesitz-ID.",
            "Deine Behauptung gegen die Daten: %1$s",
            "Zahlen progressiver Pässe und Bahnanteile beschreiben, wohin verortete Pässe in dieser Eventdatei gingen, wobei das Intervall des Vorwärtsanteils seine Stichprobengröße zeigt.",
            "Aufbaustruktur oder Nutzung des freien Spielers; Eventdaten haben keine Positionen ohne Ball, also steht die Ordnung zwischen Pässen nicht in dieser Datei.",
            "schaue zwei Aufbausequenzen gegen die Bahn, die die Zahlen begünstigen, und benenne den freien Spieler, den die Daten nicht sehen können.",
            "abgeleitete Auslöser zählen Pressingaktionen, die den Ball innerhalb von 3 Sekunden und 10 Yards erreichten, und der Anteil erzwungener Fehler trägt sein Intervall.",
            "dass das Pressing gut organisiert war oder die Fehler verursacht hat; Auslöser sind eine abgeleitete Regel über Events, keine aufgezeichnete Pressingstruktur.",
            "schaue die erzwungenen Fehler und ein überspieltes Pressing und prüfe Auslöser und Deckungsschatten, die die Events nicht zeigen können.",
            "Umschaltschüsse sind ein Eventsequenz-Proxy: Schüsse innerhalb von 15 Sekunden nach Ballgewinn oder Abfangen in der gespeicherten Reihenfolge.",
            "Konterqualität oder -geschwindigkeit; ohne Tracking gibt es in dieser Datei keine Laufwege, Abstände oder defensive Rückzugsordnung.",
            "schaue den Ballgewinn vor jedem Umschaltschuss und prüfe, ob die Abwehr wirklich ungeordnet war.",
            "Anbieter-xG summiert die Chancen in der Datei, und die ungefähre Torzahl-Spanne zeigt, wie weit Tore allein durch Abschlussvarianz vom xG liegen können.",
            "dass ein Team dauerhaft gut oder schlecht abgeschlossen hat oder dass das Anbieter-xG-Modell bei diesen Schüssen recht hat.",
            "schaue die größte Chance jedes Teams und vergleiche xG mit Toren über mehr Spiele, bevor du Abschlüsse beurteilst.",
            "Standardgruppen lesen nur play_pattern, und das xG jeder Gruppe trägt eine Verlässlichkeitsnote aus ihrer Schussanzahl.",
            "Routinenqualität aus einer Handvoll Hereingaben; ein Spiel enthält selten genug Standardsituationen, um Design von Varianz zu trennen.",
            "schaue jede Hereingabe in der größten Gruppe und vergleiche dieselbe Routine über mehr Spiele.",
            "Tore in der Datei und Tempoblöcke beschreiben, wann aufgezeichnete Events fielen, mit angegebenem n.",
            "Spielplanerfolg oder Mannschaftsordnung; Tempo auf einer gekürzten Stichprobe beschreibt die Stichprobe, und Eventdaten tragen keine Formation zwischen Events.",
            "prüfe den ruhigsten Block auf Video: War es Kontrolle, eine Flaute oder fehlende Events?",
            "diese Zahlen beschreiben die gespeicherten Events, mit n und Intervallen, wo ein Anteil gelesen wird.",
            "Ursache, Absicht oder was als Nächstes geschieht. %1$s",
            "schaue die Momente hinter der größten Zahl und vergleiche Gleiches mit Gleichem über mehr Spiele.",
            "Spiel: %1$s · Fokus %2$s · %3$s",
            "Stufe: %1$s",
            "Evidenzgrenzen: %1$s %2$s Intervalle, n und Verlässlichkeitsnoten in den Evidenzzeilen gehören zur Lesart; fordere jede Behauptung heraus, die ihnen vorauseilt.",
            "Vorhersage %1$s: gewählt %2$s%3$s · Urteil %4$s%5$s",
            " weil %1$s",
            "Lesart %1$s %2$s%3$s · Entscheidung %4$s%5$s · Urteil %6$s",
            " · Anpassung %1$s",
            "Bericht-Beobachtung: %1$s",
            "Bericht-Deutung: %1$s",
            "Bericht-Widerlegung: %1$s",
            "Bericht-Prinzip: %1$s",
            "Rubrik (Begründungsqualität, nicht Spielwahrheit): Beobachtung %1$d, Deutung %2$d, Widerlegung %3$d, Prinzip %4$d /10.",
            "Geführte Analyse · %1$s",
            "%1$d' · TOR · %2$s%3$s",
            "Unbekannt",
    };
    static final int[] RES = {
            R.string.gmm_focus_full_match,
            R.string.gmm_focus_build_up,
            R.string.gmm_focus_pressing,
            R.string.gmm_focus_transitions,
            R.string.gmm_focus_final_third,
            R.string.gmm_focus_set_pieces,
            R.string.gmm_focus_opposition,
            R.string.gmm_data_label_event,
            R.string.gmm_data_label_video,
            R.string.gmm_source_imported,
            R.string.gmm_source_stored,
            R.string.gmm_source_study,
            R.string.gmm_source_study_event,
            R.string.gmm_source_canonical,
            R.string.gmm_source_manual,
            R.string.gmm_source_catalogue,
            R.string.gmm_report_data,
            R.string.gmm_report_source,
            R.string.gmm_report_phase_reads,
            R.string.gmm_report_heading,
            R.string.gmm_report_observation,
            R.string.gmm_report_interpretation,
            R.string.gmm_report_falsification,
            R.string.gmm_report_feedback,
            R.string.gmm_report_methods,
            R.string.gmm_opp_shape_title,
            R.string.gmm_opp_shape_watch,
            R.string.gmm_opp_shape_decide,
            R.string.gmm_opp_shape_hint,
            R.string.gmm_opp_shape_example,
            R.string.gmm_opp_buildup_title,
            R.string.gmm_opp_buildup_watch,
            R.string.gmm_opp_buildup_decide,
            R.string.gmm_opp_buildup_hint,
            R.string.gmm_opp_buildup_example,
            R.string.gmm_opp_press_title,
            R.string.gmm_opp_press_watch,
            R.string.gmm_opp_press_decide,
            R.string.gmm_opp_press_hint,
            R.string.gmm_opp_press_example,
            R.string.gmm_opp_chances_title,
            R.string.gmm_opp_chances_watch,
            R.string.gmm_opp_chances_decide,
            R.string.gmm_opp_chances_hint,
            R.string.gmm_opp_chances_example,
            R.string.gmm_opp_setpieces_title,
            R.string.gmm_opp_setpieces_watch,
            R.string.gmm_opp_setpieces_decide,
            R.string.gmm_opp_setpieces_hint,
            R.string.gmm_opp_setpieces_example,
            R.string.gmm_opp_gameplan_title,
            R.string.gmm_opp_gameplan_watch,
            R.string.gmm_opp_gameplan_decide,
            R.string.gmm_opp_gameplan_hint,
            R.string.gmm_opp_gameplan_example,
            R.string.gmm_main_buildup_title,
            R.string.gmm_main_buildup_watch,
            R.string.gmm_main_buildup_decide,
            R.string.gmm_main_buildup_hint,
            R.string.gmm_main_buildup_example,
            R.string.gmm_main_pressing_title,
            R.string.gmm_main_pressing_watch,
            R.string.gmm_main_pressing_decide,
            R.string.gmm_main_pressing_hint,
            R.string.gmm_main_pressing_example,
            R.string.gmm_main_transitions_title,
            R.string.gmm_main_transitions_watch,
            R.string.gmm_main_transitions_decide,
            R.string.gmm_main_transitions_hint,
            R.string.gmm_main_transitions_example,
            R.string.gmm_main_finalthird_title,
            R.string.gmm_main_finalthird_watch,
            R.string.gmm_main_finalthird_decide,
            R.string.gmm_main_finalthird_hint,
            R.string.gmm_main_finalthird_example,
            R.string.gmm_main_setpieces_title,
            R.string.gmm_main_setpieces_watch,
            R.string.gmm_main_setpieces_decide,
            R.string.gmm_main_setpieces_hint,
            R.string.gmm_main_setpieces_example,
            R.string.gmm_main_gamestate_title,
            R.string.gmm_main_gamestate_watch,
            R.string.gmm_main_gamestate_decide,
            R.string.gmm_main_gamestate_hint,
            R.string.gmm_main_gamestate_example,
            R.string.gmm_pred_home,
            R.string.gmm_pred_away,
            R.string.gmm_pred_format,
            R.string.gmm_pred_territory,
            R.string.gmm_pred_chances,
            R.string.gmm_pred_setpieces,
            R.string.gmm_pred_pressing,
            R.string.gmm_brief_shapes,
            R.string.gmm_brief_key_territory,
            R.string.gmm_brief_key_chances,
            R.string.gmm_brief_setpiece_lens,
            R.string.gmm_brief_opposition_lens,
            R.string.gmm_brief_pressing_lens,
            R.string.gmm_brief_commit,
            R.string.gmm_worked_canonical,
            R.string.gmm_worked_teaches,
            R.string.gmm_worked_phase,
            R.string.gmm_prog_first,
            R.string.gmm_prog_thin,
            R.string.gmm_prog_solo,
            R.string.gmm_prog_fade,
            R.string.gmm_assign_continue,
            R.string.gmm_assign_today,
            R.string.gmm_assign_next,
            R.string.gmm_assign_line,
            R.string.gmm_stage_guided_full,
            R.string.gmm_stage_guided_fading,
            R.string.gmm_stage_solo,
            R.string.gmm_stage_feedback,
            R.string.gmm_session_title,
            R.string.gmm_evidence_title,
            R.string.gmm_fb_no_data_pred,
            R.string.gmm_fb_video_read,
            R.string.gmm_fb_no_data_1,
            R.string.gmm_fb_no_data_2,
            R.string.gmm_fb_recheck,
            R.string.gmm_judge_territory,
            R.string.gmm_judge_share_label,
            R.string.gmm_judge_chances,
            R.string.gmm_judge_setpieces,
            R.string.gmm_judge_pressing,
            R.string.gmm_judge_none,
            R.string.gmm_judge_stored_source,
            R.string.gmm_ev_progressive,
            R.string.gmm_ev_transitions,
            R.string.gmm_ev_best_chance,
            R.string.gmm_ev_goals,
            R.plurals.gmm_fb_event_data,
            R.string.gmm_fb_trimmed,
            R.string.gmm_fb_this_file,
            R.string.gmm_fb_stored_share,
            R.string.gmm_fb_territory,
            R.string.gmm_fb_sequences,
            R.string.gmm_fb_claim,
            R.string.gmm_interp_buildup_means,
            R.string.gmm_interp_buildup_not,
            R.string.gmm_interp_buildup_next,
            R.string.gmm_interp_pressing_means,
            R.string.gmm_interp_pressing_not,
            R.string.gmm_interp_pressing_next,
            R.string.gmm_interp_transitions_means,
            R.string.gmm_interp_transitions_not,
            R.string.gmm_interp_transitions_next,
            R.string.gmm_interp_finalthird_means,
            R.string.gmm_interp_finalthird_not,
            R.string.gmm_interp_finalthird_next,
            R.string.gmm_interp_setpieces_means,
            R.string.gmm_interp_setpieces_not,
            R.string.gmm_interp_setpieces_next,
            R.string.gmm_interp_gamestate_means,
            R.string.gmm_interp_gamestate_not,
            R.string.gmm_interp_gamestate_next,
            R.string.gmm_interp_default_means,
            R.string.gmm_interp_default_not,
            R.string.gmm_interp_default_next,
            R.string.gmm_coach_match,
            R.string.gmm_coach_stage,
            R.string.gmm_coach_limits,
            R.string.gmm_coach_prediction,
            R.string.gmm_coach_because,
            R.string.gmm_coach_read,
            R.string.gmm_coach_adjustment,
            R.string.gmm_coach_report_obs,
            R.string.gmm_coach_report_interp,
            R.string.gmm_coach_report_fals,
            R.string.gmm_coach_report_principle,
            R.string.gmm_coach_rubric,
            R.string.gmm_coach_title,
            R.string.gmm_timeline_goal,
            R.string.gmm_shape_unknown,
    };

    private GuidedMatchModelCopy() { }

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
