package com.pitchcraft.coach.learning;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Structured, honest feedback for a coach's written decision. Pure logic: no Android, no network, no storage.
 * It never scores a number, never invents a source claim and never claims the answer was right. It separates what
 * the coach actually wrote from what the prompt asked for, and returns prompts that make the coach explain reasoning.
 */
public final class CoachingDecisionFeedback {
    private CoachingDecisionFeedback() {
    }

    /** Result fields are display strings already safe to show to a learner. */
    public static final class Result {
        public final String state;
        public final String diagnosis;
        public final String evidence;
        public final String action;
        public final List<String> followUp;

        Result(String state, String diagnosis, String evidence, String action, List<String> followUp) {
            this.state = state;
            this.diagnosis = diagnosis;
            this.evidence = evidence;
            this.action = action;
            this.followUp = followUp;
        }
    }

    private static final int MAX_INPUT = 2000;

    /**
     * Build feedback from the coach's own words and the authored prompt. All returned text is derived from those
     * two inputs; unknown areas are reported as missing, never guessed.
     */
    public static Result build(String decisionText, String scenarioCaption, String[] decisionCues) {
        String text = decisionText == null ? "" : decisionText.trim();
        if (text.length() > MAX_INPUT) text = text.substring(0, MAX_INPUT);
        String cap = scenarioCaption == null ? "" : scenarioCaption.trim();
        boolean empty = text.isEmpty();

        String diagnosis = empty
                ? "No diagnosis written yet."
                : firstSentence(text);
        boolean hasEvidence = containsAny(text, new String[]{"because", "saw", "observed", "evidence", "space", "timing", "press", "shape", "shift", "cover", "since", "so that"});
        boolean hasAction = containsAny(text, new String[]{"play", "pass", "press", "drop", "shift", "run", "switch", "cover", "decide", "choose", "move", "hold", "step"});

        String evidence = empty ? "Nothing to check yet."
                : hasEvidence ? "You gave a reason. Check it against what the scene actually shows."
                : "Your answer does not yet say what you observed. Name the relationship you saw before deciding.";
        String action = empty ? "Write your decision to continue."
                : hasAction ? "You named an action. Check who does it and when."
                : "Name the action you would take and who carries it out.";

        List<String> follow = new ArrayList<>();
        if (empty) {
            follow.add("What problem does the ball carrier face in this moment?");
        } else {
            if (!hasEvidence) follow.add("Which player relationship or space made you choose that?");
            if (!hasAction) follow.add("What is the first action you would ask for?");
            if (decisionCues != null) {
                for (String cue : decisionCues) {
                    if (cue != null && !cue.trim().isEmpty() && !containsAny(text, words(cue))) {
                        follow.add("Consider: " + cue.trim());
                    }
                }
            }
            follow.add("What would you watch to know whether it worked?");
        }
        if (follow.size() > 4) follow = new ArrayList<>(follow.subList(0, 4));
        String state = empty ? "empty" : (hasEvidence && hasAction ? "reasoned" : "needs-thinking");
        return new Result(state, diagnosis, evidence, action, follow);
    }

    private static String firstSentence(String text) {
        int end = -1;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch == '.' || ch == '!' || ch == '?' || ch == '\n') { end = i; break; }
        }
        String first = (end > 0 ? text.substring(0, end) : text).trim();
        return first.length() > 140 ? first.substring(0, 137) + "..." : first;
    }

    private static String[] words(String cue) {
        String[] raw = cue.toLowerCase(Locale.ROOT).split("[^a-z]+");
        List<String> out = new ArrayList<>();
        for (String w : raw) if (w.length() >= 4) out.add(w);
        return out.toArray(new String[0]);
    }

    private static boolean containsAny(String haystack, String[] needles) {
        String lower = haystack.toLowerCase(Locale.ROOT);
        for (String n : needles) if (!n.isEmpty() && lower.contains(n)) return true;
        return false;
    }
}
