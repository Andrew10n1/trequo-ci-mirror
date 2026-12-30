package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Sequence-outcome value for MatchLab (29 Dec 2026): what a possession
 * sequence was worth, not only its shape. Closes the named MatchLab depth
 * gap from the 28 Dec flip audit — sequences previously carried only
 * {@code endedInShot}/{@code reachedFinalThird} booleans.
 *
 * <p>Values, each capability-gated and withheld-and-stated when the stream
 * cannot support it (never modelled on, never a fake number):
 * <ul>
 *   <li><b>Ending-shot provider xG</b> per sequence, summed per team and
 *       read per sequence. A shot without provider xG (e.g. Wyscout
 *       events) makes the team read incomplete: the sum is named a lower
 *       bound and the gap verdict is withheld.</li>
 *   <li><b>xT gained</b> (start zone to end zone) only when the caller
 *       supplied an available fitted grid; otherwise withheld.</li>
 *   <li><b>VAEP sum</b> only over events the caller's action-values file
 *       actually valued, with the coverage count shown.</li>
 * </ul>
 *
 * <p>Uncertainty is shown wherever a comparison is shown: the focus-vs-other
 * xG-per-sequence gap carries a Welch standard error from the per-sequence
 * values, and a gap inside its noise band is read as within noise, not
 * as a win. The band uses the Welch t critical value for the
 * Satterthwaite degrees of freedom, not 1.96: at the thin-sample floor
 * (10 sequences a side) 1.96 understates the band by roughly a tenth and
 * would call borderline gaps clear. Identical per-sequence values on
 * both sides give SE 0 — a degenerate sample whose noise cannot be
 * estimated at all — so no winner and no regret are claimed there
 * either; a zero-width band is never shown as certainty. Regret is the
 * focus team's shortfall against the other team, stated with that same
 * noise band. Thin samples refuse: both teams need
 * {@link MatchLabSequences#MIN_SEQUENCES} sequences before a gap is read.
 *
 * <p>Guided loop: {@link #outcomeMission} is predict, reveal, explain with
 * a worked example and a named next step, EN and DE lines throughout.
 * Pure Java, no Android classes.
 */
final class MatchLabOutcome {

    private MatchLabOutcome() {
    }

    /** One team's sequence-outcome read, with every base counted. */
    static final class TeamRead {
        final String team;
        final int sequences;
        final int shotSequences;
        /** Ending shots carrying provider xG (coverage of the xG sum). */
        final int xgSequences;
        final double xgSum;
        final int xtValued;
        final double medianXtGain;
        final int vaepSequences;
        final int vaepValuedEvents;
        final double vaepSum;

        TeamRead(String team, List<MatchLabSequences.Sequence> seqs) {
            this.team = team == null ? "" : team;
            List<MatchLabSequences.Sequence> list =
                    seqs == null ? new ArrayList<>() : seqs;
            this.sequences = list.size();
            int shots = 0, xgN = 0, xtN = 0, vaepSeq = 0, vaepEv = 0;
            double xg = 0.0, vaep = 0.0;
            List<Double> xt = new ArrayList<>();
            for (MatchLabSequences.Sequence s : list) {
                if (s.endedInShot) shots++;
                if (!Double.isNaN(s.shotXg)) { xgN++; xg += s.shotXg; }
                if (!Double.isNaN(s.xtGain)) { xtN++; xt.add(s.xtGain); }
                if (!Double.isNaN(s.vaepSum)) { vaepSeq++; vaep += s.vaepSum; }
                vaepEv += s.vaepValuedEvents;
            }
            this.shotSequences = shots;
            this.xgSequences = xgN;
            this.xgSum = xg;
            this.xtValued = xtN;
            this.medianXtGain = MatchLabSequences.median(xt);
            this.vaepSequences = vaepSeq;
            this.vaepValuedEvents = vaepEv;
            this.vaepSum = vaep;
        }

        double shotShare() {
            return sequences == 0 ? Double.NaN
                    : (double) shotSequences / sequences;
        }

        /** True when every ending shot carried provider xG (or none ended
         *  in a shot, so the zero is real, not missing). */
        boolean xgComplete() {
            return xgSequences == shotSequences;
        }

        /** Provider xG per sequence; NaN when withheld (shots exist but
         *  none carries provider xG, or there are no sequences). When some
         *  shots lack xG this is a lower bound — see {@link #xgComplete}. */
        double xgPerSequence() {
            if (sequences == 0) return Double.NaN;
            if (shotSequences > 0 && xgSequences == 0) return Double.NaN;
            return xgSum / sequences;
        }

        double vaepPerSequence() {
            return vaepSequences == 0 ? Double.NaN : vaepSum / vaepSequences;
        }

        String line(boolean german) {
            if (sequences == 0) {
                return german
                        ? team + ": keine Sequenzen — kein Ergebniswert lesbar."
                        : team + ": no sequences — no outcome value to read.";
            }
            StringBuilder sb = new StringBuilder();
            sb.append(team).append(": ").append(sequences)
                    .append(german ? " Sequenzen, " : " sequences, ")
                    .append(MatchLabSequences.pct(shotShare()))
                    .append(german ? " endeten mit Schuss" : " ended in a shot");
            double per = xgPerSequence();
            if (Double.isNaN(per)) {
                sb.append(german
                        ? "; xG zurückgehalten — die Schüsse tragen kein Anbieter-xG und keines wird anmodelliert"
                        : "; xG withheld — the shots carry no provider xG and none is modelled on");
            } else {
                sb.append(german ? "; Anbieter-xG " : "; provider xG ")
                        .append(fmt(xgSum, german)).append(" (")
                        .append(fmt(per, german))
                        .append(german ? " pro Sequenz" : " per sequence");
                if (!xgComplete()) {
                    sb.append(german
                            ? ", Untergrenze: nur " + xgSequences + " von "
                                    + shotSequences + " Schüssen mit Anbieter-xG"
                            : ", a lower bound: only " + xgSequences + " of "
                                    + shotSequences + " shots carry provider xG");
                }
                sb.append(")");
            }
            if (xtValued > 0) {
                sb.append(german ? "; Median-xT-Gewinn " : "; median xT gained ")
                        .append(fmt(medianXtGain, german))
                        .append(german ? " über " : " over ").append(xtValued)
                        .append(german ? " bewertete Sequenzen" : " valued sequences");
            } else {
                sb.append(german
                        ? "; xT zurückgehalten — kein verfügbares angepasstes Gitter übergeben"
                        : "; xT withheld — no available fitted grid was supplied");
            }
            if (vaepSequences > 0) {
                sb.append(german ? "; VAEP " : "; VAEP ").append(fmt(vaepSum, german))
                        .append(german ? " über " : " over ").append(vaepSequences)
                        .append(german ? " Sequenzen (" : " sequences (")
                        .append(vaepValuedEvents)
                        .append(german ? " bewertete Ereignisse)" : " valued events)");
            } else {
                sb.append(german
                        ? "; VAEP zurückgehalten — keine Aktionswerte für dieses Spiel übergeben"
                        : "; VAEP withheld — no action values supplied for this match");
            }
            sb.append(".");
            return sb.toString();
        }
    }

    /** Focus-vs-other outcome gap with its uncertainty and regret read. */
    static final class Gap {
        final TeamRead focus;
        final TeamRead other;
        /** Focus minus other xG per sequence; NaN when withheld. */
        final double gap;
        /** Welch standard error of the gap; NaN when withheld. */
        final double standardError;
        /** t-critical noise band around the gap; NaN when withheld. */
        final double noiseBand;
        final boolean withheld;
        final String withheldReasonEn;
        final String withheldReasonDe;

        Gap(TeamRead focus, TeamRead other, double gap, double se,
            double noiseBand, String reasonEn, String reasonDe) {
            this.focus = focus;
            this.other = other;
            this.gap = gap;
            this.standardError = se;
            this.noiseBand = noiseBand;
            this.withheld = reasonEn != null;
            this.withheldReasonEn = reasonEn == null ? "" : reasonEn;
            this.withheldReasonDe = reasonDe == null ? "" : reasonDe;
        }

        /** True when every sequence on both sides carried the identical
         *  ending value, so the standard error is 0 and no noise band
         *  can be estimated from this match. */
        boolean degenerate() {
            // Epsilon, not == 0: constant 0.10 values leave floating
            // residue in the variance, still no estimable noise.
            return !withheld && standardError <= 1e-9;
        }

        /** True when the gap is inside its own noise band, or when the
         *  band cannot be estimated (degenerate sample). */
        boolean withinNoise() {
            return !withheld && (degenerate() || Math.abs(gap) <= noiseBand);
        }

        /** Focus shortfall against the other team; 0 when ahead or even,
         *  NaN when withheld or degenerate (no band, no regret claim). */
        double regret() {
            return withheld || degenerate() ? Double.NaN : Math.max(0.0, -gap);
        }

        String line(boolean german) {
            if (withheld) return german ? withheldReasonDe : withheldReasonEn;
            StringBuilder sb = new StringBuilder();
            sb.append(german ? "Ergebnislücke " : "Outcome gap ")
                    .append(focus.team).append(" ").append(signed(gap, german))
                    .append(german ? " xG pro Sequenz gegenüber " : " xG per sequence vs ")
                    .append(other.team);
            if (degenerate()) {
                sb.append(german
                        ? " (" + focus.sequences + " vs " + other.sequences
                                + " Sequenzen). Kein Rauschband schätzbar: jede "
                                + "Sequenz beider Teams trug denselben Endwert, "
                                + "also behauptet diese Zahl keinen Sieger und "
                                + "kein Bedauern. Nächster Schritt: ein zweites "
                                + "Spiel entscheidet, ob die Lücke echt ist."
                        : " (" + focus.sequences + " vs " + other.sequences
                                + " sequences). No noise band estimable: every "
                                + "sequence on both sides carried the identical "
                                + "ending value, so this number claims no winner "
                                + "and no regret. Next step: a second match "
                                + "decides whether the gap is real.");
                return sb.toString();
            }
            sb.append(" (±").append(fmt(noiseBand, german))
                    .append(german ? " Rauschband, " : " noise band, ")
                    .append(focus.sequences).append(" vs ").append(other.sequences)
                    .append(german ? " Sequenzen). " : " sequences). ");
            if (withinNoise()) {
                sb.append(german
                        ? "Innerhalb des Rauschens — kein Sieger in dieser Zahl; "
                                + "mehr Sequenzen oder ein zweites Spiel entscheiden."
                        : "Within noise — no winner in this number; "
                                + "more sequences or a second match would decide it.");
            } else if (gap > 0) {
                sb.append(german
                        ? focus.team + " erzeugte klar mehr Chancenwert pro Sequenz."
                        : focus.team + " created clearly more chance value per sequence.");
            } else {
                sb.append(german
                        ? "Bedauern für " + focus.team + ": " + fmt(regret(), german)
                                + " xG pro Sequenz hinter " + other.team
                                + " — die Sequenzen endeten zu selten oder zu schwach."
                        : "Regret for " + focus.team + ": " + fmt(regret(), german)
                                + " xG per sequence behind " + other.team
                                + " — sequences ended too rarely or too weakly.");
            }
            return sb.toString();
        }
    }

    static TeamRead focusRead(MatchLabSequences.Report r) {
        return new TeamRead(r.focusTeam, r.focusSequences);
    }

    static TeamRead otherRead(MatchLabSequences.Report r) {
        return new TeamRead(r.otherTeam, r.otherSequences);
    }

    /** The gap, or the exact reason it is withheld. Never a fake number. */
    static Gap gapOf(MatchLabSequences.Report r) {
        TeamRead focus = focusRead(r);
        TeamRead other = otherRead(r);
        if (!r.fullStream) {
            return new Gap(focus, other, Double.NaN, Double.NaN, Double.NaN,
                    "Outcome gap withheld: sequences need the full event stream — "
                            + "this is a trimmed sample (" + r.storedEvents
                            + " stored events). Next: import the full match.",
                    "Ergebnislücke zurückgehalten: Sequenzen brauchen den vollen "
                            + "Ereignisstrom — dies ist eine gekürzte Stichprobe ("
                            + r.storedEvents + " gespeicherte Ereignisse). "
                            + "Nächster Schritt: das volle Spiel importieren.");
        }
        if (focus.sequences < MatchLabSequences.MIN_SEQUENCES
                || other.sequences < MatchLabSequences.MIN_SEQUENCES) {
            return new Gap(focus, other, Double.NaN, Double.NaN, Double.NaN,
                    "Outcome gap withheld: " + focus.team + " " + focus.sequences
                            + " and " + other.team + " " + other.sequences
                            + " sequences — at least " + MatchLabSequences.MIN_SEQUENCES
                            + " each are needed before a per-sequence read means anything.",
                    "Ergebnislücke zurückgehalten: " + focus.team + " " + focus.sequences
                            + " und " + other.team + " " + other.sequences
                            + " Sequenzen — je mindestens " + MatchLabSequences.MIN_SEQUENCES
                            + " nötig, bevor ein Wert pro Sequenz etwas bedeutet.");
        }
        if (!focus.xgComplete() || !other.xgComplete()
                || Double.isNaN(focus.xgPerSequence())
                || Double.isNaN(other.xgPerSequence())) {
            return new Gap(focus, other, Double.NaN, Double.NaN, Double.NaN,
                    "Outcome gap withheld: not every ending shot carries provider xG "
                            + "(" + focus.team + " " + focus.xgSequences + "/" + focus.shotSequences
                            + ", " + other.team + " " + other.xgSequences + "/" + other.shotSequences
                            + "), so a per-sequence xG comparison would compare missing data. "
                            + "Next: a StatsBomb-covered match or your own xG import.",
                    "Ergebnislücke zurückgehalten: nicht jeder Schuss trägt Anbieter-xG "
                            + "(" + focus.team + " " + focus.xgSequences + "/" + focus.shotSequences
                            + ", " + other.team + " " + other.xgSequences + "/" + other.shotSequences
                            + "), ein xG-Vergleich pro Sequenz würde fehlende Daten vergleichen. "
                            + "Nächster Schritt: ein StatsBomb-Spiel oder eigener xG-Import.");
        }
        double gap = focus.xgPerSequence() - other.xgPerSequence();
        double focusTerm = varianceOf(perSequenceXg(r.focusSequences)) / focus.sequences;
        double otherTerm = varianceOf(perSequenceXg(r.otherSequences)) / other.sequences;
        double se = Math.sqrt(focusTerm + otherTerm);
        // Welch-Satterthwaite degrees of freedom for the t critical value.
        double dfDenominator = focusTerm * focusTerm / (focus.sequences - 1)
                + otherTerm * otherTerm / (other.sequences - 1);
        double df = dfDenominator == 0.0 ? Double.NaN
                : (focusTerm + otherTerm) * (focusTerm + otherTerm) / dfDenominator;
        return new Gap(focus, other, gap, se, tCritical(df) * se, null, null);
    }

    /** Per-sequence ending-shot xG; 0 for a sequence that never shot. Only
     *  called when xG coverage is complete, so no shot is silently zeroed. */
    private static List<Double> perSequenceXg(List<MatchLabSequences.Sequence> seqs) {
        List<Double> out = new ArrayList<>();
        for (MatchLabSequences.Sequence s : seqs) {
            out.add(Double.isNaN(s.shotXg) ? 0.0 : s.shotXg);
        }
        return out;
    }

    private static double varianceOf(List<Double> values) {
        if (values.size() < 2) return 0.0;
        double mean = 0.0;
        for (double v : values) mean += v;
        mean /= values.size();
        double ss = 0.0;
        for (double v : values) ss += (v - mean) * (v - mean);
        return ss / (values.size() - 1);
    }

    /**
     * Guided outcome mission: predict which team's sequences created more
     * chance value, reveal the per-sequence read with its noise band, then
     * explain. The worked example teaches the metric before the attempt;
     * the reveal always ends in a named next step, never a dead end.
     */
    static MatchLabSequences.Mission outcomeMission(MatchLabSequences.Report r,
                                                    boolean german) {
        Gap g = gapOf(r);
        List<String> options = new ArrayList<>();
        options.add(german ? r.focusTeam + " pro Sequenz vorne"
                : r.focusTeam + " ahead per sequence");
        options.add(german ? "Ausgeglichen — innerhalb des Rauschens"
                : "Even — inside the noise");
        options.add(german ? r.otherTeam + " pro Sequenz vorne"
                : r.otherTeam + " ahead per sequence");
        int answer = -1;
        String reveal;
        if (g.withheld) {
            reveal = g.line(german);
        } else {
            answer = g.withinNoise() ? 1 : (g.gap > 0 ? 0 : 2);
            reveal = g.focus.line(german) + " " + g.other.line(german) + " "
                    + g.line(german) + " "
                    + (german
                            ? "Nächster Schritt: öffne die längsten Sequenzen auf der Tafel "
                                    + "und prüfe, ob der Wert aus Feldposition oder aus "
                                    + "Schussauswahl kam."
                            : "Next step: open the longest sequences on the board and "
                                    + "check whether the value came from field position "
                                    + "or from shot selection.");
        }
        return new MatchLabSequences.Mission("matchlab-sequence-outcome",
                german ? "Welche Sequenzen erzeugten mehr Chancenwert pro Sequenz? "
                                + "Lege dich fest, dann prüfe."
                        : "Whose sequences created more chance value per sequence? "
                                + "Commit, then check.",
                german ? "Beispiel: 0,05 xG pro Sequenz heißt, zwanzig Sequenzen "
                                + "ergeben zusammen etwa 1,0 xG an Endschüssen. "
                                + "Territorium ohne Endschuss zählt hier null — "
                                + "genau das trennt Wert von bloßem Ballbesitz."
                        : "Worked example: 0.05 xG per sequence means twenty "
                                + "sequences add up to about 1.0 xG of ending shots. "
                                + "Territory with no ending shot counts zero here — "
                                + "that is what separates value from mere possession.",
                options, answer, reveal, r,
                MatchLabSequences.Mission.STAGE_GUIDED, german);
    }

    /** Explain, worked example and next step for the outcome read, EN/DE. */
    static String guidedLine(MatchLabSequences.Report r, boolean german) {
        Gap g = gapOf(r);
        String explain = german
                ? "Erklärung: der Ergebniswert zählt nur, womit eine Sequenz endete — "
                        + "Anbieter-xG des Endschusses, xT-Gewinn und VAEP, wo die Daten "
                        + "sie tragen; Fehlendes wird zurückgehalten, nicht geschätzt."
                : "Explain: outcome value counts only what a sequence ended with — "
                        + "ending-shot provider xG, xT gained and VAEP where the data "
                        + "carries them; anything missing is withheld, not estimated.";
        String example = german
                ? "Beispiel: eine Sequenz, die mit einem 0,30-xG-Schuss endet, ist "
                        + "mehr wert als drei Sequenzen, die im letzten Drittel versanden."
                : "Example: one sequence ending in a 0.30 xG shot is worth more "
                        + "than three sequences that die in the final third.";
        String next = g.withheld
                ? (german ? "Nächster Schritt steht in der Zurückhaltung oben."
                        : "Next step is named in the withholding above.")
                : (german ? "Nächster Schritt: vergleiche die längsten Sequenzen beider "
                                + "Teams auf der Tafel und sage voraus, welche den "
                                + "höheren Endwert hatte, bevor du ihn aufdeckst."
                        : "Next step: compare both teams' longest sequences on the "
                                + "board and predict which carried the higher ending "
                                + "value before you reveal it.");
        return explain + " " + example + " " + next;
    }

    /**
     * Two-sided 95% t critical value for the given degrees of freedom
     * (Cornish-Fisher expansion around z = 1.959964; within ~0.003 of the
     * tabulated value at df >= 9, the thinnest sample the gap admits).
     * NaN or infinite df (degenerate sample) falls back to z, where the
     * band is 0 anyway and no verdict is claimed.
     */
    static double tCritical(double df) {
        double z = 1.959964;
        if (Double.isNaN(df) || Double.isInfinite(df) || df <= 0) return z;
        double z3 = z * z * z;
        return z + (z3 + z) / (4.0 * df)
                + (5.0 * z3 * z * z + 16.0 * z3 + 3.0 * z) / (96.0 * df * df);
    }

    static String fmt(double v) {
        return fmt(v, false);
    }

    /** Three decimals, German decimal comma when {@code german}. */
    static String fmt(double v, boolean german) {
        if (Double.isNaN(v)) return "—";
        String out = String.format(Locale.ROOT, "%.3f", v);
        return german ? out.replace('.', ',') : out;
    }

    private static String signed(double v, boolean german) {
        return (v >= 0 ? "+" : "-") + fmt(Math.abs(v), german);
    }
}
