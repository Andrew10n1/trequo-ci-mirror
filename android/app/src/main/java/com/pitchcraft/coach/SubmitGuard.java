package com.pitchcraft.coach;

/**
 * Double-submit and late-callback guards (route audit lane (b), slice 3).
 *
 * Two small, pure mechanisms shared by the submit/save/delete-style actions
 * that start asynchronous work:
 *
 * 1. {@link Gate} — one in-flight run per action. The first tap acquires;
 *    further taps while the work (including any confirmation dialog it
 *    raises) is unresolved are refused, so a double-tap cannot append the
 *    same question twice, upload two cloud copies, or stack two restore
 *    previews. The owner must release on every terminal path: success,
 *    failure, dialog cancel, and dialog-not-shown.
 *
 * 2. {@link #stillOnRoute} — a late callback may only repaint, navigate or
 *    raise a dialog when the coach is still on the route that started the
 *    work and the activity is alive. The work itself (the upload, the
 *    restore, the saved record) still lands; only the route hijack is
 *    refused. This mirrors the page checks already used by GlobalSearch
 *    and the Learn feed refresh.
 */
final class SubmitGuard {
    private SubmitGuard() {
    }

    /** One in-flight run at a time. All methods are safe from any thread. */
    static final class Gate {
        private boolean busy;

        /** True when this tap starts the work; false when a run is already in flight. */
        synchronized boolean tryAcquire() {
            if (busy) return false;
            busy = true;
            return true;
        }

        /** Ends the in-flight run. Releasing a free gate is a no-op. */
        synchronized void release() {
            busy = false;
        }

        synchronized boolean busy() {
            return busy;
        }
    }

    /**
     * True only when a callback that started on {@code startedRoute} may
     * repaint, navigate or show a dialog now: the coach is still on that
     * route and the activity is neither finishing nor destroyed. A null
     * route on either side never repaints.
     */
    static boolean stillOnRoute(String startedRoute, String currentRoute,
                                boolean finishing, boolean destroyed) {
        return startedRoute != null && startedRoute.equals(currentRoute)
                && !finishing && !destroyed;
    }
}
