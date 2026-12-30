package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Match engine (lane 8, 22 Dec 2026): the in-match / post-match read the
 * pro tools (Hudl / StatsBomb IQ class) give and Trequo only had in pieces
 * — {@link PossessionMomentum} (final-third share), {@link StatsBombAnalysis}
 * PPDA/field-tilt/set-piece groups, {@link HalftimeTalkEngine} (one fixed
 * practice match). This engine joins them into one event-data read:
 * phase segmentation, xG momentum, chance quality, pressing by block,
 * set-piece threat per delivery, substitution impact, and a generated
 * half-time report.
 *
 * <p>Honesty contract, same as the rest of the app: event data only
 * (never tracking, never pitch control); every number carries its n;
 * trimmed samples are refused for phase/pressing reads (a trimmed file's
 * counts are the sample's, not the match's); substitution impact is
 * descriptive pre/post change, never causal; xG is the provider's when
 * present and absent — never invented — when it is not. Pure Java.
 */
final class MatchEngine {

    private MatchEngine() {}

    /** Below this many events the file is a trimmed sample, not a match. */
    static final int MIN_EVENTS_FULL = 1200;
    static final int BLOCK_MIN = 5;
    /** A chance at or above this provider xG is a "big chance" (stated cut). */
    static final double BIG_CHANCE_XG = 0.30;
    /** Shot within this many seconds of a set-piece delivery counts as its threat. */
    static final int SET_PIECE_WINDOW_S = 8;

    enum Phase { SUSTAINED_PRESSURE, TERRITORIAL_EDGE, BALANCED, UNDER_PRESSURE, DEEP_DEFENCE, NO_DATA }

    static final class Block {
        final int startMinute;
        double homeXg, awayXg;
        int homeFinalThird, awayFinalThird, homeShots, awayShots;
        int homePressActions, awayPressActions, homePasses, awayPasses;
        Phase phase = Phase.NO_DATA;
        Block(int startMinute) { this.startMinute = startMinute; }
        double tilt() {
            int t = homeFinalThird + awayFinalThird;
            return t == 0 ? Double.NaN : (double) homeFinalThird / t;
        }
    }

    static final class ChanceQuality {
        int shots, shotsWithXg, bigChances, openPlayShots, setPieceShots, penalties;
        double xg, openPlayXg, setPieceXg;
        double xgPerShot() { return shotsWithXg == 0 ? Double.NaN : xg / shotsWithXg; }
    }

    static final class SetPieceThreat {
        int deliveries, deliveriesWithShot;
        /** Unique window shots with / without valid provider xG. */
        int windowShotsWithXg, windowShotsWithoutXg;
        double xgFromDeliveries;
        /**
         * xG per delivery, or NaN when it is not readable: no deliveries,
         * a window shot whose provider xG is unknown (unknown is never
         * counted as 0), or a non-finite/negative xG sum. Deliveries with
         * no window shot at all read as a measured 0.
         */
        double xgPerDelivery() {
            return deliveries == 0 || windowShotsWithoutXg > 0
                    || !Double.isFinite(xgFromDeliveries) || xgFromDeliveries < 0
                    ? Double.NaN : xgFromDeliveries / deliveries;
        }
        /** Renderable rate: exact, a labelled lower bound, or a refusal. */
        String xgPerDeliveryText(boolean german) {
            if (deliveries == 0) return german
                    ? "nicht lesbar (keine Hereingaben)"
                    : "not readable (no deliveries)";
            if (!Double.isFinite(xgFromDeliveries) || xgFromDeliveries < 0) return german
                    ? "nicht lesbar (xG-Wert ungültig)"
                    : "not readable (xG value invalid)";
            if (windowShotsWithoutXg > 0 && windowShotsWithXg == 0) return german
                    ? "nicht lesbar (Abschlüsse im Fenster ohne Anbieter-xG)"
                    : "not readable (window shots carry no provider xG)";
            if (windowShotsWithoutXg > 0) return String.format(Locale.ROOT, german
                    ? "≥%.3f (Untergrenze; %d Abschluss/Abschlüsse im Fenster ohne Anbieter-xG ausgeschlossen, nie als 0 gezählt)"
                    : "≥%.3f (lower bound; %d window shot(s) without provider xG excluded, never counted as 0)",
                    xgFromDeliveries / deliveries, windowShotsWithoutXg);
            return String.format(Locale.ROOT, "%.3f", xgFromDeliveries / deliveries);
        }
    }

