package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The guided learning loop for Match Study (M5, 12 Dec 2026): predict, reveal,
 * explain — so the video-sync highlight and the match library teach instead
 * of only showing. The owner asked whether these are guided or pure tools;
 * this class is the answer in code.
 *
 * <p>How a mission runs: the app freezes a few seconds before a real chance
 * (a shot from the StatsBomb record), asks where the danger is and makes the
 * coach commit to an answer, then reveals what actually happened — event,
 * player, xG where the provider carries it — and explains the gap between
 * the call and the record. The data answers back; nothing is scored on
 * opinion. A correct call is evidence of reading the game, recorded by the
 * screen in the practical portfolio; a wrong call is the lesson, and the
 * explanation says what cue was there to see.
 *
 * <p>Honest limits, stated here and on screen: the freeze points come from
 * the event record, so the mission knows a chance is coming — the coach is
 * predicting its shape, not its existence. That is the training-wheels
 * version of reading danger, and it is labelled as such. xG is the
 * provider's number, shown as provider xG, never as the app's model. The
 * Coach K challenge line is a question to take to Coach K, not a faked
 * Coach K reply.
 *
 * <p>Three-stage progression (owner directive, 12 Dec 2026): (1) GUIDED —
 * worked example first, a hint at every freeze, prompts that name what to
 * look at; (2) TRY ON MY OWN — same freeze task, scaffolding removed: no
 * worked example, no hint, the coach commits a full read (danger call plus
 * why) before the reveal; (3) FEEDBACK — the event record answers, Coach K
 * challenges the reasoning, a rubric line names what to check, and the call
 * is recorded as portfolio evidence. Scaffolding fades with evidence:
 * {@link #stageForEvidence} starts a new task type guided and suggests solo
 * once the record shows enough answered freezes; the coach can always
 * choose either stage explicitly.
 *
 * <p>Pure Java over {@link StatsBombStore.Event}; the screen owns playback,
 * pausing and recording. Unit-tested directly.
 */
final class GuidedMatchMission {

    /** Freeze this long before the chance: long enough to read, short enough to matter. */
    static final long FREEZE_BEFORE_MS = 8_000L;
    /** At most this many freeze points in one mission run. */
    static final int MAX_FREEZES = 5;
    /** Freeze points are at least this far apart, so a mission spans the match. */
    static final long MIN_GAP_MS = 10L * 60_000L;

    /** Learning stage: scaffolding on, scaffolding off. Feedback follows both. */
    enum Stage {
        GUIDED("Guided — worked example + hints"),
        SOLO("Try on my own — no hints, full read first");

        final String label;

        Stage(String label) {
            this.label = label;
        }
    }

    /** Answered freezes before solo is suggested (scaffolding fades, never vanishes by force). */
    static final int SOLO_AFTER_ANSWERED = 5;

    /**
     * The suggested stage from portfolio evidence for this task type: guided
     * until enough freezes have been answered, then solo. A new task type
     * (no evidence) always starts guided.
     */
    static Stage stageForEvidence(int answered) {
        return answered >= SOLO_AFTER_ANSWERED ? Stage.SOLO : Stage.GUIDED;
    }

    /** Where the coach says the danger is. */
    enum DangerCall {
        LEFT("From the left"),
        CENTRE("Through the centre"),
        RIGHT("From the right"),
        NO_CHANCE("No chance — it breaks down");

        final String label;

        DangerCall(String label) {
            this.label = label;
        }
    }

    /** One freeze point: the chance about to happen, and where to pause. */
    static final class Freeze {
        /** Index into the event list the screen plotted (highlight target). */
        final int eventIndex;
        final StatsBombStore.Event chance;
        /** Match-clock ms to freeze at (chance minus {@link #FREEZE_BEFORE_MS}). */
        final long freezeMatchMs;
        /** The true danger side, from the shot's recorded location. */
        final DangerCall truth;

        Freeze(int eventIndex, StatsBombStore.Event chance) {
            this.eventIndex = eventIndex;
            this.chance = chance;
            this.freezeMatchMs = Math.max(0, EventVideoSync.matchMs(chance) - FREEZE_BEFORE_MS);
            this.truth = dangerSide(chance);
        }

        String question() {
            return "Freeze — " + clock(EventVideoSync.matchMs(chance))
                    + " is coming. Where's the danger? Commit, then play.";
        }

        /** Guided-stage scaffolding: where to look, never the answer. */
        String hint() {
            return "Hint: ignore the ball for a second. Who is spare, which side has "
                    + "the space between the lines, and whose body shape is already "
                    + "pointing at goal? The danger is usually the player nobody is "
                    + "looking at.";
        }
    }

    /** The reveal: what happened, whether the call matched, and the gap explained. */
    static final class Reveal {
        final boolean correct;
        final String headline;
        final String explanation;
        /** A challenge to take to Coach K — a question, never a faked reply. */
        final String coachKChallenge;

        Reveal(boolean correct, String headline, String explanation, String coachKChallenge) {
            this.correct = correct;
            this.headline = headline;
            this.explanation = explanation;
            this.coachKChallenge = coachKChallenge;
        }
    }

    private GuidedMatchMission() {
    }

    /**
     * Picks the freeze points for a match: shots (goals first when the match
     * is rich), spread across the game, in match order. Empty when the record
     * has no located shots — the screen then says the mission needs data,
     * instead of inventing moments.
     */
    static List<Freeze> freezes(List<StatsBombStore.Event> events) {
        List<Freeze> out = new ArrayList<>();
        if (events == null) return out;
        List<Freeze> goals = new ArrayList<>();
        List<Freeze> shots = new ArrayList<>();
        for (int i = 0; i < events.size(); i++) {
            StatsBombStore.Event e = events.get(i);
            if (e == null || !"Shot".equals(e.type) || !e.hasLocation()) continue;
            Freeze f = new Freeze(i, e);
            if (StatsBombStore.isGoal(e)) goals.add(f);
            else shots.add(f);
        }
        // Goals carry the lesson best; fill the rest of the run with other
        // chances, then restore match order and enforce the spacing.
        List<Freeze> picked = new ArrayList<>(goals);
        for (Freeze f : shots) {
            if (picked.size() >= MAX_FREEZES * 2) break;
            picked.add(f);
        }
        picked.sort((a, b) -> Long.compare(EventVideoSync.matchMs(a.chance),
                EventVideoSync.matchMs(b.chance)));
        long last = -MIN_GAP_MS;
        for (Freeze f : picked) {
            if (out.size() >= MAX_FREEZES) break;
            long at = EventVideoSync.matchMs(f.chance);
            if (at - last < MIN_GAP_MS && !out.isEmpty()) continue;
            out.add(f);
            last = at;
        }
        return out;
    }

    /**
     * The danger side from the shot's location on the 120x80 pitch, from the
     * attacking team's view (y &lt; 26.7 left channel, y &gt; 53.3 right).
     * A shot with no location cannot be a freeze point, so this never has to
     * guess; the centre fallback only guards a null.
     */
    static DangerCall dangerSide(StatsBombStore.Event shot) {
        if (shot == null || shot.y == null) return DangerCall.CENTRE;
        if (shot.y < 80.0 / 3.0) return DangerCall.LEFT;
        if (shot.y > 160.0 / 3.0) return DangerCall.RIGHT;
        return DangerCall.CENTRE;
    }

    /** Scores one committed call against the record and explains the gap. */
    static Reveal reveal(Freeze freeze, DangerCall call) {
        return reveal(freeze, call, Stage.GUIDED, "");
    }

    /**
     * Stage-aware reveal (feedback stage): the record answers, the coach's
     * own read is echoed back in solo stage so the gap is visible in their
     * own words, and a rubric line closes the loop.
     */
    static Reveal reveal(Freeze freeze, DangerCall call, Stage stage, String ownRead) {
        if (freeze == null) {
            return new Reveal(false, "No moment to reveal",
                    "This match has no located chances in its data yet.", "");
        }
        StatsBombStore.Event e = freeze.chance;
        boolean correct = call == freeze.truth;
        String who = e.player == null || e.player.isEmpty() ? "the shooter" : e.player;
        String team = e.team == null || e.team.isEmpty() ? "" : " (" + e.team + ")";
        String outcome = StatsBombStore.isGoal(e) ? "Goal"
                : (e.outcome == null || e.outcome.isEmpty() ? "Shot" : "Shot — " + e.outcome);
        String xg = e.xg == null ? ""
                : String.format(Locale.ROOT, " · provider xG %.2f", e.xg);
        String headline = (correct ? "You read it. " : "The data says otherwise. ")
                + clock(EventVideoSync.matchMs(e)) + " " + outcome + " — " + who + team + xg;
        String explanation;
        if (correct) {
            explanation = "The chance came " + sideWords(freeze.truth)
                    + ", where you pointed. Name the cue you used — the free man, the "
                    + "body shape, the space — so it is there next time without the freeze.";
        } else if (call == DangerCall.NO_CHANCE) {
            explanation = "A chance did come, " + sideWords(freeze.truth)
                    + ". The attack looked safe because the danger was the space, not the "
                    + "ball: check who was free on that side at the freeze.";
        } else {
            explanation = "You called " + sideWords(call) + "; the chance came "
                    + sideWords(freeze.truth) + ". Rewind to the freeze and look at the "
                    + "far side: the spare player there is usually the tell.";
        }
        if (stage == Stage.SOLO && ownRead != null && !ownRead.trim().isEmpty()) {
            explanation += " Your read was: \"" + ownRead.trim() + "\" — keep the part "
                    + "the data confirmed, drop the part it did not.";
        }
        explanation += " Rubric: did you name the cue, the space and the timing before "
                + "the reveal? That is the skill; the call is only its shadow.";
        String challenge = "Coach K challenge — take this to Coach K: \"At "
                + clock(EventVideoSync.matchMs(e)) + " I called the danger "
                + sideWords(call) + " and the chance came " + sideWords(freeze.truth)
                + ". What cue should I have weighted more?\"";
        return new Reveal(correct, headline, explanation, challenge);
    }

    /** Score line for a finished run; counts only, never a mastery claim. */
    static String scoreLine(int correct, int total) {
        if (total <= 0) return "No freeze points in this match's data yet.";
        return "You read " + correct + " of " + total + " danger moments. "
                + "That is practice evidence, not a grade — the misses are the curriculum.";
    }

    private static String sideWords(DangerCall call) {
        if (call == null) return "nowhere in particular";
        switch (call) {
            case LEFT: return "from the left";
            case RIGHT: return "from the right";
            case CENTRE: return "through the centre";
            default: return "nowhere — no chance";
        }
    }

    /** Match clock "58:12" from match milliseconds. */
    static String clock(long matchMs) {
        long s = Math.max(0, matchMs) / 1000L;
        return String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60);
    }
}
