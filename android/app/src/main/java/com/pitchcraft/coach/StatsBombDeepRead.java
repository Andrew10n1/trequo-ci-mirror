package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;

/**
 * Deep-model surface split out of {@link StatsBombAnalysis} (22 Dec 2026,
 * god-file ceiling): the six-part metric explanations and guide/hub
 * metric cards, the VAEP headline reading, the Lane C deep-model reading
 * (xPass-style completion, GK, set pieces, sequences, Elo, per-90,
 * similarity — each refusal-gated with counts) and the JSON export
 * bundle. {@code StatsBombAnalysis} keeps one-line delegators with the
 * original signatures, so callers and tests are unchanged. Pure Java.
 */
final class StatsBombDeepRead {

    private StatsBombDeepRead() {
    }

    // ---- Metric explainer wiring (Lane C, 22 Dec 2026) ----
    // Full six-part guided reads (means / does-not-prove / sample &
    // uncertainty / next check / check-yourself / provenance) for the hub
    // metrics that previously had a value with no interpretation (PPDA)
    // or bare counts with no denominator (progression), plus the xA read
    // in the same shape. Source is stated by the caller; these events are
    // event data, never tracking, and the explainer labels them so.


    static MetricExplainer.Explanation countsExplanation(List<StatsBombStore.Event> events,
                                                         String team, String sourceLabel) {
        int n = events == null ? 0 : events.size();
        return new MetricExplainer.Explanation("counts",
                "Raw event counts for " + team + " from " + n + " stored events: volume, not quality.",
                "Rohe Ereigniszahlen fuer " + team + " aus " + n + " gespeicherten Ereignissen: Volumen, nicht Qualitaet.",
                "Counts alone do not prove dominance or chance quality.",
                "Zahlen allein beweisen keine Dominanz oder Chancenqualitaet.",
                "One match sample; provider definitions decide what is counted.",
                "Stichprobe ein Spiel; Anbieterdefinitionen entscheiden, was gezaehlt wird.",
                "Compare with xG and field tilt before judging.",
                "Vor einem Urteil mit xG und Field Tilt vergleichen.",
                "Which count would change your read if it doubled?",
                "Welche Zahl wuerde deine Einschaetzung aendern, wenn sie sich verdoppelte?",
                "Source: " + sourceLabel + " (event data, not tracking).",
                "Quelle: " + sourceLabel + " (Ereignisdaten, kein Tracking).");
    }

    static MetricExplainer.Explanation networkExplanation(List<StatsBombStore.Event> events,
                                                          String team, String sourceLabel) {
        StatsBombAnalysis.PassNetwork net = StatsBombAnalysis.passNetwork(events, team);
        return new MetricExplainer.Explanation("network",
                "Pass network for " + team + ": " + net.nodes.size() + " players, "
                        + net.edges.size() + " traced links (lower bound).",
                "Passnetz fuer " + team + ": " + net.nodes.size() + " Spieler, "
                        + net.edges.size() + " nachgezeichnete Verbindungen (Untergrenze).",
                "Centrality does not prove a player caused the structure; missing links are unrecorded, not absent.",
                "Zentralitaet beweist nicht, dass ein Spieler die Struktur verursachte; fehlende Verbindungen sind nicht erfasst, nicht abwesend.",
                "One match, completed recorded passes only.",
                "Ein Spiel, nur erfasste angekommene Paesse.",
                "Check the hub player's touches under pressure on video.",
                "Die Kontakte des zentralen Spielers unter Druck im Video pruefen.",
                "Who disappears from the network in the final third?",
                "Wer verschwindet im letzten Drittel aus dem Netz?",
                "Source: " + sourceLabel + " (event data, not tracking).",
                "Quelle: " + sourceLabel + " (Ereignisdaten, kein Tracking).");
    }

    /** Full guided xA/xAG explanation for this event list. */
    static MetricExplainer.Explanation xaExplanation(List<StatsBombStore.Event> events,
                                                     String sourceLabel) {
        return MetricExplainer.xa(ExpectedAssists.compute(xaInputs(events)),
                sourceLabel, MetricExplainer.DataKind.EVENT);
    }

    /** Full guided PPDA explanation for one team in this event list. */
    static MetricExplainer.Explanation ppdaExplanation(List<StatsBombStore.Event> events,
                                                       String team, String sourceLabel) {
        StatsBombAnalysis.Ppda p = StatsBombAnalysis.ppda(events, team);
        return MetricExplainer.ppda(team, p.opponentPasses, p.defensiveActions,
                sourceLabel, MetricExplainer.DataKind.EVENT);
    }

