package com.pitchcraft.coach;

import java.util.Locale;

/**
 * Explainer completeness (Phase 4 elite, 23 Dec 2026): six-part guided
 * reads for metrics that were shown on analyse/engine surfaces with only
 * a one-line reading — xPass completion, Elo/win probability, per-90
 * rates, set-piece value, sequences and load ratio. Same contract as
 * {@link MetricExplainer}: means / does-not-prove / sample &amp;
 * uncertainty / next check / check-yourself / provenance, EN+DE with the
 * same claims, refusals with counts instead of zeros, provenance stated
 * by the caller and never upgraded. Pure Java.
 */
final class MetricExplainerExtra {

    private MetricExplainerExtra() {}

    private static MetricExplainer.Explanation e(String id, String mEn, String mDe,
            String dEn, String dDe, String sEn, String sDe, String nEn, String nDe,
            String cEn, String cDe, String src, MetricExplainer.DataKind kind,
            String defEn, String defDe) {
        return new MetricExplainer.Explanation(id, mEn, mDe, dEn, dDe, sEn, sDe,
                nEn, nDe, cEn, cDe,
                MetricExplainer.provenanceEn(src, kind, defEn),
                MetricExplainer.provenanceDe(src, kind, defDe));
    }

    private static String f2(double v) {
        return String.format(Locale.ROOT, "%.2f", v);
    }

    private static String pct(double v) {
        return AnalysisConfidence.percent(v);
    }

