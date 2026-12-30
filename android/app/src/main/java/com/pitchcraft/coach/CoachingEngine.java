package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Coaching engine (lane 8, 22 Dec 2026): the decision layer across the
 * app — ranked next steps, game-model gap detection, opposition plan
 * builder, half-time adjustment options, and Coach K context packs.
 * It composes existing evidence ({@link GameModelRules} findings,
 * {@link MatchEngine} reads, {@link MatchWeek} state, IDP due dates,
 * {@link RetentionForecast}) and never invents a signal: every
 * recommendation names the evidence that triggered it and the route
 * that acts on it. Ranking weights are ASSUMED and stated. Pure Java.
 */
final class CoachingEngine {

    private CoachingEngine() {}

    static final class Signal {
        // Counts of evidence waiting; 0 / false = absent, never guessed.
        int idpReviewsDue;
        int idpReviewsOverdue;
        boolean matchWeekUnfinished;
        String matchWeekNextDay = "";
        int retentionAtRisk;
        int retentionDueNow;
        int gameModelCoreAreasEmpty;
        int gameModelFindings;
        boolean lastMatchUnreviewed;
        boolean loadFlagWatch;
        boolean loadFlagEaseOff;
    }

    static final class Recommendation {
        int priority; // higher first; ASSUMED weights, stated in reasons
        String route = "";
        String titleEn = "", titleDe = "";
        String reasonEn = "", reasonDe = "";
        String line(boolean german) {
            return (german ? titleDe : titleEn) + " — " + (german ? reasonDe : reasonEn);
        }
    }

    /**
     * Ranked next steps. Weights (ASSUMED): overdue IDP review 50,
     * ease-off load flag 45, unreviewed match 40, due IDP 35, empty
     * game-model core 30, unfinished match week 25, load watch 20,
     * retention due 15, at-risk lessons 10. An empty signal set returns
     * the honest default: plan the next session from the game model.
     */
    static List<Recommendation> nextSteps(Signal s) {
        List<Recommendation> out = new ArrayList<>();
        if (s == null) s = new Signal();
        if (s.idpReviewsOverdue > 0) out.add(rec(50, "idp",
                "Hold the overdue IDP review" + (s.idpReviewsOverdue > 1 ? "s" : ""),
                "Überfällige IDP-Reviews halten",
                s.idpReviewsOverdue + " review date(s) passed — the plan cannot steer without its check-in.",
                s.idpReviewsOverdue + " Review-Termin(e) vorbei — ohne Check-in steuert der Plan nicht."));
        if (s.loadFlagEaseOff) out.add(rec(45, "matchweek",
                "Ease this week's load and have the conversation",
                "Wochenbelastung senken und das Gespräch suchen",
                "EWMA load ratio over the ASSUMED 1.5 line — heuristic flag, not a medical judgement.",
                "EWMA-Belastungsverhältnis über der ASSUMED-Linie 1,5 — Heuristik, keine medizinische Aussage."));
        if (s.lastMatchUnreviewed) out.add(rec(40, "review",
                "Review the last match before planning training",
                "Letztes Spiel reviewen, bevor Training geplant wird",
                "Training built on an unreviewed match trains last month's problem.",
                "Training auf einem ungereviewten Spiel trainiert das Problem von letztem Monat."));
        if (s.idpReviewsDue > 0) out.add(rec(35, "idp",
                "Log the due IDP check-in" + (s.idpReviewsDue > 1 ? "s" : ""),
                "Fällige IDP-Check-ins eintragen",
                s.idpReviewsDue + " goal(s) at their review date.",
                s.idpReviewsDue + " Ziel(e) am Review-Termin."));
        if (s.gameModelCoreAreasEmpty > 0) out.add(rec(30, "model",
                "Write the missing game-model core area" + (s.gameModelCoreAreasEmpty > 1 ? "s" : ""),
                "Fehlende Kernbereiche des Spielmodells schreiben",
                s.gameModelCoreAreasEmpty + " of build/attack/defence/transitions empty — sessions have nothing to point at.",
                s.gameModelCoreAreasEmpty + " von Aufbau/Angriff/Verteidigung/Umschalten leer — Einheiten fehlt der Bezug."));
        if (s.matchWeekUnfinished) out.add(rec(25, "matchweek",
                "Finish the match week: " + s.matchWeekNextDay,
                "Spielwoche abschließen: " + s.matchWeekNextDay,
                "Planned-vs-actual load only steers next week if this week is logged.",
                "Geplant-vs-ist steuert die nächste Woche nur, wenn diese protokolliert ist."));
        if (s.loadFlagWatch) out.add(rec(20, "matchweek",
                "Watch the load ramp",
                "Belastungsanstieg beobachten",
                "EWMA load ratio over the ASSUMED 1.3 line — check readiness before adding load.",
                "EWMA-Belastungsverhältnis über der ASSUMED-Linie 1,3 — Bereitschaft prüfen, bevor Last steigt."));
        if (s.retentionDueNow > 0) out.add(rec(15, "learn",
                "Clear the due recall checks",
                "Fällige Recall-Checks abarbeiten",
                s.retentionDueNow + " lesson check(s) due now.",
                s.retentionDueNow + " Lektions-Check(s) jetzt fällig."));
        if (s.retentionAtRisk > 0) out.add(rec(10, "learn",
                "Re-encode the fading lessons",
                "Verblassende Lektionen neu kodieren",
                s.retentionAtRisk + " lesson(s) predicted below the recall line — a new example beats another repetition.",
                s.retentionAtRisk + " Lektion(en) unter der Recall-Linie prognostiziert — ein neues Beispiel schlägt eine weitere Wiederholung."));
        if (out.isEmpty()) out.add(rec(1, "session",
                "Plan the next session from the game model",
                "Nächste Einheit aus dem Spielmodell planen",
                "Nothing is due, overdue or flagged — the model's weakest core area is the honest default focus.",
                "Nichts fällig, überfällig oder markiert — der schwächste Kernbereich ist der ehrliche Standardfokus."));
        out.sort((a, b) -> Integer.compare(b.priority, a.priority));
        return out;
    }

