package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;

/**
 * Fact versus interpretation labels for Coach K output (R16 guided learning, 16 Dec 2026).
 *
 * <p>Every line Coach K shows beside the pitch or the data is either a fact the app recorded
 * (a tag, a score, a logged event, a stored lesson result) or an interpretation (Coach K's reading
 * of those facts). The two are rendered with different tags so the learner can always see which
 * is which. A fact with no recorded value is rendered as "not recorded", never estimated.
 * Pure logic.
 */
final class CoachKEvidenceLabels {

    static final String FACT_TAG = "Fact (recorded)";
    static final String INTERPRETATION_TAG = "Interpretation (Coach K's reading, not a record)";
    static final String NOT_RECORDED = CoachContextBuilder.NOT_RECORDED;

    enum Kind { FACT, INTERPRETATION }

    /** One labelled line. Immutable. */
    static final class Line {
        final Kind kind;
        final String text;

        private Line(Kind kind, String text) {
            this.kind = kind;
            this.text = text;
        }
    }

    private CoachKEvidenceLabels() {
    }

    /** A recorded fact. A blank value becomes "not recorded", so the model has nothing to fill in. */
    static Line fact(String text) {
        return new Line(Kind.FACT, blankToMissing(text));
    }

    /** Coach K's interpretation. A blank reading is dropped by {@link #render}. */
    static Line interpretation(String text) {
        return new Line(Kind.INTERPRETATION, text == null ? "" : text.trim());
    }

    /**
     * Renders the lines in order, one per line of text, each with its tag. Facts come first in the
     * output no matter where they were added, so an interpretation never sits above the facts it reads.
     */
    static String render(List<Line> lines) {
        List<String> facts = new ArrayList<>();
        List<String> readings = new ArrayList<>();
        if (lines != null) {
            for (Line line : lines) {
                if (line == null) continue;
                if (line.kind == Kind.FACT) {
                    facts.add(FACT_TAG + ": " + line.text);
                } else if (!line.text.isEmpty()) {
                    readings.add(INTERPRETATION_TAG + ": " + line.text);
                }
            }
        }
        StringBuilder out = new StringBuilder();
        for (String f : facts) out.append(f).append('\n');
        for (String r : readings) out.append(r).append('\n');
        return out.toString().trim();
    }

    /**
     * True when the reply states a figure that appears in neither the question nor the context:
     * any percentage (%, percent, per cent, Prozent — including single digits), any whole number
     * of two or more digits, or any decimal. Single bare digits such as "4-3-3" or "4v4" are not
     * checked. Used so that an invented statistic is flagged, not shown as fact.
     *
     * <p>Matching is by whole figure token and unit, never by substring: a recorded "2026" or
     * "120" does not source an invented "20", a recorded "11.8" does not source "1.8", and a
     * recorded bare count does not source a percentage of the same value (or the reverse) — a
     * rate the model computed itself is still unverified. Decimal comma and point are the same
     * figure, trailing zeros do not matter, and thousands grouping ("1,234" / "1.234") matches
     * the plain integer. Question and context are scanned separately, so figures cannot be
     * assembled across their boundary. A figure glued to a word ("U12") sources nothing.
     */
    static boolean hasUnsourcedFigure(String reply, String question, String context) {
        if (reply == null || reply.isEmpty()) return false;
        java.util.Set<String> known = new java.util.HashSet<>();
        collectFigures(question, known);
        collectFigures(context, known);
        java.util.regex.Matcher m = FIGURE.matcher(reply);
        while (m.find()) {
            if (!isChecked(m)) continue;
            boolean sourced = false;
            for (String key : keysOf(m)) {
                if (known.contains(key)) { sourced = true; break; }
            }
            if (!sourced) return true;
        }
        return false;
    }

    /** A number token with an optional percentage unit, EN or DE. Not preceded by a letter or digit. */
    private static final java.util.regex.Pattern FIGURE = java.util.regex.Pattern.compile(
            "(?<![\\p{L}\\d])(\\d{1,3}(?:[.,]\\d{3})+|\\d+(?:[.,]\\d+)?)"
                    + "\\s*(%|percent|per cent|prozent)?",
            java.util.regex.Pattern.CASE_INSENSITIVE);

    private static void collectFigures(String text, java.util.Set<String> into) {
        if (text == null) return;
        java.util.regex.Matcher m = FIGURE.matcher(text);
        while (m.find()) into.addAll(keysOf(m));
    }

    /** Percentages and decimals are always checked; bare integers only from two digits up. */
    private static boolean isChecked(java.util.regex.Matcher m) {
        if (m.group(2) != null) return true;
        String number = m.group(1);
        return number.contains(".") || number.contains(",") || number.length() >= 2;
    }

    /**
     * Canonical keys for one matched figure, prefixed by unit so a count never sources a rate.
     * A grouped token ("1.234") yields both the thousands reading and, with one separator, the
     * decimal reading, because EN and DE write those two figures identically.
     */
    private static java.util.List<String> keysOf(java.util.regex.Matcher m) {
        String unit = m.group(2) != null ? "pct:" : "num:";
        String number = m.group(1);
        java.util.List<String> keys = new java.util.ArrayList<>();
        if (number.matches("\\d{1,3}(?:[.,]\\d{3})+")) {
            keys.add(unit + canonical(number.replace(".", "").replace(",", "")));
            if (number.replaceAll("[^.,]", "").length() == 1) {
                keys.add(unit + canonical(number.replace(',', '.')));
            }
        } else {
            keys.add(unit + canonical(number.replace(',', '.')));
        }
        return keys;
    }

    /** Numeric value without leading/trailing zero noise: "07" -> "7", "1.80" -> "1.8". */
    private static String canonical(String number) {
        return new java.math.BigDecimal(number).stripTrailingZeros().toPlainString();
    }

    private static String blankToMissing(String text) {
        return text == null || text.trim().isEmpty() ? NOT_RECORDED : text.trim();
    }
}
