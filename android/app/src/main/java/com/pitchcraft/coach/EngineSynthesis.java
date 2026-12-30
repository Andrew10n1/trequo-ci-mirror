package com.pitchcraft.coach;

import java.util.List;

/**
 * Cross-engine synthesis (premium20 Analyse lane, 27 Dec 2026): the
 * triage card that sits above the five engine cards so the hub reads
 * as insights, not metric count. Expensive analysis tools earn their
 * price by answering three questions before the detail: what is
 * readable, what is withheld and why, and what unlocks the rest.
 * This card answers exactly those, from the five section envelopes
 * alone — no new data, no new model, no invented importance score.
 *
 * <p>Order is triage, stated as such: readable reads first in the
 * fixed engine order (match, player, predictive, training, coaching),
 * then withheld reads with the route that supplies their missing
 * data. Every readable read carries its rival explanation — the
 * strongest other story the same evidence supports (Beltagy/PFSA
 * submission discipline: a finding without a rival is not finished).
 * A withheld read is never dressed as a finding, and the card always
 * ends on a route, never a dead end. Pure Java; EN/DE carry the
 * same claims.
 */
final class EngineSynthesis {

    private EngineSynthesis() {}

    /** Rival explanation per engine, EN/DE index-aligned. */
    private static String rival(EngineInsight.Engine e, boolean german) {
        switch (e) {
            case MATCH:
                return german
                        ? "Spielstand und Stichprobengröße können dieselben Zahlen erzeugen; ein Spiel beschreibt dieses Spiel, nicht die Mannschaft."
                        : "game state and sample size can produce the same numbers; one match describes this match, not the team.";
            case PLAYER:
                return german
                        ? "Rolle, Gegner und eine dünne Kohorte derselben Datei können das Profil erklären, ohne dass der Spieler sich verändert hätte."
                        : "role, opponent and a thin same-file cohort can explain the profile without the player having changed.";
            case PREDICTIVE:
                return german
                        ? "Der Pool kann die falsche Liga, Saison oder Spielklasse sein; Kalibrierung auf diesem Pool ist kein Übertrag auf den nächsten Gegner."
                        : "the pool may be the wrong league, season or level; calibration on this pool is not transfer to the next opponent.";
            case TRAINING:
                return german
                        ? "Ein unvollständiges sRPE-Protokoll sieht aus wie Entlastung; fehlende Tage sind keine ruhigen Tage."
                        : "an incomplete sRPE log looks like deload; missing days are not quiet days.";
            case COACHING:
                return german
                        ? "Fehlende Signale lesen als null; der oberste Schritt kann der am besten protokollierte sein, nicht der wichtigste."
                        : "absent signals read as zero; the top step may be the best-logged one, not the most important.";
            default:
                return german
                        ? "dieselbe Evidenz trägt eine andere Geschichte, bis die nächste Prüfung sie trennt."
                        : "the same evidence supports another story until the next check separates them.";
        }
    }