    static final class SubImpact {
        String team = "", off = "", on = "";
        int minute;
        boolean readable;
        double xgDiffRateBefore, xgDiffRateAfter; // per 15 min, team minus opponent
        String reasonEn = "", reasonDe = "";
    }

    static final class Report {
        boolean valid;
        String reasonEn = "", reasonDe = "";
        String home = "", away = "";
        int events;
        boolean trimmed;
        final List<Block> blocks = new ArrayList<>();
        final ChanceQuality homeChances = new ChanceQuality();
        final ChanceQuality awayChances = new ChanceQuality();
        final SetPieceThreat homeSetPieces = new SetPieceThreat();
        final SetPieceThreat awaySetPieces = new SetPieceThreat();
        final List<SubImpact> subs = new ArrayList<>();
        double homeXg, awayXg;
        int homeGoals, awayGoals;
        /** Rolling xG-difference momentum at each block end (EWMA, halflife 10 min). */
        final List<Double> momentum = new ArrayList<>();

        List<String> lines(boolean german) {
            List<String> out = new ArrayList<>();
            if (!valid) { out.add(german ? reasonDe : reasonEn); return out; }
            // Absent provider xG must not render as a measured 0.00.
            boolean anyXg = homeChances.shotsWithXg + awayChances.shotsWithXg > 0
                    && Double.isFinite(homeXg) && Double.isFinite(awayXg)
                    && homeXg >= 0 && awayXg >= 0;
            out.add(anyXg ? String.format(Locale.ROOT, german
                    ? "%s %d–%d %s · xG %.2f–%.2f (Anbieter-xG, Ereignisdaten, kein Tracking)"
                    : "%s %d–%d %s · xG %.2f–%.2f (provider xG, event data, not tracking)",
                    home, homeGoals, awayGoals, away, homeXg, awayXg)
                    : String.format(Locale.ROOT, german
                    ? "%s %d–%d %s · kein lesbares Anbieter-xG in der Datei (Ereignisdaten, kein Tracking)"
                    : "%s %d–%d %s · no readable provider xG in file (event data, not tracking)",
                    home, homeGoals, awayGoals, away));
            out.add(chanceLine(home, homeChances, german));
            out.add(chanceLine(away, awayChances, german));
            out.add(setPieceLine(home, homeSetPieces, german));
            out.add(setPieceLine(away, awaySetPieces, german));
            if (trimmed) {
                out.add(german
                        ? "Gekürzte Datei (" + events + " Ereignisse): Phasen- und Pressing-Lesart verweigert — die Zählungen sind die der Stichprobe, nicht des Spiels."
                        : "Trimmed file (" + events + " events): phase and pressing reads refused — counts are the sample's, not the match's.");
            } else {
                out.add(phaseLine(german));
                out.add(pressingLine(german));
            }
            for (SubImpact s : subs) out.add(subLine(s, german));
            return out;
        }

