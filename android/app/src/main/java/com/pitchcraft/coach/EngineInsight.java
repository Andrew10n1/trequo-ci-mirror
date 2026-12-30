package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;

/**
 * Unified insight envelope for the five engines (Phase 5 elite,
 * 23 Dec 2026): match / player / predictive / training / coaching.
 *
 * <p>Each engine already refuses thin data in its own words, but the
 * surfaces could still render a headline whose uncertainty or
 * provenance line was dropped. This envelope makes that impossible by
 * construction: an insight without a stated uncertainty AND provenance
 * (both languages) is converted to a refusal, and {@link #audit}
 * lists any insight in a batch that would render incomplete. Guided
 * and unguided surfaces consume the same envelope, so the honesty
 * layer cannot drift between them. Pure Java.
 */
final class EngineInsight {

    // SYNTHESIS is not a sixth engine: it is the triage envelope over
    // the five (EngineSynthesis), labelled as such wherever it renders.
    enum Engine { MATCH, PLAYER, PREDICTIVE, TRAINING, COACHING, SYNTHESIS }

    final Engine engine;
    final String id;
    final String headlineEn;
    final String headlineDe;
    final String uncertaintyEn;
    final String uncertaintyDe;
    final String provenanceEn;
    final String provenanceDe;
    final String nextCheckEn;
    final String nextCheckDe;
    final boolean refused;

    private EngineInsight(Engine engine, String id, String headlineEn,
            String headlineDe, String uncertaintyEn, String uncertaintyDe,
            String provenanceEn, String provenanceDe, String nextCheckEn,
            String nextCheckDe, boolean refused) {
        this.engine = engine;
        this.id = id == null ? "" : id;
        this.headlineEn = clean(headlineEn);
        this.headlineDe = clean(headlineDe);
        this.uncertaintyEn = clean(uncertaintyEn);
        this.uncertaintyDe = clean(uncertaintyDe);
        this.provenanceEn = clean(provenanceEn);
        this.provenanceDe = clean(provenanceDe);
        this.nextCheckEn = clean(nextCheckEn);
        this.nextCheckDe = clean(nextCheckDe);
        this.refused = refused;
    }

    private static String clean(String s) {
        return s == null ? "" : s.trim();
    }

    /**
     * Build an insight. Missing uncertainty or provenance in either
     * language downgrades it to a refusal naming what is missing —
     * an insight that cannot state its limits does not render as one.
     */
    static EngineInsight of(Engine engine, String id, String headlineEn,
            String headlineDe, String uncertaintyEn, String uncertaintyDe,
            String provenanceEn, String provenanceDe, String nextCheckEn,
            String nextCheckDe) {
        List<String> missing = new ArrayList<>();
        if (engine == null) missing.add("engine");
        if (clean(id).isEmpty()) missing.add("id");
        if (clean(headlineEn).isEmpty() || clean(headlineDe).isEmpty()) {
            missing.add("headline");
        }
        if (clean(uncertaintyEn).isEmpty() || clean(uncertaintyDe).isEmpty()) {
            missing.add("uncertainty");
        }
        if (clean(provenanceEn).isEmpty() || clean(provenanceDe).isEmpty()) {
            missing.add("provenance");
        }
        if (clean(nextCheckEn).isEmpty() || clean(nextCheckDe).isEmpty()) {
            missing.add("next check");
        }
        if (!missing.isEmpty()) {
            String joined = String.join(", ", missing);
            return new EngineInsight(engine, id,
                    "Insight refused: missing " + joined + ".",
                    "Einsicht abgelehnt: fehlt " + joined + ".",
                    "reliability insufficient until " + joined + " is stated.",
                    "Zuverlässigkeit unzureichend, bis " + joined + " genannt ist.",
                    "provenance not stated with this insight.",
                    "Herkunft zu dieser Einsicht nicht genannt.",
                    "state the missing part, then render the insight.",
                    "den fehlenden Teil nennen, dann die Einsicht zeigen.",
                    true);
        }
        return new EngineInsight(engine, id, headlineEn, headlineDe,
                uncertaintyEn, uncertaintyDe, provenanceEn, provenanceDe,
                nextCheckEn, nextCheckDe, false);
    }

    /** Explicit refusal with counts/reason from the engine itself. */
    static EngineInsight refused(Engine engine, String id, String reasonEn,
            String reasonDe, String provenanceEn, String provenanceDe) {
        return refused(engine, id, reasonEn, reasonDe, provenanceEn,
                provenanceDe,
                "add the data the refusal names, then read again.",
                "die in der Ablehnung genannten Daten ergänzen, dann erneut lesen.");
    }

    /**
     * Refusal with the engine's own next check: a withheld read must
     * name the exact route that unlocks it, not a generic shrug.
     */
    static EngineInsight refused(Engine engine, String id, String reasonEn,
            String reasonDe, String provenanceEn, String provenanceDe,
            String nextCheckEn, String nextCheckDe) {
        return new EngineInsight(engine, id,
                clean(reasonEn).isEmpty() ? "Refused." : reasonEn,
                clean(reasonDe).isEmpty() ? "Abgelehnt." : reasonDe,
                "reliability insufficient; no reading is claimed.",
                "Zuverlässigkeit unzureichend; keine Lesart wird behauptet.",
                clean(provenanceEn).isEmpty()
                        ? "provenance not stated." : provenanceEn,
                clean(provenanceDe).isEmpty()
                        ? "Herkunft nicht genannt." : provenanceDe,
                clean(nextCheckEn).isEmpty()
                        ? "add the data the refusal names, then read again."
                        : nextCheckEn,
                clean(nextCheckDe).isEmpty()
                        ? "die in der Ablehnung genannten Daten ergänzen, dann erneut lesen."
                        : nextCheckDe,
                true);
    }

