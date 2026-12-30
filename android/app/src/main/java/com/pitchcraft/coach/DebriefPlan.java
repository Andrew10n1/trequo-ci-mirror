package com.pitchcraft.coach;

/* Session debrief (audit P0 #2 / F4, 4 Dec 2026). Pure Java: no Android, no
   org.json — the same shape as Sonare's CoachDebriefEngine, ported to
   Trequo's evidence. build() reads ONLY the scored observations of one
   session (quiz ratios, retrieval answers, decision verdicts) and derives:
   strength, weakness, pattern, what to change next, tomorrow's focus.
   A weakness is claimed ONLY from stable evidence: at least 2 observations
   on one topic, or a weak topic that recurs from yesterday (Sonare's
   evidence-count guard). A single weak result is a pattern note ("watch"),
   never a verdict — the codebase never invents a weakness, and the debrief
   must not start. applyResponse() lets the learner accept or adjust the
   plan; an adjustment re-plans WITHOUT touching the evidence — the
   observation counts and the weak-topic list stay exactly as built, and a
   disagreement reframes a topic as "recognised but not retrievable today",
   not unknown. */
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class DebriefPlan {

    /** A weakness needs at least this many observations on one topic. */
    static final int MIN_OBSERVATIONS_FOR_WEAKNESS = 2;
    /** A pattern needs two days or two surfaces — two looks through one door is not one. */
    static final int MIN_SURFACES_FOR_PATTERN = 2;
    /** Same floor as SessionDesignStore.recordReview: a change-next line must say something. */
    static final int MIN_CHANGE_TEXT = 10;

    /** "Shorter" means the shortest session the planner offers: 15 minutes.
        The budget itself belongs to the planner (PR #14, DailySession.KEY_BUDGET);
        the debrief only carries the hint, the store applies it. */
    static final int SHORT_BUDGET_MIN = 15;

    /** Learner replies the debrief understands. Anything else is kept as the learner's own words. */
    static final String RESPONSE_ACCEPT = "accept";
    static final String RESPONSE_MORE = "more";
    static final String RESPONSE_SHORTER = "shorter";
    static final String RESPONSE_HARDER = "harder";
    static final String RESPONSE_DISAGREE = "disagree";

    private DebriefPlan() {
    }

    /** One scored observation from the session. "strong" means the learner got it right:
        quiz ratio >= 0.8, a correct retrieval answer, or a decision verdict "strong"
        with cue reading better than "thin" (DecisionEngine.record's own "good" rule). */
    static final class Observation {
        final String kind; // "quiz" | "retrieval" | "decision"
        final String topic; // lesson id or scenario id
        final String topicLabel;
        final boolean strong;

        Observation(String kind, String topic, String topicLabel, boolean strong) {
            this.kind = kind == null ? "" : kind;
            this.topic = topic == null ? "" : topic;
            this.topicLabel = topicLabel == null || topicLabel.isEmpty() ? this.topic : topicLabel;
            this.strong = strong;
        }
    }

    static final class Debrief {
        String strength = "";
        String weakness = "";
        String pattern = "";
        String changeNext = "";
        String tomorrowFocus = "";
        String tomorrowFocusId = "";
        List<String> weakTopics = new ArrayList<>();
        List<String> weakTopicLabels = new ArrayList<>();
        List<String> contestedTopics = new ArrayList<>();
        List<String> nextSteps = new ArrayList<>();
        /** -1 keeps today's budget; 15/25/35 applies the learner's "shorter" adjustment tomorrow. */
        int targetMinutesHint = -1;
        /** "" = as built; "accept" / "more" / "shorter" / "harder" / "disagree" / "custom". */
        String adjustedBy = "";
        int observationCount;
        int strongCount;
        int weakCount;
        String evidenceNote = "";

        boolean hasWeakness() {
            return !weakTopics.isEmpty();
        }

        Debrief copy() {
            Debrief d = new Debrief();
            d.strength = strength;
            d.weakness = weakness;
            d.pattern = pattern;
            d.changeNext = changeNext;
            d.tomorrowFocus = tomorrowFocus;
            d.tomorrowFocusId = tomorrowFocusId;
            d.weakTopics = new ArrayList<>(weakTopics);
            d.weakTopicLabels = new ArrayList<>(weakTopicLabels);
            d.contestedTopics = new ArrayList<>(contestedTopics);
            d.nextSteps = new ArrayList<>(nextSteps);
            d.targetMinutesHint = targetMinutesHint;
            d.adjustedBy = adjustedBy;
            d.observationCount = observationCount;
            d.strongCount = strongCount;
            d.weakCount = weakCount;
            d.evidenceNote = evidenceNote;
            return d;
        }
    }

    /** Builds the debrief from today's observations only. recurringWeakTopics are
        topic ids that were already weak yesterday (yesterday's debrief focus and
        DecisionEngine.struggles): a weak topic that recurs counts as stable
        evidence even from a single observation today. */
    static Debrief build(List<Observation> observations, List<String> recurringWeakTopics) {
        Debrief d = new Debrief();
        if (observations == null) observations = new ArrayList<>();
        d.observationCount = observations.size();
        Map<String, int[]> perTopic = new LinkedHashMap<>(); // topic -> {strong, weak}
        Map<String, String> labels = new LinkedHashMap<>();
        // Guard (P0-7): a pattern claim needs two days or two surfaces. Surfaces are
        // the kinds of evidence (quiz, retrieval, decision) — the same weakness seen
        // twice through the same door is one surface, not a pattern.
        Map<String, java.util.Set<String>> weakSurfaces = new LinkedHashMap<>();
        for (Observation o : observations) {
            if (o == null || o.topic.isEmpty()) continue;
            int[] counts = perTopic.get(o.topic);
            if (counts == null) {
                counts = new int[2];
                perTopic.put(o.topic, counts);
                labels.put(o.topic, o.topicLabel);
            }
            if (o.strong) {
                counts[0]++;
                d.strongCount++;
            } else {
                counts[1]++;
                d.weakCount++;
                java.util.Set<String> surfaces = weakSurfaces.get(o.topic);
                if (surfaces == null) {
                    surfaces = new java.util.LinkedHashSet<>();
                    weakSurfaces.put(o.topic, surfaces);
                }
                surfaces.add(o.kind);
            }
        }
        if (observations.isEmpty()) {
            d.evidenceNote = "No observations today — the debrief has nothing to base itself on.";
            d.strength = "Nothing was rated today.";
            d.pattern = "Without observations there is no pattern — work first, then review.";
            d.changeNext = "Complete a session first; then this shows what is next for tomorrow.";
            return d;
        }
        d.evidenceNote = "Built from " + d.observationCount + (d.observationCount == 1 ? " observation" : " observations")
                + " today.";

        // Strength: the topic with the most strong observations.
        String strongTopic = null;
        int mostStrong = 0;
        for (Map.Entry<String, int[]> e : perTopic.entrySet()) {
            if (e.getValue()[0] > mostStrong) {
                mostStrong = e.getValue()[0];
                strongTopic = e.getKey();
            }
        }
        if (strongTopic != null) {
            int[] c = perTopic.get(strongTopic);
            d.strength = "Strong: " + labels.get(strongTopic) + " — " + c[0] + " of " + (c[0] + c[1])
                    + (c[0] + c[1] == 1 ? " observation" : " observations") + " strong.";
        } else {
            d.strength = "Nothing was strong today — that is an observation, not a judgement of you.";
        }

        // Weakness: >= 2 weak observations on one topic, or a weak topic that recurs.
        List<String> singleWeak = new ArrayList<>();
        for (Map.Entry<String, int[]> e : perTopic.entrySet()) {
            int weak = e.getValue()[1];
            boolean recurs = recurringWeakTopics != null && recurringWeakTopics.contains(e.getKey());
            if (weak >= MIN_OBSERVATIONS_FOR_WEAKNESS || (weak >= 1 && recurs)) {
                d.weakTopics.add(e.getKey());
                d.weakTopicLabels.add(labels.get(e.getKey()));
            } else if (weak == 1) {
                singleWeak.add(labels.get(e.getKey()));
            }
        }
        if (!d.weakTopics.isEmpty()) {
            String first = d.weakTopicLabels.get(0);
            int weak = perTopic.get(d.weakTopics.get(0))[1];
            d.weakness = "Weak: " + first + " — " + weak
                    + (weak == 1 ? " weak observation, but it repeats." : " weak observations.");
            d.tomorrowFocus = first;
            d.tomorrowFocusId = d.weakTopics.get(0);
            d.changeNext = "Tomorrow first: " + first + " wiederholen, bevor Neues dazukommt.";
            d.nextSteps.add("Repeat " + first + " (from the review that is due).");
            if (d.weakTopics.size() > 1) {
                d.nextSteps.add("Next: " + d.weakTopicLabels.get(1) + " — one session, one topic.");
            }
        } else if (!singleWeak.isEmpty()) {
            d.pattern = "Einmal schwach: " + join(singleWeak, ", ")
                    + " — once is not a pattern; observe, do not change.";
            d.changeNext = "Tomorrow continues as planned; " + singleWeak.get(0) + " returns when it is due.";
        }
        if (d.pattern.isEmpty()) {
            String focusId = d.weakTopics.isEmpty() ? "" : d.weakTopics.get(0);
            java.util.Set<String> surfaces = weakSurfaces.get(focusId);
            int surfaceCount = surfaces == null ? 0 : surfaces.size();
            boolean recurs = recurringWeakTopics != null && recurringWeakTopics.contains(focusId);
            if (!d.weakTopics.isEmpty() && (d.weakCount >= MIN_OBSERVATIONS_FOR_WEAKNESS
                    || surfaceCount >= MIN_SURFACES_FOR_PATTERN || recurs)) {
                if (recurs) {
                    d.pattern = "Recurring: the same weakness on several days — not chance.";
                } else if (surfaceCount >= MIN_SURFACES_FOR_PATTERN) {
                    d.pattern = "Wiederholt am selben Tag, auf mehreren Wegen ("
                            + surfaceLabel(surfaces) + ") — not chance.";
                } else {
                    // Two observations through the same door: a weakness, not yet a pattern.
                    d.pattern = "Zweimal schwach auf demselben Weg ("
                            + surfaceLabel(surfaces) + ") — that is a weakness, not a pattern. "
                            + "Only a second route (quiz, recall or decision) confirms it.";
                }
            } else {
                d.pattern = "Kein Muster: heute war nichts wiederholt schwach.";
            }
        }
        if (d.changeNext.isEmpty()) {
            d.changeNext = "Tomorrow continues as planned — building on what was strong today.";
        }
        if (strongTopic != null) {
            d.nextSteps.add(labels.get(strongTopic) + " — do not repeat until it is due.");
        }
        return d;
    }

    /** Adjusts the plan without touching the evidence. The returned debrief is a
        copy: observation counts, weak topics and the evidence note are identical
        to the built one. Unknown replies leave the plan unchanged. */
    static Debrief applyResponse(Debrief debrief, String response) {
        if (debrief == null) return null;
        Debrief d = debrief.copy();
        String r = response == null ? "" : response.trim();
        if (RESPONSE_ACCEPT.equals(r) || r.isEmpty()) {
            d.adjustedBy = RESPONSE_ACCEPT;
            return d;
        }
        if (RESPONSE_MORE.equals(r)) {
            d.adjustedBy = RESPONSE_MORE;
            String extra = d.tomorrowFocus.isEmpty()
                    ? "Extra: one additional decision situation tomorrow."
                    : "Extra: " + d.tomorrowFocus + " twice tomorrow — review first, then decision.";
            d.nextSteps.add(0, extra);
            return d;
        }
        if (RESPONSE_SHORTER.equals(r)) {
            d.adjustedBy = RESPONSE_SHORTER;
            d.targetMinutesHint = SHORT_BUDGET_MIN;
            d.nextSteps.add("Shorter tomorrow: 15 minutes, essentials only.");
            return d;
        }
        if (RESPONSE_HARDER.equals(r)) {
            d.adjustedBy = RESPONSE_HARDER;
            // The learner wants to advance: tomorrow's forced focus is lifted, but the
            // weak topics stay recorded — the evidence is not rewritten.
            d.tomorrowFocus = "";
            d.tomorrowFocusId = "";
            d.changeNext = "Harder tomorrow: a new lesson instead of review. The weakness stays on record.";
            d.nextSteps.add(0, "Harder tomorrow: a new lesson instead of review.");
            return d;
        }
        if (RESPONSE_DISAGREE.equals(r)) {
            d.adjustedBy = RESPONSE_DISAGREE;
            if (!d.weakTopics.isEmpty()) {
                String topic = d.weakTopics.remove(0);
                String label = d.weakTopicLabels.remove(0);
                d.contestedTopics.add(topic);
                d.weakness = "Disputed (not counted as a weakness): " + label
                        + " — noted as recognised but not retrievable today.";
                if (d.tomorrowFocusId.equals(topic)) {
                    d.tomorrowFocus = "";
                    d.tomorrowFocusId = "";
                }
                d.changeNext = "Tomorrow continues as planned; " + label + " is observed, not forced.";
            } else {
                d.weakness = "No dispute possible — no weakness was found.";
            }
            return d;
        }
        // An unknown reply is not a plan change.
        return d;
    }

    /** The learner's own change-next line, in their words. Only accepted when it
        actually says something (same floor as SessionDesignStore.recordReview). */
    static Debrief applyCustomChange(Debrief debrief, String text) {
        if (debrief == null) return null;
        Debrief d = debrief.copy();
        String t = text == null ? "" : text.trim();
        if (t.length() < MIN_CHANGE_TEXT) return d;
        d.changeNext = t;
        d.adjustedBy = "custom";
        return d;
    }

    /** Carries the Session Designer's post-session review into tomorrow's plan
        (real-skills map, gap #3: the review card already prompts reflection —
        the debrief builds ON it instead of starting from nothing). When the
        debrief itself found no weakness, the learner's own "what I will change
        next time" from today's review card becomes the change-next line.
        Returns a copy; the built debrief and all evidence are untouched. A
        weakness always wins over the review text — the review is a fallback,
        not an override. */
    static Debrief withReviewChangeNext(Debrief debrief, String reviewNext) {
        if (debrief == null) return null;
        String next = reviewNext == null ? "" : reviewNext.trim();
        if (debrief.hasWeakness() || next.isEmpty()) return debrief;
        Debrief d = debrief.copy();
        d.changeNext = "Aus deinem Session-Review: " + next;
        return d;
    }

    /** "Abruf" / "Quiz, Abruf" — the kinds of evidence a weakness was seen through. */
    private static String surfaceLabel(java.util.Set<String> surfaces) {
        if (surfaces == null || surfaces.isEmpty()) return "demselben Weg";
        List<String> names = new ArrayList<>();
        for (String k : surfaces) {
            if ("quiz".equals(k)) names.add("Quiz");
            else if ("retrieval".equals(k)) names.add("Abruf");
            else if ("decision".equals(k)) names.add("Entscheidung");
            else if (k != null && !k.isEmpty()) names.add(k);
        }
        return join(names, ", ");
    }

    private static String join(List<String> items, String sep) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) b.append(sep);
            b.append(items.get(i));
        }
        return b.toString();
    }
}
