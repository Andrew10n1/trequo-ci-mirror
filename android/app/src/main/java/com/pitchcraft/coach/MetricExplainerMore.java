package com.pitchcraft.coach;

/**
 * Second half of {@link MetricExplainer} (split 22 Dec 2026 so neither
 * file is a god file): the xT, VAEP, field-tilt and tracking-speed
 * six-part guided reads. Same honesty rules, same shared helpers —
 * {@code MetricExplainer} keeps one-line delegators with the original
 * signatures, so callers and tests are unchanged. Pure Java, no Android
 * classes. English and German carry the same claims; neither adds one.
 */
final class MetricExplainerMore {

    private MetricExplainerMore() {
    }

    // -------------------------------------------------------------------- xT

    /**
     * Expected-threat read. Inputs are the fit's own counts so a refusal
     * (grid below the fit floor) passes through with them, never as a
     * zero. xT values locations, not decisions: the read says so.
     */
    static MetricExplainer.Explanation xt(String label, double teamXt, int actions,
                          boolean fitAvailable, int fitActions, int fitShots,
                          int fitMatches, String unavailableReason,
                          String sourceLabel, MetricExplainer.DataKind kind) {
        String name = MetricExplainer.clean(label, "This team");
        String definitionEn = "Trequo-computed xT: each located pass/carry is credited "
                + "with the change in zone value (12x8 grid fitted on located actions; "
                + "shot zones valued by provider xG)";
        String definitionDe = "von Trequo berechnetes xT: Jeder verortete Pass/Lauf "
                + "erhält die Änderung des Zonenwerts gutgeschrieben (12x8-Raster, "
                + "angepasst an verortete Aktionen; Schusszonen über Anbieter-xG bewertet)";
        if (!fitAvailable) {
            return MetricExplainer.refused(new MetricExplainer.Explanation("xt",
                    name + " has no xT reading: the grid could not be fitted ("
                            + fitActions + " located actions, " + fitShots
                            + " xG shots). " + MetricExplainer.clean(unavailableReason, ""),
                    name + " hat keine xT-Lesart: Das Raster ließ sich nicht anpassen ("
                            + fitActions + " verortete Aktionen, " + fitShots
                            + " xG-Schüsse). " + MetricExplainer.clean(unavailableReason, ""),
                    "that " + name + " created no threat; an unfitted grid is a "
                            + "refusal, not a zero.",
                    "dass " + name + " keine Gefahr erzeugte; ein nicht angepasstes "
                            + "Raster ist eine Verweigerung, keine Null.",
                    "fit n=" + fitActions + " located actions and n=" + fitShots
                            + " xG shots across " + Math.max(0, fitMatches)
                            + " match(es); reliability insufficient below the fit floor.",
                    "Anpassung n=" + fitActions + " verortete Aktionen und n=" + fitShots
                            + " xG-Schüsse über " + Math.max(0, fitMatches)
                            + " Spiel(e); Zuverlässigkeit unter der Anpassungsschwelle "
                            + "unzureichend.",
                    "import more full matches so the grid can be fitted, then read xT.",
                    "mehr vollständige Spiele importieren, damit das Raster angepasst "
                            + "werden kann, dann xT lesen.",
                    "What would the grid need before any xT number could mean anything?",
                    "Was bräuchte das Raster, bevor eine xT-Zahl etwas bedeuten könnte?",
                    MetricExplainer.provenanceEn(sourceLabel, kind, definitionEn),
                    MetricExplainer.provenanceDe(sourceLabel, kind, definitionDe)));
        }
        String scopeEn = fitMatches > 1
                ? "grid pooled across " + fitMatches + " imported matches"
                : "grid fitted in-sample on this one match — descriptive only, "
                        + "not comparable across matches";
        String scopeDe = fitMatches > 1
                ? "Raster über " + fitMatches + " importierte Spiele gepoolt"
                : "Raster in-sample an diesem einen Spiel angepasst — nur "
                        + "beschreibend, nicht über Spiele vergleichbar";
        return new MetricExplainer.Explanation("xt",
                name + " moved the ball into more valuable zones for " + MetricExplainer.num(teamXt)
                        + " xT over " + Math.max(0, actions) + " valued actions (" + scopeEn + ").",
                name + " brachte den Ball für " + MetricExplainer.num(teamXt) + " xT über "
                        + Math.max(0, actions) + " bewertete Aktionen in wertvollere "
                        + "Zonen (" + scopeDe + ").",
                "that the moves were well chosen or penetrative. xT prices the "
                        + "location a pass reaches, not the pressure, the receiver's "
                        + "body shape or what happened next; a sideways pass into a "
                        + "valuable zone against a set block and a line-breaking pass "
                        + "can earn the same credit, and off-ball runs that opened "
                        + "the lane earn none in event data.",
                "dass die Aktionen gut gewählt oder durchdringend waren. xT bepreist "
                        + "den Ort, den ein Pass erreicht, nicht den Druck, die "
                        + "Körperstellung des Empfängers oder was danach geschah; ein "
                        + "Querpass in eine wertvolle Zone gegen einen gesetzten Block "
                        + "und ein linienbrechender Pass können gleich zählen, und Läufe "
                        + "ohne Ball, die die Gasse öffneten, erhalten in Ereignisdaten "
                        + "keine Gutschrift.",
                "fit n=" + fitActions + " located actions, n=" + fitShots + " xG shots, "
                        + Math.max(0, fitMatches) + " match(es); team actions n="
                        + Math.max(0, actions) + ". Reliability "
                        + AnalysisConfidence.grade(Math.max(0, actions), Double.NaN).label
                        + " (action count only). No interval is claimed for a grid "
                        + "total; compare per 90 and per possession share, not raw totals.",
                "Anpassung n=" + fitActions + " verortete Aktionen, n=" + fitShots
                        + " xG-Schüsse, " + Math.max(0, fitMatches) + " Spiel(e); "
                        + "Teamaktionen n=" + Math.max(0, actions) + ". Zuverlässigkeit "
                        + MetricExplainer.gradeDe(AnalysisConfidence.grade(Math.max(0, actions), Double.NaN))
                        + " (nur Aktionszahl). Für eine Rastersumme wird kein Intervall "
                        + "behauptet; pro 90 und pro Ballbesitzanteil vergleichen, nicht "
                        + "rohe Summen.",
                "watch the highest-xT passes and the ones that led nowhere, and read "
                        + "xT beside xG: territory gained is not chances created.",
                "die Pässe mit dem höchsten xT und die, die ins Nichts führten, "
                        + "ansehen und xT neben xG lesen: gewonnener Raum ist keine "
                        + "kreierte Chance.",
                "Did the valuable zone actually become a chance — or did the attack "
                        + "die there?",
                "Wurde aus der wertvollen Zone wirklich eine Chance — oder starb der "
                        + "Angriff dort?",
                MetricExplainer.provenanceEn(sourceLabel, kind, definitionEn),
                MetricExplainer.provenanceDe(sourceLabel, kind, definitionDe));
    }