    /** xPass-style completion: actual vs expected completion over located passes. */
    static MetricExplainer.Explanation xpass(String label, int passes, int completed,
            double expectedCompleted, boolean fitted, int fitMatches,
            double holdoutLogLoss, double baseLogLoss,
            String source, MetricExplainer.DataKind kind) {
        String name = MetricExplainer.clean(label, "This team");
        String defEn = "Trequo xPass-style model: expected completion from pass "
                + "geometry (length, angle, zone, pressure when recorded); "
                + (fitted ? "coefficients FITTED on the imported pool and "
                        + "holdout-checked" : "coefficients ASSUMED, not fitted");
        String defDe = "Trequo-xPass-Modell: erwartete Ankunft aus Passgeometrie "
                + "(Länge, Winkel, Zone, Druck falls erfasst); "
                + (fitted ? "Koeffizienten am importierten Pool ANGEPASST und an "
                        + "zurückgehaltenen Daten geprüft"
                        : "Koeffizienten ANGENOMMEN, nicht angepasst");
        if (passes < 50) {
            return MetricExplainer.refused(e("xpass",
                    name + " has no xPass reading: n=" + Math.max(0, passes)
                            + " located passes (50 needed).",
                    name + " hat keine xPass-Lesart: n=" + Math.max(0, passes)
                            + " verortete Pässe (50 nötig).",
                    "that passing was good or bad; too few located passes is a refusal, not a zero.",
                    "dass das Passspiel gut oder schlecht war; zu wenige verortete Pässe sind eine Verweigerung, keine Null.",
                    "n=" + Math.max(0, passes) + " located passes; reliability insufficient.",
                    "n=" + Math.max(0, passes) + " verortete Pässe; Zuverlässigkeit unzureichend.",
                    "import a full match with pass locations, then read xPass.",
                    "ein vollständiges Spiel mit Passpositionen importieren, dann xPass lesen.",
                    "What passes are missing from this file?",
                    "Welche Pässe fehlen in dieser Datei?",
                    source, kind, defEn, defDe));
        }
        if (completed < 0 || completed > passes
                || !Double.isFinite(expectedCompleted)
                || expectedCompleted < 0 || expectedCompleted > passes) {
            return MetricExplainer.refused(e("xpass",
                    name + " has no xPass reading: completed=" + completed
                            + " and expected=" + f2(expectedCompleted)
                            + " do not fit n=" + passes + " located passes.",
                    name + " hat keine xPass-Lesart: angekommen=" + completed
                            + " und erwartet=" + f2(expectedCompleted)
                            + " passen nicht zu n=" + passes + " verorteten Pässen.",
                    "that completion beat or missed expectation; impossible counts "
                            + "are a data error, not a reading above 100%.",
                    "dass die Ankunft die Erwartung schlug oder verfehlte; unmögliche "
                            + "Zählungen sind ein Datenfehler, keine Lesart über 100 %.",
                    "n=" + passes + " located passes; reliability insufficient "
                            + "until the counts agree.",
                    "n=" + passes + " verortete Pässe; Zuverlässigkeit unzureichend, "
                            + "bis die Zählungen übereinstimmen.",
                    "fix the pass counts at the source, then read xPass.",
                    "die Passzählungen an der Quelle korrigieren, dann xPass lesen.",
                    "Which count in this file would you trust first, and why?",
                    "Welcher Zählung in dieser Datei würdest du zuerst trauen, und warum?",
                    source, kind, defEn, defDe));
        }
        double actual = (double) completed / passes;
        double expected = Math.max(0, Math.min(1, expectedCompleted / passes));
        double diff = actual - expected;
        String fitEn = fitted
                ? "Fit pool n=" + fitMatches + " match(es), holdout log-loss "
                        + f2(holdoutLogLoss) + " vs base rate " + f2(baseLogLoss) + "."
                : "No fitted pool: ASSUMED coefficients, so read the gap as "
                        + "descriptive only, never as a ranking.";
        String fitDe = fitted
                ? "Anpassungs-Pool n=" + fitMatches + " Spiel(e), Holdout-Log-Loss "
                        + f2(holdoutLogLoss) + " vs Basisrate " + f2(baseLogLoss) + "."
                : "Kein angepasster Pool: ANGENOMMENE Koeffizienten, die Lücke nur "
                        + "beschreibend lesen, nie als Rangliste.";
        return e("xpass",
                name + " completed " + pct(actual) + " of " + passes
                        + " located passes vs " + pct(expected) + " expected from "
                        + "pass difficulty (" + (diff >= 0 ? "+" : "")
                        + pct(diff) + ").",
                name + " brachte " + pct(actual) + " von " + passes
                        + " verorteten Pässen an vs " + pct(expected)
                        + " erwartet aus der Passschwierigkeit ("
                        + (diff >= 0 ? "+" : "") + pct(diff) + ").",
                "that " + name + " passed bravely or well. Completing easy passes "
                        + "beats expectation without progressing; the model cannot see "
                        + "receiver movement, scanning or whether the pass was the "
                        + "right choice, and pressure is only counted when recorded.",
                "dass " + name + " mutig oder gut passte. Leichte Pässe anzubringen "
                        + "schlägt die Erwartung ohne Progression; das Modell sieht keine "
                        + "Empfängerbewegung, kein Scannen und nicht, ob der Pass die "
                        + "richtige Wahl war, und Druck zählt nur, wenn erfasst.",
                "n=" + passes + " located passes (" + completed + " completed). "
                        + fitEn + " Reliability "
                        + AnalysisConfidence.grade(passes, Double.NaN).label
                        + " (pass count only).",
                "n=" + passes + " verortete Pässe (" + completed + " angekommen). "
                        + fitDe + " Zuverlässigkeit "
                        + MetricExplainer.gradeDe(
                                AnalysisConfidence.grade(passes, Double.NaN))
                        + " (nur Passzahl).",
                "split by zone and pressure, and read beside progression: safe "
                        + "completion with no forward value is a different problem "
                        + "from risky passing that breaks lines.",
                "nach Zone und Druck trennen und neben Progression lesen: sichere "
                        + "Ankunft ohne Vorwärtswert ist ein anderes Problem als "
                        + "riskantes Passspiel, das Linien bricht.",
                "Which completed passes actually changed the picture?",
                "Welche angekommenen Pässe haben das Bild wirklich verändert?",
                source, kind, defEn, defDe);
    }