    /**
     * Full guided progression explanation for one team: progressive passes
     * over located passes (passes with no recorded end counted separately)
     * and progressive carries over located carries, never merged.
     */
    static MetricExplainer.Explanation progressionExplanation(
            List<StatsBombStore.Event> events, String team, String sourceLabel) {
        List<StatsBombStore.MapPoint> passes = StatsBombStore.passMap(events, team);
        int progressivePasses = 0;
        int missingEnd = 0;
        for (StatsBombStore.MapPoint p : passes) {
            if (p.progressive) progressivePasses++;
            if (p.endX == null) missingEnd++;
        }
        List<StatsBombAnalysis.CarryStat> teamCarries = StatsBombAnalysis.carries(events, team);
        int progressiveCarries = 0;
        for (StatsBombAnalysis.CarryStat c : teamCarries) {
            if (c.progressive) progressiveCarries++;
        }
        return MetricExplainer.progression(team, progressivePasses, passes.size(),
                missingEnd, progressiveCarries, teamCarries.size(),
                sourceLabel, MetricExplainer.DataKind.EVENT);
    }

    /** Full guided xG explanation for one team (provider xG only). */
    static MetricExplainer.Explanation xgExplanation(List<StatsBombStore.Event> events,
                                                     String team, String sourceLabel) {
        List<Double> shotXg = new ArrayList<>();
        int goals = 0;
        int missing = 0;
        if (events != null) {
            for (StatsBombStore.Event e : events) {
                if (e == null || !"Shot".equals(e.type)
                        || team == null || !team.equals(e.team)) continue;
                // A recorded 0.00 is provider xG (missing is null, see
                // StatsBombStore); NaN/infinite/out-of-[0,1] values are
                // not usable probabilities and are counted outside the
                // total, never clamped into it.
                if (e.xg != null && Double.isFinite(e.xg.doubleValue())
                        && e.xg.doubleValue() >= 0 && e.xg.doubleValue() <= 1) {
                    shotXg.add(e.xg);
                } else missing++;
                if (StatsBombStore.isGoal(e)) goals++;
            }
        }
        return MetricExplainer.xg(team, shotXg, goals, missing,
                sourceLabel, MetricExplainer.DataKind.EVENT);
    }

    /** Full guided field-tilt explanation for one team. */
    static MetricExplainer.Explanation fieldTiltExplanation(
            List<StatsBombStore.Event> events, String team, String sourceLabel) {
        StatsBombAnalysis.FieldTilt tilt = StatsBombAnalysis.fieldTilt(events, team);
        return MetricExplainer.fieldTilt(team, tilt.teamFinalThirdPasses,
                tilt.opponentFinalThirdPasses, sourceLabel,
                MetricExplainer.DataKind.EVENT);
    }

    /** Full guided xT explanation; an unfitted grid refuses with counts. */
    static MetricExplainer.Explanation xtExplanation(List<StatsBombStore.Event> events,
                                                     String team, String sourceLabel) {
        ExpectedThreat.Fit fit = ExpectedThreat.fit(events);
        int actions = fit.available
                ? ExpectedThreat.playerXt(fit, events, team).stream()
                        .mapToInt(p -> p.actions).sum()
                : 0;
        double total = fit.available ? ExpectedThreat.teamXt(fit, events, team) : 0;
        return MetricExplainer.xt(team, total, actions, fit.available,
                fit.fitActions, fit.fitShots, fit.fitMatches,
                fit.unavailableReason, sourceLabel, MetricExplainer.DataKind.EVENT);
    }

    /** Full guided xT explanation under an existing fit (Lane 5). */
    static MetricExplainer.Explanation xtExplanation(ExpectedThreat.Fit fit,
            List<StatsBombStore.Event> events, String team, String sourceLabel) {
        if (fit == null) {
            return MetricExplainer.xt(team, 0.0, 0, false, 0, 0, 0,
                    "no xT grid was fitted", sourceLabel,
                    MetricExplainer.DataKind.EVENT);
        }
        int actions = fit.available
                ? ExpectedThreat.playerXt(fit, events, team).stream()
                        .mapToInt(pl -> pl.actions).sum()
                : 0;
        double total = fit.available ? ExpectedThreat.teamXt(fit, events, team) : 0;
        return MetricExplainer.xt(team, total, actions, fit.available,
                fit.fitActions, fit.fitShots, fit.fitMatches,
                fit.unavailableReason, sourceLabel, MetricExplainer.DataKind.EVENT);
    }

