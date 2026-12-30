package com.pitchcraft.coach;

import java.util.Locale;

/**
 * MatchDataReport copy, EN/DE (26 Dec 2026): the caution, the
 * structured reads and their caller labels into AnalysisConfidence
 * (reliability, proportion, shrinkage, xG and calibration labels),
 * the vs-last-match delta, the export text and the third names.
 * Pure logic has no Context, so the german-flag overloads resolve
 * from these tables (the AnalysisConfidence pattern); the same copy
 * lives in strings_match_data_report.xml (values / values-en /
 * values-de) for resource consumers, and
 * MatchDataReportGermanStringsTest asserts table == resources per
 * index, EN exact, DE != EN, so the two cannot drift. EN mirrors
 * the former literals exactly, templates reproducing the former
 * concatenation. CHECKED_PERSONAL_USE German, du-form. Stored
 * values (read keys, event types, teams, zones, counts, ordering)
 * are never localised; only display copy is. The zone strings
 * zoneFromX returns stay canonical English because they are stored
 * and compared, not display copy.
 */
final class MatchDataReportCopy {

    static final int C_THIS_REPORT = 0;
    static final int C_COVERAGE_LABEL = 1;
    static final int C_CAUTION_ONE = 2;
    static final int C_CAUTION_MANY = 3;
    static final int C_EMPTY = 4;
    static final int C_BAND_SWING = 5;
    static final int C_NO_MINUTE_ONE = 6;
    static final int C_NO_MINUTE_MANY = 7;
    static final int C_TYPE_ASYMMETRY = 8;
    static final int C_XG_SPLIT = 9;
    static final int C_YOUR_XG = 10;
    static final int C_THEIR_XG = 11;
    static final int C_XG_CALIBRATION_LABEL = 12;
    static final int C_SHOTS_NO_XG_ONE = 13;
    static final int C_SHOTS_NO_XG_MANY = 14;
    static final int C_ZONE_DEF_YOURS = 15;
    static final int C_ZONE_MID = 16;
    static final int C_ZONE_ATT = 17;
    static final int C_ZONE_CLUSTER = 18;
    static final int C_ZONE_SHARE_LABEL = 19;
    static final int C_ZONE_SHARE_SHORT = 20;
    static final int C_EQUAL_THIRDS_PRIOR = 21;
    static final int C_CONFIDENCE_SHARE_LABEL = 22;
    static final int C_INTERP_MEANS = 23;
    static final int C_INTERP_NOT = 24;
    static final int C_INTERP_NEXT = 25;
    static final int C_PREV_MATCH = 26;
    static final int C_UNNAMED = 27;
    static final int C_UNDATED = 28;
    static final int C_EXPORT_TITLE = 29;
    static final int C_EXPORT_COUNTS = 30;
    static final int C_EXPORT_SOURCE_MISSING = 31;
    static final int C_EXPORT_SAMPLE_NOTE = 32;
    static final int C_BAND_LINE = 33;
    static final int C_THIRD_DEF = 34;
    static final int C_THIRD_MID = 35;
    static final int C_THIRD_ATT = 36;

