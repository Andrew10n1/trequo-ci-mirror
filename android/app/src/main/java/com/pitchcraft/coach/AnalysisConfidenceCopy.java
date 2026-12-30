package com.pitchcraft.coach;

import java.util.Locale;

/**
 * AnalysisConfidence copy, EN/DE (26 Dec 2026), split out so the model
 * stays small. Pure logic has no Context, so the german-flag overloads
 * in AnalysisConfidence resolve from these tables (the GuidedMatch
 * pattern); the same copy lives in strings_analysis_confidence.xml
 * (values / values-en / values-de) for resource consumers, and
 * AnalysisConfidenceGermanStringsTest asserts table == resources per
 * index, EN exact, DE != EN, so the two cannot drift. EN mirrors the
 * former literals exactly. CHECKED_PERSONAL_USE German, du-form,
 * Lesart/Eventdaten/Stichprobe/Abdeckung as in existing DE strings;
 * grade labels match MetricExplainer.gradeDe. Stored/compared values
 * (grade enum, ids, ordering, scoring) are never localised; only
 * display copy is.
 */
final class AnalysisConfidenceCopy {

    static final int C_EVENT_CAVEAT = 0;
    static final int C_ONE_MATCH_CAVEAT = 1;
    static final int C_SHARE_LABEL = 2;
    static final int C_PROPORTION_NONE = 3;
    static final int C_PROPORTION = 4;
    static final int C_PERCENT_UNKNOWN = 5;
    static final int C_XG_NONE = 6;
    static final int C_XG_READING = 7;
    static final int C_SHOT_ONE = 8;
    static final int C_SHOT_MANY = 9;
    static final int C_RATE_LABEL = 10;
    static final int C_PRIOR_DEFAULT = 11;
    static final int C_SHRINKAGE_NONE = 12;
    static final int C_SHRINKAGE_RAW = 13;
    static final int C_SHRINKAGE_NO_CASES = 14;
    static final int C_SHRINKAGE = 15;
    static final int C_GRADE_INSUFFICIENT = 16;
    static final int C_GRADE_VERY_LOW = 17;
    static final int C_GRADE_LOW = 18;
    static final int C_GRADE_MODERATE = 19;
    static final int C_GRADE_HIGH = 20;
    static final int C_THIS_READING = 21;
    static final int C_COVERAGE_LABEL = 22;
    static final int C_COVERAGE_UNKNOWN = 23;
    static final int C_RELIABILITY = 24;
    static final int C_CALIBRATION_LABEL = 25;
    static final int C_CALIBRATION_NONE = 26;
    static final int C_BRIER_SKILL = 27;
    static final int C_CALIBRATION = 28;
    static final int C_MEANS_PREFIX = 29;
    static final int C_NOT_PROVE_PREFIX = 30;
    static final int C_NEXT_CHECK_PREFIX = 31;
    static final int C_THIS_SHARE = 32;
    static final int C_PROP_INTERP_NONE_MEANS = 33;
    static final int C_PROP_INTERP_NONE_NOT = 34;
    static final int C_PROP_INTERP_NONE_NEXT = 35;
    static final int C_PROP_INTERP_MEANS = 36;
    static final int C_PROP_INTERP_NOT = 37;
    static final int C_PROP_INTERP_NEXT = 38;
    static final int C_THIS_TEAM = 39;
    static final int C_XG_INTERP_NONE_MEANS = 40;
    static final int C_XG_INTERP_NONE_NOT = 41;
    static final int C_XG_INTERP_NONE_NEXT = 42;
    static final int C_XG_INTERP_MEANS = 43;
    static final int C_INSIDE = 44;
    static final int C_OUTSIDE = 45;
    static final int C_XG_INTERP_NOT = 46;
    static final int C_XG_INTERP_NEXT = 47;
    static final int C_METHODS_HEADER = 48;
    static final int C_METHODS_SOURCE = 49;
    static final int C_METHODS_SOURCE_MISSING = 50;
    static final int C_METHODS_SAMPLE = 51;
    static final int C_METHODS_COVERAGE_UNKNOWN = 52;
    static final int C_METHODS_COVERAGE = 53;
    static final int C_METHODS_GRADE = 54;
    static final int C_METHODS_SHARES = 55;
    static final int C_METHODS_XG = 56;
    static final int C_METHODS_METRICS = 57;
    static final int C_METHODS_COMPARE = 58;

