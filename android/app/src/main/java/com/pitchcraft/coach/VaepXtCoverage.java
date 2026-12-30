package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * VAEP/xT partial-coverage audit (data lane, 29 Dec 2026).
 *
 * <p>What was missing: both models already refuse when they are too thin
 * overall (xT pooled-fit floors in {@link ExpectedThreat}, VAEP action and
 * coverage floors in {@link VaepModel}), but neither surface stated the
 * denominator for <i>this</i> match. A team xT total summed only the
 * actions that could be valued and silently treated the rest as zero —
 * including shots with no provider xG, which were penalised as if their
 * xG were exactly 0 — and a VAEP headline quoted one coverage percent
 * with no skipped-action breakdown. Two teams can therefore look apart
 * only because one team's export is missing more end points.
 *
 * <p>This audit makes partial coverage explicit and gates the comparison,
 * never the arithmetic: per team it counts eligible pass/carry/shot
 * actions, how many were actually valued, and why the rest were not (no
 * location, no end point, shot without provider xG); for VAEP it counts
 * converted versus eligible on-ball events with the skipped breakdown
 * (off-ball/admin events are excluded from the denominator by design and
 * named as such). Team xT totals are called comparable only when both
 * teams clear {@link #COMPARABLE_COVERAGE} on at least
 * {@link #MIN_ELIGIBLE} eligible actions; below that the reading says
 * do-not-rank and gives a sensitivity scale (missing actions times the
 * mean absolute valued action). That scale is not a confidence interval
 * and not a correction: missing actions are never imputed, and their
 * true values could be larger or of either sign. Pure Java, EN+DE
 * guided reading.
 */
final class VaepXtCoverage {

    /** Both teams must value at least this share of eligible xT actions. */
    static final double COMPARABLE_COVERAGE = 0.90;
    /** Eligible xT actions per team before a comparison means anything. */
    static final int MIN_ELIGIBLE = 50;
    /** VAEP conversion at/above this reads as strong coverage. */
    static final double VAEP_STRONG_COVERAGE = 0.90;

    private VaepXtCoverage() {
    }

    /** One team's xT denominator for one match. */
    static final class XtCoverage {
        final String team;
        final boolean fitAvailable;
        final int eligible;
        final int valued;
        final int noLocation;
        /** Present but off-pitch start/end: never clamped into a zone. */
        final int invalidLocation;
        final int missingEnd;
        final int shotMissingXg;
        /** Complete actions not valued because no xT grid is fitted. */
        final int unvaluedNoFit;
        /** Sum over valued actions only; missing actions add nothing. */
        final double total;
        /** Mean |value| over valued actions; NaN when none were valued. */
        final double meanAbsValued;

        XtCoverage(String team, boolean fitAvailable, int eligible, int valued,
                   int noLocation, int missingEnd, int shotMissingXg,
                   double total, double meanAbsValued) {
            this(team, fitAvailable, eligible, valued, noLocation, 0, missingEnd,
                    shotMissingXg, 0, total, meanAbsValued);
        }

        XtCoverage(String team, boolean fitAvailable, int eligible, int valued,
                   int noLocation, int invalidLocation, int missingEnd,
                   int shotMissingXg,
                   int unvaluedNoFit, double total, double meanAbsValued) {
            this.team = team;
            this.fitAvailable = fitAvailable;
            this.eligible = eligible;
            this.valued = valued;
            this.noLocation = noLocation;
            this.invalidLocation = invalidLocation;
            this.missingEnd = missingEnd;
            this.shotMissingXg = shotMissingXg;
            this.unvaluedNoFit = unvaluedNoFit;
            this.total = total;
            this.meanAbsValued = meanAbsValued;
        }

        int missing() {
            return eligible - valued;
        }

        double coverage() {
            return eligible == 0 ? 0.0 : (double) valued / eligible;
        }

        /**
         * Plausible swing scale if the missing actions behaved like the
         * valued ones. NaN when it cannot be scaled (nothing valued).
         * A sensitivity scale only — not an interval, not a correction.
         */
        double sensitivity() {
            if (missing() == 0) return 0.0;
            return Double.isFinite(meanAbsValued)
                    ? missing() * meanAbsValued : Double.NaN;
        }

        boolean comparableSide() {
            return fitAvailable && eligible >= MIN_ELIGIBLE
                    && coverage() >= COMPARABLE_COVERAGE;
        }
    }

    /** VAEP conversion denominator for one match (counts only). */
    static final class VaepCoverage {
        final int supplied;
        final int excluded;
        final int eligible;
        final int converted;
        final int skippedNoLocation;
        final int skippedInvalidLocation;
        final int skippedUnknown;
        final int skippedNoTeam;
        final double coverage;

        VaepCoverage(VaepModel.Conversion c) {
            this.supplied = c.supplied;
            this.excluded = c.excluded;
            this.eligible = c.eligible;
            this.converted = c.actions.size();
            this.skippedNoLocation = c.skippedNoLocation;
            this.skippedInvalidLocation = c.skippedInvalidLocation;
            this.skippedUnknown = c.skippedUnknown;
            this.skippedNoTeam = c.skippedNoTeam;
            this.coverage = c.coverage;
        }
    }

    static XtCoverage xtCoverage(ExpectedThreat.Fit fit,
                                 List<StatsBombStore.Event> events,
                                 String team) {
        int eligible = 0;
        int valued = 0;
        int noLocation = 0;
        int invalidLocation = 0;
        int missingEnd = 0;
        int shotMissingXg = 0;
        int unvaluedNoFit = 0;
        double total = 0.0;
        double absSum = 0.0;
        if (events != null && team != null) {
            for (StatsBombStore.Event e : events) {
                if (e == null || !team.equals(e.team)) continue;
                boolean shot = "Shot".equals(e.type);
                boolean pass = "Pass".equals(e.type);
                boolean carry = "Carry".equals(e.type);
                if (!shot && !pass && !carry) continue;
                eligible++;
                if (!e.hasLocation()
                        || !Double.isFinite(e.x) || !Double.isFinite(e.y)) {
                    noLocation++;
                    continue;
                }
                if (!VaepModel.onPitch(e.x, e.y)) {
                    invalidLocation++;
                    continue;
                }
                if (shot && (e.xg == null || !Double.isFinite(e.xg)
                        || e.xg.doubleValue() <= 0.0
                        || e.xg.doubleValue() > 1.0)) {
                    // Provider xG absent/unusable is unknown, never a
                    // recorded 0 and never clamped to 1.
                    shotMissingXg++;
                    continue;
                }
                boolean needsEnd = carry
                        || (pass && StatsBombStore.isCompletePass(e));
                if (needsEnd && (e.endX == null || e.endY == null
                        || !Double.isFinite(e.endX)
                        || !Double.isFinite(e.endY))) {
                    missingEnd++;
                    continue;
                }
                if (needsEnd && !VaepModel.onPitch(e.endX, e.endY)) {
                    invalidLocation++;
                    continue;
                }
                if (fit == null || !fit.available) {
                    // Complete but unvalued: count it, so the missing
                    // breakdown still sums to eligible - valued.
                    unvaluedNoFit++;
                    continue;
                }
                double v = ExpectedThreat.valueOf(fit, e);
                valued++;
                total += v;
                absSum += Math.abs(v);
            }
        }
        return new XtCoverage(team == null ? "" : team,
                fit != null && fit.available, eligible, valued, noLocation,
                invalidLocation, missingEnd, shotMissingXg, unvaluedNoFit, total,
                valued == 0 ? Double.NaN : absSum / valued);
    }

    static VaepCoverage vaepCoverage(List<StatsBombStore.Event> events) {
        return new VaepCoverage(VaepModel.convert(events));
    }

    /** True only when both teams clear the coverage and size floors. */
    static boolean comparable(XtCoverage a, XtCoverage b) {
        return a != null && b != null
                && a.comparableSide() && b.comparableSide();
    }

    /**
     * Guided EN+DE coverage reading for the xT/VAEP surface: denominators
     * first, verdict second, sensitivity scale and next check last.
     */
    static String reading(ExpectedThreat.Fit fit,
                          List<StatsBombStore.Event> events,
                          String home, String away, boolean german) {
        List<XtCoverage> sides = new ArrayList<>();
        sides.add(xtCoverage(fit, events, home));
        if (away != null && !away.equals(home)) {
            sides.add(xtCoverage(fit, events, away));
        }
        VaepCoverage vaep = vaepCoverage(events);
        boolean twoSides = sides.size() == 2;
        boolean ok = twoSides && comparable(sides.get(0), sides.get(1));
        StringBuilder sb = new StringBuilder();
        if (german) {
            sb.append("Abdeckungsprüfung (Teildaten, ehrlicher Nenner): ");
            for (XtCoverage s : sides) {
                sb.append("xT ").append(teamLabel(s.team, true))
                        .append(" bewertet ").append(s.valued).append("/")
                        .append(s.eligible)
                        .append(" geeignete Pass-/Carry-/Schussaktionen (")
                        .append(pct1(s.coverage(), true)).append(" %; fehlend: ")
                        .append(s.noLocation).append(" ohne Ort, ")
                        .append(s.invalidLocation)
                        .append(" ung\u00fcltig verortet (nie geklemmt), ")
                        .append(s.missingEnd).append(" ohne Endpunkt, ")
                        .append(s.shotMissingXg)
                        .append(" Schüsse ohne verwertbares Anbieter-xG")
                        .append(s.unvaluedNoFit > 0
                                ? ", " + s.unvaluedNoFit
                                        + " vollständig, aber ohne Raster unbewertet"
                                : "")
                        .append("). ");
            }
            if (fit == null || !fit.available) {
                sb.append("Kein xT-Raster angepasst, also wird keine ")
                        .append("xT-Summe gezeigt. ");
            }
            sb.append("VAEP-Umwandlung ").append(vaep.converted).append("/")
                    .append(vaep.eligible)
                    .append(" geeignete Aktionen am Ball (")
                    .append(pct1(vaep.coverage, true)).append(" %; übersprungen: ")
                    .append(vaep.skippedNoLocation).append(" ohne Ort, ")
                    .append(vaep.skippedInvalidLocation)
                    .append(" ung\u00fcltig verortet (nie geklemmt), ")
                    .append(vaep.skippedUnknown).append(" unbekannter Typ, ")
                    .append(vaep.skippedNoTeam).append(" ohne Team; ")
                    .append(vaep.excluded)
                    .append(" Ereignisse ohne Ball/Admin sind planmäßig ")
                    .append("nicht im Nenner). ");
            sb.append(verdictDe(sides, ok, twoSides, vaep));
            sb.append(sensitivityDe(sides));
            sb.append(gapDe(sides));
            sb.append("Vor dem Prüfen vorhersagen: Welches Team verliert ")
                    .append("mehr durch fehlende Aktionen — und würde die ")
                    .append("Reihenfolge kippen, wenn sie zählten? Nächste ")
                    .append("Prüfung: vollständigen Ereignisexport ")
                    .append("importieren oder fehlende Endpunkte/xG beim ")
                    .append("Anbieter klären, dann xG und VAEP daneben lesen, ")
                    .append("bevor aus der Lücke gehandelt wird.");
        } else {
            sb.append("Coverage check (partial data, honest denominator): ");
            for (XtCoverage s : sides) {
                sb.append("xT ").append(teamLabel(s.team, false))
                        .append(" valued ").append(s.valued).append("/")
                        .append(s.eligible)
                        .append(" eligible pass/carry/shot actions (")
                        .append(pct1(s.coverage(), false)).append("%; missing: ")
                        .append(s.noLocation).append(" no location, ")
                        .append(s.invalidLocation)
                        .append(" invalidly located (never clamped), ")
                        .append(s.missingEnd).append(" no end point, ")
                        .append(s.shotMissingXg)
                        .append(" shots without usable provider xG")
                        .append(s.unvaluedNoFit > 0
                                ? ", " + s.unvaluedNoFit
                                        + " complete but unvalued (no grid)"
                                : "")
                        .append("). ");
            }
            if (fit == null || !fit.available) {
                sb.append("No xT grid fitted, so no xT total is shown. ");
            }
            sb.append("VAEP conversion ").append(vaep.converted).append("/")
                    .append(vaep.eligible)
                    .append(" eligible on-ball actions (")
                    .append(pct1(vaep.coverage, false)).append("%; skipped: ")
                    .append(vaep.skippedNoLocation).append(" no location, ")
                    .append(vaep.skippedInvalidLocation)
                    .append(" invalidly located (never clamped), ")
                    .append(vaep.skippedUnknown).append(" unknown type, ")
                    .append(vaep.skippedNoTeam).append(" no team; ")
                    .append(vaep.excluded)
                    .append(" off-ball/admin events are excluded from the ")
                    .append("denominator by design). ");
            sb.append(verdictEn(sides, ok, twoSides, vaep));
            sb.append(sensitivityEn(sides));
            sb.append(gapEn(sides));
            sb.append("Predict before checking: which team loses more to ")
                    .append("missing actions — and would the order flip if ")
                    .append("they counted? Next check: import the complete ")
                    .append("event export or resolve the missing end ")
                    .append("points/xG with the provider, then read xG and ")
                    .append("VAEP alongside before acting on the gap.");
        }
        return sb.toString();
    }

    private static String verdictEn(List<XtCoverage> sides, boolean ok,
                                    boolean twoSides, VaepCoverage vaep) {
        StringBuilder sb = new StringBuilder();
        if (ok) {
            sb.append("Verdict: team xT totals are comparable (both teams ")
                    .append("at least ").append(pct(COMPARABLE_COVERAGE))
                    .append("% valued on at least ").append(MIN_ELIGIBLE)
                    .append(" eligible actions). ");
        } else if (twoSides) {
            sb.append("Verdict: team xT totals are NOT comparable — do ")
                    .append("not rank the teams on this gap (needs both ")
                    .append("teams at least ").append(pct(COMPARABLE_COVERAGE))
                    .append("% valued on at least ").append(MIN_ELIGIBLE)
                    .append(" eligible actions). ");
        } else {
            sb.append("Verdict: one team only, so no team comparison is ")
                    .append("claimed. ");
        }
        if (vaep.converted < VaepModel.MIN_ACTIONS) {
            // A high share of a thin denominator is not strong coverage:
            // the model itself refuses below MIN_ACTIONS converted.
            sb.append("VAEP denominator is thin (").append(vaep.converted)
                    .append(" converted, under the model's ")
                    .append(VaepModel.MIN_ACTIONS)
                    .append("-action floor), so no coverage strength is ")
                    .append("claimed. ");
        } else if (vaep.coverage >= VAEP_STRONG_COVERAGE) {
            sb.append("VAEP coverage is strong. ");
        } else if (vaep.coverage >= VaepModel.MIN_COVERAGE) {
            sb.append("VAEP coverage is partial: the model still values ")
                    .append("the match, but rankings carry extra ")
                    .append("missing-action uncertainty. ");
        } else {
            sb.append("VAEP coverage is below the model's floor, so ")
                    .append("VAEP is withheld rather than estimated. ");
        }
        return sb.toString();
    }

    private static String verdictDe(List<XtCoverage> sides, boolean ok,
                                    boolean twoSides, VaepCoverage vaep) {
        StringBuilder sb = new StringBuilder();
        if (ok) {
            sb.append("Urteil: Die xT-Summen der Teams sind vergleichbar ")
                    .append("(beide Teams mindestens ")
                    .append(pct(COMPARABLE_COVERAGE))
                    .append(" % bewertet bei mindestens ")
                    .append(MIN_ELIGIBLE).append(" geeigneten Aktionen). ");
        } else if (twoSides) {
            sb.append("Urteil: Die xT-Summen der Teams sind NICHT ")
                    .append("vergleichbar — die Teams nicht nach dieser ")
                    .append("Lücke ordnen (nötig: beide Teams mindestens ")
                    .append(pct(COMPARABLE_COVERAGE))
                    .append(" % bewertet bei mindestens ")
                    .append(MIN_ELIGIBLE).append(" geeigneten Aktionen). ");
        } else {
            sb.append("Urteil: Nur ein Team, also wird kein ")
                    .append("Teamvergleich behauptet. ");
        }
        if (vaep.converted < VaepModel.MIN_ACTIONS) {
            sb.append("Der VAEP-Nenner ist dünn (").append(vaep.converted)
                    .append(" umgewandelt, unter der Modellgrenze von ")
                    .append(VaepModel.MIN_ACTIONS)
                    .append(" Aktionen), also wird keine Abdeckungsstärke ")
                    .append("behauptet. ");
        } else if (vaep.coverage >= VAEP_STRONG_COVERAGE) {
            sb.append("Die VAEP-Abdeckung ist stark. ");
        } else if (vaep.coverage >= VaepModel.MIN_COVERAGE) {
            sb.append("Die VAEP-Abdeckung ist teilweise: Das Modell ")
                    .append("bewertet das Spiel noch, aber Ranglisten ")
                    .append("tragen zusätzliche Unsicherheit durch ")
                    .append("fehlende Aktionen. ");
        } else {
            sb.append("Die VAEP-Abdeckung liegt unter der Modellgrenze, ")
                    .append("also wird VAEP zurückgehalten statt ")
                    .append("geschätzt. ");
        }
        return sb.toString();
    }

    private static String sensitivityEn(List<XtCoverage> sides) {
        StringBuilder sb = new StringBuilder("Sensitivity: ");
        boolean first = true;
        for (XtCoverage s : sides) {
            if (!first) sb.append("; ");
            first = false;
            sb.append(teamLabel(s.team, false)).append(' ');
            if (s.missing() == 0) {
                sb.append("no missing xT actions");
            } else if (Double.isFinite(s.sensitivity())) {
                sb.append("missing actions could plausibly swing the ")
                        .append("total by about ±")
                        .append(fmtCoverage(s.sensitivity(), false));
            } else {
                sb.append("swing cannot be scaled (no valued actions)");
            }
        }
        sb.append(" (missing × mean |valued action|; a sensitivity ")
                .append("scale, not a confidence interval and not a ")
                .append("correction — missing actions are not imputed, and ")
                .append("missing shots are not exchangeable with the mean ")
                .append("valued action, so the scale can understate them). ");
        return sb.toString();
    }

    private static String sensitivityDe(List<XtCoverage> sides) {
        StringBuilder sb = new StringBuilder("Sensitivität: ");
        boolean first = true;
        for (XtCoverage s : sides) {
            if (!first) sb.append("; ");
            first = false;
            sb.append(teamLabel(s.team, true)).append(' ');
            if (s.missing() == 0) {
                sb.append("keine fehlenden xT-Aktionen");
            } else if (Double.isFinite(s.sensitivity())) {
                sb.append("fehlende Aktionen könnten die Summe plausibel ")
                        .append("um etwa ±").append(fmtCoverage(s.sensitivity(), true))
                        .append(" verschieben");
            } else {
                sb.append("Verschiebung nicht skalierbar (keine ")
                        .append("bewerteten Aktionen)");
            }
        }
        sb.append(" (fehlend × mittlerer |bewerteter Aktion|; eine ")
                .append("Sensitivitätsskala, kein Konfidenzintervall und ")
                .append("keine Korrektur — fehlende Aktionen werden nicht ")
                .append("eingesetzt, und fehlende Schüsse sind nicht mit der ")
                .append("mittleren bewerteten Aktion austauschbar, also kann ")
                .append("die Skala sie unterschätzen). ");
        return sb.toString();
    }

    /**
     * Team-total gap against the combined missing-action sensitivity
     * scale. Coverage comparability alone never separated the totals:
     * a gap inside the combined scale is not honestly separable on
     * missing actions alone, and a gap outside it is still not proof
     * (the scale is not a bound; model/sampling uncertainty is
     * unquantified here).
     */
    private static String gapEn(List<XtCoverage> sides) {
        if (sides.size() != 2) return "";
        XtCoverage a = sides.get(0);
        XtCoverage b = sides.get(1);
        if (!a.fitAvailable || !b.fitAvailable) return "";
        double gap = Math.abs(a.total - b.total);
        double sa = a.sensitivity();
        double sbScale = b.sensitivity();
        if (!Double.isFinite(sa) || !Double.isFinite(sbScale)) {
            return "Gap check: team xT totals differ by "
                    + fmtCoverage(gap, false)
                    + ", but the missing-action swing cannot be scaled, "
                    + "so the order is not separable here. ";
        }
        double combined = sa + sbScale;
        return "Gap check: team xT totals differ by "
                + fmtCoverage(gap, false)
                + " against a combined missing-action sensitivity scale of "
                + fmtCoverage(combined, false) + " — "
                + (gap <= combined
                        ? "inside that scale, so the team order is not "
                                + "honestly separable on missing actions alone. "
                        : "outside that scale, which is still not proof: "
                                + "the scale is not a bound and model/sampling "
                                + "uncertainty is unquantified here. ");
    }

    private static String gapDe(List<XtCoverage> sides) {
        if (sides.size() != 2) return "";
        XtCoverage a = sides.get(0);
        XtCoverage b = sides.get(1);
        if (!a.fitAvailable || !b.fitAvailable) return "";
        double gap = Math.abs(a.total - b.total);
        double sa = a.sensitivity();
        double sbScale = b.sensitivity();
        if (!Double.isFinite(sa) || !Double.isFinite(sbScale)) {
            return "Lückenprüfung: Die xT-Summen der Teams unterscheiden "
                    + "sich um " + fmtCoverage(gap, true)
                    + ", aber die Verschiebung durch fehlende Aktionen ist "
                    + "nicht skalierbar, also ist die Reihenfolge hier "
                    + "nicht trennbar. ";
        }
        double combined = sa + sbScale;
        return "Lückenprüfung: Die xT-Summen der Teams unterscheiden sich um "
                + fmtCoverage(gap, true)
                + " gegenüber einer kombinierten Sensitivitätsskala "
                + "fehlender Aktionen von " + fmtCoverage(combined, true)
                + " — "
                + (gap <= combined
                        ? "innerhalb dieser Skala, also ist die Teamreihenfolge "
                                + "allein über fehlende Aktionen nicht ehrlich "
                                + "trennbar. "
                        : "außerhalb dieser Skala, was immer noch kein Beweis "
                                + "ist: Die Skala ist keine Schranke und "
                                + "Modell-/Stichprobenunsicherheit ist hier "
                                + "nicht quantifiziert. ");
    }

    /** One-decimal percent, so 89.6% never rounds into the 90% gate. */
    private static String pct1(double coverage, boolean german) {
        String s = String.format(Locale.ROOT, "%.1f", coverage * 100.0);
        return german ? s.replace('.', ',') : s;
    }

    private static String teamLabel(String team, boolean german) {
        return team == null || team.isEmpty()
                ? (german ? "Team" : "Team") : team;
    }

    private static long pct(double coverage) {
        return Math.round(coverage * 100.0);
    }

    private static String fmtCoverage(double v, boolean german) {
        String s = String.format(Locale.ROOT, "%.2f", v);
        return german ? s.replace('.', ',') : s;
    }
}