    static final String[] EN = {
            "this report",
            "minute and zone recorded for",
            "Only %1$d event is logged. About %2$d would give a steadier picture, so treat every line below as a question to check.",
            "Only %1$d events are logged. About %2$d would give a steadier picture, so treat every line below as a question to check.",
            "No events are logged yet, so there is nothing to read.",
            "Your log is busiest in the %1$s band (%2$d events) and quietest in the %3$s band (%4$d). What happened in that quiet spell that you did not log?",
            "%1$d event has no minute recorded, so it sits outside the band spread. Adding minutes makes the spread readable.",
            "%1$d events have no minute recorded, so it sits outside the band spread. Adding minutes makes the spread readable.",
            "Most of your events are “%1$s” (%2$d), most of theirs are “%3$s” (%4$d). Are you logging both sides the same way?",
            "Expected goals (StatsBomb provider xG, not a model): you %1$s, them %2$s — first half you %3$s / them %4$s, second half you %5$s / them %6$s. Does the clip agree with the figure?",
            "Your xG",
            "Their xG",
            "Provider xG calibration on these shots",
            " %1$d shot carries no provider xG and is outside both totals and ranges.",
            " %1$d shots carry no provider xG and are outside both totals and ranges.",
            "your defensive third",
            "the middle third",
            "the attacking third",
            "Your events cluster in %1$s (%2$d of %3$d). %4$s %5$s Is that where the game was played, or where you tend to watch?",
            "Share of your zoned events in %1$s",
            "Share in %1$s",
            "an equal-thirds prior",
            "Your share of events in this report",
            "the reads above describe the events in this report, with intervals showing how far each share could move on this sample size alone.",
            "why anything happened, opponent intent or shape, or what unrecorded events would show. %1$s",
            "watch the moments behind the biggest count, then compare the same metric, defined the same way, over more matches.",
            "vs last match (vs %1$s, %2$s): shots you %3$d → %4$d (%5$s); xG you %6$s → %7$s (%8$s); goals you %9$d → %10$d (%11$s). Same metric, different day — what changed in the game, not just the numbers? Two single matches: a difference this size can be ordinary match-to-match variance, so the next check is the same metric over more matches, not a verdict on either day.",
            "unnamed",
            "undated",
            "Match data report",
            "%1$d events · %2$d ours · %3$d theirs.",
            "events supplied to this report (hand log or imported event data; the report object does not record which)",
            "Counts describe the events supplied to this report. If the source was a hand log or a trimmed sample, they are log/sample counts, not full-match totals.",
            "%1$s min · %2$d · %3$d",
            "Defensive third",
            "Middle third",
            "Attacking third",
    };

    static final String[] DE = {
            "diesem Bericht",
            "Minute und Zone erfasst für",
            "Nur %1$d Ereignis ist erfasst. Etwa %2$d würden ein stabileres Bild geben, behandle daher jede Zeile unten als zu prüfende Frage.",
            "Nur %1$d Ereignisse sind erfasst. Etwa %2$d würden ein stabileres Bild geben, behandle daher jede Zeile unten als zu prüfende Frage.",
            "Noch sind keine Ereignisse erfasst, daher gibt es nichts zu lesen.",
            "Dein Protokoll ist im Abschnitt %1$s am vollsten (%2$d Ereignisse) und im Abschnitt %3$s am ruhigsten (%4$d). Was geschah in dieser ruhigen Phase, das du nicht erfasst hast?",
            "%1$d Ereignis hat keine erfasste Minute und liegt daher außerhalb der Abschnittsverteilung. Minuten zu ergänzen macht die Verteilung lesbar.",
            "%1$d Ereignisse haben keine erfasste Minute und liegen daher außerhalb der Abschnittsverteilung. Minuten zu ergänzen macht die Verteilung lesbar.",
            "Die meisten deiner Ereignisse sind „%1$s“ (%2$d), die meisten ihrer sind „%3$s“ (%4$d). Erfasst du beide Seiten auf dieselbe Weise?",
            "Erwartete Tore (StatsBomb-Anbieter-xG, kein Modell): du %1$s, sie %2$s — erste Halbzeit du %3$s / sie %4$s, zweite Halbzeit du %5$s / sie %6$s. Stimmt der Clip mit der Zahl überein?",
            "Dein xG",
            "Ihr xG",
            "Anbieter-xG-Kalibrierung an diesen Schüssen",
            " %1$d Schuss trägt kein Anbieter-xG und liegt außerhalb beider Summen und Bereiche.",
            " %1$d Schüsse tragen kein Anbieter-xG und liegen außerhalb beider Summen und Bereiche.",
            "deinem Abwehrdrittel",
            "dem Mitteldrittel",
            "dem Angriffsdrittel",
            "Deine Ereignisse häufen sich in %1$s (%2$d von %3$d). %4$s %5$s Wurde dort das Spiel gespielt, oder schaust du dort eher hin?",
            "Anteil deiner Ereignisse mit Zone in %1$s",
            "Anteil in %1$s",
            "einer Gleichdrittel-Prior-Annahme",
            "Dein Anteil an den Ereignissen in diesem Bericht",
            "die Lesarten oben beschreiben die Ereignisse in diesem Bericht, mit Intervallen, die zeigen, wie weit sich jeder Anteil allein aufgrund dieser Stichprobengröße verschieben könnte.",
            "warum etwas geschah, Absicht oder Form des Gegners, oder was nicht erfasste Ereignisse zeigen würden. %1$s",
            "sieh dir die Momente hinter der größten Zahl an und vergleiche dann dieselbe Kennzahl, gleich definiert, über mehr Spiele.",
            "gegen das letzte Spiel (gegen %1$s, %2$s): Schüsse du %3$d → %4$d (%5$s); xG du %6$s → %7$s (%8$s); Tore du %9$d → %10$d (%11$s). Dieselbe Kennzahl, ein anderer Tag — was änderte sich im Spiel, nicht nur in den Zahlen? Zwei einzelne Spiele: Ein Unterschied dieser Größe kann gewöhnliche Varianz von Spiel zu Spiel sein, die nächste Prüfung ist daher dieselbe Kennzahl über mehr Spiele, kein Urteil über einen der beiden Tage.",
            "ohne Namen",
            "ohne Datum",
            "Spieldatenbericht",
            "%1$d Ereignisse · %2$d unsere · %3$d ihre.",
            "an diesen Bericht gelieferte Ereignisse (Handprotokoll oder importierte Eventdaten; das Berichtsobjekt erfasst nicht, welche)",
            "Die Zahlen beschreiben die an diesen Bericht gelieferten Ereignisse. War die Quelle ein Handprotokoll oder ein gekürztes Sample, sind es Protokoll-/Sample-Zahlen, keine Summen des gesamten Spiels.",
            "%1$s Min. · %2$d · %3$d",
            "Abwehrdrittel",
            "Mitteldrittel",
            "Angriffsdrittel",
    };

