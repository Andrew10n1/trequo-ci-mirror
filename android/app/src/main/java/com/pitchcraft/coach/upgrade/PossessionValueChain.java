package com.pitchcraft.coach.upgrade;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Possession value chains for Analyse match (Numbers inside).
 * NEXT depth beyond xT/OBV surfaces: who moved the value, where it stalled,
 * and whether the chain ended in a shot - visual-first (pitch coords per step).
 *
 * Honesty: a step value is MEASURED only when the caller supplies a model
 * value (e.g. from open event data). Otherwise an ASSUMED zone prior is used
 * and labelled as such on every result. Licence labels never appear here.
 * Pitch: 105x68, attacking left-to-right.
 */
public final class PossessionValueChain {
    private PossessionValueChain() {}

    public enum Basis { MEASURED, ASSUMED_PRIOR }
    public enum Verdict { REFUSED_SMALL_N, VALUE_CREATED, VALUE_STALLED, VALUE_LOST }

    /** One on-ball action. suppliedValue may be null -> assumed prior used. */
    public record Step(String player, String action, double x, double y, Double suppliedValue) {
        public Step {
            Objects.requireNonNull(player); Objects.requireNonNull(action);
            if (x < 0 || x > 105 || y < 0 || y > 68) throw new IllegalArgumentException("off pitch");
            if (suppliedValue != null && (suppliedValue < 0 || suppliedValue > 1))
                throw new IllegalArgumentException("value 0..1");
        }
        public double value() { return suppliedValue != null ? suppliedValue : assumedPrior(x, y); }
        public Basis basis() { return suppliedValue != null ? Basis.MEASURED : Basis.ASSUMED_PRIOR; }
    }

    /** Assumed prior only: rises toward goal, peaks centrally. NOT a fitted xT grid. */
    public static double assumedPrior(double x, double y) {
        double dx = (105 - x) / 105.0;                 // 1 far, 0 at goal line
        double centrality = 1 - Math.abs(y - 34) / 34.0; // 1 central, 0 touchline
        double v = 0.30 * Math.pow(1 - dx, 2.2) * (0.45 + 0.55 * centrality);
        return Math.max(0.001, Math.min(0.35, v));
    }

    public record Link(int index, String player, String action, double x, double y,
                       double delta, Basis basis) {}

    public record Chain(List<Link> links, int n, Basis basis, double startValue,
                        double endValue, double netDelta, String topContributor,
                        double topDelta, boolean endedInShot, Verdict verdict,
                        String plainLine) {}

    public static final int MIN_STEPS = 3;

    public static Chain analyse(List<Step> steps, boolean endedInShot) {
        Objects.requireNonNull(steps);
        int n = steps.size();
        if (n < MIN_STEPS) {
            return new Chain(List.of(), n, Basis.ASSUMED_PRIOR, 0, 0, 0, "", 0,
                    endedInShot, Verdict.REFUSED_SMALL_N,
                    "Too short to read (n=" + n + ", need " + MIN_STEPS + "+ actions).");
        }
        List<Link> links = new ArrayList<>();
        boolean anyAssumed = false;
        String top = ""; double topDelta = Double.NEGATIVE_INFINITY;
        for (int i = 1; i < n; i++) {
            Step s = steps.get(i);
            double d = s.value() - steps.get(i - 1).value();
            if (s.basis() == Basis.ASSUMED_PRIOR || steps.get(i - 1).basis() == Basis.ASSUMED_PRIOR)
                anyAssumed = true;
            links.add(new Link(i, s.player(), s.action(), s.x(), s.y(), d, s.basis()));
            if (d > topDelta) { topDelta = d; top = s.player(); }
        }
        double start = steps.get(0).value(), end = steps.get(n - 1).value();
        double net = end - start;
        Verdict v = net >= 0.05 ? Verdict.VALUE_CREATED
                  : net <= -0.03 ? Verdict.VALUE_LOST : Verdict.VALUE_STALLED;
        Basis basis = anyAssumed ? Basis.ASSUMED_PRIOR : Basis.MEASURED;
        String line = switch (v) {
            case VALUE_CREATED -> top + " moved it most; chain gained value"
                    + (endedInShot ? " and ended in a shot." : " but no shot followed.");
            case VALUE_LOST -> "Value drained away - check the backward step on the pitch.";
            case VALUE_STALLED -> "Kept the ball, created little: circulation, not progression.";
            case REFUSED_SMALL_N -> "Refused.";
        };
        return new Chain(List.copyOf(links), n, basis, start, end, net, top,
                topDelta, endedInShot, v, line + " [" + basis + ", n=" + n + "]");
    }

    /** Share of chains (of those readable) that created value. Refuses small n. */
    public record ChainRate(int readable, int created, double rate, boolean refused) {}
    public static ChainRate creationRate(List<Chain> chains) {
        List<Chain> ok = chains.stream().filter(c -> c.verdict() != Verdict.REFUSED_SMALL_N).collect(java.util.stream.Collectors.toList());
        if (ok.size() < 8) return new ChainRate(ok.size(), 0, Double.NaN, true);
        int created = (int) ok.stream().filter(c -> c.verdict() == Verdict.VALUE_CREATED).count();
        return new ChainRate(ok.size(), created, (double) created / ok.size(), false);
    }
}
