package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Training engine (lane 8, 22 Dec 2026): session-load analytics,
 * microcycle load targets, drill selection, progression/regression
 * ladders, and D-Jugend safety constraints — joining what existed in
 * pieces ({@link MatchWeek} sRPE logging + monotony, the periodisation
 * builder, {@link SessionDesignEngine} age bands, {@link DrillLibraryData},
 * {@link DJugendSessionEngine}).
 *
 * <p>Honesty contract: every load threshold is an ASSUMED coaching
 * heuristic, labelled, never medical advice; ACWR evidence is contested
 * and the read says so; drill selection scores fit to stated inputs
 * (objective/age/numbers/minutes), not drill quality; D-Jugend limits
 * restate the app's existing safeguarding line (no health data, refer
 * pain/illness to parents/professionals) plus stated session caps.
 * Pure Java.
 */
final class TrainingEngine {

    private TrainingEngine() {}

    /** sRPE load of one session: minutes x RPE 1..10 (Foster). 0 = not logged. */
    static int sessionLoad(int minutes, int rpe) {
        return minutes > 0 && rpe >= 1 && rpe <= 10 ? minutes * rpe : 0;
    }

    static final class WeekLoad {
        int planned, actual, loggedDays;
        double monotony = Double.NaN, strain = Double.NaN;
        double rampPercentVsPrevious = Double.NaN;
        String line(boolean german) {
            return String.format(Locale.ROOT, german
                    ? "Wochenlast: geplant %d, ist %d (%d Tage protokolliert), Monotonie %s, Strain %s, Änderung zur Vorwoche %s (ASSUMED-Schwellen, keine medizinische Aussage)"
                    : "Week load: planned %d, actual %d (%d days logged), monotony %s, strain %s, change vs previous week %s (ASSUMED thresholds, not a medical judgement)",
                    planned, actual, loggedDays,
                    Double.isNaN(monotony) ? "—" : String.format(Locale.ROOT, "%.2f", monotony),
                    Double.isNaN(strain) ? "—" : String.format(Locale.ROOT, "%.0f", strain),
                    Double.isNaN(rampPercentVsPrevious) ? "—"
                            : String.format(Locale.ROOT, "%+.0f%%", rampPercentVsPrevious));
        }
    }

    /** Foster monotony/strain + ramp for one logged week. */
    static WeekLoad weekLoad(MatchWeek.Week week, int previousWeekActual) {
        WeekLoad w = new WeekLoad();
        if (week == null) return w;
        w.planned = week.plannedTotal();
        w.actual = week.actualTotal();
        w.loggedDays = week.loggedDays();
        double monotony = week.monotony();
        w.monotony = monotony > 0 ? monotony : Double.NaN;
        w.strain = Double.isNaN(w.monotony) ? Double.NaN : w.actual * w.monotony;
        if (previousWeekActual > 0 && w.loggedDays >= 4) {
            w.rampPercentVsPrevious = 100.0 * (w.actual - previousWeekActual) / previousWeekActual;
        }
        return w;
    }

    /**
     * Daily load series from logged weeks (oldest first), for
     * {@link PredictiveEngine#loadRead}: each week's six day codes in
     * order, unlogged days as 0 only inside a week that has any logging
     * (an entirely unlogged week is absence, not rest — it is skipped
     * and the caller must not read the series as continuous then).
     */
    static List<Double> dailyLoads(List<MatchWeek.Week> weeksOldestFirst) {
        List<Double> out = new ArrayList<>();
        if (weeksOldestFirst == null) return out;
        for (MatchWeek.Week week : weeksOldestFirst) {
            if (week == null || week.loggedDays() == 0) continue;
            for (String code : MatchWeek.DAY_CODES) {
                MatchWeek.Day d = week.day(code);
                out.add(d == null ? 0.0 : (double) d.actualLoad());
            }
        }
        return out;
    }

