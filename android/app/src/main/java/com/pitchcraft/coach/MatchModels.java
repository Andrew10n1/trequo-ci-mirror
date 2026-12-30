package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Descriptive model depth within event data (Lane C data-10,
 * 22 Dec 2026): goalkeeper/post-shot proxy, set-piece value against
 * a pool baseline, sequence/phase segmentation and Elo-style
 * opponent strength.
 *
 * <p>Every number here is labelled DESCRIPTIVE and carries its
 * refusal gate with counts. None of it is the licensed-data version:
 * there is no shot placement in the event file, so the GK line is
 * explicitly NOT xGOT/PSxG; set-piece value reuses provider xG
 * linked to deliveries by {@link SetPieceAnalysis}; sequences are
 * reconstructed from team changes because the stored events carry
 * no possession id; Elo constants (K, home advantage, start rating)
 * are ASSUMED and stated, fitted to nothing. Pure Java.
 */
final class MatchModels {

    private MatchModels() {
    }

    static String fmt(double v) {
        if (!Double.isFinite(v)) return "—";
        return String.format(Locale.ROOT, "%.2f", v);
    }

    // ---- goalkeeper / post-shot descriptive ------------------------------

    /** On-target floor before any GK verdict (existing post-shot floor). */
    static final int MIN_ON_TARGET = 15;

    static final class Goalkeeper {
        final String team;
        final int shotsFaced;
        final int onTarget;
        final int goalsConceded;
        /** Provider (pre-shot) xG of on-target shots faced. */
        final double preShotXgOnTarget;
        final int shotsWithXg;
        final int freezeFrameShots;
        final int gkLocatedShots;
        /** Mean GK distance from goal line (yards) where located, NaN if none. */
        final double meanGkDistanceFromLine;
        final boolean refused;

        Goalkeeper(String team, int shotsFaced, int onTarget,
                   int goalsConceded, double preShotXgOnTarget,
                   int shotsWithXg, int freezeFrameShots,
                   int gkLocatedShots, double meanGkDistanceFromLine,
                   boolean refused) {
            this.team = team;
            this.shotsFaced = shotsFaced;
            this.onTarget = onTarget;
            this.goalsConceded = goalsConceded;
            this.preShotXgOnTarget = preShotXgOnTarget;
            this.shotsWithXg = shotsWithXg;
            this.freezeFrameShots = freezeFrameShots;
            this.gkLocatedShots = gkLocatedShots;
            this.meanGkDistanceFromLine = meanGkDistanceFromLine;
            this.refused = refused;
        }

        /** Pre-shot xG minus goals: positive = conceded fewer than chances. */
        double preventedVsPreShot() {
            return preShotXgOnTarget - goalsConceded;
        }

        String reading(boolean german) {
            String base = german
                    ? team + " Torwart-Linie (beschreibend, NICHT xGOT/PSxG "
                            + "— die Datei hat keine Schussplatzierung): "
                            + onTarget + " Schüsse aufs Tor von "
                            + shotsFaced + ", " + goalsConceded
                            + " Gegentore, " + fmt(preShotXgOnTarget)
                            + " Provider-xG (vor dem Schuss) dieser "
                            + "Schüsse aufs Tor"
                    : team + " goalkeeper line (descriptive, NOT "
                            + "xGOT/PSxG — the file has no shot placement): "
                            + onTarget + " on target of " + shotsFaced
                            + " shots faced, " + goalsConceded
                            + " conceded, " + fmt(preShotXgOnTarget)
                            + " provider (pre-shot) xG on those on-target "
                            + "shots";
            if (refused) {
                return base + (german
                        ? ". Urteil abgelehnt: unter " + MIN_ON_TARGET
                                + " Schüssen aufs Tor ist das Rauschen. "
                                + "Freeze Frames bei " + freezeFrameShots
                                + " Schüssen, Torwart lokalisiert bei "
                                + gkLocatedShots + "."
                        : ". Verdict refused: below " + MIN_ON_TARGET
                                + " on-target shots this is noise. Freeze "
                                + "frames on " + freezeFrameShots
                                + " shots, GK located on " + gkLocatedShots
                                + ".");
            }
            String gk = gkLocatedShots > 0
                    ? (german
                            ? " Torwart im Mittel " + fmt(meanGkDistanceFromLine)
                                    + " Yards vor der Linie (n="
                                    + gkLocatedShots + " Freeze Frames)."
                            : " GK on average "
                                    + fmt(meanGkDistanceFromLine)
                                    + " yards off the line (n="
                                    + gkLocatedShots + " freeze frames).")
                    : (german
                            ? " Kein Torwart in Freeze Frames lokalisiert."
                            : " No GK located in freeze frames.");
            return base + (german
                    ? ", also " + fmt(preventedVsPreShot())
                            + " Tore weniger als die Chancen (vor dem "
                            + "Schuss) erwarten ließen. Das trennt "
                            + "Schussqualität von Platzierung nicht — "
                            + "echtes PSxG braucht Platzierungsdaten."
                    : ", i.e. " + fmt(preventedVsPreShot())
                            + " goals fewer than the (pre-shot) chances "
                            + "expected. This does not separate shot "
                            + "quality from placement — real PSxG needs "
                            + "placement data.") + gk;
        }

