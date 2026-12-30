package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Surface model for the five engines (fix-all lane 3): every public
 * engine API gets a UI entry here, computed only from data already on
 * the device (stored StatsBomb matches + bundled sample, match-week
 * log, IDP check-ins, game-model texts, result pool) or an honest
 * refusal naming the missing data and the route that supplies it.
 * Each section renders through {@link EngineInsight} (uncertainty +
 * provenance + next check) so no headline can drop its honesty line.
 * Pure Java; EngineHubScreen only draws these sections.
 */
final class EngineSurfaceModel {

    static final class Section {
        final EngineInsight.Engine engine;
        final String titleEn, titleDe, route, routeEn, routeDe;
        final List<String> linesEn = new ArrayList<>(), linesDe = new ArrayList<>();
        final EngineInsight insight;
        Section(EngineInsight.Engine e, String tEn, String tDe, String route,
                String rEn, String rDe, EngineInsight insight) {
            engine = e; titleEn = tEn; titleDe = tDe; this.route = route;
            routeEn = rEn; routeDe = rDe; this.insight = insight;
        }
        void add(String en, String de) { linesEn.add(en); linesDe.add(de); }
        void addBoth(List<String> en, List<String> de) {
            for (int i = 0; i < Math.max(en.size(), de.size()); i++)
                add(i < en.size() ? en.get(i) : "", i < de.size() ? de.get(i) : "");
        }
        List<String> lines(boolean german) { return german ? linesDe : linesEn; }
    }

    static final class Inputs {
        List<StatsBombStore.Match> matches = new ArrayList<>();
        List<MatchWeek.Week> weeks = new ArrayList<>();
        CoachingEngine.Signal signal = new CoachingEngine.Signal();
        Map<String, String> modelTexts = new LinkedHashMap<>();
        List<PredictiveEngine.Result> results = new ArrayList<>();
        List<double[]> idpSeries = new ArrayList<>(); // epochDay, rating
        String idpArea = "technical";
        String drillCategory = "Possession";
        // Age band for drill selection (DrillLinkData.AGE_BANDS id). The
        // hub seeds it from the remembered Session Builder band and lets
        // the coach change it with chips; the default is that same
        // planner default, never an unstated all-ages assumption.
        String drillAgeBand = SignatureLoop.DEFAULT_BAND;
        int playersAvailable = 14, minutesBudget = 20;
        int djTotalMinutes = 75, djLongestBlock = 12, djPlayers = 14, djBalls = 8;
        String subjectPlayer = ""; // empty = most minutes in file
    }

    /** Every engine API -> surface, or the named reason it has none. */
    static final String[][] INVENTORY = {
        {"MatchEngine.analyse", "Engines hub · Match card"},
        {"MatchEngine.halfTimeReport", "Engines hub · Match card"},
        {"PlayerEngine.profile", "Engines hub · Player card"},
        {"PlayerEngine.roleFit", "Engines hub · Player card (all 4 templates)"},
        {"PlayerEngine.similar", "Engines hub · Player card"},
        {"PlayerEngine.trajectory", "Engines hub · Player card (IDP check-ins)"},
        {"PlayerEngine.idpNextStep", "Engines hub · Player card"},
        {"PlayerEngine.shrunkPer90/cohortMean", "inside profile lines (stated shrinkage)"},
        {"PredictiveEngine.rate/forecast", "Engines hub · Predictive card"},
        {"PredictiveEngine.calibrate", "Engines hub · Predictive card (beside any forecast)"},
        {"PredictiveEngine.developmentForecast", "Engines hub · Predictive card (IDP series)"},
        {"PredictiveEngine.loadRead", "Analyse card + Engines hub · Predictive card"},
        {"PredictiveEngine.outcomeProbabilities/apply", "internal to forecast/calibrate; no separate UI (would duplicate the forecast line)"},
        {"TrainingEngine.weekLoad", "Engines hub · Training card"},
        {"TrainingEngine.microcycleTargets", "Engines hub · Training card"},
        {"TrainingEngine.selectDrills", "Engines hub · Training card (category + age-band chips)"},
        {"TrainingEngine.ladder", "Engines hub · Training card"},
        {"TrainingEngine.dJugendViolations/dJugendStandingLines", "Engines hub · Training card"},
        {"TrainingEngine.sessionLoad/dailyLoads", "inside weekLoad/loadRead lines (sRPE stated)"},
        {"CoachingEngine.nextSteps", "Analyse card + Engines hub · Coaching card (all steps)"},
        {"CoachingEngine.gameModelGaps", "Engines hub · Coaching card"},
        {"CoachingEngine.oppositionPlan", "Engines hub · Coaching card"},
        {"CoachingEngine.halfTimeAdjustments", "Engines hub · Match card"},
        {"CoachingEngine.coachKContextPack", "Engines hub · Coaching card -> Coach K"},
        {"EngineSynthesis.triage", "Engines hub · Synthesis card (first; triage over the five, not a sixth engine)"},
    };

