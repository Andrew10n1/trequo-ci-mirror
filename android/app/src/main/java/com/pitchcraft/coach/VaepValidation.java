package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * VAEP/xT broader validation harness (Phase 5 elite, 23 Dec 2026).
 *
 * <p>Honest starting point: the shipped coefficients were fitted on
 * StatsBomb Open Data, 422 matches / 7 groups (pooled refit 23 Dec
 * 2026; docs/vaep-transfer-validation-2026-12-23.md, which also ran
 * the leave-one-group-out grouped holdout off-device). No raw corpus
 * ships in this repo — the bundled sample and action-values file are
 * the WC 2018 final — so no new cross-competition number can be
 * computed from repo data alone, and none is invented here.
 * Cross-provider (Wyscout) transfer ran offline 29 Dec 2026 through
 * this same harness (WC 2018 64 + Euro 2016 51 matches, 183,734
 * actions, plus all five big-5 leagues 2017/18, 1,826 matches /
 * 3,003,622 actions; docs/vaep-cross-provider-2026-12-29.md): every
 * group readable, worst head skill 0.107 (league) / 0.121
 * (tournaments), AUCs below StatsBomb transfer. Youth, women's and
 * other-provider transfer remain unvalidated.
 * What this class
 * adds is the grouped transfer check that runs the moment the owner's
 * imported pool contains more than one group (competition / season /
 * provider, stated by the caller, never inferred): leave-one-group-out
 * evaluation of the SHIPPED coefficients per group — log-loss, Brier,
 * ROC-AUC, ECE-10, mean prediction vs label rate, both heads — with
 * refusal floors per group. It evaluates transfer; it does not refit
 * and does not adopt coefficients (that stays {@link VaepFitting},
 * whose 6-match floor is a fitting minimum, not validation).
 *
 * <p>Groups are caller-labelled because provenance must be stated:
 * pooling two providers under one label would hide exactly the
 * transfer failure this check exists to catch. Pure Java.
 */
final class VaepValidation {

    /** A group needs at least this many matches to be read at all. */
    static final int MIN_GROUP_MATCHES = 2;
    static final int MIN_GROUP_ACTIONS = 2000;
    static final int MIN_GROUP_SCORE_LABELS = 10;
    /** Concede head needs its own floor: a group with score labels but
     *  no concede labels previously read as readable with AUC NaN. */
    static final int MIN_GROUP_CONCEDE_LABELS = 10;

    private VaepValidation() {}

    static final class Group {
        final String label;
        final List<List<VaepModel.Action>> matches;
        Group(String label, List<List<VaepModel.Action>> matches) {
            this.label = label == null || label.trim().isEmpty()
                    ? "unlabelled" : label.trim();
            this.matches = matches == null ? new ArrayList<>() : matches;
        }
    }

    /** One equal-count reliability bucket (decile by predicted p). */
    static final class ReliabilityBucket {
        final int count;
        final double meanPred, observedRate;
        ReliabilityBucket(int count, double meanPred, double observedRate) {
            this.count = count;
            this.meanPred = meanPred;
            this.observedRate = observedRate;
        }
        double calibrationGap() { return Math.abs(meanPred - observedRate); }
    }

    static final class HeadMetrics {
        int n;
        int positives;
        double logLoss = Double.NaN;
        /** Approx 95% interval, cluster-robust by match (actions in a
         *  match are not independent; a per-action interval would be
         *  falsely narrow). NaN under 2 matches. */
        double logLossLow = Double.NaN, logLossHigh = Double.NaN;
        /** Constant-label-rate log-loss on this group (in-sample rate,
         *  stated) and skill = 1 - logLoss/baseline; >0 is real signal. */
        double baselineLogLoss = Double.NaN;
        double skill = Double.NaN;
        double brier = Double.NaN;
        double auc = Double.NaN;
        /** Hanley-McNeil approx 95% interval for the AUC. */
        double aucLow = Double.NaN, aucHigh = Double.NaN;
        /** Fixed-width ECE-10 (kept for continuity; almost all VAEP
         *  p<0.1, so it flatters) and equal-count ECE-10 (honest). */
        double ece10 = Double.NaN;
        double eceEqualCount = Double.NaN;
        double meanPred = Double.NaN;
        double labelRate = Double.NaN;
        /** Equal-count decile buckets, low to high; diagram data. */
        final List<ReliabilityBucket> buckets = new ArrayList<>();
    }

