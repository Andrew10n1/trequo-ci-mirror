package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Pass network built from event data, revealed pass-by-pass in match order.
 *  Node = average touch position; edge weight = completed passes. */
public final class PassNetworkAnimation {
    public record Pass(double second, String from, String to,
                       double x, double y, double endX, double endY) {}
    public record Node(String player, double x, double y, int touches) {}
    public record Edge(String from, String to, int count) {}

    private final List<Pass> passes;
    public PassNetworkAnimation(List<Pass> passes) {
        if (passes == null || passes.isEmpty())
            throw new IllegalArgumentException("passes required");
        List<Pass> s = new ArrayList<>(passes);
        s.sort(Comparator.comparingDouble(Pass::second));
        this.passes = List.copyOf(s);
    }
    /** Network using only passes up to second t (animation reveal). */
    public List<Node> nodesAt(double t) {
        Map<String, double[]> acc = new HashMap<>();
        for (Pass p : passes) {
            if (p.second() > t) break;
            add(acc, p.from(), p.x(), p.y());
            add(acc, p.to(), p.endX(), p.endY());
        }
        List<Node> out = new ArrayList<>();
        acc.forEach((k, v) -> out.add(new Node(k, v[0] / v[2], v[1] / v[2], (int) v[2])));
        out.sort(Comparator.comparing(Node::player));
        return out;
    }
    public List<Edge> edgesAt(double t, int minCount) {
        Map<String, Integer> m = new HashMap<>();
        for (Pass p : passes) {
            if (p.second() > t) break;
            m.merge(p.from() + ">" + p.to(), 1, Integer::sum);
        }
        List<Edge> out = new ArrayList<>();
        m.forEach((k, v) -> {
            if (v >= minCount) {
                String[] a = k.split(">", 2);
                out.add(new Edge(a[0], a[1], v));
            }
        });
        out.sort(Comparator.comparingInt(Edge::count).reversed());
        return out;
    }
    private static void add(Map<String, double[]> acc, String p, double x, double y) {
        double[] v = acc.computeIfAbsent(p, k -> new double[3]);
        v[0] += x; v[1] += y; v[2] += 1;
    }
}