        private String chanceLine(String team, ChanceQuality q, boolean german) {
            if (q.shotsWithXg == 0) return german
                    ? team + ": " + q.shots + " Schüsse, kein Anbieter-xG in der Datei — Chancenqualität nicht lesbar."
                    : team + ": " + q.shots + " shots, no provider xG in file — chance quality not readable.";
            if (!Double.isFinite(q.xgPerShot()) || !Double.isFinite(q.openPlayXg)
                    || !Double.isFinite(q.setPieceXg) || q.xg < 0) return german
                    ? team + ": " + q.shots + " Schüsse, Anbieter-xG nicht lesbar — Chancenqualität verweigert."
                    : team + ": " + q.shots + " shots, provider xG not readable — chance quality refused.";
            String line = String.format(Locale.ROOT, german
                    ? "%s: %d Schüsse, %.2f xG/Schuss, %d Großchancen (xG ≥ %.2f), davon offen %.2f xG / Standard %.2f xG / %d Elfmeter"
                    : "%s: %d shots, %.2f xG/shot, %d big chances (xG ≥ %.2f), open play %.2f xG / set piece %.2f xG / %d penalties",
                    team, q.shots, q.xgPerShot(), q.bigChances, BIG_CHANCE_XG,
                    q.openPlayXg, q.setPieceXg, q.penalties);
            // Partial provider-xG coverage: the per-shot rate and the
            // big-chance count only cover the shots that carry xG.
            if (q.shotsWithXg < q.shots) line += german
                    ? " (xG nur für " + q.shotsWithXg + " von " + q.shots + " Schüssen)"
                    : " (xG on " + q.shotsWithXg + " of " + q.shots + " shots only)";
            return line;
        }

        private String setPieceLine(String team, SetPieceThreat s, boolean german) {
            if (s.deliveries == 0) return german
                    ? team + ": keine Ecken/Freistoß-Flanken in der Datei."
                    : team + ": no corner/free-kick deliveries in file.";
            return String.format(Locale.ROOT, german
                    ? "%s Standards: %d Hereingaben, %d mit Abschluss binnen %ds, xG je Hereingabe %s"
                    : "%s set pieces: %d deliveries, %d with a shot within %ds, xG per delivery %s",
                    team, s.deliveries, s.deliveriesWithShot, SET_PIECE_WINDOW_S,
                    s.xgPerDeliveryText(german));
        }

        private String phaseLine(boolean german) {
            StringBuilder sb = new StringBuilder(german ? "Phasen (5 Min): " : "Phases (5 min): ");
            for (Block b : blocks) {
                sb.append(b.startMinute).append('\'').append(' ')
                  .append(phaseLabel(b.phase, german)).append(" · ");
            }
            return sb.toString().replaceAll(" · $", "");
        }

        private String pressingLine(boolean german) {
            int homePress = 0, awayPress = 0, homePasses = 0, awayPasses = 0;
            for (Block b : blocks) {
                homePress += b.homePressActions; awayPress += b.awayPressActions;
                homePasses += b.homePasses; awayPasses += b.awayPasses;
            }
            return String.format(Locale.ROOT, german
                    ? "Pressing-Aktionen in der gegnerischen Hälfte: %s %d gegen %d Pässe, %s %d gegen %d Pässe (Ereignisdaten, kein Tracking; PPDA-Definition in StatsBombAnalysis)."
                    : "Pressing actions in the opponent half: %s %d against %d passes, %s %d against %d passes (event data, not tracking; PPDA definition in StatsBombAnalysis).",
                    home, homePress, awayPasses, away, awayPress, homePasses);
        }

        private String subLine(SubImpact s, boolean german) {
            if (s.readable && (!Double.isFinite(s.xgDiffRateBefore)
                    || !Double.isFinite(s.xgDiffRateAfter))) return german
                    ? s.minute + "' " + s.team + ": Wirkung nicht lesbar (xG-Wert ungültig)."
                    : s.minute + "' " + s.team + ": impact not readable (xG value invalid).";
            if (!s.readable) return (german ? s.reasonDe : s.reasonEn);
            return String.format(Locale.ROOT, german
                    ? "%d' %s: %s für %s — xG-Differenz je 15 Min %.2f vorher → %.2f nachher (beschreibend, nicht kausal: Spielstand/Gegnerwechsel wirken mit)"
                    : "%d' %s: %s for %s — xG difference per 15 min %.2f before → %.2f after (descriptive, not causal: score state and opponent changes confound it)",
                    s.minute, s.team, s.on, s.off, s.xgDiffRateBefore, s.xgDiffRateAfter);
        }
    }