    static final class GroupResult {
        String label = "";
        /** Unique non-empty matches actually evaluated. */
        int matches;
        /** Exact duplicate matches dropped (same content fingerprint
         *  already counted in this or an earlier group): duplicated
         *  evidence is not a second group and not more matches. */
        int duplicateMatchesDropped;
        int actions;
        boolean readable;
        String refusalEn = "";
        String refusalDe = "";
        final HeadMetrics score = new HeadMetrics();
        final HeadMetrics concede = new HeadMetrics();
    }

    static final class Report {
        final List<GroupResult> groups = new ArrayList<>();
        int readableGroups;
        /** True only when >=2 groups from outside the fitting base
         *  were readable — the minimum for any transfer claim. Caller
         *  states which label is inside the fitting base. */
        boolean transferReadable;
        /** Stronger than readable: >=2 transfer groups AND every
         *  readable transfer group beats its constant-rate baseline
         *  on both heads (skill > 0). Readable-but-weak is named. */
        boolean transferSupported;
        /** Worst (minimum) head skill across readable transfer groups. */
        double worstTransferSkill = Double.NaN;

        String reading(boolean german) {
            StringBuilder sb = new StringBuilder();
            sb.append(german
                    ? "VAEP-Transferprüfung (ausgelieferte Koeffizienten, "
                            + VaepModel.LABEL_DE + "; kein Refit, keine Übernahme): "
                    : "VAEP transfer check (shipped coefficients, "
                            + VaepModel.LABEL_EN + "; no refit, no adoption): ");
            if (groups.isEmpty()) {
                sb.append(german
                        ? "keine Gruppen geliefert. Die Anpassungsbasis sind "
                                + "422 Spiele / 7 Gruppen StatsBomb Open Data "
                                + "(gruppiert zurückgehalten geprüft, Beleg "
                                + "im Repo); ohne importierte Gruppen "
                                + "außerhalb dieser Basis — etwa ein anderer "
                                + "Anbieter — gibt es hier keine "
                                + "Transferaussage."
                        : "no groups supplied. The fitting base is 422 "
                                + "matches / 7 groups of StatsBomb open data "
                                + "(grouped holdout-checked, record in repo); "
                                + "without imported groups outside that base "
                                + "— e.g. another provider — there is no "
                                + "transfer claim here.");
                return sb.toString();
            }
            for (GroupResult g : groups) {
                if (sb.length() > 0 && sb.charAt(sb.length() - 1) != ' ') {
                    sb.append(' ');
                }
                if (!g.readable) {
                    sb.append(german ? g.refusalDe : g.refusalEn);
                } else {
                    // Both heads carry their intervals: previously only
                    // the score log-loss showed one, so the concede head
                    // and both AUCs read as exact. AUC intervals are the
                    // Hanley-McNeil approximation (per-action, not
                    // cluster-robust); skill/Brier/ECE have no interval
                    // here and are labelled as such, never implied exact.
                    sb.append(String.format(Locale.ROOT, german
                            ? "%s (n=%d Spiele, %d Aktionen): Tor-Kopf Log-Loss %.4f "
                                    + "[95%%-Intervall %.4f–%.4f, nach Spiel geclustert], "
                                    + "Skill %.3f vs konstante Rate, Brier %.4f, AUC %s, "
                                    + "ECE gleichbesetzt %.4f, mittlere Vorhersage %.4f vs "
                                    + "Rate %.4f; Gegentor-Kopf Log-Loss %.4f "
                                    + "[95%%-Intervall %.4f–%.4f, nach Spiel geclustert], "
                                    + "Skill %.3f, Brier %.4f, AUC %s, "
                                    + "ECE gleichbesetzt %.4f. Unsicherheit: "
                                    + "AUC-Intervalle sind die Hanley-McNeil-Näherung "
                                    + "pro Aktion, nicht nach Spiel geclustert; "
                                    + "Skill/Brier/ECE ohne Intervall in dieser Lesart."
                            : "%s (n=%d matches, %d actions): score head log-loss %.4f "
                                    + "[95%% interval %.4f-%.4f, clustered by match], "
                                    + "skill %.3f vs constant rate, Brier %.4f, AUC %s, "
                                    + "equal-count ECE %.4f, mean pred %.4f vs rate %.4f; "
                                    + "concede head log-loss %.4f "
                                    + "[95%% interval %.4f-%.4f, clustered by match], "
                                    + "skill %.3f, Brier %.4f, AUC %s, "
                                    + "equal-count ECE %.4f. Uncertainty: AUC intervals "
                                    + "are the Hanley-McNeil per-action approximation, "
                                    + "not clustered by match; skill/Brier/ECE carry "
                                    + "no interval in this reading.",
                            g.label, g.matches, g.actions,
                            g.score.logLoss, g.score.logLossLow, g.score.logLossHigh,
                            g.score.skill, g.score.brier, fmt(g.score, german),
                            g.score.eceEqualCount, g.score.meanPred, g.score.labelRate,
                            g.concede.logLoss, g.concede.logLossLow,
                            g.concede.logLossHigh, g.concede.skill, g.concede.brier,
                            fmt(g.concede, german), g.concede.eceEqualCount));
                }
            }
            for (GroupResult g : groups) {
                if (g.duplicateMatchesDropped > 0) {
                    sb.append(String.format(Locale.ROOT, german
                            ? " %s: %d doppelte Spiele verworfen (identischer "
                                    + "Inhalt bereits gezählt)."
                            : " %s: %d duplicate matches dropped (identical "
                                    + "content already counted).",
                            g.label, g.duplicateMatchesDropped));
                }
            }
            sb.append(german
                    ? " 6 gepoolte Spiele sind ein Anpassungsminimum, keine "
                            + "Validierung; Transfer gilt erst als lesbar mit "
                            + "mindestens zwei lesbaren Gruppen außerhalb der "
                            + "Anpassungsbasis."
                    : " 6 pooled matches is a fitting minimum, not validation; "
                            + "transfer is only readable with at least two "
                            + "readable groups outside the fitting base.");
            if (!transferReadable) {
                sb.append(german
                        ? " Aktuell: keine Transferaussage."
                        : " Currently: no transfer claim.");
            } else if (transferSupported) {
                sb.append(String.format(Locale.ROOT, german
                        ? " Transfer gestützt: jede lesbare Außengruppe schlägt "
                                + "die konstante Rate auf beiden Köpfen "
                                + "(schlechtester Skill %.3f)."
                        : " Transfer supported: every readable outside group "
                                + "beats the constant rate on both heads "
                                + "(worst skill %.3f).",
                        worstTransferSkill));
            } else {
                sb.append(String.format(Locale.ROOT, german
                        ? " Transfer lesbar, aber nicht gestützt: mindestens "
                                + "ein Kopf schlägt die konstante Rate nicht "
                                + "(schlechtester Skill %.3f) — keine "
                                + "Transferbehauptung."
                        : " Transfer readable but not supported: at least "
                                + "one head does not beat the constant rate "
                                + "(worst skill %.3f) — no transfer claim.",
                        worstTransferSkill));
            }
            if (!Double.isNaN(worstTransferSkill)) {
                sb.append(german
                        ? " Schlechtester Skill ist das Minimum nach allen Gruppen/Köpfen — Auswahl, also eine Untergrenze, keine typische Transferleistung."
                        : " Worst skill is the minimum after seeing every group/head — a selection, so a floor, not typical transfer performance.");
            }
            return sb.toString();
        }