        MetricExplainer.Explanation explanation() {
            return new MetricExplainer.Explanation(
                    "gk-descriptive",
                    reading(false), reading(true),
                    "It does not prove shot-stopping skill: placement, "
                            + "deflections and screens are not recorded.",
                    "Es beweist keine Paradenqualität: Platzierung, "
                            + "Abfälschungen und Sichtbehinderung sind "
                            + "nicht aufgezeichnet.",
                    onTarget + " on-target shots faced; verdict floor "
                            + MIN_ON_TARGET + ".",
                    onTarget + " Schüsse aufs Tor; Urteilsgrenze "
                            + MIN_ON_TARGET + ".",
                    "Watch the conceded on-target shots and grade "
                            + "placement by eye before coaching the keeper.",
                    "Die Gegentore aufs Tor ansehen und die Platzierung "
                            + "mit dem Auge bewerten, bevor der Torwart "
                            + "trainiert wird.",
                    "Which goals were actually saveable?",
                    "Welche Tore waren wirklich haltbar?",
                    "Trequo-computed from imported event data; "
                            + MetricExplainer.DataKind.EVENT.caveatEn,
                    "Von Trequo aus importierten Ereignisdaten "
                            + "berechnet; "
                            + MetricExplainer.DataKind.EVENT.caveatDe);
        }
    }

    static boolean isOnTarget(StatsBombStore.Event e) {
        return e != null && "Shot".equals(e.type)
                && ("Goal".equals(e.outcome) || "Saved".equals(e.outcome)
                        || "Saved To Post".equals(e.outcome));
    }

    /** GK line for {@code team} from the opponent's shots in these events. */
    static Goalkeeper goalkeeper(List<StatsBombStore.Event> events,
                                 String team) {
        int faced = 0;
        int onTarget = 0;
        int goals = 0;
        int withXg = 0;
        int freeze = 0;
        int gkLocated = 0;
        double xgOnTarget = 0;
        double gkDistanceSum = 0;
        if (events != null) {
            for (StatsBombStore.Event e : events) {
                if (e == null || !"Shot".equals(e.type)) continue;
                if (team != null && team.equals(e.team)) continue;
                faced++;
                if (e.xg != null) withXg++;
                if (isOnTarget(e)) {
                    onTarget++;
                    xgOnTarget += e.xg == null ? 0.0
                            : Math.max(0.0, e.xg.doubleValue());
                }
                if (StatsBombStore.isGoal(e)) goals++;
                if (e.freezeFrame != null && !e.freezeFrame.isEmpty()) {
                    freeze++;
                    for (StatsBombStore.FreezePlayer f : e.freezeFrame) {
                        if (f != null && !f.teammate && f.isGoalkeeper()) {
                            gkLocated++;
                            gkDistanceSum += Math.max(0.0, 120.0 - f.x);
                            break;
                        }
                    }
                }
            }
        }
        return new Goalkeeper(team == null ? "" : team, faced, onTarget,
                goals, xgOnTarget, withXg, freeze, gkLocated,
                gkLocated == 0 ? Double.NaN : gkDistanceSum / gkLocated,
                onTarget < MIN_ON_TARGET);
    }

