package com.pitchcraft.coach;

import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

/**
 * One honesty label for every tracking-adjacent surface (fix-all lane 3,
 * owner expansion): what the data is, what it is not, and the next
 * check. TrackingClipScreen already carries its clip-specific
 * {@code honestyLabel()}; clip import, match video and guided analysis
 * had none, so a coach could read imported footage / event data as if
 * it were licensed tracking. This label states provenance class,
 * identity limits and ASSUMED constants in EN/DE, as one TalkBack stop.
 */
final class TrackingHonestyLabel {

    private TrackingHonestyLabel() {}

    enum Kind { CLIP_IMPORT, MATCH_VIDEO, GUIDED, TRACKING_CLIP }

    static String[] lines(Kind kind, boolean german) {
        switch (kind) {
            case CLIP_IMPORT:
                return german
                        ? new String[]{"EHRLICHKEIT · TRACKING",
                            "Dein Clip bleibt auf diesem Gerät. Erkennung ist Schätzung: Identitäten können wechseln, verdeckte Spieler fehlen, Geschwindigkeiten sind ANGENOMMEN kalibriert — keine lizenzierten Tracking-Daten.",
                            "Nächste Prüfung: Kalibrierung und zwei Szenen von Hand gegen das Video prüfen, bevor du Zahlen zitierst."}
                        : new String[]{"HONESTY · TRACKING",
                            "Your clip stays on this device. Detection is estimation: identities can swap, occluded players are missing, speeds use ASSUMED calibration — this is not licensed tracking data.",
                            "Next check: verify calibration and two scenes by hand against the video before quoting any number."};
            case MATCH_VIDEO:
                return german
                    ? new String[]{"EHRLICHKEIT · VIDEO ≠ TRACKING",
                        "Video plus Ereignisdaten (wo vorhanden) sind kein Tracking: Positionen stammen aus Ereignissen/Freeze-Frames, nicht aus durchgehender Spieler-Verfolgung. Herkunft steht am Spiel.",
                        "Nächste Prüfung: Für Positions-Lesarten den Tracking-Clip öffnen und seine Herkunftszeile lesen."}
                    : new String[]{"HONESTY · VIDEO ≠ TRACKING",
                        "Video plus event data (where present) is not tracking: positions come from events/freeze frames, not continuous player tracking. Provenance is stated on the match.",
                        "Next check: for position reads open the tracking clip and read its provenance line."};
            case GUIDED:
                return german
                    ? new String[]{"EHRLICHKEIT · DATENART",
                        "Geführte Analyse liest Ereignisdaten und deine Notizen; ohne importierte Tracking-Datei wird keine Positions- oder Laufleistung behauptet. Gekürzte Dateien verweigern Phasen-Lesarten.",
                        "Nächste Prüfung: Datenart und Ereigniszahl des gewählten Spiels prüfen, bevor du Schlüsse ziehst."}
                    : new String[]{"HONESTY · DATA KIND",
                        "Guided analysis reads event data and your notes; without an imported tracking file no position or physical output is claimed. Trimmed files refuse phase reads.",
                        "Next check: check the chosen match's data kind and event count before drawing conclusions."};
            default:
                return german
                    ? new String[]{"EHRLICHKEIT · TRACKING",
                        "Herkunft, Abtastrate und Identitäts-Grenzen stehen am Clip; ANGENOMMENE Konstanten sind markiert, Identitäten werden nie erfunden.",
                        "Nächste Prüfung: Herkunftszeile lesen, dann erst interpretieren."}
                    : new String[]{"HONESTY · TRACKING",
                        "Provenance, sampling rate and identity limits are stated on the clip; ASSUMED constants are labelled, identities are never invented.",
                        "Next check: read the provenance line, then interpret."};
        }
    }

    static void addTo(MainActivity a, Kind kind) {
        if (a == null) return;
        boolean german = "de".equals(Locale.getDefault().getLanguage());
        String[] lines = lines(kind, german);
        LinearLayout card = a.card();
        TextView head = a.text(lines[0], TrequoTheme.TEXT_LABEL, TrequoTheme.accent(), true);
        TrequoA11y.heading(head);
        card.addView(head);
        card.addView(a.text(lines[1], TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false));
        card.addView(a.text(lines[2], TrequoTheme.TEXT_CAPTION, TrequoTheme.PREMIUM_GOLD, false));
        card.setContentDescription(String.join(". ", lines));
        a.body.addView(card);
    }
}