        /** AUC with its Hanley-McNeil interval, or withheld reason. */
        private static String fmt(HeadMetrics h, boolean german) {
            if (Double.isNaN(h.auc)) {
                return german ? "n/a (eine Klasse)" : "n/a (one class)";
            }
            if (Double.isNaN(h.aucLow) || Double.isNaN(h.aucHigh)) {
                return String.format(Locale.ROOT, german
                        ? "%.3f [Intervall zurückgehalten: Näherung an der Grenze nicht schätzbar]"
                        : "%.3f [interval withheld: approximation not estimable at the boundary]",
                        h.auc);
            }
            return String.format(Locale.ROOT, "%.3f [%.3f-%.3f]",
                    h.auc, h.aucLow, h.aucHigh);
        }

        private static String fmt(double v) {
            return Double.isNaN(v) ? "n/a (one class)"
                    : String.format(Locale.ROOT, "%.3f", v);
        }
    }

    /**
     * Evaluate shipped coefficients per caller-labelled group.
     * {@code fittingGroupLabel} names a group inside the fitting base
     * (422 matches / 7 groups; e.g. "StatsBomb WC 2018"); it is
     * reported but never counts toward transfer. Callers grouping
     * several fitting-base competitions must label them so none counts
     * as transfer.
     */
    static Report evaluate(List<Group> groups, String fittingGroupLabel) {
        Report report = new Report();
        if (groups == null) return report;
        double[] scoreCoef = VaepFitting.shippedVector(true);
        double[] concedeCoef = VaepFitting.shippedVector(false);
        int transferGroups = 0;
        // Same label supplied twice is one group, not two transfer
        // groups; casing does not make a second provider either.
        java.util.Map<String, Group> merged = new LinkedHashMap<>();
        for (Group group : groups) {
            if (group == null) continue;
            String key = group.label.toLowerCase(Locale.ROOT);
            Group prior = merged.get(key);
            if (prior == null) {
                merged.put(key,
                        new Group(group.label, new ArrayList<>(group.matches)));
            } else {
                prior.matches.addAll(group.matches);
            }
        }
        String fittingLabel = fittingGroupLabel == null ? null
                : fittingGroupLabel.trim();
        // One match's evidence counts once in the whole report, in
        // whichever group supplied it first.
        java.util.Set<Long> seenMatches = new java.util.HashSet<>();
        for (Group group : merged.values()) {
            if (group == null) continue;
            GroupResult r = new GroupResult();
            r.label = group.label;
            List<Double> pScore = new ArrayList<>();
            List<Double> pConcede = new ArrayList<>();
            List<Integer> yScore = new ArrayList<>();
            List<Integer> yConcede = new ArrayList<>();
            List<List<Double>> pScoreByMatch = new ArrayList<>();
            List<List<Double>> pConcedeByMatch = new ArrayList<>();
            List<List<Integer>> yScoreByMatch = new ArrayList<>();
            List<List<Integer>> yConcedeByMatch = new ArrayList<>();
            for (List<VaepModel.Action> match : group.matches) {
                // Null/empty matches are not matches: they must not
                // satisfy the match floor or pad the cluster count.
                if (match == null || match.isEmpty()) continue;
                if (!seenMatches.add(fingerprint(match))) {
                    r.duplicateMatchesDropped++;
                    continue;
                }
                r.matches++;
                int[][] labels = VaepFitting.labels(match);
                List<Double> mpS = new ArrayList<>(), mpC = new ArrayList<>();
                List<Integer> myS = new ArrayList<>(), myC = new ArrayList<>();
                for (int i = 0; i < match.size(); i++) {
                    VaepModel.Action prev = i > 0 ? match.get(i - 1) : null;
                    double ps = VaepModel.pWithCoef(match.get(i), prev, scoreCoef);
                    double pc = VaepModel.pWithCoef(match.get(i), prev, concedeCoef);
                    pScore.add(ps); pConcede.add(pc);
                    yScore.add(labels[0][i]); yConcede.add(labels[1][i]);
                    mpS.add(ps); mpC.add(pc);
                    myS.add(labels[0][i]); myC.add(labels[1][i]);
                }
                pScoreByMatch.add(mpS); pConcedeByMatch.add(mpC);
                yScoreByMatch.add(myS); yConcedeByMatch.add(myC);
            }
            r.actions = pScore.size();
            int scoreLabels = sum(yScore);
            int concedeLabels = sum(yConcede);
            if (r.matches < MIN_GROUP_MATCHES || r.actions < MIN_GROUP_ACTIONS
                    || scoreLabels < MIN_GROUP_SCORE_LABELS
                    || concedeLabels < MIN_GROUP_CONCEDE_LABELS) {
                r.readable = false;
                r.refusalEn = r.label + " refused: n=" + r.matches
                        + " matches, " + r.actions + " actions, " + scoreLabels
                        + " score labels, " + concedeLabels + " concede labels (need "
                        + MIN_GROUP_MATCHES + "/" + MIN_GROUP_ACTIONS + "/"
                        + MIN_GROUP_SCORE_LABELS + "/" + MIN_GROUP_CONCEDE_LABELS
                        + ") — a thin group is not a transfer result.";
                r.refusalDe = r.label + " abgelehnt: n=" + r.matches
                        + " Spiele, " + r.actions + " Aktionen, " + scoreLabels
                        + " Tor-Labels, " + concedeLabels + " Gegentor-Labels (nötig "
                        + MIN_GROUP_MATCHES + "/" + MIN_GROUP_ACTIONS + "/"
                        + MIN_GROUP_SCORE_LABELS + "/" + MIN_GROUP_CONCEDE_LABELS
                        + ") — eine dünne Gruppe ist kein Transferergebnis.";
            } else if (!allFinite(pScore) || !allFinite(pConcede)) {
                r.readable = false;
                r.refusalEn = r.label + " refused: a model probability is "
                        + "not finite.";
                r.refusalDe = r.label + " abgelehnt: Eine "
                        + "Modellwahrscheinlichkeit ist nicht endlich.";
            } else {
                r.readable = true;
                fill(r.score, pScore, yScore, pScoreByMatch, yScoreByMatch);
                fill(r.concede, pConcede, yConcede,
                        pConcedeByMatch, yConcedeByMatch);
                report.readableGroups++;
                if (fittingLabel == null || fittingLabel.isEmpty()
                        || !fittingLabel.equalsIgnoreCase(r.label)) {
                    transferGroups++;
                    double worst = Math.min(r.score.skill, r.concede.skill);
                    if (Double.isNaN(report.worstTransferSkill)
                            || worst < report.worstTransferSkill) {
                        report.worstTransferSkill = worst;
                    }
                }
            }
            report.groups.add(r);
        }
        report.transferReadable = transferGroups >= 2;
        report.transferSupported = report.transferReadable
                && report.worstTransferSkill > 0;
        return report;
    }