    static final String[] EN = {
            "Event data records on-ball events and their locations; it is not tracking data, so it cannot show off-ball positions, pitch control or team shape between events.",
            "One match describes that match. It does not prove a pattern, a cause or what happens next.",
            "Share",
            "%1$s: no cases recorded (n=0), so there is no share to read.",
            "%1$s: %2$d of %3$d (%4$s; approx. 95%% Wilson interval %5$s-%6$s, n=%3$d).",
            "unknown",
            "%1$s: no shots with provider xG, so there is no xG total or range to read.",
            "%1$s: %2$s xG from %3$d %4$s with provider xG. Approx. 95%% goal-count range %5$s-%6$s goals (normal approx., sd %7$s, shots treated as independent). That range is finishing variance around the provider's numbers, not uncertainty in the provider xG model itself.",
            "shot",
            "shots",
            "Rate",
            "the stated prior",
            "%1$s: no cases and no prior, so there is no rate to read.",
            "%1$d of %2$d (%3$s raw)",
            "no cases yet",
            "%1$s: %2$s; shrunk toward %3$s (%4$s, prior strength %5$s cases) it reads %6$s. The prior is an assumption, named here so it can be argued with.",
            "insufficient",
            "very low",
            "low",
            "moderate",
            "high",
            "This reading",
            "coverage",
            "%1$s unknown",
            "Reliability of %1$s: %2$s (n=%3$d, %4$s). The grade describes sample size and coverage for describing this data only; it does not make the number causal or predictive.",
            "Calibration",
            "%1$s: no scored cases, so there is no calibration to read.",
            "Brier skill vs the base rate %1$s.",
            "%1$s: Brier %2$s, expected calibration error %3$s (%4$d bins, n=%5$d, outcome rate %6$s).%7$s Lower is better for both; ECE moves with the binning and both are unstable at small n, so compare them only on the same cases.",
            "Means:",
            "Does not prove:",
            "Next check:",
            "This share",
            "%1$s has no recorded cases, so there is nothing to read yet.",
            "that the thing never happens; absence in the data is not absence in the match.",
            "record or import cases before reading a share.",
            "%1$s was %2$s in this data, with an approx. 95%% Wilson interval of %3$s-%4$s (n=%5$d); values inside that range fit the data about as well as the headline share.",
            "why it happened, that it will repeat, or that the true share is the headline figure rather than somewhere in the interval.",
            "watch the moments behind the count and compare the same share over more matches.",
            "This team",
            "%1$s has no shots with provider xG in this data.",
            "that no chances were created; shots without provider xG are invisible to this total.",
            "check the shot list itself before reading chance quality.",
            "%1$s created chances worth %2$s xG (n=%3$d shots) and scored %4$d; the approx. 95%% goal-count range is %5$s-%6$s, so the goals scored sit %7$s the range ordinary finishing variance explains.",
            "inside",
            "outside",
            "that finishing was good or bad in any lasting sense, or that the provider xG model is right about these shots; one match cannot separate luck, goalkeeping and skill.",
            "look at the biggest chances on video and compare xG against goals over more matches before judging finishing.",
            "Methods, provenance and caveats",
            "- Source: %1$s.\n",
            "not recorded with this report",
            "- Sample: n=%1$d events in this report; %2$s",
            "coverage of the full match unknown",
            "coverage %1$s",
            ". Reliability grade %1$s (sample size and coverage only; not a causal or predictive claim).\n",
            "- Shares carry approx. 95%% Wilson intervals with their n; a share without an interval in this report is a raw count, not a finding.\n",
            "- xG is the provider's value summed over shots that carry one; hand-logged shots never get an invented xG. The xG range is an approx. goal-count range (normal approximation, shots treated as independent) and excludes uncertainty in the provider's xG model.\n",
            "- Metrics labelled Trequo-computed are defined where they appear so they can be checked; provider counts are summed, never re-modelled. Shrunk rates name their prior; calibration scores name their bin count and n.\n",
            "Compare the same metric, defined the same way, over more matches before coaching from it.\n",
    };

