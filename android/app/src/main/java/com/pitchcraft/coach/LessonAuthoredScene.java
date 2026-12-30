package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * One individually authored visual scene per lesson (570/570).
 *
 * This is the composition layer the mechanic surfaces lacked: every lesson
 * carries its own spatial relation (actors/objects, zones, directed edges,
 * focal point and a five-beat focus/motion script) authored from that
 * lesson's title, objective, beats and existing visual items
 * (content/lesson-visual-scenes.json, basis cited per entry). It enhances
 * the 240 full tactical/anchored lessons (focal/attention/commit/reveal
 * choreography over the tracked pitch or figures) and gives the other 330
 * a lesson-specific scene instead of a mechanic-templated list/diagram.
 *
 * No statistics or claims are encoded here: labels paraphrase the lesson,
 * positions encode the relation the lesson teaches. Reveal end positions
 * (x2/y2) are only interpolated after commit by the view; before commit
 * the scene shows the situation state and the commit focus, never the
 * outcome arrangement.
 */
final class LessonAuthoredScene {

    static final class Node {
        final String id, kind, labelEn, labelDe, role;
        final float x, y, x2, y2;
        Node(String id, String kind, String labelEn, String labelDe, String role,
             float x, float y, float x2, float y2) {
            this.id = id; this.kind = kind; this.labelEn = labelEn;
            this.labelDe = labelDe; this.role = role;
            this.x = x; this.y = y; this.x2 = x2; this.y2 = y2;
        }
        String label(LessonVisual.Locale locale) {
            return locale == LessonVisual.Locale.DE && !labelDe.isEmpty()
                    ? labelDe : labelEn;
        }
    }

    static final class Edge {
        final String from, to, kind;
        final float curve;
        Edge(String from, String to, String kind, float curve) {
            this.from = from; this.to = to; this.kind = kind; this.curve = curve;
        }
    }

    static final class Zone {
        final float x, y, w, h;
        final String labelEn, labelDe, role;
        Zone(float x, float y, float w, float h,
             String labelEn, String labelDe, String role) {
            this.x = x; this.y = y; this.w = w; this.h = h;
            this.labelEn = labelEn; this.labelDe = labelDe; this.role = role;
        }
        String label(LessonVisual.Locale locale) {
            return locale == LessonVisual.Locale.DE && !labelDe.isEmpty()
                    ? labelDe : labelEn;
        }
    }

    static final class BeatScript {
        final String focusId, motion;
        BeatScript(String focusId, String motion) {
            this.focusId = focusId; this.motion = motion;
        }
    }

    final String composition, basis;
    final float focalX, focalY, focalR;
    final String focalLabelEn, focalLabelDe;
    final List<Node> nodes;
    final List<Edge> edges;
    final List<Zone> zones;
    private final Map<String, Node> byId;
    private final BeatScript[] beats; // BeatKind order

    private LessonAuthoredScene(String composition, String basis,
                                float focalX, float focalY, float focalR,
                                String focalLabelEn, String focalLabelDe,
                                List<Node> nodes, List<Edge> edges,
                                List<Zone> zones, BeatScript[] beats) {
        this.composition = composition; this.basis = basis;
        this.focalX = focalX; this.focalY = focalY; this.focalR = focalR;
        this.focalLabelEn = focalLabelEn; this.focalLabelDe = focalLabelDe;
        this.nodes = Collections.unmodifiableList(nodes);
        this.edges = Collections.unmodifiableList(edges);
        this.zones = Collections.unmodifiableList(zones);
        this.beats = beats;
        this.byId = new LinkedHashMap<>();
        for (Node node : nodes) byId.put(node.id, node);
    }

    Node node(String id) { return id == null ? null : byId.get(id); }

    BeatScript beat(LessonVisual.BeatKind kind) { return beats[kind.ordinal()]; }

    String focalLabel(LessonVisual.Locale locale) {
        return locale == LessonVisual.Locale.DE && !focalLabelDe.isEmpty()
                ? focalLabelDe : focalLabelEn;
    }