    /** Group imported matches by a caller-stated label per match. */
    static List<Group> groupMatches(List<StatsBombStore.Match> matches,
            List<String> labels) {
        Map<String, List<List<VaepModel.Action>>> byLabel = new LinkedHashMap<>();
        if (matches != null) {
            for (int i = 0; i < matches.size(); i++) {
                StatsBombStore.Match m = matches.get(i);
                if (m == null || m.truncated || m.events == null
                        || m.events.isEmpty()) continue;
                String label = labels != null && i < labels.size()
                        ? labels.get(i) : "unlabelled";
                List<VaepModel.Action> actions =
                        VaepModel.convert(m.events).actions;
                if (!actions.isEmpty()) {
                    byLabel.computeIfAbsent(
                            label == null || label.trim().isEmpty()
                                    ? "unlabelled" : label.trim(),
                            k -> new ArrayList<>()).add(actions);
                }
            }
        }
        List<Group> out = new ArrayList<>();
        for (Map.Entry<String, List<List<VaepModel.Action>>> e
                : byLabel.entrySet()) {
            out.add(new Group(e.getKey(), e.getValue()));
        }
        return out;
    }

    /** FNV-1a content fingerprint of one match's actions. */
    private static long fingerprint(List<VaepModel.Action> match) {
        long h = 0xcbf29ce484222325L;
        h = mix(h, match.size());
        for (VaepModel.Action a : match) {
            if (a == null) { h = mix(h, -1); continue; }
            h = mix(h, a.index);
            h = mix(h, a.eventId == null ? 0 : a.eventId.hashCode());
            h = mix(h, a.period);
            h = mix(h, a.minute);
            h = mix(h, a.second);
            h = mix(h, a.team == null ? 0 : a.team.hashCode());
            h = mix(h, a.player == null ? 0 : a.player.hashCode());
            h = mix(h, a.type == null ? 0 : a.type.ordinal());
            h = mix(h, a.result == null ? 0 : a.result.ordinal());
            h = mix(h, Double.doubleToLongBits(a.startX));
            h = mix(h, Double.doubleToLongBits(a.startY));
            h = mix(h, Double.doubleToLongBits(a.endX));
            h = mix(h, Double.doubleToLongBits(a.endY));
            h = mix(h, a.setPiece ? 1 : 0);
            h = mix(h, a.underPressure ? 1 : 0);
        }
        return h;
    }

