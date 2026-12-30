package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;

/**
 * One guided question per clip, ported from the web lab ({@code js/lab.js} GUIDED_PROMPTS and
 * CHALLENGES) — audit fix #5. The web lab asks one question per clip depending on what the
 * clip shows, and challenges the coach to name what they saw before they watch a solution.
 * This class is the Android half of that: it picks the question from the clip's phase, and
 * matches the clip to a challenge by its dominant event type.
 *
 * Nothing here judges the answer. The guided answer is the coach's own words, stored on the
 * clip; the self-mark is the coach counting, against the challenge's own evaluate lines,
 * how many of the four things they saw. A self-mark is a count of named things, not a grade.
 */
final class ClipGuided {

    /** Phase ids a clip can carry, in the same words MatchClipStore.Clip.phase uses. */
    static final String PHASE_IN_POSSESSION = "in-possession";
    static final String PHASE_OUT_OF_POSSESSION = "out-of-possession";
    static final String PHASE_ATTACKING_TRANSITION = "attacking-transition";
    static final String PHASE_DEFENSIVE_TRANSITION = "defensive-transition";
    static final String PHASE_SET_PIECE = "set-piece";

    /** The six guided prompts from js/lab.js, keyed by the question they ask. */
    static final String[][] GUIDED_PROMPTS = {
            {"Structures", "Which shape are you in? What does each unit do when the ball moves?"},
            {"Objectives", "What are you trying to do in possession? How do you progress — through, around, or over?"},
            {"Space & time", "Where is the space? Who creates it, and who uses it first?"},
            {"Key moments", "Which moment decided this passage — a duel, a run, a decision? What changed after it?"},
            {"Opponent intention", "What is the opponent trying to do? What would you do to stop it?"},
            {"Solutions", "What are your options from here? Which one do you take, and why?"},
    };

    /** A challenge from js/lab.js: a situation and the four things to look for in it. */
    static final class Challenge {
        final String id;
        final String title;
        final String situation;
        final String[] evaluate;
        Challenge(String id, String title, String situation, String[] evaluate) {
            this.id = id;
            this.title = title;
            this.situation = situation;
            this.evaluate = evaluate;
        }
    }

    static final Challenge[] CHALLENGES = {
            new Challenge("ch1", "The bypassed press",
                    "Their press is beaten in one pass. What did the passer see that the pressers did not?",
                    new String[]{
                            "Name the trigger — what invited the press.",
                            "Name the passing lane the press left open.",
                            "Name who received and what they did first.",
                            "Name what the press should have done instead."}),
            new Challenge("ch2", "Low block, no space",
                    "Eleven behind the ball and no room between the lines. How do you open it?",
                    new String[]{
                            "Name the space that is still open — wide, deep, or behind.",
                            "Name the runner who can attack it.",
                            "Name the pass that finds them.",
                            "Name the risk if the pass fails."}),
            new Challenge("ch3", "The counter-attack trade",
                    "You win the ball high and the game opens up. When do you go, and when do you keep it?",
                    new String[]{
                            "Name how many opponents are behind the ball.",
                            "Name the first pass after the win — forward or safe.",
                            "Name the runner the defence cannot track.",
                            "Name what you do if the counter dies."}),
    };

    private ClipGuided() {
    }

    /** Event types AnalyseHub logs that set up each challenge, in CHALLENGES order. */
    private static final String[] PRESS_BYPASS_EVENTS = {"Press won", "Turnover"};
    private static final String[] LOW_BLOCK_EVENTS = {"Key pass", "Line break", "Cross"};
    private static final String[] DEAD_BALL_AND_COUNTER_EVENTS = {"Corner", "Free kick", "Throw-in", "Chance", "Goal"};

    /**
     * The guided question for a clip, from its phase. In possession the question is what the
     * team is trying to do; out of possession it is what the opponent is trying to do; a
     * transition is about the space or the moment it turns on; a set piece is about the
     * options from here. An untagged clip gets the structures question — start with the shape.
     */
    static String[] guidedPrompt(String phase) {
        if (PHASE_IN_POSSESSION.equals(phase)) return GUIDED_PROMPTS[1];
        if (PHASE_OUT_OF_POSSESSION.equals(phase)) return GUIDED_PROMPTS[4];
        if (PHASE_ATTACKING_TRANSITION.equals(phase)) return GUIDED_PROMPTS[2];
        if (PHASE_DEFENSIVE_TRANSITION.equals(phase)) return GUIDED_PROMPTS[3];
        if (PHASE_SET_PIECE.equals(phase)) return GUIDED_PROMPTS[5];
        return GUIDED_PROMPTS[0];
    }

    /** The guided question text for a clip, or "" when the clip is null. */
    static String guidedQuestion(String phase) {
        String[] p = guidedPrompt(phase);
        return p[0] + " — " + p[1];
    }

