package com.pitchcraft.coach;

import java.util.List;
import java.util.Locale;

/**
 * Guided interpretation for the analysis hub's headline metrics — the
 * honesty layer a coach learns from (Lane C, 22 Dec 2026). Pure Java, no
 * Android classes, no new dependencies.
 *
 * <p>What already existed, and what this adds: {@link AnalysisConfidence}
 * gives xG a means / does-not-prove / next-check read plus intervals and
 * grades; {@link ExpectedAssists} and {@link BenchmarkDistribution} carry
 * their own bilingual guided reads. PPDA had only a value plus a
 * reliability grade, and progression had bare counts with no denominator
 * at all. This class gives every hub metric the same six-part shape so a
 * number is never shown without its limits:
 * <ol>
 *   <li><b>Means</b> — what the number says, in plain words, with its n.</li>
 *   <li><b>Does not prove</b> — the over-reading this metric invites.</li>
 *   <li><b>Sample &amp; uncertainty</b> — n, coverage, the
 *       {@link AnalysisConfidence} grade, and an interval or a labelled
 *       sensitivity where a ratio has no honest interval.</li>
 *   <li><b>Next check</b> — the concrete thing to look at before acting.</li>
 *   <li><b>Check yourself</b> — one question to answer before coaching
 *       from the number; this is the learning step, not decoration.</li>
 *   <li><b>Provenance</b> — who computed it, from what kind of data, by
 *       which definition. The caller states the data kind; this class
 *       never upgrades it. Event data is labelled event data and is
 *       never described as tracking, pitch control or off-ball shape.</li>
 * </ol>
 *
 * <p>Nothing here invents data: no tracking is synthesised from events,
 * no xG is assigned to a shot the provider did not score, no cohort is
 * fabricated for a percentile, and a refusal from the underlying engine
 * (too few cohort entries, no key-pass linkage, no defensive actions)
 * is passed through as a refusal with its counts, never softened into a
 * reading. English and German carry the same claims; neither adds one.
 */
final class MetricExplainer {

    /** What kind of data a metric was computed from. Stated, never inferred. */
    enum DataKind {
        EVENT("event data (on-ball events and their locations) — not tracking data, "
                + "so it cannot show off-ball positions, pitch control or team shape "
                + "between events",
                "Ereignisdaten (Ballaktionen und ihre Positionen) — keine Trackingdaten, "
                        + "also keine Positionen ohne Ball, keine Raumkontrolle und keine "
                        + "Teamform zwischen den Ereignissen"),
        TRACKING("tracking data (player positions over time) — it shows where players "
                + "were, not what they intended or how well they decided",
                "Trackingdaten (Spielerpositionen über die Zeit) — sie zeigen, wo Spieler "
                        + "waren, nicht, was sie vorhatten oder wie gut sie entschieden"),
        USER_LOG("your own logged events — counts of what was logged, not counts of "
                + "the whole match",
                "deine eigenen protokollierten Ereignisse — Zählungen des Protokollierten, "
                        + "nicht des ganzen Spiels"),
        UNKNOWN("data kind not recorded with this number — treat its limits as unknown "
                + "until the source is named",
                "Datenart zu dieser Zahl nicht festgehalten — ihre Grenzen gelten als "
                        + "unbekannt, bis die Quelle benannt ist");

        final String caveatEn;
        final String caveatDe;

        DataKind(String caveatEn, String caveatDe) {
            this.caveatEn = caveatEn;
            this.caveatDe = caveatDe;
        }
    }

    /** One metric's full guided read. All six parts, both languages. */
    static final class Explanation {
        final String metricId;
        final String meansEn;
        final String meansDe;
        final String doesNotProveEn;
        final String doesNotProveDe;
        final String sampleEn;
        final String sampleDe;
        final String nextCheckEn;
        final String nextCheckDe;
        final String checkYourselfEn;
        final String checkYourselfDe;
        final String provenanceEn;
        final String provenanceDe;
        /** True when the engine refused: no reading, counts stated instead. */
        boolean refused;

        Explanation(String metricId, String meansEn, String meansDe,
                    String doesNotProveEn, String doesNotProveDe,
                    String sampleEn, String sampleDe,
                    String nextCheckEn, String nextCheckDe,
                    String checkYourselfEn, String checkYourselfDe,
                    String provenanceEn, String provenanceDe) {
            this.metricId = metricId;
            this.meansEn = meansEn;
            this.meansDe = meansDe;
            this.doesNotProveEn = doesNotProveEn;
            this.doesNotProveDe = doesNotProveDe;
            this.sampleEn = sampleEn;
            this.sampleDe = sampleDe;
            this.nextCheckEn = nextCheckEn;
            this.nextCheckDe = nextCheckDe;
            this.checkYourselfEn = checkYourselfEn;
            this.checkYourselfDe = checkYourselfDe;
            this.provenanceEn = provenanceEn;
            this.provenanceDe = provenanceDe;
        }