    /** Elo-style win/draw/loss probability with its calibration line. */
    static MetricExplainer.Explanation winProbability(String home, String away,
            double pHome, double pDraw, double pAway, int homeMatches,
            int awayMatches, int calibrationMatches, double calibrationLogLoss,
            double baseLogLoss, String source, MetricExplainer.DataKind kind) {
        String defEn = "Trequo predictive engine: Elo ratings mapped to "
                + "Dixon-Coles-corrected Poisson goal rates; constants selected on "
                + "WC 2018 + Euro 2020 and checked out-of-sample on WC 2022 + "
                + "Euro 2024 (tournament national teams); club/youth transfer ASSUMED";
        String defDe = "Trequo-Prognose-Engine: Elo-Werte auf Dixon-Coles-"
                + "korrigierte Poisson-Torraten abgebildet; Konstanten an WM 2018 + "
                + "EM 2020 gewählt und out-of-sample an WM 2022 + EM 2024 geprüft "
                + "(Turnier-Nationalteams); Vereins-/Jugendübertrag ANGENOMMEN";
        if (homeMatches < PredictiveEngine.MIN_MATCHES
                || awayMatches < PredictiveEngine.MIN_MATCHES) {
            return MetricExplainer.refused(e("win-probability",
                    "No forecast: " + home + " n=" + homeMatches + ", " + away
                            + " n=" + awayMatches + " rated matches ("
                            + PredictiveEngine.MIN_MATCHES + " each needed).",
                    "Keine Prognose: " + home + " n=" + homeMatches + ", " + away
                            + " n=" + awayMatches + " gewertete Spiele (je "
                            + PredictiveEngine.MIN_MATCHES + " nötig).",
                    "that either team is stronger; unrated is not equal.",
                    "dass ein Team stärker ist; ungewertet ist nicht gleich stark.",
                    "rated matches n=" + homeMatches + "/" + awayMatches
                            + "; reliability insufficient.",
                    "gewertete Spiele n=" + homeMatches + "/" + awayMatches
                            + "; Zuverlässigkeit unzureichend.",
                    "add results until both teams are rated, then forecast.",
                    "Ergebnisse ergänzen, bis beide Teams gewertet sind, dann prognostizieren.",
                    "What results would change your prior here?",
                    "Welche Ergebnisse würden deine Erwartung hier ändern?",
                    source, kind, defEn, defDe));
        }
        double pSum = pHome + pDraw + pAway;
        if (!Double.isFinite(pSum) || pHome < 0 || pHome > 1 || pDraw < 0
                || pDraw > 1 || pAway < 0 || pAway > 1
                || Math.abs(pSum - 1.0) > 0.01) {
            return MetricExplainer.refused(e("win-probability",
                    "No forecast: probabilities " + f2(pHome) + "/" + f2(pDraw)
                            + "/" + f2(pAway) + " are not a valid 1X2 split.",
                    "Keine Prognose: Wahrscheinlichkeiten " + f2(pHome) + "/"
                            + f2(pDraw) + "/" + f2(pAway)
                            + " sind keine gültige 1X2-Aufteilung.",
                    "that either team is favoured; numbers that do not sum to one "
                            + "are a model error, not a forecast.",
                    "dass ein Team favorisiert ist; Zahlen, die sich nicht zu eins "
                            + "summieren, sind ein Modellfehler, keine Prognose.",
                    "rated matches n=" + homeMatches + "/" + awayMatches
                            + "; reliability insufficient until the split is valid.",
                    "gewertete Spiele n=" + homeMatches + "/" + awayMatches
                            + "; Zuverlässigkeit unzureichend, bis die Aufteilung gültig ist.",
                    "fix the probability split at the source, then forecast.",
                    "die Wahrscheinlichkeitsaufteilung an der Quelle korrigieren, "
                            + "dann prognostizieren.",
                    "What should home, draw and away always add up to?",
                    "Wozu müssen Heim, Remis und Auswärts immer zusammenzählen?",
                    source, kind, defEn, defDe));
        }
        String calEn = calibrationMatches >= PredictiveEngine.MIN_CALIBRATION_MATCHES
                ? "Walk-forward calibration on this pool: n=" + calibrationMatches
                        + ", log-loss " + f2(calibrationLogLoss) + " vs base rates "
                        + f2(baseLogLoss) + "."
                : "No pool calibration yet (n=" + calibrationMatches + " of "
                        + PredictiveEngine.MIN_CALIBRATION_MATCHES
                        + " needed): tournament calibration only, transfer ASSUMED.";
        String calDe = calibrationMatches >= PredictiveEngine.MIN_CALIBRATION_MATCHES
                ? "Walk-forward-Kalibrierung auf diesem Pool: n=" + calibrationMatches
                        + ", Log-Loss " + f2(calibrationLogLoss) + " vs Basisraten "
                        + f2(baseLogLoss) + "."
                : "Noch keine Pool-Kalibrierung (n=" + calibrationMatches + " von "
                        + PredictiveEngine.MIN_CALIBRATION_MATCHES
                        + " nötig): nur Turnier-Kalibrierung, Übertrag ANGENOMMEN.";
        return e("win-probability",
                home + " " + pct(pHome) + " · draw " + pct(pDraw) + " · " + away
                        + " " + pct(pAway) + " (Elo n=" + homeMatches + "/"
                        + awayMatches + ").",
                home + " " + pct(pHome) + " · Remis " + pct(pDraw) + " · " + away
                        + " " + pct(pAway) + " (Elo n=" + homeMatches + "/"
                        + awayMatches + ").",
                "who will win, or that the favourite should be picked. A 60% "
                        + "favourite loses or draws about 4 times in 10; line-ups, "
                        + "injuries, motivation and tactics are not in the rating.",
                "wer gewinnt oder dass der Favorit zu wählen ist. Ein 60-%-Favorit "
                        + "verliert oder remisiert etwa 4 von 10 Mal; Aufstellungen, "
                        + "Verletzungen, Motivation und Taktik stecken nicht im Wert.",
                calEn + " Probabilities carry rating uncertainty; one match "
                        + "neither confirms nor refutes them.",
                calDe + " Wahrscheinlichkeiten tragen Wertungsunsicherheit; ein Spiel "
                        + "bestätigt oder widerlegt sie nicht.",
                "check team news and the calibration line before using this for "
                        + "any decision; judge the model over many matches, not one.",
                "Team-News und Kalibrierungszeile prüfen, bevor dies für eine "
                        + "Entscheidung dient; das Modell über viele Spiele beurteilen, nicht eines.",
                "What do you know that the rating cannot see?",
                "Was weißt du, das der Wert nicht sehen kann?",
                source, kind, defEn, defDe);
    }