    private EngineSurfaceModel() {}

    static StatsBombStore.Match pickMatch(List<StatsBombStore.Match> matches) {
        StatsBombStore.Match best = null;
        if (matches != null) for (StatsBombStore.Match m : matches)
            if (m != null && !m.events.isEmpty()
                    && (best == null || m.events.size() > best.events.size())) best = m;
        return best;
    }

    static List<Section> build(Inputs in) {
        if (in == null) in = new Inputs();
        List<Section> out = new ArrayList<>();
        StatsBombStore.Match match = pickMatch(in.matches);
        out.add(matchSection(in, match));
        out.add(playerSection(in, match));
        out.add(predictiveSection(in));
        out.add(trainingSection(in));
        out.add(coachingSection(in, match));
        // Synthesis first: readable vs withheld, rival per read, one
        // next action with a route. Triage over the five envelopes,
        // never a sixth engine and never an importance score.
        out.add(0, EngineSynthesis.triage(out));
        return out;
    }

    private static EngineInsight insight(EngineInsight.Engine e, String id,
            String hEn, String hDe, String uEn, String uDe,
            String pEn, String pDe, String nEn, String nDe) {
        return EngineInsight.of(e, id, hEn, hDe, uEn, uDe, pEn, pDe, nEn, nDe);
    }

    private static Section matchSection(Inputs in, StatsBombStore.Match m) {
        String provEn = m == null ? "no stored match on this device"
                : "event data on this device: " + StatsBombStore.label(m)
                        + " (" + m.events.size() + " events"
                        + (m.sample ? ", bundled trimmed sample" : "") + ")";
        String provDe = m == null ? "kein gespeichertes Spiel auf diesem Gerät"
                : "Ereignisdaten auf diesem Gerät: " + StatsBombStore.label(m)
                        + " (" + m.events.size() + " Ereignisse"
                        + (m.sample ? ", gebündelte gekürzte Stichprobe" : "") + ")";
        Section s = new Section(EngineInsight.Engine.MATCH, "Match engine",
                "Spiel-Engine", "study", "Open Match Study", "Match Study öffnen",
                m == null
                    ? EngineInsight.refused(EngineInsight.Engine.MATCH, "match",
                        "No match read yet: no stored match on this device.",
                        "Noch keine Spiel-Lesart: kein gespeichertes Spiel auf diesem Gerät.",
                        provEn, provDe,
                        "import a full match file in Match Study, then read again.",
                        "eine volle Spieldatei in Match Study importieren, dann erneut lesen.")
                    : insight(EngineInsight.Engine.MATCH, "match",
                        "Match read: " + StatsBombStore.label(m),
                        "Spiel-Lesart: " + StatsBombStore.label(m),
                        "event data only, never tracking; trimmed files refuse phase/pressing reads; xG is the provider's or absent.",
                        "nur Ereignisdaten, nie Tracking; gekürzte Dateien verweigern Phasen-/Pressing-Lesarten; xG ist Anbieter-xG oder fehlt.",
                        provEn, provDe,
                        "import a full match file in Match Study, then read again.",
                        "eine volle Spieldatei in Match Study importieren, dann erneut lesen."));
        if (m == null) {
            s.add("No stored match: import one in Match Study — the read refuses rather than inventing.",
                  "Kein gespeichertes Spiel: in Match Study importieren — die Lesart verweigert statt zu erfinden.");
            return s;
        }
        MatchEngine.Report r = MatchEngine.analyse(m.events, m.homeTeam, m.awayTeam);
        s.addBoth(r.lines(false), r.lines(true));
        s.addBoth(MatchEngine.halfTimeReport(m.events, m.homeTeam, m.awayTeam, false),
                  MatchEngine.halfTimeReport(m.events, m.homeTeam, m.awayTeam, true));
        List<StatsBombStore.Event> firstHalf = new ArrayList<>();
        for (StatsBombStore.Event e : m.events) if (e != null && e.period == 1) firstHalf.add(e);
        MatchEngine.Report fh = MatchEngine.analyse(firstHalf, m.homeTeam, m.awayTeam);
        s.addBoth(CoachingEngine.halfTimeAdjustments(fh, false),
                  CoachingEngine.halfTimeAdjustments(fh, true));
        return s;
    }

