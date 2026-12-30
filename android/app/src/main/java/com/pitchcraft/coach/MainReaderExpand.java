package com.pitchcraft.coach;

import android.view.View;

import java.util.ArrayList;

/**
 * Reader shared-element expand (Netflix cover -> reader) and its exact
 * Back reverse, extracted from MainActivity in the CI-1135 god-file
 * debt paydown. Behaviour unchanged: MainActivity delegates
 * beginReaderExpand/beginReaderReverse/revealReaderCopy/
 * restoreLearnScroll/releaseAnchoredChrome here and reads the
 * transition state fields below from showPage/back handling.
 */
final class MainReaderExpand {
    private final MainActivity a;
    SharedElementHost host;
    boolean suppressTransitionOnce;
    /** Qatar anchored chrome: while a cover expand/reverse is in flight
     *  the nav dock/rail stays visible, unmoved and un-recoloured; the
     *  immersive-lesson hide (and dock world colour) apply only at
     *  settle/landing, never mid-flight at the page swap. */
    boolean chromeAnchoredForTransition;
    private boolean readerExpandSwapped;
    private View readerCopyToReveal;
    private android.graphics.Rect readerTargetBounds;

    MainReaderExpand(MainActivity activity) {
        this.a = activity;
    }

    // ---- Reader shared-element expand (Netflix cover -> reader) ----

    private boolean expandAnimationsEnabled() {
        return MotionTokens.animationsEnabled(a)
                && !TrequoTheme.reduceMotion(a);
    }

    private android.graphics.Rect hostRect(android.graphics.Rect screen) {
        android.graphics.Rect r = new android.graphics.Rect(screen);
        int[] loc = new int[2];
        host.getLocationOnScreen(loc);
        r.offset(-loc[0], -loc[1]);
        return r;
    }

    private android.graphics.Rect screenRect(View view) {
        int[] loc = new int[2];
        view.getLocationOnScreen(loc);
        return new android.graphics.Rect(loc[0], loc[1],
                loc[0] + view.getWidth(), loc[1] + view.getHeight());
    }

    private android.graphics.Rect predictedReaderRect(int coverHeight) {
        int[] bodyLoc = new int[2];
        a.body.getLocationOnScreen(bodyLoc);
        int[] scrollLoc = new int[2];
        a.pageScroll.getLocationOnScreen(scrollLoc);
        int left = bodyLoc[0] + a.body.getPaddingLeft();
        int width = a.body.getWidth() - a.body.getPaddingLeft() - a.body.getPaddingRight();
        return ReaderExpand.predictedReaderRect(left,
                scrollLoc[1] + a.pageScroll.getPaddingTop()
                        + a.body.getPaddingTop(), width, coverHeight);
    }

    private View readerTargetView() {
        View opener = a.body.findViewWithTag("immersive.scene-opener");
        return opener != null ? opener : a.body.findViewWithTag("lesson.reader-hero");
    }

    void restoreLearnScroll() {
        if (a.pageScroll == null) return;
        int y = a.pilot.learnScrollY();
        a.pageScroll.post(() -> a.pageScroll.scrollTo(0, y));
    }

    /**
     * Cover -> reader expand. Phase 1 grows the overlay over the visible
     * library (neighbours displace/exit, focused cover hidden so the
     * bitmap has one owner); at the swap fraction the lesson page swaps
     * in underneath with the a.body transition suppressed; phase 2
     * retargets onto the real opener/hero bounds and settles. Returns
     * false when the caller should open settled (animations off, stale
     * bounds, no snapshot/host).
     */
    boolean beginReaderExpand(Runnable swapToLesson) {
        ReaderExpand.Snapshot snapshot = a.pilot.originSnapshot();
        android.graphics.Rect origin = a.pilot.originBounds();
        if (host == null || snapshot == null || origin == null
                || swapToLesson == null || !expandAnimationsEnabled()
                || !ReaderExpand.usable(origin,
                        a.getResources().getDisplayMetrics().widthPixels,
                        a.getResources().getDisplayMetrics().heightPixels)) {
            return false;
        }
        CoverStripView strip = a.pilot.strip();
        readerExpandSwapped = false;
        readerCopyToReveal = null;
        anchorChromeForTransition();
        a.pilot.setExpandState(ReaderExpand.State.EXPANDING_LIBRARY);
        if (strip != null) strip.setFocusedCoverHidden(true);
        host.begin(snapshot, hostRect(origin));
        android.graphics.Rect predicted = predictedReaderRect(origin.height());
        host.animateTo(hostRect(predicted),
                MotionTokens.READER_EXPAND_MS,
                fraction -> {
                    if (strip != null) strip.setExpandFraction(fraction);
                    if (!readerExpandSwapped
                            && ReaderExpand.shouldSwap(fraction)) {
                        readerExpandSwapped = true;
                        a.pilot.setExpandState(
                                ReaderExpand.State.EXPANDING_READER);
                        suppressTransitionOnce = true;
                        swapToLesson.run();
                        a.body.post(this::retargetReaderExpand);
                    }
                },
                this::finishReaderExpand);
        return true;
    }