    // ---- Microcycle load targets (ASSUMED template) ----

    static final class DayTarget {
        final String code;
        final int loadUnits;
        final String focusEn, focusDe;
        DayTarget(String code, int loadUnits, String en, String de) {
            this.code = code; this.loadUnits = loadUnits; focusEn = en; focusDe = de;
        }
        String line(boolean german) {
            return code + ": " + loadUnits + " — " + (german ? focusDe : focusEn);
        }
    }

    /**
     * MD-4..MD+1 targets as shares of match load (ASSUMED template in the
     * tactical-periodisation shape: strength/duel early, speed/tactical
     * late, taper MD-1, recovery MD+1). Congested weeks flatten MD-4/MD-3.
     * Refuses (empty) without a positive match-load anchor.
     */
    static List<DayTarget> microcycleTargets(int matchLoadUnits, boolean congested) {
        List<DayTarget> out = new ArrayList<>();
        if (matchLoadUnits <= 0) return out;
        double[] share = congested
                ? new double[]{0.45, 0.65, 0.55, 0.30, 1.00, 0.25}
                : new double[]{0.75, 0.95, 0.65, 0.35, 1.00, 0.30};
        String[][] focus = {
                {"Strength / duels, small spaces", "Kraft / Zweikämpfe, enge Räume"},
                {"Endurance games, big spaces, the week's tactical theme", "Ausdauerspiele, große Räume, Wochenthema"},
                {"Speed + tactical detail, shorter and sharper", "Tempo + taktisches Detail, kürzer und schärfer"},
                {"Activation, set pieces, taper", "Aktivierung, Standards, Taper"},
                {"Match", "Spiel"},
                {"Recovery + review: what transferred?", "Regeneration + Review: Was hat übertragen?"}};
        for (int i = 0; i < MatchWeek.DAY_CODES.length; i++) {
            out.add(new DayTarget(MatchWeek.DAY_CODES[i],
                    (int) Math.round(matchLoadUnits * share[i]), focus[i][0], focus[i][1]));
        }
        return out;
    }

    // ---- Drill selection ----

    static final class DrillPick {
        DrillLibraryData.Drill drill;
        double score;
        final List<String> reasonsEn = new ArrayList<>();
        final List<String> reasonsDe = new ArrayList<>();
        String line(boolean german) {
            return drill.name + " (" + drill.dur + " min, " + drill.players + "+ "
                    + (german ? "Spieler" : "players") + ") — "
                    + String.join("; ", german ? reasonsDe : reasonsEn);
        }
    }

    /** Display label for a {@link DrillLinkData#AGE_BANDS} id, EN+DE. */
    static String ageBandLabel(String ageBandId, boolean german) {
        if (ageBandId == null || !DrillLinkData.AGE_BANDS.contains(ageBandId))
            return german ? "nicht gesetzt" : "not set";
        if ("adult".equals(ageBandId)) return german ? "U17+ / Erwachsene" : "U17+ / Adult";
        // Session Builder band labels (u9 = U8-U10 etc.); u12 is the
        // D-Jugend intermediate tag only DrillLinkData carries.
        for (SessionDesignEngine.AgeBand b : SessionDesignEngine.AGE_BANDS)
            if (b.id.equals(ageBandId)) return b.label;
        return ageBandId.toUpperCase(Locale.ROOT);
    }

    /** No age band stated: picks carry that fact, no age fit is claimed. */
    static List<DrillPick> selectDrills(String objectiveCategory, int playersAvailable,
                                        int minutesBudget, int limit) {
        return selectDrills(objectiveCategory, playersAvailable, minutesBudget, limit, null);
    }