        String[] linesEn() {
            return new String[]{
                    "Means: " + meansEn,
                    "Does not prove: " + doesNotProveEn,
                    "Sample & uncertainty: " + sampleEn,
                    "Next check: " + nextCheckEn,
                    "Check yourself: " + checkYourselfEn,
                    "Provenance: " + provenanceEn};
        }

        String[] linesDe() {
            return new String[]{
                    "Bedeutung: " + meansDe,
                    "Beweist nicht: " + doesNotProveDe,
                    "Stichprobe & Unsicherheit: " + sampleDe,
                    "Nächste Prüfung: " + nextCheckDe,
                    "Prüfe dich selbst: " + checkYourselfDe,
                    "Herkunft: " + provenanceDe};
        }

        String textEn() {
            return String.join("\n", linesEn());
        }

        /** Six lines in the device language (Lane B screen surface). */
        String[] lines(boolean german) {
            return german ? linesDe() : linesEn();
        }

        /** The one headline a collapsed card shows: the Means line. */
        String headline(boolean german) {
            return german ? meansDe : meansEn;
        }

        String textDe() {
            return String.join("\n", linesDe());
        }

        String text(boolean german) {
            return german ? textDe() : textEn();
        }
    }

    private MetricExplainer() {
    }

    // ------------------------------------------------------------------ xG

    /**
     * xG read. {@code shotXg} holds only shots that carry a provider xG;
     * {@code shotsWithoutXg} is counted and stated, never scored by us.
     * The range is finishing variance around the provider's numbers
     * (see {@link AnalysisConfidence}), not model uncertainty.
     */
    static Explanation xg(String label, List<Double> shotXg, int goals,
                          int shotsWithoutXg, String sourceLabel, DataKind kind) {
        String name = clean(label, "This team");
        int missing = Math.max(0, shotsWithoutXg);
        AnalysisConfidence.XgSum sum = AnalysisConfidence.xgSum(shotXg);
        AnalysisConfidence.Interpretation read =
                AnalysisConfidence.xgInterpretation(name, sum, Math.max(0, goals));
        int totalShots = sum.shots + missing;
        double coverage = totalShots == 0 ? Double.NaN : (double) sum.shots / totalShots;
        String sampleEn = sum.defined()
                ? "n=" + sum.shots + " shots with provider xG"
                        + (missing > 0 ? " of " + totalShots + " shots (" + missing
                                + " without provider xG sit outside the total)" : "")
                        + "; approx. 95% goal-count range " + num(sum.low) + "-" + num(sum.high)
                        + " (finishing variance, shots treated as independent; provider-model "
                        + "uncertainty is not included). Reliability "
                        + AnalysisConfidence.grade(sum.shots, coverage).label
                        + " (sample size and coverage only)."
                : "n=0 shots with provider xG"
                        + (missing > 0 ? " (" + missing + " shots carry none)" : "")
                        + "; there is no total or range to read. Reliability insufficient.";
        String sampleDe = sum.defined()
                ? "n=" + sum.shots + " Schüsse mit Anbieter-xG"
                        + (missing > 0 ? " von " + totalShots + " Schüssen (" + missing
                                + " ohne Anbieter-xG stehen außerhalb der Summe)" : "")
                        + "; ca. 95%-Spanne der Torzahl " + num(sum.low) + "-" + num(sum.high)
                        + " (Abschlussvarianz, Schüsse als unabhängig behandelt; "
                        + "Modellunsicherheit des Anbieters ist nicht enthalten). "
                        + "Zuverlässigkeit " + gradeDe(AnalysisConfidence.grade(sum.shots, coverage))
                        + " (nur Stichprobengröße und Abdeckung)."
                : "n=0 Schüsse mit Anbieter-xG"
                        + (missing > 0 ? " (" + missing + " Schüsse haben keins)" : "")
                        + "; es gibt keine Summe und keine Spanne zu lesen. "
                        + "Zuverlässigkeit unzureichend.";
        return new Explanation("xg",
                read.means,
                sum.defined()
                        ? name + " kreierte Chancen im Wert von " + num(sum.sum) + " xG (n="
                                + sum.shots + " Schüsse) und erzielte " + Math.max(0, goals)
                                + " Tore; die ca. 95%-Spanne der Torzahl ist " + num(sum.low)
                                + "-" + num(sum.high) + "."
                        : name + " hat in diesen Daten keine Schüsse mit Anbieter-xG.",
                read.doesNotProve,
                "dass der Abschluss dauerhaft gut oder schlecht war oder dass das "
                        + "Anbieter-xG-Modell diese Schüsse richtig bewertet; ein Spiel kann "
                        + "Glück, Torwartleistung und Können nicht trennen.",
                sampleEn, sampleDe,
                read.nextCheck,
                "die größten Chancen im Video ansehen und xG gegen Tore über mehr Spiele "
                        + "vergleichen, bevor der Abschluss beurteilt wird.",
                "If the same chances were replayed ten times, about how many goals would "
                        + "you expect — and is the actual score inside that spread?",
                "Wenn dieselben Chancen zehnmal wiederholt würden, wie viele Tore würdest "
                        + "du ungefähr erwarten — und liegt das tatsächliche Ergebnis in "
                        + "dieser Streuung?",
                provenanceEn(sourceLabel, kind,
                        "provider xG summed over shots that carry one; Trequo does not "
                                + "re-model shots or invent xG for shots without it"),
                provenanceDe(sourceLabel, kind,
                        "Anbieter-xG, summiert über Schüsse, die eins tragen; Trequo "
                                + "modelliert keine Schüsse neu und erfindet kein xG für "
                                + "Schüsse ohne Wert"));
    }