    /** Pooled GK line across matches (team matched by name). */
    static Goalkeeper goalkeeperPool(List<StatsBombStore.Match> pool,
                                     String team) {
        List<StatsBombStore.Event> all = new ArrayList<>();
        if (pool != null) {
            for (StatsBombStore.Match match : pool) {
                if (match == null || match.truncated
                        || match.events == null) continue;
                if (!team.equals(match.homeTeam)
                        && !team.equals(match.awayTeam)) continue;
                all.addAll(match.events);
            }
        }
        return goalkeeper(all, team);
    }

    // ---- set-piece value ---------------------------------------------------

    static final int MIN_SET_PIECE_DELIVERIES = 5;
    static final int MIN_BASELINE_DELIVERIES = 30;

    static final class SetPieceValue {
        final String team;
        final int deliveries;
        final int corners;
        final int freeKicks;
        final double linkedXg;
        final int linkedShots;
        final int linkedGoals;
        final int baselineDeliveries;
        final double baselineXgPerDelivery;
        final boolean refused;

        SetPieceValue(String team, int deliveries, int corners,
                      int freeKicks, double linkedXg, int linkedShots,
                      int linkedGoals, int baselineDeliveries,
                      double baselineXgPerDelivery, boolean refused) {
            this.team = team;
            this.deliveries = deliveries;
            this.corners = corners;
            this.freeKicks = freeKicks;
            this.linkedXg = linkedXg;
            this.linkedShots = linkedShots;
            this.linkedGoals = linkedGoals;
            this.baselineDeliveries = baselineDeliveries;
            this.baselineXgPerDelivery = baselineXgPerDelivery;
            this.refused = refused;
        }

        double xgPerDelivery() {
            return deliveries == 0 ? Double.NaN : linkedXg / deliveries;
        }

        String reading(boolean german) {
            if (refused) {
                return german
                        ? team + " Standardwert abgelehnt: " + deliveries
                                + " eigene Hereingaben (nötig "
                                + MIN_SET_PIECE_DELIVERIES + "), "
                                + baselineDeliveries
                                + " Baseline-Hereingaben im Pool ohne "
                                + "dieses Spiel (nötig "
                                + MIN_BASELINE_DELIVERIES + ")."
                        : team + " set-piece value refused: " + deliveries
                                + " own deliveries (need "
                                + MIN_SET_PIECE_DELIVERIES + "), "
                                + baselineDeliveries
                                + " baseline deliveries in the pool "
                                + "excluding this match (need "
                                + MIN_BASELINE_DELIVERIES + ").";
            }
            return german
                    ? team + " Standards (beschreibend): " + deliveries
                            + " Hereingaben (" + corners + " Ecken, "
                            + freeKicks + " Freistöße), " + linkedShots
                            + " verknüpfte Schüsse, " + fmt(linkedXg)
                            + " Provider-xG, " + linkedGoals + " Tore = "
                            + fmt(xgPerDelivery())
                            + " xG pro Hereingabe vs Pool-Baseline "
                            + fmt(baselineXgPerDelivery) + " ("
                            + baselineDeliveries
                            + " Hereingaben, dieses Spiel ausgeschlossen). "
                            + "Verknüpfung ist ein Zeitfenster, kein "
                            + "Kausalnachweis."
                    : team + " set pieces (descriptive): " + deliveries
                            + " deliveries (" + corners + " corners, "
                            + freeKicks + " free kicks), " + linkedShots
                            + " linked shots, " + fmt(linkedXg)
                            + " provider xG, " + linkedGoals + " goals = "
                            + fmt(xgPerDelivery())
                            + " xG per delivery vs pool baseline "
                            + fmt(baselineXgPerDelivery) + " ("
                            + baselineDeliveries
                            + " deliveries, this match excluded). Linkage "
                            + "is a time window, not causal proof.";
        }