    /**
     * Build the synthesis section from the five engine sections.
     * Null/empty input refuses honestly instead of synthesising air.
     */
    static EngineSurfaceModel.Section triage(
            List<EngineSurfaceModel.Section> engines) {
        if (engines == null || engines.isEmpty()) {
            EngineSurfaceModel.Section s = new EngineSurfaceModel.Section(
                    EngineInsight.Engine.SYNTHESIS, "Synthesis — read first",
                    "Synthese — zuerst lesen", "analysehome",
                    "Open Analyse", "Analyse öffnen",
                    EngineInsight.refused(EngineInsight.Engine.SYNTHESIS,
                            "synthesis",
                            "No engine reads to synthesise yet.",
                            "Noch keine Engine-Lesarten zu synthetisieren.",
                            "five engine envelopes on this device (none computed).",
                            "fünf Engine-Hüllen auf diesem Gerät (keine berechnet).",
                            "open an engine card below, then read the synthesis again.",
                            "eine Engine-Karte unten öffnen, dann die Synthese erneut lesen."));
            s.add("Nothing readable yet: the five engine cards below name "
                            + "the data each read needs.",
                    "Noch nichts lesbar: Die fünf Engine-Karten unten nennen "
                            + "die Daten, die jede Lesart braucht.");
            return s;
        }
        int readable = 0;
        EngineSurfaceModel.Section firstReadable = null;
        EngineSurfaceModel.Section firstWithheld = null;
        for (EngineSurfaceModel.Section s : engines) {
            if (s.insight.refused) {
                if (firstWithheld == null) firstWithheld = s;
            } else {
                readable++;
                if (firstReadable == null) firstReadable = s;
            }
        }
        int withheld = engines.size() - readable;
        String headlineEn = readable + " of " + engines.size()
                + " engine reads are readable, " + withheld + " withheld.";
        String headlineDe = readable + " von " + engines.size()
                + " Engine-Lesarten sind lesbar, " + withheld + " zurückgehalten.";
        EngineSurfaceModel.Section route = firstWithheld != null
                ? firstWithheld : engines.get(engines.size() - 1);
        EngineSurfaceModel.Section out = new EngineSurfaceModel.Section(
                EngineInsight.Engine.SYNTHESIS, "Synthesis — read first",
                "Synthese — zuerst lesen", route.route,
                route.routeEn, route.routeDe,
                EngineInsight.of(EngineInsight.Engine.SYNTHESIS, "synthesis",
                        headlineEn, headlineDe,
                        "order is triage (readable before withheld, fixed "
                                + "engine order), not an importance score; "
                                + "no ranking of findings is claimed.",
                        "Reihenfolge ist Triage (lesbar vor zurückgehalten, "
                                + "feste Engine-Reihenfolge), kein "
                                + "Wichtigkeits-Score; keine Rangfolge der "
                                + "Befunde wird behauptet.",
                        "computed from the five engine envelopes below; "
                                + "no new data and no new model.",
                        "berechnet aus den fünf Engine-Hüllen unten; "
                                + "keine neuen Daten und kein neues Modell.",
                        firstWithheld != null
                                ? "unlock the first withheld read, then re-read the synthesis."
                                : "argue each rival line below before acting on any read.",
                        firstWithheld != null
                                ? "die erste zurückgehaltene Lesart freischalten, dann die Synthese erneut lesen."
                                : "jede Rivalen-Zeile unten durchargumentieren, bevor eine Lesart wirkt."));
        if (firstReadable != null) {
            out.add(headlineEn + " Read first: " + firstReadable.titleEn
                            + " — " + firstReadable.insight.headlineEn,
                    headlineDe + " Zuerst lesen: " + firstReadable.titleDe
                            + " — " + firstReadable.insight.headlineDe);
        } else {
            out.add(headlineEn + " Nothing to coach from yet; unlock in "
                            + "the order below.",
                    headlineDe + " Noch nichts, woraus sich coachen ließe; "
                            + "in der Reihenfolge unten freischalten.");
        }
        for (EngineSurfaceModel.Section s : engines) {
            if (s.insight.refused) {
                out.add(s.titleEn + ": withheld — " + s.insight.headlineEn
                                + " Unlock: " + s.routeEn + ".",
                        s.titleDe + ": zurückgehalten — " + s.insight.headlineDe
                                + " Freischalten: " + s.routeDe + ".");
            } else {
                out.add(s.titleEn + ": readable — " + s.insight.headlineEn
                                + " Rival: " + rival(s.engine, false),
                        s.titleDe + ": lesbar — " + s.insight.headlineDe
                                + " Rivale: " + rival(s.engine, true));
            }
        }
        if (firstWithheld != null) {
            out.add("Next action: " + firstWithheld.routeEn + " — it unlocks "
                            + "the " + firstWithheld.titleEn + " read; the "
                            + "other withheld reads keep their own routes below.",
                    "Nächste Aktion: " + firstWithheld.routeDe + " — das "
                            + "schaltet die " + firstWithheld.titleDe
                            + "-Lesart frei; die anderen zurückgehaltenen "
                            + "Lesarten behalten ihre eigenen Routen unten.");
        } else {
            out.add("Next action: all five reads are readable — argue the "
                            + "rival lines above, save the surviving read, "
                            + "and set its review point.",
                    "Nächste Aktion: Alle fünf Lesarten sind lesbar — die "
                            + "Rivalen-Zeilen oben durchargumentieren, die "
                            + "überlebende Lesart speichern und ihren "
                            + "Review-Punkt setzen.");
        }
        return out;
    }
}
