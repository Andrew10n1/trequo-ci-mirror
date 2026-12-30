package com.pitchcraft.coach;

/**
 * Feel policy (state-of-art gap lane C1, 12 Dec 2026): the pure-logic half of
 * Trequo's haptics design system. No Android imports on purpose — every rule
 * here (which tick, when to stay silent, how often is too often) is unit
 * testable on a plain JVM, and {@link Feel} is only the thin dispatcher that
 * turns a decision into {@code View.performHapticFeedback} calls.
 *
 * <p>The design in one line: haptics are information, not decoration. A tick
 * fires when something the learner committed to lands (a decision, a verdict,
 * a finished phase) — never because a finger moved. Scrolling, dragging,
 * pressing down, hovering, keyboard taps and re-tapping the current tab are
 * silent by construction: there is simply no event for them, so no call site
 * can wire one up by accident.
 *
 * <p>Two classes of event:
 * <ul>
 *   <li><b>Essential</b> (COMMIT, VERDICT_RIGHT, VERDICT_WRONG, ERROR): the
 *       outcome channel. Eyes are on the pitch when a verdict lands, so the
 *       tick carries real information. Essential events survive reduce-motion
 *       (haptics are not motion — see below) and are never capped per phase,
 *       because capping a verdict would make the app lie by omission.</li>
 *   <li><b>Decorative</b> (SELECT, PAGE, and the second pulse of MILESTONE):
 *       texture. First to go under reduce-motion, first to be dropped by the
 *       spam guard, capped per phase.</li>
 * </ul>
 *
 * <p>Reduce-motion: {@code TrequoTheme.reduceMotion} reads the animator
 * duration scale — a vestibular/motion signal. Tactile feedback is a
 * different channel, and for some learners it is the more accessible one, so
 * essential ticks stay. Decorative ticks go, because a user who asked the
 * system for less stimulation should not get texture buzzes. The dedicated
 * opt-out for all haptics already exists: the Quiet switch in Settings
 * ({@code quiet.haptics.v1}, default off = haptics on). This lane deliberately
 * does not add a second haptic toggle that could disagree with Quiet.
 *
 * <p>No {@code VIBRATE} permission and no {@code VibrationEffect} waveforms:
 * {@code performHapticFeedback} needs no permission, is OEM-tuned per device,
 * and respects the system touch-feedback setting for free. A waveform would
 * need the permission, would bypass that setting unless re-checked by hand,
 * and would feel different on every motor. The one multi-pulse pattern
 * (MILESTONE) is two standard constants spaced in time — enough.
 */
final class FeelPolicy {
    private FeelPolicy() {
    }

    /** Semantic moments worth feeling. Call sites name the moment, never the tick. */
    enum Event {
        /** Learner committed a decision whose verdict is not yet known (async grading).
         *  Never fire COMMIT and a VERDICT for the same tap — if the verdict is
         *  synchronous, fire only the verdict. The guard drops a late COMMIT. */
        COMMIT(true, 200, -1),
        /** The committed answer was right. The strongest positive signal in the app. */
        VERDICT_RIGHT(true, 180, -1),
        /** The committed answer was wrong. One tick, never a repeated buzz: wrong is
         *  information for the next rep, not a punishment. */
        VERDICT_WRONG(true, 180, -1),
        /** A phase finished (session complete, competency milestone). Celebratory but
         *  rare; capped so a replayed completion animation cannot buzz repeatedly. */
        MILESTONE(true, 600, 3),
        /** Something failed or was rejected by the system (save failed, invalid input).
         *  Distinct from VERDICT_WRONG: this is the app saying "that did not go
         *  through", not "your football judgement was wrong". Capped against error loops. */
        ERROR(true, 500, 5),
        /** A discrete selection changed (segmented control, snapped pitch spot, chosen
         *  option before commit). Never for scroll, drag-move or list fling. */
        SELECT(false, 120, 40),
        /** A page/phase turn settled (shell destination change, session phase advance).
         *  Fire once when the new page is settled, never per swipe frame or per
         *  intermediate page passed during a fling. */
        PAGE(false, 350, 24);

        /** Essential events survive reduce-motion and pre-empt decorative ones. */
        final boolean essential;
        /** Minimum ms between two firings of this same event (coalescing window). */
        final long minIntervalMs;
        /** Max firings per session phase, or -1 for uncapped. Ceilings, not targets:
         *  a normal session should land far below every cap. */
        final int phaseCap;

        Event(boolean essential, long minIntervalMs, int phaseCap) {
            this.essential = essential;
            this.minIntervalMs = minIntervalMs;
            this.phaseCap = phaseCap;
        }
    }

    /** Abstract tick kinds; {@link Feel} maps them to HapticFeedbackConstants. */
    enum Tick {
        /** Lightest discrete tick (CLOCK_TICK / CONTEXT_CLICK territory). */
        LIGHT,
        /** Standard key/click weight (VIRTUAL_KEY territory). */
        STANDARD,
        /** Heavy press weight (LONG_PRESS territory). */
        HEAVY,
        /** System confirm pattern (API 30+ CONFIRM; STANDARD below). */
        CONFIRM,
        /** System reject pattern (API 30+ REJECT; HEAVY below — matches the
         *  pre-existing AnimatedSceneView.answerHaptic fallback exactly). */
        REJECT
    }

    /** One pulse of a pattern: wait {@code delayMs} after the previous pulse, then tick. */
    static final class Pulse {
        final long delayMs;
        final Tick tick;

        Pulse(long delayMs, Tick tick) {
            this.delayMs = delayMs;
            this.tick = tick;
        }
    }