    // ---- Player metrics derived from event data (stated definitions) ----
    static final String[][] METRICS = {
        {"Shots", "Schüsse"}, {"xG", "xG"}, {"xA", "xA"},
        {"Key passes", "Schlüsselpässe"}, {"Pressures", "Pressing-Aktionen"},
        {"Defensive actions", "Defensivaktionen"},
        {"Progressive passes", "Progressive Pässe"},
        {"Pass completion %", "Passquote %"}, {"Carries", "Ballführungen"},
        {"Final-third entries", "Eintritte ins letzte Drittel"}};

    static Map<String, Map<String, Double>> playerTotals(StatsBombStore.Match m) {
        Map<String, Map<String, Double>> totals = new LinkedHashMap<>();
        Map<String, String> keyPassPlayer = new LinkedHashMap<>();
        for (StatsBombStore.Event e : m.events)
            if ("Pass".equals(e.type) && e.id != null && !e.id.isEmpty())
                keyPassPlayer.put(e.id, e.player);
        for (StatsBombStore.Event e : m.events) {
            if (e.player == null || e.player.isEmpty()) continue;
            Map<String, Double> t = totals.computeIfAbsent(e.player, k -> new LinkedHashMap<>());
            java.util.function.BiConsumer<String, Double> add =
                    (k, v) -> t.merge(k, v, Double::sum);
            switch (e.type == null ? "" : e.type) {
                case "Shot": {
                    add.accept("Shots", 1.0);
                    // Key pass is a counted event, not an xG product: it
                    // counts even when the provider xG is absent/invalid.
                    // xA here is defined as the provider xG of the shot a
                    // key pass created (stated in the section uncertainty),
                    // not a provider xA model; invalid xG reads as absent.
                    String kp = keyPassPlayer.get(e.keyPassId);
                    boolean validXg = e.xg != null && Double.isFinite(e.xg)
                            && e.xg >= 0.0 && e.xg <= 1.0;
                    if (validXg) add.accept("xG", e.xg);
                    if (kp != null && !kp.isEmpty()) {
                        Map<String, Double> kt = totals.computeIfAbsent(kp, k -> new LinkedHashMap<>());
                        kt.merge("Key passes", 1.0, Double::sum);
                        if (validXg) kt.merge("xA", e.xg, Double::sum);
                    }
                    break;
                }
                case "Pressure": add.accept("Pressures", 1.0); break;
                case "Ball Recovery": case "Interception": case "Duel": case "Clearance":
                    add.accept("Defensive actions", 1.0); break;
                case "Carry":
                    add.accept("Carries", 1.0);
                    if (e.endX != null && e.endX >= 80) add.accept("Final-third entries", 1.0);
                    break;
                case "Pass": {
                    add.accept("passes", 1.0);
                    if (e.outcome == null || e.outcome.isEmpty()) add.accept("passesComplete", 1.0);
                    if (e.x != null && e.endX != null && e.endX - e.x >= 10)
                        add.accept("Progressive passes", 1.0);
                    if (e.endX != null && e.endX >= 80) add.accept("Final-third entries", 1.0);
                    break;
                }
                default: break;
            }
        }
        for (Map<String, Double> t : totals.values()) {
            double p = t.getOrDefault("passes", 0.0);
            if (p > 0) t.put("Pass completion %", 100.0 * t.getOrDefault("passesComplete", 0.0) / p);
        }
        return totals;
    }