    static final int[] RES = {
            R.string.mdr_this_report,
            R.string.mdr_coverage_label,
            R.plurals.mdr_caution,
            R.plurals.mdr_caution,
            R.string.mdr_empty,
            R.plurals.mdr_band_swing,
            R.plurals.mdr_no_minute,
            R.plurals.mdr_no_minute,
            R.string.mdr_type_asymmetry,
            R.string.mdr_xg_split,
            R.string.mdr_your_xg,
            R.string.mdr_their_xg,
            R.string.mdr_xg_calibration_label,
            R.plurals.mdr_shots_no_xg,
            R.plurals.mdr_shots_no_xg,
            R.string.mdr_zone_def_yours,
            R.string.mdr_zone_mid,
            R.string.mdr_zone_att,
            R.string.mdr_zone_cluster,
            R.string.mdr_zone_share_label,
            R.string.mdr_zone_share_short,
            R.string.mdr_equal_thirds_prior,
            R.string.mdr_confidence_share_label,
            R.string.mdr_interp_means,
            R.string.mdr_interp_not,
            R.string.mdr_interp_next,
            R.string.mdr_prev_match,
            R.string.mdr_unnamed,
            R.string.mdr_undated,
            R.string.mdr_export_title,
            R.plurals.mdr_export_counts,
            R.string.mdr_export_source_missing,
            R.string.mdr_export_sample_note,
            R.string.mdr_band_line,
            R.string.mdr_third_def,
            R.string.mdr_third_mid,
            R.string.mdr_third_att,
    };

    private MatchDataReportCopy() { }

    static String copy(boolean german, int index) {
        return german ? DE[index] : EN[index];
    }

    static String fmt(boolean german, int index, Object... args) {
        return String.format(Locale.ROOT, copy(german, index), args);
    }

    /** Resource form of a copy entry, for Context-holding callers. */
    static String copy(android.content.Context context, int index, Object... args) {
        // Band-swing events (arg 2) govern that plural, not arg 1.
        int quantityArg = index == C_BAND_SWING ? 1 : -1;
        return CopyResources.get(context, RES[index], quantityArg, args);
    }
}
