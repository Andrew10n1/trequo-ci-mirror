package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Composite player grade with cohort context and uncertainty
 * (MatchLab/data flip slice, 29 Dec 2026).
 *
 * <p>What this closes: the pool could rank one metric, percentile one
 * metric and find similar profiles, but no single composite grade
 * existed, so a coach had to eyeball six percentiles and invent the
 * blend. This grade is that blend, made explicit: mid-rank
 * percentiles against role-matched peers (subject excluded), combined
 * with disclosed role weights, renormalised over the metrics that
 * actually have data, with dropped metrics named.
 *
 * <p>Honesty rules, same as the rest of the data layer: the grade is
 * withheld, with counts and the unlock route, below 270 subject
 * minutes, below 8 usable role peers, below 4 usable metrics, for an
 * unknown role, and for goalkeepers (the six pooled metrics do not
 * describe goalkeeping, so grading a keeper on them would be a fake
 * number). The interval is a leave-one-peer-out jackknife over the
 * actual cohort: it measures cohort-composition uncertainty only and
 * says so; it is not match-to-match form uncertainty, which a pooled
 * line cannot support; the multiplier is Student-t with
 * df = peers - 1, printed in the reading, because the normal 1.96
 * understates the interval at the n=8 peer floor. Each component
 * prints the peer base it was actually ranked on. Profile spread (weighted SD of the component
 * percentiles) is reported as unevenness, never as error. Weights are
 * a disclosed coaching judgement per role, printed in the reading,
 * not a fitted model. Imported pool only; never a league grade and
 * never a scouting verdict. Pure Java, EN+DE guided reading.
 */
final class PlayerCompositeGrade {

    /** Subject exposure floor: three full matches of pooled minutes. */
    static final double MIN_SUBJECT_MINUTES = 270.0;
    /** Usable role peers floor (matches BenchmarkDistribution.MIN_COHORT). */
    static final int MIN_PEERS = 8;
    /** Metrics that must survive for a composite to mean anything. */
    static final int MIN_METRICS = 4;
    /** Peer exposure floor, same as the cohort percentile pool. */
    static final double MIN_PEER_MINUTES = PlayerCohorts.MIN_COHORT_MINUTES;

    private PlayerCompositeGrade() {
    }

    /**
     * Disclosed role weights over PlayerCohorts.SIMILARITY_METRICS
     * (xG/90, shots/90, progressive/90, pressures/90, defensive/90,
     * pass completion). Each row sums to 1 before renormalisation.
     * Null for roles this grade refuses (goalkeeper, unknown).
     */
    static double[] weightsFor(PlayerCohorts.Role role) {
        if (role == null) return null;
        switch (role) {
            case DEFENCE:
                return new double[]{0.05, 0.05, 0.20, 0.20, 0.30, 0.20};
            case DEFENSIVE_MIDFIELD:
                return new double[]{0.05, 0.05, 0.25, 0.25, 0.20, 0.20};
            case MIDFIELD:
                return new double[]{0.10, 0.10, 0.30, 0.15, 0.10, 0.25};
            case ATTACKING_MIDFIELD_WING:
                return new double[]{0.25, 0.20, 0.25, 0.10, 0.05, 0.15};
            case FORWARD:
                return new double[]{0.35, 0.25, 0.15, 0.10, 0.05, 0.10};
            default:
                return null;
        }
    }

    static final class Grade {
        final boolean valid;
        final String subjectLabel;
        final PlayerCohorts.Role role;
        /** Composite 0..100, NaN when withheld. */
        final double grade;
        /** Jackknife cohort-composition interval, clamped 0..100. */
        final double low;
        final double high;
        final double jackknifeSe;
        /** Weighted SD of component percentiles: unevenness, not error. */
        final double spread;
        final int peers;
        final int metricsUsed;
        final List<String> droppedEn;
        final List<String> droppedDe;
        /** Per SIMILARITY_METRICS slot; NaN / 0 when dropped. */
        final double[] percentiles;
        final double[] weights;
        /** Per-metric peer base actually ranked (can be below peers). */
        final int[] bases;
        /** Student-t multiplier used for the interval, df = peers - 1. */
        final double intervalMultiplier;
        final double minutes;
        final int matches;
        final String minutesLabelEn;
        final String minutesLabelDe;
        final int matchesUsed;
        final int matchesExcludedTruncated;
        final String refusalEn;
        final String refusalDe;