    static final String[] DE = {
            "Eventdaten erfassen Ereignisse am Ball und ihre Orte; sie sind keine Trackingdaten und können daher keine Positionen abseits des Balls, keine Spielfeldkontrolle und keine Teamform zwischen den Ereignissen zeigen.",
            "Ein Spiel beschreibt dieses Spiel. Es beweist kein Muster, keine Ursache und nicht, was als Nächstes geschieht.",
            "Anteil",
            "%1$s: keine Fälle erfasst (n=0), daher gibt es keinen Anteil zu lesen.",
            "%1$s: %2$d von %3$d (%4$s; ca. 95%% Wilson-Intervall %5$s-%6$s, n=%3$d).",
            "unbekannt",
            "%1$s: keine Schüsse mit Anbieter-xG, daher gibt es keine xG-Summe und keinen Bereich zu lesen.",
            "%1$s: %2$s xG aus %3$d %4$s mit Anbieter-xG. Ca. 95%% Bereich für die Toranzahl %5$s-%6$s Tore (Normalnäherung, SD %7$s, Schüsse als unabhängig behandelt). Dieser Bereich ist Abschlussvarianz um die Zahlen des Anbieters, nicht Unsicherheit im xG-Modell des Anbieters selbst.",
            "Schuss",
            "Schüsse",
            "Quote",
            "die angegebene Prior-Annahme",
            "%1$s: keine Fälle und keine Prior-Annahme, daher gibt es keine Quote zu lesen.",
            "%1$d von %2$d (%3$s Rohwert)",
            "noch keine Fälle",
            "%1$s: %2$s; in Richtung %3$s geschrumpft (%4$s, Prior-Stärke %5$s Fälle) liest sich der Wert als %6$s. Die Prior-Annahme ist eine Annahme und wird hier genannt, damit du sie hinterfragen kannst.",
            "unzureichend",
            "sehr niedrig",
            "niedrig",
            "mittel",
            "hoch",
            "Diese Lesart",
            "Abdeckung",
            "%1$s unbekannt",
            "Zuverlässigkeit von %1$s: %2$s (n=%3$d, %4$s). Die Stufe beschreibt Stichprobengröße und Abdeckung nur für die Beschreibung dieser Daten; sie macht die Zahl nicht kausal oder vorhersagend.",
            "Kalibrierung",
            "%1$s: keine bewerteten Fälle, daher gibt es keine Kalibrierung zu lesen.",
            "Brier-Skill gegenüber der Basisrate %1$s.",
            "%1$s: Brier %2$s, erwarteter Kalibrierungsfehler %3$s (%4$d Bins, n=%5$d, Ergebnisrate %6$s).%7$s Niedriger ist bei beiden besser; der ECE hängt von der Bin-Einteilung ab und beide sind bei kleinem n instabil, vergleiche sie daher nur an denselben Fällen.",
            "Bedeutet:",
            "Beweist nicht:",
            "Nächste Prüfung:",
            "Dieser Anteil",
            "%1$s hat keine erfassten Fälle, daher gibt es noch nichts zu lesen.",
            "dass die Sache nie geschieht; Fehlen in den Daten ist nicht Fehlen im Spiel.",
            "erfasse oder importiere Fälle, bevor du einen Anteil liest.",
            "%1$s lag in diesen Daten bei %2$s, mit einem ca. 95%% Wilson-Intervall von %3$s-%4$s (n=%5$d); Werte in diesem Bereich passen etwa so gut zu den Daten wie der Schlagzeilen-Anteil.",
            "warum es geschah, dass es sich wiederholt, oder dass der wahre Anteil die Schlagzeilen-Zahl ist statt irgendwo im Intervall.",
            "sieh dir die Momente hinter der Zahl an und vergleiche denselben Anteil über mehr Spiele.",
            "Dieses Team",
            "%1$s hat in diesen Daten keine Schüsse mit Anbieter-xG.",
            "dass keine Chancen herausgespielt wurden; Schüsse ohne Anbieter-xG sind für diese Summe unsichtbar.",
            "prüfe die Schussliste selbst, bevor du die Chancenqualität liest.",
            "%1$s spielte Chancen im Wert von %2$s xG heraus (n=%3$d Schüsse) und erzielte %4$d; der ca. 95%% Bereich für die Toranzahl ist %5$s-%6$s, die erzielten Tore liegen also %7$s des Bereichs, den gewöhnliche Abschlussvarianz erklärt.",
            "innerhalb",
            "außerhalb",
            "dass der Abschluss in irgendeinem dauerhaften Sinn gut oder schlecht war, oder dass das xG-Modell des Anbieters bei diesen Schüssen recht hat; ein Spiel kann Glück, Torwartleistung und Können nicht trennen.",
            "sieh dir die größten Chancen im Video an und vergleiche xG mit Toren über mehr Spiele, bevor du den Abschluss beurteilst.",
            "Methoden, Herkunft und Vorbehalte",
            "- Quelle: %1$s.\n",
            "nicht mit diesem Bericht erfasst",
            "- Stichprobe: n=%1$d Events in diesem Bericht; %2$s",
            "Abdeckung des gesamten Spiels unbekannt",
            "Abdeckung %1$s",
            ". Zuverlässigkeitsstufe %1$s (nur Stichprobengröße und Abdeckung; keine kausale oder vorhersagende Aussage).\n",
            "- Anteile tragen ca. 95%% Wilson-Intervalle mit ihrem n; ein Anteil ohne Intervall in diesem Bericht ist eine Rohzahl, kein Befund.\n",
            "- xG ist der Wert des Anbieters, summiert über Schüsse, die einen tragen; von Hand erfasste Schüsse bekommen nie ein erfundenes xG. Der xG-Bereich ist ein ca. Bereich für die Toranzahl (Normalnäherung, Schüsse als unabhängig behandelt) und schließt Unsicherheit im xG-Modell des Anbieters aus.\n",
            "- Als von Trequo berechnet gekennzeichnete Kennzahlen werden dort definiert, wo sie erscheinen, damit du sie prüfen kannst; Anbieterzahlen werden summiert, nie neu modelliert. Geschrumpfte Quoten nennen ihre Prior-Annahme; Kalibrierungswerte nennen ihre Bin-Anzahl und ihr n.\n",
            "Vergleiche dieselbe Kennzahl, gleich definiert, über mehr Spiele, bevor du daraus Trainingsentscheidungen ableitest.\n",
    };

