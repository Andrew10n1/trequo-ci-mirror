package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Deterministic, pool-order-independent match-level holdout split
 * (Lane C data-10, 22 Dec 2026).
 *
 * <p>Defect this replaces: VAEP fitting held out every 3rd match in
 * pool order, so the verdict depended on the order matches happened
 * to be imported in — re-importing the same pool in a different order
 * could flip adoption. Here matches are ranked by a stratification
 * quantity the caller states (VAEP: score-label count; xPass:
 * incomplete-pass count), ties broken by a content hash of the match
 * itself, and every 3rd match in that ranked order is held out. The
 * holdout therefore spans the label range (stratified) and the same
 * pool always splits the same way regardless of import order. It is
 * not a time split: imported pools rarely carry reliable dates for
 * every match, and a date-ordered split on a handful of matches would
 * confound holdout difficulty with era; the reading states the method
 * so nobody mistakes it for one.
 *
 * <p>Pure Java, no Android classes.
 */
final class HoldoutSplit {

    private HoldoutSplit() {
    }

    /** One-line method statement for readings, EN. */
    static final String METHOD_EN =
            "deterministic stratified match-level holdout (matches ranked "
                    + "by label count, every 3rd held out; import order "
                    + "cannot change the split)";
    /** One-line method statement for readings, DE. */
    static final String METHOD_DE =
            "deterministischer, stratifizierter Holdout auf Spielebene "
                    + "(Spiele nach Label-Anzahl sortiert, jedes 3. "
                    + "zurückgehalten; die Importreihenfolge kann den "
                    + "Split nicht ändern)";

    /**
     * Holdout flags aligned with the input order. {@code stratum[i]}
     * is the stratification quantity for match i (higher = more
     * labels); {@code tieHash[i]} is a content hash of match i used
     * only to break stratum ties deterministically. With fewer than
     * 3 matches nothing is held out (callers gate on counts anyway).
     */
    static boolean[] stratified(double[] stratum, long[] tieHash) {
        int n = stratum == null ? 0 : stratum.length;
        boolean[] holdout = new boolean[n];
        if (n < 3) return holdout;
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < n; i++) order.add(i);
        Collections.sort(order, new Comparator<Integer>() {
            @Override
            public int compare(Integer a, Integer b) {
                int c = Double.compare(stratum[b], stratum[a]);
                if (c != 0) return c;
                long ha = tieHash == null || a >= tieHash.length ? 0 : tieHash[a];
                long hb = tieHash == null || b >= tieHash.length ? 0 : tieHash[b];
                c = Long.compareUnsigned(ha, hb);
                if (c != 0) return c;
                return Integer.compare(a, b);
            }
        });
        for (int rank = 0; rank < order.size(); rank++) {
            if (rank % 3 == 2) holdout[order.get(rank)] = true;
        }
        return holdout;
    }

    /** FNV-1a 64-bit over one string, byte-identical to the JS mirror. */
    static long fnvText(String text) {
        long h = 0xcbf29ce484222325L;
        if (text != null) {
            for (int i = 0; i < text.length(); i++) {
                h ^= text.charAt(i);
                h *= 0x100000001b3L;
            }
        }
        return h;
    }

    /** FNV-1a 64-bit content hash over caller-supplied match fields. */
    static long fnv(String... parts) {
        long h = 0xcbf29ce484222325L;
        if (parts != null) {
            for (String part : parts) {
                if (part == null) continue;
                for (int i = 0; i < part.length(); i++) {
                    h ^= part.charAt(i);
                    h *= 0x100000001b3L;
                }
                h ^= 0xffL;
                h *= 0x100000001b3L;
            }
        }
        return h;
    }
}
