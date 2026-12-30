package com.pitchcraft.coach;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
/**
 * Event-data metrics for {@link GuidedMatchAnalysis} (god-file split,
 * fix-all lane 5 2026-12-24): territory, xG, pressing, transitions,
 * sequences and the xT line, moved verbatim. GuidedMatchAnalysis keeps
 * delegating wrappers with the original signatures, so no caller changed.
 */
final class GuidedMatchMetrics {
    private GuidedMatchMetrics() { }

    /** [final-third located actions, located actions] for a team: the n behind territoryShare. */
    static int[] territoryCounts(List<StatsBombStore.Event> events, String team) {
        int located = 0;
        int finalThird = 0;
        if (events != null) {
            for (StatsBombStore.Event e : events) {
                if (e == null || team == null || !team.equals(e.team) || !e.hasLocation()) continue;
                if (!isTerritoryAction(e.type)) continue;
                located++;
                if (e.x >= 80.0) finalThird++;
            }
        }
        return new int[]{finalThird, located};
    }

    /** Share of a team's located Pass/Carry/Ball Receipt/Shot actions in the final third. */
    static double territoryShare(List<StatsBombStore.Event> events, String team) {
        int located = 0;
        int finalThird = 0;
        if (events != null) {
            for (StatsBombStore.Event e : events) {
                if (e == null || team == null || !team.equals(e.team) || !e.hasLocation()) continue;
                if (!isTerritoryAction(e.type)) continue;
                located++;
                if (e.x >= 80.0) finalThird++;
            }
        }
        return located == 0 ? 0.0 : (double) finalThird / located;
    }

    private static boolean isTerritoryAction(String type) {
        return "Pass".equals(type) || "Carry".equals(type) || "Shot".equals(type)
                || (type != null && type.startsWith("Ball Receipt"));
    }

    static double xg(List<StatsBombStore.Event> events, String team) {
        double total = 0;
        for (StatsBombStore.MapPoint p : StatsBombStore.shotMap(events, team)) total += p.xg;
        return total;
    }

    static double setPieceXg(List<StatsBombStore.Event> events, String team) {
        double total = 0;
        for (StatsBombAnalysis.SetPieceGroup g : StatsBombAnalysis.setPieceGroups(events, team)) {
            total += g.xg;
        }
        return total;
    }

    static String setPieceLine(StatsBombStore.Match data, String team) {
        return setPieceLine(data, team, false);
    }

    /**
     * German form: group readings already carry the unknown-xG exclusion
     * and reliability grade in DE; the empty case is stated, not zeroed.
     */
    static String setPieceLine(StatsBombStore.Match data, String team, boolean german) {
        List<StatsBombAnalysis.SetPieceGroup> groups =
                StatsBombAnalysis.setPieceGroups(data.events, team);
        if (groups.isEmpty()) {
            return german
                    ? team + " hatte in dieser Datei keine Ereignisse aus"
                            + " Standardsituationen-Spielmustern."
                    : team + " had no set-piece play-pattern events in this file.";
        }
        StringBuilder sb = new StringBuilder(team)
                .append(german ? " Standardsituationen: " : " set pieces: ");
        for (int i = 0; i < groups.size() && i < 3; i++) {
            if (i > 0) sb.append(" ");
            sb.append(groups.get(i).reading(german));
        }
        return sb.toString();
    }

    static double pressingScore(List<StatsBombStore.Event> events, String team) {
        Double wins = OutcomeCheck.observe(OutcomeCheck.Metric.FINAL_THIRD_WINS, events, team);
        return StatsBombAnalysis.pressingTriggers(events, team).size()
                + (wins == null ? 0 : wins.doubleValue());
    }

    /** Shots within 15s after the same team's recovery/interception. Event-sequence proxy. */
    static int transitionShots(List<StatsBombStore.Event> events, String team) {
        if (events == null || team == null) return 0;
        List<StatsBombStore.Event> ordered = StatsBombAnalysis.ordered(events);
        int count = 0;
        for (int i = 0; i < ordered.size(); i++) {
            StatsBombStore.Event shot = ordered.get(i);
            if (shot == null || !"Shot".equals(shot.type) || !team.equals(shot.team)) continue;
            int shotAt = StatsBombAnalysis.timeSeconds(shot);
            for (int j = i - 1; j >= 0; j--) {
                StatsBombStore.Event prev = ordered.get(j);
                if (prev == null) continue;
                int delta = shotAt - StatsBombAnalysis.timeSeconds(prev);
                if (delta > 15) break;
                if (team.equals(prev.team)
                        && ("Ball Recovery".equals(prev.type) || "Interception".equals(prev.type))) {
                    count++;
                    break;
                }
            }
        }
        return count;
    }