        MetricExplainer.Explanation explanation() {
            return new MetricExplainer.Explanation(
                    "set-piece-value",
                    reading(false), reading(true),
                    "It does not prove routine quality: opponent "
                            + "marking and delivery difficulty differ.",
                    "Es beweist keine Qualität der Routine: "
                            + "Gegnerdeckung und Schwierigkeit der "
                            + "Hereingabe unterscheiden sich.",
                    deliveries + " deliveries vs " + baselineDeliveries
                            + " baseline deliveries.",
                    deliveries + " Hereingaben vs "
                            + baselineDeliveries
                            + " Baseline-Hereingaben.",
                    "Watch deliveries with no linked shot: first "
                            + "contact or delivery?",
                    "Hereingaben ohne verknüpften Schuss ansehen: "
                            + "erster Kontakt oder Hereingabe?",
                    "Are we attacking the zones our deliveries reach?",
                    "Greifen wir die Zonen an, die unsere Hereingaben "
                            + "erreichen?",
                    "Trequo-computed from imported event data; "
                            + MetricExplainer.DataKind.EVENT.caveatEn,
                    "Von Trequo aus importierten Ereignisdaten "
                            + "berechnet; "
                            + MetricExplainer.DataKind.EVENT.caveatDe);
        }
    }

    /**
     * Set-piece value for one team in one match vs the pool baseline
     * (all other pooled matches, both teams' deliveries, subject
     * match excluded so the baseline cannot contain the subject).
     */
    static SetPieceValue setPieceValue(List<StatsBombStore.Match> pool,
                                       StatsBombStore.Match subject,
                                       String team) {
        SetPieceAnalysis.Report own = subject == null ? null
                : SetPieceAnalysis.report(subject.events, team);
        int deliveries = own == null ? 0 : own.deliveries.size();
        int corners = own == null ? 0 : own.corners();
        double linkedXg = 0;
        int linkedShots = 0;
        int linkedGoals = 0;
        if (own != null) {
            for (SetPieceAnalysis.Delivery d : own.deliveries) {
                linkedXg += d.linkedXg;
                linkedShots += d.linkedShots;
                linkedGoals += d.linkedGoals;
            }
        }
        int baselineDeliveries = 0;
        double baselineXg = 0;
        if (pool != null) {
            for (StatsBombStore.Match match : pool) {
                if (match == null || match == subject || match.truncated
                        || match.events == null) continue;
                for (String side : new String[]{match.homeTeam, match.awayTeam}) {
                    if (side == null || side.isEmpty()) continue;
                    SetPieceAnalysis.Report report =
                            SetPieceAnalysis.report(match.events, side);
                    baselineDeliveries += report.deliveries.size();
                    for (SetPieceAnalysis.Delivery d : report.deliveries) {
                        baselineXg += d.linkedXg;
                    }
                }
            }
        }
        double baseline = baselineDeliveries == 0 ? Double.NaN
                : baselineXg / baselineDeliveries;
        boolean refused = deliveries < MIN_SET_PIECE_DELIVERIES
                || baselineDeliveries < MIN_BASELINE_DELIVERIES;
        return new SetPieceValue(team == null ? "" : team, deliveries,
                corners, deliveries - corners, linkedXg, linkedShots,
                linkedGoals, baselineDeliveries, baseline, refused);
    }

    // ---- sequence / phase segmentation -------------------------------------

    static final int MIN_SEQUENCES = 20;
    /** ASSUMED counter threshold: start outside final third, shot/FT entry fast. */
    static final int COUNTER_MAX_SECONDS = 15;

    static final class Sequences {
        final String team;
        final int sequences;
        final int buildUpSequences;
        final int buildUpReachedFinalThird;
        final int reachedFinalThird;
        final int reachedBox;
        final int endedShot;
        final int goals;
        final int counters;
        final double meanPasses;
        final double meanDurationSeconds;
        final boolean refused;