    // ------------------------------------------------------------------ xA

    /** xA/xAG read, wrapping {@link ExpectedAssists}' own guided text. */
    static Explanation xa(ExpectedAssists.Result result, String sourceLabel, DataKind kind) {
        if (result == null) {
            return refusal("xa",
                    "No xA result was computed for this data.",
                    "Für diese Daten wurde kein xA-Ergebnis berechnet.",
                    sourceLabel, kind,
                    "xA = provider xG of shots assisted via explicit key-pass linkage",
                    "xA = Anbieter-xG der über explizite Schlüsselpass-Verknüpfung "
                            + "assistierten Schüsse");
        }
        String[] en = result.guidedEn();
        String[] de = result.guidedDe();
        String sampleEn = "n=" + result.credited + " credited key passes of " + result.shots
                + " shots; linkage coverage "
                + AnalysisConfidence.percent(result.linkageCoverage)
                + " of shots carrying a key-pass id (" + result.noKeyPass
                + " shots had no key pass recorded, " + result.unresolved
                + " links did not resolve in this file). Reliability " + result.gradeLabel
                + " (credited count and linkage coverage only).";
        String sampleDe = "n=" + result.credited + " gutgeschriebene Schlüsselpässe bei "
                + result.shots + " Schüssen; Verknüpfungsabdeckung "
                + AnalysisConfidence.percent(result.linkageCoverage)
                + " der Schüsse mit Schlüsselpass-ID (" + result.noKeyPass
                + " Schüsse ohne erfassten Schlüsselpass, " + result.unresolved
                + " Verknüpfungen ließen sich in dieser Datei nicht auflösen). "
                + "Zuverlässigkeit " + gradeLabelDe(result.gradeLabel)
                + " (nur gutgeschriebene Zahl und Verknüpfungsabdeckung).";
        return new Explanation("xa",
                stripPrefix(en[0], "Means: "), stripPrefix(de[0], "Bedeutung: "),
                stripPrefix(en[1], "Does not prove: "), stripPrefix(de[1], "Beweist nicht: "),
                sampleEn, sampleDe,
                stripPrefix(en[2], "Next check: "), stripPrefix(de[2], "Nächste Prüfung: "),
                "Which of this player's passes created no shot — and therefore earned 0 "
                        + "here — before you call the xA line their creativity?",
                "Welche Pässe dieses Spielers kreierten keinen Schuss — und erhielten hier "
                        + "daher 0 —, bevor du die xA-Zeile seine Kreativität nennst?",
                provenanceEn(sourceLabel, kind,
                        "Trequo-computed from explicit shot key-pass linkage only; passes "
                                + "are never paired with shots by order or proximity, and "
                                + "this is not a pass-level xA model"),
                provenanceDe(sourceLabel, kind,
                        "von Trequo nur aus expliziter Schlüsselpass-Verknüpfung berechnet; "
                                + "Pässe werden nie nach Reihenfolge oder Nähe mit Schüssen "
                                + "gepaart, und dies ist kein passbezogenes xA-Modell"));
    }

    // ---------------------------------------------------------------- PPDA