    static int goals(List<StatsBombStore.Event> events, String team) {
        int n = 0;
        if (events != null) {
            for (StatsBombStore.Event e : events) {
                if (e != null && team != null && team.equals(e.team) && StatsBombStore.isGoal(e)) n++;
            }
        }
        return n;
    }

    /** Longest consecutive same-team pass/receipt/carry run. Labelled proxy wherever shown. */
    static String sequenceSummary(List<StatsBombStore.Event> events, String team) {
        int longest = 0;
        int current = 0;
        int sequences = 0;
        if (events != null) {
            for (StatsBombStore.Event e : StatsBombAnalysis.ordered(events)) {
                boolean inSequence = e != null && team != null && team.equals(e.team)
                        && ("Pass".equals(e.type) || "Carry".equals(e.type)
                        || (e.type != null && e.type.startsWith("Ball Receipt")));
                if (inSequence) {
                    if (current == 0) sequences++;
                    current++;
                    longest = Math.max(longest, current);
                } else {
                    current = 0;
                }
            }
        }
        return team + " longest consecutive-event sequence " + longest
                + " actions across " + sequences + " sequences.";
    }

    /**
     * D-07: team xT under the pooled grid over every imported match
     * (this match included when the caller pool lacks it); refuses with
     * pooled counts below the floors instead of fitting one match.
     * English surface kept for existing callers; guided callers pass the
     * UI language so the coverage denominator reads EN or DE.
     */
    static String xtLine(StatsBombStore.Match data, String home, String away,
                                 List<StatsBombStore.Match> pool) {
        return xtLine(data, home, away, pool, false);
    }

    static String xtLine(StatsBombStore.Match data, String home, String away,
                                 List<StatsBombStore.Match> pool, boolean german) {
        List<StatsBombStore.Match> fitPool = new ArrayList<>();
        if (pool != null) fitPool.addAll(pool);
        boolean present = false;
        for (StatsBombStore.Match m : fitPool) {
            if (m != null && m.id == data.id && data.id != 0) present = true;
        }
        if (!present) fitPool.add(data);
        ExpectedThreat.Fit fit = ExpectedThreat.fitPooled(fitPool);
        String coverage = xtCoverageLine(data.events, home, away, german, fit);
        if (!fit.available) {
            if (german) {
                return "Team-xT nicht verfügbar: gepoolte Daten unter den "
                        + "Mindestwerten (" + fit.fitActions + " Aktionen, "
                        + fit.fitShots + " Schüsse mit Anbieter-xG aus "
                        + fit.fitMatches + " Spielen) — kein Wert geschätzt. "
                        + coverage;
            }
            return fit.unavailableReason + " " + coverage;
        }
        String totals = german
                ? "Team-xT (" + fitLabelDe(fit) + "): " + home + " "
                        + GuidedMatchAnalysis.fmt(ExpectedThreat.teamXt(fit, data.events, home))
                        + ", " + away + " "
                        + GuidedMatchAnalysis.fmt(ExpectedThreat.teamXt(fit, data.events, away)) + "."
                : "Team xT (" + fit.fitLabel() + "): " + home + " "
                        + GuidedMatchAnalysis.fmt(ExpectedThreat.teamXt(fit, data.events, home))
                        + ", " + away + " "
                        + GuidedMatchAnalysis.fmt(ExpectedThreat.teamXt(fit, data.events, away)) + ".";
        return totals + " " + coverage;
    }

    /** German mirror of ExpectedThreat.Fit.fitLabel counts (label itself is EN-only). */
    private static String fitLabelDe(ExpectedThreat.Fit fit) {
        return fit.fitMatches > 1
                ? "Raster aus " + fit.fitMatches + " importierten Spielen gepoolt ("
                        + fit.fitActions + " Aktionen, " + fit.fitShots
                        + " xG-Schüsse, geglättet)."
                : "Raster nur aus diesem einen Spiel angepasst (" + fit.fitActions
                        + " Aktionen, " + fit.fitShots + " xG-Schüsse, geglättet)"
                        + " — beschreibend lesen, nicht spielübergreifend vergleichbar.";
    }

