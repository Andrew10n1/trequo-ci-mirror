package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Number/zone formatting for MatchLab sequence readings (split out of
 *  MatchLabSequences when it crossed the 1000-line god-file cap). */
final class MatchLabSequenceText {
    private MatchLabSequenceText() {}

    static double median(List<Double> values) {
        if (values == null || values.isEmpty()) return Double.NaN;
        List<Double> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        int mid = sorted.size() / 2;
        return sorted.size() % 2 == 1 ? sorted.get(mid)
                : (sorted.get(mid - 1) + sorted.get(mid)) / 2.0;
    }

    static String pct(double share) {
        if (Double.isNaN(share)) return "—";
        return Math.round(share * 100.0) + "%";
    }

    static String num(double v) {
        return num(v, false);
    }

    static String num(double v, boolean german) {
        if (Double.isNaN(v)) return "—";
        return v == Math.rint(v) ? String.valueOf((int) v) : dec1(v, german);
    }

    /** One decimal, German decimal comma in German readings. */
    static String dec1(double v, boolean german) {
        String out = String.format(Locale.ROOT, "%.1f", v);
        return german ? out.replace('.', ',') : out;
    }

    /** Zone names are stored English; German readings must not leak them. */
    static String zoneName(String zone, boolean german) {
        if (!german || zone == null) return zone == null ? "" : zone;
        if ("defensive".equals(zone)) return "Abwehrzone";
        if ("middle".equals(zone)) return "Mittelzone";
        if ("attacking".equals(zone)) return "Angriffszone";
        return zone;
    }
}
