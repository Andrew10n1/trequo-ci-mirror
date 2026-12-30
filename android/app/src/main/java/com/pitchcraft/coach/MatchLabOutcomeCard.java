package com.pitchcraft.coach;

import android.app.Activity;
import android.widget.LinearLayout;

/**
 * MatchLab sequence-outcome + capability-verdict block for the study card
 * (29 Dec 2026). Split out of {@link MatchLabScreen} (at its god-file
 * ceiling) so the outcome read and the per-analysis verdicts render on a
 * named surface instead of living only in the engine: sequences reading,
 * outcome value per team, the gap with its noise band and regret, the
 * guided explain/example/next line, then every capability verdict
 * (allowed or withheld with its unlock route), EN or DE throughout.
 * Nothing here computes a number — {@link MatchLabOutcome} and
 * {@link MatchCapability} own the honesty gates.
 */
final class MatchLabOutcomeCard {

    private MatchLabOutcomeCard() {
    }

    /**
     * Provenance label for the card: the caller's named source, or an
     * explicit withheld line when the caller cannot name one. Never
     * invents a provider — a Wyscout-fed card must pass its own label
     * instead of inheriting the StatsBomb sample's (30 Dec 2026).
     */
    static String sourceLabel(String source, boolean german) {
        if (source != null && !source.trim().isEmpty()) return source.trim();
        return german ? "Quelle zurückgehalten — keine Stichprobe benannt"
                : "Source withheld — no sample named";
    }

    /** Bundled-sample entry: provenance is StatsBomb Open Data. */
    static void render(Activity a, LinearLayout card,
                       MatchLabSequences.Report sequences,
                       MatchCapability capability, boolean german,
                       boolean fullStream, int storedEvents) {
        render(a, card, sequences, capability, german, fullStream,
                storedEvents, "StatsBomb Open Data");
    }

    static void render(Activity a, LinearLayout card,
                       MatchLabSequences.Report sequences,
                       MatchCapability capability, boolean german,
                       boolean fullStream, int storedEvents,
                       String source) {
        card.addView(MatchLabExhibit.label(a, german
                ? "Besitzsequenzen · Ergebniswert" : "Possession sequences · outcome value"));
        card.addView(MatchLabExhibit.head(a,
                MatchLabExhibit.guideWord("outcomeHead", german)));
        card.addView(MatchLabExhibit.uncertaintyPlaque(a, german,
                MatchLabExhibit.guideWord("readBody", german)));
        card.addView(MatchLabExhibit.plaqueLine(a,
                MatchLabExhibit.guideWord("readLabel", german),
                sequences.sequencesReading(german)));
        MatchLabOutcome.Gap gap = MatchLabOutcome.gapOf(sequences);
        card.addView(MatchLabExhibit.plaqueLine(a, null, gap.focus.line(german)));
        card.addView(MatchLabExhibit.plaqueLine(a, null, gap.other.line(german)));
        card.addView(MatchLabExhibit.plaqueLine(a,
                german ? "Abstand und Bedauern" : "Gap and regret", gap.line(german)));
        card.addView(MatchLabExhibit.plaqueLine(a,
                german ? "Nächster Schritt" : "Next step",
                MatchLabOutcome.guidedLine(sequences, german)));
        card.addView(PremiumAnalyticsUi.provenance(a,
                german ? "Aufeinanderfolgende Ereignisse eines Teams; Ergebniswert "
                                + "nur aus Anbieter-xG, angepasstem xT oder VAEP, "
                                + "wo die Daten sie tragen"
                        : "Consecutive same-team events; outcome value only from "
                                + "provider xG, fitted xT or VAEP where the data "
                                + "carries them",
                sourceLabel(source, german),
                fullStream ? storedEvents + (german ? " Ereignisse · voller Strom"
                                : " events · full stream")
                        : storedEvents + (german ? " Ereignisse · gekürzte Stichprobe"
                                : " events · trimmed sample"),
                german ? "kein Tracking, keine Pitch Control"
                        : "not tracking, not pitch control"),
                new LinearLayout.LayoutParams(-1, -2));
        card.addView(MatchLabExhibit.label(a, german
                ? "Was dieses Spiel trägt" : "What this match can support"));
        card.addView(MatchLabExhibit.head(a,
                MatchLabExhibit.guideWord("verdictHead", german)));
        int verdictNo = 0;
        if (capability.verdictLines(german).isEmpty()) {
            card.addView(MatchLabExhibit.emptyPlaque(a,
                    MatchLabExhibit.guideWord("emptyHead", german),
                    MatchLabExhibit.guideWord("readBody", german)));
        }
        for (String verdict : capability.verdictLines(german)) {
            verdictNo++;
            card.addView(MatchLabExhibit.indexRow(a,
                    verdictNo < 10 ? "0" + verdictNo : "" + verdictNo,
                    verdict, null, false));
        }
    }
}