    /** TalkBack equivalent: focal relation + node labels in authored order. */
    String describe(LessonVisual.Locale locale) {
        StringBuilder sb = new StringBuilder(focalLabel(locale));
        for (Node node : nodes) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(node.label(locale));
        }
        return sb.toString();
    }

    /**
     * Parse lesson.visualAuthoredScene; null when absent or malformed
     * (fail closed: the mechanic surface still binds, no fake scene).
     */
    static LessonAuthoredScene parse(JSONObject entry) {
        if (entry == null) return null;
        try {
            String composition = entry.optString("composition", "").trim();
            JSONObject focal = entry.optJSONObject("focal");
            JSONArray nodeArray = entry.optJSONArray("nodes");
            JSONArray edgeArray = entry.optJSONArray("edges");
            JSONArray zoneArray = entry.optJSONArray("zones");
            JSONObject beatObject = entry.optJSONObject("beats");
            if (composition.isEmpty() || focal == null || nodeArray == null
                    || edgeArray == null || zoneArray == null || beatObject == null
                    || nodeArray.length() < 3 || edgeArray.length() < 2) {
                return null;
            }
            List<Node> nodes = new ArrayList<>();
            for (int i = 0; i < nodeArray.length(); i++) {
                JSONObject n = nodeArray.optJSONObject(i);
                if (n == null) return null;
                String id = n.optString("id", "").trim();
                String labelEn = n.optString("labelEn", "").trim();
                if (id.isEmpty() || labelEn.isEmpty()) return null;
                for (Node existing : nodes) if (existing.id.equals(id)) return null; // duplicate id: byId would silently drop one
                nodes.add(new Node(id, n.optString("kind", "object"),
                        labelEn, n.optString("labelDe", "").trim(),
                        n.optString("role", "context"),
                        clamp(n.optDouble("x", 0.5)), clamp(n.optDouble("y", 0.5)),
                        clamp(n.optDouble("x2", n.optDouble("x", 0.5))),
                        clamp(n.optDouble("y2", n.optDouble("y", 0.5)))));
            }
            List<Edge> edges = new ArrayList<>();
            for (int i = 0; i < edgeArray.length(); i++) {
                JSONObject e = edgeArray.optJSONObject(i);
                if (e == null) return null;
                String from = e.optString("from", ""), to = e.optString("to", "");
                boolean fromKnown = false, toKnown = false;
                for (Node node : nodes) {
                    if (node.id.equals(from)) fromKnown = true;
                    if (node.id.equals(to)) toKnown = true;
                }
                if (!fromKnown || !toKnown || from.equals(to)) return null;
                double curve = e.optDouble("curve", 0);
                if (Double.isNaN(curve)) curve = 0;
                edges.add(new Edge(from, to,
                        e.optString("kind", "link"),
                        (float) Math.max(-0.35, Math.min(0.35, curve))));
            }
            List<Zone> zones = new ArrayList<>();
            for (int i = 0; i < zoneArray.length(); i++) {
                JSONObject z = zoneArray.optJSONObject(i);
                if (z == null) continue;
                float zx = clamp(z.optDouble("x", 0)), zy = clamp(z.optDouble("y", 0));
                zones.add(new Zone(zx, zy,
                        Math.min(clamp(z.optDouble("w", 0.2)), 1f - zx),
                        Math.min(clamp(z.optDouble("h", 0.2)), 1f - zy),
                        z.optString("labelEn", "").trim(),
                        z.optString("labelDe", "").trim(),
                        z.optString("role", "context")));
            }
            String[] beatKeys = {"situation", "attention", "commit", "reveal", "transfer"};
            BeatScript[] beats = new BeatScript[beatKeys.length];
            for (int i = 0; i < beatKeys.length; i++) {
                JSONObject b = beatObject.optJSONObject(beatKeys[i]);
                beats[i] = new BeatScript(
                        b == null ? "" : b.optString("focus", ""),
                        b == null ? "" : b.optString("motion", ""));
            }
            return new LessonAuthoredScene(composition,
                    entry.optString("basis", ""),
                    clamp(focal.optDouble("x", 0.5)), clamp(focal.optDouble("y", 0.5)),
                    (float) Math.max(0.08, Math.min(0.3, Double.isNaN(focal.optDouble("r", 0.16)) ? 0.16 : focal.optDouble("r", 0.16))),
                    focal.optString("labelEn", "").trim(),
                    focal.optString("labelDe", "").trim(),
                    nodes, edges, zones, beats);
        } catch (RuntimeException malformed) {
            return null;
        }
    }

    private static float clamp(double v) {
        if (Double.isNaN(v)) return 0.5f;
        return (float) Math.max(0.0, Math.min(1.0, v));
    }
}