    /**
     * Rank library drills by fit to objective category, available
     * players, minute budget, and age band. Score is fit to stated
     * inputs only — never a quality verdict on the drill. Drills
     * needing more players than available are excluded, not
     * down-ranked. With an age band stated (a
     * {@link DrillLinkData#AGE_BANDS} id, same ordering
     * {@link SessionDesignEngine} uses), a drill tagged from an older
     * band — or with no age tag at all — is excluded, never silently
     * substituted for younger players. An unset or unknown band
     * excludes nothing and each pick says age fit was not checked.
     */
    static List<DrillPick> selectDrills(String objectiveCategory, int playersAvailable,
                                        int minutesBudget, int limit, String ageBandId) {
        List<DrillPick> out = new ArrayList<>();
        if (limit <= 0 || playersAvailable <= 0 || minutesBudget <= 0) return out;
        boolean bandSet = ageBandId != null && DrillLinkData.AGE_BANDS.contains(ageBandId);
        int bandIndex = bandSet ? DrillLinkData.AGE_BANDS.indexOf(ageBandId) : -1;
        for (DrillLibraryData.Drill d : DrillLibraryData.DRILLS.values()) {
            if (d.players > playersAvailable) continue;
            DrillLinkData.DrillLink link = DrillLinkData.entry(d.id);
            if (bandSet && (link == null
                    || DrillLinkData.AGE_BANDS.indexOf(link.ageFrom) > bandIndex)) continue;
            DrillPick p = new DrillPick();
            p.drill = d;
            if (objectiveCategory != null && objectiveCategory.equalsIgnoreCase(d.cat)) {
                p.score += 3;
                p.reasonsEn.add("matches the " + d.cat + " objective");
                p.reasonsDe.add("passt zum Ziel " + d.cat);
            }
            if (d.dur <= minutesBudget) {
                p.score += 2;
                p.reasonsEn.add("fits the " + minutesBudget + "-minute budget");
                p.reasonsDe.add("passt ins " + minutesBudget + "-Minuten-Budget");
            } else {
                p.score -= 2;
                p.reasonsEn.add("over budget by " + (d.dur - minutesBudget) + " min — trim a block");
                p.reasonsDe.add((d.dur - minutesBudget) + " Min über Budget — Block kürzen");
            }
            int spare = playersAvailable - d.players;
            if (spare <= 2) {
                p.score += 1;
                p.reasonsEn.add("numbers fit with " + spare + " spare (rotation/rest)");
                p.reasonsDe.add("Zahlen passen mit " + spare + " Reserve (Rotation/Pause)");
            } else {
                p.reasonsEn.add(spare + " spare players — run two grids or add neutrals");
                p.reasonsDe.add(spare + " Spieler übrig — zwei Felder oder Neutrale");
            }
            if (bandSet) {
                p.reasonsEn.add("age-tagged from " + ageBandLabel(link.ageFrom, false)
                        + ", fits the " + ageBandLabel(ageBandId, false) + " band you set");
                p.reasonsDe.add("Alter ab " + ageBandLabel(link.ageFrom, true)
                        + ", passt ins gesetzte Altersband "
                        + ageBandLabel(ageBandId, true));
            } else {
                p.reasonsEn.add("no age band set — age fit not checked; "
                        + "set your band before using this with younger players");
                p.reasonsDe.add("kein Altersband gesetzt — Alters-Fit nicht geprüft; "
                        + "Band setzen, bevor du das mit Jüngeren nutzt");
            }
            out.add(p);
        }
        out.sort((a, b) -> Double.compare(b.score, a.score));
        return out.size() > limit ? new ArrayList<>(out.subList(0, limit)) : out;
    }

    // ---- Progression / regression ladder ----