    private static Recommendation rec(int priority, String route, String en, String de,
                                      String reasonEn, String reasonDe) {
        Recommendation r = new Recommendation();
        r.priority = priority; r.route = route;
        r.titleEn = en; r.titleDe = de; r.reasonEn = reasonEn; r.reasonDe = reasonDe;
        return r;
    }

    // ---- Game-model gap detection ----

    static final class ModelGap {
        String areaId = "", areaLabel = "";
        String state = ""; // empty / started / developed (GameModelRules.state)
        String line(boolean german) {
            return String.format(Locale.ROOT, german
                    ? "%s: %s — %s"
                    : "%s: %s — %s",
                    areaLabel, state,
                    "empty".equals(state)
                            ? (german ? "eine Zeile schreiben: Was soll hier immer passieren?"
                                      : "write one line: what should always happen here?")
                            : (german ? "eine zweite Zeile: Woran erkennst du es im Spiel?"
                                      : "add a second line: how do you recognise it in a match?"));
        }
    }

    /** Core areas that are empty or one-line, plus the rule findings count. */
    static List<ModelGap> gameModelGaps(Map<String, String> texts) {
        List<ModelGap> out = new ArrayList<>();
        for (GameModelRules.Area area : GameModelRules.AREAS) {
            if (!area.core) continue;
            String state = GameModelRules.state(GameModelRules.treeText(texts, area.id));
            if (!"developed".equals(state)) {
                ModelGap g = new ModelGap();
                g.areaId = area.id; g.areaLabel = area.label; g.state = state;
                out.add(g);
            }
        }
        return out;
    }

    // ---- Opposition plan builder ----

    static final class OpponentProfile {
        String name = "";
        int matches;                 // full-coverage evidence n (see below)
        // Matches involving the team that were excluded as trimmed
        // samples (bundled sample / truncated / under the full-match
        // event floor): their counts are the sample's, not the
        // match's, so no metric below averages them in. The plan
        // names the exclusion instead of silently dropping them.
        int trimmedExcluded;
        double ppda = Double.NaN;    // lower = presses harder; 0 is not a PPDA
        // For the three shares/rates below an exactly-0 value under full
        // coverage is a measured zero (readable, >= 0), never missing;
        // NaN is the missing-coverage read. A measured zero crosses no
        // plan threshold, so it adds no threshold line.
        double fieldTilt = Double.NaN; // 0..1 share of final-third passes
        double setPieceXgShare = Double.NaN; // share of their xG from set pieces
        double xgPerShot = Double.NaN;
        // Matches each metric was actually readable in; 0 = not stated
        // (hand-built profile), plan lines then fall back to matches.
        int ppdaMatches, fieldTiltMatches, setPieceMatches, xgPerShotMatches;
        // Big chances (provider xG >= MatchEngine.BIG_CHANCE_XG) per match,
        // averaged only over matches where every shot carried provider xG
        // (EngineSurfaceModel.opponentProfile); NaN = not readable.
        double bigChancesPerMatch = Double.NaN;
        int bigChancesMatches;
    }