    /** Full guided VAEP explanation with pool adoption rule (Lane 5). */
    static MetricExplainer.Explanation vaepExplanation(
            List<StatsBombStore.Event> events, String matchLabel,
            boolean truncated, List<StatsBombStore.Match> pool,
            String sourceLabel) {
        VaepFitting.Result fit = pool == null ? null : VaepFitting.fit(pool);
        String label = matchLabel == null || matchLabel.isEmpty()
                ? "Imported match" : matchLabel;
        VaepModel.Report r = fit != null && fit.adopted
                ? VaepModel.value(events, label, "imported events", !truncated,
                        fit.scoreCoef, fit.concedeCoef)
                : VaepModel.value(events, label, "imported events", !truncated);
        return MetricExplainer.vaep(r, sourceLabel, MetricExplainer.DataKind.EVENT);
    }

    /** Full guided VAEP explanation (FITTED WC 2018 coefficients labelled). */
    static MetricExplainer.Explanation vaepExplanation(List<StatsBombStore.Event> events,
                                                       String matchLabel,
                                                       boolean truncated,
                                                       String sourceLabel) {
        VaepModel.Report report = VaepModel.value(events,
                matchLabel == null || matchLabel.isEmpty() ? "Imported match" : matchLabel,
                sourceLabel == null || sourceLabel.isEmpty() ? "imported events" : sourceLabel,
                !truncated);
        return MetricExplainer.vaep(report, sourceLabel, MetricExplainer.DataKind.EVENT);
    }

    /**
     * The guide/hub metric cards for one team, in the order the coach's
     * question asks about them (highlighted first, nothing hidden), each
     * a full six-part {@link MetricExplainer.Explanation}. Percentile
     * stays on the benchmark screen, where its cohort is stated.
     */
    static List<MetricExplainer.Explanation> metricCards(
            List<StatsBombStore.Event> events, String team, String sourceLabel,
            String questionId) {
        List<MetricExplainer.Explanation> all = new ArrayList<>();
        all.add(xgExplanation(events, team, sourceLabel));
        all.add(xaExplanation(events, sourceLabel));
        all.add(ppdaExplanation(events, team, sourceLabel));
        all.add(progressionExplanation(events, team, sourceLabel));
        all.add(fieldTiltExplanation(events, team, sourceLabel));
        all.add(xtExplanation(events, team, sourceLabel));
        all.add(vaepExplanation(events, team, false, sourceLabel));
        // Phase 4 elite completeness: counts/network/sequences were shown
        // in DataDepthView/deep-models but absent from the guide cards.
        all.add(countsExplanation(events, team, sourceLabel));
        all.add(networkExplanation(events, team, sourceLabel));
        MatchModels.Sequences seq = MatchModels.sequences(events, team);
        all.add(MetricExplainer.sequences(team, seq.sequences,
                seq.reachedFinalThird, seq.reachedBox, seq.endedShot,
                sourceLabel, MetricExplainer.DataKind.EVENT));
        return AnalyseJourney.orderForQuestion(all, questionId,
                e -> e.metricId);
    }

    /** VAEP-style action-value headline plus its does-not-prove limit for an
     * imported match. Coefficients are the shipped WC-2018 fitted values
     * (label stays in the headline); a trimmed sample is valued as
     * non-contiguous/approximate. This is not the shipped XGBoost VAEP
     * for match 8658. */
    static String vaepReading(List<StatsBombStore.Event> events, String matchLabel,
                              boolean truncated) {
        return vaepReading(events, matchLabel, truncated, null);
    }

    static String vaepReading(List<StatsBombStore.Event> events, String matchLabel,
                              boolean truncated, boolean german) {
        return vaepReading(events, matchLabel, truncated, null, german);
    }

    /**
     * Pool-aware VAEP reading: coefficients come from VaepFitting
     * adoption on the imported pool when it earns it, else the shipped
     * WC-2018 fitted values —
     * the headline label follows the coefficients actually used, and
     * the fitting verdict (counts / holdout) is appended either way.
     */
    static String vaepReading(List<StatsBombStore.Event> events, String matchLabel,
                              boolean truncated,
                              List<StatsBombStore.Match> pool) {
        return vaepReading(events, matchLabel, truncated, pool, false);
    }