    // ------------------------------------------------ xT coverage denominator

    /** Same comparability gate as VaepXtCoverage (data lane 29 Dec 2026). */
    static final double XT_COMPARABLE_COVERAGE = 0.90;
    static final int XT_MIN_ELIGIBLE = 50;

    /**
     * Per-team xT denominator for this match: eligible pass/carry/shot
     * actions, how many carry complete data to be valued, and why the
     * rest cannot be. Fit-independent data completeness; a valued count
     * additionally needs an available grid (see xtCoverageLine). Missing
     * actions are never imputed or silently treated as zero here — the
     * line below states the denominator beside every total. Definitions
     * mirror ExpectedThreat.isValued: located action, end point for a
     * completed pass/carry, provider xG for a shot; an incomplete pass
     * is valued from its start zone alone.
     */
    static final class XtCoverage {
        final int eligible;
        final int complete;
        final int noLocation;
        final int missingEnd;
        final int shotMissingXg;
        /** Valued total under the fit; 0 when no fit was supplied. */
        final double total;
        /** Mean |valued action| under the fit; NaN when none valued. */
        final double meanAbsValued;

        XtCoverage(int eligible, int complete, int noLocation,
                   int missingEnd, int shotMissingXg) {
            this(eligible, complete, noLocation, missingEnd, shotMissingXg,
                    0.0, Double.NaN);
        }

        XtCoverage(int eligible, int complete, int noLocation,
                   int missingEnd, int shotMissingXg,
                   double total, double meanAbsValued) {
            this.eligible = eligible;
            this.complete = complete;
            this.noLocation = noLocation;
            this.missingEnd = missingEnd;
            this.shotMissingXg = shotMissingXg;
            this.total = total;
            this.meanAbsValued = meanAbsValued;
        }

        int missing() {
            return eligible - complete;
        }

        /**
         * Missing actions x mean |valued action|: a sensitivity scale
         * only, never a confidence interval, bound or correction.
         * NaN when no valued action exists to scale from.
         */
        double sensitivity() {
            return Double.isFinite(meanAbsValued)
                    ? missing() * meanAbsValued : Double.NaN;
        }

        double share() {
            return eligible == 0 ? 0.0 : (double) complete / eligible;
        }

        boolean comparableSide() {
            return eligible >= XT_MIN_ELIGIBLE && share() >= XT_COMPARABLE_COVERAGE;
        }
    }

    static XtCoverage xtCoverage(List<StatsBombStore.Event> events, String team) {
        return xtCoverage(null, events, team);
    }

    static XtCoverage xtCoverage(ExpectedThreat.Fit fit,
                                 List<StatsBombStore.Event> events, String team) {
        int eligible = 0;
        int complete = 0;
        int noLocation = 0;
        int missingEnd = 0;
        int shotMissingXg = 0;
        double total = 0.0;
        double absSum = 0.0;
        int valuedForScale = 0;
        if (events != null && team != null) {
            for (StatsBombStore.Event e : events) {
                if (e == null || !team.equals(e.team)) continue;
                boolean shot = "Shot".equals(e.type);
                boolean move = "Carry".equals(e.type) || "Pass".equals(e.type);
                if (!shot && !move) continue;
                eligible++;
                if (!e.hasLocation() || !Double.isFinite(e.x) || !Double.isFinite(e.y)) {
                    noLocation++;
                } else if (shot) {
                    if (e.xg != null && Double.isFinite(e.xg) && e.xg.doubleValue() > 0.0) {
                        complete++;
                    } else {
                        shotMissingXg++;
                    }
                } else if ("Pass".equals(e.type) && !StatsBombStore.isCompletePass(e)) {
                    complete++;
                } else if (e.endX != null && e.endY != null
                        && Double.isFinite(e.endX) && Double.isFinite(e.endY)) {
                    complete++;
                } else {
                    missingEnd++;
                }
            }
        }
        if (fit != null && fit.available && events != null && team != null) {
            for (StatsBombStore.Event e : events) {
                if (e == null || !team.equals(e.team)
                        || !ExpectedThreat.isValued(fit, e)) continue;
                double v = ExpectedThreat.valueOf(fit, e);
                total += v;
                absSum += Math.abs(v);
                valuedForScale++;
            }
        }
        return new XtCoverage(eligible, complete, noLocation, missingEnd,
                shotMissingXg, total,
                valuedForScale == 0 ? Double.NaN : absSum / valuedForScale);
    }