        Grade(boolean valid, String subjectLabel, PlayerCohorts.Role role,
              double grade, double low, double high, double jackknifeSe,
              double spread, int peers, int metricsUsed,
              List<String> droppedEn, List<String> droppedDe,
              double[] percentiles, double[] weights, int[] bases,
              double intervalMultiplier, double minutes,
              int matches, String minutesLabelEn, String minutesLabelDe,
              int matchesUsed, int matchesExcludedTruncated,
              String refusalEn, String refusalDe) {
            this.valid = valid;
            this.subjectLabel = subjectLabel;
            this.role = role;
            this.grade = grade;
            this.low = low;
            this.high = high;
            this.jackknifeSe = jackknifeSe;
            this.spread = spread;
            this.peers = peers;
            this.metricsUsed = metricsUsed;
            this.droppedEn = Collections.unmodifiableList(droppedEn);
            this.droppedDe = Collections.unmodifiableList(droppedDe);
            this.percentiles = percentiles;
            this.weights = weights;
            this.bases = bases;
            this.intervalMultiplier = intervalMultiplier;
            this.minutes = minutes;
            this.matches = matches;
            this.minutesLabelEn = minutesLabelEn;
            this.minutesLabelDe = minutesLabelDe;
            this.matchesUsed = matchesUsed;
            this.matchesExcludedTruncated = matchesExcludedTruncated;
            this.refusalEn = refusalEn;
            this.refusalDe = refusalDe;
        }

        /** Reliability from exposure and cohort size, whichever is weaker. */
        String confidence() {
            return confidence(false);
        }

        String confidence(boolean german) {
            if (!valid) return german ? "KEINE" : "NONE";
            int byMinutes = minutes >= 900 ? 2 : minutes >= 540 ? 1 : 0;
            int byPeers = peers >= 20 ? 2 : peers >= 12 ? 1 : 0;
            int tier = Math.min(byMinutes, byPeers);
            if (german) {
                return tier == 2 ? "höher" : tier == 1 ? "mittel" : "niedrig";
            }
            return tier == 2 ? "HIGHER" : tier == 1 ? "MEDIUM" : "LOW";
        }

        private int extremeMetric(boolean strongest) {
            int best = -1;
            for (int i = 0; i < percentiles.length; i++) {
                if (!Double.isFinite(percentiles[i])) continue;
                if (best < 0 || (strongest
                        ? percentiles[i] > percentiles[best]
                        : percentiles[i] < percentiles[best])) best = i;
            }
            return best;
        }

