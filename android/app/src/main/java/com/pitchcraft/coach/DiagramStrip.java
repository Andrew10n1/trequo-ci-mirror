package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Pitch+diagram scenes (redfix 2026-12-27): a scene carrying both a concept
 * diagram and tracked players renders the pitch as the primary surface with
 * the diagram teaching content in a quiet violet strip below it. Before this,
 * AnimatedSceneView returned after drawDiagram and such scenes never drew
 * their tracked players/ball, so the visual count was data-true but not
 * rendered. Diagram-only scenes keep the full diagram surface. At bec6d06
 * the shipped curriculum carries 124 combined scenes (all570 renderer added
 * tracked players to 10 more); SceneSurfaceGuardTest pins that count.
 */
final class DiagramStrip {
    private DiagramStrip() { }

    /** Diagram strip height in dp when a scene carries both a diagram and
     *  tracked players (taller when edges add the relation line).
     *  Callers size the stage taller by {@link #stageHeightForScene} so the
     *  pitch keeps its full height; the strip scales with system font scale. */
    static final float STRIP_DP = 104f;
    static final float STRIP_RELATIONS_DP = 138f;

    /** Tracked players the coverage checker counts: player entities with a path. */
    static boolean hasTrackedPlayers(JSONArray entities) {
        for (int i = 0; entities != null && i < entities.length(); i++) {
            JSONObject e = entities.optJSONObject(i);
            if (e != null && "player".equals(e.optString("type"))
                    && e.optJSONArray("path") != null && e.optJSONArray("path").length() > 0) return true;
        }
        return false;
    }

    static boolean sceneHasPitchAndDiagram(JSONObject scene) {
        if (scene == null || scene.optJSONObject("diagram") == null) return false;
        JSONObject animation = scene.optJSONObject("anim");
        return animation != null && hasTrackedPlayers(animation.optJSONArray("entities"));
    }

    /** Any diagram edge (223 of 240 edges in combined scenes are unlabelled
     *  at bec6d06; their topology still renders in the relation line). */
    static boolean hasEdges(JSONObject spec) {
        JSONArray edges = spec == null ? null : spec.optJSONArray("edges");
        return edges != null && edges.length() > 0;
    }

    /** Strip columns: one row up to 5 nodes; wider diagrams (l5-5 s0/s1 carry
     *  7 and 12 nodes) wrap to two rows instead of crushing cells below the
     *  8dp text floor ('away' overflowed a 12.7dp cell at 320dp, build #59). */
    static int stripCols(int nodes) {
        return nodes <= 5 ? Math.max(1, nodes) : (nodes + 1) / 2;
    }

    static int stripRows(int nodes) {
        return nodes <= 0 ? 1 : (nodes + stripCols(nodes) - 1) / stripCols(nodes);
    }

    static float diagramStripHeightPx(Context context, JSONObject spec) {
        float dens = context.getResources().getDisplayMetrics().density;
        float fs = Math.min(1.3f, Math.max(1f, context.getResources().getConfiguration().fontScale));
        JSONArray nodes = spec == null ? null : spec.optJSONArray("nodes");
        int rows = stripRows(nodes == null ? 0 : nodes.length());
        float dp = rows <= 1
                ? (hasEdges(spec) ? STRIP_RELATIONS_DP : STRIP_DP)
                : rows * 84f + (hasEdges(spec) ? STRIP_RELATIONS_DP - STRIP_DP : 0f);
        return dp * dens * fs;
    }

    /** Stage height for a scene whose pitch area should be {@code pitchHeightPx}:
     *  combined pitch+diagram scenes get the strip height added below the pitch. */
    static int stageHeightForScene(Context context, int pitchHeightPx, JSONObject scene) {
        return sceneHasPitchAndDiagram(scene)
                ? pitchHeightPx + Math.round(diagramStripHeightPx(context, scene.optJSONObject("diagram")))
                : pitchHeightPx;
    }