    /** German-flag prompt pair; the no-flag form stays canonical English. */
    static String[] guidedPrompt(String phase, boolean german) {
        if (!german) return guidedPrompt(phase);
        int base;
        if (PHASE_IN_POSSESSION.equals(phase)) base = MatchLabReportCopy.C_PROMPT_OBJECTIVES_TITLE;
        else if (PHASE_OUT_OF_POSSESSION.equals(phase)) base = MatchLabReportCopy.C_PROMPT_OPPONENT_TITLE;
        else if (PHASE_ATTACKING_TRANSITION.equals(phase)) base = MatchLabReportCopy.C_PROMPT_SPACE_TITLE;
        else if (PHASE_DEFENSIVE_TRANSITION.equals(phase)) base = MatchLabReportCopy.C_PROMPT_KEY_TITLE;
        else if (PHASE_SET_PIECE.equals(phase)) base = MatchLabReportCopy.C_PROMPT_SOLUTIONS_TITLE;
        else base = MatchLabReportCopy.C_PROMPT_STRUCTURES_TITLE;
        return new String[]{MatchLabReportCopy.copy(true, base),
                MatchLabReportCopy.copy(true, base + 1)};
    }

    /** German-flag guided question text, same phase mapping as the canonical form. */
    static String guidedQuestion(String phase, boolean german) {
        String[] p = guidedPrompt(phase, german);
        return p[0] + " \u2014 " + p[1];
    }

    /**
     * The challenge a clip earns, from its dominant event type (the event type the clip
     * contains most). A press or a turnover is the bypassed press; a pass or a possession
     * moment against a low block is the low block; a set piece or a counter is the
     * counter-attack trade. Null when nothing matches — not every clip is a challenge.
     * The event types are the ones AnalyseHub logs, so a clip can only earn a challenge
     * from events the coach actually logged.
     */
    /**
     * The challenge a clip earns, from its dominant event type (the event type the clip
     * contains most). A press or a turnover is the bypassed press; a pass or a possession
     * moment against a low block is the low block; a set piece or a counter is the
     * counter-attack trade. Null when nothing matches — not every clip is a challenge.
     * The event types are the ones AnalyseHub logs, so a clip can only earn a challenge
     * from events the coach actually logged.
     */
    static Challenge challengeFor(String dominantEventType) {
        if (dominantEventType == null) return null;
        if (inGroup(PRESS_BYPASS_EVENTS, dominantEventType)) return CHALLENGES[0];
        if (inGroup(LOW_BLOCK_EVENTS, dominantEventType)) return CHALLENGES[1];
        if (inGroup(DEAD_BALL_AND_COUNTER_EVENTS, dominantEventType)) return CHALLENGES[2];
        return null;
    }

    /**
     * German-flag challenge, same id and event mapping; display copy only.
     * The no-flag form stays canonical English because its title is stored
     * as a portfolio lab-entry title — screen wiring to this overload is a
     * separate UI slice, so stored titles never change language silently.
     */
    static Challenge challengeFor(String dominantEventType, boolean german) {
        Challenge en = challengeFor(dominantEventType);
        if (en == null || !german) return en;
        int base = "ch1".equals(en.id) ? MatchLabReportCopy.C_CH1_TITLE
                : "ch2".equals(en.id) ? MatchLabReportCopy.C_CH2_TITLE
                : MatchLabReportCopy.C_CH3_TITLE;
        return new Challenge(en.id, MatchLabReportCopy.copy(true, base),
                MatchLabReportCopy.copy(true, base + 1),
                new String[]{MatchLabReportCopy.copy(true, base + 2),
                        MatchLabReportCopy.copy(true, base + 3),
                        MatchLabReportCopy.copy(true, base + 4),
                        MatchLabReportCopy.copy(true, base + 5)});
    }

    private static boolean inGroup(String[] group, String eventType) {
        for (String member : group) if (member.equals(eventType)) return true;
        return false;
    }


    /**
     * The dominant event type of a list of event types — the one that appears most, ties
     * going to the first seen. "" when the list is empty or null.
     */
    static String dominantEventType(List<String> eventTypes) {
        if (eventTypes == null || eventTypes.isEmpty()) return "";
        String best = "";
        int bestCount = 0;
        for (String t : eventTypes) {
            if (t == null) continue;
            int n = 0;
            for (String u : eventTypes) if (t.equals(u)) n++;
            if (n > bestCount) {
                bestCount = n;
                best = t;
            }
        }
        return best;
    }

    /**
     * The self-mark rubric for a challenge: one line per evaluate item, so the screen can
     * show them as four checkboxes and store how many the coach ticked (0-4) on the clip.
     * The count is the self-mark — the app never turns it into a grade.
     */
    static List<String> selfMarkLines(Challenge challenge) {
        List<String> out = new ArrayList<>();
        if (challenge == null) return out;
        for (String line : challenge.evaluate) out.add(line);
        return out;
    }
}