    static String phaseLabel(Phase p, boolean german) {
        switch (p) {
            case SUSTAINED_PRESSURE: return german ? "Dauerdruck" : "sustained pressure";
            case TERRITORIAL_EDGE: return german ? "Territorialvorteil" : "territorial edge";
            case BALANCED: return german ? "ausgeglichen" : "balanced";
            case UNDER_PRESSURE: return german ? "unter Druck" : "under pressure";
            case DEEP_DEFENCE: return german ? "tief verteidigend" : "deep defence";
            default: return german ? "keine Daten" : "no data";
        }
    }

    private static int seconds(StatsBombStore.Event e) { return e.minute * 60 + e.second; }

    /** Imported xG is untrusted: invalid values read as absent, never summed. */
    private static boolean validXg(StatsBombStore.Event e) {
        return e.xg != null && Double.isFinite(e.xg) && e.xg >= 0.0 && e.xg <= 1.0;
    }

    private static boolean isGoal(StatsBombStore.Event e) {
        return "Shot".equals(e.type) && "Goal".equals(e.outcome);
    }

    private static boolean isSetPiecePattern(String playPattern) {
        return playPattern != null && (playPattern.startsWith("From Corner")
                || playPattern.startsWith("From Free Kick")
                || playPattern.startsWith("From Throw In"));
    }

