package com.pitchcraft.coach.upgrade;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Pressing traps: PPDA by third, counterpress regain windows, trap geometry.
 * PPDA = opponent passes / defensive actions (lower = more intense).
 * Honesty: counts are MEASURED inputs; intensity bands are ASSUMED teaching
 * thresholds, labelled. Zones with too few opponent passes are refused,
 * never shown as a number. Visual-first: every trap carries pitch coords.
 */
public final class PressingTraps {
    private PressingTraps() {}

    public enum Third { DEFENSIVE, MIDDLE, FINAL } // thirds from the pressing team's view, attacking L->R
    public enum Basis { MEASURED_COUNTS_ASSUMED_BANDS }

    public record ZoneCount(Third third, int opponentPasses, int defensiveActions) {
        public ZoneCount {
            Objects.requireNonNull(third);
            if (opponentPasses < 0 || defensiveActions < 0) throw new IllegalArgumentException("counts >=0");
        }
    }

    public record ZonePpda(Third third, int nOpponentPasses, double ppda,
                           boolean refused, String band) {}

    // D-25: zone-split variant of the one PPDA definition
    // (StatsBombAnalysis.ppda: opponent passes x<=72, defensive actions
    // x>=48). This class only splits caller-supplied zone counts; it does
    // not redefine PPDA. Per-zone floor is lower than the whole-match
    // readable floor (15) because a third holds fewer passes — refused
    // zones carry their count, never a number.
    public static final int MIN_OPP_PASSES_PER_ZONE = 12;

    public static Map<Third, ZonePpda> ppdaByThird(List<ZoneCount> zones) {
        Map<Third, int[]> agg = new EnumMap<>(Third.class);
        for (ZoneCount z : zones) {
            int[] a = agg.computeIfAbsent(z.third(), k -> new int[2]);
            a[0] += z.opponentPasses(); a[1] += z.defensiveActions();
        }
        Map<Third, ZonePpda> out = new EnumMap<>(Third.class);
        for (Third t : Third.values()) {
            int[] a = agg.getOrDefault(t, new int[2]);
            if (a[0] < MIN_OPP_PASSES_PER_ZONE || a[1] == 0) {
                out.put(t, new ZonePpda(t, a[0], Double.NaN, true,
                        "refused: n=" + a[0] + " opp passes (need " + MIN_OPP_PASSES_PER_ZONE + "+)"));
            } else {
                double ppda = (double) a[0] / a[1];
                // ASSUMED teaching bands, not league percentiles.
                String band = ppda < 8 ? "intense (assumed band)"
                            : ppda < 12 ? "active (assumed band)"
                            : ppda < 16 ? "selective (assumed band)" : "passive (assumed band)";
                out.put(t, new ZonePpda(t, a[0], ppda, false, band));
            }
        }
        return out;
    }

    /** Where the press is actually set: lowest readable PPDA third, or null. */
    public static Third pressHeight(Map<Third, ZonePpda> m) {
        Third best = null; double bestV = Double.POSITIVE_INFINITY;
        for (ZonePpda z : m.values()) if (!z.refused() && z.ppda() < bestV) { bestV = z.ppda(); best = z.third(); }
        return best;
    }

    // ---- Counterpress regain windows ----
    /** secondsToRegain < 0 means not regained in the sequence. */
    public record CounterpressSeq(double secondsToRegain, double regainX, double regainY) {
        public CounterpressSeq {
            if (regainX < 0 || regainX > 105 || regainY < 0 || regainY > 68)
                throw new IllegalArgumentException("off pitch");
        }
    }

    public record Windows(int n, boolean refused, double within5, double within10,
                          double notRegained, double meanRegainX, String plainLine) {}

    public static final int MIN_COUNTERPRESS_SEQS = 6;

    public static Windows regainWindows(List<CounterpressSeq> seqs) {
        int n = seqs.size();
        if (n < MIN_COUNTERPRESS_SEQS)
            return new Windows(n, true, Double.NaN, Double.NaN, Double.NaN, Double.NaN,
                    "Refused: n=" + n + " counterpress sequences (need " + MIN_COUNTERPRESS_SEQS + "+).");
        long w5 = seqs.stream().filter(s -> s.secondsToRegain() >= 0 && s.secondsToRegain() <= 5).count();
        long w10 = seqs.stream().filter(s -> s.secondsToRegain() >= 0 && s.secondsToRegain() <= 10).count();
        long none = seqs.stream().filter(s -> s.secondsToRegain() < 0).count();
        double meanX = seqs.stream().filter(s -> s.secondsToRegain() >= 0)
                .mapToDouble(CounterpressSeq::regainX).average().orElse(Double.NaN);
        String line = w5 * 2 >= n ? "Counterpress bites: most regains inside 5s."
                    : none * 2 >= n ? "Counterpress beaten: most sequences escape - rest-defence question."
                    : "Mixed counterpress: regains come, but late.";
        return new Windows(n, false, (double) w5 / n, (double) w10 / n, (double) none / n,
                meanX, line + " [measured counts, n=" + n + "]");
    }

    // ---- Trap geometry (visual) ----
    public enum TrapKind { TOUCHLINE, BACK_PASS, WEAK_FOOT_SIDE, ISOLATED_FULLBACK }
    public record Trap(TrapKind kind, double triggerX, double triggerY, String trigger,
                       String lockSide, String riskIfBeaten) {}

    /** Own-words trap cards with trigger coords for the pitch canvas. */
    public static List<Trap> trapLibrary() {
        return List.of(
            new Trap(TrapKind.TOUCHLINE, 72, 6, "Ball travels to full-back near touchline",
                    "Show inside lane closed; touchline is the extra defender",
                    "Switch over the top to the far winger"),
            new Trap(TrapKind.BACK_PASS, 58, 34, "Backward pass into a midfielder facing his own goal",
                    "Jump from blind side, screen the return to centre-back",
                    "One-touch bounce around the corner opens the middle"),
            new Trap(TrapKind.WEAK_FOOT_SIDE, 66, 50, "Receiver opens onto his weaker foot",
                    "Curve the run to block the strong-foot escape",
                    "He cuts inside onto the strong foot anyway"),
            new Trap(TrapKind.ISOLATED_FULLBACK, 78, 60, "Full-back receives with winger pinned high",
                    "Winger + 8 double up; 6 locks the inside pass",
                    "Diagonal behind the pressing winger"));
    }
}