        Sequences(String team, int sequences, int buildUpSequences,
                  int buildUpReachedFinalThird, int reachedFinalThird,
                  int reachedBox, int endedShot, int goals, int counters,
                  double meanPasses, double meanDurationSeconds,
                  boolean refused) {
            this.team = team;
            this.sequences = sequences;
            this.buildUpSequences = buildUpSequences;
            this.buildUpReachedFinalThird = buildUpReachedFinalThird;
            this.reachedFinalThird = reachedFinalThird;
            this.reachedBox = reachedBox;
            this.endedShot = endedShot;
            this.goals = goals;
            this.counters = counters;
            this.meanPasses = meanPasses;
            this.meanDurationSeconds = meanDurationSeconds;
            this.refused = refused;
        }

        String reading(boolean german) {
            if (refused) {
                return german
                        ? team + " Sequenzen abgelehnt: nur " + sequences
                                + " rekonstruierte Ballbesitzphasen (nötig "
                                + MIN_SEQUENCES + ")."
                        : team + " sequences refused: only " + sequences
                                + " reconstructed possessions (need "
                                + MIN_SEQUENCES + ").";
            }
            return german
                    ? team + " Sequenzen (beschreibend; Ballbesitz aus "
                            + "Teamwechseln rekonstruiert, keine "
                            + "Possession-ID in der Datei): " + sequences
                            + " Phasen, im Mittel " + fmt(meanPasses)
                            + " Pässe / " + fmt(meanDurationSeconds)
                            + " s; " + reachedFinalThird
                            + " erreichten das Angriffsdrittel, "
                            + reachedBox + " den Strafraum, " + endedShot
                            + " endeten mit Schuss (" + goals + " Tore). "
                            + "Spielaufbau aus dem eigenen Drittel: "
                            + buildUpSequences + " Phasen, "
                            + buildUpReachedFinalThird
                            + " erreichten das Angriffsdrittel. Konter "
                            + "(Start außerhalb Angriffsdrittel, Schuss/"
                            + "Eintritt binnen " + COUNTER_MAX_SECONDS
                            + " s, ANGENOMMENE Schwelle): " + counters + "."
                    : team + " sequences (descriptive; possession "
                            + "reconstructed from team changes, no "
                            + "possession id in the file): " + sequences
                            + " phases, mean " + fmt(meanPasses)
                            + " passes / " + fmt(meanDurationSeconds)
                            + " s; " + reachedFinalThird
                            + " reached the final third, " + reachedBox
                            + " the box, " + endedShot
                            + " ended in a shot (" + goals + " goals). "
                            + "Build-up from own third: "
                            + buildUpSequences + " phases, "
                            + buildUpReachedFinalThird
                            + " reached the final third. Counters (start "
                            + "outside final third, shot/entry within "
                            + COUNTER_MAX_SECONDS
                            + " s, ASSUMED threshold): " + counters + ".";
        }

        MetricExplainer.Explanation explanation() {
            return new MetricExplainer.Explanation(
                    "sequences",
                    reading(false), reading(true),
                    "It does not prove a phase model: restarts, fouls "
                            + "and second balls blur reconstructed "
                            + "possession boundaries.",
                    "Es beweist kein Phasenmodell: Standards, Fouls "
                            + "und zweite Bälle verwischen die "
                            + "rekonstruierten Ballbesitzgrenzen.",
                    sequences + " reconstructed sequences; floor "
                            + MIN_SEQUENCES + ".",
                    sequences + " rekonstruierte Sequenzen; Grenze "
                            + MIN_SEQUENCES + ".",
                    "Watch build-ups that died before the final third "
                            + "and name the exit that failed.",
                    "Spielaufbau-Phasen ansehen, die vor dem "
                            + "Angriffsdrittel endeten, und den "
                            + "gescheiterten Ausgang benennen.",
                    "Where does our build-up actually break?",
                    "Wo bricht unser Spielaufbau wirklich?",
                    "Trequo-computed from imported event data; "
                            + MetricExplainer.DataKind.EVENT.caveatEn,
                    "Von Trequo aus importierten Ereignisdaten "
                            + "berechnet; "
                            + MetricExplainer.DataKind.EVENT.caveatDe);
        }
    }

    private static boolean isPossessionEvent(String type) {
        return "Pass".equals(type) || "Carry".equals(type)
                || "Shot".equals(type) || "Dribble".equals(type)
                || "Ball Recovery".equals(type)
                || "Interception".equals(type)
                || (type != null && type.startsWith("Ball Receipt"));
    }

