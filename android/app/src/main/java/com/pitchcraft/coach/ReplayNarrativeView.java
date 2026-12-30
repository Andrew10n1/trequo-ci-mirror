package com.pitchcraft.coach;

import android.widget.LinearLayout;
import android.widget.TextView;

import com.pitchcraft.coach.tracking.PitchReplayClip;
import com.pitchcraft.coach.tracking.ReplayNarrative;
import com.pitchcraft.coach.tracking.ReplaySync;

import java.util.Locale;

/**
 * Renders the 90-second ReplayNarrative beats into a container.
 * Split out of TrackingClipScreen (C-13 god-file gate, train 8):
 * the screen owns the container and calls {@link #refresh} once at
 * first render and again on every sync-offset change, so the story
 * on screen always matches the offset in force. A correction that
 * makes placement unreliable withholds the whole story instead of
 * leaving stale beats under a new offset — no fabricated
 * identities, tracking or statistics.
 */
final class ReplayNarrativeView {
    private ReplayNarrativeView() {
    }

    static void refresh(MainActivity a, LinearLayout narrativeBox,
                        PitchReplayClip.Clip clip, ReplaySync sync,
                        boolean german) {
        narrativeBox.removeAllViews();
        ReplayNarrative.Story narrative = ReplayNarrative.build(clip, sync);
        TextView offsetLine = EditorialUi.body(a, german
                ? String.format(Locale.ROOT,
                        "Für den aktuellen Sync-Versatz (%+.1f s) neu "
                                + "erstellt; die Abschnitte ändern sich "
                                + "mit jeder Korrektur.",
                        sync.offsetSeconds())
                : String.format(Locale.ROOT,
                        "Rebuilt for the current sync offset (%+.1f s); "
                                + "the beats change with every correction.",
                        sync.offsetSeconds()),
                TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED);
        LinearLayout.LayoutParams offsetParams =
                new LinearLayout.LayoutParams(-1, -2);
        offsetParams.topMargin = PremiumUi.dp(a, 4);
        narrativeBox.addView(offsetLine, offsetParams);
        for (ReplayNarrative.Beat beat : narrative.beats) {
            TextView beatView = EditorialUi.body(a,
                    String.format(Locale.ROOT, "%.0f–%.0f s · %s",
                            beat.startSeconds, beat.endSeconds,
                            beat.caption(german)),
                    TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_MUTED);
            LinearLayout.LayoutParams beatParams =
                    new LinearLayout.LayoutParams(-1, -2);
            beatParams.topMargin = PremiumUi.dp(a, 8);
            narrativeBox.addView(beatView, beatParams);
        }
    }
}