    /** Per-90 rate with minutes shrinkage stated. */
    static MetricExplainer.Explanation per90(String label, String metricEn,
            String metricDe, double total, double minutes, double cohortMeanPer90,
            int cohortSize, String source, MetricExplainer.DataKind kind) {
        String name = MetricExplainer.clean(label, "This player");
        String defEn = "per-90 rate shrunk toward the cohort mean with a "
                + (int) PlayerEngine.SHRINKAGE_MINUTES
                + "-minute prior (PlayerEngine); raw and shrunk both stated";
        String defDe = "Pro-90-Rate, zur Kohortenmitte geschrumpft mit "
                + (int) PlayerEngine.SHRINKAGE_MINUTES
                + "-Minuten-Prior (PlayerEngine); roh und geschrumpft beide genannt";
        if (minutes <= 0 || cohortSize < PlayerEngine.MIN_COHORT
                || Double.isNaN(cohortMeanPer90)) {
            return MetricExplainer.refused(e("per-90",
                    name + " has no per-90 reading: minutes=" + (int) minutes
                            + ", cohort n=" + cohortSize + " ("
                            + PlayerEngine.MIN_COHORT + " needed).",
                    name + " hat keine Pro-90-Lesart: Minuten=" + (int) minutes
                            + ", Kohorte n=" + cohortSize + " ("
                            + PlayerEngine.MIN_COHORT + " nötig).",
                    "that the player is above or below peers; no cohort, no comparison.",
                    "dass der Spieler über oder unter Vergleichsspielern liegt; keine Kohorte, kein Vergleich.",
                    "minutes=" + (int) minutes + ", cohort n=" + cohortSize
                            + "; reliability insufficient.",
                    "Minuten=" + (int) minutes + ", Kohorte n=" + cohortSize
                            + "; Zuverlässigkeit unzureichend.",
                    "import more players/matches so a real cohort exists.",
                    "mehr Spieler/Spiele importieren, damit eine echte Kohorte existiert.",
                    "Who is the honest comparison group here?",
                    "Wer ist hier die ehrliche Vergleichsgruppe?",
                    source, kind, defEn, defDe));
        }
        double raw = total / minutes * 90.0;
        double shrunk = PlayerEngine.shrunkPer90(total, minutes, cohortMeanPer90);
        return e("per-90",
                name + ": " + metricEn + " " + f2(raw) + " per 90 raw, "
                        + f2(shrunk) + " shrunk toward cohort mean "
                        + f2(cohortMeanPer90) + " (n=" + (int) minutes
                        + " minutes, cohort n=" + cohortSize + ").",
                name + ": " + metricDe + " " + f2(raw) + " pro 90 roh, "
                        + f2(shrunk) + " zur Kohortenmitte " + f2(cohortMeanPer90)
                        + " geschrumpft (n=" + (int) minutes + " Minuten, Kohorte n="
                        + cohortSize + ").",
                "that the player will repeat this rate. Thin minutes inflate raw "
                        + "rates, role and team strength shape the count, and "
                        + "shrinkage is a stated prior, not knowledge about this player.",
                "dass der Spieler diese Rate wiederholt. Wenige Minuten blähen rohe "
                        + "Raten auf, Rolle und Teamstärke formen die Zahl, und "
                        + "Schrumpfung ist ein genannter Prior, kein Wissen über diesen Spieler.",
                "n=" + (int) minutes + " minutes; shrinkage prior "
                        + (int) PlayerEngine.SHRINKAGE_MINUTES
                        + " minutes at the cohort mean, so "
                        + (minutes < PlayerEngine.SHRINKAGE_MINUTES
                                ? "the prior still outweighs the player's own minutes."
                                : "the player's own minutes now outweigh the prior."),
                "n=" + (int) minutes + " Minuten; Schrumpfungs-Prior "
                        + (int) PlayerEngine.SHRINKAGE_MINUTES
                        + " Minuten an der Kohortenmitte, also "
                        + (minutes < PlayerEngine.SHRINKAGE_MINUTES
                                ? "wiegt der Prior noch schwerer als die eigenen Minuten."
                                : "wiegen die eigenen Minuten jetzt schwerer als der Prior."),
                "read with role, opponent strength and video; wait for more "
                        + "minutes before ranking on small differences.",
                "mit Rolle, Gegnerstärke und Video lesen; mehr Minuten abwarten, "
                        + "bevor kleine Unterschiede rangieren.",
                "Is this rate the player, the role, or the team?",
                "Ist diese Rate der Spieler, die Rolle oder das Team?",
                source, kind, defEn, defDe);
    }