    /**
     * PPDA read for Trequo's definition (see {@link StatsBombAnalysis#ppda}):
     * opponent passes starting in the final 60% per defensive action
     * (Duel, Interception, Ball Recovery, Clearance, Foul Committed) in
     * the same zone. Pressure events are not in the denominator — the
     * explainer says so, because other PPDA definitions count them and
     * the numbers are then not comparable. A ratio of two counts has no
     * Wilson interval; instead the read states a labelled sensitivity:
     * what one more or one fewer defensive action would do to the value.
     */
    static Explanation ppda(String label, int opponentPasses, int defensiveActions,
                            String sourceLabel, DataKind kind) {
        String name = clean(label, "This team");
        int opp = Math.max(0, opponentPasses);
        int actions = Math.max(0, defensiveActions);
        String definitionEn = "Trequo-computed: opponent passes starting in their own "
                + "defensive 60% divided by defensive actions (Duel, Interception, Ball Recovery, "
                + "Clearance, Foul Committed) in the same zone; Pressure events are not "
                + "counted, so this PPDA is not comparable with definitions that count them";
        String definitionDe = "von Trequo berechnet: Gegnerpässe mit Start in ihren eigenen "
                + "defensiven 60% geteilt durch Defensivaktionen (Zweikampf, Abfangen, Balleroberung, "
                + "Klärung, begangenes Foul) in derselben Zone; Pressure-Ereignisse zählen "
                + "nicht mit, also ist dieses PPDA nicht mit Definitionen vergleichbar, "
                + "die sie mitzählen";
        if (actions == 0) {
            return refused(new Explanation("ppda",
                    name + " made no defensive action in the final 60% in this data, so "
                            + "there is no PPDA to read (" + opp + " opponent passes there).",
                    name + " hatte in diesen Daten keine Defensivaktion in den letzten 60%, "
                            + "also gibt es kein PPDA zu lesen (" + opp + " Gegnerpässe dort).",
                    "that " + name + " did not press; pressing that forces a long ball or a "
                            + "mistake without a recorded defensive action is invisible here, "
                            + "and a trimmed file may simply not contain the actions.",
                    "dass " + name + " nicht gepresst hat; Pressing, das einen langen Ball "
                            + "oder einen Fehler ohne erfasste Defensivaktion erzwingt, ist "
                            + "hier unsichtbar, und eine gekürzte Datei enthält die Aktionen "
                            + "vielleicht einfach nicht.",
                    "n=0 defensive actions (the denominator); reliability insufficient. "
                            + "A ratio with no denominator is refused, not shown as zero.",
                    "n=0 Defensivaktionen (der Nenner); Zuverlässigkeit unzureichend. "
                            + "Ein Verhältnis ohne Nenner wird verweigert, nicht als null gezeigt.",
                    "check whether this file is the full match or a trimmed sample, and "
                            + "watch the opponent's build-up before reading a press from it.",
                    "prüfen, ob diese Datei das ganze Spiel oder ein gekürztes Sample ist, "
                            + "und den gegnerischen Aufbau ansehen, bevor daraus ein Pressing "
                            + "gelesen wird.",
                    "What would the press have to do to show up in this number at all?",
                    "Was müsste das Pressing tun, um in dieser Zahl überhaupt aufzutauchen?",
                    provenanceEn(sourceLabel, kind, definitionEn),
                    provenanceDe(sourceLabel, kind, definitionDe)));
        }
        double value = (double) opp / actions;
        double oneMore = (double) opp / (actions + 1);
        String sensitivityEn = actions > 1
                ? "one more defensive action would read " + num1(oneMore) + ", one fewer "
                        + num1((double) opp / (actions - 1))
                : "one more defensive action would read " + num1(oneMore)
                        + "; one fewer leaves no denominator at all";
        String sensitivityDe = actions > 1
                ? "eine Defensivaktion mehr ergäbe " + num1(oneMore) + ", eine weniger "
                        + num1((double) opp / (actions - 1))
                : "eine Defensivaktion mehr ergäbe " + num1(oneMore)
                        + "; eine weniger ließe gar keinen Nenner";
        String readableEn = actions < 15
                ? " Only " + actions + " defensive actions — below the 15-action floor, "
                        + "too few to read a press from." : "";
        String readableDe = actions < 15
                ? " Nur " + actions + " Defensivaktionen — unter der Schwelle von 15, "
                        + "zu wenige, um daraus ein Pressing zu lesen." : "";
        return new Explanation("ppda",
                name + " allowed " + opp + " opponent passes per " + actions
                        + " defensive actions in the final 60% — PPDA " + num1(value)
                        + ". Lower means the opponent completed fewer passes there before "
                        + "a defensive action; it is a press-intensity proxy, not a "
                        + "press-quality grade." + readableEn,
                name + " ließ " + opp + " Gegnerpässe pro " + actions
                        + " Defensivaktionen in den letzten 60% zu — PPDA " + num1(value)
                        + ". Niedriger heißt: Der Gegner spielte dort weniger Pässe, bevor "
                        + "eine Defensivaktion kam; es ist ein Näherungswert für "
                        + "Pressingintensität, keine Note für Pressingqualität." + readableDe,
                "that the press worked, caused turnovers, or was well organised. PPDA "
                        + "moves with how much of the ball the opponent had, how they chose "
                        + "to build up (a team going long gives few passes to count), the "
                        + "score and the minute; off-ball compactness and cover shadows "
                        + "are not in event data at all.",
                "dass das Pressing wirkte, Ballgewinne verursachte oder gut organisiert "
                        + "war. PPDA bewegt sich mit dem Ballbesitz des Gegners, seiner "
                        + "Aufbauwahl (wer lang spielt, gibt wenige Pässe zu zählen), dem "
                        + "Spielstand und der Minute; Kompaktheit ohne Ball und "
                        + "Deckungsschatten stehen in Ereignisdaten gar nicht.",
                "denominator n=" + actions + " defensive actions, numerator " + opp
                        + " opponent passes; reliability "
                        + AnalysisConfidence.grade(actions, Double.NaN).label
                        + " (denominator size only, coverage unknown). No interval is "
                        + "claimed for a ratio of two counts; sensitivity instead: "
                        + sensitivityEn + ".",
                "Nenner n=" + actions + " Defensivaktionen, Zähler " + opp
                        + " Gegnerpässe; Zuverlässigkeit "
                        + gradeDe(AnalysisConfidence.grade(actions, Double.NaN))
                        + " (nur Nennergröße, Abdeckung unbekannt). Für ein Verhältnis "
                        + "zweier Zählungen wird kein Intervall behauptet; stattdessen "
                        + "Sensitivität: " + sensitivityDe + ".",
                "split PPDA by score state and by opponent build-up type, compare it with "
                        + "pressures and high turnovers, and watch two or three pressing "
                        + "sequences before changing the press.",
                "PPDA nach Spielstand und gegnerischer Aufbauart trennen, mit Pressures "
                        + "und hohen Ballgewinnen vergleichen und zwei oder drei "
                        + "Pressingsequenzen ansehen, bevor das Pressing geändert wird.",
                "How much of this PPDA is the opponent's choice to play short or long, "
                        + "rather than your press?",
                "Wie viel von diesem PPDA ist die gegnerische Wahl, kurz oder lang zu "
                        + "spielen, statt dein Pressing?",
                provenanceEn(sourceLabel, kind, definitionEn),
                provenanceDe(sourceLabel, kind, definitionDe));
    }