    /** Plain-text diagram content (nodes in authored order, every edge) for TalkBack. */
    static String diagramTextOf(JSONObject spec) {
        if (spec == null) return "";
        JSONArray nodes = spec.optJSONArray("nodes");
        if (nodes == null || nodes.length() == 0) return "";
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < nodes.length(); i++) {
            JSONObject nd = nodes.optJSONObject(i);
            if (nd == null) continue;
            if (out.length() > 0) out.append("; ");
            out.append(nd.optString("title", ""));
            String sub = nd.optString("sub", "");
            if (!sub.isEmpty()) out.append(", ").append(sub);
        }
        JSONArray edges = spec.optJSONArray("edges");
        for (int i = 0; edges != null && i < edges.length(); i++) {
            JSONObject e = edges.optJSONObject(i);
            if (e == null) continue;
            JSONObject a = null, b = null;
            for (int j = 0; j < nodes.length(); j++) {
                JSONObject nd = nodes.optJSONObject(j);
                if (nd == null) continue;
                if (e.optString("from").equals(nd.optString("id"))) a = nd;
                if (e.optString("to").equals(nd.optString("id"))) b = nd;
            }
            if (a != null && b != null) {
                out.append("; ").append(a.optString("title", ""))
                        .append(" to ").append(b.optString("title", ""));
                if (!e.optString("label", "").isEmpty())
                    out.append(": ").append(e.optString("label", ""));
            }
        }
        return out.length() == 0 ? "" : out.append(".").toString();
    }

    /**
     * Diagram teaching content for a pitch+diagram scene: a quiet violet strip
     * under the pitch, one hairline-divided cell per node in authored order
     * (title + sub, wrapped, never cut), every edge as one relation line,
     * and a gold progress hairline. The active cell follows scene progress,
     * matching the diagram pulse the full diagram surface draws. Nothing the
     * diagram carries is dropped: nodes, subs, edge topology and labels all render.
     */
    static void draw(AnimatedSceneView v, Canvas canvas, JSONObject spec, float top, float width, float stripH) {
        JSONArray nodes = spec.optJSONArray("nodes");
        v.paint.setShader(null);
        v.paint.setStyle(Paint.Style.FILL);
        v.paint.setColor(PremiumUi.DIAGRAM_BOARD);
        canvas.drawRect(0, top, width, top + stripH, v.paint);
        float dens = v.getResources().getDisplayMetrics().density;
        v.paint.setColor(PremiumUi.HAIRLINE);
        canvas.drawRect(0, top, width, top + Math.max(1f, dens), v.paint);
        if (nodes == null || nodes.length() == 0) return;
        int n = nodes.length();
        float pad = (n >= 4 ? 7f : 10f) * dens;
        // Edges keep their topology (and words, when labelled): one centred relation line.
        String relations = relationLine(spec);
        AnimatedSceneView.Fit rel = null;
        float relH = 0;
        if (!relations.isEmpty()) {
            rel = v.fitLines(relations, 10.5f * dens * v.fontScale(), 8.5f * dens, width - 2 * pad, 3, false);
            relH = rel.lines.size() * rel.lh + 6f * dens;
        }
        int cols = stripCols(n);
        int rows = stripRows(n);
        float cellH = (stripH - relH) / rows;
        float cellW = width / cols;
        float textW = cellW - 2 * pad;
        int active = Math.min(n - 1, (int) (v.currentProgress() * n));
        // Solve title/sub sizes together: shrink toward the floors until the
        // tallest cell fits the strip, so XL font scale never clips a cell.
        AnimatedSceneView.Fit[] titles = new AnimatedSceneView.Fit[n], subs = new AnimatedSceneView.Fit[n];
        for (float f = v.fontScale(); ; f = Math.max(.8f, f * .94f)) {
            float block = 0;
            for (int i = 0; i < n; i++) {
                JSONObject nd = nodes.optJSONObject(i);
                // 3 title lines: at 320dp a 4-node cell cannot wrap
                // "Early maturer favoured" into 2 lines and fitLines would
                // fall back to one overflowing line over the next cell.
                titles[i] = v.fitLines(nd == null ? "" : nd.optString("title", ""),
                        13.5f * dens * f, 10.5f * dens, textW, 3, true);
                subs[i] = v.fitLines(nd == null ? "" : nd.optString("sub", ""),
                        11f * dens * f, 8f * dens, textW, 3, false); // floor fits 'Germany-England' in a 320dp 4-node cell
                float b = titles[i].lines.size() * titles[i].lh
                        + (subs[i].lines.isEmpty() || subs[i].lines.get(0).isEmpty()
                                ? 0 : 2f * dens + subs[i].lines.size() * subs[i].lh);
                block = Math.max(block, b);
            }
            if (block + 18f * dens <= cellH || f <= .8f) break; // per-row cell
        }
        v.paint.setTextAlign(Paint.Align.LEFT);
        for (int i = 0; i < n; i++) {
            JSONObject nd = nodes.optJSONObject(i);
            if (nd == null) continue;
            int col = i % cols, row = i / cols;
            float rowTop = top + row * cellH;
            float x = col * cellW + pad;
            if (col > 0) {
                v.paint.setStyle(Paint.Style.FILL);
                v.paint.setColor(PremiumUi.HAIRLINE);
                canvas.drawRect(col * cellW, rowTop + 12f * dens, col * cellW + Math.max(1f, dens),
                        rowTop + cellH - 12f * dens, v.paint);
            }
            // Gold tick marks the cell the scene progress has reached.
            if (i == active) {
                v.paint.setStyle(Paint.Style.FILL);
                v.paint.setColor(PremiumUi.DIAGRAM_GOLD);
                canvas.drawRect(x, rowTop + 9f * dens, x + 18f * dens, rowTop + 12f * dens, v.paint);
            }
            v.paint.setFakeBoldText(true);
            v.paint.setTextSize(titles[i].size);
            // Titles cream/secondary only, never role-tinted ink
            // (one accent; build #64 l4-105 titles measured ink=0).
            v.paint.setColor(i == active ? PremiumUi.CREAM : PremiumUi.TEXT_SECONDARY);
            float y = rowTop + 16f * dens - v.paint.getFontMetrics().ascent;
            for (String line : titles[i].lines) { canvas.drawText(line, x, y, v.paint); y += titles[i].lh; }
            v.paint.setFakeBoldText(false);
            if (!subs[i].lines.isEmpty() && !subs[i].lines.get(0).isEmpty()) {
                v.paint.setTextSize(subs[i].size);
                v.paint.setColor(PremiumUi.MUTED);
                y = rowTop + 16f * dens + titles[i].lines.size() * titles[i].lh + 2f * dens
                        - v.paint.getFontMetrics().ascent;
                for (String line : subs[i].lines) { canvas.drawText(line, x, y, v.paint); y += subs[i].lh; }
            }
        }
        if (rel != null) {
            v.paint.setFakeBoldText(false);
            v.paint.setTextSize(rel.size);
            v.paint.setColor(PremiumUi.DIAGRAM_GOLD);
            v.paint.setTextAlign(Paint.Align.CENTER);
            float y = top + cellH * rows + 3f * dens - v.paint.getFontMetrics().ascent;
            // Relation line sits below the node rows (cellH * rows).
            for (String line : rel.lines) { canvas.drawText(line, width / 2f, y, v.paint); y += rel.lh; }
            v.paint.setTextAlign(Paint.Align.LEFT);
        }
        // Gold progress hairline along the strip foot.
        v.paint.setStyle(Paint.Style.FILL);
        v.paint.setColor(PremiumUi.DIAGRAM_GOLD);
        canvas.drawRect(0, top + stripH - Math.max(2f, 2f * dens),
                width * Math.max(0f, Math.min(1f, v.currentProgress())), top + stripH, v.paint);
    }

    /** Diagram edges as one line: "Title \u2192 Title" plus ": label" when labelled, joined. Empty when the diagram has no edges. */
    static String relationLine(JSONObject spec) {
        JSONArray nodes = spec.optJSONArray("nodes");
        JSONArray edges = spec.optJSONArray("edges");
        StringBuilder out = new StringBuilder();
        for (int i = 0; edges != null && i < edges.length(); i++) {
            JSONObject e = edges.optJSONObject(i);
            if (e == null) continue;
            JSONObject a = AnimatedSceneView.findNode(nodes, e.optString("from"));
            JSONObject b = AnimatedSceneView.findNode(nodes, e.optString("to"));
            if (a == null || b == null) continue;
            if (out.length() > 0) out.append("  \u00b7  ");
            out.append(a.optString("title", "")).append(" \u2192 ")
               .append(b.optString("title", ""));
            if (!e.optString("label", "").isEmpty())
                out.append(": ").append(e.optString("label", ""));
        }
        return out.toString();
    }

}
