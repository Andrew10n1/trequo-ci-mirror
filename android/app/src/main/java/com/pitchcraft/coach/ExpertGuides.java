package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;

/**
 * Expert evaluation guides for match analysis, ported verbatim from the web Match Study
 * (js/lab.js CHALLENGES[].evaluate, 4 Dec 2026). The web lab has guided analysis, tactical
 * challenges with expert evaluation guides, a scouting auto-report and PDF export; none of it
 * reaches the Android Match Study. These guides are the self-mark rubric for a match review
 * (MatchReviewEngine.selfMark) and for a clip analysis (MatchLabScreen): the learner ticks
 * which guide points their own analysis met, and the mark is stored with the review — a
 * self-mark, labelled as such, never presented as an expert grade.
 *
 * <p>Problem -> guide mapping (authored, stated here, not source-verified): the bypassed-press
 * guide fits a press that wins nothing; the low-block guide fits chance creation against a
 * deep block; the counter-attack-trade guide fits both leaks after losing the ball (turnovers
 * in midfield and chances conceded right after a loss). "unclear" has no guide: there is no
 * expert answer to mark against yet.
 *
 * <p>Pure Java, no Android classes.
 */
final class ExpertGuides {
    static final class Guide {
        final String id;
        final String title;
        final String situation;
        final String[] items;

        Guide(String id, String title, String situation, String[] items) {
            this.id = id;
            this.title = title;
            this.situation = situation;
            this.items = items;
        }
    }

    static final List<Guide> GUIDES = new ArrayList<>();

    static {
        GUIDES.add(new Guide("ch1", "The bypassed press",
                "You press high with your forwards. The opponent's six drops between the centre-backs and every pass over your first line releases their 8 into the pocket. You're chasing shadows — but your players ARE running.",
                new String[]{
                        "Was your diagnosis structural (chain doesn't shift, lane into the pocket uncovered) rather than 'they need to run more'?",
                        "Did you fix the first line (striker curves run to block the drop pass) or the second line (pivots mark the pocket)?",
                        "Did you plan the failed case — rest defence for when the bypass comes?",
                        "Strong answers retrain it with a conditioned game, e.g. pressing starts only on the drop-pass trigger (Seeger 1.5.5)."}));
        GUIDES.add(new Guide("ch2", "Low block, no space",
                "You dominate the ball 70%, opponent defends a 5-3-2 deep block. Your team recycles endlessly between the centre-backs. Chances: one deflected shot. The crowd is frustrated; your captain wants you to 'just cross more'.",
                new String[]{
                        "Did you name the real problem — no qualitative or dynamic superiority against a settled block, not lack of crosses?",
                        "Did you propose creating gaps: overloads on one side, third-man combinations, a deep-lying runner between the lines, second-ball structure for recycle-and-switch?",
                        "Did you address patience and game states (a 0-0 block is also an achievement for them)?",
                        "Weak answers add crosses into a packed box — more of what already fails."}));
        GUIDES.add(new Guide("ch3", "The counter-attack trade",
                "Your team scores a lot — but has also conceded 8 goals in 5 matches from their own attacking corners and high losses. Your striker wants freedom to roam; your centre-backs are slow.",
                new String[]{
                        "Did you separate the two leaks: set-piece rest defence and open-play counterpressing?",
                        "Did you design rest defence (e.g. 3 behind the ball, one holding midfielder always at halfway) instead of 'everyone get back'?",
                        "Did you connect the striker's role to the loss moments (first defender on a lost ball, or first presser on the keeper)?",
                        "Strong answers accept trade-offs consciously: how much risk is the game state worth?"}));
    }

    private ExpertGuides() {
    }

    static Guide byId(String id) {
        if (id == null) return null;
        for (Guide g : GUIDES) if (g.id.equals(id)) return g;
        return null;
    }

    /** The guide for a match-review problem id, or null when no guide fits the problem. */
    static Guide forProblem(String problemId) {
        if ("press-no-win".equals(problemId)) return byId("ch1");
        if ("low-block".equals(problemId)) return byId("ch2");
        if ("turnovers".equals(problemId) || "rest-defence".equals(problemId)) return byId("ch3");
        return null;
    }
}