    /**
     * Segment one team's possessions. A sequence is a maximal run
     * of possession events by the team in match order (period change
     * or opponent possession event ends it). Coordinates are read in
     * the team's attacking frame as stored (StatsBomb convention).
     */
    static Sequences sequences(List<StatsBombStore.Event> events,
                               String team) {
        int sequences = 0;
        int buildUp = 0;
        int buildUpFt = 0;
        int reachedFt = 0;
        int reachedBox = 0;
        int endedShot = 0;
        int goals = 0;
        int counters = 0;
        long totalPasses = 0;
        double totalDuration = 0;

        boolean open = false;
        int period = -1;
        double startX = Double.NaN;
        double maxX = Double.NaN;
        boolean box = false;
        boolean shot = false;
        boolean goal = false;
        int passes = 0;
        int startSecond = 0;
        int lastSecond = 0;
        int ftSecond = -1;

        List<StatsBombStore.Event> ordered = StatsBombAnalysis.ordered(events);
        for (int i = 0; i <= ordered.size(); i++) {
            StatsBombStore.Event e = i < ordered.size() ? ordered.get(i) : null;
            boolean mine = e != null && team != null && team.equals(e.team)
                    && isPossessionEvent(e.type);
            boolean boundary = e == null
                    || (open && e.period != period)
                    || (!mine && e != null && isPossessionEvent(e.type)
                            && e.team != null && !e.team.isEmpty()
                            && (team == null || !team.equals(e.team)));
            if (open && boundary) {
                sequences++;
                totalPasses += passes;
                totalDuration += Math.max(0, lastSecond - startSecond);
                boolean ft = maxX >= 80.0;
                if (ft) reachedFt++;
                if (box) reachedBox++;
                if (shot) endedShot++;
                if (goal) goals++;
                if (startX < 40.0) {
                    buildUp++;
                    if (ft) buildUpFt++;
                }
                int decisive = shot ? lastSecond
                        : ftSecond >= 0 ? ftSecond : -1;
                if (startX < 80.0 && decisive >= 0
                        && decisive - startSecond <= COUNTER_MAX_SECONDS
                        && (shot || ft)) {
                    counters++;
                }
                open = false;
            }
            if (!mine) continue;
            if (!open) {
                open = true;
                period = e.period;
                startX = e.x == null ? Double.NaN : e.x.doubleValue();
                maxX = startX;
                box = false;
                shot = false;
                goal = false;
                passes = 0;
                startSecond = StatsBombAnalysis.timeSeconds(e);
                ftSecond = -1;
            }
            lastSecond = StatsBombAnalysis.timeSeconds(e);
            if ("Pass".equals(e.type)) passes++;
            if ("Shot".equals(e.type)) {
                shot = true;
                if (StatsBombStore.isGoal(e)) goal = true;
            }
            double[] xs = {e.x == null ? Double.NaN : e.x.doubleValue(),
                    e.endX == null ? Double.NaN : e.endX.doubleValue()};
            double[] ys = {e.y == null ? Double.NaN : e.y.doubleValue(),
                    e.endY == null ? Double.NaN : e.endY.doubleValue()};
            for (int k = 0; k < 2; k++) {
                if (Double.isFinite(xs[k])) {
                    if (!Double.isFinite(maxX) || xs[k] > maxX) maxX = xs[k];
                    if (xs[k] >= 80.0 && ftSecond < 0) {
                        ftSecond = lastSecond;
                    }
                    if (xs[k] >= 102.0 && Double.isFinite(ys[k])
                            && ys[k] >= 18.0 && ys[k] <= 62.0) {
                        box = true;
                    }
                }
            }
        }
        return new Sequences(team == null ? "" : team, sequences, buildUp,
                buildUpFt, reachedFt, reachedBox, endedShot, goals,
                counters,
                sequences == 0 ? Double.NaN
                        : (double) totalPasses / sequences,
                sequences == 0 ? Double.NaN
                        : totalDuration / sequences,
                sequences < MIN_SEQUENCES);
    }