    /** ASSUMED plan threshold: big chances per match worth a plan point. */
    static final double BIG_CHANCES_PER_MATCH_PLAN = 2.0;

    private static int metricN(int metricMatches, int matches) {
        return metricMatches > 0 ? metricMatches : matches;
    }

    /** Matches a single metric must be readable in before it may steer a plan line. */
    static final int MIN_METRIC_MATCHES = 3;

    /**
     * A metric readable in only 1-2 of the profile's matches is withheld:
     * its value must not fire a tactical instruction, and the plan must say
     * so instead of silently borrowing the profile's larger n. Hand-built
     * profiles (metricMatches 0, not stated) keep the profile-level gate.
     * Returns true when the metric is withheld (line already added).
     */
    private static boolean withheldThinMetric(List<String> out, String labelEn, String labelDe,
                                              int metricMatches, boolean german) {
        if (metricMatches <= 0 || metricMatches >= MIN_METRIC_MATCHES) return false;
        out.add(german
                ? labelDe + " zurückgehalten: nur in " + metricMatches + " von "
                        + MIN_METRIC_MATCHES + " nötigen Spielen lesbar — kein Planpunkt "
                        + "darauf, erst mehr Spiele mit lesbarer Kennzahl scouten."
                : labelEn + " withheld: readable in only " + metricMatches + " of "
                        + MIN_METRIC_MATCHES + " needed matches — no plan point rests on "
                        + "it; scout more matches where the metric is readable first.");
        return true;
    }

    /** Excluded trimmed samples, named with the route that replaces them. */
    private static String trimmedExcludedLine(OpponentProfile o, boolean german) {
        return german
                ? o.trimmedExcluded + " gekürzte Stichprobe(n) ausgeschlossen: ihre Zählungen "
                        + "sind die der Stichprobe, nicht des Spiels — keine Kennzahl mittelt "
                        + "sie ein. Nächster Schritt: die vollen Spieldateien in Match Study "
                        + "importieren, dann den Plan erneut lesen."
                : o.trimmedExcluded + " trimmed sample(s) excluded: their counts are the "
                        + "sample's, not the match's — no metric averages them in. Next: "
                        + "import the full match files in Match Study, then re-read the plan.";
    }

    /**
     * Any metric finite, in range, and not thin-withheld. A finite but
     * out-of-range value also counts as "stated" for the fallback
     * choice below: it was supplied and ignored, which is a different
     * read from an aggregated profile where no metric was readable
     * at all (every metric NaN).
     */
    private static boolean anyReadableMetric(OpponentProfile o) {
        return (Double.isFinite(o.ppda) && o.ppda > 0 && o.ppdaMatches != 1 && o.ppdaMatches != 2)
                || (Double.isFinite(o.fieldTilt) && o.fieldTilt >= 0 && o.fieldTilt <= 1.0
                        && o.fieldTiltMatches != 1 && o.fieldTiltMatches != 2)
                || (Double.isFinite(o.setPieceXgShare) && o.setPieceXgShare >= 0
                        && o.setPieceXgShare <= 1.0
                        && o.setPieceMatches != 1 && o.setPieceMatches != 2)
                || (Double.isFinite(o.xgPerShot) && o.xgPerShot >= 0 && o.xgPerShot <= 1.0
                        && o.xgPerShotMatches != 1 && o.xgPerShotMatches != 2)
                || (Double.isFinite(o.bigChancesPerMatch) && o.bigChancesPerMatch >= 0
                        && o.bigChancesPerMatch <= 20.0
                        && o.bigChancesMatches != 1 && o.bigChancesMatches != 2)
                || Double.isFinite(o.ppda) || Double.isFinite(o.fieldTilt)
                || Double.isFinite(o.setPieceXgShare) || Double.isFinite(o.xgPerShot)
                || Double.isFinite(o.bigChancesPerMatch);
    }