    static double minutesFor(StatsBombStore.Match m, String player) {
        Double lm = m.lineupMinutes.get(player);
        if (lm != null && lm > 0) return lm;
        int max = 0;
        for (StatsBombStore.Event e : m.events)
            if (player.equals(e.player)) max = Math.max(max, e.minute);
        return max; // event-span estimate, labelled in the section
    }

    private static Section playerSection(Inputs in, StatsBombStore.Match m) {
        // Cohort/subject first: the envelope must know whether a
        // profile is readable before it claims one (refusal honesty).
        Map<String, Map<String, Double>> totals = m == null
                ? new LinkedHashMap<>() : playerTotals(m);
        Map<String, List<Double>> cohort = new LinkedHashMap<>();
        Map<String, Map<String, Double>> cohortPer90 = new LinkedHashMap<>();
        String subject = in.subjectPlayer;
        if (m != null) {
            double bestMin = -1;
            for (Map.Entry<String, Map<String, Double>> e : totals.entrySet()) {
                double mins = minutesFor(m, e.getKey());
                if (mins <= 0) continue;
                if (subject.isEmpty() && mins > bestMin) { bestMin = mins; subject = e.getKey(); }
                Map<String, Double> per90 = new LinkedHashMap<>();
                for (String[] metric : METRICS) {
                    Double total = e.getValue().get(metric[0]);
                    if (total == null) continue;
                    double v = "Pass completion %".equals(metric[0]) ? total : total / mins * 90.0;
                    per90.put(metric[0], v);
                    cohort.computeIfAbsent(metric[0], k -> new ArrayList<>()).add(v);
                }
                cohortPer90.put(e.getKey(), per90);
            }
            if (!totals.containsKey(subject)
                    || minutesFor(m, subject) <= 0) subject = "";
        } else {
            subject = "";
        }
        boolean readable = m != null && !subject.isEmpty();
        String provEn = m == null ? "no stored match" : "event data: " + StatsBombStore.label(m)
                + "; minutes " + (m.lineupMinutes.isEmpty()
                        ? "event-span estimate (no lineup in file)" : "from lineups/subs");
        String provDe = m == null ? "kein gespeichertes Spiel" : "Ereignisdaten: " + StatsBombStore.label(m)
                + "; Minuten " + (m.lineupMinutes.isEmpty()
                        ? "Ereignis-Spanne geschätzt (keine Aufstellung in Datei)" : "aus Aufstellung/Wechseln");
        Section s = new Section(EngineInsight.Engine.PLAYER, "Player engine",
                "Spieler-Engine", "players", "Open Players / IDP", "Spieler / IDP öffnen",
                readable
                    ? insight(EngineInsight.Engine.PLAYER, "player",
                        "Player profile vs cohort in the same file: " + subject + ".",
                        "Spielerprofil gegen die Kohorte derselben Datei: " + subject + ".",
                        "minutes-shrunk per-90 (450-min prior); role templates ASSUMED; one match is a thin cohort — percentiles carry n and interval; xA = provider xG of shots from that player's key passes (Trequo-defined, not a provider xA model; absent when provider xG is absent).",
                        "minuten-geschrumpfte Per-90 (450-Min-Prior); Rollenvorlagen ANGENOMMEN; ein Spiel ist eine dünne Kohorte — Perzentile mit n und Intervall; xA = Anbieter-xG der Schüsse aus Schlüsselpässen dieses Spielers (Trequo-definiert, kein Anbieter-xA-Modell; fehlt, wenn Anbieter-xG fehlt).",
                        provEn, provDe,
                        "import more matches to widen the cohort; set the IDP goal from the weakest linked metric.",
                        "mehr Spiele importieren für eine breitere Kohorte; IDP-Ziel auf die schwächste verknüpfte Kennzahl setzen.")
                    : EngineInsight.refused(EngineInsight.Engine.PLAYER, "player",
                        m == null
                            ? "No player profile yet: no stored match, so no cohort."
                            : "No player profile yet: no player with readable minutes in this file.",
                        m == null
                            ? "Noch kein Spielerprofil: kein gespeichertes Spiel, also keine Kohorte."
                            : "Noch kein Spielerprofil: kein Spieler mit lesbaren Minuten in dieser Datei.",
                        provEn, provDe,
                        "import a match file in Match Study, then read the profile again.",
                        "eine Spieldatei in Match Study importieren, dann das Profil erneut lesen."));
        if (m == null) {
            s.add("No stored match: profile, role fit and similarity refuse without a cohort.",
                  "Kein gespeichertes Spiel: Profil, Rollenfit und Ähnlichkeit verweigern ohne Kohorte.");
        } else if (subject.isEmpty()) {
            s.add("No player with readable minutes in this file.",
                  "Kein Spieler mit lesbaren Minuten in dieser Datei.");
        } else {
            double mins = minutesFor(m, subject);
            s.add("Worked example: " + subject + " (" + (int) mins + " min in file; tap a name in the hub to switch).",
                  "Beispiel: " + subject + " (" + (int) mins + " Min in Datei; Namen im Hub antippen zum Wechseln).");
            List<PlayerEngine.MetricLine> lines = new ArrayList<>();
            for (String[] metric : METRICS) {
                Double total = totals.get(subject).get(metric[0]);
                if (total == null) continue;
                double raw = "Pass completion %".equals(metric[0])
                        ? total / 100.0 * mins / 90.0 : total; // keep per90 == %
                lines.add(new PlayerEngine.MetricLine(metric[0], metric[1], raw, mins, true));
            }
            List<PlayerEngine.ProfileEntry> profile = PlayerEngine.profile(
                    subject, lines, cohort, StatsBombStore.label(m));
            for (PlayerEngine.ProfileEntry e : profile) s.add(e.line(false), e.line(true));
            for (String role : PlayerEngine.ROLE_TEMPLATES.keySet()) {
                PlayerEngine.RoleFit f = PlayerEngine.roleFit(role, profile);
                s.add(f.line(false), f.line(true));
            }
            Map<String, Double> subjectPer90 = cohortPer90.get(subject);
            List<PlayerEngine.Similar> sim = PlayerEngine.similar(
                    subjectPer90, cohortPer90, subject, 3);
            if (sim.isEmpty())
                s.add("Similarity refused: cohort under " + PlayerEngine.MIN_COHORT
                                + " or under " + PlayerEngine.MIN_SHARED_METRICS + " shared metrics.",
                      "Ähnlichkeit verweigert: Kohorte unter " + PlayerEngine.MIN_COHORT
                                + " oder unter " + PlayerEngine.MIN_SHARED_METRICS + " gemeinsamen Kennzahlen.");
            for (PlayerEngine.Similar x : sim) s.add(x.line(false), x.line(true));
            s.add(PlayerEngine.idpNextStep(in.idpArea, profile, false),
                  PlayerEngine.idpNextStep(in.idpArea, profile, true));
        }
        PlayerEngine.Trajectory t = PlayerEngine.trajectory(in.idpSeries);
        s.add(t.line(false), t.line(true));
        return s;
    }