    private static long mix(long h, long v) {
        h ^= v;
        return h * 0x100000001b3L;
    }

    /** Two-sided 95% Student-t critical value, df = clusters - 1.
     *  The normal 1.96 at 2 matches understates the interval ~6.5x. */
    static double tCritical95(int df) {
        if (df < 1) return Double.NaN;
        double[] t = {12.706, 4.303, 3.182, 2.776, 2.571, 2.447, 2.365,
                2.306, 2.262, 2.228, 2.201, 2.179, 2.160, 2.145, 2.131,
                2.120, 2.110, 2.101, 2.093, 2.086, 2.080, 2.074, 2.069,
                2.064, 2.060, 2.056, 2.052, 2.048, 2.045, 2.042};
        if (df <= t.length) return t[df - 1];
        return 1.96 + 2.4 / df;
    }

    private static boolean allFinite(List<Double> values) {
        for (Double v : values) if (v == null || !Double.isFinite(v)) return false;
        return true;
    }

    private static int sum(List<Integer> values) {
        int s = 0;
        for (int v : values) s += v;
        return s;
    }

    private static void fill(HeadMetrics h, List<Double> p, List<Integer> y,
            List<List<Double>> pByMatch, List<List<Integer>> yByMatch) {
        h.n = p.size();
        h.positives = sum(y);
        if (h.n == 0) return;
        double ll = 0, br = 0, pred = 0;
        double[][] bins = new double[10][3]; // n, sumPred, sumY
        for (int i = 0; i < h.n; i++) {
            double pi = Math.min(1 - 1e-12, Math.max(1e-12, p.get(i)));
            int yi = y.get(i);
            ll += -(yi * Math.log(pi) + (1 - yi) * Math.log(1 - pi));
            br += (pi - yi) * (pi - yi);
            pred += pi;
            int b = Math.min(9, (int) (pi * 10));
            bins[b][0]++;
            bins[b][1] += pi;
            bins[b][2] += yi;
        }
        h.logLoss = ll / h.n;
        h.brier = br / h.n;
        h.meanPred = pred / h.n;
        h.labelRate = (double) h.positives / h.n;
        double rate = Math.min(1 - 1e-12, Math.max(1e-12, h.labelRate));
        h.baselineLogLoss = -(rate * Math.log(rate)
                + (1 - rate) * Math.log(1 - rate));
        h.skill = h.baselineLogLoss > 0
                ? 1.0 - h.logLoss / h.baselineLogLoss : Double.NaN;
        double ece = 0;
        for (double[] bin : bins) {
            if (bin[0] > 0) {
                ece += (bin[0] / h.n)
                        * Math.abs(bin[1] / bin[0] - bin[2] / bin[0]);
            }
        }
        h.ece10 = ece;
        fillEqualCount(h, p, y);
        h.auc = auc(p, y);
        fillAucInterval(h);
        fillClusterInterval(h, pByMatch, yByMatch);
    }