    static boolean xtComparable(XtCoverage home, XtCoverage away) {
        return home != null && away != null
                && home.comparableSide() && away.comparableSide();
    }

    /**
     * Guided coverage reading EN+DE: denominator per team, missing-reason
     * breakdown, comparability verdict and the next check. When the grid
     * was refused nothing was valued, so the complete-data count is
     * labelled as such instead of dressed up as valued actions.
     */
    static String xtCoverageLine(List<StatsBombStore.Event> events, String home,
                                 String away, boolean german, boolean fitAvailable) {
        return xtCoverageLine(events, home, away, german, null, fitAvailable);
    }

    static String xtCoverageLine(List<StatsBombStore.Event> events, String home,
                                 String away, boolean german,
                                 ExpectedThreat.Fit fit) {
        return xtCoverageLine(events, home, away, german, fit,
                fit != null && fit.available);
    }

    private static String xtCoverageLine(List<StatsBombStore.Event> events,
                                         String home, String away,
                                         boolean german,
                                         ExpectedThreat.Fit fit,
                                         boolean fitAvailable) {
        XtCoverage h = xtCoverage(fit, events, home);
        XtCoverage a = xtCoverage(fit, events, away);
        if (german) {
            StringBuilder sb = new StringBuilder("xT-Abdeckung: ");
            sb.append(sideDe(home, h, fitAvailable)).append(", ")
                    .append(sideDe(away, a, fitAvailable)).append(". ");
            sb.append(missingDe(home, h)).append(missingDe(away, a));
            if (!fitAvailable) {
                sb.append("Vergleich zurückgehalten, bis ein Raster angepasst "
                        + "werden kann. Nächster Check: mehr StatsBomb-Spiele "
                        + "importieren, dann Abdeckung erneut lesen.");
            } else if (xtComparable(h, a)) {
                sb.append("Team-xT-Summen sind vergleichbar (beide Teams "
                        + "mindestens 90 % bewertet bei mindestens "
                        + XT_MIN_ELIGIBLE + " geeigneten Aktionen). ");
                sb.append(gapDe(h, a));
                sb.append("Nächster Check: xG und VAEP daneben lesen, "
                        + "bevor du die Lücke deutest.");
            } else {
                sb.append("Team-xT-Summen sind NICHT vergleichbar — nicht "
                        + "rangieren (Vergleich braucht beide Teams bei "
                        + "mindestens 90 % bewertet und mindestens "
                        + XT_MIN_ELIGIBLE + " geeigneten Aktionen). ");
                sb.append(gapDe(h, a));
                sb.append("Nächster Check: vollständigeren Export "
                        + "besorgen oder fehlende Endpunkte/xG klären, "
                        + "dann erneut lesen.");
            }
            return sb.toString();
        }
        StringBuilder sb = new StringBuilder("xT coverage: ");
        sb.append(sideEn(home, h, fitAvailable)).append(", ")
                .append(sideEn(away, a, fitAvailable)).append(". ");
        sb.append(missingEn(home, h)).append(missingEn(away, a));
        if (!fitAvailable) {
            sb.append("Comparison withheld until a grid can be fitted. "
                    + "Next check: import more StatsBomb matches, then "
                    + "re-read coverage.");
        } else if (xtComparable(h, a)) {
            sb.append("Team xT totals are comparable (both teams at least "
                    + "90% valued on at least " + XT_MIN_ELIGIBLE
                    + " eligible actions). ");
            sb.append(gapEn(h, a));
            sb.append("Next check: read xG and VAEP alongside before "
                    + "acting on the gap.");
        } else {
            sb.append("Team xT totals are NOT comparable — do not rank "
                    + "(comparison needs both teams at least 90% valued on "
                    + "at least " + XT_MIN_ELIGIBLE + " eligible actions). ");
            sb.append(gapEn(h, a));
            sb.append("Next check: get a complete export or resolve the "
                    + "missing end points/xG, then re-read.");
        }
        return sb.toString();
    }

    // One decimal, never integer-rounded: 89.6% must not read 90%
    // beside a NOT-comparable verdict (same rule as VaepXtCoverage).
    private static String pct(double share, boolean german) {
        String out = String.format(Locale.US, "%.1f", share * 100.0);
        return german ? out.replace('.', ',') : out;
    }

    private static String fmt2(double v, boolean german) {
        String out = String.format(Locale.US, "%.2f", v);
        return german ? out.replace('.', ',') : out;
    }