    /**
     * Plan lines from an opponent profile. Each line names its evidence
     * and n; thin profiles (under 3 matches) get a refusal line instead
     * of a plan. Thresholds are stated coaching heuristics (ASSUMED).
     */
    static List<String> oppositionPlan(OpponentProfile o, boolean german) {
        List<String> out = new ArrayList<>();
        if (o == null || o.matches < 3) {
            out.add(german
                    ? "Gegnerplan verweigert: nur " + (o == null ? 0 : o.matches)
                            + " Spiele Evidenz (3 nötig) — erst scouten, dann planen."
                    : "Opposition plan refused: only " + (o == null ? 0 : o.matches)
                            + " matches of evidence (3 needed) — scout first, then plan.");
            if (o != null && o.trimmedExcluded > 0) out.add(trimmedExcludedLine(o, german));
            return out;
        }
        String name = o.name == null || o.name.isEmpty()
                ? (german ? "Gegner" : "Opponent") : o.name;
        boolean anyWithheld = false;
        if (Double.isFinite(o.ppda) && o.ppda > 0
                && !(anyWithheld |= withheldThinMetric(out, "Pressing (PPDA)",
                        "Pressing (PPDA)", o.ppdaMatches, german))) {
            if (o.ppda < 9.0) out.add(String.format(Locale.ROOT, german
                    ? "%s presst hart (PPDA %.1f, n=%d): Aufbau über den Dritten Mann oder direkt in die Kanäle; Restverteidigung vor dem ersten Pass sichern."
                    : "%s press hard (PPDA %.1f, n=%d): build via the third man or go direct into the channels; set rest defence before the first pass.",
                    name, o.ppda, metricN(o.ppdaMatches, o.matches)));
            else if (o.ppda > 14.0) out.add(String.format(Locale.ROOT, german
                    ? "%s presst kaum (PPDA %.1f, n=%d): Geduld im Aufbau, sie herauslocken, dann das Tempo wechseln."
                    : "%s barely press (PPDA %.1f, n=%d): patience in build-up, draw them out, then change the tempo.",
                    name, o.ppda, metricN(o.ppdaMatches, o.matches)));
        }
        if (Double.isFinite(o.fieldTilt) && o.fieldTilt >= 0 && o.fieldTilt <= 1.0
                && (anyWithheld |= withheldThinMetric(out, "Territory (field tilt)",
                        "Territorium (Field Tilt)", o.fieldTiltMatches, german))) {
            // withheld above; no territory line on thin evidence
        } else if (Double.isFinite(o.fieldTilt) && o.fieldTilt > 0.58 && o.fieldTilt <= 1.0) out.add(String.format(Locale.ROOT, german
                ? "%s dominiert Territorium (Field Tilt %.0f%%, n=%d): kompakter Block, Konterräume hinter ihren Außenverteidigern bespielen."
                : "%s dominate territory (field tilt %.0f%%, n=%d): compact block, attack the space behind their full-backs on the break.",
                name, o.fieldTilt * 100, metricN(o.fieldTiltMatches, o.matches)));
        if (Double.isFinite(o.setPieceXgShare) && o.setPieceXgShare >= 0
                && o.setPieceXgShare <= 1.0
                && (anyWithheld |= withheldThinMetric(out, "Set-piece xG share",
                        "Standard-xG-Anteil", o.setPieceMatches, german))) {
            // withheld above
        } else if (Double.isFinite(o.setPieceXgShare) && o.setPieceXgShare > 0.30
                && o.setPieceXgShare <= 1.0) out.add(String.format(Locale.ROOT, german
                ? "%.0f%% ihrer xG kommen aus Standards (n=%d): Fouls in der eigenen Hälfte vermeiden, Zuordnung und zweiten Ball trainieren."
                : "%.0f%% of their xG comes from set pieces (n=%d): avoid fouls in your half, train assignments and the second ball.",
                o.setPieceXgShare * 100, metricN(o.setPieceMatches, o.matches)));
        if (Double.isFinite(o.xgPerShot) && o.xgPerShot >= 0 && o.xgPerShot <= 1.0
                && (anyWithheld |= withheldThinMetric(out, "Chance quality (xG/shot)",
                        "Chancenqualität (xG/Schuss)", o.xgPerShotMatches, german))) {
            // withheld above
        } else if (Double.isFinite(o.xgPerShot) && o.xgPerShot > 0.14 && o.xgPerShot <= 1.0) out.add(String.format(Locale.ROOT, german
                ? "Hohe Chancenqualität (%.2f xG/Schuss, n=%d): Box verteidigen, Rückraum schließen, keine Schüsse aus der Zone 14 schenken."
                : "High chance quality (%.2f xG/shot, n=%d): defend the box, screen the cutback zone, concede no free shots from zone 14.",
                o.xgPerShot, metricN(o.xgPerShotMatches, o.matches)));
        if (Double.isFinite(o.bigChancesPerMatch) && o.bigChancesPerMatch >= 0
                && o.bigChancesPerMatch <= 20.0
                && (anyWithheld |= withheldThinMetric(out, "Big chances per match",
                        "Großchancen je Spiel", o.bigChancesMatches, german))) {
            // withheld above; a thin big-chance rate steers no plan point
        } else if (Double.isFinite(o.bigChancesPerMatch)
                && o.bigChancesPerMatch >= BIG_CHANCES_PER_MATCH_PLAN
                && o.bigChancesPerMatch <= 20.0) out.add(String.format(Locale.ROOT, german
                ? "%s erspielt %.1f Großchancen je Spiel (Anbieter-xG ≥ %.2f, n=%d): Box und Rückraum schützen, keine Hereingaben durch den Fünfer zulassen, zweiten Ball sichern."
                : "%s create %.1f big chances per match (provider xG ≥ %.2f, n=%d): protect the box and cutback zone, stop balls across the six-yard box, secure the second ball.",
                name, o.bigChancesPerMatch, MatchEngine.BIG_CHANCE_XG,
                metricN(o.bigChancesMatches, o.matches)));
        if (out.isEmpty() && !anyWithheld && anyReadableMetric(o)) out.add(german
                ? name + ": kein Schwellenwert gerissen (n=" + o.matches + ") — eigenes Spielmodell spielen, erste 15 Minuten als Scout-Phase lesen."
                : name + ": no threshold crossed (n=" + o.matches + ") — play your game model, read the first 15 minutes as scouting.");
        else if (out.isEmpty() && !anyWithheld) out.add(german
                ? name + ": keine Kennzahl in " + o.matches + " vollen Spielen lesbar — das ist "
                        + "kein ruhiges Profil, sondern fehlende Abdeckung. Nächster Schritt: "
                        + "Dateien mit Anbieter-xG und Ereignisorten in Match Study importieren, "
                        + "dann erneut lesen."
                : name + ": no metric readable in " + o.matches + " full matches — that is "
                        + "missing coverage, not a quiet profile. Next: import files carrying "
                        + "provider xG and event locations in Match Study, then re-read.");
        if (o.trimmedExcluded > 0) out.add(trimmedExcludedLine(o, german));
        out.add(german
                ? "Schwellenwerte sind ASSUMED-Coaching-Heuristiken auf n=" + o.matches + " Spielen — Plan am Spieltag an der Aufstellung prüfen."
                : "Thresholds are ASSUMED coaching heuristics on n=" + o.matches + " matches — check the plan against the team sheet on the day.");
        return out;
    }