    /** Full rendered lines; refused insights render as refusals. */
    String[] lines(boolean german) {
        if (german) {
            return new String[]{
                    headlineDe,
                    "Unsicherheit: " + uncertaintyDe,
                    "Herkunft: " + provenanceDe,
                    "Nächste Prüfung: " + nextCheckDe};
        }
        return new String[]{
                headlineEn,
                "Uncertainty: " + uncertaintyEn,
                "Provenance: " + provenanceEn,
                "Next check: " + nextCheckEn};
    }

    String text(boolean german) {
        return String.join("\n", lines(german));
    }

    /**
     * Completeness audit over a batch: ids of insights that are neither
     * complete nor honest refusals. By construction this is empty;
     * the audit exists so a future engine cannot bypass the envelope
     * silently — tests pin it.
     */
    static List<String> audit(List<EngineInsight> insights) {
        List<String> bad = new ArrayList<>();
        if (insights == null) return bad;
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (EngineInsight in : insights) {
            if (in == null) {
                bad.add("(null)");
                continue;
            }
            // Identity is part of completeness: an insight with no
            // engine/id, or a duplicated id in one batch, cannot be
            // traced back to its source and must not audit clean.
            if (in.engine == null || in.id.isEmpty()
                    || !seen.add(in.id)) {
                bad.add(in.id.isEmpty() ? "(no id)" : in.id);
                continue;
            }
            boolean complete = !in.headlineEn.isEmpty()
                    && !in.headlineDe.isEmpty()
                    && !in.uncertaintyEn.isEmpty()
                    && !in.uncertaintyDe.isEmpty()
                    && !in.provenanceEn.isEmpty()
                    && !in.provenanceDe.isEmpty()
                    && !in.nextCheckEn.isEmpty()
                    && !in.nextCheckDe.isEmpty();
            if (!complete) bad.add(in.id.isEmpty() ? "(no id)" : in.id);
        }
        return bad;
    }

    /** Coaching recommendation -> envelope (weights ASSUMED, stated). */
    static EngineInsight fromRecommendation(CoachingEngine.Recommendation r) {
        if (r == null) {
            return refused(Engine.COACHING, "next-step",
                    "No coaching recommendation computed.",
                    "Keine Coaching-Empfehlung berechnet.",
                    "CoachingEngine over stored signals.",
                    "CoachingEngine über gespeicherte Signale.");
        }
        return of(Engine.COACHING, "next-step:" + r.route,
                r.line(false), r.line(true),
                "ranking weights are ASSUMED (priority " + r.priority
                        + "); signals are counts of stored evidence, absent "
                        + "signals read as zero, never guessed.",
                "Ranggewichte sind ANGENOMMEN (Priorität " + r.priority
                        + "); Signale sind Zählungen gespeicherter Belege, "
                        + "fehlende Signale lesen als null, nie geraten.",
                "CoachingEngine over match-week, retention, game-model and "
                        + "load signals stored on this device.",
                "CoachingEngine über Spielwochen-, Retention-, Spielmodell- "
                        + "und Belastungssignale auf diesem Gerät.",
                "open the route this step names and check the evidence there.",
                "die genannte Route öffnen und die Belege dort prüfen.");
    }

    /** Predictive load read -> envelope (heuristic, never medical). */
    static EngineInsight fromLoadRead(PredictiveEngine.LoadRead load) {
        if (load == null
                || load.flag == PredictiveEngine.LoadFlag.INSUFFICIENT_DATA) {
            return refused(Engine.PREDICTIVE, "load",
                    load == null ? "No load read computed." : load.line(false),
                    load == null ? "Keine Belastungs-Lesart berechnet."
                            : load.line(true),
                    "PredictiveEngine EWMA over logged sRPE.",
                    "PredictiveEngine-EWMA über protokolliertes sRPE.");
        }
        return of(Engine.PREDICTIVE, "load",
                load.line(false), load.line(true),
                "ASSUMED heuristic thresholds; ACWR evidence contested; "
                        + "not a medical judgement and no injury probability "
                        + "is claimed.",
                "ANGENOMMENE Heuristik-Schwellen; ACWR-Evidenz umstritten; "
                        + "kein medizinisches Urteil und keine "
                        + "Verletzungswahrscheinlichkeit wird behauptet.",
                "PredictiveEngine EWMA over logged sRPE (minutes x RPE) "
                        + "from the match-week log on this device.",
                "PredictiveEngine-EWMA über protokolliertes sRPE (Minuten x "
                        + "RPE) aus dem Spielwochen-Protokoll auf diesem Gerät.",
                "talk to the player and check soreness/sleep before adding load.",
                "mit dem Spieler sprechen und Muskelkater/Schlaf prüfen, "
                        + "bevor Belastung dazukommt.");
    }
}