    /** Set-piece value: linked xG per delivery vs pool baseline. */
    static MetricExplainer.Explanation setPieceValue(String label, int deliveries,
            double linkedXg, int linkedShots, int baselineDeliveries,
            double baselineXgPerDelivery, String source,
            MetricExplainer.DataKind kind) {
        String name = MetricExplainer.clean(label, "This team");
        String defEn = "Trequo set-piece value: provider xG of shots linked to a "
                + "corner/free-kick delivery within the stated window, per "
                + "delivery, vs the imported-pool baseline";
        String defDe = "Trequo-Standardwert: Anbieter-xG der Schüsse, die im "
                + "genannten Fenster an eine Eck-/Freistoßhereingabe gekoppelt "
                + "sind, pro Hereingabe, vs Basis des importierten Pools";
        if (deliveries < MatchModels.MIN_SET_PIECE_DELIVERIES
                || baselineDeliveries < MatchModels.MIN_BASELINE_DELIVERIES) {
            return MetricExplainer.refused(e("set-piece-value",
                    name + " has no set-piece value reading: deliveries n="
                            + deliveries + " (" + MatchModels.MIN_SET_PIECE_DELIVERIES
                            + " needed), baseline n=" + baselineDeliveries + " ("
                            + MatchModels.MIN_BASELINE_DELIVERIES + " needed).",
                    name + " hat keine Standardwert-Lesart: Hereingaben n="
                            + deliveries + " (" + MatchModels.MIN_SET_PIECE_DELIVERIES
                            + " nötig), Basis n=" + baselineDeliveries + " ("
                            + MatchModels.MIN_BASELINE_DELIVERIES + " nötig).",
                    "that set pieces are a strength or weakness; a handful of "
                            + "deliveries is a refusal, not a verdict.",
                    "dass Standards eine Stärke oder Schwäche sind; eine Handvoll "
                            + "Hereingaben ist eine Verweigerung, kein Urteil.",
                    "deliveries n=" + deliveries + ", baseline n="
                            + baselineDeliveries + "; reliability insufficient.",
                    "Hereingaben n=" + deliveries + ", Basis n=" + baselineDeliveries
                            + "; Zuverlässigkeit unzureichend.",
                    "import more matches, then compare per-delivery value.",
                    "mehr Spiele importieren, dann Wert pro Hereingabe vergleichen.",
                    "How many deliveries would you need before changing training?",
                    "Wie viele Hereingaben bräuchtest du, bevor du Training änderst?",
                    source, kind, defEn, defDe));
        }
        double per = linkedXg / deliveries;
        return e("set-piece-value",
                name + ": " + f2(per) + " linked xG per delivery over n="
                        + deliveries + " deliveries (" + linkedShots
                        + " linked shots) vs pool baseline "
                        + f2(baselineXgPerDelivery) + " (n=" + baselineDeliveries
                        + ").",
                name + ": " + f2(per) + " gekoppeltes xG pro Hereingabe über n="
                        + deliveries + " Hereingaben (" + linkedShots
                        + " gekoppelte Schüsse) vs Pool-Basis "
                        + f2(baselineXgPerDelivery) + " (n=" + baselineDeliveries
                        + ").",
                "that routines caused the chances. Delivery quality, first-contact "
                        + "wins, opponent marking and second balls are merged; one "
                        + "big chance can dominate a small delivery count.",
                "dass Routinen die Chancen verursachten. Hereingabequalität, "
                        + "erste Kontakte, Gegnerdeckung und zweite Bälle sind "
                        + "vermischt; eine Großchance kann wenige Hereingaben dominieren.",
                "n=" + deliveries + " deliveries; sensitivity: one more 0.30-xG "
                        + "chance would move this to " + f2((linkedXg + 0.30) / deliveries)
                        + ". No interval is claimed for a linked-xG mean.",
                "n=" + deliveries + " Hereingaben; Empfindlichkeit: eine weitere "
                        + "0,30-xG-Chance bewegte dies auf "
                        + f2((linkedXg + 0.30) / deliveries)
                        + ". Für einen gekoppelten xG-Mittelwert wird kein Intervall behauptet.",
                "watch deliveries that produced no shot: was the block, the run "
                        + "or the delivery the failure?",
                "Hereingaben ohne Schuss ansehen: War Block, Lauf oder Hereingabe das Problem?",
                "Which part of the routine actually created the chance?",
                "Welcher Teil der Routine hat die Chance wirklich erzeugt?",
                source, kind, defEn, defDe);
    }