    // ----------------------------------------------------------- progression

    /**
     * Progression read. Trequo's definition: a pass or carry whose end is
     * at least 10 units (StatsBomb 120x80 space) closer to goal than its
     * start. Counts alone invite over-reading, so the read always carries
     * the denominator: progressive passes as a share of located passes
     * with a Wilson interval, and progressive carries as a share of
     * located carries. Passes and carries are never merged into one
     * share — they have different opportunities to progress. Passes with
     * no recorded end location cannot be judged progressive and are
     * counted separately, never silently treated as non-progressive
     * evidence about the player.
     */
    static Explanation progression(String label, int progressivePasses, int locatedPasses,
                                   int passesMissingEnd, int progressiveCarries,
                                   int locatedCarries, String sourceLabel, DataKind kind) {
        String name = clean(label, "This team");
        int progP = clampCount(progressivePasses, locatedPasses);
        int locP = Math.max(0, locatedPasses);
        int missingEnd = Math.max(0, Math.min(locP, passesMissingEnd));
        int progC = clampCount(progressiveCarries, locatedCarries);
        int locC = Math.max(0, locatedCarries);
        String definitionEn = "Trequo-computed (D-12 definition): a completed pass or "
                + "carry starting outside the defensive 40% counts as progressive when it "
                + "moves at least 10 yards closer to goal, or into the penalty box; "
                + "incomplete passes never count";
        String definitionDe = "von Trequo berechnet (Definition D-12): Ein abgeschlossener "
                + "Pass oder Lauf außerhalb der defensiven 40 % zählt als progressiv, wenn "
                + "er mindestens 10 Yards näher ans Tor führt oder in den Strafraum; "
                + "unvollständige Pässe zählen nie";
        if (locP == 0 && locC == 0) {
            return refused(new Explanation("progression",
                    name + " has no located passes or carries in this data, so there is "
                            + "no progression to read.",
                    name + " hat in diesen Daten keine verorteten Pässe oder Läufe, also "
                            + "gibt es keine Progression zu lesen.",
                    "that " + name + " never progressed the ball; unlocated or unrecorded "
                            + "actions are invisible here, not absent from the match.",
                    "dass " + name + " den Ball nie voranbrachte; nicht verortete oder "
                            + "nicht erfasste Aktionen sind hier unsichtbar, nicht im Spiel "
                            + "abwesend.",
                    "n=0 located passes and n=0 located carries; reliability insufficient.",
                    "n=0 verortete Pässe und n=0 verortete Läufe; Zuverlässigkeit "
                            + "unzureichend.",
                    "import the full event file with locations, then read progression again.",
                    "die vollständige Ereignisdatei mit Positionen importieren, dann "
                            + "Progression erneut lesen.",
                    "What data would have to exist before this number could move at all?",
                    "Welche Daten müssten existieren, bevor sich diese Zahl überhaupt "
                            + "bewegen könnte?",
                    provenanceEn(sourceLabel, kind, definitionEn),
                    provenanceDe(sourceLabel, kind, definitionDe)));
        }
        AnalysisConfidence.Interval passShare = AnalysisConfidence.wilson(progP, locP);
        AnalysisConfidence.Interval carryShare = AnalysisConfidence.wilson(progC, locC);
        String passEn = locP == 0 ? "no located passes"
                : progP + " of " + locP + " located passes were progressive ("
                        + AnalysisConfidence.percent(passShare.estimate)
                        + "; approx. 95% Wilson interval "
                        + AnalysisConfidence.percent(passShare.low) + "-"
                        + AnalysisConfidence.percent(passShare.high) + ")";
        String carryEn = locC == 0 ? "no located carries"
                : progC + " of " + locC + " located carries were progressive ("
                        + AnalysisConfidence.percent(carryShare.estimate)
                        + "; approx. 95% Wilson interval "
                        + AnalysisConfidence.percent(carryShare.low) + "-"
                        + AnalysisConfidence.percent(carryShare.high) + ")";
        String passDe = locP == 0 ? "keine verorteten Pässe"
                : progP + " von " + locP + " verorteten Pässen waren progressiv ("
                        + AnalysisConfidence.percent(passShare.estimate)
                        + "; ca. 95%-Wilson-Intervall "
                        + AnalysisConfidence.percent(passShare.low) + "-"
                        + AnalysisConfidence.percent(passShare.high) + ")";
        String carryDe = locC == 0 ? "keine verorteten Läufe"
                : progC + " von " + locC + " verorteten Läufen waren progressiv ("
                        + AnalysisConfidence.percent(carryShare.estimate)
                        + "; ca. 95%-Wilson-Intervall "
                        + AnalysisConfidence.percent(carryShare.low) + "-"
                        + AnalysisConfidence.percent(carryShare.high) + ")";
        double passCoverage = locP == 0 ? Double.NaN
                : (double) (locP - missingEnd) / locP;
        return new Explanation("progression",
                name + ": " + passEn + "; " + carryEn + ". Passes and carries are read "
                        + "separately because they have different chances to progress; "
                        + "there is no honest single progression share.",
                name + ": " + passDe + "; " + carryDe + ". Pässe und Läufe werden "
                        + "getrennt gelesen, weil sie unterschiedliche Chancen zur "
                        + "Progression haben; einen ehrlichen einzigen Progressionsanteil "
                        + "gibt es nicht.",
                "that progression was valuable, penetrative or well chosen. A 10-unit "
                        + "gain in your own third against a set block and a 10-unit gain "
                        + "through the last line count the same here; the metric says "
                        + "nothing about what the receiver faced next, and off-ball runs "
                        + "that created the lane are not in event data.",
                "dass die Progression wertvoll, durchdringend oder gut gewählt war. "
                        + "10 Einheiten Gewinn im eigenen Drittel gegen einen gesetzten "
                        + "Block und 10 Einheiten durch die letzte Linie zählen hier gleich; "
                        + "die Kennzahl sagt nichts darüber, was der Empfänger als Nächstes "
                        + "vor sich hatte, und Läufe ohne Ball, die die Gasse öffneten, "
                        + "stehen nicht in Ereignisdaten.",
                "denominators n=" + locP + " located passes and n=" + locC
                        + " located carries"
                        + (missingEnd > 0 ? "; " + missingEnd + " located passes have no "
                                + "recorded end location and cannot be judged progressive "
                                + "(pass-end coverage "
                                + AnalysisConfidence.percent(passCoverage) + ")" : "")
                        + "; reliability (passes) "
                        + AnalysisConfidence.grade(locP, passCoverage).label
                        + ", (carries) "
                        + AnalysisConfidence.grade(locC, Double.NaN).label
                        + ". Raw counts without these denominators, minutes or possession "
                        + "share are not comparable between players or matches.",
                "Nenner n=" + locP + " verortete Pässe und n=" + locC
                        + " verortete Läufe"
                        + (missingEnd > 0 ? "; " + missingEnd + " verortete Pässe haben "
                                + "keine erfasste Endposition und können nicht als "
                                + "progressiv beurteilt werden (Abdeckung der Passenden "
                                + AnalysisConfidence.percent(passCoverage) + ")" : "")
                        + "; Zuverlässigkeit (Pässe) "
                        + gradeDe(AnalysisConfidence.grade(locP, passCoverage))
                        + ", (Läufe) "
                        + gradeDe(AnalysisConfidence.grade(locC, Double.NaN))
                        + ". Rohe Zählungen ohne diese Nenner, Minuten oder Ballbesitzanteil "
                        + "sind zwischen Spielern oder Spielen nicht vergleichbar.",
                "split progression by pitch zone and by whether it broke a line, read it "
                        + "per 90 and per possession share, and watch the progressive "
                        + "actions that led nowhere before praising the count.",
                "Progression nach Feldzone trennen und danach, ob sie eine Linie "
                        + "durchbrach, pro 90 und pro Ballbesitzanteil lesen und die "
                        + "progressiven Aktionen ansehen, die ins Nichts führten, bevor "
                        + "die Zählung gelobt wird.",
                "Where on the pitch did the progression happen, and what did the receiver "
                        + "face next?",
                "Wo auf dem Feld geschah die Progression, und was hatte der Empfänger "
                        + "als Nächstes vor sich?",
                provenanceEn(sourceLabel, kind, definitionEn),
                provenanceDe(sourceLabel, kind, definitionDe));
    }