    /**
     * Team-total gap against the combined missing-action sensitivity
     * scale. Coverage comparability alone never separated the totals:
     * a gap inside the combined scale is not honestly separable on
     * missing actions alone; outside it is still not proof (the scale
     * is not a bound; model/sampling uncertainty is unshown). No
     * valued-action mean on a side = unscalable, stated, not hidden.
     */
    private static String gapEn(XtCoverage h, XtCoverage a) {
        double sh = h.sensitivity();
        double sa = a.sensitivity();
        if (!Double.isFinite(sh) || !Double.isFinite(sa)) {
            return "The team-total gap cannot be scaled against missing "
                    + "actions here (no valued-action mean on a side), so "
                    + "the team order is not separable on this line. ";
        }
        double gap = Math.abs(h.total - a.total);
        double scale = sh + sa;
        return "Gap " + fmt2(gap, false)
                + " against a combined missing-action sensitivity scale of "
                + fmt2(scale, false)
                + " (missing x mean |valued action|; not a confidence "
                + "interval or bound, and missing shots are not "
                + "exchangeable with the mean valued action, so the scale "
                + "can understate them): "
                + (gap <= scale
                        ? "inside that scale, so the team order is not "
                                + "honestly separable on missing actions "
                                + "alone. "
                        : "outside that scale, which is still not proof: "
                                + "model and sampling uncertainty are "
                                + "unshown. ");
    }

    private static String gapDe(XtCoverage h, XtCoverage a) {
        double sh = h.sensitivity();
        double sa = a.sensitivity();
        if (!Double.isFinite(sh) || !Double.isFinite(sa)) {
            return "Die Lücke der Team-Summen lässt sich hier nicht gegen "
                    + "fehlende Aktionen skalieren (kein Mittel bewerteter "
                    + "Aktionen auf einer Seite), also ist die Reihenfolge "
                    + "auf dieser Zeile nicht trennbar. ";
        }
        double gap = Math.abs(h.total - a.total);
        double scale = sh + sa;
        return "Lücke " + fmt2(gap, true)
                + " gegen eine kombinierte Sensitivitätsskala fehlender "
                + "Aktionen von " + fmt2(scale, true)
                + " (fehlende x Mittel |bewertete Aktion|; kein "
                + "Konfidenzintervall und keine Schranke, und fehlende "
                + "Schüsse sind nicht mit der mittleren bewerteten Aktion "
                + "austauschbar, die Skala kann sie also unterschätzen): "
                + (gap <= scale
                        ? "innerhalb dieser Skala, also ist die "
                                + "Reihenfolge allein über fehlende "
                                + "Aktionen nicht ehrlich trennbar. "
                        : "außerhalb dieser Skala, was trotzdem kein "
                                + "Beweis ist: Modell- und "
                                + "Stichprobenunsicherheit bleiben "
                                + "ungezeigt. ");
    }

    private static String sideEn(String team, XtCoverage c, boolean fitAvailable) {
        String pct = pct(c.share(), false);
        return fitAvailable
                ? team + " valued " + c.complete + "/" + c.eligible
                        + " eligible actions (" + pct + "%)"
                : team + " data-complete " + c.complete + "/" + c.eligible
                        + " eligible actions (" + pct + "%), 0 valued (no grid)";
    }

    private static String sideDe(String team, XtCoverage c, boolean fitAvailable) {
        String pct = pct(c.share(), true);
        return fitAvailable
                ? team + " bewertet " + c.complete + "/" + c.eligible
                        + " geeignete Aktionen (" + pct + " %)"
                : team + " datenvollständig " + c.complete + "/" + c.eligible
                        + " geeignete Aktionen (" + pct + " %), 0 bewertet (kein Raster)";
    }

    private static String missingEn(String team, XtCoverage c) {
        if (c.noLocation + c.missingEnd + c.shotMissingXg == 0) return "";
        return team + " missing: " + c.noLocation + " without location, "
                + c.missingEnd + " without end point, " + c.shotMissingXg
                + " shots without provider xG. ";
    }

    private static String missingDe(String team, XtCoverage c) {
        if (c.noLocation + c.missingEnd + c.shotMissingXg == 0) return "";
        return team + " fehlt: " + c.noLocation + " ohne Position, "
                + c.missingEnd + " ohne Endpunkt, " + c.shotMissingXg
                + " Schüsse ohne Anbieter-xG. ";
    }

}