    /** Sequences: build-up reaching the final third / box. */
    static MetricExplainer.Explanation sequences(String label, int sequences,
            int reachedFinalThird, int reachedBox, int endedShot,
            String source, MetricExplainer.DataKind kind) {
        String name = MetricExplainer.clean(label, "This team");
        String defEn = "Trequo sequences: possessions segmented from event data; "
                + "reach rates are shares of this team's sequences, event "
                + "locations only";
        String defDe = "Trequo-Sequenzen: Ballbesitze aus Ereignisdaten segmentiert; "
                + "Erreichungsraten sind Anteile der Sequenzen dieses Teams, nur "
                + "Ereignispositionen";
        if (sequences < MatchModels.MIN_SEQUENCES) {
            return MetricExplainer.refused(e("sequences",
                    name + " has no sequence reading: n=" + sequences
                            + " sequences (" + MatchModels.MIN_SEQUENCES + " needed).",
                    name + " hat keine Sequenz-Lesart: n=" + sequences
                            + " Sequenzen (" + MatchModels.MIN_SEQUENCES + " nötig).",
                    "that build-up worked or failed; too few sequences is a refusal.",
                    "dass der Aufbau funktionierte oder scheiterte; zu wenige Sequenzen sind eine Verweigerung.",
                    "n=" + sequences + " sequences; reliability insufficient.",
                    "n=" + sequences + " Sequenzen; Zuverlässigkeit unzureichend.",
                    "use the full match file, then read sequences.",
                    "die vollständige Spieldatei nutzen, dann Sequenzen lesen.",
                    "Where do sequences start in this file — and what is cut?",
                    "Wo starten Sequenzen in dieser Datei — und was ist abgeschnitten?",
                    source, kind, defEn, defDe));
        }
        AnalysisConfidence.Interval ft =
                AnalysisConfidence.wilson(reachedFinalThird, sequences);
        AnalysisConfidence.Interval box =
                AnalysisConfidence.wilson(reachedBox, sequences);
        return e("sequences",
                name + ": " + reachedFinalThird + " of " + sequences
                        + " sequences reached the final third (" + pct(ft.estimate)
                        + "), " + reachedBox + " reached the box (" + pct(box.estimate)
                        + "), " + endedShot + " ended in a shot.",
                name + ": " + reachedFinalThird + " von " + sequences
                        + " Sequenzen erreichten das letzte Drittel ("
                        + pct(ft.estimate) + "), " + reachedBox
                        + " erreichten den Strafraum (" + pct(box.estimate) + "), "
                        + endedShot + " endeten mit einem Schuss.",
                "that attacks were dangerous. Reaching a zone is not creating a "
                        + "chance; slow circulation and cutback territory count the "
                        + "same, and score state changes how much risk a team takes.",
                "dass Angriffe gefährlich waren. Eine Zone zu erreichen ist keine "
                        + "Chance; langsames Zirkulieren und Rückpass-Gebiet zählen "
                        + "gleich, und der Spielstand ändert die Risikobereitschaft.",
                "denominator n=" + sequences + " sequences; approx. 95% Wilson "
                        + "intervals final third " + pct(ft.low) + "-" + pct(ft.high)
                        + ", box " + pct(box.low) + "-" + pct(box.high) + ".",
                "Nenner n=" + sequences + " Sequenzen; ca. 95%-Wilson-Intervalle "
                        + "letztes Drittel " + pct(ft.low) + "-" + pct(ft.high)
                        + ", Strafraum " + pct(box.low) + "-" + pct(box.high) + ".",
                "read beside xG per sequence and split by score state and start zone.",
                "neben xG pro Sequenz lesen und nach Spielstand und Startzone trennen.",
                "Where do sequences die — and is that a choice or a failure?",
                "Wo sterben Sequenzen — und ist das Wahl oder Scheitern?",
                source, kind, defEn, defDe);
    }