    private void retargetReaderExpand() {
        View target = readerTargetView();
        if (target == null || target.getWidth() == 0) return;
        readerTargetBounds = screenRect(target);
        // Hide the opener copy while the overlay settles over the photo;
        // it arrives by TypeCadence clip-reveal at handoff instead of
        // popping in under the cover copy.
        if (target instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) target;
            if (group.getChildCount() > 0) {
                readerCopyToReveal = group.getChildAt(group.getChildCount() - 1);
                readerCopyToReveal.setVisibility(View.INVISIBLE);
            }
        }
        if (host != null && host.active()) {
            host.retarget(hostRect(readerTargetBounds));
        } else {
            // Stepped/zero-duration path already finished: reveal at once.
            revealReaderCopy(false);
        }
    }

    /** Dock/rail anchored for the whole transition (Qatar pill grammar):
     *  visible at its settled position above the overlay; showPage's
     *  immersive hide and dock recolour are deferred while this holds. */
    void anchorChromeForTransition() {
        chromeAnchoredForTransition = true;
        if (a.navigation != null) a.navigation.setVisibility(View.VISIBLE);
        if (a.navRule != null) a.navRule.setVisibility(View.VISIBLE);
        a.anchorSearchDiscForTransition();
    }

    /** Transition settled/landed/cancelled: apply the settled page's
     *  chrome rule (immersive lesson hides the dock, Learn shows it)
     *  and refresh the dock highlight/world colour exactly once. */
    void releaseAnchoredChrome(String settledPage) {
        chromeAnchoredForTransition = false;
        boolean immersive = "lesson".equals(settledPage);
        if (a.navigation != null) {
            a.navigation.setVisibility(immersive ? View.GONE : View.VISIBLE);
        }
        if (a.navRule != null) {
            a.navRule.setVisibility(immersive ? View.GONE : View.VISIBLE);
        }
        a.updateNavigation();
        a.updateSearchEntryFab();
    }

    private void finishReaderExpand() {
        if (host != null) host.finish();
        a.pilot.setExpandState(ReaderExpand.State.SETTLED_READER);
        releaseAnchoredChrome(a.page);
        revealReaderCopy(true);
        TrequoA11y.announce(a.body, a.chrome("Lesson opened", "Lektion geöffnet"));
    }

    // Deliberate: closing the reader returns TalkBack focus to the track strip the user
    // came from, matching the visual back transition.
    @android.annotation.SuppressLint("AccessibilityFocus")
    void revealReaderCopy(boolean cadence) {
        View copy = readerCopyToReveal;
        readerCopyToReveal = null;
        if (copy == null) return;
        copy.setVisibility(View.VISIBLE);
        if (!cadence || !(copy instanceof android.view.ViewGroup)) return;
        android.view.ViewGroup group = (android.view.ViewGroup) copy;
        java.util.List<View> blocks = new ArrayList<>();
        for (int i = 0; i < group.getChildCount(); i++) {
            blocks.add(group.getChildAt(i));
        }
        if (!blocks.isEmpty()) TypeCadence.reveal(blocks);
    }

    /**
     * Back: exact reverse reader -> cover. The overlay begins on the
     * current reader surface (or mid-expand bounds on a rapid Back),
     * Learn swaps in underneath with strip selection and page scroll
     * restored, then the overlay shrinks onto the tapped cover's exact
     * re-measured bounds while neighbours return. Returns false for the
     * instant coupled return (no snapshot / animations off).
     */
    // Closing the reader returns TalkBack focus to the track strip it came
    // from; without this the focus is lost to the top of the screen.
    @android.annotation.SuppressLint("AccessibilityFocus")
    boolean beginReaderReverse() {
        ReaderExpand.Snapshot snapshot = a.pilot.originSnapshot();
        if (host == null || snapshot == null
                || !expandAnimationsEnabled()) {
            return false;
        }
        int durationToken = MotionTokens.READER_EXPAND_MS;
        android.graphics.Rect startHost;
        if (host.active()) {
            // Rapid Back mid-expand: start from where the cover is now,
            // duration proportional to the travel already done.
            startHost = host.currentBounds();
            durationToken = Math.max(1, Math.round(durationToken
                    * Math.max(0.25f, host.fraction())));
            host.cancel();
        } else {
            View target = readerTargetView();
            android.graphics.Rect start = null;
            if (target != null && target.getWidth() > 0) {
                android.graphics.Rect r = screenRect(target);
                if (ReaderExpand.usable(r,
                        a.getResources().getDisplayMetrics().widthPixels,
                        a.getResources().getDisplayMetrics().heightPixels)) {
                    start = r;
                }
            }
            // Scrolled/stepped reader: the opener is off-screen, so the
            // reverse starts from the predicted top-of-viewport surface
            // rather than stale settle-time coordinates.
            if (start == null && a.pilot.originBounds() != null) {
                start = predictedReaderRect(a.pilot.originBounds().height());
            }
            if (start == null) return false;
            startHost = hostRect(start);
        }
        a.pilot.setExpandState(ReaderExpand.State.REVERSING);
        // Dock returns before the overlay moves, then stays anchored for
        // the whole reverse; it must not pop in at the page swap.
        anchorChromeForTransition();
        host.begin(snapshot, startHost, true);
        suppressTransitionOnce = true;
        a.navigatingBack = true;
        try { a.showPage("learn"); } finally { a.navigatingBack = false; }
        final int token = durationToken;
        a.body.post(() -> {
            if (a.pageScroll != null) {
                a.pageScroll.scrollTo(0, a.pilot.learnScrollY());
            }
            // Measure the cover only after scroll restore has laid out,
            // so the landing bounds are the restored card's exact bounds.
            a.body.post(() -> {
                CoverStripView strip = a.pilot.strip();
                android.graphics.Rect coverScreen = a.pilot.originBounds();
                int index = -1;
                if (strip != null) {
                    strip.setExpandFraction(1f);
                    strip.setFocusedCoverHidden(true);
                    index = LearnCoverBinding.indexOfTrack(
                            a.pilot.entries(), a.pilot.originTrackId());
                    if (index < 0) index = strip.focusedIndex();
                    coverScreen = strip.boundsOnScreenOf(index);
                }
                if (coverScreen == null) {
                    if (strip != null) {
                        strip.setExpandFraction(0f);
                        strip.setFocusedCoverHidden(false);
                    }
                    host.finish();
                    a.pilot.clearOrigin();
                    releaseAnchoredChrome(a.page);
                    return;
                }
                final CoverStripView stripRef = strip;
                host.animateTo(hostRect(coverScreen), token,
                        fraction -> {
                            if (stripRef != null) {
                                stripRef.setExpandFraction(1f - fraction);
                            }
                        },
                        () -> {
                            if (stripRef != null) {
                                stripRef.setExpandFraction(0f);
                                stripRef.setFocusedCoverHidden(false);
                            }
                            host.finish();
                            a.pilot.clearOrigin();
                            releaseAnchoredChrome(a.page);
                            TrequoA11y.announce(a.body, a.chrome(
                                    "Back to learning tracks",
                                    "Zurück zu den Lernspuren"));
                            if (stripRef != null) {
                                stripRef.performAccessibilityAction(
                                        android.view.accessibility
                                                .AccessibilityNodeInfo
                                                .ACTION_ACCESSIBILITY_FOCUS,
                                        null);
                            }
                        });
            });
        });
        return true;
    }
}
