package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The data-depth ladder for S16 (Lane 6 — Data Depth, P3-5, 11 Dec 2026): six
 * rungs from counting by hand to benchmarking with stated limits.
 *
 * <p>Each rung names its question, what the learner needs, how it is computed
 * and — the point of the ladder — what it cannot say. Provenance is labelled
 * on every rung: provider numbers are StatsBomb's (xG, counts), Trequo-computed
 * figures are derived from the stored stream by {@link StatsBombAnalysis} with
 * the definition in the code, so a reader can check them. A rung that needs a
 * full event stream says so ({@link Rung#requiresFullStream}); on a trimmed
 * sample its numbers are the sample's, never the match total.
 *
 * <p>This class is data only: no colours, no Views. A screen renders a rung as
 * an editorial data table (MOCKUP-SPEC screen 11: thin purple rules, gold best
 * values, tabular numerals) through {@link TrequoTokens} / {@link TrequoTheme},
 * and honours {@link TrequoTheme#reduceMotion}. New interactive elements on
 * that screen need contentDescription / focus handling there — this class adds
 * none. The rung titles live in strings.xml (ladder_rung_1_title …) for the UI;
 * the English titles here are the data's own labels, matching the existing
 * pattern of plain-language readings in {@link StatsBombAnalysis}.
 */
final class DataDepthLadder {

    /** The ladder is exactly six rungs. */
    static final int RUNGS = 6;

    /** One rung of the ladder. */
    static final class Rung {
        /** 1-based rung number. */
        final int number;
        /** Stable id: counts, xg, press-tilt, networks, xt, benchmark. */
        final String id;
        /** Short title. */
        final String title;
        /** The question the rung answers. */
        final String question;
        /** What the learner needs to work the rung. */
        final String needs;
        /** How it is computed, naming the method that computes it. */
        final String method;
        /** "provider" or "Trequo-computed" — whose number it is. */
        final String provenance;
        /** What the rung cannot say. */
        final String limits;
        /** True when the rung needs a full event stream to mean the match. */
        final boolean requiresFullStream;

        Rung(int number, String id, String title, String question, String needs,
             String method, String provenance, String limits, boolean requiresFullStream) {
            this.number = number;
            this.id = id == null ? "" : id;
            this.title = title == null ? "" : title;
            this.question = question == null ? "" : question;
            this.needs = needs == null ? "" : needs;
            this.method = method == null ? "" : method;
            this.provenance = provenance == null ? "" : provenance;
            this.limits = limits == null ? "" : limits;
            this.requiresFullStream = requiresFullStream;
        }
    }

    private DataDepthLadder() {
    }

    /** All six rungs, in order. Never null. */
    static List<Rung> all() {
        List<Rung> rungs = new ArrayList<>();
        rungs.add(new Rung(1, "counts",
                "Hand-logged counts vs StatsBomb",
                "Did I see what the data saw?",
                "Your hand log of one half (shots, passes, recoveries) and the provider "
                        + "counts for the same half.",
                "StatsBombAnalysis.providerCounts: shots, passes, completed passes, "
                        + "shot-goals and total provider xG, summed from the stored stream.",
                "provider",
                "Counts say how often, never how well. A hand log and the provider count "
                        + "different things when their definitions differ — agree the "
                        + "definition before comparing.",
                true));
        rungs.add(new Rung(2, "xg",
                "xG as quantity",
                "How much did each team create?",
                "The provider xG of every shot in the match.",
                "StatsBombAnalysis.teamXg and xgContext: total provider xG per team, "
                        + "and each shot's context (distance, angle, body part, what came "
                        + "before).",
                "provider",
                "xG is a chance's value, not a verdict: a team can win the xG and lose "
                        + "the match, and a single match of xG says nothing about the next "
                        + "one. Never read a scoreline off it.",
                false));
        rungs.add(new Rung(3, "press-tilt",
                "PPDA + field tilt",
                "Who pressed, and where did the game live?",
                "The full event stream, with locations.",
                "StatsBombAnalysis.ppda (opponent passes in the final 60% per defensive "
                        + "action there; lower presses harder) and fieldTilt (a team's share "
                        + "of all final-third passes).",
                "Trequo-computed",
                "PPDA reads only from 5 defensive actions in the final 60%; tilt needs a "
                        + "final-third pass from either team. Both are one-match numbers — "
                        + "a press that works once is not a pressing team.",
                true));
        rungs.add(new Rung(4, "networks",
                "Pass networks",
                "Who does the ball go through?",
                "The full event stream, with pass origins and receipts.",
                "StatsBombAnalysis.passNetwork: nodes at each player's average pass "
                        + "origin, edges for completed passes followed by a receipt.",
                "Trequo-computed",
                "Edges count only passes followed by a receipt, so the network is a "
                        + "lower bound — never the full network. A hub in one match is a "
                        + "role in that match, not a role in the team.",
                true));
        rungs.add(new Rung(5, "xt",
                "Expected threat",
                "Which actions moved the team toward goal?",
                "The full event stream; the xT model.",
                "Expected threat (xT): the value of moving the ball from one "
                        + "zone to a more dangerous one.",
                "Trequo-computed",
                "xT values the move, not the decision: a pass into a dangerous zone "
                        + "that loses the ball still scores. One match of xT ranks actions, "
                        + "not players.",
                true));
        rungs.add(new Rung(6, "benchmark",
                "Benchmarking + limits",
                "Good for whom, against what — and what can't the data say?",
                "One team's numbers and a benchmark set to hold them against.",
                "Compare the team's numbers against the canonical 12 as the benchmark "
                        + "set (CanonicalLibrary), and state the sample size on every table.",
                "provider + Trequo-computed",
                "A benchmark of 12 matches is a shelf, not a league: it says what good "
                        + "looked like in those games, nothing about a league average. "
                        + "Every table states its n; a number without one is not shown.",
                false));
        return Collections.unmodifiableList(rungs);
    }

    /** The rung with this 1-based number, or null when there is none. */
    static Rung rung(int number) {
        for (Rung r : all()) {
            if (r.number == number) return r;
        }
        return null;
    }

    /** The next rung after this one, or null on the last rung. */
    static Rung next(Rung rung) {
        if (rung == null) return null;
        return rung(rung.number + 1);
    }

    /** The rung a learner works after rung {@code number}, or null. */
    static Rung nextRung(int number) {
        return rung(number + 1);
    }

    /**
     * The caption a data table on this rung carries: what the table suggests and
     * what it does not, with the sample size and the source stated — the
     * "what this suggests — and what it doesn't" line every graphic carries.
     * {@code matchLabel} is e.g. "France v Croatia"; {@code sampleSize} is the
     * number of events (or matches) the table rests on.
     */
    static String tableCaption(Rung rung, String matchLabel, int sampleSize) {
        return tableCaption(rung, matchLabel, sampleSize, false);
    }

    /**
     * German caption: same title/limits content, same n and source — the
     * limits line is the uncertainty statement, so it is translated in full,
     * never dropped or shortened in DE. Unknown rung ids fall back to the
     * rung's own (English) title/limits rather than inventing copy.
     */
    static String tableCaption(Rung rung, String matchLabel, int sampleSize,
                               boolean german) {
        if (rung == null) return "";
        if (!german) {
            String match = matchLabel == null || matchLabel.isEmpty()
                    ? "this match" : matchLabel;
            return rung.title + " · " + match + " · n=" + Math.max(0, sampleSize)
                    + " · " + rung.limits + " Source: StatsBomb Open Data.";
        }
        String match = matchLabel == null || matchLabel.isEmpty()
                ? "dieses Spiel" : matchLabel;
        return titleDe(rung) + " · " + match + " · n=" + Math.max(0, sampleSize)
                + " · " + limitsDe(rung) + " Quelle: StatsBomb Open Data.";
    }

    private static String titleDe(Rung rung) {
        switch (rung.id) {
            case "counts": return "Handgezählte Werte vs. StatsBomb";
            case "xg": return "xG als Menge";
            case "press-tilt": return "PPDA + Feldneigung";
            case "networks": return "Passnetzwerke";
            case "xt": return "Expected Threat (erwartete Gefahr)";
            case "benchmark": return "Benchmarking + Grenzen";
            default: return rung.title;
        }
    }

    private static String limitsDe(Rung rung) {
        switch (rung.id) {
            case "counts":
                return "Zählwerte sagen, wie oft, nie wie gut. Eine Handzählung "
                        + "und der Provider zählen Verschiedenes, wenn ihre "
                        + "Definitionen abweichen — erst die Definition "
                        + "abgleichen, dann vergleichen.";
            case "xg":
                return "xG ist der Wert einer Chance, kein Urteil: Ein Team "
                        + "kann das xG gewinnen und das Spiel verlieren, und "
                        + "ein einzelnes Spiel xG sagt nichts über das nächste. "
                        + "Nie ein Ergebnis daraus ablesen.";
            case "press-tilt":
                return "PPDA liest sich erst ab 5 Defensivaktionen in den "
                        + "letzten 60 %; die Feldneigung braucht einen Pass im "
                        + "letzten Drittel von einem der beiden Teams. Beides "
                        + "sind Werte eines Spiels — ein Pressing, das einmal "
                        + "funktioniert, macht noch kein Pressing-Team.";
            case "networks":
                return "Kanten zählen nur Pässe, auf die eine Ballannahme "
                        + "folgt, also ist das Netzwerk eine Untergrenze — nie "
                        + "das vollständige Netzwerk. Ein Knotenpunkt in einem "
                        + "Spiel ist eine Rolle in diesem Spiel, nicht eine "
                        + "Rolle im Team.";
            case "xt":
                return "xT bewertet den Zug, nicht die Entscheidung: Ein Pass "
                        + "in eine gefährliche Zone, der den Ball verliert, "
                        + "zählt trotzdem. Ein Spiel xT reiht Aktionen, nicht "
                        + "Spieler.";
            case "benchmark":
                return "Ein Benchmark aus 12 Spielen ist ein Regal, keine "
                        + "Liga: Er sagt, wie gut in diesen Spielen aussah, "
                        + "nichts über einen Ligadurchschnitt. Jede Tabelle "
                        + "nennt ihr n; eine Zahl ohne n wird nicht gezeigt.";
            default: return rung.limits;
        }
    }
}