        String reading(boolean german) {
            if (!valid) return german ? refusalDe : refusalEn;
            PlayerCohorts.PlayerMetric[] metrics =
                    PlayerCohorts.SIMILARITY_METRICS;
            int strong = extremeMetric(true);
            int weak = extremeMetric(false);
            StringBuilder sb = new StringBuilder();
            if (german) {
                sb.append("Zusammengesetzte Spielernote — ").append(subjectLabel)
                        .append(", Kohorte ").append(role.label(true))
                        .append(" n=").append(peers)
                        .append(" Vergleichsspieler (Subjekt ausgeschlossen), ")
                        .append(Math.round(minutes)).append(" Min. in ")
                        .append(matches).append(" Spielen (")
                        .append(minutesLabelDe).append("): ")
                        .append(fmtGrade(grade, german)).append("/100, Intervall der ")
                        .append("Kohortenzusammensetzung ").append(fmtGrade(low, german))
                        .append("–").append(fmtGrade(high, german))
                        .append(" (Jackknife ±")
                        .append(fmtMultiplier(intervalMultiplier, german))
                        .append(" SE, t df=").append(peers - 1)
                        .append("; nicht die Form von ")
                        .append("Spiel zu Spiel). Verlässlichkeit ")
                        .append(confidence(true)).append(". Komponenten ")
                        .append("(Perzentil × Gewicht): ");
            } else {
                sb.append("Composite player grade — ").append(subjectLabel)
                        .append(", ").append(role.label(false))
                        .append(" cohort n=").append(peers)
                        .append(" peers (subject excluded), ")
                        .append(Math.round(minutes)).append(" min in ")
                        .append(matches).append(" matches (")
                        .append(minutesLabelEn).append("): ")
                        .append(fmtGrade(grade, german)).append("/100, cohort-composition ")
                        .append("interval ").append(fmtGrade(low, german)).append("–")
                        .append(fmtGrade(high, german)).append(" (jackknife ±")
                        .append(fmtMultiplier(intervalMultiplier, german))
                        .append(" SE, t df=").append(peers - 1).append("; ")
                        .append("not match-to-match form). Reliability ")
                        .append(confidence(false)).append(". Components ")
                        .append("(percentile × weight): ");
            }
            boolean first = true;
            for (int i = 0; i < metrics.length; i++) {
                if (!Double.isFinite(percentiles[i])) continue;
                if (!first) sb.append("; ");
                first = false;
                sb.append(metrics[i].label(german)).append(" ")
                        .append(Math.round(percentiles[i])).append(" × ")
                        .append(Math.round(weights[i] * 100)).append("% (n=")
                        .append(bases[i]).append(")");
            }
            List<String> dropped = german ? droppedDe : droppedEn;
            if (german) {
                sb.append(". Profilstreuung ").append(fmtGrade(spread, german))
                        .append(" Perzentilpunkte (gewichtete SD — ")
                        .append("Ungleichmäßigkeit, kein Fehler). ")
                        .append(strong == weak
                                || percentiles[strong] == percentiles[weak]
                                ? "Komponenten gleichauf"
                                : "Stärkste Komponente "
                                        + metrics[strong].label(true)
                                        + ", schwächste "
                                        + metrics[weak].label(true))
                        .append(". Gewichte sind ein offengelegtes ")
                        .append("Trainerurteil für ").append(role.label(true))
                        .append(", neu normiert über ").append(metricsUsed)
                        .append("/").append(metrics.length)
                        .append(" Metriken; verworfen: ")
                        .append(dropped.isEmpty() ? "keine"
                                : String.join(", ", dropped))
                        .append(". Nur importierter Pool (")
                        .append(matchesUsed).append(" Spiele gepoolt, ")
                        .append(matchesExcludedTruncated)
                        .append(" gekürzte ausgeschlossen), keine ")
                        .append("Liganote, kein Scouting-Urteil. Geführt: ")
                        .append("sage vorher, welche Komponente die Note ")
                        .append("trägt, prüfe sie dann gegen die ")
                        .append("schwächste; nächster Schritt: die ")
                        .append("schwächste Komponente im Video und gegen ")
                        .append("die Rollenaufgabe prüfen, bevor du die Note ")
                        .append("verwendest.");
            } else {
                sb.append(". Profile spread ").append(fmtGrade(spread, german))
                        .append(" percentile points (weighted SD — ")
                        .append("unevenness, not error). ")
                        .append(strong == weak
                                || percentiles[strong] == percentiles[weak]
                                ? "Components level"
                                : "Strongest component "
                                        + metrics[strong].label(false)
                                        + ", weakest "
                                        + metrics[weak].label(false))
                        .append(". Weights are a disclosed coaching ")
                        .append("judgement for ").append(role.label(false))
                        .append(", renormalised over ").append(metricsUsed)
                        .append("/").append(metrics.length)
                        .append(" metrics; dropped: ")
                        .append(dropped.isEmpty() ? "none"
                                : String.join(", ", dropped))
                        .append(". Imported pool only (")
                        .append(matchesUsed).append(" matches pooled, ")
                        .append(matchesExcludedTruncated)
                        .append(" trimmed excluded), not a league grade, ")
                        .append("not a scouting verdict. Guided: predict ")
                        .append("which component carries the grade, then ")
                        .append("check it against the weakest; next step: ")
                        .append("verify the weakest component on video and ")
                        .append("against the role task before using the grade.");
            }
            return sb.toString();
        }
    }

    private static Grade refusal(PlayerCohorts.Pool pool,
                                 PlayerCohorts.PlayerLine subject,
                                 int peers, String en, String de) {
        int k = PlayerCohorts.SIMILARITY_METRICS.length;
        double[] pct = new double[k];
        for (int i = 0; i < k; i++) pct[i] = Double.NaN;
        return new Grade(false,
                subject == null ? "" : subject.player + " (" + subject.team + ")",
                subject == null ? PlayerCohorts.Role.UNKNOWN : subject.role,
                Double.NaN, Double.NaN, Double.NaN, Double.NaN, Double.NaN,
                peers, 0, new ArrayList<String>(), new ArrayList<String>(),
                pct, new double[k], new int[k], Double.NaN,
                subject == null ? 0 : subject.minutes,
                subject == null ? 0 : subject.matches,
                subject == null ? "" : subject.minutesLabel(false),
                subject == null ? "" : subject.minutesLabel(true),
                pool == null ? 0 : pool.matchesUsed,
                pool == null ? 0 : pool.matchesExcludedTruncated, en, de);
    }