    /**
     * Full match read. {@code home}/{@code away} name the two teams; events
     * of any other team are ignored. Refuses when either team has no shots
     * and no final-third events (nothing to read), never invents xG.
     */
    static Report analyse(List<StatsBombStore.Event> events, String home, String away) {
        Report r = new Report();
        r.home = home == null ? "" : home;
        r.away = away == null ? "" : away;
        if (events == null || events.isEmpty() || r.home.isEmpty() || r.away.isEmpty()
                || r.home.equals(r.away)) {
            r.valid = false;
            r.reasonEn = "No match read: events and both team names are required.";
            r.reasonDe = "Keine Spiel-Lesart: Ereignisse und beide Teamnamen sind nötig.";
            return r;
        }
        r.events = events.size();
        r.trimmed = events.size() < MIN_EVENTS_FULL;
        int maxMinute = 0;
        for (StatsBombStore.Event e : events) {
            if (e != null && e.period < 5) maxMinute = Math.max(maxMinute, e.minute);
        }
        int nBlocks = Math.max(1, (maxMinute / BLOCK_MIN) + 1);
        for (int i = 0; i < nBlocks; i++) r.blocks.add(new Block(i * BLOCK_MIN));

        List<StatsBombStore.Event> deliveries = new ArrayList<>();
        List<StatsBombStore.Event> shots = new ArrayList<>();
        for (StatsBombStore.Event e : events) {
            if (e == null || e.period >= 5) continue; // penalty shootout is not match play
            boolean isHome = r.home.equals(e.team);
            boolean isAway = r.away.equals(e.team);
            if (!isHome && !isAway) continue;
            Block b = r.blocks.get(Math.min(nBlocks - 1, Math.max(0, e.minute / BLOCK_MIN)));
            if ("Shot".equals(e.type)) {
                shots.add(e);
                ChanceQuality q = isHome ? r.homeChances : r.awayChances;
                q.shots++;
                if ("Penalty".equals(e.shotType)) q.penalties++;
                if (isHome) b.homeShots++; else b.awayShots++;
                if (validXg(e)) {
                    q.shotsWithXg++;
                    q.xg += e.xg;
                    if (e.xg >= BIG_CHANCE_XG) q.bigChances++;
                    // open/set-piece split deferred until deliveries are
                    // known: play_pattern alone marks the whole possession,
                    // which overstates set-piece threat.
                    if (isHome) { b.homeXg += e.xg; r.homeXg += e.xg; }
                    else { b.awayXg += e.xg; r.awayXg += e.xg; }
                }
                if (isGoal(e)) { if (isHome) r.homeGoals++; else r.awayGoals++; }
            } else if ("Pass".equals(e.type)) {
                if (isHome) b.homePasses++; else b.awayPasses++;
                if (e.x != null && e.x >= 80.0) { if (isHome) b.homeFinalThird++; else b.awayFinalThird++; }
                if ("Corner".equals(e.passType) || "Free Kick".equals(e.passType)) deliveries.add(e);
            } else if ("Pressure".equals(e.type) || "Ball Recovery".equals(e.type)
                    || "Interception".equals(e.type) || "Duel".equals(e.type)) {
                if (e.x != null && e.x >= 48.0) { if (isHome) b.homePressActions++; else b.awayPressActions++; }
            }
        }

        // Set-piece threat: shots by the delivering team within the window.
        // A shot inside two deliveries' windows is attributed once, to the
        // first delivery, so xG per delivery never double-counts one shot.
        java.util.Set<StatsBombStore.Event> attributed =
                java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        java.util.Set<StatsBombStore.Event> countedWindowShots =
                java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        for (StatsBombStore.Event d : deliveries) {
            boolean isHome = r.home.equals(d.team);
            SetPieceThreat s = isHome ? r.homeSetPieces : r.awaySetPieces;
            s.deliveries++;
            boolean any = false;
            for (StatsBombStore.Event sh : shots) {
                if (!d.team.equals(sh.team)) continue;
                int dt = seconds(sh) - seconds(d);
                if (dt >= 0 && dt <= SET_PIECE_WINDOW_S && sh.period == d.period) {
                    any = true;
                    if (countedWindowShots.add(sh)) {
                        if (validXg(sh)) s.windowShotsWithXg++;
                        else s.windowShotsWithoutXg++;
                    }
                    if (validXg(sh) && attributed.add(sh)) s.xgFromDeliveries += sh.xg;
                }
            }
            if (any) s.deliveriesWithShot++;
        }

        // Chance split: a shot is a set-piece shot only within the
        // delivery window of a corner/free-kick delivery by its team;
        // everything else with xG (penalties aside) is open play.
        for (StatsBombStore.Event sh : shots) {
            if (!validXg(sh) || "Penalty".equals(sh.shotType)) continue;
            ChanceQuality q = r.home.equals(sh.team) ? r.homeChances : r.awayChances;
            boolean fromDelivery = false;
            for (StatsBombStore.Event d : deliveries) {
                if (!d.team.equals(sh.team) || d.period != sh.period) continue;
                int dt = seconds(sh) - seconds(d);
                if (dt >= 0 && dt <= SET_PIECE_WINDOW_S) { fromDelivery = true; break; }
            }
            if (fromDelivery) { q.setPieceShots++; q.setPieceXg += sh.xg; }
            else { q.openPlayShots++; q.openPlayXg += sh.xg; }
        }

        // Phase classification per block (home perspective; stated thresholds).
        for (Block b : r.blocks) {
            double tilt = b.tilt();
            if (Double.isNaN(tilt) && b.homeShots + b.awayShots == 0) { b.phase = Phase.NO_DATA; continue; }
            double t = Double.isNaN(tilt) ? 0.5 : tilt;
            double xgDiff = b.homeXg - b.awayXg;
            // Territory and chance quality strongly disagreeing is contested,
            // not pressure for either side.
            if ((t >= 0.65 && xgDiff <= -0.35) || (t <= 0.35 && xgDiff >= 0.35)) {
                b.phase = Phase.BALANCED;
            } else if (t >= 0.65 || xgDiff >= 0.35) b.phase = Phase.SUSTAINED_PRESSURE;
            else if (t >= 0.55 || xgDiff >= 0.15) b.phase = Phase.TERRITORIAL_EDGE;
            else if (t <= 0.35 || xgDiff <= -0.35) b.phase = Phase.DEEP_DEFENCE;
            else if (t <= 0.45 || xgDiff <= -0.15) b.phase = Phase.UNDER_PRESSURE;
            else b.phase = Phase.BALANCED;
        }

        // Momentum: EWMA of block xG difference, halflife 10 minutes.
        double alpha = 1.0 - Math.pow(0.5, BLOCK_MIN / 10.0);
        double m = 0;
        for (Block b : r.blocks) {
            m += alpha * ((b.homeXg - b.awayXg) - m);
            r.momentum.add(m);
        }

        // Substitution impact: xG-diff rate 15 min before vs after (same period span).
        for (StatsBombStore.Event e : events) {
            if (e == null || !"Substitution".equals(e.type)) continue;
            SubImpact s = new SubImpact();
            s.team = e.team; s.off = e.player; s.on = e.replacement; s.minute = e.minute;
            int t0 = seconds(e);
            double beforeFor = 0, beforeAgainst = 0, afterFor = 0, afterAgainst = 0;
            int beforeSpan = Math.min(15 * 60, t0); // match clock excludes the half-time gap
            int afterSpan = Math.min(15 * 60, (maxMinute * 60) - t0);
            for (StatsBombStore.Event sh : shots) {
                if (!validXg(sh)) continue;
                int dt = seconds(sh) - t0;
                boolean forTeam = s.team.equals(sh.team);
                if (dt < 0 && dt >= -15 * 60) { if (forTeam) beforeFor += sh.xg; else beforeAgainst += sh.xg; }
                if (dt >= 0 && dt <= 15 * 60) { if (forTeam) afterFor += sh.xg; else afterAgainst += sh.xg; }
            }
            if (beforeSpan < 10 * 60 || afterSpan < 10 * 60) {
                s.readable = false;
                s.reasonEn = s.minute + "' " + s.team + ": " + s.on + " for " + s.off
                        + " — impact not readable, under 10 minutes on one side of the change.";
                s.reasonDe = s.minute + "' " + s.team + ": " + s.on + " für " + s.off
                        + " — Wirkung nicht lesbar, unter 10 Minuten auf einer Seite des Wechsels.";
            } else {
                s.readable = true;
                s.xgDiffRateBefore = (beforeFor - beforeAgainst) * (900.0 / beforeSpan);
                s.xgDiffRateAfter = (afterFor - afterAgainst) * (900.0 / afterSpan);
            }
            r.subs.add(s);
        }

        r.valid = (r.homeChances.shots + r.awayChances.shots) > 0;
        if (!r.valid) {
            r.reasonEn = "No match read: no shots for either team in this file.";
            r.reasonDe = "Keine Spiel-Lesart: keine Schüsse für beide Teams in dieser Datei.";
        }
        return r;
    }