    /**
     * The tick pattern for an event. {@code sdkInt} gates CONFIRM/REJECT (API 30+)
     * and the lightest ticks; below the gate the closest standard constant is used,
     * mirroring the fallback the app already shipped in answerHaptic.
     * {@code reduceMotion} strips decorative flourishes (MILESTONE's second pulse)
     * but never an essential event's only pulse.
     */
    static Pulse[] patternFor(Event event, int sdkInt, boolean reduceMotion) {
        switch (event) {
            case COMMIT:
                return new Pulse[]{new Pulse(0, sdkInt >= 23 ? Tick.LIGHT : Tick.STANDARD)};
            case VERDICT_RIGHT:
                return new Pulse[]{new Pulse(0, sdkInt >= 30 ? Tick.CONFIRM : Tick.STANDARD)};
            case VERDICT_WRONG:
                return new Pulse[]{new Pulse(0, sdkInt >= 30 ? Tick.REJECT : Tick.HEAVY)};
            case MILESTONE:
                Tick first = sdkInt >= 30 ? Tick.CONFIRM : Tick.STANDARD;
                if (reduceMotion) return new Pulse[]{new Pulse(0, first)};
                // A lift, not a fanfare: confirm, then one light tick 90 ms later.
                return new Pulse[]{new Pulse(0, first), new Pulse(90, Tick.LIGHT)};
            case ERROR:
                // HEAVY on every API level: deliberately distinct from REJECT so a
                // system failure never feels like a wrong answer.
                return new Pulse[]{new Pulse(0, Tick.HEAVY)};
            case SELECT:
                return new Pulse[]{new Pulse(0, Tick.LIGHT)};
            case PAGE:
                return new Pulse[]{new Pulse(0, Tick.LIGHT)};
            default:
                return new Pulse[0];
        }
    }

    /** Why a tick did or did not fire. Returned, not logged, so callers/tests can assert. */
    enum Decision {
        FIRE,
        /** Quiet switch on: the learner asked for silence. Wins over everything. */
        DROP_QUIET,
        /** Decorative event under reduce-motion. */
        DROP_REDUCE_MOTION,
        /** Same event fired inside its coalescing window (double-tap, replay, fling). */
        DROP_COALESCED,
        /** Decorative event too close after an essential one — the verdict owns the moment. */
        DROP_AFTER_ESSENTIAL,
        /** COMMIT arriving after its verdict already landed: meaningless, dropped. */
        DROP_LATE_COMMIT,
        /** Per-phase ceiling reached. */
        DROP_PHASE_CAP
    }

    /** Decorative ticks stay silent for this long after any essential tick. */
    static final long DECORATIVE_QUIET_AFTER_ESSENTIAL_MS = 300;
    /** A COMMIT this soon after a verdict is the same tap arriving late. */
    static final long LATE_COMMIT_WINDOW_MS = 400;

    /**
     * Stateful anti-spam guard. One instance per process (held by {@link Feel});
     * time is passed in so tests drive it with a fake clock. Not thread-safe by
     * design: haptics are a UI-thread concern and {@link Feel} only calls this
     * from the view's thread.
     *
     * <p>Rules, in order: Quiet silences all; reduce-motion silences decorative;
     * a late COMMIT is dropped; per-phase caps hold; same-event repeats inside
     * the coalescing window merge into the first; decorative events yield to a
     * recent essential. Essential events are otherwise never dropped by timing —
     * a verdict 50 ms after a commit still fires, because the verdict is the
     * information and the commit was only the promise.
     */
    static final class Guard {
        private final long[] lastFiredMs = new long[Event.values().length];
        private final int[] phaseCount = new int[Event.values().length];
        private long lastEssentialMs = Long.MIN_VALUE / 2;
        private long lastVerdictMs = Long.MIN_VALUE / 2;

        Guard() {
            for (int i = 0; i < lastFiredMs.length; i++) lastFiredMs[i] = Long.MIN_VALUE / 2;
        }

        /** Start a new session phase: caps reset, timing history kept (a phase
         *  boundary is not a licence to double-buzz). */
        void beginPhase() {
            for (int i = 0; i < phaseCount.length; i++) phaseCount[i] = 0;
        }

        Decision decide(Event event, long nowMs, boolean quiet, boolean reduceMotion) {
            if (quiet) return Decision.DROP_QUIET;
            if (!event.essential && reduceMotion) return Decision.DROP_REDUCE_MOTION;
            if (event == Event.COMMIT && nowMs - lastVerdictMs < LATE_COMMIT_WINDOW_MS) {
                return Decision.DROP_LATE_COMMIT;
            }
            if (event.phaseCap >= 0 && phaseCount[event.ordinal()] >= event.phaseCap) {
                return Decision.DROP_PHASE_CAP;
            }
            if (nowMs - lastFiredMs[event.ordinal()] < event.minIntervalMs) {
                return Decision.DROP_COALESCED;
            }
            if (!event.essential
                    && nowMs - lastEssentialMs < DECORATIVE_QUIET_AFTER_ESSENTIAL_MS) {
                return Decision.DROP_AFTER_ESSENTIAL;
            }
            lastFiredMs[event.ordinal()] = nowMs;
            phaseCount[event.ordinal()]++;
            if (event.essential) lastEssentialMs = nowMs;
            if (event == Event.VERDICT_RIGHT || event == Event.VERDICT_WRONG) {
                lastVerdictMs = nowMs;
            }
            return Decision.FIRE;
        }

        /** Firings of {@code event} in the current phase (tests/diagnostics). */
        int phaseCount(Event event) {
            return phaseCount[event.ordinal()];
        }
    }
}
