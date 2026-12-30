package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * VAEP-style action valuation for arbitrary imported matches (state-of-art
 * lane D, 22 Dec 2026). JS mirror: js/vaep-model.js (identical conversion,
 * coefficients and formulas, shared known-answer tests).
 *
 * <p>What already existed: {@link ActionValues} reads VAEP values computed
 * OFF the phone by {@code tools/vaep/compute_vaep_xt.py} (socceraction SPADL
 * + XGBoost trained on the full 2018 World Cup) for ONE shipped match
 * (8658, France v Croatia) plus a trimmed sample. No imported match could
 * be valued in-app. This class values any match already in the unified
 * {@link StatsBombStore.Event} format — {@link WyscoutAdapter} converts
 * Wyscout into that format, so both sources work unchanged.
 *
 * <p>Method (Decroos et al., VAEP): every on-ball action becomes a
 * SPADL-like action; a game state is summarised by the action that just
 * happened (plus where the previous same-team action ended). Two
 * transparent logistic models estimate, from the acting team's point of
 * view, P(score within the next K=10 actions) and P(concede within the
 * next K=10 actions) after the action. Then
 * offensive = P_score(after) - P_score(before),
 * defensive = P_concede(before) - P_concede(after),
 * total = offensive + defensive, where "before" is the previous action's
 * state, sign-flipped when possession changed team, and a stated kick-off
 * baseline at a period start. This is VAEP-STYLE, not the reference
 * implementation: the state is one action deep (reference: three),
 * features are hand-picked and few, and there is no gradient boosting.
 *
 * <p>Calibration: coefficients FITTED on StatsBomb Open Data, 422
 * matches / 7 groups (WC 2018 + WC 2022, Euro 2020 + Euro 2024,
 * WWC 2023, La Liga + Premier League 2015/16 every-6th samples;
 * 956,489 converted actions), pooled refit 23 Dec 2026 with
 * leave-one-group-out grouped holdout (refit beat the previous
 * coefficients on total log-loss in all six transfer groups;
 * docs/vaep-transfer-validation-2026-12-23.md). History: the first
 * fitted vector was WC 2018 only (64 matches, 140,116 actions,
 * 22 Dec 2026, docs/vaep-xt-calibration-2026-12-22.md; adoption
 * holdout log-loss 0.0592 vs 0.0670 ASSUMED) — those holdout numbers
 * describe that earlier vector/procedure, not the shipped pooled
 * coefficients. Same penalised logistic pipeline ({@link VaepFitting};
 * prior centred on the previous coefficients, result:goal/own_goal
 * fixed definitional offsets). Still VAEP-STYLE: one-action state,
 * 20 features, event data only, senior elite data; cross-provider
 * checked on Wyscout WC 2018 + Euro 2016 (115 matches, weaker than
 * StatsBomb transfer, concede head under-predicts at Wyscout action
 * density; docs/vaep-cross-provider-2026-12-29.md), youth unvalidated
 * — not the shipped XGBoost
 * VAEP for match 8658 and not a professional calibration. Every
 * headline, guided text and CSV row carries the FITTED label. Refuses
 * below {@link #MIN_ACTIONS} converted actions, below
 * {@link #MIN_COVERAGE}, or when the events do not name exactly two teams.
 *
 * <p>Coordinates: input is the app frame, 120x80, attacking right for the
 * acting team (StatsBomb convention; WyscoutAdapter converts into it).
 * SPADL-like actions also expose metres on 105x68. A shot's state location
 * is its START (where it was taken), never the goal-mouth end point some
 * converters store. Events must be chronological; conversion preserves
 * order. Pure Java, no Android classes.
 */
public final class VaepModel {
    public static final int VERSION = 1;
    public static final int K_ACTIONS = 10;
    public static final int MIN_ACTIONS = 50;
    public static final double MIN_COVERAGE = 0.6;
    public static final int THIN_PLAYER_ACTIONS = 30;
    public static final String LABEL_EN =
            "FITTED (StatsBomb open data, 422 matches / 7 groups, grouped holdout-checked)";
    public static final String LABEL_DE =
            "ANGEPASST (StatsBomb-Open-Data, 422 Spiele / 7 Gruppen, gruppenweise an zurückgehaltenen Spielen geprüft)";

    public enum Type {
        PASS, CARRY, DRIBBLE, SHOT, DEFENSIVE, CLEARANCE, FOUL, FOUL_WON,
        GOALKEEPER, OTHER
    }

    public enum Result { SUCCESS, FAIL, GOAL, OWN_GOAL, SHOT_NO_GOAL, OFFSIDE }

    /** Event types with no on-ball action in SPADL: excluded from the
     *  coverage denominator, counted, never valued. Pressure and Dribbled
     *  Past are off-ball; Ball Receipt* is the receiving half of a pass
     *  SPADL already counted. */
    private static final Set<String> EXCLUDED_TYPES = new HashSet<>();
    static {
        Collections.addAll(EXCLUDED_TYPES,
                "Starting XI", "Half Start", "Half End", "Half Time",
                "Camera On", "Camera Off", "Camera off", "Substitution",
                "Tactical Shift", "Player On", "Player Off", "Bad Behaviour",
                "Referee Ball-Drop", "Pressure", "Ball Receipt*",
                "Dribbled Past", "Card");
    }

    /** One SPADL-like action, valued in place by {@link #value}. */
    public static final class Action {
        public final int index;
        public final String eventId;
        public final int period;
        public final int minute;
        public final int second;
        public final String team;
        public final String player;
        public final String sourceType;
        public final Type type;
        public final Result result;
        /** App frame 120x80, attacking right. A shot's end = its start. */
        public final double startX, startY, endX, endY;
        public final boolean setPiece;
        public final boolean underPressure;
        /** P(acting team scores / concedes in next K actions | after). */
        public double pScore = Double.NaN;
        public double pConcede = Double.NaN;
        public double offensive = Double.NaN;
        public double defensive = Double.NaN;
        public double total = Double.NaN;

        Action(int index, String eventId, int period, int minute, int second,
               String team, String player, String sourceType, Type type,
               Result result, double startX, double startY, double endX,
               double endY, boolean setPiece, boolean underPressure) {
            this.index = index;
            this.eventId = eventId;
            this.period = period;
            this.minute = minute;
            this.second = second;
            this.team = team;
            this.player = player;
            this.sourceType = sourceType;
            this.type = type;
            this.result = result;
            this.startX = startX;
            this.startY = startY;
            this.endX = endX;
            this.endY = endY;
            this.setPiece = setPiece;
            this.underPressure = underPressure;
        }

        /** SPADL metres on 105x68. */
        public double startXm() { return startX * 105.0 / 120.0; }
        public double startYm() { return startY * 68.0 / 80.0; }
        public double endXm() { return endX * 105.0 / 120.0; }
        public double endYm() { return endY * 68.0 / 80.0; }

        public String label() {
            return minute + "' " + player + " (" + team + "), "
                    + type.name().toLowerCase(Locale.ROOT).replace('_', ' ');
        }
    }

    /** Per-player or per-team sums. Offensive + defensive = total. */
    public static final class Aggregate {
        public final String label;
        public final String team;
        public final int actions;
        public final double offensive;
        public final double defensive;
        public final double total;

        Aggregate(String label, String team, int actions, double offensive,
                  double defensive, double total) {
            this.label = label;
            this.team = team;
            this.actions = actions;
            this.offensive = offensive;
            this.defensive = defensive;
            this.total = total;
        }

        public double perAction() {
            return actions == 0 ? 0 : total / actions;
        }

        public boolean thin() { return actions < THIN_PLAYER_ACTIONS; }
    }

    public static final class Report {
        public final boolean valid;
        public final String reasonEn;
        public final String reasonDe;
        public final String matchLabel;
        public final String sourceLabel;
        /** False for a trimmed/sample list: states jump between
         *  non-adjacent actions, labelled approximate. */
        public final boolean contiguous;
        public final int supplied;
        public final int excluded;
        public final int eligible;
        public final int converted;
        public final double coverage;
        public final int skippedNoLocation;
        /** Present but off-pitch/invalid start or end: never clamped. */
        public final int skippedInvalidLocation;
        public final int skippedUnknown;
        public final int skippedNoTeam;
        public final List<String> teams;
        public final List<Action> actions;
        /** Sorted by total desc; same name on both teams stays two rows. */
        public final List<Aggregate> players;
        public final List<Aggregate> teamTotals;
        public final List<Action> topActions;
        public final List<Action> bottomActions;
        /** Calibration label actually earned: shipped 422-match fitted
         *  unless on-device refit coefficients were supplied by
         *  {@link VaepFitting} adoption. */
        public final boolean fitted;
        public final String calibrationEn;
        public final String calibrationDe;
        public final String calibrationCsv;

        Report(boolean valid, String reasonEn, String reasonDe,
               String matchLabel, String sourceLabel, boolean contiguous,
               Conversion c, List<String> teams, List<Action> actions,
               List<Aggregate> players, List<Aggregate> teamTotals,
               List<Action> topActions, List<Action> bottomActions) {
            this.valid = valid;
            this.reasonEn = reasonEn;
            this.reasonDe = reasonDe;
            this.matchLabel = matchLabel;
            this.sourceLabel = sourceLabel;
            this.contiguous = contiguous;
            this.supplied = c.supplied;
            this.excluded = c.excluded;
            this.eligible = c.eligible;
            this.converted = c.actions.size();
            this.coverage = c.coverage;
            this.skippedNoLocation = c.skippedNoLocation;
            this.skippedInvalidLocation = c.skippedInvalidLocation;
            this.skippedUnknown = c.skippedUnknown;
            this.skippedNoTeam = c.skippedNoTeam;
            this.teams = teams;
            this.actions = actions;
            this.players = players;
            this.teamTotals = teamTotals;
            this.topActions = topActions;
            this.bottomActions = bottomActions;
            this.fitted = false;
            this.calibrationEn = LABEL_EN;
            this.calibrationDe = LABEL_DE;
            this.calibrationCsv = "FITTED_STATSBOMB422_GROUPED_HOLDOUT_CHECKED";
        }

        Report(Report base, boolean fitted, String calibrationEn,
               String calibrationDe, String calibrationCsv) {
            this.valid = base.valid;
            this.reasonEn = base.reasonEn;
            this.reasonDe = base.reasonDe;
            this.matchLabel = base.matchLabel;
            this.sourceLabel = base.sourceLabel;
            this.contiguous = base.contiguous;
            this.supplied = base.supplied;
            this.excluded = base.excluded;
            this.eligible = base.eligible;
            this.converted = base.converted;
            this.coverage = base.coverage;
            this.skippedNoLocation = base.skippedNoLocation;
            this.skippedInvalidLocation = base.skippedInvalidLocation;
            this.skippedUnknown = base.skippedUnknown;
            this.skippedNoTeam = base.skippedNoTeam;
            this.teams = base.teams;
            this.actions = base.actions;
            this.players = base.players;
            this.teamTotals = base.teamTotals;
            this.topActions = base.topActions;
            this.bottomActions = base.bottomActions;
            this.fitted = fitted;
            this.calibrationEn = calibrationEn;
            this.calibrationDe = calibrationDe;
            this.calibrationCsv = calibrationCsv;
        }

        /** D-17 ordinal band: one match earns a band, not a decimal rank. */
        static String band(double total) {
            if (total >= 1.0) return "strongly positive";
            if (total >= 0.25) return "positive";
            if (total > -0.25) return "near zero";
            if (total > -1.0) return "negative";
            return "strongly negative";
        }

        /** R3: German band — same thresholds, no decimal rank in DE either. */
        static String bandDe(double total) {
            if (total >= 1.0) return "stark positiv";
            if (total >= 0.25) return "positiv";
            if (total > -0.25) return "nahe null";
            if (total > -1.0) return "negativ";
            return "stark negativ";
        }

        /**
         * Selection/separability caveat for the guided leader line.
         * The leader and biggest action are picked after seeing every
         * player/action (winner's curse); player totals carry no
         * standard error in this one-match report, so a same-band
         * runner-up is not honestly separable and even a different
         * band is ordinal only, never a proven ranking.
         */
        private String leaderCaveatEn() {
            String runner = players.size() > 1
                    ? (band(players.get(1).total).equals(band(players.get(0).total))
                            ? "the runner-up sits in the same band, so the lead is not honestly separable; "
                            : "the runner-up sits in a lower band, but with no uncertainty range that is still ordinal only; ")
                    : "there is no runner-up in this sample; ";
            return " Uncertainty: leader and biggest action are picked after seeing all "
                    + players.size() + " players and " + converted
                    + " actions, so they overstate the gap; " + runner
                    + "player totals carry no standard error here.";
        }

        private String leaderCaveatDe() {
            String runner = players.size() > 1
                    ? (bandDe(players.get(1).total).equals(bandDe(players.get(0).total))
                            ? "der Zweitplatzierte liegt im selben Band, also ist die Führung nicht ehrlich trennbar; "
                            : "der Zweitplatzierte liegt in einem niedrigeren Band, aber ohne Unsicherheitsbereich bleibt das nur Rangband; ")
                    : "es gibt keinen Zweitplatzierten in dieser Stichprobe; ";
            return " Unsicherheit: Führender und größte Aktion sind nach allen "
                    + players.size() + " Spielern und " + converted
                    + " Aktionen gewählt, also überzeichnen sie den Abstand; "
                    + runner
                    + "Spielersummen tragen hier keinen Standardfehler.";
        }

        private String invalidNoteEn() {
            return skippedInvalidLocation > 0
                    ? " " + skippedInvalidLocation
                            + " event(s) carried an off-pitch/invalid location"
                            + " and were skipped, never clamped onto the pitch."
                    : "";
        }

        private String invalidNoteDe() {
            return skippedInvalidLocation > 0
                    ? " " + skippedInvalidLocation
                            + " Ereignis(se) trugen einen Ort au\u00dferhalb des"
                            + " Spielfelds/ung\u00fcltig und wurden"
                            + " \u00fcbersprungen, nie aufs Spielfeld geklemmt."
                    : "";
        }

        public String headlineEn() {
            if (!valid) return reasonEn + invalidNoteEn();
            StringBuilder t = new StringBuilder();
            for (Aggregate g : teamTotals) {
                if (t.length() > 0) t.append(" · ");
                // Banded/ordinal only; decimals stay in CSV, labelled.
                t.append(g.label).append(' ').append(band(g.total));
            }
            return matchLabel + ": VAEP-style total " + t + " (n=" + converted
                    + " actions, coverage " + Math.round(coverage * 100)
                    + "%, next-" + K_ACTIONS + "-actions window, " + calibrationEn
                    + (contiguous ? "" : ", approximate: non-contiguous sample")
                    + ")." + invalidNoteEn();
        }

        public String headlineDe() {
            if (!valid) return reasonDe + invalidNoteDe();
            StringBuilder t = new StringBuilder();
            for (Aggregate g : teamTotals) {
                if (t.length() > 0) t.append(" · ");
                t.append(g.label).append(' ').append(bandDe(g.total));
            }
            return matchLabel + ": VAEP-artige Summe " + t
                    + " (nur Rangband, keine Dezimal-Rangliste; n=" + converted
                    + " Aktionen, Abdeckung " + Math.round(coverage * 100)
                    + "%, Fenster: nächste " + K_ACTIONS + " Aktionen, "
                    + calibrationDe
                    + (contiguous ? "" : ", näherungsweise: nicht zusammenhängende Stichprobe")
                    + ")." + invalidNoteDe();
        }

        public String[] guidedEn() {
            if (!valid) {
                return new String[]{reasonEn + invalidNoteEn(),
                        "It does not prove any player was good or bad — there is not enough convertible event data to value actions yet.",
                        "Next check: import the full match events (StatsBomb or Wyscout) and value again."};
            }
            Aggregate top = players.get(0);
            Action best = topActions.get(0);
            return new String[]{
                    "Means: each action is credited with how much it moved the chance of scoring minus conceding within the next "
                            + K_ACTIONS + " actions. " + top.label + " (" + top.team
                            + ") leads (" + band(top.total) + ", ordinal only) over " + top.actions
                            + " actions" + (top.thin()
                                    ? " (thin — under " + THIN_PLAYER_ACTIONS + " actions, read with care)" : "")
                            + "; the single biggest action was " + best.label()
                            + " (" + band(best.total) + ", ordinal only). Source: " + sourceLabel
                            + ", coverage " + Math.round(coverage * 100)
                            + "% of eligible events." + invalidNoteEn() + leaderCaveatEn(),
                    fitted
                            ? "Does not prove: professional-grade value. Coefficients were fitted on this device's imported pool and beat the shipped StatsBomb-fitted model on held-out matches (see the fitting reading for counts and intervals); that is a local fit, not the shipped XGBoost VAEP for match 8658 and not a professional calibration. Off-ball work, positioning and tracking value are invisible here, and one match is a thin sample for ranking players."
                            : "Does not prove: professional-grade value. Coefficients are "
                            + LABEL_EN
                            + " — fitted on StatsBomb open data (422 matches / 7 groups: WC 2018+2022, Euro 2020+2024, WWC 2023, La Liga + Premier League 2015/16 samples; event data, one-action state, grouped holdout-checked); other leagues, levels (incl. youth) and eras may differ, and the shipped XGBoost VAEP for match 8658 remains the richer reference. Off-ball work, positioning and tracking value are invisible here, and one match is a thin sample for ranking players.",
                    "Next check: the top and bottom actions on video, the same players over several matches, and xT/xG alongside before acting on any ranking."};
        }

        public String[] guidedDe() {
            if (!valid) {
                return new String[]{reasonDe + invalidNoteDe(),
                        "Das beweist weder gute noch schlechte Leistung — es gibt noch nicht genug umwandelbare Ereignisdaten, um Aktionen zu bewerten.",
                        "Nächste Prüfung: die vollständigen Spielereignisse importieren (StatsBomb oder Wyscout) und erneut bewerten."};
            }
            Aggregate top = players.get(0);
            Action best = topActions.get(0);
            return new String[]{
                    "Bedeutung: Jede Aktion erhält gutgeschrieben, wie stark sie die Chance auf ein Tor minus Gegentor innerhalb der nächsten "
                            + K_ACTIONS + " Aktionen verschoben hat. " + top.label
                            + " (" + top.team + ") führt (" + bandDe(top.total)
                            + ", nur Rangband)"
                            + " über " + top.actions + " Aktionen"
                            + (top.thin()
                                    ? " (dünn — unter " + THIN_PLAYER_ACTIONS + " Aktionen, vorsichtig lesen)" : "")
                            + "; die größte Einzelaktion war " + best.label()
                            + " (" + bandDe(best.total) + ", nur Rangband). Quelle: " + sourceLabel
                            + ", Abdeckung " + Math.round(coverage * 100)
                            + "% der geeigneten Ereignisse." + invalidNoteDe() + leaderCaveatDe(),
                    fitted
                            ? "Beweist nicht: Wert auf Profi-Niveau. Die Koeffizienten wurden auf dem importierten Pool dieses Geräts angepasst und schlugen das mitgelieferte, an StatsBomb-Open-Data angepasste Modell an zurückgehaltenen Spielen (Zahlen und Intervalle in der Anpassungs-Lesart); das ist eine lokale Anpassung, nicht das mitgelieferte XGBoost-VAEP für Spiel 8658 und keine Profi-Kalibrierung. Arbeit ohne Ball, Positionierung und Tracking-Wert sind hier unsichtbar, und ein Spiel ist eine dünne Stichprobe für Spieler-Ranglisten."
                            : "Beweist nicht: Wert auf Profi-Niveau. Die Koeffizienten sind "
                            + LABEL_DE
                            + " — an StatsBomb-Open-Data angepasst (422 Spiele / 7 Gruppen: WM 2018+2022, EM 2020+2024, Frauen-WM 2023, La-Liga- + Premier-League-Stichproben 2015/16; Ereignisdaten, Ein-Aktionen-Zustand, gruppenweise an zurückgehaltenen Spielen geprüft); andere Ligen, Niveaus (inkl. Jugend) und Epochen können abweichen, und das mitgelieferte XGBoost-VAEP für Spiel 8658 bleibt die reichhaltigere Referenz. Arbeit ohne Ball, Positionierung und Tracking-Wert sind hier unsichtbar, und ein Spiel ist eine dünne Stichprobe für Spieler-Ranglisten.",
                    "Nächste Prüfung: die besten und schlechtesten Aktionen im Video, dieselben Spieler über mehrere Spiele sowie xT/xG daneben, bevor aus einer Rangliste gehandelt wird."};
        }

        public List<String> csvRows() {
            List<String> rows = new ArrayList<>();
            rows.add("player,team,actions,vaep_offensive,vaep_defensive,"
                    + "vaep_total,vaep_per_action,calibration,match,source");
            if (!valid) return rows;
            for (Aggregate g : players) {
                rows.add(csv(g.label) + "," + csv(g.team) + "," + g.actions
                        + "," + fmt(g.offensive) + "," + fmt(g.defensive)
                        + "," + fmt(g.total) + "," + fmt(g.perAction())
                        + "," + calibrationCsv + "," + csv(matchLabel)
                        + "," + csv(sourceLabel));
            }
            return rows;
        }

        private static String csv(String s) {
            return '"' + (s == null ? "" : s.replace("\"", "\"\"")) + '"';
        }

        private static String fmt(double v) {
            return String.format(Locale.ROOT, "%.4f", v);
        }
    }

    private static String num(double v) {
        return Double.isFinite(v)
                ? String.format(Locale.ROOT, "%+.3f", v) : "—";
    }

    private VaepModel() {}

    /**
     * D-17 calibration check on pooled imported matches: pScore vs an actual
     * goal by the acting team within the next K actions. Refuses with counts
     * below 2,000 actions or 20 goals; otherwise Brier/ECE via
     * AnalysisConfidence. This checks the shipped fitted model on this
     * pool, it does not refit it.
     */
    static String calibrationReading(List<StatsBombStore.Match> matches) {
        return calibrationReading(matches, false);
    }

    /**
     * EN+DE calibration reading. Duplicate pool entries (same store id or
     * identical converted content, e.g. the current match also present in
     * the stored pool under a second object) count once, as in
     * VaepValidation: duplicated evidence is not more actions and must
     * not clear the floors. Truncated matches stay excluded and are
     * counted, never silently dropped.
     */
    static String calibrationReading(List<StatsBombStore.Match> matches,
                                     boolean german) {
        List<Double> probs = new ArrayList<>();
        List<Boolean> outcomes = new ArrayList<>();
        int usedMatches = 0;
        int truncatedExcluded = 0;
        int duplicatesDropped = 0;
        Set<Long> seenIds = new HashSet<>();
        Set<Long> seenContent = new HashSet<>();
        if (matches != null) {
            for (StatsBombStore.Match m : matches) {
                if (m == null || m.events == null) continue;
                if (m.truncated) { truncatedExcluded++; continue; }
                Conversion c = convert(m.events);
                if (c.actions.isEmpty()) continue;
                if ((m.id != 0 && !seenIds.add(m.id))
                        || !seenContent.add(contentFingerprint(c.actions))) {
                    duplicatesDropped++;
                    continue;
                }
                usedMatches++;
                for (int i = 0; i < c.actions.size(); i++) {
                    Action a = c.actions.get(i);
                    // Inclusive window i..i+K-1, matching VaepFitting
                    // labels and the goal coefficient's meaning.
                    boolean goal = false;
                    for (int j = i; j < Math.min(c.actions.size(), i + K_ACTIONS); j++) {
                        Action n = c.actions.get(j);
                        if (n.period != a.period) break;
                        if (n.team.equals(a.team) && n.result == Result.GOAL) goal = true;
                        if (!n.team.equals(a.team) && n.result == Result.OWN_GOAL) goal = true;
                    }
                    probs.add(pScore(a, i > 0 ? c.actions.get(i - 1) : null));
                    outcomes.add(goal);
                }
            }
        }
        int goals = 0;
        for (boolean b : outcomes) if (b) goals++;
        String poolCounts = german
                ? " Pool: gezählte Spiele " + usedMatches
                        + ", abgeschnittene ausgeschlossen " + truncatedExcluded
                        + ", doppelte verworfen " + duplicatesDropped + "."
                : " Pool: " + usedMatches + " matches counted, "
                        + truncatedExcluded + " truncated excluded, "
                        + duplicatesDropped + " duplicates dropped.";
        // Uncertainty that applies whether or not the floors clear:
        // overlapping next-K windows and match clustering mean actions
        // are not independent cases, only the score head is checked,
        // and pool overlap with the shipped fitting corpus is unknown,
        // so this is never an independent validation on its own.
        String caveat = german
                ? " Unsicherheit: Die Fenster der nächsten " + K_ACTIONS
                        + " Aktionen überlappen und Aktionen sind in Spielen "
                        + "geclustert, also sind sie keine unabhängigen Fälle "
                        + "und die wirksame Stichprobe ist kleiner als die "
                        + "Aktionszahl; geprüft wird nur der Score-Kopf "
                        + "(pScore), der Concede-Kopf (pConcede) bleibt hier "
                        + "ungeprüft; ob der Pool Spiele aus dem "
                        + "Anpassungskorpus der mitgelieferten Koeffizienten "
                        + "enthält, ist unbekannt, also ist das keine "
                        + "unabhängige Validierung."
                : " Uncertainty: the next-" + K_ACTIONS
                        + "-action windows overlap and actions cluster "
                        + "within matches, so they are not independent cases "
                        + "and the effective sample is smaller than the "
                        + "action count; only the score head (pScore) is "
                        + "checked, the concede head (pConcede) stays "
                        + "unchecked here; whether the pool contains matches "
                        + "from the shipped coefficients' fitting corpus is "
                        + "unknown, so this is not an independent validation.";
        if (probs.size() < 2000 || goals < 20) {
            if (german) {
                return "VAEP-Kalibrierung nicht gezeigt: " + probs.size()
                        + " gepoolte Aktionen und " + goals
                        + " Tore im Fenster (nötig: 2000 Aktionen und 20 Tore). "
                        + "Die Koeffizienten bleiben " + LABEL_DE + "."
                        + poolCounts + caveat
                        + " Nächste Prüfung: mehr vollständige Ereignisspiele "
                        + "importieren, dann erneut lesen.";
            }
            return "VAEP calibration not shown: " + probs.size()
                    + " pooled actions and " + goals + " goals in window (need "
                    + "2000 actions and 20 goals). Coefficients stay "
                    + LABEL_EN + "." + poolCounts + caveat
                    + " Next check: import more complete event matches, "
                    + "then read again.";
        }
        double[] p = new double[probs.size()];
        boolean[] o = new boolean[outcomes.size()];
        for (int i = 0; i < p.length; i++) { p[i] = probs.get(i); o[i] = outcomes.get(i); }
        String title = german
                ? "VAEP-artige pScore-Kalibrierung an gepoolten importierten Spielen"
                : "VAEP-style pScore calibration on pooled imported matches";
        String tail = german
                ? " Die Koeffizienten bleiben " + LABEL_DE
                        + ", bis eine VaepFitting-Neuanpassung auf diesem Pool "
                        + "die Übernahme verdient (siehe Anpassungs-Lesart). "
                        + "Brier/ECE tragen kein Intervall und der ECE nutzt "
                        + "10 gleich breite Bins, deren Besetzung hier nicht "
                        + "gezeigt wird."
                : " Coefficients remain " + LABEL_EN
                        + " until a VaepFitting refit earns adoption on this pool "
                        + "(see fitting reading). Brier/ECE carry no interval "
                        + "and ECE uses 10 equal-width bins whose occupancy "
                        + "is not shown here.";
        return AnalysisConfidence.calibration(p, o, 10)
                .reading(title, german) + tail + poolCounts + caveat;
    }

    /**
     * Content fingerprint of one converted match (same fields as
     * VaepValidation's duplicate check), so the same match supplied
     * twice under different store objects/ids counts once.
     */
    static long contentFingerprint(List<Action> match) {
        long h = 0xcbf29ce484222325L;
        h = mixFingerprint(h, match == null ? 0 : match.size());
        if (match != null) {
            for (Action a : match) {
                if (a == null) { h = mixFingerprint(h, -1); continue; }
                h = mixFingerprint(h, a.index);
                h = mixFingerprint(h, a.eventId == null ? 0 : a.eventId.hashCode());
                h = mixFingerprint(h, a.period);
                h = mixFingerprint(h, a.minute);
                h = mixFingerprint(h, a.second);
                h = mixFingerprint(h, a.team == null ? 0 : a.team.hashCode());
                h = mixFingerprint(h, a.player == null ? 0 : a.player.hashCode());
                h = mixFingerprint(h, a.type == null ? 0 : a.type.ordinal());
                h = mixFingerprint(h, a.result == null ? 0 : a.result.ordinal());
                h = mixFingerprint(h, Double.doubleToLongBits(a.startX));
                h = mixFingerprint(h, Double.doubleToLongBits(a.startY));
                h = mixFingerprint(h, Double.doubleToLongBits(a.endX));
                h = mixFingerprint(h, Double.doubleToLongBits(a.endY));
                h = mixFingerprint(h, a.setPiece ? 1 : 0);
                h = mixFingerprint(h, a.underPressure ? 1 : 0);
            }
        }
        return h;
    }

    private static long mixFingerprint(long h, long v) {
        h ^= v;
        h *= 0x100000001b3L;
        return h;
    }

    // ---- conversion ----------------------------------------------------

    static final class Conversion {
        final List<Action> actions = new ArrayList<>();
        int supplied;
        int excluded;
        int eligible;
        int skippedNoLocation;
        int skippedInvalidLocation;
        int skippedUnknown;
        int skippedNoTeam;
        double coverage;
    }

    private static Type classifyType(String type) {
        if (type == null) return null;
        switch (type) {
            case "Pass": return Type.PASS;
            case "Carry": return Type.CARRY;
            case "Dribble": return Type.DRIBBLE;
            case "Shot": return Type.SHOT;
            case "Ball Recovery": case "Interception": case "Block":
            case "Duel": case "50/50": return Type.DEFENSIVE;
            case "Clearance": return Type.CLEARANCE;
            case "Foul Committed": return Type.FOUL;
            case "Foul Won": return Type.FOUL_WON;
            case "Goal Keeper": return Type.GOALKEEPER;
            case "Miscontrol": case "Dispossessed": case "Error":
            case "Shield": case "Own Goal Against": return Type.OTHER;
            default: return null;
        }
    }

    private static Result classifyResult(String type, String outcome) {
        String o = outcome == null ? "" : outcome;
        // e.g. a headed clearance into the own net, however coded.
        if ("Own Goal".equals(o) && !"Shot".equals(type)
                && !"Own Goal Against".equals(type)) {
            return Result.OWN_GOAL;
        }
        switch (type) {
            case "Pass":
                if ("Pass Offside".equals(o)) return Result.OFFSIDE;
                if ("Incomplete".equals(o) || "Out".equals(o)
                        || "Unknown".equals(o)) return Result.FAIL;
                return Result.SUCCESS; // no outcome recorded = completed
            case "Dribble":
                return "Incomplete".equals(o) ? Result.FAIL : Result.SUCCESS;
            case "Shot":
                if ("Goal".equals(o)) return Result.GOAL;
                if ("Own Goal".equals(o)) return Result.OWN_GOAL;
                return Result.SHOT_NO_GOAL;
            case "Ball Recovery":
                return "Incomplete".equals(o) ? Result.FAIL : Result.SUCCESS;
            case "Interception":
                return ("Lost".equals(o) || "Lost In Play".equals(o))
                        ? Result.FAIL : Result.SUCCESS;
            case "Duel": case "50/50":
                return "Lost".equals(o) ? Result.FAIL : Result.SUCCESS;
            case "Foul Committed": return Result.FAIL;
            case "Goal Keeper":
                return ("Goal Conceded".equals(o) || "Touched Out".equals(o)
                        || "Punched Out".equals(o))
                        ? Result.FAIL : Result.SUCCESS;
            case "Miscontrol": case "Dispossessed": case "Error":
                return Result.FAIL;
            case "Own Goal Against": return Result.OWN_GOAL;
            default: return Result.SUCCESS;
        }
    }

    /** A real point in the 120x80 frame; off-pitch is not a location. */
    static boolean onPitch(double x, double y) {
        return Double.isFinite(x) && Double.isFinite(y)
                && x >= 0 && x <= 120 && y >= 0 && y <= 80;
    }

    private static String clean(String s, String fallback) {
        return s != null && !s.trim().isEmpty() ? s.trim() : fallback;
    }

    static Conversion convert(List<StatsBombStore.Event> events) {
        Conversion c = new Conversion();
        List<StatsBombStore.Event> list =
                events == null ? Collections.emptyList() : events;
        c.supplied = list.size();
        for (StatsBombStore.Event e : list) {
            if (e == null || EXCLUDED_TYPES.contains(e.type)) {
                c.excluded++;
                continue;
            }
            Type type = classifyType(e.type);
            if (type == null) {
                c.skippedUnknown++;
                continue;
            }
            String team = clean(e.team, "");
            if (team.isEmpty()) {
                c.skippedNoTeam++;
                continue;
            }
            if (e.x == null || e.y == null
                    || !Double.isFinite(e.x) || !Double.isFinite(e.y)) {
                c.skippedNoLocation++;
                continue;
            }
            // Off-pitch is invalid data, not a touchline/corner action:
            // clamping (200,-10) to (120,0) would invent the most
            // valuable state on the pitch. Skip and count it, the same
            // validPoint rule ThreatModel already applies. A present
            // but invalid/incomplete end pair is likewise unknown,
            // never silently the start point; only a wholly absent
            // end (both null) keeps the end=start convention, and a
            // shot's end is its start by definition.
            if (!onPitch(e.x, e.y)) {
                c.skippedInvalidLocation++;
                continue;
            }
            double startX = e.x;
            double startY = e.y;
            boolean isShot = type == Type.SHOT;
            double endX = startX;
            double endY = startY;
            if (!isShot && (e.endX != null || e.endY != null)) {
                if (e.endX == null || e.endY == null
                        || !onPitch(e.endX, e.endY)) {
                    c.skippedInvalidLocation++;
                    continue;
                }
                endX = e.endX;
                endY = e.endY;
            }
            String pattern = e.playPattern == null ? "" : e.playPattern;
            boolean setPiece = "From Corner".equals(pattern)
                    || "From Free Kick".equals(pattern)
                    || "Corner".equals(e.passType)
                    || "Free Kick".equals(e.passType);
            c.actions.add(new Action(c.actions.size(), clean(e.id, ""),
                    e.period, e.minute, e.second, team,
                    clean(e.player, "(unnamed)"), e.type, type,
                    classifyResult(e.type, e.outcome),
                    startX, startY, endX, endY, setPiece,
                    Boolean.TRUE.equals(e.underPressure)));
        }
        c.eligible = c.supplied - c.excluded;
        c.coverage = c.eligible > 0
                ? (double) c.actions.size() / c.eligible : 0;
        return c;
    }

    // ---- logistic models ------------------------------------------------
    // FITTED on StatsBomb open data, 422 matches / 7 groups,
    // grouped holdout-checked 23 Dec 2026 (docs/vaep-transfer-
    // validation-2026-12-23.md). result:goal /
    // result:own_goal are fixed definitional offsets, not fitted.
    // type:shot and result:shot_no_goal are collinear by construction
    // and must be read as a pair.

    static double typeCoef(boolean score, Type t) {
        if (score) {
            switch (t) {
                case PASS: return 0.0;
                case CARRY: return 0.0244;
                case DRIBBLE: return 0.7374;
                case SHOT: return 3.4003;
                case DEFENSIVE: return -0.1834;
                case CLEARANCE: return 0.5365;
                case FOUL: return -1.6111;
                case FOUL_WON: return 1.1200;
                case GOALKEEPER: return 3.1968;
                default: return 0.4659;
            }
        }
        switch (t) {
            case PASS: return 0.0;
            case CARRY: return -0.0555;
            case DRIBBLE: return 0.6629;
            case SHOT: return 9.8442;
            case DEFENSIVE: return 1.6937;
            case CLEARANCE: return 1.3392;
            case FOUL: return 2.3264;
            case FOUL_WON: return -0.4861;
            case GOALKEEPER: return 1.6593;
            default: return 1.2653;
        }
    }

    static double resultCoef(boolean score, Result r) {
        if (score) {
            switch (r) {
                case FAIL: return -1.7654;
                case GOAL: return 5.00;
                case OWN_GOAL: return -2.00;
                case SHOT_NO_GOAL: return -4.1462;
                case OFFSIDE: return -3.1174;
                default: return 0.0;
            }
        }
        switch (r) {
            case FAIL: return 1.5125;
            case GOAL: return -3.20;
            case OWN_GOAL: return 5.00;
            case SHOT_NO_GOAL: return -5.7481;
            case OFFSIDE: return 2.2953;
            default: return 0.0;
        }
    }

    private static double logit(boolean score, Action a, Action prev) {
        double endXNorm = (a.endX - 60) / 60;
        double centrality = 1 - Math.abs(a.endY - 40) / 40;
        double z = (score ? -6.4403 : -8.6912)
                + (score ? 3.0210 : -1.9450) * endXNorm
                + (score ? 1.9192 : 1.4924) * centrality
                + typeCoef(score, a.type)
                + resultCoef(score, a.result);
        if (a.setPiece) z += score ? -0.1894 : 0.0936;
        if (a.underPressure) z += score ? -0.0696 : 0.2554;
        if (prev != null && prev.team.equals(a.team)
                && prev.period == a.period) {
            z += (score ? -0.2447 : -0.6406) * ((prev.endX - 60) / 60);
        }
        return z;
    }

    private static double sigmoid(double z) {
        return 1.0 / (1.0 + Math.exp(-z));
    }

    /** P(acting team scores within next K actions | after {@code a}). */
    static double pScore(Action a, Action prev) {
        return sigmoid(logit(true, a, prev));
    }

    /** P(acting team concedes within next K actions | after {@code a}). */
    static double pConcede(Action a, Action prev) {
        return sigmoid(logit(false, a, prev));
    }

    /** P under a supplied 20-feature coefficient vector (VaepFitting). */
    static double pWithCoef(Action a, Action prev, double[] coef) {
        double[] x = VaepFitting.features(a, prev);
        double z = 0;
        for (int i = 0; i < x.length && i < coef.length; i++) z += x[i] * coef[i];
        return sigmoid(z);
    }

    /** Kick-off baseline: a successful pass at the centre spot. */
    private static Action kickoff() {
        return new Action(-1, "", 0, 0, 0, "", "", "Pass", Type.PASS,
                Result.SUCCESS, 60, 40, 60, 40, false, false);
    }

    // ---- valuation -------------------------------------------------------

    /**
     * Value one match. {@code contiguous} false for a trimmed/sample event
     * list (states then jump between non-adjacent actions; the report is
     * labelled approximate, like {@link ActionValues}).
     */
    public static Report value(List<StatsBombStore.Event> events,
                               String matchLabel, String sourceLabel,
                               boolean contiguous) {
        return value(events, matchLabel, sourceLabel, contiguous, null, null);
    }

    /**
     * Value with on-device refit coefficient vectors from
     * {@link VaepFitting} adoption (null pair = shipped 422-match
     * fitted coefficients and labels). The report label follows the
     * coefficients actually used, never the hope: a supplied pair must
     * be exactly {@link VaepFitting#FEATURES} finite values per head or
     * the report refuses — malformed/non-finite coefficients are never
     * labelled fitted and never produce NaN probabilities as a
     * "valid" report. (Adoption itself is {@link VaepFitting}'s gate;
     * callers must only pass adopted vectors.)
     */
    public static Report value(List<StatsBombStore.Event> events,
                               String matchLabel, String sourceLabel,
                               boolean contiguous,
                               double[] scoreCoef, double[] concedeCoef) {
        boolean coefSupplied = scoreCoef != null || concedeCoef != null;
        boolean fitted = scoreCoef != null && concedeCoef != null
                && scoreCoef.length == VaepFitting.FEATURES
                && concedeCoef.length == VaepFitting.FEATURES
                && allFinite(scoreCoef) && allFinite(concedeCoef);
        String match = clean(matchLabel, "Imported match");
        String source = clean(sourceLabel, "imported events");
        Conversion c = convert(events);
        List<String> teams = new ArrayList<>();
        for (Action a : c.actions) {
            if (!teams.contains(a.team)) teams.add(a.team);
        }
        List<Action> none = Collections.emptyList();
        List<Aggregate> noAgg = Collections.emptyList();
        if (c.actions.size() < MIN_ACTIONS) {
            return new Report(false,
                    "Not valued: only " + c.actions.size()
                            + " convertible on-ball actions (need at least "
                            + MIN_ACTIONS + "). A handful of actions cannot carry a VAEP read.",
                    "Nicht bewertet: nur " + c.actions.size()
                            + " umwandelbare Aktionen am Ball (mindestens "
                            + MIN_ACTIONS + " nötig). Wenige Aktionen tragen keine VAEP-Auswertung.",
                    match, source, contiguous, c, teams, none, noAgg, noAgg,
                    none, none);
        }
        if (c.coverage < MIN_COVERAGE) {
            return new Report(false,
                    "Not valued: only " + Math.round(c.coverage * 100)
                            + "% of eligible events converted (need "
                            + Math.round(MIN_COVERAGE * 100)
                            + "%). The missing events would silently move every value.",
                    "Nicht bewertet: nur " + Math.round(c.coverage * 100)
                            + "% der geeigneten Ereignisse umgewandelt (nötig: "
                            + Math.round(MIN_COVERAGE * 100)
                            + "%). Die fehlenden Ereignisse würden jeden Wert still verschieben.",
                    match, source, contiguous, c, teams, none, noAgg, noAgg,
                    none, none);
        }
        if (teams.size() != 2) {
            return new Report(false,
                    "Not valued: events name " + teams.size()
                            + " team(s), VAEP needs exactly two — conceding is defined against an opponent.",
                    "Nicht bewertet: Ereignisse nennen " + teams.size()
                            + " Team(s), VAEP braucht genau zwei — Gegentore sind gegen einen Gegner definiert.",
                    match, source, contiguous, c, teams, none, noAgg, noAgg,
                    none, none);
        }

        if (coefSupplied && !fitted) {
            return new Report(false,
                    "Not valued: supplied refit coefficients are malformed "
                            + "(need " + VaepFitting.FEATURES + " finite "
                            + "values per head). Refusing rather than "
                            + "labelling them fitted or emitting NaN "
                            + "probabilities.",
                    "Nicht bewertet: Die gelieferten Refit-Koeffizienten "
                            + "sind fehlerhaft (nötig: "
                            + VaepFitting.FEATURES + " endliche Werte je "
                            + "Kopf). Abgelehnt, statt sie als angepasst zu "
                            + "beschriften oder NaN-Wahrscheinlichkeiten "
                            + "auszugeben.",
                    match, source, contiguous, c, teams, none, noAgg,
                    noAgg, none, none);
        }

        Action kickoff = kickoff();
        double baseScore = fitted ? pWithCoef(kickoff, null, scoreCoef)
                : pScore(kickoff, null);
        double baseConcede = fitted ? pWithCoef(kickoff, null, concedeCoef)
                : pConcede(kickoff, null);
        List<Action> actions = c.actions;
        for (int i = 0; i < actions.size(); i++) {
            Action a = actions.get(i);
            Action prev = i > 0 ? actions.get(i - 1) : null;
            a.pScore = fitted ? pWithCoef(a, prev, scoreCoef) : pScore(a, prev);
            a.pConcede = fitted ? pWithCoef(a, prev, concedeCoef)
                    : pConcede(a, prev);
            double beforeScore;
            double beforeConcede;
            if (prev == null || prev.period != a.period
                    || prev.result == Result.GOAL
                    || prev.result == Result.OWN_GOAL) {
                // Period start or restart after a goal: the goal
                // probability must not leak into the next action via
                // the perspective flip.
                beforeScore = baseScore;
                beforeConcede = baseConcede;
            } else if (prev.team.equals(a.team)) {
                beforeScore = prev.pScore;
                beforeConcede = prev.pConcede;
            } else {
                // Perspective flip: prev team's concede risk was this
                // team's scoring chance, and vice versa.
                beforeScore = prev.pConcede;
                beforeConcede = prev.pScore;
            }
            a.offensive = a.pScore - beforeScore;
            a.defensive = beforeConcede - a.pConcede;
            a.total = a.offensive + a.defensive;
        }

        List<Aggregate> players = aggregate(actions, true);
        List<Aggregate> teamTotals = aggregate(actions, false);
        List<Action> byTotal = new ArrayList<>(actions);
        byTotal.sort(Comparator.comparingDouble((Action a) -> a.total)
                .reversed().thenComparingInt(a -> a.index));
        List<Action> top = new ArrayList<>(
                byTotal.subList(0, Math.min(10, byTotal.size())));
        List<Action> bottom = new ArrayList<>();
        for (int i = byTotal.size() - 1;
             i >= Math.max(0, byTotal.size() - 5); i--) {
            bottom.add(byTotal.get(i));
        }
        Report report = new Report(true, "", "", match, source, contiguous, c,
                teams, actions, players, teamTotals, top, bottom);
        return fitted
                ? new Report(report, true,
                        "FITTED ON-DEVICE (holdout-checked, local pool)",
                        "AUF DEM GERÄT ANGEPASST (an zurückgehaltenen Spielen geprüft, lokaler Pool)",
                        "FITTED_ON_DEVICE_HOLDOUT_CHECKED")
                : report;
    }

    private static boolean allFinite(double[] values) {
        for (double v : values) if (!Double.isFinite(v)) return false;
        return true;
    }

    private static List<Aggregate> aggregate(List<Action> actions,
                                             boolean byPlayer) {
        Map<String, double[]> sums = new LinkedHashMap<>();
        Map<String, Integer> counts = new LinkedHashMap<>();
        Map<String, String[]> names = new LinkedHashMap<>();
        for (Action a : actions) {
            String label = byPlayer ? a.player : a.team;
            String key = a.team + "\u0000" + label;
            double[] s = sums.computeIfAbsent(key, k -> new double[3]);
            s[0] += a.offensive;
            s[1] += a.defensive;
            s[2] += a.total;
            counts.merge(key, 1, Integer::sum);
            names.putIfAbsent(key, new String[]{label, a.team});
        }
        List<Aggregate> out = new ArrayList<>();
        for (String key : sums.keySet()) {
            double[] s = sums.get(key);
            String[] n = names.get(key);
            out.add(new Aggregate(n[0], n[1], counts.get(key), s[0], s[1], s[2]));
        }
        out.sort(Comparator.comparingDouble((Aggregate g) -> g.total)
                .reversed()
                .thenComparing(Comparator.comparingInt(
                        (Aggregate g) -> g.actions).reversed())
                .thenComparing(g -> g.label));
        return out;
    }
}