    // ------------------------------------------------------------------ VAEP

    /**
     * VAEP-style action-value read, wrapping {@link VaepModel.Report}'s own
     * guided text. An invalid report is a refusal with its counts
     * (supplied/excluded/coverage), never a ranking.
     */
    static MetricExplainer.Explanation vaep(VaepModel.Report report, String sourceLabel, MetricExplainer.DataKind kind) {
        String definitionEn = "VAEP-style value: change in scoring-minus-conceding "
                + "probability over the next " + VaepModel.K_ACTIONS + " actions; "
                + VaepModel.LABEL_EN + " unless a local pool fit earned adoption "
                + "on held-out matches (the report states which; 6 pooled matches "
                + "is a fitting minimum, not validation); ordinal bands only, "
                + "no decimal rank";
        String definitionDe = "VAEP-artiger Wert: Änderung der Tor-minus-Gegentor-"
                + "Wahrscheinlichkeit über die nächsten " + VaepModel.K_ACTIONS
                + " Aktionen; " + VaepModel.LABEL_DE + ", außer eine lokale "
                + "Pool-Anpassung hat sich die Übernahme an zurückgehaltenen Spielen "
                + "verdient (der Bericht sagt, was gilt; 6 gepoolte Spiele sind ein "
                + "Anpassungsminimum, keine Validierung); nur Rangbänder, keine "
                + "Dezimal-Rangliste";
        if (report == null || !report.valid) {
            int supplied = report == null ? 0 : report.supplied;
            int excluded = report == null ? 0 : report.excluded;
            return MetricExplainer.refused(new MetricExplainer.Explanation("vaep",
                    report == null ? "No VAEP result was computed for this data."
                            : report.reasonEn,
                    report == null ? "Für diese Daten wurde kein VAEP-Ergebnis berechnet."
                            : report.reasonDe,
                    "that any player was good or bad; too few convertible actions is "
                            + "a refusal, not a ranking.",
                    "dass irgendein Spieler gut oder schlecht war; zu wenige "
                            + "umwandelbare Aktionen sind eine Verweigerung, keine Rangliste.",
                    "supplied n=" + supplied + " events, excluded n=" + excluded
                            + "; reliability insufficient.",
                    "geliefert n=" + supplied + " Ereignisse, ausgeschlossen n=" + excluded
                            + "; Zuverlässigkeit unzureichend.",
                    "import the full match events, then value actions again.",
                    "die vollständigen Spielereignisse importieren, dann Aktionen erneut "
                            + "bewerten.",
                    "What data would have to exist before actions could be valued at all?",
                    "Welche Daten müssten existieren, bevor Aktionen überhaupt bewertet "
                            + "werden könnten?",
                    MetricExplainer.provenanceEn(sourceLabel, kind, definitionEn),
                    MetricExplainer.provenanceDe(sourceLabel, kind, definitionDe)));
        }
        String[] en = report.guidedEn();
        String[] de = report.guidedDe();
        String sampleEn = "n=" + report.converted + " valued actions of " + report.supplied
                + " supplied events (coverage "
                + AnalysisConfidence.percent(report.coverage) + "; excluded "
                + report.excluded + ": " + report.skippedNoLocation + " no location, "
                + report.skippedInvalidLocation
                + " invalidly located (never clamped), "
                + report.skippedUnknown + " unknown type, " + report.skippedNoTeam
                + " no team). Reliability "
                + AnalysisConfidence.grade(report.converted, report.coverage).label
                + " (converted count and coverage only)"
                + (report.contiguous ? "." : "; trimmed sample — states jump between "
                        + "non-adjacent actions, read as approximate.");
        String sampleDe = "n=" + report.converted + " bewertete Aktionen von "
                + report.supplied + " gelieferten Ereignissen (Abdeckung "
                + AnalysisConfidence.percent(report.coverage) + "; ausgeschlossen "
                + report.excluded + ": " + report.skippedNoLocation + " ohne Position, "
                + report.skippedInvalidLocation
                + " ung\u00fcltig verortet (nie geklemmt), "
                + report.skippedUnknown + " unbekannter Typ, " + report.skippedNoTeam
                + " ohne Team). Zuverlässigkeit "
                + MetricExplainer.gradeDe(AnalysisConfidence.grade(report.converted, report.coverage))
                + " (nur umgewandelte Zahl und Abdeckung)"
                + (report.contiguous ? "." : "; gekürztes Sample — Zustände springen "
                        + "zwischen nicht benachbarten Aktionen, als näherungsweise lesen.");
        return new MetricExplainer.Explanation("vaep",
                MetricExplainer.stripPrefix(en[0], "Means: "), MetricExplainer.stripPrefix(de[0], "Bedeutung: "),
                MetricExplainer.stripPrefix(en[1], "Does not prove: "), MetricExplainer.stripPrefix(de[1], "Beweist nicht: "),
                sampleEn, sampleDe,
                MetricExplainer.stripPrefix(en[2], "Next check: "), MetricExplainer.stripPrefix(de[2], "Nächste Prüfung: "),
                "Which valuable actions here were actually the receiver's run or a "
                        + "teammate's screen — work this number cannot see?",
                "Welche wertvollen Aktionen hier waren eigentlich der Lauf des "
                        + "Empfängers oder der Block eines Mitspielers — Arbeit, die diese "
                        + "Zahl nicht sehen kann?",
                MetricExplainer.provenanceEn(sourceLabel, kind, definitionEn),
                MetricExplainer.provenanceDe(sourceLabel, kind, definitionDe));
    }