    /** German VAEP headline reading: same counts, gates and coefficients,
     *  DE headline/guided/fitting text (previously EN-only here even
     *  though VaepModel and VaepFitting both carry DE readings). */
    static String vaepReading(List<StatsBombStore.Event> events, String matchLabel,
                              boolean truncated,
                              List<StatsBombStore.Match> pool, boolean german) {
        VaepFitting.Result fit = pool == null ? null : VaepFitting.fit(pool);
        String label = matchLabel == null || matchLabel.isEmpty()
                ? (german ? "Importiertes Spiel" : "Imported match") : matchLabel;
        String source = german ? "importierte Ereignisse" : "imported events";
        VaepModel.Report r = fit != null && fit.adopted
                ? VaepModel.value(events, label, source, !truncated,
                        fit.scoreCoef, fit.concedeCoef)
                : VaepModel.value(events, label, source, !truncated);
        return (german ? r.headlineDe() : r.headlineEn()) + " "
                + (german ? r.guidedDe()[1] : r.guidedEn()[1])
                + (fit == null ? "" : " " + fit.reading(german));
    }

    /**
     * Lane C deep-model reading: xPass-style completion (ASSUMED or
     * FITTED, label follows coefficients), GK descriptive, set-piece
     * value, sequences, Elo-style strength, full per-90 ranking and
     * team similarity — each refusal-gated with counts, EN/DE.
     * Surface hook: DataDepthView (or successor) appends this beside
     * opponentAdjustedXgReading/per90LeaderReading.
     */
    static String deepModelsReading(List<StatsBombStore.Match> pool,
                                    StatsBombStore.Match match, String team,
                                    boolean german) {
        PassCompletionModel.Result xpass = PassCompletionModel.fit(pool);
        PlayerCohorts.Pool playerPool = PlayerCohorts.pool(pool);
        StringBuilder sb = new StringBuilder();
        sb.append(xpass.reading(german)).append("\n");
        sb.append(PassCompletionModel.line(xpass,
                match == null ? null : match.events, team, "")
                .reading(german)).append("\n");
        sb.append(MatchModels.goalkeeperPool(pool, team)
                .reading(german)).append("\n");
        sb.append(MatchModels.setPieceValue(pool, match, team)
                .reading(german)).append("\n");
        sb.append(MatchModels.sequences(
                match == null ? null : match.events, team)
                .reading(german)).append("\n");
        sb.append(MatchModels.elo(pool).reading(german)).append("\n");
        sb.append(PlayerCohorts.per90Ranking(playerPool,
                PlayerCohorts.PlayerMetric.XG_PER90,
                PlayerCohorts.MIN_RANKING_MINUTES, 5)
                .reading(german)).append("\n");
        sb.append(PlayerCohorts.similarTeams(pool, team, 3)
                .reading(german)).append("\n");
        sb.append(PlayerCompositeGrade.poolReading(playerPool, team, german))
                .append("\n");
        PlayerCohortReadiness.PoolReadiness readiness =
                PlayerCohortReadiness.validatePool(playerPool);
        sb.append(readiness.reading(german));
        if (!readiness.anyReady()) {
            sb.append("\n").append(PlayerCohortReadiness.demoCohortReading(german));
        }
        return sb.toString();
    }

    /** Lane C JSON export bundle (metrics+provenance+coefficients+coverage). */
    static String exportBundleJson(List<StatsBombStore.Match> pool,
                                   StatsBombStore.Match match, String team,
                                   String sourceLabel) {
        return AnalysisExportBundle.build(pool, match, team, sourceLabel);
    }

    /** Maps stored events to ExpectedAssists inputs, keeping the explicit
     * shot.key_pass_id linkage ("" when the file records none). */
    static List<ExpectedAssists.Input> xaInputs(List<StatsBombStore.Event> events) {
        List<ExpectedAssists.Input> out = new ArrayList<>();
        if (events == null) return out;
        for (StatsBombStore.Event e : events) {
            if (e == null) continue;
            out.add(new ExpectedAssists.Input(e.id, e.type, e.team, e.player,
                    e.xg, e.keyPassId, e.outcome));
        }
        return out;
    }

    /** xA/xAG headline plus its does-not-prove limit, or the honest refusal
     * with counts when the file cannot attribute chances (e.g. the trimmed
     * bundled sample, whose key passes were cut). Never suppressed. */
    static String xaReading(List<StatsBombStore.Event> events) {
        return xaReading(events, false);
    }

    /** German xA reading: same attribution counts and refusal, DE text
     *  (previously EN-only here though ExpectedAssists carries DE). */
    static String xaReading(List<StatsBombStore.Event> events, boolean german) {
        ExpectedAssists.Result r = ExpectedAssists.compute(xaInputs(events));
        return german
                ? r.headlineDe() + " " + r.guidedDe()[1] + " " + r.guidedDe()[2]
                : r.headlineEn() + " " + r.guidedEn()[1] + " " + r.guidedEn()[2];
    }
}