    private static Section predictiveSection(Inputs in) {
        PredictiveEngine.Ratings ratings = PredictiveEngine.rate(in.results);
        String home = "", away = ""; int hn = -1, an = -1;
        for (Map.Entry<String, Integer> e : ratings.played.entrySet()) {
            if (e.getValue() > hn) { away = home; an = hn; home = e.getKey(); hn = e.getValue(); }
            else if (e.getValue() > an) { away = e.getKey(); an = e.getValue(); }
        }
        PredictiveEngine.Forecast f = PredictiveEngine.forecast(ratings, home, away);
        PredictiveEngine.Calibration cal = PredictiveEngine.calibrate(in.results);
        boolean showForecast = f.valid && cal.forecastShowable();
        String provEn = "result pool on this device: " + in.results.size()
                + " matches (stored + canonical catalogue).";
        String provDe = "Ergebnis-Pool auf diesem Gerät: " + in.results.size()
                + " Spiele (gespeichert + kanonischer Katalog).";
        String nextEn = "grow the pool past " + PredictiveEngine.MIN_CALIBRATION_MATCHES
                + " calibrated matches, then re-read the calibration line.";
        String nextDe = "Pool über " + PredictiveEngine.MIN_CALIBRATION_MATCHES
                + " kalibrierte Spiele wachsen lassen, dann Kalibrierungszeile erneut lesen.";
        Section s = new Section(EngineInsight.Engine.PREDICTIVE, "Predictive engine",
                "Prognose-Engine", "study", "Add matches in Match Study", "Spiele in Match Study ergänzen",
                showForecast
                    ? insight(EngineInsight.Engine.PREDICTIVE, "predictive",
                        f.line(false), f.line(true),
                        "tournament-calibrated Elo/Dixon–Coles; club/youth transfer ASSUMED, home term 0 (tournament) — not set for club use.",
                        "turnier-kalibriertes Elo/Dixon–Coles; Vereins-/Jugendübertrag ANGENOMMEN, Heimterm 0 (Turnier) — nicht für Verein gesetzt.",
                        provEn, provDe, nextEn, nextDe)
                    : EngineInsight.refused(EngineInsight.Engine.PREDICTIVE,
                        "predictive",
                        "No forecast shown until calibration beats base rates on this pool.",
                        "Keine Prognose, bis die Kalibrierung auf diesem Pool die Basisraten schlägt.",
                        provEn, provDe, nextEn, nextDe));
        s.add(cal.line(false), cal.line(true));
        if (showForecast) s.add(f.line(false), f.line(true));
        else s.add("Forecast withheld: " + f.line(false),
                   "Prognose zurückgehalten: " + f.line(true));
        PredictiveEngine.DevelopmentForecast dev =
                PredictiveEngine.developmentForecast(in.idpSeries);
        s.add(dev.line(false), dev.line(true));
        PredictiveEngine.LoadRead load =
                PredictiveEngine.loadRead(TrainingEngine.dailyLoads(in.weeks));
        s.add(load.line(false), load.line(true));
        return s;
    }