    // ------------------------------------------------------------- benchmark

    /**
     * Benchmark-percentile read, wrapping {@link BenchmarkDistribution}'s
     * own guided text and adding what it leaves out: who was excluded
     * from the cohort and why, so the rank's denominator is auditable.
     */
    static Explanation benchmark(BenchmarkDistribution.Result result,
                                 String sourceLabel, DataKind kind) {
        if (result == null) {
            return refusal("benchmark",
                    "No benchmark was computed for this data.",
                    "Für diese Daten wurde kein Benchmark berechnet.",
                    sourceLabel, kind,
                    "mid-rank percentile against a stated cohort",
                    "Mid-Rank-Perzentil gegenüber einer benannten Vergleichsgruppe");
        }
        String[] en = result.guidedEn();
        String[] de = result.guidedDe();
        String sampleEn = "cohort n=" + result.n + " usable of " + result.supplied
                + " supplied (coverage " + AnalysisConfidence.percent(result.coverage)
                + "; excluded: " + result.excludedMissing + " missing/non-finite, "
                + result.excludedExposure + " below the exposure floor). Reliability "
                + result.gradeLabel + ". The rank interval covers cohort sampling only "
                + "— not coding error, opponent strength or role differences.";
        String sampleDe = "Vergleichsgruppe n=" + result.n + " nutzbar von "
                + result.supplied + " geliefert (Abdeckung "
                + AnalysisConfidence.percent(result.coverage) + "; ausgeschlossen: "
                + result.excludedMissing + " fehlend/nicht endlich, "
                + result.excludedExposure + " unter der Einsatzschwelle). "
                + "Zuverlässigkeit " + gradeLabelDe(result.gradeLabel)
                + ". Das Rangintervall deckt nur die Auswahl der Vergleichsgruppe — "
                + "nicht Kodierfehler, Gegnerstärke oder Rollenunterschiede.";
        return new Explanation("benchmark",
                stripPrefix(en[0], "Means: "), stripPrefix(de[0], "Bedeutung: "),
                stripPrefix(en[1], "Does not prove: "), stripPrefix(de[1], "Beweist nicht: "),
                sampleEn, sampleDe,
                stripPrefix(en[2], "Next check: "), stripPrefix(de[2], "Nächste Prüfung: "),
                "Compared with whom, in which role and competition — and would the rank "
                        + "survive a stronger cohort?",
                "Verglichen mit wem, in welcher Rolle und welchem Wettbewerb — und "
                        + "würde der Rang eine stärkere Vergleichsgruppe überstehen?",
                provenanceEn(sourceLabel, kind,
                        "mid-rank percentile against the stated cohort only; the cohort is "
                                + "caller-supplied and never invented, and fewer than "
                                + BenchmarkDistribution.MIN_COHORT
                                + " usable entries is a refusal, not a rank"),
                provenanceDe(sourceLabel, kind,
                        "Mid-Rank-Perzentil nur gegenüber der benannten Vergleichsgruppe; "
                                + "die Gruppe wird vom Aufrufer geliefert und nie erfunden, "
                                + "und weniger als " + BenchmarkDistribution.MIN_COHORT
                                + " nutzbare Einträge sind eine Verweigerung, kein Rang"));
    }