    // ---- Elo-style opponent strength ---------------------------------------

    static final double ELO_START = 1500.0;
    /** ASSUMED K factor (not fitted). */
    static final double ELO_K = 20.0;
    /** ASSUMED home advantage in Elo points (not fitted). */
    static final double ELO_HOME = 55.0;
    static final int MIN_ELO_MATCHES = 10;
    static final int MIN_ELO_TEAM_MATCHES = 3;

    static final class EloLine {
        final String team;
        final double rating;
        final int matches;

        EloLine(String team, double rating, int matches) {
            this.team = team;
            this.rating = rating;
            this.matches = matches;
        }
    }

    static final class Elo {
        final List<EloLine> table;
        final int matchesUsed;
        final int matchesExcludedNoScore;
        final int undatedMatches;
        final boolean refused;

        Elo(List<EloLine> table, int matchesUsed,
            int matchesExcludedNoScore, int undatedMatches,
            boolean refused) {
            this.table = Collections.unmodifiableList(table);
            this.matchesUsed = matchesUsed;
            this.matchesExcludedNoScore = matchesExcludedNoScore;
            this.undatedMatches = undatedMatches;
            this.refused = refused;
        }

        EloLine find(String team) {
            for (EloLine line : table) {
                if (line.team.equals(team)) return line;
            }
            return null;
        }

        /** Expected score (win=1, draw=0.5) of home vs away, ASSUMED constants. */
        double expectedScore(String home, String away) {
            EloLine h = find(home);
            EloLine a = find(away);
            if (h == null || a == null) return Double.NaN;
            return 1.0 / (1.0 + Math.pow(10.0,
                    -((h.rating + ELO_HOME) - a.rating) / 400.0));
        }

        String reading(boolean german) {
            if (refused) {
                return german
                        ? "Elo-artige Gegnerstärke abgelehnt: nur "
                                + matchesUsed
                                + " Poolspiele mit Ergebnis (nötig "
                                + MIN_ELO_MATCHES + "), "
                                + matchesExcludedNoScore
                                + " ohne Ergebnis ausgeschlossen."
                        : "Elo-style opponent strength refused: only "
                                + matchesUsed
                                + " pooled matches with a score (need "
                                + MIN_ELO_MATCHES + "), "
                                + matchesExcludedNoScore
                                + " excluded without a score.";
            }
            StringBuilder sb = new StringBuilder(german
                    ? "Elo-artige Stärke (beschreibend, nur importierter "
                            + "Pool; ANGENOMMEN K=" + (int) ELO_K
                            + ", Heimvorteil " + (int) ELO_HOME
                            + ", Start " + (int) ELO_START
                            + ", nichts angepasst): "
                    : "Elo-style strength (descriptive, imported pool "
                            + "only; ASSUMED K=" + (int) ELO_K
                            + ", home advantage " + (int) ELO_HOME
                            + ", start " + (int) ELO_START
                            + ", nothing fitted): ");
            int shown = Math.min(table.size(), 8);
            for (int i = 0; i < shown; i++) {
                EloLine line = table.get(i);
                if (i > 0) sb.append("; ");
                sb.append(line.team).append(' ')
                        .append(Math.round(line.rating))
                        .append(" (").append(line.matches)
                        .append(german ? " Spiele)" : " matches)");
            }
            sb.append(german
                    ? ". " + matchesUsed + " Spiele gewertet, "
                            + undatedMatches + " ohne Datum ans Ende "
                            + "sortiert. Wenig Spiele = Rating nahe Start, "
                            + "kein Ligavergleich."
                    : ". " + matchesUsed + " matches rated, "
                            + undatedMatches + " undated sorted last. "
                            + "Few matches = rating near start, not a "
                            + "league comparison.");
            return sb.toString();
        }

