package com.pitchcraft.coach;

import android.os.Build;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.View;

/**
 * Feel (state-of-art gap lane C1, 12 Dec 2026): the dispatcher half of the
 * haptics design system. All rules live in {@link FeelPolicy} (pure, tested);
 * this class only reads the two user signals (Quiet switch, reduce-motion),
 * asks the guard, and performs the tick(s) on the caller's view.
 *
 * <p>Usage is one line at the moment something lands:
 * <pre>Feel.play(view, FeelPolicy.Event.VERDICT_RIGHT);</pre>
 * Sound, when the learner has opted in, rides the same call: {@link UiSound}
 * applies its own stricter gating (default off, ringer, media playing) and
 * stays silent for SELECT/PAGE always. Call sites never decide ticks, tones
 * or timing themselves.
 *
 * <p>System settings are honoured by construction: plain
 * {@code performHapticFeedback} respects the system touch-feedback setting
 * and the view's {@code hapticFeedbackEnabled}. The
 * {@code FLAG_IGNORE_GLOBAL_SETTING} / {@code FLAG_IGNORE_VIEW_SETTING} flags
 * are never used — overriding a user's system-wide choice for a study app
 * would be exactly the kind of cheap trick this system exists to avoid.
 * No {@code VIBRATE} permission is needed or requested (see FeelPolicy).
 */
final class Feel {
    private Feel() {
    }

    private static final FeelPolicy.Guard GUARD = new FeelPolicy.Guard();

    /** Reset per-phase caps. Call when a session phase starts (Heute → session,
     *  session → debrief); harmless to call more often. */
    static void beginPhase() {
        GUARD.beginPhase();
        UiSound.beginPhase();
    }

    /**
     * Fire the haptic (and, if opted in, the tone) for {@code event} on
     * {@code view}. Safe with a null view (silent no-op) so call sites in
     * teardown paths need no guard of their own. Returns the guard's decision
     * for tests/diagnostics; call sites may ignore it.
     */
    static FeelPolicy.Decision play(View view, FeelPolicy.Event event) {
        if (view == null || event == null) return FeelPolicy.Decision.DROP_QUIET;
        KeyValueStore store = new StoreKeyValue(new PitchCraftStore(view.getContext()));
        return play(view, event, store);
    }

    /** Overload for call sites that already hold the store (Settings, hubs):
     *  avoids rebuilding it per tick. */
    static FeelPolicy.Decision play(View view, FeelPolicy.Event event, KeyValueStore store) {
        if (view == null || event == null) return FeelPolicy.Decision.DROP_QUIET;
        boolean quiet = SettingsScreen.isQuiet(store);
        boolean reduceMotion = TrequoTheme.reduceMotion(view.getContext());
        FeelPolicy.Decision decision =
                GUARD.decide(event, SystemClock.uptimeMillis(), quiet, reduceMotion);
        if (decision != FeelPolicy.Decision.FIRE) return decision;

        FeelPolicy.Pulse[] pattern =
                FeelPolicy.patternFor(event, Build.VERSION.SDK_INT, reduceMotion);
        for (FeelPolicy.Pulse pulse : pattern) {
            if (pulse.delayMs <= 0) {
                view.performHapticFeedback(constantFor(pulse.tick));
            } else {
                final int constant = constantFor(pulse.tick);
                // postDelayed on the view: if the view leaves the window before
                // the flourish lands, the tick simply never happens — correct,
                // because the moment it belonged to is gone.
                view.postDelayed(() -> view.performHapticFeedback(constant), pulse.delayMs);
            }
        }
        UiSound.maybePlay(view.getContext(), event, store, quiet);
        return decision;
    }

    /** Map an abstract tick to the platform constant, API-gated. LIGHT uses
     *  CONTEXT_CLICK (API 23+) with CLOCK_TICK (API 21+) beneath it; on older
     *  devices still, VIRTUAL_KEY. CONFIRM/REJECT exist from API 30; the policy
     *  already substitutes STANDARD/HEAVY below that, and this mapping repeats
     *  the gate defensively so a future policy change cannot crash old devices
     *  (the constants are compile-time ints, so referencing them is safe; the
     *  gate is about the platform recognising the value). */
    private static int constantFor(FeelPolicy.Tick tick) {
        int sdk = Build.VERSION.SDK_INT;
        switch (tick) {
            case LIGHT:
                if (sdk >= 23) return HapticFeedbackConstants.CONTEXT_CLICK;
                if (sdk >= 21) return HapticFeedbackConstants.CLOCK_TICK;
                return HapticFeedbackConstants.VIRTUAL_KEY;
            case STANDARD:
                return HapticFeedbackConstants.VIRTUAL_KEY;
            case HEAVY:
                return HapticFeedbackConstants.LONG_PRESS;
            case CONFIRM:
                return sdk >= 30 ? HapticFeedbackConstants.CONFIRM
                        : HapticFeedbackConstants.VIRTUAL_KEY;
            case REJECT:
                return sdk >= 30 ? HapticFeedbackConstants.REJECT
                        : HapticFeedbackConstants.LONG_PRESS;
            default:
                return HapticFeedbackConstants.VIRTUAL_KEY;
        }
    }
}
