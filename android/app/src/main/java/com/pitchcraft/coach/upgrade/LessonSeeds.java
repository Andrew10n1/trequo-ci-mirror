package com.pitchcraft.coach.upgrade;

import static com.pitchcraft.coach.upgrade.LessonSeed.p;
import static com.pitchcraft.coach.upgrade.LessonSeed.seed;

import java.util.List;

/**
 * Content-breadth seeds, 15 Dec 2026. Repairs thin tracks from the
 * 14 Dec 2026 professor audit (l8=3, l1=4, l5=7 lessons) and the thin
 * set-piece / goalkeeping specialisms, plus a reflective-practice format.
 * Track codes only: the audit does not name l1/l5/l8 themes, so none are
 * invented here. Every cue/diagram/question is written in own words for
 * this file; all seeds UNREVIEWED pending a qualified reviewer.
 * Homes use plain labels: Plan training, Drills shelf, Analyse match, My team.
 */
public final class LessonSeeds {
    private LessonSeeds() {}

    public static final List<LessonSeed> ALL = List.of(
        // ---- l1 (was 4): receiving and support basics ----
        seed("l1-scan-first", "l1", "Drills shelf", "Look before the ball arrives",
            "Scan over both shoulders before the pass is played, not after.",
            List.of(p(30,50,"passer"), p(55,50,"receiver"), p(70,35,"pressure"), p(55,20,"free space")),
            "Commit: where is the pressure coming from - left, right, or behind?"),
        seed("l1-open-body", "l1", "Drills shelf", "Open body, see the pitch",
            "Side-on shape lets you see ball, marker and next pass at once.",
            List.of(p(25,70,"passer"), p(50,50,"receiver side-on"), p(75,30,"next pass")),
            "Commit: which foot receives if you want to play forward first time?"),
        seed("l1-first-touch", "l1", "Drills shelf", "First touch away from trouble",
            "Touch the ball into the space your scan found, away from pressure.",
            List.of(p(40,50,"receiver"), p(52,42,"marker"), p(62,62,"touch into space")),
            "Commit: touch left or right here - and what did your scan tell you?"),
        seed("l1-support-angle", "l1", "Plan training", "Support where you can be seen",
            "Stand where the ball carrier can see you without turning around.",
            List.of(p(45,50,"ball"), p(60,30,"support angle"), p(60,72,"hidden support"), p(52,50,"marker")),
            "Commit: which support player can actually receive this pass?"),
        seed("l1-pass-weight", "l1", "Drills shelf", "Pass weight is a message",
            "Firm to feet says turn; soft into space says run onto it.",
            List.of(p(30,50,"passer"), p(55,50,"receiver"), p(72,50,"space ahead")),
            "Commit: firm to feet or soft ahead - what does the receiver need?"),
        seed("l1-talk-early", "l1", "My team", "Name, then information",
            "Say the name first, then one clear fact: man on, turn, or time.",
            List.of(p(45,55,"receiver"), p(38,35,"caller"), p(58,48,"closing marker")),
            "Commit: what exactly do you shout, in three words or fewer?"),

        // ---- l5 (was 7): team shape in and out of possession ----
        seed("l5-rest-defence", "l5", "Analyse match", "Guard the counter while attacking",
            "Keep enough players behind the ball to stop the first counter pass.",
            List.of(p(80,40,"attack"), p(55,50,"rest defence"), p(35,50,"cover"), p(15,50,"GK")),
            "Commit: how many stay back here - and who is first to the loose ball?"),
        seed("l5-counterpress", "l5", "Plan training", "React together after loss",
            "Nearest presses the ball, next two lock the easy passes out.",
            List.of(p(60,50,"lost ball"), p(56,44,"press"), p(66,36,"lock pass"), p(66,64,"lock pass")),
            "Commit: who presses and who locks - can you name all three jobs?"),
        seed("l5-compact-block", "l5", "Analyse match", "Compact means short distances",
            "Lines close together leave no room to play between them.",
            List.of(p(35,30,"back line"), p(45,50,"midfield line"), p(55,70,"front line"), p(50,50,"no space")),
            "Commit: where is the gap an opponent would play through?"),
        seed("l5-switch-point", "l5", "Analyse match", "Switch to attack the weak side",
            "Move the block one way, then play fast to the free far side.",
            List.of(p(40,20,"crowded side"), p(50,50,"switch pass"), p(65,82,"free winger")),
            "Commit: switch now or one more pass - what tells you?"),
        seed("l5-third-man", "l5", "Drills shelf", "Third man runs free",
            "Pass into feet, set it back, third player runs beyond the marker.",
            List.of(p(35,60,"passer"), p(52,50,"set back"), p(68,38,"third man run"), p(58,44,"marker")),
            "Commit: who is free here, and when must the run start?"),
        seed("l5-bait-press", "l5", "My team", "Invite the press, play past it",
            "Slow passes near your box can pull opponents out of shape.",
            List.of(p(18,50,"GK"), p(30,35,"centre back"), p(45,50,"free midfielder"), p(38,42,"presser")),
            "Commit: is the press baited yet, or do you play long now?"),

        // ---- l8 (was 3): reviewing, evidence, portfolio ----
        seed("l8-decision-log", "l8", "My team", "Log the decision, not the result",
            "Write what you knew when you decided, before you know the score.",
            List.of(p(30,50,"moment"), p(50,35,"options seen"), p(70,50,"choice made")),
            "Commit: what did you know at that moment - no hindsight allowed?"),
        seed("l8-evidence-feeling", "l8", "Analyse match", "Evidence first, feeling second",
            "Count three moments before trusting a strong match feeling.",
            List.of(p(35,30,"clip 1"), p(50,50,"clip 2"), p(65,70,"clip 3")),
            "Commit: predict the count before you check the clips - how many?"),
        seed("l8-session-audit", "l8", "Plan training", "Audit your own session",
            "Did players practise the match problem, or just stay busy?",
            List.of(p(30,50,"session drill"), p(55,50,"match problem"), p(78,50,"same picture?")),
            "Commit: what score 1-5 for match likeness, before the rubric?"),
        seed("l8-player-talk", "l8", "My team", "Prepare the hard conversation",
            "One observed fact, one question, one agreed next step.",
            List.of(p(35,50,"fact"), p(55,50,"question"), p(75,50,"next step")),
            "Commit: what is your opening sentence - fact only, no judgement?"),
        seed("l8-philosophy-line", "l8", "My team", "Say your game in one line",
            "If players cannot repeat your idea, it is not clear yet.",
            List.of(p(25,50,"your idea"), p(50,50,"one line"), p(75,50,"players repeat it")),
            "Commit: what is your one line, in twelve words maximum?"),
        seed("l8-portfolio-proof", "l8", "My team", "Portfolio needs dated proof",
            "Save plan, clip and reflection together, dated, per session.",
            List.of(p(30,35,"plan"), p(50,55,"clip"), p(70,35,"reflection")),
            "Commit: which of the three is missing from your last session?"),

        // ---- set-piece specialism (thin in audit) ----
        seed("sp-corner-near-post", "set-piece", "Plan training", "Near-post flick changes angles",
            "A flick at the near post turns one cross into two chances.",
            List.of(p(98,5,"corner"), p(90,42,"near-post runner"), p(94,50,"goal"), p(86,58,"far-post runner")),
            "Commit: who attacks the flick and who gambles far post?"),
        seed("sp-zonal-plus-players", "set-piece", "Analyse match", "Zones plus markers",
            "Guard the dangerous spaces, mark the dangerous people.",
            List.of(p(88,35,"zone"), p(88,50,"zone"), p(88,65,"zone"), p(82,50,"marker on threat")),
            "Commit: which opponent gets a marker instead of a zone?"),
        seed("sp-throw-routine", "set-piece", "Drills shelf", "Throw-ins are set pieces too",
            "Rehearse two throw routines: safe keep, and attack the line.",
            List.of(p(60,2,"thrower"), p(66,14,"receiver"), p(78,10,"runner down line")),
            "Commit: safe or attacking routine here - what is the score state?"),
        seed("sp-wall-jobs", "set-piece", "Plan training", "Wall, keeper, edge: three jobs",
            "Wall covers one side, keeper owns the other, edge guards rebounds.",
            List.of(p(78,50,"free kick"), p(86,44,"wall"), p(95,58,"keeper side"), p(84,66,"edge guard")),
            "Commit: which side does the keeper own - and who told the wall?"),
        seed("sp-second-ball", "set-piece", "Analyse match", "Win the second ball",
            "Most set-piece goals start after the first clearance drops.",
            List.of(p(90,50,"first contact"), p(80,42,"clearance"), p(74,55,"second ball hunter")),
            "Commit: where do you stand for the clearance drop zone?"),

        // ---- goalkeeping specialism (thin in audit) ----
        seed("gk-starting-position", "goalkeeping", "Drills shelf", "Start where you can reach both posts",
            "Small steps on an arc keep every shot angle reachable.",
            List.of(p(95,50,"goal"), p(88,50,"keeper arc"), p(60,35,"ball"), p(88,38,"near post side")),
            "Commit: step left, right, or stay - where is the shot coming from?"),
        seed("gk-set-position", "goalkeeping", "Drills shelf", "Be still when the shot is struck",
            "Set feet and quiet hands beat bouncing as the ball is hit.",
            List.of(p(70,50,"shooter"), p(88,50,"keeper set"), p(95,50,"goal")),
            "Commit: set early or stay moving - what does the striker's touch say?"),
        seed("gk-distribution-choice", "goalkeeping", "My team", "Distribution starts the attack",
            "Short to the free player, long only when the press has won.",
            List.of(p(12,50,"keeper"), p(28,30,"free fullback"), p(28,70,"marked fullback"), p(55,50,"long target")),
            "Commit: short left, short right, or long - who is actually free?"),
        seed("gk-cross-decision", "goalkeeping", "Analyse match", "Claim, punch, or stay: decide early",
            "Call early and loud; a late decision helps nobody.",
            List.of(p(92,8,"cross"), p(90,45,"keeper"), p(84,55,"crowd"), p(95,50,"goal")),
            "Commit: claim, punch, or stay - which, before the cross lands?"),
        seed("gk-one-v-one", "goalkeeping", "Drills shelf", "Delay, then spread",
            "Slow the striker first; spread big only as they commit.",
            List.of(p(72,50,"striker"), p(86,50,"keeper delaying"), p(95,50,"goal")),
            "Commit: rush out or hold - how heavy was the striker's touch?"),

        // ---- reflective practice format (audit gap for l8/l5) ----
        seed("rp-what-happened", "reflective", "My team", "Reflect step 1: what happened",
            "Describe the moment in facts only: who, where, what next.",
            List.of(p(35,50,"moment"), p(55,35,"who"), p(55,65,"where")),
            "Commit: what is the moment in one factual sentence, no blame?"),
        seed("rp-what-evidence", "reflective", "Analyse match", "Reflect step 2: what is the evidence",
            "One clip or count beats ten strong opinions.",
            List.of(p(35,50,"opinion"), p(60,50,"clip or count"), p(80,50,"verdict")),
            "Commit: which clip or count will you check first?"),
        seed("rp-what-else", "reflective", "My team", "Reflect step 3: what else could work",
            "Name one real alternative you could have chosen instead.",
            List.of(p(40,50,"choice made"), p(62,32,"alternative A"), p(62,68,"alternative B")),
            "Commit: which alternative would you test next time?"),
        seed("rp-next-test", "reflective", "Plan training", "Reflect step 4: the next test",
            "End reflection with one dated test in the next session.",
            List.of(p(30,50,"lesson"), p(55,50,"next session test"), p(80,50,"count it")),
            "Commit: what will you count, and in which session, to check it?")
    );
}