    private static Section trainingSection(Inputs in) {
        String provEn = "match-week sRPE log on this device (" + in.weeks.size()
                + " weeks) + drill library.";
        String provDe = "Spielwochen-sRPE-Protokoll auf diesem Gerät ("
                + in.weeks.size() + " Wochen) + Übungsbibliothek.";
        String nextEn = "log this week's days, then check ramp and monotony before adding load.";
        String nextDe = "Tage dieser Woche protokollieren, dann Anstieg und Monotonie prüfen, bevor Last steigt.";
        Section s = new Section(EngineInsight.Engine.TRAINING, "Training engine",
                "Trainings-Engine", "matchweek", "Open Match Week", "Spielwoche öffnen",
                in.weeks.isEmpty()
                    ? EngineInsight.refused(EngineInsight.Engine.TRAINING,
                        "training",
                        "No load read yet: no match week logged, so week load and microcycle refuse (drill fit and D-Jugend checks below still read).",
                        "Noch keine Belastungs-Lesart: keine Spielwoche protokolliert, also verweigern Wochenlast und Mikrozyklus (Übungs-Fit und D-Jugend-Checks unten lesen trotzdem).",
                        provEn, provDe, nextEn, nextDe)
                    : insight(EngineInsight.Engine.TRAINING, "training",
                        "Load, microcycle, drill fit and D-Jugend checks from your log.",
                        "Belastung, Mikrozyklus, Übungs-Fit und D-Jugend-Checks aus deinem Protokoll.",
                        "all load thresholds ASSUMED heuristics, never medical; drill score is fit to stated inputs, not drill quality.",
                        "alle Belastungsschwellen ANGENOMMENE Heuristiken, nie medizinisch; Übungs-Score ist Fit zu genannten Eingaben, nicht Qualität.",
                        provEn, provDe, nextEn, nextDe));
        if (in.weeks.isEmpty()) {
            s.add("No match week logged yet: week load and microcycle refuse without your sRPE log.",
                  "Noch keine Spielwoche protokolliert: Wochenlast und Mikrozyklus verweigern ohne dein sRPE-Protokoll.");
        } else {
            MatchWeek.Week latest = in.weeks.get(in.weeks.size() - 1);
            int prev = in.weeks.size() > 1
                    ? in.weeks.get(in.weeks.size() - 2).actualTotal() : 0;
            TrainingEngine.WeekLoad w = TrainingEngine.weekLoad(latest, prev);
            s.add(w.line(false), w.line(true));
            MatchWeek.Day md = latest.day("MD");
            int anchor = md == null ? 0 : Math.max(md.plannedLoad, md.actualLoad());
            List<TrainingEngine.DayTarget> targets =
                    TrainingEngine.microcycleTargets(anchor, false);
            if (targets.isEmpty())
                s.add("Microcycle targets refused: no match-day load anchor in the latest week (plan MD first).",
                      "Mikrozyklus-Ziele verweigert: kein Spieltag-Lastanker in der letzten Woche (zuerst MD planen).");
            for (TrainingEngine.DayTarget d : targets) s.add(d.line(false), d.line(true));
        }
        List<TrainingEngine.DrillPick> picks = TrainingEngine.selectDrills(
                in.drillCategory, in.playersAvailable, in.minutesBudget, 3,
                in.drillAgeBand);
        if (picks.isEmpty())
            s.add("No drill fits " + in.playersAvailable + " players / " + in.minutesBudget
                            + " min in the " + TrainingEngine.ageBandLabel(in.drillAgeBand, false)
                            + " age band — raise the age band only if it suits your players, "
                            + "or plan the session in the Session Builder.",
                  "Keine Übung passt zu " + in.playersAvailable + " Spielern / " + in.minutesBudget
                            + " Min im Altersband "
                            + TrainingEngine.ageBandLabel(in.drillAgeBand, true)
                            + " — Altersband nur erhöhen, wenn es zu deinen Spielern passt, "
                            + "oder die Einheit im Session Builder planen.");
        for (TrainingEngine.DrillPick p : picks) s.add(p.line(false), p.line(true));
        s.addBoth(TrainingEngine.ladder(in.drillCategory, false),
                  TrainingEngine.ladder(in.drillCategory, true));
        List<String> violationsEn = TrainingEngine.dJugendViolations(
                in.djTotalMinutes, in.djLongestBlock, in.djPlayers, in.djBalls, false);
        List<String> violationsDe = TrainingEngine.dJugendViolations(
                in.djTotalMinutes, in.djLongestBlock, in.djPlayers, in.djBalls, true);
        if (violationsEn.isEmpty())
            s.add("D-Jugend check (" + in.djTotalMinutes + " min, longest block "
                            + in.djLongestBlock + ", " + in.djPlayers + " children, "
                            + in.djBalls + " balls): passes the stated caps.",
                  "D-Jugend-Check (" + in.djTotalMinutes + " Min, längster Block "
                            + in.djLongestBlock + ", " + in.djPlayers + " Kinder, "
                            + in.djBalls + " Bälle): besteht die genannten Deckel.");
        else s.addBoth(violationsEn, violationsDe);
        s.addBoth(TrainingEngine.dJugendStandingLines(false),
                  TrainingEngine.dJugendStandingLines(true));
        return s;
    }

