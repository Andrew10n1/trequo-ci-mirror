package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * In-match opponent adaptation policy (Lane S3, 12 Dec 2026).
 *
 * <p>The opponent reads what the coach keeps doing and answers it — legibly. Every rule
 * here is <b>declared</b>: the pre-match brief states the adaptivity tier and how fast they
 * read you, each adaptation is announced when it happens with its cause, and the full-time
 * timeline ties every adjustment to the decisions that provoked it. There is no hidden
 * rubber-banding and no secret stat inflation mid-match: difficulty is the tier chosen
 * before kick-off (see {@link OpponentLearning} for how tiers unlock), and the only things
 * that change in-match are the tactical behaviours named below.
 *
 * <p>Rules (cause → response):
 * <ul>
 *   <li>Overload/switch to one flank repeatedly → they shift across and double up on that
 *       flank; the far side opens.</li>
 *   <li>Sit deep repeatedly → their full-backs push on and pin you in.</li>
 *   <li>Press high repeatedly → they go direct over the press.</li>
 *   <li>Play through repeatedly (pressing identities) → they lock your pivot man-to-man.</li>
 *   <li>Go long repeatedly (high-press identity) → their line drops and screens second balls.</li>
 *   <li>Hold possession repeatedly (possession/high-press identities) → touchline pressing trap.</li>
 *   <li>Add rest defence (counter/deep identities) → they attack the wide channels instead.</li>
 *   <li>You lead late → they throw forwards on and go direct.</li>
 *   <li>They lead late → they sit compact and counter into the space you must leave.</li>
 * </ul>
 *
 * <p>Boundary with Lane S1 (engine realism): this is policy. {@link #applyToState} only
 * sets the two adaptation flags the engine already consumes
 * ({@code opponentGoneLong} / {@code opponentPinning}); it does not rewrite resolution.
 * Newer adaptations are recorded for the timeline/debrief and take effect through the
 * declared rules the debrief states, until S1 wires their chance effects.
 *
 * <p>Pure Java, no Android imports. Deterministic: same history, same adaptations.
 */
public final class OpponentAdaptationEngine {
    private OpponentAdaptationEngine() { }

    public static final String DOUBLE_UP_FLANK = "double-up-flank";
    public static final String FULLBACKS_PUSH_ON = "fullbacks-push-on";
    public static final String GO_DIRECT_OVER_PRESS = "go-direct-over-press";
    public static final String LOCK_PIVOT = "lock-pivot";
    public static final String DROP_LINE_SECOND_BALL = "drop-line-second-ball";
    public static final String TOUCHLINE_TRAP = "touchline-trap";
    public static final String ATTACK_WIDE_CHANNELS = "attack-wide-channels";
    public static final String THROW_FORWARDS_ON = "throw-forwards-on";
    public static final String SIT_AND_COUNTER = "sit-and-counter";

    /** One opponent adjustment, with its cause — the timeline/debrief record. */
    public static final class Adaptation {
        public final String ruleId;
        /** Minute the adjustment was made (state minute after the provoking stretch). */
        public final int minute;
        /** What they changed, plain words. */
        public final String whatChanged;
        /** Why: the coach's decisions that provoked it, named. */
        public final String why;
        /** What the change opens up for the coach — the counter-problem. */
        public final String whatItOpens;
        /** Option ids that count as answering this adaptation (rubric input). */
        public final String[] answeredBy;

        Adaptation(String ruleId, int minute, String whatChanged, String why,
                   String whatItOpens, String[] answeredBy) {
            this.ruleId = ruleId;
            this.minute = minute;
            this.whatChanged = whatChanged;
            this.why = why;
            this.whatItOpens = whatItOpens;
            this.answeredBy = answeredBy.clone();
        }

        public boolean isAnsweredBy(String optionId) {
            if (optionId == null) return false;
            for (String o : answeredBy) if (o.equals(optionId)) return true;
            return false;
        }

        /** One timeline line: minute, change, cause. */
        public String timelineLine() {
            return minute + "' — " + whatChanged + " (" + why + ")";
        }
    }

    /**
     * Repetitions of a behaviour before they answer it, by adaptivity tier 1..5.
     * Press/deep mirrors the engine's existing adaptAfterStretches so the two never
     * disagree about when they go long / pin you in.
     */
    public static int repeatsNeeded(String ruleId, int tier) {
        int t = Math.max(1, Math.min(5, tier));
        if (GO_DIRECT_OVER_PRESS.equals(ruleId) || FULLBACKS_PUSH_ON.equals(ruleId)) {
            return Math.max(1, 4 - t); // tier1:3, tier2:2, tier3+:1 — engine mirror
        }
        return t >= 4 ? 1 : 2;
    }

    /** Minute from which a late lead triggers the forwards-on / sit-and-counter rules. */
    public static int lateGameMinute(int tier) {
        return tier >= 3 ? 60 : 75;
    }

    /** Declared adaptivity, stated pre-match so nothing about difficulty is secret. */
    public static String tierDeclaration(int tier) {
        return tierDeclaration(tier, false);
    }

    /** German twin of {@link #tierDeclaration(int)} (german-engine3); numbers identical. */
    public static String tierDeclaration(int tier, boolean german) {
        int t = Math.max(1, Math.min(5, tier));
        if (german) {
            return "Anpassungsstufe " + t + " von 5 (erklärt, für dieses Spiel fest): Sie antworten "
                    + "auf wiederholtes Pressing oder einen tiefen Block nach " + repeatsNeeded(GO_DIRECT_OVER_PRESS, t)
                    + (repeatsNeeded(GO_DIRECT_OVER_PRESS, t) == 1 ? " Phase" : " Phasen")
                    + ", auf andere wiederholte Muster nach " + repeatsNeeded(DOUBLE_UP_FLANK, t)
                    + " und reagieren ab Minute " + lateGameMinute(t)
                    + " auf eine späte Führung. Keine versteckten Änderungen: Jede Anpassung wird mit ihrer Ursache angekündigt.";
        }
        return "Adaptivity tier " + t + " of 5 (declared, fixed for this match): they answer "
                + "a repeated press or deep block after " + repeatsNeeded(GO_DIRECT_OVER_PRESS, t)
                + " stretch" + (repeatsNeeded(GO_DIRECT_OVER_PRESS, t) == 1 ? "" : "es")
                + ", other repeated patterns after " + repeatsNeeded(DOUBLE_UP_FLANK, t)
                + ", and react to a late lead from minute " + lateGameMinute(t)
                + ". No hidden changes: every adjustment is announced with its cause.";
    }

    /**
     * New adaptations provoked by the coach's decision history so far.
     *
     * @param identity      who they are (gates identity-specific rules)
     * @param tier          adaptivity tier 1..5, declared pre-match
     * @param optionHistory coach option ids in order, including the latest decision
     * @param minute        current state minute (after the latest stretch)
     * @param goalsFor      coach goals; goalsAgainst opponent goals (game-state rules)
     * @param alreadyFired  rule ids already announced this match (each rule fires once)
     */
    public static List<Adaptation> evaluate(OpponentIdentity identity, int tier,
                                            List<String> optionHistory, int minute,
                                            int goalsFor, int goalsAgainst,
                                            Set<String> alreadyFired) {
        List<Adaptation> out = new ArrayList<>();
        if (identity == null || optionHistory == null) return out;
        int t = Math.max(1, Math.min(5, tier));

        int switches = count(optionHistory, "switch-play");
        int deep = count(optionHistory, "drop-deep") + count(optionHistory, "protect-lead");
        int press = count(optionHistory, "press-high") + count(optionHistory, "counter-press");
        int through = count(optionHistory, "play-through");
        int longs = count(optionHistory, "go-long");
        int holds = count(optionHistory, "hold-possession");
        int restDef = count(optionHistory, "add-rest-defence");

        if (switches >= repeatsNeeded(DOUBLE_UP_FLANK, t) && fresh(alreadyFired, DOUBLE_UP_FLANK)) {
            out.add(new Adaptation(DOUBLE_UP_FLANK, minute,
                    "They shift across and double up on the flank you keep overloading — winger "
                            + "and full-back now defend your wide player together.",
                    "you switched/overloaded to that side " + switches + " times",
                    "The far side is now 1v1 or free. Switch back early, before they shuffle across.",
                    new String[]{"switch-play", "hold-possession"}));
        }
        if (deep >= repeatsNeeded(FULLBACKS_PUSH_ON, t) && fresh(alreadyFired, FULLBACKS_PUSH_ON)) {
            out.add(new Adaptation(FULLBACKS_PUSH_ON, minute,
                    OpponentIdentity.KEY_DEEP_BLOCK.equals(identity.key)
                            ? "Their wing-backs push on and pin you in — the block becomes a siege."
                            : "Their full-backs push on and pin you in — your deep block now defends "
                                    + "its own box with no out-ball.",
                    "you sat deep " + deep + " times",
                    "Space opens behind their full-backs. One direct ball into the channel "
                            + "changes the picture.",
                    new String[]{"go-long", "push-for-goal", "hold-possession", "counter-press"}));
        }
        if (press >= repeatsNeeded(GO_DIRECT_OVER_PRESS, t) && fresh(alreadyFired, GO_DIRECT_OVER_PRESS)) {
            out.add(new Adaptation(GO_DIRECT_OVER_PRESS, minute,
                    OpponentIdentity.KEY_POSSESSION.equals(identity.key)
                            ? "They stop playing into your press and go direct to the striker, "
                                    + "playing off the second ball."
                            : "They go direct over your press — long balls into the space behind "
                                    + "your last line.",
                    "you pressed high " + press + " times",
                    "Your rest defence and second-ball positions decide whether direct means "
                            + "dangerous or just possession returned.",
                    new String[]{"add-rest-defence", "drop-deep", "protect-lead"}));
        }
        boolean pressingIdentity = OpponentIdentity.KEY_HIGH_PRESS.equals(identity.key)
                || OpponentIdentity.KEY_POSSESSION.equals(identity.key);
        if (pressingIdentity && through >= repeatsNeeded(LOCK_PIVOT, t) && fresh(alreadyFired, LOCK_PIVOT)) {
            out.add(new Adaptation(LOCK_PIVOT, minute,
                    "They lock your pivot man-to-man — the free man you were playing through "
                            + "is no longer free.",
                    "you played through the lines " + through + " times",
                    "The man locking your pivot has left someone else. Find who — often the "
                            + "full-back or the dropping striker.",
                    new String[]{"go-long", "switch-play", "hold-possession"}));
        }
        if (OpponentIdentity.KEY_HIGH_PRESS.equals(identity.key)
                && longs >= repeatsNeeded(DROP_LINE_SECOND_BALL, t)
                && fresh(alreadyFired, DROP_LINE_SECOND_BALL)) {
            out.add(new Adaptation(DROP_LINE_SECOND_BALL, minute,
                    "Their line drops five metres and a midfielder screens the second ball — "
                            + "the long ball now lands on their terms.",
                    "you went long " + longs + " times",
                    "The press you were bypassing is now weaker. Playing through is back on.",
                    new String[]{"play-through", "hold-possession", "switch-play"}));
        }
        if (pressingIdentity && holds >= repeatsNeeded(TOUCHLINE_TRAP, t)
                && fresh(alreadyFired, TOUCHLINE_TRAP)) {
            out.add(new Adaptation(TOUCHLINE_TRAP, minute,
                    "They set a pressing trap on the touchline — your safe wide pass is now "
                            + "the trigger they jump on.",
                    "you held possession " + holds + " times",
                    "The trap commits numbers wide; the inside lane to the pivot opens if you "
                            + "play out of it first time.",
                    new String[]{"play-through", "go-long", "switch-play"}));
        }
        boolean counterIdentity = OpponentIdentity.KEY_COUNTER.equals(identity.key)
                || OpponentIdentity.KEY_DEEP_BLOCK.equals(identity.key);
        if (counterIdentity && restDef >= 1 && fresh(alreadyFired, ATTACK_WIDE_CHANNELS)) {
            out.add(new Adaptation(ATTACK_WIDE_CHANNELS, minute,
                    "You closed the middle, so they attack the wide channels — diagonal balls "
                            + "behind your full-backs instead of through your rest defence.",
                    "you added rest defence",
                    "Your far-side full-back's starting position is now the key duel.",
                    new String[]{"add-rest-defence", "counter-press", "drop-deep"}));
        }
        if (minute >= lateGameMinute(t) && goalsFor > goalsAgainst
                && fresh(alreadyFired, THROW_FORWARDS_ON)) {
            out.add(new Adaptation(THROW_FORWARDS_ON, minute,
                    "You lead late, so they throw forwards on — extra striker, balls direct, "
                            + "set pieces loaded into your box.",
                    "you lead " + goalsFor + "-" + goalsAgainst + " at " + minute + "'",
                    "Their shape is stretched: one counter into the space they vacated ends it.",
                    new String[]{"protect-lead", "add-rest-defence", "hold-possession", "go-long"}));
        }
        if (minute >= lateGameMinute(t) && goalsAgainst > goalsFor
                && fresh(alreadyFired, SIT_AND_COUNTER)) {
            out.add(new Adaptation(SIT_AND_COUNTER, minute,
                    "They lead late, so they sit compact and counter — every attack of yours "
                            + "is played against a set defence with a runner waiting.",
                    "they lead " + goalsAgainst + "-" + goalsFor + " at " + minute + "'",
                    "Width and switches, not hopeful balls into the crowd. Patience is the "
                            + "penetration.",
                    new String[]{"switch-play", "hold-possession", "push-for-goal"}));
        }
        return Collections.unmodifiableList(out);
    }

    /**
     * Apply adaptations to the state the next stretch starts from. Only the two flags the
     * engine already consumes are set (Lane S1 boundary); the rest live in the timeline
     * and debrief until their chance effects are wired by the engine lane.
     */
    public static void applyToState(MatchState state, List<Adaptation> adaptations) {
        if (state == null || adaptations == null) return;
        for (Adaptation a : adaptations) {
            if (GO_DIRECT_OVER_PRESS.equals(a.ruleId) || THROW_FORWARDS_ON.equals(a.ruleId)) {
                state.opponentGoneLong = true;
            }
            if (FULLBACKS_PUSH_ON.equals(a.ruleId)) {
                state.opponentPinning = true;
            }
        }
    }

    private static boolean fresh(Set<String> alreadyFired, String ruleId) {
        return alreadyFired == null || !alreadyFired.contains(ruleId);
    }

    private static int count(List<String> history, String optionId) {
        int n = 0;
        for (String o : history) if (optionId.equals(o)) n++;
        return n;
    }
}