        MetricExplainer.Explanation explanation() {
            return new MetricExplainer.Explanation(
                    "elo-descriptive",
                    reading(false), reading(true),
                    "It does not prove true strength: constants are "
                            + "assumed and the pool is whatever was "
                            + "imported, not a league.",
                    "Es beweist keine wahre Stärke: Konstanten sind "
                            + "angenommen und der Pool ist das "
                            + "Importierte, keine Liga.",
                    matchesUsed + " rated matches; floor "
                            + MIN_ELO_MATCHES + ".",
                    matchesUsed + " gewertete Spiele; Grenze "
                            + MIN_ELO_MATCHES + ".",
                    "Check whether the opponent's rating rests on "
                            + "fewer than " + MIN_ELO_TEAM_MATCHES
                            + " matches before adjusting anything by it.",
                    "Prüfen, ob das Gegner-Rating auf weniger als "
                            + MIN_ELO_TEAM_MATCHES
                            + " Spielen ruht, bevor etwas damit "
                            + "bereinigt wird.",
                    "Is this opponent strong, or just new to the pool?",
                    "Ist dieser Gegner stark oder nur neu im Pool?",
                    "Trequo-computed from imported match scores; "
                            + MetricExplainer.DataKind.EVENT.caveatEn,
                    "Von Trequo aus importierten Ergebnissen "
                            + "berechnet; "
                            + MetricExplainer.DataKind.EVENT.caveatDe);
        }
    }

    /**
     * Elo over pooled results in date order (undated last, counted;
     * ties by team names so the order is deterministic). Truncated
     * matches still carry a real score, so they count here — the
     * score is not an event count.
     */
    static Elo elo(List<StatsBombStore.Match> pool) {
        List<StatsBombStore.Match> usable = new ArrayList<>();
        int noScore = 0;
        int undated = 0;
        if (pool != null) {
            for (StatsBombStore.Match match : pool) {
                if (match == null) continue;
                if (match.homeScore == null || match.awayScore == null
                        || match.homeTeam == null || match.homeTeam.isEmpty()
                        || match.awayTeam == null
                        || match.awayTeam.isEmpty()) {
                    noScore++;
                    continue;
                }
                usable.add(match);
                if (match.date == null || match.date.trim().isEmpty()) {
                    undated++;
                }
            }
        }
        Collections.sort(usable, new Comparator<StatsBombStore.Match>() {
            @Override
            public int compare(StatsBombStore.Match a,
                               StatsBombStore.Match b) {
                String da = a.date == null ? "" : a.date.trim();
                String db = b.date == null ? "" : b.date.trim();
                if (da.isEmpty() != db.isEmpty()) return da.isEmpty() ? 1 : -1;
                int c = da.compareTo(db);
                if (c != 0) return c;
                c = a.homeTeam.compareTo(b.homeTeam);
                return c != 0 ? c : a.awayTeam.compareTo(b.awayTeam);
            }
        });
        Map<String, double[]> ratings = new LinkedHashMap<>();
        for (StatsBombStore.Match match : usable) {
            double[] home = ratings.get(match.homeTeam);
            if (home == null) {
                home = new double[]{ELO_START, 0};
                ratings.put(match.homeTeam, home);
            }
            double[] away = ratings.get(match.awayTeam);
            if (away == null) {
                away = new double[]{ELO_START, 0};
                ratings.put(match.awayTeam, away);
            }
            double expected = 1.0 / (1.0 + Math.pow(10.0,
                    -((home[0] + ELO_HOME) - away[0]) / 400.0));
            double score = match.homeScore > match.awayScore ? 1.0
                    : match.homeScore.equals(match.awayScore) ? 0.5 : 0.0;
            double delta = ELO_K * (score - expected);
            home[0] += delta;
            away[0] -= delta;
            home[1]++;
            away[1]++;
        }
        List<EloLine> table = new ArrayList<>();
        for (Map.Entry<String, double[]> en : ratings.entrySet()) {
            table.add(new EloLine(en.getKey(), en.getValue()[0],
                    (int) en.getValue()[1]));
        }
        Collections.sort(table, new Comparator<EloLine>() {
            @Override
            public int compare(EloLine a, EloLine b) {
                int c = Double.compare(b.rating, a.rating);
                return c != 0 ? c : a.team.compareTo(b.team);
            }
        });
        return new Elo(table, usable.size(), noScore, undated,
                usable.size() < MIN_ELO_MATCHES);
    }
}