    /** Mid-rank percentile of subject vs peer values, 0..100. */
    static double percentile(double subjectValue, List<Double> peerValues,
                             boolean higherBetter) {
        int below = 0;
        int equal = 0;
        for (double v : peerValues) {
            if (v == subjectValue) equal++;
            else if (higherBetter ? v < subjectValue : v > subjectValue) below++;
        }
        return peerValues.isEmpty() ? Double.NaN
                : 100.0 * (below + 0.5 * equal) / peerValues.size();
    }

    private static double composite(double[] pct, double[] weights) {
        double sum = 0;
        for (int i = 0; i < pct.length; i++) {
            if (Double.isFinite(pct[i])) sum += weights[i] * pct[i];
        }
        return sum;
    }

    /**
     * Grade one pooled player line against role peers in the same pool.
     * Withheld (valid=false) with counts + unlock route when any floor
     * fails; never a number the stream cannot support.
     */
    static Grade grade(PlayerCohorts.Pool pool,
                       PlayerCohorts.PlayerLine subject) {
        if (pool == null || subject == null) {
            return refusal(pool, subject, 0,
                    "Composite player grade withheld: no pooled player line. "
                            + "Unlock: import matches so the pool carries "
                            + "player lines with roles and minutes.",
                    "Zusammengesetzte Spielernote zurückgehalten: keine "
                            + "gepoolte Spielerzeile. Freischalten: Spiele "
                            + "importieren, damit der Pool Spielerzeilen mit "
                            + "Rollen und Minuten trägt.");
        }
        String label = subject.player + " (" + subject.team + ")";
        double[] baseWeights = weightsFor(subject.role);
        if (baseWeights == null) {
            boolean keeper = subject.role == PlayerCohorts.Role.GOALKEEPER;
            return refusal(pool, subject, 0,
                    "Composite player grade withheld for " + label + ": "
                            + (keeper
                                    ? "the six pooled metrics (xG, shots, "
                                            + "progression, pressures, "
                                            + "defensive actions, pass "
                                            + "completion) do not describe "
                                            + "goalkeeping. Unlock: a "
                                            + "goalkeeper metric set "
                                            + "(shot-stopping, claiming, "
                                            + "distribution) in the pool."
                                    : "role is unknown, so no role cohort "
                                            + "exists. Unlock: position data "
                                            + "in the import for this player."),
                    "Zusammengesetzte Spielernote für " + label
                            + " zurückgehalten: "
                            + (keeper
                                    ? "die sechs gepoolten Metriken (xG, "
                                            + "Schüsse, Progression, "
                                            + "Pressing, Defensivaktionen, "
                                            + "Passquote) beschreiben kein "
                                            + "Torwartspiel. Freischalten: "
                                            + "ein Torwart-Metriksatz "
                                            + "(Schussabwehr, Fangen, "
                                            + "Verteilung) im Pool."
                                    : "Rolle unbekannt, also keine "
                                            + "Rollenkohorte. Freischalten: "
                                            + "Positionsdaten im Import für "
                                            + "diesen Spieler."));
        }
        List<PlayerCohorts.PlayerLine> peers = new ArrayList<>();
        for (PlayerCohorts.PlayerLine line
                : pool.roleLines(subject.role, MIN_PEER_MINUTES)) {
            if (!line.key().equals(subject.key())) peers.add(line);
        }
        if (!Double.isFinite(subject.minutes)) {
            return refusal(pool, subject, peers.size(),
                    "Composite player grade withheld for " + label
                            + ": pooled minutes are unreadable, so the "
                            + (int) MIN_SUBJECT_MINUTES + "-minute floor "
                            + "cannot be checked. Unlock: an import that "
                            + "carries minutes for this player.",
                    "Zusammengesetzte Spielernote für " + label
                            + " zurückgehalten: gepoolte Minuten sind "
                            + "nicht lesbar, die Grenze von "
                            + (int) MIN_SUBJECT_MINUTES + " Minuten ist "
                            + "nicht prüfbar. Freischalten: ein Import "
                            + "mit Minuten für diesen Spieler.");
        }
        if (subject.minutes < MIN_SUBJECT_MINUTES) {
            return refusal(pool, subject, peers.size(),
                    "Composite player grade withheld for " + label + ": "
                            + Math.round(subject.minutes) + " pooled minutes, "
                            + "below the " + (int) MIN_SUBJECT_MINUTES
                            + "-minute floor (three full matches); a grade "
                            + "here would grade a cameo. Unlock: import more "
                            + "matches with this player.",
                    "Zusammengesetzte Spielernote für " + label
                            + " zurückgehalten: "
                            + Math.round(subject.minutes)
                            + " gepoolte Minuten, unter der Grenze von "
                            + (int) MIN_SUBJECT_MINUTES
                            + " Minuten (drei volle Spiele); eine Note hier "
                            + "würde einen Kurzeinsatz benoten. "
                            + "Freischalten: mehr Spiele mit diesem Spieler "
                            + "importieren.");
        }
        if (peers.size() < MIN_PEERS) {
            return refusal(pool, subject, peers.size(),
                    "Composite player grade withheld for " + label + ": "
                            + "only n=" + peers.size() + " usable "
                            + subject.role.label(false) + " peers with at "
                            + "least " + (int) MIN_PEER_MINUTES + " minutes, "
                            + "below the n=" + MIN_PEERS + " cohort floor. "
                            + "Unlock: import more matches so the role pool "
                            + "grows; percentiles on a thinner cohort would "
                            + "be noise dressed as a grade.",
                    "Zusammengesetzte Spielernote für " + label
                            + " zurückgehalten: nur n=" + peers.size()
                            + " nutzbare Vergleichsspieler ("
                            + subject.role.label(true) + ") mit mindestens "
                            + (int) MIN_PEER_MINUTES + " Minuten, unter der "
                            + "Kohortengrenze n=" + MIN_PEERS
                            + ". Freischalten: mehr Spiele importieren, "
                            + "damit der Rollenpool wächst; Perzentile auf "
                            + "einer dünneren Kohorte wären Rauschen als Note "
                            + "verkleidet.");
        }
        PlayerCohorts.PlayerMetric[] metrics =
                PlayerCohorts.SIMILARITY_METRICS;
        int k = metrics.length;
        double[] pct = new double[k];
        double[] weights = new double[k];
        int[] bases = new int[k];
        List<String> droppedEn = new ArrayList<>();
        List<String> droppedDe = new ArrayList<>();
        double weightSum = 0;
        int used = 0;
        for (int i = 0; i < k; i++) {
            double subjectValue = subject.value(metrics[i]);
            List<Double> values = new ArrayList<>();
            for (PlayerCohorts.PlayerLine peer : peers) {
                double v = peer.value(metrics[i]);
                if (Double.isFinite(v)) values.add(v);
            }
            if (!Double.isFinite(subjectValue) || values.size() < MIN_PEERS) {
                pct[i] = Double.NaN;
                droppedEn.add(metrics[i].label(false) + " ("
                        + (!Double.isFinite(subjectValue)
                                ? "no subject value"
                                : "only n=" + values.size() + " peers")
                        + ")");
                droppedDe.add(metrics[i].label(true) + " ("
                        + (!Double.isFinite(subjectValue)
                                ? "kein Subjektwert"
                                : "nur n=" + values.size()
                                        + " Vergleichsspieler")
                        + ")");
                continue;
            }
            pct[i] = percentile(subjectValue, values,
                    metrics[i].higherBetter);
            bases[i] = values.size();
            weights[i] = baseWeights[i];
            weightSum += baseWeights[i];
            used++;
        }
        if (used < MIN_METRICS || weightSum <= 0) {
            return refusal(pool, subject, peers.size(),
                    "Composite player grade withheld for " + label + ": only "
                            + used + "/" + k + " metrics usable ("
                            + String.join(", ", droppedEn) + "), below the "
                            + MIN_METRICS + "-metric floor. Unlock: a fuller "
                            + "event stream for this player and cohort.",
                    "Zusammengesetzte Spielernote für " + label
                            + " zurückgehalten: nur " + used + "/" + k
                            + " Metriken nutzbar ("
                            + String.join(", ", droppedDe) + "), unter der "
                            + "Grenze von " + MIN_METRICS
                            + " Metriken. Freischalten: ein vollständigerer "
                            + "Ereignisstrom für diesen Spieler und die "
                            + "Kohorte.");
        }
        for (int i = 0; i < k; i++) weights[i] /= weightSum;
        double grade = composite(pct, weights);
        double spread = 0;
        for (int i = 0; i < k; i++) {
            if (Double.isFinite(pct[i])) {
                spread += weights[i] * (pct[i] - grade) * (pct[i] - grade);
            }
        }
        spread = Math.sqrt(spread);
        // Leave-one-peer-out jackknife over the actual cohort. Metric
        // availability is fixed from the full cohort so every replicate
        // grades the same composite; only peer composition moves.
        int n = peers.size();
        double[] replicates = new double[n];
        double replicateMean = 0;
        for (int leave = 0; leave < n; leave++) {
            double[] rp = new double[k];
            for (int i = 0; i < k; i++) {
                if (!Double.isFinite(pct[i])) {
                    rp[i] = Double.NaN;
                    continue;
                }
                List<Double> rest = new ArrayList<>();
                for (int p = 0; p < n; p++) {
                    if (p == leave) continue;
                    double v = peers.get(p).value(metrics[i]);
                    if (Double.isFinite(v)) rest.add(v);
                }
                rp[i] = percentile(subject.value(metrics[i]), rest,
                        metrics[i].higherBetter);
            }
            replicates[leave] = composite(rp, weights);
            replicateMean += replicates[leave] / n;
        }
        double jackVar = 0;
        for (double r : replicates) {
            jackVar += (r - replicateMean) * (r - replicateMean);
        }
        jackVar *= (double) (n - 1) / n;
        double se = Math.sqrt(jackVar);
        // Student-t, not the normal 1.96: at the n=8 peer floor the
        // normal multiplier understates the interval by about a fifth.
        double multiplier = tCritical(n - 1);
        double low = Math.max(0, grade - multiplier * se);
        double high = Math.min(100, grade + multiplier * se);
        return new Grade(true, label, subject.role, grade, low, high, se,
                spread, n, used, droppedEn, droppedDe, pct, weights, bases,
                multiplier,
                subject.minutes, subject.matches,
                subject.minutesLabel(false), subject.minutesLabel(true),
                pool.matchesUsed, pool.matchesExcludedTruncated, "", "");
    }