    // ------------------------------------------------- xT / VAEP / tilt / speed
    // Bodies live in MetricExplainerMore (god-file split); signatures here
    // are unchanged so callers and tests do not move.

    static Explanation xt(String label, double teamXt, int actions,
                          boolean fitAvailable, int fitActions, int fitShots,
                          int fitMatches, String unavailableReason,
                          String sourceLabel, DataKind kind) {
        return MetricExplainerMore.xt(label, teamXt, actions, fitAvailable,
                fitActions, fitShots, fitMatches, unavailableReason,
                sourceLabel, kind);
    }

    static Explanation vaep(VaepModel.Report report, String sourceLabel, DataKind kind) {
        return MetricExplainerMore.vaep(report, sourceLabel, kind);
    }

    static Explanation fieldTilt(String label, int teamFinalThirdPasses,
                                 int opponentFinalThirdPasses,
                                 String sourceLabel, DataKind kind) {
        return MetricExplainerMore.fieldTilt(label, teamFinalThirdPasses,
                opponentFinalThirdPasses, sourceLabel, kind);
    }

    static Explanation trackingSpeed(String label, double peakSpeedMps,
                                     double distanceM, int framesObserved,
                                     int framesTotal, double fps,
                                     String sourceLabel, DataKind kind) {
        return MetricExplainerMore.trackingSpeed(label, peakSpeedMps,
                distanceM, framesObserved, framesTotal, fps, sourceLabel, kind);
    }