    // ---- Half-time adjustment options ----

    /**
     * Three adjustment options with trade-offs, derived from the
     * half-time evidence (xG state, territory, set-piece threat).
     * Options, never orders: the coach chooses, the cost is named.
     */
    static List<String> halfTimeAdjustments(MatchEngine.Report firstHalf, boolean german) {
        List<String> out = new ArrayList<>();
        if (firstHalf == null || !firstHalf.valid) {
            out.add(german
                    ? "Keine Anpassungs-Optionen ohne lesbare Halbzeit-Evidenz."
                    : "No adjustment options without readable half-time evidence.");
            return out;
        }
        int shots = firstHalf.homeChances.shots + firstHalf.awayChances.shots;
        int shotsWithXg = firstHalf.homeChances.shotsWithXg
                + firstHalf.awayChances.shotsWithXg;
        boolean xgReadable = shotsWithXg > 0
                && Double.isFinite(firstHalf.homeXg)
                && Double.isFinite(firstHalf.awayXg)
                && firstHalf.homeXg >= 0 && firstHalf.awayXg >= 0;
        if (!xgReadable) {
            // Unknown xG must not read as an even 0.00-0.00 half that
            // then steers the adjustment choice.
            out.add(german
                    ? "Keine xG-basierten Anpassungs-Optionen: kein lesbares Anbieter-xG in dieser Halbzeit — ein xG-Stand wird nicht geraten."
                    : "No xG-based adjustment options: no readable provider xG in this half — no xG state is guessed.");
            out.add(german
                    ? "Nächster Schritt: Schusszahl/-orte und Video lesen, oder eine Datei mit Anbieter-xG importieren; danach die Optionen neu lesen."
                    : "Next: read shot count/locations and video, or import a file with provider xG; then re-read the options.");
            return out;
        }
        if (shotsWithXg < shots) out.add(german
                ? "Vorläufig: xG nur für " + shotsWithXg + " von " + shots
                        + " Schüssen — die Optionen unten können sich mit den unbekannten Schüssen drehen."
                : "Provisional: xG on " + shotsWithXg + " of " + shots
                        + " shots only — the options below can flip on the unknown shots.");
        double xgDiff = firstHalf.homeXg - firstHalf.awayXg;
        if (xgDiff < -0.4) {
            out.add(german
                    ? "Option A — höher pressen: ihre xG-Führung brechen. Kosten: Raum hinter der Linie."
                    : "Option A — press higher: break their xG lead. Cost: space behind the line.");
            out.add(german
                    ? "Option B — zusätzlicher Mittelfeldspieler für Kontrolle. Kosten: ein Angreifer weniger für Konter."
                    : "Option B — extra midfielder for control. Cost: one fewer forward for counters.");
        } else if (xgDiff > 0.4) {
            out.add(german
                    ? "Option A — so weiter, aber Chancenqualität halten: keine Fernschüsse aus Frust."
                    : "Option A — keep going, protect chance quality: no frustrated long shots.");
            out.add(german
                    ? "Option B — frische Beine auf der starken Seite, bevor sie sich anpassen."
                    : "Option B — fresh legs on the strong side before they adjust.");
        } else {
            out.add(german
                    ? "Option A — eine gezielte Änderung (Seite überladen oder Tempo wechseln), nicht drei."
                    : "Option A — one targeted change (overload a side or change tempo), not three.");
            out.add(german
                    ? "Option B — Standards als Hebel: xG je Hereingabe des Gegners "
                            + firstHalf.awaySetPieces.xgPerDeliveryText(true)
                            + " (" + firstHalf.awaySetPieces.deliveries + " Hereingaben)."
                    : "Option B — set pieces as the lever: opponent xG per delivery "
                            + firstHalf.awaySetPieces.xgPerDeliveryText(false)
                            + " (" + firstHalf.awaySetPieces.deliveries + " deliveries).");
        }
        out.add(german
                ? "Option C — nichts ändern und die zweite Halbzeit als Test der ersten lesen. Kosten: verpasste Korrektur, wenn das Muster echt war."
                : "Option C — change nothing and read the second half as a test of the first. Cost: a missed correction if the pattern was real.");
        return out;
    }