    // ------------------------------------------------------------- field tilt

    /**
     * Field-tilt read for Trequo's event definition (share of final-third
     * passes, x &gt;= 80 in each team's attacking frame). Pass locations
     * only — never tracking territory, and the read says so.
     */
    static MetricExplainer.Explanation fieldTilt(String label, int teamFinalThirdPasses,
                                 int opponentFinalThirdPasses,
                                 String sourceLabel, MetricExplainer.DataKind kind) {
        String name = MetricExplainer.clean(label, "This team");
        int team = Math.max(0, teamFinalThirdPasses);
        int opp = Math.max(0, opponentFinalThirdPasses);
        int total = team + opp;
        String definitionEn = "Trequo-computed field tilt: this team's share of all "
                + "passes starting in the final third (x>=80, each team in its own "
                + "attacking frame); pass locations only, not tracking territory";
        String definitionDe = "von Trequo berechneter Field Tilt: Anteil dieses Teams "
                + "an allen Pässen mit Start im letzten Drittel (x>=80, jedes Team in "
                + "seinem Angriffsrahmen); nur Passpositionen, kein Tracking-Gebiet";
        if (total == 0) {
            return MetricExplainer.refused(new MetricExplainer.Explanation("field-tilt",
                    name + " has no field tilt to read: neither team has a final-third "
                            + "pass in this data (0 of 0).",
                    name + " hat keinen Field Tilt zu lesen: Kein Team hat in diesen "
                            + "Daten einen Pass im letzten Drittel (0 von 0).",
                    "that the game never reached either final third; a trimmed file "
                            + "may simply not contain those passes.",
                    "dass das Spiel nie ein letztes Drittel erreichte; eine gekürzte "
                            + "Datei enthält diese Pässe vielleicht einfach nicht.",
                    "n=0 final-third passes (the denominator); reliability "
                            + "insufficient. A share with no denominator is refused, "
                            + "not shown as 50%.",
                    "n=0 Pässe im letzten Drittel (der Nenner); Zuverlässigkeit "
                            + "unzureichend. Ein Anteil ohne Nenner wird verweigert, "
                            + "nicht als 50 % gezeigt.",
                    "check whether this file is the full match, then read tilt again.",
                    "prüfen, ob diese Datei das ganze Spiel ist, dann Tilt erneut lesen.",
                    "What passes would have to exist before tilt could move off 50%?",
                    "Welche Pässe müssten existieren, bevor sich Tilt von 50 % bewegen "
                            + "könnte?",
                    MetricExplainer.provenanceEn(sourceLabel, kind, definitionEn),
                    MetricExplainer.provenanceDe(sourceLabel, kind, definitionDe)));
        }
        AnalysisConfidence.Interval share = AnalysisConfidence.wilson(team, total);
        return new MetricExplainer.Explanation("field-tilt",
                name + " played " + team + " of " + total + " final-third passes — "
                        + "field tilt " + AnalysisConfidence.percent(share.estimate)
                        + " (50% is even; above it the game lived in the opponent's third).",
                name + " spielte " + team + " von " + total + " Pässen im letzten "
                        + "Drittel — Field Tilt "
                        + AnalysisConfidence.percent(share.estimate)
                        + " (50 % ist ausgeglichen; darüber lebte das Spiel im Drittel "
                        + "des Gegners).",
                "that " + name + " threatened, penetrated or controlled territory. "
                        + "Tilt counts where final-third passes started; sterile "
                        + "circulation outside the box and cutback territory count the "
                        + "same, a team defending a lead hands tilt away on purpose, "
                        + "and who controlled the space between events is not in event "
                        + "data at all.",
                "dass " + name + " gefährlich war, durchbrach oder Gebiet kontrollierte. "
                        + "Tilt zählt, wo Pässe im letzten Drittel starteten; steriles "
                        + "Zirkulieren vor dem Strafraum und Rückpass-Gebiet zählen "
                        + "gleich, ein Team mit Führung gibt Tilt absichtlich ab, und wer "
                        + "den Raum zwischen den Ereignissen kontrollierte, steht in "
                        + "Ereignisdaten gar nicht.",
                "denominator n=" + total + " final-third passes (" + team + " for, "
                        + opp + " against); approx. 95% Wilson interval "
                        + AnalysisConfidence.percent(share.low) + "-"
                        + AnalysisConfidence.percent(share.high) + ". Reliability "
                        + AnalysisConfidence.grade(total, Double.NaN).label
                        + " (denominator size only, coverage unknown).",
                "Nenner n=" + total + " Pässe im letzten Drittel (" + team + " dafür, "
                        + opp + " dagegen); ca. 95%-Wilson-Intervall "
                        + AnalysisConfidence.percent(share.low) + "-"
                        + AnalysisConfidence.percent(share.high) + ". Zuverlässigkeit "
                        + MetricExplainer.gradeDe(AnalysisConfidence.grade(total, Double.NaN))
                        + " (nur Nennergröße, Abdeckung unbekannt).",
                "read tilt beside xG and box entries, split by score state: territory "
                        + "without penetration is a different coaching problem from no "
                        + "territory at all.",
                "Tilt neben xG und Strafraum-Eintritten lesen, getrennt nach "
                        + "Spielstand: Gebiet ohne Durchbruch ist ein anderes "
                        + "Trainerproblem als gar kein Gebiet.",
                "Where in the final third did those passes start — wide and safe, or "
                        + "central and dangerous?",
                "Wo im letzten Drittel starteten diese Pässe — breit und sicher oder "
                        + "zentral und gefährlich?",
                MetricExplainer.provenanceEn(sourceLabel, kind, definitionEn),
                MetricExplainer.provenanceDe(sourceLabel, kind, definitionDe));
    }