    /**
     * Generated half-time report for {@code team}: score/xG state, phase
     * story, pressing and set-piece reads, and the three largest evidence
     * gaps stated as questions — never invented instructions. Refuses on
     * trimmed files for everything except the shot line.
     */
    static List<String> halfTimeReport(List<StatsBombStore.Event> events,
                                       String team, String opponent, boolean german) {
        List<StatsBombStore.Event> firstHalf = new ArrayList<>();
        if (events != null) {
            for (StatsBombStore.Event e : events) {
                if (e != null && e.period == 1) firstHalf.add(e);
            }
        }
        Report r = analyse(firstHalf, team, opponent);
        List<String> out = new ArrayList<>();
        if (!r.valid) { out.add(german ? r.reasonDe : r.reasonEn); return out; }
        int shots = r.homeChances.shots + r.awayChances.shots;
        int shotsWithXg = r.homeChances.shotsWithXg + r.awayChances.shotsWithXg;
        boolean xgReadable = shotsWithXg > 0 && Double.isFinite(r.homeXg)
                && Double.isFinite(r.awayXg) && r.homeXg >= 0 && r.awayXg >= 0;
        boolean xgPartial = xgReadable && shotsWithXg < shots;
        if (!xgReadable) {
            // Absent/invalid provider xG is unknown, never a measured
            // 0.00-0.00 with 0 big chances.
            out.add(String.format(Locale.ROOT, german
                    ? "Halbzeit: %s %d–%d %s · kein lesbares Anbieter-xG — xG-/Großchancen-Lesart verweigert (Schüsse %d–%d). Nächster Schritt: Schussorte/Video prüfen oder eine Datei mit Anbieter-xG importieren."
                    : "Half-time: %s %d–%d %s · no readable provider xG — xG/big-chance read refused (shots %d–%d). Next: check shot locations/video, or import a file with provider xG.",
                    team, r.homeGoals, r.awayGoals, opponent,
                    r.homeChances.shots, r.awayChances.shots));
        } else {
            out.add(String.format(Locale.ROOT, german
                    ? "Halbzeit: %s %d–%d %s · xG %.2f–%.2f · Großchancen %d–%d"
                    : "Half-time: %s %d–%d %s · xG %.2f–%.2f · big chances %d–%d",
                    team, r.homeGoals, r.awayGoals, opponent, r.homeXg, r.awayXg,
                    r.homeChances.bigChances, r.awayChances.bigChances)
                    + (xgPartial ? (german
                            ? " (xG nur für " + shotsWithXg + " von " + shots
                                    + " Schüssen; Summen und Großchancen sind eine Untergrenze, unbekannte Schüsse ausgeschlossen, nie als 0 gezählt)"
                            : " (xG on " + shotsWithXg + " of " + shots
                                    + " shots only; totals and big chances are a lower bound, unknown shots excluded, never counted as 0)")
                            : ""));
        }
        if (r.trimmed) {
            out.add(german
                    ? "Gekürzte Datei: nur die Schuss-Lesart ist ehrlich; Phasen/Pressing brauchen die volle Datei."
                    : "Trimmed file: only the shot read is honest; phases/pressing need the full file.");
            return out;
        }
        int pressureBlocks = 0, deepBlocks = 0;
        for (Block b : r.blocks) {
            if (b.phase == Phase.SUSTAINED_PRESSURE || b.phase == Phase.TERRITORIAL_EDGE) pressureBlocks++;
            if (b.phase == Phase.DEEP_DEFENCE || b.phase == Phase.UNDER_PRESSURE) deepBlocks++;
        }
        double momentum = r.momentum.isEmpty() ? Double.NaN
                : r.momentum.get(r.momentum.size() - 1);
        out.add(String.format(Locale.ROOT, german
                ? "Territorium: %d von %d Blöcken mit Vorteil, %d unter Druck. %s"
                : "Territory: %d of %d blocks on top, %d under pressure. %s",
                pressureBlocks, r.blocks.size(), deepBlocks,
                !xgReadable || !Double.isFinite(momentum) ? (german
                        ? "Momentum (xG-EWMA) ohne lesbares Anbieter-xG nicht lesbar."
                        : "Momentum (xG EWMA) not readable without readable provider xG.")
                        : String.format(Locale.ROOT, german
                                ? "Momentum (xG-EWMA) am Pausenpfiff %+.2f%s."
                                : "Momentum (xG EWMA) at the whistle %+.2f%s.",
                                momentum, xgPartial ? (german
                                        ? " (nur Teilabdeckung, siehe oben)"
                                        : " (partial xG coverage, see above)") : "")));
        StatsBombAnalysis.Ppda ppda = StatsBombAnalysis.ppda(firstHalf, team);
        out.add(ppda.reading());
        out.add(String.format(Locale.ROOT, german
                ? "Standards: xG je eigener Hereingabe %s (%d), Gegner %s (%d). %s"
                : "Set pieces: xG per own delivery %s (%d), opponent %s (%d). %s",
                r.homeSetPieces.xgPerDeliveryText(german), r.homeSetPieces.deliveries,
                r.awaySetPieces.xgPerDeliveryText(german), r.awaySetPieces.deliveries,
                xgReadable ? (german
                        ? "Frage für die Pause: Woher kamen ihre Großchancen — offen oder Standard?"
                        : "Half-time question: where did their big chances come from — open play or set piece?")
                        : (german
                        ? "Frage für die Pause: Woher kamen ihre Schüsse — offen oder Standard? (Ohne Anbieter-xG ist das eine Schuss-, keine Chancenqualitäts-Frage.)"
                        : "Half-time question: where did their shots come from — open play or set piece? (Without provider xG this is a shot question, not a chance-quality one.)")));
        return out;
    }
}