    /** Load ratio (EWMA acute:chronic) — heuristic, never medical. */
    static MetricExplainer.Explanation loadRatio(String label, double ratio,
            int daysLogged, String source, MetricExplainer.DataKind kind) {
        String name = MetricExplainer.clean(label, "This player");
        String defEn = "EWMA acute:chronic workload ratio from logged sRPE "
                + "(minutes x RPE); thresholds ASSUMED coaching heuristics, "
                + "ACWR evidence contested, not a medical judgement";
        String defDe = "EWMA-Verhältnis akute:chronische Belastung aus "
                + "protokolliertem sRPE (Minuten x RPE); Schwellen ANGENOMMENE "
                + "Trainer-Heuristiken, ACWR-Evidenz umstritten, kein medizinisches Urteil";
        if (daysLogged < 14 || Double.isNaN(ratio)) {
            return MetricExplainer.refused(e("load-ratio",
                    name + " has no load reading: n=" + daysLogged
                            + " days logged (14 needed).",
                    name + " hat keine Belastungs-Lesart: n=" + daysLogged
                            + " Tage protokolliert (14 nötig).",
                    "that load is safe or risky; unlogged is not rested.",
                    "dass Belastung sicher oder riskant ist; unprotokolliert ist nicht erholt.",
                    "n=" + daysLogged + " days logged; reliability insufficient.",
                    "n=" + daysLogged + " Tage protokolliert; Zuverlässigkeit unzureichend.",
                    "log two full weeks, then read load.",
                    "zwei volle Wochen protokollieren, dann Belastung lesen.",
                    "What training is missing from this log?",
                    "Welches Training fehlt in diesem Protokoll?",
                    source, kind, defEn, defDe));
        }
        return e("load-ratio",
                name + ": EWMA load ratio " + f2(ratio) + " over n=" + daysLogged
                        + " logged days (ASSUMED watch line 1.30, ease-off 1.50).",
                name + ": EWMA-Belastungsverhältnis " + f2(ratio) + " über n="
                        + daysLogged + " protokollierte Tage (ANGENOMMENE "
                        + "Beobachtungslinie 1,30, Entlastung 1,50).",
                "that injury will or will not happen. This is a conversation "
                        + "prompt from logged load only: sleep, illness, growth, "
                        + "school stress and actual tissue load are not in it. Pain "
                        + "or illness goes to parents/professionals, never to this number.",
                "dass eine Verletzung eintritt oder nicht. Dies ist ein "
                        + "Gesprächsanlass nur aus protokollierter Belastung: Schlaf, "
                        + "Krankheit, Wachstum, Schulstress und echte Gewebebelastung "
                        + "fehlen. Schmerz oder Krankheit gehört zu Eltern/Fachleuten, "
                        + "nie zu dieser Zahl.",
                "n=" + daysLogged + " logged days; unlogged days inside logged "
                        + "weeks count as rest only if they were rest. Thresholds "
                        + "are ASSUMED; no interval or risk percentage is claimed.",
                "n=" + daysLogged + " protokollierte Tage; unprotokollierte Tage in "
                        + "protokollierten Wochen zählen nur als Ruhe, wenn sie Ruhe "
                        + "waren. Schwellen sind ANGENOMMEN; kein Intervall oder "
                        + "Risikoprozentsatz wird behauptet.",
                "talk to the player, check soreness/sleep, and adjust the week "
                        + "before adding load.",
                "mit dem Spieler sprechen, Muskelkater/Schlaf prüfen und die Woche "
                        + "anpassen, bevor Belastung dazukommt.",
                "What does the player say that the log cannot?",
                "Was sagt der Spieler, das das Protokoll nicht kann?",
                source, kind, defEn, defDe);
    }
}