    private static Section coachingSection(Inputs in, StatsBombStore.Match m) {
        List<CoachingEngine.Recommendation> steps = CoachingEngine.nextSteps(in.signal);
        Section s = new Section(EngineInsight.Engine.COACHING, "Coaching engine",
                "Coaching-Engine", steps.isEmpty() ? "session" : steps.get(0).route,
                "Open the top next step", "Obersten nächsten Schritt öffnen",
                EngineInsight.fromRecommendation(steps.isEmpty() ? null : steps.get(0)));
        for (CoachingEngine.Recommendation r : steps) s.add(r.line(false), r.line(true));
        for (CoachingEngine.ModelGap g : CoachingEngine.gameModelGaps(in.modelTexts))
            s.add(g.line(false), g.line(true));
        CoachingEngine.OpponentProfile opp = opponentProfile(in, m);
        s.addBoth(CoachingEngine.oppositionPlan(opp, false),
                  CoachingEngine.oppositionPlan(opp, true));
        s.add("Coach K context pack is ready below — evidence-labelled, capped, nothing unlabelled enters it.",
              "Coach-K-Kontextpaket ist unten bereit — evidenzmarkiert, gedeckelt, nichts Unmarkiertes kommt hinein.");
        return s;
    }

    /**
     * Opponent profile aggregated over stored matches involving the team.
     *
     * <p>Coverage discipline, same for every metric: a trimmed sample
     * (bundled sample, truncated file, or under MatchEngine's
     * full-match event floor) contributes to no metric and not to the
     * evidence n — its counts are the sample's, not the match's, and
     * averaging it in would steer the plan on a biased subset. Such
     * matches are counted in {@code trimmedExcluded} so the plan can
     * name the exclusion and the route that replaces them. Within a
     * full match each metric additionally needs its own coverage:
     * PPDA its readable floor, field tilt the established final-third
     * denominator floor, and every xG metric full provider-xG coverage
     * of the team's shots (partial coverage averages only the covered
     * subset and reads unknown shots as absent). Set-piece share also
     * needs delivery pass types somewhere in the file, or a measured
     * 0 cannot be told from a file that never recorded them.
     *
     * <p>Exact zeros under that full coverage are measured zeros and are
     * counted in the per-metric n (field tilt 0 when no final-third pass
     * is theirs but the denominator floor is met; set-piece share 0 when
     * set-piece xG is 0 of a positive total; xG/shot 0 when every shot
     * carries provider xG 0). Only missing coverage stays NaN.
     */
    static CoachingEngine.OpponentProfile opponentProfile(Inputs in, StatsBombStore.Match m) {
        CoachingEngine.OpponentProfile o = new CoachingEngine.OpponentProfile();
        if (m == null) return o;
        o.name = m.awayTeam;
        double ppdaSum = 0, tiltSum = 0, shareSum = 0, xgShotSum = 0, bigChanceSum = 0;
        int ppdaN = 0, tiltN = 0, shareN = 0, xgShotN = 0, bigChanceN = 0;
        for (StatsBombStore.Match x : in.matches) {
            boolean isHome = o.name.equals(x.homeTeam), isAway = o.name.equals(x.awayTeam);
            if (!isHome && !isAway) continue;
            MatchEngine.Report r = MatchEngine.analyse(x.events, x.homeTeam, x.awayTeam);
            if (!r.valid) continue;
            if (x.sample || x.truncated || r.trimmed) {
                o.trimmedExcluded++;
                continue;
            }
            o.matches++;
            StatsBombAnalysis.Ppda ppda = StatsBombAnalysis.ppda(x.events, o.name);
            if (ppda != null && ppda.readable && ppda.opponentPasses > 0) {
                ppdaSum += ppda.value;
                ppdaN++;
            }
            int ftFor = 0, ftAgainst = 0;
            for (MatchEngine.Block b : r.blocks) {
                ftFor += isHome ? b.homeFinalThird : b.awayFinalThird;
                ftAgainst += isHome ? b.awayFinalThird : b.homeFinalThird;
            }
            if (ftFor + ftAgainst >= MatchLabSequences.MIN_TILT_TOUCHES) {
                tiltSum += (double) ftFor / (ftFor + ftAgainst);
                tiltN++;
            }
            MatchEngine.ChanceQuality q = isHome ? r.homeChances : r.awayChances;
            // Full provider-xG coverage of the team's shots: with
            // partial coverage the xG rates cover only the covered
            // subset, and a shot-less file cannot tell "no chances"
            // from missing shot events. Both are excluded, never 0.
            boolean fullXgCoverage = q.shots > 0 && q.shotsWithXg == q.shots;
            boolean deliveriesRecorded = r.homeSetPieces.deliveries
                    + r.awaySetPieces.deliveries > 0;
            if (fullXgCoverage && deliveriesRecorded && q.xg > 0) {
                shareSum += q.setPieceXg / q.xg;
                shareN++;
            }
            if (fullXgCoverage && !Double.isNaN(q.xgPerShot())) {
                xgShotSum += q.xgPerShot();
                xgShotN++;
            }
            if (fullXgCoverage) {
                bigChanceSum += q.bigChances;
                bigChanceN++;
            }
        }
        // Per-metric n: a metric readable in fewer matches than the
        // profile total must not borrow the larger n in the plan lines.
        if (ppdaN > 0) { o.ppda = ppdaSum / ppdaN; o.ppdaMatches = ppdaN; }
        if (tiltN > 0) { o.fieldTilt = tiltSum / tiltN; o.fieldTiltMatches = tiltN; }
        if (shareN > 0) { o.setPieceXgShare = shareSum / shareN; o.setPieceMatches = shareN; }
        if (xgShotN > 0) { o.xgPerShot = xgShotSum / xgShotN; o.xgPerShotMatches = xgShotN; }
        if (bigChanceN > 0) {
            o.bigChancesPerMatch = bigChanceSum / bigChanceN;
            o.bigChancesMatches = bigChanceN;
        }
        return o;
    }
}