    /**
     * Surface line for the deep-models reading: grades the team's
     * most-exposed outfield player in the pool (selection rule stated,
     * ties by name), or the withheld line when nobody qualifies.
     */
    static String poolReading(PlayerCohorts.Pool pool, String team,
                              boolean german) {
        PlayerCohorts.PlayerLine best = null;
        if (pool != null && team != null) {
            for (PlayerCohorts.PlayerLine line : pool.lines) {
                if (!team.equals(line.team)) continue;
                if (line.role == PlayerCohorts.Role.GOALKEEPER
                        || line.role == PlayerCohorts.Role.UNKNOWN) continue;
                if (best == null || line.minutes > best.minutes
                        || (line.minutes == best.minutes
                                && line.player.compareTo(best.player) < 0)) {
                    best = line;
                }
            }
        }
        if (best == null) {
            return german
                    ? "Zusammengesetzte Spielernote zurückgehalten: kein "
                            + "Feldspieler von " + team + " mit Rolle und "
                            + "Minuten im importierten Pool. Freischalten: "
                            + "Spiele mit Aufstellungen importieren."
                    : "Composite player grade withheld: no outfield player "
                            + "from " + team + " with a role and minutes in "
                            + "the imported pool. Unlock: import matches "
                            + "with lineups.";
        }
        String selection = german
                ? " (Auswahl: Feldspieler von " + team + " mit den meisten "
                        + "gepoolten Minuten)"
                : " (selection: " + team + " outfield player with the most "
                        + "pooled minutes)";
        return grade(pool, best).reading(german) + selection;
    }

    /** Two-sided 97.5% Student-t critical value for df degrees. */
    static double tCritical(int df) {
        double[] table = {12.706, 4.303, 3.182, 2.776, 2.571, 2.447,
                2.365, 2.306, 2.262, 2.228, 2.201, 2.179, 2.160, 2.145,
                2.131, 2.120, 2.110, 2.101, 2.093, 2.086, 2.080, 2.074,
                2.069, 2.064, 2.060, 2.056, 2.052, 2.048, 2.045, 2.042};
        if (df < 1) return table[0];
        if (df <= table.length) return table[df - 1];
        double z = 1.96;
        return z + (z * z * z + z) / (4.0 * df);
    }

    private static String fmtMultiplier(double v, boolean german) {
        String out = String.format(Locale.ROOT, "%.2f", v);
        return german ? out.replace('.', ',') : out;
    }

    private static String fmtGrade(double v, boolean german) {
        String out = String.format(Locale.ROOT, "%.1f", v);
        return german ? out.replace('.', ',') : out;
    }
}