    static final int[] RES = {
            R.string.ac_event_caveat,
            R.string.ac_one_match_caveat,
            R.string.ac_share_label,
            R.string.ac_proportion_none,
            R.string.ac_proportion,
            R.string.ac_percent_unknown,
            R.string.ac_xg_none,
            R.string.ac_xg_reading,
            R.string.ac_shot_one,
            R.string.ac_shot_many,
            R.string.ac_rate_label,
            R.string.ac_prior_default,
            R.string.ac_shrinkage_none,
            R.string.ac_shrinkage_raw,
            R.string.ac_shrinkage_no_cases,
            R.string.ac_shrinkage,
            R.string.ac_grade_insufficient,
            R.string.ac_grade_very_low,
            R.string.ac_grade_low,
            R.string.ac_grade_moderate,
            R.string.ac_grade_high,
            R.string.ac_this_reading,
            R.string.ac_coverage_label,
            R.string.ac_coverage_unknown,
            R.string.ac_reliability,
            R.string.ac_calibration_label,
            R.string.ac_calibration_none,
            R.string.ac_brier_skill,
            R.plurals.ac_calibration,
            R.string.ac_means_prefix,
            R.string.ac_not_prove_prefix,
            R.string.ac_next_check_prefix,
            R.string.ac_this_share,
            R.string.ac_prop_interp_none_means,
            R.string.ac_prop_interp_none_not,
            R.string.ac_prop_interp_none_next,
            R.string.ac_prop_interp_means,
            R.string.ac_prop_interp_not,
            R.string.ac_prop_interp_next,
            R.string.ac_this_team,
            R.string.ac_xg_interp_none_means,
            R.string.ac_xg_interp_none_not,
            R.string.ac_xg_interp_none_next,
            R.plurals.ac_xg_interp_means,
            R.string.ac_inside,
            R.string.ac_outside,
            R.string.ac_xg_interp_not,
            R.string.ac_xg_interp_next,
            R.string.ac_methods_header,
            R.string.ac_methods_source,
            R.string.ac_methods_source_missing,
            R.plurals.ac_methods_sample,
            R.string.ac_methods_coverage_unknown,
            R.string.ac_methods_coverage,
            R.string.ac_methods_grade,
            R.string.ac_methods_shares,
            R.string.ac_methods_xg,
            R.string.ac_methods_metrics,
            R.string.ac_methods_compare,
    };

    private AnalysisConfidenceCopy() { }

    static String copy(boolean german, int index) {
        return german ? DE[index] : EN[index];
    }

    static String fmt(boolean german, int index, Object... args) {
        return String.format(Locale.ROOT, copy(german, index), args);
    }

    /** Resource form of a copy entry, for Context-holding callers. */
    static String copy(android.content.Context context, int index, Object... args) {
        // Bins (arg 4) and shots (arg 3) govern those plurals, not arg 1.
        int quantityArg = index == C_CALIBRATION ? 3
                : index == C_XG_INTERP_MEANS ? 2 : -1;
        return CopyResources.get(context, RES[index], quantityArg, args);
    }
}
