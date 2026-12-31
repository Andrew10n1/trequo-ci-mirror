package com.pitchcraft.coach;

import android.content.Context;
import android.widget.TextView;

/**
 * T2 decision/commit-reveal: the scene is a freeze-frame. The playback
 * fraction is pinned at the freeze point until the learner commits; only
 * then does the consequence replay run (host drives play/pause/step/replay).
 * Spatial options are markers on the scene with neutral labels and no
 * ordering/correctness leakage. After commit the host may replay an
 * alternate option (marked, never re-scored: the committed choice stays
 * locked in the gate).
 *
 * Video standard: the freeze hold is static (0px drift, Qatar hold);
 * pitch layers parallax (markings BG / players FG) only as the
 * consequence replay fraction advances, chrome anchored; the badge
 * flips through the hard type-cadence mask on reveal, never a fade.
 * No consequence peek before commit -- the next-beat peek rail in the
 * host is the only pre-commit spatial cue, and it carries no content.
 */
final class DecisionFreezeSurfaceView extends TacticalPitchSurfaceView {

    private final TextView freezeBadge;

    DecisionFreezeSurfaceView(Context context) {
        super(context, false);
        setVideoParallax(true);
        // Pitch-true freeze treatment: gold decision ring, dashed
        // neutral next-action lanes pre-commit, ghost discs on reveal.
        setFreezeMode(true);
        freezeBadge = new TextView(context);
        exhibitPlaque(freezeBadge, false, "lesson-freeze-plaque");
        addView(freezeBadge, 0);
        exhibitEntrance(freezeBadge, 0);
    }

    @Override public void setFraction(float f) {
        // Hard freeze before commit, whatever the host/playback requests.
        super.setFraction(revealed ? f : 0f);
    }

    @Override public void setRevealed(boolean r) {
        boolean flipped = r != revealed;
        super.setRevealed(r);
        if (!r) super.setFraction(0f);
        refreshBadge();
        if (flipped && r) {
            // Reveal badge arrives as Awwwards data type: hard occlusion
            // cadence in its anchored slot, no translation, no fade.
            TypeCadence.reveal(java.util.Collections.singletonList(freezeBadge));
        }
    }

    @Override protected void refresh() {
        super.refresh();
        refreshBadge();
    }

    // SetTextI18n: badge text is already selected DE/EN by the lesson locale
    // (de flag), not the device locale, so a string resource would change behaviour.
    @android.annotation.SuppressLint("SetTextI18n")
    /** Visible plaque word EN+DE, one whole word; the full
        sentence stays in the content description. Pure, pinned. */
    static String badgeWord(boolean revealed, boolean de) {
        return revealed ? (de ? "Auflösung" : "Reveal")
                : (de ? "Standbild" : "Freeze-frame");
    }

    static String badgeDescription(boolean revealed, boolean de) {
        return revealed
                ? (de ? "Auflösung: Konsequenz wird abgespielt"
                      : "Reveal: playing the consequence")
                : (de ? "Standbild – entscheide, bevor es weitergeht"
                      : "Freeze-frame – decide before it plays on");
    }

    private void refreshBadge() {
        boolean de = locale == LessonVisual.Locale.DE;
        freezeBadge.setText(badgeWord(revealed, de));
        freezeBadge.setContentDescription(badgeDescription(revealed, de));
    }
}