    /**
     * Constraint ladder for one drill objective: five rungs from
     * regression to progression. The coach moves one rung when the
     * success measure is met twice running (stated rule, ASSUMED) —
     * never two rungs at once.
     */
    static List<String> ladder(String objective, boolean german) {
        List<String> out = new ArrayList<>();
        if (german) {
            out.add("Regression 2: größeres Feld, Überzahl, kein Zeitdruck — " + objective + " muss gelingen.");
            out.add("Regression 1: größeres Feld oder ein Neutraler mehr.");
            out.add("Basis: wie geplant, Erfolgsmaß zählen (z. B. gelungene Aktionen je Block).");
            out.add("Progression 1: Feld verkleinern oder Kontaktbegrenzung.");
            out.add("Progression 2: Unterzahl oder Zeitdruck; Übergang nach Ballverlust zählt doppelt.");
            out.add("Regel (ASSUMED): eine Stufe hoch, wenn das Erfolgsmaß zweimal in Folge erreicht wird; eine runter, wenn es zweimal klar verfehlt wird.");
        } else {
            out.add("Regression 2: bigger grid, overload, no time pressure — " + objective + " must succeed.");
            out.add("Regression 1: bigger grid or one extra neutral.");
            out.add("Base: as planned, count the success measure (e.g. successful actions per block).");
            out.add("Progression 1: shrink the grid or limit touches.");
            out.add("Progression 2: underload or time pressure; transition after loss counts double.");
            out.add("Rule (ASSUMED): move up one rung when the success measure is met twice running; down one when clearly missed twice.");
        }
        return out;
    }

    // ---- D-Jugend safety constraints ----

    /**
     * Hard checks for a D-Jugend (U11–U13) session plan. Caps are stated
     * coaching constraints (ASSUMED where numeric), consistent with the
     * app's safeguarding line: no health data stored, pain/illness is
     * referred to parents/professionals, enjoyment and equal minutes
     * outrank load targets. Returns violations; empty = plan passes.
     */
    static List<String> dJugendViolations(int totalMinutes, int longestBlockMinutes,
                                          int players, int balls, boolean german) {
        List<String> out = new ArrayList<>();
        if (totalMinutes <= 0 || longestBlockMinutes <= 0 || players <= 0 || balls < 0) {
            out.add(german
                    ? "Plan unvollständig: Dauer, Blocklänge und Kinderzahl müssen positiv sein."
                    : "Plan incomplete: duration, block length and player count must be positive.");
            return out;
        }
        if (totalMinutes > 90) out.add(german
                ? "Einheit über 90 Minuten: für D-Jugend kürzen (ASSUMED-Deckel)."
                : "Session over 90 minutes: shorten for D-Jugend (ASSUMED cap).");
        if (longestBlockMinutes > 15) out.add(german
                ? "Block über 15 Minuten ohne Wechsel: teilen (Altersband U11–U13, SessionDesignEngine)."
                : "Block over 15 minutes without change: split it (U11–U13 age band, SessionDesignEngine).");
        if (players > 0 && balls < Math.max(1, players / 2)) out.add(german
                ? "Weniger als ein Ball je zwei Kinder: Ballkontakte gehen verloren — mehr Bälle oder kleinere Gruppen."
                : "Fewer than one ball per two children: touches are lost — more balls or smaller groups.");
        if (players > 16) out.add(german
                ? "Über 16 Kinder mit einem Trainer: zweite Aufsicht organisieren (Safeguarding-Linie der App)."
                : "Over 16 children with one coach: arrange a second adult (the app's safeguarding line).");
        return out;
    }

    static List<String> dJugendStandingLines(boolean german) {
        List<String> out = new ArrayList<>();
        if (german) {
            out.add("Gleiche Spielzeit und Freude schlagen jedes Belastungsziel in der D-Jugend.");
            out.add("Schmerz, Krankheit oder Unwohlsein: nicht diagnostizieren — Eltern informieren, Fachleute entscheiden.");
            out.add("Keine Gesundheitsdaten, Geburtsdaten oder vollen Namen in der App speichern.");
        } else {
            out.add("Equal minutes and enjoyment outrank every load target at D-Jugend.");
            out.add("Pain, illness or distress: do not diagnose — inform parents, professionals decide.");
            out.add("Store no health details, birth dates or full names in the app.");
        }
        return out;
    }
}
