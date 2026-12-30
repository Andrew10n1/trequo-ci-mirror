package com.pitchcraft.coach;

import android.widget.LinearLayout;
import android.widget.TextView;

import com.pitchcraft.coach.tracking.PitchControlModel;
import com.pitchcraft.coach.tracking.PitchReplayClip;
import com.pitchcraft.coach.tracking.ReplaySync;
import com.pitchcraft.coach.tracking.TrackingFrame;

import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;

/**
 * Renders the synchronised Pitch Replay event list into a container.
 * Split out of TrackingClipScreen (C-13 god-file gate), mirroring
 * ReplayNarrativeView: the screen owns the container and calls
 * {@link #refresh} once at first render and again on every
 * sync-offset change, so the listed events, their jump positions,
 * spoken pitch-control readings and withheld counts always match
 * the offset in force. Before this, the list was built once from
 * the initial sync: after a correction the narrative rebuilt but
 * event buttons still jumped to the pre-correction frame and
 * events pushed outside the window stayed listed as reliable —
 * combined analysis shown for a placement the sync no longer
 * supports. Unreliable markers are stated with their withhold
 * reason, never silently dropped or kept as jump targets.
 */
final class ReplayEventListView {
    private ReplayEventListView() {
    }

    static void refresh(MainActivity a, LinearLayout eventBox,
                        PitchReplayClip.Clip clip,
                        List<TrackingFrame> usable, ReplaySync sync,
                        boolean german, IntConsumer onJump) {
        eventBox.removeAllViews();
        addBody(a, eventBox, german
                ? String.format(Locale.ROOT,
                        "Für den aktuellen Sync-Versatz (%+.1f s) neu "
                                + "erstellt; Positionen und zurückgehaltene "
                                + "Ereignisse ändern sich mit jeder "
                                + "Korrektur.",
                        sync.offsetSeconds())
                : String.format(Locale.ROOT,
                        "Rebuilt for the current sync offset (%+.1f s); "
                                + "positions and withheld events change "
                                + "with every correction.",
                        sync.offsetSeconds()), 4);
        PitchControlModel.Buffer buffer = new PitchControlModel.Buffer();
        int shown = 0;
        int withheldShown = 0;
        for (ReplaySync.Marker marker : sync.markers()) {
            if (!marker.reliable) {
                if (withheldShown < 4) {
                    withheldShown++;
                    addBody(a, eventBox, ReplaySync.label(marker, german)
                            + " — " + marker.withholdNote(german), 8);
                }
                continue;
            }
            if (shown >= 12) continue;
            shown++;
            TrackingFrame atEvent = usable.get(marker.position);
            TrackingFrame before = marker.position > 0
                    ? usable.get(marker.position - 1) : null;
            PitchControlModel.Result control = PitchControlModel.compute(
                    atEvent, before, clip.match,
                    PitchControlModel.Mode.VELOCITY, 21, 14, buffer);
            String label = ReplaySync.label(marker, german);
            String spoken = label + ". " + control.readout(german);
            final int position = marker.position;
            TextView eventButton = TrequoUi.secondaryButton(a, label,
                    () -> onJump.accept(position));
            eventButton.setContentDescription(spoken);
            addSpaced(a, eventBox, eventButton, 6);
        }
        if (shown == 0 && withheldShown == 0) {
            addBody(a, eventBox, german
                    ? "Keine Ereignisse in diesem Clip abgeleitet."
                    : "No events derived in this clip.", 8);
        }
        int reliableTotal = sync.reliability().placed;
        if (reliableTotal > shown) {
            addBody(a, eventBox, german
                    ? "… " + (reliableTotal - shown)
                            + " weitere synchronisierte Ereignisse nicht "
                            + "aufgelistet (Vorheriges/Nächstes erreicht "
                            + "alle)."
                    : "… " + (reliableTotal - shown)
                            + " more synchronised events not listed "
                            + "(previous/next reaches all).", 8);
        }
        int withheldTotal = sync.reliability().withheld();
        if (withheldTotal > withheldShown) {
            addBody(a, eventBox, german
                    ? "… " + (withheldTotal - withheldShown)
                            + " weitere zurückgehaltene Ereignisse."
                    : "… " + (withheldTotal - withheldShown)
                            + " more withheld events.", 8);
        }
    }

    private static void addBody(MainActivity a, LinearLayout box,
                                String text, int topDp) {
        TextView view = EditorialUi.body(a, text, TrequoTheme.TEXT_BODY,
                TrequoTheme.TEXT_MUTED);
        addSpaced(a, box, view, topDp);
    }

    private static void addSpaced(MainActivity a, LinearLayout box,
                                  android.view.View view, int topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = PremiumUi.dp(a, topDp);
        box.addView(view, p);
    }
}