    // ---------------------------------------------------------- tracking speed

    /**
     * Tracking speed/distance read. Speed is derived from positions over
     * time, so the read separates measured positions from detected
     * identity, states frame coverage, and treats off-camera absence as
     * absence of data — never as a slow player. Zero observed frames is
     * a refusal with counts.
     */
    static MetricExplainer.Explanation trackingSpeed(String label, double peakSpeedMps,
                                     double distanceM, int framesObserved,
                                     int framesTotal, double fps,
                                     String sourceLabel, MetricExplainer.DataKind kind) {
        String name = MetricExplainer.clean(label, "This player");
        int observed = Math.max(0, framesObserved);
        int total = Math.max(observed, framesTotal);
        String definitionEn = "derived from tracked positions over time (frame-to-frame "
                + "displacement at the stated frame rate); positions are measured, "
                + "player identity across frames is detected/tracked, and any "
                + "smoothing in the source is part of the number";
        String definitionDe = "aus getrackten Positionen über die Zeit abgeleitet "
                + "(Verschiebung von Bild zu Bild bei der genannten Bildrate); "
                + "Positionen sind gemessen, die Spieleridentität über Bilder ist "
                + "erkannt/getrackt, und jede Glättung der Quelle ist Teil der Zahl";
        if (observed == 0) {
            return MetricExplainer.refused(new MetricExplainer.Explanation("tracking-speed",
                    name + " has no speed or distance reading: 0 of " + total
                            + " frames observed this player.",
                    name + " hat keine Geschwindigkeits- oder Distanz-Lesart: 0 von "
                            + total + " Bildern haben diesen Spieler beobachtet.",
                    "that " + name + " stood still or covered no ground; off-camera "
                            + "or undetected is absence of data, not a slow player.",
                    "dass " + name + " stillstand oder keinen Weg zurücklegte; außerhalb "
                            + "des Bildes oder nicht erkannt ist fehlende Datenlage, kein "
                            + "langsamer Spieler.",
                    "n=0 observed frames of " + total + "; reliability insufficient. "
                            + "A speed with no observed frames is refused, not shown "
                            + "as zero.",
                    "n=0 beobachtete Bilder von " + total + "; Zuverlässigkeit "
                            + "unzureichend. Eine Geschwindigkeit ohne beobachtete Bilder "
                            + "wird verweigert, nicht als null gezeigt.",
                    "use a clip/frame range where this player is actually observed, "
                            + "then read speed again.",
                    "einen Clip/Bildbereich nutzen, in dem dieser Spieler wirklich "
                            + "beobachtet wird, dann Geschwindigkeit erneut lesen.",
                    "Where was this player while the camera could not see them?",
                    "Wo war dieser Spieler, während die Kamera ihn nicht sehen konnte?",
                    MetricExplainer.provenanceEn(sourceLabel, kind, definitionEn),
                    MetricExplainer.provenanceDe(sourceLabel, kind, definitionDe)));
        }
        double coverage = total == 0 ? Double.NaN : (double) observed / total;
        String rateEn = fps > 0 ? MetricExplainer.num1(fps) + " fps" : "frame rate not recorded";
        String rateDe = fps > 0 ? MetricExplainer.num1(fps) + " fps" : "Bildrate nicht festgehalten";
        return new MetricExplainer.Explanation("tracking-speed",
                name + ": peak speed " + MetricExplainer.num1(Math.max(0, peakSpeedMps)) + " m/s and "
                        + Math.round(Math.max(0, distanceM)) + " m covered over the "
                        + "observed frames (" + rateEn + ").",
                name + ": Spitzengeschwindigkeit " + MetricExplainer.num1(Math.max(0, peakSpeedMps))
                        + " m/s und " + Math.round(Math.max(0, distanceM))
                        + " m zurückgelegt über die beobachteten Bilder (" + rateDe + ").",
                "that " + name + " was effective, fit or well positioned. Speed says "
                        + "how fast, not whether the run was right; a peak can be one "
                        + "noisy frame pair or an identity swap, distance grows with "
                        + "minutes and with chasing the game, and heat/Voronoi pictures "
                        + "from the same frames show where, not why.",
                "dass " + name + " effektiv, fit oder gut positioniert war. "
                        + "Geschwindigkeit sagt, wie schnell, nicht ob der Lauf richtig "
                        + "war; ein Spitzenwert kann ein verrauschtes Bildpaar oder ein "
                        + "Identitätswechsel sein, Distanz wächst mit Minuten und mit "
                        + "Hinterherlaufen, und Heat-/Voronoi-Bilder aus denselben "
                        + "Bildern zeigen wo, nicht warum.",
                "n=" + observed + " observed frames of " + total + " (coverage "
                        + AnalysisConfidence.percent(coverage) + "). Reliability "
                        + AnalysisConfidence.grade(observed, coverage).label
                        + " (observed frames and coverage only). Distance is a lower "
                        + "bound when coverage is partial: unobserved metres are not "
                        + "counted, never estimated.",
                "n=" + observed + " beobachtete Bilder von " + total + " (Abdeckung "
                        + AnalysisConfidence.percent(coverage) + "). Zuverlässigkeit "
                        + MetricExplainer.gradeDe(AnalysisConfidence.grade(observed, coverage))
                        + " (nur beobachtete Bilder und Abdeckung). Distanz ist eine "
                        + "Untergrenze bei teilweiser Abdeckung: unbeobachtete Meter "
                        + "zählen nicht und werden nie geschätzt.",
                "watch the peak-speed moment and the runs around it, compare per "
                        + "minute on the pitch, and check identity continuity before "
                        + "coaching load from it.",
                "den Moment der Spitzengeschwindigkeit und die Läufe darum ansehen, "
                        + "pro Minute auf dem Feld vergleichen und die "
                        + "Identitätskontinuität prüfen, bevor daraus Belastung "
                        + "trainiert wird.",
                "Was that peak a real sprint — or one jumpy frame pair?",
                "War dieser Spitzenwert ein echter Sprint — oder ein sprunghaftes "
                        + "Bildpaar?",
                MetricExplainer.provenanceEn(sourceLabel, kind, definitionEn),
                MetricExplainer.provenanceDe(sourceLabel, kind, definitionDe));
    }
}