    /** Equal-count deciles: the honest ECE when almost all p<0.1. */
    private static void fillEqualCount(HeadMetrics h,
            List<Double> p, List<Integer> y) {
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < p.size(); i++) order.add(i);
        order.sort((a, b) -> Double.compare(p.get(a), p.get(b)));
        int groups = Math.min(10, h.n);
        double ece = 0;
        for (int g = 0; g < groups; g++) {
            int from = (int) ((long) g * h.n / groups);
            int to = (int) ((long) (g + 1) * h.n / groups);
            if (to <= from) continue;
            double sumP = 0, sumY = 0;
            for (int i = from; i < to; i++) {
                sumP += p.get(order.get(i));
                sumY += y.get(order.get(i));
            }
            int count = to - from;
            ReliabilityBucket bucket = new ReliabilityBucket(
                    count, sumP / count, sumY / count);
            h.buckets.add(bucket);
            ece += (count / (double) h.n) * bucket.calibrationGap();
        }
        h.eceEqualCount = ece;
    }

    /** Hanley-McNeil standard error for the AUC (stated approximation). */
    private static void fillAucInterval(HeadMetrics h) {
        int pos = h.positives, neg = h.n - pos;
        if (Double.isNaN(h.auc) || pos == 0 || neg == 0) return;
        double a = h.auc;
        // At AUC 0 or 1 the Hanley-McNeil variance collapses to 0 and
        // would print a certain [1,1] from as few as 10 positives;
        // the interval is not estimable by this approximation there.
        if (a <= 0.0 || a >= 1.0) return;
        double q1 = a / (2.0 - a);
        double q2 = 2.0 * a * a / (1.0 + a);
        double var = (a * (1.0 - a) + (pos - 1) * (q1 - a * a)
                + (neg - 1) * (q2 - a * a)) / ((double) pos * neg);
        double se = Math.sqrt(Math.max(0.0, var));
        h.aucLow = Math.max(0.0, a - 1.96 * se);
        h.aucHigh = Math.min(1.0, a + 1.96 * se);
    }

    /**
     * Cluster-robust (by match) interval for mean log-loss:
     * Var = G/(G-1) * sum_g (sum_a (loss_a - mean))^2 / N^2.
     */
    private static void fillClusterInterval(HeadMetrics h,
            List<List<Double>> pByMatch, List<List<Integer>> yByMatch) {
        int g = pByMatch == null ? 0 : pByMatch.size();
        if (g < 2 || h.n == 0) return;
        double sumSq = 0;
        for (int m = 0; m < g; m++) {
            double cluster = 0;
            List<Double> mp = pByMatch.get(m);
            List<Integer> my = yByMatch.get(m);
            for (int i = 0; i < mp.size(); i++) {
                double pi = Math.min(1 - 1e-12, Math.max(1e-12, mp.get(i)));
                int yi = my.get(i);
                double loss = -(yi * Math.log(pi)
                        + (1 - yi) * Math.log(1 - pi));
                cluster += loss - h.logLoss;
            }
            sumSq += cluster * cluster;
        }
        double var = (g / (double) (g - 1)) * sumSq / ((double) h.n * h.n);
        double se = Math.sqrt(var);
        double t = tCritical95(g - 1);
        h.logLossLow = Math.max(0.0, h.logLoss - t * se);
        h.logLossHigh = h.logLoss + t * se;
    }

    /** Mann-Whitney ROC-AUC with tie correction; NaN for one class. */
    static double auc(List<Double> p, List<Integer> y) {
        int pos = sum(y);
        int neg = y.size() - pos;
        if (pos == 0 || neg == 0) return Double.NaN;
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < p.size(); i++) order.add(i);
        order.sort((a, b) -> Double.compare(p.get(a), p.get(b)));
        double rankSumPos = 0;
        int i = 0;
        while (i < order.size()) {
            int j = i;
            while (j + 1 < order.size()
                    && Double.compare(p.get(order.get(j + 1)),
                            p.get(order.get(i))) == 0) {
                j++;
            }
            double meanRank = (i + j) / 2.0 + 1.0;
            for (int k = i; k <= j; k++) {
                if (y.get(order.get(k)) == 1) rankSumPos += meanRank;
            }
            i = j + 1;
        }
        return (rankSumPos - (double) pos * (pos + 1) / 2.0)
                / ((double) pos * neg);
    }
}