    // Extra explainers (MetricExplainerExtra, Phase 4 elite).
    static Explanation xpass(String l,int p,int c,double e,boolean f,int m,double h,double b,String s,DataKind k){return MetricExplainerExtra.xpass(l,p,c,e,f,m,h,b,s,k);}
    static Explanation winProbability(String h,String a,double ph,double pd,double pa,int hm,int am,int cm,double cl,double bl,String s,DataKind k){return MetricExplainerExtra.winProbability(h,a,ph,pd,pa,hm,am,cm,cl,bl,s,k);}
    static Explanation per90(String l,String en,String de,double t,double m,double cm,int cs,String s,DataKind k){return MetricExplainerExtra.per90(l,en,de,t,m,cm,cs,s,k);}
    static Explanation setPieceValue(String l,int d,double x,int sh,int bd,double bx,String s,DataKind k){return MetricExplainerExtra.setPieceValue(l,d,x,sh,bd,bx,s,k);}
    static Explanation sequences(String l,int q,int ft,int bx,int sh,String s,DataKind k){return MetricExplainerExtra.sequences(l,q,ft,bx,sh,s,k);}
    static Explanation loadRatio(String l,double r,int d,String s,DataKind k){return MetricExplainerExtra.loadRatio(l,r,d,s,k);}

    /** Every metric id this explainer can render, in guide order. */
    static java.util.List<String> metricIds() {
        return java.util.Collections.unmodifiableList(java.util.Arrays.asList(
                "xg", "xa", "ppda", "progression", "benchmark",
                "xt", "vaep", "field-tilt", "tracking-speed",
                "counts", "network", "sequences", "xpass",
                "win-probability", "per-90", "set-piece-value",
                "load-ratio"));
    }

    // Tracking explainers (MetricExplainerTracking, partial #5): every
    // tracking-stack metric id with a six-part read. metricIds() above
    // stays the 17-id Analyse-guide list; tracking reads register here
    // so the guide surface and its exact-list tests do not silently
    // gain tracking cards with no tracking data behind them.
    static java.util.List<String> trackingMetricIds() {
        return MetricExplainerTracking.trackingMetricIds();
    }

    /** Hub ids plus tracking ids (tracking-speed counted once). */
    static java.util.List<String> allMetricIds() {
        java.util.List<String> ids = new java.util.ArrayList<>(metricIds());
        for (String id : MetricExplainerTracking.newTrackingMetricIds()) {
            if (!ids.contains(id)) ids.add(id);
        }
        return java.util.Collections.unmodifiableList(ids);
    }

    static Explanation trackingExplanation(String metricId, String label,
            String valueEn, String valueDe, int observed, int total,
            String sourceLabel, DataKind kind) {
        return MetricExplainerTracking.explain(metricId, label, valueEn,
                valueDe, observed, total, sourceLabel, kind);
    }

    // --------------------------------------------------------------- helpers

    private static Explanation refusal(String metricId, String meansEn, String meansDe,
                                       String sourceLabel, DataKind kind,
                                       String definitionEn, String definitionDe) {
        return refused(new Explanation(metricId, meansEn, meansDe,
                "anything about quality; an uncomputed metric is not a zero.",
                "irgendetwas über Qualität; eine nicht berechnete Kennzahl ist keine Null.",
                "n=0 for this read; reliability insufficient.",
                "n=0 für diese Lesart; Zuverlässigkeit unzureichend.",
                "compute the metric from data that carries what it needs, then read it.",
                "die Kennzahl aus Daten berechnen, die enthalten, was sie braucht, "
                        + "dann sie lesen.",
                "What would this number need before it could say anything?",
                "Was bräuchte diese Zahl, bevor sie irgendetwas sagen könnte?",
                provenanceEn(sourceLabel, kind, definitionEn),
                provenanceDe(sourceLabel, kind, definitionDe)));
    }

    /** Marks an explanation as an engine refusal, counts and all. */
    static Explanation refused(Explanation e) {
        e.refused = true;
        return e;
    }

    static String provenanceEn(String sourceLabel, DataKind kind, String definition) {
        return "source: " + clean(sourceLabel, "not recorded with this number")
                + "; " + (kind == null ? DataKind.UNKNOWN : kind).caveatEn
                + "; definition: " + definition + ".";
    }

    static String provenanceDe(String sourceLabel, DataKind kind, String definition) {
        return "Quelle: " + clean(sourceLabel, "zu dieser Zahl nicht festgehalten")
                + "; " + (kind == null ? DataKind.UNKNOWN : kind).caveatDe
                + "; Definition: " + definition + ".";
    }

    static String gradeDe(AnalysisConfidence.Grade grade) {
        return gradeLabelDe(grade == null ? "" : grade.label);
    }

    private static String gradeLabelDe(String label) {
        if ("high".equals(label)) return "hoch";
        if ("moderate".equals(label)) return "mittel";
        if ("low".equals(label)) return "niedrig";
        if ("very low".equals(label)) return "sehr niedrig";
        return "unzureichend";
    }

    private static int clampCount(int count, int denominator) {
        return Math.max(0, Math.min(Math.max(0, denominator), count));
    }

    static String clean(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value.trim();
    }

    static String stripPrefix(String value, String prefix) {
        String v = value == null ? "" : value;
        return v.startsWith(prefix) ? v.substring(prefix.length()) : v;
    }

    static String num(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    static String num1(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }
}