    // ---- Coach K context pack ----

    /**
     * Bounded, evidence-labelled context pack for Coach K: the top
     * recommendations, model gaps and calibration honesty line, capped
     * at {@link CoachKContext#MAX_CONTEXT_CHARS}. Nothing enters the pack
     * that is not already a labelled line from an engine above.
     */
    static String coachKContextPack(Signal signal, Map<String, String> modelTexts,
                                    boolean german) {
        StringBuilder sb = new StringBuilder();
        sb.append(german ? "Coach-K-Kontextpaket (Lane 8, evidenzmarkiert):\n"
                         : "Coach K context pack (lane 8, evidence-labelled):\n");
        for (Recommendation r : nextSteps(signal)) {
            sb.append("- ").append(r.line(german)).append('\n');
            if (sb.length() > CoachKContext.MAX_CONTEXT_CHARS - 200) break;
        }
        for (ModelGap g : gameModelGaps(modelTexts)) {
            sb.append("- ").append(g.line(german)).append('\n');
            if (sb.length() > CoachKContext.MAX_CONTEXT_CHARS - 120) break;
        }
        sb.append(german
                ? "- Ehrlichkeitslinie: Prognosen nur mit Kalibrierungszeile zeigen; Belastungs-Flags sind Heuristiken, keine Medizin."
                : "- Honesty line: show forecasts only with their calibration line; load flags are heuristics, not medicine.");
        String pack = sb.toString();
        return pack.length() <= CoachKContext.MAX_CONTEXT_CHARS
                ? pack : pack.substring(0, CoachKContext.MAX_CONTEXT_CHARS);
    }
}
